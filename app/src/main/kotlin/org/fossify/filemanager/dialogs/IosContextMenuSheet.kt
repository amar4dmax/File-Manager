package org.fossify.filemanager.dialogs

import android.app.Activity
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.google.android.material.bottomsheet.BottomSheetDialog
import org.fossify.filemanager.R
import org.fossify.filemanager.ui.IosTheme
import org.fossify.filemanager.ui.LiquidGlassDrawable

data class IosMenuAction(
    val title: String,
    val iconRes: Int,
    val isDestructive: Boolean = false,
    val isChecked: Boolean = false,
    val subtitle: String? = null,
    val onClick: () -> Unit
)

/**
 * Sleek iOS 27 rounded bottom sheet action menu with inset-grouped rows and SF-style icons.
 */
class IosContextMenuSheet(
    private val activity: Activity,
    private val headerTitle: String? = null,
    private val headerSubtitle: String? = null,
    private val sections: List<List<IosMenuAction>>
) {
    fun show() {
        val dialog = BottomSheetDialog(activity, R.style.IosBottomSheetDialogTheme)
        val isDark = IosTheme.isDarkMode(activity)
        val pad = IosTheme.dpInt(activity, 16f)

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, IosTheme.dpInt(activity, 10f), pad, IosTheme.dpInt(activity, 24f))
        }
        LiquidGlassDrawable.applySheetBackground(root, activity, 28f)

        // Grabber
        root.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(IosTheme.dpInt(activity, 38f), IosTheme.dpInt(activity, 5f)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = IosTheme.dpInt(activity, 12f)
            }
            background = GradientDrawable().apply {
                cornerRadius = IosTheme.dp(activity, 3f)
                setColor(if (isDark) 0x55FFFFFF else 0x33000000)
            }
        })

        if (!headerTitle.isNullOrEmpty()) {
            root.addView(TextView(activity).apply {
                text = headerTitle
                setTextColor(IosTheme.labelPrimary(activity))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.MIDDLE
                setPadding(IosTheme.dpInt(activity, 8f), 0, IosTheme.dpInt(activity, 8f), IosTheme.dpInt(activity, 2f))
            })
        }
        if (!headerSubtitle.isNullOrEmpty()) {
            root.addView(TextView(activity).apply {
                text = headerSubtitle
                setTextColor(IosTheme.labelSecondary(activity))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setPadding(IosTheme.dpInt(activity, 8f), 0, IosTheme.dpInt(activity, 8f), IosTheme.dpInt(activity, 12f))
            })
        }

        val scroll = ScrollView(activity).apply { isVerticalScrollBarEnabled = false }
        val container = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }

        sections.filter { it.isNotEmpty() }.forEachIndexed { secIdx, actions ->
            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = if (secIdx < sections.lastIndex) IosTheme.dpInt(activity, 12f) else 0
                }
            }
            LiquidGlassDrawable.applyCard(card, activity, 18f)

            actions.forEachIndexed { idx, action ->
                val textColor = if (action.isDestructive) IosTheme.destructive(activity) else IosTheme.labelPrimary(activity)
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    minimumHeight = IosTheme.dpInt(activity, 50f)
                    setPadding(IosTheme.dpInt(activity, 16f), IosTheme.dpInt(activity, 8f), IosTheme.dpInt(activity, 16f), IosTheme.dpInt(activity, 8f))
                    isClickable = true
                    isFocusable = true
                    val outVal = TypedValue()
                    context.theme.resolveAttribute(android.R.attr.selectableItemBackground, outVal, true)
                    foreground = context.getDrawable(outVal.resourceId)
                    setOnClickListener {
                        dialog.dismiss()
                        action.onClick()
                    }
                }
                val textCol = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                textCol.addView(TextView(activity).apply {
                    text = action.title
                    setTextColor(textColor)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                    typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                })
                if (!action.subtitle.isNullOrEmpty()) {
                    textCol.addView(TextView(activity).apply {
                        text = action.subtitle
                        setTextColor(IosTheme.labelSecondary(activity))
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    })
                }
                row.addView(textCol)

                if (action.isChecked) {
                    row.addView(TextView(activity).apply {
                        text = "✓"
                        setTextColor(IosTheme.accentBlue(activity))
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                        typeface = Typeface.DEFAULT_BOLD
                        setPadding(0, 0, IosTheme.dpInt(activity, 10f), 0)
                    })
                }

                row.addView(ImageView(activity).apply {
                    val sz = IosTheme.dpInt(activity, 20f)
                    layoutParams = LinearLayout.LayoutParams(sz, sz)
                    setImageResource(action.iconRes)
                    setColorFilter(textColor)
                })

                card.addView(row)
                if (idx < actions.lastIndex) {
                    card.addView(View(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, IosTheme.dpInt(activity, 0.7f).coerceAtLeast(1)).apply {
                            marginStart = IosTheme.dpInt(activity, 16f)
                        }
                        setBackgroundColor(IosTheme.separator(activity))
                    })
                }
            }
            container.addView(card)
        }

        scroll.addView(container)
        root.addView(scroll)
        dialog.setContentView(root)
        dialog.show()
    }
}
