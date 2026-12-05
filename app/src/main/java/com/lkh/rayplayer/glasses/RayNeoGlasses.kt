package com.lkh.rayplayer.glasses

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * RayNeo Air series over USB HID (1BBB:AF50): IMU stream, key notifications, 2D/3D switch.
 *
 * Protocol (verncat RayNeoSDK, checked on an Air 4 Pro):
 * - 64-byte reports, no report ID. OUT `66 <cmd> <value>` on the interrupt OUT endpoint.
 * - IN `99 65`: accel f32[3] @4 (m/s²), gyro f32[3] @16 (deg/s), tick u32 @40 (0.1 ms).
 * - IN `99 C8`: value @8. A key press and the ack of a command we sent look the same.
 *   value 0 is a status frame (answer to command 0x00, also pushed after a 2D/3D switch):
 *   fps @40, luminance @41, volume @42, side-by-side @43, max luminance @60, max volume @61.
 *
 * Never send 0x66, 0x1D, 0x1F, 0x0D, 0x67, 0xCB: they reboot to the bootloader or overwrite saved panel parameters.
 */
class RayNeoGlasses(private val context: Context, private val listener: Listener) {

    interface Listener {
        /** USB reader thread, every sample. gyro rad/s, accel g, frame X right / Y up / Z back. */
        fun onImu(timestampNs: Long, gyro: FloatArray, accel: FloatArray)

        /** Main thread. */
        fun onStatus(connected: Boolean, text: String)

        /** Main thread. Key code as sent by the glasses: 0x52 +, 0x51 -, 0x09 brightness, 0x49/0x59 menu (2D/3D). */
        fun onKey(code: Int)

        /** Main thread. What the glasses report about themselves. */
        fun onInfo(info: Info)
    }

    data class Info(
        val volume: Int, val maxVolume: Int,
        val luminance: Int, val maxLuminance: Int,
        val sideBySide: Int, val fps: Int,
    )

    private val usb = context.getSystemService(Context.USB_SERVICE) as UsbManager
    private val main = Handler(Looper.getMainLooper())
    private var reader: Reader? = null
    private var registered = false

    val connected: Boolean get() = reader != null

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, intent: Intent) {
            when (intent.action) {
                ACTION_PERMISSION, UsbManager.ACTION_USB_DEVICE_ATTACHED -> connect()
                UsbManager.ACTION_USB_DEVICE_DETACHED -> if (findDevice() == null) close("眼镜已拔出")
            }
        }
    }

    /** Safe to call repeatedly: asks for USB permission when needed, then opens the glasses. */
    fun connect() {
        if (!registered) {
            registered = true
            val filter = IntentFilter(ACTION_PERMISSION).apply {
                addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
                addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
            }
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        }
        if (reader != null) return
        val device = findDevice()
        if (device == null) {
            listener.onStatus(false, "未检测到眼镜")
            return
        }
        if (!usb.hasPermission(device)) {
            listener.onStatus(false, "等待 USB 授权")
            val intent = Intent(ACTION_PERMISSION).setPackage(context.packageName)
            usb.requestPermission(
                device,
                PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_MUTABLE),
            )
            return
        }
        open(device)
    }

    fun close(reason: String = "眼镜未连接") {
        val r = reader ?: return
        reader = null
        r.shutdown()
        listener.onStatus(false, reason)
    }

    fun destroy() {
        close()
        if (registered) {
            registered = false
            context.unregisterReceiver(receiver)
        }
    }

    /** 3D = the glasses split an SBS frame per eye, but stop handling their own keys and menu. */
    fun setDisplay3d(enabled: Boolean) {
        reader?.want3d = enabled
    }

    /** Glasses' own brightness, one step. The status that follows shows whether it took effect. */
    fun stepLuminance(up: Boolean) {
        command(if (up) CMD_LUMA_UP else CMD_LUMA_DOWN)
        requestInfo()
    }

    /** Glasses' own speaker volume, absolute. Set, not up/down: the acks of 0x51/0x52 look like key presses. */
    fun setVolume(level: Int) {
        command(CMD_VOLUME_SET, level)
        requestInfo()
    }

    /** Answer arrives through [Listener.onInfo]. */
    fun requestInfo() = command(CMD_INFO)

    private fun command(cmd: Int, value: Int = 0) {
        reader?.commands?.add((cmd shl 8) or (value and 0xFF))
    }

    private fun findDevice(): UsbDevice? =
        usb.deviceList.values.firstOrNull { it.vendorId == VENDOR_ID && it.productId == PRODUCT_ID }

    private fun open(device: UsbDevice) {
        // The IMU lives on the interface that has both an IN and an OUT endpoint (HID preferred).
        var intf: UsbInterface? = null
        var epIn: UsbEndpoint? = null
        var epOut: UsbEndpoint? = null
        for (i in 0 until device.interfaceCount) {
            val candidate = device.getInterface(i)
            var inEp: UsbEndpoint? = null
            var outEp: UsbEndpoint? = null
            for (j in 0 until candidate.endpointCount) {
                val ep = candidate.getEndpoint(j)
                if (ep.direction == UsbConstants.USB_DIR_IN) {
                    if (inEp == null) inEp = ep
                } else if (outEp == null) {
                    outEp = ep
                }
            }
            if (inEp != null && outEp != null &&
                (intf == null || candidate.interfaceClass == UsbConstants.USB_CLASS_HID)
            ) {
                intf = candidate; epIn = inEp; epOut = outEp
            }
        }
        if (intf == null || epIn == null || epOut == null) {
            listener.onStatus(false, "找不到眼镜的 IMU 接口")
            return
        }
        val connection = usb.openDevice(device)
        if (connection == null) {
            listener.onStatus(false, "打不开眼镜（先关掉其它眼镜 App）")
            return
        }
        if (!connection.claimInterface(intf, true)) {
            connection.close()
            listener.onStatus(false, "接口被占用（先关掉其它眼镜 App）")
            return
        }
        Log.i(TAG, "Opened RayNeo: interface=${intf.id} in=0x${epIn.address.toString(16)} out=0x${epOut.address.toString(16)}")
        listener.onStatus(true, "眼镜已连接，等待传感器")
        reader = Reader(connection, intf, epIn, epOut).also { it.start() }
    }

    private inner class Reader(
        private val connection: UsbDeviceConnection,
        private val intf: UsbInterface,
        private val epIn: UsbEndpoint,
        private val epOut: UsbEndpoint,
    ) : Thread("rayneo-imu") {
        @Volatile var want3d = false
        val commands = ConcurrentLinkedQueue<Int>() // cmd shl 8 or value

        @Volatile private var quit = false
        private var in3d = false
        private var receiving = false
        private val rx = ByteArray(REPORT_LEN)
        private val gyro = FloatArray(3)
        private val accel = FloatArray(3)
        private var accelScale = 0f // 0 = not detected yet; 1/g for m/s², 1 for g
        private var lastTick = 0
        private var hasTick = false
        private var uptimeNs = 0L

        fun shutdown() {
            quit = true
            if (Thread.currentThread() !== this) join(1500)
        }

        override fun run() {
            // HID SET_IDLE(0): some firmware needs it before it streams.
            connection.controlTransfer(0x21, 0x0A, 0, intf.id, null, 0, 300)
            send(CMD_SENSOR_ON)
            var lastEnableMs = SystemClock.elapsedRealtime()
            var hardErrors = 0
            var lost = false

            while (!quit) {
                val start = SystemClock.elapsedRealtime()
                val n = connection.bulkTransfer(epIn, rx, rx.size, READ_TIMEOUT_MS)
                if (quit) break
                if (n < 0) {
                    val now = SystemClock.elapsedRealtime()
                    if (now - start < SLOW_READ_MS) {
                        // Immediate failures mean a stall or a lost device, not a quiet sensor.
                        if (++hardErrors > 8) {
                            lost = true
                            break
                        }
                    } else if (now - lastEnableMs > ENABLE_RETRY_MS) {
                        lastEnableMs = now
                        send(CMD_SENSOR_ON)
                    }
                    continue
                }
                hardErrors = 0
                if (!receiving) {
                    receiving = true
                    main.post { listener.onStatus(true, "眼镜已连接") }
                    commands.add(CMD_INFO shl 8)
                    commands.add(CMD_GET_FOV shl 8) // answer is only logged for now
                }
                // All writes stay on this thread.
                if (want3d != in3d) {
                    in3d = want3d
                    Log.i(TAG, "Display mode -> ${if (in3d) "3D" else "2D"}")
                    send(if (in3d) CMD_DISPLAY_3D else CMD_DISPLAY_2D)
                }
                while (true) {
                    val c = commands.poll() ?: break
                    send((c shr 8).toByte(), c and 0xFF)
                }
                parse(n)
            }

            if (!lost) {
                if (in3d) send(CMD_DISPLAY_2D)
                send(CMD_SENSOR_OFF)
            }
            connection.releaseInterface(intf)
            connection.close()
            Log.i(TAG, "Reader stopped, lost=$lost")
            if (lost) main.post { if (reader === this) close("眼镜连接中断，请重新插拔") }
        }

        private fun send(cmd: Byte, value: Int = 0) {
            val buf = ByteArray(REPORT_LEN)
            buf[0] = 0x66
            buf[1] = cmd
            buf[2] = value.toByte()
            val written = connection.bulkTransfer(epOut, buf, buf.size, 300)
            Log.d(TAG, "Command 0x%02X value=%d -> %d".format(cmd, value, written))
        }

        private fun parse(n: Int) {
            if (n < 9 || (rx[0].toInt() and 0xFF) != 0x99) return
            when (rx[1].toInt() and 0xFF) {
                0xC8 -> {
                    val value = rx[8].toInt() and 0xFF
                    if (value == 0) {
                        if (n >= 62) parseInfo()
                        return
                    }
                    Log.i(TAG, "Notify value=0x%02X data=%s".format(
                        value, (9..20).joinToString(" ") { "%02X".format(rx[it]) }))
                    // Report only; never answer a key with a command (the ack looks like another key press).
                    if (value in KEY_CODES) main.post { listener.onKey(value) }
                }
                0x65 -> if (n >= 44) parseImu()
            }
        }

        private fun parseInfo() {
            fun b(o: Int) = rx[o].toInt() and 0xFF
            val info = Info(
                volume = b(42), maxVolume = b(61),
                luminance = b(41), maxLuminance = b(60),
                sideBySide = b(43), fps = b(40),
            )
            Log.i(TAG, "Status $info")
            // Layout taken from the SDK for other models; drop frames that cannot be a status.
            if (info.maxVolume == 0 || info.volume > info.maxVolume || info.luminance > info.maxLuminance) return
            main.post { listener.onInfo(info) }
        }

        private fun parseImu() {
            val ax = f32(4); val ay = f32(8); val az = f32(12)
            val tick = u32(40)
            var periodNs = DEFAULT_PERIOD_NS
            if (hasTick) {
                val delta = tick - lastTick
                if (delta in 1..499) periodNs = delta * TICK_NS
            }
            lastTick = tick
            hasTick = true
            uptimeNs += periodNs

            if (accelScale == 0f) {
                val magnitude = sqrt(ax * ax + ay * ay + az * az)
                if (!(magnitude > 0.2f)) return // wait for a usable gravity sample
                accelScale = if (magnitude > 4f) 1f / STANDARD_GRAVITY else 1f
                Log.i(TAG, "Accel units: ${if (accelScale == 1f) "g" else "m/s^2"} (|a|=${(magnitude * 100).roundToInt() / 100f})")
            }
            // The sensor frame already matches the app frame (X right, Y up, Z back):
            // worn level gives +Y ~ 1 g, looking down at the feet gives +Z.
            accel[0] = ax * accelScale; accel[1] = ay * accelScale; accel[2] = az * accelScale
            gyro[0] = f32(16) * DEG_TO_RAD; gyro[1] = f32(20) * DEG_TO_RAD; gyro[2] = f32(24) * DEG_TO_RAD
            listener.onImu(uptimeNs, gyro, accel)
        }

        private fun u32(o: Int): Int =
            (rx[o].toInt() and 0xFF) or ((rx[o + 1].toInt() and 0xFF) shl 8) or
                ((rx[o + 2].toInt() and 0xFF) shl 16) or ((rx[o + 3].toInt() and 0xFF) shl 24)

        private fun f32(o: Int): Float = Float.fromBits(u32(o))
    }

    private companion object {
        const val TAG = "RayNeoGlasses"
        const val ACTION_PERMISSION = "com.lkh.rayplayer.USB_PERMISSION"
        const val VENDOR_ID = 0x1BBB
        const val PRODUCT_ID = 0xAF50
        const val REPORT_LEN = 64
        const val READ_TIMEOUT_MS = 300
        const val SLOW_READ_MS = 180
        const val ENABLE_RETRY_MS = 1200L
        const val CMD_INFO = 0x00
        const val CMD_GET_FOV = 0x23
        const val CMD_VOLUME_SET = 0x50
        const val CMD_SENSOR_ON: Byte = 0x01
        const val CMD_SENSOR_OFF: Byte = 0x02
        const val CMD_DISPLAY_3D: Byte = 0x06
        const val CMD_DISPLAY_2D: Byte = 0x07
        const val CMD_LUMA_UP = 0x55
        const val CMD_LUMA_DOWN = 0x56
        val KEY_CODES = setOf(0x09, 0x49, 0x51, 0x52, 0x59)
        const val TICK_NS = 100_000L
        const val DEFAULT_PERIOD_NS = 2_170_000L // ~460 Hz
        const val STANDARD_GRAVITY = 9.80665f
        const val DEG_TO_RAD = 0.017453292f
    }
}
