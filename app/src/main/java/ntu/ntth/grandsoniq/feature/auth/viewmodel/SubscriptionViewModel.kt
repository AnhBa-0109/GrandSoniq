package ntu.ntth.grandsoniq.feature.auth.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestoreException
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.feature.auth.data.BillingRepository
import javax.inject.Inject

internal data class PremiumConfirmation(
    val uid: String? = null,
    val saving: Boolean = false,
    val failed: Boolean = false
)

@HiltViewModel
class SubscriptionViewModel @Inject constructor(private val billing: BillingRepository) : ViewModel() {
    val isDemoAvailable: Boolean get() = billing.isDemoAvailable
    internal val premiumAccount = billing.premiumAccount
    private val _confirmation = MutableStateFlow(PremiumConfirmation())
    internal val confirmation = _confirmation.asStateFlow()

    fun confirmDemoPurchase(uid: String?) {
        if (uid == null || _confirmation.value.saving) return
        _confirmation.value = PremiumConfirmation(uid, saving = true)
        viewModelScope.launch {
            val saved = try {
                billing.confirmDemoPurchase(uid)
            } catch (_: FirebaseFirestoreException) {
                false
            }
            _confirmation.value = PremiumConfirmation(uid, failed = !saved)
        }
    }
}
