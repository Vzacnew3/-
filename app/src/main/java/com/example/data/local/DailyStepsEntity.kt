package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "daily_steps")
data class DailyStepsEntity(
    @PrimaryKey val dateEpochDay: Long,
    val steps: Int = 0,
    val stepLengthCm: Int = 73,
    val goalSteps: Int = 8000,
    val updatedAtMillis: Long = System.currentTimeMillis()
)
