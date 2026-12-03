package id.mybuku.app.epub

import android.net.Uri
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream

/** Single chapter reference from the EPUB spine. */
data class EpubChapterEntry(
    val index: Int,
    val zipPath: String,
    val mediaType: String,
    val title: String = "Bab ${index + 1}",
)

/** Parsed metadata and ordered spine chapters for an EPUB package. */
data class EpubParsedPackage(
    val title: String?,
    val chapters: List<EpubChapterEntry>,
)

private data class ManifestItem(
    val href: String,
    val mediaType: String,
    val properties: String = "",
)

/** Parses META-INF/container.xml, OPF metadata/manifest/spine, and DRM/encryption markers. */
object EpubPackageParser {

    fun parse(archive: EpubZipArchive): EpubParsedPackage {
        if (archive.hasEntry("META-INF/rights.xml")) {
            throw EpubOpenException(EpubZipArchive.ERROR_LOCKED)
        }

        val containerBytes = archive.readEntryBytes("META-INF/container.xml", maxBytes = 512 * 1024)
            ?: throw EpubOpenException(EpubZipArchive.ERROR_CORRUPT)
        val opfRawPath = parseContainerOpfPath(containerBytes)
            ?: throw EpubOpenException(EpubZipArchive.ERROR_CORRUPT)
        val opfPath = archive.resolveExistingPath(normalizeZipPath("", opfRawPath))
            ?: throw EpubOpenException(EpubZipArchive.ERROR_CORRUPT)

        val opfBytes = archive.readEntryBytes(opfPath, maxBytes = 4 * 1024 * 1024)
            ?: throw EpubOpenException(EpubZipArchive.ERROR_CORRUPT)

        val opfDir = opfPath.substringBeforeLast('/', missingDelimiterValue = "")
            .let { if (it.isEmpty()) "" else "$it/" }

        val parsedOpf = parseOpf(opfBytes, opfDir)

        val encryptionBytes = archive.readEntryBytes("META-INF/encryption.xml", maxBytes = 512 * 1024)
        if (encryptionBytes != null && hasNonFontEncryption(encryptionBytes, parsedOpf.spineZipPaths)) {
            throw EpubOpenException(EpubZipArchive.ERROR_LOCKED)
        }

        val chapters = mutableListOf<EpubChapterEntry>()
        val tocTitles = parseTocTitles(
            archive = archive,
            navZipPath = parsedOpf.navZipPath,
            ncxZipPath = parsedOpf.ncxZipPath,
        )
        for (item in parsedOpf.spineItems) {
            val resolvedPath = archive.resolveExistingPath(item.href) ?: continue
            if (!isReadableChapterItem(resolvedPath, item.mediaType)) continue
            val chapterIndex = chapters.size
            val chapterTitle = tocTitles[resolvedPath.lowercase()]
                ?.takeIf { it.isNotBlank() }
                ?: "Bab ${chapterIndex + 1}"
            chapters.add(
                EpubChapterEntry(
                    index = chapterIndex,
                    zipPath = resolvedPath,
                    mediaType = item.mediaType,
                    title = chapterTitle,
                ),
            )
        }

        if (chapters.isEmpty()) {
            throw EpubOpenException(EpubZipArchive.ERROR_CORRUPT)
        }

        return EpubParsedPackage(
            title = parsedOpf.title,
            chapters = chapters,
        )
    }

    fun normalizeZipPath(
        baseDir: String,
        relativeHref: String,
    ): String {
        val withoutFragment = relativeHref
            .substringBefore('#')
            .substringBefore('?')
            .trim()
        val decoded = runCatching { Uri.decode(withoutFragment) }.getOrDefault(withoutFragment)
        val combined = when {
            decoded.startsWith('/') -> decoded.trimStart('/')
            baseDir.isEmpty() -> decoded
            else -> "$baseDir$decoded"
        }

        val segments = ArrayDeque<String>()
        for (rawSegment in combined.replace('\\', '/').split('/')) {
            when (rawSegment) {
                "", "." -> Unit
                ".." -> if (segments.isNotEmpty()) segments.removeLast()
                else -> segments.addLast(rawSegment)
            }
        }
        return segments.joinToString("/")
    }

    private fun parseContainerOpfPath(bytes: ByteArray): String? {
        return try {
            val parser = Xml.newPullParser().apply {
                setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
                setInput(ByteArrayInputStream(bytes), null)
            }
            var fallbackPath: String? = null
            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                if (eventType == XmlPullParser.START_TAG && parser.name == "rootfile") {
                    val fullPath = parser.getAttributeValue(null, "full-path")?.trim()
                    val mediaType = parser.getAttributeValue(null, "media-type")?.trim()
                    if (!fullPath.isNullOrEmpty()) {
                        if (mediaType == "application/oebps-package+xml") {
                            return fullPath
                        }
                        if (fallbackPath == null) {
                            fallbackPath = fullPath
                        }
                    }
                }
                eventType = parser.next()
            }
            fallbackPath
        } catch (_: Exception) {
            null
        }
    }

    private data class OpfParseResult(
        val title: String?,
        val spineItems: List<ManifestItem>,
        val spineZipPaths: Set<String>,
        val navZipPath: String?,
        val ncxZipPath: String?,
    )

    private fun parseOpf(
        bytes: ByteArray,
        opfDir: String,
    ): OpfParseResult {
        try {
            val parser = Xml.newPullParser().apply {
                setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
                setInput(ByteArrayInputStream(bytes), null)
            }

            var inMetadata = false
            var titleText: String? = null
            var spineTocId: String? = null
            val manifestById = LinkedHashMap<String, ManifestItem>()
            val spineIdRefs = mutableListOf<String>()

            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        val tagName = parser.name?.lowercase()
                        when (tagName) {
                            "metadata" -> inMetadata = true
                            "title" -> {
                                if (inMetadata && titleText == null) {
                                    val candidate = runCatching { parser.nextText().trim() }.getOrNull()
                                    if (!candidate.isNullOrEmpty()) {
                                        titleText = candidate
                                    }
                                }
                            }
                            "item" -> {
                                val id = parser.getAttributeValue(null, "id")?.trim()
                                val href = parser.getAttributeValue(null, "href")?.trim()
                                val mediaType = parser.getAttributeValue(null, "media-type")?.trim().orEmpty()
                                val properties = parser.getAttributeValue(null, "properties")?.trim().orEmpty()
                                if (!id.isNullOrEmpty() && !href.isNullOrEmpty()) {
                                    manifestById[id] = ManifestItem(
                                        href = normalizeZipPath(opfDir, href),
                                        mediaType = mediaType,
                                        properties = properties,
                                    )
                                }
                            }
                            "spine" -> {
                                spineTocId = parser.getAttributeValue(null, "toc")?.trim()
                            }
                            "itemref" -> {
                                val idref = parser.getAttributeValue(null, "idref")?.trim()
                                if (!idref.isNullOrEmpty()) {
                                    spineIdRefs.add(idref)
                                }
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name?.lowercase() == "metadata") {
                            inMetadata = false
                        }
                    }
                }
                eventType = parser.next()
            }

            val spineItems = spineIdRefs.mapNotNull { manifestById[it] }
            val spinePaths = spineItems.mapTo(HashSet(spineItems.size)) { it.href.lowercase() }
            val navZipPath = manifestById.values
                .firstOrNull { item ->
                    item.properties.split(Regex("\\s+")).any { it == "nav" }
                }
                ?.href
            val ncxZipPath = spineTocId?.let { manifestById[it]?.href }
                ?: manifestById.values.firstOrNull { it.mediaType.equals("application/x-dtbncx+xml", ignoreCase = true) }?.href
            return OpfParseResult(
                title = titleText,
                spineItems = spineItems,
                spineZipPaths = spinePaths,
                navZipPath = navZipPath,
                ncxZipPath = ncxZipPath,
            )
        } catch (exception: EpubOpenException) {
            throw exception
        } catch (exception: Exception) {
            throw EpubOpenException(EpubZipArchive.ERROR_CORRUPT, exception)
        }
    }

    private fun hasNonFontEncryption(
        encryptionBytes: ByteArray,
        spineZipPaths: Set<String>,
    ): Boolean {
        return try {
            val parser = Xml.newPullParser().apply {
                setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
                setInput(ByteArrayInputStream(encryptionBytes), null)
            }
            var inEncryptedData = false
            var currentAlgorithm: String? = null
            var currentTargetPath: String? = null

            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        when (parser.name) {
                            "EncryptedData" -> {
                                inEncryptedData = true
                                currentAlgorithm = null
                                currentTargetPath = null
                            }
                            "EncryptionMethod" -> {
                                if (inEncryptedData) {
                                    currentAlgorithm = parser.getAttributeValue(null, "Algorithm")?.trim()
                                }
                            }
                            "CipherReference" -> {
                                if (inEncryptedData) {
                                    currentTargetPath = parser.getAttributeValue(null, "URI")
                                        ?.let { normalizeZipPath("", it).lowercase() }
                                }
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name == "EncryptedData") {
                            inEncryptedData = false
                            val isFontObfuscation = currentAlgorithm in FONT_OBFUSCATION_ALGORITHMS
                            val hitsSpine = currentTargetPath != null && currentTargetPath in spineZipPaths
                            if (!isFontObfuscation || hitsSpine) {
                                return true
                            }
                        }
                    }
                }
                eventType = parser.next()
            }
            false
        } catch (_: Exception) {
            true
        }
    }

    private fun parseTocTitles(
        archive: EpubZipArchive,
        navZipPath: String?,
        ncxZipPath: String?,
    ): Map<String, String> {
        val titles = LinkedHashMap<String, String>()
        if (navZipPath != null) {
            val resolvedNav = archive.resolveExistingPath(navZipPath)
            val navBytes = resolvedNav?.let { runCatching { archive.readEntryBytes(it, maxBytes = 1024 * 1024) }.getOrNull() }
            if (resolvedNav != null && navBytes != null) {
                parseNavTitles(navBytes, resolvedNav, titles)
            }
        }
        if (titles.isEmpty() && ncxZipPath != null) {
            val resolvedNcx = archive.resolveExistingPath(ncxZipPath)
            val ncxBytes = resolvedNcx?.let { runCatching { archive.readEntryBytes(it, maxBytes = 1024 * 1024) }.getOrNull() }
            if (resolvedNcx != null && ncxBytes != null) {
                parseNcxTitles(ncxBytes, resolvedNcx, titles)
            }
        }
        return titles
    }

    private fun parseNavTitles(
        bytes: ByteArray,
        navZipPath: String,
        outTitles: MutableMap<String, String>,
    ) {
        val baseDir = navZipPath.substringBeforeLast('/', missingDelimiterValue = "")
            .let { if (it.isEmpty()) "" else "$it/" }
        runCatching {
            val parser = Xml.newPullParser().apply {
                setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
                setInput(ByteArrayInputStream(bytes), null)
            }
            var inTocNav = false
            var navDepth = 0
            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        val tag = parser.name?.lowercase()
                        if (tag == "nav" && !inTocNav && outTitles.isEmpty()) {
                            val epubType = parser.getAttributeValue("http://www.idpf.org/2007/ops", "type")
                                ?: parser.getAttributeValue(null, "type")
                            if (epubType == null || epubType.contains("toc", ignoreCase = true)) {
                                inTocNav = true
                                navDepth = 1
                            }
                        } else if (inTocNav) {
                            navDepth++
                            if (tag == "a") {
                                val href = parser.getAttributeValue(null, "href")?.trim()
                                val label = readInnerText(parser).replace(Regex("\\s+"), " ").trim()
                                if (!href.isNullOrEmpty() && label.isNotEmpty()) {
                                    val key = normalizeZipPath(baseDir, href).lowercase()
                                    outTitles.putIfAbsent(key, label)
                                }
                                navDepth--
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (inTocNav) {
                            navDepth--
                            if (navDepth <= 0) {
                                inTocNav = false
                            }
                        }
                    }
                }
                eventType = parser.next()
            }
        }
    }

    private fun parseNcxTitles(
        bytes: ByteArray,
        ncxZipPath: String,
        outTitles: MutableMap<String, String>,
    ) {
        val baseDir = ncxZipPath.substringBeforeLast('/', missingDelimiterValue = "")
            .let { if (it.isEmpty()) "" else "$it/" }
        runCatching {
            val parser = Xml.newPullParser().apply {
                setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
                setInput(ByteArrayInputStream(bytes), null)
            }
            val labelStack = ArrayDeque<String?>()
            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        when (parser.name?.lowercase()) {
                            "navpoint" -> labelStack.addLast(null)
                            "text" -> {
                                if (labelStack.isNotEmpty()) {
                                    val text = runCatching { parser.nextText().replace(Regex("\\s+"), " ").trim() }.getOrNull()
                                    if (!text.isNullOrEmpty() && labelStack.last() == null) {
                                        labelStack.removeLast()
                                        labelStack.addLast(text)
                                    }
                                }
                            }
                            "content" -> {
                                val src = parser.getAttributeValue(null, "src")?.trim()
                                val label = labelStack.lastOrNull()
                                if (!src.isNullOrEmpty() && !label.isNullOrEmpty()) {
                                    val key = normalizeZipPath(baseDir, src).lowercase()
                                    outTitles.putIfAbsent(key, label)
                                }
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name?.lowercase() == "navpoint" && labelStack.isNotEmpty()) {
                            labelStack.removeLast()
                        }
                    }
                }
                eventType = parser.next()
            }
        }
    }

    private fun readInnerText(parser: XmlPullParser): String {
        val sb = StringBuilder()
        var depth = 1
        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> depth++
                XmlPullParser.END_TAG -> depth--
                XmlPullParser.TEXT -> sb.append(parser.text.orEmpty())
                XmlPullParser.END_DOCUMENT -> break
            }
        }
        return sb.toString()
    }

    private fun isReadableChapterItem(
        zipPath: String,
        mediaType: String,
    ): Boolean {
        val lowerType = mediaType.lowercase()
        if (lowerType.contains("xhtml") || lowerType.contains("html")) {
            return true
        }
        val lowerPath = zipPath.lowercase()
        return lowerPath.endsWith(".xhtml") ||
            lowerPath.endsWith(".html") ||
            lowerPath.endsWith(".htm")
    }

    private val FONT_OBFUSCATION_ALGORITHMS = setOf(
        "http://www.idpf.org/2008/embedding",
        "http://ns.adobe.com/pdf/enc#rc4",
    )
}
