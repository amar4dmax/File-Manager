package org.fossify.filemanager.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.view.View

/**
 * Refined iOS 27 Liquid Glass surface drawable.
 * Responds dynamically to light/dark mode and the user's Liquid Glass opacity slider (0..100).
 * In dark mode it uses the lighter elevated edge-defined glass introduced in iOS 27 for crisp legibility.
 */
class LiquidGlassDrawable(
    private val context: Context,
    private val cornerRadiusDp: Float = 999f,
    private val isPill: Boolean = true,
    private val customTintColor: Int? = null
) : Drawable() {

    private val rect = RectF()
    private val borderRect = RectF()
    private val innerRimRect = RectF()

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val innerRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    override fun draw(canvas: Canvas) {
        val bounds = bounds
        if (bounds.isEmpty) return

        val density = context.resources.displayMetrics.density
        val strokeWidth = if (isPill) 1.0f * density else 0.75f * density
        val inset = strokeWidth * 0.5f

        rect.set(bounds.left.toFloat(), bounds.top.toFloat(), bounds.right.toFloat(), bounds.bottom.toFloat())
        borderRect.set(rect.left + inset, rect.top + inset, rect.right - inset, rect.bottom - inset)
        innerRimRect.set(rect.left + strokeWidth * 1.4f, rect.top + strokeWidth * 1.4f, rect.right - strokeWidth * 1.4f, rect.bottom - strokeWidth * 1.4f)

        val radius = if (cornerRadiusDp >= 500f) {
            minOf(rect.width(), rect.height()) / 2f
        } else {
            cornerRadiusDp * density
        }

        val isDark = IosTheme.isDarkMode(context)
        val slider = IosTheme.glassOpacityFraction(context) // 0 = Ultra Clear, 0.5 = Standard, 1.0 = More Tinted

        val baseAlpha = if (isDark) {
            (0.46f + slider * 0.44f).coerceIn(0.42f, 0.92f)
        } else {
            (0.58f + slider * 0.36f).coerceIn(0.54f, 0.96f)
        }

        val baseColor = customTintColor ?: if (isDark) 0xFF2B2B30.toInt() else 0xFFFFFFFF.toInt()
        val bottomColor = customTintColor ?: if (isDark) 0xFF1F1F24.toInt() else 0xFFF3F4F8.toInt()

        fillPaint.shader = LinearGradient(
            rect.left, rect.top, rect.left, rect.bottom,
            IosTheme.withAlpha(baseColor, (baseAlpha * 255).toInt()),
            IosTheme.withAlpha(bottomColor, ((baseAlpha + 0.04f).coerceAtMost(0.98f) * 255).toInt()),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(rect, radius, radius, fillPaint)

        // Subtle vertical specular glass refraction sheen at the top
        val sheenTopAlpha = if (isDark) 0x22 else 0x66
        val sheenColors = intArrayOf(
            Color.argb(sheenTopAlpha, 255, 255, 255),
            Color.argb(0, 255, 255, 255)
        )
        sheenPaint.shader = LinearGradient(
            rect.left, rect.top, rect.left, rect.top + rect.height() * 0.52f,
            sheenColors, null, Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(borderRect, radius, radius, sheenPaint)

        // iOS 27 refined outer crisp border for readability on both light & dark OLED
        borderPaint.strokeWidth = strokeWidth
        borderPaint.shader = LinearGradient(
            borderRect.left, borderRect.top, borderRect.right, borderRect.bottom,
            if (isDark) {
                intArrayOf(0x4DFFFFFF, 0x24FFFFFF, 0x33FFFFFF)
            } else {
                intArrayOf(0xCCFFFFFF.toInt(), 0x22000000, 0x99FFFFFF.toInt())
            },
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(borderRect, radius, radius, borderPaint)

        // Delicate outer hairline shadow edge in light mode
        if (!isDark) {
            innerRimPaint.strokeWidth = 0.6f * density
            innerRimPaint.shader = null
            innerRimPaint.color = 0x16000000
            canvas.drawRoundRect(borderRect, radius, radius, innerRimPaint)
        }
    }

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        invalidateSelf()
    }

    override fun setAlpha(alpha: Int) {
        fillPaint.alpha = alpha
        sheenPaint.alpha = alpha
        borderPaint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        fillPaint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    companion object {
        fun applyPill(view: View, context: Context, elevationDp: Float = 10f) {
            view.background = LiquidGlassDrawable(context, cornerRadiusDp = 999f, isPill = true)
            view.elevation = IosTheme.dp(context, elevationDp)
            view.outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
            view.clipToOutline = true
        }

        fun applyCircle(view: View, context: Context, elevationDp: Float = 8f) {
            view.background = LiquidGlassDrawable(context, cornerRadiusDp = 999f, isPill = true)
            view.elevation = IosTheme.dp(context, elevationDp)
            view.outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
            view.clipToOutline = true
        }

        fun applyCard(view: View, context: Context, radiusDp: Float = 20f) {
            val isDark = IosTheme.isDarkMode(context)
            val cardColor = IosTheme.cardBackground(context)
            val bg = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                cornerRadius = IosTheme.dp(context, radiusDp)
                setColor(cardColor)
                if (isDark) {
                    setStroke(IosTheme.dpInt(context, 0.7f).coerceAtLeast(1), 0x26FFFFFF)
                } else {
                    setStroke(IosTheme.dpInt(context, 0.6f).coerceAtLeast(1), 0x10000000)
                }
            }
            view.background = bg
            view.elevation = IosTheme.dp(context, if (isDark) 0f else 1.5f)
        }

        fun applyActiveTabPill(view: View, context: Context) {
            val isDark = IosTheme.isDarkMode(context)
            val bg = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                cornerRadius = IosTheme.dp(context, 999f)
                setColor(if (isDark) 0x2DFFFFFF else 0x17000000)
            }
            view.background = bg
        }

        fun applySheetBackground(view: View, context: Context, radiusDp: Float = 28f) {
            val isDark = IosTheme.isDarkMode(context)
            val bg = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                val r = IosTheme.dp(context, radiusDp)
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setColor(if (isDark) 0xF01C1C1E.toInt() else 0xF5F2F2F7.toInt())
                setStroke(IosTheme.dpInt(context, 0.8f).coerceAtLeast(1), if (isDark) 0x33FFFFFF else 0x99FFFFFF.toInt())
            }
            view.background = bg
        }
    }
}
