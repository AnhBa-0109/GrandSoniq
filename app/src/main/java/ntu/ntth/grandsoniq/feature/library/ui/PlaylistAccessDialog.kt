package ntu.ntth.grandsoniq.feature.library.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.model.*
import ntu.ntth.grandsoniq.core.ui.AccessOptions
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons
import ntu.ntth.grandsoniq.feature.library.viewmodel.PlaylistDetailUiState
import ntu.ntth.grandsoniq.ui.theme.*

@Composable
internal fun PlaylistAccessDialog(
    original: Playlist, state: PlaylistDetailUiState, loadPeople: suspend () -> List<PlaylistMember>,
    dismiss: () -> Unit, save: (PlaylistAccessChange) -> Unit
) {
    PlaylistAccessSheet(
        initialMode = if (state.inviteMode && !original.isPublic) PlaylistAccess.LIMITED else original.access,
        initial = original.invitedRoles(), original = original, known = state.members,
        invite = state.inviteMode, busy = state.savingAccess, error = state.accessError,
        loadPeople = loadPeople, dismiss = dismiss, save = save
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaylistAccessSheet(
    initialMode: PlaylistAccess, initial: Map<String, PlaylistRole>,
    original: Playlist? = null, known: List<PlaylistMember> = emptyList(),
    invite: Boolean = false, busy: Boolean = false, error: String? = null,
    loadPeople: suspend () -> List<PlaylistMember>, dismiss: () -> Unit, save: (PlaylistAccessChange) -> Unit
) {
    var mode by remember { mutableStateOf(initialMode) }
    var roles by remember { mutableStateOf(initial) }
    var query by remember { mutableStateOf("") }
    var confirming by remember { mutableStateOf(false) }
    var candidates by remember { mutableStateOf<List<PlaylistMember>?>(null) }
    var loadError by remember { mutableIntStateOf(0) }
    var attempt by remember { mutableIntStateOf(0) }
    val showPeople = mode == PlaylistAccess.LIMITED ||
        mode == PlaylistAccess.PUBLIC && (invite || initial.isNotEmpty() || roles.isNotEmpty())
    val grants = if (showPeople) roles else emptyMap()
    val removed = (initial.keys - grants.keys).size
    val changed = original == null || mode != original.access || grants != initial
    val valid = mode != PlaylistAccess.LIMITED || grants.isNotEmpty()
    val people = remember(known, candidates, query, initial) {
        (known + candidates.orEmpty() + initial.map { (id, role) -> PlaylistMember(id, id, role = role) })
            .distinctBy { it.uid }.filter { it.uid != original?.ownerId &&
                (it.displayName.contains(query.trim(), true) || it.uid.contains(query.trim(), true)) }
            .sortedByDescending { it.uid in initial }
    }
    LaunchedEffect(showPeople, attempt) {
        if (!showPeople || candidates != null) return@LaunchedEffect
        loadError = 0
        try { candidates = loadPeople() }
        catch (e: CancellationException) { throw e }
        catch (_: SecurityException) { loadError = R.string.playlist_err_login_create }
        catch (_: Exception) { loadError = R.string.playlist_people_error }
    }
    ModalBottomSheet(
        onDismissRequest = { if (!busy) dismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = GrandSoniqPanel, contentColor = GrandSoniqTextPrimary
    ) {
        Column(Modifier.fillMaxWidth().imePadding().padding(horizontal = 20.dp)) {
            Text(stringResource(if (original == null) R.string.playlist_choose_people else R.string.playlist_access),
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            original?.let { Text(it.name, color = GrandSoniqTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            LazyColumn(Modifier.weight(1f, fill = false).fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (original != null) item { AccessOptions(mode, !busy) { mode = it } }
                if (showPeople) {
                    item {
                        Text(stringResource(R.string.playlist_selected_count, roles.size),
                            color = GrandSoniqAccent, fontWeight = FontWeight.SemiBold)
                        Text(stringResource(if (mode == PlaylistAccess.PUBLIC) R.string.playlist_public_invite
                            else R.string.playlist_editor_hint), color = GrandSoniqTextMuted,
                            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 8.dp))
                        OutlinedTextField(query, { query = it }, enabled = !busy,
                            placeholder = { Text(stringResource(R.string.playlist_people_search), maxLines = 1,
                                overflow = TextOverflow.Ellipsis) },
                            leadingIcon = { Icon(GrandSoniqIcons.Search, null) },
                            shape = RoundedCornerShape(18.dp), singleLine = true,
                            modifier = Modifier.fillMaxWidth())
                        if (loadError != 0) {
                            Text(stringResource(loadError), Modifier.padding(vertical = 10.dp), color = GrandSoniqError)
                            if (loadError == R.string.playlist_people_error) {
                                TextButton(onClick = { attempt++ }) { Text(stringResource(R.string.common_retry)) }
                            }
                        } else if (candidates == null) {
                            LinearProgressIndicator(Modifier.fillMaxWidth(), color = GrandSoniqAccent)
                        } else if (people.isEmpty()) {
                            Text(stringResource(if (query.isBlank()) R.string.playlist_no_people else R.string.playlist_no_match),
                                Modifier.padding(vertical = 14.dp), color = GrandSoniqTextMuted)
                        }
                    }
                    items(people, key = { it.uid }) { person ->
                        PersonAccessRow(person, roles[person.uid], !busy) { role ->
                            roles = if (role == null) roles - person.uid else roles + (person.uid to role)
                            if (roles.isEmpty() && mode == PlaylistAccess.LIMITED && original?.access == PlaylistAccess.LIMITED) {
                                mode = PlaylistAccess.PRIVATE
                                query = ""
                            }
                        }
                    }
                }
            }
            error?.let { Text(it, color = GrandSoniqError) }
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = dismiss, enabled = !busy, modifier = Modifier.weight(1f).heightIn(min = 50.dp)) {
                    Text(stringResource(R.string.common_cancel), color = GrandSoniqTextPrimary)
                }
                Button(enabled = !busy && changed && valid, modifier = Modifier.weight(1f).heightIn(min = 50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GrandSoniqAccent, contentColor = GrandSoniqOnAccent),
                    onClick = {
                        if (original != null && (removed > 0 || original.isPublic && mode != PlaylistAccess.PUBLIC))
                            confirming = true
                        else save(PlaylistAccessChange(mode, grants))
                    }) {
                    if (busy) CircularProgressIndicator(Modifier.size(18.dp))
                    else Text(stringResource(if (original == null) R.string.playlist_done else R.string.common_save),
                        fontWeight = FontWeight.Bold)
                }
            }
        }
    }
    if (confirming) {
        AlertDialog(onDismissRequest = { confirming = false }, containerColor = GrandSoniqPanel,
            title = { Text(stringResource(mode.label)) },
            text = { Text(when {
                removed == 0 -> stringResource(R.string.playlist_narrow)
                mode == PlaylistAccess.PUBLIC || mode == PlaylistAccess.FRIENDS ->
                    stringResource(R.string.playlist_remove_roles, removed)
                else -> stringResource(R.string.playlist_revoke, removed)
            }) },
            dismissButton = { TextButton(onClick = { confirming = false }) { Text(stringResource(R.string.common_cancel)) } },
            confirmButton = { Button(onClick = {
                confirming = false
                save(PlaylistAccessChange(mode, grants))
            }) { Text(stringResource(R.string.common_save)) } })
    }
}

@Composable
private fun PersonAccessRow(person: PlaylistMember, role: PlaylistRole?, enabled: Boolean, change: (PlaylistRole?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
        .background(if (role == null) GrandSoniqElevated else GrandSoniqAccent.copy(alpha = .08f))
        .clickable(enabled = enabled) { change(if (role == null) PlaylistRole.LISTENER else null) }
        .padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(42.dp).clip(CircleShape).background(GrandSoniqArtworkBg), contentAlignment = Alignment.Center) {
            Text(person.displayName.take(1).uppercase(), color = GrandSoniqAccent)
            if (person.avatarUrl.isNotBlank()) AsyncImage(person.avatarUrl, null, Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop)
        }
        Column(Modifier.weight(1f)) {
            Text(person.displayName, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
            if (role != null) Box {
                Row(Modifier.clip(RoundedCornerShape(10.dp)).clickable(enabled = enabled) { expanded = true }
                    .heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(role.displayNameRes), color = GrandSoniqAccent, style = MaterialTheme.typography.labelLarge)
                    Icon(GrandSoniqIcons.ArrowDropDown, stringResource(R.string.playlist_choose_role, person.displayName),
                        tint = GrandSoniqAccent)
                }
                DropdownMenu(expanded, { expanded = false }) {
                    PlaylistRole.assignableRoles.forEach { option ->
                        DropdownMenuItem(text = { Text(stringResource(option.displayNameRes)) },
                            onClick = { change(option); expanded = false })
                    }
                }
            }
        }
        Checkbox(role != null, { change(if (it) PlaylistRole.LISTENER else null) }, enabled = enabled,
            colors = CheckboxDefaults.colors(checkedColor = GrandSoniqAccent, checkmarkColor = GrandSoniqOnAccent))
    }
}
