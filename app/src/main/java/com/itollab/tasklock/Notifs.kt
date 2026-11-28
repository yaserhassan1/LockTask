package com.itollab.tasklock

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

object Notifs {
    private const val CH_SERVICE = "service"
    private const val CH_REMIND = "remind"

    fun ensureChannels(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_SERVICE, "الخدمة الخلفية", NotificationManager.IMPORTANCE_MIN)
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_REMIND, "تذكير بالمهام", NotificationManager.IMPORTANCE_HIGH)
        )
    }

    fun foreground(c: Context): Notification =
        NotificationCompat.Builder(c, CH_SERVICE)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle("قفل المهام يعمل")
            .setOngoing(true)
            .build()

    @SuppressLint("MissingPermission")
    fun remind(c: Context) {
        val pending = LockLogic.pendingStarted(Store(c))
        if (pending.isEmpty()) return
        val pi = PendingIntent.getActivity(
            c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val text = pending.take(3).joinToString("، ") { it.title } + if (pending.size > 3) "…" else ""
        val n = NotificationCompat.Builder(c, CH_REMIND)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle("باقي عليك ${pending.size} مهام ما خلصتها")
            .setContentText(text)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(c).notify(2, n)
    }
}
