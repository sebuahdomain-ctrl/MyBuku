package id.mybuku.app.statistik

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import id.mybuku.app.data.MyBukuDatabase
import id.mybuku.app.epub.EpubProgressRepository
import id.mybuku.app.progres.ReadingProgressRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth

/** Exposes reading statistics. "Today" follows the phone's local date and is refreshed when the screen is shown. */
class StatistikViewModel(
    private val statistikRepository: StatistikRepository,
) : ViewModel() {

    private val today = MutableStateFlow(LocalDate.now())
    private val selectedMonth = MutableStateFlow(YearMonth.now())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<StatistikUiState> = combine(today, selectedMonth) { currentDay, month ->
        currentDay to month
    }
        .flatMapLatest { (currentDay, month) ->
            statistikRepository.observeStatistik(
                today = currentDay,
                selectedMonth = month,
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = StatistikUiState(),
        )

    fun refreshToday() {
        val now = LocalDate.now()
        today.value = now
        val currentMonth = YearMonth.from(now)
        if (selectedMonth.value.isAfter(currentMonth)) {
            selectedMonth.value = currentMonth
        }
    }

    fun showPreviousMonth() {
        val monthly = uiState.value.monthly ?: return
        if (monthly.canGoPrevious) {
            selectedMonth.value = monthly.month.minusMonths(1)
        }
    }

    fun showNextMonth() {
        val monthly = uiState.value.monthly ?: return
        if (monthly.canGoNext) {
            selectedMonth.value = monthly.month.plusMonths(1)
        }
    }

    companion object {
        fun provideFactory(context: Context): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val database = MyBukuDatabase.getInstance(appContext)
                    return StatistikViewModel(
                        statistikRepository = StatistikRepository(
                            readingTimeDao = database.readingTimeDao(),
                            bookDao = database.bookDao(),
                            bookStatusDao = database.bookStatusDao(),
                            readingProgressRepository = ReadingProgressRepository(
                                readingProgressDao = database.readingProgressDao(),
                            ),
                            epubProgressRepository = EpubProgressRepository(
                                epubProgressDao = database.epubProgressDao(),
                            ),
                        ),
                    ) as T
                }
            }
        }
    }
}
