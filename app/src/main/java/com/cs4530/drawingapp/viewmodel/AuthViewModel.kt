package com.cs4530.drawingapp.viewmodel

import android.content.Context
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cs4530.drawingapp.data.repository.AuthService
import com.cs4530.drawingapp.data.repository.FirebaseServices
import com.cs4530.drawingapp.model.CloudUser
import com.cs4530.drawingapp.model.isValidEmail
import com.cs4530.drawingapp.model.validateCredentials
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val user: CloudUser? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    /** Non-error feedback, e.g. that a password reset email was sent. */
    val info: String? = null,
    val firebaseConfigured: Boolean = true
)

/** [repository] is null when the build has no Firebase config (no google-services.json). */
class AuthViewModel(private val repository: AuthService?) : ViewModel() {

    private val _state = MutableStateFlow(
        AuthUiState(user = repository?.currentUserNow(), firebaseConfigured = repository != null)
    )
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    init {
        repository?.let { repo ->
            viewModelScope.launch {
                repo.currentUser.collect { user -> _state.update { it.copy(user = user) } }
            }
        }
    }

    fun signIn(email: String, password: String) =
        submit(email, password, isSignUp = false) { repository!!.signIn(email, password) }

    fun signUp(email: String, password: String, confirmPassword: String) =
        submit(email, password, isSignUp = true, confirmPassword) { repository!!.signUp(email, password) }

    fun signOut() {
        repository?.signOut()
        _state.update { it.copy(user = null, error = null, info = null) }
    }

    fun clearError() = _state.update { it.copy(error = null, info = null) }

    fun sendPasswordReset(email: String) {
        val repo = repository ?: return
        if (!isValidEmail(email)) {
            _state.update { it.copy(error = "Enter your email above, then tap Forgot password.", info = null) }
            return
        }
        launchAuth {
            repo.sendPasswordReset(email)
            // Firebase reports success even for unknown emails, so the message doesn't promise an account exists.
            _state.update { it.copy(info = "If an account exists for ${email.trim()}, a reset link is on its way.") }
            null
        }
    }

    private fun submit(
        email: String,
        password: String,
        isSignUp: Boolean,
        confirmPassword: String = password,
        action: suspend () -> CloudUser?
    ) {
        if (repository == null) {
            _state.update { it.copy(error = "Firebase is not configured for this build.") }
            return
        }
        validateCredentials(email, password, isSignUp, confirmPassword)?.let { message ->
            _state.update { it.copy(error = message) }
            return
        }
        launchAuth(action)
    }

    /** [requestGoogleIdToken] comes from the screen because the account picker needs an Activity. */
    fun signInWithGoogle(requestGoogleIdToken: suspend () -> String) {
        val repo = repository ?: return
        launchAuth { repo.signInWithGoogle(requestGoogleIdToken()) }
    }

    private fun launchAuth(action: suspend () -> CloudUser?) {
        if (_state.value.isLoading) return
        _state.update { it.copy(isLoading = true, error = null, info = null) }
        viewModelScope.launch {
            try {
                val user = action()
                _state.update { it.copy(isLoading = false, user = user ?: it.user) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: GetCredentialCancellationException) {
                // User closed the account picker: not an error.
                _state.update { it.copy(isLoading = false) }
            } catch (e: Exception) {
                _state.update { it.copy(isLoading = false, error = authErrorMessage(e)) }
            }
        }
    }

    companion object {
        /** The app's real instance: Firebase sign-in if this build has Firebase config, else none. */
        fun create(context: Context) =
            AuthViewModel(if (FirebaseServices.isConfigured(context)) FirebaseServices.authRepository else null)
    }
}
