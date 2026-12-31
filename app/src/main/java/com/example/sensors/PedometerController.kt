package com.example.sensors

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PedometerSessionState(
    val isTracking: Boolean = false,
    val isPaused: Boolean = false,
    val sensorAvailable: Boolean = true,
    val sessionSteps: Long = 0L,
    val elapsedSeconds: Long = 0L,
    val errorMessage: String? = null,
) {
    val estimatedMeters: Long
        get() = (sessionSteps * METERS_PER_STEP).toLong()

    companion object {
        const val METERS_PER_STEP = 0.76
    }
}

class PedometerController(
    context: Context,
    private val scope: CoroutineScope,
) : SensorEventListener {

    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(SensorManager::class.java)
    private val stepSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)

    private val _state = MutableStateFlow(
        PedometerSessionState(sensorAvailable = stepSensor != null)
    )
    val state: StateFlow<PedometerSessionState> = PedometerServiceState.state

    private var timerJob: Job? = null
    private var baselineSteps: Float? = null
    private var accumulatedStepsBeforePause: Long = 0L

    init {
        PedometerServiceState.update { it.copy(sensorAvailable = stepSensor != null) }
    }

    fun hasActivityPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.ACTIVITY_RECOGNITION,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun start(remainingGoalMeters: Long = Long.MAX_VALUE) {
        if (!hasActivityPermission()) {
            PedometerServiceState.update {
                it.copy(errorMessage = "Physical activity permission is needed for live pedometer steps. You can log steps/km manually below.")
            }
            return
        }
        if (stepSensor == null || sensorManager == null) {
            PedometerServiceState.update {
                it.copy(
                    sensorAvailable = false,
                    errorMessage = "No hardware pedometer sensor detected on this device. Use manual step controls below.",
                )
            }
            return
        }
        if (PedometerServiceState.state.value.isTracking && !PedometerServiceState.state.value.isPaused) return

        PedometerTrackingService.sendAction(
            context = appContext,
            action = PedometerTrackingService.ACTION_START,
            remainingGoalMeters = remainingGoalMeters,
        )
    }

    fun pause() {
        if (!PedometerServiceState.state.value.isTracking || PedometerServiceState.state.value.isPaused) return
        PedometerTrackingService.sendAction(appContext, PedometerTrackingService.ACTION_PAUSE)
    }

    fun resume() {
        if (!PedometerServiceState.state.value.isTracking || !PedometerServiceState.state.value.isPaused) return
        PedometerTrackingService.sendAction(appContext, PedometerTrackingService.ACTION_RESUME)
    }

    fun stopListeningOnly() {
        sensorManager?.unregisterListener(this)
        timerJob?.cancel()
        timerJob = null
    }

    fun finishAndConsume(): Pair<Long, Long> {
        val current = PedometerServiceState.state.value
        val steps = current.sessionSteps.coerceAtLeast(0L)
        val meters = current.estimatedMeters.coerceAtLeast(0L)
        PedometerTrackingService.sendAction(appContext, PedometerTrackingService.ACTION_STOP)
        reset()
        return steps to meters
    }

    fun reset() {
        sensorManager?.unregisterListener(this)
        timerJob?.cancel()
        timerJob = null
        baselineSteps = null
        accumulatedStepsBeforePause = 0L
        PedometerServiceState.reset(sensorAvailable = stepSensor != null)
        _state.value = PedometerSessionState(sensorAvailable = stepSensor != null)
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_STEP_COUNTER -> {
                val total = event.values.firstOrNull() ?: return
                val base = baselineSteps
                if (base == null) {
                    baselineSteps = total
                } else {
                    val delta = (total - base).toLong().coerceAtLeast(0L)
                    _state.update {
                        it.copy(sessionSteps = accumulatedStepsBeforePause + delta)
                    }
                }
            }
            Sensor.TYPE_STEP_DETECTOR -> {
                val detected = event.values.firstOrNull()?.toLong() ?: 0L
                if (detected > 0L) {
                    _state.update { it.copy(sessionSteps = it.sessionSteps + detected) }
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (isActive) {
                delay(1000L)
                _state.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1L) }
            }
        }
    }
}
