package com.cs4530.drawingapp.viewmodel

import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.cs4530.drawingapp.data.remote.ImageServerException
import com.cs4530.drawingapp.data.repository.OfflineWriteQueuedException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.FirebaseFirestoreException
import java.net.ConnectException
import java.io.IOException

private const val NO_CONNECTION = "No internet connection. Check your network and try again."

/** Turns a Firebase Authentication failure into a message for the sign-in screen. */
fun authErrorMessage(e: Throwable): String = when (e) {
    is FirebaseAuthWeakPasswordException -> "That password is too weak. Use at least 6 characters."
    is FirebaseAuthUserCollisionException -> "An account with that email already exists. Try signing in."
    is NoCredentialException -> "No Google account on this device. Add one in Settings, then try again."
    is GetCredentialException -> "Google sign-in failed. Try again."
    is FirebaseAuthInvalidUserException -> "No account found for that email."
    is FirebaseAuthInvalidCredentialsException -> "Incorrect email or password."
    is FirebaseTooManyRequestsException -> "Too many attempts. Wait a moment and try again."
    is FirebaseNetworkException, is IOException -> NO_CONNECTION
    else -> e.localizedMessage ?: "Sign-in failed."
}

/** Turns a Firestore / Storage failure into a message for a toast or error banner. */
fun cloudErrorMessage(e: Throwable): String = when (e) {
    is OfflineWriteQueuedException -> e.message!!
    // Checked before IOException, which both extend.
    is ImageServerException -> when (e.code) {
        401, 403 -> "The image server rejected your sign-in. Sign out and back in."
        404 -> "That image no longer exists on the server."
        413 -> "That drawing is too large to upload."
        else -> "The image server had a problem (HTTP ${e.code}). Try again."
    }
    is ConnectException -> "Can't reach the image server. Make sure it's running."
    is FirebaseNetworkException, is IOException -> NO_CONNECTION
    is FirebaseFirestoreException -> when (e.code) {
        FirebaseFirestoreException.Code.UNAVAILABLE, FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> NO_CONNECTION
        FirebaseFirestoreException.Code.PERMISSION_DENIED -> "Permission denied. Check the Firestore security rules."
        FirebaseFirestoreException.Code.NOT_FOUND -> "That drawing no longer exists in the cloud."
        FirebaseFirestoreException.Code.UNAUTHENTICATED -> "Your session expired. Sign in again."
        else -> "Cloud database error. Try again."
    }
    else -> e.localizedMessage ?: "Something went wrong. Try again."
}
