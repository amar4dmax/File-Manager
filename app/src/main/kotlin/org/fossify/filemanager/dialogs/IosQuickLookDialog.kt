package org.fossify.filemanager.dialogs

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.bumptech.glide.Glide
import org.fossify.commons.extensions.formatSize
import org.fossify.commons.extensions.getFilenameFromPath
import org.fossify.commons.extensions.getMimeType
import org.fossify.filemanager.R
import org.fossify.filemanager.extensions.sharePaths
import org.fossify.filemanager.extensions.tryOpenPathIntent
import org.fossify.filemanager.ui.IosFileBadgeDrawable
import org.fossify.filemanager.ui.IosTheme
import org.fossify.filemanager.ui.LiquidGlassDrawable
import java.io.File
import java.util.Locale

/**
 * Authentic iOS Quick Look full-screen preview modal with floating Liquid Glass chrome.
 */
class IosQuickLookDialog(
    private val activity: Activity,
    private val path: String
) {
    private val file = File(path)
    private val ext = file.extension.lowercase(Locale.getDefault())
    private val textExtensions = setOf("txt", "md", "json", "xml", "kt", "java", "js", "ts", "py", "html", "css", "log", "csv", "yml", "yaml", "ini", "gradle", "properties")

    fun show() {
        val dialog = Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val isDark = IosTheme.isDarkMode(activity)
        val container = FrameLayout(activity).apply {
            setBackgroundColor(if (isDark) 0xFF000000.toInt() else 0xFFF2F2F7.toInt())
        }

        // Content area
        val mime = path.getMimeType()
        when {
            mime.startsWith("image/") -> {
                val imageView = ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                }
                Glide.with(activity).load(file).into(imageView)
                container.addView(imageView)
            }

            mime.startsWith("text/") || textExtensions.contains(ext) -> {
                val textContent = try {
                    file.inputStream().bufferedReader().use { reader ->
                        val buf = CharArray(64 * 1024)
                        val len = reader.read(buf)
                        if (len > 0) String(buf, 0, len) else ""
                    }
                } catch (_: Exception) {
                    "Unable to preview file."
                }
                val scroll = ScrollView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    setPadding(
                        IosTheme.dpInt(activity, 16f),
                        IosTheme.dpInt(activity, 96f),
                        IosTheme.dpInt(activity, 16f),
                        IosTheme.dpInt(activity, 96f)
                    )
                    clipToPadding = false
                }
                val card = TextView(activity).apply {
                    text = textContent.ifEmpty { "(Empty file)" }
                    setTextColor(IosTheme.labelPrimary(activity))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                    typeface = Typeface.MONOSPACE
                    setLineSpacing(IosTheme.dp(activity, 4f), 1.0f)
                    val p = IosTheme.dpInt(activity, 16f)
                    setPadding(p, p, p, p)
                }
                LiquidGlassDrawable.applyCard(card, activity, 20f)
                scroll.addView(card)
                container.addView(scroll)
            }

            else -> {
                val fallback = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    setPadding(IosTheme.dpInt(activity, 32f), 0, IosTheme.dpInt(activity, 32f), 0)
                }
                fallback.addView(ImageView(activity).apply {
                    val sz = IosTheme.dpInt(activity, 128f)
                    layoutParams = LinearLayout.LayoutParams(sz, sz).apply { bottomMargin = IosTheme.dpInt(activity, 16f) }
                    setImageDrawable(IosFileBadgeDrawable(ext, isDark))
                })
                fallback.addView(TextView(activity).apply {
                    text = path.getFilenameFromPath()
                    setTextColor(IosTheme.labelPrimary(activity))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
                    typeface = Typeface.create("sans-serif", Typeface.BOLD)
                    gravity = Gravity.CENTER
                })
                fallback.addView(TextView(activity).apply {
                    text = "${ext.uppercase(Locale.getDefault()).ifEmpty { "FILE" }} • ${file.length().formatSize()}"
                    setTextColor(IosTheme.labelSecondary(activity))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                    setPadding(0, IosTheme.dpInt(activity, 6f), 0, IosTheme.dpInt(activity, 24f))
                })
                fallback.addView(TextView(activity).apply {
                    text = activity.getString(R.string.open_with)
                    setTextColor(Color.WHITE)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    background = android.graphics.drawable.GradientDrawable().apply {
                        cornerRadius = IosTheme.dp(activity, 999f)
                        setColor(IosTheme.accentBlue(activity))
                    }
                    setPadding(IosTheme.dpInt(activity, 28f), IosTheme.dpInt(activity, 12f), IosTheme.dpInt(activity, 28f), IosTheme.dpInt(activity, 12f))
                    setOnClickListener {
                        dialog.dismiss()
                        activity.tryOpenPathIntent(path, true)
                    }
                })
                container.addView(fallback)
            }
        }

        // Top Liquid Glass Chrome bar
        val topBar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP).apply {
                setMargins(IosTheme.dpInt(activity, 14f), IosTheme.dpInt(activity, 36f), IosTheme.dpInt(activity, 14f), 0)
            }
        }
        val doneBtn = TextView(activity).apply {
            text = activity.getString(R.string.ios_done)
            setTextColor(IosTheme.labelPrimary(activity))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setPadding(IosTheme.dpInt(activity, 16f), IosTheme.dpInt(activity, 9f), IosTheme.dpInt(activity, 16f), IosTheme.dpInt(activity, 9f))
            setOnClickListener { dialog.dismiss() }
        }
        LiquidGlassDrawable.applyPill(doneBtn, activity, 8f)

        val titlePill = TextView(activity).apply {
            text = path.getFilenameFromPath()
            setTextColor(IosTheme.labelPrimary(activity))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.MIDDLE
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = IosTheme.dpInt(activity, 8f)
                marginEnd = IosTheme.dpInt(activity, 8f)
            }
            setPadding(IosTheme.dpInt(activity, 14f), IosTheme.dpInt(activity, 9f), IosTheme.dpInt(activity, 14f), IosTheme.dpInt(activity, 9f))
        }
        LiquidGlassDrawable.applyPill(titlePill, activity, 8f)

        val shareBtn = ImageView(activity).apply {
            val sz = IosTheme.dpInt(activity, 40f)
            layoutParams = LinearLayout.LayoutParams(sz, sz)
            val p = IosTheme.dpInt(activity, 9f)
            setPadding(p, p, p, p)
            setImageResource(R.drawable.ic_ios_share)
            setColorFilter(IosTheme.accentBlue(activity))
            setOnClickListener { activity.sharePaths(arrayListOf(path)) }
        }
        LiquidGlassDrawable.applyCircle(shareBtn, activity, 8f)

        topBar.addView(doneBtn)
        topBar.addView(titlePill)
        topBar.addView(shareBtn)
        container.addView(topBar)

        dialog.setContentView(container)
        dialog.show()
    }
}
