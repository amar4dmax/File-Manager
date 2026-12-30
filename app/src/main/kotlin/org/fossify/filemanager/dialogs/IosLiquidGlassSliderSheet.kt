package org.fossify.filemanager.dialogs

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import com.google.android.material.bottomsheet.BottomSheetDialog
import org.fossify.filemanager.R
import org.fossify.filemanager.extensions.config
import org.fossify.filemanager.ui.IosTheme
import org.fossify.filemanager.ui.LiquidGlassDrawable

/**
 * Recreates the signature iOS 27 Settings > Appearance > Liquid Glass transparency slider
 * ("Transparent" <-> "Standard" <-> "More Tinted") with live glass preview.
 */
class IosLiquidGlassSliderSheet(
    private val activity: Activity,
    private val onChanged: () -> Unit
) {
    fun show() {
        val dialog = BottomSheetDialog(activity, R.style.IosBottomSheetDialogTheme)
        val isDark = IosTheme.isDarkMode(activity)
        val pad = IosTheme.dpInt(activity, 20f)

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, IosTheme.dpInt(activity, 10f), pad, IosTheme.dpInt(activity, 28f))
        }
        LiquidGlassDrawable.applySheetBackground(root, activity, 28f)

        root.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(IosTheme.dpInt(activity, 38f), IosTheme.dpInt(activity, 5f)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = IosTheme.dpInt(activity, 16f)
            }
            background = GradientDrawable().apply {
                cornerRadius = IosTheme.dp(activity, 3f)
                setColor(if (isDark) 0x55FFFFFF else 0x33000000)
            }
        })

        val header = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = IosTheme.dpInt(activity, 16f)
            }
        }
        header.addView(TextView(activity).apply {
            text = activity.getString(R.string.ios_liquid_glass)
            setTextColor(IosTheme.labelPrimary(activity))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        header.addView(TextView(activity).apply {
            text = activity.getString(R.string.ios_done)
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = IosTheme.dp(activity, 999f)
                setColor(IosTheme.accentBlue(activity))
            }
            setPadding(IosTheme.dpInt(activity, 16f), IosTheme.dpInt(activity, 7f), IosTheme.dpInt(activity, 16f), IosTheme.dpInt(activity, 7f))
            setOnClickListener { dialog.dismiss() }
        })
        root.addView(header)

        // Live preview box with colorful gradient backdrop behind a Liquid Glass pill
        val previewBox = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, IosTheme.dpInt(activity, 110f)).apply {
                bottomMargin = IosTheme.dpInt(activity, 20f)
            }
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF007AFF.toInt(), 0xFF5856D6.toInt(), 0xFFFF2D55.toInt())
            ).apply {
                cornerRadius = IosTheme.dp(activity, 20f)
            }
        }
        val previewPill = TextView(activity).apply {
            text = "Liquid Glass • iOS 27"
            setTextColor(IosTheme.labelPrimary(activity))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(IosTheme.dpInt(activity, 220f), IosTheme.dpInt(activity, 56f), Gravity.CENTER)
        }
        LiquidGlassDrawable.applyPill(previewPill, activity, 10f)
        previewBox.addView(previewPill)
        root.addView(previewBox)

        // Slider card
        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val p = IosTheme.dpInt(activity, 16f)
            setPadding(p, p, p, p)
        }
        LiquidGlassDrawable.applyCard(card, activity, 18f)

        val valueLabel = TextView(activity).apply {
            setTextColor(IosTheme.labelPrimary(activity))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = IosTheme.dpInt(activity, 10f)
            }
        }
        fun updateLabel(progress: Int) {
            valueLabel.text = when {
                progress < 30 -> "${activity.getString(R.string.ios_glass_clear)} ($progress%)"
                progress <= 70 -> "${activity.getString(R.string.ios_glass_standard)} ($progress%)"
                else -> "${activity.getString(R.string.ios_glass_tinted)} ($progress%)"
            }
        }
        updateLabel(activity.config.liquidGlassOpacity)

        val seekBar = SeekBar(activity).apply {
            max = 100
            progress = activity.config.liquidGlassOpacity
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    activity.config.liquidGlassOpacity = progress
                    updateLabel(progress)
                    LiquidGlassDrawable.applyPill(previewPill, activity, 10f)
                    onChanged()
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }

        val labelsRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = IosTheme.dpInt(activity, 6f)
            }
        }
        labelsRow.addView(TextView(activity).apply {
            text = activity.getString(R.string.ios_glass_clear)
            setTextColor(IosTheme.labelSecondary(activity))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        labelsRow.addView(TextView(activity).apply {
            text = activity.getString(R.string.ios_glass_standard)
            setTextColor(IosTheme.labelSecondary(activity))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        labelsRow.addView(TextView(activity).apply {
            text = activity.getString(R.string.ios_glass_tinted)
            setTextColor(IosTheme.labelSecondary(activity))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            gravity = Gravity.END
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })

        card.addView(valueLabel)
        card.addView(seekBar)
        card.addView(labelsRow)
        root.addView(card)

        dialog.setContentView(root)
        dialog.show()
    }
}
