package id.mybuku.app.baca

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * Visibility state of the reader bars (top and bottom) shared by the PDF and EPUB reading screens.
 * Bars start visible. The state is intentionally not persisted: it resets when the app is closed.
 */
@Stable
class ReaderBarsState(initialVisible: Boolean = true) {
    var isVisible: Boolean by mutableStateOf(initialVisible)
        private set

    fun toggle() {
        isVisible = !isVisible
    }
}

@Composable
fun rememberReaderBarsState(bookId: Long): ReaderBarsState {
    return remember(bookId) { ReaderBarsState() }
}

/** Center-zone detection for the "tap middle to toggle bars" behavior. Reuses the existing side-tap zones. */
object ReaderCenterTap {

    fun isCenter(
        tapX: Float,
        viewportWidthPx: Float,
    ): Boolean {
        if (!tapX.isFinite() || !viewportWidthPx.isFinite() || viewportWidthPx <= 0f) return false
        return PdfSideTapNavigator.resolveTapZone(
            tapX = tapX,
            viewportWidthPx = viewportWidthPx,
        ) == PdfSideTapZone.CENTER
    }

    /** [xFraction] is the tap position as a 0..1 fraction of the viewport width. */
    fun isCenterFraction(xFraction: Float): Boolean {
        return isCenter(tapX = xFraction, viewportWidthPx = 1f)
    }
}
