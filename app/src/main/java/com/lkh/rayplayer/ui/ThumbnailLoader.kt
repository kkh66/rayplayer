package com.lkh.rayplayer.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Point
import android.net.Uri
import android.os.CancellationSignal
import android.provider.DocumentsContract
import android.util.LruCache
import android.util.Size
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import java.util.Collections

/**
 * Lightweight, zero-dependency thumbnail cache using Android's native ContentResolver.loadThumbnail
 * (API 29+, minSdk is 33). Throttled IO parallelism keeps 120Hz tablet scrolling silky-smooth.
 */
object ThumbnailCache {
    // 24 MB in-memory bitmap cache (~45-60 widescreen thumbnails)
    private val cache = object : LruCache<String, ImageBitmap>(24 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int =
            ((value.width * value.height * 4L) / 1024L).toInt().coerceAtLeast(1)
    }

    private val misses = Collections.synchronizedSet(HashSet<String>())

    @OptIn(ExperimentalCoroutinesApi::class)
    private val ioDispatcher = Dispatchers.IO.limitedParallelism(4)

    fun peek(uri: Uri): ImageBitmap? = cache.get(uri.toString())

    suspend fun load(context: Context, uri: Uri, width: Int = 480, height: Int = 270): ImageBitmap? {
        val key = uri.toString()
        cache.get(key)?.let { return it }
        val scheme = uri.scheme?.lowercase()
        if (scheme != "content" && scheme != "file") return null
        if (key in misses) return null

        val signal = CancellationSignal()
        return withContext(ioDispatcher) {
            val handle = coroutineContext[Job]?.invokeOnCompletion { signal.cancel() }
            try {
                val bmp: Bitmap? = runCatching {
                    context.contentResolver.loadThumbnail(uri, Size(width, height), signal)
                }.getOrNull() ?: runCatching {
                    if (DocumentsContract.isDocumentUri(context, uri)) {
                        DocumentsContract.getDocumentThumbnail(
                            context.contentResolver,
                            uri,
                            Point(width, height),
                            signal,
                        )
                    } else {
                        null
                    }
                }.getOrNull()

                if (bmp != null) {
                    bmp.asImageBitmap().also { cache.put(key, it) }
                } else {
                    if (misses.size > 512) misses.clear()
                    misses.add(key)
                    null
                }
            } finally {
                handle?.dispose()
            }
        }
    }
}

/**
 * Renders a video thumbnail with a refined atmospheric placeholder and smooth 180ms fade-in.
 */
@Composable
fun VideoThumbnail(
    uri: Uri,
    isSpatial: Boolean,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val context = LocalContext.current
    var bitmap by remember(uri) { mutableStateOf(ThumbnailCache.peek(uri)) }

    LaunchedEffect(uri) {
        if (bitmap == null) {
            bitmap = ThumbnailCache.load(context, uri)
        }
    }

    val imageAlpha by animateFloatAsState(
        targetValue = if (bitmap != null) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "thumbFade",
    )

    val placeholderBrush = remember(isSpatial) {
        if (isSpatial) {
            Brush.linearGradient(
                colors = listOf(
                    Color(0xFF0F1A26),
                    Color(0xFF141B29),
                    Color(0xFF0C1018),
                ),
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    Color(0xFF151922),
                    Color(0xFF10131A),
                ),
            )
        }
    }

    Box(
        modifier = modifier.background(placeholderBrush),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap == null) {
            Icon(
                imageVector = if (isSpatial) RayIcons.ProjectionCube else RayIcons.Film,
                contentDescription = null,
                tint = if (isSpatial) RayColors.Accent.copy(alpha = 0.35f) else RayColors.TextTertiary.copy(alpha = 0.45f),
                modifier = Modifier.size(28.dp),
            )
        }
        bitmap?.let { img ->
            Image(
                bitmap = img,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = imageAlpha },
            )
        }
    }
}
