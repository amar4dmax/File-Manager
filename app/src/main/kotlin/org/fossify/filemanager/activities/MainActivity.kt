package org.fossify.filemanager.activities

import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.RingtoneManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.util.TypedValue
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.viewpager.widget.ViewPager
import com.stericson.RootTools.RootTools
import org.fossify.commons.extensions.appLaunched
import org.fossify.commons.extensions.appLockManager
import org.fossify.commons.extensions.beGone
import org.fossify.commons.extensions.beVisible
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.commons.extensions.checkWhatsNew
import org.fossify.commons.extensions.getFilePublicUri
import org.fossify.commons.extensions.getMimeType
import org.fossify.commons.extensions.getRealPathFromURI
import org.fossify.commons.extensions.getStorageDirectories
import org.fossify.commons.extensions.getTimeFormat
import org.fossify.commons.extensions.hasOTGConnected
import org.fossify.commons.extensions.hasPermission
import org.fossify.commons.extensions.hideKeyboard
import org.fossify.commons.extensions.internalStoragePath
import org.fossify.commons.extensions.isPathOnOTG
import org.fossify.commons.extensions.isPathOnSD
import org.fossify.commons.extensions.onGlobalLayout
import org.fossify.commons.extensions.sdCardPath
import org.fossify.commons.extensions.toast
import org.fossify.commons.extensions.viewBinding
import org.fossify.commons.helpers.LICENSE_AUTOFITTEXTVIEW
import org.fossify.commons.helpers.LICENSE_GESTURE_VIEWS
import org.fossify.commons.helpers.LICENSE_GLIDE
import org.fossify.commons.helpers.LICENSE_PATTERN
import org.fossify.commons.helpers.LICENSE_REPRINT
import org.fossify.commons.helpers.LICENSE_ZIP4J
import org.fossify.commons.helpers.PERMISSION_WRITE_STORAGE
import org.fossify.commons.helpers.TAB_FILES
import org.fossify.commons.helpers.TAB_RECENT_FILES
import org.fossify.commons.helpers.TAB_STORAGE_ANALYSIS
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.commons.models.FAQItem
import org.fossify.commons.models.Release
import org.fossify.filemanager.BuildConfig
import org.fossify.filemanager.R
import org.fossify.filemanager.adapters.ViewPagerAdapter
import org.fossify.filemanager.databinding.ActivityMainBinding
import org.fossify.filemanager.dialogs.ChangeSortingDialog
import org.fossify.filemanager.dialogs.ChangeViewTypeDialog
import org.fossify.filemanager.dialogs.InsertFilenameDialog
import org.fossify.filemanager.dialogs.IosContextMenuSheet
import org.fossify.filemanager.dialogs.IosLiquidGlassSliderSheet
import org.fossify.filemanager.dialogs.IosMenuAction
import org.fossify.filemanager.extensions.config
import org.fossify.filemanager.extensions.tryOpenPathIntent
import org.fossify.filemanager.fragments.ItemsFragment
import org.fossify.filemanager.fragments.MyViewPagerFragment
import org.fossify.filemanager.fragments.RecentsFragment
import org.fossify.filemanager.fragments.StorageFragment
import org.fossify.filemanager.helpers.RootHelpers
import org.fossify.filemanager.interfaces.ItemOperationsListener
import org.fossify.filemanager.ui.IosTheme
import org.fossify.filemanager.ui.LiquidGlassDrawable
import java.io.File

class MainActivity : SimpleActivity() {
    override var isSearchBarEnabled = false

    companion object {
        private const val BACK_PRESS_TIMEOUT = 5000L
        private const val PICKED_PATH = "picked_path"
    }

    private val binding by viewBinding(ActivityMainBinding::inflate)

    private var wasBackJustPressed = false
    private var mTabsToShow = ArrayList<Int>()
    private var isSearchExpanded = false

    private var mStoredFontSize = 0
    private var mStoredDateFormat = ""
    private var mStoredTimeFormat = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        config.ensureIosDefaults()
        setContentView(binding.root)
        appLaunched(BuildConfig.APPLICATION_ID)

        val action = intent.action
        val isPickFileIntent = action == RingtoneManager.ACTION_RINGTONE_PICKER
            || action == Intent.ACTION_GET_CONTENT
            || action == Intent.ACTION_PICK
        val isCreateDocumentIntent = action == Intent.ACTION_CREATE_DOCUMENT

        mTabsToShow = when {
            isCreateDocumentIntent -> arrayListOf(TAB_FILES)
            isPickFileIntent -> arrayListOf(TAB_RECENT_FILES, TAB_FILES)
            else -> arrayListOf(TAB_RECENT_FILES, TAB_FILES, TAB_STORAGE_ANALYSIS)
        }

        storeStateVariables()
        applyIosSystemBars()
        setupLiquidGlassChrome()
        setupSearchOverlay()

        ViewCompat.setOnApplyWindowInsetsListener(binding.iosBottomChrome) { view, insets ->
            val navBar = insets.getInsets(WindowInsetsCompat.Type.navigationBars() or WindowInsetsCompat.Type.ime())
            view.setPadding(
                IosTheme.dpInt(this, 16f),
                0,
                IosTheme.dpInt(this, 16f),
                navBar.bottom + IosTheme.dpInt(this, 12f)
            )
            insets
        }

        if (savedInstanceState == null) {
            config.temporarilyShowHidden = false
            initFragments()
            tryInitFileManager()
            checkWhatsNewDialog()
            checkIfRootAvailable()
            checkInvalidFavorites()
        }
    }

    private fun applyIosSystemBars() {
        val bg = IosTheme.background(this)
        val isDark = IosTheme.isDarkMode(this)
        binding.mainCoordinator.setBackgroundColor(bg)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = !isDark
        controller.isAppearanceLightNavigationBars = !isDark
        WindowCompat.setDecorFitsSystemWindows(window, false)
    }

    fun refreshLiquidGlassChrome() {
        applyIosSystemBars()
        LiquidGlassDrawable.applyPill(binding.iosTabPill, this, 12f)
        LiquidGlassDrawable.applyCircle(binding.iosSearchFab, this, 10f)
        LiquidGlassDrawable.applyPill(binding.iosSearchPill, this, 12f)
        updateTabSelectionUi(binding.mainViewPager.currentItem)

        val primary = IosTheme.labelPrimary(this)
        val secondary = IosTheme.labelSecondary(this)
        binding.iosSearchFabIcon.setColorFilter(primary)
        binding.iosSearchIconInside.setColorFilter(secondary)
        binding.iosSearchClearBtn.setColorFilter(secondary)
        binding.iosSearchCloseBtn.setColorFilter(IosTheme.accentBlue(this))
        binding.iosSearchInput.setTextColor(primary)
        binding.iosSearchInput.setHintTextColor(secondary)
    }

    private fun setupLiquidGlassChrome() {
        binding.iosTabRecents.beVisibleIf(mTabsToShow.contains(TAB_RECENT_FILES))
        binding.iosTabBrowse.beVisibleIf(mTabsToShow.contains(TAB_FILES))
        binding.iosTabStorage.beVisibleIf(mTabsToShow.contains(TAB_STORAGE_ANALYSIS))
        binding.iosTabPill.beVisibleIf(mTabsToShow.size > 1)

        binding.iosTabRecents.setOnClickListener { selectTabById(TAB_RECENT_FILES) }
        binding.iosTabBrowse.setOnClickListener {
            val browseIdx = mTabsToShow.indexOf(TAB_FILES)
            if (binding.mainViewPager.currentItem == browseIdx) {
                getItemsFragment()?.showBrowseHome()
            } else {
                selectTabById(TAB_FILES)
            }
        }
        binding.iosTabStorage.setOnClickListener { selectTabById(TAB_STORAGE_ANALYSIS) }
        binding.iosSearchFab.setOnClickListener { openIosSearch() }

        refreshLiquidGlassChrome()
    }

    fun selectTabById(tabId: Int) {
        val index = mTabsToShow.indexOf(tabId)
        if (index != -1) {
            closeIosSearch()
            binding.mainViewPager.setCurrentItem(index, true)
            updateTabSelectionUi(index)
        }
    }

    private fun updateTabSelectionUi(activeIndex: Int) {
        val activeTabId = mTabsToShow.getOrNull(activeIndex) ?: TAB_FILES
        val accent = IosTheme.accentBlue(this)
        val inactive = IosTheme.labelPrimary(this)

        val tabs = listOf(
            Triple(TAB_RECENT_FILES, binding.iosTabRecents, Pair(binding.iosTabRecentsIcon, binding.iosTabRecentsLabel)),
            Triple(TAB_FILES, binding.iosTabBrowse, Pair(binding.iosTabBrowseIcon, binding.iosTabBrowseLabel)),
            Triple(TAB_STORAGE_ANALYSIS, binding.iosTabStorage, Pair(binding.iosTabStorageIcon, binding.iosTabStorageLabel))
        )

        tabs.forEach { (id, container, iconLabel) ->
            val selected = id == activeTabId
            val color = if (selected) accent else inactive
            val iconRes = when (id) {
                TAB_RECENT_FILES -> if (selected) R.drawable.ic_ios_clock_filled else R.drawable.ic_ios_clock
                TAB_FILES -> if (selected) R.drawable.ic_ios_folder_tab_filled else R.drawable.ic_ios_folder_tab
                else -> if (selected) R.drawable.ic_ios_storage_tab_filled else R.drawable.ic_ios_storage_tab
            }
            iconLabel.first.setImageResource(iconRes)
            iconLabel.first.setColorFilter(color)
            iconLabel.second.setTextColor(color)
            if (selected) {
                LiquidGlassDrawable.applyActiveTabPill(container, this)
            } else {
                container.background = null
            }
        }
    }

    private fun setupSearchOverlay() {
        binding.iosSearchCloseBtn.setOnClickListener { closeIosSearch() }
        binding.iosSearchClearBtn.setOnClickListener { binding.iosSearchInput.setText("") }

        binding.iosSearchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val q = s?.toString() ?: ""
                binding.iosSearchClearBtn.beVisibleIf(q.isNotEmpty())
                getCurrentFragment()?.searchQueryChanged(q)
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        // Search scope pills
        val scopes = listOf(
            R.string.ios_filter_all to "",
            R.string.images to "image",
            R.string.videos to "video",
            R.string.documents to "pdf",
            R.string.audio to "mp3"
        )
        binding.iosSearchScopes.removeAllViews()
        scopes.forEach { (labelRes, queryHint) ->
            val chip = TextView(this).apply {
                text = getString(labelRes)
                setTextColor(IosTheme.labelPrimary(this@MainActivity))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setPadding(
                    IosTheme.dpInt(this@MainActivity, 14f),
                    IosTheme.dpInt(this@MainActivity, 7f),
                    IosTheme.dpInt(this@MainActivity, 14f),
                    IosTheme.dpInt(this@MainActivity, 7f)
                )
                layoutParams = android.widget.LinearLayout.LayoutParams(
                    android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                    android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = IosTheme.dpInt(this@MainActivity, 8f) }
                setOnClickListener {
                    binding.iosSearchInput.setText(queryHint)
                    binding.iosSearchInput.setSelection(queryHint.length)
                }
            }
            LiquidGlassDrawable.applyPill(chip, this, 4f)
            binding.iosSearchScopes.addView(chip)
        }
    }

    fun openIosSearch() {
        isSearchExpanded = true
        binding.iosFloatingBarRow.beGone()
        binding.iosSearchOverlay.beVisible()
        binding.iosSearchInput.requestFocus()
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        imm.showSoftInput(binding.iosSearchInput, InputMethodManager.SHOW_IMPLICIT)
    }

    fun closeIosSearch() {
        if (!isSearchExpanded) return
        isSearchExpanded = false
        binding.iosSearchInput.setText("")
        binding.iosSearchOverlay.beGone()
        binding.iosFloatingBarRow.beVisible()
        hideKeyboard()
        getAllFragments().forEach { it?.searchQueryChanged("") }
    }

    fun showGlobalMoreMenu() {
        val currentFragment = getCurrentFragment()
        val itemsFrag = currentFragment as? ItemsFragment
        val hasPath = itemsFrag != null && !itemsFrag.isShowingBrowseHome()

        val viewActions = mutableListOf<IosMenuAction>()
        if (currentFragment !is StorageFragment) {
            viewActions.add(IosMenuAction(getString(R.string.change_view_type), R.drawable.ic_ios_grid) {
                changeViewType()
            })
        }
        if (hasPath && itemsFrag != null) {
            viewActions.add(IosMenuAction(getString(R.string.sort_by), R.drawable.ic_ios_list) {
                showSortingDialog()
            })
            val isFav = config.favorites.contains(itemsFrag.currentPath)
            viewActions.add(
                IosMenuAction(
                    getString(if (isFav) R.string.remove_from_favorites else R.string.add_to_favorites),
                    R.drawable.ic_ios_star
                ) {
                    if (isFav) config.removeFavorite(itemsFrag.currentPath)
                    else config.addFavorite(itemsFrag.currentPath)
                    itemsFrag.refreshBrowseHomeIfNeeded()
                }
            )
        }
        if (currentFragment !is StorageFragment) {
            viewActions.add(
                IosMenuAction(
                    getString(if (config.temporarilyShowHidden) R.string.stop_showing_hidden else R.string.temporarily_show_hidden),
                    R.drawable.ic_ios_eye,
                    isChecked = config.shouldShowHidden()
                ) {
                    config.temporarilyShowHidden = !config.temporarilyShowHidden
                    getAllFragments().forEach { it?.refreshFragment() }
                }
            )
        }

        val appActions = listOf(
            IosMenuAction(
                title = getString(R.string.ios_liquid_glass),
                subtitle = "${config.liquidGlassOpacity}%",
                iconRes = R.drawable.ic_ios_customize
            ) {
                IosLiquidGlassSliderSheet(this) {
                    refreshLiquidGlassChrome()
                    getAllFragments().forEach { it?.onResume(IosTheme.labelPrimary(this)) }
                }.show()
            },
            IosMenuAction(getString(R.string.settings), R.drawable.ic_ios_settings) {
                launchSettings()
            },
            IosMenuAction(getString(R.string.about), R.drawable.ic_ios_info) {
                launchAbout()
            }
        )

        IosContextMenuSheet(
            activity = this,
            sections = listOf(viewActions, appActions)
        ).show()
    }

    override fun onResume() {
        super.onResume()
        refreshLiquidGlassChrome()
        getAllFragments().forEach { it?.onResume(IosTheme.labelPrimary(this)) }

        if (mStoredFontSize != config.fontSize) {
            getAllFragments().forEach { (it as? ItemOperationsListener)?.setupFontSize() }
        }
        if (mStoredDateFormat != config.dateFormat || mStoredTimeFormat != getTimeFormat()) {
            getAllFragments().forEach { (it as? ItemOperationsListener)?.setupDateTimeFormat() }
        }
        if (binding.mainViewPager.adapter == null) {
            initFragments()
        }
    }

    override fun onPause() {
        super.onPause()
        storeStateVariables()
        config.lastUsedViewPagerPage = binding.mainViewPager.currentItem
    }

    override fun onBackPressedCompat(): Boolean {
        if (isSearchExpanded) {
            closeIosSearch()
            return true
        }
        val currentFragment = getCurrentFragment()
        if (currentFragment is ItemsFragment && currentFragment.handleBackPress()) {
            return true
        }
        if (!wasBackJustPressed && config.pressBackTwice) {
            wasBackJustPressed = true
            toast(R.string.press_back_again)
            Handler(Looper.getMainLooper()).postDelayed({
                wasBackJustPressed = false
            }, BACK_PRESS_TIMEOUT)
            return true
        }
        appLockManager.lock()
        finish()
        return true
    }

    fun refreshMenuItems() {
        // Chrome refreshes dynamically inside iOS 27 sheets
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(PICKED_PATH, getItemsFragment()?.currentPath ?: "")
    }

    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        super.onRestoreInstanceState(savedInstanceState)
        val path = savedInstanceState.getString(PICKED_PATH) ?: return
        if (path.isNotEmpty()) {
            binding.mainViewPager.onGlobalLayout {
                getItemsFragment()?.openPath(path, true)
            }
        }
    }

    private fun storeStateVariables() {
        config.apply {
            mStoredFontSize = fontSize
            mStoredDateFormat = dateFormat
            mStoredTimeFormat = context.getTimeFormat()
        }
    }

    private fun tryInitFileManager() {
        val hadPermission = hasStoragePermission()
        handleStoragePermission {
            checkOTGPath()
            if (it) {
                if (binding.mainViewPager.adapter == null) {
                    initFragments()
                }
                binding.mainViewPager.onGlobalLayout {
                    initFileManager(!hadPermission)
                }
            } else {
                toast(R.string.no_storage_permissions)
                finish()
            }
        }
    }

    private fun initFileManager(refreshRecents: Boolean) {
        if (intent.action == Intent.ACTION_VIEW && intent.data != null) {
            val data = intent.data!!
            val targetPath = if (data.scheme == "file") data.path else getRealPathFromURI(data)
            if (targetPath != null) {
                getItemsFragment()?.openPath(targetPath)
                if (!File(targetPath).isDirectory) {
                    tryOpenPathIntent(targetPath, false, finishActivity = true)
                }
            } else {
                getItemsFragment()?.showBrowseHome()
            }
            selectTabById(TAB_FILES)
        } else {
            getItemsFragment()?.showBrowseHome()
        }

        if (refreshRecents) {
            getRecentsFragment()?.refreshFragment()
        }
    }

    private fun initFragments() {
        binding.mainViewPager.apply {
            adapter = ViewPagerAdapter(this@MainActivity, mTabsToShow)
            offscreenPageLimit = 2
            addOnPageChangeListener(object : ViewPager.OnPageChangeListener {
                override fun onPageScrollStateChanged(state: Int) {}
                override fun onPageScrolled(position: Int, positionOffset: Float, positionOffsetPixels: Int) {}
                override fun onPageSelected(position: Int) {
                    updateTabSelectionUi(position)
                    getAllFragments().forEach {
                        (it as? ItemOperationsListener)?.finishActMode()
                    }
                }
            })
            val defaultBrowseIndex = mTabsToShow.indexOf(TAB_FILES).coerceAtLeast(0)
            currentItem = defaultBrowseIndex
            updateTabSelectionUi(defaultBrowseIndex)
        }
    }

    private fun checkOTGPath() {
        ensureBackgroundThread {
            if (!config.wasOTGHandled && hasPermission(PERMISSION_WRITE_STORAGE) && hasOTGConnected() && config.OTGPath.isEmpty()) {
                getStorageDirectories().firstOrNull { it.trimEnd('/') != internalStoragePath && it.trimEnd('/') != sdCardPath }?.apply {
                    config.wasOTGHandled = true
                    config.OTGPath = trimEnd('/')
                }
            }
        }
    }

    private fun showSortingDialog() {
        val path = getCurrentFragment()?.currentPath ?: return
        ChangeSortingDialog(this, path) {
            (getCurrentFragment() as? ItemsFragment)?.refreshFragment()
        }
    }

    fun updateFragmentColumnCounts() {
        getAllFragments().forEach {
            (it as? ItemOperationsListener)?.columnCountChanged()
        }
    }

    private fun changeViewType() {
        val fragment = getCurrentFragment() ?: return
        ChangeViewTypeDialog(this, fragment.currentPath, fragment is ItemsFragment) {
            getAllFragments().forEach { it?.refreshFragment() }
        }
    }

    private fun launchSettings() {
        hideKeyboard()
        startActivity(Intent(applicationContext, SettingsActivity::class.java))
    }

    private fun launchAbout() {
        val licenses = LICENSE_GLIDE or LICENSE_PATTERN or LICENSE_REPRINT or LICENSE_GESTURE_VIEWS or LICENSE_AUTOFITTEXTVIEW or LICENSE_ZIP4J
        val faqItems = arrayListOf(
            FAQItem(R.string.faq_3_title_commons, R.string.faq_3_text_commons),
            FAQItem(R.string.faq_9_title_commons, R.string.faq_9_text_commons)
        )
        startAboutActivity(R.string.app_name, licenses, BuildConfig.VERSION_NAME, faqItems, true)
    }

    private fun checkIfRootAvailable() {
        ensureBackgroundThread {
            config.isRootAvailable = RootTools.isRootAvailable()
            if (config.isRootAvailable && config.enableRootAccess) {
                RootHelpers(this).askRootIfNeeded { config.enableRootAccess = it }
            }
        }
    }

    private fun checkInvalidFavorites() {
        ensureBackgroundThread {
            config.favorites.forEach {
                if (!isPathOnOTG(it) && !isPathOnSD(it) && !File(it).exists()) {
                    config.removeFavorite(it)
                }
            }
        }
    }

    fun pickedPath(path: String) {
        val resultIntent = Intent()
        val uri = getFilePublicUri(File(path), BuildConfig.APPLICATION_ID)
        resultIntent.setDataAndType(uri, path.getMimeType())
        resultIntent.flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
        setResult(Activity.RESULT_OK, resultIntent)
        finish()
    }

    fun createDocumentConfirmed(path: String) {
        val filename = intent.getStringExtra(Intent.EXTRA_TITLE) ?: ""
        if (filename.isEmpty()) {
            InsertFilenameDialog(this, internalStoragePath) { newFilename ->
                finishCreateDocumentIntent(path, newFilename)
            }
        } else {
            finishCreateDocumentIntent(path, filename)
        }
    }

    private fun finishCreateDocumentIntent(path: String, filename: String) {
        val resultIntent = Intent()
        val uri = getFilePublicUri(File(path, filename), BuildConfig.APPLICATION_ID)
        resultIntent.setDataAndType(uri, path.getMimeType())
        resultIntent.flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
        setResult(Activity.RESULT_OK, resultIntent)
        finish()
    }

    fun pickedRingtone(path: String) {
        val uri = getFilePublicUri(File(path), BuildConfig.APPLICATION_ID)
        Intent().apply {
            setDataAndType(uri, path.getMimeType())
            flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            putExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, uri)
            setResult(Activity.RESULT_OK, this)
        }
        finish()
    }

    fun pickedPaths(paths: ArrayList<String>) {
        val newPaths = paths.map { getFilePublicUri(File(it), BuildConfig.APPLICATION_ID) } as ArrayList
        val clipData = ClipData("Attachment", arrayOf(paths.getMimeType()), ClipData.Item(newPaths.removeAt(0)))
        newPaths.forEach { clipData.addItem(ClipData.Item(it)) }
        Intent().apply {
            this.clipData = clipData
            flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            setResult(Activity.RESULT_OK, this)
        }
        finish()
    }

    fun openedDirectory() {
        if (isSearchExpanded) {
            closeIosSearch()
        }
    }

    private fun getRecentsFragment() = findViewById<RecentsFragment>(R.id.recents_fragment)
    private fun getItemsFragment() = findViewById<ItemsFragment>(R.id.items_fragment)
    private fun getStorageFragment() = findViewById<StorageFragment>(R.id.storage_fragment)
    private fun getAllFragments(): ArrayList<MyViewPagerFragment<*>?> =
        arrayListOf(getRecentsFragment(), getItemsFragment(), getStorageFragment())

    private fun getCurrentFragment(): MyViewPagerFragment<*>? {
        return when (mTabsToShow.getOrNull(binding.mainViewPager.currentItem)) {
            TAB_RECENT_FILES -> getRecentsFragment()
            TAB_STORAGE_ANALYSIS -> getStorageFragment()
            else -> getItemsFragment()
        }
    }

    private fun checkWhatsNewDialog() {
        arrayListOf<Release>().apply {
            checkWhatsNew(this, BuildConfig.VERSION_CODE)
        }
    }
}
