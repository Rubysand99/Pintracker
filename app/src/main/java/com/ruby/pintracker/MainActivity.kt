package com.ruby.pintracker

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var level: TextView
    private lateinit var status: TextView
    private lateinit var sub: TextView
    private lateinit var details: TextView
    private lateinit var chart: ChartView
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() { refresh(); handler.postDelayed(this, 2000) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val d = resources.displayMetrics.density
        val pad = (16 * d).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        fun label(size: Float, bold: Boolean = false) = TextView(this).apply {
            textSize = size
            setPadding(0, pad / 4, 0, pad / 4)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }
        // Mỗi nhóm thông tin nằm trong một ô bo góc
        fun card(title: String?): LinearLayout {
            val box = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(pad, pad, pad, pad)
                background = GradientDrawable().apply {
                    setColor(Color.argb(38, 128, 128, 128))
                    cornerRadius = 16 * d
                }
            }
            if (title != null) box.addView(label(18f, true).apply { text = title })
            root.addView(box, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = pad })
            return box
        }

        val top = card(null)
        level = label(72f, true).apply { gravity = Gravity.CENTER }
        status = label(22f, true).apply { gravity = Gravity.CENTER }
        sub = label(16f).apply { gravity = Gravity.CENTER }
        top.addView(level); top.addView(status); top.addView(sub)

        root.addView(Button(this).apply {
            text = "Cái gì đang tốn pin?"
            textSize = 18f
            setOnClickListener { startActivity(Intent(this@MainActivity, UsageActivity::class.java)) }
        }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = pad })

        chart = ChartView(this)
        card("Pin đã thay đổi thế nào").addView(chart, LinearLayout.LayoutParams(-1, (200 * d).toInt()))

        details = label(18f).apply { setLineSpacing(8 * d, 1f) }
        card("Tình trạng máy").addView(details)

        val settings = card("Nhắc sạc pin")
        fun add(v: View) = settings.addView(v, LinearLayout.LayoutParams(-1, -2))

        val prefs = Store.prefs(this)
        val toggle = Switch(this).apply {
            text = "Bật nhắc nhở"
            textSize = 16f
            isChecked = prefs.getBoolean("on", true)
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
        slider("high", "Nhắc rút sạc khi pin lên", 80, 50, 100)
        slider("low", "Nhắc cắm sạc khi pin còn", 20, 5, 50)

        setContentView(ScrollView(this).apply {
            fitsSystemWindows = true
            addView(root)
        })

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
        level.setTextColor(
            when {
                i.level <= 20 -> Color.rgb(229, 57, 53)
                i.level <= 50 -> Color.rgb(251, 140, 0)
                else -> Color.rgb(67, 160, 71)
            }
        )
        // Chỉ ước tính khi lịch sử mới nhất còn khớp trạng thái hiện tại
        val last = history.lastOrNull()?.takeIf { it.charging == i.charging }
        val left = if (last == null) null else Logic.minutesLeft(history)
        val time = left?.let { if (it >= 60) "${it / 60} giờ ${it % 60} phút" else "$it phút" }
        status.text = when {
            i.charging && i.level >= 100 -> "Pin đã đầy"
            i.charging && time != null -> "Còn $time nữa là đầy"
            i.charging -> "Đang sạc"
            time != null -> "Dùng được khoảng $time nữa"
            else -> "Đang tính thời gian còn lại…"
        }
        sub.text = if (i.charging) "Đang cắm sạc" else "Không cắm sạc"
        val heat = when {
            i.temp >= 42 -> "Nóng, nên để máy nghỉ"
            i.temp >= 37 -> "Hơi ấm"
            else -> "Bình thường"
        }
        details.text = "Nhiệt độ: ${Math.round(i.temp)}°C ($heat)\nPin: ${i.health}"
    }
}
