package com.wearfit.app.timer

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.wearfit.app.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

class RestTimerService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val notifications by lazy { checkNotNull(getSystemService(NotificationManager::class.java)) }
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
        .build()
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val controller = RestTimerController
        val isSkip = intent?.action == SKIP
        if (isSkip) {
            controller.stop(this)
        } else if (intent?.action == ADD) {
            controller.shiftDeadline(30)
        }

        val timer = controller.state.value

        // Always fulfill the startForeground() contract before stopping to prevent ForegroundServiceDidNotStartInTimeException.
        try {
            createChannels()
            if (timer.isRunning) {
                notifications.cancel(DONE_ID)
            }
            startForeground(ONGOING_ID, ongoingNotification(timer))
            controller.markServiceEnteredForeground()
        } catch (e: Exception) {
            Log.w("RestTimer", "Não foi possível exibir o timer em primeiro plano", e)
            controller.markServiceStopped()
            if (timer.isRunning) controller.continueInApp()
            shutdown()
            return START_NOT_STICKY
        }

        if (isSkip || !timer.isRunning) {
            shutdown()
            return START_NOT_STICKY
        }

        acquireWakeLock(timer.endTimeMillis - System.currentTimeMillis())

        controller.runCountdown(scope, notifiedByService = true) { name ->
            try {
                notifyCompletion(name)
            } finally {
                shutdown()
            }
        }
        return START_NOT_STICKY
    }

    private fun acquireWakeLock(remainingMillis: Long) {
        releaseWakeLock()
        try {
            val pm = getSystemService(PowerManager::class.java) ?: return
            val timeoutMs = (remainingMillis + 5_000L).coerceIn(10_000L, MAX_WAKE_LOCK_MS)
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "WearFit:RestTimer").apply {
                setReferenceCounted(false)
                acquire(timeoutMs)
            }
        } catch (e: SecurityException) {
            Log.w("RestTimer", "WakeLock indisponível", e)
        }
    }

    private fun releaseWakeLock() {
        try {
            wakeLock?.let { if (it.isHeld) it.release() }
        } catch (_: Exception) {
            // Ignore already-released wake lock
        } finally {
            wakeLock = null
        }
    }

    private fun createChannels() {
        val ongoing = NotificationChannel(ONGOING, "Descanso", NotificationManager.IMPORTANCE_LOW).apply {
            setSound(null, null)
            enableVibration(false)
        }
        val done = NotificationChannel(DONE, "Fim do descanso", NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION), attributes)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 250, 120, 250)
        }
        notifications.createNotificationChannels(listOf(ongoing, done))
    }

    private fun openAppIntent(): PendingIntent {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            this,
            100,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun action(label: String, command: String, requestCode: Int): Notification.Action {
        val pending = PendingIntent.getService(
            this,
            requestCode,
            Intent(this, RestTimerService::class.java).setAction(command),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Action.Builder(null, label, pending).build()
    }

    private fun ongoingNotification(timer: RestTimerState): Notification {
        val builder = Notification.Builder(this, ONGOING)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Descanso")
            .setContentText(timer.exerciseName.ifBlank { "Próxima série em breve" })
            .setContentIntent(openAppIntent())
            .setOngoing(true)
            .setOnlyAlertOnce(true)

        if (timer.isRunning && timer.endTimeMillis > 0L) {
            builder
                .setWhen(timer.endTimeMillis)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .addAction(action("+30s", ADD, 101))
                .addAction(action("Pular", SKIP, 102))
        }
        return builder.build()
    }

    @Suppress("DEPRECATION")
    private fun notifyCompletion(name: String) {
        var notificationPosted = false
        try {
            if (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
                    this, Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            ) {
                val notification = Notification.Builder(this, DONE)
                    .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                    .setContentTitle("Descanso concluído")
                    .setContentText(name.ifBlank { "Hora da próxima série" })
                    .setContentIntent(openAppIntent())
                    .setAutoCancel(true)
                    .build()
                notifications.notify(DONE_ID, notification)
                notificationPosted = true
            }
        } catch (e: SecurityException) {
            Log.w("RestTimer", "Notificação bloqueada", e)
        }

        // Only vibrate manually if the notification channel couldn't post (avoids duplicate vibration).
        if (!notificationPosted) {
            try {
                val vibrator = if (Build.VERSION.SDK_INT >= 31) {
                    getSystemService(VibratorManager::class.java)?.defaultVibrator
                } else {
                    getSystemService(Vibrator::class.java)
                }
                val effect = VibrationEffect.createWaveform(longArrayOf(0, 250, 120, 250), -1)
                vibrator?.vibrate(effect, attributes)
            } catch (e: SecurityException) {
                Log.w("RestTimer", "Vibração bloqueada", e)
            }
        }
    }

    private fun shutdown() {
        releaseWakeLock()
        RestTimerController.markServiceStopped()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        releaseWakeLock()
        scope.cancel()
        val controller = RestTimerController
        controller.markServiceStopped()
        if (controller.state.value.isRunning) {
            controller.continueInApp()
        }
        super.onDestroy()
    }

    private companion object {
        const val ONGOING = "wearfit_rest_ongoing"
        const val DONE = "wearfit_rest_done"
        const val ONGOING_ID = 3101
        const val DONE_ID = 3102
        const val ADD = "com.wearfit.app.timer.ADD"
        const val SKIP = "com.wearfit.app.timer.SKIP"
        const val MAX_WAKE_LOCK_MS = 15 * 60_000L
    }
}
