package id.mybuku.app.statistik

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private val CHART_HEIGHT = 120.dp

/** Plain statistics page: numbers, a simple black bar chart, and a per-book progress list. No colors or design. */
@Composable
fun StatistikScreen(
    viewModel: StatistikViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshToday()
    }
    BackHandler(onBack = onBack)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(16.dp)
            .testTag("halaman-statistik"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Button(
                onClick = onBack,
                modifier = Modifier.testTag("tombol-kembali"),
            ) {
                Text(text = "Kembali ke Rak")
            }
        }

        item {
            Text(text = "Statistik baca")
        }

        item {
            Text(
                text = "Waktu baca hari ini: ${ReadingTimeCalculator.formatDuration(uiState.secondsToday)}",
                modifier = Modifier.testTag("teks-waktu-hari-ini"),
            )
        }
        item {
            Text(
                text = "Waktu baca pekan ini: ${ReadingTimeCalculator.formatDuration(uiState.secondsThisWeek)}",
                modifier = Modifier.testTag("teks-waktu-pekan-ini"),
            )
        }
        item {
            Text(
                text = "Buku selesai: ${uiState.finishedBookCount}",
                modifier = Modifier.testTag("teks-buku-selesai"),
            )
        }
        item {
            Text(
                text = "Streak: ${uiState.streakDays} hari",
                modifier = Modifier.testTag("teks-streak"),
            )
        }

        item {
            HorizontalDivider()
        }

        item {
            Text(text = "Waktu baca 7 hari terakhir")
        }
        item {
            SevenDayChart(days = uiState.lastSevenDays)
        }

        val monthly = uiState.monthly
        if (monthly != null) {
            item {
                HorizontalDivider()
            }

            item {
                MonthlyStatistikSection(
                    monthly = monthly,
                    onPreviousMonth = { viewModel.showPreviousMonth() },
                    onNextMonth = { viewModel.showNextMonth() },
                )
            }
        }

        item {
            HorizontalDivider()
        }

        item {
            Text(
                text = "Progres tiap buku",
                modifier = Modifier.testTag("daftar-progres-buku"),
            )
        }

        if (uiState.bookProgress.isEmpty()) {
            item {
                Text(
                    text = "Belum ada buku",
                    modifier = Modifier.testTag("teks-progres-kosong"),
                )
            }
        } else {
            items(
                items = uiState.bookProgress,
                key = { item -> item.bookId },
            ) { item ->
                val percentText = item.progressPercent?.let { " - $it%" }.orEmpty()
                Text(
                    text = "${item.title}$percentText",
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("baris-progres-buku"),
                )
            }
        }
    }
}

@Composable
private fun SevenDayChart(days: List<DayReading>) {
    val maxSeconds = (days.maxOfOrNull { it.seconds } ?: 0L).coerceAtLeast(1L)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("grafik-7-hari"),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (day in days) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .testTag("batang-hari"),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "${ReadingTimeCalculator.minutesOf(day.seconds)} mnt",
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(CHART_HEIGHT),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    if (day.seconds > 0L) {
                        val fraction = (day.seconds.toFloat() / maxSeconds.toFloat()).coerceIn(0.02f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.6f)
                                .fillMaxHeight(fraction)
                                .background(Color.Black),
                        )
                    }
                }
                // Baseline so empty days still show an (empty) bar slot.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color.Black),
                )
                Text(
                    text = day.label,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
    }
}
