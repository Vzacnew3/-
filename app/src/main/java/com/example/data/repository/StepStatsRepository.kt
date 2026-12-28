package com.example.data.repository

import com.example.data.local.DailyStepsDao
import com.example.data.local.DailyStepsEntity
import com.example.data.preferences.UserPreferencesRepository
import com.example.util.DateUtils
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class StepStatsRepository(
    private val dao: DailyStepsDao,
    private val preferencesRepository: UserPreferencesRepository
) {
    private val writeMutex = Mutex()

    /**
     * Emits the current local epoch day and refreshes automatically once a minute
     * so midnight rollovers reflect immediately in the UI.
     */
    private val currentDayFlow: Flow<Long> = flow {
        while (true) {
            emit(DateUtils.todayEpochDay())
            delay(60_000L)
        }
    }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeToday(): Flow<DailyStepsEntity?> {
        return currentDayFlow.flatMapLatest { today ->
            dao.observeDay(today)
        }
    }

    /**
     * Observes a contiguous window of [daysCount] calendar days ending today.
     * Missing days are filled with zero-step records using the active user preferences.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeDays(daysCount: Int): Flow<List<DailyStepsEntity>> {
        require(daysCount > 0)
        return currentDayFlow.flatMapLatest { today ->
            val fromDay = today - (daysCount - 1)
            combine(
                dao.observeRange(fromDay, today),
                preferencesRepository.preferencesFlow
            ) { records, prefs ->
                val byDay = records.associateBy { it.dateEpochDay }
                (fromDay..today).map { epochDay ->
                    byDay[epochDay] ?: DailyStepsEntity(
                        dateEpochDay = epochDay,
                        steps = 0,
                        stepLengthCm = prefs.effectiveStepLengthCm,
                        goalSteps = prefs.dailyGoalSteps,
                        updatedAtMillis = 0L
                    )
                }
            }
        }
    }

    fun observeStoredDaysCount(): Flow<Int> = dao.observeCount()

    suspend fun ensureTodayAndPrune(todayEpochDay: Long = DateUtils.todayEpochDay()) {
        writeMutex.withLock {
            val prefs = preferencesRepository.getSnapshot()
            val existing = dao.getDay(todayEpochDay)
            if (existing == null) {
                dao.upsert(
                    DailyStepsEntity(
                        dateEpochDay = todayEpochDay,
                        steps = 0,
                        stepLengthCm = prefs.effectiveStepLengthCm,
                        goalSteps = prefs.dailyGoalSteps,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                )
            }
            pruneOldRecordsLocked(todayEpochDay)
        }
    }

    suspend fun addSteps(deltaSteps: Int, epochDay: Long = DateUtils.todayEpochDay()) {
        if (deltaSteps <= 0) return
        writeMutex.withLock {
            val prefs = preferencesRepository.getSnapshot()
            val existing = dao.getDay(epochDay)
            val updated = DailyStepsEntity(
                dateEpochDay = epochDay,
                steps = (existing?.steps ?: 0) + deltaSteps,
                stepLengthCm = prefs.effectiveStepLengthCm,
                goalSteps = prefs.dailyGoalSteps,
                updatedAtMillis = System.currentTimeMillis()
            )
            dao.upsert(updated)
            pruneOldRecordsLocked(epochDay)
        }
    }

    suspend fun syncCurrentDaySettings(stepLengthCm: Int, goalSteps: Int) {
        writeMutex.withLock {
            val today = DateUtils.todayEpochDay()
            val existing = dao.getDay(today)
            dao.upsert(
                DailyStepsEntity(
                    dateEpochDay = today,
                    steps = existing?.steps ?: 0,
                    stepLengthCm = stepLengthCm,
                    goalSteps = goalSteps,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun clearHistory() {
        writeMutex.withLock {
            dao.clearAll()
            preferencesRepository.resetSensorBaseline()
        }
    }

    private suspend fun pruneOldRecordsLocked(todayEpochDay: Long) {
        val minEpochDay = todayEpochDay - (RETENTION_DAYS - 1)
        dao.pruneOlderThan(minEpochDay)
    }

    companion object {
        const val RETENTION_DAYS = 30
    }
}
