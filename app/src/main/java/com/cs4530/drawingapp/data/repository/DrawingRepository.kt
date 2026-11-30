package com.cs4530.drawingapp.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.cs4530.drawingapp.BuildConfig
import com.cs4530.drawingapp.data.local.DrawingDao
import com.cs4530.drawingapp.data.local.DrawingDatabase
import com.cs4530.drawingapp.data.local.DrawingEntity
import com.cs4530.drawingapp.data.local.StrokeConverter
import com.cs4530.drawingapp.data.remote.VisionApiService
import com.cs4530.drawingapp.model.AnalysisResult
import com.cs4530.drawingapp.model.PenStroke
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

class DrawingRepository private constructor(
    private val dao: DrawingDao,
    private val appContext: Context
) {

    val allDrawings: Flow<List<DrawingEntity>> = dao.getAllDrawings()

    /** The drawings [ownerUid] made on this device (null = made without an account). */
    fun drawingsFor(ownerUid: String?): Flow<List<DrawingEntity>> = dao.getDrawingsFor(ownerUid)

    suspend fun getDrawingById(id: Long): DrawingEntity? = withContext(Dispatchers.IO) {
        dao.getDrawingById(id)
    }

    suspend fun saveDrawing(
        id: Long = 0,
        title: String,
        strokes: List<PenStroke>,
        previewBitmap: Bitmap? = null,
        backgroundImage: Bitmap? = null,
        ownerUid: String? = null
    ): Long = withContext(Dispatchers.IO) {
        val existing = if (id > 0) dao.getDrawingById(id) else null
        val fileName = existing?.imageFileName ?: "drawing_${System.currentTimeMillis()}.png"

        if (previewBitmap != null) {
            saveBitmapToStorage(fileName, previewBitmap)
        }
        // The background (an imported or cloud image) is kept beside the preview so it reloads too.
        if (backgroundImage != null) {
            saveBitmapToStorage(backgroundFileName(fileName), backgroundImage)
        } else {
            deleteFileFromStorage(backgroundFileName(fileName))
        }

        val strokesJson = StrokeConverter.toJson(strokes)
        val now = System.currentTimeMillis()
        val entity = DrawingEntity(
            id = id,
            title = title,
            // REPLACE rewrites the whole row, so carry over what this save doesn't change.
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            imageFileName = fileName,
            strokesJson = strokesJson,
            cloudDocId = existing?.cloudDocId,
            cloudOwnerId = existing?.cloudOwnerId,
            // A drawing keeps the account that created it.
            ownerUid = if (existing != null) existing.ownerUid else ownerUid
        )

        dao.insertDrawing(entity)
    }

    suspend fun deleteDrawing(id: Long) = withContext(Dispatchers.IO) {
        val drawing = dao.getDrawingById(id)
        if (drawing != null) {
            deleteFileFromStorage(drawing.imageFileName)
            deleteFileFromStorage(backgroundFileName(drawing.imageFileName))
            dao.deleteDrawingById(id)
        }
    }

    suspend fun setCloudLink(id: Long, cloudDocId: String?, cloudOwnerId: String?) = withContext(Dispatchers.IO) {
        dao.setCloudLink(id, cloudDocId, cloudOwnerId)
    }

    /** Called when a backup is deleted from the cloud, so local copies stop showing as backed up. */
    suspend fun clearCloudLink(cloudDocId: String) = withContext(Dispatchers.IO) {
        dao.clearCloudLink(cloudDocId)
    }

    private fun saveBitmapToStorage(fileName: String, bitmap: Bitmap) {
        val file = File(appContext.filesDir, fileName)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }

    private fun deleteFileFromStorage(fileName: String) {
        val file = File(appContext.filesDir, fileName)
        if (file.exists()) {
            file.delete()
        }
    }

    suspend fun loadBackground(entity: DrawingEntity): Bitmap? = withContext(Dispatchers.IO) {
        val file = File(appContext.filesDir, backgroundFileName(entity.imageFileName))
        if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
    }

    private fun backgroundFileName(fileName: String) = fileName.removeSuffix(".png") + "_bg.png"

    fun getDrawingFile(fileName: String): File {
        return File(appContext.filesDir, fileName)
    }

    private val visionRepository: VisionRepository by lazy {
        VisionRepository(VisionApiService.create(), BuildConfig.VISION_API_KEY)
    }

    /** Downscales and JPEG-encodes [bitmap], then sends it to the Vision API. */
    suspend fun analyzeImage(bitmap: Bitmap): AnalysisResult = withContext(Dispatchers.IO) {
        val scaled = scaleDown(bitmap, MAX_UPLOAD_DIMENSION)
        val outputStream = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 90, outputStream)
        val base64String = Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
        visionRepository.analyze(base64String)
    }

    /** Keeps uploads small; boxes come back normalized, so scaling doesn't affect them. */
    private fun scaleDown(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val largest = maxOf(bitmap.width, bitmap.height)
        if (largest <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / largest
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * ratio).toInt().coerceAtLeast(1),
            (bitmap.height * ratio).toInt().coerceAtLeast(1),
            true
        )
    }

    companion object {
        private const val MAX_UPLOAD_DIMENSION = 1600

        @Volatile
        private var INSTANCE: DrawingRepository? = null

        fun getInstance(context: Context): DrawingRepository {
            return INSTANCE ?: synchronized(this) {
                val db = DrawingDatabase.getDatabase(context.applicationContext)
                val instance = DrawingRepository(db.drawingDao(), context.applicationContext)
                INSTANCE = instance
                instance
            }
        }
    }
}
