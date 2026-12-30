package org.fossify.filemanager.fragments

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Environment
import android.os.Parcelable
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.GridLayoutManager
import org.fossify.commons.activities.BaseSimpleActivity
import org.fossify.commons.dialogs.StoragePickerDialog
import org.fossify.commons.extensions.adjustAlpha
import org.fossify.commons.extensions.areSystemAnimationsEnabled
import org.fossify.commons.extensions.beGone
import org.fossify.commons.extensions.beVisible
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.commons.extensions.getAndroidSAFFileItems
import org.fossify.commons.extensions.getDirectChildrenCount
import org.fossify.commons.extensions.getFilenameFromPath
import org.fossify.commons.extensions.getFolderLastModifieds
import org.fossify.commons.extensions.getOTGItems
import org.fossify.commons.extensions.getParentPath
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.getProperSize
import org.fossify.commons.extensions.getTextSize
import org.fossify.commons.extensions.handleAndroidSAFDialog
import org.fossify.commons.extensions.humanizePath
import org.fossify.commons.extensions.internalStoragePath
import org.fossify.commons.extensions.isPathOnOTG
import org.fossify.commons.extensions.isRestrictedSAFOnlyRoot
import org.fossify.commons.extensions.normalizeString
import org.fossify.commons.extensions.sdCardPath
import org.fossify.commons.extensions.toast
import org.fossify.commons.helpers.LOWER_ALPHA
import org.fossify.commons.helpers.SORT_BY_SIZE
import org.fossify.commons.helpers.TAB_STORAGE_ANALYSIS
import org.fossify.commons.helpers.VIEW_TYPE_GRID
import org.fossify.commons.helpers.VIEW_TYPE_LIST
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.commons.models.FileDirItem
import org.fossify.commons.views.Breadcrumbs
import org.fossify.commons.views.MyGridLayoutManager
import org.fossify.commons.views.MyRecyclerView
import org.fossify.filemanager.R
import org.fossify.filemanager.activities.MainActivity
import org.fossify.filemanager.activities.SimpleActivity
import org.fossify.filemanager.adapters.ItemsAdapter
import org.fossify.filemanager.databinding.ItemsFragmentBinding
import org.fossify.filemanager.dialogs.CreateNewItemDialog
import org.fossify.filemanager.dialogs.IosCustomizeFolderSheet
import org.fossify.filemanager.extensions.config
import org.fossify.filemanager.extensions.isPathOnRoot
import org.fossify.filemanager.helpers.MAX_COLUMN_COUNT
import org.fossify.filemanager.helpers.RootHelpers
import org.fossify.filemanager.interfaces.ItemOperationsListener
import org.fossify.filemanager.models.ListItem
import org.fossify.filemanager.ui.IosFolderDrawable
import org.fossify.filemanager.ui.IosTheme
import org.fossify.filemanager.ui.LiquidGlassDrawable
import java.io.File

class ItemsFragment(context: Context, attributeSet: AttributeSet) :
    MyViewPagerFragment<MyViewPagerFragment.ItemsInnerBinding>(context, attributeSet),
    ItemOperationsListener,
    Breadcrumbs.BreadcrumbsListener {

    private var showHidden = false
    private var lastSearchedText = ""
    private var scrollStates = HashMap<String, Parcelable>()
    private var zoomListener: MyRecyclerView.MyZoomListener? = null

    private var storedItems = ArrayList<ListItem>()
    private var itemsIgnoringSearch = ArrayList<ListItem>()
    private lateinit var binding: ItemsFragmentBinding

    private var showingBrowseHome = true
    private var activeTagFilter: String? = null

    override fun onFinishInflate() {
        super.onFinishInflate()
        binding = ItemsFragmentBinding.bind(this)
        innerBinding = ItemsInnerBinding(binding)
    }

    override fun setupFragment(activity: SimpleActivity) {
        if (this.activity == null) {
            this.activity = activity
            binding.apply {
                breadcrumbs.listener = this@ItemsFragment
                itemsSwipeRefresh.setOnRefreshListener { refreshFragment() }

                ViewCompat.setOnApplyWindowInsetsListener(iosBrowseHomeScroll) { view, insets ->
                    val top = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
                    view.setPadding(0, top, 0, IosTheme.dpInt(context, 108f))
                    insets
                }
                ViewCompat.setOnApplyWindowInsetsListener(iosDirHeader) { view, insets ->
                    val top = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
                    view.setPadding(
                        IosTheme.dpInt(context, 14f),
                        top + IosTheme.dpInt(context, 8f),
                        IosTheme.dpInt(context, 14f),
                        IosTheme.dpInt(context, 8f)
                    )
                    insets
                }

                iosBrowseMoreBtn.setOnClickListener { (activity as? MainActivity)?.showGlobalMoreMenu() }
                iosDirMoreBtn.setOnClickListener { (activity as? MainActivity)?.showGlobalMoreMenu() }
                iosDirBackBtn.setOnClickListener { handleBackPress() }
                iosDirAddBtn.setOnClickListener {
                    if (isCreateDocumentIntent) {
                        (activity as MainActivity).createDocumentConfirmed(currentPath)
                    } else if (activeTagFilter == null) {
                        createNewItem()
                    }
                }
                iosDirViewToggleBtn.setOnClickListener { toggleQuickViewMode() }
            }
            applyIosStyling()
            if (isCreateDocumentIntent) {
                openPath(context.config.homeFolder)
            } else {
                showBrowseHome()
            }
        }
    }

    fun isShowingBrowseHome(): Boolean = showingBrowseHome

    fun handleBackPress(): Boolean {
        if (showingBrowseHome) return false
        if (activeTagFilter != null) {
            showBrowseHome()
            return true
        }
        if (binding.breadcrumbs.getItemCount() <= 1) {
            showBrowseHome()
            return true
        }
        binding.breadcrumbs.removeBreadcrumb()
        openPath(binding.breadcrumbs.getLastItem().path)
        return true
    }

    fun showBrowseHome() {
        showingBrowseHome = true
        activeTagFilter = null
        binding.iosBrowseHomeScroll.beVisible()
        binding.iosDirBrowser.beGone()
        getRecyclerAdapter()?.finishActMode()
        applyIosStyling()
        buildBrowseHomeSections()
    }

    fun refreshBrowseHomeIfNeeded() {
        if (showingBrowseHome) {
            buildBrowseHomeSections()
        } else {
            refreshFragment()
        }
    }

    private fun toggleQuickViewMode() {
        val path = if (activeTagFilter != null) "" else currentPath
        val curr = context.config.getFolderViewType(path)
        val next = if (curr == VIEW_TYPE_GRID) VIEW_TYPE_LIST else VIEW_TYPE_GRID
        context.config.saveFolderViewType(path, next)
        updateViewToggleIcon()
        setupLayoutManager()
    }

    private fun updateViewToggleIcon() {
        val path = if (activeTagFilter != null) "" else currentPath
        val isGrid = context.config.getFolderViewType(path) == VIEW_TYPE_GRID
        binding.iosDirViewToggleIcon.setImageResource(if (isGrid) R.drawable.ic_ios_list else R.drawable.ic_ios_grid)
    }

    private fun applyIosStyling() {
        val primary = IosTheme.labelPrimary(context)
        val secondary = IosTheme.labelSecondary(context)
        val accent = IosTheme.accentBlue(context)
        val bg = IosTheme.background(context)

        setBackgroundColor(bg)
        binding.apply {
            iosBrowseTitle.setTextColor(primary)
            iosDirTitle.setTextColor(primary)
            iosDirSubtitle.setTextColor(secondary)
            itemsPlaceholder.setTextColor(secondary)
            itemsPlaceholder2.setTextColor(secondary)

            LiquidGlassDrawable.applyCircle(iosBrowseMoreBtn, context, 6f)
            LiquidGlassDrawable.applyCircle(iosDirBackBtn, context, 6f)
            LiquidGlassDrawable.applyCircle(iosDirViewToggleBtn, context, 6f)
            LiquidGlassDrawable.applyCircle(iosDirAddBtn, context, 6f)
            LiquidGlassDrawable.applyCircle(iosDirMoreBtn, context, 6f)

            iosBrowseMoreIcon.setColorFilter(primary)
            iosDirBackIcon.setColorFilter(accent)
            iosDirViewToggleIcon.setColorFilter(primary)
            iosDirAddIcon.setColorFilter(primary)
            iosDirMoreIcon.setColorFilter(primary)
            updateViewToggleIcon()
        }
    }

    private fun buildBrowseHomeSections() {
        val container = binding.iosBrowseSectionsContainer
        container.removeAllViews()
        val isDark = IosTheme.isDarkMode(context)

        // SECTION 1: LOCATIONS
        val locationsExpanded = context.config.locationsExpanded
        container.addView(createCollapsibleHeader(context.getString(R.string.ios_locations), locationsExpanded) {
            context.config.locationsExpanded = !locationsExpanded
            buildBrowseHomeSections()
        })
        if (locationsExpanded) {
            val locCard = createGroupedCard()
            val internalPath = context.internalStoragePath
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val documentsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
            val sdPath = context.sdCardPath
            val otgPath = context.config.OTGPath

            data class LocEntry(val title: String, val iconRes: Int, val tint: Int, val onClick: () -> Unit)
            val entries = mutableListOf(
                LocEntry(context.getString(R.string.ios_on_my_phone), R.drawable.ic_ios_phone, IosTheme.accentBlue(context)) {
                    openPath(internalPath)
                }
            )
            if (downloadsDir != null && downloadsDir.exists()) {
                entries.add(LocEntry(context.getString(R.string.downloads), R.drawable.ic_ios_download, IosTheme.accentBlue(context)) {
                    openPath(downloadsDir.absolutePath)
                })
            }
            if (documentsDir != null && documentsDir.exists()) {
                entries.add(LocEntry(context.getString(R.string.documents), R.drawable.ic_ios_document, IosTheme.accentBlue(context)) {
                    openPath(documentsDir.absolutePath)
                })
            }
            if (sdPath.isNotEmpty() && File(sdPath).exists()) {
                entries.add(LocEntry(context.getString(R.string.sd_card), R.drawable.ic_ios_sdcard, IosTheme.accentBlue(context)) {
                    openPath(sdPath)
                })
            }
            if (otgPath.isNotEmpty() && File(otgPath).exists()) {
                entries.add(LocEntry(context.getString(R.string.ios_external_drive), R.drawable.ic_ios_sdcard, 0xFF34C759.toInt()) {
                    openPath(otgPath)
                })
            }
            entries.add(LocEntry(context.getString(R.string.storage_analysis), R.drawable.ic_ios_storage_tab, 0xFF5856D6.toInt()) {
                (activity as? MainActivity)?.selectTabById(TAB_STORAGE_ANALYSIS)
            })

            entries.forEachIndexed { idx, entry ->
                locCard.addView(createBrowseRow(entry.title, null, entry.iconRes, entry.tint, null, entry.onClick))
                if (idx < entries.lastIndex) locCard.addView(createRowDivider(58f))
            }
            container.addView(locCard)
        }

        // SECTION 2: FAVORITES
        val favsExpanded = context.config.favoritesExpanded
        container.addView(createCollapsibleHeader(context.getString(R.string.ios_favorites), favsExpanded) {
            context.config.favoritesExpanded = !favsExpanded
            buildBrowseHomeSections()
        })
        if (favsExpanded) {
            val favCard = createGroupedCard()
            val favs = context.config.favorites.filter { File(it).exists() }.sorted()
            if (favs.isEmpty()) {
                favCard.addView(TextView(context).apply {
                    text = context.getString(R.string.ios_no_favorites_hint)
                    setTextColor(IosTheme.labelSecondary(context))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                    setPadding(IosTheme.dpInt(context, 16f), IosTheme.dpInt(context, 16f), IosTheme.dpInt(context, 16f), IosTheme.dpInt(context, 16f))
                })
            } else {
                favs.forEachIndexed { idx, favPath ->
                    val folderDrawable = IosFolderDrawable(
                        IosTheme.getFolderColorByKey(context.config.getFolderColor(favPath)),
                        context.config.getFolderEmoji(favPath),
                        isDark
                    )
                    val row = createBrowseRow(
                        title = favPath.getFilenameFromPath(),
                        subtitle = null,
                        iconRes = null,
                        tint = null,
                        customDrawable = folderDrawable,
                        onClick = { openPath(favPath) }
                    )
                    row.setOnLongClickListener {
                        IosCustomizeFolderSheet(activity!!, favPath) {
                            buildBrowseHomeSections()
                        }.show()
                        true
                    }
                    favCard.addView(row)
                    if (idx < favs.lastIndex) favCard.addView(createRowDivider(58f))
                }
            }
            container.addView(favCard)
        }

        // SECTION 3: TAGS (iOS 26/27 7 Colored Tag Dots)
        val tagsExpanded = context.config.tagsExpanded
        container.addView(createCollapsibleHeader(context.getString(R.string.ios_tags), tagsExpanded) {
            context.config.tagsExpanded = !tagsExpanded
            buildBrowseHomeSections()
        })
        if (tagsExpanded) {
            val tagsCard = createGroupedCard()
            IosTheme.tags.forEachIndexed { idx, tag ->
                val count = context.config.getAllPathsForTag(tag.key).size
                val dotDrawable = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(tag.colorHex)
                }
                val row = createBrowseRow(
                    title = context.getString(tag.labelResId),
                    subtitle = if (count > 0) count.toString() else null,
                    iconRes = null,
                    tint = null,
                    customDrawable = dotDrawable,
                    iconSizeDp = 16f,
                    onClick = { openTagFilter(tag.key) }
                )
                tagsCard.addView(row)
                if (idx < IosTheme.tags.lastIndex) tagsCard.addView(createRowDivider(52f))
            }
            container.addView(tagsCard)
        }
    }

    private fun openTagFilter(tagKey: String) {
        val tag = IosTheme.getTagByKey(tagKey) ?: return
        showingBrowseHome = false
        activeTagFilter = tagKey
        binding.apply {
            iosBrowseHomeScroll.beGone()
            iosDirBrowser.beVisible()
            breadcrumbs.beGone()
            iosDirAddBtn.beGone()
            iosDirTitle.text = context.getString(tag.labelResId)
        }
        applyIosStyling()
        showProgressBar()
        ensureBackgroundThread {
            val paths = context.config.getAllPathsForTag(tagKey)
            val listItems = ArrayList<ListItem>()
            paths.forEach { p ->
                val f = File(p)
                if (f.exists()) {
                    val item = getListItemFromFile(f, false, HashMap(), true)
                    if (item != null) listItems.add(item)
                }
            }
            activity?.runOnUiThread {
                binding.iosDirSubtitle.text = resources.getQuantityString(R.plurals.items, listItems.size, listItems.size)
                itemsIgnoringSearch = listItems
                addItems(listItems, true)
                binding.itemsPlaceholder.beVisibleIf(listItems.isEmpty())
                hideProgressBar()
            }
        }
    }

    private fun createCollapsibleHeader(title: String, expanded: Boolean, onToggle: () -> Unit): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(IosTheme.dpInt(context, 4f), IosTheme.dpInt(context, 18f), IosTheme.dpInt(context, 4f), IosTheme.dpInt(context, 8f))
            setOnClickListener { onToggle() }
            addView(TextView(context).apply {
                text = title
                setTextColor(IosTheme.labelPrimary(context))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            addView(ImageView(context).apply {
                val sz = IosTheme.dpInt(context, 18f)
                layoutParams = LinearLayout.LayoutParams(sz, sz)
                setImageResource(if (expanded) R.drawable.ic_ios_chevron_down else R.drawable.ic_ios_chevron_right)
                setColorFilter(IosTheme.accentBlue(context))
            })
        }
    }

    private fun createGroupedCard(): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = IosTheme.dpInt(context, 6f)
            }
            LiquidGlassDrawable.applyCard(this, context, 20f)
        }
    }

    private fun createBrowseRow(
        title: String,
        subtitle: String?,
        iconRes: Int?,
        tint: Int?,
        customDrawable: android.graphics.drawable.Drawable? = null,
        iconSizeDp: Float = 26f,
        onClick: () -> Unit
    ): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = IosTheme.dpInt(context, 52f)
            setPadding(IosTheme.dpInt(context, 16f), 0, IosTheme.dpInt(context, 14f), 0)
            isClickable = true
            isFocusable = true
            val outVal = TypedValue()
            context.theme.resolveAttribute(android.R.attr.selectableItemBackground, outVal, true)
            foreground = context.getDrawable(outVal.resourceId)
            setOnClickListener { onClick() }

            val iconWrapper = android.widget.FrameLayout(context).apply {
                val ws = IosTheme.dpInt(context, 30f)
                layoutParams = LinearLayout.LayoutParams(ws, ws).apply {
                    marginEnd = IosTheme.dpInt(context, 12f)
                }
            }
            val iv = ImageView(context).apply {
                val sz = IosTheme.dpInt(context, iconSizeDp)
                layoutParams = android.widget.FrameLayout.LayoutParams(sz, sz, Gravity.CENTER)
                if (customDrawable != null) {
                    setImageDrawable(customDrawable)
                } else if (iconRes != null) {
                    setImageResource(iconRes)
                    if (tint != null) setColorFilter(tint)
                }
            }
            iconWrapper.addView(iv)
            addView(iconWrapper)

            addView(TextView(context).apply {
                text = title
                setTextColor(IosTheme.labelPrimary(context))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })

            if (!subtitle.isNullOrEmpty()) {
                addView(TextView(context).apply {
                    text = subtitle
                    setTextColor(IosTheme.labelSecondary(context))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                    setPadding(0, 0, IosTheme.dpInt(context, 8f), 0)
                })
            }

            addView(ImageView(context).apply {
                val sz = IosTheme.dpInt(context, 16f)
                layoutParams = LinearLayout.LayoutParams(sz, sz)
                setImageResource(R.drawable.ic_ios_chevron_right)
                setColorFilter(IosTheme.labelTertiary(context))
            })
        }
    }

    private fun createRowDivider(startMarginDp: Float): View {
        return View(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                IosTheme.dpInt(context, 0.7f).coerceAtLeast(1)
            ).apply { marginStart = IosTheme.dpInt(context, startMarginDp) }
            setBackgroundColor(IosTheme.separator(context))
        }
    }

    override fun onResume(textColor: Int) {
        applyIosStyling()
        if (showingBrowseHome) {
            buildBrowseHomeSections()
        }
        getRecyclerAdapter()?.apply {
            updatePrimaryColor()
            updateTextColor(IosTheme.labelPrimary(context))
            initDrawables()
            notifyDataSetChanged()
        }

        binding.apply {
            val accent = IosTheme.accentBlue(context)
            itemsFastscroller.updateColors(accent)
            progressBar.setIndicatorColor(accent)
            progressBar.trackColor = accent.adjustAlpha(LOWER_ALPHA)

            if (currentPath != "") {
                breadcrumbs.updateColor(IosTheme.labelSecondary(context))
            }

            itemsSwipeRefresh.isEnabled = lastSearchedText.isEmpty() && activity?.config?.enablePullToRefresh != false
        }
    }

    override fun setupFontSize() {
        getRecyclerAdapter()?.updateFontSizes()
        if (currentPath != "") {
            binding.breadcrumbs.updateFontSize(context!!.getTextSize(), false)
        }
    }

    override fun setupDateTimeFormat() {
        getRecyclerAdapter()?.updateDateTimeFormat()
    }

    override fun finishActMode() {
        getRecyclerAdapter()?.finishActMode()
    }

    fun openPath(path: String, forceRefresh: Boolean = false) {
        if ((activity as? BaseSimpleActivity)?.isAskingPermissions == true) {
            return
        }

        showingBrowseHome = false
        activeTagFilter = null
        binding.apply {
            iosBrowseHomeScroll.beGone()
            iosDirBrowser.beVisible()
            breadcrumbs.beVisible()
            iosDirAddBtn.beVisible()
        }

        var realPath = path.trimEnd('/')
        if (realPath.isEmpty()) {
            realPath = "/"
        }

        binding.iosDirTitle.text = if (realPath == context.internalStoragePath) {
            context.getString(R.string.ios_on_my_phone)
        } else {
            realPath.getFilenameFromPath().ifEmpty { realPath }
        }
        updateViewToggleIcon()

        scrollStates[currentPath] = getScrollState()!!
        currentPath = realPath
        showHidden = context!!.config.shouldShowHidden()
        showProgressBar()
        getItems(currentPath) { originalPath, listItems ->
            if (currentPath != originalPath) {
                return@getItems
            }

            FileDirItem.sorting = context!!.config.getFolderSorting(currentPath)
            listItems.sort()

            itemsIgnoringSearch = listItems
            activity?.runOnUiThread {
                val visibleCount = listItems.count { !it.isSectionTitle && !it.isGridTypeDivider }
                binding.iosDirSubtitle.text = resources.getQuantityString(R.plurals.items, visibleCount, visibleCount)
                binding.itemsPlaceholder.beVisibleIf(listItems.isEmpty())
                (activity as? MainActivity)?.refreshMenuItems()
                addItems(listItems, forceRefresh)
                if (context != null && currentViewType != context!!.config.getFolderViewType(currentPath)) {
                    setupLayoutManager()
                }
                hideProgressBar()
            }
        }
    }

    private fun addItems(items: ArrayList<ListItem>, forceRefresh: Boolean = false) {
        activity?.runOnUiThread {
            binding.itemsSwipeRefresh.isRefreshing = false
            if (activeTagFilter == null) {
                binding.breadcrumbs.setBreadcrumb(currentPath)
            }
            if (!forceRefresh && items.hashCode() == storedItems.hashCode()) {
                return@runOnUiThread
            }

            storedItems = items
            if (binding.itemsList.adapter == null) {
                binding.breadcrumbs.updateFontSize(context!!.getTextSize() * 0.85f, true)
            }

            ItemsAdapter(activity as SimpleActivity, storedItems, this, binding.itemsList, isPickMultipleIntent, binding.itemsSwipeRefresh) {
                if ((it as? ListItem)?.isSectionTitle == true) {
                    openDirectory(it.mPath)
                    searchClosed()
                } else {
                    itemClicked(it as FileDirItem)
                }
            }.apply {
                setupZoomListener(zoomListener)
                binding.itemsList.adapter = this
            }

            if (context.areSystemAnimationsEnabled) {
                binding.itemsList.scheduleLayoutAnimation()
            }

            getRecyclerLayoutManager().onRestoreInstanceState(scrollStates[currentPath])
        }
    }

    private fun getScrollState() = getRecyclerLayoutManager().onSaveInstanceState()

    private fun getRecyclerLayoutManager() = (binding.itemsList.layoutManager as MyGridLayoutManager)

    @SuppressLint("NewApi")
    private fun getItems(path: String, callback: (originalPath: String, items: ArrayList<ListItem>) -> Unit) {
        ensureBackgroundThread {
            if (activity?.isDestroyed == false && activity?.isFinishing == false) {
                val config = context!!.config
                if (context.isRestrictedSAFOnlyRoot(path)) {
                    activity?.runOnUiThread { hideProgressBar() }
                    activity?.handleAndroidSAFDialog(path, openInSystemAppAllowed = true) {
                        if (!it) {
                            activity?.toast(R.string.no_storage_permissions)
                            return@handleAndroidSAFDialog
                        }
                        context.getAndroidSAFFileItems(path, context.config.shouldShowHidden(), true) { fileItems ->
                            callback(path, getListItemsFromFileDirItems(fileItems))
                        }
                    }
                } else if (context!!.isPathOnOTG(path) && config.OTGTreeUri.isNotEmpty()) {
                    val getProperFileSize = context!!.config.getFolderSorting(currentPath) and SORT_BY_SIZE != 0
                    context!!.getOTGItems(path, config.shouldShowHidden(), getProperFileSize) {
                        callback(path, getListItemsFromFileDirItems(it))
                    }
                } else if (!config.enableRootAccess || !context!!.isPathOnRoot(path)) {
                    getRegularItemsOf(path, callback)
                } else {
                    RootHelpers(activity!!).getFiles(path, callback)
                }
            }
        }
    }

    private fun getRegularItemsOf(path: String, callback: (originalPath: String, items: ArrayList<ListItem>) -> Unit) {
        val items = ArrayList<ListItem>()
        val files = File(path).listFiles()?.filterNotNull()
        if (context == null || files == null) {
            callback(path, items)
            return
        }

        val isSortingBySize = context!!.config.getFolderSorting(currentPath) and SORT_BY_SIZE != 0
        val lastModifieds = context!!.getFolderLastModifieds(path)

        for (file in files) {
            val listItem = getListItemFromFile(file, isSortingBySize, lastModifieds, false)
            if (listItem != null) {
                if (wantedMimeTypes.any { isProperMimeType(it, file.absolutePath, file.isDirectory) }) {
                    items.add(listItem)
                }
            }
        }

        callback(path, items)

        items.filter { it.mIsDirectory }.forEach {
            if (context != null) {
                val childrenCount = it.getDirectChildrenCount(activity as BaseSimpleActivity, showHidden)
                if (childrenCount != 0) {
                    activity?.runOnUiThread {
                        getRecyclerAdapter()?.updateChildCount(it.mPath, childrenCount)
                    }
                }
            }
        }
    }

    private fun getListItemFromFile(file: File, isSortingBySize: Boolean, lastModifieds: HashMap<String, Long>, getProperChildCount: Boolean): ListItem? {
        val curPath = file.absolutePath
        val curName = file.name
        if (!showHidden && curName.startsWith(".")) {
            return null
        }

        var lastModified = lastModifieds.remove(curPath)
        val isDirectory = file.isDirectory
        val children = if (isDirectory && getProperChildCount) file.getDirectChildrenCount(context, showHidden) else 0
        val size = if (isDirectory) {
            if (isSortingBySize) file.getProperSize(showHidden) else 0L
        } else {
            file.length()
        }

        if (lastModified == null) {
            lastModified = file.lastModified()
        }

        return ListItem(curPath, curName, isDirectory, children, size, lastModified, false, false)
    }

    private fun getListItemsFromFileDirItems(fileDirItems: ArrayList<FileDirItem>): ArrayList<ListItem> {
        val listItems = ArrayList<ListItem>()
        fileDirItems.forEach {
            val listItem = ListItem(it.path, it.name, it.isDirectory, it.children, it.size, it.modified, false, false)
            if (wantedMimeTypes.any { mimeType -> isProperMimeType(mimeType, it.path, it.isDirectory) }) {
                listItems.add(listItem)
            }
        }
        return listItems
    }

    private fun itemClicked(item: FileDirItem) {
        if (item.isDirectory) {
            openDirectory(item.path)
        } else {
            clickedPath(item.path)
        }
    }

    private fun openDirectory(path: String) {
        (activity as? MainActivity)?.openedDirectory()
        openPath(path)
    }

    override fun searchQueryChanged(text: String) {
        lastSearchedText = text
        if (context == null) return

        if (showingBrowseHome && text.length >= 2) {
            openPath(context.internalStoragePath)
        }

        binding.apply {
            itemsSwipeRefresh.isEnabled = text.isEmpty() && activity?.config?.enablePullToRefresh != false
            when {
                text.isEmpty() -> {
                    itemsFastscroller.beVisible()
                    getRecyclerAdapter()?.updateItems(itemsIgnoringSearch)
                    itemsPlaceholder.beGone()
                    itemsPlaceholder2.beGone()
                    hideProgressBar()
                }

                text.length == 1 -> {
                    itemsFastscroller.beGone()
                    itemsPlaceholder.beVisible()
                    itemsPlaceholder2.beVisible()
                    hideProgressBar()
                }

                else -> {
                    showProgressBar()
                    val searchRoot = currentPath.ifEmpty { context.internalStoragePath }
                    ensureBackgroundThread {
                        val files = searchFiles(text, searchRoot)
                        files.sortBy { it.getParentPath() }

                        if (lastSearchedText != text) return@ensureBackgroundThread

                        val listItems = ArrayList<ListItem>()
                        var previousParent = ""
                        files.forEach {
                            val parent = it.mPath.getParentPath()
                            if (!it.isDirectory && parent != previousParent && context != null) {
                                listItems.add(ListItem(parent, context!!.humanizePath(parent), false, 0, 0, 0, true, false))
                                previousParent = parent
                            }
                            if (it.isDirectory) {
                                listItems.add(ListItem(it.path, context!!.humanizePath(it.path), true, 0, 0, 0, true, false))
                                previousParent = parent
                            } else {
                                listItems.add(it)
                            }
                        }

                        activity?.runOnUiThread {
                            getRecyclerAdapter()?.updateItems(listItems, text)
                            itemsFastscroller.beVisibleIf(listItems.isNotEmpty())
                            itemsPlaceholder.beVisibleIf(listItems.isEmpty())
                            itemsPlaceholder2.beGone()
                            hideProgressBar()
                        }
                    }
                }
            }
        }
    }

    private fun searchFiles(text: String, path: String): ArrayList<ListItem> {
        val files = ArrayList<ListItem>()
        if (context == null) return files

        val normalizedText = text.normalizeString()
        val sorting = context!!.config.getFolderSorting(path)
        FileDirItem.sorting = context!!.config.getFolderSorting(currentPath)
        val isSortingBySize = sorting and SORT_BY_SIZE != 0
        File(path).listFiles()?.sortedBy { it.isDirectory }?.forEach {
            if (!showHidden && it.isHidden) return@forEach
            if (it.isDirectory) {
                if (it.name.normalizeString().contains(normalizedText, true)) {
                    getListItemFromFile(it, isSortingBySize, HashMap(), false)?.let { item -> files.add(item) }
                }
                files.addAll(searchFiles(text, it.absolutePath))
            } else {
                if (it.name.normalizeString().contains(normalizedText, true)) {
                    getListItemFromFile(it, isSortingBySize, HashMap(), false)?.let { item -> files.add(item) }
                }
            }
        }
        return files
    }

    private fun searchClosed() {
        binding.apply {
            lastSearchedText = ""
            itemsSwipeRefresh.isEnabled = activity?.config?.enablePullToRefresh != false
            itemsFastscroller.beVisible()
            itemsPlaceholder.beGone()
            itemsPlaceholder2.beGone()
            hideProgressBar()
        }
    }

    private fun createNewItem() {
        CreateNewItemDialog(activity as SimpleActivity, currentPath) {
            if (it) refreshFragment() else activity?.toast(R.string.unknown_error_occurred)
        }
    }

    private fun getRecyclerAdapter() = binding.itemsList.adapter as? ItemsAdapter

    private fun setupLayoutManager() {
        val path = if (activeTagFilter != null) "" else currentPath
        if (context!!.config.getFolderViewType(path) == VIEW_TYPE_GRID) {
            currentViewType = VIEW_TYPE_GRID
            setupGridLayoutManager()
        } else {
            currentViewType = VIEW_TYPE_LIST
            setupListLayoutManager()
        }

        binding.itemsList.adapter = null
        initZoomListener()
        addItems(storedItems, true)
    }

    private fun setupGridLayoutManager() {
        val layoutManager = binding.itemsList.layoutManager as MyGridLayoutManager
        layoutManager.spanCount = context?.config?.fileColumnCnt ?: 3

        layoutManager.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
            override fun getSpanSize(position: Int): Int {
                return if (getRecyclerAdapter()?.isASectionTitle(position) == true || getRecyclerAdapter()?.isGridTypeDivider(position) == true) {
                    layoutManager.spanCount
                } else {
                    1
                }
            }
        }
    }

    private fun setupListLayoutManager() {
        val layoutManager = binding.itemsList.layoutManager as MyGridLayoutManager
        layoutManager.spanCount = 1
        zoomListener = null
    }

    private fun initZoomListener() {
        if (context?.config?.getFolderViewType(currentPath) == VIEW_TYPE_GRID) {
            val layoutManager = binding.itemsList.layoutManager as MyGridLayoutManager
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
        (binding.itemsList.layoutManager as MyGridLayoutManager).spanCount = context!!.config.fileColumnCnt
        getRecyclerAdapter()?.notifyItemRangeChanged(0, storedItems.size)
    }

    fun showProgressBar() {
        binding.progressBar.show()
    }

    private fun hideProgressBar() {
        binding.progressBar.hide()
    }

    fun getBreadcrumbs() = binding.breadcrumbs

    override fun toggleFilenameVisibility() {
        getRecyclerAdapter()?.updateDisplayFilenamesInGrid()
    }

    override fun breadcrumbClicked(id: Int) {
        if (id == 0) {
            StoragePickerDialog(activity as SimpleActivity, currentPath, context!!.config.enableRootAccess, true) {
                getRecyclerAdapter()?.finishActMode()
                openPath(it)
            }
        } else {
            val item = binding.breadcrumbs.getItem(id)
            openPath(item.path)
        }
    }

    override fun refreshFragment() {
        if (activeTagFilter != null) {
            openTagFilter(activeTagFilter!!)
        } else if (showingBrowseHome) {
            buildBrowseHomeSections()
        } else {
            openPath(currentPath)
        }
    }

    override fun deleteFiles(files: ArrayList<FileDirItem>) {
        val hasFolder = files.any { it.isDirectory }
        handleFileDeleting(files, hasFolder)
    }

    override fun selectedPaths(paths: ArrayList<String>) {
        (activity as MainActivity).pickedPaths(paths)
    }
}
