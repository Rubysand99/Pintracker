package com.ruby.pintracker

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var level: TextView
    private lateinit var status: TextView
    private lateinit var details: TextView
    private lateinit var chart: ChartView
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() { refresh(); handler.postDelayed(this, 2000) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val d = resources.displayMetrics.density
        val pad = (20 * d).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            fitsSystemWindows = true
        }
        fun add(v: View, height: Int = -2) = root.addView(v, LinearLayout.LayoutParams(-1, height))
        fun label(size: Float) = TextView(this).apply { textSize = size; setPadding(0, pad / 3, 0, pad / 3) }

        level = label(64f).apply { gravity = Gravity.CENTER }
        status = label(16f).apply { gravity = Gravity.CENTER }
        details = label(16f)
        chart = ChartView(this)
        add(level); add(status); add(chart, (220 * d).toInt()); add(details)

        val prefs = Store.prefs(this)
        val toggle = Switch(this).apply {
            text = "Theo dõi nền và cảnh báo"
            textSize = 16f
            isChecked = prefs.getBoolean("on", false)
            setOnCheckedChangeListener { _, on ->
                prefs.edit().putBoolean("on", on).apply()
                val s = Intent(this@MainActivity, BatteryService::class.java)
                if (on) startForegroundService(s) else stopService(s)
            }
        }
        add(toggle)

        fun slider(key: String, title: String, def: Int, min: Int, max: Int) {
            val t = label(16f)
            val bar = SeekBar(this).apply {
                this.max = max - min
                progress = prefs.getInt(key, def) - min
            }
            t.text = "$title: ${bar.progress + min}%"
            bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar, p: Int, user: Boolean) {
                    t.text = "$title: ${p + min}%"
                    prefs.edit().putInt(key, p + min).apply()
                }
                override fun onStartTrackingTouch(s: SeekBar) {}
                override fun onStopTrackingTouch(s: SeekBar) {}
            })
            add(t); add(bar)
        }
        slider("high", "Báo rút sạc khi đạt", 80, 50, 100)
        slider("low", "Báo cắm sạc khi còn", 20, 5, 50)

        setContentView(ScrollView(this).apply { addView(root) })

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)

        if (toggle.isChecked) startForegroundService(Intent(this, BatteryService::class.java))
    }

    override fun onResume() { super.onResume(); handler.post(tick) }
    override fun onPause() { handler.removeCallbacks(tick); super.onPause() }

    private fun refresh() {
        val i = Battery.read(this) ?: return
        val history = Store.load(this)
        chart.samples = history
        level.text = "${i.level}%"
        // Chỉ ước tính khi lịch sử mới nhất còn khớp trạng thái hiện tại
        val last = history.lastOrNull()?.takeIf { it.charging == i.charging }
        val left = if (last == null) null else Logic.minutesLeft(history)
        val state = if (i.charging) "Đang cắm sạc" else "Đang dùng pin"
        status.text = when {
            left == null -> state
            else -> "$state · còn khoảng ${left / 60} giờ ${left % 60} phút ${if (i.charging) "nữa đầy" else "sử dụng"}"
        }
        details.text = listOf(
            "Nhiệt độ: ${i.temp}°C",
            "Điện áp: ${"%.2f".format(i.volt)} V",
            "Dòng điện: ${i.currentMa?.let { "$it mA" } ?: "máy không hỗ trợ"}",
            "Nguồn sạc: ${i.plug}",
            "Tình trạng: ${i.health}",
            "Loại pin: ${i.tech}"
        ).joinToString("\n")
    }
}
