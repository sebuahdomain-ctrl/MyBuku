package id.mybuku.app.epub

import android.content.Context
import android.graphics.Color
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import id.mybuku.app.highlight.EpubHighlightItem
import id.mybuku.app.pengaturan.ReaderTheme
import org.json.JSONObject
import java.io.ByteArrayInputStream
import kotlin.math.roundToInt

/**
 * Sandboxed WebView for displaying a single EPUB chapter offline with local-only JavaScript
 * enabled for text selection/highlighting, scroll fraction tracking, and text zoom changes.
 */
class EpubWebView(
    context: Context,
) : WebView(context) {

    var onScrollFractionChanged: ((Float) -> Unit)? = null
    var onSelectionStateChanged: ((Boolean, String) -> Unit)? = null
    var onHighlightClicked: ((Long) -> Unit)? = null
    var onHighlightCaptured: ((Int, String) -> Unit)? = null
    var onCenterTap: (() -> Unit)? = null
    var resourceProvider: ((String) -> EpubResourceStream?)? = null

    private var appliedChapterVersion: Int = -1
    private var appliedScrollRequestId: Int = -1
    private var appliedFontSizePercent: Int = -1
    private var appliedTheme: ReaderTheme? = null
    private var appliedHighlights: List<EpubHighlightItem> = emptyList()
    private var appliedHighlightScrollRequestId: Int = 0
    private var appliedSearchHitRequestId: Int = 0
    private var currentBaseUrlPath: String = ""

    private var isPageReady: Boolean = false
    private var isReleased: Boolean = false
    private var isRestoringScroll: Boolean = false
    private var pendingRestoreFraction: Float? = null
    private var pendingHighlightIdToScroll: Long? = null
    private var pendingSearchHit: PendingSearchHit? = null
    private var latestTrackedFraction: Float = 0f
    private var pendingReflowRunnable: Runnable? = null

    private data class PendingSearchHit(
        val occurrenceIndex: Int,
        val query: String,
    )

    private inner class LocalJsBridge {
        @JavascriptInterface
        fun onSelectionChanged(hasSelection: Boolean, previewText: String) {
            post {
                if (!isReleased) {
                    onSelectionStateChanged?.invoke(hasSelection, previewText)
                }
            }
        }

        @JavascriptInterface
        fun onHighlightClicked(highlightIdText: String) {
            val id = highlightIdText.toLongOrNull() ?: return
            post {
                if (!isReleased) {
                    onHighlightClicked?.invoke(id)
                }
            }
        }
    }

    init {
        isVerticalScrollBarEnabled = true
        isHorizontalScrollBarEnabled = false
        overScrollMode = OVER_SCROLL_IF_CONTENT_SCROLLS

        settings.apply {
            // Enabled strictly for local EPUB highlight & selection handling; network and file access remain blocked.
            javaScriptEnabled = true
            javaScriptCanOpenWindowsAutomatically = false
            allowFileAccess = false
            allowContentAccess = false
            @Suppress("DEPRECATION")
            allowFileAccessFromFileURLs = false
            @Suppress("DEPRECATION")
            allowUniversalAccessFromFileURLs = false
            domStorageEnabled = false
            databaseEnabled = false
            @Suppress("DEPRECATION")
            setGeolocationEnabled(false)
            loadsImagesAutomatically = true
            setSupportZoom(false)
            builtInZoomControls = false
            displayZoomControls = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            cacheMode = WebSettings.LOAD_NO_CACHE
        }

        addJavascriptInterface(LocalJsBridge(), EpubWebBridgeScript.JS_INTERFACE_NAME)
        addJavascriptInterface(
            EpubCenterTapReceiver(
                runOnMain = { runnable -> post(runnable) },
                onCenterTap = {
                    if (!isReleased) {
                        onCenterTap?.invoke()
                    }
                },
            ),
            EpubCenterTapScript.JS_INTERFACE_NAME,
        )

        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?,
            ): Boolean {
                val url = request?.url ?: return true
                val isSameChapterAnchor = url.scheme == "https" &&
                    url.host == EpubHtmlProcessor.LOCAL_HOST &&
                    url.encodedPath == currentBaseUrlPath &&
                    !url.fragment.isNullOrEmpty()
                return !isSameChapterAnchor
            }

            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?,
            ): WebResourceResponse {
                val url = request?.url
                if (url == null || url.scheme != "https" || url.host != EpubHtmlProcessor.LOCAL_HOST) {
                    return emptyBlockedResponse()
                }
                val path = url.encodedPath?.trimStart('/') ?: return emptyBlockedResponse()
                val resource = resourceProvider?.invoke(path) ?: return emptyBlockedResponse()
                return WebResourceResponse(resource.mimeType, null, resource.stream)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                if (isReleased || url == "about:blank") return
                isPageReady = true
                evaluateJavascript(EpubWebBridgeScript.INSTALL_SCRIPT, null)
                evaluateJavascript(EpubCenterTapScript.INSTALL_SCRIPT, null)
                evaluateJavascript(EpubWebBridgeScript.buildRenderHighlightsScript(appliedHighlights), null)

                val highlightToScroll = pendingHighlightIdToScroll
                val searchHitToMark = pendingSearchHit
                pendingHighlightIdToScroll = null
                pendingSearchHit = null

                when {
                    highlightToScroll != null -> {
                        pendingRestoreFraction = null
                        isRestoringScroll = false
                        evaluateJavascript(EpubWebBridgeScript.buildScrollToHighlightScript(highlightToScroll)) {
                            postDelayed({
                                if (!isReleased) {
                                    val fraction = currentScrollFraction()
                                    latestTrackedFraction = fraction
                                    onScrollFractionChanged?.invoke(fraction)
                                }
                            }, PAGE_SETTLE_DELAY_MS)
                        }
                    }
                    searchHitToMark != null -> {
                        pendingRestoreFraction = null
                        isRestoringScroll = false
                        evaluateJavascript(
                            EpubWebBridgeScript.buildMarkSearchHitScript(
                                occurrenceIndex = searchHitToMark.occurrenceIndex,
                                queryText = searchHitToMark.query,
                            ),
                        ) {
                            postDelayed({
                                if (!isReleased) {
                                    val fraction = currentScrollFraction()
                                    latestTrackedFraction = fraction
                                    onScrollFractionChanged?.invoke(fraction)
                                }
                            }, PAGE_SETTLE_DELAY_MS)
                        }
                    }
                    else -> {
                        val fractionToRestore = pendingRestoreFraction ?: return
                        scheduleScrollRestore(fractionToRestore, delayMs = PAGE_SETTLE_DELAY_MS)
                    }
                }
            }
        }
    }

    fun renderState(
        chapterVersion: Int,
        scrollRequestId: Int,
        baseUrl: String,
        html: String,
        targetScrollFraction: Float,
        fontSizePercent: Int,
        theme: ReaderTheme,
        chapterHighlights: List<EpubHighlightItem>,
        highlightScrollRequestId: Int,
        targetHighlightId: Long?,
        searchHitRequestId: Int,
        searchHitOccurrence: Int,
        searchHitQuery: String?,
    ) {
        val backgroundColorInt = if (theme == ReaderTheme.DARK) Color.BLACK else Color.WHITE
        setBackgroundColor(backgroundColorInt)

        val chapterChanged = appliedChapterVersion != chapterVersion
        val themeChanged = appliedTheme != theme
        val fontSizeChanged = appliedFontSizePercent != fontSizePercent
        val scrollRequested = appliedScrollRequestId != scrollRequestId
        val highlightsChanged = appliedHighlights != chapterHighlights
        val highlightScrollRequested = appliedHighlightScrollRequestId != highlightScrollRequestId && targetHighlightId != null
        val searchHitRequested = appliedSearchHitRequestId != searchHitRequestId && !searchHitQuery.isNullOrBlank()

        if (chapterChanged || themeChanged) {
            appliedChapterVersion = chapterVersion
            appliedScrollRequestId = scrollRequestId
            appliedTheme = theme
            appliedFontSizePercent = fontSizePercent
            appliedHighlights = chapterHighlights
            appliedHighlightScrollRequestId = highlightScrollRequestId
            appliedSearchHitRequestId = searchHitRequestId
            currentBaseUrlPath = baseUrl.removePrefix(EpubHtmlProcessor.LOCAL_ORIGIN)

            isPageReady = false
            onSelectionStateChanged?.invoke(false, "")
            settings.textZoom = fontSizePercent
            latestTrackedFraction = targetScrollFraction.coerceIn(0f, 1f)
            pendingRestoreFraction = latestTrackedFraction
            pendingHighlightIdToScroll = if (highlightScrollRequested) targetHighlightId else null
            pendingSearchHit = if (searchHitRequested && searchHitQuery != null) {
                PendingSearchHit(occurrenceIndex = searchHitOccurrence, query = searchHitQuery)
            } else {
                null
            }
            isRestoringScroll = true

            clearHistory()
            loadDataWithBaseURL(
                baseUrl,
                html,
                "text/html",
                "UTF-8",
                baseUrl,
            )
            return
        }

        if (highlightsChanged) {
            appliedHighlights = chapterHighlights
            if (isPageReady) {
                evaluateJavascript(EpubWebBridgeScript.buildRenderHighlightsScript(chapterHighlights), null)
            }
        }

        if (highlightScrollRequested && targetHighlightId != null) {
            appliedHighlightScrollRequestId = highlightScrollRequestId
            appliedScrollRequestId = scrollRequestId
            if (isPageReady) {
                isRestoringScroll = false
                evaluateJavascript(EpubWebBridgeScript.buildScrollToHighlightScript(targetHighlightId)) {
                    postDelayed({
                        if (!isReleased) {
                            val fraction = currentScrollFraction()
                            latestTrackedFraction = fraction
                            onScrollFractionChanged?.invoke(fraction)
                        }
                    }, 30L)
                }
            } else {
                pendingHighlightIdToScroll = targetHighlightId
            }
            return
        }

        if (searchHitRequested && searchHitQuery != null) {
            appliedSearchHitRequestId = searchHitRequestId
            appliedScrollRequestId = scrollRequestId
            if (isPageReady) {
                isRestoringScroll = false
                evaluateJavascript(
                    EpubWebBridgeScript.buildMarkSearchHitScript(
                        occurrenceIndex = searchHitOccurrence,
                        queryText = searchHitQuery,
                    ),
                ) {
                    postDelayed({
                        if (!isReleased) {
                            val fraction = currentScrollFraction()
                            latestTrackedFraction = fraction
                            onScrollFractionChanged?.invoke(fraction)
                        }
                    }, 30L)
                }
            } else {
                pendingSearchHit = PendingSearchHit(occurrenceIndex = searchHitOccurrence, query = searchHitQuery)
            }
            return
        }

        if (fontSizeChanged) {
            val anchorFraction = if (isRestoringScroll) {
                latestTrackedFraction
            } else {
                currentScrollFraction().also { latestTrackedFraction = it }
            }
            appliedFontSizePercent = fontSizePercent
            isRestoringScroll = true
            settings.textZoom = fontSizePercent
            scheduleScrollRestore(anchorFraction, delayMs = REFLOW_SETTLE_DELAY_MS)
        }

        if (scrollRequested) {
            appliedScrollRequestId = scrollRequestId
            val target = targetScrollFraction.coerceIn(0f, 1f)
            latestTrackedFraction = target
            isRestoringScroll = true
            scheduleScrollRestore(target, delayMs = 20L)
        }
    }

    fun captureCurrentSelection() {
        if (!isPageReady || isReleased) return
        evaluateJavascript(
            "(function(){ var r = window.__mybuku ? window.__mybuku.captureSelection() : null; return r ? JSON.stringify(r) : ''; })()",
        ) { rawResult ->
            if (isReleased || rawResult.isNullOrBlank() || rawResult == "null") return@evaluateJavascript
            val parsed = parseCapturedSelection(rawResult) ?: return@evaluateJavascript
            onHighlightCaptured?.invoke(parsed.first, parsed.second)
        }
    }

    private fun parseCapturedSelection(rawJsString: String): Pair<Int, String>? {
        return runCatching {
            val unquoted = org.json.JSONTokener(rawJsString).nextValue() as? String ?: return null
            if (unquoted.isBlank()) return null
            val obj = JSONObject(unquoted)
            val startOffset = obj.optInt("startOffset", -1)
            val selectedText = obj.optString("selectedText", "").trim()
            if (startOffset < 0 || selectedText.isEmpty()) null else startOffset to selectedText
        }.getOrNull()
    }

    fun maxScrollYPx(): Int {
        return (computeVerticalScrollRange() - computeVerticalScrollExtent()).coerceAtLeast(0)
    }

    fun currentScrollFraction(): Float {
        val maxScroll = maxScrollYPx()
        if (maxScroll <= 0) return 1f
        val fraction = (scrollY.toFloat() / maxScroll.toFloat()).coerceIn(0f, 1f)
        return if (fraction >= SNAP_TO_END_THRESHOLD) 1f else fraction
    }

    override fun onScrollChanged(l: Int, t: Int, oldl: Int, oldt: Int) {
        super.onScrollChanged(l, t, oldl, oldt)
        if (isRestoringScroll) return
        val fraction = currentScrollFraction()
        latestTrackedFraction = fraction
        onScrollFractionChanged?.invoke(fraction)
    }

    fun releaseResources() {
        isReleased = true
        pendingReflowRunnable?.let { removeCallbacks(it) }
        pendingReflowRunnable = null
        onScrollFractionChanged = null
        onSelectionStateChanged = null
        onHighlightClicked = null
        onHighlightCaptured = null
        onCenterTap = null
        resourceProvider = null
        removeJavascriptInterface(EpubWebBridgeScript.JS_INTERFACE_NAME)
        removeJavascriptInterface(EpubCenterTapScript.JS_INTERFACE_NAME)
        stopLoading()
        loadUrl("about:blank")
        clearHistory()
        removeAllViews()
        destroy()
    }

    private fun scheduleScrollRestore(
        fraction: Float,
        delayMs: Long,
    ) {
        pendingReflowRunnable?.let { removeCallbacks(it) }
        val clamped = fraction.coerceIn(0f, 1f)
        val runnable = Runnable {
            val maxScroll = maxScrollYPx()
            val targetY = (clamped * maxScroll.toFloat()).roundToInt().coerceIn(0, maxScroll)
            scrollTo(0, targetY)
            latestTrackedFraction = if (maxScroll <= 0) 1f else clamped
            pendingRestoreFraction = null
            post {
                isRestoringScroll = false
                if (maxScroll <= 0) {
                    onScrollFractionChanged?.invoke(1f)
                }
            }
        }
        pendingReflowRunnable = runnable
        postDelayed(runnable, delayMs)
    }

    private fun emptyBlockedResponse(): WebResourceResponse {
        return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
    }

    companion object {
        private const val PAGE_SETTLE_DELAY_MS = 60L
        private const val REFLOW_SETTLE_DELAY_MS = 70L
        private const val SNAP_TO_END_THRESHOLD = 0.99f
    }
}
