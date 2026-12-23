package com.ruby.pintracker

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Biểu đồ % pin, tính từ lần ghi đầu tiên (tối đa 24 giờ). Xanh = đang sạc, cam = đang dùng. */
class ChartView(context: Context) : View(context) {
    var samples: List<Sample> = emptyList()
        set(v) { field = v; invalidate() }

    private val d = resources.displayMetrics.density
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 4 * d; strokeCap = Paint.Cap.ROUND }
    private val grid = Paint().apply { color = Color.GRAY; alpha = 80; strokeWidth = d }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.GRAY; textSize = 13 * d }

    private fun colorOf(s: Sample) = if (s.charging) Color.rgb(67, 160, 71) else Color.rgb(251, 140, 0)

    override fun onDraw(canvas: Canvas) {
        val left = 44 * d
        val top = 8 * d
        val w = width - left - 8 * d
        val h = height - top - 44 * d
        for (p in 0..100 step 50) {
            val y = top + h * (100 - p) / 100
            canvas.drawLine(left, y, left + w, y, grid)
            canvas.drawText("$p%", 0f, y + 4 * d, text)
        }

        val now = System.currentTimeMillis()
        // Trục ngang bắt đầu từ lần ghi đầu, ít nhất 1 giờ để đường không bị dồn một góc
        val start = minOf(samples.firstOrNull()?.time ?: now, now - 3_600_000L)
        val clock = SimpleDateFormat("HH:mm", Locale.getDefault())
        val yText = top + h + 18 * d
        canvas.drawText(clock.format(Date(start)), left, yText, text)
        canvas.drawText("Bây giờ", left + w - text.measureText("Bây giờ"), yText, text)

        line.color = Color.rgb(251, 140, 0)
        canvas.drawText("● Đang dùng", left, height - 4 * d, line.apply { textSize = 13 * d })
        line.color = Color.rgb(67, 160, 71)
        canvas.drawText("● Đang sạc", left + 120 * d, height - 4 * d, line)

        fun x(t: Long) = left + w * ((t - start).toFloat() / (now - start))
        fun y(l: Int) = top + h * (100 - l) / 100
        for (s in samples) {
            line.color = colorOf(s)
            canvas.drawCircle(x(s.time), y(s.level), 2 * d, line)
        }
        for ((a, b) in samples.zipWithNext()) {
            if (b.time - a.time > 30 * 60_000L) continue // mất dữ liệu thì không nối
            line.color = colorOf(a)
            canvas.drawLine(x(a.time), y(a.level), x(b.time), y(b.level), line)
        }
    }
}
