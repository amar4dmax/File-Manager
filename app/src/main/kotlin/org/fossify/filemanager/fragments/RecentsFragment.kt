package org.fossify.filemanager.fragments

import android.content.ContentResolver
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.provider.MediaStore.Files
import android.provider.MediaStore.Files.FileColumns
import android.util.AttributeSet
import android.util.TypedValue
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.os.bundleOf
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import org.fossify.commons.extensions.areSystemAnimationsEnabled
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.commons.extensions.getDoesFilePathExist
import org.fossify.commons.extensions.getFilenameFromPath
import org.fossify.commons.extensions.getLongValue
import org.fossify.commons.extensions.getMimeType
import org.fossify.commons.extensions.getStringValue
import org.fossify.commons.extensions.normalizeString
import org.fossify.commons.extensions.showErrorToast
import org.fossify.commons.helpers.VIEW_TYPE_GRID
import org.fossify.commons.helpers.VIEW_TYPE_LIST
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.commons.models.FileDirItem
import org.fossify.commons.views.MyGridLayoutManager
import org.fossify.commons.views.MyRecyclerView
import org.fossify.filemanager.R
import org.fossify.filemanager.activities.MainActivity
import org.fossify.filemanager.activities.SimpleActivity
import org.fossify.filemanager.adapters.ItemsAdapter
import org.fossify.filemanager.databinding.RecentsFragmentBinding
import org.fossify.filemanager.extensions.config
import org.fossify.filemanager.extensions.isPathInHiddenFolder
import org.fossify.filemanager.helpers.MAX_COLUMN_COUNT
import org.fossify.filemanager.interfaces.ItemOperationsListener
import org.fossify.filemanager.models.ListItem
import org.fossify.filemanager.ui.IosTheme
import org.fossify.filemanager.ui.LiquidGlassDrawable
import java.io.File
import java.util.Locale

class RecentsFragment(context: Context, attributeSet: AttributeSet) :
    MyViewPagerFragment<MyViewPagerFragment.RecentsInnerBinding>(context, attributeSet),
    ItemOperationsListener {

    private val RECENTS_LIMIT = 80
    private var filesIgnoringSearch = ArrayList<ListItem>()
    private var lastSearchedText = ""
    private var activeFilterKey = "all"
    private var zoomListener: MyRecyclerView.MyZoomListener? = null
    private lateinit var binding: RecentsFragmentBinding

    override fun onFinishInflate() {
        super.onFinishInflate()
        binding = RecentsFragmentBinding.bind(this)
        innerBinding = RecentsInnerBinding(binding)
    }

    override fun setupFragment(activity: SimpleActivity) {
        if (this.activity == null) {
            this.activity = activity
            binding.recentsSwipeRefresh.setOnRefreshListener { refreshFragment() }
            binding.iosRecentsMoreBtn.setOnClickListener { (activity as? MainActivity)?.showGlobalMoreMenu() }
            binding.iosRecentsViewToggle.setOnClickListener {
                val curr = context.config.getFolderViewType("")
                val next = if (curr == VIEW_TYPE_GRID) VIEW_TYPE_LIST else VIEW_TYPE_GRID
                context.config.saveFolderViewType("", next)
                applyIosStyling()
                setupLayoutManager()
            }
            ViewCompat.setOnApplyWindowInsetsListener(binding.iosRecentsHeader) { view, insets ->
                val top = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
                view.setPadding(
                    IosTheme.dpInt(context, 16f),
                    top + IosTheme.dpInt(context, 8f),
                    IosTheme.dpInt(context, 16f),
                    IosTheme.dpInt(context, 10f)
                )
                insets
            }
            buildFilterChips()
            applyIosStyling()
        }

        refreshFragment()
    }

    private fun applyIosStyling() {
        setBackgroundColor(IosTheme.background(context))
        val primary = IosTheme.labelPrimary(context)
        val secondary = IosTheme.labelSecondary(context)
        binding.apply {
            iosRecentsTitle.setTextColor(primary)
            recentsPlaceholder.setTextColor(secondary)
            LiquidGlassDrawable.applyCircle(iosRecentsViewToggle, context, 6f)
            LiquidGlassDrawable.applyCircle(iosRecentsMoreBtn, context, 6f)
            iosRecentsMoreIcon.setColorFilter(primary)
            val isGrid = context.config.getFolderViewType("") == VIEW_TYPE_GRID
            iosRecentsViewIcon.setImageResource(if (isGrid) R.drawable.ic_ios_list else R.drawable.ic_ios_grid)
            iosRecentsViewIcon.setColorFilter(primary)
        }
        buildFilterChips()
    }

    private fun buildFilterChips() {
        val filters = listOf(
            "all" to R.string.ios_filter_all,
            "images" to R.string.images,
            "documents" to R.string.documents,
            "videos" to R.string.videos,
            "audio" to R.string.audio,
            "archives" to R.string.archives
        )
        binding.iosRecentsFilters.removeAllViews()
        val accent = IosTheme.accentBlue(context)
        val isDark = IosTheme.isDarkMode(context)

        filters.forEach { (key, labelRes) ->
            val selected = activeFilterKey == key
            val chip = TextView(context).apply {
                text = context.getString(labelRes)
                setTextColor(if (selected) Color.WHITE else IosTheme.labelPrimary(context))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                typeface = Typeface.create("sans-serif-medium", if (selected) Typeface.BOLD else Typeface.NORMAL)
                setPadding(
                    IosTheme.dpInt(context, 14f),
                    IosTheme.dpInt(context, 7f),
                    IosTheme.dpInt(context, 14f),
                    IosTheme.dpInt(context, 7f)
                )
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = IosTheme.dpInt(context, 8f) }
                background = GradientDrawable().apply {
                    cornerRadius = IosTheme.dp(context, 999f)
                    setColor(
                        if (selected) accent
                        else if (isDark) 0xFF1C1C1E.toInt()
                        else 0xFFE5E5EA.toInt()
                    )
                }
                setOnClickListener {
                    activeFilterKey = key
                    buildFilterChips()
                    applyCurrentFilters()
                }
            }
            binding.iosRecentsFilters.addView(chip)
        }
    }

    private fun applyCurrentFilters() {
        val normalizedQuery = lastSearchedText.normalizeString()
        val filtered = filesIgnoringSearch.filter { item ->
            val matchesQuery = normalizedQuery.isEmpty() || item.mName.normalizeString().contains(normalizedQuery, true)
            val matchesType = matchesFilter(item.mPath, activeFilterKey)
            matchesQuery && matchesType
        }.toMutableList() as ArrayList<ListItem>

        binding.apply {
            (recentsList.adapter as? ItemsAdapter)?.updateItems(filtered, lastSearchedText)
            recentsList.beVisibleIf(filtered.isNotEmpty())
            recentsPlaceholder.beVisibleIf(filtered.isEmpty())
        }
    }

    private fun matchesFilter(path: String, filter: String): Boolean {
        if (filter == "all") return true
        val mime = path.getMimeType().lowercase(Locale.getDefault())
        val ext = path.substringAfterLast(".", "").lowercase(Locale.getDefault())
        return when (filter) {
            "images" -> mime.startsWith("image/")
            "videos" -> mime.startsWith("video/")
            "audio" -> mime.startsWith("audio/")
            "documents" -> mime.startsWith("text/") || ext in setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "rtf", "csv", "json")
            "archives" -> ext in setOf("zip", "rar", "7z", "tar", "gz")
            else -> true
        }
    }

    override fun refreshFragment() {
        ensureBackgroundThread {
            getRecents { recents ->
                filesIgnoringSearch = recents
                binding.recentsSwipeRefresh.isRefreshing = false
                if (binding.recentsList.adapter == null) {
                    addItems(recents, true)
                }
                applyCurrentFilters()

                if (context != null && currentViewType != context!!.config.getFolderViewType("")) {
                    setupLayoutManager()
                }
            }
        }
    }

    private fun addItems(recents: ArrayList<ListItem>, forceRefresh: Boolean) {
        if (!forceRefresh && recents.hashCode() == (binding.recentsList.adapter as? ItemsAdapter)?.listItems.hashCode()) {
            return
        }

        ItemsAdapter(activity as SimpleActivity, recents, this, binding.recentsList, isPickMultipleIntent, binding.recentsSwipeRefresh, false) {
            clickedPath((it as FileDirItem).path)
        }.apply {
            setupZoomListener(zoomListener)
            binding.recentsList.adapter = this
        }

        if (context.areSystemAnimationsEnabled) {
            binding.recentsList.scheduleLayoutAnimation()
        }
    }

    override fun onResume(textColor: Int) {
        applyIosStyling()
        getRecyclerAdapter()?.apply {
            updatePrimaryColor()
            updateTextColor(IosTheme.labelPrimary(context))
            initDrawables()
            notifyDataSetChanged()
        }

        binding.recentsSwipeRefresh.isEnabled = lastSearchedText.isEmpty() && activity?.config?.enablePullToRefresh != false
    }

    private fun setupLayoutManager() {
        if (context!!.config.getFolderViewType("") == VIEW_TYPE_GRID) {
            currentViewType = VIEW_TYPE_GRID
            setupGridLayoutManager()
        } else {
            currentViewType = VIEW_TYPE_LIST
            setupListLayoutManager()
        }

        binding.recentsList.adapter = null
        initZoomListener()
        addItems(ArrayList(filesIgnoringSearch), true)
        applyCurrentFilters()
    }

    private fun setupGridLayoutManager() {
        val layoutManager = binding.recentsList.layoutManager as MyGridLayoutManager
        layoutManager.spanCount = context?.config?.fileColumnCnt ?: 3
    }

    private fun setupListLayoutManager() {
        val layoutManager = binding.recentsList.layoutManager as MyGridLayoutManager
        layoutManager.spanCount = 1
        zoomListener = null
    }

    private fun initZoomListener() {
        if (context?.config?.getFolderViewType("") == VIEW_TYPE_GRID) {
            val layoutManager = binding.recentsList.layoutManager as MyGridLayoutManager
            zoomListener = object : MyRecyclerView.MyZoomListener {
                override fun zoomIn() {
                    if (layoutManager.spanCount > 1) {
                        reduceColumnCount()
                        getRecyclerAdapter()?.finishActMode()
                    }
                }

                override fun zoomOut() {
                    if (layoutManager.spanCount < MAX_COLUMN_COUNT) {
                        increaseColumnCount()
                        getRecyclerAdapter()?.finishActMode()
                    }
                }
            }
        } else {
            zoomListener = null
        }
    }

    private fun getRecents(callback: (recents: ArrayList<ListItem>) -> Unit) {
        val showHidden = context?.config?.shouldShowHidden() ?: return
        val listItems = arrayListOf<ListItem>()

        val uri = Files.getContentUri("external")
        val projection = arrayOf(
            FileColumns.DATA,
            FileColumns.DISPLAY_NAME,
            FileColumns.DATE_MODIFIED,
            FileColumns.SIZE
        )

        try {
            val queryArgs = bundleOf(
                ContentResolver.QUERY_ARG_LIMIT to RECENTS_LIMIT,
                ContentResolver.QUERY_ARG_SORT_COLUMNS to arrayOf(FileColumns.DATE_MODIFIED),
                ContentResolver.QUERY_ARG_SORT_DIRECTION to ContentResolver.QUERY_SORT_DIRECTION_DESCENDING
            )

            context?.contentResolver?.query(uri, projection, queryArgs, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    do {
                        val path = cursor.getStringValue(FileColumns.DATA)
                        if (File(path).isDirectory) continue

                        val name = cursor.getStringValue(FileColumns.DISPLAY_NAME) ?: path.getFilenameFromPath()
                        val size = cursor.getLongValue(FileColumns.SIZE)
                        val modified = cursor.getLongValue(FileColumns.DATE_MODIFIED) * 1000
                        val isHiddenFile = name.startsWith(".")
                        val shouldShow = showHidden || (!isHiddenFile && !path.isPathInHiddenFolder())
                        if (shouldShow && activity?.getDoesFilePathExist(path) == true) {
                            if (wantedMimeTypes.any { isProperMimeType(it, path, false) }) {
                                listItems.add(ListItem(path, name, false, 0, size, modified, false, false))
                            }
                        }
                    } while (cursor.moveToNext())
                }
            }
        } catch (e: Exception) {
            activity?.showErrorToast(e)
        }

        activity?.runOnUiThread {
            callback(listItems)
        }
    }

    private fun getRecyclerAdapter() = binding.recentsList.adapter as? ItemsAdapter

    override fun toggleFilenameVisibility() {
        getRecyclerAdapter()?.updateDisplayFilenamesInGrid()
    }

    private fun increaseColumnCount() {
        if (currentViewType == VIEW_TYPE_GRID) {
            context!!.config.fileColumnCnt += 1
            (activity as? MainActivity)?.updateFragmentColumnCounts()
        }
    }

    private fun reduceColumnCount() {
        if (currentViewType == VIEW_TYPE_GRID) {
            context!!.config.fileColumnCnt -= 1
            (activity as? MainActivity)?.updateFragmentColumnCounts()
        }
    }

    override fun columnCountChanged() {
        (binding.recentsList.layoutManager as MyGridLayoutManager).spanCount = context!!.config.fileColumnCnt
        getRecyclerAdapter()?.notifyItemRangeChanged(0, filesIgnoringSearch.size)
    }

    override fun setupFontSize() {
        getRecyclerAdapter()?.updateFontSizes()
    }

    override fun setupDateTimeFormat() {
        getRecyclerAdapter()?.updateDateTimeFormat()
    }

    override fun selectedPaths(paths: ArrayList<String>) {
        (activity as MainActivity).pickedPaths(paths)
    }

    override fun deleteFiles(files: ArrayList<FileDirItem>) {
        handleFileDeleting(files, false)
    }

    override fun searchQueryChanged(text: String) {
        lastSearchedText = text
        binding.recentsSwipeRefresh.isEnabled = lastSearchedText.isEmpty() && activity?.config?.enablePullToRefresh != false
        applyCurrentFilters()
    }

    override fun finishActMode() {
        getRecyclerAdapter()?.finishActMode()
    }
}
