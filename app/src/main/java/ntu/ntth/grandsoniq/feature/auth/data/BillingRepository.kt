package ntu.ntth.grandsoniq.feature.auth.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Source
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import ntu.ntth.grandsoniq.core.auth.AccountAccessSummary
import ntu.ntth.grandsoniq.core.auth.AccountStatus
import ntu.ntth.grandsoniq.core.auth.ListeningTier
import ntu.ntth.grandsoniq.core.auth.PermissionChecker
import ntu.ntth.grandsoniq.core.network.toUserSafe
import javax.inject.Inject
import javax.inject.Singleton

internal data class PremiumAccount(val uid: String, val isPremium: Boolean, val premiumFlag: Boolean)

@Singleton
class BillingRepository @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) {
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
                                updatePremiumAccount(uid, snapshot)
                            }
                        }
                }
            }
        }
    }

    internal suspend fun refreshPremiumFlag(uid: String): Boolean {
        if (uid != auth.currentUser?.uid) return false
        val snapshot = try {
            withTimeoutOrNull(15_000L) {
                firestore.collection("users").document(uid).get(Source.SERVER).await()
            }
        } catch (_: FirebaseFirestoreException) {
            null
        } ?: return false
        if (uid != auth.currentUser?.uid || snapshot.metadata.hasPendingWrites()) return false

        updatePremiumAccount(uid, snapshot)
        return snapshot.get("isPremium") == true
    }

    private fun updatePremiumAccount(uid: String, snapshot: DocumentSnapshot) {
        val summary = PermissionChecker.summarize(snapshot.toUserSafe())
        _accessSummary.value = summary
        _premiumAccount.value = PremiumAccount(
            uid, summary.hasEffectivePremium, snapshot.get("isPremium") == true
        )
    }
}
