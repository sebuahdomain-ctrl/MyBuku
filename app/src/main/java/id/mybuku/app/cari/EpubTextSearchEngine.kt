package id.mybuku.app.cari

import id.mybuku.app.epub.EpubDocumentController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

/**
 * Searches chapter HTML directly on a background thread without creating an index table.
 * Processes one chapter at a time to keep memory footprint low on 3 GB RAM devices.
 */
object EpubTextSearchEngine {
    const val MAX_RESULTS = 100

    private val BODY_CONTENT_REGEX = Regex("(?is)<body\\b[^>]*>(.*?)</body>")
    private val NON_TEXT_BLOCK_REGEX = Regex("(?is)<(script|style|noscript)\\b[^>]*>.*?</\\1>")
    private val COMMENT_REGEX = Regex("(?is)<!--.*?-->")
    private val BLOCK_TAG_REGEX = Regex("(?is)</?(p|div|br|li|ul|ol|blockquote|h[1-6]|tr|td|th|section|article|hr)\\b[^>]*>")
    private val ANY_TAG_REGEX = Regex("(?is)<[^>]+>")
    private val NUMERIC_ENTITY_REGEX = Regex("&#(x?[0-9a-fA-F]+);")
    private val MULTI_SPACE_REGEX = Regex("[ \\t\\r\\u00A0]+")
    private val MULTI_NEWLINE_REGEX = Regex("\\n{2,}")

    suspend fun searchBook(
        documentController: EpubDocumentController,
        query: String,
    ): List<EpubSearchResult> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()

        val pattern = buildSearchRegex(trimmed) ?: return@withContext emptyList()
        val chapters = documentController.getChapterSnapshot()
        val results = ArrayList<EpubSearchResult>()

        for (chapter in chapters) {
            coroutineContext.ensureActive()
            if (results.size >= MAX_RESULTS) break

            val rawHtml = documentController.loadChapterRawHtml(chapter.index) ?: continue
            val plainText = extractPlainText(rawHtml)
            if (plainText.isEmpty()) continue

            var occurrence = 0
            for (match in pattern.findAll(plainText)) {
                coroutineContext.ensureActive()
                results.add(
                    EpubSearchResult(
                        chapterIndex = chapter.index,
                        chapterTitle = chapter.title,
                        occurrenceInChapter = occurrence,
                        matchedText = match.value,
                        snippet = buildSentenceSnippet(plainText, match.range),
                    ),
                )
                occurrence++
                if (results.size >= MAX_RESULTS) break
            }
        }

        results
    }

    internal fun buildSearchRegex(query: String): Regex? {
        val tokens = query.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return null
        val patternText = tokens.joinToString("\\s+") { Regex.escape(it) }
        return Regex(patternText, RegexOption.IGNORE_CASE)
    }

    internal fun extractPlainText(rawHtml: String): String {
        val bodyOnly = BODY_CONTENT_REGEX.find(rawHtml)?.groupValues?.getOrNull(1) ?: rawHtml
        val stripped = bodyOnly
            .replace(NON_TEXT_BLOCK_REGEX, " ")
            .replace(COMMENT_REGEX, "")
            .replace(BLOCK_TAG_REGEX, "\n")
            .replace(ANY_TAG_REGEX, "")
        val decoded = decodeHtmlEntities(stripped)
        return decoded
            .replace(MULTI_SPACE_REGEX, " ")
            .replace(Regex(" *\\n *"), "\n")
            .replace(MULTI_NEWLINE_REGEX, "\n")
            .trim()
    }

    internal fun buildSentenceSnippet(plainText: String, matchRange: IntRange): String {
        val matchStart = matchRange.first.coerceIn(0, plainText.length)
        val matchEnd = (matchRange.last + 1).coerceIn(matchStart, plainText.length)

        val minStart = (matchStart - 70).coerceAtLeast(0)
        var snippetStart = minStart
        for (i in matchStart - 1 downTo minStart) {
            val ch = plainText[i]
            if (ch == '\n' || ch == '.' || ch == '!' || ch == '?') {
                snippetStart = i + 1
                break
            }
        }
        while (snippetStart < matchStart && plainText[snippetStart].isWhitespace()) {
            snippetStart++
        }

        val maxEnd = (matchEnd + 90).coerceAtMost(plainText.length)
        var snippetEnd = maxEnd
        for (i in matchEnd until maxEnd) {
            val ch = plainText[i]
            if (ch == '\n') {
                snippetEnd = i
                break
            }
            if (ch == '.' || ch == '!' || ch == '?') {
                snippetEnd = i + 1
                break
            }
        }

        val rawSnippet = plainText.substring(snippetStart, snippetEnd)
            .replace('\n', ' ')
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
        val prefix = if (snippetStart > 0 && plainText[snippetStart - 1] !in charArrayOf('\n', '.', '!', '?')) "..." else ""
        val suffix = if (snippetEnd < plainText.length && plainText[snippetEnd - 1] !in charArrayOf('\n', '.', '!', '?')) "..." else ""
        return "$prefix$rawSnippet$suffix"
    }

    private fun decodeHtmlEntities(text: String): String {
        if ('&' !in text) return text
        val named = text
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&#39;", "'")
            .replace("&mdash;", "—")
            .replace("&ndash;", "–")
            .replace("&hellip;", "...")
        return NUMERIC_ENTITY_REGEX.replace(named) { match ->
            val rawCode = match.groupValues[1]
            val codePoint = if (rawCode.startsWith("x", ignoreCase = true)) {
                rawCode.substring(1).toIntOrNull(16)
            } else {
                rawCode.toIntOrNull(10)
            }
            if (codePoint != null && codePoint in 1..Character.MAX_CODE_POINT) {
                String(Character.toChars(codePoint))
            } else {
                match.value
            }
        }
    }
}
