package com.example.data.preferences

import com.example.sensor.StepSensitivity
import kotlin.math.roundToInt

enum class CountingSource {
    ACCELEROMETER,
    HARDWARE_COUNTER;

    companion object {
        fun fromName(name: String?): CountingSource {
            return entries.firstOrNull { it.name == name } ?: ACCELEROMETER
        }
    }
}

data class UserPreferences(
    val heightCm: Int = DEFAULT_HEIGHT_CM,
    val useManualStepLength: Boolean = false,
    val manualStepLengthCm: Int = DEFAULT_MANUAL_STEP_LENGTH_CM,
    val dailyGoalSteps: Int = DEFAULT_DAILY_GOAL_STEPS,
    val isDailyGoalEnabled: Boolean = true,
    val isTrackingEnabled: Boolean = true,
    val countingSource: CountingSource = CountingSource.ACCELEROMETER,
    val stepSensitivity: StepSensitivity = StepSensitivity.MEDIUM,
    val lastSensorRawValue: Float = NO_BASELINE,
    val lastSensorDateEpochDay: Long = NO_DATE
) {
    val autoStepLengthCm: Int
        get() = autoStepLengthFromHeight(heightCm)

    val effectiveStepLengthCm: Int
        get() = if (useManualStepLength) {
            manualStepLengthCm.coerceIn(MIN_STEP_LENGTH_CM, MAX_STEP_LENGTH_CM)
        } else {
            autoStepLengthCm
        }

    companion object {
        const val MIN_HEIGHT_CM = 120
        const val MAX_HEIGHT_CM = 220
        const val DEFAULT_HEIGHT_CM = 175

        const val MIN_STEP_LENGTH_CM = 30
        const val MAX_STEP_LENGTH_CM = 120
        const val DEFAULT_MANUAL_STEP_LENGTH_CM = 73

        const val MIN_GOAL_STEPS = 1000
        const val MAX_GOAL_STEPS = 30000
        const val GOAL_STEP_INCREMENT = 500
        const val DEFAULT_DAILY_GOAL_STEPS = 8000

        const val NO_BASELINE = -1f
        const val NO_DATE = -1L

        const val HEIGHT_TO_STRIDE_FACTOR = 0.415

        val GOAL_PRESETS = listOf(5000, 8000, 10000, 12000)

        fun autoStepLengthFromHeight(heightCm: Int): Int {
            return (heightCm.coerceIn(MIN_HEIGHT_CM, MAX_HEIGHT_CM) * HEIGHT_TO_STRIDE_FACTOR)
                .roundToInt()
                .coerceIn(MIN_STEP_LENGTH_CM, MAX_STEP_LENGTH_CM)
        }
    }
}
