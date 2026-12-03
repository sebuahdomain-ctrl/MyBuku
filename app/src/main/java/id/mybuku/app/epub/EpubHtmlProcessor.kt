package id.mybuku.app.epub

import id.mybuku.app.pengaturan.ReaderTheme

/** Sanitizes EPUB chapter HTML, restricts scripts to local app bridge via CSP, and injects light/dark CSS. */
object EpubHtmlProcessor {

    const val LOCAL_HOST = "epub.mybuku.local"
    const val LOCAL_ORIGIN = "https://$LOCAL_HOST"

    private val SCRIPT_BLOCK_REGEX = Regex("(?is)<script\\b[^>]*>.*?</script>")
    private val SCRIPT_SELF_CLOSING_REGEX = Regex("(?is)<script\\b[^>]*/>")
    private val IFRAME_BLOCK_REGEX = Regex("(?is)<iframe\\b[^>]*>.*?</iframe>")
    private val EMBED_BLOCK_REGEX = Regex("(?is)<(iframe|object|embed)\\b[^>]*/>")
    private val SELF_CLOSING_NON_VOID_REGEX = Regex(
        "(?is)<(div|span|p|a|title|h[1-6]|li|ul|ol|blockquote|section|article|header|footer|nav|aside|em|strong|b|i|u|code|pre|table|tr|td|th)\\b([^>]*?)\\s*/>",
    )
    private val HEAD_OPEN_REGEX = Regex("(?is)<head\\b[^>]*>")
    private val HEAD_CLOSE_REGEX = Regex("(?is)</head>")
    private val HTML_OPEN_REGEX = Regex("(?is)<html\\b[^>]*>")
    private val BODY_CLOSE_REGEX = Regex("(?is)</body>")

    /** Replaces only the first match, using a lambda (Kotlin's Regex.replaceFirst only accepts a String). */
    private fun Regex.replaceFirstWith(input: String, transform: (MatchResult) -> String): String {
        val match = find(input) ?: return input
        return input.substring(0, match.range.first) +
            transform(match) +
            input.substring(match.range.last + 1)
    }

    fun buildChapterBaseUrl(chapterZipPath: String): String {
        val cleanPath = chapterZipPath.trimStart('/')
        return "$LOCAL_ORIGIN/$cleanPath"
    }

    fun prepareChapterHtml(
        rawHtml: String,
        theme: ReaderTheme,
    ): String {
        var sanitized = rawHtml
            .replace(SCRIPT_BLOCK_REGEX, "")
            .replace(SCRIPT_SELF_CLOSING_REGEX, "")
            .replace(IFRAME_BLOCK_REGEX, "")
            .replace(EMBED_BLOCK_REGEX, "")
            .replace(SELF_CLOSING_NON_VOID_REGEX, "<$1$2></$1>")

        val headMeta = buildSecurityAndViewportMeta()
        val themeStyle = buildThemeStyleTag(theme)

        sanitized = when {
            HEAD_CLOSE_REGEX.containsMatchIn(sanitized) -> {
                var withMeta = sanitized
                if (HEAD_OPEN_REGEX.containsMatchIn(withMeta)) {
                    withMeta = HEAD_OPEN_REGEX.replaceFirstWith(withMeta) { match ->
                        "${match.value}\n$headMeta"
                    }
                } else {
                    withMeta = "$headMeta\n$withMeta"
                }
                HEAD_CLOSE_REGEX.replaceFirstWith(withMeta) { "\n$themeStyle\n</head>" }
            }

            HTML_OPEN_REGEX.containsMatchIn(sanitized) -> {
                HTML_OPEN_REGEX.replaceFirstWith(sanitized) { match ->
                    "${match.value}\n<head>$headMeta\n$themeStyle</head>"
                }
            }

            else -> {
                "<!DOCTYPE html><html><head>$headMeta\n$themeStyle</head><body>$sanitized</body></html>"
            }
        }

        if (BODY_CLOSE_REGEX.containsMatchIn(sanitized)) {
            sanitized = BODY_CLOSE_REGEX.replaceFirstWith(sanitized) { "\n$themeStyle\n</body>" }
        }

        return sanitized
    }

    fun guessMimeType(zipPath: String): String {
        return when (zipPath.substringAfterLast('.', "").lowercase()) {
            "xhtml" -> "application/xhtml+xml"
            "html", "htm" -> "text/html"
            "css" -> "text/css"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            "svg" -> "image/svg+xml"
            "ttf" -> "font/ttf"
            "otf" -> "font/otf"
            "woff" -> "font/woff"
            "woff2" -> "font/woff2"
            "xml" -> "application/xml"
            else -> "application/octet-stream"
        }
    }

    private fun buildSecurityAndViewportMeta(): String {
        return """
            <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
            <meta http-equiv="Content-Security-Policy" content="default-src 'self' $LOCAL_ORIGIN; script-src 'self'; style-src 'self' $LOCAL_ORIGIN 'unsafe-inline'; img-src 'self' $LOCAL_ORIGIN data:; font-src 'self' $LOCAL_ORIGIN data:;" />
        """.trimIndent()
    }

    private fun buildThemeStyleTag(theme: ReaderTheme): String {
        val (bgColor, fgColor) = when (theme) {
            ReaderTheme.LIGHT -> "#FFFFFF" to "#000000"
            ReaderTheme.DARK -> "#000000" to "#FFFFFF"
        }
        return """
            <style id="mybuku-reader-style">
                html, body {
                    background-color: $bgColor !important;
                    color: $fgColor !important;
                    font-size: 16px;
                    line-height: 1.6;
                    margin: 0 !important;
                    padding: 16px !important;
                    box-sizing: border-box !important;
                    word-wrap: break-word !important;
                    overflow-wrap: break-word !important;
                }
                body, p, div, span, li, dt, dd, td, th, blockquote, h1, h2, h3, h4, h5, h6, pre, code, em, strong, small {
                    background-color: transparent !important;
                    color: $fgColor !important;
                }
                a, a:link, a:visited {
                    color: $fgColor !important;
                }
                img, svg, image {
                    background-color: transparent !important;
                    max-width: 100% !important;
                    height: auto !important;
                }
                mark.mybuku-highlight, mark.mybuku-highlight * {
                    background-color: #FFEB3B !important;
                    color: #000000 !important;
                }
                mark.mybuku-search-hit, mark.mybuku-search-hit *, mark.mybuku-highlight mark.mybuku-search-hit {
                    background-color: #90CAF9 !important;
                    color: #000000 !important;
                    text-decoration: underline !important;
                }
            </style>
        """.trimIndent()
    }
}
