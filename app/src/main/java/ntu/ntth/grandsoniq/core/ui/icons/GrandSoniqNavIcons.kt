package ntu.ntth.grandsoniq.core.ui.icons

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview

/**
 * Bộ icon Điều hướng & Khung giao diện riêng của GrandSoniq (24dp, bo tròn đồng nhất).
 */
object GrandSoniqNavIcons {

    val Home: ImageVector by lazy {
        gsIcon("Nav.Home") {
            gsStroke {
                moveTo(3.5f, 10.2f)
                lineTo(12f, 3.4f)
                lineTo(20.5f, 10.2f)
                lineTo(20.5f, 19.2f)
                arcTo(1.8f, 1.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 18.7f, 21f)
                lineTo(14.8f, 21f)
                lineTo(14.8f, 15.2f)
                arcTo(1.2f, 1.2f, 0f, isMoreThanHalf = false, isPositiveArc = false, 13.6f, 14f)
                lineTo(10.4f, 14f)
                arcTo(1.2f, 1.2f, 0f, isMoreThanHalf = false, isPositiveArc = false, 9.2f, 15.2f)
                lineTo(9.2f, 21f)
                lineTo(5.3f, 21f)
                arcTo(1.8f, 1.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 3.5f, 19.2f)
                close()
            }
            gsFill { gsCircle(12f, 9.4f, 1.15f) }
        }
    }

    val Discover: ImageVector by lazy {
        gsIcon("Nav.Discover") {
            gsStroke {
                gsCircle(12f, 12f, 9.2f)
                moveTo(15.6f, 8.4f)
                lineTo(13.6f, 13.6f)
                lineTo(8.4f, 15.6f)
                lineTo(10.4f, 10.4f)
                close()
            }
            gsFill { gsCircle(12f, 12f, 1.1f) }
        }
    }

    val Library: ImageVector by lazy {
        gsIcon("Nav.Library") {
            gsStroke {
                gsRoundedRect(6.5f, 3.5f, 20.5f, 17.5f, 2.5f)
                moveTo(3.5f, 7.5f)
                lineTo(3.5f, 19f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = false, 5.5f, 21f)
                lineTo(16.5f, 21f)
                // Nốt nhạc bên trong
                moveTo(12.8f, 13.5f)
                lineTo(12.8f, 7.8f)
                lineTo(16.5f, 7f)
            }
            gsFill { gsCircle(11.4f, 13.8f, 1.8f) }
        }
    }

    val Friends: ImageVector by lazy {
        gsIcon("Nav.Friends") {
            gsStroke {
                gsCircle(9f, 8.2f, 3.2f)
                moveTo(3.2f, 19.5f)
                curveTo(3.5f, 15.8f, 6f, 14.2f, 9f, 14.2f)
                curveTo(12f, 14.2f, 14.5f, 15.8f, 14.8f, 19.5f)
                moveTo(15.2f, 6.2f)
                arcTo(2.7f, 2.7f, 0f, isMoreThanHalf = false, isPositiveArc = true, 16.2f, 11.4f)
                moveTo(16.8f, 14.6f)
                curveTo(18.9f, 15f, 20.4f, 16.5f, 20.8f, 19.2f)
            }
        }
    }

    val Back: ImageVector by lazy {
        gsIcon("Nav.Back", autoMirror = true) {
            gsStroke {
                moveTo(19f, 12f)
                lineTo(5f, 12f)
                moveTo(11f, 6f)
                lineTo(5f, 12f)
                lineTo(11f, 18f)
            }
        }
    }

    val ArrowForward: ImageVector by lazy {
        gsIcon("Nav.ArrowForward", autoMirror = true) {
            gsStroke {
                moveTo(5f, 12f)
                lineTo(19f, 12f)
                moveTo(13f, 6f)
                lineTo(19f, 12f)
                lineTo(13f, 18f)
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        gsIcon("Nav.ChevronRight", autoMirror = true) {
            gsStroke {
                moveTo(9.5f, 6.5f)
                lineTo(15f, 12f)
                lineTo(9.5f, 17.5f)
            }
        }
    }

    val ChevronDown: ImageVector by lazy {
        gsIcon("Nav.ChevronDown") {
            gsStroke {
                moveTo(6.5f, 9.5f)
                lineTo(12f, 15f)
                lineTo(17.5f, 9.5f)
            }
        }
    }

    val ArrowDownward: ImageVector by lazy {
        gsIcon("Nav.ArrowDownward") {
            gsStroke(strokeWidth = 2.1f) {
                moveTo(12f, 4.5f)
                lineTo(12f, 19.2f)
                moveTo(6.5f, 13.8f)
                lineTo(12f, 19.5f)
                lineTo(17.5f, 13.8f)
            }
        }
    }

    val ArrowDropDown: ImageVector by lazy {
        gsIcon("Nav.ArrowDropDown") {
            gsFill(PathFillType.EvenOdd) {
                moveTo(7.4f, 9.6f)
                lineTo(16.6f, 9.6f)
                arcTo(0.8f, 0.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 17.2f, 11f)
                lineTo(12.6f, 15.8f)
                arcTo(0.8f, 0.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 11.4f, 15.8f)
                lineTo(6.8f, 11f)
                arcTo(0.8f, 0.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 7.4f, 9.6f)
                close()
            }
        }
    }

    val Close: ImageVector by lazy {
        gsIcon("Nav.Close") {
            gsStroke {
                moveTo(6.5f, 6.5f)
                lineTo(17.5f, 17.5f)
                moveTo(17.5f, 6.5f)
                lineTo(6.5f, 17.5f)
            }
        }
    }

    val MoreVert: ImageVector by lazy {
        gsIcon("Nav.MoreVert") {
            gsFill {
                gsCircle(12f, 5.5f, 1.55f)
                gsCircle(12f, 12f, 1.55f)
                gsCircle(12f, 18.5f, 1.55f)
            }
        }
    }

    val MoreHoriz: ImageVector by lazy {
        gsIcon("Nav.MoreHoriz") {
            gsFill {
                gsCircle(5.5f, 12f, 1.55f)
                gsCircle(12f, 12f, 1.55f)
                gsCircle(18.5f, 12f, 1.55f)
            }
        }
    }

    val DragHandle: ImageVector by lazy {
        gsIcon("Nav.DragHandle") {
            gsStroke(strokeWidth = 2.0f) {
                moveTo(5f, 9.5f)
                lineTo(19f, 9.5f)
                moveTo(5f, 14.5f)
                lineTo(19f, 14.5f)
            }
        }
    }

    val OpenInFull: ImageVector by lazy {
        gsIcon("Nav.OpenInFull") {
            gsStroke {
                moveTo(14.5f, 4.5f)
                lineTo(19.5f, 4.5f)
                lineTo(19.5f, 9.5f)
                moveTo(19.2f, 4.8f)
                lineTo(13.8f, 10.2f)
                moveTo(9.5f, 19.5f)
                lineTo(4.5f, 19.5f)
                lineTo(4.5f, 14.5f)
                moveTo(4.8f, 19.2f)
                lineTo(10.2f, 13.8f)
            }
        }
    }

    val OpenInBrowser: ImageVector by lazy {
        gsIcon("Nav.OpenInBrowser") {
            gsStroke {
                gsRoundedRect(3.5f, 4.5f, 20.5f, 19.5f, 2.5f)
                moveTo(3.5f, 8.8f)
                lineTo(20.5f, 8.8f)
                moveTo(12f, 18f)
                lineTo(12f, 12f)
                moveTo(9.3f, 14.5f)
                lineTo(12f, 11.8f)
                lineTo(14.7f, 14.5f)
            }
        }
    }

    val SwapVert: ImageVector by lazy {
        gsIcon("Nav.SwapVert") {
            gsStroke {
                moveTo(8f, 19f)
                lineTo(8f, 5.5f)
                moveTo(4.8f, 8.5f)
                lineTo(8f, 5.2f)
                lineTo(11.2f, 8.5f)
                moveTo(16f, 5f)
                lineTo(16f, 18.5f)
                moveTo(12.8f, 15.5f)
                lineTo(16f, 18.8f)
                lineTo(19.2f, 15.5f)
            }
        }
    }

    val Widget: ImageVector by lazy {
        gsIcon("Nav.Widget") {
            gsStroke {
                gsRoundedRect(3.5f, 3.5f, 10.6f, 10.6f, 2.2f)
                gsRoundedRect(13.4f, 3.5f, 20.5f, 10.6f, 2.2f)
                gsRoundedRect(3.5f, 13.4f, 20.5f, 20.5f, 2.3f)
            }
            gsFill {
                gsCircle(7.2f, 17f, 1.3f)
            }
        }
    }

    internal val allIcons: List<Pair<String, ImageVector>> by lazy {
        listOf(
            "Home" to Home, "Discover" to Discover, "Library" to Library, "Friends" to Friends,
            "Back" to Back, "ArrowForward" to ArrowForward, "ChevronRight" to ChevronRight,
            "ChevronDown" to ChevronDown, "ArrowDownward" to ArrowDownward,
            "ArrowDropDown" to ArrowDropDown, "Close" to Close, "MoreVert" to MoreVert,
            "MoreHoriz" to MoreHoriz, "DragHandle" to DragHandle, "OpenInFull" to OpenInFull,
            "OpenInBrowser" to OpenInBrowser, "SwapVert" to SwapVert, "Widget" to Widget
        )
    }
}

@Preview(name = "Navigation Icons", showBackground = true, backgroundColor = 0xFF111514, widthDp = 420)
@Composable
private fun GrandSoniqNavIconsPreview() {
    GrandSoniqIconSetPreviewPane(
        title = "Navigation (${GrandSoniqNavIcons.allIcons.size})",
        icons = GrandSoniqNavIcons.allIcons
    )
}
