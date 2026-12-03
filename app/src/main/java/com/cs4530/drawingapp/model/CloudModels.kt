package com.cs4530.drawingapp.model

/** The signed-in Firebase user, reduced to what the app needs. */
data class CloudUser(val uid: String, val email: String, val displayName: String? = null) {
    /** Display name if set, else email. */
    val label: String get() = displayName?.takeIf { it.isNotBlank() } ?: email
}

/** A drawing the user backed up: a document in `user_drawings`, image in Firebase Storage. */
data class CloudDrawing(
    val id: String,
    val userId: String,
    val ownerEmail: String,
    val title: String,
    val imageUrl: String,
    val storagePath: String,
    val timestamp: Long,
    val imageVersion: Long,
    val sharedWith: List<String> = emptyList()
) {
    val isShared: Boolean get() = sharedWith.isNotEmpty()

    fun toMap(): Map<String, Any> = mapOf(
        FIELD_USER_ID to userId,
        FIELD_OWNER_EMAIL to ownerEmail,
        FIELD_TITLE to title,
        FIELD_IMAGE_URL to imageUrl,
        FIELD_STORAGE_PATH to storagePath,
        FIELD_TIMESTAMP to timestamp,
        FIELD_IMAGE_VERSION to imageVersion
    )

    companion object {
        const val FIELD_USER_ID = "userId"
        const val FIELD_OWNER_EMAIL = "ownerEmail"
        const val FIELD_TITLE = "title"
        const val FIELD_IMAGE_URL = "imageUrl"
        const val FIELD_STORAGE_PATH = "storagePath"
        const val FIELD_TIMESTAMP = "timestamp"
        const val FIELD_IMAGE_VERSION = "imageVersion"
        const val FIELD_SHARED_WITH = "sharedWith"

        /** Returns null for documents missing required fields, so one bad doc can't break the list. */
        fun fromMap(id: String, data: Map<String, Any?>?): CloudDrawing? {
            if (data == null) return null
            val userId = data[FIELD_USER_ID] as? String ?: return null
            val imageUrl = data[FIELD_IMAGE_URL] as? String ?: return null
            val timestamp = (data[FIELD_TIMESTAMP] as? Number)?.toLong() ?: 0L
            return CloudDrawing(
                id = id,
                userId = userId,
                ownerEmail = data[FIELD_OWNER_EMAIL] as? String ?: "",
                title = (data[FIELD_TITLE] as? String).orEmpty().ifBlank { "Untitled Drawing" },
                imageUrl = imageUrl,
                storagePath = data[FIELD_STORAGE_PATH] as? String ?: "",
                timestamp = timestamp,
                imageVersion = (data[FIELD_IMAGE_VERSION] as? Number)?.toLong() ?: timestamp,
                sharedWith = (data[FIELD_SHARED_WITH] as? List<*>)?.filterIsInstance<String>().orEmpty()
            )
        }
    }
}

/** One drawing shared with one recipient: a document in `shared_drawings`. */
data class SharedDrawing(
    val id: String,
    val drawingDocId: String,
    val title: String,
    val imageUrl: String,
    val storagePath: String,
    val senderId: String,
    val senderEmail: String,
    val receiverEmail: String,
    val timestamp: Long,
    val imageVersion: Long,
    /** The sender's Google display name; null for email + password senders. */
    val senderName: String? = null
) {
    /** What to call the sender in the UI: their name if known, else their email. */
    val senderLabel: String get() = senderName?.takeIf { it.isNotBlank() } ?: senderEmail

    fun toMap(): Map<String, Any> = listOfNotNull(
        FIELD_DRAWING_DOC_ID to drawingDocId,
        CloudDrawing.FIELD_TITLE to title,
        CloudDrawing.FIELD_IMAGE_URL to imageUrl,
        CloudDrawing.FIELD_STORAGE_PATH to storagePath,
        FIELD_SENDER_ID to senderId,
        FIELD_SENDER_EMAIL to senderEmail,
        FIELD_RECEIVER_EMAIL to receiverEmail,
        CloudDrawing.FIELD_TIMESTAMP to timestamp,
        CloudDrawing.FIELD_IMAGE_VERSION to imageVersion,
        senderName?.let { FIELD_SENDER_NAME to it }
    ).toMap()

    companion object {
        const val FIELD_DRAWING_DOC_ID = "drawingDocId"
        const val FIELD_SENDER_ID = "senderId"
        const val FIELD_SENDER_EMAIL = "senderEmail"
        const val FIELD_SENDER_NAME = "senderName"
        const val FIELD_RECEIVER_EMAIL = "receiverEmail"

        fun fromMap(id: String, data: Map<String, Any?>?): SharedDrawing? {
            if (data == null) return null
            val imageUrl = data[CloudDrawing.FIELD_IMAGE_URL] as? String ?: return null
            val senderId = data[FIELD_SENDER_ID] as? String ?: return null
            val receiver = data[FIELD_RECEIVER_EMAIL] as? String ?: return null
            val timestamp = (data[CloudDrawing.FIELD_TIMESTAMP] as? Number)?.toLong() ?: 0L
            return SharedDrawing(
                id = id,
                drawingDocId = data[FIELD_DRAWING_DOC_ID] as? String ?: "",
                title = (data[CloudDrawing.FIELD_TITLE] as? String).orEmpty().ifBlank { "Untitled Drawing" },
                imageUrl = imageUrl,
                storagePath = data[CloudDrawing.FIELD_STORAGE_PATH] as? String ?: "",
                senderId = senderId,
                senderEmail = data[FIELD_SENDER_EMAIL] as? String ?: "",
                receiverEmail = receiver,
                timestamp = timestamp,
                imageVersion = (data[CloudDrawing.FIELD_IMAGE_VERSION] as? Number)?.toLong() ?: timestamp,
                senderName = data[FIELD_SENDER_NAME] as? String
            )
        }

        /** One share document per (drawing, recipient), so sharing twice doesn't duplicate it. */
        fun documentId(drawingDocId: String, receiverEmail: String): String =
            "${drawingDocId}_${normalizeEmail(receiverEmail).replace('/', '_')}"
    }
}

/** True if [query] is blank or appears in any of [fields], ignoring case. */
fun matchesSearch(query: String, vararg fields: String): Boolean =
    query.isBlank() || fields.any { it.contains(query.trim(), ignoreCase = true) }

/** Emails are compared lowercased everywhere (client queries and security rules). */
fun normalizeEmail(email: String): String = email.trim().lowercase()

private val EMAIL_REGEX = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

fun isValidEmail(email: String): Boolean = EMAIL_REGEX.matches(email.trim())

const val MIN_PASSWORD_LENGTH = 6

/** Checks the sign-in / sign-up form before calling Firebase. Returns an error message, or null if valid. */
fun validateCredentials(
    email: String,
    password: String,
    isSignUp: Boolean,
    confirmPassword: String = password
): String? = when {
    email.isBlank() -> "Enter your email."
    !isValidEmail(email) -> "That doesn't look like a valid email address."
    password.isEmpty() -> "Enter your password."
    isSignUp && password.length < MIN_PASSWORD_LENGTH -> "Password must be at least $MIN_PASSWORD_LENGTH characters."
    isSignUp && password != confirmPassword -> "Passwords don't match."
    else -> null
}

/** Checks a share recipient. Returns an error message, or null if valid. */
fun validateShareRecipient(receiverEmail: String, senderEmail: String, alreadySharedWith: List<String>): String? {
    val email = normalizeEmail(receiverEmail)
    return when {
        email.isEmpty() -> "Enter the recipient's email."
        !isValidEmail(email) -> "That doesn't look like a valid email address."
        email == normalizeEmail(senderEmail) -> "You can't share a drawing with yourself."
        email in alreadySharedWith -> "Already shared with $email."
        else -> null
    }
}
