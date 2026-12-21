package ntu.ntth.grandsoniq.feature.governance.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.auth.AdminRole
import ntu.ntth.grandsoniq.core.auth.AppPermission
import ntu.ntth.grandsoniq.core.auth.PermissionCheckResult
import ntu.ntth.grandsoniq.core.auth.PermissionChecker
import ntu.ntth.grandsoniq.core.auth.TierQuotaConfig
import ntu.ntth.grandsoniq.core.common.GrandSoniqShareLinks
import ntu.ntth.grandsoniq.core.model.AuditLogEntry
import ntu.ntth.grandsoniq.core.model.FeedbackReport
import ntu.ntth.grandsoniq.core.model.PaymentOrderRecord
import ntu.ntth.grandsoniq.core.model.Publisher
import ntu.ntth.grandsoniq.core.model.PublisherStatus
import ntu.ntth.grandsoniq.core.model.ReportStatus
import ntu.ntth.grandsoniq.core.model.Subscription
import ntu.ntth.grandsoniq.core.model.User
import ntu.ntth.grandsoniq.core.ui.GrandSoniqArtwork
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons
import ntu.ntth.grandsoniq.feature.auth.ui.resolvePermissionDeniedMessage
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqError
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal enum class AdminSubSection(@param:StringRes val labelRes: Int) {
    USERS(R.string.gov_sub_users),
    TIER_POLICIES(R.string.gov_sub_tiers),
    ORDERS_FEEDBACK(R.string.gov_sub_orders),
    AUDIT_LOGS(R.string.gov_sub_audit_logs)
}

private const val SYSTEM_DEFAULT_AVATAR_URL = "${GrandSoniqShareLinks.BASE_HTTPS_URL}/logo.svg"

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AdminGovernanceSection(
    user: User?,
    tierConfig: TierQuotaConfig,
    managedUsers: List<User>,
    publishers: List<Publisher>,
    reports: List<FeedbackReport>,
    subscriptions: List<Subscription>,
    paymentOrders: List<PaymentOrderRecord>,
    auditLogs: List<AuditLogEntry>,
    onUploadImage: suspend (Uri, String) -> Result<String>,
    onToggleLock: (User) -> Unit,
    onToggleRole: (User, AdminRole) -> Unit,
    onCreateAccount: (email: String, password: String, displayName: String, roles: Set<AdminRole>, publisherName: String, avatarUrl: String) -> Unit = { _, _, _, _, _, _ -> },
    onTogglePublisherStatus: (Publisher) -> Unit,
    onCreatePublisher: (name: String, representativeUid: String, logoUrl: String) -> Unit = { _, _, _ -> },
    onUpdateTierPolicies: (TierQuotaConfig) -> Unit,
    onResolveReport: (FeedbackReport) -> Unit,
    initialSection: AdminSubSection = AdminSubSection.USERS,
    initialUserRoleFilter: String = "all",
    selectedSection: AdminSubSection? = null,
    onSelectSection: ((AdminSubSection) -> Unit)? = null,
    showSectionTabs: Boolean = true
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val canAdmin = PermissionChecker.check(user, AppPermission.MANAGE_USERS_AND_ROLES)
    if (canAdmin is PermissionCheckResult.Denied) {
        RoleGateNotice(resolvePermissionDeniedMessage(context, canAdmin))
        return
    }

    var localSection by remember { mutableStateOf(initialSection) }
    val section = selectedSection ?: localSection
    val setSection: (AdminSubSection) -> Unit = { next ->
        if (onSelectSection != null) onSelectSection(next) else localSection = next
    }
    var userSearchQuery by remember { mutableStateOf("") }
    var userRoleFilter by remember { mutableStateOf(initialUserRoleFilter) }
    var logSearchQuery by remember { mutableStateOf("") }
    var isUploadingImage by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        GovernanceSectionCard(title = stringResource(R.string.gov_dashboard_admin_title)) {
            val lockedCount = remember(managedUsers) { managedUsers.count { it.accountStatus == "locked" } }
            val openReportsCount = remember(reports) { reports.count { it.status == ReportStatus.OPEN || it.status == ReportStatus.IN_REVIEW } }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GovernanceKpiTile(stringResource(R.string.gov_kpi_users), managedUsers.size.toString(), Modifier.weight(1f))
                GovernanceKpiTile(stringResource(R.string.gov_kpi_locked), lockedCount.toString(), Modifier.weight(1f))
                GovernanceKpiTile(stringResource(R.string.gov_kpi_publishers), publishers.size.toString(), Modifier.weight(1f))
                GovernanceKpiTile(stringResource(R.string.gov_kpi_open_reports), openReportsCount.toString(), Modifier.weight(1f))
            }
        }
        if (showSectionTabs) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AdminSubSection.entries) { item ->
                    GovernanceChip(
                        label = stringResource(item.labelRes),
                        selected = section == item,
                        onClick = { setSection(item) }
                    )
                }
            }
        }

        when (section) {
            AdminSubSection.USERS -> {
                var showCreateAccountForm by remember { mutableStateOf(false) }
                var newAccountRoleType by remember {
                    mutableStateOf(
                        when (userRoleFilter) {
                            "publisher" -> "publisher"
                            "editor" -> "editor"
                            else -> "user"
                        }
                    )
                }
                var newAccountName by remember { mutableStateOf("") }
                var newAccountEmail by remember { mutableStateOf("") }
                var newAccountPassword by remember { mutableStateOf("") }
                var newAccountAvatarUrl by remember { mutableStateOf("") }
                var showNewPassword by remember { mutableStateOf(false) }

                val accountAvatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
                    if (uri != null) {
                        scope.launch {
                            isUploadingImage = true
                            onUploadImage(uri, "grandsoniq/avatars").onSuccess { newAccountAvatarUrl = it }
                            isUploadingImage = false
                        }
                    }
                }

                val publisherByRepUid = remember(publishers) {
                    publishers.associateBy { it.representativeUid }
                }
                val publisherById = remember(publishers) {
                    publishers.associateBy { it.id }
                }

                val roleCounts = remember(managedUsers) {
                    mapOf(
                        "all" to managedUsers.size,
                        "user" to managedUsers.count { it.adminRoles.isEmpty() && it.representedPublishers.isEmpty() },
                        "publisher" to managedUsers.count { AdminRole.PUBLISHER in it.adminRoles || it.representedPublishers.isNotEmpty() },
                        "editor" to managedUsers.count { AdminRole.EDITOR in it.adminRoles },
                        "artist" to managedUsers.count { AdminRole.ARTIST in it.adminRoles },
                        "admin" to managedUsers.count { AdminRole.ADMIN in it.adminRoles },
                        "locked" to managedUsers.count { it.accountStatus == "locked" }
                    )
                }

                val filteredUsers = remember(managedUsers, userSearchQuery, userRoleFilter) {
                    val q = userSearchQuery.trim().lowercase()
                    managedUsers.filter { u ->
                        val matchesQuery = q.isEmpty() ||
                            u.email.lowercase().contains(q) ||
                            u.displayName.lowercase().contains(q)
                        val matchesFilter = when (userRoleFilter) {
                            "user" -> u.adminRoles.isEmpty() && u.representedPublishers.isEmpty()
                            "publisher" -> AdminRole.PUBLISHER in u.adminRoles || u.representedPublishers.isNotEmpty()
                            "editor" -> AdminRole.EDITOR in u.adminRoles
                            "artist" -> AdminRole.ARTIST in u.adminRoles
                            "admin" -> AdminRole.ADMIN in u.adminRoles
                            "locked" -> u.accountStatus == "locked"
                            else -> true
                        }
                        matchesQuery && matchesFilter
                    }
                }
                GovernanceSectionCard(title = stringResource(R.string.gov_create_account_card_title)) {
                    OutlinedButton(
                        onClick = {
                            if (!showCreateAccountForm) {
                                newAccountRoleType = when (userRoleFilter) {
                                    "publisher" -> "publisher"
                                    "editor" -> "editor"
                                    else -> "user"
                                }
                            }
                            showCreateAccountForm = !showCreateAccountForm
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(
                                if (showCreateAccountForm) R.string.gov_confirm_cancel else R.string.gov_create_account_toggle_btn
                            ),
                            fontSize = 12.sp,
                            color = GrandSoniqAccent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (showCreateAccountForm) {
                        PickerLabelText(stringResource(R.string.gov_create_account_type_label))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val accountTypes = listOf(
                                "user" to R.string.gov_account_type_user,
                                "publisher" to R.string.gov_account_type_publisher,
                                "editor" to R.string.gov_account_type_editor
                            )
                            accountTypes.forEach { (key, labelRes) ->
                                GovernanceChip(
                                    label = stringResource(labelRes),
                                    selected = newAccountRoleType == key,
                                    onClick = { newAccountRoleType = key }
                                )
                            }
                        }
                        val effectivePreviewAvatar = newAccountAvatarUrl.ifBlank { SYSTEM_DEFAULT_AVATAR_URL }
                        GovernanceItemCard {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                GrandSoniqArtwork(
                                    url = effectivePreviewAvatar,
                                    modifier = Modifier.size(44.dp),
                                    shape = CircleShape,
                                    fallbackIcon = GrandSoniqIcons.Person
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = newAccountName.trim().ifBlank {
                                            stringResource(
                                                if (newAccountRoleType == "publisher") {
                                                    R.string.gov_create_account_pub_display_label
                                                } else {
                                                    R.string.gov_create_account_name_label
                                                }
                                            )
                                        },
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = GrandSoniqTextPrimary
                                    )
                                    Text(
                                        text = if (newAccountAvatarUrl.isBlank()) {
                                            stringResource(R.string.gov_create_account_default_avatar_hint)
                                        } else {
                                            newAccountEmail.trim().ifBlank { stringResource(R.string.gov_preview_section_label) }
                                        },
                                        fontSize = 11.sp,
                                        color = GrandSoniqTextMuted
                                    )
                                }
                                TextButton(
                                    enabled = !isUploadingImage,
                                    onClick = {
                                        accountAvatarPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                ) {
                                    Text(
                                        text = stringResource(R.string.gov_pick_avatar_btn),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = GrandSoniqAccent
                                    )
                                }
                            }
                        }
                        GovernanceField(
                            value = newAccountName,
                            onValueChange = { newAccountName = it },
                            label = stringResource(
                                if (newAccountRoleType == "publisher") {
                                    R.string.gov_create_account_pub_display_label
                                } else {
                                    R.string.gov_create_account_name_label
                                }
                            )
                        )
                        GovernanceField(
                            value = newAccountEmail,
                            onValueChange = { newAccountEmail = it },
                            label = stringResource(R.string.gov_create_account_email_label)
                        )
                        GovernanceField(
                            value = newAccountPassword,
                            onValueChange = { newAccountPassword = it },
                            label = stringResource(R.string.gov_create_account_password_label),
                            visualTransformation = if (showNewPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showNewPassword = !showNewPassword }) {
                                    Icon(
                                        imageVector = if (showNewPassword) GrandSoniqIcons.VisibilityOff else GrandSoniqIcons.Visibility,
                                        contentDescription = null,
                                        tint = GrandSoniqTextMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        )
                        val isEmailValid = newAccountEmail.trim().contains("@") && newAccountEmail.trim().contains(".")
                        val canCreate = newAccountName.trim().isNotBlank() && isEmailValid && newAccountPassword.length >= 6 && !isUploadingImage
                        PrimaryActionButton(
                            text = stringResource(R.string.gov_create_account_submit_btn),
                            enabled = canCreate,
                            onClick = {
                                val targetRoles = when (newAccountRoleType) {
                                    "publisher" -> setOf(AdminRole.PUBLISHER)
                                    "editor" -> setOf(AdminRole.EDITOR)
                                    else -> emptySet()
                                }
                                val cleanDisplayName = newAccountName.trim()
                                val finalAvatar = newAccountAvatarUrl.trim().ifBlank { SYSTEM_DEFAULT_AVATAR_URL }
                                onCreateAccount(
                                    newAccountEmail.trim(),
                                    newAccountPassword,
                                    cleanDisplayName,
                                    targetRoles,
                                    if (newAccountRoleType == "publisher") cleanDisplayName else "",
                                    finalAvatar
                                )
                                newAccountName = ""
                                newAccountEmail = ""
                                newAccountPassword = ""
                                newAccountAvatarUrl = ""
                                showCreateAccountForm = false
                            }
                        )
                    }
                }
                GovernanceSectionCard(title = stringResource(R.string.gov_users_header, filteredUsers.size)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val filters = listOf(
                            "all" to R.string.gov_user_filter_all,
                            "user" to R.string.gov_user_filter_listeners,
                            "publisher" to R.string.gov_user_filter_publishers,
                            "editor" to R.string.gov_user_filter_editors,
                            "artist" to R.string.gov_user_filter_artists,
                            "admin" to R.string.gov_user_filter_admins,
                            "locked" to R.string.gov_user_filter_locked
                        )
                        items(filters, key = { it.first }) { (key, labelRes) ->
                            val count = roleCounts[key] ?: 0
                            GovernanceChip(
                                label = "${stringResource(labelRes)} ($count)",
                                selected = userRoleFilter == key,
                                onClick = { userRoleFilter = key }
                            )
                        }
                    }
                    GovernanceField(
                        value = userSearchQuery,
                        onValueChange = { userSearchQuery = it },
                        label = stringResource(R.string.gov_search_users_hint),
                        leadingIcon = GrandSoniqIcons.Search
                    )
                    if (filteredUsers.isEmpty()) {
                        Text(
                            text = stringResource(R.string.gov_empty_role_users),
                            fontSize = 12.sp,
                            color = GrandSoniqTextMuted
                        )
                    }
                    filteredUsers.forEach { target ->
                        val linkedPub = publisherByRepUid[target.uid]
                            ?: target.representedPublishers.firstOrNull()?.let { publisherById[it.id] ?: it }
                        val resolvedTitle = if (AdminRole.PUBLISHER in target.adminRoles && linkedPub != null) {
                            linkedPub.name.ifBlank { target.displayName.ifBlank { target.email } }
                        } else {
                            target.displayName.ifBlank { target.email }
                        }
                        GovernanceItemCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    GrandSoniqArtwork(
                                        url = target.avatarUrl.ifBlank { SYSTEM_DEFAULT_AVATAR_URL },
                                        modifier = Modifier.size(40.dp),
                                        shape = CircleShape,
                                        fallbackIcon = GrandSoniqIcons.Person
                                    )
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            resolvedTitle,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = GrandSoniqTextPrimary
                                        )
                                        val tierText = if (target.adminRoles.any { it.isExemptFromPremium }) {
                                            stringResource(R.string.gov_user_role_exempt_tier)
                                        } else {
                                            target.listeningTier
                                        }
                                        Text(
                                            "${target.email} · $tierText",
                                            fontSize = 11.sp,
                                            color = GrandSoniqTextMuted
                                        )
                                        if (linkedPub != null) {
                                            Text(
                                                text = stringResource(
                                                    R.string.gov_pub_linked_org_status,
                                                    linkedPub.name,
                                                    stringResource(linkedPub.status.displayNameRes)
                                                ),
                                                fontSize = 11.sp,
                                                color = if (linkedPub.isActive) GrandSoniqAccent else GrandSoniqError
                                            )
                                        }
                                    }
                                    StatusBadge(
                                        label = target.accountStatus,
                                        isPositive = target.accountStatus != "locked",
                                        isError = target.accountStatus == "locked"
                                    )
                                    if (target.uid != user?.uid) {
                                        Spacer(Modifier.width(4.dp))
                                        TextButton(onClick = { onToggleLock(target) }) {
                                            Text(
                                                text = stringResource(if (target.accountStatus == "locked") R.string.gov_unlock_btn else R.string.gov_lock_btn),
                                                color = if (target.accountStatus == "locked") GrandSoniqAccent else GrandSoniqError,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    AdminRole.governanceRoles.forEach { role ->
                                        val held = role in target.adminRoles
                                        GovernanceChip(
                                            label = stringResource(role.displayNameRes),
                                            selected = held,
                                            onClick = { onToggleRole(target, role) }
                                        )
                                    }
                                    if (linkedPub != null) {
                                        GovernanceChip(
                                            label = stringResource(
                                                if (linkedPub.isActive) R.string.gov_pub_suspend_btn else R.string.gov_pub_activate_btn
                                            ),
                                            selected = linkedPub.isActive,
                                            onClick = { onTogglePublisherStatus(linkedPub) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (userRoleFilter == "publisher") {
                        val matchedRepIds = filteredUsers.mapTo(mutableSetOf()) { it.uid }
                        val standalonePubs = publishers.filter { it.representativeUid !in matchedRepIds }
                        standalonePubs.forEach { pub ->
                            val repDisplay = managedUsers.firstOrNull { it.uid == pub.representativeUid }
                                ?.let { it.email.ifBlank { it.displayName } }
                                .orEmpty()
                            GovernanceItemCard {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    GrandSoniqArtwork(
                                        url = pub.logoUrl.ifBlank { SYSTEM_DEFAULT_AVATAR_URL },
                                        modifier = Modifier.size(38.dp),
                                        shape = RoundedCornerShape(8.dp),
                                        fallbackIcon = GrandSoniqIcons.Album
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(pub.name, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = GrandSoniqTextPrimary)
                                        Text(
                                            "${repDisplay.ifBlank { pub.name }} · ${stringResource(pub.status.displayNameRes)}",
                                            fontSize = 11.sp,
                                            color = GrandSoniqTextMuted
                                        )
                                    }
                                    TextButton(onClick = { onTogglePublisherStatus(pub) }) {
                                        Text(
                                            text = stringResource(if (pub.isActive) R.string.gov_pub_suspend_btn else R.string.gov_pub_activate_btn),
                                            color = if (pub.isActive) GrandSoniqError else GrandSoniqAccent,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AdminSubSection.TIER_POLICIES -> {
                TierPoliciesEditorCard(
                    tierConfig = tierConfig,
                    onUpdateTierPolicies = onUpdateTierPolicies
                )
            }

            AdminSubSection.ORDERS_FEEDBACK -> {
                GovernanceSectionCard(title = stringResource(R.string.gov_orders_header, subscriptions.size, paymentOrders.size)) {
                    subscriptions.forEach { sub ->
                        val ownerEmail = managedUsers.firstOrNull { it.uid == sub.userId }?.email.orEmpty()
                        GovernanceItemCard {
                            Column {
                                Text("${sub.planType} · ${sub.amount} ${sub.currency} · ${sub.status}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = GrandSoniqTextPrimary)
                                Text(ownerEmail.ifBlank { sub.planType }, fontSize = 11.sp, color = GrandSoniqTextMuted)
                            }
                        }
                    }
                    paymentOrders.forEach { ord ->
                        val ownerEmail = managedUsers.firstOrNull { it.uid == ord.userId }?.email.orEmpty()
                        GovernanceItemCard {
                            Column {
                                Text("${ord.amount} VND · ${ord.status}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = GrandSoniqTextPrimary)
                                Text("${ownerEmail.ifBlank { ord.provider }} · ${ord.provider}", fontSize = 11.sp, color = GrandSoniqTextMuted)
                            }
                        }
                    }
                }
                GovernanceSectionCard(title = stringResource(R.string.gov_reports_admin_header, reports.size)) {
                    reports.forEach { rep ->
                        GovernanceItemCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${rep.category}: ${rep.title.ifBlank { rep.targetType }}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = GrandSoniqTextPrimary)
                                    Text("${rep.content} · ${stringResource(rep.status.displayNameRes)}", fontSize = 11.sp, color = GrandSoniqTextMuted)
                                }
                                TextButton(onClick = { onResolveReport(rep) }) {
                                    Text(stringResource(R.string.gov_resolve_btn), color = GrandSoniqAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            AdminSubSection.AUDIT_LOGS -> {
                val filteredLogs = remember(auditLogs, logSearchQuery) {
                    val q = logSearchQuery.trim().lowercase()
                    if (q.isEmpty()) auditLogs
                    else auditLogs.filter {
                        it.action.lowercase().contains(q) ||
                            it.actorEmail.lowercase().contains(q) ||
                            it.targetType.lowercase().contains(q) ||
                            it.summary.lowercase().contains(q)
                    }
                }
                GovernanceSectionCard(title = stringResource(R.string.gov_audit_logs_header, filteredLogs.size)) {
                    GovernanceField(
                        value = logSearchQuery,
                        onValueChange = { logSearchQuery = it },
                        label = stringResource(R.string.gov_search_logs_hint),
                        leadingIcon = GrandSoniqIcons.Search
                    )
                    if (filteredLogs.isEmpty()) {
                        Text(stringResource(R.string.gov_audit_logs_empty), fontSize = 12.sp, color = GrandSoniqTextMuted)
                    }
                    filteredLogs.forEach { log ->
                        GovernanceItemCard {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    StatusBadge(label = log.action, isPositive = true)
                                    if (log.createdAt > 0L) {
                                        Text(
                                            text = remember(log.createdAt) {
                                                SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(log.createdAt))
                                            },
                                            fontSize = 10.sp,
                                            color = GrandSoniqTextMuted
                                        )
                                    }
                                }
                                Text(log.summary, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = GrandSoniqTextPrimary)
                                Text(
                                    "${log.targetType} · ${log.actorEmail.ifBlank { log.actorRoles.joinToString(",") }}",
                                    fontSize = 11.sp,
                                    color = GrandSoniqTextMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF111514, name = "Admin Governance")
@Composable
private fun AdminGovernanceSectionPreview() {
    AdminSubSectionPreviewShell(AdminSubSection.USERS)
}

@Preview(showBackground = true, backgroundColor = 0xFF111514, name = "Admin Governance - Publishers")
@Composable
private fun AdminGovernancePublishersPreview() {
    AdminSubSectionPreviewShell(AdminSubSection.USERS, initialUserRoleFilter = "publisher")
}

@Preview(showBackground = true, backgroundColor = 0xFF111514, name = "Admin Governance - Audit Logs")
@Composable
private fun AdminGovernanceAuditLogsPreview() {
    AdminSubSectionPreviewShell(AdminSubSection.AUDIT_LOGS)
}

@Composable
private fun AdminSubSectionPreviewShell(
    initialSection: AdminSubSection,
    initialUserRoleFilter: String = "all"
) {
    val adminUser = User(
        uid = "admin_001",
        displayName = "Quản trị viên",
        email = "admin@grandsoniq.com",
        listeningTier = "premium",
        adminRoles = listOf(AdminRole.ADMIN),
        accountStatus = "active"
    )
    val previewPublisher = Publisher(
        id = "pub_1",
        name = "M-TP Entertainment",
        representativeUid = "pub_user_001",
        isVerified = true,
        status = PublisherStatus.ACTIVE
    )
    val publisherUser = User(
        uid = "pub_user_001",
        displayName = "M-TP Entertainment",
        email = "publisher@grandsoniq.com",
        adminRoles = listOf(AdminRole.PUBLISHER),
        representedPublishers = listOf(previewPublisher),
        accountStatus = "active"
    )
    val editorUser = User(
        uid = "editor_001",
        displayName = "Minh Anh (Editor)",
        email = "editor@grandsoniq.com",
        adminRoles = listOf(AdminRole.EDITOR),
        accountStatus = "active"
    )
    val lockedUser = User(
        uid = "user_002",
        displayName = "Tài khoản vi phạm",
        email = "locked@grandsoniq.com",
        listeningTier = "free",
        accountStatus = "locked"
    )
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        Column(modifier = Modifier.background(GrandSoniqBackground).padding(16.dp)) {
            AdminGovernanceSection(
                user = adminUser,
                tierConfig = TierQuotaConfig(freeDailySkipLimit = 6),
                managedUsers = listOf(adminUser, publisherUser, editorUser, lockedUser),
                publishers = listOf(
                    Publisher(
                        id = "pub_1",
                        name = "M-TP Entertainment",
                        representativeUid = "pub_user_001",
                        isVerified = true,
                        status = PublisherStatus.ACTIVE
                    )
                ),
                reports = emptyList(),
                subscriptions = emptyList(),
                paymentOrders = emptyList(),
                auditLogs = listOf(
                    AuditLogEntry(
                        id = "log_1",
                        action = "APPROVE_SONG",
                        targetType = "songs",
                        summary = "Duyệt bài hát Chúng Ta Của Tương Lai",
                        actorEmail = "editor@grandsoniq.com",
                        createdAt = 1_766_200_000_000L
                    )
                ),
                onUploadImage = { _, _ -> Result.success("") },
                onToggleLock = {},
                onToggleRole = { _, _ -> },
                onTogglePublisherStatus = {},
                onCreatePublisher = { _, _, _ -> },
                onUpdateTierPolicies = {},
                onResolveReport = {},
                initialSection = initialSection,
                initialUserRoleFilter = initialUserRoleFilter
            )
        }
    }
}
