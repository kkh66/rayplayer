package com.lkh.rayplayer.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.lkh.rayplayer.render.VideoFormat
import org.json.JSONArray
import org.json.JSONObject

data class VideoItem(
    val uri: Uri,
    val name: String,
    val folder: String = "",
    val size: Long = 0,
    val durationMs: Long = 0,
    val width: Int = 0,
    val height: Int = 0,
    val modified: Long = 0,
)

/** What is remembered per video. */
data class SavedState(val format: VideoFormat?, val positionMs: Long, val durationMs: Long)

object Library {
    /** All videos Android has indexed on the tablet. Needs READ_MEDIA_VIDEO. Call off the main thread. */
    fun queryLocal(context: Context): List<VideoItem> {
        val columns = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.DATE_MODIFIED,
        )
        val result = ArrayList<VideoItem>()
        runCatching {
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI, columns, null, null, null,
            )?.use { c ->
                while (c.moveToNext()) {
                    result += VideoItem(
                        uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, c.getLong(0)),
                        name = c.getString(1) ?: "(未命名)",
                        folder = c.getString(2) ?: "",
                        size = c.getLong(3),
                        durationMs = c.getLong(4),
                        width = c.getInt(5),
                        height = c.getInt(6),
                        modified = c.getLong(7),
                    )
                }
            }
        }
        return result
    }
}

/** Small key-value store: per-video format and position, plus the recently played list. */
class Store(context: Context) {
    private val prefs = context.getSharedPreferences("rayplayer", Context.MODE_PRIVATE)

    fun load(uri: Uri): SavedState? {
        val json = prefs.getString(KEY_VIDEO + uri, null) ?: return null
        return runCatching {
            val o = JSONObject(json)
            SavedState(
                format = o.optString("format").takeIf { it.isNotEmpty() }?.let(VideoFormat::decode),
                positionMs = o.optLong("pos"),
                durationMs = o.optLong("dur"),
            )
        }.getOrNull()
    }

    fun save(uri: Uri, state: SavedState) {
        val o = JSONObject()
        state.format?.let { o.put("format", it.encode()) }
        o.put("pos", state.positionMs)
        o.put("dur", state.durationMs)
        prefs.edit().putString(KEY_VIDEO + uri, o.toString()).apply()
    }

    /** Newest first. Holds links and picked files too, which the media index does not list. */
    fun recent(): List<VideoItem> = runCatching {
        val array = JSONArray(prefs.getString(KEY_RECENT, "[]"))
        List(array.length()) {
            val o = array.getJSONObject(it)
            VideoItem(uri = Uri.parse(o.getString("uri")), name = o.getString("name"))
        }
    }.getOrDefault(emptyList())

    fun addRecent(item: VideoItem) {
        val list = listOf(item) + recent().filter { it.uri != item.uri }
        val array = JSONArray()
        list.take(MAX_RECENT).forEach { array.put(JSONObject().put("uri", it.uri.toString()).put("name", it.name)) }
        prefs.edit().putString(KEY_RECENT, array.toString()).apply()
    }

    fun getFloat(key: String, default: Float): Float = prefs.getFloat(key, default)

    fun putFloat(key: String, value: Float) = prefs.edit().putFloat(key, value).apply()

    fun getBoolean(key: String, default: Boolean): Boolean = prefs.getBoolean(key, default)

    fun putBoolean(key: String, value: Boolean) = prefs.edit().putBoolean(key, value).apply()

    private companion object {
        const val KEY_VIDEO = "v:"
        const val KEY_RECENT = "recent"
        const val MAX_RECENT = 12
    }
}
