package com.lkh.rayplayer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import com.lkh.rayplayer.player.PlayerController
import com.lkh.rayplayer.player.TrackOption
import com.lkh.rayplayer.render.Layout
import com.lkh.rayplayer.render.Projection

@Composable
fun PlayerScreen(c: PlayerController, modifier: Modifier = Modifier) {
    BackHandler { c.close() }
    Column(modifier.fillMaxSize()) {
        Row(Modifier.weight(1f)) {
            Box(Modifier.weight(1f).fillMaxHeight().background(Color.Black)) {
                if (c.hasExternalDisplay) {
                    Status(c, Modifier.padding(16.dp))
                } else {
                    // No glasses picture: show the video here; drag with the mouse to look around.
                    AndroidView(
                        factory = { c.createPreview(it) },
                        onRelease = { it.shutdown() },
                        modifier = Modifier.fillMaxSize().pointerInput(Unit) {
                            detectDragGestures { _, drag -> c.look(-drag.x * 0.1f, drag.y * 0.1f) }
                        },
                    )
                }
            }
            Controls(c, Modifier.width(360.dp).fillMaxHeight())
        }
        Transport(c)
    }
}

@Composable
private fun Status(c: PlayerController, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("画面在眼镜里", style = MaterialTheme.typography.titleMedium)
        Text("显示：${c.externalDisplay}")
        Text("眼镜：${c.glassesStatus}　模式：${if (c.glasses3d) "3D" else "2D"}" +
            (c.glassesInfo?.let { "　音量 ${it.volume}/${it.maxVolume}　亮度 ${it.luminance}/${it.maxLuminance}" } ?: ""))
        Text("声音：" + when {
            !c.glassesAudioOnly -> "跟随系统"
            c.glassesAudioPresent -> "眼镜"
            else -> "已静音（眼镜的声音输出不在）"
        })
        if (c.lastKey.isNotEmpty()) Text("眼镜按键：${c.lastKey}")
        if (c.subtitleText.isNotEmpty()) Text("字幕：${c.subtitleText}")
        Text(
            "快捷键：空格 播放/暂停　←→ 10 秒（Shift 60 秒）　↑↓ 音量　R 回中　[ ] 倍速　− = 缩放　Esc 返回",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Controls(c: PlayerController, modifier: Modifier = Modifier) {
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Label("视频类型：${c.format.label}${if (c.formatIsManual) "（手动）" else "（自动）"}　${c.videoSize}")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Projection.entries.forEach { p ->
                FilterChip(c.format.projection == p, { c.changeFormat(c.format.copy(projection = p)) }, { Text(p.label) })
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Layout.entries.forEach { l ->
                FilterChip(c.format.layout == l, { c.changeFormat(c.format.copy(layout = l)) }, { Text(l.label) })
            }
        }
        SwitchRow("交换左右眼", c.format.swapEyes) { c.changeFormat(c.format.copy(swapEyes = it)) }
        if (c.formatIsManual) OutlinedButton(onClick = { c.autoFormat() }) { Text("恢复自动识别") }

        Label("画面")
        SliderRow("缩放 %.1f×".format(c.zoom), c.zoom, PlayerController.ZOOM_MIN..PlayerController.ZOOM_MAX, c::changeZoom)
        if (c.format.projection == Projection.FLAT) {
            SliderRow("屏幕大小 %.0f°".format(c.screenDegrees), c.screenDegrees, 15f..120f, c::changeScreenDegrees)
            SwitchRow("屏幕跟随头部", c.headLocked, c::changeHeadLocked)
        }
        if (c.format.stereo) {
            SliderRow("立体深度 %+.1f°%s".format(c.convergence, aimDistance(c.convergence)), c.convergence, -3f..3f, c::changeConvergence)
            SwitchRow("播放时切到 3D", c.allow3d, c::changeAllow3d)
        }
        Button(onClick = { c.recenter() }) { Text("回中") }

        Label("倍速")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PlayerController.SPEEDS.forEach { s ->
                FilterChip(c.speed == s, { c.changeSpeed(s) }, { Text("${s}×") })
            }
        }

        if (c.audioTracks.size > 1) {
            Label("音轨")
            TrackList(c.audioTracks, allowOff = false) { c.selectTrack(C.TRACK_TYPE_AUDIO, it) }
        }
        if (c.textTracks.isNotEmpty()) {
            Label("字幕")
            TrackList(c.textTracks, allowOff = true) { c.selectTrack(C.TRACK_TYPE_TEXT, it) }
        }

        Label("声音")
        SwitchRow("只从眼镜出声", c.glassesAudioOnly, c::changeGlassesAudioOnly)
        Label("平板媒体音量 ${c.volume}/${c.volumeMax}")
        Slider(
            value = c.volume.toFloat(),
            onValueChange = { c.changeVolume(it.toInt()) },
            valueRange = 0f..c.volumeMax.toFloat(),
        )
        if (c.glassesConnected) {
            // Numbers come from the glasses themselves, so they show whether a press took effect.
            val info = c.glassesInfo
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("眼镜音量 ${info?.let { "${it.volume}/${it.maxVolume}" } ?: "?"}", Modifier.weight(1f))
                OutlinedButton(onClick = { c.stepGlassesVolume(false) }) { Text("−") }
                OutlinedButton(onClick = { c.stepGlassesVolume(true) }) { Text("+") }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("眼镜亮度 ${info?.let { "${it.luminance}/${it.maxLuminance}" } ?: "?"}", Modifier.weight(1f))
                OutlinedButton(onClick = { c.stepGlassesBrightness(false) }) { Text("−") }
                OutlinedButton(onClick = { c.stepGlassesBrightness(true) }) { Text("+") }
            }
        }
        if (!c.hasExternalDisplay) Status(c, Modifier.padding(top = 8.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrackList(tracks: List<TrackOption>, allowOff: Boolean, onSelect: (TrackOption?) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (allowOff) FilterChip(tracks.none { it.selected }, { onSelect(null) }, { Text("关闭") })
        tracks.forEach { t ->
            FilterChip(t.selected, { onSelect(t) }, { Text(t.label, maxLines = 1) })
        }
    }
}

@Composable
private fun Transport(c: PlayerController) {
    // While dragging, the thumb follows the mouse instead of the player.
    var dragging by remember { mutableStateOf<Float?>(null) }
    val duration = c.durationMs.coerceAtLeast(1L).toFloat()
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(formatTime(dragging?.toLong() ?: c.positionMs))
            Slider(
                value = (dragging ?: c.positionMs.toFloat()).coerceIn(0f, duration),
                onValueChange = { dragging = it },
                onValueChangeFinished = {
                    dragging?.let { c.seekTo(it.toLong()) }
                    dragging = null
                },
                valueRange = 0f..duration,
                modifier = Modifier.weight(1f),
            )
            Text(formatTime(c.durationMs))
        }
        Row(
            Modifier.fillMaxWidth().padding(bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(onClick = { c.close() }) { Text("返回") }
            OutlinedButton(onClick = { c.seekBy(-60_000) }) { Text("−60") }
            OutlinedButton(onClick = { c.seekBy(-10_000) }) { Text("−10") }
            Button(onClick = { c.togglePlay() }) { Text(if (c.playRequested) "暂停" else "播放") }
            OutlinedButton(onClick = { c.seekBy(10_000) }) { Text("+10") }
            OutlinedButton(onClick = { c.seekBy(60_000) }) { Text("+60") }
            Text(
                when {
                    c.error.isNotEmpty() -> c.error
                    c.buffering -> "缓冲中…　${c.current?.name.orEmpty()}"
                    else -> c.current?.name.orEmpty()
                },
                color = if (c.error.isNotEmpty()) MaterialTheme.colorScheme.error else Color.Unspecified,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** The eye-aiming distance a negative depth value cancels, for a 63 mm eye spacing. */
private fun aimDistance(degrees: Float): String {
    if (degrees > -0.05f) return ""
    val metres = 0.063 / (2 * kotlin.math.tan(Math.toRadians(-degrees.toDouble())))
    return "（抵消眼镜约 %.1f 米的对准）".format(metres)
}

@Composable
private fun Label(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun SwitchRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SliderRow(text: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Text(text, style = MaterialTheme.typography.bodySmall)
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}
