package id.mybuku.app.posisi

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.StateFlow

/**
 * Plain reading-position slider shown at the bottom of the reader screens.
 * While dragging it only shows a temporary label; the jump happens once, when the finger is lifted.
 */
@Composable
fun ReadingPositionSlider(
    currentValue: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    dragLabel: (Float) -> String,
    onReleased: (Float) -> Unit,
    contentColor: Color,
    modifier: Modifier = Modifier,
    snapValue: (Float) -> Float = { it },
) {
    var dragValue by remember { mutableStateOf<Float?>(null) }
    var pendingValue by remember { mutableStateOf<Float?>(null) }

    // Once the real position changes, the slider follows it again instead of the released value.
    LaunchedEffect(currentValue) {
        pendingValue = null
    }

    val safeRange = if (enabled) valueRange else 0f..1f
    val shownValue = if (enabled) {
        (dragValue ?: pendingValue ?: currentValue).coerceIn(safeRange.start, safeRange.endInclusive)
    } else {
        0f
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            val activeDrag = dragValue
            if (activeDrag != null) {
                Text(
                    text = dragLabel(activeDrag),
                    color = contentColor,
                    modifier = Modifier.testTag("teks-posisi-sementara"),
                )
            }
        }
        Slider(
            value = shownValue,
            onValueChange = { newValue -> dragValue = snapValue(newValue) },
            onValueChangeFinished = {
                val finalValue = dragValue
                if (finalValue != null) {
                    pendingValue = finalValue
                    dragValue = null
                    onReleased(finalValue)
                }
            },
            valueRange = safeRange,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = contentColor,
                activeTrackColor = contentColor,
                inactiveTrackColor = contentColor.copy(alpha = 0.3f),
                disabledThumbColor = contentColor.copy(alpha = 0.3f),
                disabledActiveTrackColor = contentColor.copy(alpha = 0.3f),
                disabledInactiveTrackColor = contentColor.copy(alpha = 0.15f),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("slider-posisi-baca"),
        )
    }
}

/**
 * EPUB flavour of the slider. It collects the live position itself so that scrolling
 * recomposes only this small slider, not the whole reader screen.
 */
@Composable
fun EpubPositionSlider(
    positionFlow: StateFlow<Float>,
    chapterCount: Int,
    contentColor: Color,
    onJump: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val position by positionFlow.collectAsStateWithLifecycle()
    ReadingPositionSlider(
        currentValue = position,
        valueRange = 0f..1f,
        enabled = chapterCount > 1,
        dragLabel = { value ->
            val chapterNumber = EpubPositionMapper.fromSliderValue(value, chapterCount).chapterIndex + 1
            "Bab $chapterNumber dari $chapterCount"
        },
        onReleased = onJump,
        contentColor = contentColor,
        modifier = modifier,
    )
}
