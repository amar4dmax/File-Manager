package org.fossify.filemanager.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View

/**
 * Authentic iOS Storage multi-segment rounded horizontal bar.
 */
class SegmentedStorageBarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    data class Segment(val bytes: Long, val color: Int)

    private var segments: List<Segment> = emptyList()
    private var totalBytes: Long = 1L

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val clipPath = Path()
    private val rect = RectF()
    private val segRect = RectF()

    fun setData(totalBytes: Long, segments: List<Segment>) {
        this.totalBytes = totalBytes.coerceAtLeast(1L)
        this.segments = segments
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0) return

        val radius = height / 2f
        rect.set(0f, 0f, width.toFloat(), height.toFloat())
        clipPath.reset()
        clipPath.addRoundRect(rect, radius, radius, Path.Direction.CW)

        canvas.save()
        canvas.clipPath(clipPath)

        // Track background (free space)
        paint.color = if (IosTheme.isDarkMode(context)) 0xFF2C2C2E.toInt() else 0xFFE5E5EA.toInt()
        canvas.drawRect(rect, paint)

        val gap = IosTheme.dp(context, 1.5f)
        var x = 0f
        val minVisible = IosTheme.dp(context, 4f)
        segments.filter { it.bytes > 0L }.forEach { seg ->
            val rawWidth = (seg.bytes.toFloat() / totalBytes.toFloat()) * width
            val segWidth = maxOf(minVisible, rawWidth)
            if (x < width) {
                val endX = minOf(width.toFloat(), x + segWidth)
                segRect.set(x, 0f, maxOf(x, endX - gap), height.toFloat())
                paint.color = seg.color
                canvas.drawRect(segRect, paint)
                x = endX
            }
        }

        canvas.restore()
    }
}
