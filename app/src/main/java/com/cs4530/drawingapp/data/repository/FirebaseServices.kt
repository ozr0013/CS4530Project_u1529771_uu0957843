package com.cs4530.drawingapp.data.repository

import android.content.Context
import com.cs4530.drawingapp.BuildConfig
import com.cs4530.drawingapp.data.remote.ImageServerClient
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Single place that touches the Firebase SDK singletons. Firebase only initializes when the
 * build had app/google-services.json, so callers check [isConfigured] first.
 */
object FirebaseServices {

    fun isConfigured(context: Context): Boolean = FirebaseApp.getApps(context).isNotEmpty()

    val authRepository: AuthRepository by lazy { AuthRepository(FirebaseAuth.getInstance()) }

    val cloudRepository: CloudRepository by lazy {
        CloudRepository(
            firestore = FirebaseFirestore.getInstance(),
            images = ImageServerClient(BuildConfig.IMAGE_SERVER_URL),
            idToken = authRepository::idToken
        )
    }
}
