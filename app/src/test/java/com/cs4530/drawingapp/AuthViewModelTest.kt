package com.cs4530.drawingapp

import androidx.credentials.exceptions.GetCredentialCancellationException
import com.cs4530.drawingapp.data.repository.AuthService
import com.cs4530.drawingapp.model.CloudUser
import com.cs4530.drawingapp.viewmodel.AuthViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

/** Stands in for Firebase: records calls and returns whatever the test sets up. */
private class FakeAuthService(initialUser: CloudUser? = null) : AuthService {
    val userFlow = MutableStateFlow(initialUser)
    override val currentUser get() = userFlow

    /** What sign-in calls return; set [failure] to make them throw instead. */
    var result: CloudUser? = AHMED
    var failure: Exception? = null
    /** When set, sign-in calls wait for it, so a test can look at the state mid-request. */
    var gate: CompletableDeferred<Unit>? = null

    val calls = mutableListOf<String>()

    override fun currentUserNow() = userFlow.value

    private suspend fun respond(call: String): CloudUser? {
        calls += call
        gate?.await()
        failure?.let { throw it }
        return result
    }

    override suspend fun signIn(email: String, password: String) = respond("signIn:$email")
    override suspend fun signUp(email: String, password: String) = respond("signUp:$email")
    override suspend fun signInWithGoogle(googleIdToken: String) = respond("google:$googleIdToken")

    override suspend fun sendPasswordReset(email: String) {
        calls += "reset:$email"
        failure?.let { throw it }
    }

    override fun signOut() {
        calls += "signOut"
        userFlow.value = null
    }
}

private val AHMED = CloudUser(uid = "uid-ahmed", email = "ahmed.ali@example.com", displayName = "Ahmed Ali")
private val BOB = CloudUser(uid = "uid-bob", email = "bob@example.com", displayName = "Bob")

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {

    private lateinit var fake: FakeAuthService

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        fake = FakeAuthService()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun vm() = AuthViewModel(fake)

    // Start-up

    @Test
    fun startsSignedOutWithNoErrors() {
        val s = vm().state.value
        assertNull(s.user)
        assertFalse(s.isLoading)
        assertNull(s.error)
        assertNull(s.info)
        assertTrue(s.firebaseConfigured)
    }

    @Test
    fun startsWithTheAlreadySignedInUser() {
        fake = FakeAuthService(initialUser = BOB)
        assertEquals(BOB, vm().state.value.user)
    }

    @Test
    fun followsSignInAndSignOutReportedByFirebase() {
        val vm = vm()
        fake.userFlow.value = BOB
        assertEquals(BOB, vm.state.value.user)
        fake.userFlow.value = null
        assertNull(vm.state.value.user)
    }

    // Sign in

    @Test
    fun signInSuccessSetsTheUser() {
        val vm = vm()
        vm.signIn("ahmed.ali@example.com", "secret1")
        val s = vm.state.value
        assertEquals(AHMED, s.user)
        assertFalse(s.isLoading)
        assertNull(s.error)
        assertEquals(listOf("signIn:ahmed.ali@example.com"), fake.calls)
    }

    @Test
    fun signInWithBlankEmailFailsBeforeCallingFirebase() {
        val vm = vm()
        vm.signIn("", "secret1")
        assertEquals("Enter your email.", vm.state.value.error)
        assertTrue(fake.calls.isEmpty())
    }

    @Test
    fun signInWithInvalidEmailFailsBeforeCallingFirebase() {
        val vm = vm()
        vm.signIn("not-an-email", "secret1")
        assertEquals("That doesn't look like a valid email address.", vm.state.value.error)
        assertTrue(fake.calls.isEmpty())
    }

    @Test
    fun signInWithEmptyPasswordFailsBeforeCallingFirebase() {
        val vm = vm()
        vm.signIn("ahmed.ali@example.com", "")
        assertEquals("Enter your password.", vm.state.value.error)
        assertTrue(fake.calls.isEmpty())
    }

    @Test
    fun signInNetworkFailureShowsConnectionMessage() {
        fake.failure = IOException("offline")
        val vm = vm()
        vm.signIn("ahmed.ali@example.com", "secret1")
        val s = vm.state.value
        assertEquals("No internet connection. Check your network and try again.", s.error)
        assertFalse(s.isLoading)
        assertNull(s.user)
    }

    @Test
    fun signInUnknownFailureShowsItsMessage() {
        fake.failure = IllegalStateException("Something odd")
        val vm = vm()
        vm.signIn("ahmed.ali@example.com", "secret1")
        assertEquals("Something odd", vm.state.value.error)
    }

    @Test
    fun isLoadingWhileSignInIsRunning() {
        val gate = CompletableDeferred<Unit>()
        fake.gate = gate
        val vm = vm()
        vm.signIn("ahmed.ali@example.com", "secret1")
        assertTrue(vm.state.value.isLoading)

        gate.complete(Unit)
        assertFalse(vm.state.value.isLoading)
        assertEquals(AHMED, vm.state.value.user)
    }

    @Test
    fun secondRequestIsIgnoredWhileOneIsRunning() {
        fake.gate = CompletableDeferred()
        val vm = vm()
        vm.signIn("ahmed.ali@example.com", "secret1")
        vm.signIn("ahmed.ali@example.com", "secret1")
        vm.signInWithGoogle { "token" }
        assertEquals(listOf("signIn:ahmed.ali@example.com"), fake.calls)
    }

    @Test
    fun newAttemptClearsThePreviousError() {
        val vm = vm()
        vm.signIn("not-an-email", "secret1")
        assertTrue(vm.state.value.error != null)

        vm.signIn("ahmed.ali@example.com", "secret1")
        assertNull(vm.state.value.error)
        assertEquals(AHMED, vm.state.value.user)
    }

    @Test
    fun nullUserFromFirebaseKeepsTheCurrentUser() {
        fake = FakeAuthService(initialUser = BOB)
        fake.result = null
        val vm = vm()
        vm.signIn("ahmed.ali@example.com", "secret1")
        assertEquals(BOB, vm.state.value.user)
        assertFalse(vm.state.value.isLoading)
    }

    // Sign up

    @Test
    fun signUpSuccessSetsTheUser() {
        val vm = vm()
        vm.signUp("ahmed.ali@example.com", "secret1", "secret1")
        assertEquals(AHMED, vm.state.value.user)
        assertEquals(listOf("signUp:ahmed.ali@example.com"), fake.calls)
    }

    @Test
    fun signUpWithShortPasswordFailsBeforeCallingFirebase() {
        val vm = vm()
        vm.signUp("ahmed.ali@example.com", "abc", "abc")
        assertEquals("Password must be at least 6 characters.", vm.state.value.error)
        assertTrue(fake.calls.isEmpty())
    }

    @Test
    fun signUpWithMismatchedPasswordsFailsBeforeCallingFirebase() {
        val vm = vm()
        vm.signUp("ahmed.ali@example.com", "secret1", "secret2")
        assertEquals("Passwords don't match.", vm.state.value.error)
        assertTrue(fake.calls.isEmpty())
    }

    // Sign out and clearing messages

    @Test
    fun signOutClearsTheUserAndMessages() {
        fake = FakeAuthService(initialUser = AHMED)
        val vm = vm()
        vm.sendPasswordReset("bad")
        vm.signOut()
        val s = vm.state.value
        assertNull(s.user)
        assertNull(s.error)
        assertNull(s.info)
        assertEquals(listOf("signOut"), fake.calls)
    }

    @Test
    fun clearErrorClearsErrorAndInfo() {
        val vm = vm()
        vm.signIn("", "")
        vm.clearError()
        assertNull(vm.state.value.error)

        vm.sendPasswordReset("ahmed.ali@example.com")
        vm.clearError()
        assertNull(vm.state.value.info)
    }

    // Password reset

    @Test
    fun passwordResetSendsEmailAndShowsInfo() {
        val vm = vm()
        vm.sendPasswordReset("  ahmed.ali@example.com ")
        val s = vm.state.value
        assertEquals("If an account exists for ahmed.ali@example.com, a reset link is on its way.", s.info)
        assertNull(s.error)
        assertFalse(s.isLoading)
        assertEquals(listOf("reset:  ahmed.ali@example.com "), fake.calls)
    }

    @Test
    fun passwordResetWithInvalidEmailAsksForEmail() {
        val vm = vm()
        vm.sendPasswordReset("")
        assertEquals("Enter your email above, then tap Forgot password.", vm.state.value.error)
        assertNull(vm.state.value.info)
        assertTrue(fake.calls.isEmpty())
    }

    @Test
    fun passwordResetFailureShowsErrorNotInfo() {
        fake.failure = IOException("offline")
        val vm = vm()
        vm.sendPasswordReset("ahmed.ali@example.com")
        assertEquals("No internet connection. Check your network and try again.", vm.state.value.error)
        assertNull(vm.state.value.info)
    }

    // Google sign-in

    @Test
    fun googleSignInPassesTheTokenAndSetsTheUser() {
        fake.result = BOB
        val vm = vm()
        vm.signInWithGoogle { "google-token" }
        assertEquals(BOB, vm.state.value.user)
        assertEquals(listOf("google:google-token"), fake.calls)
    }

    @Test
    fun closingTheGooglePickerIsNotAnError() {
        val vm = vm()
        vm.signInWithGoogle { throw GetCredentialCancellationException() }
        val s = vm.state.value
        assertNull(s.error)
        assertFalse(s.isLoading)
        assertNull(s.user)
        assertTrue(fake.calls.isEmpty())
    }

    // No Firebase config in this build

    @Test
    fun withoutFirebaseSignInExplainsWhy() {
        val vm = AuthViewModel(null)
        assertFalse(vm.state.value.firebaseConfigured)
        vm.signIn("ahmed.ali@example.com", "secret1")
        assertEquals("Firebase is not configured for this build.", vm.state.value.error)
        vm.signUp("ahmed.ali@example.com", "secret1", "secret1")
        assertEquals("Firebase is not configured for this build.", vm.state.value.error)
    }

    @Test
    fun withoutFirebaseOtherActionsDoNothing() {
        val vm = AuthViewModel(null)
        vm.sendPasswordReset("ahmed.ali@example.com")
        vm.signInWithGoogle { "token" }
        vm.signOut()
        val s = vm.state.value
        assertNull(s.user)
        assertNull(s.error)
        assertNull(s.info)
        assertFalse(s.isLoading)
    }
}
