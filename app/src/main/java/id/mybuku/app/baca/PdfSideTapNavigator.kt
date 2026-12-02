package id.mybuku.app.baca

/** Screen horizontal zones for side-tap page navigation. */
enum class PdfSideTapZone {
    LEFT,
    CENTER,
    RIGHT,
}

/**
 * Pure side-tap page navigation logic:
 * - Left and right one-third zones navigate backward/forward (recommended defaults)
 * - Middle third performs no action
 * - Boundary taps on first/last page safely return null
 */
object PdfSideTapNavigator {
    // Recommended default tap zone fraction (about one-third on each side); can be adjusted if needed.
    const val SIDE_ZONE_FRACTION = 1f / 3f

    fun resolveTapZone(
        tapX: Float,
        viewportWidthPx: Float,
    ): PdfSideTapZone {
        if (!tapX.isFinite() || !viewportWidthPx.isFinite() || viewportWidthPx <= 0f) {
            return PdfSideTapZone.CENTER
        }
        val normalizedX = tapX / viewportWidthPx
        return when {
            normalizedX < SIDE_ZONE_FRACTION -> PdfSideTapZone.LEFT
            normalizedX > (1f - SIDE_ZONE_FRACTION) -> PdfSideTapZone.RIGHT
            else -> PdfSideTapZone.CENTER
        }
    }

    fun resolveTargetPageIndex(
        zone: PdfSideTapZone,
        currentPageIndex: Int,
        pageCount: Int,
    ): Int? {
        if (pageCount <= 0 || currentPageIndex !in 0 until pageCount) return null
        return when (zone) {
            PdfSideTapZone.LEFT -> if (currentPageIndex > 0) currentPageIndex - 1 else null
            PdfSideTapZone.RIGHT -> if (currentPageIndex < pageCount - 1) currentPageIndex + 1 else null
            PdfSideTapZone.CENTER -> null
        }
    }

    fun resolveTargetPageIndexFromTap(
        tapX: Float,
        viewportWidthPx: Float,
        currentPageIndex: Int,
        pageCount: Int,
    ): Int? {
        val zone = resolveTapZone(tapX = tapX, viewportWidthPx = viewportWidthPx)
        return resolveTargetPageIndex(
            zone = zone,
            currentPageIndex = currentPageIndex,
            pageCount = pageCount,
        )
    }
}
