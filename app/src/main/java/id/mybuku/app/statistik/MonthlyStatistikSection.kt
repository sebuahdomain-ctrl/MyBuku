package id.mybuku.app.statistik

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

private val MONTHLY_CHART_HEIGHT = 120.dp

/** Plain monthly statistics block: month switcher, summary numbers, and per-day black bar chart. */
@Composable
fun MonthlyStatistikSection(
    monthly: MonthlyStatistik,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("bagian-statistik-bulanan"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text = "Statistik bulanan")

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = onPreviousMonth,
                enabled = monthly.canGoPrevious,
                modifier = Modifier.testTag("tombol-bulan-sebelumnya"),
            ) {
                Text(text = "Bulan sebelumnya")
            }

            Text(
                text = monthly.monthTitle,
                modifier = Modifier.testTag("teks-nama-bulan"),
            )

            Button(
                onClick = onNextMonth,
                enabled = monthly.canGoNext,
                modifier = Modifier.testTag("tombol-bulan-berikutnya"),
            ) {
                Text(text = "Bulan berikutnya")
            }
        }

        Text(
            text = "Waktu baca bulan ini: ${ReadingTimeCalculator.formatDuration(monthly.totalSeconds)}",
            modifier = Modifier.testTag("teks-waktu-bulan-ini"),
        )

        Text(
            text = "Hari membaca: ${monthly.readingDaysCount} hari",
            modifier = Modifier.testTag("teks-hari-membaca"),
        )

        Text(
            text = "Rata-rata per hari: ${ReadingTimeCalculator.formatDuration(monthly.averageSecondsPerDay)}",
            modifier = Modifier.testTag("teks-rata-rata-harian"),
        )

        MonthlyBarChart(days = monthly.days)
    }
}

@Composable
private fun MonthlyBarChart(days: List<MonthDayReading>) {
    val maxSeconds = (days.maxOfOrNull { it.seconds } ?: 0L).coerceAtLeast(1L)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("grafik-bulan"),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(MONTHLY_CHART_HEIGHT),
        ) {
            if (days.isEmpty()) return@Canvas
            val slotWidth = size.width / days.size.toFloat()
            val barWidth = (slotWidth * 0.6f).coerceAtLeast(1f)
            val minBarHeight = 2.dp.toPx()

            days.forEachIndexed { index, day ->
                if (day.seconds > 0L) {
                    val ratio = (day.seconds.toFloat() / maxSeconds.toFloat()).coerceIn(0f, 1f)
                    val barHeight = (ratio * size.height).coerceAtLeast(minBarHeight)
                    val left = index * slotWidth + (slotWidth - barWidth) / 2f
                    drawRect(
                        color = Color.Black,
                        topLeft = Offset(x = left, y = size.height - barHeight),
                        size = Size(width = barWidth, height = barHeight),
                    )
                }
            }
        }

        // Baseline so months without data clearly display empty bar slots.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color.Black),
        )

        val labeledIndices = days.indices.filter { index ->
            val dayNumber = days[index].dayOfMonth
            dayNumber == 1 || dayNumber % 5 == 0
        }

        if (days.isNotEmpty() && labeledIndices.isNotEmpty()) {
            Layout(
                content = {
                    for (index in labeledIndices) {
                        Text(
                            text = days[index].dayOfMonth.toString(),
                            fontSize = 11.sp,
                            maxLines = 1,
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { measurables, constraints ->
                val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0)) }
                val height = placeables.maxOfOrNull { it.height } ?: 0
                val totalWidth = constraints.maxWidth
                val totalDays = days.size.toFloat()

                layout(totalWidth, height) {
                    placeables.forEachIndexed { i, placeable ->
                        val dayIndex = labeledIndices[i]
                        val centerX = ((dayIndex + 0.5f) / totalDays) * totalWidth
                        val maxX = (totalWidth - placeable.width).coerceAtLeast(0)
                        val x = (centerX - placeable.width / 2f).roundToInt().coerceIn(0, maxX)
                        placeable.placeRelative(x = x, y = 0)
                    }
                }
            }
        }
    }
}
