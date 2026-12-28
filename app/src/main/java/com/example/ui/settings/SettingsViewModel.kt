package com.example.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.StepStatsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val storedDaysCount: Int = 0,
    val historyClearedEvent: Boolean = false,
    val isLoaded: Boolean = false
)

class SettingsViewModel(
    private val preferencesRepository: UserPreferencesRepository,
    private val statsRepository: StepStatsRepository
) : ViewModel() {

    private val historyClearedFlag = MutableStateFlow(false)

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesRepository.preferencesFlow,
        statsRepository.observeStoredDaysCount(),
        historyClearedFlag
    ) { prefs, count, cleared ->
        SettingsUiState(
            preferences = prefs,
            storedDaysCount = count,
            historyClearedEvent = cleared,
            isLoaded = true
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    fun setHeightCm(heightCm: Int) {
        val coerced = heightCm.coerceIn(
            UserPreferences.MIN_HEIGHT_CM,
            UserPreferences.MAX_HEIGHT_CM
        )
        if (uiState.value.isLoaded && uiState.value.preferences.heightCm == coerced) return
        viewModelScope.launch {
            preferencesRepository.setHeightCm(coerced)
            val current = preferencesRepository.getSnapshot()
            if (!current.useManualStepLength) {
                statsRepository.syncCurrentDaySettings(
                    stepLengthCm = UserPreferences.autoStepLengthFromHeight(coerced),
                    goalSteps = current.dailyGoalSteps
                )
            }
        }
    }

    fun setUseManualStepLength(useManual: Boolean) {
        if (uiState.value.isLoaded && uiState.value.preferences.useManualStepLength == useManual) return
        viewModelScope.launch {
            val current = preferencesRepository.getSnapshot()
            // Pre-fill manual value with the current auto value when switching for smooth feel
            if (useManual && !current.useManualStepLength) {
                preferencesRepository.setManualStepLengthCm(current.autoStepLengthCm)
            }
            preferencesRepository.setUseManualStepLength(useManual)
            val updated = preferencesRepository.getSnapshot()
            statsRepository.syncCurrentDaySettings(
                stepLengthCm = updated.effectiveStepLengthCm,
                goalSteps = updated.dailyGoalSteps
            )
        }
    }

    fun setManualStepLengthCm(stepLengthCm: Int) {
        val coerced = stepLengthCm.coerceIn(
            UserPreferences.MIN_STEP_LENGTH_CM,
            UserPreferences.MAX_STEP_LENGTH_CM
        )
        if (uiState.value.isLoaded && uiState.value.preferences.manualStepLengthCm == coerced) return
        viewModelScope.launch {
            preferencesRepository.setManualStepLengthCm(coerced)
            val current = preferencesRepository.getSnapshot()
            if (current.useManualStepLength) {
                statsRepository.syncCurrentDaySettings(
                    stepLengthCm = coerced,
                    goalSteps = current.dailyGoalSteps
                )
            }
        }
    }

    fun setDailyGoalSteps(goalSteps: Int) {
        val rounded = ((goalSteps + UserPreferences.GOAL_STEP_INCREMENT / 2) /
            UserPreferences.GOAL_STEP_INCREMENT) * UserPreferences.GOAL_STEP_INCREMENT
        val coerced = rounded.coerceIn(
            UserPreferences.MIN_GOAL_STEPS,
            UserPreferences.MAX_GOAL_STEPS
        )
        if (uiState.value.isLoaded && uiState.value.preferences.dailyGoalSteps == coerced) return
        viewModelScope.launch {
            preferencesRepository.setDailyGoalSteps(coerced)
            val current = preferencesRepository.getSnapshot()
            statsRepository.syncCurrentDaySettings(
                stepLengthCm = current.effectiveStepLengthCm,
                goalSteps = coerced
            )
        }
    }

    fun setDailyGoalEnabled(enabled: Boolean) {
        if (uiState.value.isLoaded && uiState.value.preferences.isDailyGoalEnabled == enabled) return
        viewModelScope.launch {
            preferencesRepository.setDailyGoalEnabled(enabled)
        }
    }

    fun setTrackingEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setTrackingEnabled(enabled)
            if (!enabled) {
                preferencesRepository.resetSensorBaseline()
            }
        }
    }

    fun setCountingSource(source: com.example.data.preferences.CountingSource) {
        if (uiState.value.isLoaded && uiState.value.preferences.countingSource == source) return
        viewModelScope.launch {
            preferencesRepository.setCountingSource(source)
        }
    }

    fun setStepSensitivity(sensitivity: com.example.sensor.StepSensitivity) {
        if (uiState.value.isLoaded && uiState.value.preferences.stepSensitivity == sensitivity) return
        viewModelScope.launch {
            preferencesRepository.setStepSensitivity(sensitivity)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            statsRepository.clearHistory()
            statsRepository.ensureTodayAndPrune()
            historyClearedFlag.value = true
        }
    }

    fun consumeHistoryClearedEvent() {
        historyClearedFlag.value = false
    }

    class Factory(
        private val preferencesRepository: UserPreferencesRepository,
        private val statsRepository: StepStatsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(preferencesRepository, statsRepository) as T
        }
    }
}
