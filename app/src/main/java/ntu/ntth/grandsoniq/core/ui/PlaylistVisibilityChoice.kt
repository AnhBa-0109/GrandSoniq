package ntu.ntth.grandsoniq.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.model.*
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons
import ntu.ntth.grandsoniq.feature.library.ui.PlaylistAccessSheet
import ntu.ntth.grandsoniq.feature.library.viewmodel.PlaylistInviteViewModel
import ntu.ntth.grandsoniq.ui.theme.*

internal val PlaylistAccess.icon get() = when (this) {
    PlaylistAccess.PUBLIC -> GrandSoniqIcons.Public
    PlaylistAccess.PRIVATE -> GrandSoniqIcons.Lock
    PlaylistAccess.FRIENDS -> GrandSoniqIcons.Friends
    PlaylistAccess.LIMITED -> GrandSoniqIcons.PersonAdd
}

@Composable
internal fun AccessOptions(selected: PlaylistAccess?, enabled: Boolean, choose: (PlaylistAccess) -> Unit) {
    Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(PlaylistAccess.PUBLIC, PlaylistAccess.PRIVATE, PlaylistAccess.FRIENDS, PlaylistAccess.LIMITED)
            .chunked(2).forEach { choices ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    choices.forEach { choice ->
                        val active = choice == selected
                        val shape = RoundedCornerShape(16.dp)
                        val tint = if (active) GrandSoniqAccent else GrandSoniqTextPrimary
                        Row(
                            Modifier.weight(1f).fillMaxHeight().heightIn(min = 56.dp).clip(shape)
                                .background(if (active) GrandSoniqAccent.copy(alpha = .11f) else GrandSoniqElevated)
                                .border(1.dp, if (active) GrandSoniqAccent else GrandSoniqDivider, shape)
                                .selectable(active, enabled, Role.RadioButton) { choose(choice) }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(choice.icon, null, Modifier.size(18.dp), tint = tint)
                            Text(stringResource(choice.label), Modifier.weight(1f), fontSize = 13.sp,
                                lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, color = tint)
                        }
                    }
                }
            }
        if (selected != null) Text(stringResource(when (selected) {
            PlaylistAccess.PUBLIC -> R.string.playlist_everyone
            PlaylistAccess.PRIVATE -> R.string.playlist_only_me
            PlaylistAccess.FRIENDS -> R.string.playlist_friends_hint
            PlaylistAccess.LIMITED -> R.string.playlist_limited_hint
        }), color = GrandSoniqTextMuted, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun PlaylistVisibilityChoice(selected: PlaylistAccessChange?, enabled: Boolean, onSelect: (PlaylistAccessChange) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.playlist_access_question), color = GrandSoniqTextPrimary,
            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        AccessOptions(selected?.mode, enabled) { mode ->
            focus.clearFocus()
            if (mode == PlaylistAccess.LIMITED) picking = true else onSelect(PlaylistAccessChange(mode))
        }
        if (selected?.mode == PlaylistAccess.LIMITED) {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                .clickable(enabled = enabled) { picking = true }.padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.playlist_selected_count, selected.grants.size),
                    Modifier.weight(1f), color = GrandSoniqAccent, fontWeight = FontWeight.SemiBold)
                Icon(GrandSoniqIcons.ArrowForward, null, tint = GrandSoniqAccent)
            }
        }
    }
    if (picking) {
        val vm: PlaylistInviteViewModel = hiltViewModel()
        PlaylistAccessSheet(
            initialMode = PlaylistAccess.LIMITED, initial = selected?.grants.orEmpty(),
            loadPeople = vm::load, dismiss = { picking = false },
            save = { onSelect(it); picking = false }
        )
    }
}
