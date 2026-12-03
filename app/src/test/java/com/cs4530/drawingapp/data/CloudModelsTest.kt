package com.cs4530.drawingapp.data

import com.cs4530.drawingapp.model.CloudDrawing
import com.cs4530.drawingapp.model.CloudUser
import com.cs4530.drawingapp.model.SharedDrawing
import com.cs4530.drawingapp.model.isValidEmail
import com.cs4530.drawingapp.model.matchesSearch
import com.cs4530.drawingapp.model.normalizeEmail
import com.cs4530.drawingapp.model.validateCredentials
import com.cs4530.drawingapp.model.validateShareRecipient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudModelsTest {

    private val drawing = CloudDrawing(
        id = "doc1",
        userId = "uid-1",
        ownerEmail = "owner@example.com",
        title = "Sunset",
        imageUrl = "https://example.com/img.png",
        storagePath = "drawings/uid-1/doc1.png",
        timestamp = 1_700_000_000_000L,
        imageVersion = 1_700_000_000_500L
    )

    @Test
    fun cloudDrawingRoundTripsThroughFirestoreMap() {
        val map: Map<String, Any?> = drawing.toMap() + (CloudDrawing.FIELD_SHARED_WITH to listOf("a@b.com"))
        val parsed = CloudDrawing.fromMap("doc1", map)
        assertEquals(drawing.copy(sharedWith = listOf("a@b.com")), parsed)
        assertTrue(parsed!!.isShared)
    }

    @Test
    fun cloudDrawingToMapLeavesSharedWithOut() {
        // A re-upload merges into the document, so it must not reset the recipient list.
        assertFalse(drawing.toMap().containsKey(CloudDrawing.FIELD_SHARED_WITH))
    }

    @Test
    fun cloudDrawingAcceptsFirestoreNumberTypesAndDefaults() {
        val parsed = CloudDrawing.fromMap(
            "doc2",
            mapOf(
                "userId" to "u",
                "imageUrl" to "https://x/y.png",
                "timestamp" to 42, // Int instead of Long
                "title" to "  "
            )
        )
        assertNotNull(parsed)
        assertEquals(42L, parsed!!.timestamp)
        assertEquals(42L, parsed.imageVersion)
        assertEquals("Untitled Drawing", parsed.title)
        assertTrue(parsed.sharedWith.isEmpty())
        assertFalse(parsed.isShared)
    }

    @Test
    fun cloudDrawingWithoutRequiredFieldsIsSkipped() {
        assertNull(CloudDrawing.fromMap("x", null))
        assertNull(CloudDrawing.fromMap("x", mapOf("userId" to "u")))
        assertNull(CloudDrawing.fromMap("x", mapOf("imageUrl" to "https://x")))
    }

    @Test
    fun sharedDrawingRoundTripsThroughFirestoreMap() {
        val share = SharedDrawing(
            id = SharedDrawing.documentId("doc1", "friend@example.com"),
            drawingDocId = "doc1",
            title = "Sunset",
            imageUrl = drawing.imageUrl,
            storagePath = drawing.storagePath,
            senderId = "uid-1",
            senderEmail = "owner@example.com",
            receiverEmail = "friend@example.com",
            timestamp = 5L,
            imageVersion = 6L
        )
        assertEquals(share, SharedDrawing.fromMap(share.id, share.toMap()))
    }

    @Test
    fun sharedDrawingWithoutReceiverIsSkipped() {
        assertNull(SharedDrawing.fromMap("x", mapOf("imageUrl" to "u", "senderId" to "s")))
    }

    @Test
    fun shareDocumentIdIsStablePerDrawingAndRecipient() {
        assertEquals("doc1_friend@example.com", SharedDrawing.documentId("doc1", "  Friend@Example.COM "))
        assertEquals(
            SharedDrawing.documentId("doc1", "friend@example.com"),
            SharedDrawing.documentId("doc1", "FRIEND@example.com")
        )
        assertFalse(SharedDrawing.documentId("doc1", "a/b@example.com").contains('/'))
    }

    @Test
    fun emailsAreNormalizedAndValidated() {
        assertEquals("me@example.com", normalizeEmail("  Me@Example.com "))
        assertTrue(isValidEmail("me@example.com"))
        assertFalse(isValidEmail("me@example"))
        assertFalse(isValidEmail("not an email"))
        assertFalse(isValidEmail(""))
    }

    @Test
    fun credentialValidation() {
        assertEquals("Enter your email.", validateCredentials("", "secret1", isSignUp = false))
        assertNotNull(validateCredentials("bad", "secret1", isSignUp = false))
        assertEquals("Enter your password.", validateCredentials("me@example.com", "", isSignUp = false))
        // Short passwords are only rejected locally on sign up; Firebase handles sign in.
        assertNull(validateCredentials("me@example.com", "abc", isSignUp = false))
        assertNotNull(validateCredentials("me@example.com", "abc", isSignUp = true, confirmPassword = "abc"))
        assertEquals(
            "Passwords don't match.",
            validateCredentials("me@example.com", "secret1", isSignUp = true, confirmPassword = "secret2")
        )
        assertNull(validateCredentials("me@example.com", "secret1", isSignUp = true, confirmPassword = "secret1"))
    }

    @Test
    fun shareRecipientValidation() {
        val owner = "owner@example.com"
        assertNotNull(validateShareRecipient("", owner, emptyList()))
        assertNotNull(validateShareRecipient("nope", owner, emptyList()))
        assertEquals("You can't share a drawing with yourself.", validateShareRecipient(" OWNER@example.com", owner, emptyList()))
        assertEquals(
            "Already shared with friend@example.com.",
            validateShareRecipient("Friend@Example.com", owner, listOf("friend@example.com"))
        )
        assertNull(validateShareRecipient("friend@example.com", owner, listOf("other@example.com")))
    }

    @Test
    fun userLabelPrefersDisplayNameAndFallsBackToEmail() {
        assertEquals("Ada Lovelace", CloudUser("u", "ada@example.com", "Ada Lovelace").label)
        assertEquals("ada@example.com", CloudUser("u", "ada@example.com").label)
        assertEquals("ada@example.com", CloudUser("u", "ada@example.com", "  ").label)
    }

    @Test
    fun searchMatchesAnyFieldIgnoringCaseAndSpaces() {
        assertTrue(matchesSearch("", "Sunset"))
        assertTrue(matchesSearch("  ", "Sunset"))
        assertTrue(matchesSearch("sun", "Sunset"))
        assertTrue(matchesSearch(" SET ", "Sunset"))
        assertTrue(matchesSearch("omar", "Sunset", "omar@example.com"))
        assertFalse(matchesSearch("moon", "Sunset", "omar@example.com"))
    }

    @Test
    fun sharedDrawingKeepsSenderNameAndFallsBackToEmail() {
        val share = SharedDrawing(
            id = SharedDrawing.documentId("doc1", "friend@example.com"),
            drawingDocId = "doc1",
            title = "Sunset",
            imageUrl = "https://example.com/img.png",
            storagePath = "images/uid-1/doc1.png",
            senderId = "uid-1",
            senderEmail = "owner@example.com",
            receiverEmail = "friend@example.com",
            timestamp = 1L,
            imageVersion = 1L,
            senderName = "Ada Lovelace"
        )
        assertEquals(share, SharedDrawing.fromMap(share.id, share.toMap()))
        assertEquals("Ada Lovelace", share.senderLabel)

        // Email + password senders (and shares made before names were stored) have no name.
        val noName = share.copy(senderName = null)
        assertFalse(noName.toMap().containsKey(SharedDrawing.FIELD_SENDER_NAME))
        assertEquals("owner@example.com", noName.senderLabel)
        assertEquals("owner@example.com", share.copy(senderName = " ").senderLabel)
    }
}
