package ntu.ntth.grandsoniq.feature.offline.data

import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.StreamingAead
import com.google.crypto.tink.streamingaead.PredefinedStreamingAeadParameters
import com.google.crypto.tink.streamingaead.StreamingAeadConfig
import java.io.File
import java.nio.ByteBuffer
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class OfflineCipherTest {
    @get:Rule val temp = TemporaryFolder()
    private fun cipher(): OfflineCipher {
        StreamingAeadConfig.register()
        val key = KeysetHandle.generateNew(PredefinedStreamingAeadParameters.AES256_GCM_HKDF_1MB)
        return OfflineCipher("key", key.getPrimitive(com.google.crypto.tink.RegistryConfiguration.get(), StreamingAead::class.java))
    }

    private fun write(key: OfflineCipher, bytes: ByteArray): File = temp.newFile().also {
        key.encrypt(it.outputStream(), "X", "1").use { out -> out.write(bytes) }
    }

    @Test fun authenticatedRandomAccessAcrossSegmentBoundaries() {
        val key = cipher()
        for (size in listOf(1, 1048519, 1048576, 2500000)) {
            val data = kotlin.random.Random(42).nextBytes(size)
            val file = write(key, data)
            assertTrue(file.length() > size)
            key.verify(file, "X", "1", data.inputStream())
            key.open(file, "X", "1").use { channel ->
                assertEquals(size.toLong(), channel.size())
                listOf(size - 1, size / 2, 0, 1048518).filter { it < size }.forEach { start ->
                    channel.position(start.toLong())
                    val out = ByteBuffer.allocate(minOf(400, size - start))
                    while (out.hasRemaining()) assertTrue(channel.read(out) > 0)
                    assertArrayEquals(data.copyOfRange(start, start + out.capacity()), out.array())
                }
            }
        }
    }

    @Test fun wrongIdentityKeyCorruptionAndTruncationAreRejected() {
        val key = cipher()
        val file = write(key, ByteArray(1100000))
        assertTrue(runCatching { key.verify(file, "Y", "1") }.isFailure)
        assertTrue(runCatching { key.verify(file, "X", "2") }.isFailure)
        assertTrue(runCatching { cipher().verify(file, "X", "1") }.isFailure)
        val bytes = file.readBytes()
        bytes[83] = (bytes[83].toInt() xor 1).toByte()
        file.writeBytes(bytes)
        assertTrue(runCatching { key.verify(file, "X", "1") }.isFailure)
        val truncated = write(key, ByteArray(1000))
        truncated.writeBytes(truncated.readBytes().dropLast(1).toByteArray())
        assertTrue(runCatching { key.verify(truncated, "X", "1") }.isFailure)
    }
}
