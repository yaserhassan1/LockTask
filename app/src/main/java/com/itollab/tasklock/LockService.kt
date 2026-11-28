package com.itollab.tasklock

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import androidx.core.content.ContextCompat

class LockService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var store: Store

    private val tick = object : Runnable {
        override fun run() {
            check()
            handler.postDelayed(this, 3000)
        }
    }

    private val userPresent = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            Notifs.remind(context)
        }
    }

    override fun onCreate() {
        super.onCreate()
        store = Store(this)
        Notifs.ensureChannels(this)
        val n = Notifs.foreground(this)
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
        ContextCompat.registerReceiver(
            this, userPresent, IntentFilter(Intent.ACTION_USER_PRESENT), ContextCompat.RECEIVER_NOT_EXPORTED
        )
        handler.post(tick)
    }

    private fun check() {
        if (System.currentTimeMillis() < LockState.pausedUntil) return
        if (LockLogic.activeLockSlot(store) == null) return
        if (LockActivity.visible) return
        if (!Settings.canDrawOverlays(this)) return
        startActivity(
            Intent(this, LockActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NO_ANIMATION
            )
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        unregisterReceiver(userPresent)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
