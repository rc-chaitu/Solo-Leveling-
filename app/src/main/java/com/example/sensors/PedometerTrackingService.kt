package com.example.sensors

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
import com.example.data.QuestMath
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Process-wide live state bridge between the health foreground service and the UI ViewModel.
 */
object PedometerServiceState {
    private val _state = MutableStateFlow(PedometerSessionState())
    val state: StateFlow<PedometerSessionState> = _state.asStateFlow()

    fun update(transform: (PedometerSessionState) -> PedometerSessionState) {
        _state.update(transform)
    }

    fun reset(sensorAvailable: Boolean) {
        _state.value = PedometerSessionState(sensorAvailable = sensorAvailable)
    }

    /** Caps accumulated session meters strictly to the remaining daily running quota. */
    fun capMeters(rawMeters: Long, remainingGoalMeters: Long): Long {
        if (remainingGoalMeters <= 0L) return 0L
        return rawMeters.coerceIn(0L, remainingGoalMeters)
    }
}

/**
 * Health foreground service that keeps step counting active when the screen locks.
 * Shows a live notification with steps, estimated distance, elapsed time, and Pause/Resume/Stop controls.
 */
class PedometerTrackingService : Service(), SensorEventListener {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var timerJob: Job? = null
    private var sensorManager: SensorManager? = null
    private var stepSensor: Sensor? = null
    private var baselineSteps: Float? = null
    private var accumulatedStepsBeforePause: Long = 0L
    private var remainingGoalMeters: Long = Long.MAX_VALUE

    override fun onCreate() {
        super.onCreate()
        sensorManager = getSystemService(SensorManager::class.java)
        stepSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val maxGoal = intent.getLongExtra(EXTRA_REMAINING_METERS, Long.MAX_VALUE)
                if (maxGoal > 0L) {
                    remainingGoalMeters = maxGoal
                }
                startTracking()
            }
            ACTION_PAUSE -> pauseTracking()
            ACTION_RESUME -> resumeTracking()
            ACTION_STOP -> stopTracking()
        }
        return START_NOT_STICKY
    }

    private fun hasActivityPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACTIVITY_RECOGNITION,
            ) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    private fun startTracking() {
        if (!hasActivityPermission()) {
            PedometerServiceState.update {
                it.copy(errorMessage = "Physical activity permission is required for background step tracking.")
            }
            stopSelf()
            return
        }
        val sensor = stepSensor
        val manager = sensorManager
        if (sensor == null || manager == null) {
            PedometerServiceState.update {
                it.copy(
                    sensorAvailable = false,
                    errorMessage = "No hardware pedometer sensor detected on this device. Use manual step controls below.",
                )
            }
            stopSelf()
            return
        }
        baselineSteps = null
        accumulatedStepsBeforePause = PedometerServiceState.state.value.sessionSteps
        PedometerServiceState.update {
            it.copy(isTracking = true, isPaused = false, sensorAvailable = true, errorMessage = null)
        }
        val started = startForegroundSafely(buildNotification(PedometerServiceState.state.value))
        if (!started) {
            stopSelf()
            return
        }
        manager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
        startTimer()
    }

    private fun pauseTracking() {
        val current = PedometerServiceState.state.value
        if (!current.isTracking || current.isPaused) return
        sensorManager?.unregisterListener(this)
        timerJob?.cancel()
        timerJob = null
        accumulatedStepsBeforePause = current.sessionSteps
        baselineSteps = null
        PedometerServiceState.update { it.copy(isPaused = true) }
        updateNotification(PedometerServiceState.state.value)
    }

    private fun resumeTracking() {
        val current = PedometerServiceState.state.value
        if (!current.isTracking || !current.isPaused) return
        val sensor = stepSensor ?: return
        val manager = sensorManager ?: return
        if (!hasActivityPermission()) return
        baselineSteps = null
        PedometerServiceState.update { it.copy(isPaused = false, errorMessage = null) }
        manager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
        startTimer()
        updateNotification(PedometerServiceState.state.value)
    }

    private fun stopTracking() {
        sensorManager?.unregisterListener(this)
        timerJob?.cancel()
        timerJob = null
        baselineSteps = null
        PedometerServiceState.update { it.copy(isTracking = false, isPaused = false) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    private fun startForegroundSafely(notification: Notification): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH,
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        } catch (_: SecurityException) {
            PedometerServiceState.update {
                it.copy(
                    isTracking = false,
                    errorMessage = "Grant Activity Recognition permission to keep tracking while locked.",
                )
            }
            false
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        val maxStepsAllowed = QuestMath.metersToSteps(remainingGoalMeters)
        val newSteps = when (event.sensor.type) {
            Sensor.TYPE_STEP_COUNTER -> {
                val total = event.values.firstOrNull() ?: return
                val base = baselineSteps
                if (base == null) {
                    baselineSteps = total
                    return
                }
                val delta = (total - base).toLong().coerceAtLeast(0L)
                (accumulatedStepsBeforePause + delta).coerceAtMost(maxStepsAllowed)
            }
            Sensor.TYPE_STEP_DETECTOR -> {
                val detected = event.values.firstOrNull()?.toLong() ?: 0L
                if (detected <= 0L) return
                (PedometerServiceState.state.value.sessionSteps + detected).coerceAtMost(maxStepsAllowed)
            }
            else -> return
        }
        PedometerServiceState.update { it.copy(sessionSteps = newSteps) }
        val updated = PedometerServiceState.state.value
        updateNotification(updated)

        if (updated.estimatedMeters >= remainingGoalMeters) {
            stopTracking()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            while (isActive) {
                delay(1000L)
                PedometerServiceState.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1L) }
                updateNotification(PedometerServiceState.state.value)
            }
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Live Step Tracker",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Displays live step count and elapsed time while running."
            }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(session: PedometerSessionState) {
        getSystemService(NotificationManager::class.java)?.notify(
            NOTIFICATION_ID,
            buildNotification(session),
        )
    }

    private fun buildNotification(session: PedometerSessionState): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val toggleAction = if (session.isPaused) ACTION_RESUME else ACTION_PAUSE
        val toggleLabel = if (session.isPaused) "Resume" else "Pause"
        val toggleIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, PedometerTrackingService::class.java).apply { action = toggleAction },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, PedometerTrackingService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val km = QuestMath.formatMetersAsKm(session.estimatedMeters)
        val clock = QuestMath.formatCountdown(session.elapsedSeconds * 1000L)
        val statusPrefix = if (session.isPaused) "Paused · " else ""

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle("System Quest · Running Tracker")
            .setContentText("$statusPrefix${session.sessionSteps} steps · $km · $clock")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(0, toggleLabel, toggleIntent)
            .addAction(0, "Stop", stopIntent)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .build()
    }

    override fun onDestroy() {
        sensorManager?.unregisterListener(this)
        timerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID = "pedometer_tracking_channel"
        const val NOTIFICATION_ID = 4102
        const val ACTION_START = "com.example.sensors.ACTION_START"
        const val ACTION_PAUSE = "com.example.sensors.ACTION_PAUSE"
        const val ACTION_RESUME = "com.example.sensors.ACTION_RESUME"
        const val ACTION_STOP = "com.example.sensors.ACTION_STOP"
        const val EXTRA_REMAINING_METERS = "extra_remaining_meters"

        fun sendAction(
            context: Context,
            action: String,
            remainingGoalMeters: Long = Long.MAX_VALUE,
        ) {
            val intent = Intent(context, PedometerTrackingService::class.java).apply {
                this.action = action
                if (action == ACTION_START) {
                    putExtra(EXTRA_REMAINING_METERS, remainingGoalMeters)
                }
            }
            if (action == ACTION_START) {
                ContextCompat.startForegroundService(context, intent)
            } else {
                runCatching { context.startService(intent) }
            }
        }
    }
}
