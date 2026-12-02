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
import kotlinx.coroutines.tasks.await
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
    private var observedUid: String? = null
    private var registration: ListenerRegistration? = null

    val isPremium: Boolean
        get() = _premiumAccount.value?.let { it.uid == auth.currentUser?.uid && it.isPremium } == true

    init {
        auth.addAuthStateListener { session ->
            val uid = session.currentUser?.uid
            if (uid != observedUid) {
                registration?.remove()
                observedUid = uid
                _premiumAccount.value = null
                registration = uid?.let {
                    firestore.collection("users").document(it)
                        .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                            if (uid != auth.currentUser?.uid) return@addSnapshotListener
                            if (error != null) {
                                _premiumAccount.value = null
                            } else if (snapshot != null && !snapshot.metadata.hasPendingWrites()) {
                                _premiumAccount.value = PremiumAccount(uid, snapshot.data?.get("isPremium") == true)
                            }
                        }
                }
            }
        }
    }

    internal suspend fun confirmDemoPurchase(uid: String): Boolean {
        if (!isDemoAvailable || uid != auth.currentUser?.uid) return false

        val user = firestore.collection("users").document(uid)
        // A transaction requires a connection and does not queue an offline demo upgrade.
        firestore.runTransaction { transaction ->
            val snapshot = transaction.get(user)
            if (snapshot.data?.get("isPremium") != true) {
                transaction.update(user, "isPremium", true)
            }
        }.await()

        if (uid != auth.currentUser?.uid) return false
        _premiumAccount.value = PremiumAccount(uid, true)
        return true
    }
}
