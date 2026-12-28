package com.example.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.StepStatsRepository
import com.example.service.ActiveSensorMode
import com.example.service.StepCounterService
import com.example.util.DateUtils
import com.example.util.FormatUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TodayUiState(
    val dateHeader: String = DateUtils.formatHeaderDate(),
    val steps: Int = 0,
    val goalSteps: Int = UserPreferences.DEFAULT_DAILY_GOAL_STEPS,
    val isDailyGoalEnabled: Boolean = true,
    val stepLengthCm: Int = UserPreferences.autoStepLengthFromHeight(UserPreferences.DEFAULT_HEIGHT_CM),
    val useManualStepLength: Boolean = false,
    val distanceMeters: Double = 0.0,
    val isTrackingEnabled: Boolean = true,
    val isServiceRunning: Boolean = false,
    val sensorMode: ActiveSensorMode = ActiveSensorMode.IDLE,
    val hasHardwareSensor: Boolean = true,
    val hasActivityPermission: Boolean = true,
    val hasNotificationPermission: Boolean = true
) {
    val progressFraction: Float
        get() = if (isDailyGoalEnabled) {
            (steps.toFloat() / goalSteps.coerceAtLeast(1)).coerceIn(0f, 1f)
        } else if (steps > 0) {
            1f
        } else {
            0f
        }

    val progressPercent: Int
        get() = ((steps.toFloat() / goalSteps.coerceAtLeast(1)) * 100f).toInt().coerceAtLeast(0)

    val remainingSteps: Int
        get() = (goalSteps - steps).coerceAtLeast(0)

    val isGoalReached: Boolean
        get() = isDailyGoalEnabled && steps >= goalSteps

    val formattedSteps: String
        get() = FormatUtils.formatSteps(steps)

    val formattedGoal: String
        get() = FormatUtils.formatSteps(goalSteps)

    val formattedRemaining: String
        get() = FormatUtils.formatSteps(remainingSteps)

    val distanceValueAndUnit: Pair<String, String>
        get() = FormatUtils.formatDistanceSmart(distanceMeters)
}

private data class DeviceStatus(
    val hasHardwareSensor: Boolean = true,
    val hasActivityPermission: Boolean = true,
    val hasNotificationPermission: Boolean = true
)

class TodayViewModel(
    private val statsRepository: StepStatsRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val deviceStatus = MutableStateFlow(DeviceStatus())

    val uiState: StateFlow<TodayUiState> = combine(
        statsRepository.observeToday(),
        preferencesRepository.preferencesFlow,
        StepCounterService.isServiceRunning,
        StepCounterService.sensorMode,
        deviceStatus
    ) { todayEntity, prefs, isRunning, mode, device ->
        val steps = todayEntity?.steps ?: 0
        val effectiveStepLength = prefs.effectiveStepLengthCm
        TodayUiState(
            dateHeader = DateUtils.formatHeaderDate(DateUtils.todayEpochDay()),
            steps = steps,
            goalSteps = prefs.dailyGoalSteps,
            isDailyGoalEnabled = prefs.isDailyGoalEnabled,
            stepLengthCm = effectiveStepLength,
            useManualStepLength = prefs.useManualStepLength,
            distanceMeters = FormatUtils.calculateDistanceMeters(steps, effectiveStepLength),
            isTrackingEnabled = prefs.isTrackingEnabled,
            isServiceRunning = isRunning,
            sensorMode = mode,
            hasHardwareSensor = device.hasHardwareSensor,
            hasActivityPermission = device.hasActivityPermission,
            hasNotificationPermission = device.hasNotificationPermission
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TodayUiState()
    )

    fun refreshDeviceStatus(
        hasHardwareSensor: Boolean,
        hasActivityPermission: Boolean,
        hasNotificationPermission: Boolean
    ) {
        deviceStatus.value = DeviceStatus(
            hasHardwareSensor = hasHardwareSensor,
            hasActivityPermission = hasActivityPermission,
            hasNotificationPermission = hasNotificationPermission
        )
    }

    fun setTrackingEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setTrackingEnabled(enabled)
            if (!enabled) {
                preferencesRepository.resetSensorBaseline()
            }
        }
    }

    class Factory(
        private val statsRepository: StepStatsRepository,
        private val preferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TodayViewModel(statsRepository, preferencesRepository) as T
        }
    }
}
