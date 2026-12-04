package id.mybuku.app.rak

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Icons used on the Rak screen, drawn on a 24 x 24 grid like the mockup. */
enum class RakIcon {
    SHELF,
    STATS,
    ADD,
    BACKUP,
    SEARCH,
    CLOSE,
    DOTS,
}

@Composable
fun RakIconView(
    icon: RakIcon,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / 24f
        val strokeWidth = 1.8f * s

        fun line(x1: Float, y1: Float, x2: Float, y2: Float) {
            drawLine(
                color = color,
                start = Offset(x1 * s, y1 * s),
                end = Offset(x2 * s, y2 * s),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
        }

        when (icon) {
            RakIcon.SHELF -> {
                line(5f, 4f, 5f, 20f)
                line(10f, 4f, 10f, 20f)
                line(15f, 5f, 19f, 20f)
            }

            RakIcon.STATS -> {
                line(5f, 20f, 5f, 10f)
                line(12f, 20f, 12f, 4f)
                line(19f, 20f, 19f, 13f)
            }

            RakIcon.ADD -> {
                line(12f, 5f, 12f, 19f)
                line(5f, 12f, 19f, 12f)
            }

            RakIcon.BACKUP -> {
                line(12f, 3f, 12f, 15f)
                line(12f, 15f, 8f, 11f)
                line(12f, 15f, 16f, 11f)
                line(5f, 21f, 19f, 21f)
            }

            RakIcon.SEARCH -> {
                drawCircle(
                    color = color,
                    radius = 7f * s,
                    center = Offset(11f * s, 11f * s),
                    style = Stroke(width = strokeWidth),
                )
                line(21f, 21f, 16.7f, 16.7f)
            }

            RakIcon.CLOSE -> {
                line(6f, 6f, 18f, 18f)
                line(18f, 6f, 6f, 18f)
            }

            RakIcon.DOTS -> {
                drawCircle(color = color, radius = 1.8f * s, center = Offset(12f * s, 5f * s))
                drawCircle(color = color, radius = 1.8f * s, center = Offset(12f * s, 12f * s))
                drawCircle(color = color, radius = 1.8f * s, center = Offset(12f * s, 19f * s))
            }
        }
    }
}
