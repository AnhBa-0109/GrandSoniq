package ntu.ntth.grandsoniq.feature.privacy.viewmodel

import ntu.ntth.grandsoniq.core.auth.ListeningTier
import ntu.ntth.grandsoniq.core.model.AccountDeletionPolicyInfo
import ntu.ntth.grandsoniq.core.model.AccountDeletionResult
import ntu.ntth.grandsoniq.core.model.PersonalDataExportResult

data class PersonalDataUiState(
    val isSignedIn: Boolean = false,
    val ownerUid: String = "",
    val ownerName: String = "",
    val ownerEmail: String = "",
    val listeningTier: ListeningTier = ListeningTier.GUEST,
    val requiresPasswordReauth: Boolean = false,
    val identityProviderDescription: String = "",
    val isExporting: Boolean = false,
    val exportResult: PersonalDataExportResult? = null,
    val showDeleteIdentityDialog: Boolean = false,
    val isDeletingAccount: Boolean = false,
    val deletionPolicyInfo: AccountDeletionPolicyInfo = AccountDeletionPolicyInfo(),
    val deletionResult: AccountDeletionResult? = null,
    val feedbackMessage: String? = null
)
