package com.cs4530.drawingapp.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import okio.buffer
import okio.source
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Stores drawing PNGs on the class Ktor server (`server/` in this repo) instead of Firebase Storage,
 * which needs a paid plan. Firestore still holds the metadata. Images live at
 * `{baseUrl}/images/{uid}/{drawingDocId}.png`: writes carry the user's Firebase ID token so the
 * server can check the uid; reads are open, like a Firebase Storage download URL.
 */
class ImageServerClient(
    private val baseUrl: String,
    private val client: OkHttpClient = defaultClient()
) {

    /** The path stored in Firestore (`storagePath`); independent of which host the server runs on. */
    fun pathFor(uid: String, drawingDocId: String): String = "images/$uid/$drawingDocId.png"

    fun urlFor(path: String): String = "${baseUrl.trimEnd('/')}/${path.trimStart('/')}"

    suspend fun upload(path: String, png: ByteArray, idToken: String, onProgress: (Float) -> Unit = {}) =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(urlFor(path))
                .header("Authorization", "Bearer $idToken")
                .put(ProgressRequestBody(png, PNG, onProgress))
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw ImageServerException(response.code)
            }
        }

    suspend fun download(path: String): ByteArray = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(urlFor(path)).get().build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw ImageServerException(response.code)
            response.body?.bytes() ?: throw ImageServerException(response.code)
        }
    }

    /** Deleting an image that's already gone counts as success. */
    suspend fun delete(path: String, idToken: String) = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(urlFor(path))
            .header("Authorization", "Bearer $idToken")
            .delete()
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful && response.code != 404) throw ImageServerException(response.code)
        }
    }

    /** Streams the bytes in chunks so the UI can show upload progress. */
    private class ProgressRequestBody(
        private val bytes: ByteArray,
        private val type: MediaType,
        private val onProgress: (Float) -> Unit
    ) : RequestBody() {
        override fun contentType() = type
        override fun contentLength() = bytes.size.toLong()
        override fun writeTo(sink: BufferedSink) {
            val source = bytes.inputStream().source().buffer()
            var written = 0L
            while (true) {
                val read = source.read(sink.buffer, CHUNK)
                if (read == -1L) break
                written += read
                sink.flush()
                onProgress(written.toFloat() / bytes.size.coerceAtLeast(1))
            }
        }
    }

    companion object {
        private val PNG = "image/png".toMediaType()
        private const val CHUNK = 16 * 1024L

        private fun defaultClient() = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }
}

/** The image server answered with an HTTP error. */
class ImageServerException(val code: Int) : IOException("Image server returned HTTP $code")
