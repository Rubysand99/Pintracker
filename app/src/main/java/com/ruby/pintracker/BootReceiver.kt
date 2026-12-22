package com.ruby.pintracker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Bật lại theo dõi sau khi khởi động máy hoặc cập nhật app. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val ok = intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        if (ok && Store.prefs(context).getBoolean("on", false)) {
            context.startForegroundService(Intent(context, BatteryService::class.java))
        }
    }
}
