package ntu.ntth.grandsoniq.core.network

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
}
