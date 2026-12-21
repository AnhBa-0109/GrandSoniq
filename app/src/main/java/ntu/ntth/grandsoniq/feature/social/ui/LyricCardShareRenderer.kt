package ntu.ntth.grandsoniq.feature.social.ui

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import androidx.core.net.toUri
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.common.GrandSoniqQrCode
import ntu.ntth.grandsoniq.core.common.GrandSoniqShareLinks
import ntu.ntth.grandsoniq.core.model.Artist
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.feature.media.data.LyricLine
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import androidx.compose.ui.graphics.Color as ComposeColor

internal enum class LyricCardMode {
    SONG,
    LYRICS
}

internal enum class LyricCardTemplate(@param:StringRes val labelRes: Int) {
    CLASSIC(R.string.lyric_share_template_classic),
    EDITORIAL(R.string.lyric_share_template_editorial),
    GLASS(R.string.lyric_share_template_glass)
}

internal data class LyricCardStylePreset(
    val id: String,
    val startColor: ComposeColor,
    val endColor: ComposeColor,
    val cardSurfaceColor: ComposeColor,
    val accentColor: ComposeColor = ComposeColor.White
)

internal data class LyricCardRenderRequest(
    val songId: String,
    val songTitle: String,
    val artistName: String,
    val coverUrl: String,
    val lyricLines: List<String>,
    val mode: LyricCardMode,
    val template: LyricCardTemplate,
    val stylePreset: LyricCardStylePreset,
    val customBackgroundUri: Uri? = null
)

internal sealed interface TargetedShareOutcome {
    data object LaunchedDirect : TargetedShareOutcome
    data class OpenedFallbackChooser(val appLabel: String) : TargetedShareOutcome
}

internal object LyricCardShareRenderer {

    private const val STORY_WIDTH = 1080
    private const val STORY_HEIGHT = 1920
    private const val SHARE_DIR = "share_lyric_cards"
    private const val MAX_CUSTOM_BG_DECODE_DIM = 1440
    private val LRC_TIMESTAMP_REGEX = Regex("""\[\d{1,2}:\d{2}(?:[.:]\d{1,3})?]""")
    private val LRC_META_TAG_REGEX = Regex("""^\[[a-zA-Z]+:.*]$""")

    fun buildPresets(coverBaseColor: ComposeColor): List<LyricCardStylePreset> {
        val coverEnd = androidx.compose.ui.graphics.lerp(
            coverBaseColor,
            ComposeColor.Black,
            0.36f
        )
        val coverSurface = androidx.compose.ui.graphics.lerp(
            coverBaseColor,
            ComposeColor(0xFF14151D),
            0.66f
        )
        return listOf(
            LyricCardStylePreset(
                id = "cover_dynamic",
                startColor = coverBaseColor,
                endColor = coverEnd,
                cardSurfaceColor = coverSurface
            ),
            LyricCardStylePreset(
                id = "midnight_indigo",
                startColor = ComposeColor(0xFF3E457A),
                endColor = ComposeColor(0xFF1A1E3B),
                cardSurfaceColor = ComposeColor(0xFF21243E)
            ),
            LyricCardStylePreset(
                id = "charcoal_matte",
                startColor = ComposeColor(0xFF282B2A),
                endColor = ComposeColor(0xFF111312),
                cardSurfaceColor = ComposeColor(0xFF1B1E1D)
            ),
            LyricCardStylePreset(
                id = "forest_emerald",
                startColor = ComposeColor(0xFF265C43),
                endColor = ComposeColor(0xFF10281E),
                cardSurfaceColor = ComposeColor(0xFF163527)
            ),
            LyricCardStylePreset(
                id = "sunset_plum",
                startColor = ComposeColor(0xFF6B2D5C),
                endColor = ComposeColor(0xFF261224),
                cardSurfaceColor = ComposeColor(0xFF3A1A34)
            )
        )
    }

    fun extractCleanLyricLines(rawLyrics: String): List<String> {
        if (rawLyrics.isBlank()) return emptyList()
        return rawLyrics.lines()
            .map { raw ->
                val trimmed = raw.trim()
                if (LRC_META_TAG_REGEX.matches(trimmed)) {
                    ""
                } else {
                    LRC_TIMESTAMP_REGEX.replace(trimmed, "").trim()
                }
            }
            .filter { it.isNotBlank() }
    }

    fun resolveSongLyricLines(
        song: Song,
        syncedLines: List<LyricLine> = emptyList()
    ): List<String> {
        val synced = syncedLines.map { it.text }.filter { it.isNotBlank() }
        return synced.ifEmpty { extractCleanLyricLines(song.lyrics) }
    }

    fun resolveArtistDisplayName(
        song: Song,
        fallbackArtist: String,
        extraArtists: List<Artist> = emptyList()
    ): String {
        val names = song.resolvedArtistNames()
            .filterNot { it == "Nghệ sĩ" || it == fallbackArtist }
            .ifEmpty {
                extraArtists.map { it.name }
                    .filter { it.isNotBlank() && it != "Nghệ sĩ" && it != fallbackArtist }
            }
        return names.joinToString(", ")
            .ifBlank { song.artistName.ifBlank { fallbackArtist } }
    }

    fun suggestInitialSelection(lines: List<String>, activeIndex: Int): Set<Int> {
        if (lines.isEmpty()) return emptySet()
        val count = minOf(3, lines.size)
        val clampedStart = if (activeIndex in lines.indices) {
            minOf(activeIndex, lines.size - count)
        } else {
            0
        }
        return (clampedStart until clampedStart + count).toSet()
    }

    fun buildCaptionText(
        context: Context,
        songId: String,
        songTitle: String,
        artistName: String,
        selectedLyrics: List<String>,
        mode: LyricCardMode
    ): String {
        val url = GrandSoniqShareLinks.songUrl(
            songId = songId,
            languageCode = GrandSoniqShareLinks.resolveLanguageCode(context)
        )
        val cleanArtist = artistName.ifBlank { context.getString(R.string.common_artist) }
        return if (mode == LyricCardMode.LYRICS && selectedLyrics.isNotEmpty()) {
            context.getString(
                R.string.lyric_share_quote_payload,
                selectedLyrics.joinToString("\n"),
                songTitle.ifBlank { context.getString(R.string.share_song_fallback) },
                cleanArtist,
                url
            )
        } else {
            GrandSoniqShareLinks.songShareText(
                context = context,
                title = songTitle,
                artistName = cleanArtist,
                songId = songId
            )
        }
    }

    suspend fun renderToShareUri(
        context: Context,
        request: LyricCardRenderRequest
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = renderCardBitmap(context, request)
            val dir = File(context.cacheDir, SHARE_DIR).apply { mkdirs() }
            val safeId = request.songId.ifBlank { "track" }.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val file = File(dir, "grandsoniq_card_${safeId}.png")
            FileOutputStream(file).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, stream)
            }
            bitmap.recycle()
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
        }
    }

    suspend fun saveToGallery(
        context: Context,
        request: LyricCardRenderRequest
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = renderCardBitmap(context, request)
            val fileName = "GrandSoniq_${System.currentTimeMillis()}.png"
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                        put(
                            MediaStore.Images.Media.RELATIVE_PATH,
                            "${Environment.DIRECTORY_PICTURES}/GrandSoniq"
                        )
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    val resolver = context.contentResolver
                    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: error("MediaStore insert failed")
                    resolver.openOutputStream(uri)?.use { stream ->
                        if (!bitmap.compress(Bitmap.CompressFormat.PNG, 95, stream)) {
                            error("Bitmap compression failed")
                        }
                    } ?: error("Unable to open gallery output stream")
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    uri
                } else {
                    @Suppress("DEPRECATION")
                    val publicDir = File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                        "GrandSoniq"
                    )
                    val targetDir = if (publicDir.exists() || publicDir.mkdirs()) {
                        publicDir
                    } else {
                        File(
                            context.getExternalFilesDir(Environment.DIRECTORY_PICTURES),
                            "GrandSoniq"
                        ).apply { mkdirs() }
                    }
                    val outFile = File(targetDir, fileName)
                    FileOutputStream(outFile).use { stream ->
                        if (!bitmap.compress(Bitmap.CompressFormat.PNG, 95, stream)) {
                            error("Bitmap compression failed")
                        }
                    }
                    MediaScannerConnection.scanFile(
                        context,
                        arrayOf(outFile.absolutePath),
                        arrayOf("image/png"),
                        null
                    )
                    Uri.fromFile(outFile)
                }
            } finally {
                bitmap.recycle()
            }
        }
    }

    fun openSystemImageShare(
        context: Context,
        imageUri: Uri,
        captionText: String,
        chooserTitle: String
    ) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, imageUri)
            putExtra(Intent.EXTRA_TEXT, captionText)
            clipData = ClipData.newUri(context.contentResolver, "GrandSoniq Lyric Card", imageUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, chooserTitle))
    }

    fun shareToInstagramStories(
        context: Context,
        imageUri: Uri,
        stylePreset: LyricCardStylePreset,
        captionText: String,
        chooserTitle: String
    ): TargetedShareOutcome {
        val pm = context.packageManager
        val storyIntent = Intent("com.instagram.share.ADD_TO_STORY").apply {
            setDataAndType(imageUri, "image/png")
            putExtra("top_background_color", toHexColor(stylePreset.startColor))
            putExtra("bottom_background_color", toHexColor(stylePreset.endColor))
            putExtra("source_application", context.packageName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        if (storyIntent.resolveActivity(pm) != null) {
            context.grantUriPermission(
                "com.instagram.android",
                imageUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
            context.startActivity(storyIntent)
            return TargetedShareOutcome.LaunchedDirect
        }

        val igSend = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            `package` = "com.instagram.android"
            putExtra(Intent.EXTRA_STREAM, imageUri)
            putExtra(Intent.EXTRA_TEXT, captionText)
            clipData = ClipData.newUri(context.contentResolver, "GrandSoniq Lyric Card", imageUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        if (igSend.resolveActivity(pm) != null) {
            context.startActivity(igSend)
            return TargetedShareOutcome.LaunchedDirect
        }

        openSystemImageShare(context, imageUri, captionText, chooserTitle)
        return TargetedShareOutcome.OpenedFallbackChooser("Instagram")
    }

    fun shareToTikTok(
        context: Context,
        imageUri: Uri,
        captionText: String,
        chooserTitle: String
    ): TargetedShareOutcome {
        val pm = context.packageManager
        val tikTokPackages = listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill")
        for (pkg in tikTokPackages) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                `package` = pkg
                putExtra(Intent.EXTRA_STREAM, imageUri)
                putExtra(Intent.EXTRA_TEXT, captionText)
                clipData = ClipData.newUri(context.contentResolver, "GrandSoniq Lyric Card", imageUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            if (intent.resolveActivity(pm) != null) {
                context.startActivity(intent)
                return TargetedShareOutcome.LaunchedDirect
            }
        }
        openSystemImageShare(context, imageUri, captionText, chooserTitle)
        return TargetedShareOutcome.OpenedFallbackChooser("TikTok")
    }

    fun shareViaSms(
        context: Context,
        shareText: String,
        fallbackChooserTitle: String
    ) {
        val smsIntent = Intent(Intent.ACTION_SENDTO, "smsto:".toUri()).apply {
            putExtra("sms_body", shareText)
        }
        runCatching {
            context.startActivity(smsIntent)
        }.onFailure {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, shareText)
            }
            context.startActivity(Intent.createChooser(fallback, fallbackChooserTitle))
        }
    }

    private fun toHexColor(color: ComposeColor): String =
        String.format("#%06X", 0xFFFFFF and color.toArgb())

    private suspend fun renderCardBitmap(
        context: Context,
        request: LyricCardRenderRequest
    ): Bitmap {
        val coverBitmap = loadSoftwareBitmap(context, request.coverUrl)
        val customBgBitmap = request.customBackgroundUri?.let { loadUriBitmap(context, it) }
        val logoBitmap = loadLogoBitmap(context)
        val effectiveCover = coverBitmap ?: logoBitmap

        val output = Bitmap.createBitmap(STORY_WIDTH, STORY_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        drawStoryFrame(
            context = context,
            canvas = canvas,
            request = request,
            coverBitmap = effectiveCover,
            customBgBitmap = customBgBitmap,
            logoBitmap = logoBitmap
        )

        if (coverBitmap != null && coverBitmap !== logoBitmap) {
            coverBitmap.recycle()
        }
        customBgBitmap?.recycle()
        if (logoBitmap != null) {
            logoBitmap.recycle()
        }
        return output
    }

    private fun drawStoryFrame(
        context: Context,
        canvas: Canvas,
        request: LyricCardRenderRequest,
        coverBitmap: Bitmap?,
        customBgBitmap: Bitmap?,
        logoBitmap: Bitmap?
    ) {
        val w = STORY_WIDTH.toFloat()
        val h = STORY_HEIGHT.toFloat()
        val startArgb = request.stylePreset.startColor.toArgb()
        val endArgb = request.stylePreset.endColor.toArgb()
        val cardSurfaceArgb = request.stylePreset.cardSurfaceColor.toArgb()

        // 1. Full 1080x1920 backdrop suitable for Stories/TikTok/Gallery
        when {
            customBgBitmap != null -> {
                drawBitmapCenterCrop(canvas, customBgBitmap, RectF(0f, 0f, w, h), 0f)
                canvas.drawRect(0f, 0f, w, h, Paint().apply { color = Color.argb(145, 10, 12, 11) })
            }
            request.template == LyricCardTemplate.GLASS && coverBitmap != null -> {
                val blurred = createFastBlurBitmap(coverBitmap, 36, 64)
                drawBitmapCenterCrop(canvas, blurred, RectF(0f, 0f, w, h), 0f)
                blurred.recycle()
                canvas.drawRect(0f, 0f, w, h, Paint().apply { color = Color.argb(135, 12, 14, 15) })
            }
            else -> {
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f,
                        0f,
                        0f,
                        h,
                        intArrayOf(blendColors(startArgb, Color.BLACK, 0.35f), blendColors(endArgb, Color.BLACK, 0.55f)),
                        null,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, w, h, bgPaint)
            }
        }

        // 2. Centered high-contrast card (Spotify Share Card proportions)
        val cardRect = RectF(100f, 250f, w - 100f, h - 250f)
        val outerRadius = 56f

        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.TRANSPARENT
            setShadowLayer(48f, 0f, 24f, Color.argb(140, 0, 0, 0))
        }
        canvas.drawRoundRect(cardRect, outerRadius, outerRadius, shadowPaint)

        // Card fill by template
        val cardPath = Path().apply { addRoundRect(cardRect, outerRadius, outerRadius, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(cardPath)

        when {
            customBgBitmap != null -> {
                drawBitmapCenterCrop(canvas, customBgBitmap, cardRect, 0f)
                canvas.drawRect(cardRect, Paint().apply { color = Color.argb(118, 12, 14, 15) })
            }
            request.template == LyricCardTemplate.CLASSIC -> {
                val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        cardRect.left,
                        cardRect.top,
                        cardRect.left,
                        cardRect.bottom,
                        startArgb,
                        endArgb,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(cardRect, framePaint)
            }
            request.template == LyricCardTemplate.EDITORIAL -> {
                val editorialPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        cardRect.left,
                        cardRect.top,
                        cardRect.right,
                        cardRect.bottom,
                        startArgb,
                        blendColors(endArgb, Color.BLACK, 0.28f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(cardRect, editorialPaint)
                val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        cardRect.right - 120f,
                        cardRect.top + 180f,
                        460f,
                        Color.argb(85, 213, 244, 122),
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(cardRect, glowPaint)
            }
            request.template == LyricCardTemplate.GLASS -> {
                if (coverBitmap != null) {
                    val blurred = createFastBlurBitmap(coverBitmap, 28, 44)
                    drawBitmapCenterCrop(canvas, blurred, cardRect, 0f)
                    blurred.recycle()
                } else {
                    canvas.drawColor(cardSurfaceArgb)
                }
                canvas.drawRect(cardRect, Paint().apply { color = Color.argb(115, 18, 22, 24) })
                canvas.drawRect(cardRect, Paint().apply { color = Color.argb(26, 255, 255, 255) })
            }
        }

        when (request.template) {
            LyricCardTemplate.CLASSIC -> drawClassicCardContent(
                context = context,
                canvas = canvas,
                cardRect = cardRect,
                innerSurfaceArgb = cardSurfaceArgb,
                hasCustomBackground = customBgBitmap != null,
                request = request,
                coverBitmap = coverBitmap,
                logoBitmap = logoBitmap
            )
            LyricCardTemplate.EDITORIAL,
            LyricCardTemplate.GLASS -> drawOpenCardContent(
                context = context,
                canvas = canvas,
                cardRect = cardRect,
                request = request,
                coverBitmap = coverBitmap,
                logoBitmap = logoBitmap
            )
        }
        canvas.restore()

        if (request.template == LyricCardTemplate.GLASS) {
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 3f
                color = Color.argb(90, 255, 255, 255)
            }
            canvas.drawRoundRect(cardRect, outerRadius, outerRadius, borderPaint)
        }
    }

    private fun drawClassicCardContent(
        context: Context,
        canvas: Canvas,
        cardRect: RectF,
        innerSurfaceArgb: Int,
        hasCustomBackground: Boolean,
        request: LyricCardRenderRequest,
        coverBitmap: Bitmap?,
        logoBitmap: Bitmap?
    ) {
        val innerPad = 56f
        val innerRect = RectF(
            cardRect.left + innerPad,
            cardRect.top + 88f,
            cardRect.right - innerPad,
            cardRect.bottom - 88f
        )
        val innerFill = if (hasCustomBackground) {
            Color.argb(188, 18, 20, 26)
        } else {
            innerSurfaceArgb
        }
        canvas.drawRoundRect(
            innerRect,
            40f,
            40f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = innerFill }
        )

        val contentPad = 48f
        val contentLeft = innerRect.left + contentPad
        val contentWidth = (innerRect.width() - contentPad * 2).toInt().coerceAtLeast(100)
        val safeTitle = request.songTitle.ifBlank { context.getString(R.string.share_song_fallback) }
        val safeArtist = request.artistName.ifBlank { context.getString(R.string.common_artist) }
        val boldTypeface = montserratBold(context)
        val regularTypeface = montserratRegular(context)

        if (request.mode == LyricCardMode.SONG) {
            val artSize = contentWidth.toFloat()
            val artRect = RectF(
                contentLeft,
                innerRect.top + contentPad,
                contentLeft + artSize,
                innerRect.top + contentPad + artSize
            )
            if (coverBitmap != null) {
                drawBitmapCenterCrop(canvas, coverBitmap, artRect, 28f)
            }

            val titleTop = artRect.bottom + 42f
            val footerTop = innerRect.bottom - 148f
            val titleLayout = fitTextLayout(
                text = safeTitle,
                maxWidth = contentWidth,
                maxHeight = ((footerTop - titleTop) * 0.56f).toInt().coerceAtLeast(60),
                startTextSize = 48f,
                minTextSize = 32f,
                maxLines = 2,
                color = Color.WHITE,
                typeface = boldTypeface
            )
            canvas.save()
            canvas.translate(contentLeft, titleTop)
            titleLayout.draw(canvas)
            canvas.restore()

            val artistTop = titleTop + titleLayout.height + 14f
            val artistMaxHeight = (footerTop - artistTop - 16f).toInt().coerceAtLeast(36)
            val artistLayout = fitTextLayout(
                text = safeArtist,
                maxWidth = contentWidth,
                maxHeight = artistMaxHeight,
                startTextSize = 34f,
                minTextSize = 24f,
                maxLines = 2,
                color = Color.argb(205, 255, 255, 255),
                typeface = regularTypeface
            )
            canvas.save()
            canvas.translate(contentLeft, artistTop)
            artistLayout.draw(canvas)
            canvas.restore()
        } else {
            // Lyrics mode (matches Spotify's Lyrics card peeking on the right)
            val headerTop = innerRect.top + contentPad
            val miniSize = 96f
            val miniRect = RectF(contentLeft, headerTop, contentLeft + miniSize, headerTop + miniSize)
            if (coverBitmap != null) {
                drawBitmapCenterCrop(canvas, coverBitmap, miniRect, 18f)
            }

            val headerTextLeft = miniRect.right + 24f
            val headerTextWidth = (innerRect.right - contentPad - headerTextLeft).toInt().coerceAtLeast(100)
            val titleLayout = fitTextLayout(
                text = safeTitle,
                maxWidth = headerTextWidth,
                maxHeight = 56,
                startTextSize = 34f,
                minTextSize = 24f,
                maxLines = 1,
                color = Color.WHITE,
                typeface = boldTypeface
            )
            canvas.save()
            canvas.translate(headerTextLeft, headerTop + 6f)
            titleLayout.draw(canvas)
            canvas.restore()

            val artistLayout = fitTextLayout(
                text = safeArtist,
                maxWidth = headerTextWidth,
                maxHeight = 44,
                startTextSize = 27f,
                minTextSize = 20f,
                maxLines = 1,
                color = Color.argb(200, 255, 255, 255),
                typeface = regularTypeface
            )
            canvas.save()
            canvas.translate(headerTextLeft, headerTop + 6f + titleLayout.height + 4f)
            artistLayout.draw(canvas)
            canvas.restore()

            val lyricAreaTop = miniRect.bottom + 54f
            val lyricAreaBottom = innerRect.bottom - 152f
            val availableLyricHeight = (lyricAreaBottom - lyricAreaTop).toInt().coerceAtLeast(120)
            val lyricText = request.lyricLines
                .joinToString("\n")
                .ifBlank { context.getString(R.string.social_lyric_card_placeholder) }

            val lyricLayout = fitTextLayout(
                text = lyricText,
                maxWidth = contentWidth,
                maxHeight = availableLyricHeight,
                startTextSize = 64f,
                minTextSize = 30f,
                maxLines = 10,
                color = Color.WHITE,
                typeface = boldTypeface,
                lineSpacingMultiplier = 1.18f
            )
            val verticalOffset = lyricAreaTop + max(0f, (availableLyricHeight - lyricLayout.height) / 2f)
            canvas.save()
            canvas.translate(contentLeft, verticalOffset)
            lyricLayout.draw(canvas)
            canvas.restore()
        }

        drawBrandFooter(
            canvas = canvas,
            left = contentLeft,
            right = innerRect.right - contentPad,
            centerY = innerRect.bottom - 52f,
            logoBitmap = logoBitmap,
            songId = request.songId,
            qrSize = 104f,
            brandTypeface = boldTypeface
        )
    }

    private fun drawOpenCardContent(
        context: Context,
        canvas: Canvas,
        cardRect: RectF,
        request: LyricCardRenderRequest,
        coverBitmap: Bitmap?,
        logoBitmap: Bitmap?
    ) {
        val pad = 72f
        val contentLeft = cardRect.left + pad
        val contentWidth = (cardRect.width() - pad * 2).toInt().coerceAtLeast(100)
        val safeTitle = request.songTitle.ifBlank { context.getString(R.string.share_song_fallback) }
        val safeArtist = request.artistName.ifBlank { context.getString(R.string.common_artist) }
        val boldTypeface = montserratBold(context)
        val regularTypeface = montserratRegular(context)

        // Accent hairline top mark for Editorial template
        if (request.template == LyricCardTemplate.EDITORIAL) {
            val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#D5F47A") }
            canvas.drawRoundRect(
                RectF(contentLeft, cardRect.top + 64f, contentLeft + 96f, cardRect.top + 74f),
                5f,
                5f,
                barPaint
            )
        }

        if (request.mode == LyricCardMode.SONG) {
            val artSize = contentWidth * 0.86f
            val artLeft = cardRect.centerX() - artSize / 2f
            val artTop = cardRect.top + 118f
            val artRect = RectF(artLeft, artTop, artLeft + artSize, artTop + artSize)
            if (coverBitmap != null) {
                drawBitmapCenterCrop(canvas, coverBitmap, artRect, 36f)
            }

            val titleTop = artRect.bottom + 54f
            val footerTop = cardRect.bottom - 178f
            val titleLayout = fitTextLayout(
                text = safeTitle,
                maxWidth = contentWidth,
                maxHeight = ((footerTop - titleTop) * 0.56f).toInt().coerceAtLeast(60),
                startTextSize = 52f,
                minTextSize = 32f,
                maxLines = 2,
                color = Color.WHITE,
                typeface = boldTypeface,
                align = Layout.Alignment.ALIGN_CENTER
            )
            canvas.save()
            canvas.translate(contentLeft, titleTop)
            titleLayout.draw(canvas)
            canvas.restore()

            val artistTop = titleTop + titleLayout.height + 16f
            val artistLayout = fitTextLayout(
                text = safeArtist,
                maxWidth = contentWidth,
                maxHeight = (footerTop - artistTop - 16f).toInt().coerceAtLeast(36),
                startTextSize = 36f,
                minTextSize = 24f,
                maxLines = 2,
                color = Color.argb(210, 255, 255, 255),
                typeface = regularTypeface,
                align = Layout.Alignment.ALIGN_CENTER
            )
            canvas.save()
            canvas.translate(contentLeft, artistTop)
            artistLayout.draw(canvas)
            canvas.restore()
        } else {
            val headerTop = cardRect.top + 112f
            val miniSize = 104f
            val miniRect = RectF(contentLeft, headerTop, contentLeft + miniSize, headerTop + miniSize)
            if (coverBitmap != null) {
                drawBitmapCenterCrop(canvas, coverBitmap, miniRect, 20f)
            }
            val headerTextLeft = miniRect.right + 26f
            val headerTextWidth = (cardRect.right - pad - headerTextLeft).toInt().coerceAtLeast(100)
            val titleLayout = fitTextLayout(
                text = safeTitle,
                maxWidth = headerTextWidth,
                maxHeight = 58,
                startTextSize = 36f,
                minTextSize = 24f,
                maxLines = 1,
                color = Color.WHITE,
                typeface = boldTypeface
            )
            canvas.save()
            canvas.translate(headerTextLeft, headerTop + 8f)
            titleLayout.draw(canvas)
            canvas.restore()

            val artistLayout = fitTextLayout(
                text = safeArtist,
                maxWidth = headerTextWidth,
                maxHeight = 46,
                startTextSize = 28f,
                minTextSize = 20f,
                maxLines = 1,
                color = Color.argb(205, 255, 255, 255),
                typeface = regularTypeface
            )
            canvas.save()
            canvas.translate(headerTextLeft, headerTop + 8f + titleLayout.height + 6f)
            artistLayout.draw(canvas)
            canvas.restore()

            val lyricAreaTop = miniRect.bottom + 64f
            val lyricAreaBottom = cardRect.bottom - 178f
            val availableLyricHeight = (lyricAreaBottom - lyricAreaTop).toInt().coerceAtLeast(120)
            val lyricText = request.lyricLines
                .joinToString("\n")
                .ifBlank { context.getString(R.string.social_lyric_card_placeholder) }

            val lyricLayout = fitTextLayout(
                text = lyricText,
                maxWidth = contentWidth,
                maxHeight = availableLyricHeight,
                startTextSize = 68f,
                minTextSize = 32f,
                maxLines = 10,
                color = Color.WHITE,
                typeface = boldTypeface,
                lineSpacingMultiplier = 1.2f
            )
            val verticalOffset = lyricAreaTop + max(0f, (availableLyricHeight - lyricLayout.height) / 2f)
            canvas.save()
            canvas.translate(contentLeft, verticalOffset)
            lyricLayout.draw(canvas)
            canvas.restore()
        }

        drawBrandFooter(
            canvas = canvas,
            left = contentLeft,
            right = cardRect.right - pad,
            centerY = cardRect.bottom - 72f,
            logoBitmap = logoBitmap,
            songId = request.songId,
            qrSize = 112f,
            brandTypeface = boldTypeface
        )
    }

    private fun montserratBold(context: Context): Typeface =
        ResourcesCompat.getFont(context, R.font.montserrat_bold)
            ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)

    private fun montserratRegular(context: Context): Typeface =
        ResourcesCompat.getFont(context, R.font.montserrat_regular)
            ?: Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)

    private fun drawBrandFooter(
        canvas: Canvas,
        left: Float,
        right: Float,
        centerY: Float,
        logoBitmap: Bitmap?,
        songId: String,
        qrSize: Float,
        brandTypeface: Typeface
    ) {
        val logoSize = 42f
        if (logoBitmap != null) {
            val logoRect = RectF(left, centerY - logoSize / 2f, left + logoSize, centerY + logoSize / 2f)
            drawBitmapCenterCrop(canvas, logoBitmap, logoRect, 12f)
        }
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 31f
            typeface = brandTypeface
            letterSpacing = 0.03f
        }
        val fm = brandPaint.fontMetrics
        val baseline = centerY - (fm.ascent + fm.descent) / 2f
        val textStart = if (logoBitmap != null) left + logoSize + 14f else left
        canvas.drawText("GrandSoniq", textStart, baseline, brandPaint)

        val qrBottom = centerY + logoSize / 2f
        val qrRect = RectF(right - qrSize, qrBottom - qrSize, right, qrBottom)
        drawSongQrBadge(
            canvas = canvas,
            songId = songId,
            badgeRect = qrRect
        )
    }

    private fun drawSongQrBadge(
        canvas: Canvas,
        songId: String,
        badgeRect: RectF
    ) {
        val matrix = runCatching {
            GrandSoniqQrCode.encode(GrandSoniqShareLinks.songUrl(songId))
        }.getOrNull() ?: return

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val radius = badgeRect.width() * 0.14f
        canvas.drawRoundRect(badgeRect, radius, radius, bgPaint)

        val quietPad = badgeRect.width() * 0.09f
        val qrAreaSize = badgeRect.width() - quietPad * 2f
        val cellSize = qrAreaSize / matrix.size.toFloat()
        val startX = badgeRect.left + quietPad
        val startY = badgeRect.top + quietPad

        val modulePaint = Paint().apply {
            color = Color.rgb(18, 18, 20)
            style = Paint.Style.FILL
            isAntiAlias = false
        }

        for (row in 0 until matrix.size) {
            val top = startY + row * cellSize
            val bottom = startY + (row + 1) * cellSize
            for (col in 0 until matrix.size) {
                if (matrix[row, col]) {
                    val left = startX + col * cellSize
                    val right = startX + (col + 1) * cellSize
                    canvas.drawRect(left, top, right, bottom, modulePaint)
                }
            }
        }
    }

    private fun fitTextLayout(
        text: String,
        maxWidth: Int,
        maxHeight: Int,
        startTextSize: Float,
        minTextSize: Float,
        maxLines: Int,
        color: Int,
        typeface: Typeface,
        align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
        lineSpacingMultiplier: Float = 1.12f
    ): StaticLayout {
        var size = startTextSize
        while (size > minTextSize) {
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                this.textSize = size
                this.typeface = typeface
            }
            val layout = buildStaticLayout(
                text = text,
                paint = paint,
                width = maxWidth,
                maxLines = Int.MAX_VALUE,
                align = align,
                lineSpacingMultiplier = lineSpacingMultiplier,
                ellipsize = false
            )
            if (layout.height <= maxHeight && layout.lineCount <= maxLines) {
                return layout
            }
            size -= 4f
        }
        val minPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            this.textSize = minTextSize
            this.typeface = typeface
        }
        return buildStaticLayout(
            text = text,
            paint = minPaint,
            width = maxWidth,
            maxLines = maxLines,
            align = align,
            lineSpacingMultiplier = lineSpacingMultiplier,
            ellipsize = true
        )
    }

    private fun buildStaticLayout(
        text: String,
        paint: TextPaint,
        width: Int,
        maxLines: Int,
        align: Layout.Alignment,
        lineSpacingMultiplier: Float,
        ellipsize: Boolean
    ): StaticLayout {
        val builder = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(align)
            .setLineSpacing(0f, lineSpacingMultiplier)
            .setIncludePad(false)
            .setMaxLines(maxLines)
        if (ellipsize) {
            builder.setEllipsize(TextUtils.TruncateAt.END)
        }
        return builder.build()
    }

    private fun drawBitmapCenterCrop(
        canvas: Canvas,
        bitmap: Bitmap,
        dest: RectF,
        cornerRadius: Float
    ) {
        val bw = bitmap.width.toFloat().coerceAtLeast(1f)
        val bh = bitmap.height.toFloat().coerceAtLeast(1f)
        val scale = max(dest.width() / bw, dest.height() / bh)
        val scaledW = bw * scale
        val scaledH = bh * scale
        val left = dest.left + (dest.width() - scaledW) / 2f
        val top = dest.top + (dest.height() - scaledH) / 2f
        val targetRect = RectF(left, top, left + scaledW, top + scaledH)

        canvas.save()
        if (cornerRadius > 0f) {
            val path = Path().apply { addRoundRect(dest, cornerRadius, cornerRadius, Path.Direction.CW) }
            canvas.clipPath(path)
        } else {
            canvas.clipRect(dest)
        }
        canvas.drawBitmap(bitmap, null, targetRect, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        canvas.restore()
    }

    private fun createFastBlurBitmap(source: Bitmap, smallWidth: Int, smallHeight: Int): Bitmap {
        val tiny = Bitmap.createScaledBitmap(source, smallWidth, smallHeight, true)
        val expanded = Bitmap.createScaledBitmap(tiny, smallWidth * 6, smallHeight * 6, true)
        if (tiny !== source) tiny.recycle()
        return expanded
    }

    private fun blendColors(color1: Int, color2: Int, ratio: Float): Int {
        val clamped = ratio.coerceIn(0f, 1f)
        val inv = 1f - clamped
        val r = (Color.red(color1) * inv + Color.red(color2) * clamped).toInt()
        val g = (Color.green(color1) * inv + Color.green(color2) * clamped).toInt()
        val b = (Color.blue(color1) * inv + Color.blue(color2) * clamped).toInt()
        return Color.argb(255, r, g, b)
    }

    private fun loadLogoBitmap(context: Context): Bitmap? {
        BitmapFactory.decodeResource(context.resources, R.drawable.logo)?.let { return it }
        return runCatching {
            val drawable = ContextCompat.getDrawable(context, R.drawable.logo) ?: return null
            val targetSize = 256
            Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888).also { bmp ->
                val canvas = Canvas(bmp)
                drawable.setBounds(0, 0, targetSize, targetSize)
                drawable.draw(canvas)
            }
        }.getOrNull()
    }

    private suspend fun loadSoftwareBitmap(context: Context, url: String): Bitmap? {
        if (url.isBlank()) return null
        return runCatching {
            val request = ImageRequest.Builder(context)
                .data(url)
                .size(800, 800)
                .allowHardware(false)
                .build()
            val result = context.imageLoader.execute(request) as? SuccessResult ?: return null
            val drawable = result.drawable
            val w = drawable.intrinsicWidth.takeIf { it > 0 } ?: 600
            val h = drawable.intrinsicHeight.takeIf { it > 0 } ?: 600
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            drawable.setBounds(0, 0, w, h)
            drawable.draw(c)
            bmp
        }.getOrNull()
    }

    private fun loadUriBitmap(context: Context, uri: Uri): Bitmap? {
        return runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            var sampleSize = 1
            while (boundsOpts.outWidth / sampleSize > MAX_CUSTOM_BG_DECODE_DIM ||
                boundsOpts.outHeight / sampleSize > MAX_CUSTOM_BG_DECODE_DIM
            ) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
        }.getOrNull()
    }
}
