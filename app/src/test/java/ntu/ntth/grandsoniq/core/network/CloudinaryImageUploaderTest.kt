package ntu.ntth.grandsoniq.core.network

import ntu.ntth.grandsoniq.core.auth.AdminRole
import ntu.ntth.grandsoniq.core.model.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudinaryImageUploaderTest {

    @Test
    fun `calculateTargetDimensions scales down oversized images keeping aspect ratio`() {
        assertEquals(800 to 600, CloudinaryImageUploader.calculateTargetDimensions(800, 600, 1280))
        assertEquals(1280 to 960, CloudinaryImageUploader.calculateTargetDimensions(4000, 3000, 1280))
        assertEquals(720 to 1280, CloudinaryImageUploader.calculateTargetDimensions(2160, 3840, 1280))
    }

    @Test
    fun `calculateInSampleSize downsamples large photos cleanly`() {
        assertEquals(1, CloudinaryImageUploader.calculateInSampleSize(1024, 1024, 1280))
        assertEquals(2, CloudinaryImageUploader.calculateInSampleSize(4000, 3000, 1280))
        assertEquals(4, CloudinaryImageUploader.calculateInSampleSize(8000, 6000, 1280))
    }

    @Test
    fun `AvatarScope maps every role and multi-role priority to standardized Cloudinary folders`() {
        assertEquals(CloudinaryMediaFolders.AVATARS_USERS, AvatarScope.forUser(null).folder)
        assertEquals(CloudinaryMediaFolders.AVATARS_USERS, AvatarScope.forUser(User(uid = "u1")).folder)
        assertEquals(
            CloudinaryMediaFolders.AVATARS_ARTISTS,
            AvatarScope.forUser(User(uid = "a1", adminRoles = listOf(AdminRole.ARTIST))).folder
        )
        assertEquals(
            CloudinaryMediaFolders.AVATARS_PUBLISHERS,
            AvatarScope.forUser(User(uid = "p1", adminRoles = listOf(AdminRole.PUBLISHER, AdminRole.ARTIST))).folder
        )
        assertEquals(
            CloudinaryMediaFolders.AVATARS_EDITORS,
            AvatarScope.forUser(User(uid = "e1", adminRoles = listOf(AdminRole.EDITOR, AdminRole.PUBLISHER))).folder
        )
        assertEquals(
            CloudinaryMediaFolders.AVATARS_ADMINS,
            AvatarScope.forUser(User(uid = "ad1", adminRoles = listOf(AdminRole.ADMIN, AdminRole.EDITOR))).folder
        )
        assertEquals(AvatarScope.PUBLISHER, AvatarScope.forAccountType("publisher"))
        assertEquals(AvatarScope.EDITOR, AvatarScope.forAccountType("editor"))
        assertEquals(AvatarScope.ARTIST, AvatarScope.forAccountType("artist"))
        assertEquals(AvatarScope.ADMIN, AvatarScope.forAccountType("admin"))
        assertEquals(AvatarScope.USER, AvatarScope.forAccountType("user"))
    }

    @Test
    fun `buildAvatarFileName normalizes owner id and prefixes role`() {
        assertEquals(
            "artist_art_son_tung_m-tp_12345.jpg",
            CloudinaryImageUploader.buildAvatarFileName(AvatarScope.ARTIST, "Art Son Tung M-TP!!", 12345L)
        )
        assertEquals(
            "publisher_12345.jpg",
            CloudinaryImageUploader.buildAvatarFileName(AvatarScope.PUBLISHER, "   ", 12345L)
        )
    }

    @Test
    fun `parseCloudinaryUploadResponse extracts https secure_url`() {
        val json = """
            {
              "asset_id": "abc",
              "secure_url": "https://res.cloudinary.com/is5xhlkn/image/upload/v1/grandsoniq/playlists/cover.jpg"
            }
        """.trimIndent()

        val result = CloudinaryImageUploader.parseCloudinaryUploadResponse(200, json, "grandsoniq_unsigned")

        assertTrue(result.isSuccess)
        assertEquals(
            "https://res.cloudinary.com/is5xhlkn/image/upload/v1/grandsoniq/playlists/cover.jpg",
            result.getOrNull()
        )
    }

    @Test
    fun `parseCloudinaryUploadResponse surfaces friendly message on upload preset error`() {
        val errorJson = """
            {
              "error": {
                "message": "Upload preset not found"
              }
            }
        """.trimIndent()

        val result = CloudinaryImageUploader.parseCloudinaryUploadResponse(400, errorJson, "grandsoniq_unsigned")

        assertTrue(result.isFailure)
        val message = result.exceptionOrNull()?.message.orEmpty()
        assertTrue(message.contains("grandsoniq_unsigned"))
    }

    @Test
    fun `audio and video mime helpers map lossless and canvas formats accurately`() {
        assertEquals("audio/flac", CloudinaryImageUploader.audioMimeTypeForExtension("flac"))
        assertEquals("audio/wav", CloudinaryImageUploader.audioMimeTypeForExtension(".WAV"))
        assertEquals("audio/mp4", CloudinaryImageUploader.audioMimeTypeForExtension("m4a"))
        assertEquals("audio/mpeg", CloudinaryImageUploader.audioMimeTypeForExtension("unknown"))

        assertEquals("video/quicktime", CloudinaryImageUploader.videoMimeTypeForExtension("mov"))
        assertEquals("video/webm", CloudinaryImageUploader.videoMimeTypeForExtension("webm"))
        assertEquals("mov", CloudinaryImageUploader.videoExtensionForMimeType("video/quicktime"))
        assertEquals("mp4", CloudinaryImageUploader.videoExtensionForMimeType("video/mp4"))
    }

    @Test
    fun `decodeLyricsBytes handles UTF-8 BOM, UTF-16LE BOM, and UTF-16BE BOM`() {
        val sample = "[00:01.00]Xin chào GrandSoniq"
        val utf8Bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + sample.toByteArray(Charsets.UTF_8)
        val utf16LeBom = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + sample.toByteArray(Charsets.UTF_16LE)
        val utf16BeBom = byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + sample.toByteArray(Charsets.UTF_16BE)

        assertEquals(sample, CloudinaryImageUploader.decodeLyricsBytes(utf8Bom))
        assertEquals(sample, CloudinaryImageUploader.decodeLyricsBytes(utf16LeBom))
        assertEquals(sample, CloudinaryImageUploader.decodeLyricsBytes(utf16BeBom))
        assertEquals(sample, CloudinaryImageUploader.decodeLyricsBytes(sample.toByteArray(Charsets.UTF_8)))
    }
}
