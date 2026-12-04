package io.github.mzq1993.mediapicker

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.mzq1993.mediapicker.internal.MediaCapture
import io.github.mzq1993.mediapicker.internal.MediaPermissions
import io.github.mzq1993.mediapicker.internal.MediaStoreDataSource
import io.github.mzq1993.mediapicker.internal.PickerPermissionSession
import io.github.mzq1993.mediapicker.internal.findActivity
import io.github.mzq1993.mediapicker.internal.matchesTab
import io.github.mzq1993.mediapicker.internal.remainingSelectionSlots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

internal enum class AccessDialogReason {
    Partial,
    Denied,
}

internal class MediaPickerSession(
    val config: MediaPickerConfig,
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private val repository = MediaStoreDataSource(context)
    private var hasRequestedPermission = false

    var visible by mutableStateOf(false)
        private set
    var selected = mutableStateListOf<MediaPickerItem>()
        private set
    var currentTab by mutableStateOf(config.initialTab)
        private set
    var accessState by mutableStateOf(MediaAccessState.Denied)
        private set
    var permissionSession by mutableStateOf(PickerPermissionSession(MediaAccessState.Denied))
        private set
    var mediaItems by mutableStateOf<List<MediaPickerItem>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var loadError by mutableStateOf<String?>(null)
        private set
    var showSourceSheet by mutableStateOf(false)
        private set
    var showAccessDialog by mutableStateOf(false)
        private set
    var showInfoDialog by mutableStateOf(false)
        private set
    var accessDialogReason by mutableStateOf(AccessDialogReason.Partial)
        private set
    var selectionMessage by mutableStateOf<String?>(null)
        private set
    var pendingCaptureFile by mutableStateOf<File?>(null)
        private set
    var pendingCaptureKind by mutableStateOf<MediaKind?>(null)
        private set
    var previewItems by mutableStateOf<List<MediaPickerItem>>(emptyList())
        private set
    var previewIndex by mutableStateOf<Int?>(null)
        private set

    var onResult: (MediaPickerResult) -> Unit = {}
    var onDismiss: () -> Unit = {}
    var actions: MediaPickerActions? = null
    private var refreshGeneration = 0
    private var refreshJob: Job? = null
    private val tabCache = mutableMapOf<MediaPickerTab, List<MediaPickerItem>>()

    init {
        selected.addAll(config.initialSelection)
    }

    fun open() {
        if (visible) return
        refreshJob?.cancel()
        refreshGeneration += 1
        tabCache.clear()
        loading = false
        selected.clear()
        selected.addAll(config.initialSelection)
        currentTab = config.initialTab
        mediaItems = emptyList()
        showSourceSheet = false
        showInfoDialog = false
        showAccessDialog = false
        previewItems = emptyList()
        previewIndex = null
        loadError = null
        selectionMessage = null
        accessState = MediaPermissions.resolveAccessState(context, config.allowedKinds)
        val activity = context.findActivity()
        val rationale = MediaPermissions.shouldShowRationale(
            activity,
            MediaPermissions.requiredPermissions(config.allowedKinds),
        )
        permissionSession = PickerPermissionSession(
            accessState = accessState,
            hasRequestedOnce = hasRequestedPermission,
            shouldShowRationale = rationale,
        )
        visible = true
        when (accessState) {
            MediaAccessState.Denied -> {
                if (config.autoRequestMediaPermission && !hasRequestedPermission) {
                    requestAccess()
                } else {
                    accessDialogReason = AccessDialogReason.Denied
                    showAccessDialog = true
                }
            }
            else -> refresh()
        }
    }

    fun close(fromSystemBack: Boolean = true) {
        if (!visible) return
        refreshJob?.cancel()
        loading = false
        visible = false
        showSourceSheet = false
        showAccessDialog = false
        showInfoDialog = false
        previewItems = emptyList()
        previewIndex = null
        if (fromSystemBack) onDismiss()
    }

    fun dismissSourceSheet() {
        showSourceSheet = false
    }

    fun openSourceSheet() {
        if (!config.showsSourceTile) return
        showSourceSheet = true
    }

    fun openPrimaryPicker() {
        openSourceSheet()
    }

    fun openInfo() {
        showInfoDialog = true
    }

    fun dismissInfo() {
        showInfoDialog = false
    }

    /**
     * Previews one stable snapshot of the complete selection, regardless of the active tab.
     *
     * The order matches the selection tray so previous/next follows the user's selection order.
     */
    fun openSelectedPreview(startItem: MediaPickerItem? = null) {
        if (selected.isEmpty()) return
        val items = selected.toList()
        val index = startItem?.let { target ->
            items.indexOfFirst { it.id == target.id }
        }?.takeIf { it >= 0 } ?: 0
        previewItems = items
        previewIndex = index
    }

    fun dismissPreview() {
        previewIndex = null
        previewItems = emptyList()
    }

    fun showPreviewAt(index: Int) {
        if (previewItems.isEmpty()) {
            previewIndex = null
            return
        }
        previewIndex = index.coerceIn(previewItems.indices)
    }

    fun showPreviousPreview() {
        val index = previewIndex ?: return
        if (previewItems.isEmpty()) return
        previewIndex = (index - 1 + previewItems.size) % previewItems.size
    }

    fun showNextPreview() {
        val index = previewIndex ?: return
        if (previewItems.isEmpty()) return
        previewIndex = (index + 1) % previewItems.size
    }

    fun togglePreviewSelection() {
        val item = previewItem ?: return
        toggle(item)
    }

    val previewItem: MediaPickerItem?
        get() = previewIndex?.let { previewItems.getOrNull(it) }

    fun selectTab(tab: MediaPickerTab) {
        if (tab == currentTab || !tab.isAllowed(config.allowedKinds)) return
        dismissPreview()
        currentTab = tab
        loadError = null
        val cached = tabCache[tab]
        if (cached != null) {
            refreshJob?.cancel()
            refreshGeneration += 1
            loading = false
            mediaItems = mergeSelected(cached, tab)
        } else {
            mediaItems = selectedItemsFor(tab)
            refresh()
        }
    }

    fun toggle(item: MediaPickerItem) {
        val index = selected.indexOfFirst { it.id == item.id }
        if (index >= 0) {
            selected.removeAt(index)
            selectionMessage = null
            return
        }
        if (remainingSelectionSlots(selected.size, config.maxSelection) == 0) {
            showMessage(context.getString(R.string.media_picker_selection_limit, config.maxSelection))
            return
        }
        selected.add(item)
        selectionMessage = null
    }

    fun remove(item: MediaPickerItem) {
        selected.removeAll { it.id == item.id }
        selectionMessage = null
    }

    fun selectMore() {
        accessDialogReason = AccessDialogReason.Partial
        showAccessDialog = true
    }

    fun dismissAccessDialog() {
        showAccessDialog = false
    }

    fun handleBack(): Boolean {
        return when {
            previewIndex != null -> {
                dismissPreview()
                true
            }
            showInfoDialog -> {
                showInfoDialog = false
                true
            }
            showAccessDialog -> {
                showAccessDialog = false
                true
            }
            showSourceSheet -> {
                showSourceSheet = false
                true
            }
            else -> {
                close()
                false
            }
        }
    }

    fun onAccessPrimary() {
        showAccessDialog = false
        when {
            accessState == MediaAccessState.Partial -> requestAccess()
            accessState == MediaAccessState.Denied && canRequestAgain() -> requestAccess()
            accessState == MediaAccessState.Denied -> actions?.openSettings()
        }
    }

    fun onAccessSecondary() {
        showAccessDialog = false
    }

    private fun canRequestAgain(): Boolean {
        return MediaPermissions.canRequestAgain(permissionSession)
    }

    fun canRequestPermissionAgain(): Boolean = canRequestAgain()

    fun requestAccess() {
        val permissions = MediaPermissions.requiredPermissions(config.allowedKinds)
        if (permissions.isEmpty()) {
            accessState = MediaAccessState.NotRequired
            refresh()
            return
        }
        actions?.requestPermissions(permissions)
    }

    fun onPermissionResult(grants: Map<String, Boolean>) {
        hasRequestedPermission = true
        invalidateMediaCache()
        accessState = MediaPermissions.resolveAccessState(context, config.allowedKinds)
        permissionSession = permissionSession.copy(
            accessState = accessState,
            hasRequestedOnce = true,
            shouldShowRationale = MediaPermissions.shouldShowRationale(
                context.findActivity(),
                MediaPermissions.requiredPermissions(config.allowedKinds),
            ),
        )
        if (accessState == MediaAccessState.Denied) {
            accessDialogReason = AccessDialogReason.Denied
            showAccessDialog = true
            mediaItems = emptyList()
        } else {
            showAccessDialog = false
            refresh()
        }
    }

    fun refreshAccessState() {
        if (!visible) return
        val latest = MediaPermissions.resolveAccessState(context, config.allowedKinds)
        if (latest != accessState) {
            invalidateMediaCache()
            accessState = latest
            permissionSession = permissionSession.copy(
                accessState = latest,
                shouldShowRationale = MediaPermissions.shouldShowRationale(
                    context.findActivity(),
                    MediaPermissions.requiredPermissions(config.allowedKinds),
                ),
            )
            if (latest != MediaAccessState.Denied) {
                showAccessDialog = false
            }
            refresh()
        }
    }

    fun refresh() {
        val tab = currentTab
        val generation = ++refreshGeneration
        refreshJob?.cancel()

        if (!config.canBrowseGallery || accessState == MediaAccessState.Denied) {
            loading = false
            loadError = null
            mediaItems = selectedItemsFor(tab)
            return
        }

        loading = true
        loadError = null
        mediaItems = selectedItemsFor(tab)
        refreshJob = scope.launch {
            try {
                val loaded = withContext(Dispatchers.IO) {
                    val queried = repository.loadMedia(
                        tab = tab,
                        allowedKinds = config.allowedKinds,
                        limit = config.maxMediaItems,
                    )
                    TabLoadResult(
                        queried = queried,
                        photos = if (tab == MediaPickerTab.All) {
                            queried.filter { it.kind == MediaKind.Image }
                        } else {
                            emptyList()
                        },
                        videos = if (tab == MediaPickerTab.All) {
                            queried.filter { it.kind == MediaKind.Video }
                        } else {
                            emptyList()
                        },
                    )
                }
                if (generation != refreshGeneration || tab != currentTab) return@launch
                cacheTabResult(tab, loaded)
                loading = false
                mediaItems = mergeSelected(loaded.queried, tab)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (generation != refreshGeneration || tab != currentTab) return@launch
                loading = false
                mediaItems = selectedItemsFor(tab)
                loadError = error.message ?: context.getString(R.string.media_picker_error_title)
            }
        }
    }

    private fun cacheTabResult(
        tab: MediaPickerTab,
        loaded: TabLoadResult,
    ) {
        tabCache[tab] = loaded.queried
        if (tab == MediaPickerTab.All) {
            if (loaded.photos.isNotEmpty() || MediaKind.Image in config.allowedKinds) {
                tabCache[MediaPickerTab.Photos] = loaded.photos
            }
            if (loaded.videos.isNotEmpty() || MediaKind.Video in config.allowedKinds) {
                tabCache[MediaPickerTab.Videos] = loaded.videos
            }
        }
    }

    private fun invalidateMediaCache() {
        tabCache.clear()
    }

    private fun selectedItemsFor(tab: MediaPickerTab): List<MediaPickerItem> {
        return selected
            .filter { it.matchesTab(tab) }
            .sortedByDescending { it.dateAddedMillis }
    }

    private fun mergeSelected(
        queried: List<MediaPickerItem>,
        tab: MediaPickerTab,
    ): List<MediaPickerItem> {
        if (selected.none { it.matchesTab(tab) }) return queried

        val selectedForTab = selected.filter { it.matchesTab(tab) }
        val queriedIds = queried.mapTo(HashSet(queried.size)) { it.id }
        val selectedExtras = selectedForTab
            .filter { it.id !in queriedIds }
            .sortedByDescending { it.dateAddedMillis }
        if (selectedExtras.isEmpty()) return queried

        val merged = ArrayList<MediaPickerItem>(queried.size + selectedExtras.size)
        var queriedIndex = 0
        var selectedIndex = 0
        while (queriedIndex < queried.size || selectedIndex < selectedExtras.size) {
            val takeSelected = when {
                queriedIndex >= queried.size -> true
                selectedIndex >= selectedExtras.size -> false
                else -> {
                    selectedExtras[selectedIndex].dateAddedMillis >
                        queried[queriedIndex].dateAddedMillis
                }
            }
            if (takeSelected) {
                merged += selectedExtras[selectedIndex++]
            } else {
                merged += queried[queriedIndex++]
            }
        }
        return merged
    }

    fun onPickedUris(uris: List<Uri>, kindHint: MediaKind?) {
        if (uris.isEmpty()) return
        showSourceSheet = false
        scope.launch {
            val resolved = withContext(Dispatchers.IO) {
                uris.mapNotNull { uri ->
                    runCatching { repository.resolvePickedUri(uri, kindHint) }.getOrNull()
                }
            }
            accessState = MediaPermissions.resolveAccessState(context, config.allowedKinds)
            addResolvedItems(resolved)
        }
    }

    fun onCaptureRequested(kind: MediaKind) {
        val file = runCatching { MediaCapture.createCaptureFile(context, kind) }.getOrNull()
        if (file == null) {
            showMessage(context.getString(R.string.media_picker_capture_failed))
            return
        }
        pendingCaptureFile = file
        pendingCaptureKind = kind
        showSourceSheet = false
        actions?.launchCapture(kind, file)
    }

    fun onCaptureResult(success: Boolean) {
        val file = pendingCaptureFile
        val kind = pendingCaptureKind
        pendingCaptureFile = null
        pendingCaptureKind = null
        if (!success || file == null || kind == null) {
            file?.delete()
            return
        }
        scope.launch {
            val item = withContext(Dispatchers.IO) {
                repository.resolveCapturedFile(file, kind)
            }
            if (item == null) {
                showMessage(context.getString(R.string.media_picker_capture_failed))
            } else {
                addResolvedItems(listOf(item))
            }
        }
    }

    fun complete() {
        if (selected.size < config.minSelection) {
            showMessage(context.getString(R.string.media_picker_min_selection, config.minSelection))
            return
        }
        val result = MediaPickerResult(
            items = selected.toList(),
            accessState = accessState,
        )
        visible = false
        showSourceSheet = false
        showAccessDialog = false
        onResult(result)
    }

    fun reportUnavailable(messageRes: Int) {
        showMessage(context.getString(messageRes))
    }

    private fun addResolvedItems(items: List<MediaPickerItem>) {
        if (items.isEmpty()) return
        val currentIds = selected.mapTo(hashSetOf()) { it.id }
        val remaining = remainingSelectionSlots(selected.size, config.maxSelection)
        val uniqueNew = items.distinctBy { it.id }
            .filterNot { it.id in currentIds }
            .take(remaining)
        selected.addAll(uniqueNew)
        if (uniqueNew.size < items.size) {
            showMessage(context.getString(R.string.media_picker_selection_limit, config.maxSelection))
        }
        refresh()
    }

    private fun showMessage(message: String) {
        selectionMessage = message
        if (Looper.myLooper() == Looper.getMainLooper()) {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        } else {
            Handler(Looper.getMainLooper()).post {
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private data class TabLoadResult(
        val queried: List<MediaPickerItem>,
        val photos: List<MediaPickerItem>,
        val videos: List<MediaPickerItem>,
    )
}

internal data class MediaPickerActions(
    val requestPermissions: (Array<String>) -> Unit,
    val pickImages: () -> Unit,
    val pickVideos: () -> Unit,
    val pickVisualMedia: () -> Unit,
    val openSettings: () -> Unit,
    val launchCapture: (MediaKind, File) -> Unit,
)

internal data class MediaPickerHost(
    val launcher: MediaPickerLauncher,
    val session: MediaPickerSession,
)

@Composable
internal fun rememberMediaPickerHost(
    config: MediaPickerConfig,
    onResult: (MediaPickerResult) -> Unit,
    onDismiss: () -> Unit,
): MediaPickerHost {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val session = remember(config) { MediaPickerSession(config, context, scope) }
    val currentOnResult by rememberUpdatedState(onResult)
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val visualPickerLimit = remember(config.maxSelection) {
        if (Build.VERSION.SDK_INT >= 33) {
            config.maxSelection.coerceAtMost(MediaStore.getPickImagesMaxLimit())
        } else {
            config.maxSelection
        }
    }
    SideEffect {
        session.onResult = { currentOnResult(it) }
        session.onDismiss = { currentOnDismiss() }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants -> session.onPermissionResult(grants) }
    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(visualPickerLimit.coerceAtLeast(2)),
    ) { uris -> session.onPickedUris(uris, MediaKind.Image) }
    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(visualPickerLimit.coerceAtLeast(2)),
    ) { uris -> session.onPickedUris(uris, MediaKind.Video) }
    val visualPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(visualPickerLimit.coerceAtLeast(2)),
    ) { uris -> session.onPickedUris(uris, null) }
    val singleImagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri -> session.onPickedUris(listOfNotNull(uri), MediaKind.Image) }
    val singleVideoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri -> session.onPickedUris(listOfNotNull(uri), MediaKind.Video) }
    val singleVisualPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri -> session.onPickedUris(listOfNotNull(uri), null) }
    val captureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        session.onCaptureResult(result.resultCode == Activity.RESULT_OK)
    }

    DisposableEffect(lifecycleOwner, session) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                session.refreshAccessState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    session.actions = MediaPickerActions(
        requestPermissions = { permissions ->
            runCatching { permissionLauncher.launch(permissions) }.onFailure {
                session.reportUnavailable(R.string.media_picker_picker_unavailable)
            }
        },
        pickImages = {
            runCatching {
                val request = PickVisualMediaRequest(
                    ActivityResultContracts.PickVisualMedia.ImageOnly,
                )
                if (config.maxSelection == 1) {
                    singleImagePicker.launch(request)
                } else {
                    imagePicker.launch(request)
                }
            }.onFailure {
                session.reportUnavailable(R.string.media_picker_picker_unavailable)
            }
        },
        pickVideos = {
            runCatching {
                val request = PickVisualMediaRequest(
                    ActivityResultContracts.PickVisualMedia.VideoOnly,
                )
                if (config.maxSelection == 1) {
                    singleVideoPicker.launch(request)
                } else {
                    videoPicker.launch(request)
                }
            }.onFailure {
                session.reportUnavailable(R.string.media_picker_picker_unavailable)
            }
        },
        pickVisualMedia = {
            runCatching {
                val request = PickVisualMediaRequest(
                    ActivityResultContracts.PickVisualMedia.ImageAndVideo,
                )
                if (config.maxSelection == 1) {
                    singleVisualPicker.launch(request)
                } else {
                    visualPicker.launch(request)
                }
            }.onFailure {
                session.reportUnavailable(R.string.media_picker_picker_unavailable)
            }
        },
        openSettings = { MediaPermissions.openAppSettings(context) },
        launchCapture = { kind, file ->
            val uri = runCatching { MediaCapture.createCaptureUri(context, file) }.getOrNull()
            if (uri == null) {
                session.onCaptureResult(false)
                session.reportUnavailable(R.string.media_picker_capture_failed)
                return@MediaPickerActions
            }
            val intent = if (kind == MediaKind.Video) {
                MediaCapture.videoCaptureIntent(uri)
            } else {
                MediaCapture.imageCaptureIntent(uri)
            }
            if (intent.resolveActivity(context.packageManager) == null) {
                session.onCaptureResult(false)
                session.reportUnavailable(R.string.media_picker_camera_unavailable)
                return@MediaPickerActions
            }
            runCatching {
                captureLauncher.launch(intent)
            }.onFailure {
                session.onCaptureResult(false)
                session.reportUnavailable(R.string.media_picker_camera_unavailable)
            }
        },
    )

    if (session.visible) {
        MediaPickerTheme {
            MediaPickerDialogContent(session)
        }
    }

    return remember(session) {
        MediaPickerHost(
            launcher = MediaPickerLauncher { session.open() },
            session = session,
        )
    }
}

@Composable
fun MediaPickerDialog(
    visible: Boolean,
    config: MediaPickerConfig = MediaPickerConfig(),
    onDismissRequest: () -> Unit,
    onResult: (MediaPickerResult) -> Unit,
) {
    val host = rememberMediaPickerHost(
        config = config,
        onResult = onResult,
        onDismiss = onDismissRequest,
    )
    LaunchedEffect(visible) {
        if (visible) {
            host.session.open()
        } else {
            host.session.close(fromSystemBack = false)
        }
    }
}
