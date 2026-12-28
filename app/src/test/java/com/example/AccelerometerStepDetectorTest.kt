package com.example

import com.example.sensor.AccelerometerStepDetector
import com.example.sensor.StepSensitivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class AccelerometerStepDetectorTest {

    @Test
    fun countsNormalWalkingStepsAccurately() {
        val detector = AccelerometerStepDetector(StepSensitivity.MEDIUM)
        val totalSteps = feedSinusoidalWalk(
            detector = detector,
            expectedSteps = 20,
            stepFrequencyHz = 1.8f, // ~108 steps/min
            amplitude = 2.4f
        )
        assertTrue(
            "Expected close to 20 steps for normal walk, got $totalSteps",
            totalSteps in 18..21
        )
    }

    @Test
    fun countsSlowElderlyWalkingStepsAccurately() {
        val detector = AccelerometerStepDetector(StepSensitivity.MEDIUM)
        val totalSteps = feedSinusoidalWalk(
            detector = detector,
            expectedSteps = 16,
            stepFrequencyHz = 1.2f, // ~72 steps/min (gentle stroll)
            amplitude = 1.35f
        )
        assertTrue(
            "Expected close to 16 steps for slow walk, got $totalSteps",
            totalSteps in 14..17
        )
    }

    @Test
    fun rejectsStillnessAndSmallJitter() {
        val detector = AccelerometerStepDetector(StepSensitivity.MEDIUM)
        var counted = 0
        var ts = 0L
        repeat(600) { i ->
            ts += 20L
            val jitter = (sin(i * 0.7) * 0.12).toFloat()
            counted += detector.processSample(0f, 9.81f + jitter, 0f, ts)
        }
        assertEquals(0, counted)
    }

    @Test
    fun rejectsIsolatedPickupSpike() {
        val detector = AccelerometerStepDetector(StepSensitivity.MEDIUM)
        var counted = 0
        var ts = 0L
        // 1 second stillness
        repeat(50) {
            ts += 20L
            counted += detector.processSample(0f, 9.81f, 0f, ts)
        }
        // Single sharp pickup spike
        val spike = floatArrayOf(11.5f, 14.0f, 15.2f, 12.1f, 9.8f, 8.1f, 9.8f)
        for (y in spike) {
            ts += 20L
            counted += detector.processSample(0f, y, 0f, ts)
        }
        // 3 seconds stillness
        repeat(150) {
            ts += 20L
            counted += detector.processSample(0f, 9.81f, 0f, ts)
        }
        assertEquals(0, counted)
    }

    private fun feedSinusoidalWalk(
        detector: AccelerometerStepDetector,
        expectedSteps: Int,
        stepFrequencyHz: Float,
        amplitude: Float
    ): Int {
        val sampleIntervalMs = 20L // 50 Hz
        val durationSec = expectedSteps / stepFrequencyHz
        val samples = (durationSec * 1000f / sampleIntervalMs).toInt()
        var counted = 0
        var ts = 0L
        // Brief stillness warmup
        repeat(20) {
            ts += sampleIntervalMs
            counted += detector.processSample(0f, 9.81f, 0f, ts)
        }
        for (i in 0 until samples) {
            ts += sampleIntervalMs
            val t = i * (sampleIntervalMs / 1000f)
            // Tilted pocket orientation (gravity distributed across axes)
            val dynamic = (sin(2.0 * PI * stepFrequencyHz * t) * amplitude).toFloat()
            val total = 9.81f + dynamic
            counted += detector.processSample(
                ax = total * 0.25f,
                ay = total * 0.85f,
                az = total * 0.46f,
                timestampMs = ts
            )
        }
        // Trailing half cycle so the final peak is followed by a falling slope
        repeat(35) {
            ts += sampleIntervalMs
            counted += detector.processSample(0f, 9.81f, 0f, ts)
        }
        return counted
    }
}
