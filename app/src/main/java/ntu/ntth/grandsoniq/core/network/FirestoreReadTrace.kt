package ntu.ntth.grandsoniq.core.network

import com.google.firebase.firestore.QuerySnapshot
import ntu.ntth.grandsoniq.BuildConfig
import java.util.logging.Logger

/** Debug counts describe SDK results, not billable reads. Never log IDs or document contents. */
internal fun traceFirestoreRead(operation: String, result: QuerySnapshot? = null) {
    if (!BuildConfig.DEBUG) return
    val details = result?.let {
        val source = if (it.metadata.isFromCache) "cache" else "server"
        " source=$source documents=${it.size()}"
    }.orEmpty()
    Logger.getLogger("GSFirestore").info(operation + details)
}
