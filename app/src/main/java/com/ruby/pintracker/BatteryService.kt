package com.ruby.pintracker

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder

/** Chạy nền: ghi lịch sử khi mức pin đổi và báo khi chạm ngưỡng. */
class BatteryService : Service() {
    private var prev: Sample? = null

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = update(i)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("run", "Đang theo dõi", NotificationManager.IMPORTANCE_LOW))
        nm.createNotificationChannel(NotificationChannel("alert", "Cảnh báo pin", NotificationManager.IMPORTANCE_HIGH))
        val n = note("run", "Đang theo dõi pin")
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(1, n)
        prev = Store.load(this).lastOrNull()
        registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_STICKY

    override fun onDestroy() {
        unregisterReceiver(receiver)
        super.onDestroy()
    }

    private fun update(i: Intent) {
        val info = Battery.read(this, i) ?: return
        val now = Sample(System.currentTimeMillis(), info.level, info.charging)
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(1, note("run", "Pin ${info.level}% · ${info.temp}°C"))

        val p = prev
        // Ghi khi có thay đổi, hoặc mỗi 10 phút
        if (p != null && p.level == now.level && p.charging == now.charging && now.time - p.time < 600_000) return
        Store.add(this, now)
        prev = now
        val prefs = Store.prefs(this)
        when (Logic.alert(p, now, prefs.getInt("high", 80), prefs.getInt("low", 20))) {
            Alert.HIGH -> nm.notify(2, note("alert", "Pin ${now.level}% rồi, rút sạc đi"))
            Alert.LOW -> nm.notify(2, note("alert", "Pin còn ${now.level}%, cắm sạc đi"))
            Alert.NONE -> {}
        }
    }

    private fun note(channel: String, text: String): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, channel)
            .setSmallIcon(R.drawable.ic_battery)
            .setContentTitle(text)
            .setContentIntent(open)
            .setOnlyAlertOnce(channel == "run")
            .build()
    }
}
