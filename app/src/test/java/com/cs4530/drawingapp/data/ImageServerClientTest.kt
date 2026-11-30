package com.cs4530.drawingapp.data

import com.cs4530.drawingapp.data.remote.ImageServerClient
import com.cs4530.drawingapp.data.remote.ImageServerException
import com.cs4530.drawingapp.viewmodel.cloudErrorMessage
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class ImageServerClientTest {

    private lateinit var server: MockWebServer
    private lateinit var client: ImageServerClient

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        client = ImageServerClient(server.url("/").toString())
    }

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun pathsAndUrlsFollowTheImagesLayout() {
        assertEquals("images/uid1/doc1.png", client.pathFor("uid1", "doc1"))
        assertEquals(server.url("/images/uid1/doc1.png").toString(), client.urlFor("images/uid1/doc1.png"))
    }

    @Test
    fun uploadPutsThePngWithTheTokenAndReportsProgress() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(201))
        val png = ByteArray(100_000) { it.toByte() }
        val progress = mutableListOf<Float>()

        client.upload("images/u/d.png", png, idToken = "tok123") { progress += it }

        val request = server.takeRequest()
        assertEquals("PUT", request.method)
        assertEquals("/images/u/d.png", request.path)
        assertEquals("Bearer tok123", request.getHeader("Authorization"))
        assertEquals("image/png", request.getHeader("Content-Type"))
        assertArrayEquals(png, request.body.readByteArray())
        assertTrue(progress.size > 1)
        assertEquals(1f, progress.last(), 0.0001f)
    }

    @Test
    fun downloadReturnsTheBytes() = runBlocking {
        val png = byteArrayOf(1, 2, 3, 4)
        server.enqueue(MockResponse().setBody(Buffer().write(png)))

        assertArrayEquals(png, client.download("images/u/d.png"))
        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals(null, request.getHeader("Authorization"))
    }

    @Test
    fun deletingAMissingImageIsNotAnError() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(404))
        client.delete("images/u/d.png", idToken = "tok")
        assertEquals("DELETE", server.takeRequest().method)
    }

    @Test
    fun serverErrorsBecomeReadableMessages() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(401))
        try {
            client.upload("images/u/d.png", byteArrayOf(1), idToken = "bad")
            fail("expected ImageServerException")
        } catch (e: ImageServerException) {
            assertEquals(401, e.code)
            assertTrue(cloudErrorMessage(e).contains("rejected your sign-in"))
        }
    }
}
