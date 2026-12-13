package ntu.ntth.grandsoniq.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.ui.theme.BrowseDesign
import ntu.ntth.grandsoniq.ui.theme.HomeDesign

@Composable
internal fun GrandSoniqHeader(
    title: String,
    avatarUrl: String,
    onAvatarClick: (() -> Unit)?,
    subtitle: String? = null,
    browseStyle: Boolean = false,
    trailingContent: @Composable () -> Unit = {
        GrandSoniqHeaderAction(browseStyle = browseStyle) {
            Icon(
                Icons.Outlined.Notifications, stringResource(R.string.header_notifications),
                tint = if (browseStyle) Color.White else HomeDesign.Text,
                modifier = Modifier.size(if (browseStyle) 24.dp else 22.dp)
            )
        }
    }
) {
    val profileLabel = stringResource(R.string.home_profile)
    val avatarRing = remember { Brush.linearGradient(listOf(HomeDesign.Lime, HomeDesign.Violet)) }
    Row(
        Modifier.fillMaxWidth().heightIn(min = HomeDesign.Header)
            .padding(start = HomeDesign.Gutter, end = HomeDesign.Gutter, top = 26.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(48.dp).clip(CircleShape).background(avatarRing)
                .then(
                    if (onAvatarClick == null) Modifier
                    else Modifier.clickable(role = Role.Button, onClick = onAvatarClick)
                        .semantics { contentDescription = profileLabel }
                )
                .padding(2.dp).clip(CircleShape).background(HomeDesign.Artwork),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Person, null, tint = HomeDesign.Muted, modifier = Modifier.size(24.dp))
            if (avatarUrl.isNotBlank()) {
                AsyncImage(avatarUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        Column(Modifier.weight(1f)) {
            if (subtitle != null) {
                Text(subtitle, color = HomeDesign.Muted, fontSize = 12.sp, lineHeight = 16.sp)
            }
            Text(
                title, Modifier.semantics { heading() },
                color = if (browseStyle) Color.White else HomeDesign.Text,
                fontSize = 24.sp, lineHeight = 28.sp,
                fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp,
                maxLines = 2, overflow = TextOverflow.Ellipsis
            )
        }
        trailingContent()
    }
}

@Composable
internal fun GrandSoniqHeaderAction(
    onClick: (() -> Unit)? = null,
    browseStyle: Boolean = false,
    icon: @Composable () -> Unit
) {
    Box(
        Modifier.size(if (browseStyle) 48.dp else 44.dp).clip(CircleShape)
            .background(if (browseStyle) BrowseDesign.Surface2 else Color.White.copy(alpha = 0.08f))
            .border(1.dp, if (browseStyle) BrowseDesign.Border else Color.White.copy(alpha = 0.12f), CircleShape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center
    ) { icon() }
}
