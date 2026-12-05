package com.lkh.rayplayer.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lkh.rayplayer.data.Library
import com.lkh.rayplayer.data.Store
import com.lkh.rayplayer.data.VideoItem
import com.lkh.rayplayer.player.PlayerController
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
    var byName by remember { mutableStateOf(false) }
    var reload by remember { mutableStateOf(0) }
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

    val words = query.trim().lowercase().split(' ').filter { it.isNotEmpty() }
    val shown = videos
        .filter { v -> words.all { v.name.lowercase().contains(it) || v.folder.lowercase().contains(it) } }
        .let { list -> if (byName) list.sortedBy { it.name.lowercase() } else list.sortedByDescending { it.modified } }

    Column(modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text("搜索文件名或文件夹") },
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(onClick = { byName = !byName }) { Text(if (byName) "按名称" else "按时间") }
            OutlinedButton(onClick = { reload++ }) { Text("刷新") }
            Button(onClick = { pickFile.launch(arrayOf("video/*")) }) { Text("打开文件") }
            Button(onClick = { showUrl = true }) { Text("打开链接") }
        }
        Text(
            "眼镜：${controller.glassesStatus}" +
                (if (controller.hasExternalDisplay) "　画面：${controller.externalDisplay}" else "　未检测到眼镜画面，视频在本窗口预览"),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(vertical = 6.dp),
        )

        LazyColumn(Modifier.fillMaxSize()) {
            if (words.isEmpty() && recent.isNotEmpty()) {
                item { SectionTitle("最近播放") }
                items(recent.take(5), key = { "r" + it.uri }) { item ->
                    // Prefer the indexed entry: it knows size and duration.
                    val full = videos.firstOrNull { it.uri == item.uri } ?: item
                    VideoRow(full, store, onClick = { controller.open(full) })
                }
            }
            item { SectionTitle(if (granted) "本机视频（${shown.size}）" else "本机视频") }
            if (!granted) {
                item {
                    Button(onClick = { askPermission.launch(Manifest.permission.READ_MEDIA_VIDEO) }) {
                        Text("允许读取本机视频")
                    }
                }
            }
            items(shown, key = { it.uri.toString() }) { item ->
                VideoRow(item, store, onClick = { controller.open(item) })
            }
        }
    }

    if (showUrl) {
        var url by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showUrl = false },
            title = { Text("打开链接") },
            text = {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    singleLine = true,
                    placeholder = { Text("http(s)://…") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = url.trim().startsWith("http"),
                    onClick = {
                        val uri = Uri.parse(url.trim())
                        showUrl = false
                        controller.open(VideoItem(uri, uri.lastPathSegment ?: url.trim()))
                    },
                ) { Text("播放") }
            },
            dismissButton = { TextButton(onClick = { showUrl = false }) { Text("取消") } },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
    )
}

@Composable
private fun VideoRow(item: VideoItem, store: Store, onClick: () -> Unit) {
    val saved = remember(item.uri) { store.load(item.uri) }
    val format = saved?.format ?: VideoFormat.guess(item.name, item.width, item.height)
    val details = listOfNotNull(
        format.label,
        item.folder.takeIf { it.isNotEmpty() },
        if (item.width > 0) "${item.width}×${item.height}" else null,
        if (item.durationMs > 0) formatTime(item.durationMs) else null,
        if (item.size > 0) formatSize(item.size) else null,
        saved?.positionMs?.takeIf { it > 0 }?.let { "看到 ${formatTime(it)}" },
    ).joinToString("　")
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp)) {
        Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            details,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    HorizontalDivider()
}

fun formatTime(ms: Long): String {
    val s = ms / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s % 3600 / 60, s % 60) else "%02d:%02d".format(s / 60, s % 60)
}

fun formatSize(bytes: Long): String =
    if (bytes >= 1L shl 30) "%.1f GB".format(bytes / 1073741824.0) else "%d MB".format(bytes shr 20)
