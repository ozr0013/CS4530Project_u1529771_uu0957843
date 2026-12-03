package com.cs4530.drawingapp

import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.NoCredentialException
import com.cs4530.drawingapp.data.remote.GoogleCredentials
import com.cs4530.drawingapp.data.repository.OfflineWriteQueuedException
import com.cs4530.drawingapp.viewmodel.authErrorMessage
import com.cs4530.drawingapp.viewmodel.cloudErrorMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

// Firebase's own exception types call Android APIs in their constructors, so they can't be
// created in plain JVM tests; these cover the mapping paths that don't need them.
class CloudErrorsTest {

    private val noConnection = "No internet connection. Check your network and try again."

    @Test
    fun ioFailuresAskTheUserToCheckTheirConnection() {
        assertEquals(noConnection, cloudErrorMessage(IOException("reset")))
        assertEquals(noConnection, authErrorMessage(IOException("reset")))
    }

    @Test
    fun queuedOfflineWriteExplainsItWillSync() {
        assertTrue(cloudErrorMessage(OfflineWriteQueuedException()).contains("will sync"))
    }

    @Test
    fun unknownErrorsFallBackToTheirMessage() {
        assertEquals("boom", cloudErrorMessage(IllegalStateException("boom")))
        assertEquals("Something went wrong. Try again.", cloudErrorMessage(IllegalStateException()))
        assertEquals("Sign-in failed.", authErrorMessage(IllegalStateException()))
    }

    @Test
    fun googleSignInFailuresGetSpecificMessages() {
        assertEquals(GoogleCredentials.NOT_CONFIGURED, authErrorMessage(IllegalStateException(GoogleCredentials.NOT_CONFIGURED)))
        assertTrue(authErrorMessage(NoCredentialException()).contains("No Google account"))
        assertEquals("Google sign-in failed. Try again.", authErrorMessage(GetCredentialUnknownException()))
    }
}
