package io.github.mzq1993.mediapicker

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import io.github.mzq1993.mediapicker.internal.VideoThumbnailFetcherFactory
import java.util.Locale

@Composable
internal fun MediaPickerDialogContent(session: MediaPickerSession) {
    Dialog(
        onDismissRequest = { session.handleBack() },
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        MediaPickerScreen(session)
    }
}

@Composable
private fun MediaPickerScreen(session: MediaPickerSession) {
    val colors = LocalMediaPickerColors.current
    val config = session.config
    val tabs = remember(config) { config.availableTabs() }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .testTag(MediaPickerTestTags.Root),
    ) {
        val contentWidth = when {
            maxWidth >= 1_200.dp -> 1_080.dp
            maxWidth >= 840.dp -> 960.dp
            else -> maxWidth
        }
        val columns = config.gridColumns ?: when {
            maxWidth < 600.dp -> 3
            maxWidth < 840.dp -> 4
            maxWidth < 1_200.dp -> 5
            else -> 6
        }
        val tileWidth = (contentWidth - 24.dp - 6.dp * (columns - 1)) / columns
        val thumbnailSizePx = with(LocalDensity.current) {
            tileWidth.coerceAtLeast(1.dp).roundToPx()
        }.coerceIn(256, 640)

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxHeight()
                .widthIn(max = contentWidth)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            PickerHeader(
                title = stringResource(R.string.media_picker_title),
                limitText = stringResource(R.string.media_picker_limit, config.maxSelection),
                onBack = { session.handleBack() },
            )
            PickerTabs(
                tabs = tabs,
                selectedTab = session.currentTab,
                onSelectTab = session::selectTab,
                onInfo = session::openInfo,
            )
            if (session.accessState == MediaAccessState.Partial) {
                PartialAccessBanner(onSelectMore = session::selectMore)
            }
            Box(modifier = Modifier.weight(1f)) {
                GalleryContent(
                    session = session,
                    columns = columns,
                    thumbnailSizePx = thumbnailSizePx,
                )
                SelectionTray(
                    session = session,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }

        SourceSheetOverlay(
            visible = session.showSourceSheet,
            config = config,
            onDismiss = session::dismissSourceSheet,
            onCapturePhoto = { session.onCaptureRequested(MediaKind.Image) },
            onCaptureVideo = { session.onCaptureRequested(MediaKind.Video) },
            onPickImages = {
                session.dismissSourceSheet()
                session.actions?.pickImages?.invoke()
            },
            onPickVideos = {
                session.dismissSourceSheet()
                session.actions?.pickVideos?.invoke()
            },
        )

        AccessDialogOverlay(
            visible = session.showAccessDialog,
            accessState = session.accessState,
            reason = session.accessDialogReason,
            canRequestAgain = session.canRequestPermissionAgain(),
            onPrimary = session::onAccessPrimary,
            onSecondary = session::onAccessSecondary,
        )

        InfoDialogOverlay(
            visible = session.showInfoDialog,
            onDismiss = session::dismissInfo,
        )

        if (session.previewItem != null) {
            MediaPreviewOverlay(session)
        }
    }
}

@Composable
private fun PickerHeader(
    title: String,
    limitText: String,
    onBack: () -> Unit,
) {
    val colors = LocalMediaPickerColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.media_picker_back),
                tint = colors.textPrimary,
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 4.dp, end = 12.dp),
        ) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 22.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = limitText,
                color = colors.textSecondary,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PickerTabs(
    tabs: List<MediaPickerTab>,
    selectedTab: MediaPickerTab,
    onSelectTab: (MediaPickerTab) -> Unit,
    onInfo: () -> Unit,
) {
    val colors = LocalMediaPickerColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LazyRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp),
        ) {
            items(tabs.size) { index ->
                val tab = tabs[index]
                PickerTabChip(
                    tab = tab,
                    selected = tab == selectedTab,
                    onClick = { onSelectTab(tab) },
                )
            }
        }
        IconButton(onClick = onInfo) {
            Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = stringResource(R.string.media_picker_info_button),
                tint = colors.textSecondary,
            )
        }
    }
}

@Composable
private fun PickerTabChip(
    tab: MediaPickerTab,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalMediaPickerColors.current
    val label = when (tab) {
        MediaPickerTab.All -> stringResource(R.string.media_picker_tab_all)
        MediaPickerTab.Photos -> stringResource(R.string.media_picker_tab_photos)
        MediaPickerTab.Videos -> stringResource(R.string.media_picker_tab_videos)
    }
    Surface(
        modifier = Modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(10.dp))
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab,
            ),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) colors.chipSelected else colors.surface.copy(alpha = 0.72f),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                color = if (selected) colors.chipSelectedText else colors.textSecondary,
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PartialAccessBanner(onSelectMore: () -> Unit) {
    val colors = LocalMediaPickerColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(9.dp),
        color = colors.noticeSurface,
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.PhotoLibrary,
                contentDescription = null,
                tint = colors.noticeIcon,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(R.string.media_picker_partial_access),
                color = colors.chipSelectedText,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 7.dp),
                maxLines = 1,
            )
            Text(
                text = stringResource(R.string.media_picker_partial_desc),
                color = colors.textSecondary,
                fontSize = 11.sp,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 9.dp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            TextButton(
                onClick = onSelectMore,
                modifier = Modifier.heightIn(min = 42.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = colors.accent),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = stringResource(R.string.media_picker_select_more),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun GalleryContent(
    session: MediaPickerSession,
    columns: Int,
    thumbnailSizePx: Int,
) {
    val colors = LocalMediaPickerColors.current
    val config = session.config
    when {
        session.loading && session.mediaItems.isEmpty() -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        color = colors.primary,
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.media_picker_loading),
                        color = colors.textSecondary,
                        fontSize = 14.sp,
                    )
                }
            }
        }
        session.loadError != null && session.mediaItems.isEmpty() -> {
            GalleryError(
                message = session.loadError.orEmpty(),
                onRetry = session::refresh,
            )
        }
        session.mediaItems.isEmpty() -> {
            GalleryEmpty(session = session)
        }
        else -> {
            if (session.currentTab == MediaPickerTab.Videos) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = GalleryContentPadding,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    GalleryItems(
                        session = session,
                        thumbnailSizePx = thumbnailSizePx,
                        forceSquare = true,
                    )
                }
            } else {
                LazyVerticalStaggeredGrid(
                    columns = StaggeredGridCells.Fixed(columns),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = GalleryContentPadding,
                    verticalItemSpacing = 6.dp,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    GalleryItems(
                        session = session,
                        thumbnailSizePx = thumbnailSizePx,
                    )
                }
            }
        }
    }
}

private val GalleryContentPadding = PaddingValues(
    start = 12.dp,
    top = 5.dp,
    end = 12.dp,
    bottom = 142.dp,
)

private fun LazyGridScope.GalleryItems(
    session: MediaPickerSession,
    thumbnailSizePx: Int,
    forceSquare: Boolean = false,
) {
    val config = session.config
    if (config.showsSourceTile) {
        item(key = "media-picker-source-tile") {
            SourceTile(
                config = config,
                onClick = session::openPrimaryPicker,
            )
        }
    }
    items(
        count = session.mediaItems.size,
        key = { index -> session.mediaItems[index].id },
        contentType = { index -> session.mediaItems[index].kind },
    ) { index ->
        val item = session.mediaItems[index]
        val selectedIndex = session.selected.indexOfFirst { it.id == item.id }
        MediaGridTile(
            item = item,
            selected = selectedIndex >= 0,
            selectionNumber = selectedIndex + 1,
            showSelectionNumber = config.showSelectionNumbers,
            onSelect = { session.toggle(item) },
            thumbnailSizePx = thumbnailSizePx,
            forceSquare = forceSquare,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private fun LazyStaggeredGridScope.GalleryItems(
    session: MediaPickerSession,
    thumbnailSizePx: Int,
) {
    val config = session.config
    if (config.showsSourceTile) {
        item(key = "media-picker-source-tile") {
            SourceTile(
                config = config,
                onClick = session::openPrimaryPicker,
            )
        }
    }
    items(
        count = session.mediaItems.size,
        key = { index -> session.mediaItems[index].id },
        contentType = { index -> session.mediaItems[index].kind },
    ) { index ->
        val item = session.mediaItems[index]
        val selectedIndex = session.selected.indexOfFirst { it.id == item.id }
        MediaGridTile(
            item = item,
            selected = selectedIndex >= 0,
            selectionNumber = selectedIndex + 1,
            showSelectionNumber = config.showSelectionNumbers,
            onSelect = { session.toggle(item) },
            thumbnailSizePx = thumbnailSizePx,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun SourceTile(
    config: MediaPickerConfig,
    onClick: () -> Unit,
) {
    val colors = LocalMediaPickerColors.current
    val hasCapture = config.canCapturePhotos || config.canCaptureVideos
    val title = when {
        hasCapture -> stringResource(R.string.media_picker_capture)
        else -> stringResource(R.string.media_picker_add)
    }
    val description = when {
        hasCapture -> stringResource(R.string.media_picker_capture_now)
        else -> stringResource(R.string.media_picker_add_subtitle)
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.92f)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, colors.outline.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
            .testTag(MediaPickerTestTags.SourceTile)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = colors.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .background(colors.surfaceElevated, CircleShape)
                    .border(1.dp, colors.divider, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = when {
                        hasCapture -> Icons.Filled.PhotoCamera
                        else -> Icons.Filled.Add
                    },
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(25.dp),
                )
            }
            Spacer(modifier = Modifier.height(9.dp))
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = description,
                color = colors.textSecondary,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MediaGridTile(
    item: MediaPickerItem,
    selected: Boolean,
    selectionNumber: Int,
    showSelectionNumber: Boolean,
    onSelect: () -> Unit,
    thumbnailSizePx: Int,
    forceSquare: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMediaPickerColors.current
    val shape = RoundedCornerShape(11.dp)
    val aspectRatio = if (forceSquare) 1f else imageAspectRatio(item)
    val kindLabel = when (item.kind) {
        MediaKind.Image -> stringResource(R.string.media_picker_photo)
        MediaKind.Video -> stringResource(R.string.media_picker_video)
    }
    val selectedDescription = if (selected) {
        stringResource(
            R.string.media_picker_selected_item_desc,
            kindLabel,
            selectionNumber,
        )
    } else {
        "$kindLabel, ${stringResource(R.string.media_picker_unselected_state)}"
    }
    Box(
        modifier = modifier
            .aspectRatio(aspectRatio)
            .clip(shape)
            .background(colors.surface)
            .border(
                width = if (selected) 2.5.dp else 0.5.dp,
                color = if (selected) colors.accent else colors.outline.copy(alpha = 0.65f),
                shape = shape,
            )
            .testTag(MediaPickerTestTags.mediaItem(item.id))
            .selectable(
                selected = selected,
                onClick = onSelect,
                role = Role.Checkbox,
            )
            .semantics { contentDescription = selectedDescription },
    ) {
        MediaThumbnail(item = item, thumbnailSizePx = thumbnailSizePx)

        if (item.kind == MediaKind.Video) {
            VideoDuration(item = item, modifier = Modifier.align(Alignment.BottomStart))
        }

        SelectionToggle(
            selected = selected,
            selectionNumber = selectionNumber.takeIf { showSelectionNumber },
            selectedDescription = selectedDescription,
            onToggle = onSelect,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .testTag(MediaPickerTestTags.mediaItemSelection(item.id)),
        )
    }
}

@Composable
private fun MediaThumbnail(
    item: MediaPickerItem,
    thumbnailSizePx: Int,
) {
    val colors = LocalMediaPickerColors.current
    val context = LocalContext.current
    val request = remember(
        item.uri,
        item.kind,
        item.sizeBytes,
        item.dateAddedMillis,
        thumbnailSizePx,
    ) {
        thumbnailRequest(context, item, thumbnailSizePx)
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        colors.surfaceElevated,
                        colors.surface,
                    ),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(colors.surface.copy(alpha = 0.82f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (item.kind == MediaKind.Video) {
                        Icons.Filled.PlayArrow
                    } else {
                        Icons.Filled.Image
                    },
                    contentDescription = null,
                    tint = colors.textSecondary.copy(alpha = 0.70f),
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (item.kind == MediaKind.Video) {
                    stringResource(R.string.media_picker_video)
                } else {
                    stringResource(R.string.media_picker_photo)
                },
                color = colors.textSecondary.copy(alpha = 0.68f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

private fun thumbnailRequest(
    context: android.content.Context,
    item: MediaPickerItem,
    thumbnailSizePx: Int,
): ImageRequest {
    val targetSizePx = thumbnailSizePx.coerceIn(256, 640)
    val cacheKey = if (item.kind == MediaKind.Video) {
        "media-picker-video:${item.id}:${item.sizeBytes}:${item.dateAddedMillis}:" +
            "$targetSizePx:system-thumbnail"
    } else {
        null
    }
    return ImageRequest.Builder(context)
        .data(item.uri)
        .size(targetSizePx)
        .precision(Precision.INEXACT)
        .crossfade(180)
        .apply {
            if (item.kind == MediaKind.Video) {
                fetcherFactory(VideoThumbnailFetcherFactory)
                if (cacheKey != null) {
                    memoryCacheKey(cacheKey)
                    diskCacheKey(cacheKey)
                }
            }
        }
        .build()
}

@Composable
private fun VideoDuration(
    item: MediaPickerItem,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMediaPickerColors.current
    val formatted = formatDuration(item.durationMillis)
    if (formatted.isEmpty()) return
    Row(
        modifier = modifier
            .padding(6.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color.Black.copy(alpha = 0.68f))
            .padding(horizontal = 5.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(
            imageVector = Icons.Filled.PlayArrow,
            contentDescription = null,
            tint = colors.onAccent,
            modifier = Modifier.size(11.dp),
        )
        Text(
            text = formatted,
            color = colors.onAccent,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun SelectionToggle(
    selected: Boolean,
    selectionNumber: Int?,
    selectedDescription: String,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMediaPickerColors.current
    val unselectedDescription = stringResource(R.string.media_picker_select)
    val description = if (selected) selectedDescription else unselectedDescription
    Box(
        modifier = modifier
            .size(44.dp)
            .toggleable(
                value = selected,
                role = Role.Checkbox,
                onValueChange = { onToggle() },
            )
            .semantics {
                contentDescription = description
                stateDescription = if (selected) {
                    selectedDescription
                } else {
                    unselectedDescription
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .background(
                    color = if (selected) colors.accent else Color.Black.copy(alpha = 0.18f),
                    shape = CircleShape,
                )
                .border(1.5.dp, Color.White.copy(alpha = 0.92f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected && selectionNumber == null) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = colors.onAccent,
                    modifier = Modifier.size(14.dp),
                )
            } else if (selected) {
                Text(
                    text = selectionNumber.toString(),
                    color = colors.onAccent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun SelectionTray(
    session: MediaPickerSession,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMediaPickerColors.current
    val canComplete = session.selected.size >= session.config.minSelection
    val hint = session.selectionMessage ?: if (session.selected.isEmpty()) {
        stringResource(R.string.media_picker_min_selection, session.config.minSelection)
    } else {
        stringResource(R.string.media_picker_selected_hint)
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(14.dp, RoundedCornerShape(20.dp))
            .testTag(MediaPickerTestTags.SelectionTray),
        shape = RoundedCornerShape(20.dp),
        color = colors.surface,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(
                            R.string.media_picker_selected_count,
                            session.selected.size,
                        ),
                        color = colors.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                    Text(
                        text = hint,
                        color = colors.textSecondary,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(start = 7.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp),
                ) {
                    items(
                        items = session.selected,
                        key = { it.id },
                    ) { item ->
                        SelectedThumbnail(
                            item = item,
                            onPreview = { session.openSelectedPreview(item) },
                            onRemove = { session.remove(item) },
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            OutlinedButton(
                onClick = { session.openSelectedPreview() },
                enabled = session.selected.isNotEmpty(),
                modifier = Modifier
                    .heightIn(min = 46.dp)
                    .testTag(MediaPickerTestTags.PreviewSelectedButton),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (session.selected.isNotEmpty()) {
                        colors.primary.copy(alpha = 0.32f)
                    } else {
                        colors.disabled.copy(alpha = 0.45f)
                    },
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = colors.surfaceElevated.copy(alpha = 0.72f),
                    contentColor = colors.primary,
                    disabledContentColor = colors.textSecondary.copy(alpha = 0.58f),
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(
                    text = stringResource(R.string.media_picker_preview),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Button(
                onClick = session::complete,
                enabled = canComplete,
                modifier = Modifier
                    .heightIn(min = 46.dp)
                    .widthIn(min = 88.dp)
                    .testTag(MediaPickerTestTags.DoneButton),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                    disabledContainerColor = colors.disabled,
                    disabledContentColor = colors.onPrimary.copy(alpha = 0.55f),
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Text(
                    text = stringResource(R.string.media_picker_done),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                )
            }
        }
    }
}

@Composable
private fun SelectedThumbnail(
    item: MediaPickerItem,
    onPreview: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = LocalMediaPickerColors.current
    val context = LocalContext.current
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(shape)
            .background(colors.surfaceElevated)
            .testTag(MediaPickerTestTags.selectedItem(item.id))
            .clickable(
                role = Role.Button,
                onClick = onPreview,
            )
            .semantics {
                contentDescription = context.getString(R.string.media_picker_preview) +
                    ": " + item.displayName
            },
        contentAlignment = Alignment.Center,
    ) {
        val request = remember(
            item.uri,
            item.kind,
            item.sizeBytes,
            item.dateAddedMillis,
        ) {
            thumbnailRequest(context, item, thumbnailSizePx = 128)
        }
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(3.dp)
                .size(15.dp)
                .background(Color.Black.copy(alpha = 0.65f), CircleShape)
                .clickable(
                    role = Role.Button,
                    onClick = onRemove,
                )
                .semantics {
                    contentDescription = context.getString(R.string.media_picker_remove) +
                        ": " + item.displayName
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(10.dp),
            )
        }
    }
}

@Composable
private fun GalleryEmpty(session: MediaPickerSession) {
    val colors = LocalMediaPickerColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.PhotoLibrary,
            contentDescription = null,
            tint = colors.textSecondary.copy(alpha = 0.7f),
            modifier = Modifier.size(48.dp),
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.media_picker_empty_title),
            color = colors.textPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.media_picker_empty_desc),
            color = colors.textSecondary,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(18.dp))
        OutlinedButton(
            onClick = session::openPrimaryPicker,
            modifier = Modifier.testTag(MediaPickerTestTags.EmptyAddButton),
            shape = RoundedCornerShape(14.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.media_picker_add_media),
            )
        }
    }
}

@Composable
private fun GalleryError(
    message: String,
    onRetry: () -> Unit,
) {
    val colors = LocalMediaPickerColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.media_picker_error_title),
            color = colors.textPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = message,
            color = colors.textSecondary,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(18.dp))
        Button(
            onClick = onRetry,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.primary,
                contentColor = colors.onPrimary,
            ),
        ) {
            Text(text = stringResource(R.string.media_picker_retry))
        }
    }
}

@Composable
private fun SourceSheetOverlay(
    visible: Boolean,
    config: MediaPickerConfig,
    onDismiss: () -> Unit,
    onCapturePhoto: () -> Unit,
    onCaptureVideo: () -> Unit,
    onPickImages: () -> Unit,
    onPickVideos: () -> Unit,
) {
    val colors = LocalMediaPickerColors.current
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(150)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.scrim)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = slideInVertically(
                    animationSpec = tween(260),
                    initialOffsetY = { it },
                ),
                exit = slideOutVertically(
                    animationSpec = tween(200),
                    targetOffsetY = { it },
                ),
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                    .testTag(MediaPickerTestTags.SourceSheet)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                    shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
                    color = colors.surface,
                    shadowElevation = 24.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .imePadding()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .size(width = 38.dp, height = 4.dp)
                                .background(colors.outline, CircleShape)
                                .align(Alignment.CenterHorizontally),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.media_picker_add),
                                    color = colors.textPrimary,
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = stringResource(R.string.media_picker_add_subtitle),
                                    color = colors.textSecondary,
                                    fontSize = 12.sp,
                                )
                            }
                            IconButton(onClick = onDismiss) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.media_picker_close),
                                    tint = colors.textSecondary,
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.padding(top = 4.dp, bottom = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            if (config.canCapturePhotos) {
                                SourceOption(
                                    icon = Icons.Filled.PhotoCamera,
                                    title = stringResource(R.string.media_picker_source_photo),
                                    description = stringResource(
                                        R.string.media_picker_source_photo_desc,
                                    ),
                                    iconBackground = Color(0xFFFBE2D9),
                                    iconColor = Color(0xFFF16F47),
                                    testTag = MediaPickerTestTags.SourcePhoto,
                                    onClick = onCapturePhoto,
                                )
                            }
                            if (config.canCaptureVideos) {
                                SourceOption(
                                    icon = Icons.Filled.Videocam,
                                    title = stringResource(R.string.media_picker_source_video),
                                    description = stringResource(
                                        R.string.media_picker_source_video_desc,
                                    ),
                                    iconBackground = Color(0xFFF4DDE3),
                                    iconColor = Color(0xFFB14E67),
                                    testTag = MediaPickerTestTags.SourceVideo,
                                    onClick = onCaptureVideo,
                                )
                            }
                            if (config.canPickImages) {
                                SourceOption(
                                    icon = Icons.Filled.Image,
                                    title = stringResource(R.string.media_picker_source_images),
                                    description = stringResource(
                                        R.string.media_picker_source_images_desc,
                                    ),
                                    iconBackground = Color(0xFFE1EDE4),
                                    iconColor = Color(0xFF3B7662),
                                    testTag = MediaPickerTestTags.SourceImages,
                                    onClick = onPickImages,
                                )
                            }
                            if (config.canPickVideos) {
                                SourceOption(
                                    icon = Icons.Filled.Videocam,
                                    title = stringResource(R.string.media_picker_source_videos),
                                    description = stringResource(
                                        R.string.media_picker_source_videos_desc,
                                    ),
                                    iconBackground = Color(0xFFE8E2F0),
                                    iconColor = Color(0xFF685887),
                                    testTag = MediaPickerTestTags.SourceVideos,
                                    onClick = onPickVideos,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceOption(
    icon: ImageVector,
    title: String,
    description: String,
    iconBackground: Color,
    iconColor: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    val colors = LocalMediaPickerColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 62.dp)
            .clip(RoundedCornerShape(14.dp))
            .testTag(testTag)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceElevated.copy(alpha = 0.68f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(iconBackground, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(23.dp),
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
            ) {
                Text(
                    text = title,
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = description,
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun AccessDialogOverlay(
    visible: Boolean,
    accessState: MediaAccessState,
    reason: AccessDialogReason,
    canRequestAgain: Boolean,
    onPrimary: () -> Unit,
    onSecondary: () -> Unit,
) {
    val colors = LocalMediaPickerColors.current
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(150)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.scrim)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onSecondary,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 340.dp)
                    .padding(horizontal = 18.dp)
                    .testTag(MediaPickerTestTags.AccessDialog)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
                shape = RoundedCornerShape(18.dp),
                color = colors.surface,
                shadowElevation = 22.dp,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AccessArtwork()
                    Spacer(modifier = Modifier.height(16.dp))
                    if (accessState == MediaAccessState.Partial) {
                        Text(
                            text = stringResource(R.string.media_picker_partial_access) +
                                " · ANDROID 14",
                            color = colors.textSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(5.dp))
                    }
                    val title = when {
                        accessState == MediaAccessState.Partial ->
                            stringResource(R.string.media_picker_access_title)
                        reason == AccessDialogReason.Denied && !canRequestAgain ->
                            stringResource(R.string.media_picker_permission_denied_title)
                        else -> stringResource(R.string.media_picker_permission_title)
                    }
                    val description = when {
                        accessState == MediaAccessState.Partial ->
                            stringResource(R.string.media_picker_access_desc)
                        reason == AccessDialogReason.Denied && !canRequestAgain ->
                            stringResource(R.string.media_picker_permission_denied_desc)
                        else -> stringResource(R.string.media_picker_permission_desc)
                    }
                    Text(
                        text = title,
                        color = colors.textPrimary,
                        fontSize = 18.sp,
                        lineHeight = 23.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = description,
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = onPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(15.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                        ),
                    ) {
                        Text(
                            text = when {
                                accessState == MediaAccessState.Partial ->
                                    stringResource(R.string.media_picker_access_primary)
                                !canRequestAgain ->
                                    stringResource(R.string.media_picker_open_settings)
                                else -> stringResource(R.string.media_picker_continue)
                            },
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Spacer(modifier = Modifier.height(7.dp))
                    TextButton(
                        onClick = onSecondary,
                        modifier = Modifier.heightIn(min = 44.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.media_picker_access_secondary),
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AccessArtwork() {
    val colors = LocalMediaPickerColors.current
    Box(modifier = Modifier.size(74.dp)) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(51.dp)
                .background(Color(0xFFE4EDE6), RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Image,
                contentDescription = null,
                tint = Color(0xFF8BB2A2),
                modifier = Modifier.size(22.dp),
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .size(48.dp)
                .background(Color(0xFFF4DDE3), RoundedCornerShape(15.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.PhotoCamera,
                contentDescription = null,
                tint = Color(0xFFB14E67),
                modifier = Modifier.size(24.dp),
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(23.dp)
                .background(colors.accent, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "14",
                color = colors.onAccent,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun InfoDialogOverlay(
    visible: Boolean,
    onDismiss: () -> Unit,
) {
    val colors = LocalMediaPickerColors.current
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(160)),
        exit = fadeOut(tween(140)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.scrim)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 360.dp)
                    .padding(horizontal = 20.dp)
                    .testTag(MediaPickerTestTags.InfoDialog)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
                shape = RoundedCornerShape(18.dp),
                color = colors.surface,
                shadowElevation = 18.dp,
            ) {
                Column(modifier = Modifier.padding(22.dp)) {
                    Text(
                        text = stringResource(R.string.media_picker_info_title),
                        color = colors.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.media_picker_info_desc),
                        color = colors.textSecondary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                        ),
                    ) {
                        Text(
                            text = stringResource(R.string.media_picker_close),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

private fun imageAspectRatio(item: MediaPickerItem): Float {
    val width = item.width ?: 0
    val height = item.height ?: 0
    val actual = if (width > 0 && height > 0) {
        width.toFloat() / height.toFloat()
    } else {
        1f
    }
    return actual.coerceIn(0.72f, 1.35f)
}

private fun formatDuration(durationMillis: Long?): String {
    if (durationMillis == null || durationMillis <= 0L) return ""
    val totalSeconds = durationMillis / 1_000L
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
    }
}

