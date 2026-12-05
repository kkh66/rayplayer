package com.lkh.rayplayer.render

import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Surface
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.atomic.AtomicBoolean
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.tan

/**
 * Draws the video for one or two eyes. Every pixel is a ray: rotate it by the head pose, then look up
 * where it lands on a flat screen, a half sphere (180) or a full sphere (360).
 */
class VrRenderer(
    /** True on the glasses' display, false for the preview on the tablet. */
    private val external: Boolean,
    private val host: Host,
) : GLSurfaceView.Renderer {

    interface Host {
        val renderParams: RenderParams

        /** GL thread. Column-major 3x3 head rotation. */
        fun headMatrix(out: FloatArray)

        /** Main thread. A surface for the video decoder, or null when it went away. */
        fun onVideoSurface(renderer: VrRenderer, surface: Surface?)
    }

    private val main = Handler(Looper.getMainLooper())
    private val quad: FloatBuffer = floatBuffer(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f))
    private val subtitleUv: FloatBuffer = floatBuffer(floatArrayOf(0f, 1f, 1f, 1f, 0f, 0f, 1f, 0f))
    private val subtitleQuad: FloatBuffer = floatBuffer(FloatArray(8))
    private val head = FloatArray(9)
    private val identity = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)
    private val videoTransform = FloatArray(16).also { android.opengl.Matrix.setIdentityM(it, 0) }
    private val frameAvailable = AtomicBoolean()

    private var width = 1
    private var height = 1
    private var program = 0
    private var subtitleProgram = 0
    private var videoTexture = 0
    private var subtitleTexture = 0
    @Volatile private var surfaceTexture: SurfaceTexture? = null
    private var surface: Surface? = null

    // Subtitle handed over from the main thread; uploaded on the GL thread.
    private val subtitleLock = Any()
    private var pendingSubtitle: Bitmap? = null
    private var subtitleDirty = false
    private var subtitleAspect = 0f // 0 = nothing to show

    val stereoOutput: Boolean
        get() = (external && host.renderParams.glasses3d) || width.toFloat() / height >= 2.4f

    /** Text overlay for both eyes; null clears it. Any thread. */
    fun setSubtitle(bitmap: Bitmap?) {
        synchronized(subtitleLock) {
            pendingSubtitle = bitmap
            subtitleDirty = true
        }
    }

    /** Main thread, before the view goes away. The GL objects die with the context. */
    fun releaseSurface() {
        val s = surface ?: return
        host.onVideoSurface(this, null)
        surface = null
        s.release()
        surfaceTexture?.release()
        surfaceTexture = null
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        program = buildProgram(VERTEX, FRAGMENT)
        subtitleProgram = buildProgram(SUB_VERTEX, SUB_FRAGMENT)

        val ids = IntArray(2)
        GLES20.glGenTextures(2, ids, 0)
        videoTexture = ids[0]
        subtitleTexture = ids[1]
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, videoTexture)
        setLinearClamp(GLES11Ext.GL_TEXTURE_EXTERNAL_OES)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, subtitleTexture)
        setLinearClamp(GLES20.GL_TEXTURE_2D)
        synchronized(subtitleLock) { subtitleDirty = pendingSubtitle != null }
        subtitleAspect = 0f

        val texture = SurfaceTexture(videoTexture)
        texture.setOnFrameAvailableListener { frameAvailable.set(true) }
        val created = Surface(texture)
        main.post {
            // A lost GL context recreates everything: drop the old decoder surface first.
            releaseSurface()
            surfaceTexture = texture
            surface = created
            host.onVideoSurface(this, created)
        }
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        width = maxOf(1, w)
        height = maxOf(1, h)
        Log.i(TAG, "Surface ${width}x$height external=$external")
    }

    override fun onDrawFrame(gl: GL10?) {
        if (frameAvailable.getAndSet(false)) {
            // The texture was created on this thread with this context.
            runCatching {
                surfaceTextureForGl()?.let {
                    it.updateTexImage()
                    it.getTransformMatrix(videoTransform)
                }
            }
        }
        val p = host.renderParams
        val stereo = stereoOutput

        GLES20.glViewport(0, 0, width, height)
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        if (program == 0) return

        GLES20.glUseProgram(program)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, videoTexture)
        GLES20.glUniform1i(uniform(program, "uTexture"), 0)
        GLES20.glUniformMatrix4fv(uniform(program, "uVideoTransform"), 1, false, videoTransform, 0)

        val flat = p.format.projection == Projection.FLAT
        if (flat && p.headLocked) {
            GLES20.glUniformMatrix3fv(uniform(program, "uHead"), 1, false, identity, 0)
        } else {
            host.headMatrix(head)
            GLES20.glUniformMatrix3fv(uniform(program, "uHead"), 1, false, head, 0)
        }

        val eyeAspect = (if (stereo) width * 0.5f else width.toFloat()) / height
        val tanX = tan(Math.toRadians(EYE_FOV_DEGREES * 0.5)).toFloat() / p.zoom.coerceIn(0.2f, 8f)
        GLES20.glUniform2f(uniform(program, "uTanHalfFov"), tanX, tanX / eyeAspect)
        GLES20.glUniform2f(
            uniform(program, "uViewOffset"),
            Math.toRadians(p.yawDegrees.toDouble()).toFloat(),
            Math.toRadians(p.pitchDegrees.toDouble()).toFloat(),
        )
        val screenX = tan(Math.toRadians(p.screenDegrees.coerceIn(5f, 150f) * 0.5)).toFloat()
        GLES20.glUniform2f(uniform(program, "uScreenHalf"), screenX, screenX / p.displayAspect)
        GLES20.glUniform1f(uniform(program, "uConvergence"), Math.toRadians(p.convergenceDegrees.toDouble()).toFloat())
        GLES20.glUniform1i(uniform(program, "uStereoOut"), if (stereo) 1 else 0)
        GLES20.glUniform1i(uniform(program, "uProjection"), p.format.projection.ordinal)
        GLES20.glUniform1i(uniform(program, "uLayout"), p.format.layout.ordinal)
        GLES20.glUniform1f(uniform(program, "uSwap"), if (p.format.swapEyes) 1f else 0f)

        val aPosition = GLES20.glGetAttribLocation(program, "aPosition")
        quad.position(0)
        GLES20.glEnableVertexAttribArray(aPosition)
        GLES20.glVertexAttribPointer(aPosition, 2, GLES20.GL_FLOAT, false, 0, quad)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(aPosition)

        drawSubtitle(stereo)
    }

    // Written on the main thread, read here; a stale read only skips one frame.
    private fun surfaceTextureForGl(): SurfaceTexture? = surfaceTexture

    private fun drawSubtitle(stereo: Boolean) {
        synchronized(subtitleLock) {
            if (subtitleDirty) {
                subtitleDirty = false
                val bitmap = pendingSubtitle
                if (bitmap == null) {
                    subtitleAspect = 0f
                } else {
                    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, subtitleTexture)
                    GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
                    subtitleAspect = bitmap.width.toFloat() / bitmap.height
                }
            }
        }
        if (subtitleAspect <= 0f || subtitleProgram == 0) return

        GLES20.glUseProgram(subtitleProgram)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA) // bitmaps are premultiplied
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, subtitleTexture)
        GLES20.glUniform1i(uniform(subtitleProgram, "uTexture"), 0)

        val eyeWidth = if (stereo) width / 2 else width
        // Head-locked strip near the bottom of each eye, same place for both eyes.
        val halfW = 0.62f
        val h = 2f * halfW * (eyeWidth.toFloat() / height) / subtitleAspect
        val bottom = -0.92f
        subtitleQuad.position(0)
        subtitleQuad.put(floatArrayOf(-halfW, bottom, halfW, bottom, -halfW, bottom + h, halfW, bottom + h))
        subtitleQuad.position(0)
        subtitleUv.position(0)
        val aPosition = GLES20.glGetAttribLocation(subtitleProgram, "aPosition")
        val aUv = GLES20.glGetAttribLocation(subtitleProgram, "aUv")
        GLES20.glEnableVertexAttribArray(aPosition)
        GLES20.glEnableVertexAttribArray(aUv)
        GLES20.glVertexAttribPointer(aPosition, 2, GLES20.GL_FLOAT, false, 0, subtitleQuad)
        GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, 0, subtitleUv)
        for (eye in 0 until if (stereo) 2 else 1) {
            GLES20.glViewport(eye * eyeWidth, 0, eyeWidth, height)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        }
        GLES20.glDisableVertexAttribArray(aPosition)
        GLES20.glDisableVertexAttribArray(aUv)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private val uniformCache = HashMap<Long, Int>()
    private fun uniform(program: Int, name: String): Int =
        uniformCache.getOrPut(program.toLong() shl 32 or (name.hashCode().toLong() and 0xFFFFFFFFL)) {
            GLES20.glGetUniformLocation(program, name)
        }

    private fun setLinearClamp(target: Int) {
        GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
    }

    private fun buildProgram(vertex: String, fragment: String): Int {
        uniformCache.clear()
        val vs = compile(GLES20.GL_VERTEX_SHADER, vertex)
        val fs = compile(GLES20.GL_FRAGMENT_SHADER, fragment)
        if (vs == 0 || fs == 0) return 0
        val id = GLES20.glCreateProgram()
        GLES20.glAttachShader(id, vs)
        GLES20.glAttachShader(id, fs)
        GLES20.glLinkProgram(id)
        val status = IntArray(1)
        GLES20.glGetProgramiv(id, GLES20.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e(TAG, "Link failed: ${GLES20.glGetProgramInfoLog(id)}")
            return 0
        }
        return id
    }

    private fun compile(type: Int, source: String): Int {
        val id = GLES20.glCreateShader(type)
        GLES20.glShaderSource(id, source)
        GLES20.glCompileShader(id)
        val status = IntArray(1)
        GLES20.glGetShaderiv(id, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e(TAG, "Shader compile failed: ${GLES20.glGetShaderInfoLog(id)}")
            return 0
        }
        return id
    }

    private companion object {
        const val TAG = "VrRenderer"

        /** Horizontal field of view of one eye of the glasses at zoom 1. */
        const val EYE_FOV_DEGREES = 40.6

        fun floatBuffer(values: FloatArray): FloatBuffer =
            ByteBuffer.allocateDirect(values.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
                .apply { put(values); position(0) }

        const val VERTEX = """
attribute vec2 aPosition;
varying vec2 vUv;
void main() {
  vUv = aPosition * 0.5 + 0.5;
  gl_Position = vec4(aPosition, 0.0, 1.0);
}
"""

        // uProjection: 0 flat, 1 half sphere, 2 full sphere. uLayout: 0 mono, 1 left|right, 2 top(left eye)/bottom.
        const val FRAGMENT = """
#extension GL_OES_EGL_image_external : require
precision highp float;
uniform samplerExternalOES uTexture;
uniform mat3 uHead;
uniform mat4 uVideoTransform;
uniform vec2 uTanHalfFov;
uniform vec2 uViewOffset;
uniform vec2 uScreenHalf;
uniform float uConvergence;
uniform int uStereoOut;
uniform int uProjection;
uniform int uLayout;
uniform float uSwap;
varying vec2 vUv;
const float PI = 3.141592653589793;
const float HALF_PI = 1.5707963267948966;
void main() {
  float eye = 0.0;
  vec2 eyeUv = vUv;
  if (uStereoOut == 1) {
    eye = step(0.5, vUv.x);
    eyeUv.x = (vUv.x - eye * 0.5) * 2.0;
  }
  vec2 ndc = eyeUv * 2.0 - 1.0;
  vec3 dir = normalize(uHead * normalize(vec3(ndc * uTanHalfFov, -1.0)));
  float lon = atan(dir.x, -dir.z) + uViewOffset.x + (eye * 2.0 - 1.0) * uConvergence * float(uStereoOut);
  float lat = clamp(asin(clamp(dir.y, -1.0, 1.0)) + uViewOffset.y, -HALF_PI, HALF_PI);
  vec2 uv;
  if (uProjection == 0) {
    if (abs(lon) > 1.5) { gl_FragColor = vec4(0.0, 0.0, 0.0, 1.0); return; }
    uv = vec2(tan(lon) / uScreenHalf.x, tan(lat) / (cos(lon) * uScreenHalf.y)) * 0.5 + 0.5;
    if (uv.x < 0.0 || uv.x > 1.0 || uv.y < 0.0 || uv.y > 1.0) { gl_FragColor = vec4(0.0, 0.0, 0.0, 1.0); return; }
  } else if (uProjection == 1) {
    if (abs(lon) > HALF_PI) { gl_FragColor = vec4(0.0, 0.0, 0.0, 1.0); return; }
    uv = vec2(lon / PI + 0.5, lat / PI + 0.5);
  } else {
    lon = mod(lon + PI, 2.0 * PI) - PI;
    uv = vec2(lon / (2.0 * PI) + 0.5, lat / PI + 0.5);
  }
  float srcEye = abs(eye - uSwap);
  if (uLayout == 1) {
    uv.x = (uv.x + srcEye) * 0.5;
  } else if (uLayout == 2) {
    uv.y = (uv.y + 1.0 - srcEye) * 0.5;
  }
  gl_FragColor = texture2D(uTexture, (uVideoTransform * vec4(uv, 0.0, 1.0)).xy);
}
"""

        const val SUB_VERTEX = """
attribute vec2 aPosition;
attribute vec2 aUv;
varying vec2 vUv;
void main() {
  vUv = aUv;
  gl_Position = vec4(aPosition, 0.0, 1.0);
}
"""

        const val SUB_FRAGMENT = """
precision mediump float;
uniform sampler2D uTexture;
varying vec2 vUv;
void main() {
  gl_FragColor = texture2D(uTexture, vUv);
}
"""
    }
}
