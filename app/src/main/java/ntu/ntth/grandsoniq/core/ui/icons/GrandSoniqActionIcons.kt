package ntu.ntth.grandsoniq.core.ui.icons

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview

/**
 * Bộ icon Thao tác, Thư viện & Chia sẻ riêng của GrandSoniq.
 */
object GrandSoniqActionIcons {

    val Search: ImageVector by lazy {
        gsIcon("Action.Search") {
            gsStroke {
                gsCircle(10.6f, 10.6f, 6.8f)
                moveTo(15.6f, 15.6f)
                lineTo(20.2f, 20.2f)
            }
        }
    }

    val Add: ImageVector by lazy {
        gsIcon("Action.Add") {
            gsStroke(strokeWidth = 2.1f) {
                moveTo(12f, 5f)
                lineTo(12f, 19f)
                moveTo(5f, 12f)
                lineTo(19f, 12f)
            }
        }
    }

    val AddCircle: ImageVector by lazy {
        gsIcon("Action.AddCircle") {
            gsStroke {
                gsCircle(12f, 12f, 9f)
                moveTo(12f, 8.2f)
                lineTo(12f, 15.8f)
                moveTo(8.2f, 12f)
                lineTo(15.8f, 12f)
            }
        }
    }

    val Edit: ImageVector by lazy {
        gsIcon("Action.Edit") {
            gsStroke {
                moveTo(4.5f, 19.5f)
                lineTo(5.6f, 15.2f)
                lineTo(16.2f, 4.6f)
                arcTo(1.8f, 1.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 18.8f, 4.6f)
                lineTo(19.4f, 5.2f)
                arcTo(1.8f, 1.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 19.4f, 7.8f)
                lineTo(8.8f, 18.4f)
                close()
                moveTo(14.2f, 6.6f)
                lineTo(17.4f, 9.8f)
            }
        }
    }

    val Delete: ImageVector by lazy {
        gsIcon("Action.Delete") {
            gsStroke {
                moveTo(4.5f, 6.5f)
                lineTo(19.5f, 6.5f)
                moveTo(9.2f, 6.5f)
                lineTo(9.6f, 4.2f)
                lineTo(14.4f, 4.2f)
                lineTo(14.8f, 6.5f)
                moveTo(6.6f, 6.5f)
                lineTo(7.6f, 18.8f)
                arcTo(1.6f, 1.6f, 0f, isMoreThanHalf = false, isPositiveArc = false, 9.2f, 20.2f)
                lineTo(14.8f, 20.2f)
                arcTo(1.6f, 1.6f, 0f, isMoreThanHalf = false, isPositiveArc = false, 16.4f, 18.8f)
                lineTo(17.4f, 6.5f)
                moveTo(10.2f, 10.5f)
                lineTo(10.4f, 16.2f)
                moveTo(13.8f, 10.5f)
                lineTo(13.6f, 16.2f)
            }
        }
    }

    val DeleteSweep: ImageVector by lazy {
        gsIcon("Action.DeleteSweep") {
            gsStroke {
                moveTo(3.5f, 7.2f)
                lineTo(13.5f, 7.2f)
                moveTo(6.5f, 7.2f)
                lineTo(6.8f, 5f)
                lineTo(10.2f, 5f)
                lineTo(10.5f, 7.2f)
                moveTo(4.8f, 7.2f)
                lineTo(5.6f, 17.8f)
                arcTo(1.4f, 1.4f, 0f, isMoreThanHalf = false, isPositiveArc = false, 7f, 19f)
                lineTo(10f, 19f)
                arcTo(1.4f, 1.4f, 0f, isMoreThanHalf = false, isPositiveArc = false, 11.4f, 17.8f)
                lineTo(12.2f, 7.2f)
                moveTo(15f, 9f)
                lineTo(20.5f, 9f)
                moveTo(15f, 13f)
                lineTo(19.5f, 13f)
                moveTo(15f, 17f)
                lineTo(18f, 17f)
            }
        }
    }

    val Share: ImageVector by lazy {
        gsIcon("Action.Share") {
            gsStroke {
                gsCircle(17.5f, 5.8f, 2.5f)
                gsCircle(6.2f, 12f, 2.5f)
                gsCircle(17.5f, 18.2f, 2.5f)
                moveTo(8.5f, 10.7f)
                lineTo(15.2f, 7.1f)
                moveTo(8.5f, 13.3f)
                lineTo(15.2f, 16.9f)
            }
        }
    }

    val Link: ImageVector by lazy {
        gsIcon("Action.Link") {
            gsStroke {
                moveTo(9.8f, 14.2f)
                lineTo(14.2f, 9.8f)
                moveTo(10.8f, 16.8f)
                lineTo(8.8f, 18.8f)
                arcTo(3.5f, 3.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 3.8f, 13.8f)
                lineTo(5.8f, 11.8f)
                moveTo(13.2f, 7.2f)
                lineTo(15.2f, 5.2f)
                arcTo(3.5f, 3.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 20.2f, 10.2f)
                lineTo(18.2f, 12.2f)
            }
        }
    }

    val Download: ImageVector by lazy {
        gsIcon("Action.Download") {
            gsStroke {
                moveTo(12f, 4.2f)
                lineTo(12f, 15.2f)
                moveTo(7.8f, 11.2f)
                lineTo(12f, 15.5f)
                lineTo(16.2f, 11.2f)
                moveTo(4.8f, 19.2f)
                lineTo(19.2f, 19.2f)
            }
        }
    }

    val DownloadDone: ImageVector by lazy {
        gsIcon("Action.DownloadDone") {
            gsStroke {
                moveTo(6.2f, 10.8f)
                lineTo(10.2f, 14.8f)
                lineTo(18f, 6.8f)
                moveTo(5.2f, 19.2f)
                lineTo(18.8f, 19.2f)
            }
        }
    }

    val DownloadCircleOutline: ImageVector by lazy {
        gsIcon("Action.DownloadCircleOutline") {
            gsStroke {
                gsCircle(12f, 12f, 9f)
                moveTo(12f, 7.8f)
                lineTo(12f, 14.5f)
                moveTo(9f, 11.6f)
                lineTo(12f, 14.7f)
                lineTo(15f, 11.6f)
                moveTo(8.6f, 16.5f)
                lineTo(15.4f, 16.5f)
            }
        }
    }

    val ArrowCircleDownFilled: ImageVector by lazy {
        gsIcon("Action.ArrowCircleDownFilled") {
            gsStroke(strokeWidth = 2.0f) {
                gsCircle(12f, 12f, 9f)
                moveTo(12f, 7.6f)
                lineTo(12f, 16f)
                moveTo(8.8f, 12.8f)
                lineTo(12f, 16.2f)
                lineTo(15.2f, 12.8f)
            }
            gsFill { gsCircle(12f, 5.2f, 0.8f) }
        }
    }

    val CloudDownload: ImageVector by lazy {
        gsIcon("Action.CloudDownload") {
            gsStroke {
                moveTo(7.2f, 17.5f)
                lineTo(6.5f, 17.5f)
                arcTo(3.8f, 3.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 6.2f, 10f)
                arcTo(5.4f, 5.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 16.6f, 8.6f)
                arcTo(3.8f, 3.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 17.8f, 17.5f)
                lineTo(16.8f, 17.5f)
                moveTo(12f, 11.5f)
                lineTo(12f, 19.2f)
                moveTo(9.4f, 16.8f)
                lineTo(12f, 19.5f)
                lineTo(14.6f, 16.8f)
            }
        }
    }

    val CloudOff: ImageVector by lazy {
        gsIcon("Action.CloudOff") {
            gsStroke {
                moveTo(4f, 4f)
                lineTo(20f, 20f)
                moveTo(8.6f, 7.2f)
                arcTo(5.4f, 5.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 16.8f, 9.2f)
                arcTo(3.8f, 3.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 19.4f, 15.8f)
                moveTo(15.5f, 17.5f)
                lineTo(6.5f, 17.5f)
                arcTo(3.8f, 3.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 6.2f, 10f)
            }
        }
    }

    val BookmarkAdd: ImageVector by lazy {
        gsIcon("Action.BookmarkAdd") {
            gsStroke {
                moveTo(6.5f, 20f)
                lineTo(6.5f, 5.5f)
                arcTo(1.8f, 1.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 8.3f, 3.7f)
                lineTo(13.2f, 3.7f)
                moveTo(17.5f, 11.5f)
                lineTo(17.5f, 20f)
                lineTo(12f, 16.4f)
                lineTo(6.5f, 20f)
                moveTo(17.5f, 3.8f)
                lineTo(17.5f, 8.8f)
                moveTo(15f, 6.3f)
                lineTo(20f, 6.3f)
            }
        }
    }

    val BookmarkAdded: ImageVector by lazy {
        gsIcon("Action.BookmarkAdded") {
            gsFill {
                moveTo(6.2f, 5.5f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 8.2f, 3.5f)
                lineTo(15.8f, 3.5f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 17.8f, 5.5f)
                lineTo(17.8f, 20.4f)
                lineTo(12f, 16.6f)
                lineTo(6.2f, 20.4f)
                close()
            }
        }
    }

    val FavoriteFilled: ImageVector by lazy {
        gsIcon("Action.FavoriteFilled") {
            gsFill {
                moveTo(12f, 20.2f)
                curveTo(12f, 20.2f, 3.5f, 14.8f, 3.5f, 8.8f)
                curveTo(3.5f, 5.8f, 5.8f, 3.8f, 8.4f, 3.8f)
                curveTo(10.1f, 3.8f, 11.4f, 4.7f, 12f, 5.9f)
                curveTo(12.6f, 4.7f, 13.9f, 3.8f, 15.6f, 3.8f)
                curveTo(18.2f, 3.8f, 20.5f, 5.8f, 20.5f, 8.8f)
                curveTo(20.5f, 14.8f, 12f, 20.2f, 12f, 20.2f)
                close()
            }
        }
    }

    val FavoriteOutline: ImageVector by lazy {
        gsIcon("Action.FavoriteOutline") {
            gsStroke {
                moveTo(12f, 20f)
                curveTo(12f, 20f, 3.8f, 14.7f, 3.8f, 8.9f)
                curveTo(3.8f, 6.1f, 5.9f, 4.2f, 8.4f, 4.2f)
                curveTo(10f, 4.2f, 11.3f, 5f, 12f, 6.3f)
                curveTo(12.7f, 5f, 14f, 4.2f, 15.6f, 4.2f)
                curveTo(18.1f, 4.2f, 20.2f, 6.1f, 20.2f, 8.9f)
                curveTo(20.2f, 14.7f, 12f, 20f, 12f, 20f)
                close()
            }
        }
    }

    val Check: ImageVector by lazy {
        gsIcon("Action.Check") {
            gsStroke(strokeWidth = 2.2f) {
                moveTo(5f, 12.5f)
                lineTo(9.8f, 17.2f)
                lineTo(19.2f, 7.2f)
            }
        }
    }

    val CheckCircle: ImageVector by lazy {
        gsIcon("Action.CheckCircle") {
            gsStroke {
                gsCircle(12f, 12f, 9f)
                moveTo(8.2f, 12.2f)
                lineTo(10.8f, 14.8f)
                lineTo(16f, 9.4f)
            }
        }
    }

    val CheckBox: ImageVector by lazy {
        gsIcon("Action.CheckBox") {
            gsStroke {
                gsRoundedRect(4f, 4f, 20f, 20f, 3f)
                moveTo(8.2f, 12.2f)
                lineTo(10.8f, 14.8f)
                lineTo(16f, 9.4f)
            }
        }
    }

    val Checklist: ImageVector by lazy {
        gsIcon("Action.Checklist") {
            gsStroke {
                moveTo(4f, 7.2f)
                lineTo(6.2f, 9.2f)
                lineTo(9.5f, 5.6f)
                moveTo(12.5f, 7.5f)
                lineTo(20f, 7.5f)
                moveTo(4f, 15.8f)
                lineTo(6.2f, 17.8f)
                lineTo(9.5f, 14.2f)
                moveTo(12.5f, 16f)
                lineTo(20f, 16f)
            }
        }
    }

    val DoneAll: ImageVector by lazy {
        gsIcon("Action.DoneAll") {
            gsStroke {
                moveTo(3.2f, 12.8f)
                lineTo(7f, 16.6f)
                lineTo(14.5f, 8f)
                moveTo(10.5f, 16.6f)
                lineTo(11.6f, 16.6f)
                moveTo(12.2f, 15.2f)
                lineTo(13.4f, 16.6f)
                lineTo(20.8f, 8f)
            }
        }
    }

    val Refresh: ImageVector by lazy {
        gsIcon("Action.Refresh") {
            gsStroke {
                moveTo(19.5f, 12f)
                arcTo(7.5f, 7.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 17.4f, 6.8f)
                moveTo(19.8f, 4.2f)
                lineTo(19.8f, 8.6f)
                lineTo(15.4f, 8.6f)
            }
        }
    }

    val AddPhoto: ImageVector by lazy {
        gsIcon("Action.AddPhoto") {
            gsStroke {
                moveTo(13.5f, 4.5f)
                lineTo(6.2f, 4.5f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = false, 4.2f, 6.5f)
                lineTo(4.2f, 17.8f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = false, 6.2f, 19.8f)
                lineTo(17.5f, 19.8f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = false, 19.5f, 17.8f)
                lineTo(19.5f, 11.2f)
                moveTo(6.2f, 16.8f)
                lineTo(10.2f, 12.4f)
                lineTo(13.2f, 15.4f)
                lineTo(15.5f, 13.2f)
                lineTo(18f, 16.8f)
                moveTo(18f, 3.5f)
                lineTo(18f, 8.5f)
                moveTo(15.5f, 6f)
                lineTo(20.5f, 6f)
            }
        }
    }

    val Camera: ImageVector by lazy {
        gsIcon("Action.Camera") {
            gsStroke {
                moveTo(4f, 8.2f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 6f, 6.2f)
                lineTo(8.2f, 6.2f)
                lineTo(9.6f, 4.2f)
                lineTo(14.4f, 4.2f)
                lineTo(15.8f, 6.2f)
                lineTo(18f, 6.2f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 20f, 8.2f)
                lineTo(20f, 17.5f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 18f, 19.5f)
                lineTo(6f, 19.5f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 4f, 17.5f)
                close()
                gsCircle(12f, 12.8f, 3.2f)
            }
        }
    }

    val FolderOpen: ImageVector by lazy {
        gsIcon("Action.FolderOpen") {
            gsStroke {
                moveTo(3.5f, 7.5f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 5.5f, 5.5f)
                lineTo(9.5f, 5.5f)
                lineTo(11.4f, 7.8f)
                lineTo(18.5f, 7.8f)
                arcTo(1.8f, 1.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 20.3f, 9.6f)
                lineTo(18.8f, 17.6f)
                arcTo(1.8f, 1.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 17f, 19f)
                lineTo(5.2f, 19f)
                arcTo(1.8f, 1.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 3.5f, 17.2f)
                close()
            }
        }
    }

    val FormatQuote: ImageVector by lazy {
        gsIcon("Action.FormatQuote") {
            gsFill {
                moveTo(6f, 7.5f)
                lineTo(10.5f, 7.5f)
                lineTo(10.5f, 12.5f)
                lineTo(8.6f, 16.5f)
                lineTo(6.2f, 16.5f)
                lineTo(7.8f, 12.8f)
                lineTo(6f, 12.8f)
                close()
                moveTo(13.5f, 7.5f)
                lineTo(18f, 7.5f)
                lineTo(18f, 12.5f)
                lineTo(16.1f, 16.5f)
                lineTo(13.7f, 16.5f)
                lineTo(15.3f, 12.8f)
                lineTo(13.5f, 12.8f)
                close()
            }
        }
    }

    val Message: ImageVector by lazy {
        gsIcon("Action.Message", autoMirror = true) {
            gsStroke {
                moveTo(4f, 6f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 6f, 4f)
                lineTo(18f, 4f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 20f, 6f)
                lineTo(20f, 15f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 18f, 17f)
                lineTo(8f, 17f)
                lineTo(4f, 20.5f)
                close()
                moveTo(8f, 8.8f)
                lineTo(16f, 8.8f)
                moveTo(8f, 12.5f)
                lineTo(13.5f, 12.5f)
            }
        }
    }

    val Sms: ImageVector by lazy {
        gsIcon("Action.Sms") {
            gsStroke {
                moveTo(4f, 6f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 6f, 4f)
                lineTo(18f, 4f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 20f, 6f)
                lineTo(20f, 15f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 18f, 17f)
                lineTo(8f, 17f)
                lineTo(4f, 20.5f)
                close()
            }
            gsFill {
                gsCircle(8.4f, 10.5f, 1.0f)
                gsCircle(12f, 10.5f, 1.0f)
                gsCircle(15.6f, 10.5f, 1.0f)
            }
        }
    }

    internal val allIcons: List<Pair<String, ImageVector>> by lazy {
        listOf(
            "Search" to Search, "Add" to Add, "AddCircle" to AddCircle, "Edit" to Edit,
            "Delete" to Delete, "DeleteSweep" to DeleteSweep, "Share" to Share, "Link" to Link,
            "Download" to Download, "DownloadDone" to DownloadDone,
            "DownloadCircleOutline" to DownloadCircleOutline,
            "ArrowCircleDownFilled" to ArrowCircleDownFilled, "CloudDownload" to CloudDownload,
            "CloudOff" to CloudOff, "BookmarkAdd" to BookmarkAdd, "BookmarkAdded" to BookmarkAdded,
            "FavoriteFilled" to FavoriteFilled, "FavoriteOutline" to FavoriteOutline,
            "Check" to Check, "CheckCircle" to CheckCircle, "CheckBox" to CheckBox,
            "Checklist" to Checklist, "DoneAll" to DoneAll, "Refresh" to Refresh,
            "AddPhoto" to AddPhoto, "Camera" to Camera, "FolderOpen" to FolderOpen,
            "FormatQuote" to FormatQuote, "Message" to Message, "Sms" to Sms
        )
    }
}

@Preview(name = "Action Icons", showBackground = true, backgroundColor = 0xFF111514, widthDp = 420)
@Composable
private fun GrandSoniqActionIconsPreview() {
    GrandSoniqIconSetPreviewPane(
        title = "Actions (${GrandSoniqActionIcons.allIcons.size})",
        icons = GrandSoniqActionIcons.allIcons
    )
}
