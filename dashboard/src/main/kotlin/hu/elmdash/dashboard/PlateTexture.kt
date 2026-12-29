package hu.elmdash.dashboard

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** A single local texture shared by the front and rear plate, including the neutral showroom plate. */
internal fun plateTexture(plate: String): Bitmap {
    // Power-of-two dimensions allow mipmaps on GLES 2.0. Draw in millimetres.
    val bitmap = Bitmap.createBitmap(512, 128, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.scale(bitmap.width / 520f, bitmap.height / 110f)
    canvas.drawColor(Color.rgb(244, 246, 245))
    val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
    }
    fun lettering(text: String, centerX: Float, centerY: Float, width: Float, height: Float) {
        ink.textSize = 100f
        val bounds = Rect()
        ink.getTextBounds(text, 0, text.length, bounds)
        canvas.save()
        canvas.translate(centerX, centerY)
        val scale = height / bounds.height().coerceAtLeast(1)
        canvas.scale(min(scale * 1.16f, width / bounds.width().coerceAtLeast(1)), scale)
        canvas.drawText(text, -bounds.exactCenterX(), -bounds.exactCenterY(), ink)
        canvas.restore()
    }
    val strip = if (plate.isEmpty()) 0f else 46f
    if (strip > 0) {
        ink.color = Color.rgb(10, 52, 147)
        canvas.drawRect(0f, 0f, strip, 110f, ink)
        ink.color = Color.rgb(255, 218, 40)
        for (i in 0 until 12) {
            val a = i * Math.PI / 6
            canvas.drawCircle(23f + 14f * cos(a).toFloat(), 30f + 14f * sin(a).toFloat(), 2.3f, ink)
        }
        ink.color = Color.WHITE
        lettering("H", 23f, 78f, 25f, 31f)
    }
    ink.color = Color.rgb(12, 16, 21)
    lettering(plate.ifEmpty { "KALOS" }, (520f + strip) / 2f, 55f, 492f - strip, 79f)
    return bitmap
}
