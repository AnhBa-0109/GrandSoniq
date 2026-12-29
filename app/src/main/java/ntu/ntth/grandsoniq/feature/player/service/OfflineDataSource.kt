package ntu.ntth.grandsoniq.feature.player.service

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import kotlinx.coroutines.runBlocking
import ntu.ntth.grandsoniq.core.auth.AccountSession
import ntu.ntth.grandsoniq.feature.offline.data.OfflineStore
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.SeekableByteChannel

@UnstableApi
internal class PlaybackDataSource(
    private val regular: DataSource,
    private val store: OfflineStore
) : DataSource {
    private val offline = OfflineDataSource(store)
    private var delegate = regular

    override fun addTransferListener(listener: TransferListener) {
        regular.addTransferListener(listener)
        offline.addTransferListener(listener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val uri = dataSpec.uri
        if (uri.scheme.isNullOrEmpty() || uri.scheme == "file") {
            val path = File(uri.path.orEmpty()).canonicalPath
            if (path.contains("/offline_music/") || path.contains("/offline_quarantine/") ||
                path.contains("/downloads_v1/") || path.contains("/offline_keys/")) {
                throw IOException("Private media requires an offline URI")
            }
        }
        delegate = if (uri.scheme == "gs-offline") offline else regular
        return delegate.open(dataSpec)
    }

    override fun getUri() = delegate.uri
    override fun getResponseHeaders() = delegate.responseHeaders
    override fun read(buffer: ByteArray, offset: Int, length: Int) = delegate.read(buffer, offset, length)
    override fun close() = delegate.close()
}

@UnstableApi
private class OfflineDataSource(private val store: OfflineStore) : BaseDataSource(false) {
    private var source: SeekableByteChannel? = null
    private var opened: Uri? = null
    private lateinit var session: AccountSession
    private var remaining = 0L
    private var revision = 0L
    private lateinit var id: String

    private fun readable() = store.sessions.active(session) &&
        store.revision(checkNotNull(session.uid), id) == revision

    override fun getUri() = opened

    override fun open(dataSpec: DataSpec): Long {
        transferInitializing(dataSpec)
        try {
            val uri = dataSpec.uri
            id = uri.lastPathSegment ?: throw IOException("Missing offline ID")
            session = store.sessions.changes.value
            check(uri.host == session.token)
            val uid = store.sessions.requireUid(session)
            revision = store.revision(uid, id)
            // Media3 calls open on its loader thread, never the application thread.
            val row = runBlocking { store.dao.owned(uid, id) } ?: throw IOException("Download unavailable")
            check(store.playable(row))
            val stream = store.keys.read(row.keyId).open(File(row.localAudioPath), id, row.version)
            source = stream
            val available = stream.size() - dataSpec.position
            check(available >= 0)
            stream.position(dataSpec.position)
            remaining = if (dataSpec.length == C.LENGTH_UNSET.toLong()) available else minOf(dataSpec.length, available)
            store.sessions.requireUid(session)
            opened = uri
            transferStarted(dataSpec)
            return remaining
        } catch (e: Exception) {
            close()
            throw IOException("Cannot open offline audio", e)
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (remaining == 0L) return C.RESULT_END_OF_INPUT
        if (!readable()) throw IOException("Account changed")
        val count = try {
            checkNotNull(source).read(ByteBuffer.wrap(buffer, offset, minOf(length.toLong(), remaining).toInt()))
        } catch (e: Exception) {
            throw IOException("Cannot authenticate offline audio", e)
        }
        if (count < 0 || !readable()) throw IOException("Offline stream interrupted")
        remaining -= count
        if (count > 0) bytesTransferred(count)
        return count
    }

    override fun close() {
        try {
            source?.close()
        } finally {
            source = null
            if (opened != null) {
                opened = null
                transferEnded()
            }
        }
    }
}
