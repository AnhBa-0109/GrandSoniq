package ntu.ntth.grandsoniq.feature.auth.viewmodel

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import ntu.ntth.grandsoniq.feature.auth.data.BillingRepository
import javax.inject.Inject

@HiltViewModel
class SubscriptionViewModel @Inject constructor(private val billing: BillingRepository) : ViewModel() {
    val isDemoAvailable: Boolean get() = billing.isDemoAvailable
    fun isPremium(uid: String?): Boolean = billing.isPremiumFor(uid)

    fun confirmDemoPurchase(uid: String?): Boolean = billing.confirmDemoPurchase(uid)
}
