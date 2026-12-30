package org.fossify.filemanager.dialogs

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.FileProvider
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import com.google.android.material.bottomsheet.BottomSheetDialog
import org.fossify.commons.extensions.copyToClipboard
import org.fossify.commons.extensions.formatDate
import org.fossify.commons.extensions.formatSize
import org.fossify.commons.extensions.getFilenameFromPath
import org.fossify.commons.extensions.getMimeType
import org.fossify.commons.extensions.getTimeFormat
import org.fossify.commons.extensions.humanizePath
import org.fossify.commons.extensions.toast
import org.fossify.filemanager.BuildConfig
import org.fossify.filemanager.R
import org.fossify.filemanager.extensions.config
import org.fossify.filemanager.extensions.sharePaths
import org.fossify.filemanager.extensions.tryOpenPathIntent
import org.fossify.filemanager.ui.IosFileBadgeDrawable
import org.fossify.filemanager.ui.IosFolderDrawable
import org.fossify.filemanager.ui.IosTheme
import org.fossify.filemanager.ui.LiquidGlassDrawable
import java.io.File
import java.util.Locale

/**
 * Authentic iOS 27 "Get Info" modal bottom sheet featuring:
 * - Rich preview header (thumbnail / glossy folder / folded document badge)
 * - Metadata card (Kind, Size, Where, Modified)
 * - Interactive Tags selector
 * - iOS 27 "Always Open With" default app picker per file extension
 */
class IosGetInfoSheet(
    private val activity: Activity,
    private val path: String,
    private val onMetadataChanged: () -> Unit
) {
    private val config = activity.config
    private val file = File(path)
    private val isDir = file.isDirectory
    private val extension = if (isDir) "" else file.extension.lowercase(Locale.getDefault())

    fun show() {
        val dialog = BottomSheetDialog(activity, R.style.IosBottomSheetDialogTheme)
        val isDark = IosTheme.isDarkMode(activity)
        val pad = IosTheme.dpInt(activity, 18f)

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, IosTheme.dpInt(activity, 10f), pad, IosTheme.dpInt(activity, 24f))
        }
        LiquidGlassDrawable.applySheetBackground(root, activity, 28f)

        // Grabber
        root.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(IosTheme.dpInt(activity, 38f), IosTheme.dpInt(activity, 5f)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = IosTheme.dpInt(activity, 14f)
            }
            background = GradientDrawable().apply {
                cornerRadius = IosTheme.dp(activity, 3f)
                setColor(if (isDark) 0x55FFFFFF else 0x33000000)
            }
        })

        // Header
        val header = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = IosTheme.dpInt(activity, 12f)
            }
        }
        val title = TextView(activity).apply {
            text = activity.getString(R.string.ios_get_info)
            setTextColor(IosTheme.labelPrimary(activity))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val doneBtn = TextView(activity).apply {
            text = activity.getString(R.string.ios_done)
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = IosTheme.dp(activity, 999f)
                setColor(IosTheme.accentBlue(activity))
            }
            setPadding(IosTheme.dpInt(activity, 15f), IosTheme.dpInt(activity, 6f), IosTheme.dpInt(activity, 15f), IosTheme.dpInt(activity, 6f))
            setOnClickListener {
                dialog.dismiss()
                onMetadataChanged()
            }
        }
        header.addView(title)
        header.addView(doneBtn)
        root.addView(header)

        val scroll = ScrollView(activity).apply { isVerticalScrollBarEnabled = false }
        val content = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }

        // Preview image + filename
        val preview = ImageView(activity).apply {
            val sz = IosTheme.dpInt(activity, 92f)
            layoutParams = LinearLayout.LayoutParams(sz, sz).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = IosTheme.dpInt(activity, 6f)
                bottomMargin = IosTheme.dpInt(activity, 10f)
            }
        }
        if (isDir) {
            preview.setImageDrawable(
                IosFolderDrawable(
                    IosTheme.getFolderColorByKey(config.getFolderColor(path)),
                    config.getFolderEmoji(path),
                    isDark
                )
            )
        } else {
            val mime = path.getMimeType()
            if (mime.startsWith("image/") || mime.startsWith("video/")) {
                Glide.with(activity)
                    .load(file)
                    .transform(CenterCrop(), RoundedCorners(IosTheme.dpInt(activity, 14f)))
                    .error(IosFileBadgeDrawable(extension, isDark))
                    .into(preview)
            } else {
                preview.setImageDrawable(IosFileBadgeDrawable(extension, isDark))
            }
        }
        content.addView(preview)

        content.addView(TextView(activity).apply {
            text = path.getFilenameFromPath()
            setTextColor(IosTheme.labelPrimary(activity))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(IosTheme.dpInt(activity, 8f), 0, IosTheme.dpInt(activity, 8f), IosTheme.dpInt(activity, 2f))
        })

        val sizeText = if (isDir) {
            val count = file.list()?.size ?: 0
            activity.resources.getQuantityString(R.plurals.items, count, count)
        } else {
            file.length().formatSize()
        }
        content.addView(TextView(activity).apply {
            text = sizeText
            setTextColor(IosTheme.labelSecondary(activity))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = IosTheme.dpInt(activity, 16f)
            }
        })

        // Quick action pills row
        val actionsRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = IosTheme.dpInt(activity, 16f)
            }
        }
        if (!isDir) {
            actionsRow.addView(createQuickAction(activity.getString(R.string.ios_quick_look), R.drawable.ic_ios_eye) {
                dialog.dismiss()
                IosQuickLookDialog(activity, path).show()
            })
            actionsRow.addView(createSpacer())
        }
        actionsRow.addView(createQuickAction(activity.getString(R.string.share), R.drawable.ic_ios_share) {
            dialog.dismiss()
            activity.sharePaths(arrayListOf(path))
        })
        if (!isDir) {
            actionsRow.addView(createSpacer())
            actionsRow.addView(createQuickAction(activity.getString(R.string.open_with), R.drawable.ic_ios_chevron_right) {
                dialog.dismiss()
                activity.tryOpenPathIntent(path, true)
            })
        } else {
            actionsRow.addView(createSpacer())
            actionsRow.addView(createQuickAction(activity.getString(R.string.ios_customize), R.drawable.ic_ios_customize) {
                dialog.dismiss()
                IosCustomizeFolderSheet(activity, path, onMetadataChanged).show()
            })
        }
        content.addView(actionsRow)

        // Information card
        val infoCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = IosTheme.dpInt(activity, 16f)
            }
        }
        LiquidGlassDrawable.applyCard(infoCard, activity, 18f)

        val kindLabel = if (isDir) {
            activity.getString(R.string.ios_kind_folder)
        } else if (extension.isNotEmpty()) {
            "${extension.uppercase(Locale.getDefault())} Document"
        } else {
            activity.getString(R.string.ios_kind_file)
        }
        val modified = file.lastModified().formatDate(activity, config.dateFormat, activity.getTimeFormat())
        val where = activity.humanizePath(file.parent ?: path)

        infoCard.addView(createInfoRow(activity.getString(R.string.ios_info_kind), kindLabel))
        infoCard.addView(createDivider())
        infoCard.addView(createInfoRow(activity.getString(R.string.ios_info_size), sizeText))
        infoCard.addView(createDivider())
        infoCard.addView(createInfoRow(activity.getString(R.string.ios_info_modified), modified))
        infoCard.addView(createDivider())
        infoCard.addView(createInfoRow(activity.getString(R.string.ios_info_where), where).apply {
            setOnClickListener {
                activity.copyToClipboard(path)
                activity.toast(R.string.path_copied)
            }
        })
        content.addView(infoCard)

        // iOS 27 "Always Open With" section (for files)
        if (!isDir && extension.isNotEmpty()) {
            content.addView(TextView(activity).apply {
                text = activity.getString(R.string.ios_always_open_with).uppercase()
                setTextColor(IosTheme.labelSecondary(activity))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setPadding(IosTheme.dpInt(activity, 8f), 0, IosTheme.dpInt(activity, 8f), IosTheme.dpInt(activity, 6f))
            })

            val openWithCard = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = IosTheme.dpInt(activity, 16f)
                }
            }
            LiquidGlassDrawable.applyCard(openWithCard, activity, 18f)

            val savedPkg = config.getAlwaysOpenWithPackage(extension)
            val appNameLabel = TextView(activity).apply {
                text = resolveAppName(savedPkg)
                setTextColor(IosTheme.accentBlue(activity))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }
            val pickerRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = IosTheme.dpInt(activity, 50f)
                setPadding(IosTheme.dpInt(activity, 16f), 0, IosTheme.dpInt(activity, 16f), 0)
                setOnClickListener {
                    showAlwaysOpenWithPicker(appNameLabel)
                }
            }
            pickerRow.addView(TextView(activity).apply {
                text = activity.getString(R.string.ios_always_open_with) + " (.$extension)"
                setTextColor(IosTheme.labelPrimary(activity))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            pickerRow.addView(appNameLabel)
            openWithCard.addView(pickerRow)
            content.addView(openWithCard)
        }

        // Tags section
        content.addView(TextView(activity).apply {
            text = activity.getString(R.string.ios_tags).uppercase()
            setTextColor(IosTheme.labelSecondary(activity))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(IosTheme.dpInt(activity, 8f), 0, IosTheme.dpInt(activity, 8f), IosTheme.dpInt(activity, 6f))
        })

        val tagsCard = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            val p = IosTheme.dpInt(activity, 12f)
            setPadding(p, p, p, p)
        }
        LiquidGlassDrawable.applyCard(tagsCard, activity, 18f)

        val currentTags = config.getItemTags(path).toMutableSet()
        IosTheme.tags.forEach { tag ->
            val dotWrapper = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val dot = View(activity).apply {
                val sz = IosTheme.dpInt(activity, 26f)
                layoutParams = LinearLayout.LayoutParams(sz, sz)
            }
            fun updateDot() {
                val selected = currentTags.contains(tag.key)
                dot.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(tag.colorHex)
                    if (selected) {
                        setStroke(IosTheme.dpInt(activity, 3f), if (isDark) Color.WHITE else Color.BLACK)
                    } else {
                        alpha = 180
                    }
                }
            }
            updateDot()
            dotWrapper.setOnClickListener {
                if (!currentTags.add(tag.key)) currentTags.remove(tag.key)
                config.setItemTags(path, currentTags)
                updateDot()
            }
            dotWrapper.addView(dot)
            tagsCard.addView(dotWrapper)
        }
        content.addView(tagsCard)

        scroll.addView(content)
        root.addView(scroll)
        dialog.setContentView(root)
        dialog.show()
    }

    private fun showAlwaysOpenWithPicker(targetLabel: TextView) {
        val pm = activity.packageManager
        val mime = path.getMimeType().ifEmpty { "*/*" }
        val uri: Uri = try {
            FileProvider.getUriForFile(activity, "${BuildConfig.APPLICATION_ID}.provider", file)
        } catch (_: Exception) {
            Uri.fromFile(file)
        }
        val queryIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val resolved = pm.queryIntentActivities(queryIntent, PackageManager.MATCH_DEFAULT_ONLY)
            .distinctBy { it.activityInfo.packageName }

        val pickerDialog = BottomSheetDialog(activity, R.style.IosBottomSheetDialogTheme)
        val pad = IosTheme.dpInt(activity, 18f)
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, IosTheme.dpInt(activity, 16f), pad, IosTheme.dpInt(activity, 24f))
        }
        LiquidGlassDrawable.applySheetBackground(root, activity, 28f)

        root.addView(TextView(activity).apply {
            text = activity.getString(R.string.ios_always_open_with) + " (.$extension)"
            setTextColor(IosTheme.labelPrimary(activity))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setPadding(IosTheme.dpInt(activity, 4f), 0, 0, IosTheme.dpInt(activity, 12f))
        })

        val card = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        LiquidGlassDrawable.applyCard(card, activity, 18f)

        val currentPkg = config.getAlwaysOpenWithPackage(extension)
        fun addAppOption(pkg: String, label: String, icon: android.graphics.drawable.Drawable?, isLast: Boolean) {
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = IosTheme.dpInt(activity, 50f)
                setPadding(IosTheme.dpInt(activity, 16f), 0, IosTheme.dpInt(activity, 16f), 0)
                setOnClickListener {
                    config.setAlwaysOpenWithPackage(extension, pkg)
                    targetLabel.text = label
                    pickerDialog.dismiss()
                }
            }
            if (icon != null) {
                row.addView(ImageView(activity).apply {
                    val sz = IosTheme.dpInt(activity, 26f)
                    layoutParams = LinearLayout.LayoutParams(sz, sz).apply { marginEnd = IosTheme.dpInt(activity, 12f) }
                    setImageDrawable(icon)
                })
            }
            row.addView(TextView(activity).apply {
                text = label
                setTextColor(IosTheme.labelPrimary(activity))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            if (currentPkg == pkg) {
                row.addView(TextView(activity).apply {
                    text = "✓"
                    setTextColor(IosTheme.accentBlue(activity))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
                    typeface = Typeface.DEFAULT_BOLD
                })
            }
            card.addView(row)
            if (!isLast) card.addView(createDivider())
        }

        addAppOption("", activity.getString(R.string.ios_system_default), null, resolved.isEmpty())
        resolved.forEachIndexed { idx, info ->
            val pkg = info.activityInfo.packageName
            val label = info.loadLabel(pm).toString()
            val icon = info.loadIcon(pm)
            addAppOption(pkg, label, icon, idx == resolved.lastIndex)
        }

        val scroll = ScrollView(activity).apply { addView(card) }
        root.addView(scroll)
        pickerDialog.setContentView(root)
        pickerDialog.show()
    }

    private fun resolveAppName(pkg: String): String {
        if (pkg.isEmpty()) return activity.getString(R.string.ios_system_default)
        return try {
            val pm = activity.packageManager
            val info = pm.getApplicationInfo(pkg, 0)
            pm.getApplicationLabel(info).toString()
        } catch (_: Exception) {
            activity.getString(R.string.ios_system_default)
        }
    }

    private fun createQuickAction(label: String, iconRes: Int, onClick: () -> Unit): LinearLayout {
        return LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setPadding(0, IosTheme.dpInt(activity, 12f), 0, IosTheme.dpInt(activity, 12f))
            LiquidGlassDrawable.applyCard(this, activity, 16f)
            setOnClickListener { onClick() }
            addView(ImageView(activity).apply {
                val sz = IosTheme.dpInt(activity, 22f)
                layoutParams = LinearLayout.LayoutParams(sz, sz).apply { bottomMargin = IosTheme.dpInt(activity, 4f) }
                setImageResource(iconRes)
                setColorFilter(IosTheme.accentBlue(activity))
            })
            addView(TextView(activity).apply {
                text = label
                setTextColor(IosTheme.accentBlue(activity))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                maxLines = 1
            })
        }
    }

    private fun createSpacer() = View(activity).apply {
        layoutParams = LinearLayout.LayoutParams(IosTheme.dpInt(activity, 10f), 1)
    }

    private fun createInfoRow(key: String, value: String): LinearLayout {
        return LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = IosTheme.dpInt(activity, 46f)
            setPadding(IosTheme.dpInt(activity, 16f), IosTheme.dpInt(activity, 8f), IosTheme.dpInt(activity, 16f), IosTheme.dpInt(activity, 8f))
            addView(TextView(activity).apply {
                text = key
                setTextColor(IosTheme.labelSecondary(activity))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                layoutParams = LinearLayout.LayoutParams(IosTheme.dpInt(activity, 95f), LinearLayout.LayoutParams.WRAP_CONTENT)
            })
            addView(TextView(activity).apply {
                text = value
                setTextColor(IosTheme.labelPrimary(activity))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                gravity = Gravity.END
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
        }
    }

    private fun createDivider() = View(activity).apply {
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, IosTheme.dpInt(activity, 0.7f).coerceAtLeast(1)).apply {
            marginStart = IosTheme.dpInt(activity, 16f)
        }
        setBackgroundColor(IosTheme.separator(activity))
    }
}
