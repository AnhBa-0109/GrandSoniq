package ntu.ntth.grandsoniq.feature.offline.data

import android.content.Context
import com.google.crypto.tink.TinkProtoKeysetFormat
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.StreamingAead
import com.google.crypto.tink.integration.android.AndroidKeystoreKmsClient
import com.google.crypto.tink.streamingaead.PredefinedStreamingAeadParameters
import com.google.crypto.tink.streamingaead.StreamingAeadConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.channels.SeekableByteChannel
import java.security.KeyStore
import java.security.MessageDigest
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

internal fun digest(value: String): String =
    MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).joinToString("") { "%02x".format(it) }

class OfflineCipher(val keyId: String, private val primitive: StreamingAead) {
    private fun aad(songId: String, version: String) =
        "grandsoniq:v1:$keyId:${songId.length}:$songId:$version".toByteArray()

    fun encrypt(output: OutputStream, songId: String, version: String): OutputStream =
        primitive.newEncryptingStream(output, aad(songId, version))

    fun open(file: File, songId: String, version: String): SeekableByteChannel {
        val source = file.inputStream().channel
        return try {
            primitive.newSeekableDecryptingChannel(source, aad(songId, version)).apply {
                // Tink selects the matching key on first authenticated read, before size() is legal.
                check(read(ByteBuffer.allocate(1)) == 1)
                position(0)
            }
        } catch (e: Exception) {
            source.close()
            throw e
        }
    }

    fun verify(file: File, songId: String, version: String, original: InputStream? = null) {
        open(file, songId, version).use { channel ->
            val buffer = ByteBuffer.allocate(65536)
            val expected = ByteArray(buffer.capacity())
            val input = original?.let { java.io.DataInputStream(it) }
            var total = 0L
            while (true) {
                buffer.clear()
                val n = channel.read(buffer)
                if (n < 0) break
                if (input != null) {
                    input.readFully(expected, 0, n)
                    check((0 until n).all { expected[it] == buffer.array()[it] })
                }
                total += n
            }
            check(total > 0 && total == channel.size() && (original == null || original.read() == -1))
        }
    }
}

/** Never use a cleartext keyset, including when Android Keystore is unavailable. */
@Singleton
class OfflineKeys @Inject constructor(@ApplicationContext context: Context) {
    private val dir = File(context.noBackupFilesDir, "offline_keys")
    private val current = File(dir, "active")

    private fun uri(id: String) = "android-keystore://grandsoniq.offline.$id"

    fun available(id: String): Boolean = File(dir, "$id.keys").isFile &&
        KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.containsAlias("grandsoniq.offline.$id")

    @Synchronized
    fun read(id: String): OfflineCipher {
        StreamingAeadConfig.register()
        val master = AndroidKeystoreKmsClient().getAead(uri(id))
        val handle = TinkProtoKeysetFormat.parseEncryptedKeyset(
            File(dir, "$id.keys").readBytes(), master, byteArrayOf()
        )
        return OfflineCipher(id, handle.getPrimitive(RegistryConfiguration.get(), StreamingAead::class.java))
    }

    @Synchronized
    fun forWrite(): OfflineCipher {
        val active = if (current.exists()) current.readText() else null
        if (active != null && available(active)) return read(active)
        StreamingAeadConfig.register()
        dir.mkdirs()
        val id = UUID.randomUUID().toString()
        val master = AndroidKeystoreKmsClient.getOrGenerateNewAeadKey(uri(id))
        val handle = KeysetHandle.generateNew(PredefinedStreamingAeadParameters.AES256_GCM_HKDF_1MB)
        File(dir, "$id.keys").writeBytes(TinkProtoKeysetFormat.serializeEncryptedKeyset(handle, master, byteArrayOf()))
        val cipher = read(id)
        val tmp = File(dir, "active.tmp")
        tmp.writeText(id)
        check(tmp.renameTo(current))
        return cipher
    }
}
