package com.lkh.rayplayer.tracking

import kotlin.math.sqrt

/**
 * Head orientation from the glasses' IMU, fused by VQF (native).
 * Frame: X right, Y up, Z back. Fed from the USB thread, read from the GL thread.
 */
class HeadTracker : AutoCloseable {
    private var handle = nativeCreate()
    private val fused = DoubleArray(4)

    // orientation and the "looking straight ahead" correction, both as w x y z
    private val o = floatArrayOf(1f, 0f, 0f, 0f)
    private val c = floatArrayOf(1f, 0f, 0f, 0f)
    private var initialized = false

    /** Called for every USB sample. gyro in rad/s, accel in g. */
    @Synchronized
    fun update(timestampNs: Long, gyro: FloatArray, accel: FloatArray) {
        if (handle == 0L) return
        nativeUpdate(handle, timestampNs, gyro[0], gyro[1], gyro[2], accel[0], accel[1], accel[2], fused)
        val w = fused[0].toFloat()
        val x = fused[1].toFloat()
        val y = fused[2].toFloat()
        val z = fused[3].toFloat()
        val len = sqrt(w * w + x * x + y * y + z * z)
        if (!len.isFinite() || len < 1e-6f) return
        o[0] = w / len; o[1] = x / len; o[2] = y / len; o[3] = z / len
        if (!initialized) {
            initialized = true
            recenter()
        }
    }

    /** Makes the current head direction the centre of the picture. */
    @Synchronized
    fun recenter() {
        c[0] = o[0]; c[1] = -o[1]; c[2] = -o[2]; c[3] = -o[3]
    }

    /** A new USB connection starts a new sensor timeline. */
    @Synchronized
    fun reset() {
        if (handle != 0L) nativeDestroy(handle)
        handle = nativeCreate()
        o[0] = 1f; o[1] = 0f; o[2] = 0f; o[3] = 0f
        c[0] = 1f; c[1] = 0f; c[2] = 0f; c[3] = 0f
        initialized = false
    }

    /** Column-major 3x3 rotation (head -> world), identity until the first sample. */
    @Synchronized
    fun rotationMatrix(out: FloatArray) {
        // q = c * o
        val w = c[0] * o[0] - c[1] * o[1] - c[2] * o[2] - c[3] * o[3]
        val x = c[0] * o[1] + c[1] * o[0] + c[2] * o[3] - c[3] * o[2]
        val y = c[0] * o[2] - c[1] * o[3] + c[2] * o[0] + c[3] * o[1]
        val z = c[0] * o[3] + c[1] * o[2] - c[2] * o[1] + c[3] * o[0]
        out[0] = 1f - 2f * (y * y + z * z)
        out[1] = 2f * (x * y + w * z)
        out[2] = 2f * (x * z - w * y)
        out[3] = 2f * (x * y - w * z)
        out[4] = 1f - 2f * (x * x + z * z)
        out[5] = 2f * (y * z + w * x)
        out[6] = 2f * (x * z + w * y)
        out[7] = 2f * (y * z - w * x)
        out[8] = 1f - 2f * (x * x + y * y)
    }

    @Synchronized
    override fun close() {
        if (handle != 0L) nativeDestroy(handle)
        handle = 0L
    }

    private external fun nativeCreate(): Long
    private external fun nativeDestroy(handle: Long)
    private external fun nativeUpdate(
        handle: Long, timestampNs: Long,
        gx: Float, gy: Float, gz: Float, ax: Float, ay: Float, az: Float,
        output: DoubleArray,
    )

    private companion object {
        init {
            System.loadLibrary("rayplayer_tracking")
        }
    }
}
