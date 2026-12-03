package com.cs4530.drawingapp.data.remote

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential

/** Shows the Google sign-in sheet and returns the Google ID token. */
object GoogleCredentials {

    const val NOT_CONFIGURED = "Google sign-in isn't set up. Enable the Google provider in the Firebase " +
        "console, then download google-services.json again."

    suspend fun requestIdToken(activityContext: Context): String {
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(webClientId(activityContext)).build())
            .build()
        val credential = CredentialManager.create(activityContext).getCredential(activityContext, request).credential
        return GoogleIdTokenCredential.createFrom(credential.data).idToken
    }

    private fun webClientId(context: Context): String {
        @Suppress("DiscouragedApi")
        val id = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        check(id != 0) { NOT_CONFIGURED }
        return context.getString(id)
    }
}
