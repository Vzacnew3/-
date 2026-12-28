package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DailyStepsDao {
    @Query(
        "SELECT * FROM daily_steps WHERE dateEpochDay BETWEEN :fromEpochDay AND :toEpochDay ORDER BY dateEpochDay ASC"
    )
    fun observeRange(fromEpochDay: Long, toEpochDay: Long): Flow<List<DailyStepsEntity>>

    @Query("SELECT * FROM daily_steps WHERE dateEpochDay = :epochDay LIMIT 1")
    fun observeDay(epochDay: Long): Flow<DailyStepsEntity?>

    @Query("SELECT COUNT(*) FROM daily_steps")
    fun observeCount(): Flow<Int>

    @Query("SELECT * FROM daily_steps WHERE dateEpochDay = :epochDay LIMIT 1")
    suspend fun getDay(epochDay: Long): DailyStepsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DailyStepsEntity)

    @Query("DELETE FROM daily_steps WHERE dateEpochDay < :minEpochDay")
    suspend fun pruneOlderThan(minEpochDay: Long)

    @Query("DELETE FROM daily_steps")
    suspend fun clearAll()
}
