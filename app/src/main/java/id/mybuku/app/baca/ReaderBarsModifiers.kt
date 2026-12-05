package id.mybuku.app.baca

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Stops taps on the floating bars from reaching the reading area underneath
 * (so tapping empty bar space never toggles the bars or turns a page).
 */
fun Modifier.blockTapsBehind(): Modifier = pointerInput(Unit) {
    detectTapGestures { }
}
