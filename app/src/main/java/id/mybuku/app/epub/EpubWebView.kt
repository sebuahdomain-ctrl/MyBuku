package id.mybuku.app.epub

import android.content.Context
import android.graphics.Color
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import id.mybuku.app.pengaturan.ReaderTheme
import java.io.ByteArrayInputStream
import kotlin.math.roundToInt

/**
 * Sandboxed WebView for displaying a single EPUB chapter offline with JavaScript disabled,
 * scroll fraction tracking, and scroll-preserving text zoom changes.
 */
class EpubWebView(
    context: Context,
) : WebView(context) {

    var onScrollFractionChanged: ((Float) -> Unit)? = null
    var resourceProvider: ((String) -> EpubResourceStream?)? = null

    private var appliedChapterVersion: Int = -1
    private var appliedScrollRequestId: Int = -1
    private var appliedFontSizePercent: Int = -1
    private var appliedTheme: ReaderTheme? = null
    private var currentBaseUrlPath: String = ""

    private var isRestoringScroll: Boolean = false
    private var pendingRestoreFraction: Float? = null
    private var latestTrackedFraction: Float = 0f
    private var pendingReflowRunnable: Runnable? = null

    init {
        isVerticalScrollBarEnabled = true
        isHorizontalScrollBarEnabled = false
        overScrollMode = OVER_SCROLL_IF_CONTENT_SCROLLS

        settings.apply {
            javaScriptEnabled = false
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
                val fractionToRestore = pendingRestoreFraction ?: return
                scheduleScrollRestore(fractionToRestore, delayMs = PAGE_SETTLE_DELAY_MS)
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
    ) {
        val backgroundColorInt = if (theme == ReaderTheme.DARK) Color.BLACK else Color.WHITE
        setBackgroundColor(backgroundColorInt)

        val chapterChanged = appliedChapterVersion != chapterVersion
        val themeChanged = appliedTheme != theme
        val fontSizeChanged = appliedFontSizePercent != fontSizePercent
        val scrollRequested = appliedScrollRequestId != scrollRequestId

        if (chapterChanged || themeChanged) {
            appliedChapterVersion = chapterVersion
            appliedScrollRequestId = scrollRequestId
            appliedTheme = theme
            appliedFontSizePercent = fontSizePercent
            currentBaseUrlPath = baseUrl.removePrefix(EpubHtmlProcessor.LOCAL_ORIGIN)

            settings.textZoom = fontSizePercent
            latestTrackedFraction = targetScrollFraction.coerceIn(0f, 1f)
            pendingRestoreFraction = latestTrackedFraction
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
        pendingReflowRunnable?.let { removeCallbacks(it) }
        pendingReflowRunnable = null
        onScrollFractionChanged = null
        resourceProvider = null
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
