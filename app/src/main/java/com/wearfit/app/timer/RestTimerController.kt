package com.wearfit.app.timer

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class RestTimerState(
    val isRunning: Boolean = false,
    val remainingSeconds: Int = 0,
    val totalSeconds: Int = 90,
    val endTimeMillis: Long = 0L,
    val exerciseName: String = ""
)

data class RestTimerCompletion(
    val tick: Long = 0L,
    val notifiedByService: Boolean = false
)

// UI commands and service callbacks run on the main thread.
object RestTimerController {
    private val current = MutableStateFlow(RestTimerState())
    val state: StateFlow<RestTimerState> = current.asStateFlow()

    private val completions = MutableStateFlow(RestTimerCompletion())
    val completion: StateFlow<RestTimerCompletion> = completions.asStateFlow()

    private val fallback = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var countdown: Job? = null
    private var serviceStartPending: Boolean = false
    private var serviceRunning: Boolean = false

    fun start(context: Context, seconds: Int, exerciseName: String = "") {
        if (seconds <= 0) return stop(context)
        current.value = RestTimerState(
            isRunning = true,
            remainingSeconds = seconds,
            totalSeconds = seconds,
            endTimeMillis = System.currentTimeMillis() + seconds * 1000L,
            exerciseName = exerciseName
        )
        requestService(context)
    }

    fun adjust(context: Context, deltaSeconds: Int) {
        if (!shiftDeadline(deltaSeconds)) return stop(context)
        requestService(context)
    }

    internal fun shiftDeadline(deltaSeconds: Int): Boolean {
        val timer = current.value
        if (!timer.isRunning) return false
        val end = timer.endTimeMillis + deltaSeconds * 1000L
        val remaining = secondsLeft(end - System.currentTimeMillis())
        if (remaining <= 0) return false
        current.value = timer.copy(
            remainingSeconds = remaining,
            totalSeconds = (timer.totalSeconds.toLong() + deltaSeconds)
                .coerceIn(remaining.toLong(), Int.MAX_VALUE.toLong()).toInt(),
            endTimeMillis = end
        )
        return true
    }

    fun stop(context: Context) {
        countdown?.cancel()
        current.value = RestTimerState()
        // Never call stopService() while a startForegroundService() is still pending (prevents Android 14 FGS crash).
        // When pending, onStartCommand() sees !isRunning, calls startForeground() and immediately shuts down cleanly.
        if (serviceRunning && !serviceStartPending) {
            context.stopService(Intent(context, RestTimerService::class.java))
        }
    }

    internal fun markServiceEnteredForeground() {
        serviceStartPending = false
        serviceRunning = true
    }

    internal fun markServiceStopped() {
        serviceStartPending = false
        serviceRunning = false
    }

    private fun requestService(context: Context) {
        // Keep counting in-app until the service enters the foreground.
        continueInApp()
        try {
            serviceStartPending = true
            ContextCompat.startForegroundService(context, Intent(context, RestTimerService::class.java))
        } catch (e: Exception) {
            serviceStartPending = false
            Log.w("RestTimer", "Serviço indisponível, mantendo o timer no aplicativo", e)
        }
    }

    internal fun continueInApp() = runCountdown(fallback, notifiedByService = false) {}

    private fun secondsLeft(millis: Long) =
        ((millis + 999L) / 1000L).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()

    internal fun runCountdown(
        scope: CoroutineScope,
        notifiedByService: Boolean,
        onFinish: (String) -> Unit
    ) {
        countdown?.cancel()
        countdown = scope.launch(Dispatchers.Main.immediate) {
            while (current.value.isRunning) {
                val timer = current.value
                val millis = timer.endTimeMillis - System.currentTimeMillis()
                if (millis <= 0) {
                    current.value = RestTimerState()
                    completions.value = RestTimerCompletion(
                        tick = completions.value.tick + 1L,
                        notifiedByService = notifiedByService
                    )
                    onFinish(timer.exerciseName)
                    break
                }
                current.value = timer.copy(remainingSeconds = secondsLeft(millis))
                delay((millis - 1) % 1000 + 1)
            }
        }
    }
}
