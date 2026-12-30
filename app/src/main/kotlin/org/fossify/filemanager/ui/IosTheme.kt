package org.fossify.filemanager.ui

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import org.fossify.filemanager.R
import org.fossify.filemanager.extensions.config

data class IosTag(val key: String, val labelResId: Int, val colorHex: Int)

data class IosFolderColor(
    val key: String,
    val labelResId: Int,
    val topColor: Int,
    val midColor: Int,
    val bottomColor: Int,
    val backColor: Int,
    val dotColor: Int
)

object IosTheme {

    val tags = listOf(
        IosTag("red", R.string.tag_red, 0xFFFF3B30.toInt()),
        IosTag("orange", R.string.tag_orange, 0xFFFF9500.toInt()),
        IosTag("yellow", R.string.tag_yellow, 0xFFFFCC00.toInt()),
        IosTag("green", R.string.tag_green, 0xFF34C759.toInt()),
        IosTag("blue", R.string.tag_blue, 0xFF007AFF.toInt()),
        IosTag("purple", R.string.tag_purple, 0xFFAF52DE.toInt()),
        IosTag("gray", R.string.tag_gray, 0xFF8E8E93.toInt())
    )

    val folderColors = listOf(
        IosFolderColor("blue", R.string.tag_blue, 0xFF7BCEFF.toInt(), 0xFF2EA0FA.toInt(), 0xFF0E74EC.toInt(), 0xFF2585ED.toInt(), 0xFF007AFF.toInt()),
        IosFolderColor("red", R.string.tag_red, 0xFFFF8F85.toInt(), 0xFFFF4F42.toInt(), 0xFFD92D20.toInt(), 0xFFE03A2E.toInt(), 0xFFFF3B30.toInt()),
        IosFolderColor("orange", R.string.tag_orange, 0xFFFFC870.toInt(), 0xFFFF9F1A.toInt(), 0xFFE07600.toInt(), 0xFFE58208.toInt(), 0xFFFF9500.toInt()),
        IosFolderColor("yellow", R.string.tag_yellow, 0xFFFFE77A.toInt(), 0xFFFFCC00.toInt(), 0xFFDDA200.toInt(), 0xFFE2AE00.toInt(), 0xFFFFCC00.toInt()),
        IosFolderColor("green", R.string.tag_green, 0xFF86E89E.toInt(), 0xFF34C759.toInt(), 0xFF1E9B40.toInt(), 0xFF25A848.toInt(), 0xFF34C759.toInt()),
        IosFolderColor("teal", R.string.tag_teal, 0xFF85E1EE.toInt(), 0xFF30B0C7.toInt(), 0xFF148196.toInt(), 0xFF1C90A6.toInt(), 0xFF30B0C7.toInt()),
        IosFolderColor("indigo", R.string.tag_indigo, 0xFFA2A0FF.toInt(), 0xFF5856D6.toInt(), 0xFF3A38B0.toInt(), 0xFF4745BE.toInt(), 0xFF5856D6.toInt()),
        IosFolderColor("purple", R.string.tag_purple, 0xFFD79CF5.toInt(), 0xFFAF52DE.toInt(), 0xFF852EB2.toInt(), 0xFF933ABF.toInt(), 0xFFAF52DE.toInt()),
        IosFolderColor("pink", R.string.tag_pink, 0xFFFF88A2.toInt(), 0xFFFF2D55.toInt(), 0xFFCC173D.toInt(), 0xFFD82047.toInt(), 0xFFFF2D55.toInt()),
        IosFolderColor("gray", R.string.tag_gray, 0xFFC7C7CC.toInt(), 0xFF8E8E93.toInt(), 0xFF636366.toInt(), 0xFF727276.toInt(), 0xFF8E8E93.toInt())
    )

    val folderEmojis = listOf(
        "", "⭐", "❤️", "💼", "🏠", "📁", "📷", "🎬",
        "🎵", "📚", "💻", "🎮", "🔒", "✈️", "📝", "💰",
        "🎨", "⚙️", "📥", "🔥", "☁️", "🧩", "🎓", "🛒"
    )

    fun getFolderColorByKey(key: String?): IosFolderColor {
        return folderColors.firstOrNull { it.key == key } ?: folderColors.first()
    }

    fun getTagByKey(key: String?): IosTag? = tags.firstOrNull { it.key == key }

    fun isDarkMode(context: Context): Boolean {
        val uiMode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return uiMode == Configuration.UI_MODE_NIGHT_YES
    }

    fun background(context: Context): Int =
        if (isDarkMode(context)) 0xFF000000.toInt() else 0xFFF2F2F7.toInt()

    fun cardBackground(context: Context): Int =
        if (isDarkMode(context)) 0xFF1C1C1E.toInt() else 0xFFFFFFFF.toInt()

    fun tertiaryBackground(context: Context): Int =
        if (isDarkMode(context)) 0xFF2C2C2E.toInt() else 0xFFE9E9EE.toInt()

    fun labelPrimary(context: Context): Int =
        if (isDarkMode(context)) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()

    fun labelSecondary(context: Context): Int =
        if (isDarkMode(context)) 0xFF98989D.toInt() else 0xFF8E8E93.toInt()

    fun labelTertiary(context: Context): Int =
        if (isDarkMode(context)) 0xFF636366.toInt() else 0xFFAEAEB2.toInt()

    fun separator(context: Context): Int =
        if (isDarkMode(context)) 0x4A545458 else 0x1F3C3C43

    fun accentBlue(context: Context): Int =
        if (isDarkMode(context)) 0xFF0A84FF.toInt() else 0xFF007AFF.toInt()

    fun destructive(context: Context): Int =
        if (isDarkMode(context)) 0xFFFF453A.toInt() else 0xFFFF3B30.toInt()

    fun glassOpacityFraction(context: Context): Float =
        context.config.liquidGlassOpacity / 100f

    fun withAlpha(color: Int, alpha: Int): Int {
        return Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
    }

    fun dp(context: Context, value: Float): Float =
        value * context.resources.displayMetrics.density

    fun dpInt(context: Context, value: Float): Int =
        dp(context, value).toInt()
}
