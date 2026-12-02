package id.mybuku.app.baca

import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Intrinsic PDF page dimensions in PDF points. */
data class PdfPageSize(
    val width: Int,
    val height: Int,
)

/** Current zoom scale and viewport pan offset (in pixels) for the PDF reader. */
data class PdfZoomState(
    val scale: Float = PdfZoomController.MIN_ZOOM,
    val panX: Float = 0f,
    val panY: Float = 0f,
) {
    val isZoomed: Boolean
        get() = scale > PdfZoomController.ZOOM_THRESHOLD

    companion object {
        val Saver: Saver<PdfZoomState, Any> = listSaver<PdfZoomState, Float>(
            save = { state -> listOf(state.scale, state.panX, state.panY) },
            restore = { saved ->
                val scale = saved.getOrElse(0) { PdfZoomController.MIN_ZOOM }
                val panX = saved.getOrElse(1) { 0f }
                val panY = saved.getOrElse(2) { 0f }
                PdfZoomState(
                    scale = PdfZoomController.clampZoom(scale),
                    panX = if (panX.isFinite()) panX else 0f,
                    panY = if (panY.isFinite()) panY else 0f,
                )
            },
        )
    }
}

/** Describes the visible clipped PDF region inside the reader viewport for sharp rendering. */
data class PdfVisibleRegion(
    val leftInViewportPx: Float,
    val topInViewportPx: Float,
    val widthInViewportPx: Float,
    val heightInViewportPx: Float,
    val bitmapWidthPx: Int,
    val bitmapHeightPx: Int,
    val totalScale: Float,
    val renderScale: Float,
    val pageLeftInViewportPx: Float,
    val pageTopInViewportPx: Float,
)

/**
 * Pure zoom and pan logic for PDF pages:
 * - Zoom bounds: 1x..4x (recommended defaults)
 * - Pan stays strictly within page edges
 * - Computes only the visible viewport slice for memory-safe sharp rendering
 */
object PdfZoomController {
    // Recommended default zoom range (1x..4x); can be adjusted if needed.
    const val MIN_ZOOM = 1f
    const val MAX_ZOOM = 4f
    const val ZOOM_THRESHOLD = 1.005f
    private const val SNAP_TO_MIN_THRESHOLD = 1.02f

    fun clampZoom(scale: Float): Float {
        if (!scale.isFinite()) return MIN_ZOOM
        return scale.coerceIn(MIN_ZOOM, MAX_ZOOM)
    }

    fun finalizeZoomAfterGesture(
        state: PdfZoomState,
        viewportWidthPx: Float,
        viewportHeightPx: Float,
        pageSize: PdfPageSize?,
    ): PdfZoomState {
        val snappedScale = if (state.scale < SNAP_TO_MIN_THRESHOLD) MIN_ZOOM else clampZoom(state.scale)
        return clampState(
            state = state.copy(scale = snappedScale),
            viewportWidthPx = viewportWidthPx,
            viewportHeightPx = viewportHeightPx,
            pageSize = pageSize,
        )
    }

    fun resetPan(state: PdfZoomState): PdfZoomState {
        return state.copy(panX = 0f, panY = 0f)
    }

    fun calculateMaxPan(
        zoomScale: Float,
        viewportWidthPx: Float,
        viewportHeightPx: Float,
        pageSize: PdfPageSize?,
    ): Pair<Float, Float> {
        if (viewportWidthPx <= 0f || viewportHeightPx <= 0f) return 0f to 0f
        val safeScale = clampZoom(zoomScale)
        if (safeScale <= MIN_ZOOM) return 0f to 0f

        val (baseWidth, baseHeight) = calculateFittedPageSize(
            viewportWidthPx = viewportWidthPx,
            viewportHeightPx = viewportHeightPx,
            pageSize = pageSize,
        )

        val maxPanX = max(0f, (baseWidth * safeScale - viewportWidthPx) / 2f)
        val maxPanY = max(0f, (baseHeight * safeScale - viewportHeightPx) / 2f)
        return maxPanX to maxPanY
    }

    fun clampState(
        state: PdfZoomState,
        viewportWidthPx: Float,
        viewportHeightPx: Float,
        pageSize: PdfPageSize?,
    ): PdfZoomState {
        val clampedScale = clampZoom(state.scale)
        if (clampedScale <= MIN_ZOOM) {
            return PdfZoomState(scale = MIN_ZOOM, panX = 0f, panY = 0f)
        }
        val (maxPanX, maxPanY) = calculateMaxPan(
            zoomScale = clampedScale,
            viewportWidthPx = viewportWidthPx,
            viewportHeightPx = viewportHeightPx,
            pageSize = pageSize,
        )
        val safePanX = if (state.panX.isFinite()) state.panX.coerceIn(-maxPanX, maxPanX) else 0f
        val safePanY = if (state.panY.isFinite()) state.panY.coerceIn(-maxPanY, maxPanY) else 0f
        return PdfZoomState(
            scale = clampedScale,
            panX = safePanX,
            panY = safePanY,
        )
    }

    fun applyPinchAndPan(
        current: PdfZoomState,
        zoomChange: Float,
        panChangeX: Float,
        panChangeY: Float,
        centroidX: Float,
        centroidY: Float,
        viewportWidthPx: Float,
        viewportHeightPx: Float,
        pageSize: PdfPageSize?,
    ): PdfZoomState {
        if (viewportWidthPx <= 0f || viewportHeightPx <= 0f) return current

        val safeZoomChange = if (zoomChange.isFinite() && zoomChange > 0f) zoomChange else 1f
        val oldScale = clampZoom(current.scale)
        val newScale = clampZoom(oldScale * safeZoomChange)
        val scaleRatio = newScale / oldScale

        val safePanDeltaX = if (panChangeX.isFinite()) panChangeX else 0f
        val safePanDeltaY = if (panChangeY.isFinite()) panChangeY else 0f

        val offsetFromCenterX = if (centroidX.isFinite()) centroidX - viewportWidthPx / 2f else 0f
        val offsetFromCenterY = if (centroidY.isFinite()) centroidY - viewportHeightPx / 2f else 0f

        val rawPanX = current.panX * scaleRatio + offsetFromCenterX * (1f - scaleRatio) + safePanDeltaX
        val rawPanY = current.panY * scaleRatio + offsetFromCenterY * (1f - scaleRatio) + safePanDeltaY

        return clampState(
            state = PdfZoomState(scale = newScale, panX = rawPanX, panY = rawPanY),
            viewportWidthPx = viewportWidthPx,
            viewportHeightPx = viewportHeightPx,
            pageSize = pageSize,
        )
    }

    fun applyPanOnly(
        current: PdfZoomState,
        panChangeX: Float,
        panChangeY: Float,
        viewportWidthPx: Float,
        viewportHeightPx: Float,
        pageSize: PdfPageSize?,
    ): PdfZoomState {
        if (!current.isZoomed) return current
        val safePanDeltaX = if (panChangeX.isFinite()) panChangeX else 0f
        val safePanDeltaY = if (panChangeY.isFinite()) panChangeY else 0f
        return clampState(
            state = current.copy(
                panX = current.panX + safePanDeltaX,
                panY = current.panY + safePanDeltaY,
            ),
            viewportWidthPx = viewportWidthPx,
            viewportHeightPx = viewportHeightPx,
            pageSize = pageSize,
        )
    }

    fun computeVisibleRegion(
        zoomScale: Float,
        panX: Float,
        panY: Float,
        viewportWidthPx: Int,
        viewportHeightPx: Int,
        pageWidth: Int,
        pageHeight: Int,
        maxBitmapWidthPx: Int,
        maxBitmapHeightPx: Int,
    ): PdfVisibleRegion? {
        if (viewportWidthPx <= 0 || viewportHeightPx <= 0 || pageWidth <= 0 || pageHeight <= 0) {
            return null
        }
        val safeZoom = clampZoom(zoomScale)
        if (safeZoom <= ZOOM_THRESHOLD) return null

        val viewportW = viewportWidthPx.toFloat()
        val viewportH = viewportHeightPx.toFloat()
        val fitScale = min(viewportW / pageWidth.toFloat(), viewportH / pageHeight.toFloat())
        val totalScale = fitScale * safeZoom

        val scaledPageW = pageWidth * totalScale
        val scaledPageH = pageHeight * totalScale

        val pageLeft = viewportW / 2f + panX - scaledPageW / 2f
        val pageTop = viewportH / 2f + panY - scaledPageH / 2f
        val pageRight = pageLeft + scaledPageW
        val pageBottom = pageTop + scaledPageH

        val visibleLeft = max(0f, pageLeft)
        val visibleTop = max(0f, pageTop)
        val visibleRight = min(viewportW, pageRight)
        val visibleBottom = min(viewportH, pageBottom)

        val visibleWidth = visibleRight - visibleLeft
        val visibleHeight = visibleBottom - visibleTop
        if (visibleWidth < 1f || visibleHeight < 1f) return null

        val maxAllowedScale = minOf(
            1f,
            maxBitmapWidthPx.toFloat() / visibleWidth,
            maxBitmapHeightPx.toFloat() / visibleHeight,
        )
        val bitmapW = (visibleWidth * maxAllowedScale).roundToInt().coerceAtLeast(1)
        val bitmapH = (visibleHeight * maxAllowedScale).roundToInt().coerceAtLeast(1)
        val renderScale = bitmapW.toFloat() / visibleWidth

        return PdfVisibleRegion(
            leftInViewportPx = visibleLeft,
            topInViewportPx = visibleTop,
            widthInViewportPx = visibleWidth,
            heightInViewportPx = visibleHeight,
            bitmapWidthPx = bitmapW,
            bitmapHeightPx = bitmapH,
            totalScale = totalScale,
            renderScale = renderScale,
            pageLeftInViewportPx = pageLeft,
            pageTopInViewportPx = pageTop,
        )
    }

    private fun calculateFittedPageSize(
        viewportWidthPx: Float,
        viewportHeightPx: Float,
        pageSize: PdfPageSize?,
    ): Pair<Float, Float> {
        if (pageSize == null || pageSize.width <= 0 || pageSize.height <= 0) {
            return viewportWidthPx to viewportHeightPx
        }
        val fitScale = min(
            viewportWidthPx / pageSize.width.toFloat(),
            viewportHeightPx / pageSize.height.toFloat(),
        )
        return (pageSize.width * fitScale) to (pageSize.height * fitScale)
    }
}
