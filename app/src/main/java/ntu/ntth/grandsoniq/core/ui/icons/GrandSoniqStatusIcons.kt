package ntu.ntth.grandsoniq.core.ui.icons

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview

/**
 * Bộ icon Trạng thái, Mạng & Phản hồi hệ thống riêng của GrandSoniq.
 */
object GrandSoniqStatusIcons {

    val Info: ImageVector by lazy {
        gsIcon("Status.Info") {
            gsStroke {
                gsCircle(12f, 12f, 9f)
                moveTo(12f, 11.2f)
                lineTo(12f, 16.2f)
            }
            gsFill { gsCircle(12f, 8.2f, 1.1f) }
        }
    }

    val Help: ImageVector by lazy {
        gsIcon("Status.Help") {
            gsStroke {
                gsCircle(12f, 12f, 9f)
                moveTo(9.4f, 9.2f)
                arcTo(2.7f, 2.7f, 0f, isMoreThanHalf = false, isPositiveArc = true, 14.6f, 10.2f)
                curveTo(14.6f, 11.6f, 12f, 12.2f, 12f, 13.8f)
            }
            gsFill { gsCircle(12f, 16.8f, 1.1f) }
        }
    }

    val Warning: ImageVector by lazy {
        gsIcon("Status.Warning") {
            gsStroke {
                moveTo(10.6f, 4.6f)
                curveTo(11.2f, 3.5f, 12.8f, 3.5f, 13.4f, 4.6f)
                lineTo(20.4f, 17.5f)
                curveTo(21f, 18.6f, 20.2f, 19.8f, 19f, 19.8f)
                lineTo(5f, 19.8f)
                curveTo(3.8f, 19.8f, 3f, 18.6f, 3.6f, 17.5f)
                close()
                moveTo(12f, 9.5f)
                lineTo(12f, 13.6f)
            }
            gsFill { gsCircle(12f, 16.6f, 1.1f) }
        }
    }

    val Error: ImageVector by lazy {
        gsIcon("Status.Error") {
            gsStroke {
                gsCircle(12f, 12f, 9f)
                moveTo(12f, 7.8f)
                lineTo(12f, 13.2f)
            }
            gsFill { gsCircle(12f, 16.4f, 1.15f) }
        }
    }

    val Campaign: ImageVector by lazy {
        gsIcon("Status.Campaign") {
            gsStroke {
                moveTo(4.2f, 10.5f)
                lineTo(9.5f, 10.5f)
                lineTo(17.5f, 5.5f)
                lineTo(17.5f, 18.5f)
                lineTo(9.5f, 13.5f)
                lineTo(4.2f, 13.5f)
                close()
                moveTo(7.2f, 13.8f)
                lineTo(8.6f, 18.8f)
                moveTo(20.2f, 9.8f)
                lineTo(21.4f, 9.2f)
                moveTo(20.2f, 14.2f)
                lineTo(21.4f, 14.8f)
            }
        }
    }

    val Wifi: ImageVector by lazy {
        gsIcon("Status.Wifi") {
            gsStroke {
                moveTo(3.2f, 9.4f)
                arcTo(12.5f, 12.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 20.8f, 9.4f)
                moveTo(6.2f, 12.6f)
                arcTo(8.2f, 8.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 17.8f, 12.6f)
                moveTo(9.4f, 15.8f)
                arcTo(3.8f, 3.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 14.6f, 15.8f)
            }
            gsFill { gsCircle(12f, 18.8f, 1.35f) }
        }
    }

    val WifiOff: ImageVector by lazy {
        gsIcon("Status.WifiOff") {
            gsStroke {
                moveTo(3.5f, 3.5f)
                lineTo(20.5f, 20.5f)
                moveTo(10.5f, 5.8f)
                arcTo(12.5f, 12.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 20.8f, 9.4f)
                moveTo(3.2f, 9.4f)
                arcTo(12.5f, 12.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 6.2f, 7.2f)
                moveTo(6.2f, 12.6f)
                arcTo(8.2f, 8.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 9.4f, 10.6f)
                moveTo(14.5f, 10.8f)
                arcTo(8.2f, 8.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 17.8f, 12.6f)
                moveTo(9.4f, 15.8f)
                arcTo(3.8f, 3.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 14.6f, 15.8f)
            }
            gsFill { gsCircle(12f, 18.8f, 1.35f) }
        }
    }

    val Hourglass: ImageVector by lazy {
        gsIcon("Status.Hourglass") {
            gsStroke {
                moveTo(6.5f, 3.8f)
                lineTo(17.5f, 3.8f)
                moveTo(6.5f, 20.2f)
                lineTo(17.5f, 20.2f)
                moveTo(8f, 3.8f)
                lineTo(8f, 7.6f)
                curveTo(8f, 9.6f, 12f, 11.4f, 12f, 12f)
                curveTo(12f, 12.6f, 8f, 14.4f, 8f, 16.4f)
                lineTo(8f, 20.2f)
                moveTo(16f, 3.8f)
                lineTo(16f, 7.6f)
                curveTo(16f, 9.6f, 12f, 11.4f, 12f, 12f)
                curveTo(12f, 12.6f, 16f, 14.4f, 16f, 16.4f)
                lineTo(16f, 20.2f)
            }
        }
    }

    val Infinity: ImageVector by lazy {
        gsIcon("Status.Infinity") {
            gsStroke {
                moveTo(15.8f, 8.2f)
                curveTo(18f, 8.2f, 20f, 9.8f, 20f, 12f)
                curveTo(20f, 14.2f, 18f, 15.8f, 15.8f, 15.8f)
                curveTo(13.6f, 15.8f, 12f, 12f, 12f, 12f)
                curveTo(12f, 12f, 10.4f, 8.2f, 8.2f, 8.2f)
                curveTo(6f, 8.2f, 4f, 9.8f, 4f, 12f)
                curveTo(4f, 14.2f, 6f, 15.8f, 8.2f, 15.8f)
                curveTo(10.4f, 15.8f, 12f, 12f, 12f, 12f)
                curveTo(12f, 12f, 13.6f, 8.2f, 15.8f, 8.2f)
                close()
            }
        }
    }

    internal val allIcons: List<Pair<String, ImageVector>> by lazy {
        listOf(
            "Info" to Info, "Help" to Help, "Warning" to Warning, "Error" to Error,
            "Campaign" to Campaign, "Wifi" to Wifi, "WifiOff" to WifiOff,
            "Hourglass" to Hourglass, "Infinity" to Infinity
        )
    }
}

@Preview(name = "Status Icons", showBackground = true, backgroundColor = 0xFF111514, widthDp = 420)
@Composable
private fun GrandSoniqStatusIconsPreview() {
    GrandSoniqIconSetPreviewPane(
        title = "Status (${GrandSoniqStatusIcons.allIcons.size})",
        icons = GrandSoniqStatusIcons.allIcons
    )
}
