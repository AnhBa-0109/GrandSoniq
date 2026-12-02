package ntu.ntth.grandsoniq.feature.auth.data

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BillingRepository internal constructor(
    private val preferences: SharedPreferences,
    val isDemoAvailable: Boolean,
    private val currentUserUid: () -> String?
) {
    @Inject
    constructor(@ApplicationContext context: Context, auth: FirebaseAuth) : this(
        context.getSharedPreferences("premium_demo", Context.MODE_PRIVATE),
        context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0,
        { auth.currentUser?.uid }
    )

    val isPremium: Boolean get() = isPremiumFor(currentUserUid())

    internal fun isPremiumFor(uid: String?): Boolean =
        isDemoAvailable && uid != null && uid == currentUserUid() &&
            preferences.getBoolean("account:$uid", false)

    // shortcut: demo rights are device-local until account-backed billing is available.
    internal fun confirmDemoPurchase(uid: String?): Boolean {
        if (!isDemoAvailable || uid == null || uid != currentUserUid()) return false
        preferences.edit().putBoolean("account:$uid", true).apply()
        return true
    }
}
