package ntu.ntth.grandsoniq.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class NetworkStatus(
    val isOnline: Boolean = false,
    val isWifi: Boolean = false
)

/**
 * Theo dõi trạng thái kết nối mạng (Wi-Fi, dữ liệu di động, ngoại tuyến).
 */
@Singleton
class NetworkMonitor @Inject constructor(
    @ApplicationContext context: Context
) {
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val _status = MutableStateFlow(readCurrentStatus())
    val status: StateFlow<NetworkStatus> = _status.asStateFlow()

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _status.value = readCurrentStatus()
        }

        override fun onLost(network: Network) {
            _status.value = readCurrentStatus()
        }

        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            _status.value = readCurrentStatus()
        }
    }

    init {
        runCatching {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager.registerNetworkCallback(request, callback)
        }
    }

    fun currentStatus(): NetworkStatus {
        val fresh = readCurrentStatus()
        _status.value = fresh
        return fresh
    }

    private fun readCurrentStatus(): NetworkStatus = runCatching {
        val activeNetwork = connectivityManager.activeNetwork ?: return@runCatching NetworkStatus()
        val caps = connectivityManager.getNetworkCapabilities(activeNetwork)
            ?: return@runCatching NetworkStatus()
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val isWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        NetworkStatus(isOnline = hasInternet, isWifi = isWifi)
    }.getOrDefault(NetworkStatus())
}
