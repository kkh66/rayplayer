package com.lkh.rayplayer.render

/** How the picture wraps around the viewer. */
enum class Projection(val label: String) {
    FLAT("平面"), VR180("180"), VR360("360")
}

/** How the two eyes are packed into one frame. Independent of the projection. */
enum class Layout(val label: String) {
    MONO("单眼"), SBS("左右"), TB("上下")
}

data class VideoFormat(
    val projection: Projection = Projection.FLAT,
    val layout: Layout = Layout.MONO,
    val swapEyes: Boolean = false,
) {
    val stereo: Boolean get() = layout != Layout.MONO
    val label: String get() = if (projection == Projection.FLAT && !stereo) "2D" else "${projection.label} ${layout.label}"

    fun encode(): String = "${projection.name}|${layout.name}|$swapEyes"

    companion object {
        fun decode(s: String): VideoFormat? = runCatching {
            val p = s.split('|')
            VideoFormat(Projection.valueOf(p[0]), Layout.valueOf(p[1]), p[2].toBoolean())
        }.getOrNull()

        private val TOKEN_SPLIT = Regex("[^a-z0-9]+")

        /**
         * Best guess from the file name, then from the frame shape. width/height may be 0 (unknown).
         * Name tags win: `180`/`vr180`, `360`, `sbs`/`lr`/`hsbs`/`3dh`, `tb`/`ou`/`htb`/`3dv`, `mono`.
         */
        fun guess(name: String, width: Int, height: Int): VideoFormat {
            val tokens = name.lowercase().split(TOKEN_SPLIT).toSet()
            fun has(vararg t: String) = t.any { it in tokens }

            var projection = when {
                has("360", "vr360") -> Projection.VR360
                has("180", "vr180", "180x180", "fisheye", "vr") -> Projection.VR180
                else -> null
            }
            var layout = when {
                has("mono") -> Layout.MONO
                has("tb", "ou", "htb", "hou", "3dv", "overunder", "topbottom") -> Layout.TB
                has("sbs", "lr", "hsbs", "3dh", "fsbs", "rl") -> Layout.SBS
                else -> null
            }
            val swap = has("rl")

            val aspect = if (width > 0 && height > 0) width.toFloat() / height else 0f
            if (aspect > 0f) {
                when {
                    // square frame: two 2:1 panoramas stacked
                    aspect in 0.9f..1.1f -> {
                        projection = projection ?: Projection.VR360
                        layout = layout ?: Layout.TB
                    }
                    // 2:1: two square halves (VR180) or one mono panorama
                    aspect in 1.9f..2.1f -> {
                        projection = projection ?: Projection.VR180
                        layout = layout ?: if (projection == Projection.VR360) Layout.MONO else Layout.SBS
                    }
                    // 32:9 and wider: full-width side-by-side movie
                    aspect >= 3.2f -> {
                        projection = projection ?: Projection.FLAT
                        layout = layout ?: Layout.SBS
                    }
                }
            }
            val p = projection ?: Projection.FLAT
            val l = layout ?: when (p) {
                Projection.VR180 -> Layout.SBS
                else -> Layout.MONO
            }
            return VideoFormat(p, l, swap)
        }
    }
}

/** Everything the renderer needs for one frame. Replaced as a whole, read by the GL thread. */
data class RenderParams(
    val format: VideoFormat = VideoFormat(),
    /** Frame size of the video as decoded (both eyes together). */
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    /** The glasses are in hardware 3D: draw left|right side by side whatever size Android reports. */
    val glasses3d: Boolean = false,
    val zoom: Float = 1f,
    /** Flat video: angular width of the virtual screen, degrees. */
    val screenDegrees: Float = 40f,
    /** Flat video: screen follows the head instead of staying put in the room. */
    val headLocked: Boolean = false,
    /** Per-eye horizontal shift, degrees. Moves the whole scene nearer or farther. */
    val convergenceDegrees: Float = 0f,
    val yawDegrees: Float = 0f,
    val pitchDegrees: Float = 0f,
) {
    /** Width/height of what one eye should see on a flat screen. */
    val displayAspect: Float
        get() {
            if (videoWidth <= 0 || videoHeight <= 0) return 16f / 9f
            val a = videoWidth.toFloat() / videoHeight
            return when (format.layout) {
                Layout.MONO -> a
                // full-width SBS carries two complete pictures; half-width SBS is squeezed
                Layout.SBS -> if (a > 2.4f) a / 2f else a
                Layout.TB -> if (a < 1.2f) a * 2f else a
            }
        }
}
