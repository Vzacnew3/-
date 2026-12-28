package com.example.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.DailyStepsEntity
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.StepStatsRepository
import com.example.util.DateUtils
import com.example.util.FormatUtils
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

enum class StatsPeriod(val daysCount: Int) {
    WEEK(7),
    MONTH(30)
}

data class DailyStatItem(
    val dateEpochDay: Long,
    val steps: Int,
    val stepLengthCm: Int,
    val goalSteps: Int,
    val distanceMeters: Double,
    val isToday: Boolean,
    val displayDate: String,
    val axisLabel: String
) {
    val isGoalReached: Boolean
        get() = steps >= goalSteps && goalSteps > 0

    val progressFraction: Float
        get() = (steps.toFloat() / goalSteps.coerceAtLeast(1)).coerceIn(0f, 1f)
}

data class StatsUiState(
    val period: StatsPeriod = StatsPeriod.WEEK,
    val items: List<DailyStatItem> = emptyList(),
    val selectedEpochDay: Long? = null,
    val currentGoalSteps: Int = 8000,
    val isDailyGoalEnabled: Boolean = true,
    val totalSteps: Int = 0,
    val totalDistanceMeters: Double = 0.0,
    val averageSteps: Int = 0,
    val bestDay: DailyStatItem? = null,
    val goalsReachedCount: Int = 0,
    val activeDaysCount: Int = 0,
    val maxStepsInPeriod: Int = 0,
    val hasAnyRecordedSteps: Boolean = false
) {
    val selectedItem: DailyStatItem?
        get() = items.find { it.dateEpochDay == selectedEpochDay }
            ?: items.lastOrNull()
}

class StatsViewModel(
    private val statsRepository: StepStatsRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val selectedPeriod = MutableStateFlow(StatsPeriod.WEEK)
    private val selectedEpochDay = MutableStateFlow<Long?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<StatsUiState> = selectedPeriod
        .flatMapLatest { period ->
            combine(
                statsRepository.observeDays(period.daysCount),
                preferencesRepository.preferencesFlow,
                selectedEpochDay
            ) { entities: List<DailyStepsEntity>, prefs, pickedDay ->
                val today = DateUtils.todayEpochDay()
                val items = entities.map { entity ->
                    DailyStatItem(
                        dateEpochDay = entity.dateEpochDay,
                        steps = entity.steps,
                        stepLengthCm = entity.stepLengthCm,
                        goalSteps = entity.goalSteps,
                        distanceMeters = FormatUtils.calculateDistanceMeters(
                            entity.steps,
                            entity.stepLengthCm
                        ),
                        isToday = entity.dateEpochDay == today,
                        displayDate = DateUtils.formatRelativeOrShort(entity.dateEpochDay, today),
                        axisLabel = if (period == StatsPeriod.WEEK) {
                            DateUtils.formatShortWeekday(entity.dateEpochDay)
                        } else {
                            DateUtils.formatDayNumber(entity.dateEpochDay)
                        }
                    )
                }

                val activeDays = items.filter { it.steps > 0 }
                val totalSteps = items.sumOf { it.steps }
                val totalDistance = items.sumOf { it.distanceMeters }
                val avgSteps = if (activeDays.isNotEmpty()) {
                    totalSteps / activeDays.size
                } else {
                    0
                }
                val best = activeDays.maxByOrNull { it.steps }
                val goalsReached = items.count { it.isGoalReached }
                val effectivePicked = pickedDay?.takeIf { day -> items.any { it.dateEpochDay == day } }
                    ?: items.lastOrNull()?.dateEpochDay

                StatsUiState(
                    period = period,
                    items = items,
                    selectedEpochDay = effectivePicked,
                    currentGoalSteps = prefs.dailyGoalSteps,
                    isDailyGoalEnabled = prefs.isDailyGoalEnabled,
                    totalSteps = totalSteps,
                    totalDistanceMeters = totalDistance,
                    averageSteps = avgSteps,
                    bestDay = best,
                    goalsReachedCount = goalsReached,
                    activeDaysCount = activeDays.size,
                    maxStepsInPeriod = items.maxOfOrNull { it.steps } ?: 0,
                    hasAnyRecordedSteps = totalSteps > 0
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = StatsUiState()
        )

    fun selectPeriod(period: StatsPeriod) {
        selectedPeriod.value = period
        selectedEpochDay.value = null
    }

    fun selectDay(epochDay: Long) {
        selectedEpochDay.value = epochDay
    }

    class Factory(
        private val statsRepository: StepStatsRepository,
        private val preferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return StatsViewModel(statsRepository, preferencesRepository) as T
        }
    }
}
