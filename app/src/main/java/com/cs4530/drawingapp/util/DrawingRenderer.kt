package com.cs4530.drawingapp.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import androidx.compose.ui.graphics.Color
import com.cs4530.drawingapp.model.PenShape
import com.cs4530.drawingapp.model.PenStroke
import com.cs4530.drawingapp.model.stampPoints
import java.io.ByteArrayOutputStream
import kotlin.math.ceil

/** Draws strokes onto an Android Bitmap the same way DrawingCanvas draws them on screen. */
object DrawingRenderer {

    fun render(strokes: List<PenStroke>, background: Bitmap?, width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.WHITE)
        background?.let { canvas.drawBitmap(it, null, Rect(0, 0, bitmap.width, bitmap.height), null) }

        val paint = Paint().apply {
            isAntiAlias = true
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        strokes.forEach { drawStroke(canvas, paint, it) }
        return bitmap
    }

    /** For drawings saved before previews existed: size the image to fit every stroke. */
    fun renderToFit(strokes: List<PenStroke>, minSize: Int = 512): Bitmap {
        var maxX = 0f
        var maxY = 0f
        strokes.forEach { stroke ->
            stroke.points.forEach { p ->
                maxX = maxOf(maxX, p.x + stroke.pen.size)
                maxY = maxOf(maxY, p.y + stroke.pen.size)
            }
        }
        return render(strokes, null, maxOf(minSize, ceil(maxX).toInt()), maxOf(minSize, ceil(maxY).toInt()))
    }

    fun toPng(bitmap: Bitmap): ByteArray = ByteArrayOutputStream().use { out ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        out.toByteArray()
    }

    private fun drawStroke(canvas: Canvas, paint: Paint, stroke: PenStroke) {
        val pen = stroke.pen
        paint.color = pen.color.toArgb()
        val points = stroke.points
        if (points.isEmpty()) return
        when (pen.shape) {
            PenShape.SQUARE -> {
                paint.style = Paint.Style.FILL
                val half = pen.size / 2f
                stampPoints(points, spacing = pen.size / 4f).forEach {
                    canvas.drawRect(it.x - half, it.y - half, it.x + half, it.y + half, paint)
                }
            }
            PenShape.LINE -> if (points.size == 1) {
                paint.style = Paint.Style.FILL
                canvas.drawCircle(points[0].x, points[0].y, pen.size / 2f, paint)
            } else {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = pen.size
                val path = Path().apply {
                    moveTo(points[0].x, points[0].y)
                    for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
                }
                canvas.drawPath(path, paint)
            }
        }
    }

    private fun Color.toArgb(): Int = android.graphics.Color.argb(
        (alpha * 255).toInt(),
        (red * 255).toInt(),
        (green * 255).toInt(),
        (blue * 255).toInt()
    )
}
