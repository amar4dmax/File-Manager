package org.fossify.filemanager.fragments

import android.annotation.SuppressLint
import android.app.Activity
import android.app.usage.StorageStatsManager
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.os.storage.StorageManager
import android.provider.MediaStore
import android.provider.Settings
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.os.bundleOf
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import org.fossify.commons.extensions.adjustAlpha
import org.fossify.commons.extensions.beGone
import org.fossify.commons.extensions.beVisible
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.commons.extensions.fadeIn
import org.fossify.commons.extensions.formatSize
import org.fossify.commons.extensions.getIsPathDirectory
import org.fossify.commons.extensions.getLongValue
import org.fossify.commons.extensions.getStringValue
import org.fossify.commons.extensions.normalizeString
import org.fossify.commons.extensions.queryCursor
import org.fossify.commons.extensions.showErrorToast
import org.fossify.commons.helpers.LOWER_ALPHA
import org.fossify.commons.helpers.SHORT_ANIMATION_DURATION
import org.fossify.commons.helpers.VIEW_TYPE_GRID
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.commons.models.FileDirItem
import org.fossify.commons.views.MyGridLayoutManager
import org.fossify.filemanager.R
import org.fossify.filemanager.activities.MainActivity
import org.fossify.filemanager.activities.MimeTypesActivity
import org.fossify.filemanager.activities.SimpleActivity
import org.fossify.filemanager.adapters.ItemsAdapter
import org.fossify.filemanager.databinding.StorageFragmentBinding
import org.fossify.filemanager.extensions.config
import org.fossify.filemanager.extensions.getAllVolumeNames
import org.fossify.filemanager.helpers.ARCHIVES
import org.fossify.filemanager.helpers.AUDIO
import org.fossify.filemanager.helpers.DOCUMENTS
import org.fossify.filemanager.helpers.IMAGES
import org.fossify.filemanager.helpers.OTHERS
import org.fossify.filemanager.helpers.PRIMARY_VOLUME_NAME
import org.fossify.filemanager.helpers.SHOW_MIMETYPE
import org.fossify.filemanager.helpers.VIDEOS
import org.fossify.filemanager.helpers.VOLUME_NAME
import org.fossify.filemanager.helpers.archiveMimeTypes
import org.fossify.filemanager.helpers.extraAudioMimeTypes
import org.fossify.filemanager.helpers.extraDocumentMimeTypes
import org.fossify.filemanager.helpers.getListItemsFromFileDirItems
import org.fossify.filemanager.interfaces.ItemOperationsListener
import org.fossify.filemanager.models.ListItem
import org.fossify.filemanager.ui.IosTheme
import org.fossify.filemanager.ui.LiquidGlassDrawable
import org.fossify.filemanager.ui.SegmentedStorageBarView
import java.util.Locale

class StorageFragment(
    context: Context,
    attributeSet: AttributeSet
) : MyViewPagerFragment<MyViewPagerFragment.StorageInnerBinding>(context, attributeSet), ItemOperationsListener {

    private var allDeviceListItems = ArrayList<ListItem>()
    private var lastSearchedText = ""
    private lateinit var binding: StorageFragmentBinding

    private data class VolumeViews(
        val usedText: TextView,
        val freeText: TextView,
        val bar: SegmentedStorageBarView,
        val sizeLabels: MutableMap<String, TextView>
    )

    private val volumeViews = mutableMapOf<String, VolumeViews>()

    override fun onFinishInflate() {
        super.onFinishInflate()
        binding = StorageFragmentBinding.bind(this)
        innerBinding = StorageInnerBinding(binding)
    }

    override fun setupFragment(activity: SimpleActivity) {
        if (this.activity == null) {
            this.activity = activity
        }

        binding.iosStorageMoreBtn.setOnClickListener { (activity as? MainActivity)?.showGlobalMoreMenu() }
        ViewCompat.setOnApplyWindowInsetsListener(binding.storageNestedScrollview) { view, insets ->
            val top = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
            view.setPadding(0, top, 0, IosTheme.dpInt(context, 108f))
            insets
        }

        applyIosStyling()
        buildVolumeCards(activity)

        ensureBackgroundThread {
            getVolumeStorageStats(context)
        }

        Handler(Looper.getMainLooper()).postDelayed({
            refreshFragment()
        }, 1800)
    }

    private fun applyIosStyling() {
        setBackgroundColor(IosTheme.background(context))
        val primary = IosTheme.labelPrimary(context)
        val secondary = IosTheme.labelSecondary(context)
        binding.apply {
            iosStorageTitle.setTextColor(primary)
            LiquidGlassDrawable.applyCircle(iosStorageMoreBtn, context, 6f)
            iosStorageMoreIcon.setColorFilter(primary)
            searchHolder.setBackgroundColor(IosTheme.background(context))
            searchPlaceholder.setTextColor(secondary)
            searchPlaceholder2.setTextColor(secondary)
            progressBar.setIndicatorColor(IosTheme.accentBlue(context))
            progressBar.trackColor = IosTheme.accentBlue(context).adjustAlpha(LOWER_ALPHA)
        }
    }

    private fun buildVolumeCards(activity: SimpleActivity) {
        binding.storageVolumesHolder.removeAllViews()
        volumeViews.clear()
        val volumeNames = activity.getAllVolumeNames()

        val categories = listOf(
            Triple(IMAGES, R.string.images, Pair(R.drawable.ic_ios_image, 0xFFFF3B30.toInt())),
            Triple(VIDEOS, R.string.videos, Pair(R.drawable.ic_ios_video, 0xFFAF52DE.toInt())),
            Triple(AUDIO, R.string.audio, Pair(R.drawable.ic_ios_audio, 0xFFFF2D55.toInt())),
            Triple(DOCUMENTS, R.string.documents, Pair(R.drawable.ic_ios_document, 0xFF007AFF.toInt())),
            Triple(ARCHIVES, R.string.archives, Pair(R.drawable.ic_ios_archive, 0xFFFF9500.toInt())),
            Triple(OTHERS, R.string.others, Pair(R.drawable.ic_ios_storage_tab, 0xFF8E8E93.toInt()))
        )

        volumeNames.forEach { volumeName ->
            val heroCard = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                val p = IosTheme.dpInt(context, 18f)
                setPadding(p, p, p, p)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = IosTheme.dpInt(context, 16f) }
                setOnClickListener {
                    try {
                        activity.startActivity(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS))
                    } catch (e: Exception) {
                        activity.showErrorToast(e)
                    }
                }
            }
            LiquidGlassDrawable.applyCard(heroCard, context, 20f)

            val titleRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = IosTheme.dpInt(context, 6f) }
            }
            titleRow.addView(TextView(context).apply {
                text = context.getString(if (volumeName == PRIMARY_VOLUME_NAME) R.string.ios_on_my_phone else R.string.sd_card)
                setTextColor(IosTheme.labelPrimary(context))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            val usedText = TextView(context).apply {
                text = "…"
                setTextColor(IosTheme.labelSecondary(context))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            }
            titleRow.addView(usedText)
            heroCard.addView(titleRow)

            val freeText = TextView(context).apply {
                text = "…"
                setTextColor(IosTheme.labelPrimary(context))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f)
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = IosTheme.dpInt(context, 14f) }
            }
            heroCard.addView(freeText)

            val segBar = SegmentedStorageBarView(context).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    IosTheme.dpInt(context, 18f)
                ).apply { bottomMargin = IosTheme.dpInt(context, 10f) }
            }
            heroCard.addView(segBar)

            // Compact dot legend row
            val legendRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
            }
            listOf(
                R.string.images to 0xFFFF3B30.toInt(),
                R.string.videos to 0xFFAF52DE.toInt(),
                R.string.audio to 0xFFFF2D55.toInt(),
                R.string.documents to 0xFF007AFF.toInt()
            ).forEach { (labelRes, color) ->
                legendRow.addView(View(context).apply {
                    val sz = IosTheme.dpInt(context, 7f)
                    layoutParams = LinearLayout.LayoutParams(sz, sz).apply { marginEnd = IosTheme.dpInt(context, 4f) }
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color) }
                })
                legendRow.addView(TextView(context).apply {
                    text = context.getString(labelRes)
                    setTextColor(IosTheme.labelSecondary(context))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                    setPadding(0, 0, IosTheme.dpInt(context, 10f), 0)
                })
            }
            heroCard.addView(legendRow)
            binding.storageVolumesHolder.addView(heroCard)

            // Inset-grouped categories card
            val catCard = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = IosTheme.dpInt(context, 20f) }
            }
            LiquidGlassDrawable.applyCard(catCard, context, 20f)

            val sizeMap = mutableMapOf<String, TextView>()
            categories.forEachIndexed { idx, (key, labelRes, iconColor) ->
                val row = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    minimumHeight = IosTheme.dpInt(context, 54f)
                    setPadding(IosTheme.dpInt(context, 16f), 0, IosTheme.dpInt(context, 14f), 0)
                    isClickable = true
                    isFocusable = true
                    val outVal = TypedValue()
                    context.theme.resolveAttribute(android.R.attr.selectableItemBackground, outVal, true)
                    foreground = context.getDrawable(outVal.resourceId)
                    setOnClickListener { launchMimetypeActivity(key, volumeName) }
                }

                // Authentic iOS Settings colored rounded square icon badge
                val badge = FrameLayout(context).apply {
                    val sz = IosTheme.dpInt(context, 30f)
                    layoutParams = LinearLayout.LayoutParams(sz, sz).apply { marginEnd = IosTheme.dpInt(context, 12f) }
                    background = GradientDrawable().apply {
                        cornerRadius = IosTheme.dp(context, 8f)
                        setColor(iconColor.second)
                    }
                    addView(ImageView(context).apply {
                        val isz = IosTheme.dpInt(context, 18f)
                        layoutParams = FrameLayout.LayoutParams(isz, isz, Gravity.CENTER)
                        setImageResource(iconColor.first)
                        setColorFilter(Color.WHITE)
                    })
                }
                row.addView(badge)

                row.addView(TextView(context).apply {
                    text = context.getString(labelRes)
                    setTextColor(IosTheme.labelPrimary(context))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })

                val sizeTv = TextView(context).apply {
                    text = "…"
                    setTextColor(IosTheme.labelSecondary(context))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                    setPadding(0, 0, IosTheme.dpInt(context, 6f), 0)
                }
                sizeMap[key] = sizeTv
                row.addView(sizeTv)

                row.addView(ImageView(context).apply {
                    val sz = IosTheme.dpInt(context, 16f)
                    layoutParams = LinearLayout.LayoutParams(sz, sz)
                    setImageResource(R.drawable.ic_ios_chevron_right)
                    setColorFilter(IosTheme.labelTertiary(context))
                })

                catCard.addView(row)
                if (idx < categories.lastIndex) {
                    catCard.addView(View(context).apply {
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            IosTheme.dpInt(context, 0.7f).coerceAtLeast(1)
                        ).apply { marginStart = IosTheme.dpInt(context, 58f) }
                        setBackgroundColor(IosTheme.separator(context))
                    })
                }
            }
            binding.storageVolumesHolder.addView(catCard)
            volumeViews[volumeName] = VolumeViews(usedText, freeText, segBar, sizeMap)
        }
    }

    override fun onResume(textColor: Int) {
        applyIosStyling()
        activity?.let { buildVolumeCards(it) }
        ensureBackgroundThread {
            getVolumeStorageStats(context)
        }
    }

    private fun launchMimetypeActivity(mimetype: String, volumeName: String) {
        Intent(context, MimeTypesActivity::class.java).apply {
            putExtra(SHOW_MIMETYPE, mimetype)
            putExtra(VOLUME_NAME, volumeName)
            context.startActivity(this)
        }
    }

    private fun getSizes(volumeName: String, totalBytes: Long) {
        ensureBackgroundThread {
            val filesSize = getSizesByMimeType(volumeName)
            val img = filesSize[IMAGES] ?: 0L
            val vid = filesSize[VIDEOS] ?: 0L
            val aud = filesSize[AUDIO] ?: 0L
            val doc = filesSize[DOCUMENTS] ?: 0L
            val arc = filesSize[ARCHIVES] ?: 0L
            val oth = filesSize[OTHERS] ?: 0L

            post {
                val views = volumeViews[volumeName] ?: return@post
                views.sizeLabels[IMAGES]?.text = img.formatSize()
                views.sizeLabels[VIDEOS]?.text = vid.formatSize()
                views.sizeLabels[AUDIO]?.text = aud.formatSize()
                views.sizeLabels[DOCUMENTS]?.text = doc.formatSize()
                views.sizeLabels[ARCHIVES]?.text = arc.formatSize()
                views.sizeLabels[OTHERS]?.text = oth.formatSize()

                views.bar.setData(
                    totalBytes = totalBytes,
                    segments = listOf(
                        SegmentedStorageBarView.Segment(img, 0xFFFF3B30.toInt()),
                        SegmentedStorageBarView.Segment(vid, 0xFFAF52DE.toInt()),
                        SegmentedStorageBarView.Segment(aud, 0xFFFF2D55.toInt()),
                        SegmentedStorageBarView.Segment(doc, 0xFF007AFF.toInt()),
                        SegmentedStorageBarView.Segment(arc, 0xFFFF9500.toInt()),
                        SegmentedStorageBarView.Segment(oth, 0xFF8E8E93.toInt())
                    )
                )
            }
        }
    }

    private fun getSizesByMimeType(volumeName: String): HashMap<String, Long> {
        val uri = MediaStore.Files.getContentUri(volumeName)
        val projection = arrayOf(
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.MIME_TYPE,
            MediaStore.Files.FileColumns.DATA
        )

        var imagesSize = 0L
        var videosSize = 0L
        var audioSize = 0L
        var documentsSize = 0L
        var archivesSize = 0L
        var othersSize = 0L
        try {
            context.queryCursor(uri, projection) { cursor ->
                try {
                    val mimeType = cursor.getStringValue(MediaStore.Files.FileColumns.MIME_TYPE)?.lowercase(Locale.getDefault())
                    val size = cursor.getLongValue(MediaStore.Files.FileColumns.SIZE)
                    if (mimeType == null) {
                        if (size > 0 && size != 4096L) {
                            val path = cursor.getStringValue(MediaStore.Files.FileColumns.DATA)
                            if (!context.getIsPathDirectory(path)) othersSize += size
                        }
                        return@queryCursor
                    }

                    when (mimeType.substringBefore("/")) {
                        "image" -> imagesSize += size
                        "video" -> videosSize += size
                        "audio" -> audioSize += size
                        "text" -> documentsSize += size
                        else -> when {
                            extraDocumentMimeTypes.contains(mimeType) -> documentsSize += size
                            extraAudioMimeTypes.contains(mimeType) -> audioSize += size
                            archiveMimeTypes.contains(mimeType) -> archivesSize += size
                            else -> othersSize += size
                        }
                    }
                } catch (_: Exception) {
                }
            }
        } catch (_: Exception) {
        }

        return hashMapOf(
            IMAGES to imagesSize,
            VIDEOS to videosSize,
            AUDIO to audioSize,
            DOCUMENTS to documentsSize,
            ARCHIVES to archivesSize,
            OTHERS to othersSize
        )
    }

    @SuppressLint("NewApi")
    private fun getVolumeStorageStats(context: Context) {
        val externalDirs = context.getExternalFilesDirs(null)
        val storageManager = context.getSystemService(AppCompatActivity.STORAGE_SERVICE) as StorageManager

        externalDirs.forEach { file ->
            val volumeName: String
            val totalStorageSpace: Long
            val freeStorageSpace: Long
            val storageVolume = storageManager.getStorageVolume(file) ?: return
            if (storageVolume.isPrimary) {
                volumeName = PRIMARY_VOLUME_NAME
                val storageStatsManager = context.getSystemService(AppCompatActivity.STORAGE_STATS_SERVICE) as StorageStatsManager
                val uuid = StorageManager.UUID_DEFAULT
                totalStorageSpace = storageStatsManager.getTotalBytes(uuid)
                freeStorageSpace = storageStatsManager.getFreeBytes(uuid)
            } else {
                volumeName = storageVolume.uuid!!.lowercase(Locale.US)
                totalStorageSpace = file.totalSpace
                freeStorageSpace = file.freeSpace
            }
            val usedSpace = (totalStorageSpace - freeStorageSpace).coerceAtLeast(0L)

            post {
                val views = volumeViews[volumeName] ?: return@post
                views.usedText.text = "${usedSpace.formatSize()} / ${totalStorageSpace.formatSize()}"
                views.freeText.text = "${freeStorageSpace.formatSize()} ${context.getString(R.string.storage_free)}"
                getSizes(volumeName, totalStorageSpace)
            }
        }
    }

    override fun searchQueryChanged(text: String) {
        val normalizedText = text.normalizeString()
        lastSearchedText = text
        binding.apply {
            if (text.isNotEmpty()) {
                if (searchHolder.alpha < 1f) searchHolder.fadeIn()
            } else {
                searchHolder.animate().alpha(0f).setDuration(SHORT_ANIMATION_DURATION).withEndAction {
                    searchHolder.beGone()
                    (searchResultsList.adapter as? ItemsAdapter)?.updateItems(allDeviceListItems, text)
                }.start()
            }

            if (text.length == 1) {
                searchResultsList.beGone()
                searchPlaceholder.beVisible()
                searchPlaceholder2.beVisible()
                hideProgressBar()
            } else if (text.isEmpty()) {
                searchResultsList.beGone()
                hideProgressBar()
            } else {
                showProgressBar()
                ensureBackgroundThread {
                    val filtered = allDeviceListItems.filter {
                        it.mName.normalizeString().contains(normalizedText, true)
                    }.toMutableList() as ArrayList<ListItem>

                    if (lastSearchedText != text) return@ensureBackgroundThread

                    (context as? Activity)?.runOnUiThread {
                        (searchResultsList.adapter as? ItemsAdapter)?.updateItems(filtered, text)
                        searchResultsList.beVisible()
                        searchPlaceholder.beVisibleIf(filtered.isEmpty())
                        searchPlaceholder2.beGone()
                        hideProgressBar()
                    }
                }
            }
        }
    }

    private fun setupLayoutManager() {
        val layoutManager = binding.searchResultsList.layoutManager as MyGridLayoutManager
        layoutManager.spanCount = if (context!!.config.getFolderViewType("") == VIEW_TYPE_GRID) {
            currentViewType = VIEW_TYPE_GRID
            context?.config?.fileColumnCnt ?: 3
        } else {
            currentViewType = org.fossify.commons.helpers.VIEW_TYPE_LIST
            1
        }
        binding.searchResultsList.adapter = null
        ItemsAdapter(context as SimpleActivity, ArrayList(), this, binding.searchResultsList, false, null, false) {
            clickedPath((it as FileDirItem).path)
        }.apply {
            binding.searchResultsList.adapter = this
        }
    }

    private fun getAllFiles(volumeName: String): ArrayList<FileDirItem> {
        val fileDirItems = ArrayList<FileDirItem>()
        val showHidden = context?.config?.shouldShowHidden() ?: return fileDirItems
        val uri = MediaStore.Files.getContentUri(volumeName)
        val projection = arrayOf(
            MediaStore.Files.FileColumns.DATA,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_MODIFIED
        )

        try {
            val queryArgs = bundleOf(
                ContentResolver.QUERY_ARG_SORT_COLUMNS to arrayOf(MediaStore.Files.FileColumns.DATE_MODIFIED),
                ContentResolver.QUERY_ARG_SORT_DIRECTION to ContentResolver.QUERY_SORT_DIRECTION_DESCENDING
            )
            context?.contentResolver?.query(uri, projection, queryArgs, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    do {
                        try {
                            val name = cursor.getStringValue(MediaStore.Files.FileColumns.DISPLAY_NAME)
                            if (!showHidden && name.startsWith(".")) continue
                            val size = cursor.getLongValue(MediaStore.Files.FileColumns.SIZE)
                            if (size == 0L) continue
                            val path = cursor.getStringValue(MediaStore.Files.FileColumns.DATA)
                            val lastModified = cursor.getLongValue(MediaStore.Files.FileColumns.DATE_MODIFIED) * 1000
                            fileDirItems.add(FileDirItem(path, name, false, 0, size, lastModified))
                        } catch (_: Exception) {
                        }
                    } while (cursor.moveToNext())
                }
            }
        } catch (e: Exception) {
            context?.showErrorToast(e)
        }
        return fileDirItems
    }

    private fun showProgressBar() = binding.progressBar.show()
    private fun hideProgressBar() = binding.progressBar.hide()
    private fun getRecyclerAdapter() = binding.searchResultsList.adapter as? ItemsAdapter

    override fun refreshFragment() {
        ensureBackgroundThread {
            val fileDirItems = volumeViews.keys.map { getAllFiles(it) }.flatten()
            allDeviceListItems = getListItemsFromFileDirItems(ArrayList(fileDirItems))
        }
        setupLayoutManager()
    }

    override fun deleteFiles(files: ArrayList<FileDirItem>) {
        handleFileDeleting(files, false)
    }

    override fun selectedPaths(paths: ArrayList<String>) {}
    override fun setupDateTimeFormat() { getRecyclerAdapter()?.updateDateTimeFormat() }
    override fun setupFontSize() { getRecyclerAdapter()?.updateFontSizes() }
    override fun toggleFilenameVisibility() { getRecyclerAdapter()?.updateDisplayFilenamesInGrid() }
    override fun columnCountChanged() {
        (binding.searchResultsList.layoutManager as MyGridLayoutManager).spanCount = context!!.config.fileColumnCnt
        getRecyclerAdapter()?.notifyItemRangeChanged(0, allDeviceListItems.size)
    }
    override fun finishActMode() { getRecyclerAdapter()?.finishActMode() }
}
