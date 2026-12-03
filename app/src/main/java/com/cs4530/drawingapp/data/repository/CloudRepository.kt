package com.cs4530.drawingapp.data.repository

import com.cs4530.drawingapp.data.remote.ImageServerClient
import com.cs4530.drawingapp.model.CloudDrawing
import com.cs4530.drawingapp.model.CloudUser
import com.cs4530.drawingapp.model.SharedDrawing
import com.cs4530.drawingapp.model.normalizeEmail
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/** A live query result, plus whether it came from the offline cache instead of the server. */
data class CloudList<T>(val items: List<T>, val fromCache: Boolean)

/**
 * Firestore (free Spark plan) holds the metadata (`user_drawings`, `shared_drawings`); the class
 * Ktor server holds the PNGs at `images/{uid}/{drawingDocId}.png`, so no paid Firebase Storage is
 * needed. Lists are live snapshot listeners exposed as Flows.
 */
class CloudRepository(
    private val firestore: FirebaseFirestore,
    private val images: ImageServerClient,
    /** The signed-in user's Firebase ID token, which the image server verifies on writes. */
    private val idToken: suspend () -> String
) {
    private val drawings = firestore.collection(USER_DRAWINGS)
    private val shares = firestore.collection(SHARED_DRAWINGS)

    // Sorted on the device so these single-field queries need no composite Firestore index.
    fun myDrawings(uid: String): Flow<CloudList<CloudDrawing>> =
        drawings.whereEqualTo(CloudDrawing.FIELD_USER_ID, uid)
            .observe { CloudDrawing.fromMap(it.id, it.data) }

    fun sharedByMe(uid: String): Flow<CloudList<SharedDrawing>> =
        shares.whereEqualTo(SharedDrawing.FIELD_SENDER_ID, uid)
            .observe { SharedDrawing.fromMap(it.id, it.data) }

    fun sharedWithMe(email: String): Flow<CloudList<SharedDrawing>> =
        shares.whereEqualTo(SharedDrawing.FIELD_RECEIVER_EMAIL, normalizeEmail(email))
            .observe { SharedDrawing.fromMap(it.id, it.data) }

    /**
     * Uploads [png] and writes its metadata. Pass [existingDocId] to overwrite an earlier backup of
     * the same drawing (keeps its shares and refreshes the image recipients see).
     */
    suspend fun uploadDrawing(
        user: CloudUser,
        existingDocId: String?,
        title: String,
        png: ByteArray,
        onProgress: (Float) -> Unit = {}
    ): CloudDrawing {
        val docRef = existingDocId?.let { drawings.document(it) } ?: drawings.document()
        val path = images.pathFor(user.uid, docRef.id)
        images.upload(path, png, idToken(), onProgress)
        val url = images.urlFor(path)

        val now = System.currentTimeMillis()
        val drawing = CloudDrawing(
            id = docRef.id,
            userId = user.uid,
            ownerEmail = user.email,
            title = title,
            imageUrl = url,
            storagePath = path,
            timestamp = now,
            imageVersion = now
        )
        // merge keeps the existing sharedWith list.
        docRef.set(drawing.toMap(), SetOptions.merge()).awaitWrite()

        if (existingDocId != null) refreshShares(user.uid, drawing)
        return drawing
    }

    /** Points existing shares of [drawing] at its new image and title. */
    private suspend fun refreshShares(uid: String, drawing: CloudDrawing) {
        val existing = sharesOf(uid, drawing.id)
        if (existing.isEmpty()) return
        val batch = firestore.batch()
        existing.forEach {
            batch.update(
                it.reference,
                mapOf(
                    CloudDrawing.FIELD_IMAGE_URL to drawing.imageUrl,
                    CloudDrawing.FIELD_TITLE to drawing.title,
                    CloudDrawing.FIELD_IMAGE_VERSION to drawing.imageVersion
                )
            )
        }
        batch.commit().awaitWrite()
    }

    suspend fun shareDrawing(user: CloudUser, drawing: CloudDrawing, receiverEmail: String) {
        val email = normalizeEmail(receiverEmail)
        val share = SharedDrawing(
            id = SharedDrawing.documentId(drawing.id, email),
            drawingDocId = drawing.id,
            title = drawing.title,
            imageUrl = drawing.imageUrl,
            storagePath = drawing.storagePath,
            senderId = user.uid,
            senderEmail = user.email,
            senderName = user.displayName,
            receiverEmail = email,
            timestamp = System.currentTimeMillis(),
            imageVersion = drawing.imageVersion
        )
        firestore.batch()
            .set(shares.document(share.id), share.toMap())
            .update(drawings.document(drawing.id), CloudDrawing.FIELD_SHARED_WITH, FieldValue.arrayUnion(email))
            .commit()
            .awaitWrite()
    }

    /** Removes the share, so it disappears from the recipient's "Shared with me" list. */
    suspend fun unshare(drawingDocId: String, receiverEmail: String) {
        val email = normalizeEmail(receiverEmail)
        firestore.batch()
            .delete(shares.document(SharedDrawing.documentId(drawingDocId, email)))
            .update(drawings.document(drawingDocId), CloudDrawing.FIELD_SHARED_WITH, FieldValue.arrayRemove(email))
            .commit()
            .awaitWrite()
    }

    /** Deletes the backup, every share of it, and the stored image. */
    suspend fun deleteDrawing(user: CloudUser, drawing: CloudDrawing) {
        val batch = firestore.batch()
        sharesOf(user.uid, drawing.id).forEach { batch.delete(it.reference) }
        batch.delete(drawings.document(drawing.id))
        batch.commit().awaitWrite()
        images.delete(drawing.storagePath, idToken())
    }

    suspend fun downloadImage(storagePath: String): ByteArray = images.download(storagePath)

    /** Where to load a thumbnail from. Built from the path so it follows this device's server address. */
    fun imageUrl(storagePath: String): String = images.urlFor(storagePath)

    private suspend fun sharesOf(uid: String, drawingDocId: String): List<DocumentSnapshot> =
        shares.whereEqualTo(SharedDrawing.FIELD_SENDER_ID, uid)
            .whereEqualTo(SharedDrawing.FIELD_DRAWING_DOC_ID, drawingDocId)
            .get().await().documents

    private fun <T> Query.observe(map: (DocumentSnapshot) -> T?): Flow<CloudList<T>> = callbackFlow {
        val registration = addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                trySend(CloudList(snapshot.documents.mapNotNull(map), snapshot.metadata.isFromCache))
            }
        }
        awaitClose { registration.remove() }
    }

    /**
     * Firestore applies writes locally at once but only completes the Task when the server confirms,
     * which never happens offline. Stop waiting after a while: the write stays queued and syncs later.
     */
    private suspend fun <T> Task<T>.awaitWrite() {
        // await() on a write Task yields null (Void), so map completion to Unit before checking.
        withTimeoutOrNull(NETWORK_TIMEOUT_MS) { await(); Unit } ?: throw OfflineWriteQueuedException()
    }

    companion object {
        const val USER_DRAWINGS = "user_drawings"
        const val SHARED_DRAWINGS = "shared_drawings"
        private const val NETWORK_TIMEOUT_MS = 15_000L
    }
}

/** A Firestore write that was saved locally but couldn't reach the server yet. */
class OfflineWriteQueuedException :
    Exception("You're offline. The change is saved on this device and will sync when you reconnect.")
