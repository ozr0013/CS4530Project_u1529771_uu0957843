package com.cs4530.drawingapp.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cs4530.drawingapp.data.local.StrokeConverter
import com.cs4530.drawingapp.data.repository.AuthRepository
import com.cs4530.drawingapp.data.repository.CloudList
import com.cs4530.drawingapp.data.repository.CloudRepository
import com.cs4530.drawingapp.data.repository.DrawingRepository
import com.cs4530.drawingapp.data.repository.FirebaseServices
import com.cs4530.drawingapp.model.CloudDrawing
import com.cs4530.drawingapp.model.CloudUser
import com.cs4530.drawingapp.model.SharedDrawing
import com.cs4530.drawingapp.model.validateShareRecipient
import com.cs4530.drawingapp.util.DrawingRenderer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** A cloud operation in progress, shown as a progress bar. [progress] is null when indeterminate. */
data class CloudOperation(val label: String, val progress: Float? = null)

data class CloudUiState(
    val user: CloudUser? = null,
    val myDrawings: List<CloudDrawing> = emptyList(),
    val sharedByMe: List<SharedDrawing> = emptyList(),
    val sharedWithMe: List<SharedDrawing> = emptyList(),
    val isLoading: Boolean = false,
    val isOffline: Boolean = false,
    val loadError: String? = null,
    val operation: CloudOperation? = null
)

/**
 * Cloud backup and sharing. Holds the three live lists (my drawings, shared by me, shared with me)
 * for the signed-in user and runs uploads, shares and imports, reporting results as [messages].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CloudViewModel(application: Application) : AndroidViewModel(application) {

    private val configured = FirebaseServices.isConfigured(application)
    private val auth: AuthRepository? = if (configured) FirebaseServices.authRepository else null
    private val cloud: CloudRepository? = if (configured) FirebaseServices.cloudRepository else null
    private val drawings: DrawingRepository by lazy { DrawingRepository.getInstance(application) }

    private val _state = MutableStateFlow(CloudUiState())
    val state: StateFlow<CloudUiState> = _state.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    /** One-off feedback ("Backed up", "Shared with …", errors), shown as toasts. */
    val messages: Flow<String> = _messages.receiveAsFlow()

    private val reloads = MutableStateFlow(0)
    private var offlineJob: Job? = null
    private val operationLock = Mutex()

    init {
        if (auth != null && cloud != null) {
            viewModelScope.launch {
                auth.currentUser.distinctUntilChanged()
                    .combine(reloads) { user, _ -> user }
                    .flatMapLatest { user -> if (user == null) flowOf(null) else observe(user, cloud) }
                    .collect { snapshot ->
                        if (snapshot == null) {
                            setOffline(false)
                            _state.value = CloudUiState()
                        } else {
                            _state.update(snapshot.apply)
                            setOffline(snapshot.fromCache)
                        }
                    }
            }
        }
    }

    /** One emission of the combined listeners: how to update the state, and whether it was cached. */
    private class Snapshot(val apply: CloudUiState.() -> CloudUiState, val fromCache: Boolean)

    private fun observe(user: CloudUser, cloud: CloudRepository): Flow<Snapshot> {
        _state.update { it.copy(user = user, isLoading = true, loadError = null) }
        return combine(
            cloud.myDrawings(user.uid),
            cloud.sharedByMe(user.uid),
            cloud.sharedWithMe(user.email)
        ) { mine: CloudList<CloudDrawing>, byMe: CloudList<SharedDrawing>, withMe: CloudList<SharedDrawing> ->
            Snapshot(
                apply = {
                    copy(
                        user = user,
                        myDrawings = mine.items.sortedByDescending { it.timestamp },
                        sharedByMe = byMe.items.sortedByDescending { it.timestamp },
                        sharedWithMe = withMe.items.sortedByDescending { it.timestamp },
                        isLoading = false,
                        loadError = null
                    )
                },
                fromCache = mine.fromCache || byMe.fromCache || withMe.fromCache
            )
        }.catch { e ->
            emit(Snapshot(apply = { copy(user = user, isLoading = false, loadError = cloudErrorMessage(e)) }, fromCache = false))
        }
    }

    /** Firestore briefly serves cached data even when online; only call it offline if that lasts. */
    private fun setOffline(cached: Boolean) {
        offlineJob?.cancel()
        if (!cached) {
            _state.update { it.copy(isOffline = false) }
            return
        }
        offlineJob = viewModelScope.launch {
            delay(3_000)
            _state.update { it.copy(isOffline = true) }
        }
    }

    /** Thumbnail URL on this device's configured image server. */
    fun imageUrl(storagePath: String): String = cloud?.imageUrl(storagePath).orEmpty()

    fun retryLoad() {
        reloads.value++
    }

    /** Uploads a saved local drawing (its preview PNG) and remembers the backup on the local row. */
    fun backupLocalDrawing(localId: Long) {
        val user = _state.value.user ?: return
        val cloud = cloud ?: return
        launchOperation("Backing up to the cloud…") {
            val entity = drawings.getDrawingById(localId) ?: return@launchOperation
            val png = withContext(Dispatchers.IO) {
                val file = drawings.getDrawingFile(entity.imageFileName)
                if (file.exists()) file.readBytes()
                else DrawingRenderer.toPng(DrawingRenderer.renderToFit(StrokeConverter.fromJson(entity.strokesJson)))
            }
            // A backup made by another account on this device isn't ours to overwrite.
            val existingDocId = entity.cloudDocId?.takeIf { entity.cloudOwnerId == user.uid }
            val uploaded = cloud.uploadDrawing(user, existingDocId, entity.title, png) { progress ->
                _state.update { it.copy(operation = it.operation?.copy(progress = progress)) }
            }
            drawings.setCloudLink(localId, uploaded.id, user.uid)
            _messages.send("“${entity.title}” backed up to the cloud")
        }
    }

    /** Shares [drawing] with [receiverEmail]. Returns a validation error immediately, else null. */
    fun share(drawing: CloudDrawing, receiverEmail: String): String? {
        val user = _state.value.user ?: return "Sign in to share drawings."
        validateShareRecipient(receiverEmail, user.email, drawing.sharedWith)?.let { return it }
        val cloud = cloud ?: return "Firebase is not configured for this build."
        launchOperation("Sharing…") {
            cloud.shareDrawing(user, drawing, receiverEmail)
            _messages.send("Shared “${drawing.title}” with ${receiverEmail.trim()}")
        }
        return null
    }

    fun unshare(drawingDocId: String, receiverEmail: String) {
        val cloud = cloud ?: return
        launchOperation("Unsharing…") {
            cloud.unshare(drawingDocId, receiverEmail)
            _messages.send("Stopped sharing with $receiverEmail")
        }
    }

    fun deleteCloudDrawing(drawing: CloudDrawing) {
        val user = _state.value.user ?: return
        val cloud = cloud ?: return
        launchOperation("Deleting from the cloud…") {
            cloud.deleteDrawing(user, drawing)
            drawings.clearCloudLink(drawing.id)
            _messages.send("“${drawing.title}” deleted from the cloud")
        }
    }

    /** Downloads an image (own or shared) and hands it to [onReady] to open in the canvas. */
    fun importToCanvas(title: String, storagePath: String, onReady: (Bitmap, String) -> Unit) {
        val cloud = cloud ?: return
        launchOperation("Downloading “$title”…") {
            val bytes = cloud.downloadImage(storagePath)
            val bitmap = withContext(Dispatchers.Default) { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }
            if (bitmap == null) _messages.send("That image couldn't be opened.")
            else onReady(bitmap, title)
        }
    }

    /** Runs cloud operations one at a time (a save's backup waits for a running share, etc.). */
    private fun launchOperation(label: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            operationLock.withLock {
                _state.update { it.copy(operation = CloudOperation(label)) }
                try {
                    block()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _messages.send(cloudErrorMessage(e))
                } finally {
                    _state.update { it.copy(operation = null) }
                }
            }
        }
    }
}
