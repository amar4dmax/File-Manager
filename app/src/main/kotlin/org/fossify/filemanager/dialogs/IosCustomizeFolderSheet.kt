package org.fossify.filemanager.dialogs

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.google.android.material.bottomsheet.BottomSheetDialog
import org.fossify.commons.extensions.getFilenameFromPath
import org.fossify.filemanager.R
import org.fossify.filemanager.extensions.config
import org.fossify.filemanager.ui.IosFolderDrawable
import org.fossify.filemanager.ui.IosTheme
import org.fossify.filemanager.ui.LiquidGlassDrawable

class IosCustomizeFolderSheet(
    private val activity: Activity,
    private val folderPath: String,
    private val onApplied: () -> Unit
) {
    private val config = activity.config
    private var selectedColor = config.getFolderColor(folderPath).ifEmpty { "blue" }
    private var selectedEmoji = config.getFolderEmoji(folderPath)
    private val selectedTags = config.getItemTags(folderPath).toMutableSet()

    fun show() {
        val dialog = BottomSheetDialog(activity, R.style.IosBottomSheetDialogTheme)
        val isDark = IosTheme.isDarkMode(activity)
        val pad = IosTheme.dpInt(activity, 18f)

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, IosTheme.dpInt(activity, 10f), pad, IosTheme.dpInt(activity, 24f))
        }
        LiquidGlassDrawable.applySheetBackground(root, activity, 28f)

        // Grabber handle
        val handle = View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(IosTheme.dpInt(activity, 38f), IosTheme.dpInt(activity, 5f)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = IosTheme.dpInt(activity, 14f)
            }
            background = GradientDrawable().apply {
                cornerRadius = IosTheme.dp(activity, 3f)
                setColor(if (isDark) 0x55FFFFFF else 0x33000000)
            }
        }
        root.addView(handle)

        // Header bar (Title + Done button)
        val header = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = IosTheme.dpInt(activity, 14f)
            }
        }
        val cancelBtn = TextView(activity).apply {
            text = activity.getString(R.string.cancel)
            setTextColor(IosTheme.accentBlue(activity))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setPadding(IosTheme.dpInt(activity, 8f), IosTheme.dpInt(activity, 6f), IosTheme.dpInt(activity, 8f), IosTheme.dpInt(activity, 6f))
            setOnClickListener { dialog.dismiss() }
        }
        val titleView = TextView(activity).apply {
            text = activity.getString(R.string.ios_customize_folder)
            setTextColor(IosTheme.labelPrimary(activity))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val doneBtn = TextView(activity).apply {
            text = activity.getString(R.string.ios_done)
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = IosTheme.dp(activity, 999f)
                setColor(IosTheme.accentBlue(activity))
            }
            setPadding(IosTheme.dpInt(activity, 16f), IosTheme.dpInt(activity, 7f), IosTheme.dpInt(activity, 16f), IosTheme.dpInt(activity, 7f))
            setOnClickListener {
                config.setFolderColor(folderPath, selectedColor)
                config.setFolderEmoji(folderPath, selectedEmoji)
                config.setItemTags(folderPath, selectedTags)
                dialog.dismiss()
                onApplied()
            }
        }
        header.addView(cancelBtn)
        header.addView(titleView)
        header.addView(doneBtn)
        root.addView(header)

        val scroll = ScrollView(activity).apply {
            isVerticalScrollBarEnabled = false
        }
        val content = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
        }

        // Live preview folder
        val previewImage = ImageView(activity).apply {
            val size = IosTheme.dpInt(activity, 108f)
            layoutParams = LinearLayout.LayoutParams(size, size).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = IosTheme.dpInt(activity, 4f)
                bottomMargin = IosTheme.dpInt(activity, 6f)
            }
        }
        val previewLabel = TextView(activity).apply {
            text = folderPath.getFilenameFromPath()
            setTextColor(IosTheme.labelPrimary(activity))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = IosTheme.dpInt(activity, 18f)
            }
        }

        fun updatePreview() {
            previewImage.setImageDrawable(
                IosFolderDrawable(
                    colorPreset = IosTheme.getFolderColorByKey(selectedColor),
                    emoji = selectedEmoji,
                    isDarkMode = isDark
                )
            )
        }
        updatePreview()
        content.addView(previewImage)
        content.addView(previewLabel)

        // Color Picker Card
        content.addView(createSectionHeader(activity.getString(R.string.ios_folder_color)))
        val colorCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val p = IosTheme.dpInt(activity, 14f)
            setPadding(p, p, p, p)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = IosTheme.dpInt(activity, 16f)
            }
        }
        LiquidGlassDrawable.applyCard(colorCard, activity, 18f)

        val colorScroll = HorizontalScrollView(activity).apply { isHorizontalScrollBarEnabled = false }
        val colorRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val colorCircles = mutableMapOf<String, View>()

        fun refreshColorSelection() {
            colorCircles.forEach { (key, circle) ->
                val preset = IosTheme.getFolderColorByKey(key)
                val bg = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(preset.dotColor)
                    if (key == selectedColor) {
                        setStroke(IosTheme.dpInt(activity, 3.5f), if (isDark) Color.WHITE else Color.BLACK)
                    } else {
                        setStroke(IosTheme.dpInt(activity, 1f), 0x22000000)
                    }
                }
                circle.background = bg
            }
        }

        IosTheme.folderColors.forEach { preset ->
            val circle = FrameLayout(activity).apply {
                val sz = IosTheme.dpInt(activity, 38f)
                layoutParams = LinearLayout.LayoutParams(sz, sz).apply {
                    marginEnd = IosTheme.dpInt(activity, 10f)
                }
                setOnClickListener {
                    selectedColor = preset.key
                    refreshColorSelection()
                    updatePreview()
                }
            }
            colorCircles[preset.key] = circle
            colorRow.addView(circle)
        }
        refreshColorSelection()
        colorScroll.addView(colorRow)
        colorCard.addView(colorScroll)
        content.addView(colorCard)

        // Emoji Badge Picker Card
        content.addView(createSectionHeader(activity.getString(R.string.ios_folder_emoji)))
        val emojiCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val p = IosTheme.dpInt(activity, 12f)
            setPadding(p, p, p, p)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = IosTheme.dpInt(activity, 16f)
            }
        }
        LiquidGlassDrawable.applyCard(emojiCard, activity, 18f)

        val emojiGrid = GridLayout(activity).apply { columnCount = 6 }
        val emojiViews = mutableMapOf<String, TextView>()

        fun refreshEmojiSelection() {
            emojiViews.forEach { (emoji, tv) ->
                val active = emoji == selectedEmoji
                tv.background = GradientDrawable().apply {
                    cornerRadius = IosTheme.dp(activity, 12f)
                    setColor(
                        if (active) IosTheme.withAlpha(IosTheme.accentBlue(activity), if (isDark) 0x55 else 0x28)
                        else Color.TRANSPARENT
                    )
                    if (active) {
                        setStroke(IosTheme.dpInt(activity, 1.5f), IosTheme.accentBlue(activity))
                    }
                }
            }
        }

        IosTheme.folderEmojis.forEach { emoji ->
            val tv = TextView(activity).apply {
                text = if (emoji.isEmpty()) "⊘" else emoji
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, if (emoji.isEmpty()) 20f else 22f)
                setTextColor(IosTheme.labelSecondary(activity))
                val sz = IosTheme.dpInt(activity, 46f)
                layoutParams = GridLayout.LayoutParams().apply {
                    width = 0
                    height = sz
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(IosTheme.dpInt(activity, 2f), IosTheme.dpInt(activity, 2f), IosTheme.dpInt(activity, 2f), IosTheme.dpInt(activity, 2f))
                }
                setOnClickListener {
                    selectedEmoji = emoji
                    refreshEmojiSelection()
                    updatePreview()
                }
            }
            emojiViews[emoji] = tv
            emojiGrid.addView(tv)
        }
        refreshEmojiSelection()
        emojiCard.addView(emojiGrid)
        content.addView(emojiCard)

        // Tags Card
        content.addView(createSectionHeader(activity.getString(R.string.ios_tags)))
        val tagsCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = IosTheme.dpInt(activity, 8f)
            }
        }
        LiquidGlassDrawable.applyCard(tagsCard, activity, 18f)

        IosTheme.tags.forEachIndexed { index, tag ->
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = IosTheme.dpInt(activity, 48f)
                setPadding(IosTheme.dpInt(activity, 16f), 0, IosTheme.dpInt(activity, 16f), 0)
            }
            val dot = View(activity).apply {
                val sz = IosTheme.dpInt(activity, 14f)
                layoutParams = LinearLayout.LayoutParams(sz, sz).apply { marginEnd = IosTheme.dpInt(activity, 12f) }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(tag.colorHex)
                }
            }
            val label = TextView(activity).apply {
                text = activity.getString(tag.labelResId)
                setTextColor(IosTheme.labelPrimary(activity))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val check = TextView(activity).apply {
                text = if (selectedTags.contains(tag.key)) "✓" else ""
                setTextColor(IosTheme.accentBlue(activity))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                typeface = Typeface.DEFAULT_BOLD
            }
            row.setOnClickListener {
                if (!selectedTags.add(tag.key)) selectedTags.remove(tag.key)
                check.text = if (selectedTags.contains(tag.key)) "✓" else ""
            }
            row.addView(dot)
            row.addView(label)
            row.addView(check)
            tagsCard.addView(row)

            if (index < IosTheme.tags.lastIndex) {
                tagsCard.addView(View(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, IosTheme.dpInt(activity, 0.7f).coerceAtLeast(1)).apply {
                        marginStart = IosTheme.dpInt(activity, 42f)
                    }
                    setBackgroundColor(IosTheme.separator(activity))
                })
            }
        }
        content.addView(tagsCard)

        scroll.addView(content)
        root.addView(scroll)
        dialog.setContentView(root)
        dialog.show()
    }

    private fun createSectionHeader(text: String): TextView {
        return TextView(activity).apply {
            this.text = text.uppercase()
            setTextColor(IosTheme.labelSecondary(activity))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            letterSpacing = 0.04f
            setPadding(IosTheme.dpInt(activity, 8f), 0, IosTheme.dpInt(activity, 8f), IosTheme.dpInt(activity, 6f))
        }
    }
}
