package ntu.ntth.grandsoniq.feature.auth.data

import android.content.Context
import android.content.pm.ApplicationInfo
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import ntu.ntth.grandsoniq.core.auth.AccountAccessSummary
import ntu.ntth.grandsoniq.core.auth.AccountStatus
import ntu.ntth.grandsoniq.core.auth.ListeningTier
import ntu.ntth.grandsoniq.core.auth.PermissionChecker
import ntu.ntth.grandsoniq.core.network.toUserSafe
import javax.inject.Inject
import javax.inject.Singleton

internal data class PremiumAccount(val uid: String, val isPremium: Boolean)

@Singleton
class BillingRepository @Inject constructor(
    @ApplicationContext context: Context,
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) {
    val isDemoAvailable = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

    private val _premiumAccount = MutableStateFlow<PremiumAccount?>(null)
    internal val premiumAccount = _premiumAccount.asStateFlow()

    private val _accessSummary = MutableStateFlow(PermissionChecker.summarize(null))
    val accessSummary = _accessSummary.asStateFlow()

    private var observedUid: String? = null
    private var registration: ListenerRegistration? = null

    val isPremium: Boolean
        get() {
            val uid = auth.currentUser?.uid ?: return false
            val tracked = _premiumAccount.value
            val summary = _accessSummary.value
            return tracked?.uid == uid &&
                tracked.isPremium &&
                summary.accountStatus == AccountStatus.ACTIVE &&
                summary.effectiveTier == ListeningTier.PREMIUM &&
                !summary.isPremiumExpired
        }

    init {
        auth.addAuthStateListener { session ->
            val uid = session.currentUser?.uid
            if (uid != observedUid) {
                registration?.remove()
                observedUid = uid
                _premiumAccount.value = null
                _accessSummary.value = PermissionChecker.summarize(null)
                registration = uid?.let {
                    firestore.collection("users").document(it)
                        .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                            if (uid != auth.currentUser?.uid) return@addSnapshotListener
                            if (error != null) {
                                _premiumAccount.value = null
                                _accessSummary.value = PermissionChecker.summarize(null)
                            } else if (snapshot != null && !snapshot.metadata.hasPendingWrites()) {
                                val parsedUser = snapshot.toUserSafe()
                                val summary = PermissionChecker.summarize(parsedUser)
                                _accessSummary.value = summary
                                _premiumAccount.value = PremiumAccount(uid, summary.hasEffectivePremium)
                            }
                        }
                }
            }
        }
    }

    /**
     * Bảo mật (#6, #10): Client KHÔNG được phép tự ghi `isPremium` / `listeningTier` lên Firestore.
     * Việc nâng cấp gói bắt buộc phải đi qua Cloud Function xác thực phía máy chủ (`verifyAndActivatePremium`).
     */
    internal suspend fun confirmDemoPurchase(uid: String): Boolean {
        if (uid != auth.currentUser?.uid) return false
        return false
    }
}
