package ntu.ntth.grandsoniq.feature.discover.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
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
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

sealed interface BannerAttachmentContentState {
    data object None : BannerAttachmentContentState
    data object Loading : BannerAttachmentContentState
    data class Image(val url: String) : BannerAttachmentContentState
    data class TextDocument(val text: String, val isTruncated: Boolean = false) : BannerAttachmentContentState
    data class PdfPages(val pages: List<ImageBitmap>, val totalPages: Int) : BannerAttachmentContentState
    data class Unsupported(val fileName: String) : BannerAttachmentContentState
    data object Error : BannerAttachmentContentState
}

internal object BannerAttachmentLoader {
    private const val MAX_DOCUMENT_BYTES = 25 * 1024 * 1024
    private const val MAX_TEXT_CHARS = 80_000
    private const val MAX_PDF_PAGES = 20
    private const val MAX_PDF_WIDTH_PX = 1080
    private const val MAX_ZIP_ENTRY_BYTES = 16 * 1024 * 1024

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    suspend fun load(
        context: Context,
        url: String,
        fileName: String,
        mimeType: String
    ): BannerAttachmentContentState = withContext(Dispatchers.IO) {
        val cleanUrl = url.trim()
        if (cleanUrl.isBlank()) return@withContext BannerAttachmentContentState.None

        val kind = detectKind(cleanUrl, fileName, mimeType)
        if (kind == AttachmentKind.IMAGE) {
            return@withContext BannerAttachmentContentState.Image(cleanUrl)
        }
        if (kind == AttachmentKind.UNSUPPORTED) {
            return@withContext BannerAttachmentContentState.Unsupported(fileName)
        }

        val downloaded = runCatching { downloadBytes(cleanUrl) }.getOrNull()
            ?: return@withContext BannerAttachmentContentState.Error
        currentCoroutineContext().ensureActive()

        return@withContext runCatching {
            when (kind) {
                AttachmentKind.PDF -> renderPdf(context, downloaded)
                AttachmentKind.DOCX -> extractDocx(downloaded)
                AttachmentKind.PPTX -> extractPptx(downloaded)
                AttachmentKind.ODT -> extractOdt(downloaded)
                AttachmentKind.HTML -> extractHtml(downloaded)
                AttachmentKind.TEXT -> extractPlainText(downloaded, fileName, mimeType)
                AttachmentKind.IMAGE -> BannerAttachmentContentState.Image(cleanUrl)
                AttachmentKind.UNSUPPORTED -> BannerAttachmentContentState.Unsupported(fileName)
            }
        }.getOrElse {
            BannerAttachmentContentState.Error
        }
    }

    private enum class AttachmentKind {
        IMAGE,
        PDF,
        DOCX,
        PPTX,
        ODT,
        HTML,
        TEXT,
        UNSUPPORTED
    }

    private fun detectKind(url: String, fileName: String, mimeType: String): AttachmentKind {
        val lowerMime = mimeType.trim().lowercase(Locale.ROOT)
        val ext = extractExtension(fileName).ifBlank { extractExtension(url) }
        return when {
            lowerMime.startsWith("image/") || ext in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "svg") ->
                AttachmentKind.IMAGE
            lowerMime == "application/pdf" || ext == "pdf" ->
                AttachmentKind.PDF
            lowerMime.contains("wordprocessingml.document") || ext == "docx" ->
                AttachmentKind.DOCX
            lowerMime.contains("presentationml.presentation") || ext == "pptx" ->
                AttachmentKind.PPTX
            lowerMime.contains("opendocument.text") || ext == "odt" ->
                AttachmentKind.ODT
            lowerMime == "text/html" || ext in setOf("html", "htm") ->
                AttachmentKind.HTML
            lowerMime.startsWith("text/") ||
                lowerMime in setOf("application/json", "application/xml", "text/xml") ||
                ext in setOf("txt", "md", "markdown", "csv", "tsv", "json", "xml", "lrc", "log") ->
                AttachmentKind.TEXT
            else -> AttachmentKind.UNSUPPORTED
        }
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
        val xmlBytes = readZipEntries(bytes) { name -> name == "word/document.xml" }["word/document.xml"]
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
        val xmlBytes = readZipEntries(bytes) { name -> name == "content.xml" }["content.xml"]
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
        val entries = readZipEntries(bytes) { name -> slideRegex.matches(name) }
        if (entries.isEmpty()) return BannerAttachmentContentState.Error
        val sortedSlides = entries.entries.sortedBy { (name, _) ->
            slideRegex.find(name)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: Int.MAX_VALUE
        }
        val combined = buildString {
            sortedSlides.forEachIndexed { index, (_, xmlBytes) ->
                val slideText = parseXmlParagraphs(
                    xmlBytes = xmlBytes,
                    paragraphTags = setOf("p"),
                    textTags = setOf("t"),
                    breakTags = setOf("br"),
                    tabTags = emptySet()
                )
                if (slideText.isNotBlank()) {
                    if (isNotEmpty()) append("\n\n")
                    append("Slide ${index + 1}\n")
                    append(slideText)
                }
            }
        }
        return toTextState(combined)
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

    private fun extractHtml(bytes: ByteArray): BannerAttachmentContentState {
        val raw = CloudinaryImageUploader.decodeLyricsBytes(bytes)
        val cleaned = raw
            .replace(Regex("(?is)<script.*?</script>"), "")
            .replace(Regex("(?is)<style.*?</style>"), "")
        val plain = Html.fromHtml(cleaned, Html.FROM_HTML_MODE_COMPACT).toString().trim()
        return toTextState(plain)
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
                    line.split(',').joinToString("  |  ") { cell -> cell.trim().trim('"') }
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
}
