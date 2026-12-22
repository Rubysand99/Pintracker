package com.ruby.pintracker

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager

data class Info(
    val level: Int, val charging: Boolean, val plug: String, val temp: Double,
    val volt: Double, val currentMa: Int?, val health: String, val tech: String
)

object Battery {
    fun read(c: Context, sticky: Intent? = null): Info? {
        val i = sticky ?: c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        if (level < 0 || scale <= 0) return null
        val plugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val bm = c.getSystemService(BatteryManager::class.java)
        val raw = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        // Chuẩn là µA nhưng một số máy (có Samsung) trả về mA
        val ma = if (raw == Int.MIN_VALUE || raw == 0) null
            else kotlin.math.abs(if (kotlin.math.abs(raw) > 20_000) raw / 1000 else raw)
        return Info(
            level = level * 100 / scale,
            charging = plugged != 0,
            plug = when (plugged) {
                BatteryManager.BATTERY_PLUGGED_AC -> "Củ sạc"
                BatteryManager.BATTERY_PLUGGED_USB -> "USB"
                BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Không dây"
                0 -> "Không cắm"
                else -> "Khác"
            },
            temp = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10.0,
            volt = i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) / 1000.0,
            currentMa = ma,
            health = when (i.getIntExtra(BatteryManager.EXTRA_HEALTH, 0)) {
                BatteryManager.BATTERY_HEALTH_GOOD -> "Tốt"
                BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Quá nóng"
                BatteryManager.BATTERY_HEALTH_DEAD -> "Hỏng"
                BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Quá áp"
                BatteryManager.BATTERY_HEALTH_COLD -> "Quá lạnh"
                else -> "Không rõ"
            },
            tech = i.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY) ?: "Không rõ"
        )
    }
}
