package ntu.ntth.grandsoniq.core.auth

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** The token also changes when the same UID signs back in. */
class AccountSession(val uid: String?) {
    val token: String = UUID.randomUUID().toString()
}

@Singleton
class AccountSessions internal constructor(private val uid: () -> String?) {
    private val current = MutableStateFlow(AccountSession(uid()))
    val changes = current.asStateFlow()

    @Inject constructor(auth: FirebaseAuth) : this({ auth.currentUser?.uid?.takeIf { it.isNotBlank() } }) {
        auth.addAuthStateListener { refresh() }
    }

    internal fun refresh() {
        val next = uid()
        if (next != current.value.uid) current.value = AccountSession(next)
    }

    fun active(session: AccountSession) =
        session.uid != null && current.value === session && session.uid == uid()

    fun requireUid(session: AccountSession): String {
        if (!active(session)) throw CancellationException("Account changed")
        return checkNotNull(session.uid)
    }
}
