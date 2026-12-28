package com.example.sensor

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt

/**
 * Sensitivity presets for the built-in accelerometer step detector.
 * Designed so slower/gentle walking (such as elderly gait) can be tuned comfortably.
 */
enum class StepSensitivity(
    val minSwing: Float,
    val minPeak: Float,
    val minStepIntervalMs: Long,
    val maxContinuityMs: Long,
    val minChainSteps: Int
) {
    LOW(
        minSwing = 1.95f,
        minPeak = 0.75f,
        minStepIntervalMs = 300L,
        maxContinuityMs = 1900L,
        minChainSteps = 4
    ),
    MEDIUM(
        minSwing = 1.25f,
        minPeak = 0.45f,
        minStepIntervalMs = 280L,
        maxContinuityMs = 2200L,
        minChainSteps = 3
    ),
    HIGH(
        minSwing = 0.85f,
        minPeak = 0.30f,
        minStepIntervalMs = 260L,
        maxContinuityMs = 2500L,
        minChainSteps = 3
    );

    companion object {
        fun fromName(name: String?): StepSensitivity {
            return entries.firstOrNull { it.name == name } ?: MEDIUM
        }
    }
}

/**
 * Open-source style smartphone step detection engine operating purely on raw
 * 3-axis [android.hardware.Sensor.TYPE_ACCELEROMETER] readings (no hardware step counter needed).
 *
 * Pipeline (inspired by Salvi / Oxford Step Counter & windowed adaptive peak-valley detection):
 * 1. Orientation-independent magnitude: sqrt(x^2 + y^2 + z^2).
 * 2. Slow gravity tracking (LPF, tau ~0.85s) to extract zero-centered linear acceleration.
 * 3. Two-pole time-aware low-pass filter (fc ~3.0 Hz) removing pocket/hand jitter while
 *    preserving walking gait frequencies (0.4 Hz - 2.6 Hz).
 * 4. Peak-valley hysteresis with an adaptive swing threshold and shock rejection.
 * 5. Step continuity buffer (flushes queued steps once sustained walking rhythm is confirmed).
 */
class AccelerometerStepDetector(
    sensitivity: StepSensitivity = StepSensitivity.MEDIUM
) {
    @Volatile
    private var sensitivity: StepSensitivity = sensitivity

    private var initialized = false
    private var lastTimestampMs = 0L

    // Gravity baseline & 2-pole smoothed dynamic acceleration
    private var gravityEstimate = 9.81f
    private var lpfStage1 = 0f
    private var lpfStage2 = 0f

    // Slope & peak-valley state
    private var prevFiltered = 0f
    private var isRising = false
    private var lastValley = 0f
    private var lastPeakTimeMs = 0L

    // Adaptive swing estimator (circular buffer of recent valid swings)
    private val recentSwings = FloatArray(SWING_WINDOW_SIZE)
    private var swingWriteIndex = 0
    private var swingCount = 0

    // Continuity guard state (anti-shake filter)
    private var pendingSteps = 0
    private var isWalkingConfirmed = false
    private var lastCandidateTimeMs = 0L

    fun updateSensitivity(newSensitivity: StepSensitivity) {
        if (sensitivity != newSensitivity) {
            sensitivity = newSensitivity
        }
    }

    fun reset() {
        initialized = false
        lastTimestampMs = 0L
        gravityEstimate = 9.81f
        lpfStage1 = 0f
        lpfStage2 = 0f
        prevFiltered = 0f
        isRising = false
        lastValley = 0f
        lastPeakTimeMs = 0L
        recentSwings.fill(0f)
        swingWriteIndex = 0
        swingCount = 0
        pendingSteps = 0
        isWalkingConfirmed = false
        lastCandidateTimeMs = 0L
    }

    /**
     * Feeds a single accelerometer sample ([ax], [ay], [az] in m/s^2) and its timestamp in ms.
     *
     * @return number of newly confirmed steps to add (0, 1, or flushed initial chain count).
     */
    fun processSample(ax: Float, ay: Float, az: Float, timestampMs: Long): Int {
        val magnitude = sqrt(ax * ax + ay * ay + az * az)
        if (!magnitude.isFinite()) return 0

        if (!initialized) {
            initialized = true
            lastTimestampMs = timestampMs
            gravityEstimate = magnitude
            return 0
        }

        val dtMs = timestampMs - lastTimestampMs
        if (dtMs <= 0L) return 0
        lastTimestampMs = timestampMs

        // If sensor stream paused for > 2 seconds, reset filter state smoothly
        if (dtMs > 2000L) {
            gravityEstimate = magnitude
            lpfStage1 = 0f
            lpfStage2 = 0f
            prevFiltered = 0f
            isRising = false
            lastValley = 0f
            resetWalkChain()
            return 0
        }

        val dtSec = (dtMs / 1000f).coerceIn(0.005f, 0.25f)
        val cfg = sensitivity

        // Reset walking chain if user stopped moving longer than continuity window
        if (lastCandidateTimeMs > 0L && (timestampMs - lastCandidateTimeMs) > cfg.maxContinuityMs) {
            resetWalkChain()
        }

        // Stage 1: Track gravity baseline slowly (orientation-independent)
        val gravityAlpha = exp(-dtSec / GRAVITY_TAU_SEC)
        gravityEstimate = gravityAlpha * gravityEstimate + (1f - gravityAlpha) * magnitude
        val linearAccel = magnitude - gravityEstimate

        // Reject extreme impacts/drops (e.g., setting phone sharply on table)
        if (abs(linearAccel) > MAX_IMPACT_ACCEL) {
            return 0
        }

        // Stage 2: Two-pole time-aware low-pass filter (~3.0 Hz cutoff)
        val lpfAlpha = exp(-dtSec * TWO_PI * LPF_CUTOFF_HZ)
        lpfStage1 = lpfAlpha * lpfStage1 + (1f - lpfAlpha) * linearAccel
        lpfStage2 = lpfAlpha * lpfStage2 + (1f - lpfAlpha) * lpfStage1
        val filtered = lpfStage2

        var emittedSteps = 0

        // Stage 3: Monotonic slope peak/valley tracking
        if (filtered > prevFiltered) {
            if (!isRising) {
                // Local valley reached right at prevFiltered
                lastValley = prevFiltered
                isRising = true
            }
        } else if (filtered < prevFiltered) {
            if (isRising) {
                // Local peak reached right at prevFiltered
                val peak = prevFiltered
                isRising = false
                emittedSteps = evaluatePeakCandidate(peak, timestampMs, cfg)
            }
        }

        prevFiltered = filtered
        return emittedSteps
    }

    private fun evaluatePeakCandidate(
        peak: Float,
        timestampMs: Long,
        cfg: StepSensitivity
    ): Int {
        val swing = peak - lastValley
        if (swing > MAX_VALID_SWING) {
            // Sudden shake or phone drop spike
            return 0
        }

        val dynamicThreshold = computeAdaptiveThreshold(cfg.minSwing)
        if (peak < cfg.minPeak || swing < dynamicThreshold) {
            return 0
        }

        // Enforce refractory debounce between steps
        if (lastPeakTimeMs > 0L && (timestampMs - lastPeakTimeMs) < cfg.minStepIntervalMs) {
            return 0
        }

        val gapFromPrevious = if (lastCandidateTimeMs > 0L) {
            timestampMs - lastCandidateTimeMs
        } else {
            0L
        }

        lastPeakTimeMs = timestampMs
        recordValidSwing(swing)

        return if (isWalkingConfirmed && gapFromPrevious <= cfg.maxContinuityMs) {
            lastCandidateTimeMs = timestampMs
            1
        } else if (gapFromPrevious == 0L || gapFromPrevious <= cfg.maxContinuityMs) {
            pendingSteps += 1
            lastCandidateTimeMs = timestampMs
            if (pendingSteps >= cfg.minChainSteps) {
                val flushed = pendingSteps
                pendingSteps = 0
                isWalkingConfirmed = true
                flushed
            } else {
                0
            }
        } else {
            // Too long since previous step; start a fresh continuity chain
            pendingSteps = 1
            isWalkingConfirmed = false
            lastCandidateTimeMs = timestampMs
            0
        }
    }

    private fun recordValidSwing(swing: Float) {
        // Clamp extreme running spikes so adaptive floor never freezes out normal walking
        val bounded = swing.coerceIn(0.6f, 6.5f)
        recentSwings[swingWriteIndex] = bounded
        swingWriteIndex = (swingWriteIndex + 1) % SWING_WINDOW_SIZE
        if (swingCount < SWING_WINDOW_SIZE) {
            swingCount += 1
        }
    }

    private fun computeAdaptiveThreshold(baseMinSwing: Float): Float {
        if (swingCount < 3) return baseMinSwing
        var sum = 0f
        for (i in 0 until swingCount) {
            sum += recentSwings[i]
        }
        val avg = sum / swingCount
        // Keep floor gentle for mixed walking paces while raising slightly during vigorous motion
        val adapted = avg * ADAPTIVE_FACTOR
        return adapted.coerceIn(baseMinSwing, baseMinSwing * MAX_ADAPTIVE_MULTIPLIER)
    }

    private fun resetWalkChain() {
        pendingSteps = 0
        isWalkingConfirmed = false
        lastCandidateTimeMs = 0L
    }

    private companion object {
        const val TWO_PI = 6.2831855f
        const val GRAVITY_TAU_SEC = 0.85f
        const val LPF_CUTOFF_HZ = 3.0f
        const val MAX_IMPACT_ACCEL = 25.0f
        const val MAX_VALID_SWING = 22.0f
        const val SWING_WINDOW_SIZE = 8
        const val ADAPTIVE_FACTOR = 0.48f
        const val MAX_ADAPTIVE_MULTIPLIER = 1.65f
    }
}
