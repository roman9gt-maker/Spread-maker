package com.roman.arbiwatch

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Держит процесс живым, пока идёт симуляция. */
class MonitorService : Service() {
    private var scope: CoroutineScope? = null
    private var wake: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        Engine.ensureStarted(this)

        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Симуляция", NotificationManager.IMPORTANCE_LOW)
        )
        val n = notification("Симуляция запущена")
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, n)
        }

        if (wake == null) {
            val pm = getSystemService(POWER_SERVICE) as PowerManager
            val lock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "arbiwatch:sim")
            lock.setReferenceCounted(false)
            lock.acquire(12 * 60 * 60 * 1000L)
            wake = lock
        }

        Engine.simRunning.value = true

        if (scope == null) {
            val sc = CoroutineScope(SupervisorJob() + Dispatchers.Main)
            scope = sc
            sc.launch {
                Journal.trades.collect {
                    nm.notify(NOTIF_ID, notification(Journal.todaySummary()))
                }
            }
        }
        return START_STICKY
    }

    private fun notification(text: String): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = Intent(this, MonitorService::class.java)
        stopIntent.action = ACTION_STOP
        val stop = PendingIntent.getService(this, 1, stopIntent, PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("ArbiWatch: симуляция")
            .setContentText(text)
            .setContentIntent(open)
            .addAction(0, "Стоп", stop)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    override fun onDestroy() {
        Engine.simRunning.value = false
        Journal.flush()
        scope?.cancel()
        val lock = wake
        if (lock != null && lock.isHeld) lock.release()
        wake = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.roman.arbiwatch.STOP"
        private const val CHANNEL = "sim"
        private const val NOTIF_ID = 7
    }
}
