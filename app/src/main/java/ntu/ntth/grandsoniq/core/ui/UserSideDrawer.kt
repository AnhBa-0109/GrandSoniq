package ntu.ntth.grandsoniq.core.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ntu.ntth.grandsoniq.core.auth.PermissionChecker
import ntu.ntth.grandsoniq.core.model.User
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqError
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary

private val DrawerBackground = Color(0xFF1A1E1B)
private val DrawerDivider = Color(0xFF2D332E)
private val DrawerAvatarBorder = Color(0xFF343D36)

/**
 * Thanh bên tài khoản người dùng mở ra khi nhấn vào avatar trên các màn hình chính.
 */
@Composable
internal fun UserSideDrawerSheet(
    user: User?,
    onProfileClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onOpenRoleAccess: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val summary = PermissionChecker.summarize(user)
    val displayName = when {
        user != null -> user.displayName.ifBlank { "Tài khoản GrandSoniq" }
        else -> "Đăng nhập (Khách / Demo)"
    }
    val email = user?.email?.trim().orEmpty()
    val roleLine = buildList {
        add(
            when {
                summary.isLocked -> "Bị khóa"
                summary.isPremiumExpired -> "Premium (Hết hạn → Free)"
                else -> "Gói ${summary.effectiveTier.displayName}"
            }
        )
        if (summary.adminRoles.isNotEmpty()) {
            add(summary.adminRoles.joinToString(", ") { it.displayName })
        }
    }.joinToString(" · ")

    ModalDrawerSheet(
        drawerShape = RectangleShape,
        drawerContainerColor = DrawerBackground,
        drawerContentColor = GrandSoniqTextPrimary,
        modifier = modifier
            .fillMaxHeight()
            .fillMaxWidth(0.75f)
            .widthIn(min = 260.dp, max = 330.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onProfileClick)
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                GrandSoniqArtwork(
                    url = user?.avatarUrl.orEmpty(),
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .border(1.dp, DrawerAvatarBorder, CircleShape),
                    shape = CircleShape,
                    fallbackIcon = Icons.Rounded.Person,
                    iconSizeFraction = 0.55f
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = displayName,
                        color = GrandSoniqTextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (email.isNotEmpty()) {
                        Text(
                            text = email,
                            color = GrandSoniqTextMuted,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = roleLine,
                        color = if (summary.isLocked || summary.isPremiumExpired) {
                            GrandSoniqError
                        } else {
                            GrandSoniqAccent
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = GrandSoniqTextMuted,
                    modifier = Modifier.size(22.dp)
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 20.dp),
                color = DrawerDivider,
                thickness = 1.dp
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onSettingsClick)
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = "Cài đặt",
                    tint = GrandSoniqTextPrimary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "Cài đặt",
                    color = GrandSoniqTextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (onOpenRoleAccess != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenRoleAccess)
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Security,
                        contentDescription = "Kiểm tra phân quyền",
                        tint = GrandSoniqAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Phân quyền & Gói nghe",
                        color = GrandSoniqTextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
