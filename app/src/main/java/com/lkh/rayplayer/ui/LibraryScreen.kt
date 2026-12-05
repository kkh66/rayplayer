package com.lkh.rayplayer.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.lkh.rayplayer.data.Library
import com.lkh.rayplayer.data.SavedState
import com.lkh.rayplayer.data.Store
import com.lkh.rayplayer.data.VideoItem
import com.lkh.rayplayer.player.PlayerController
import com.lkh.rayplayer.render.Projection
import com.lkh.rayplayer.render.VideoFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun LibraryScreen(controller: PlayerController, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val store = remember { Store(context) }
    var granted by remember {
        mutableStateOf(
            context.checkSelfPermission(Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var videos by remember { mutableStateOf(emptyList<VideoItem>()) }
    var recent by remember { mutableStateOf(store.recent()) }
    var query by remember { mutableStateOf("") }
    var selectedFolder by remember { mutableStateOf<String?>(null) }
    var byName by remember { mutableStateOf(false) }
    var gridMode by remember { mutableStateOf(true) }
    var reload by remember { mutableIntStateOf(0) }
    var showUrl by remember { mutableStateOf(false) }

    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            // Keep access after a restart so the file can sit in the recent list.
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val name = runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { if (it.moveToFirst()) it.getString(0) else null }
            }.getOrNull() ?: uri.lastPathSegment ?: "视频"
            controller.open(VideoItem(uri, name))
        }
    }

    LaunchedEffect(granted, reload) {
        if (granted) videos = withContext(Dispatchers.IO) { Library.queryLocal(context) }
        recent = store.recent()
    }

    val folderCounts = remember(videos) {
        videos.asSequence()
            .map { it.folder }
            .filter { it.isNotEmpty() }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { it.key to it.value }
    }

    LaunchedEffect(folderCounts) {
        if (selectedFolder != null && folderCounts.none { it.first == selectedFolder }) {
            selectedFolder = null
        }
    }

    val words = remember(query) {
        query.trim().lowercase().split(' ').filter { it.isNotEmpty() }
    }
    val shown = remember(videos, words, selectedFolder, byName) {
        videos
            .asSequence()
            .filter { v -> selectedFolder == null || v.folder == selectedFolder }
            .filter { v ->
                words.all { v.name.lowercase().contains(it) || v.folder.lowercase().contains(it) }
            }
            .let { seq ->
                if (byName) seq.sortedBy { it.name.lowercase() } else seq.sortedByDescending { it.modified }
            }
            .toList()
    }

    val videoByUri = remember(videos) { videos.associateBy { it.uri } }
    val isFiltering = words.isNotEmpty() || selectedFolder != null

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(RayColors.Background),
    ) {
        LibraryTopBar(
            controller = controller,
            query = query,
            onQueryChange = { query = it },
            gridMode = gridMode,
            onGridModeChange = { gridMode = it },
            byName = byName,
            onToggleSort = { byName = !byName },
            onRefresh = { reload++ },
            onOpenFile = { pickFile.launch(arrayOf("video/*")) },
            onOpenUrl = { showUrl = true },
        )

        LazyVerticalGrid(
            columns = if (gridMode) GridCells.Adaptive(minSize = 248.dp) else GridCells.Fixed(1),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(if (gridMode) 16.dp else 8.dp),
        ) {
            if (!isFiltering && recent.isNotEmpty()) {
                item(key = "recent_header", span = { GridItemSpan(maxLineSpan) }) {
                    SectionHeader(
                        title = "最近播放",
                        count = recent.take(8).size,
                        subtitle = "继续上次进度",
                    )
                }
                item(key = "recent_shelf", span = { GridItemSpan(maxLineSpan) }) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(bottom = 8.dp),
                    ) {
                        items(recent.take(8), key = { "r:" + it.uri }) { item ->
                            val full = videoByUri[item.uri] ?: item
                            val saved = remember(full.uri, reload) { store.load(full.uri) }
                            RecentVideoCard(
                                item = full,
                                saved = saved,
                                onClick = { controller.open(full) },
                            )
                        }
                    }
                }
            }

            if (granted && folderCounts.size > 1) {
                item(key = "folder_filters", span = { GridItemSpan(maxLineSpan) }) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(top = 2.dp, bottom = 4.dp),
                    ) {
                        item(key = "folder_all") {
                            RayPillChip(
                                label = "全部文件夹",
                                count = videos.size,
                                selected = selectedFolder == null,
                                onClick = { selectedFolder = null },
                            )
                        }
                        items(folderCounts, key = { "f:" + it.first }) { (folder, count) ->
                            RayPillChip(
                                label = folder,
                                count = count,
                                selected = selectedFolder == folder,
                                onClick = { selectedFolder = if (selectedFolder == folder) null else folder },
                            )
                        }
                    }
                }
            }

            item(key = "local_header", span = { GridItemSpan(maxLineSpan) }) {
                SectionHeader(
                    title = "本机视频",
                    count = if (granted) shown.size else null,
                    trailing = if (isFiltering) {
                        {
                            RayActionButton(
                                onClick = {
                                    query = ""
                                    selectedFolder = null
                                },
                                label = "清除筛选",
                                icon = RayIcons.Close,
                                subtle = true,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    } else {
                        null
                    },
                )
            }

            if (!granted) {
                item(key = "permission_card", span = { GridItemSpan(maxLineSpan) }) {
                    LibraryEmptyState(
                        icon = RayIcons.Film,
                        title = "访问本机视频库",
                        description = "授予读取视频权限后即可自动索引本机 VR / 3D 与普通影片，也可直接通过右上角打开单个文件或网络链接。",
                        actionLabel = "授予读取权限",
                        onAction = { askPermission.launch(Manifest.permission.READ_MEDIA_VIDEO) },
                    )
                }
            } else if (shown.isEmpty()) {
                item(key = "empty_card", span = { GridItemSpan(maxLineSpan) }) {
                    if (isFiltering) {
                        LibraryEmptyState(
                            icon = RayIcons.Search,
                            title = "没有匹配的视频",
                            description = "尝试更换关键词，或清除当前的文件夹筛选条件。",
                            actionLabel = "清除筛选",
                            onAction = {
                                query = ""
                                selectedFolder = null
                            },
                        )
                    } else {
                        LibraryEmptyState(
                            icon = RayIcons.FolderOpen,
                            title = "本机暂无索引视频",
                            description = "将视频放入平板存储目录后点击刷新，或直接选择文件与网络链接播放。",
                            actionLabel = "打开文件",
                            onAction = { pickFile.launch(arrayOf("video/*")) },
                        )
                    }
                }
            } else {
                items(shown, key = { it.uri.toString() }) { item ->
                    val saved = remember(item.uri, reload) { store.load(item.uri) }
                    if (gridMode) {
                        VideoGridCard(
                            item = item,
                            saved = saved,
                            onClick = { controller.open(item) },
                        )
                    } else {
                        VideoListRow(
                            item = item,
                            saved = saved,
                            onClick = { controller.open(item) },
                        )
                    }
                }
            }
        }
    }

    if (showUrl) {
        OpenUrlDialog(
            onDismiss = { showUrl = false },
            onConfirm = { trimmed ->
                val uri = Uri.parse(trimmed)
                showUrl = false
                controller.open(VideoItem(uri, uri.lastPathSegment ?: trimmed))
            },
        )
    }
}

@Composable
private fun LibraryTopBar(
    controller: PlayerController,
    query: String,
    onQueryChange: (String) -> Unit,
    gridMode: Boolean,
    onGridModeChange: (Boolean) -> Unit,
    byName: Boolean,
    onToggleSort: () -> Unit,
    onRefresh: () -> Unit,
    onOpenFile: () -> Unit,
    onOpenUrl: () -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .background(RayColors.Surface),
    ) {
        val compact = maxWidth < 860.dp
        Column(Modifier.fillMaxWidth()) {
            if (!compact) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    BrandMark()
                    GlassesStatusPill(
                        controller = controller,
                        modifier = Modifier.widthIn(max = 310.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    LibrarySearchField(
                        query = query,
                        onQueryChange = onQueryChange,
                        modifier = Modifier.weight(1f),
                    )
                    ViewModeToggle(gridMode = gridMode, onGridModeChange = onGridModeChange)
                    RayActionButton(
                        onClick = onToggleSort,
                        label = if (byName) "按名称" else "按时间",
                        icon = RayIcons.Sort,
                    )
                    RayActionButton(
                        onClick = onRefresh,
                        icon = RayIcons.Refresh,
                    )
                    RayActionButton(
                        onClick = onOpenUrl,
                        label = "打开链接",
                        icon = RayIcons.Link,
                    )
                    RayActionButton(
                        onClick = onOpenFile,
                        label = "打开文件",
                        icon = RayIcons.FolderOpen,
                        primary = true,
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BrandMark()
                        GlassesStatusPill(
                            controller = controller,
                            modifier = Modifier.weight(1f),
                        )
                        RayActionButton(
                            onClick = onOpenUrl,
                            icon = RayIcons.Link,
                        )
                        RayActionButton(
                            onClick = onOpenFile,
                            label = "打开文件",
                            icon = RayIcons.FolderOpen,
                            primary = true,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LibrarySearchField(
                            query = query,
                            onQueryChange = onQueryChange,
                            modifier = Modifier.weight(1f),
                        )
                        ViewModeToggle(gridMode = gridMode, onGridModeChange = onGridModeChange)
                        RayActionButton(
                            onClick = onToggleSort,
                            label = if (byName) "名称" else "时间",
                            icon = RayIcons.Sort,
                        )
                        RayActionButton(
                            onClick = onRefresh,
                            icon = RayIcons.Refresh,
                        )
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(RayColors.BorderSubtle))
        }
    }
}

@Composable
private fun BrandMark() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(RayColors.AccentTint)
                .border(1.dp, RayColors.AccentBorder, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = RayIcons.Glasses,
                contentDescription = null,
                tint = RayColors.AccentBright,
                modifier = Modifier.size(19.dp),
            )
        }
        Text(
            text = "RayPlayer",
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
            ),
            color = RayColors.TextPrimary,
            maxLines = 1,
        )
    }
}

@Composable
private fun GlassesStatusPill(
    controller: PlayerController,
    modifier: Modifier = Modifier,
) {
    val active = controller.glassesConnected || controller.hasExternalDisplay
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val shape = RoundedCornerShape(10.dp)

    val dotColor = when {
        controller.glassesConnected && controller.hasExternalDisplay -> RayColors.Success
        active -> RayColors.Accent
        else -> RayColors.Warning
    }
    val statusLine = buildString {
        append(controller.glassesStatus)
        if (controller.hasExternalDisplay) {
            append(" · ")
            append(controller.externalDisplay)
        } else {
            append(" · 本机预览")
        }
    }

    val bgColor by animateColorAsState(
        targetValue = when {
            active && hovered -> RayColors.SuccessTint.copy(alpha = 0.22f)
            active -> RayColors.SurfaceElevated
            hovered -> RayColors.SurfaceHigher
            else -> RayColors.Background
        },
        animationSpec = tween(130),
        label = "statusBg",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            controller.glassesConnected && controller.hasExternalDisplay -> RayColors.SuccessBorder
            hovered -> RayColors.BorderStrong
            else -> RayColors.BorderSubtle
        },
        animationSpec = tween(130),
        label = "statusBorder",
    )

    Row(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .hoverable(interactionSource)
            .then(
                if (!controller.glassesConnected) {
                    Modifier
                        .pointerHoverIcon(PointerIcon.Hand)
                        .clickable(interactionSource = interactionSource, indication = null) {
                            controller.connectGlasses()
                        }
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        StatusDot(color = dotColor, size = 7.dp)
        Text(
            text = statusLine,
            style = MaterialTheme.typography.bodySmall.merge(TabularNumStyle),
            color = if (active) RayColors.TextPrimary else RayColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun LibrarySearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(10.dp)

    val borderColor by animateColorAsState(
        targetValue = if (focused) RayColors.AccentBorder else RayColors.BorderDefault,
        animationSpec = tween(140),
        label = "searchBorder",
    )
    val bgColor by animateColorAsState(
        targetValue = if (focused) RayColors.Background else RayColors.SurfaceElevated,
        animationSpec = tween(140),
        label = "searchBg",
    )

    Row(
        modifier = modifier
            .height(38.dp)
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = RayIcons.Search,
            contentDescription = null,
            tint = if (focused) RayColors.Accent else RayColors.TextTertiary,
            modifier = Modifier.size(16.dp),
        )
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (query.isEmpty()) {
                Text(
                    text = "搜索文件名或文件夹…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = RayColors.TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                interactionSource = interactionSource,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = RayColors.TextPrimary),
                cursorBrush = SolidColor(RayColors.Accent),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(RayColors.SurfaceHigher)
                    .pointerHoverIcon(PointerIcon.Hand)
                    .clickable(onClick = { onQueryChange("") }),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = RayIcons.Close,
                    contentDescription = "清除搜索",
                    tint = RayColors.TextSecondary,
                    modifier = Modifier.size(12.dp),
                )
            }
        }
    }
}

@Composable
private fun ViewModeToggle(
    gridMode: Boolean,
    onGridModeChange: (Boolean) -> Unit,
) {
    val containerShape = RoundedCornerShape(10.dp)
    val itemShape = RoundedCornerShape(7.dp)
    Row(
        modifier = Modifier
            .clip(containerShape)
            .background(RayColors.Background)
            .border(1.dp, RayColors.BorderDefault, containerShape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        listOf(true to RayIcons.GridView, false to RayIcons.ListView).forEach { (isGrid, icon) ->
            val selected = gridMode == isGrid
            val interactionSource = remember { MutableInteractionSource() }
            val hovered by interactionSource.collectIsHoveredAsState()
            val bg by animateColorAsState(
                targetValue = when {
                    selected -> RayColors.AccentTint
                    hovered -> RayColors.SurfaceHigher
                    else -> Color.Transparent
                },
                animationSpec = tween(120),
                label = "viewBg",
            )
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(itemShape)
                    .background(bg)
                    .then(
                        if (selected) Modifier.border(1.dp, RayColors.AccentBorder, itemShape) else Modifier,
                    )
                    .hoverable(interactionSource)
                    .pointerHoverIcon(PointerIcon.Hand)
                    .clickable(interactionSource = interactionSource, indication = null) {
                        onGridModeChange(isGrid)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = if (isGrid) "网格视图" else "列表视图",
                    tint = if (selected) RayColors.AccentBright else RayColors.TextSecondary,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    count: Int? = null,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = RayColors.TextPrimary,
        )
        if (count != null) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(RayColors.SurfaceHigher)
                    .border(1.dp, RayColors.BorderSubtle, RoundedCornerShape(6.dp))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            ) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall.merge(TabularNumStyle),
                    color = RayColors.TextSecondary,
                )
            }
        }
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = RayColors.TextTertiary,
            )
        }
        Spacer(Modifier.weight(1f))
        trailing?.invoke()
    }
}

@Composable
private fun RecentVideoCard(
    item: VideoItem,
    saved: SavedState?,
    onClick: () -> Unit,
) {
    val format = saved?.format ?: VideoFormat.guess(item.name, item.width, item.height)
    val isSpatial = format.projection != Projection.FLAT || format.stereo
    val totalDur = item.durationMs.takeIf { it > 0 } ?: saved?.durationMs ?: 0L
    val progress = computeProgress(saved?.positionMs ?: 0L, totalDur)

    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.98f else 1f, tween(110), label = "recentScale")
    val borderColor by animateColorAsState(
        targetValue = if (hovered) RayColors.AccentBorder else RayColors.BorderSubtle,
        animationSpec = tween(140),
        label = "recentBorder",
    )
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = Modifier
            .width(268.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(RayColors.SurfaceElevated)
            .border(1.dp, borderColor, shape)
            .hoverable(interactionSource)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick),
    ) {
        MediaThumbnailBox(
            uri = item.uri,
            format = format,
            isSpatial = isSpatial,
            durationMs = totalDur,
            progress = progress,
            hovered = hovered,
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
        )
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleSmall,
                color = RayColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val meta = buildList {
                saved?.positionMs?.takeIf { it > 0 }?.let { add("看到 ${formatTime(it)}") }
                item.folder.takeIf { it.isNotEmpty() }?.let { add(it) }
                if (item.width > 0) add("${item.width}×${item.height}")
            }.joinToString(" · ").ifEmpty { "点击继续播放" }
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall.merge(TabularNumStyle),
                color = if ((saved?.positionMs ?: 0L) > 0L) RayColors.AccentBright else RayColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun VideoGridCard(
    item: VideoItem,
    saved: SavedState?,
    onClick: () -> Unit,
) {
    val format = saved?.format ?: VideoFormat.guess(item.name, item.width, item.height)
    val isSpatial = format.projection != Projection.FLAT || format.stereo
    val totalDur = item.durationMs.takeIf { it > 0 } ?: saved?.durationMs ?: 0L
    val progress = computeProgress(saved?.positionMs ?: 0L, totalDur)

    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.985f else 1f, tween(110), label = "cardScale")
    val borderColor by animateColorAsState(
        targetValue = if (hovered) RayColors.AccentBorder else RayColors.BorderSubtle,
        animationSpec = tween(140),
        label = "cardBorder",
    )
    val bgColor by animateColorAsState(
        targetValue = if (hovered) RayColors.SurfaceHigher else RayColors.SurfaceElevated,
        animationSpec = tween(140),
        label = "cardBg",
    )
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .hoverable(interactionSource)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick),
    ) {
        MediaThumbnailBox(
            uri = item.uri,
            format = format,
            isSpatial = isSpatial,
            durationMs = totalDur,
            progress = progress,
            hovered = hovered,
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
        )
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleSmall,
                color = RayColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val secondary = buildList {
                    item.folder.takeIf { it.isNotEmpty() }?.let { add(it) }
                    if (item.width > 0) add("${item.width}×${item.height}")
                    if (item.size > 0) add(formatSize(item.size))
                }.joinToString(" · ")
                Text(
                    text = secondary.ifEmpty { format.label },
                    style = MaterialTheme.typography.bodySmall.merge(TabularNumStyle),
                    color = RayColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                saved?.positionMs?.takeIf { it > 0 }?.let { pos ->
                    Text(
                        text = formatTime(pos),
                        style = MaterialTheme.typography.labelSmall.merge(TabularNumStyle),
                        color = RayColors.AccentBright,
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoListRow(
    item: VideoItem,
    saved: SavedState?,
    onClick: () -> Unit,
) {
    val format = saved?.format ?: VideoFormat.guess(item.name, item.width, item.height)
    val isSpatial = format.projection != Projection.FLAT || format.stereo
    val totalDur = item.durationMs.takeIf { it > 0 } ?: saved?.durationMs ?: 0L
    val progress = computeProgress(saved?.positionMs ?: 0L, totalDur)

    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val bgColor by animateColorAsState(
        targetValue = when {
            pressed -> RayColors.SurfaceHover
            hovered -> RayColors.SurfaceHigher
            else -> RayColors.SurfaceElevated
        },
        animationSpec = tween(120),
        label = "rowBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (hovered) RayColors.BorderStrong else RayColors.BorderSubtle,
        animationSpec = tween(120),
        label = "rowBorder",
    )
    val shape = RoundedCornerShape(12.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .hoverable(interactionSource)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .width(96.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(8.dp))
                .border(1.dp, RayColors.BorderSubtle, RoundedCornerShape(8.dp)),
        ) {
            VideoThumbnail(
                uri = item.uri,
                isSpatial = isSpatial,
                modifier = Modifier.fillMaxSize(),
            )
            if (progress > 0f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color(0x66000000)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                            .background(RayColors.Accent),
                    )
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = RayColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                FormatBadge(format = format)
            }
            val meta = buildList {
                item.folder.takeIf { it.isNotEmpty() }?.let { add(it) }
                if (item.width > 0) add("${item.width}×${item.height}")
                if (item.size > 0) add(formatSize(item.size))
                saved?.positionMs?.takeIf { it > 0 }?.let { add("看到 ${formatTime(it)}") }
            }.joinToString(" · ")
            if (meta.isNotEmpty()) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall.merge(TabularNumStyle),
                    color = RayColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (totalDur > 0L) {
            Text(
                text = formatTime(totalDur),
                style = MaterialTheme.typography.labelMedium.merge(TabularNumStyle),
                color = RayColors.TextSecondary,
                modifier = Modifier.padding(end = 6.dp),
            )
        }
    }
}

@Composable
private fun MediaThumbnailBox(
    uri: Uri,
    format: VideoFormat,
    isSpatial: Boolean,
    durationMs: Long,
    progress: Float,
    hovered: Boolean,
    modifier: Modifier = Modifier,
) {
    val hoverAlpha by animateFloatAsState(
        targetValue = if (hovered) 1f else 0f,
        animationSpec = tween(150),
        label = "playOverlay",
    )

    Box(modifier = modifier.background(RayColors.Background)) {
        VideoThumbnail(
            uri = uri,
            isSpatial = isSpatial,
            modifier = Modifier.fillMaxSize(),
        )
        // Subtle bottom gradient scrim for clean badge legibility
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(48.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color(0xCC090B0E)),
                    ),
                ),
        )
        FormatBadge(
            format = format,
            overMedia = true,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp),
        )
        if (durationMs > 0L) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 8.dp, bottom = if (progress > 0f) 10.dp else 8.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xCC090B0E))
                    .border(1.dp, RayColors.BorderSubtle, RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    text = formatTime(durationMs),
                    style = MaterialTheme.typography.labelSmall.merge(TabularNumStyle),
                    color = RayColors.TextPrimary,
                )
            }
        }
        // Subtle play glyph appears on mouse hover
        if (hoverAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = hoverAlpha }
                    .background(Color(0x38090B0E)),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(RayColors.HudGlass)
                        .border(1.dp, RayColors.AccentBorder, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = RayIcons.Play,
                        contentDescription = null,
                        tint = RayColors.AccentBright,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        if (progress > 0f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(Color(0x4DFFFFFF)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .background(RayColors.Accent),
                )
            }
        }
    }
}

@Composable
private fun LibraryEmptyState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        val shape = RoundedCornerShape(16.dp)
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(RayColors.SurfaceElevated)
                .border(1.dp, RayColors.BorderSubtle, shape)
                .padding(horizontal = 28.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(RayColors.AccentTint)
                    .border(1.dp, RayColors.AccentBorder, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = RayColors.AccentBright,
                    modifier = Modifier.size(24.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = RayColors.TextPrimary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = RayColors.TextSecondary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(2.dp))
            RayActionButton(
                onClick = onAction,
                label = actionLabel,
                primary = true,
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun OpenUrlDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var url by remember { mutableStateOf("") }
    val valid = url.trim().startsWith("http://") || url.trim().startsWith("https://")
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val dialogShape = RoundedCornerShape(18.dp)
    val fieldShape = RoundedCornerShape(10.dp)

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .clip(dialogShape)
                .background(RayColors.Surface)
                .border(1.dp, RayColors.BorderDefault, dialogShape)
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(RayColors.AccentTint)
                        .border(1.dp, RayColors.AccentBorder, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = RayIcons.Link,
                        contentDescription = null,
                        tint = RayColors.AccentBright,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "打开网络视频链接",
                        style = MaterialTheme.typography.titleMedium,
                        color = RayColors.TextPrimary,
                    )
                    Text(
                        text = "支持 HTTP / HTTPS 直链流媒体播放",
                        style = MaterialTheme.typography.bodySmall,
                        color = RayColors.TextSecondary,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(fieldShape)
                    .background(RayColors.Background)
                    .border(
                        width = 1.dp,
                        color = if (focused) RayColors.AccentBorder else RayColors.BorderDefault,
                        shape = fieldShape,
                    )
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (url.isEmpty()) {
                        Text(
                            text = "https://example.com/video.mp4",
                            style = MaterialTheme.typography.bodyMedium,
                            color = RayColors.TextTertiary,
                            maxLines = 1,
                        )
                    }
                    BasicTextField(
                        value = url,
                        onValueChange = { url = it },
                        singleLine = true,
                        interactionSource = interactionSource,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { if (valid) onConfirm(url.trim()) }),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = RayColors.TextPrimary),
                        cursorBrush = SolidColor(RayColors.Accent),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (url.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(RayColors.SurfaceHigher)
                            .pointerHoverIcon(PointerIcon.Hand)
                            .clickable { url = "" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = RayIcons.Close,
                            contentDescription = "清除",
                            tint = RayColors.TextSecondary,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
            ) {
                RayActionButton(
                    onClick = onDismiss,
                    label = "取消",
                    subtle = true,
                )
                RayActionButton(
                    onClick = { if (valid) onConfirm(url.trim()) },
                    label = "开始播放",
                    icon = RayIcons.Play,
                    primary = true,
                    enabled = valid,
                )
            }
        }
    }
}

private fun computeProgress(positionMs: Long, durationMs: Long): Float {
    if (positionMs <= 0L || durationMs <= 0L) return 0f
    return (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0.02f, 1f)
}

fun formatTime(ms: Long): String {
    val s = (ms.coerceAtLeast(0L)) / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s % 3600 / 60, s % 60) else "%02d:%02d".format(s / 60, s % 60)
}

fun formatSize(bytes: Long): String =
    if (bytes >= 1L shl 30) "%.1f GB".format(bytes / 1073741824.0) else "%d MB".format(bytes shr 20)
