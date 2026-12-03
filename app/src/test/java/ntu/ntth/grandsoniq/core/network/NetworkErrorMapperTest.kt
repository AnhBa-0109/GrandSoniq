package ntu.ntth.grandsoniq.core.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class NetworkErrorMapperTest {

    @Test
    fun `isNetworkUnavailable detects nested IO and socket failures`() {
        assertTrue(NetworkErrorMapper.isNetworkUnavailable(UnknownHostException("Unable to resolve host")))
        assertTrue(NetworkErrorMapper.isNetworkUnavailable(ConnectException("Failed to connect")))
        assertTrue(NetworkErrorMapper.isNetworkUnavailable(RuntimeException(SocketTimeoutException("timeout"))))
        assertTrue(NetworkErrorMapper.isNetworkUnavailable(IOException("Network reset")))
        assertFalse(NetworkErrorMapper.isNetworkUnavailable(IllegalArgumentException("Bad input")))
        assertFalse(NetworkErrorMapper.isNetworkUnavailable(null))
    }

    @Test
    fun `toFriendlyMessage hides raw SDK jargon and exposes readable Vietnamese`() {
        val offlineMsg = NetworkErrorMapper.toFriendlyMessage(
            UnknownHostException("firestore.googleapis.com"),
            isOnline = false
        )
        assertEquals(NetworkErrorMapper.OFFLINE_ERROR_MESSAGE, offlineMsg)
        assertFalse(offlineMsg.contains("Firestore", ignoreCase = true))
        assertFalse(offlineMsg.contains("UNAVAILABLE", ignoreCase = true))

        val firestoreRawMsg = RuntimeException("Unable to contact Firestore backend: UNAVAILABLE")
        val genericFallback = NetworkErrorMapper.toFriendlyMessage(firestoreRawMsg, isOnline = true)
        assertEquals(NetworkErrorMapper.GENERIC_LOAD_ERROR_MESSAGE, genericFallback)
        assertFalse(genericFallback.contains("Firestore", ignoreCase = true))
        assertFalse(genericFallback.contains("UNAVAILABLE", ignoreCase = true))

        val permissionError = RuntimeException("PERMISSION_DENIED: Firestore rules rejected")
        assertEquals(
            NetworkErrorMapper.GENERIC_LOAD_ERROR_MESSAGE,
            NetworkErrorMapper.toFriendlyMessage(permissionError, isOnline = true)
        )

        val userFriendlyError = IllegalStateException("Playlist này đã đạt giới hạn bài hát.")
        assertEquals(
            "Playlist này đã đạt giới hạn bài hát.",
            NetworkErrorMapper.toFriendlyMessage(userFriendlyError, isOnline = true)
        )
    }
}
