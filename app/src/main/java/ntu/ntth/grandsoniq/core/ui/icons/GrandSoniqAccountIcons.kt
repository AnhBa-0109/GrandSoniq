package ntu.ntth.grandsoniq.core.ui.icons

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview

/**
 * Bộ icon Tài khoản, Xã hội, Cài đặt & Bảo mật riêng của GrandSoniq.
 */
object GrandSoniqAccountIcons {

    val Person: ImageVector by lazy {
        gsIcon("Account.Person") {
            gsFill {
                gsCircle(12f, 8f, 3.8f)
                moveTo(4.5f, 19.6f)
                curveTo(4.8f, 15.6f, 8f, 13.6f, 12f, 13.6f)
                curveTo(16f, 13.6f, 19.2f, 15.6f, 19.5f, 19.6f)
                arcTo(1f, 1f, 0f, isMoreThanHalf = false, isPositiveArc = true, 18.5f, 20.6f)
                lineTo(5.5f, 20.6f)
                arcTo(1f, 1f, 0f, isMoreThanHalf = false, isPositiveArc = true, 4.5f, 19.6f)
                close()
            }
        }
    }

    val PersonOutline: ImageVector by lazy {
        gsIcon("Account.PersonOutline") {
            gsStroke {
                gsCircle(12f, 8f, 3.6f)
                moveTo(5f, 19.6f)
                curveTo(5.4f, 15.8f, 8.2f, 14f, 12f, 14f)
                curveTo(15.8f, 14f, 18.6f, 15.8f, 19f, 19.6f)
            }
        }
    }

    val PersonAdd: ImageVector by lazy {
        gsIcon("Account.PersonAdd") {
            gsStroke {
                gsCircle(9.5f, 8f, 3.4f)
                moveTo(3.5f, 19.5f)
                curveTo(3.9f, 15.8f, 6.4f, 14f, 9.5f, 14f)
                curveTo(12.6f, 14f, 15.1f, 15.8f, 15.5f, 19.5f)
                moveTo(18f, 9.2f)
                lineTo(18f, 14.8f)
                moveTo(15.2f, 12f)
                lineTo(20.8f, 12f)
            }
        }
    }

    val Group: ImageVector by lazy {
        gsIcon("Account.Group") {
            gsStroke {
                gsCircle(9f, 8.2f, 3.1f)
                moveTo(3.4f, 19.2f)
                curveTo(3.8f, 15.8f, 6f, 14.2f, 9f, 14.2f)
                curveTo(12f, 14.2f, 14.2f, 15.8f, 14.6f, 19.2f)
                gsCircle(15.6f, 8.8f, 2.5f)
                moveTo(16.6f, 14.5f)
                curveTo(18.8f, 14.9f, 20.2f, 16.4f, 20.6f, 19.2f)
            }
        }
    }

    val Notifications: ImageVector by lazy {
        gsIcon("Account.Notifications") {
            gsStroke {
                moveTo(12f, 3.2f)
                lineTo(12f, 4.4f)
                moveTo(6.2f, 15.8f)
                lineTo(6.2f, 10.6f)
                arcTo(5.8f, 5.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 17.8f, 10.6f)
                lineTo(17.8f, 15.8f)
                lineTo(19.5f, 17.5f)
                lineTo(4.5f, 17.5f)
                close()
                moveTo(10f, 18.2f)
                arcTo(2.1f, 2.1f, 0f, isMoreThanHalf = false, isPositiveArc = false, 14f, 18.2f)
            }
        }
    }

    val NotificationsActive: ImageVector by lazy {
        gsIcon("Account.NotificationsActive") {
            gsStroke {
                moveTo(6.6f, 15.8f)
                lineTo(6.6f, 10.8f)
                arcTo(5.4f, 5.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 17.4f, 10.8f)
                lineTo(17.4f, 15.8f)
                lineTo(19f, 17.4f)
                lineTo(5f, 17.4f)
                close()
                moveTo(10f, 18.2f)
                arcTo(2.1f, 2.1f, 0f, isMoreThanHalf = false, isPositiveArc = false, 14f, 18.2f)
                moveTo(4.2f, 6.2f)
                arcTo(7f, 7f, 0f, isMoreThanHalf = false, isPositiveArc = false, 3.2f, 10.5f)
                moveTo(19.8f, 6.2f)
                arcTo(7f, 7f, 0f, isMoreThanHalf = false, isPositiveArc = true, 20.8f, 10.5f)
            }
        }
    }

    val NotificationsOff: ImageVector by lazy {
        gsIcon("Account.NotificationsOff") {
            gsStroke {
                moveTo(4f, 4f)
                lineTo(20f, 20f)
                moveTo(9.2f, 5.5f)
                arcTo(5.6f, 5.6f, 0f, isMoreThanHalf = false, isPositiveArc = true, 17.6f, 10.5f)
                lineTo(17.6f, 14f)
                moveTo(6.4f, 9.8f)
                lineTo(6.4f, 15.8f)
                lineTo(4.8f, 17.4f)
                lineTo(16.8f, 17.4f)
                moveTo(10f, 18.2f)
                arcTo(2.1f, 2.1f, 0f, isMoreThanHalf = false, isPositiveArc = false, 14f, 18.2f)
            }
        }
    }

    val Email: ImageVector by lazy {
        gsIcon("Account.Email") {
            gsStroke {
                gsRoundedRect(3.5f, 5.2f, 20.5f, 18.8f, 2.2f)
                moveTo(4.5f, 6.8f)
                lineTo(12f, 12.8f)
                lineTo(19.5f, 6.8f)
            }
        }
    }

    val MarkEmailRead: ImageVector by lazy {
        gsIcon("Account.MarkEmailRead") {
            gsStroke {
                moveTo(12f, 18.5f)
                lineTo(5.5f, 18.5f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 3.5f, 16.5f)
                lineTo(3.5f, 7f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 5.5f, 5f)
                lineTo(18.5f, 5f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 20.5f, 7f)
                lineTo(20.5f, 11.5f)
                moveTo(4.5f, 6.5f)
                lineTo(12f, 12f)
                lineTo(19.5f, 6.5f)
                moveTo(14.5f, 16.5f)
                lineTo(16.8f, 18.8f)
                lineTo(21f, 14.4f)
            }
        }
    }

    val MarkEmailUnread: ImageVector by lazy {
        gsIcon("Account.MarkEmailUnread") {
            gsStroke {
                moveTo(14.5f, 5f)
                lineTo(5.5f, 5f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = false, 3.5f, 7f)
                lineTo(3.5f, 16.5f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = false, 5.5f, 18.5f)
                lineTo(18.5f, 18.5f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = false, 20.5f, 16.5f)
                lineTo(20.5f, 10.8f)
                moveTo(4.5f, 6.5f)
                lineTo(12f, 12f)
                lineTo(16.2f, 8.9f)
            }
            gsFill { gsCircle(18.8f, 5.8f, 2.4f) }
        }
    }

    val Lock: ImageVector by lazy {
        gsIcon("Account.Lock") {
            gsStroke {
                gsRoundedRect(5f, 10.2f, 19f, 20.2f, 2.5f)
                moveTo(8f, 10.2f)
                lineTo(8f, 7.6f)
                arcTo(4f, 4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 16f, 7.6f)
                lineTo(16f, 10.2f)
            }
            gsFill { gsCircle(12f, 15.2f, 1.35f) }
        }
    }

    val Security: ImageVector by lazy {
        gsIcon("Account.Security") {
            gsStroke {
                moveTo(12f, 3.2f)
                lineTo(19f, 6.2f)
                lineTo(19f, 11.8f)
                curveTo(19f, 16.4f, 15.8f, 19.6f, 12f, 21f)
                curveTo(8.2f, 19.6f, 5f, 16.4f, 5f, 11.8f)
                lineTo(5f, 6.2f)
                close()
                moveTo(9.2f, 12f)
                lineTo(11.2f, 14f)
                lineTo(15.2f, 9.8f)
            }
        }
    }

    val VerifiedBadge: ImageVector by lazy {
        gsIcon("Account.VerifiedBadge") {
            gsStroke(strokeWidth = 2.0f) {
                moveTo(12f, 3f)
                lineTo(14.5f, 4.7f)
                lineTo(17.6f, 4.6f)
                lineTo(18.5f, 7.6f)
                lineTo(20.9f, 9.6f)
                lineTo(19.9f, 12.6f)
                lineTo(20.6f, 15.6f)
                lineTo(18f, 17.3f)
                lineTo(16.8f, 20.1f)
                lineTo(13.8f, 19.9f)
                lineTo(12f, 21.4f)
                lineTo(10.2f, 19.9f)
                lineTo(7.2f, 20.1f)
                lineTo(6f, 17.3f)
                lineTo(3.4f, 15.6f)
                lineTo(4.1f, 12.6f)
                lineTo(3.1f, 9.6f)
                lineTo(5.5f, 7.6f)
                lineTo(6.4f, 4.6f)
                lineTo(9.5f, 4.7f)
                close()
                moveTo(8.8f, 12.2f)
                lineTo(11f, 14.4f)
                lineTo(15.5f, 9.8f)
            }
        }
    }

    val Premium: ImageVector by lazy {
        gsIcon("Account.Premium") {
            gsStroke {
                gsCircle(12f, 9.2f, 5.8f)
                moveTo(8.8f, 14.2f)
                lineTo(7.5f, 20.8f)
                lineTo(12f, 18.6f)
                lineTo(16.5f, 20.8f)
                lineTo(15.2f, 14.2f)
            }
            gsFill { gsCircle(12f, 9.2f, 1.8f) }
        }
    }

    val Sparkle: ImageVector by lazy {
        gsIcon("Account.Sparkle") {
            gsFill {
                moveTo(10.5f, 3.2f)
                lineTo(12.3f, 8.2f)
                lineTo(17.3f, 10f)
                lineTo(12.3f, 11.8f)
                lineTo(10.5f, 16.8f)
                lineTo(8.7f, 11.8f)
                lineTo(3.7f, 10f)
                lineTo(8.7f, 8.2f)
                close()
                moveTo(17.8f, 13.8f)
                lineTo(18.6f, 16f)
                lineTo(20.8f, 16.8f)
                lineTo(18.6f, 17.6f)
                lineTo(17.8f, 19.8f)
                lineTo(17f, 17.6f)
                lineTo(14.8f, 16.8f)
                lineTo(17f, 16f)
                close()
            }
        }
    }

    val Public: ImageVector by lazy {
        gsIcon("Account.Public") {
            gsStroke {
                gsCircle(12f, 12f, 9f)
                moveTo(3.4f, 12f)
                lineTo(20.6f, 12f)
                moveTo(12f, 3f)
                curveTo(14.8f, 6f, 14.8f, 18f, 12f, 21f)
                curveTo(9.2f, 18f, 9.2f, 6f, 12f, 3f)
            }
        }
    }

    val Settings: ImageVector by lazy {
        gsIcon("Account.Settings") {
            gsStroke {
                gsCircle(12f, 12f, 3.2f)
                moveTo(12f, 3.2f)
                lineTo(13.4f, 3.2f)
                lineTo(14f, 5.2f)
                lineTo(16f, 6f)
                lineTo(17.8f, 5f)
                lineTo(19f, 6.2f)
                lineTo(18f, 8f)
                lineTo(18.8f, 10f)
                lineTo(20.8f, 10.6f)
                lineTo(20.8f, 13.4f)
                lineTo(18.8f, 14f)
                lineTo(18f, 16f)
                lineTo(19f, 17.8f)
                lineTo(17.8f, 19f)
                lineTo(16f, 18f)
                lineTo(14f, 18.8f)
                lineTo(13.4f, 20.8f)
                lineTo(10.6f, 20.8f)
                lineTo(10f, 18.8f)
                lineTo(8f, 18f)
                lineTo(6.2f, 19f)
                lineTo(5f, 17.8f)
                lineTo(6f, 16f)
                lineTo(5.2f, 14f)
                lineTo(3.2f, 13.4f)
                lineTo(3.2f, 10.6f)
                lineTo(5.2f, 10f)
                lineTo(6f, 8f)
                lineTo(5f, 6.2f)
                lineTo(6.2f, 5f)
                lineTo(8f, 6f)
                lineTo(10f, 5.2f)
                lineTo(10.6f, 3.2f)
                close()
            }
        }
    }

    val Language: ImageVector by lazy {
        gsIcon("Account.Language") {
            gsStroke {
                gsCircle(12f, 12f, 9f)
                moveTo(4.2f, 8.6f)
                lineTo(19.8f, 8.6f)
                moveTo(4.2f, 15.4f)
                lineTo(19.8f, 15.4f)
                moveTo(12f, 3f)
                curveTo(15f, 6.5f, 15f, 17.5f, 12f, 21f)
                curveTo(9f, 17.5f, 9f, 6.5f, 12f, 3f)
            }
        }
    }

    val ManageAccounts: ImageVector by lazy {
        gsIcon("Account.ManageAccounts") {
            gsStroke {
                gsCircle(9.5f, 8f, 3.3f)
                moveTo(3.8f, 19.2f)
                curveTo(4.2f, 15.8f, 6.6f, 14f, 9.5f, 14f)
                curveTo(11f, 14f, 12.2f, 14.4f, 13.2f, 15.2f)
                gsCircle(17.5f, 16.5f, 2.2f)
                moveTo(17.5f, 12.8f)
                lineTo(17.5f, 14.2f)
                moveTo(17.5f, 18.8f)
                lineTo(17.5f, 20.2f)
                moveTo(13.8f, 16.5f)
                lineTo(15.2f, 16.5f)
                moveTo(19.8f, 16.5f)
                lineTo(21.2f, 16.5f)
            }
        }
    }

    val Logout: ImageVector by lazy {
        gsIcon("Account.Logout", autoMirror = true) {
            gsStroke {
                moveTo(11f, 4.5f)
                lineTo(5.8f, 4.5f)
                arcTo(1.8f, 1.8f, 0f, isMoreThanHalf = false, isPositiveArc = false, 4f, 6.3f)
                lineTo(4f, 17.7f)
                arcTo(1.8f, 1.8f, 0f, isMoreThanHalf = false, isPositiveArc = false, 5.8f, 19.5f)
                lineTo(11f, 19.5f)
                moveTo(10f, 12f)
                lineTo(20f, 12f)
                moveTo(16.2f, 8.2f)
                lineTo(20.2f, 12f)
                lineTo(16.2f, 15.8f)
            }
        }
    }

    val History: ImageVector by lazy {
        gsIcon("Account.History") {
            gsStroke {
                moveTo(4.2f, 12f)
                arcTo(8f, 8f, 0f, isMoreThanHalf = true, isPositiveArc = true, 6.4f, 17.5f)
                moveTo(4.2f, 6.8f)
                lineTo(4.2f, 11.8f)
                lineTo(9f, 11.8f)
                moveTo(12.2f, 8f)
                lineTo(12.2f, 12.2f)
                lineTo(15.2f, 14f)
            }
        }
    }

    val Calendar: ImageVector by lazy {
        gsIcon("Account.Calendar") {
            gsStroke {
                gsRoundedRect(3.8f, 5.4f, 20.2f, 20f, 2.2f)
                moveTo(3.8f, 10f)
                lineTo(20.2f, 10f)
                moveTo(8f, 3.4f)
                lineTo(8f, 6.6f)
                moveTo(16f, 3.4f)
                lineTo(16f, 6.6f)
            }
            gsFill {
                gsCircle(8.4f, 14f, 1.0f)
                gsCircle(12f, 14f, 1.0f)
                gsCircle(15.6f, 14f, 1.0f)
            }
        }
    }

    val Visibility: ImageVector by lazy {
        gsIcon("Account.Visibility") {
            gsStroke {
                moveTo(2.8f, 12f)
                curveTo(5f, 7.6f, 8.2f, 5.8f, 12f, 5.8f)
                curveTo(15.8f, 5.8f, 19f, 7.6f, 21.2f, 12f)
                curveTo(19f, 16.4f, 15.8f, 18.2f, 12f, 18.2f)
                curveTo(8.2f, 18.2f, 5f, 16.4f, 2.8f, 12f)
                close()
                gsCircle(12f, 12f, 2.8f)
            }
        }
    }

    val VisibilityOff: ImageVector by lazy {
        gsIcon("Account.VisibilityOff") {
            gsStroke {
                moveTo(3.5f, 3.5f)
                lineTo(20.5f, 20.5f)
                moveTo(10.2f, 6f)
                curveTo(10.8f, 5.9f, 11.4f, 5.8f, 12f, 5.8f)
                curveTo(15.8f, 5.8f, 19f, 7.6f, 21.2f, 12f)
                curveTo(20.2f, 14f, 19f, 15.5f, 17.5f, 16.5f)
                moveTo(6.4f, 7.6f)
                curveTo(4.9f, 8.7f, 3.7f, 10.2f, 2.8f, 12f)
                curveTo(5f, 16.4f, 8.2f, 18.2f, 12f, 18.2f)
                curveTo(13.2f, 18.2f, 14.4f, 18f, 15.5f, 17.5f)
            }
        }
    }

    val Phone: ImageVector by lazy {
        gsIcon("Account.Phone") {
            gsStroke {
                gsRoundedRect(6.5f, 3.2f, 17.5f, 20.8f, 2.4f)
                moveTo(10.2f, 17.8f)
                lineTo(13.8f, 17.8f)
            }
        }
    }

    val Receipt: ImageVector by lazy {
        gsIcon("Account.Receipt", autoMirror = true) {
            gsStroke {
                moveTo(5.5f, 3.8f)
                lineTo(18.5f, 3.8f)
                lineTo(18.5f, 20.2f)
                lineTo(16f, 18.6f)
                lineTo(13.8f, 20.2f)
                lineTo(12f, 18.6f)
                lineTo(10.2f, 20.2f)
                lineTo(8f, 18.6f)
                lineTo(5.5f, 20.2f)
                close()
                moveTo(8.5f, 8.2f)
                lineTo(15.5f, 8.2f)
                moveTo(8.5f, 12f)
                lineTo(15.5f, 12f)
                moveTo(8.5f, 15.5f)
                lineTo(12.5f, 15.5f)
            }
        }
    }

    internal val allIcons: List<Pair<String, ImageVector>> by lazy {
        listOf(
            "Person" to Person, "PersonOutline" to PersonOutline, "PersonAdd" to PersonAdd,
            "Group" to Group, "Notifications" to Notifications,
            "NotificationsActive" to NotificationsActive, "NotificationsOff" to NotificationsOff,
            "Email" to Email, "MarkEmailRead" to MarkEmailRead, "MarkEmailUnread" to MarkEmailUnread,
            "Lock" to Lock, "Security" to Security, "Verified" to VerifiedBadge, "Premium" to Premium,
            "Sparkle" to Sparkle, "Public" to Public, "Settings" to Settings, "Language" to Language,
            "ManageAccounts" to ManageAccounts, "Logout" to Logout, "History" to History,
            "Calendar" to Calendar, "Visibility" to Visibility, "VisibilityOff" to VisibilityOff,
            "Phone" to Phone, "Receipt" to Receipt
        )
    }
}

@Preview(name = "Account Icons", showBackground = true, backgroundColor = 0xFF111514, widthDp = 420)
@Composable
private fun GrandSoniqAccountIconsPreview() {
    GrandSoniqIconSetPreviewPane(
        title = "Account (${GrandSoniqAccountIcons.allIcons.size})",
        icons = GrandSoniqAccountIcons.allIcons
    )
}
