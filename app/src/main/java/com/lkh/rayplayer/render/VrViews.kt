package com.lkh.rayplayer.render

import android.app.Presentation
import android.content.Context
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.Display
import android.view.WindowManager

/** GL view that owns one [VrRenderer]. Call [shutdown] before removing it. */
class VrSurfaceView(context: Context, external: Boolean, host: VrRenderer.Host) : GLSurfaceView(context) {
    val renderer = VrRenderer(external, host)

    init {
        setEGLContextClientVersion(2)
        setRenderer(renderer)
        // Head tracking needs a fresh picture on every refresh, with or without a new video frame.
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    fun shutdown() {
        renderer.releaseSurface()
    }

    override fun onDetachedFromWindow() {
        shutdown()
        super.onDetachedFromWindow()
    }
}

/** Full-screen video on the glasses' display. Bound to one Display: a 2D/3D switch needs a new one. */
class GlassesPresentation(context: Context, display: Display, private val host: VrRenderer.Host) :
    Presentation(context, display) {

    var view: VrSurfaceView? = null
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        view = VrSurfaceView(context, true, host).also { setContentView(it) }
    }

    override fun onStop() {
        view?.shutdown()
        super.onStop()
    }
}
