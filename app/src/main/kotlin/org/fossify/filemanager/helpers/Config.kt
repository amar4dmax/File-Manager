package org.fossify.filemanager.helpers

import android.content.Context
import android.content.res.Configuration
import org.fossify.commons.extensions.getInternalStoragePath
import org.fossify.commons.helpers.BaseConfig
import org.fossify.commons.helpers.VIEW_TYPE_GRID
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

class Config(context: Context) : BaseConfig(context) {
    companion object {
        fun newInstance(context: Context) = Config(context)
    }

    var showHidden: Boolean
        get() = prefs.getBoolean(SHOW_HIDDEN, false)
        set(show) = prefs.edit().putBoolean(SHOW_HIDDEN, show).apply()

    var temporarilyShowHidden: Boolean
        get() = prefs.getBoolean(TEMPORARILY_SHOW_HIDDEN, false)
        set(temporarilyShowHidden) = prefs.edit().putBoolean(TEMPORARILY_SHOW_HIDDEN, temporarilyShowHidden).apply()

    fun shouldShowHidden() = showHidden || temporarilyShowHidden

    var pressBackTwice: Boolean
        get() = prefs.getBoolean(PRESS_BACK_TWICE, true)
        set(pressBackTwice) = prefs.edit().putBoolean(PRESS_BACK_TWICE, pressBackTwice).apply()

    var homeFolder: String
        get(): String {
            var path = prefs.getString(HOME_FOLDER, "")!!
            if (path.isEmpty() || !File(path).isDirectory) {
                path = context.getInternalStoragePath()
                homeFolder = path
            }
            return path
        }
        set(homeFolder) = prefs.edit().putString(HOME_FOLDER, homeFolder).apply()

    fun addFavorite(path: String) {
        val currFavorites = HashSet<String>(favorites)
        currFavorites.add(path)
        favorites = currFavorites
    }

    fun moveFavorite(oldPath: String, newPath: String) {
        if (!favorites.contains(oldPath)) {
            return
        }

        val currFavorites = HashSet<String>(favorites)
        currFavorites.remove(oldPath)
        currFavorites.add(newPath)
        favorites = currFavorites
    }

    fun removeFavorite(path: String) {
        if (!favorites.contains(path)) {
            return
        }

        val currFavorites = HashSet<String>(favorites)
        currFavorites.remove(path)
        favorites = currFavorites
    }

    var isRootAvailable: Boolean
        get() = prefs.getBoolean(IS_ROOT_AVAILABLE, false)
        set(isRootAvailable) = prefs.edit().putBoolean(IS_ROOT_AVAILABLE, isRootAvailable).apply()

    var enableRootAccess: Boolean
        get() = prefs.getBoolean(ENABLE_ROOT_ACCESS, false)
        set(enableRootAccess) = prefs.edit().putBoolean(ENABLE_ROOT_ACCESS, enableRootAccess).apply()

    var editorTextZoom: Float
        get() = prefs.getFloat(EDITOR_TEXT_ZOOM, 1.2f)
        set(editorTextZoom) = prefs.edit().putFloat(EDITOR_TEXT_ZOOM, editorTextZoom).apply()

    fun saveFolderViewType(path: String, value: Int) {
        if (path.isEmpty()) {
            viewType = value
        } else {
            prefs.edit().putInt(VIEW_TYPE_PREFIX + path.lowercase(Locale.getDefault()), value).apply()
        }
    }

    fun getFolderViewType(path: String) = prefs.getInt(VIEW_TYPE_PREFIX + path.lowercase(Locale.getDefault()), viewType)

    fun removeFolderViewType(path: String) {
        prefs.edit().remove(VIEW_TYPE_PREFIX + path.lowercase(Locale.getDefault())).apply()
    }

    fun hasCustomViewType(path: String) = prefs.contains(VIEW_TYPE_PREFIX + path.lowercase(Locale.getDefault()))

    var fileColumnCnt: Int
        get() = prefs.getInt(getFileColumnsField(), getDefaultFileColumnCount())
        set(fileColumnCnt) = prefs.edit().putInt(getFileColumnsField(), fileColumnCnt).apply()

    private fun getFileColumnsField(): String {
        val isPortrait = context.resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT
        return if (isPortrait) {
            FILE_COLUMN_CNT
        } else {
            FILE_LANDSCAPE_COLUMN_CNT
        }
    }

    private fun getDefaultFileColumnCount(): Int {
        val isPortrait = context.resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT
        return if (isPortrait) 3 else 6
    }

    var displayFilenames: Boolean
        get() = prefs.getBoolean(DISPLAY_FILE_NAMES, true)
        set(displayFilenames) = prefs.edit().putBoolean(DISPLAY_FILE_NAMES, displayFilenames).apply()

    var showTabs: Int
        get() = prefs.getInt(SHOW_TABS, ALL_TABS_MASK)
        set(showTabs) = prefs.edit().putInt(SHOW_TABS, showTabs).apply()

    var wasStorageAnalysisTabAdded: Boolean
        get() = prefs.getBoolean(WAS_STORAGE_ANALYSIS_TAB_ADDED, false)
        set(wasStorageAnalysisTabAdded) = prefs.edit().putBoolean(WAS_STORAGE_ANALYSIS_TAB_ADDED, wasStorageAnalysisTabAdded).apply()

    // iOS 27 Liquid Glass transparency slider: 0 (Ultra Clear) -> 50 (Standard) -> 100 (More Tinted)
    var liquidGlassOpacity: Int
        get() = prefs.getInt(LIQUID_GLASS_OPACITY, 50).coerceIn(0, 100)
        set(value) = prefs.edit().putInt(LIQUID_GLASS_OPACITY, value.coerceIn(0, 100)).apply()

    var iosViewInitialized: Boolean
        get() = prefs.getBoolean(IOS_VIEW_INITIALIZED, false)
        set(value) = prefs.edit().putBoolean(IOS_VIEW_INITIALIZED, value).apply()

    fun ensureIosDefaults() {
        if (!iosViewInitialized) {
            iosViewInitialized = true
            viewType = VIEW_TYPE_GRID
            fileColumnCnt = getDefaultFileColumnCount()
            displayFilenames = true
        }
    }

    var locationsExpanded: Boolean
        get() = prefs.getBoolean(LOCATIONS_EXPANDED, true)
        set(value) = prefs.edit().putBoolean(LOCATIONS_EXPANDED, value).apply()

    var favoritesExpanded: Boolean
        get() = prefs.getBoolean(FAVORITES_EXPANDED, true)
        set(value) = prefs.edit().putBoolean(FAVORITES_EXPANDED, value).apply()

    var tagsExpanded: Boolean
        get() = prefs.getBoolean(TAGS_EXPANDED, true)
        set(value) = prefs.edit().putBoolean(TAGS_EXPANDED, value).apply()

    // Custom Folder Colors (iOS 26/27 Customize Folder & Tags)
    private fun getStringMap(key: String): MutableMap<String, String> {
        val raw = prefs.getString(key, "{}") ?: "{}"
        val map = mutableMapOf<String, String>()
        try {
            val json = JSONObject(raw)
            json.keys().forEach { k -> map[k] = json.optString(k, "") }
        } catch (_: Exception) {
        }
        return map
    }

    private fun saveStringMap(key: String, map: Map<String, String>) {
        val json = JSONObject()
        map.forEach { (k, v) -> if (v.isNotEmpty()) json.put(k, v) }
        prefs.edit().putString(key, json.toString()).apply()
    }

    fun getFolderColor(path: String): String = getStringMap(FOLDER_CUSTOM_COLORS)[path] ?: ""

    fun setFolderColor(path: String, colorKey: String) {
        val map = getStringMap(FOLDER_CUSTOM_COLORS)
        if (colorKey.isEmpty() || colorKey == "blue") map.remove(path) else map[path] = colorKey
        saveStringMap(FOLDER_CUSTOM_COLORS, map)
    }

    fun getFolderEmoji(path: String): String = getStringMap(FOLDER_CUSTOM_EMOJIS)[path] ?: ""

    fun setFolderEmoji(path: String, emoji: String) {
        val map = getStringMap(FOLDER_CUSTOM_EMOJIS)
        if (emoji.isEmpty()) map.remove(path) else map[path] = emoji
        saveStringMap(FOLDER_CUSTOM_EMOJIS, map)
    }

    // Tags system (multiple colored tags per file or folder)
    private fun getTagsMap(): MutableMap<String, MutableSet<String>> {
        val raw = prefs.getString(ITEM_TAGS_MAP, "{}") ?: "{}"
        val map = mutableMapOf<String, MutableSet<String>>()
        try {
            val json = JSONObject(raw)
            json.keys().forEach { k ->
                val arr = json.optJSONArray(k) ?: JSONArray()
                val set = mutableSetOf<String>()
                for (i in 0 until arr.length()) {
                    val value = arr.optString(i, "")
                    if (value.isNotEmpty()) set.add(value)
                }
                if (set.isNotEmpty()) map[k] = set
            }
        } catch (_: Exception) {
        }
        return map
    }

    private fun saveTagsMap(map: Map<String, Set<String>>) {
        val json = JSONObject()
        map.forEach { (k, tags) ->
            if (tags.isNotEmpty()) {
                val arr = JSONArray()
                tags.forEach { arr.put(it) }
                json.put(k, arr)
            }
        }
        prefs.edit().putString(ITEM_TAGS_MAP, json.toString()).apply()
    }

    fun getItemTags(path: String): Set<String> = getTagsMap()[path] ?: emptySet()

    fun setItemTags(path: String, tags: Set<String>) {
        val map = getTagsMap()
        if (tags.isEmpty()) map.remove(path) else map[path] = tags.toMutableSet()
        saveTagsMap(map)
    }

    fun toggleItemTag(path: String, tagKey: String) {
        val map = getTagsMap()
        val set = map.getOrPut(path) { mutableSetOf() }
        if (!set.add(tagKey)) set.remove(tagKey)
        if (set.isEmpty()) map.remove(path)
        saveTagsMap(map)
    }

    fun getAllPathsForTag(tagKey: String): List<String> {
        return getTagsMap().filter { it.value.contains(tagKey) && File(it.key).exists() }.keys.toList()
    }

    // iOS 27 "Always Open With" default app per file extension
    fun getAlwaysOpenWithPackage(extension: String): String {
        val key = extension.lowercase(Locale.getDefault())
        return getStringMap(ALWAYS_OPEN_WITH_MAP)[key] ?: ""
    }

    fun setAlwaysOpenWithPackage(extension: String, packageName: String) {
        val key = extension.lowercase(Locale.getDefault())
        if (key.isEmpty()) return
        val map = getStringMap(ALWAYS_OPEN_WITH_MAP)
        if (packageName.isEmpty()) map.remove(key) else map[key] = packageName
        saveStringMap(ALWAYS_OPEN_WITH_MAP, map)
    }

    fun moveItemMetadata(oldPath: String, newPath: String) {
        moveFavorite(oldPath, newPath)
        val colors = getStringMap(FOLDER_CUSTOM_COLORS)
        colors.remove(oldPath)?.let { colors[newPath] = it; saveStringMap(FOLDER_CUSTOM_COLORS, colors) }
        val emojis = getStringMap(FOLDER_CUSTOM_EMOJIS)
        emojis.remove(oldPath)?.let { emojis[newPath] = it; saveStringMap(FOLDER_CUSTOM_EMOJIS, emojis) }
        val tags = getTagsMap()
        tags.remove(oldPath)?.let { tags[newPath] = it; saveTagsMap(tags) }
    }
}
