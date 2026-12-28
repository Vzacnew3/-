package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.ShagomerApp
import com.example.data.preferences.CountingSource
import com.example.data.preferences.UserPreferences
import com.example.sensor.AccelerometerStepDetector
import com.example.util.DateUtils
import com.example.util.FormatUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class ActiveSensorMode {
    IDLE,
    ACCELEROMETER,
    STEP_COUNTER,
    STEP_DETECTOR,
    UNAVAILABLE
}

class StepCounterService : Service(), SensorEventListener {

    private lateinit var sensorManager: SensorManager
    private lateinit var notificationManager: NotificationManager
    private val accelerometerDetector = AccelerometerStepDetector()

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile
    private var isListenerRegistered = false
    @Volatile
    private var registeredSource: CountingSource? = null
    @Volatile
    private var isPaused = false
    @Volatile
    private var latestSteps = 0
    @Volatile
    private var latestPrefs = UserPreferences()
    private var observerStarted = false

    override fun onCreate() {
        super.onCreate()
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_START
        val app = application as ShagomerApp

        if (!hasRequiredRuntimePermission(this, latestPrefs.countingSource)) {
            // Check latest persisted source before aborting in case service just started cold
            val allowWithoutCheck = Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                latestPrefs.countingSource == CountingSource.ACCELEROMETER
            if (!allowWithoutCheck) {
                _isServiceRunning.value = false
                _sensorMode.value = ActiveSensorMode.IDLE
                stopSelf()
                return START_NOT_STICKY
            }
        }

        startStateObserver(app)

        when (action) {
            ACTION_PAUSE -> {
                isPaused = true
                unregisterSensorListener()
                accelerometerDetector.reset()
                _isServiceRunning.value = false
                serviceScope.launch {
                    app.preferencesRepository.setTrackingEnabled(false)
                    app.preferencesRepository.resetSensorBaseline()
                }
                val pausedNotification = buildNotification(latestSteps, latestPrefs, paused = true)
                stopForegroundCompat(removeNotification = false)
                notifySafely(pausedNotification)
                return START_NOT_STICKY
            }

            ACTION_STOP -> {
                isPaused = true
                unregisterSensorListener()
                accelerometerDetector.reset()
                _isServiceRunning.value = false
                stopForegroundCompat(removeNotification = true)
                stopSelf()
                return START_NOT_STICKY
            }

            else -> {
                isPaused = false
                val started = enterForegroundSafely(
                    buildNotification(latestSteps, latestPrefs, paused = false)
                )
                if (!started) {
                    _isServiceRunning.value = false
                    stopSelf()
                    return START_NOT_STICKY
                }
                serviceScope.launch {
                    val snapshot = app.preferencesRepository.getSnapshot()
                    latestPrefs = snapshot
                    if (!hasRequiredRuntimePermission(this@StepCounterService, snapshot.countingSource)) {
                        _isServiceRunning.value = false
                        _sensorMode.value = ActiveSensorMode.IDLE
                        stopForegroundCompat(removeNotification = true)
                        stopSelf()
                        return@launch
                    }
                    accelerometerDetector.updateSensitivity(snapshot.stepSensitivity)
                    app.preferencesRepository.setTrackingEnabled(true)
                    app.statsRepository.ensureTodayAndPrune()
                    registerPreferredSensor(snapshot.countingSource)
                }
                _isServiceRunning.value = true
                return START_STICKY
            }
        }
    }

    private fun startStateObserver(app: ShagomerApp) {
        if (observerStarted) return
        observerStarted = true
        serviceScope.launch {
            combine(
                app.statsRepository.observeToday(),
                app.preferencesRepository.preferencesFlow
            ) { todayEntity, prefs ->
                Pair(todayEntity?.steps ?: 0, prefs)
            }.collect { (steps, prefs) ->
                val sourceChanged = registeredSource != null && registeredSource != prefs.countingSource
                latestSteps = steps
                latestPrefs = prefs
                accelerometerDetector.updateSensitivity(prefs.stepSensitivity)

                if (sourceChanged && !isPaused && _isServiceRunning.value) {
                    unregisterSensorListener()
                    accelerometerDetector.reset()
                    registerPreferredSensor(prefs.countingSource)
                }

                if (_isServiceRunning.value || isPaused) {
                    notifySafely(buildNotification(steps, prefs, paused = isPaused))
                }
            }
        }
    }

    private fun enterForegroundSafely(notification: Notification): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalStateException) {
            false
        }
    }

    private fun stopForegroundCompat(removeNotification: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(if (removeNotification) STOP_FOREGROUND_REMOVE else STOP_FOREGROUND_DETACH)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(removeNotification)
        }
    }

    private fun registerPreferredSensor(source: CountingSource) {
        if (isPaused) return
        if (isListenerRegistered && registeredSource == source) return
        unregisterSensorListener()

        registeredSource = source
        when (source) {
            CountingSource.ACCELEROMETER -> registerAccelerometerEngine()
            CountingSource.HARDWARE_COUNTER -> registerHardwareStepSensor()
        }
    }

    private fun registerAccelerometerEngine() {
        val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (accelerometer == null) {
            _sensorMode.value = ActiveSensorMode.UNAVAILABLE
            return
        }

        accelerometerDetector.reset()
        // 50 Hz (20 ms) sampling gives clean gait waveform while staying well below 200 Hz.
        // Use FIFO batching only when the hardware sensor actually supports it to avoid OEM quirks.
        val maxLatencyUs = if (accelerometer.fifoMaxEventCount > 0) {
            ACCEL_MAX_REPORT_LATENCY_US
        } else {
            0
        }
        val registered = try {
            sensorManager.registerListener(
                this,
                accelerometer,
                ACCEL_SAMPLING_PERIOD_US,
                maxLatencyUs
            )
        } catch (_: SecurityException) {
            false
        }
        isListenerRegistered = registered
        _sensorMode.value = if (registered) {
            ActiveSensorMode.ACCELEROMETER
        } else {
            ActiveSensorMode.UNAVAILABLE
        }
    }

    private fun registerHardwareStepSensor() {
        val counter = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        if (counter != null) {
            isListenerRegistered = try {
                sensorManager.registerListener(
                    this,
                    counter,
                    SensorManager.SENSOR_DELAY_NORMAL
                )
            } catch (_: SecurityException) {
                false
            }
            _sensorMode.value = if (isListenerRegistered) {
                ActiveSensorMode.STEP_COUNTER
            } else {
                ActiveSensorMode.UNAVAILABLE
            }
            return
        }

        val detector = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
        if (detector != null) {
            isListenerRegistered = try {
                sensorManager.registerListener(
                    this,
                    detector,
                    SensorManager.SENSOR_DELAY_NORMAL
                )
            } catch (_: SecurityException) {
                false
            }
            _sensorMode.value = if (isListenerRegistered) {
                ActiveSensorMode.STEP_DETECTOR
            } else {
                ActiveSensorMode.UNAVAILABLE
            }
            return
        }

        // If hardware counter is absent or disabled, transparently stay honest
        isListenerRegistered = false
        _sensorMode.value = ActiveSensorMode.UNAVAILABLE
    }

    private fun unregisterSensorListener() {
        if (isListenerRegistered) {
            sensorManager.unregisterListener(this)
            isListenerRegistered = false
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || isPaused) return
        val app = application as ShagomerApp

        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
                if (event.values.size < 3) return
                val timestampMs = event.timestamp / 1_000_000L
                val detectedSteps = accelerometerDetector.processSample(
                    ax = event.values[0],
                    ay = event.values[1],
                    az = event.values[2],
                    timestampMs = timestampMs
                )
                if (detectedSteps > 0) {
                    val today = DateUtils.todayEpochDay()
                    serviceScope.launch {
                        app.statsRepository.addSteps(detectedSteps, today)
                    }
                }
            }

            Sensor.TYPE_STEP_COUNTER -> {
                val rawValue = event.values.firstOrNull() ?: return
                serviceScope.launch {
                    handleStepCounterValue(app, rawValue)
                }
            }

            Sensor.TYPE_STEP_DETECTOR -> {
                val detected = event.values.firstOrNull()?.roundToInt() ?: return
                if (detected > 0) {
                    serviceScope.launch {
                        app.statsRepository.addSteps(detected, DateUtils.todayEpochDay())
                    }
                }
            }
        }
    }

    private suspend fun handleStepCounterValue(app: ShagomerApp, rawValue: Float) {
        val today = DateUtils.todayEpochDay()
        val prefs = app.preferencesRepository.getSnapshot()
        if (!prefs.isTrackingEnabled) return

        val lastRaw = prefs.lastSensorRawValue
        val delta = when {
            lastRaw < 0f -> 0
            rawValue < lastRaw -> rawValue.roundToInt().coerceAtLeast(0)
            else -> (rawValue - lastRaw).roundToInt().coerceAtLeast(0)
        }

        if (delta > 0) {
            app.statsRepository.addSteps(delta, today)
        } else if (prefs.lastSensorDateEpochDay != today) {
            app.statsRepository.ensureTodayAndPrune(today)
        }

        app.preferencesRepository.saveSensorBaseline(rawValue, today)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override fun onDestroy() {
        unregisterSensorListener()
        accelerometerDetector.reset()
        _isServiceRunning.value = false
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_desc)
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun notifySafely(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    private fun buildNotification(
        steps: Int,
        prefs: UserPreferences,
        paused: Boolean
    ): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val distanceMeters = FormatUtils.calculateDistanceMeters(steps, prefs.effectiveStepLengthCm)
        val distanceText = FormatUtils.formatDistanceKm(distanceMeters)
        val stepsText = FormatUtils.formatSteps(steps)
        val goalText = FormatUtils.formatSteps(prefs.dailyGoalSteps)
        val progressPercent = ((steps.toFloat() / prefs.dailyGoalSteps.coerceAtLeast(1)) * 100f)
            .roundToInt()
            .coerceAtLeast(0)

        val toggleActionIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, StepCounterService::class.java).apply {
                action = if (paused) ACTION_START else ACTION_PAUSE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (paused) {
            getString(R.string.notif_title_paused)
        } else {
            getString(R.string.notif_title_active, stepsText, distanceText)
        }
        val body = when {
            paused -> getString(R.string.notif_text_paused, stepsText, distanceText)
            prefs.isDailyGoalEnabled -> getString(R.string.notif_text_progress, progressPercent, goalText)
            else -> getString(R.string.notif_text_active_no_goal)
        }
        val actionTitle = if (paused) {
            getString(R.string.notif_action_resume)
        } else {
            getString(R.string.notif_action_pause)
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_steps)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(openAppIntent)
            .setOngoing(!paused)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .addAction(0, actionTitle, toggleActionIntent)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (prefs.isDailyGoalEnabled) {
            builder.setProgress(
                prefs.dailyGoalSteps.coerceAtLeast(1),
                steps.coerceAtMost(prefs.dailyGoalSteps),
                false
            )
        }

        return builder.build()
    }

    companion object {
        private const val CHANNEL_ID = "step_counter_channel"
        private const val NOTIFICATION_ID = 1001

        // 50 Hz (20 ms) sampling for crisp gait detection, with 4s batching for battery efficiency
        private const val ACCEL_SAMPLING_PERIOD_US = 20_000
        private const val ACCEL_MAX_REPORT_LATENCY_US = 4_000_000

        const val ACTION_START = "com.example.action.START_STEP_TRACKING"
        const val ACTION_PAUSE = "com.example.action.PAUSE_STEP_TRACKING"
        const val ACTION_STOP = "com.example.action.STOP_STEP_TRACKING"

        private val _isServiceRunning = MutableStateFlow(false)
        val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

        private val _sensorMode = MutableStateFlow(ActiveSensorMode.IDLE)
        val sensorMode: StateFlow<ActiveSensorMode> = _sensorMode.asStateFlow()

        fun hasSensorForSource(context: Context, source: CountingSource): Boolean {
            val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return false
            return when (source) {
                CountingSource.ACCELEROMETER -> sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
                CountingSource.HARDWARE_COUNTER ->
                    sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null ||
                        sm.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR) != null
            }
        }

        fun hasHardwareStepSensor(context: Context): Boolean {
            return hasSensorForSource(context, CountingSource.ACCELEROMETER)
        }

        fun hasRequiredRuntimePermission(context: Context, source: CountingSource): Boolean {
            // Android 14+ enforces runtime prerequisite permission for foregroundServiceType="health"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                return hasActivityRecognitionPermission(context)
            }
            // On Android 10–13 (e.g. Vivo V17), raw accelerometer needs no ACTIVITY_RECOGNITION
            return when (source) {
                CountingSource.ACCELEROMETER -> true
                CountingSource.HARDWARE_COUNTER -> hasActivityRecognitionPermission(context)
            }
        }

        fun hasActivityRecognitionPermission(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACTIVITY_RECOGNITION
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        }

        fun hasNotificationPermission(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        }

        fun start(context: Context, source: CountingSource = CountingSource.ACCELEROMETER) {
            if (!hasRequiredRuntimePermission(context, source)) return
            val intent = Intent(context, StepCounterService::class.java).apply {
                action = ACTION_START
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (_: IllegalStateException) {
                // App may be restricted from starting FGS in background on Android 12+
            }
        }

        fun pause(context: Context) {
            if (!_isServiceRunning.value) return
            val intent = Intent(context, StepCounterService::class.java).apply {
                action = ACTION_PAUSE
            }
            context.startService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, StepCounterService::class.java).apply {
                action = ACTION_STOP
            }
            context.stopService(intent)
        }
    }
}
