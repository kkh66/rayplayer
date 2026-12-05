package com.lkh.rayplayer.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Cohesive 24x24 rounded-stroke vector icon set built with zero extra library dependencies.
 * Every icon uses a uniform 1.85dp stroke width (except filled transport controls Play / Pause).
 */
object RayIcons {
    private fun strokeIcon(
        name: String,
        strokeWidth: Float = 1.85f,
        block: PathBuilder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.White),
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block,
        )
    }.build()

    private fun filledIcon(
        name: String,
        block: PathBuilder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = SolidColor(Color.White),
            pathFillType = PathFillType.NonZero,
            pathBuilder = block,
        )
    }.build()

    val Search: ImageVector by lazy {
        strokeIcon("Search") {
            // circle centered at (11, 11) r=6.5
            moveTo(17.5f, 11f)
            arcTo(6.5f, 6.5f, 0f, true, true, 4.5f, 11f)
            arcTo(6.5f, 6.5f, 0f, true, true, 17.5f, 11f)
            close()
            moveTo(16f, 16f)
            lineTo(20.5f, 20.5f)
        }
    }

    val Close: ImageVector by lazy {
        strokeIcon("Close") {
            moveTo(6.5f, 6.5f)
            lineTo(17.5f, 17.5f)
            moveTo(17.5f, 6.5f)
            lineTo(6.5f, 17.5f)
        }
    }

    val ArrowBack: ImageVector by lazy {
        strokeIcon("ArrowBack") {
            moveTo(19f, 12f)
            lineTo(5f, 12f)
            moveTo(11.5f, 5.5f)
            lineTo(5f, 12f)
            lineTo(11.5f, 18.5f)
        }
    }

    val Refresh: ImageVector by lazy {
        strokeIcon("Refresh") {
            moveTo(19.5f, 12f)
            arcTo(7.5f, 7.5f, 0f, true, true, 17.3f, 6.7f)
            moveTo(17.3f, 3.7f)
            lineTo(17.3f, 6.7f)
            lineTo(14.3f, 6.7f)
        }
    }

    val Sort: ImageVector by lazy {
        strokeIcon("Sort") {
            moveTo(4f, 7f)
            lineTo(20f, 7f)
            moveTo(7f, 12f)
            lineTo(17f, 12f)
            moveTo(10f, 17f)
            lineTo(14f, 17f)
        }
    }

    val FolderOpen: ImageVector by lazy {
        strokeIcon("FolderOpen") {
            moveTo(3.5f, 7f)
            arcTo(2f, 2f, 0f, false, true, 5.5f, 5f)
            lineTo(9.5f, 5f)
            lineTo(11.5f, 7.5f)
            lineTo(18.5f, 7.5f)
            arcTo(2f, 2f, 0f, false, true, 20.5f, 9.5f)
            lineTo(20.5f, 17f)
            arcTo(2f, 2f, 0f, false, true, 18.5f, 19f)
            lineTo(5.5f, 19f)
            arcTo(2f, 2f, 0f, false, true, 3.5f, 17f)
            close()
        }
    }

    val Link: ImageVector by lazy {
        strokeIcon("Link") {
            moveTo(12f, 7f)
            lineTo(13.53f, 5.53f)
            arcTo(3.5f, 3.5f, 0f, false, true, 18.47f, 10.47f)
            lineTo(15.5f, 13.45f)
            moveTo(12f, 17f)
            lineTo(10.47f, 18.47f)
            arcTo(3.5f, 3.5f, 0f, false, true, 5.53f, 13.53f)
            lineTo(8.5f, 10.55f)
            moveTo(9.5f, 14.5f)
            lineTo(14.5f, 9.5f)
        }
    }

    val GridView: ImageVector by lazy {
        strokeIcon("GridView") {
            // 4 rounded squares
            moveTo(4f, 5.5f); arcTo(1.5f, 1.5f, 0f, false, true, 5.5f, 4f); lineTo(9f, 4f)
            arcTo(1.5f, 1.5f, 0f, false, true, 10.5f, 5.5f); lineTo(10.5f, 9f)
            arcTo(1.5f, 1.5f, 0f, false, true, 9f, 10.5f); lineTo(5.5f, 10.5f)
            arcTo(1.5f, 1.5f, 0f, false, true, 4f, 9f); close()

            moveTo(13.5f, 5.5f); arcTo(1.5f, 1.5f, 0f, false, true, 15f, 4f); lineTo(18.5f, 4f)
            arcTo(1.5f, 1.5f, 0f, false, true, 20f, 5.5f); lineTo(20f, 9f)
            arcTo(1.5f, 1.5f, 0f, false, true, 18.5f, 10.5f); lineTo(15f, 10.5f)
            arcTo(1.5f, 1.5f, 0f, false, true, 13.5f, 9f); close()

            moveTo(4f, 15f); arcTo(1.5f, 1.5f, 0f, false, true, 5.5f, 13.5f); lineTo(9f, 13.5f)
            arcTo(1.5f, 1.5f, 0f, false, true, 10.5f, 15f); lineTo(10.5f, 18.5f)
            arcTo(1.5f, 1.5f, 0f, false, true, 9f, 20f); lineTo(5.5f, 20f)
            arcTo(1.5f, 1.5f, 0f, false, true, 4f, 18.5f); close()

            moveTo(13.5f, 15f); arcTo(1.5f, 1.5f, 0f, false, true, 15f, 13.5f); lineTo(18.5f, 13.5f)
            arcTo(1.5f, 1.5f, 0f, false, true, 20f, 15f); lineTo(20f, 18.5f)
            arcTo(1.5f, 1.5f, 0f, false, true, 18.5f, 20f); lineTo(15f, 20f)
            arcTo(1.5f, 1.5f, 0f, false, true, 13.5f, 18.5f); close()
        }
    }

    val ListView: ImageVector by lazy {
        strokeIcon("ListView") {
            moveTo(8.5f, 6.5f); lineTo(20f, 6.5f)
            moveTo(8.5f, 12f); lineTo(20f, 12f)
            moveTo(8.5f, 17.5f); lineTo(20f, 17.5f)
            moveTo(4f, 6.5f); lineTo(4.5f, 6.5f)
            moveTo(4f, 12f); lineTo(4.5f, 12f)
            moveTo(4f, 17.5f); lineTo(4.5f, 17.5f)
        }
    }

    val Glasses: ImageVector by lazy {
        strokeIcon("Glasses") {
            // Sleek AR visor / glasses silhouette
            moveTo(2.5f, 10.5f)
            arcTo(2.5f, 2.5f, 0f, false, true, 5f, 8f)
            lineTo(19f, 8f)
            arcTo(2.5f, 2.5f, 0f, false, true, 21.5f, 10.5f)
            lineTo(21.5f, 14f)
            arcTo(3f, 3f, 0f, false, true, 18.5f, 17f)
            lineTo(15.2f, 17f)
            arcTo(2f, 2f, 0f, false, true, 13.4f, 15.8f)
            lineTo(12.6f, 14.3f)
            arcTo(0.7f, 0.7f, 0f, false, false, 11.4f, 14.3f)
            lineTo(10.6f, 15.8f)
            arcTo(2f, 2f, 0f, false, true, 8.8f, 17f)
            lineTo(5.5f, 17f)
            arcTo(3f, 3f, 0f, false, true, 2.5f, 14f)
            close()
        }
    }

    val Play: ImageVector by lazy {
        filledIcon("Play") {
            moveTo(7.8f, 5.2f)
            curveTo(6.9f, 4.65f, 5.8f, 5.3f, 5.8f, 6.35f)
            lineTo(5.8f, 17.65f)
            curveTo(5.8f, 18.7f, 6.9f, 19.35f, 7.8f, 18.8f)
            lineTo(18.1f, 13.15f)
            curveTo(19.0f, 12.63f, 19.0f, 11.37f, 18.1f, 10.85f)
            close()
        }
    }

    val Pause: ImageVector by lazy {
        filledIcon("Pause") {
            // Left bar
            moveTo(6.5f, 5f)
            lineTo(9.5f, 5f)
            arcTo(1.2f, 1.2f, 0f, false, true, 10.7f, 6.2f)
            lineTo(10.7f, 17.8f)
            arcTo(1.2f, 1.2f, 0f, false, true, 9.5f, 19f)
            lineTo(6.5f, 19f)
            arcTo(1.2f, 1.2f, 0f, false, true, 5.3f, 17.8f)
            lineTo(5.3f, 6.2f)
            arcTo(1.2f, 1.2f, 0f, false, true, 6.5f, 5f)
            close()
            // Right bar
            moveTo(14.5f, 5f)
            lineTo(17.5f, 5f)
            arcTo(1.2f, 1.2f, 0f, false, true, 18.7f, 6.2f)
            lineTo(18.7f, 17.8f)
            arcTo(1.2f, 1.2f, 0f, false, true, 17.5f, 19f)
            lineTo(14.5f, 19f)
            arcTo(1.2f, 1.2f, 0f, false, true, 13.3f, 17.8f)
            lineTo(13.3f, 6.2f)
            arcTo(1.2f, 1.2f, 0f, false, true, 14.5f, 5f)
            close()
        }
    }

    val SeekBack: ImageVector by lazy {
        strokeIcon("SeekBack") {
            moveTo(11f, 7.5f)
            lineTo(5.5f, 12f)
            lineTo(11f, 16.5f)
            moveTo(18f, 7.5f)
            lineTo(12.5f, 12f)
            lineTo(18f, 16.5f)
        }
    }

    val SeekForward: ImageVector by lazy {
        strokeIcon("SeekForward") {
            moveTo(6f, 7.5f)
            lineTo(11.5f, 12f)
            lineTo(6f, 16.5f)
            moveTo(13f, 7.5f)
            lineTo(18.5f, 12f)
            lineTo(13f, 16.5f)
        }
    }

    val Recenter: ImageVector by lazy {
        strokeIcon("Recenter") {
            // Crosshair target
            moveTo(17.5f, 12f)
            arcTo(5.5f, 5.5f, 0f, true, true, 6.5f, 12f)
            arcTo(5.5f, 5.5f, 0f, true, true, 17.5f, 12f)
            close()
            moveTo(12f, 3f); lineTo(12f, 6.5f)
            moveTo(12f, 17.5f); lineTo(12f, 21f)
            moveTo(3f, 12f); lineTo(6.5f, 12f)
            moveTo(17.5f, 12f); lineTo(21f, 12f)
            moveTo(12f, 11.7f); lineTo(12f, 12.3f)
        }
    }

    val VolumeUp: ImageVector by lazy {
        strokeIcon("VolumeUp") {
            moveTo(4f, 9.5f)
            lineTo(7.5f, 9.5f)
            lineTo(12f, 5.5f)
            lineTo(12f, 18.5f)
            lineTo(7.5f, 14.5f)
            lineTo(4f, 14.5f)
            close()
            moveTo(15.5f, 9f)
            arcTo(4.2f, 4.2f, 0f, false, true, 15.5f, 15f)
            moveTo(18.2f, 6.5f)
            arcTo(7.5f, 7.5f, 0f, false, true, 18.2f, 17.5f)
        }
    }

    val VolumeOff: ImageVector by lazy {
        strokeIcon("VolumeOff") {
            moveTo(4f, 9.5f)
            lineTo(7.5f, 9.5f)
            lineTo(12f, 5.5f)
            lineTo(12f, 18.5f)
            lineTo(7.5f, 14.5f)
            lineTo(4f, 14.5f)
            close()
            moveTo(16f, 9.5f); lineTo(20.5f, 14.5f)
            moveTo(20.5f, 9.5f); lineTo(16f, 14.5f)
        }
    }

    val Sun: ImageVector by lazy {
        strokeIcon("Sun") {
            moveTo(15.5f, 12f)
            arcTo(3.5f, 3.5f, 0f, true, true, 8.5f, 12f)
            arcTo(3.5f, 3.5f, 0f, true, true, 15.5f, 12f)
            close()
            moveTo(12f, 3f); lineTo(12f, 5f)
            moveTo(12f, 19f); lineTo(12f, 21f)
            moveTo(3f, 12f); lineTo(5f, 12f)
            moveTo(19f, 12f); lineTo(21f, 12f)
            moveTo(5.6f, 5.6f); lineTo(7.1f, 7.1f)
            moveTo(16.9f, 16.9f); lineTo(18.4f, 18.4f)
            moveTo(18.4f, 5.6f); lineTo(16.9f, 7.1f)
            moveTo(7.1f, 16.9f); lineTo(5.6f, 18.4f)
        }
    }

    val ProjectionCube: ImageVector by lazy {
        strokeIcon("ProjectionCube") {
            // Sphere / meridian icon for spatial projection
            moveTo(20.5f, 12f)
            arcTo(8.5f, 8.5f, 0f, true, true, 3.5f, 12f)
            arcTo(8.5f, 8.5f, 0f, true, true, 20.5f, 12f)
            close()
            moveTo(3.5f, 12f); lineTo(20.5f, 12f)
            moveTo(12f, 3.5f)
            curveTo(14.8f, 6.2f, 14.8f, 17.8f, 12f, 20.5f)
            moveTo(12f, 3.5f)
            curveTo(9.2f, 6.2f, 9.2f, 17.8f, 12f, 20.5f)
        }
    }

    val Eye: ImageVector by lazy {
        strokeIcon("Eye") {
            moveTo(2.5f, 12f)
            curveTo(5f, 7.2f, 8.4f, 5.5f, 12f, 5.5f)
            curveTo(15.6f, 5.5f, 19f, 7.2f, 21.5f, 12f)
            curveTo(19f, 16.8f, 15.6f, 18.5f, 12f, 18.5f)
            curveTo(8.4f, 18.5f, 5f, 16.8f, 2.5f, 12f)
            close()
            moveTo(14.8f, 12f)
            arcTo(2.8f, 2.8f, 0f, true, true, 9.2f, 12f)
            arcTo(2.8f, 2.8f, 0f, true, true, 14.8f, 12f)
            close()
        }
    }

    val Speed: ImageVector by lazy {
        strokeIcon("Speed") {
            moveTo(4.2f, 16.5f)
            arcTo(8.5f, 8.5f, 0f, true, true, 19.8f, 16.5f)
            moveTo(12f, 14.5f)
            lineTo(16.2f, 9.8f)
            moveTo(13.2f, 15f)
            arcTo(1.2f, 1.2f, 0f, true, true, 10.8f, 15f)
            arcTo(1.2f, 1.2f, 0f, true, true, 13.2f, 15f)
            close()
        }
    }

    val Subtitles: ImageVector by lazy {
        strokeIcon("Subtitles") {
            moveTo(3.5f, 7f)
            arcTo(2f, 2f, 0f, false, true, 5.5f, 5f)
            lineTo(18.5f, 5f)
            arcTo(2f, 2f, 0f, false, true, 20.5f, 7f)
            lineTo(20.5f, 17f)
            arcTo(2f, 2f, 0f, false, true, 18.5f, 19f)
            lineTo(5.5f, 19f)
            arcTo(2f, 2f, 0f, false, true, 3.5f, 17f)
            close()
            moveTo(7f, 12f); lineTo(12.5f, 12f)
            moveTo(15f, 12f); lineTo(17f, 12f)
            moveTo(7f, 15.5f); lineTo(9.5f, 15.5f)
            moveTo(12f, 15.5f); lineTo(17f, 15.5f)
        }
    }

    val Film: ImageVector by lazy {
        strokeIcon("Film") {
            moveTo(3.5f, 6.5f)
            arcTo(2f, 2f, 0f, false, true, 5.5f, 4.5f)
            lineTo(18.5f, 4.5f)
            arcTo(2f, 2f, 0f, false, true, 20.5f, 6.5f)
            lineTo(20.5f, 17.5f)
            arcTo(2f, 2f, 0f, false, true, 18.5f, 19.5f)
            lineTo(5.5f, 19.5f)
            arcTo(2f, 2f, 0f, false, true, 3.5f, 17.5f)
            close()
            moveTo(7.5f, 4.5f); lineTo(7.5f, 19.5f)
            moveTo(16.5f, 4.5f); lineTo(16.5f, 19.5f)
            moveTo(3.5f, 9.5f); lineTo(7.5f, 9.5f)
            moveTo(3.5f, 14.5f); lineTo(7.5f, 14.5f)
            moveTo(16.5f, 9.5f); lineTo(20.5f, 9.5f)
            moveTo(16.5f, 14.5f); lineTo(20.5f, 14.5f)
        }
    }

    val PanelRight: ImageVector by lazy {
        strokeIcon("PanelRight") {
            moveTo(4f, 6f)
            arcTo(2f, 2f, 0f, false, true, 6f, 4f)
            lineTo(18f, 4f)
            arcTo(2f, 2f, 0f, false, true, 20f, 6f)
            lineTo(20f, 18f)
            arcTo(2f, 2f, 0f, false, true, 18f, 20f)
            lineTo(6f, 20f)
            arcTo(2f, 2f, 0f, false, true, 4f, 18f)
            close()
            moveTo(14.5f, 4f); lineTo(14.5f, 20f)
        }
    }

    val Keyboard: ImageVector by lazy {
        strokeIcon("Keyboard") {
            moveTo(3f, 7.5f)
            arcTo(2f, 2f, 0f, false, true, 5f, 5.5f)
            lineTo(19f, 5.5f)
            arcTo(2f, 2f, 0f, false, true, 21f, 7.5f)
            lineTo(21f, 16.5f)
            arcTo(2f, 2f, 0f, false, true, 19f, 18.5f)
            lineTo(5f, 18.5f)
            arcTo(2f, 2f, 0f, false, true, 3f, 16.5f)
            close()
            moveTo(6.5f, 9.5f); lineTo(7.5f, 9.5f)
            moveTo(10.5f, 9.5f); lineTo(11.5f, 9.5f)
            moveTo(14.5f, 9.5f); lineTo(15.5f, 9.5f)
            moveTo(17.5f, 9.5f); lineTo(17.5f, 9.5f)
            moveTo(7.5f, 14.5f); lineTo(16.5f, 14.5f)
        }
    }

    val Minus: ImageVector by lazy {
        strokeIcon("Minus") {
            moveTo(5.5f, 12f); lineTo(18.5f, 12f)
        }
    }

    val Plus: ImageVector by lazy {
        strokeIcon("Plus") {
            moveTo(5.5f, 12f); lineTo(18.5f, 12f)
            moveTo(12f, 5.5f); lineTo(12f, 18.5f)
        }
    }

    val AutoSparkle: ImageVector by lazy {
        strokeIcon("AutoSparkle") {
            moveTo(12f, 3.5f)
            lineTo(13.8f, 9.2f)
            lineTo(19.5f, 11f)
            lineTo(13.8f, 12.8f)
            lineTo(12f, 18.5f)
            lineTo(10.2f, 12.8f)
            lineTo(4.5f, 11f)
            lineTo(10.2f, 9.2f)
            close()
        }
    }

    val AlertCircle: ImageVector by lazy {
        strokeIcon("AlertCircle") {
            moveTo(20.5f, 12f)
            arcTo(8.5f, 8.5f, 0f, true, true, 3.5f, 12f)
            arcTo(8.5f, 8.5f, 0f, true, true, 20.5f, 12f)
            close()
            moveTo(12f, 8f); lineTo(12f, 12.5f)
            moveTo(12f, 16f); lineTo(12f, 16.3f)
        }
    }

    val Monitor: ImageVector by lazy {
        strokeIcon("Monitor") {
            moveTo(3.5f, 6f)
            arcTo(2f, 2f, 0f, false, true, 5.5f, 4f)
            lineTo(18.5f, 4f)
            arcTo(2f, 2f, 0f, false, true, 20.5f, 6f)
            lineTo(20.5f, 14.5f)
            arcTo(2f, 2f, 0f, false, true, 18.5f, 16.5f)
            lineTo(5.5f, 16.5f)
            arcTo(2f, 2f, 0f, false, true, 3.5f, 14.5f)
            close()
            moveTo(8.5f, 20f); lineTo(15.5f, 20f)
            moveTo(12f, 16.5f); lineTo(12f, 20f)
        }
    }
}
