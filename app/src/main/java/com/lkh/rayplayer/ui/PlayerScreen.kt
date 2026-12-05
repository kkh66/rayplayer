package com.lkh.rayplayer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import com.lkh.rayplayer.player.PlayerController
import com.lkh.rayplayer.player.TrackOption
import com.lkh.rayplayer.render.Layout
import com.lkh.rayplayer.render.Projection
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun PlayerScreen(c: PlayerController, modifier: Modifier = Modifier) {
    BackHandler { c.close() }
    var showInspector by remember { mutableStateOf(true) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(RayColors.Background),
    ) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val stacked = maxWidth < 720.dp
            val inspectorWidth = if (maxWidth >= 980.dp) 360.dp else 320.dp

            if (!stacked) {
                Row(Modifier.fillMaxSize()) {
                    StageArea(c, Modifier.weight(1f).fillMaxHeight())
                    AnimatedVisibility(
                        visible = showInspector,
                        enter = expandHorizontally(tween(180)) + fadeIn(tween(160)),
                        exit = shrinkHorizontally(tween(160)) + fadeOut(tween(120)),
                    ) {
                        Row(Modifier.fillMaxHeight()) {
                            Box(Modifier.width(1.dp).fillMaxHeight().background(RayColors.BorderSubtle))
                            InspectorRail(c, Modifier.width(inspectorWidth).fillMaxHeight())
                        }
                    }
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    StageArea(c, Modifier.weight(1f).fillMaxWidth())
                    if (showInspector) {
                        Box(Modifier.fillMaxWidth().height(1.dp).background(RayColors.BorderSubtle))
                        InspectorRail(c, Modifier.weight(1f).fillMaxWidth())
                    }
                }
            }
        }

        TransportDock(
            c = c,
            showInspector = showInspector,
            onToggleInspector = { showInspector = !showInspector },
        )
    }
}

@Composable
private fun StageArea(c: PlayerController, modifier: Modifier = Modifier) {
    Box(modifier.background(if (c.hasExternalDisplay) RayColors.Background else Color.Black)) {
        if (c.hasExternalDisplay) {
            GlassesCinemaStage(c, Modifier.fillMaxSize())
        } else {
            LocalPreviewStage(c, Modifier.fillMaxSize())
        }
    }
}

/**
 * Rich spatial cinema console shown on the tablet when video is outputting directly to the glasses.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GlassesCinemaStage(c: PlayerController, modifier: Modifier = Modifier) {
    val item = c.current
    val isSpatial = c.format.projection != Projection.FLAT || c.format.stereo
    val stageGlow = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color(0x1838BDF8),
                Color(0x0638BDF8),
                Color.Transparent,
            ),
        )
    }

    Box(modifier.background(RayColors.Background)) {
        // Subtle ambient optical glow at the top edge
        Box(Modifier.fillMaxWidth().height(260.dp).background(stageGlow))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Top telemetry bar: active external display + 2D/3D hardware mode badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(RayColors.SurfaceElevated)
                            .border(1.dp, RayColors.SuccessBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StatusDot(color = RayColors.Success, size = 7.dp)
                        Text(
                            text = "画面输出至眼镜",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = RayColors.TextPrimary,
                            maxLines = 1,
                        )
                        Text(
                            text = c.externalDisplay,
                            style = MaterialTheme.typography.bodySmall.merge(TabularNumStyle),
                            color = RayColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                val modeBg = if (c.glasses3d) RayColors.AccentTint else RayColors.SurfaceElevated
                val modeBorder = if (c.glasses3d) RayColors.AccentBorder else RayColors.BorderDefault
                val modeFg = if (c.glasses3d) RayColors.AccentBright else RayColors.TextSecondary
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(modeBg)
                        .border(1.dp, modeBorder, RoundedCornerShape(10.dp))
                        .padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = if (c.glasses3d) RayIcons.ProjectionCube else RayIcons.Monitor,
                        contentDescription = null,
                        tint = modeFg,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = if (c.glasses3d) "3D 硬件立体" else "2D 模式",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = modeFg,
                    )
                }
            }

            // Now Playing Hero Card
            val heroShape = RoundedCornerShape(18.dp)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(heroShape)
                    .background(RayColors.Surface)
                    .border(1.dp, RayColors.BorderSubtle, heroShape)
                    .padding(18.dp),
            ) {
                val wideHero = maxWidth >= 500.dp
                if (wideHero) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        if (item != null) {
                            NowPlayingThumbnail(
                                uri = item.uri,
                                isSpatial = isSpatial,
                                format = c.format,
                                modifier = Modifier.width(210.dp).aspectRatio(16f / 9f),
                            )
                        }
                        NowPlayingDetails(c, Modifier.weight(1f))
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (item != null) {
                            NowPlayingThumbnail(
                                uri = item.uri,
                                isSpatial = isSpatial,
                                format = c.format,
                                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                            )
                        }
                        NowPlayingDetails(c, Modifier.fillMaxWidth())
                    }
                }
            }

            // Live Subtitle Monitor (visible only when subtitle text is active)
            if (c.subtitleText.isNotEmpty()) {
                val subShape = RoundedCornerShape(12.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(subShape)
                        .background(RayColors.SurfaceElevated)
                        .border(1.dp, RayColors.BorderDefault, subShape)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = RayIcons.Subtitles,
                        contentDescription = null,
                        tint = RayColors.Accent,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = c.subtitleText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = RayColors.TextPrimary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Hardware Telemetry Tiles
            val audioTitle = when {
                !c.glassesAudioOnly -> "跟随系统"
                c.glassesAudioPresent -> "眼镜扬声器"
                else -> "已静音"
            }
            val audioSub = when {
                !c.glassesAudioOnly -> "允许平板与外设输出"
                c.glassesAudioPresent -> "已锁定眼镜音频通道"
                else -> "未检测到眼镜声音输出"
            }
            val audioDot = when {
                !c.glassesAudioOnly -> RayColors.Accent
                c.glassesAudioPresent -> RayColors.Success
                else -> RayColors.Warning
            }
            val info = c.glassesInfo
            val panelTitle = if (info != null) {
                "音量 ${info.volume}/${info.maxVolume} · 亮度 ${info.luminance}/${info.maxLuminance}"
            } else {
                "等待硬件状态"
            }
            val panelSub = buildString {
                if (info != null && info.fps > 0) append("${info.fps} Hz 刷新率") else append("可在右侧面板微调")
                if (c.lastKey.isNotEmpty()) append(" · 按键：${c.lastKey}")
            }

            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val threeCols = maxWidth >= 540.dp
                if (threeCols) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TelemetryTile(
                            icon = RayIcons.Glasses,
                            label = "眼镜连接",
                            value = c.glassesStatus,
                            detail = if (c.lastKey.isNotEmpty()) "最近按键：${c.lastKey}" else "USB HID 姿态追踪",
                            dotColor = if (c.glassesConnected) RayColors.Success else RayColors.Warning,
                            modifier = Modifier.weight(1f),
                        )
                        TelemetryTile(
                            icon = if (c.glassesAudioOnly && !c.glassesAudioPresent) RayIcons.VolumeOff else RayIcons.VolumeUp,
                            label = "声音输出",
                            value = audioTitle,
                            detail = audioSub,
                            dotColor = audioDot,
                            modifier = Modifier.weight(1f),
                        )
                        TelemetryTile(
                            icon = RayIcons.Sun,
                            label = "眼镜参数",
                            value = panelTitle,
                            detail = panelSub,
                            dotColor = if (info != null) RayColors.Accent else RayColors.TextTertiary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        TelemetryTile(
                            icon = RayIcons.Glasses,
                            label = "眼镜连接",
                            value = c.glassesStatus,
                            detail = if (c.lastKey.isNotEmpty()) "最近按键：${c.lastKey}" else "USB HID 姿态追踪",
                            dotColor = if (c.glassesConnected) RayColors.Success else RayColors.Warning,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TelemetryTile(
                            icon = if (c.glassesAudioOnly && !c.glassesAudioPresent) RayIcons.VolumeOff else RayIcons.VolumeUp,
                            label = "声音输出",
                            value = audioTitle,
                            detail = audioSub,
                            dotColor = audioDot,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TelemetryTile(
                            icon = RayIcons.Sun,
                            label = "眼镜参数",
                            value = panelTitle,
                            detail = panelSub,
                            dotColor = if (info != null) RayColors.Accent else RayColors.TextTertiary,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // Interactive Gaze Micro-Adjustment Trackpad
            GazeAdjustPad(
                onLook = c::look,
                onRecenter = c::recenter,
            )

            // Desktop / scrcpy Keyboard Shortcut Strip
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(RayColors.Surface.copy(alpha = 0.72f))
                    .border(1.dp, RayColors.BorderSubtle, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = RayIcons.Keyboard,
                        contentDescription = null,
                        tint = RayColors.TextTertiary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "键盘快捷键",
                        style = MaterialTheme.typography.labelSmall,
                        color = RayColors.TextTertiary,
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    KeycapHint("Space / K", "播放暂停")
                    KeycapHint("← →", "±10 秒")
                    KeycapHint("Shift ← →", "±60 秒")
                    KeycapHint("↑ ↓", "音量")
                    KeycapHint("R", "视角回中")
                    KeycapHint("[ ]", "倍速")
                    KeycapHint("− =", "缩放")
                    KeycapHint("Esc", "返回片库")
                }
            }
        }
    }
}

@Composable
private fun NowPlayingThumbnail(
    uri: android.net.Uri,
    isSpatial: Boolean,
    format: com.lkh.rayplayer.render.VideoFormat,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .border(1.dp, RayColors.BorderDefault, shape),
    ) {
        VideoThumbnail(
            uri = uri,
            isSpatial = isSpatial,
            modifier = Modifier.fillMaxSize(),
        )
        FormatBadge(
            format = format,
            overMedia = true,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NowPlayingDetails(c: PlayerController, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val stateColor = when {
                c.error.isNotEmpty() -> RayColors.Error
                c.buffering -> RayColors.Accent
                c.playRequested -> RayColors.Success
                else -> RayColors.TextTertiary
            }
            val stateText = when {
                c.error.isNotEmpty() -> "播放异常"
                c.buffering -> "正在缓冲…"
                c.playRequested -> "正在播放"
                else -> "已暂停"
            }
            StatusDot(color = stateColor, size = 6.dp)
            Text(
                text = stateText,
                style = MaterialTheme.typography.labelMedium,
                color = stateColor,
            )
            if (c.buffering) {
                CircularProgressIndicator(
                    modifier = Modifier.size(12.dp),
                    strokeWidth = 1.8.dp,
                    color = RayColors.Accent,
                )
            }
        }

        Text(
            text = c.current?.name.orEmpty(),
            style = MaterialTheme.typography.headlineSmall,
            color = RayColors.TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FormatBadge(format = c.format)
            if (c.videoSize.isNotEmpty()) {
                MetaTag(c.videoSize)
            }
            MetaTag("${formatSpeed(c.speed)}× 倍速")
            MetaTag(if (c.formatIsManual) "手动格式" else "自动识别")
        }

        if (c.error.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(RayColors.ErrorTint)
                    .border(1.dp, RayColors.ErrorBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = RayIcons.AlertCircle,
                    contentDescription = null,
                    tint = RayColors.Error,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = c.error,
                    style = MaterialTheme.typography.bodySmall,
                    color = RayColors.Error,
                )
            }
        }
    }
}

@Composable
private fun MetaTag(text: String) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(RayColors.SurfaceHigher)
            .border(1.dp, RayColors.BorderSubtle, shape)
            .padding(horizontal = 7.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.merge(TabularNumStyle),
            color = RayColors.TextSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun TelemetryTile(
    icon: ImageVector,
    label: String,
    value: String,
    detail: String,
    dotColor: Color,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(RayColors.Surface)
            .border(1.dp, RayColors.BorderSubtle, shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = RayColors.TextTertiary,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = RayColors.TextTertiary,
                modifier = Modifier.weight(1f),
            )
            StatusDot(color = dotColor, size = 6.dp)
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.merge(TabularNumStyle),
            color = RayColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = detail,
            style = MaterialTheme.typography.bodySmall.merge(TabularNumStyle),
            color = RayColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun GazeAdjustPad(
    onLook: (Float, Float) -> Unit,
    onRecenter: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    var dragging by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)

    val borderColor by animateColorAsState(
        targetValue = when {
            dragging -> RayColors.AccentBorder
            hovered -> RayColors.BorderStrong
            else -> RayColors.BorderSubtle
        },
        animationSpec = tween(140),
        label = "gazeBorder",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (dragging) RayColors.SurfaceHigher else RayColors.Surface)
            .border(1.dp, borderColor, shape)
            .hoverable(interactionSource)
            .pointerHoverIcon(PointerIcon.Hand)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { dragging = true },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false },
                    onDrag = { change, drag ->
                        change.consume()
                        onLook(-drag.x * 0.1f, drag.y * 0.1f)
                    },
                )
            }
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(if (dragging) RayColors.AccentTint else RayColors.SurfaceElevated)
                .border(
                    1.dp,
                    if (dragging) RayColors.AccentBorder else RayColors.BorderSubtle,
                    RoundedCornerShape(9.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = RayIcons.Eye,
                contentDescription = null,
                tint = if (dragging) RayColors.AccentBright else RayColors.TextSecondary,
                modifier = Modifier.size(17.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "视角微调区",
                style = MaterialTheme.typography.titleSmall,
                color = RayColors.TextPrimary,
            )
            Text(
                text = if (dragging) "拖动中 — 正在微调眼镜内视角" else "在此区域按住并拖动可微调画面朝向",
                style = MaterialTheme.typography.bodySmall,
                color = if (dragging) RayColors.AccentBright else RayColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        RayActionButton(
            onClick = onRecenter,
            label = "回中",
            icon = RayIcons.Recenter,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
        )
    }
}

/**
 * Interactive local OpenGL preview stage when no external glasses display is present.
 * Keeps the video unobstructed with minimal dark frosted corner HUD pills.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LocalPreviewStage(c: PlayerController, modifier: Modifier = Modifier) {
    var showShortcuts by remember { mutableStateOf(false) }

    Box(modifier.background(Color.Black)) {
        // No glasses picture: show the video here; drag with the mouse to look around.
        AndroidView(
            factory = { c.createPreview(it) },
            onRelease = { it.shutdown() },
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectDragGestures { _, drag -> c.look(-drag.x * 0.1f, drag.y * 0.1f) }
                },
        )

        // Top-left minimal frosted status badge
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(14.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(RayColors.HudGlass)
                .border(1.dp, RayColors.BorderSubtle, RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FormatBadge(format = c.format, overMedia = true)
            if (c.videoSize.isNotEmpty()) {
                Text(
                    text = c.videoSize,
                    style = MaterialTheme.typography.labelSmall.merge(TabularNumStyle),
                    color = RayColors.TextSecondary,
                )
            }
            Text(
                text = "本机预览 · 拖动环顾",
                style = MaterialTheme.typography.labelSmall,
                color = RayColors.TextSecondary,
            )
        }

        // Top-right quick tools (Recenter + Shortcuts legend popover toggle)
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(14.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HudPillButton(
                    icon = RayIcons.Recenter,
                    label = "回中",
                    active = false,
                    onClick = { c.recenter() },
                )
                HudPillButton(
                    icon = RayIcons.Keyboard,
                    label = "快捷键",
                    active = showShortcuts,
                    onClick = { showShortcuts = !showShortcuts },
                )
            }
            AnimatedVisibility(
                visible = showShortcuts,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(120)),
            ) {
                FlowRow(
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(RayColors.HudGlass)
                        .border(1.dp, RayColors.BorderDefault, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    KeycapHint("Space / K", "播放暂停")
                    KeycapHint("← →", "±10s")
                    KeycapHint("Shift ← →", "±60s")
                    KeycapHint("↑ ↓", "音量")
                    KeycapHint("R", "回中")
                    KeycapHint("[ ]", "倍速")
                    KeycapHint("− =", "缩放")
                    KeycapHint("Esc", "返回")
                }
            }
        }

        // Center buffering indicator
        if (c.buffering) {
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(12.dp))
                    .background(RayColors.HudGlass)
                    .border(1.dp, RayColors.BorderDefault, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = RayColors.Accent,
                )
                Text(
                    text = "正在缓冲…",
                    style = MaterialTheme.typography.labelMedium,
                    color = RayColors.TextPrimary,
                )
            }
        }

        // Bottom error toast overlay
        if (c.error.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xE6260E10))
                    .border(1.dp, RayColors.ErrorBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = RayIcons.AlertCircle,
                    contentDescription = null,
                    tint = RayColors.Error,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = c.error,
                    style = MaterialTheme.typography.bodySmall,
                    color = RayColors.Error,
                )
            }
        }
    }
}

@Composable
private fun HudPillButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val shape = RoundedCornerShape(10.dp)
    val bg by animateColorAsState(
        targetValue = when {
            active -> RayColors.AccentTint
            hovered -> Color(0xE01B2230)
            else -> RayColors.HudGlass
        },
        animationSpec = tween(120),
        label = "hudBg",
    )
    val border = if (active) RayColors.AccentBorder else if (hovered) RayColors.BorderStrong else RayColors.BorderSubtle
    val fg = if (active) RayColors.AccentBright else RayColors.TextPrimary

    Row(
        modifier = Modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .hoverable(interactionSource)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(14.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = fg)
    }
}

/**
 * Grouped studio-style right Inspector Rail.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InspectorRail(c: PlayerController, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(RayColors.Surface)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Video Format & Stereo Card
        InspectorCard(
            title = "视频格式",
            icon = RayIcons.ProjectionCube,
            trailing = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val manualBg = if (c.formatIsManual) RayColors.AccentTint else RayColors.SurfaceHigher
                    val manualFg = if (c.formatIsManual) RayColors.AccentBright else RayColors.TextSecondary
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(manualBg)
                            .border(
                                1.dp,
                                if (c.formatIsManual) RayColors.AccentBorder else RayColors.BorderSubtle,
                                RoundedCornerShape(6.dp),
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = if (c.formatIsManual) "手动" else "自动",
                            style = MaterialTheme.typography.labelSmall,
                            color = manualFg,
                        )
                    }
                    if (c.videoSize.isNotEmpty()) {
                        Text(
                            text = c.videoSize,
                            style = MaterialTheme.typography.labelSmall.merge(TabularNumStyle),
                            color = RayColors.TextTertiary,
                        )
                    }
                }
            },
        ) {
            InspectorSubLabel("投影模式")
            RaySegmentedControl(
                options = Projection.entries,
                selected = c.format.projection,
                labelOf = { it.label },
                onSelect = { c.changeFormat(c.format.copy(projection = it)) },
            )
            InspectorSubLabel("立体排布")
            RaySegmentedControl(
                options = Layout.entries,
                selected = c.format.layout,
                labelOf = { it.label },
                onSelect = { c.changeFormat(c.format.copy(layout = it)) },
            )
            InspectorSwitchRow(
                label = "交换左右眼",
                checked = c.format.swapEyes,
                onCheckedChange = { c.changeFormat(c.format.copy(swapEyes = it)) },
            )
            if (c.format.stereo) {
                InspectorSwitchRow(
                    label = "播放时自动切到 3D",
                    checked = c.allow3d,
                    onCheckedChange = c::changeAllow3d,
                )
            }
            if (c.formatIsManual) {
                RayActionButton(
                    onClick = { c.autoFormat() },
                    label = "恢复自动识别",
                    icon = RayIcons.AutoSparkle,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 7.dp, horizontal = 10.dp),
                )
            }
        }

        // 2. Picture & Optics Card
        InspectorCard(
            title = "画面调节",
            icon = RayIcons.Eye,
            trailing = {
                RayActionButton(
                    onClick = { c.recenter() },
                    label = "回中",
                    icon = RayIcons.Recenter,
                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                )
            },
        ) {
            InspectorSliderRow(
                label = "画面缩放",
                valueText = "%.1f×".format(c.zoom),
                value = c.zoom,
                range = PlayerController.ZOOM_MIN..PlayerController.ZOOM_MAX,
                onValueChange = c::changeZoom,
                onReset = if (abs(c.zoom - 1f) > 0.04f) {
                    { c.changeZoom(1f) }
                } else {
                    null
                },
            )
            if (c.format.projection == Projection.FLAT) {
                InspectorSliderRow(
                    label = "屏幕大小",
                    valueText = "%.0f°".format(c.screenDegrees),
                    value = c.screenDegrees,
                    range = 15f..120f,
                    onValueChange = c::changeScreenDegrees,
                    onReset = if (abs(c.screenDegrees - 40f) > 1f) {
                        { c.changeScreenDegrees(40f) }
                    } else {
                        null
                    },
                )
                InspectorSwitchRow(
                    label = "屏幕跟随头部",
                    checked = c.headLocked,
                    onCheckedChange = c::changeHeadLocked,
                )
            }
            if (c.format.stereo) {
                InspectorSliderRow(
                    label = "立体深度",
                    valueText = "%+.1f°".format(c.convergence),
                    value = c.convergence,
                    range = -3f..3f,
                    centerZero = true,
                    helperText = aimDistance(c.convergence),
                    onValueChange = c::changeConvergence,
                    onReset = if (abs(c.convergence - PlayerController.DEFAULT_CONVERGENCE) > 0.04f) {
                        { c.changeConvergence(PlayerController.DEFAULT_CONVERGENCE) }
                    } else {
                        null
                    },
                )
            }
        }

        // 3. Playback Speed & Tracks Card
        InspectorCard(
            title = "倍速与轨道",
            icon = RayIcons.Speed,
            trailing = {
                Text(
                    text = "${formatSpeed(c.speed)}×",
                    style = MaterialTheme.typography.labelMedium.merge(TabularNumStyle),
                    color = RayColors.AccentBright,
                )
            },
        ) {
            RaySegmentedControl(
                options = PlayerController.SPEEDS,
                selected = c.speed,
                labelOf = { "${formatSpeed(it)}×" },
                onSelect = c::changeSpeed,
                compact = true,
            )

            if (c.audioTracks.size > 1) {
                HairlineDivider()
                InspectorSubLabel("音轨")
                TrackChipGroup(c.audioTracks, allowOff = false) { c.selectTrack(C.TRACK_TYPE_AUDIO, it) }
            }
            if (c.textTracks.isNotEmpty()) {
                HairlineDivider()
                InspectorSubLabel("字幕")
                TrackChipGroup(c.textTracks, allowOff = true) { c.selectTrack(C.TRACK_TYPE_TEXT, it) }
            }
        }

        // 4. Audio & Glasses Hardware Card
        InspectorCard(
            title = "声音与设备",
            icon = if (c.glassesAudioOnly && !c.glassesAudioPresent) RayIcons.VolumeOff else RayIcons.VolumeUp,
        ) {
            val audioSubtitle = when {
                !c.glassesAudioOnly -> "当前跟随系统声音输出"
                c.glassesAudioPresent -> "声音已定向至眼镜扬声器"
                else -> "未检测到眼镜音频，当前已静音"
            }
            InspectorSwitchRow(
                label = "只从眼镜出声",
                subtitle = audioSubtitle,
                subtitleColor = if (c.glassesAudioOnly && !c.glassesAudioPresent) RayColors.Warning else RayColors.TextTertiary,
                checked = c.glassesAudioOnly,
                onCheckedChange = c::changeGlassesAudioOnly,
            )

            InspectorSliderRow(
                label = "平板媒体音量",
                valueText = "${c.volume}/${c.volumeMax}",
                value = c.volume.toFloat(),
                range = 0f..c.volumeMax.coerceAtLeast(1).toFloat(),
                onValueChange = { c.changeVolume(it.roundToInt()) },
            )

            if (c.glassesConnected) {
                HairlineDivider()
                val info = c.glassesInfo
                HardwareStepperRow(
                    icon = RayIcons.VolumeUp,
                    label = "眼镜音量",
                    current = info?.volume,
                    max = info?.maxVolume,
                    onDecrease = { c.stepGlassesVolume(false) },
                    onIncrease = { c.stepGlassesVolume(true) },
                )
                HardwareStepperRow(
                    icon = RayIcons.Sun,
                    label = "眼镜亮度",
                    current = info?.luminance,
                    max = info?.maxLuminance,
                    onDecrease = { c.stepGlassesBrightness(false) },
                    onIncrease = { c.stepGlassesBrightness(true) },
                )
            }

            if (!c.hasExternalDisplay) {
                HairlineDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(RayColors.Background.copy(alpha = 0.65f))
                        .border(1.dp, RayColors.BorderSubtle, RoundedCornerShape(9.dp))
                        .then(
                            if (!c.glassesConnected) {
                                Modifier
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .clickable { c.connectGlasses() }
                            } else {
                                Modifier
                            },
                        )
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatusDot(
                        color = if (c.glassesConnected) RayColors.Success else RayColors.Warning,
                        size = 6.dp,
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = c.glassesStatus,
                            style = MaterialTheme.typography.labelMedium,
                            color = RayColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val detail = buildString {
                            append(if (c.glassesConnected) "模式：${if (c.glasses3d) "3D" else "2D"}" else "点击重新检测眼镜连接")
                            if (c.lastKey.isNotEmpty()) append(" · 按键：${c.lastKey}")
                        }
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = RayColors.TextTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrackChipGroup(
    tracks: List<TrackOption>,
    allowOff: Boolean,
    onSelect: (TrackOption?) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (allowOff) {
            RayPillChip(
                label = "关闭",
                selected = tracks.none { it.selected },
                onClick = { onSelect(null) },
            )
        }
        tracks.forEach { t ->
            RayPillChip(
                label = t.label,
                selected = t.selected,
                onClick = { onSelect(t) },
            )
        }
    }
}

@Composable
private fun HardwareStepperRow(
    icon: ImageVector,
    label: String,
    current: Int?,
    max: Int?,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) {
    val progress = if (current != null && max != null && max > 0) {
        (current.toFloat() / max.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = RayColors.TextSecondary,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = RayColors.TextPrimary,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (current != null && max != null) "$current/$max" else "—",
                style = MaterialTheme.typography.labelMedium.merge(TabularNumStyle),
                color = RayColors.TextSecondary,
            )
            RayActionButton(
                onClick = onDecrease,
                icon = RayIcons.Minus,
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(6.dp),
            )
            RayActionButton(
                onClick = onIncrease,
                icon = RayIcons.Plus,
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(6.dp),
            )
        }
        if (current != null && max != null && max > 0) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(RayColors.SurfaceHover),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(RayColors.Accent),
                )
            }
        }
    }
}

/**
 * Bottom cinema transport dock: precision timeline scrubber + balanced 3-zone transport bar.
 */
@Composable
private fun TransportDock(
    c: PlayerController,
    showInspector: Boolean,
    onToggleInspector: () -> Unit,
) {
    var dragging by remember { mutableStateOf<Float?>(null) }
    var showRemaining by remember { mutableStateOf(false) }

    val duration = c.durationMs.coerceAtLeast(1L).toFloat()
    val shownPos = (dragging?.toLong() ?: c.positionMs).coerceIn(0L, c.durationMs.coerceAtLeast(0L))
    val remainingMs = (c.durationMs - shownPos).coerceAtLeast(0L)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(RayColors.Surface),
    ) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(RayColors.BorderSubtle))

        // Timeline Scrubber Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = formatTime(shownPos),
                style = MaterialTheme.typography.labelMedium.merge(TabularNumStyle),
                color = if (dragging != null) RayColors.AccentBright else RayColors.TextPrimary,
                modifier = Modifier.widthIn(min = 48.dp),
            )
            RaySlider(
                value = (dragging ?: c.positionMs.toFloat()).coerceIn(0f, duration),
                onValueChange = { dragging = it },
                onValueChangeFinished = {
                    dragging?.let { c.seekTo(it.toLong()) }
                    dragging = null
                },
                valueRange = 0f..duration,
                trackHeight = 5.dp,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (showRemaining && c.durationMs > 0L) "−${formatTime(remainingMs)}" else formatTime(c.durationMs),
                style = MaterialTheme.typography.labelMedium.merge(TabularNumStyle),
                color = RayColors.TextSecondary,
                textAlign = TextAlign.End,
                modifier = Modifier
                    .widthIn(min = 52.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .pointerHoverIcon(PointerIcon.Hand)
                    .clickable { showRemaining = !showRemaining }
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }

        // Main 3-zone Control Bar
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, bottom = 12.dp, top = 2.dp),
        ) {
            val compact = maxWidth < 760.dp

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Left zone: Back + Now Playing title / buffering / error
                Row(
                    modifier = if (compact) Modifier else Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    RayActionButton(
                        onClick = { c.close() },
                        label = if (compact) null else "返回",
                        icon = RayIcons.ArrowBack,
                    )
                    if (!compact) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = when {
                                    c.error.isNotEmpty() -> c.error
                                    else -> c.current?.name.orEmpty()
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = if (c.error.isNotEmpty()) RayColors.Error else RayColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val sub = buildList {
                                if (c.buffering) add("缓冲中…")
                                add(c.format.label)
                                if (c.videoSize.isNotEmpty()) add(c.videoSize)
                            }.joinToString(" · ")
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.bodySmall.merge(TabularNumStyle),
                                color = if (c.buffering) RayColors.AccentBright else RayColors.TextTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Center zone: Primary Transport Cluster
                Row(
                    modifier = if (compact) Modifier.weight(1f) else Modifier,
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                ) {
                    if (!compact) {
                        SeekStepButton(label = "−60s", onClick = { c.seekBy(-60_000) })
                    }
                    RayActionButton(
                        onClick = { c.seekBy(-10_000) },
                        label = "10",
                        icon = RayIcons.SeekBack,
                        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 8.dp),
                    )
                    PlayPauseHeroButton(
                        playing = c.playRequested,
                        onClick = { c.togglePlay() },
                    )
                    RayActionButton(
                        onClick = { c.seekBy(10_000) },
                        label = "10",
                        icon = RayIcons.SeekForward,
                        iconTrailing = true,
                        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 8.dp),
                    )
                    if (!compact) {
                        SeekStepButton(label = "+60s", onClick = { c.seekBy(60_000) })
                    }
                }

                // Right zone: Quick Speed cycle + Recenter + Inspector Toggle
                Row(
                    modifier = if (compact) Modifier else Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                ) {
                    if (!compact) {
                        RayActionButton(
                            onClick = {
                                val nextIdx = (PlayerController.SPEEDS.indexOfFirst { abs(it - c.speed) < 0.01f } + 1) %
                                    PlayerController.SPEEDS.size
                                c.changeSpeed(PlayerController.SPEEDS[nextIdx])
                            },
                            label = "${formatSpeed(c.speed)}×",
                            subtle = true,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        )
                        RayActionButton(
                            onClick = { c.recenter() },
                            icon = RayIcons.Recenter,
                            subtle = true,
                        )
                    }
                    InspectorToggleButton(
                        active = showInspector,
                        onClick = onToggleInspector,
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayPauseHeroButton(
    playing: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, tween(100), label = "playScale")
    val bg by animateColorAsState(
        targetValue = when {
            pressed -> RayColors.Accent.copy(alpha = 0.84f)
            hovered -> RayColors.AccentBright
            else -> RayColors.Accent
        },
        animationSpec = tween(120),
        label = "playBg",
    )

    Box(
        modifier = Modifier
            .size(44.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(bg)
            .hoverable(interactionSource)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (playing) RayIcons.Pause else RayIcons.Play,
            contentDescription = if (playing) "暂停" else "播放",
            tint = RayColors.AccentOnFill,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun SeekStepButton(label: String, onClick: () -> Unit) {
    RayActionButton(
        onClick = onClick,
        label = label,
        subtle = true,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
    )
}

@Composable
private fun InspectorToggleButton(
    active: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val shape = RoundedCornerShape(10.dp)
    val bg by animateColorAsState(
        targetValue = when {
            active -> RayColors.AccentTint
            hovered -> RayColors.SurfaceHigher
            else -> RayColors.SurfaceElevated
        },
        animationSpec = tween(130),
        label = "panelToggleBg",
    )
    val border = if (active) RayColors.AccentBorder else if (hovered) RayColors.BorderStrong else RayColors.BorderDefault
    val fg = if (active) RayColors.AccentBright else RayColors.TextSecondary

    Row(
        modifier = Modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .hoverable(interactionSource)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = RayIcons.PanelRight,
            contentDescription = if (active) "隐藏控制面板" else "展开控制面板",
            tint = fg,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = "控制",
            style = MaterialTheme.typography.labelMedium,
            color = fg,
        )
    }
}

@Composable
private fun InspectorSubLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = RayColors.TextTertiary,
    )
}

@Composable
private fun HairlineDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .height(1.dp)
            .background(RayColors.BorderSubtle),
    )
}

@Composable
private fun InspectorSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
    subtitleColor: Color = RayColors.TextTertiary,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = RayColors.TextPrimary,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = subtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        RaySwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun InspectorSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    centerZero: Boolean = false,
    helperText: String = "",
    onReset: (() -> Unit)? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = RayColors.TextPrimary,
                modifier = Modifier.weight(1f),
            )
            if (onReset != null) {
                Text(
                    text = "重置",
                    style = MaterialTheme.typography.labelSmall,
                    color = RayColors.Accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .pointerHoverIcon(PointerIcon.Hand)
                        .clickable(onClick = onReset)
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium.merge(TabularNumStyle),
                color = RayColors.TextSecondary,
            )
        }
        RaySlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            centerZero = centerZero,
            modifier = Modifier.fillMaxWidth(),
        )
        if (helperText.isNotEmpty()) {
            Text(
                text = helperText,
                style = MaterialTheme.typography.bodySmall.merge(TabularNumStyle).copy(fontSize = 11.sp),
                color = RayColors.TextTertiary,
            )
        }
    }
}

/** The eye-aiming distance a negative depth value cancels, for a 63 mm eye spacing. */
private fun aimDistance(degrees: Float): String {
    if (degrees > -0.05f) return ""
    val metres = 0.063 / (2 * kotlin.math.tan(Math.toRadians(-degrees.toDouble())))
    return "抵消眼镜约 %.1f 米的对准".format(metres)
}

private fun formatSpeed(s: Float): String =
    if (abs(s - s.toInt()) < 0.01f) s.toInt().toString() else s.toString()
