package org.fossify.filemanager.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import java.util.Locale

/**
 * Renders an authentic iOS Files folded-corner document icon with color-coded extension badge.
 */
class IosFileBadgeDrawable(
    extensionRaw: String,
    private val isDarkMode: Boolean = false
) : Drawable() {

    private val ext = extensionRaw.uppercase(Locale.getDefault()).take(4)
    private val badgeColor = resolveBadgeColor(ext)

    private val sheetPath = Path()
    private val foldPath = Path()
    private val badgeRect = RectF()

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return

        val size = minOf(b.width(), b.height()).toFloat()
        val ox = b.left + (b.width() - size) / 2f
        val oy = b.top + (b.height() - size) / 2f
        fun sx(v: Float) = ox + (v / 100f) * size
        fun sy(v: Float) = oy + (v / 100f) * size

        val r = size * 0.08f
        val left = sx(18f)
        val right = sx(82f)
        val top = sy(10f)
        val bottom = sy(90f)
        val fold = size * 0.20f

        // Drop shadow
        val shadowRect = RectF(left + size * 0.01f, top + size * 0.025f, right - size * 0.01f, bottom + size * 0.02f)
        fillPaint.shader = null
        fillPaint.color = if (isDarkMode) 0x44000000 else 0x16000000
        canvas.drawRoundRect(shadowRect, r, r, fillPaint)

        // Document sheet with top-right folded corner
        sheetPath.reset()
        sheetPath.moveTo(left + r, top)
        sheetPath.lineTo(right - fold, top)
        sheetPath.lineTo(right, top + fold)
        sheetPath.lineTo(right, bottom - r)
        sheetPath.quadTo(right, bottom, right - r, bottom)
        sheetPath.lineTo(left + r, bottom)
        sheetPath.quadTo(left, bottom, left, bottom - r)
        sheetPath.lineTo(left, top + r)
        sheetPath.quadTo(left, top, left + r, top)
        sheetPath.close()

        fillPaint.shader = LinearGradient(
            left, top, left, bottom,
            if (isDarkMode) 0xFF2E2E32.toInt() else 0xFFFFFFFF.toInt(),
            if (isDarkMode) 0xFF222226.toInt() else 0xFFF5F6FA.toInt(),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(sheetPath, fillPaint)

        // Subtle crisp document border
        strokePaint.strokeWidth = maxOf(1f, size * 0.02f)
        strokePaint.color = if (isDarkMode) 0x33FFFFFF else 0x18000000
        canvas.drawPath(sheetPath, strokePaint)

        // Corner fold triangle
        foldPath.reset()
        foldPath.moveTo(right - fold, top)
        foldPath.lineTo(right - fold, top + fold - size * 0.03f)
        foldPath.quadTo(right - fold, top + fold, right - fold + size * 0.03f, top + fold)
        foldPath.lineTo(right, top + fold)
        foldPath.close()
        fillPaint.shader = null
        fillPaint.color = if (isDarkMode) 0xFF3E3E44.toInt() else 0xFFE2E6EE.toInt()
        canvas.drawPath(foldPath, fillPaint)

        // Faint document text lines
        linePaint.strokeWidth = maxOf(1f, size * 0.03f)
        linePaint.color = if (isDarkMode) 0x2EFFFFFF else 0x1C000000
        canvas.drawLine(sx(28f), sy(30f), sx(56f), sy(30f), linePaint)
        canvas.drawLine(sx(28f), sy(40f), sx(70f), sy(40f), linePaint)
        canvas.drawLine(sx(28f), sy(50f), sx(64f), sy(50f), linePaint)

        // Extension pill badge
        val label = if (ext.isNotEmpty()) ext else "FILE"
        badgeRect.set(sx(23f), sy(61f), sx(77f), sy(81f))
        fillPaint.color = badgeColor
        canvas.drawRoundRect(badgeRect, size * 0.048f, size * 0.048f, fillPaint)

        textPaint.textSize = size * if (label.length >= 4) 0.125f else 0.14f
        val fm = textPaint.fontMetrics
        val cy = badgeRect.centerY() - (fm.ascent + fm.descent) / 2f
        canvas.drawText(label, badgeRect.centerX(), cy, textPaint)
    }

    override fun setAlpha(alpha: Int) {
        fillPaint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        fillPaint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    private fun resolveBadgeColor(ext: String): Int = when (ext) {
        "PDF" -> 0xFFFF3B30.toInt()
        "DOC", "DOCX", "RTF", "ODT" -> 0xFF007AFF.toInt()
        "XLS", "XLSX", "CSV", "ODS" -> 0xFF34C759.toInt()
        "PPT", "PPTX", "KEY" -> 0xFFFF9500.toInt()
        "ZIP", "RAR", "7Z", "TAR", "GZ" -> 0xFF8E8E93.toInt()
        "MP3", "WAV", "M4A", "FLAC", "OGG", "AAC" -> 0xFFFF2D55.toInt()
        "MP4", "MKV", "MOV", "AVI", "WEBM" -> 0xFFAF52DE.toInt()
        "APK", "AAB" -> 0xFF30B0C7.toInt()
        "TXT", "MD", "LOG" -> 0xFF636366.toInt()
        "JSON", "XML", "HTML", "CSS", "JS", "KT", "JAVA", "PY" -> 0xFF5856D6.toInt()
        else -> 0xFF007AFF.toInt()
    }
}
