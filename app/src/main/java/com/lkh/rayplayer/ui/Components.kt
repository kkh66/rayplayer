package com.lkh.rayplayer.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lkh.rayplayer.render.Projection
import com.lkh.rayplayer.render.VideoFormat

/**
 * Refined modern button with crisp hairline border, hover tint, and subtle press scale (0.97f).
 * Works harmoniously under both mouse (scrcpy) and touch input.
 */
@Composable
fun RayActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    icon: ImageVector? = null,
    iconTrailing: Boolean = false,
    primary: Boolean = false,
    subtle: Boolean = false,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(10.dp),
    contentPadding: PaddingValues = if (label != null) {
        PaddingValues(horizontal = 13.dp, vertical = 8.dp)
    } else {
        PaddingValues(9.dp)
    },
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.97f else 1f,
        animationSpec = tween(durationMillis = 110),
        label = "btnScale",
    )

    val bgTarget = when {
        !enabled -> RayColors.SurfaceHigher.copy(alpha = 0.45f)
        primary && pressed -> RayColors.Accent.copy(alpha = 0.85f)
        primary && hovered -> RayColors.AccentBright
        primary -> RayColors.Accent
        subtle && pressed -> RayColors.SurfaceHover
        subtle && hovered -> RayColors.SurfaceHigher
        subtle -> Color.Transparent
        pressed -> RayColors.SurfaceHover
        hovered -> RayColors.SurfaceHigher
        else -> RayColors.SurfaceElevated
    }
    val borderTarget = when {
        !enabled -> RayColors.BorderSubtle
        primary -> Color.Transparent
        subtle && !hovered -> Color.Transparent
        hovered -> RayColors.BorderStrong
        else -> RayColors.BorderDefault
    }
    val contentTarget = when {
        !enabled -> RayColors.TextTertiary
        primary -> RayColors.AccentOnFill
        hovered -> RayColors.TextPrimary
        else -> RayColors.TextPrimary.copy(alpha = 0.92f)
    }

    val bgColor by animateColorAsState(bgTarget, tween(130), label = "btnBg")
    val borderColor by animateColorAsState(borderTarget, tween(130), label = "btnBorder")

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(bgColor)
            .then(
                if (borderColor != Color.Transparent) {
                    Modifier.border(1.dp, borderColor, shape)
                } else {
                    Modifier
                },
            )
            .hoverable(interactionSource, enabled = enabled)
            .then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null && !iconTrailing) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentTarget,
                modifier = Modifier.size(16.dp),
            )
            if (label != null) Spacer(Modifier.width(6.dp))
        }
        if (label != null) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = contentTarget,
                maxLines = 1,
                softWrap = false,
            )
        }
        if (icon != null && iconTrailing) {
            if (label != null) Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentTarget,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/**
 * Compact, tactile spring-animated switch tailored for dense dark inspector panels.
 */
@Composable
fun RaySwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()

    val trackColor by animateColorAsState(
        targetValue = when {
            !enabled -> RayColors.SurfaceHigher.copy(alpha = 0.5f)
            checked -> RayColors.Accent
            hovered -> RayColors.SurfaceHover
            else -> RayColors.SurfaceHigher
        },
        animationSpec = tween(150),
        label = "switchTrack",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 21.dp else 3.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "switchThumb",
    )
    val thumbColor = if (checked) RayColors.AccentOnFill else RayColors.TextPrimary

    Box(
        modifier = modifier
            .size(width = 40.dp, height = 22.dp)
            .clip(CircleShape)
            .background(trackColor)
            .border(
                width = 1.dp,
                color = if (checked) Color.Transparent else RayColors.BorderDefault,
                shape = CircleShape,
            )
            .hoverable(interactionSource, enabled = enabled)
            .then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Switch,
                onClick = { onCheckedChange(!checked) },
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(16.dp)
                .clip(CircleShape)
                .background(thumbColor),
        )
    }
}

/**
 * Sleek studio-grade slider: crisp rounded track, hover/drag-enlarged circular thumb,
 * optional centered zero tick (ideal for stereo convergence -3°..+3°), and full mouse/touch
 * drag + click-to-jump support without blocking vertical scroll.
 */
@Composable
fun RaySlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    onValueChangeFinished: (() -> Unit)? = null,
    enabled: Boolean = true,
    centerZero: Boolean = false,
    trackHeight: Dp = 4.dp,
    activeColor: Color = RayColors.Accent,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    var dragging by remember { mutableStateOf(false) }

    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)
    val currentRange by rememberUpdatedState(valueRange)

    val thumbRadius by animateDpAsState(
        targetValue = when {
            dragging -> 7.5.dp
            hovered -> 6.5.dp
            else -> 5.5.dp
        },
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "sliderThumb",
    )

    val span = (valueRange.endInclusive - valueRange.start).takeIf { it > 0f } ?: 1f
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val zeroFraction = ((0f - valueRange.start) / span).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .height(26.dp)
            .hoverable(interactionSource, enabled = enabled)
            .then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    val pad = 7.dp.toPx()
                    val usable = (size.width - pad * 2f).coerceAtLeast(1f)
                    val f = ((offset.x - pad) / usable).coerceIn(0f, 1f)
                    val r = currentRange
                    currentOnChange(r.start + f * (r.endInclusive - r.start))
                    currentOnFinished?.invoke()
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragging = true
                        val pad = 7.dp.toPx()
                        val usable = (size.width - pad * 2f).coerceAtLeast(1f)
                        val f = ((offset.x - pad) / usable).coerceIn(0f, 1f)
                        val r = currentRange
                        currentOnChange(r.start + f * (r.endInclusive - r.start))
                    },
                    onDragEnd = {
                        dragging = false
                        currentOnFinished?.invoke()
                    },
                    onDragCancel = {
                        dragging = false
                        currentOnFinished?.invoke()
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val pad = 7.dp.toPx()
                        val usable = (size.width - pad * 2f).coerceAtLeast(1f)
                        val f = ((change.position.x - pad) / usable).coerceIn(0f, 1f)
                        val r = currentRange
                        currentOnChange(r.start + f * (r.endInclusive - r.start))
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxWidth().height(26.dp)) {
            val pad = 7.dp.toPx()
            val trackW = (size.width - pad * 2f).coerceAtLeast(1f)
            val trackH = trackHeight.toPx()
            val cy = size.height / 2f
            val corner = CornerRadius(trackH / 2f, trackH / 2f)

            // Inactive recessed track
            drawRoundRect(
                color = RayColors.SurfaceHover,
                topLeft = Offset(pad, cy - trackH / 2f),
                size = Size(trackW, trackH),
                cornerRadius = corner,
            )

            // Optional center zero mark for bipolar parameters (e.g. stereo convergence)
            if (centerZero) {
                val zx = pad + trackW * zeroFraction
                drawLine(
                    color = RayColors.TextTertiary,
                    start = Offset(zx, cy - trackH * 1.4f),
                    end = Offset(zx, cy + trackH * 1.4f),
                    strokeWidth = 1.5.dp.toPx(),
                )
            }

            // Active fill bar
            val thumbX = pad + trackW * fraction
            val fillLeft = if (centerZero) minOf(pad + trackW * zeroFraction, thumbX) else pad
            val fillRight = if (centerZero) maxOf(pad + trackW * zeroFraction, thumbX) else thumbX
            val fillW = (fillRight - fillLeft).coerceAtLeast(0f)
            if (fillW > 0.5f) {
                drawRoundRect(
                    color = if (enabled) activeColor else RayColors.TextTertiary,
                    topLeft = Offset(fillLeft, cy - trackH / 2f),
                    size = Size(fillW, trackH),
                    cornerRadius = corner,
                )
            }

            // Subtle halo on hover / active drag
            val rPx = thumbRadius.toPx()
            if (hovered || dragging) {
                drawCircle(
                    color = activeColor.copy(alpha = if (dragging) 0.28f else 0.16f),
                    radius = rPx + 4.dp.toPx(),
                    center = Offset(thumbX, cy),
                )
            }

            // Crisp thumb with subtle dark rim
            drawCircle(
                color = RayColors.Background,
                radius = rPx + 1.dp.toPx(),
                center = Offset(thumbX, cy),
            )
            drawCircle(
                color = if (enabled) Color.White else RayColors.TextTertiary,
                radius = rPx,
                center = Offset(thumbX, cy),
            )
        }
    }
}

/**
 * Recessed multi-option segmented control (macOS / Linear / VisionOS style).
 */
@Composable
fun <T> RaySegmentedControl(
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val containerShape = RoundedCornerShape(10.dp)
    val itemShape = RoundedCornerShape(7.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(containerShape)
            .background(RayColors.Background.copy(alpha = 0.72f))
            .border(1.dp, RayColors.BorderSubtle, containerShape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            val interactionSource = remember { MutableInteractionSource() }
            val hovered by interactionSource.collectIsHoveredAsState()

            val bgColor by animateColorAsState(
                targetValue = when {
                    isSelected -> RayColors.AccentTint
                    hovered -> RayColors.SurfaceHigher.copy(alpha = 0.75f)
                    else -> Color.Transparent
                },
                animationSpec = tween(130),
                label = "segBg",
            )
            val borderColor by animateColorAsState(
                targetValue = if (isSelected) RayColors.AccentBorder else Color.Transparent,
                animationSpec = tween(130),
                label = "segBorder",
            )
            val textColor by animateColorAsState(
                targetValue = when {
                    isSelected -> RayColors.AccentBright
                    hovered -> RayColors.TextPrimary
                    else -> RayColors.TextSecondary
                },
                animationSpec = tween(130),
                label = "segText",
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(itemShape)
                    .background(bgColor)
                    .then(
                        if (borderColor != Color.Transparent) {
                            Modifier.border(1.dp, borderColor, itemShape)
                        } else {
                            Modifier
                        },
                    )
                    .hoverable(interactionSource)
                    .pointerHoverIcon(PointerIcon.Hand)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = { onSelect(option) },
                    )
                    .padding(vertical = if (compact) 6.dp else 7.dp, horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = labelOf(option),
                    style = (if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium).merge(
                        TabularNumStyle,
                    ).copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Compact selectable pill chip (used for folder filters & dynamic audio/subtitle tracks).
 */
@Composable
fun RayPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    count: Int? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val shape = RoundedCornerShape(9.dp)

    val bgColor by animateColorAsState(
        targetValue = when {
            selected -> RayColors.AccentTint
            hovered -> RayColors.SurfaceHigher
            else -> RayColors.SurfaceElevated
        },
        animationSpec = tween(130),
        label = "chipBg",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            selected -> RayColors.AccentBorder
            hovered -> RayColors.BorderStrong
            else -> RayColors.BorderSubtle
        },
        animationSpec = tween(130),
        label = "chipBorder",
    )
    val textColor by animateColorAsState(
        targetValue = when {
            selected -> RayColors.AccentBright
            hovered -> RayColors.TextPrimary
            else -> RayColors.TextSecondary
        },
        animationSpec = tween(130),
        label = "chipText",
    )

    Row(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .hoverable(interactionSource)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (count != null) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall.merge(TabularNumStyle),
                color = if (selected) RayColors.Accent else RayColors.TextTertiary,
            )
        }
    }
}

/**
 * Crisp format badge identifying VR180 / VR360 / 3D stereo vs standard 2D video at a glance.
 */
@Composable
fun FormatBadge(
    format: VideoFormat,
    modifier: Modifier = Modifier,
    overMedia: Boolean = false,
) {
    val isSpatial = format.projection != Projection.FLAT || format.stereo
    val shape = RoundedCornerShape(6.dp)
    val bg = when {
        overMedia && isSpatial -> Color(0xD90A1E2C)
        overMedia -> Color(0xCC0D1016)
        isSpatial -> RayColors.AccentTint
        else -> RayColors.SurfaceHigher
    }
    val border = when {
        isSpatial -> RayColors.AccentBorder
        else -> RayColors.BorderDefault
    }
    val fg = when {
        isSpatial -> RayColors.AccentBright
        else -> RayColors.TextSecondary
    }
    val displayLabel = when {
        format.projection == Projection.VR180 && format.stereo -> "VR180 · ${format.layout.label}"
        format.projection == Projection.VR180 -> "VR180"
        format.projection == Projection.VR360 && format.stereo -> "360° · ${format.layout.label}"
        format.projection == Projection.VR360 -> "360°"
        format.stereo -> "3D · ${format.layout.label}"
        else -> "2D"
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .padding(horizontal = 6.dp, vertical = 2.5.dp),
    ) {
        Text(
            text = displayLabel,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.2.sp,
            ),
            color = fg,
            maxLines = 1,
        )
    }
}

/** Live telemetry indicator dot with subtle ambient ring. */
@Composable
fun StatusDot(
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 8.dp,
) {
    Box(
        modifier = modifier.size(size + 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(size + 6.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.22f)),
        )
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(color),
        )
    }
}

/** Pro desktop `<kbd>` style shortcut hint chip. */
@Composable
fun KeycapHint(
    keys: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(5.dp))
                .background(RayColors.SurfaceHigher)
                .border(1.dp, RayColors.BorderDefault, RoundedCornerShape(5.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
            Text(
                text = keys,
                style = MaterialTheme.typography.labelSmall.merge(TabularNumStyle).copy(
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = RayColors.TextPrimary,
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
            color = RayColors.TextSecondary,
        )
    }
}

/**
 * Grouped section card for the right Inspector Rail in PlayerScreen.
 */
@Composable
fun InspectorCard(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(RayColors.SurfaceElevated)
            .border(1.dp, RayColors.BorderSubtle, shape)
            .padding(13.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = RayColors.Accent,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = RayColors.TextPrimary,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            trailing?.invoke()
        }
        content()
    }
}
