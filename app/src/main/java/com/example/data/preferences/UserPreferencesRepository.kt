package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.sensor.StepSensitivity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.userPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "shagomer_prefs"
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val HEIGHT_CM = intPreferencesKey("height_cm")
        val USE_MANUAL_STEP_LENGTH = booleanPreferencesKey("use_manual_step_length")
        val MANUAL_STEP_LENGTH_CM = intPreferencesKey("manual_step_length_cm")
        val DAILY_GOAL_STEPS = intPreferencesKey("daily_goal_steps")
        val IS_DAILY_GOAL_ENABLED = booleanPreferencesKey("is_daily_goal_enabled")
        val IS_TRACKING_ENABLED = booleanPreferencesKey("is_tracking_enabled")
        val COUNTING_SOURCE = stringPreferencesKey("counting_source")
        val STEP_SENSITIVITY = stringPreferencesKey("step_sensitivity")
        val LAST_SENSOR_RAW_VALUE = floatPreferencesKey("last_sensor_raw_value")
        val LAST_SENSOR_DATE_EPOCH_DAY = longPreferencesKey("last_sensor_date_epoch_day")
    }

    val preferencesFlow: Flow<UserPreferences> = context.userPreferencesDataStore.data.map { prefs ->
        UserPreferences(
            heightCm = (prefs[Keys.HEIGHT_CM] ?: UserPreferences.DEFAULT_HEIGHT_CM)
                .coerceIn(UserPreferences.MIN_HEIGHT_CM, UserPreferences.MAX_HEIGHT_CM),
            useManualStepLength = prefs[Keys.USE_MANUAL_STEP_LENGTH] ?: false,
            manualStepLengthCm = (prefs[Keys.MANUAL_STEP_LENGTH_CM]
                ?: UserPreferences.DEFAULT_MANUAL_STEP_LENGTH_CM)
                .coerceIn(UserPreferences.MIN_STEP_LENGTH_CM, UserPreferences.MAX_STEP_LENGTH_CM),
            dailyGoalSteps = (prefs[Keys.DAILY_GOAL_STEPS] ?: UserPreferences.DEFAULT_DAILY_GOAL_STEPS)
                .coerceIn(UserPreferences.MIN_GOAL_STEPS, UserPreferences.MAX_GOAL_STEPS),
            isDailyGoalEnabled = prefs[Keys.IS_DAILY_GOAL_ENABLED] ?: true,
            isTrackingEnabled = prefs[Keys.IS_TRACKING_ENABLED] ?: true,
            countingSource = CountingSource.fromName(prefs[Keys.COUNTING_SOURCE]),
            stepSensitivity = StepSensitivity.fromName(prefs[Keys.STEP_SENSITIVITY]),
            lastSensorRawValue = prefs[Keys.LAST_SENSOR_RAW_VALUE] ?: UserPreferences.NO_BASELINE,
            lastSensorDateEpochDay = prefs[Keys.LAST_SENSOR_DATE_EPOCH_DAY] ?: UserPreferences.NO_DATE
        )
    }

    suspend fun getSnapshot(): UserPreferences = preferencesFlow.first()

    suspend fun setHeightCm(heightCm: Int) {
        val coerced = heightCm.coerceIn(UserPreferences.MIN_HEIGHT_CM, UserPreferences.MAX_HEIGHT_CM)
        context.userPreferencesDataStore.edit { it[Keys.HEIGHT_CM] = coerced }
    }

    suspend fun setUseManualStepLength(useManual: Boolean) {
        context.userPreferencesDataStore.edit { it[Keys.USE_MANUAL_STEP_LENGTH] = useManual }
    }

    suspend fun setManualStepLengthCm(stepLengthCm: Int) {
        val coerced = stepLengthCm.coerceIn(
            UserPreferences.MIN_STEP_LENGTH_CM,
            UserPreferences.MAX_STEP_LENGTH_CM
        )
        context.userPreferencesDataStore.edit { it[Keys.MANUAL_STEP_LENGTH_CM] = coerced }
    }

    suspend fun setDailyGoalSteps(goalSteps: Int) {
        val coerced = goalSteps.coerceIn(UserPreferences.MIN_GOAL_STEPS, UserPreferences.MAX_GOAL_STEPS)
        context.userPreferencesDataStore.edit { it[Keys.DAILY_GOAL_STEPS] = coerced }
    }

    suspend fun setDailyGoalEnabled(enabled: Boolean) {
        context.userPreferencesDataStore.edit { it[Keys.IS_DAILY_GOAL_ENABLED] = enabled }
    }

    suspend fun setTrackingEnabled(enabled: Boolean) {
        context.userPreferencesDataStore.edit { it[Keys.IS_TRACKING_ENABLED] = enabled }
    }

    suspend fun setCountingSource(source: CountingSource) {
        context.userPreferencesDataStore.edit {
            it[Keys.COUNTING_SOURCE] = source.name
            it[Keys.LAST_SENSOR_RAW_VALUE] = UserPreferences.NO_BASELINE
            it[Keys.LAST_SENSOR_DATE_EPOCH_DAY] = UserPreferences.NO_DATE
        }
    }

    suspend fun setStepSensitivity(sensitivity: StepSensitivity) {
        context.userPreferencesDataStore.edit { it[Keys.STEP_SENSITIVITY] = sensitivity.name }
    }

    suspend fun saveSensorBaseline(rawValue: Float, dateEpochDay: Long) {
        context.userPreferencesDataStore.edit {
            it[Keys.LAST_SENSOR_RAW_VALUE] = rawValue
            it[Keys.LAST_SENSOR_DATE_EPOCH_DAY] = dateEpochDay
        }
    }

    suspend fun resetSensorBaseline() {
        context.userPreferencesDataStore.edit {
            it[Keys.LAST_SENSOR_RAW_VALUE] = UserPreferences.NO_BASELINE
            it[Keys.LAST_SENSOR_DATE_EPOCH_DAY] = UserPreferences.NO_DATE
        }
    }
}
