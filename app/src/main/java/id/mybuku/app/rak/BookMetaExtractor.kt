package id.mybuku.app.rak

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Xml
import id.mybuku.app.data.BookEntity
import id.mybuku.app.data.BookType
import id.mybuku.app.epub.EpubPackageParser
import id.mybuku.app.epub.EpubZipArchive
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.FileInputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

/** What was found inside a book file for its Rak card. Both parts can be null. */
class ExtractedBookMeta(
    val author: String?,
    val cover: Bitmap?,
)

/**
 * Reads the cover picture and the author name from the original book file.
 * EPUB: cover image and creator from the OPF. PDF: first page as the cover, author from the file's info.
 * Must be called off the main thread. Throws when the file cannot be opened at all.
 */
object BookMetaExtractor {
    private const val COVER_WIDTH_PX = 480
    private const val MAX_COVER_BYTES = 8 * 1024 * 1024
    private const val PDF_SCAN_BYTES = 256 * 1024

    fun extract(context: Context, book: BookEntity): ExtractedBookMeta {
        return when (book.type) {
            BookType.EPUB -> extractEpub(context, book.uri)
            BookType.PDF -> extractPdf(context, book.uri)
        }
    }

    // ---------------------------------------------------------------- EPUB

    private data class OpfItem(
        val id: String,
        val href: String,
        val mediaType: String,
        val properties: String,
    )

    private class OpfInfo(
        val author: String?,
        val items: List<OpfItem>,
        val coverId: String?,
    )

    private fun extractEpub(context: Context, uriString: String): ExtractedBookMeta {
        val archive = EpubZipArchive.open(context, uriString)
        try {
            val empty = ExtractedBookMeta(null, null)
            val containerBytes = archive.readEntryBytes("META-INF/container.xml", maxBytes = 512 * 1024)
                ?: return empty
            val opfRawPath = readOpfPath(containerBytes) ?: return empty
            val opfPath = archive.resolveExistingPath(EpubPackageParser.normalizeZipPath("", opfRawPath))
                ?: return empty
            val opfBytes = archive.readEntryBytes(opfPath, maxBytes = 4 * 1024 * 1024) ?: return empty
            val opfDir = opfPath.substringBeforeLast('/', missingDelimiterValue = "")
                .let { if (it.isEmpty()) "" else "$it/" }

            val opf = readOpf(opfBytes)
            var cover: Bitmap? = null
            val coverHref = pickCoverHref(opf)
            if (coverHref != null) {
                val coverPath = archive.resolveExistingPath(EpubPackageParser.normalizeZipPath(opfDir, coverHref))
                if (coverPath != null) {
                    val bytes = runCatching { archive.readEntryBytes(coverPath, maxBytes = MAX_COVER_BYTES) }
                        .getOrNull()
                    if (bytes != null) {
                        cover = decodeScaled(bytes)
                    }
                }
            }
            return ExtractedBookMeta(cleanAuthor(opf.author), cover)
        } finally {
            archive.close()
        }
    }

    private fun readOpfPath(bytes: ByteArray): String? {
        return try {
            val parser = Xml.newPullParser().apply {
                setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
                setInput(ByteArrayInputStream(bytes), null)
            }
            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                if (eventType == XmlPullParser.START_TAG && parser.name == "rootfile") {
                    val fullPath = parser.getAttributeValue(null, "full-path")?.trim()
                    if (!fullPath.isNullOrEmpty()) return fullPath
                }
                eventType = parser.next()
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun readOpf(bytes: ByteArray): OpfInfo {
        var author: String? = null
        var coverId: String? = null
        val items = ArrayList<OpfItem>()
        try {
            val parser = Xml.newPullParser().apply {
                setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
                setInput(ByteArrayInputStream(bytes), null)
            }
            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                if (eventType == XmlPullParser.START_TAG) {
                    when (parser.name) {
                        "creator" -> {
                            if (author == null) {
                                author = parser.nextText()
                            }
                        }

                        "meta" -> {
                            if (parser.getAttributeValue(null, "name") == "cover") {
                                coverId = parser.getAttributeValue(null, "content")
                            }
                        }

                        "item" -> {
                            val href = parser.getAttributeValue(null, "href")
                            if (!href.isNullOrBlank()) {
                                items.add(
                                    OpfItem(
                                        id = parser.getAttributeValue(null, "id").orEmpty(),
                                        href = href,
                                        mediaType = parser.getAttributeValue(null, "media-type").orEmpty(),
                                        properties = parser.getAttributeValue(null, "properties").orEmpty(),
                                    ),
                                )
                            }
                        }
                    }
                }
                eventType = parser.next()
            }
        } catch (_: Exception) {
            // Keep whatever was read before the OPF turned out to be malformed.
        }
        return OpfInfo(author = author, items = items, coverId = coverId)
    }

    private fun isImage(item: OpfItem): Boolean {
        if (item.mediaType.startsWith("image/")) return true
        val lower = item.href.lowercase()
        return lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") ||
            lower.endsWith(".webp") || lower.endsWith(".gif")
    }

    private fun pickCoverHref(opf: OpfInfo): String? {
        val images = opf.items.filter { isImage(it) }
        images.firstOrNull { item -> item.properties.split(' ').contains("cover-image") }
            ?.let { return it.href }
        val coverId = opf.coverId
        if (!coverId.isNullOrEmpty()) {
            images.firstOrNull { it.id == coverId }?.let { return it.href }
        }
        images.firstOrNull { it.id.contains("cover", ignoreCase = true) || it.href.contains("cover", ignoreCase = true) }
            ?.let { return it.href }
        return null
    }

    // ----------------------------------------------------------------- PDF

    private fun extractPdf(context: Context, uriString: String): ExtractedBookMeta {
        val uri = Uri.parse(uriString)
        val pfd = context.contentResolver.openFileDescriptor(uri, "r")
            ?: throw IOException("File PDF tidak dapat dibuka")
        val cover = pfd.use { descriptor ->
            runCatching { renderFirstPage(descriptor) }.getOrNull()
        }
        val author = runCatching { scanPdfAuthor(context, uri) }.getOrNull()
        return ExtractedBookMeta(cleanAuthor(author), cover)
    }

    private fun renderFirstPage(descriptor: ParcelFileDescriptor): Bitmap? {
        val renderer = PdfRenderer(descriptor)
        try {
            if (renderer.pageCount < 1) return null
            val bitmap = renderer.openPage(0).use { page ->
                val width = COVER_WIDTH_PX
                val height = (page.height.toFloat() / page.width.toFloat() * width)
                    .toInt()
                    .coerceIn(1, width * 3)
                val target = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                target.eraseColor(Color.WHITE)
                page.render(target, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                target
            }
            return bitmap
        } finally {
            renderer.close()
        }
    }

    /** Best effort: looks for "/Author (...)" near the start and the end of the file. */
    private fun scanPdfAuthor(context: Context, uri: Uri): String? {
        val pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return null
        return pfd.use { descriptor ->
            FileInputStream(descriptor.fileDescriptor).use { input ->
                val channel = input.channel
                val size = channel.size()
                val headLength = minOf(size, PDF_SCAN_BYTES.toLong()).toInt()
                val fromHead = findAuthor(readRange(channel, 0L, headLength))
                if (fromHead != null || size <= PDF_SCAN_BYTES) {
                    fromHead
                } else {
                    val tailLength = minOf(size - PDF_SCAN_BYTES, PDF_SCAN_BYTES.toLong()).toInt()
                    findAuthor(readRange(channel, size - tailLength, tailLength))
                }
            }
        }
    }

    private fun readRange(channel: FileChannel, offset: Long, length: Int): ByteArray {
        val buffer = ByteBuffer.allocate(length)
        var position = offset
        while (buffer.hasRemaining()) {
            val read = channel.read(buffer, position)
            if (read <= 0) break
            position += read
        }
        return buffer.array().copyOf(buffer.position())
    }

    private fun findAuthor(bytes: ByteArray): String? {
        val text = String(bytes, Charsets.ISO_8859_1)
        var from = 0
        while (true) {
            val index = text.indexOf("/Author", from)
            if (index < 0) return null
            val after = index + 7
            from = after
            if (after < text.length && text[after].isLetter()) continue
            val parsed = parsePdfString(text, after)
            if (!parsed.isNullOrBlank()) return parsed
        }
    }

    private fun parsePdfString(text: String, start: Int): String? {
        var i = start
        while (i < text.length && text[i].isWhitespace()) i++
        if (i >= text.length) return null
        val raw = ByteArrayOutputStream()
        when (text[i]) {
            '(' -> {
                i++
                var depth = 1
                while (i < text.length && depth > 0 && raw.size() < 400) {
                    val ch = text[i]
                    if (ch == '\\' && i + 1 < text.length) {
                        i++
                        val escaped = text[i]
                        when (escaped) {
                            'n' -> raw.write('\n'.code)
                            'r' -> raw.write('\r'.code)
                            't' -> raw.write('\t'.code)
                            'b' -> raw.write(8)
                            'f' -> raw.write(12)
                            in '0'..'7' -> {
                                var value = escaped - '0'
                                var digits = 1
                                while (digits < 3 && i + 1 < text.length && text[i + 1] in '0'..'7') {
                                    i++
                                    value = value * 8 + (text[i] - '0')
                                    digits++
                                }
                                raw.write(value and 0xFF)
                            }

                            '\n', '\r' -> Unit
                            else -> raw.write(escaped.code and 0xFF)
                        }
                    } else if (ch == '(') {
                        depth++
                        raw.write(ch.code)
                    } else if (ch == ')') {
                        depth--
                        if (depth > 0) raw.write(ch.code)
                    } else {
                        raw.write(ch.code and 0xFF)
                    }
                    i++
                }
            }

            '<' -> {
                if (i + 1 < text.length && text[i + 1] == '<') return null
                i++
                var high = -1
                while (i < text.length && text[i] != '>' && raw.size() < 400) {
                    val digit = Character.digit(text[i], 16)
                    if (digit >= 0) {
                        if (high < 0) {
                            high = digit
                        } else {
                            raw.write(high * 16 + digit)
                            high = -1
                        }
                    }
                    i++
                }
                if (high >= 0) raw.write(high * 16)
            }

            else -> return null
        }
        return decodePdfText(raw.toByteArray())
    }

    private fun decodePdfText(bytes: ByteArray): String {
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        }
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        }
        return String(bytes, Charsets.ISO_8859_1)
    }

    // -------------------------------------------------------------- shared

    private fun cleanAuthor(raw: String?): String? {
        val cleaned = raw.orEmpty()
            .filter { !it.isISOControl() || it.isWhitespace() }
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.isEmpty() || cleaned.length > 120) return null
        if (cleaned.equals("unknown", ignoreCase = true)) return null
        return cleaned
    }

    /** Decodes a cover image at about [COVER_WIDTH_PX] wide, flattened on white so it saves as JPEG. */
    private fun decodeScaled(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outWidth / (sample * 2) >= COVER_WIDTH_PX) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null

        val scaled = if (decoded.width > COVER_WIDTH_PX) {
            val height = (decoded.height.toFloat() / decoded.width.toFloat() * COVER_WIDTH_PX)
                .toInt()
                .coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, COVER_WIDTH_PX, height, true)
        } else {
            decoded
        }
        if (!scaled.hasAlpha()) return scaled

        val flat = Bitmap.createBitmap(scaled.width, scaled.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(flat)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(scaled, 0f, 0f, null)
        return flat
    }
}
