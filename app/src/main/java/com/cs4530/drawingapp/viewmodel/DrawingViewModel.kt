package com.cs4530.drawingapp.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cs4530.drawingapp.data.local.DrawingEntity
import com.cs4530.drawingapp.data.local.StrokeConverter
import com.cs4530.drawingapp.data.repository.DrawingRepository
import com.cs4530.drawingapp.model.AnalysisResult
import com.cs4530.drawingapp.model.DrawingUiState
import com.cs4530.drawingapp.model.MissingApiKeyException
import com.cs4530.drawingapp.model.PenSettings
import com.cs4530.drawingapp.model.PenShape
import com.cs4530.drawingapp.model.PenStroke
import com.cs4530.drawingapp.model.VisionApiException
import com.cs4530.drawingapp.util.DrawingRenderer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class DrawingViewModel(application: Application = Application()) : AndroidViewModel(application) {

    val repository: DrawingRepository by lazy {
        DrawingRepository.getInstance(application)
    }

    /** The signed-in account (null = none); the gallery only lists that account's drawings. */
    private val ownerUid = MutableStateFlow<String?>(null)

    fun setOwner(uid: String?) {
        if (ownerUid.value == uid) return
        ownerUid.value = uid
        // Don't leave the previous account's drawing open in the canvas.
        newDrawing()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val allDrawings: StateFlow<List<DrawingEntity>> by lazy {
        ownerUid.flatMapLatest { repository.drawingsFor(it) }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )
    }

    private val _state = MutableStateFlow(DrawingUiState())
    val state: StateFlow<DrawingUiState> = _state.asStateFlow()

    private val _currentDrawingId = MutableStateFlow<Long?>(null)
    val currentDrawingId: StateFlow<Long?> = _currentDrawingId.asStateFlow()

    private val _currentTitle = MutableStateFlow("Untitled Drawing")
    val currentTitle: StateFlow<String> = _currentTitle.asStateFlow()

    fun setTitle(title: String) {
        _currentTitle.value = title
    }

    fun loadDrawing(id: Long) {
        if (id <= 0) {
            newDrawing()
            return
        }
        viewModelScope.launch {
            val entity = repository.getDrawingById(id)
            if (entity != null) {
                _currentDrawingId.value = entity.id
                _currentTitle.value = entity.title
                val loadedStrokes = StrokeConverter.fromJson(entity.strokesJson)
                val background = repository.loadBackground(entity)
                _state.update {
                    it.copy(
                        strokes = loadedStrokes,
                        currentStroke = null,
                        redoStack = emptyList(),
                        backgroundImage = background
                    ).withoutAnalysis()
                }
            } else {
                newDrawing()
            }
        }
    }

    fun newDrawing() {
        _currentDrawingId.value = null
        _currentTitle.value = "Untitled Drawing"
        _state.update {
            it.copy(strokes = emptyList(), currentStroke = null, redoStack = emptyList(), backgroundImage = null)
                .withoutAnalysis()
        }
    }

    /** Starts a new drawing on top of an image, e.g. one imported from the cloud gallery. */
    fun newDrawingFromImage(image: Bitmap, title: String) {
        newDrawing()
        _currentTitle.value = title
        _state.update { it.copy(backgroundImage = image) }
    }

    /** Saves locally (strokes, background and a PNG preview), then reports the drawing's id. */
    fun saveCurrentDrawing(previewBitmap: Bitmap? = null, onSaved: (Long) -> Unit = {}) {
        val title = _currentTitle.value.ifBlank { "Untitled Drawing" }
        val id = _currentDrawingId.value ?: 0L
        val strokes = _state.value.strokes
        val background = _state.value.backgroundImage
        val preview = previewBitmap ?: renderCurrentDrawing()

        viewModelScope.launch {
            val newId = repository.saveDrawing(
                id = id,
                title = title,
                strokes = strokes,
                previewBitmap = preview,
                backgroundImage = background,
                ownerUid = ownerUid.value
            )
            _currentDrawingId.value = newId
            onSaved(newId)
        }
    }

    /** The canvas as an image, at the size it has on screen. */
    fun renderCurrentDrawing(): Bitmap {
        val s = _state.value
        return DrawingRenderer.render(
            s.strokes,
            s.backgroundImage,
            canvasWidth.takeIf { it > 0 } ?: 1024,
            canvasHeight.takeIf { it > 0 } ?: 1024
        )
    }

    fun deleteDrawing(id: Long) {
        viewModelScope.launch {
            repository.deleteDrawing(id)
            if (_currentDrawingId.value == id) {
                newDrawing()
            }
        }
    }

    fun startStroke(point: Offset) = _state.update {
        it.copy(currentStroke = PenStroke(listOf(point), it.pen))
    }

    fun addPoint(point: Offset) = _state.update { s ->
        val current = s.currentStroke ?: return@update s
        s.copy(currentStroke = current.copy(points = current.points + point))
    }

    fun endStroke() = _state.update { s ->
        val current = s.currentStroke ?: return@update s
        s.copy(strokes = s.strokes + current, currentStroke = null, redoStack = emptyList())
    }

    fun setColor(color: Color) = _state.update { it.copy(pen = it.pen.copy(color = color)) }

    fun setSize(size: Float) = _state.update {
        it.copy(pen = it.pen.copy(size = size.coerceIn(PenSettings.MIN_SIZE, PenSettings.MAX_SIZE)))
    }

    fun setShape(shape: PenShape) = _state.update { it.copy(pen = it.pen.copy(shape = shape)) }

    fun undo() = _state.update { s ->
        if (s.strokes.isEmpty()) s
        else s.copy(strokes = s.strokes.dropLast(1), redoStack = s.redoStack + s.strokes.last())
    }

    fun redo() = _state.update { s ->
        if (s.redoStack.isEmpty()) s
        else s.copy(strokes = s.strokes + s.redoStack.last(), redoStack = s.redoStack.dropLast(1))
    }

    fun clear() = _state.update {
        it.copy(strokes = emptyList(), currentStroke = null, redoStack = emptyList(), backgroundImage = null)
            .withoutAnalysis()
    }

    fun importImageFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                val inputStream = context.contentResolver.openInputStream(uri)
                val bitmap = BitmapFactory.decodeStream(inputStream)
                inputStream?.close()
                if (bitmap != null) {
                    _state.update { it.copy(backgroundImage = bitmap).withoutAnalysis() }
                    runAnalysis(bitmap) { repository.analyzeImage(bitmap) }
                } else {
                    _state.update { it.copy(analysisError = "Could not read the selected image.") }
                }
            } catch (e: Exception) {
                _state.update { it.copy(analysisError = "Could not import the image: ${e.localizedMessage}") }
            }
        }
    }

    fun shareDrawing(context: Context) {
        val id = _currentDrawingId.value
        val title = _currentTitle.value.ifBlank { "Drawing" }

        viewModelScope.launch {
            val fileName = if (id != null && id > 0) {
                repository.getDrawingById(id)?.imageFileName ?: "shared_drawing.png"
            } else {
                "shared_drawing.png"
            }

            val file = repository.getDrawingFile(fileName)
            if (!file.exists()) {
                repository.saveDrawing(
                    id = id ?: 0L,
                    title = title,
                    strokes = _state.value.strokes,
                    previewBitmap = renderCurrentDrawing(),
                    backgroundImage = _state.value.backgroundImage,
                    ownerUid = ownerUid.value
                )
            }

            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(shareIntent, "Share Drawing")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        }
    }


    fun dismissAnalysisError() {
        _state.update { it.copy(analysisError = null) }
    }


    fun clearAnalysis() {
        _state.update { it.withoutAnalysis() }
    }

    /** The canvas reports its size so the analyzed image matches what's on screen. */
    fun setCanvasSize(width: Int, height: Int) {
        canvasWidth = width
        canvasHeight = height
    }

    /** Analyzes exactly what's on the canvas: the background image plus all strokes. */
    fun analyzeCurrentDrawing() {
        if (_state.value.isAnalyzing) return
        val bitmap = try {
            renderCurrentDrawing()
        } catch (e: Exception) {
            _state.update { it.copy(analysisError = "Could not capture the drawing.") }
            return
        }
        runAnalysis(bitmap) { repository.analyzeImage(bitmap) }
    }


    internal fun runAnalysis(image: Bitmap?, analyze: suspend () -> AnalysisResult) {
        _state.update {
            it.copy(isAnalyzing = true, analysisError = null, analysisResult = null, analyzedImage = image)
        }
        viewModelScope.launch {
            try {
                val result = analyze()
                _state.update { it.copy(isAnalyzing = false, analysisResult = result) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(isAnalyzing = false, analysisError = analysisErrorMessage(e)) }
            }
        }
    }

    private var canvasWidth = 0
    private var canvasHeight = 0
}

private fun DrawingUiState.withoutAnalysis() = copy(
    isAnalyzing = false,
    analyzedImage = null,
    analysisResult = null,
    analysisError = null
)

/** Turns any analysis failure into a message that makes sense to the user. */
internal fun analysisErrorMessage(e: Throwable): String = when (e) {
    is MissingApiKeyException, is VisionApiException -> e.message ?: "The Vision API reported an error."
    is UnknownHostException -> "No internet connection. Check your network and try again."
    is SocketTimeoutException -> "The Vision API took too long to respond. Try again."
    is IOException -> "Network error: ${e.localizedMessage ?: "could not reach the Vision API"}"
    else -> "Failed to analyze image: ${e.localizedMessage ?: e.javaClass.simpleName}"
}
