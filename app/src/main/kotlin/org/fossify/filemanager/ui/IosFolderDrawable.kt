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
import android.graphics.drawable.Drawable

/**
 * Renders an authentic layered glossy Apple iOS 27 Files folder icon.
 * Supports custom folder color presets and centered Emoji badges (Customize Folder & Tags).
 */
class IosFolderDrawable(
    private val colorPreset: IosFolderColor = IosTheme.folderColors.first(),
    private val emoji: String = "",
    private val isDarkMode: Boolean = false
) : Drawable() {

    private val backPath = Path()
    private val paperPath = Path()
    private val frontPath = Path()
    private val sheenPath = Path()
    private val rimPath = Path()
    private val shadowRect = RectF()

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val emojiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return

        val size = minOf(b.width(), b.height()).toFloat()
        val ox = b.left + (b.width() - size) / 2f
        val oy = b.top + (b.height() - size) / 2f
        fun sx(v: Float) = ox + (v / 100f) * size
        fun sy(v: Float) = oy + (v / 100f) * size

        // Subtle shadow beneath folder
        shadowRect.set(sx(12f), sy(83f), sx(88f), sy(90f))
        paint.shader = null
        paint.style = Paint.Style.FILL
        paint.color = if (isDarkMode) 0x33000000 else 0x200A3566
        canvas.drawRoundRect(shadowRect, size * 0.04f, size * 0.04f, paint)

        // Back folder tab shell
        backPath.reset()
        backPath.moveTo(sx(8f), sy(22f))
        backPath.quadTo(sx(8f), sy(14f), sx(16f), sy(14f))
        backPath.lineTo(sx(35f), sy(14f))
        backPath.cubicTo(sx(39f), sy(14f), sx(41.5f), sy(16f), sx(43.5f), sy(19f))
        backPath.lineTo(sx(47f), sy(23.5f))
        backPath.cubicTo(sx(48.5f), sy(25.2f), sx(50.5f), sy(26f), sx(53f), sy(26f))
        backPath.lineTo(sx(84f), sy(26f))
        backPath.quadTo(sx(92f), sy(26f), sx(92f), sy(34f))
        backPath.lineTo(sx(92f), sy(48f))
        backPath.lineTo(sx(8f), sy(48f))
        backPath.close()

        paint.shader = LinearGradient(
            sx(50f), sy(14f), sx(50f), sy(48f),
            colorPreset.topColor, colorPreset.backColor, Shader.TileMode.CLAMP
        )
        canvas.drawPath(backPath, paint)

        // Inner subtle peeking white sheet (iOS 27 layered glass depth)
        paperPath.reset()
        val pRect = RectF(sx(13.5f), sy(29.5f), sx(86.5f), sy(46f))
        paperPath.addRoundRect(pRect, size * 0.032f, size * 0.032f, Path.Direction.CW)
        paint.shader = null
        paint.color = if (isDarkMode) 0x80FFFFFF.toInt() else 0xC8FFFFFF.toInt()
        canvas.drawPath(paperPath, paint)

        // Front glossy folder flap
        val frontRect = RectF(sx(6f), sy(33f), sx(94f), sy(86f))
        frontPath.reset()
        frontPath.addRoundRect(frontRect, size * 0.095f, size * 0.095f, Path.Direction.CW)
        paint.shader = LinearGradient(
            sx(50f), sy(33f), sx(50f), sy(86f),
            intArrayOf(colorPreset.topColor, colorPreset.midColor, colorPreset.bottomColor),
            floatArrayOf(0f, 0.42f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(frontPath, paint)

        // Specular top glass sheen wave
        sheenPath.reset()
        sheenPath.moveTo(sx(7f), sy(43f))
        sheenPath.quadTo(sx(7f), sy(34f), sx(16f), sy(34f))
        sheenPath.lineTo(sx(84f), sy(34f))
        sheenPath.quadTo(sx(93f), sy(34f), sx(93f), sy(43f))
        sheenPath.lineTo(sx(93f), sy(52f))
        sheenPath.quadTo(sx(50f), sy(60f), sx(7f), sy(52f))
        sheenPath.close()
        paint.shader = LinearGradient(
            sx(50f), sy(34f), sx(50f), sy(58f),
            Color.argb(72, 255, 255, 255), Color.argb(0, 255, 255, 255), Shader.TileMode.CLAMP
        )
        canvas.drawPath(sheenPath, paint)

        // Crisp top specular rim line
        rimPath.reset()
        rimPath.moveTo(sx(14f), sy(34.2f))
        rimPath.lineTo(sx(86f), sy(34.2f))
        strokePaint.strokeWidth = maxOf(1.0f, size * 0.018f)
        strokePaint.color = 0xAAFFFFFF.toInt()
        canvas.drawPath(rimPath, strokePaint)

        // Subtle bottom inner crease shadow
        strokePaint.strokeWidth = maxOf(1.0f, size * 0.016f)
        strokePaint.color = 0x33000000
        canvas.drawLine(sx(14f), sy(84.2f), sx(86f), sy(84.2f), strokePaint)

        // Optional iOS 26/27 custom Emoji badge on front flap
        if (emoji.isNotEmpty()) {
            emojiPaint.textSize = size * 0.30f
            val fm = emojiPaint.fontMetrics
            val cy = sy(60.5f) - (fm.ascent + fm.descent) / 2f
            canvas.drawText(emoji, sx(50f), cy, emojiPaint)
        }
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
