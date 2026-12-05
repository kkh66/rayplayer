package com.lkh.rayplayer

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.lkh.rayplayer.player.PlayerController
import com.lkh.rayplayer.ui.LibraryScreen
import com.lkh.rayplayer.ui.PlayerScreen
import com.lkh.rayplayer.ui.RayColors
import com.lkh.rayplayer.ui.RayPlayerTheme

/**
 * The tablet's own screen is only a control panel (operated through scrcpy with mouse and keyboard);
 * the video goes to the glasses.
 */
class MainActivity : ComponentActivity() {
    private lateinit var controller: PlayerController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        controller = PlayerController(this)
        setContent {
            RayPlayerTheme {
                Surface(Modifier.fillMaxSize(), color = RayColors.Background) {
                    if (controller.current == null) {
                        LibraryScreen(controller, Modifier.safeDrawingPadding())
                    } else {
                        PlayerScreen(controller, Modifier.safeDrawingPadding())
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        controller.onStart()
    }

    override fun onStop() {
        controller.onStop()
        super.onStop()
    }

    override fun onDestroy() {
        controller.onDestroy()
        super.onDestroy()
    }

    // Launched again by plugging the glasses in.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        controller.connectGlasses()
    }

    /** Keyboard shortcuts while a video is open. The library keeps the keyboard for its search box. */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (controller.current == null || event.action != KeyEvent.ACTION_DOWN) return super.dispatchKeyEvent(event)
        val big = event.isShiftPressed
        when (event.keyCode) {
            KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_K -> controller.togglePlay()
            KeyEvent.KEYCODE_DPAD_LEFT -> controller.seekBy(if (big) -60_000 else -10_000)
            KeyEvent.KEYCODE_DPAD_RIGHT -> controller.seekBy(if (big) 60_000 else 10_000)
            KeyEvent.KEYCODE_DPAD_UP -> controller.stepVolume(true)
            KeyEvent.KEYCODE_DPAD_DOWN -> controller.stepVolume(false)
            KeyEvent.KEYCODE_R -> controller.recenter()
            KeyEvent.KEYCODE_LEFT_BRACKET -> controller.stepSpeed(false)
            KeyEvent.KEYCODE_RIGHT_BRACKET -> controller.stepSpeed(true)
            KeyEvent.KEYCODE_EQUALS, KeyEvent.KEYCODE_PLUS -> controller.changeZoom((controller.zoom + 0.1f).coerceAtMost(PlayerController.ZOOM_MAX))
            KeyEvent.KEYCODE_MINUS -> controller.changeZoom((controller.zoom - 0.1f).coerceAtLeast(PlayerController.ZOOM_MIN))
            KeyEvent.KEYCODE_ESCAPE -> controller.close()
            else -> return super.dispatchKeyEvent(event)
        }
        return true
    }
}
