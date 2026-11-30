package com.example

import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.readRawBytes
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ImagesRoutingTest {

    // Stands in for Firebase: "token-<uid>" is a valid token for <uid>.
    private val verifier = TokenVerifier { token -> token.removePrefix("token-").takeIf { token.startsWith("token-") } }
    private val png = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 1, 2, 3)

    private fun imagesTest(block: suspend ApplicationTestBuilder.() -> Unit) = testApplication {
        val dir = Files.createTempDirectory("images").toFile()
        application { installImageRoutes(dir, verifier) }
        block()
    }

    @Test
    fun `owner can upload, anyone can download, owner can delete`() = imagesTest {
        val put = client.put("/images/alice/doc1.png") {
            header(HttpHeaders.Authorization, "Bearer token-alice")
            contentType(ContentType.Image.PNG)
            setBody(png)
        }
        assertEquals(HttpStatusCode.Created, put.status)

        val get = client.get("/images/alice/doc1.png")
        assertEquals(HttpStatusCode.OK, get.status)
        assertEquals(ContentType.Image.PNG, get.headers[HttpHeaders.ContentType]?.let(ContentType::parse))
        assertContentEquals(png, get.readRawBytes())

        val delete = client.delete("/images/alice/doc1.png") { header(HttpHeaders.Authorization, "Bearer token-alice") }
        assertEquals(HttpStatusCode.NoContent, delete.status)
        assertEquals(HttpStatusCode.NotFound, client.get("/images/alice/doc1.png").status)
    }

    @Test
    fun `re-uploading replaces the image`() = imagesTest {
        val newer = png + byteArrayOf(9, 9)
        for (body in listOf(png, newer)) {
            client.put("/images/alice/doc1.png") {
                header(HttpHeaders.Authorization, "Bearer token-alice")
                contentType(ContentType.Image.PNG)
                setBody(body)
            }
        }
        assertContentEquals(newer, client.get("/images/alice/doc1.png").readRawBytes())
    }

    @Test
    fun `uploads without a valid token are rejected`() = imagesTest {
        val noToken = client.put("/images/alice/doc1.png") {
            contentType(ContentType.Image.PNG)
            setBody(png)
        }
        assertEquals(HttpStatusCode.Unauthorized, noToken.status)

        val badToken = client.put("/images/alice/doc1.png") {
            header(HttpHeaders.Authorization, "Bearer forged")
            contentType(ContentType.Image.PNG)
            setBody(png)
        }
        assertEquals(HttpStatusCode.Unauthorized, badToken.status)
    }

    @Test
    fun `users cannot write or delete another user's images`() = imagesTest {
        val put = client.put("/images/alice/doc1.png") {
            header(HttpHeaders.Authorization, "Bearer token-mallory")
            contentType(ContentType.Image.PNG)
            setBody(png)
        }
        assertEquals(HttpStatusCode.Forbidden, put.status)

        val delete = client.delete("/images/alice/doc1.png") { header(HttpHeaders.Authorization, "Bearer token-mallory") }
        assertEquals(HttpStatusCode.Forbidden, delete.status)
    }

    @Test
    fun `paths outside the images folder and non-png names are rejected`() = imagesTest {
        assertEquals(HttpStatusCode.BadRequest, client.get("/images/alice/notes.txt").status)
        assertEquals(HttpStatusCode.BadRequest, client.get("/images/al.ice/doc1.png").status)
        assertEquals(HttpStatusCode.BadRequest, client.get("/images/alice/..%2F..%2Fsecret.png").status)
    }

    @Test
    fun `non-image uploads are rejected`() = imagesTest {
        val put = client.put("/images/alice/doc1.png") {
            header(HttpHeaders.Authorization, "Bearer token-alice")
            contentType(ContentType.Text.Plain)
            setBody("hello")
        }
        assertEquals(HttpStatusCode.UnsupportedMediaType, put.status)
    }

    @Test
    fun `firebase verifier rejects tokens that are not real firebase tokens`() {
        val firebase = FirebaseTokenVerifier("cs4530-drawingapp-2bb0d")
        assertNull(firebase.uidFor("not-a-jwt"))
        // Well-formed JWT, but unsigned and for no real key id.
        assertNull(
            firebase.uidFor(
                "eyJhbGciOiJSUzI1NiIsImtpZCI6Im5vcGUifQ.eyJzdWIiOiJhbGljZSIsImF1ZCI6ImNzNDUzMC1kcmF3aW5nYXBwLTJiYjBkIn0.c2ln"
            )
        )
    }
}
