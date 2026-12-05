package com.lkh.rayplayer.player

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.hardware.display.DisplayManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.Layout as TextLayout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Log
import android.view.Display
import android.view.Surface
import android.view.WindowManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.text.CueGroup
import androidx.media3.exoplayer.ExoPlayer
import com.lkh.rayplayer.data.SavedState
import com.lkh.rayplayer.data.Store
import com.lkh.rayplayer.data.VideoItem
import com.lkh.rayplayer.glasses.RayNeoGlasses
import com.lkh.rayplayer.render.GlassesPresentation
import com.lkh.rayplayer.render.Layout
import com.lkh.rayplayer.render.RenderParams
import com.lkh.rayplayer.render.VideoFormat
import com.lkh.rayplayer.render.VrRenderer
import com.lkh.rayplayer.render.VrSurfaceView
import com.lkh.rayplayer.tracking.HeadTracker

data class TrackOption(val label: String, val group: Tracks.Group, val index: Int, val selected: Boolean)

/**
 * Owns playback, the glasses and the picture. The UI only reads the state below and calls the methods.
 * Media3 is used nowhere else, so the engine can be swapped here.
 *
 * Glasses rule: 2D while browsing or paused (their own keys and menu keep working),
 * hardware 3D only while a stereo video is playing.
 */
class PlayerController(private val activity: Activity) : VrRenderer.Host, RayNeoGlasses.Listener {

    // ---- state read by the UI ----
    var current by mutableStateOf<VideoItem?>(null); private set
    var playRequested by mutableStateOf(false); private set
    var buffering by mutableStateOf(false); private set
    var positionMs by mutableLongStateOf(0L); private set
    var durationMs by mutableLongStateOf(0L); private set
    var speed by mutableFloatStateOf(1f); private set
    var format by mutableStateOf(VideoFormat()); private set
    var formatIsManual by mutableStateOf(false); private set
    var videoSize by mutableStateOf(""); private set
    var audioTracks by mutableStateOf(emptyList<TrackOption>()); private set
    var textTracks by mutableStateOf(emptyList<TrackOption>()); private set
    var subtitleText by mutableStateOf(""); private set
    var error by mutableStateOf(""); private set
    var glassesConnected by mutableStateOf(false); private set
    var glassesStatus by mutableStateOf("未检测到眼镜"); private set
    var glasses3d by mutableStateOf(false); private set
    var lastKey by mutableStateOf(""); private set
    /** As reported by the glasses; null until the first status arrives. */
    var glassesInfo by mutableStateOf<RayNeoGlasses.Info?>(null); private set
    var externalDisplay by mutableStateOf(""); private set
    var volume by mutableIntStateOf(0); private set
    var volumeMax by mutableIntStateOf(15); private set
    /** Sound only when the glasses are there to play it; the tablet's speaker stays silent. */
    var glassesAudioOnly by mutableStateOf(true); private set
    /** Whether Android currently has the glasses as a sound output. */
    var glassesAudioPresent by mutableStateOf(false); private set

    // picture settings (kept across videos)
    var zoom by mutableFloatStateOf(1f); private set
    var screenDegrees by mutableFloatStateOf(40f); private set
    var headLocked by mutableStateOf(false); private set
    var convergence by mutableFloatStateOf(DEFAULT_CONVERGENCE); private set
    var allow3d by mutableStateOf(true); private set

    val hasExternalDisplay: Boolean get() = externalDisplay.isNotEmpty()

    // ---- internals ----
    private val main = Handler(Looper.getMainLooper())
    private val store = Store(activity)
    private val tracker = HeadTracker()
    private val glasses = RayNeoGlasses(activity.applicationContext, this)
    private val audio = activity.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val displays = activity.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    private val player: ExoPlayer = ExoPlayer.Builder(activity).build()

    private var presentation: GlassesPresentation? = null
    private var videoSurface: Surface? = null
    private var surfaceOwner: VrRenderer? = null
    private var started = false
    private var yaw = 0f
    private var pitch = 0f
    private var frameWidth = 0
    private var frameHeight = 0
    private var taggedLayout: Layout? = null
    private var volumeKeyPending = false
    /** The glasses volume the user last had; -1 until known. */
    private var wantedGlassesVolume = -1
    private var volumeRestoreTries = 0
    private var lastDisplayEventMs = 0L
    private var switchStartMs = 0L

    @Volatile
    override var renderParams = RenderParams()
        private set

    init {
        player.setAudioAttributes(
            AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
            true,
        )
        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                buffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY) durationMs = player.duration.coerceAtLeast(0L)
                if (state == Player.STATE_ENDED) {
                    playRequested = false
                    scheduleGlasses2d()
                }
                keepScreenOn()
            }

            override fun onVideoSizeChanged(size: VideoSize) {
                if (size.width <= 0 || size.height <= 0) return
                frameWidth = size.width
                frameHeight = size.height
                videoSize = "${size.width}×${size.height}"
                // The media index may not know the size (links, picked files): guess again with the real one.
                if (!formatIsManual) format = guessFormat()
                applyParams()
                applyGlassesMode()
            }

            override fun onTracksChanged(tracks: Tracks) {
                // Some files say how the eyes are packed (st3d / StereoMode); that beats guessing from the shape.
                val stereoMode = tracks.groups.firstOrNull { it.type == C.TRACK_TYPE_VIDEO && it.isSelected }
                    ?.getTrackFormat(0)?.stereoMode
                taggedLayout = when (stereoMode) {
                    C.STEREO_MODE_LEFT_RIGHT -> Layout.SBS
                    C.STEREO_MODE_TOP_BOTTOM -> Layout.TB
                    else -> null
                }
                if (!formatIsManual && taggedLayout != null) {
                    format = guessFormat()
                    applyParams()
                    applyGlassesMode()
                }
                audioTracks = options(tracks, C.TRACK_TYPE_AUDIO)
                textTracks = options(tracks, C.TRACK_TYPE_TEXT)
            }

            override fun onCues(cueGroup: CueGroup) {
                subtitleText = cueGroup.cues.mapNotNull { it.text?.toString() }.joinToString("\n")
                pushSubtitle()
            }

            override fun onPlayerError(e: PlaybackException) {
                Log.e(TAG, "Playback failed", e)
                error = "播放失败：${e.errorCodeName}"
                playRequested = false
                scheduleGlasses2d()
            }
        })
        refreshVolume()
        glassesAudioOnly = store.getBoolean(KEY_GLASSES_AUDIO_ONLY, true)
        wantedGlassesVolume = store.getFloat(KEY_GLASSES_VOLUME, -1f).toInt()
        // Picture settings carry over from the last session.
        zoom = store.getFloat(KEY_ZOOM, 1f).coerceIn(ZOOM_MIN, ZOOM_MAX)
        convergence = store.getFloat(KEY_CONVERGENCE, DEFAULT_CONVERGENCE).coerceIn(-3f, 3f)
        applyParams()
    }

    // ---- lifecycle ----

    fun onStart() {
        started = true
        displays.registerDisplayListener(displayListener, main)
        glasses.connect()
        updatePresentation()
        main.post(ticker)
    }

    fun onStop() {
        started = false
        pause()
        saveState()
        displays.unregisterDisplayListener(displayListener)
        main.removeCallbacks(ticker)
        dismissPresentation()
    }

    fun onDestroy() {
        main.removeCallbacksAndMessages(null)
        audio.unregisterAudioDeviceCallback(audioDevices)
        activity.unregisterReceiver(noisyReceiver)
        dismissPresentation()
        player.release()
        glasses.destroy()
        tracker.close()
    }

    fun connectGlasses() = glasses.connect()

    // ---- playback ----

    fun open(item: VideoItem) {
        saveState()
        main.removeCallbacks(startWhenDisplayReady)
        val saved = store.load(item.uri)
        current = item
        error = ""
        subtitleText = ""
        pushSubtitle()
        videoSize = if (item.width > 0) "${item.width}×${item.height}" else ""
        frameWidth = item.width
        frameHeight = item.height
        taggedLayout = null
        formatIsManual = saved?.format != null
        format = saved?.format ?: guessFormat()
        yaw = 0f
        pitch = 0f
        positionMs = saved?.positionMs ?: 0L
        durationMs = item.durationMs
        store.addRecent(item)

        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO).clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false).build()
        player.setMediaItem(MediaItem.fromUri(item.uri), positionMs)
        player.setPlaybackSpeed(speed)
        player.prepare()
        tracker.recenter()
        applyParams()
        play()
    }

    /** Back to the library. */
    fun close() {
        saveState()
        main.removeCallbacks(startWhenDisplayReady)
        playRequested = false
        player.stop()
        player.clearMediaItems()
        current = null
        subtitleText = ""
        pushSubtitle()
        switchGlasses3d(false)
        keepScreenOn()
    }

    fun play() {
        if (current == null) return
        if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
        if (player.playbackState == Player.STATE_IDLE) player.prepare()
        error = ""
        playRequested = true
        main.removeCallbacks(glassesTo2d)
        if (wants3d() && !glasses3d) {
            // The glasses blank for a moment and come back as another display: start once the picture is there.
            switchGlasses3d(true)
            switchStartMs = SystemClock.elapsedRealtime()
            main.removeCallbacks(startWhenDisplayReady)
            main.post(startWhenDisplayReady)
        } else {
            player.play()
        }
        keepScreenOn()
    }

    fun pause() {
        main.removeCallbacks(startWhenDisplayReady)
        playRequested = false
        player.pause()
        scheduleGlasses2d()
        keepScreenOn()
    }

    fun togglePlay() = if (playRequested) pause() else play()

    fun seekTo(ms: Long) {
        val target = ms.coerceIn(0L, if (durationMs > 0) durationMs else Long.MAX_VALUE)
        player.seekTo(target)
        positionMs = target
    }

    fun seekBy(deltaMs: Long) = seekTo(player.currentPosition + deltaMs)

    fun changeSpeed(value: Float) {
        speed = value
        player.setPlaybackSpeed(value)
    }

    fun stepSpeed(up: Boolean) {
        val i = SPEEDS.indexOfFirst { it >= speed - 0.01f }.let { if (it < 0) SPEEDS.lastIndex else it }
        changeSpeed(SPEEDS[(i + if (up) 1 else -1).coerceIn(0, SPEEDS.lastIndex)])
    }

    fun selectTrack(type: Int, option: TrackOption?) {
        val builder = player.trackSelectionParameters.buildUpon()
        if (option == null) {
            builder.setTrackTypeDisabled(type, true)
        } else {
            builder.setTrackTypeDisabled(type, false)
                .setOverrideForType(TrackSelectionOverride(option.group.mediaTrackGroup, option.index))
        }
        player.trackSelectionParameters = builder.build()
        if (option == null && type == C.TRACK_TYPE_TEXT) {
            subtitleText = ""
            pushSubtitle()
        }
    }

    // ---- picture ----

    fun changeFormat(value: VideoFormat) {
        format = value
        formatIsManual = true
        applyParams()
        applyGlassesMode()
        saveState()
    }

    private fun guessFormat(): VideoFormat {
        val guess = VideoFormat.guess(current?.name.orEmpty(), frameWidth, frameHeight)
        return taggedLayout?.let { guess.copy(layout = it) } ?: guess
    }

    /** Forget the manual choice and guess again from name and frame size. */
    fun autoFormat() {
        if (current == null) return
        formatIsManual = false
        format = guessFormat()
        applyParams()
        applyGlassesMode()
        saveState()
    }

    fun changeZoom(v: Float) { zoom = v; store.putFloat(KEY_ZOOM, v); applyParams() }
    fun changeScreenDegrees(v: Float) { screenDegrees = v; applyParams() }
    fun changeHeadLocked(v: Boolean) { headLocked = v; applyParams() }
    fun changeConvergence(v: Float) { convergence = v; store.putFloat(KEY_CONVERGENCE, v); applyParams() }

    fun changeAllow3d(v: Boolean) {
        allow3d = v
        applyGlassesMode()
    }

    /** Mouse drag on the preview, or fine adjustment with the glasses on. */
    fun look(dYaw: Float, dPitch: Float) {
        yaw += dYaw
        pitch = (pitch + dPitch).coerceIn(-90f, 90f)
        applyParams()
    }

    fun recenter() {
        tracker.recenter()
        yaw = 0f
        pitch = 0f
        applyParams()
    }

    // ---- volume / brightness ----

    fun changeVolume(value: Int) {
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, value.coerceIn(0, volumeMax), 0)
        refreshVolume()
    }

    fun stepVolume(up: Boolean) = changeVolume(volume + if (up) 1 else -1)

    fun stepGlassesBrightness(up: Boolean) = glasses.stepLuminance(up)

    private fun refreshVolume() {
        volumeMax = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
    }

    // ---- sound output ----

    fun changeGlassesAudioOnly(v: Boolean) {
        glassesAudioOnly = v
        store.putBoolean(KEY_GLASSES_AUDIO_ONLY, v)
        updateAudioRoute()
    }

    private val audioDevices = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(added: Array<AudioDeviceInfo>) = updateAudioRoute()
        override fun onAudioDevicesRemoved(removed: Array<AudioDeviceInfo>) = updateAudioRoute()
    }

    // Android sends this just before it moves the sound to the tablet's speaker: mute first,
    // updateAudioRoute() decides again once the device list has changed.
    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (glassesAudioOnly) player.volume = 0f
        }
    }

    /**
     * The glasses are Android's HDMI sound output. It disappears for ~3 s on every 2D/3D switch and
     * when the cable goes; without this the sound would come out of the tablet meanwhile.
     * Only the player's own volume is touched, never the tablet's media volume.
     */
    private fun updateAudioRoute() {
        val out = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull { it.type == AudioDeviceInfo.TYPE_HDMI }
        glassesAudioPresent = out != null
        player.setPreferredAudioDevice(if (glassesAudioOnly) out else null)
        player.volume = if (glassesAudioOnly && out == null) 0f else 1f
        Log.i(TAG, "Sound output: glasses=${out != null} glassesOnly=$glassesAudioOnly")
    }

    init {
        // Calls back at once with the devices already present.
        audio.registerAudioDeviceCallback(audioDevices, main)
        activity.registerReceiver(
            noisyReceiver, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), Context.RECEIVER_NOT_EXPORTED,
        )
    }

    // ---- preview on the tablet (used when no glasses display is present) ----

    fun createPreview(context: Context): VrSurfaceView = VrSurfaceView(context, false, this)

    // ---- VrRenderer.Host ----

    override fun headMatrix(out: FloatArray) = tracker.rotationMatrix(out)

    override fun onVideoSurface(renderer: VrRenderer, surface: Surface?) {
        if (surface != null) {
            // The glasses win over the preview.
            val owner = surfaceOwner
            if (owner != null && owner !== renderer && presentation?.view?.renderer === owner) return
            surfaceOwner = renderer
            videoSurface = surface
            player.setVideoSurface(surface)
            pushSubtitle()
        } else if (surfaceOwner === renderer) {
            player.clearVideoSurface(videoSurface)
            surfaceOwner = null
            videoSurface = null
        }
    }

    // ---- RayNeoGlasses.Listener ----

    override fun onImu(timestampNs: Long, gyro: FloatArray, accel: FloatArray) = tracker.update(timestampNs, gyro, accel)

    override fun onStatus(connected: Boolean, text: String) {
        if (connected && !glassesConnected) tracker.reset()
        // Cable pulled while playing: stop instead of carrying on without picture.
        if (!connected && glassesConnected && playRequested) pause()
        glassesConnected = connected
        glassesStatus = text
        if (!connected) {
            // A new connection always starts in 2D.
            glasses3d = false
            glassesInfo = null
            applyParams()
        } else {
            applyGlassesMode()
        }
    }

    override fun onKey(code: Int) {
        lastKey = when (code) {
            0x51 -> "音量 +"
            0x52 -> "音量 −"
            0x09 -> "亮度"
            0x49 -> "菜单（2D）"
            0x59 -> "菜单（3D）"
            else -> "0x%02X".format(code)
        }
        when (code) {
            // Measured 2026-11-12 on the Air 4 Pro: the glasses change the volume themselves in 2D and 3D
            // (0x51 up, 0x52 down). Only ask for the status, so the new level is shown and remembered.
            0x52, 0x51 -> {
                volumeKeyPending = true
                glasses.requestInfo()
            }
            0x59 -> pause() // menu key in 3D: back to 2D, where the glasses' own menu works
        }
    }

    override fun onInfo(info: RayNeoGlasses.Info) {
        glassesInfo = info
        if (volumeKeyPending) {
            // The user's own key press, 0 included.
            volumeKeyPending = false
            rememberGlassesVolume(info.volume)
            return
        }
        if (info.volume > 0) {
            volumeRestoreTries = 0
            rememberGlassesVolume(info.volume)
            return
        }
        // 0 without a key press: seen after a switch to 3D. Put the user's level back;
        // give up after a few tries rather than ask forever.
        if (wantedGlassesVolume > 0 && volumeRestoreTries < 3) {
            volumeRestoreTries++
            Log.i(TAG, "Glasses volume 0 -> $wantedGlassesVolume")
            glasses.setVolume(wantedGlassesVolume)
        }
    }

    private fun rememberGlassesVolume(level: Int) {
        if (level == wantedGlassesVolume) return
        wantedGlassesVolume = level
        store.putFloat(KEY_GLASSES_VOLUME, level.toFloat())
    }

    /** The glasses' own speaker volume (not Android's). */
    fun stepGlassesVolume(up: Boolean) {
        val info = glassesInfo ?: return glasses.requestInfo()
        val level = (info.volume + if (up) 1 else -1).coerceIn(0, info.maxVolume)
        rememberGlassesVolume(level)
        glasses.setVolume(level)
    }

    // ---- glasses 2D / 3D ----

    private fun wants3d() = playRequested && allow3d && glassesConnected && format.stereo

    private fun applyGlassesMode() {
        if (wants3d()) {
            main.removeCallbacks(glassesTo2d)
            switchGlasses3d(true)
        } else {
            scheduleGlasses2d()
        }
    }

    private fun scheduleGlasses2d() {
        if (!glasses3d) return
        main.removeCallbacks(glassesTo2d)
        // Not at once: each switch blanks the glasses, and a quick pause/resume should not cost two.
        main.postDelayed(glassesTo2d, GLASSES_2D_DELAY_MS)
    }

    private val glassesTo2d = Runnable { if (!wants3d()) switchGlasses3d(false) }

    private fun switchGlasses3d(enabled: Boolean) {
        if (glasses3d == enabled) return
        Log.i(TAG, "Glasses mode -> ${if (enabled) "3D" else "2D"}")
        glasses3d = enabled
        glasses.setDisplay3d(enabled)
        applyParams()
    }

    private val startWhenDisplayReady = object : Runnable {
        override fun run() {
            if (!playRequested) return
            val now = SystemClock.elapsedRealtime()
            val waited = now - switchStartMs
            // Measured on the Air 4 Pro: the old display goes ~1.5 s after the command and the
            // 3840x1080 one arrives ~1.5 s later, so "quiet for a while" is not enough to tell.
            val p = presentation
            val settled = p != null && p.view?.renderer === surfaceOwner && videoSurface != null &&
                p.display.mode.physicalWidth >= 3000 && now - lastDisplayEventMs > 300
            if (settled || waited > DISPLAY_SWITCH_TIMEOUT_MS) {
                Log.i(TAG, "Display ready after $waited ms")
                glasses.requestInfo() // the volume may have fallen to 0 with the switch; onInfo() puts it back
                player.play()
            } else {
                main.postDelayed(this, 100)
            }
        }
    }

    // ---- external display ----

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = onDisplayEvent("added", displayId)
        override fun onDisplayRemoved(displayId: Int) = onDisplayEvent("removed", displayId)
        override fun onDisplayChanged(displayId: Int) = onDisplayEvent("changed", displayId)
    }

    private fun onDisplayEvent(what: String, id: Int) {
        if (id == Display.DEFAULT_DISPLAY) return
        Log.i(TAG, "Display $what: $id")
        lastDisplayEventMs = SystemClock.elapsedRealtime()
        updatePresentation()
    }

    private fun updatePresentation() {
        if (!started) return
        val display = displays.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
            .filter { it.displayId != Display.DEFAULT_DISPLAY }
            .maxByOrNull { it.mode.physicalWidth }
        if (display == null) {
            dismissPresentation()
            externalDisplay = ""
            return
        }
        val mode = display.mode
        externalDisplay = "${display.name} ${mode.physicalWidth}×${mode.physicalHeight}@${mode.refreshRate.toInt()}"
        if (presentation?.display?.displayId == display.displayId) return
        dismissPresentation()
        Log.i(TAG, "Presentation on $externalDisplay (id ${display.displayId})")
        val created = GlassesPresentation(activity, display, this)
        // Android dismisses a Presentation by itself when its display changes size: put a new one up.
        created.setOnDismissListener {
            if (presentation === created) {
                presentation = null
                main.post { updatePresentation() }
            }
        }
        try {
            created.show()
            presentation = created
        } catch (e: WindowManager.InvalidDisplayException) {
            // The display vanished between the event and show(); the next event retries.
            Log.w(TAG, "Display not usable yet", e)
        }
    }

    private fun dismissPresentation() {
        val p = presentation ?: return
        presentation = null
        p.setOnDismissListener(null)
        p.view?.shutdown()
        runCatching { p.dismiss() }
    }

    // ---- helpers ----

    private fun applyParams() {
        renderParams = RenderParams(
            format = format,
            videoWidth = frameWidth,
            videoHeight = frameHeight,
            glasses3d = glasses3d,
            zoom = zoom,
            screenDegrees = screenDegrees,
            headLocked = headLocked,
            convergenceDegrees = convergence,
            yawDegrees = yaw,
            pitchDegrees = pitch,
        )
    }

    private val ticker = object : Runnable {
        override fun run() {
            if (current != null) {
                positionMs = player.currentPosition.coerceAtLeast(0L)
                val d = player.duration
                if (d > 0) durationMs = d
            }
            refreshVolume()
            if (started) main.postDelayed(this, 500)
        }
    }

    private fun saveState() {
        val item = current ?: return
        val duration = player.duration.takeIf { it > 0 } ?: durationMs
        var position = player.currentPosition.coerceAtLeast(0L)
        if (duration > 0 && duration - position < 5000) position = 0 // finished: start over next time
        store.save(item.uri, SavedState(format.takeIf { formatIsManual }, position, duration))
    }

    private fun keepScreenOn() {
        if (playRequested) activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun options(tracks: Tracks, type: Int): List<TrackOption> {
        val result = ArrayList<TrackOption>()
        for (group in tracks.groups) {
            if (group.type != type) continue
            for (i in 0 until group.length) {
                if (!group.isTrackSupported(i)) continue
                val f = group.getTrackFormat(i)
                val parts = listOfNotNull(
                    f.label,
                    f.language?.takeIf { it != "und" },
                    f.codecs ?: f.sampleMimeType?.substringAfter('/'),
                    if (type == C.TRACK_TYPE_AUDIO && f.channelCount > 0) "${f.channelCount}ch" else null,
                )
                result += TrackOption(
                    label = parts.joinToString(" · ").ifEmpty { "轨道 ${result.size + 1}" },
                    group = group,
                    index = i,
                    selected = group.isTrackSelected(i),
                )
            }
        }
        return result
    }

    private fun pushSubtitle() {
        val renderer = surfaceOwner ?: return
        renderer.setSubtitle(if (subtitleText.isBlank()) null else subtitleBitmap(subtitleText))
    }

    private fun subtitleBitmap(text: String): Bitmap {
        val width = 1024
        val height = 256
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 46f }
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width - 32)
            .setAlignment(TextLayout.Alignment.ALIGN_CENTER).build()
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.translate(16f, (height - layout.height - 8).coerceAtLeast(0).toFloat())
        // dark outline first, then the text
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 6f
        paint.color = Color.BLACK
        layout.draw(canvas)
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        layout.draw(canvas)
        return bitmap
    }

    companion object {
        private const val TAG = "PlayerController"
        private const val GLASSES_2D_DELAY_MS = 1500L
        private const val DISPLAY_SWITCH_TIMEOUT_MS = 6000L
        private const val KEY_ZOOM = "zoom"
        private const val KEY_CONVERGENCE = "convergence"
        private const val KEY_GLASSES_AUDIO_ONLY = "glassesAudioOnly"
        private const val KEY_GLASSES_VOLUME = "glassesVolume"
        const val ZOOM_MIN = 0.3f
        const val ZOOM_MAX = 3f

        /**
         * The glasses aim both eyes at their virtual screen a few metres away, VR video expects
         * "same pixel = infinitely far". Turning each eye's picture outward by this much undoes it;
         * the value was found by eye on the Air 4 Pro (people looked too close at 0).
         */
        const val DEFAULT_CONVERGENCE = -0.4f
        val SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)
    }
}
