package com.cs4530.drawingapp.data.repository

import com.cs4530.drawingapp.model.CloudUser
import com.cs4530.drawingapp.model.normalizeEmail
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/** What [com.cs4530.drawingapp.viewmodel.AuthViewModel] needs from sign-in, so tests can pass a fake. */
interface AuthService {
    /** Emits the current user immediately, then again on every sign-in or sign-out. */
    val currentUser: Flow<CloudUser?>
    fun currentUserNow(): CloudUser?
    suspend fun signIn(email: String, password: String): CloudUser?
    suspend fun signUp(email: String, password: String): CloudUser?
    suspend fun signInWithGoogle(googleIdToken: String): CloudUser?
    suspend fun sendPasswordReset(email: String)
    fun signOut()
}

/** Email + password and Google sign-in through Firebase Authentication. */
class AuthRepository(private val auth: FirebaseAuth) : AuthService {

    override val currentUser: Flow<CloudUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.toCloudUser()) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    override fun currentUserNow(): CloudUser? = auth.currentUser?.toCloudUser()

    override suspend fun signIn(email: String, password: String): CloudUser? =
        auth.signInWithEmailAndPassword(email.trim(), password).await().user?.toCloudUser()

    override suspend fun signUp(email: String, password: String): CloudUser? =
        auth.createUserWithEmailAndPassword(email.trim(), password).await().user?.toCloudUser()

    /** Trades a Google ID token for a Firebase session. */
    override suspend fun signInWithGoogle(googleIdToken: String): CloudUser? =
        auth.signInWithCredential(GoogleAuthProvider.getCredential(googleIdToken, null)).await().user?.toCloudUser()

    override suspend fun sendPasswordReset(email: String) {
        auth.sendPasswordResetEmail(email.trim()).await()
    }

    override fun signOut() = auth.signOut()

    /** A short-lived token proving who the user is, sent to the image server. */
    suspend fun idToken(): String =
        auth.currentUser?.getIdToken(false)?.await()?.token ?: throw IllegalStateException("Sign in first.")

    private fun FirebaseUser.toCloudUser() = CloudUser(
        uid = uid,
        email = normalizeEmail(email.orEmpty()),
        // Fall back to the Google profile's name when the account itself has none (e.g. linked accounts).
        displayName = (listOf(displayName) + providerData.map { it.displayName }).firstOrNull { !it.isNullOrBlank() }
    )
}
