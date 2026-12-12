package com.example

import com.auth0.jwk.JwkProviderBuilder
import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.auth0.jwt.exceptions.JWTVerificationException
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.request.contentLength
import io.ktor.server.request.header
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.routing.RoutingCall
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.put
import io.ktor.server.routing.routing
import io.ktor.utils.io.toByteArray
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URI
import java.security.interfaces.RSAPublicKey
import java.util.concurrent.TimeUnit

/**
 * Phase 4: stores the Android app's drawing PNGs, in place of Firebase Storage.
 *
 *   PUT    /images/{uid}/{name}.png   body = PNG, header Authorization: Bearer <Firebase ID token>
 *   GET    /images/{uid}/{name}.png   open, like a Firebase Storage download URL (ids are unguessable)
 *   DELETE /images/{uid}/{name}.png   Authorization: Bearer <Firebase ID token>
 *
 * Writes are only allowed when the token's uid matches {uid} in the path.
 */
fun Application.configureImages() {
    val config = environment.config
    val directory = File(config.propertyOrNull("images.directory")?.getString() ?: "uploads/images")
    val projectId = config.property("images.firebaseProjectId").getString()
    installImageRoutes(directory, FirebaseTokenVerifier(projectId))
}

/** Checks a bearer token and returns the user id it belongs to, or null if it isn't valid. */
fun interface TokenVerifier {
    fun uidFor(token: String): String?
}

// Separate name from configureImages: Ktor picks modules by name and would try to inject these parameters.
fun Application.installImageRoutes(directory: File, verifier: TokenVerifier) {
    directory.mkdirs()

    routing {
        put("/images/{uid}/{name}") {
            val file = call.imageFile(directory) ?: return@put
            if (!call.authorizedFor(file.uid, verifier)) return@put
            if (call.request.header(HttpHeaders.ContentType)?.startsWith("image/") != true) {
                return@put call.respond(HttpStatusCode.UnsupportedMediaType, "Expected an image")
            }
            if ((call.request.contentLength() ?: 0L) > MAX_IMAGE_BYTES) {
                return@put call.respond(HttpStatusCode.PayloadTooLarge, "Image is larger than 10 MB")
            }
            val bytes = call.receiveChannel().toByteArray()
            if (bytes.size > MAX_IMAGE_BYTES) {
                return@put call.respond(HttpStatusCode.PayloadTooLarge, "Image is larger than 10 MB")
            }
            withContext(Dispatchers.IO) {
                file.path.parentFile.mkdirs()
                // Write then rename, so a reader never sees half an image.
                val temp = File(file.path.parentFile, file.path.name + ".tmp")
                temp.writeBytes(bytes)
                if (!temp.renameTo(file.path)) {
                    file.path.delete()
                    temp.renameTo(file.path)
                }
            }
            call.respond(HttpStatusCode.Created)
        }

        get("/images/{uid}/{name}") {
            val file = call.imageFile(directory) ?: return@get
            val bytes = withContext(Dispatchers.IO) { file.path.takeIf { it.isFile }?.readBytes() }
                ?: return@get call.respond(HttpStatusCode.NotFound)
            call.respondBytes(bytes, ContentType.Image.PNG)
        }

        delete("/images/{uid}/{name}") {
            val file = call.imageFile(directory) ?: return@delete
            if (!call.authorizedFor(file.uid, verifier)) return@delete
            val deleted = withContext(Dispatchers.IO) { file.path.delete() }
            call.respond(if (deleted) HttpStatusCode.NoContent else HttpStatusCode.NotFound)
        }
    }
}

private const val MAX_IMAGE_BYTES = 10L * 1024 * 1024

// Firebase uids and Firestore document ids are alphanumeric; anything else (like "..") is rejected
// so a request can't reach outside the images directory.
private val SAFE_ID = Regex("^[A-Za-z0-9_-]{1,128}$")

private class ImageFile(val uid: String, val path: File)

/** Resolves {uid}/{name} to a file, or responds 400 and returns null. */
private suspend fun RoutingCall.imageFile(directory: File): ImageFile? {
    val uid = parameters["uid"].orEmpty()
    val name = parameters["name"].orEmpty()
    if (!SAFE_ID.matches(uid) || !name.endsWith(".png") || !SAFE_ID.matches(name.removeSuffix(".png"))) {
        respond(HttpStatusCode.BadRequest, "Invalid image path")
        return null
    }
    return ImageFile(uid, File(File(directory, uid), name))
}

/** Responds 401/403 and returns false unless the bearer token belongs to [uid]. */
private suspend fun RoutingCall.authorizedFor(uid: String, verifier: TokenVerifier): Boolean {
    val token = request.header(HttpHeaders.Authorization)?.removePrefix("Bearer ")?.trim()
    if (token.isNullOrEmpty()) {
        respond(HttpStatusCode.Unauthorized, "Sign in required")
        return false
    }
    val tokenUid = withContext(Dispatchers.IO) { verifier.uidFor(token) }
    if (tokenUid == null) {
        respond(HttpStatusCode.Unauthorized, "Invalid or expired sign-in token")
        return false
    }
    if (tokenUid != uid) {
        respond(HttpStatusCode.Forbidden, "You can only change your own images")
        return false
    }
    return true
}

/**
 * Verifies Firebase Authentication ID tokens the way Firebase documents it: RS256, signed by one of
 * Google's published keys, audience = project id, issuer = securetoken.google.com/<project id>.
 * Needs no service account or secret, only the public project id.
 */
class FirebaseTokenVerifier(private val projectId: String) : TokenVerifier {

    private val keys = JwkProviderBuilder(
        URI("https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com").toURL()
    )
        .cached(10, 6, TimeUnit.HOURS)
        .rateLimited(10, 1, TimeUnit.MINUTES)
        // Without these the key download can hang forever and every upload times out on the phone.
        .timeouts(5_000, 5_000)
        .build()

    override fun uidFor(token: String): String? = try {
        val kid = JWT.decode(token).keyId ?: return null
        val key = keys.get(kid).publicKey as RSAPublicKey
        JWT.require(Algorithm.RSA256(key, null))
            .withIssuer("https://securetoken.google.com/$projectId")
            .withAudience(projectId)
            .acceptLeeway(30)
            .build()
            .verify(token)
            .subject
            ?.takeIf { it.isNotBlank() }
    } catch (e: JWTVerificationException) {
        null
    } catch (e: Exception) {
        // Unknown key id, or Google's key endpoint unreachable: treat as not signed in.
        println("Token check failed: ${e.javaClass.simpleName}: ${e.message}")
        null
    }
}
