package com.wearfit.watch

import android.app.Application
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wearfit.protocol.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class WatchUiState(
    val workout: WatchWorkoutState = WatchWorkoutState(),
    val seconds: Long = 0,
    val bpm: Int? = null,
    val disconnected: Boolean = false
)

class WatchWorkoutViewModel(app: Application) : AndroidViewModel(app) {
    private val layer = WatchDataLayerClient(app)
    private val monitor = WatchHeartRateMonitor(app)
    private val state = MutableStateFlow(WatchUiState())
    val ui = state.asStateFlow()

    init {
        viewModelScope.launch {
            layer.states.collect { workout ->
                state.update { it.copy(workout = workout, seconds = remaining(workout.restEndsAtMillis), disconnected = false) }
            }
        }
        viewModelScope.launch {
            var lastEnd = 0L
            ui.map { it.workout.restEndsAtMillis }.distinctUntilChanged().collectLatest { end ->
                if (end == 0L && lastEnd > 0 && System.currentTimeMillis() >= lastEnd) vibrate()
                lastEnd = end
                if (remaining(end) == 0L) {
                    lastEnd = 0
                    return@collectLatest
                }
                // Keep the CPU awake only for a short rest, including while the wrist is lowered.
                val lock = app.getSystemService(PowerManager::class.java)
                    ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "WearFit:Rest")
                lock?.acquire((end - System.currentTimeMillis()).coerceIn(0L, 600_000L) + 1_000)
                try {
                    while (true) {
                        val millis = end - System.currentTimeMillis()
                        if (millis <= 0) break
                        state.update { it.copy(seconds = remaining(end)) }
                        delay((millis - 1) % 1000 + 1)
                    }
                    lastEnd = 0
                    state.update { it.copy(seconds = 0) }
                    vibrate()
                } finally {
                    if (lock?.isHeld == true) lock.release()
                }
            }
        }
    }

    private fun remaining(end: Long) = ((end - System.currentTimeMillis()).coerceAtLeast(0) + 999) / 1000

    @Suppress("DEPRECATION") // VibratorManager requires API 31.
    private fun vibrate() {
        getApplication<Application>().getSystemService(Vibrator::class.java)
            ?.vibrate(VibrationEffect.createOneShot(400, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    suspend fun measure() {
        try {
            monitor.readings.conflate().collect { bpm ->
                state.update { it.copy(bpm = bpm) }
                val workout = ui.value.workout
                if (bpm != null && workout.isActive) layer.send(WatchAction(Action.LIVE_BPM, workout.setId, bpm))
            }
        } finally {
            state.update { it.copy(bpm = null) }
        }
    }

    fun send(action: Action) {
        val message = WatchAction(action, ui.value.workout.setId)
        viewModelScope.launch {
            val sent = layer.send(message)
            state.update { it.copy(disconnected = !sent) }
        }
    }
}
