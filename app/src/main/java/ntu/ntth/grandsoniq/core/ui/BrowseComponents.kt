package ntu.ntth.grandsoniq.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import ntu.ntth.grandsoniq.ui.theme.MontserratFontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.ui.theme.BrowseDesign
import ntu.ntth.grandsoniq.ui.theme.HomeDesign
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons

internal fun Modifier.browseBackdrop(): Modifier = drawWithCache {
    val brush = Brush.verticalGradient(
        listOf(BrowseDesign.BackgroundTop, BrowseDesign.Background),
        endY = 260.dp.toPx()
    )
    onDrawBehind { drawRect(brush) }
}

internal fun Modifier.browseSurface(
    shape: RoundedCornerShape,
    color: Color = BrowseDesign.Surface1
): Modifier = clip(shape).background(color).border(1.dp, BrowseDesign.Border, shape)

@Composable
internal fun BrowseSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    actionColor: Color = BrowseDesign.Muted,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 44.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title, Modifier.weight(1f).semantics { heading() },
            color = Color.White, fontSize = 22.sp, lineHeight = 30.sp,
            fontWeight = FontWeight.ExtraBold
        )
        if (action != null && onAction != null) {
            Box(
                Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button, onClick = onAction).padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(action, color = actionColor, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
internal fun BrowseSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    showClear: Boolean = false
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth().browseSurface(CircleShape, BrowseDesign.Surface2),
        singleLine = true,
        textStyle = TextStyle(color = Color.White, fontSize = 15.sp, fontFamily = MontserratFontFamily),
        cursorBrush = SolidColor(BrowseDesign.Lime),
        keyboardOptions = keyboardOptions
    ) { field ->
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp)
                .padding(start = 18.dp, end = if (showClear && value.isNotEmpty()) 6.dp else 18.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(GrandSoniqIcons.Search, null, tint = BrowseDesign.Muted, modifier = Modifier.size(24.dp))
            Box(Modifier.weight(1f).padding(vertical = 8.dp)) {
                if (value.isEmpty()) {
                    Text(hint, color = BrowseDesign.Muted, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                field()
            }
            if (showClear && value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }, modifier = Modifier.size(44.dp)) {
                    Icon(GrandSoniqIcons.Close, stringResource(R.string.common_delete), tint = BrowseDesign.Muted)
                }
            }
        }
    }
}

@Composable
internal fun BrowseChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = 44.dp).clip(CircleShape)
            .background(if (selected) BrowseDesign.Lime else BrowseDesign.Surface2)
            .then(if (selected) Modifier else Modifier.border(1.dp, BrowseDesign.Border, CircleShape))
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label, color = if (selected) BrowseDesign.OnLime else Color.White,
            fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1, softWrap = false
        )
    }
}

@Composable
internal fun BrowseSwitchIndicator(checked: Boolean) {
    // The parent row supplies toggleable semantics and the touch target.
    Box(
        Modifier.size(width = 56.dp, height = 32.dp).clip(CircleShape)
            .background(if (checked) BrowseDesign.Lime else BrowseDesign.Surface2)
            .then(if (checked) Modifier else Modifier.border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape))
            .padding(horizontal = 4.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(Modifier.size(24.dp).background(if (checked) BrowseDesign.OnLime else BrowseDesign.Muted, CircleShape))
    }
}

@Composable
internal fun BrowseVerifiedBadge() {
    Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
        Icon(GrandSoniqIcons.Verified, stringResource(R.string.album_verified_artist_desc),
            tint = BrowseDesign.Lime, modifier = Modifier.size(18.dp))
        Icon(GrandSoniqIcons.Check, null, tint = BrowseDesign.OnLime, modifier = Modifier.size(9.dp))
    }
}

@Composable
internal fun BrowseEmptyState(
    message: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    title: String? = null
) {
    Column(
        modifier.fillMaxWidth().drawWithCache {
            val stroke = 1.5.dp.toPx()
            val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))
            onDrawBehind {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.18f),
                    topLeft = Offset(stroke / 2f, stroke / 2f),
                    size = Size(size.width - stroke, size.height - stroke),
                    cornerRadius = CornerRadius(20.dp.toPx()),
                    style = Stroke(width = stroke, pathEffect = dash)
                )
            }
        }.padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.size(48.dp).background(BrowseDesign.Surface2, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = BrowseDesign.Lime, modifier = Modifier.size(24.dp))
        }
        if (title != null) {
            Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        }
        Text(message, color = BrowseDesign.Muted, fontSize = 14.sp, lineHeight = 22.sp, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun BrowsePremiumBadge(
    modifier: Modifier = Modifier,
    containerColor: Color = BrowseDesign.Lime.copy(alpha = 0.16f),
    contentColor: Color = BrowseDesign.Lime,
    borderColor: Color = BrowseDesign.Lime.copy(alpha = 0.4f)
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(containerColor)
            .then(
                if (borderColor.alpha > 0f) {
                    Modifier.border(1.dp, borderColor, RoundedCornerShape(50))
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 7.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = GrandSoniqIcons.Premium,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(11.dp)
        )
        Text(
            text = stringResource(R.string.ai_playlist_premium_badge),
            color = contentColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
internal fun AiPlaylistDiscoverHeroBanner(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = HomeDesign.DnaHeight)
            .clip(HomeDesign.DnaShape)
            .drawWithCache {
                val gradient = Brush.linearGradient(
                    colors = listOf(HomeDesign.Lime, HomeDesign.DnaMint),
                    end = Offset(size.width, size.height * 1.4f)
                )
                val bar = 8.dp.toPx()
                val gap = 5.dp.toPx()
                val heights = floatArrayOf(20f, 36f, 54f, 68f, 51f, 33f, 19f)
                onDrawBehind {
                    drawRect(gradient)
                    val left = size.width - 30.dp.toPx() - (bar + gap) * heights.size
                    heights.forEachIndexed { index, height ->
                        val pixels = height.dp.toPx()
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.5f),
                            topLeft = Offset(left + index * (bar + gap), (size.height - pixels) / 2f),
                            size = Size(bar, pixels),
                            cornerRadius = CornerRadius(bar / 2f)
                        )
                    }
                }
            }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .background(HomeDesign.OnLime, HomeDesign.IconTileShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = GrandSoniqIcons.Sparkle,
                contentDescription = null,
                tint = HomeDesign.Lime,
                modifier = Modifier.size(30.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.ai_playlist_eyebrow),
                    color = HomeDesign.DnaMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.6.sp,
                    maxLines = 1
                )
                BrowsePremiumBadge(
                    containerColor = HomeDesign.OnLime,
                    contentColor = HomeDesign.Lime,
                    borderColor = Color.Transparent
                )
            }
            Text(
                text = stringResource(R.string.ai_playlist_entry_title),
                color = HomeDesign.OnLime,
                fontSize = 18.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.ai_playlist_entry_subtitle),
                color = HomeDesign.DnaMuted,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .size(34.dp)
                .background(HomeDesign.OnLime, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = GrandSoniqIcons.ChevronRight,
                contentDescription = null,
                tint = HomeDesign.Lime
            )
        }
    }
}
