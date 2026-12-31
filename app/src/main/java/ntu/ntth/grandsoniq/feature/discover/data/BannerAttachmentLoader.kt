package ntu.ntth.grandsoniq.feature.discover.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.text.Html
import android.util.Xml
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import ntu.ntth.grandsoniq.core.network.CloudinaryImageUploader
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.Charset
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.zip.Inflater
import java.util.zip.ZipInputStream

data class BannerDocumentSection(
    val title: String,
    val content: String,
    val isTabular: Boolean = false
)

sealed interface BannerAttachmentContentState {
    data object None : BannerAttachmentContentState
    data object Loading : BannerAttachmentContentState
    data class Image(val url: String) : BannerAttachmentContentState
    data class Audio(val url: String, val fileName: String) : BannerAttachmentContentState
    data class Video(val url: String, val fileName: String) : BannerAttachmentContentState
    data class TextDocument(val text: String, val isTruncated: Boolean = false) : BannerAttachmentContentState
    data class StructuredDocument(
        val sections: List<BannerDocumentSection>,
        val isTruncated: Boolean = false
    ) : BannerAttachmentContentState
    data class PdfPages(val pages: List<ImageBitmap>, val totalPages: Int) : BannerAttachmentContentState
    data class BinaryInfo(
        val fileName: String,
        val mimeType: String,
        val sizeBytes: Long
    ) : BannerAttachmentContentState
    data class BlockedByHost(val statusCode: Int) : BannerAttachmentContentState
    data object Error : BannerAttachmentContentState
}

private class HttpBlockedException(val statusCode: Int) : IllegalStateException("HTTP $statusCode")

internal object BannerAttachmentLoader {
    private const val MAX_DOCUMENT_BYTES = 25 * 1024 * 1024
    private const val MAX_TEXT_CHARS = 80_000
    private const val MAX_PDF_PAGES = 20
    private const val MAX_PDF_WIDTH_PX = 1080
    private const val MAX_ZIP_ENTRY_BYTES = 16 * 1024 * 1024
    private const val MAX_ZIP_LIST_ENTRIES = 120
    private const val MAX_SECTIONS = 40

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "svg", "heic", "heif", "avif")
    private val AUDIO_EXTENSIONS = setOf("mp3", "wav", "m4a", "ogg", "oga", "flac", "aac", "opus", "wma")
    private val VIDEO_EXTENSIONS = setOf("mp4", "webm", "mov", "mkv", "m4v", "3gp", "avi")
    private val TEXT_EXTENSIONS = setOf(
        "txt", "md", "markdown", "csv", "tsv", "json", "xml", "lrc", "log",
        "yaml", "yml", "sql", "srt", "vtt", "ini", "conf", "cfg", "properties",
        "toml", "env", "kt", "java", "js", "ts", "tsx", "jsx", "py", "rb",
        "go", "rs", "c", "cpp", "h", "hpp", "cs", "php", "css", "scss", "sh", "bat", "gradle"
    )

    suspend fun extractTextFromLocalUri(
        context: Context,
        uri: Uri,
        fileName: String,
        mimeType: String
    ): String? = withContext(Dispatchers.IO) {
        val bytes = runCatching { readLocalUriBytes(context, uri) }.getOrNull()
            ?: return@withContext null
        if (bytes.isEmpty()) return@withContext null
        currentCoroutineContext().ensureActive()

        val hintedKind = detectHintedKind("", fileName, mimeType)
        val resolvedKind = resolveKindWithSniffing(hintedKind, bytes)
        val extracted = runCatching {
            when (resolvedKind) {
                AttachmentKind.IMAGE,
                AttachmentKind.AUDIO,
                AttachmentKind.VIDEO -> null
                AttachmentKind.PDF -> extractPdfTextBestEffort(bytes)
                AttachmentKind.DOCX -> contentStateToPlainText(extractDocx(bytes))
                AttachmentKind.PPTX -> contentStateToPlainText(extractPptx(bytes))
                AttachmentKind.XLSX -> contentStateToPlainText(extractXlsx(bytes))
                AttachmentKind.ODT -> contentStateToPlainText(extractOdt(bytes))
                AttachmentKind.ODS -> contentStateToPlainText(extractOds(bytes))
                AttachmentKind.ODP -> contentStateToPlainText(extractOdp(bytes))
                AttachmentKind.EPUB -> contentStateToPlainText(extractEpub(bytes))
                AttachmentKind.ZIP -> contentStateToPlainText(inspectZipArchive(bytes, fileName, mimeType))
                AttachmentKind.RTF -> contentStateToPlainText(extractRtf(bytes))
                AttachmentKind.HTML -> contentStateToPlainText(extractHtml(bytes))
                AttachmentKind.TEXT -> contentStateToPlainText(extractPlainText(bytes, fileName, mimeType))
                AttachmentKind.UNKNOWN -> contentStateToPlainText(extractFallbackReadableOrInfo(bytes, fileName, mimeType))
            }
        }.getOrNull()

        extracted?.trim()?.takeIf { it.isNotBlank() }?.take(MAX_TEXT_CHARS)
    }

    private fun readLocalUriBytes(context: Context, uri: Uri): ByteArray {
        val input = context.contentResolver.openInputStream(uri) ?: error("Cannot open URI")
        return input.use { stream ->
            val buffer = ByteArrayOutputStream()
            val chunk = ByteArray(8192)
            var total = 0
            while (true) {
                val read = stream.read(chunk)
                if (read == -1) break
                total += read
                check(total <= MAX_DOCUMENT_BYTES) { "Attachment exceeds limit" }
                buffer.write(chunk, 0, read)
            }
            buffer.toByteArray()
        }
    }

    private fun contentStateToPlainText(state: BannerAttachmentContentState): String? = when (state) {
        is BannerAttachmentContentState.TextDocument -> state.text
        is BannerAttachmentContentState.StructuredDocument -> state.sections.joinToString("\n\n") { section ->
            if (section.title.isNotBlank()) "### ${section.title}\n${section.content}" else section.content
        }
        else -> null
    }

    /**
     * Best-effort pure-Kotlin PDF text extractor for common uncompressed and FlateDecode text streams.
     * Falls back cleanly to null for image-only/scanned PDFs or custom font encodings.
     */
    private fun extractPdfTextBestEffort(bytes: ByteArray): String? {
        val rawLatin = String(bytes, Charsets.ISO_8859_1)
        val chunks = mutableListOf<String>()
        var searchFrom = 0
        while (searchFrom < rawLatin.length && chunks.sumOf { it.length } < MAX_TEXT_CHARS) {
            val streamMarker = rawLatin.indexOf("stream", startIndex = searchFrom)
            if (streamMarker < 0) break
            var dataStart = streamMarker + 6
            if (dataStart < rawLatin.length && rawLatin[dataStart] == '\r') dataStart++
            if (dataStart < rawLatin.length && rawLatin[dataStart] == '\n') dataStart++
            val endMarker = rawLatin.indexOf("endstream", startIndex = dataStart)
            if (endMarker < 0) break
            var dataEnd = endMarker
            while (dataEnd > dataStart && (rawLatin[dataEnd - 1] == '\n' || rawLatin[dataEnd - 1] == '\r')) {
                dataEnd--
            }
            val dictWindowStart = (streamMarker - 512).coerceAtLeast(0)
            val dictWindow = rawLatin.substring(dictWindowStart, streamMarker)
            if (dataEnd > dataStart && dataEnd - dataStart <= MAX_ZIP_ENTRY_BYTES) {
                val slice = bytes.copyOfRange(dataStart, dataEnd)
                val decodedStreamBytes = if (dictWindow.contains("/FlateDecode")) {
                    inflatePdfStream(slice) ?: slice
                } else {
                    slice
                }
                val streamText = String(decodedStreamBytes, Charsets.ISO_8859_1)
                if (streamText.contains("BT") && streamText.contains("ET")) {
                    extractPdfTextOperators(streamText, chunks)
                }
            }
            searchFrom = endMarker + 9
        }
        val combined = chunks.joinToString("\n")
            .replace(Regex("[ \\t]{2,}"), " ")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
        return combined.takeIf { it.length >= 2 }
    }

    private fun inflatePdfStream(data: ByteArray): ByteArray? = runCatching {
        val inflater = Inflater()
        try {
            inflater.setInput(data)
            val out = ByteArrayOutputStream()
            val buf = ByteArray(8192)
            var total = 0
            while (!inflater.finished() && total < MAX_ZIP_ENTRY_BYTES) {
                val count = inflater.inflate(buf)
                if (count == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) break
                } else {
                    total += count
                    out.write(buf, 0, count)
                }
            }
            out.toByteArray()
        } finally {
            inflater.end()
        }
    }.getOrNull()

    private fun extractPdfTextOperators(content: String, out: MutableList<String>) {
        val btRegex = Regex("BT(.*?)ET", setOf(RegexOption.DOT_MATCHES_ALL))
        val literalRegex = Regex("\\((?:\\\\.|[^\\\\()])*\\)\\s*(?:Tj|'|\\\")")
        val arrayRegex = Regex("\\[(.*?)\\]\\s*TJ", setOf(RegexOption.DOT_MATCHES_ALL))
        val innerLiteral = Regex("\\((?:\\\\.|[^\\\\()])*\\)")
        val innerHex = Regex("<([0-9A-Fa-f\\s]+)>")

        btRegex.findAll(content).forEach { blockMatch ->
            val block = blockMatch.groupValues[1]
            val lineBuilder = StringBuilder()

            arrayRegex.findAll(block).forEach { arrMatch ->
                val arrBody = arrMatch.groupValues[1]
                innerLiteral.findAll(arrBody).forEach { lit ->
                    val decoded = decodePdfLiteralString(lit.value.substring(1, lit.value.length - 1))
                    if (decoded.isNotEmpty()) lineBuilder.append(decoded)
                }
                if (lineBuilder.isNotEmpty() && !lineBuilder.endsWith(" ")) {
                    lineBuilder.append(' ')
                }
                if (innerLiteral.find(arrBody) == null) {
                    innerHex.findAll(arrBody).forEach { hex ->
                        val decoded = decodePdfHexString(hex.groupValues[1])
                        if (decoded.isNotEmpty()) lineBuilder.append(decoded)
                    }
                }
            }

            literalRegex.findAll(block).forEach { litMatch ->
                val raw = litMatch.value
                val closeIdx = raw.lastIndexOf(')')
                if (closeIdx > 1) {
                    val decoded = decodePdfLiteralString(raw.substring(1, closeIdx))
                    if (decoded.isNotEmpty()) {
                        if (lineBuilder.isNotEmpty() && !lineBuilder.endsWith(" ")) lineBuilder.append(' ')
                        lineBuilder.append(decoded)
                    }
                }
            }

            val line = lineBuilder.toString().trim()
            if (line.isNotBlank() && line.any { it.isLetterOrDigit() }) {
                out.add(line)
            }
        }
    }

    private fun decodePdfLiteralString(raw: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < raw.length) {
            val ch = raw[i]
            if (ch == '\\' && i + 1 < raw.length) {
                when (val next = raw[i + 1]) {
                    'n' -> { sb.append('\n'); i += 2 }
                    'r' -> { sb.append('\r'); i += 2 }
                    't' -> { sb.append('\t'); i += 2 }
                    'b' -> { sb.append('\b'); i += 2 }
                    'f' -> { sb.append('\u000C'); i += 2 }
                    '(', ')', '\\' -> { sb.append(next); i += 2 }
                    '\r', '\n' -> {
                        i += 2
                        if (next == '\r' && i < raw.length && raw[i] == '\n') i++
                    }
                    in '0'..'7' -> {
                        var octEnd = i + 2
                        while (octEnd < raw.length && octEnd < i + 4 && raw[octEnd] in '0'..'7') octEnd++
                        val code = raw.substring(i + 1, octEnd).toIntOrNull(8)
                        if (code != null) sb.append(code.toChar())
                        i = octEnd
                    }
                    else -> { sb.append(next); i += 2 }
                }
            } else {
                sb.append(ch)
                i++
            }
        }
        return sb.toString()
    }

    private fun decodePdfHexString(rawHex: String): String {
        val clean = rawHex.filter { !it.isWhitespace() }
        if (clean.length < 2) return ""
        val padded = if (clean.length % 2 == 1) "${clean}0" else clean
        val bytes = ByteArray(padded.length / 2) { idx ->
            padded.substring(idx * 2, idx * 2 + 2).toIntOrNull(16)?.toByte() ?: 0
        }
        return when {
            bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
            bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
            else -> String(bytes, Charsets.UTF_8).replace("\uFFFD", "")
        }
    }

    suspend fun load(
        context: Context,
        url: String,
        fileName: String,
        mimeType: String
    ): BannerAttachmentContentState = withContext(Dispatchers.IO) {
        val cleanUrl = url.trim()
        if (cleanUrl.isBlank()) return@withContext BannerAttachmentContentState.None

        val hintedKind = detectHintedKind(cleanUrl, fileName, mimeType)
        when (hintedKind) {
            AttachmentKind.IMAGE -> return@withContext BannerAttachmentContentState.Image(cleanUrl)
            AttachmentKind.AUDIO -> return@withContext BannerAttachmentContentState.Audio(cleanUrl, fileName)
            AttachmentKind.VIDEO -> return@withContext BannerAttachmentContentState.Video(cleanUrl, fileName)
            else -> Unit
        }

        val downloaded = try {
            downloadBytes(cleanUrl)
        } catch (blocked: HttpBlockedException) {
            return@withContext BannerAttachmentContentState.BlockedByHost(blocked.statusCode)
        } catch (_: Throwable) {
            return@withContext BannerAttachmentContentState.Error
        }
        currentCoroutineContext().ensureActive()

        val resolvedKind = resolveKindWithSniffing(hintedKind, downloaded)
        return@withContext runCatching {
            when (resolvedKind) {
                AttachmentKind.IMAGE -> BannerAttachmentContentState.Image(cleanUrl)
                AttachmentKind.AUDIO -> BannerAttachmentContentState.Audio(cleanUrl, fileName)
                AttachmentKind.VIDEO -> BannerAttachmentContentState.Video(cleanUrl, fileName)
                AttachmentKind.PDF -> renderPdf(context, downloaded)
                AttachmentKind.DOCX -> extractDocx(downloaded)
                AttachmentKind.PPTX -> extractPptx(downloaded)
                AttachmentKind.XLSX -> extractXlsx(downloaded)
                AttachmentKind.ODT -> extractOdt(downloaded)
                AttachmentKind.ODS -> extractOds(downloaded)
                AttachmentKind.ODP -> extractOdp(downloaded)
                AttachmentKind.EPUB -> extractEpub(downloaded)
                AttachmentKind.ZIP -> inspectZipArchive(downloaded, fileName, mimeType)
                AttachmentKind.RTF -> extractRtf(downloaded)
                AttachmentKind.HTML -> extractHtml(downloaded)
                AttachmentKind.TEXT -> extractPlainText(downloaded, fileName, mimeType)
                AttachmentKind.UNKNOWN -> extractFallbackReadableOrInfo(downloaded, fileName, mimeType)
            }
        }.getOrElse {
            extractFallbackReadableOrInfo(downloaded, fileName, mimeType)
        }
    }

    private enum class AttachmentKind {
        IMAGE, AUDIO, VIDEO, PDF,
        DOCX, PPTX, XLSX,
        ODT, ODS, ODP,
        EPUB, ZIP, RTF, HTML, TEXT,
        UNKNOWN
    }

    private fun detectHintedKind(url: String, fileName: String, mimeType: String): AttachmentKind {
        val lowerMime = mimeType.trim().lowercase(Locale.ROOT)
        val ext = extractExtension(fileName).ifBlank { extractExtension(url) }
        return when {
            lowerMime.startsWith("image/") || ext in IMAGE_EXTENSIONS -> AttachmentKind.IMAGE
            lowerMime.startsWith("audio/") || ext in AUDIO_EXTENSIONS -> AttachmentKind.AUDIO
            lowerMime.startsWith("video/") || ext in VIDEO_EXTENSIONS -> AttachmentKind.VIDEO
            lowerMime == "application/pdf" || ext == "pdf" -> AttachmentKind.PDF
            lowerMime.contains("wordprocessingml.document") || ext == "docx" -> AttachmentKind.DOCX
            lowerMime.contains("presentationml.presentation") || ext == "pptx" -> AttachmentKind.PPTX
            lowerMime.contains("spreadsheetml.sheet") || ext == "xlsx" -> AttachmentKind.XLSX
            lowerMime.contains("opendocument.text") || ext == "odt" -> AttachmentKind.ODT
            lowerMime.contains("opendocument.spreadsheet") || ext == "ods" -> AttachmentKind.ODS
            lowerMime.contains("opendocument.presentation") || ext == "odp" -> AttachmentKind.ODP
            lowerMime == "application/epub+zip" || ext == "epub" -> AttachmentKind.EPUB
            lowerMime == "application/zip" || lowerMime == "application/x-zip-compressed" || ext == "zip" ->
                AttachmentKind.ZIP
            lowerMime == "application/rtf" || lowerMime == "text/rtf" || ext == "rtf" -> AttachmentKind.RTF
            lowerMime == "text/html" || ext in setOf("html", "htm", "xhtml") -> AttachmentKind.HTML
            lowerMime.startsWith("text/") ||
                lowerMime in setOf("application/json", "application/xml", "text/xml", "application/javascript") ||
                ext in TEXT_EXTENSIONS -> AttachmentKind.TEXT
            else -> AttachmentKind.UNKNOWN
        }
    }

    private fun resolveKindWithSniffing(hinted: AttachmentKind, bytes: ByteArray): AttachmentKind {
        if (bytes.isEmpty()) return hinted
        // Magic bytes take priority for PDF, images, RTF, and OOXML/ODF/EPUB zips when hinted is generic/unknown.
        if (startsWithAscii(bytes, "%PDF-")) return AttachmentKind.PDF
        if (isImageMagic(bytes)) return AttachmentKind.IMAGE
        if (startsWithAscii(bytes, "{\\rtf")) return AttachmentKind.RTF
        if (isAudioMagic(bytes) && hinted == AttachmentKind.UNKNOWN) return AttachmentKind.AUDIO
        if (isVideoMagic(bytes) && hinted == AttachmentKind.UNKNOWN) return AttachmentKind.VIDEO
        if (isZipMagic(bytes)) {
            if (hinted in setOf(
                    AttachmentKind.DOCX, AttachmentKind.PPTX, AttachmentKind.XLSX,
                    AttachmentKind.ODT, AttachmentKind.ODS, AttachmentKind.ODP,
                    AttachmentKind.EPUB
                )
            ) {
                return hinted
            }
            return sniffZipSubtype(bytes)
        }
        if (hinted != AttachmentKind.UNKNOWN) return hinted
        if (isProbablyText(bytes)) return AttachmentKind.TEXT
        return AttachmentKind.UNKNOWN
    }

    private fun sniffZipSubtype(bytes: ByteArray): AttachmentKind {
        val names = mutableListOf<String>()
        runCatching {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var count = 0
                while (count < 80) {
                    val entry = zis.nextEntry ?: break
                    names.add(entry.name.lowercase(Locale.ROOT))
                    zis.closeEntry()
                    count++
                }
            }
        }
        return when {
            names.any { it == "word/document.xml" } -> AttachmentKind.DOCX
            names.any { it.startsWith("ppt/slides/") && it.endsWith(".xml") } -> AttachmentKind.PPTX
            names.any { it.startsWith("xl/worksheets/") && it.endsWith(".xml") } -> AttachmentKind.XLSX
            names.any { it == "meta-inf/container.xml" } && names.any { it.endsWith(".xhtml") || it.endsWith(".html") } ->
                AttachmentKind.EPUB
            names.any { it == "content.xml" } -> {
                val mimetypeBytes = readZipEntries(bytes) { it.equals("mimetype", ignoreCase = true) }["mimetype"]
                val mimeText = mimetypeBytes?.toString(Charsets.UTF_8)?.trim().orEmpty().lowercase(Locale.ROOT)
                when {
                    mimeText.contains("spreadsheet") -> AttachmentKind.ODS
                    mimeText.contains("presentation") -> AttachmentKind.ODP
                    else -> AttachmentKind.ODT
                }
            }
            else -> AttachmentKind.ZIP
        }
    }

    private fun isZipMagic(bytes: ByteArray): Boolean =
        bytes.size >= 4 &&
            bytes[0] == 0x50.toByte() &&
            bytes[1] == 0x4B.toByte() &&
            (bytes[2] == 0x03.toByte() || bytes[2] == 0x05.toByte() || bytes[2] == 0x07.toByte())

    private fun isImageMagic(bytes: ByteArray): Boolean {
        if (bytes.size < 12) return false
        val isPng = bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() && bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
        val isJpg = bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()
        val isGif = startsWithAscii(bytes, "GIF87a") || startsWithAscii(bytes, "GIF89a")
        val isWebp = startsWithAscii(bytes, "RIFF") && bytes.sliceArray(8..11).toString(Charsets.US_ASCII) == "WEBP"
        val isBmp = bytes[0] == 0x42.toByte() && bytes[1] == 0x4D.toByte()
        return isPng || isJpg || isGif || isWebp || isBmp
    }

    private fun isAudioMagic(bytes: ByteArray): Boolean {
        if (bytes.size < 12) return false
        val isId3 = startsWithAscii(bytes, "ID3")
        val isOgg = startsWithAscii(bytes, "OggS")
        val isFlac = startsWithAscii(bytes, "fLaC")
        val isWav = startsWithAscii(bytes, "RIFF") && bytes.sliceArray(8..11).toString(Charsets.US_ASCII) == "WAVE"
        val isMp3Frame = bytes[0] == 0xFF.toByte() && (bytes[1].toInt() and 0xE0) == 0xE0
        return isId3 || isOgg || isFlac || isWav || isMp3Frame
    }

    private fun isVideoMagic(bytes: ByteArray): Boolean {
        if (bytes.size < 12) return false
        val isWebm = bytes[0] == 0x1A.toByte() && bytes[1] == 0x45.toByte() && bytes[2] == 0xDF.toByte() && bytes[3] == 0xA3.toByte()
        val isFtyp = bytes.sliceArray(4..7).toString(Charsets.US_ASCII) == "ftyp"
        return isWebm || isFtyp
    }

    private fun startsWithAscii(bytes: ByteArray, prefix: String): Boolean {
        if (bytes.size < prefix.length) return false
        for (i in prefix.indices) {
            if (bytes[i] != prefix[i].code.toByte()) return false
        }
        return true
    }

    private fun isProbablyText(bytes: ByteArray): Boolean {
        val sampleSize = bytes.size.coerceAtMost(4096)
        if (sampleSize == 0) return false
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) return true
        if (bytes.size >= 2 && ((bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) || (bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()))) return true
        var controlCount = 0
        for (i in 0 until sampleSize) {
            val b = bytes[i].toInt() and 0xFF
            if (b == 0) return false
            if (b < 0x20 && b != 0x09 && b != 0x0A && b != 0x0D) controlCount++
        }
        return controlCount.toFloat() / sampleSize.toFloat() < 0.02f
    }

    private fun extractExtension(source: String): String {
        val clean = source.substringBefore('?').substringBefore('#').trim()
        val lastDot = clean.lastIndexOf('.')
        if (lastDot < 0 || lastDot == clean.lastIndex) return ""
        return clean.substring(lastDot + 1).lowercase(Locale.ROOT)
    }

    private fun downloadBytes(url: String): ByteArray {
        val request = Request.Builder().url(url).get().build()
        httpClient.newCall(request).execute().use { response ->
            if (response.code == 401 || response.code == 403) {
                throw HttpBlockedException(response.code)
            }
            check(response.isSuccessful) { "HTTP ${response.code}" }
            val body = response.body ?: error("Empty response body")
            val contentLength = body.contentLength()
            check(contentLength <= MAX_DOCUMENT_BYTES) { "Attachment exceeds limit" }
            body.byteStream().use { input ->
                val buffer = ByteArrayOutputStream()
                val chunk = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = input.read(chunk)
                    if (read == -1) break
                    total += read
                    check(total <= MAX_DOCUMENT_BYTES) { "Attachment exceeds limit" }
                    buffer.write(chunk, 0, read)
                }
                return buffer.toByteArray()
            }
        }
    }

    private suspend fun renderPdf(context: Context, bytes: ByteArray): BannerAttachmentContentState {
        val tempFile = File.createTempFile("banner_pdf_", ".pdf", context.cacheDir)
        var descriptor: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        val bitmaps = mutableListOf<ImageBitmap>()
        var totalPages = 0
        try {
            tempFile.writeBytes(bytes)
            descriptor = ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(descriptor)
            totalPages = renderer.pageCount
            val renderCount = totalPages.coerceAtMost(MAX_PDF_PAGES)
            for (index in 0 until renderCount) {
                currentCoroutineContext().ensureActive()
                val page = renderer.openPage(index)
                try {
                    val safeWidth = page.width.coerceAtLeast(1)
                    val safeHeight = page.height.coerceAtLeast(1)
                    val scale = (MAX_PDF_WIDTH_PX.toFloat() / safeWidth.toFloat()).coerceAtMost(2.0f)
                    val targetWidth = (safeWidth * scale).toInt().coerceIn(1, MAX_PDF_WIDTH_PX)
                    val targetHeight = (safeHeight * scale).toInt().coerceIn(1, MAX_PDF_WIDTH_PX * 3)
                    val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(AndroidColor.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmaps.add(bitmap.asImageBitmap())
                } finally {
                    page.close()
                }
            }
        } finally {
            runCatching { renderer?.close() }
            runCatching { descriptor?.close() }
            runCatching { tempFile.delete() }
        }
        return if (bitmaps.isEmpty()) {
            BannerAttachmentContentState.Error
        } else {
            BannerAttachmentContentState.PdfPages(pages = bitmaps, totalPages = totalPages)
        }
    }

    private fun extractDocx(bytes: ByteArray): BannerAttachmentContentState {
        val xmlBytes = readZipEntries(bytes) { it == "word/document.xml" }["word/document.xml"]
            ?: return BannerAttachmentContentState.Error
        val text = parseXmlParagraphs(
            xmlBytes = xmlBytes,
            paragraphTags = setOf("p"),
            textTags = setOf("t"),
            breakTags = setOf("br"),
            tabTags = setOf("tab")
        )
        return toTextState(text)
    }

    private fun extractOdt(bytes: ByteArray): BannerAttachmentContentState {
        val xmlBytes = readZipEntries(bytes) { it == "content.xml" }["content.xml"]
            ?: return BannerAttachmentContentState.Error
        val text = parseXmlParagraphs(
            xmlBytes = xmlBytes,
            paragraphTags = setOf("p", "h"),
            textTags = setOf("p", "h", "span"),
            breakTags = setOf("line-break"),
            tabTags = setOf("tab")
        )
        return toTextState(text)
    }

    private fun extractPptx(bytes: ByteArray): BannerAttachmentContentState {
        val slideRegex = Regex("^ppt/slides/slide(\\d+)\\.xml$")
        val entries = readZipEntries(bytes) { slideRegex.matches(it) }
        if (entries.isEmpty()) return BannerAttachmentContentState.Error
        val sortedSlides = entries.entries.sortedBy { (name, _) ->
            slideRegex.find(name)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: Int.MAX_VALUE
        }
        val sections = mutableListOf<BannerDocumentSection>()
        var truncated = sortedSlides.size > MAX_SECTIONS
        var charTotal = 0
        sortedSlides.take(MAX_SECTIONS).forEachIndexed { index, (_, xmlBytes) ->
            val slideText = parseXmlParagraphs(
                xmlBytes = xmlBytes,
                paragraphTags = setOf("p"),
                textTags = setOf("t"),
                breakTags = setOf("br"),
                tabTags = emptySet()
            )
            if (slideText.isNotBlank()) {
                val allowed = (MAX_TEXT_CHARS - charTotal).coerceAtLeast(0)
                if (allowed == 0) {
                    truncated = true
                    return@forEachIndexed
                }
                val clipped = slideText.take(allowed)
                if (clipped.length < slideText.length) truncated = true
                charTotal += clipped.length
                sections.add(BannerDocumentSection(title = "Slide ${index + 1}", content = clipped))
            }
        }
        return if (sections.isEmpty()) BannerAttachmentContentState.Error
        else BannerAttachmentContentState.StructuredDocument(sections, truncated)
    }

    private fun extractOdp(bytes: ByteArray): BannerAttachmentContentState {
        val xmlBytes = readZipEntries(bytes) { it == "content.xml" }["content.xml"]
            ?: return BannerAttachmentContentState.Error
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")

        val sections = mutableListOf<BannerDocumentSection>()
        var currentTitle = ""
        val currentLines = mutableListOf<String>()
        val currentPara = StringBuilder()
        var inPage = false
        var textDepth = 0
        var pageIndex = 0
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name?.lowercase(Locale.ROOT).orEmpty()
                    if (tag == "page") {
                        inPage = true
                        pageIndex++
                        currentTitle = parser.getAttributeValue(null, "name").orEmpty()
                            .ifBlank { "Slide $pageIndex" }
                        currentLines.clear()
                    }
                    if (inPage && (tag == "p" || tag == "h")) currentPara.setLength(0)
                    if (inPage && (tag == "p" || tag == "h" || tag == "span")) textDepth++
                    if (inPage && tag == "line-break" && currentPara.isNotEmpty()) currentPara.append('\n')
                }
                XmlPullParser.TEXT -> {
                    if (inPage && textDepth > 0 && !parser.text.isNullOrEmpty()) {
                        currentPara.append(parser.text)
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name?.lowercase(Locale.ROOT).orEmpty()
                    if (inPage && (tag == "p" || tag == "h" || tag == "span") && textDepth > 0) textDepth--
                    if (inPage && (tag == "p" || tag == "h")) {
                        val line = currentPara.toString().trim()
                        if (line.isNotBlank()) currentLines.add(line)
                        currentPara.setLength(0)
                    }
                    if (tag == "page" && inPage) {
                        inPage = false
                        val body = currentLines.joinToString("\n\n").trim()
                        if (body.isNotBlank() && sections.size < MAX_SECTIONS) {
                            sections.add(BannerDocumentSection(title = currentTitle, content = body))
                        }
                    }
                }
            }
            event = parser.next()
        }
        return if (sections.isEmpty()) extractOdt(bytes)
        else BannerAttachmentContentState.StructuredDocument(sections)
    }

    private fun extractXlsx(bytes: ByteArray): BannerAttachmentContentState {
        val sheetRegex = Regex("^xl/worksheets/sheet(\\d+)\\.xml$")
        val entries = readZipEntries(bytes) { name ->
            name == "xl/sharedStrings.xml" || name == "xl/workbook.xml" || sheetRegex.matches(name)
        }
        val sharedStrings = entries["xl/sharedStrings.xml"]?.let(::parseXlsxSharedStrings).orEmpty()
        val sheetNames = entries["xl/workbook.xml"]?.let(::parseXlsxSheetNames).orEmpty()
        val sheetEntries = entries.entries
            .filter { sheetRegex.matches(it.key) }
            .sortedBy { sheetRegex.find(it.key)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: Int.MAX_VALUE }
        if (sheetEntries.isEmpty()) return BannerAttachmentContentState.Error

        val sections = mutableListOf<BannerDocumentSection>()
        var charTotal = 0
        var truncated = sheetEntries.size > MAX_SECTIONS
        sheetEntries.take(MAX_SECTIONS).forEachIndexed { idx, (_, xmlBytes) ->
            val rows = parseXlsxSheetRows(xmlBytes, sharedStrings)
            if (rows.isNotEmpty()) {
                val joined = rows.joinToString("\n")
                val allowed = (MAX_TEXT_CHARS - charTotal).coerceAtLeast(0)
                if (allowed == 0) {
                    truncated = true
                    return@forEachIndexed
                }
                val clipped = joined.take(allowed)
                if (clipped.length < joined.length) truncated = true
                charTotal += clipped.length
                val title = sheetNames.getOrNull(idx)?.takeIf { it.isNotBlank() } ?: "Sheet ${idx + 1}"
                sections.add(BannerDocumentSection(title = title, content = clipped, isTabular = true))
            }
        }
        return if (sections.isEmpty()) BannerAttachmentContentState.Error
        else BannerAttachmentContentState.StructuredDocument(sections, truncated)
    }

    private fun parseXlsxSharedStrings(xmlBytes: ByteArray): List<String> {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        val list = mutableListOf<String>()
        val current = StringBuilder()
        var inSi = false
        var inT = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name?.lowercase(Locale.ROOT)) {
                    "si" -> { inSi = true; current.setLength(0) }
                    "t" -> if (inSi) inT = true
                }
                XmlPullParser.TEXT -> if (inT && !parser.text.isNullOrEmpty()) current.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name?.lowercase(Locale.ROOT)) {
                    "t" -> inT = false
                    "si" -> { inSi = false; list.add(current.toString()) }
                }
            }
            event = parser.next()
        }
        return list
    }

    private fun parseXlsxSheetNames(xmlBytes: ByteArray): List<String> {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        val names = mutableListOf<String>()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name?.equals("sheet", ignoreCase = true) == true) {
                parser.getAttributeValue(null, "name")?.let(names::add)
            }
            event = parser.next()
        }
        return names
    }

    private fun parseXlsxSheetRows(xmlBytes: ByteArray, sharedStrings: List<String>): List<String> {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        val rows = mutableListOf<String>()
        val currentCells = mutableListOf<String>()
        var cellType = ""
        val valueBuilder = StringBuilder()
        var inValueOrText = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name?.lowercase(Locale.ROOT)) {
                    "row" -> currentCells.clear()
                    "c" -> {
                        cellType = parser.getAttributeValue(null, "t").orEmpty()
                        valueBuilder.setLength(0)
                    }
                    "v", "t" -> {
                        inValueOrText = true
                        if (parser.name?.equals("v", ignoreCase = true) == true) valueBuilder.setLength(0)
                    }
                }
                XmlPullParser.TEXT -> if (inValueOrText && !parser.text.isNullOrEmpty()) valueBuilder.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name?.lowercase(Locale.ROOT)) {
                    "v", "t" -> inValueOrText = false
                    "c" -> {
                        val raw = valueBuilder.toString().trim()
                        val resolved = if (cellType == "s") {
                            raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) }.orEmpty()
                        } else if (cellType == "b") {
                            if (raw == "1") "TRUE" else "FALSE"
                        } else {
                            raw
                        }
                        if (resolved.isNotBlank()) currentCells.add(resolved.replace("\n", " "))
                        valueBuilder.setLength(0)
                    }
                    "row" -> {
                        if (currentCells.isNotEmpty() && rows.size < 400) {
                            rows.add(currentCells.joinToString("  |  "))
                        }
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun extractOds(bytes: ByteArray): BannerAttachmentContentState {
        val xmlBytes = readZipEntries(bytes) { it == "content.xml" }["content.xml"]
            ?: return BannerAttachmentContentState.Error
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")

        val sections = mutableListOf<BannerDocumentSection>()
        var currentSheet = ""
        val rows = mutableListOf<String>()
        val cells = mutableListOf<String>()
        val cellText = StringBuilder()
        var inCellText = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name?.lowercase(Locale.ROOT)) {
                    "table" -> {
                        currentSheet = parser.getAttributeValue(null, "name").orEmpty()
                            .ifBlank { "Sheet ${sections.size + 1}" }
                        rows.clear()
                    }
                    "table-row" -> cells.clear()
                    "p" -> { inCellText = true; cellText.setLength(0) }
                }
                XmlPullParser.TEXT -> if (inCellText && !parser.text.isNullOrEmpty()) cellText.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name?.lowercase(Locale.ROOT)) {
                    "p" -> {
                        inCellText = false
                        val v = cellText.toString().trim()
                        if (v.isNotBlank()) cells.add(v)
                    }
                    "table-row" -> if (cells.isNotEmpty() && rows.size < 400) rows.add(cells.joinToString("  |  "))
                    "table" -> if (rows.isNotEmpty() && sections.size < MAX_SECTIONS) {
                        sections.add(
                            BannerDocumentSection(
                                title = currentSheet,
                                content = rows.joinToString("\n"),
                                isTabular = true
                            )
                        )
                    }
                }
            }
            event = parser.next()
        }
        return if (sections.isEmpty()) extractOdt(bytes)
        else BannerAttachmentContentState.StructuredDocument(sections)
    }

    private fun extractEpub(bytes: ByteArray): BannerAttachmentContentState {
        val entries = readZipEntries(bytes) { name ->
            val lower = name.lowercase(Locale.ROOT)
            lower.endsWith(".xhtml") || lower.endsWith(".html") || lower.endsWith(".htm")
        }
        if (entries.isEmpty()) return BannerAttachmentContentState.Error
        val sections = mutableListOf<BannerDocumentSection>()
        var charTotal = 0
        var truncated = entries.size > MAX_SECTIONS
        entries.entries.sortedBy { it.key }.take(MAX_SECTIONS).forEachIndexed { idx, (name, htmlBytes) ->
            val plain = stripHtmlToText(htmlBytes)
            if (plain.isNotBlank()) {
                val allowed = (MAX_TEXT_CHARS - charTotal).coerceAtLeast(0)
                if (allowed == 0) {
                    truncated = true
                    return@forEachIndexed
                }
                val clipped = plain.take(allowed)
                if (clipped.length < plain.length) truncated = true
                charTotal += clipped.length
                val title = name.substringAfterLast('/').substringBeforeLast('.').ifBlank { "Phần ${idx + 1}" }
                sections.add(BannerDocumentSection(title = title, content = clipped))
            }
        }
        return if (sections.isEmpty()) BannerAttachmentContentState.Error
        else BannerAttachmentContentState.StructuredDocument(sections, truncated)
    }

    private fun inspectZipArchive(bytes: ByteArray, fileName: String, mimeType: String): BannerAttachmentContentState {
        val entriesList = mutableListOf<String>()
        val textPreviews = mutableListOf<BannerDocumentSection>()
        var totalFiles = 0
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                try {
                    if (!entry.isDirectory) {
                        totalFiles++
                        if (entriesList.size < MAX_ZIP_LIST_ENTRIES) {
                            val sizeLabel = if (entry.size >= 0) " (${formatBytes(entry.size)})" else ""
                            entriesList.add("• ${entry.name}$sizeLabel")
                        }
                        val ext = extractExtension(entry.name)
                        if (textPreviews.size < 5 && ext in TEXT_EXTENSIONS) {
                            val out = ByteArrayOutputStream()
                            val buf = ByteArray(4096)
                            var readTotal = 0
                            while (readTotal < 16_000) {
                                val r = zis.read(buf, 0, (16_000 - readTotal).coerceAtMost(buf.size))
                                if (r == -1) break
                                out.write(buf, 0, r)
                                readTotal += r
                            }
                            val text = CloudinaryImageUploader.decodeLyricsBytes(out.toByteArray()).trim()
                            if (text.isNotBlank()) {
                                textPreviews.add(BannerDocumentSection(title = entry.name, content = text))
                            }
                        }
                    }
                } finally {
                    zis.closeEntry()
                }
            }
        }
        if (entriesList.isEmpty()) {
            return BannerAttachmentContentState.BinaryInfo(fileName, mimeType, bytes.size.toLong())
        }
        val sections = buildList {
            add(
                BannerDocumentSection(
                    title = "${fileName.ifBlank { "ZIP" }} ($totalFiles)",
                    content = entriesList.joinToString("\n")
                )
            )
            addAll(textPreviews)
        }
        return BannerAttachmentContentState.StructuredDocument(
            sections = sections,
            isTruncated = totalFiles > MAX_ZIP_LIST_ENTRIES
        )
    }

    private fun extractRtf(bytes: ByteArray): BannerAttachmentContentState {
        val raw = bytes.toString(Charset.forName("windows-1252"))
        val out = StringBuilder()
        var i = 0
        var groupDepth = 0
        var skipDepth = Int.MAX_VALUE
        while (i < raw.length) {
            val ch = raw[i]
            when (ch) {
                '{' -> {
                    groupDepth++
                    if (raw.startsWith("{\\*", i) ||
                        raw.startsWith("{\\fonttbl", i) ||
                        raw.startsWith("{\\colortbl", i) ||
                        raw.startsWith("{\\stylesheet", i) ||
                        raw.startsWith("{\\info", i)
                    ) {
                        if (groupDepth < skipDepth) skipDepth = groupDepth
                    }
                    i++
                }
                '}' -> {
                    if (groupDepth == skipDepth) skipDepth = Int.MAX_VALUE
                    groupDepth = (groupDepth - 1).coerceAtLeast(0)
                    i++
                }
                '\\' -> {
                    i++
                    if (i >= raw.length) break
                    val next = raw[i]
                    if (next == '\'' && i + 2 < raw.length) {
                        val hex = raw.substring(i + 1, i + 3).toIntOrNull(16)
                        if (hex != null && groupDepth < skipDepth) out.append(hex.toChar())
                        i += 3
                    } else if (next == '\\' || next == '{' || next == '}') {
                        if (groupDepth < skipDepth) out.append(next)
                        i++
                    } else {
                        val cmdStart = i
                        while (i < raw.length && raw[i].isLetter()) i++
                        val cmd = raw.substring(cmdStart, i)
                        val numStart = i
                        if (i < raw.length && (raw[i] == '-' || raw[i].isDigit())) {
                            i++
                            while (i < raw.length && raw[i].isDigit()) i++
                        }
                        val num = raw.substring(numStart, i).toIntOrNull()
                        if (i < raw.length && raw[i] == ' ') i++
                        if (groupDepth < skipDepth) {
                            when (cmd) {
                                "par", "line" -> out.append('\n')
                                "tab" -> out.append('\t')
                                "u" -> if (num != null) {
                                    out.append(num.toChar())
                                    if (i < raw.length && raw[i] == '?') i++
                                }
                            }
                        }
                    }
                }
                '\r', '\n' -> i++
                else -> {
                    if (groupDepth < skipDepth) out.append(ch)
                    i++
                }
            }
        }
        return toTextState(out.toString().replace(Regex("\n{3,}"), "\n\n"))
    }

    private fun extractHtml(bytes: ByteArray): BannerAttachmentContentState =
        toTextState(stripHtmlToText(bytes))

    private fun stripHtmlToText(bytes: ByteArray): String {
        val raw = CloudinaryImageUploader.decodeLyricsBytes(bytes)
        val cleaned = raw
            .replace(Regex("(?is)<script.*?</script>"), "")
            .replace(Regex("(?is)<style.*?</style>"), "")
            .replace(Regex("(?is)<head.*?</head>"), "")
        return Html.fromHtml(cleaned, Html.FROM_HTML_MODE_COMPACT).toString()
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    private fun extractPlainText(
        bytes: ByteArray,
        fileName: String,
        mimeType: String
    ): BannerAttachmentContentState {
        val raw = CloudinaryImageUploader.decodeLyricsBytes(bytes)
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .trim()
        val ext = extractExtension(fileName)
        val formatted = when {
            ext == "csv" || mimeType.equals("text/csv", ignoreCase = true) ->
                raw.lines().joinToString("\n") { line ->
                    splitCsvLine(line).joinToString("  |  ") { cell -> cell.trim() }
                }
            ext == "tsv" ->
                raw.lines().joinToString("\n") { line ->
                    line.split('\t').joinToString("  |  ") { cell -> cell.trim() }
                }
            ext == "md" || ext == "markdown" ->
                raw.lines().joinToString("\n") { line ->
                    line
                        .replace(Regex("^#{1,6}\\s+"), "")
                        .replace(Regex("\\*\\*(.+?)\\*\\*"), "$1")
                        .replace(Regex("__(.+?)__"), "$1")
                }
            else -> raw
        }
        return toTextState(formatted)
    }

    private fun splitCsvLine(line: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> { out.add(cur.toString()); cur.setLength(0) }
                else -> cur.append(ch)
            }
        }
        out.add(cur.toString())
        return out
    }

    private fun extractFallbackReadableOrInfo(
        bytes: ByteArray,
        fileName: String,
        mimeType: String
    ): BannerAttachmentContentState {
        if (isProbablyText(bytes)) {
            return extractPlainText(bytes, fileName, mimeType)
        }
        val runs = extractReadableTextRuns(bytes)
        return if (runs.length >= 40) {
            toTextState(runs)
        } else {
            BannerAttachmentContentState.BinaryInfo(
                fileName = fileName,
                mimeType = mimeType,
                sizeBytes = bytes.size.toLong()
            )
        }
    }

    private fun extractReadableTextRuns(bytes: ByteArray): String {
        val limit = bytes.size.coerceAtMost(512 * 1024)
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        for (i in 0 until limit) {
            val b = bytes[i].toInt() and 0xFF
            if (b in 0x20..0x7E) {
                cur.append(b.toChar())
            } else {
                if (cur.length >= 12) out.add(cur.toString().trim())
                cur.setLength(0)
                if (out.size >= 200) break
            }
        }
        if (cur.length >= 12) out.add(cur.toString().trim())
        return out.distinct().joinToString("\n")
    }

    private fun readZipEntries(
        bytes: ByteArray,
        predicate: (String) -> Boolean
    ): Map<String, ByteArray> {
        val result = linkedMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                try {
                    if (!entry.isDirectory && predicate(entry.name)) {
                        val out = ByteArrayOutputStream()
                        val buf = ByteArray(8192)
                        var total = 0
                        while (true) {
                            val read = zis.read(buf)
                            if (read == -1) break
                            total += read
                            if (total > MAX_ZIP_ENTRY_BYTES) break
                            out.write(buf, 0, read)
                        }
                        result[entry.name] = out.toByteArray()
                    }
                } finally {
                    zis.closeEntry()
                }
            }
        }
        return result
    }

    private fun parseXmlParagraphs(
        xmlBytes: ByteArray,
        paragraphTags: Set<String>,
        textTags: Set<String>,
        breakTags: Set<String>,
        tabTags: Set<String>
    ): String {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")

        val paragraphs = mutableListOf<String>()
        val currentParagraph = StringBuilder()
        var textDepth = 0
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name?.lowercase(Locale.ROOT).orEmpty()
                    if (tag in paragraphTags) currentParagraph.setLength(0)
                    if (tag in textTags) textDepth++
                    if (tag in breakTags && currentParagraph.isNotEmpty()) currentParagraph.append('\n')
                    if (tag in tabTags && currentParagraph.isNotEmpty()) currentParagraph.append('\t')
                }
                XmlPullParser.TEXT -> {
                    if (textDepth > 0 && !parser.text.isNullOrEmpty()) {
                        currentParagraph.append(parser.text)
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name?.lowercase(Locale.ROOT).orEmpty()
                    if (tag in textTags && textDepth > 0) textDepth--
                    if (tag in paragraphTags) {
                        val line = currentParagraph.toString().trim()
                        if (line.isNotBlank()) paragraphs.add(line)
                        currentParagraph.setLength(0)
                    }
                }
            }
            event = parser.next()
        }
        return paragraphs.joinToString("\n\n")
    }

    private fun toTextState(raw: String): BannerAttachmentContentState {
        val clean = raw.trim()
        if (clean.isBlank()) return BannerAttachmentContentState.Error
        return if (clean.length > MAX_TEXT_CHARS) {
            BannerAttachmentContentState.TextDocument(
                text = clean.take(MAX_TEXT_CHARS),
                isTruncated = true
            )
        } else {
            BannerAttachmentContentState.TextDocument(text = clean, isTruncated = false)
        }
    }

    internal fun formatBytes(bytes: Long): String = when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    }
}
