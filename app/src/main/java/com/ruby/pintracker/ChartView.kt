package com.ruby.pintracker

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View

/** Biểu đồ % pin trong 24 giờ qua. Xanh lá = đang sạc, cam = đang xả. */
class ChartView(context: Context) : View(context) {
    var samples: List<Sample> = emptyList()
        set(v) { field = v; invalidate() }

    private val d = resources.displayMetrics.density
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 3 * d; strokeCap = Paint.Cap.ROUND }
    private val grid = Paint().apply { color = Color.GRAY; alpha = 80; strokeWidth = d }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.GRAY; textSize = 11 * d }

    override fun onDraw(canvas: Canvas) {
        val left = 36 * d
        val top = 8 * d
        val w = width - left - 8 * d
        val h = height - top - 20 * d
        for (p in 0..100 step 25) {
            val y = top + h * (100 - p) / 100
            canvas.drawLine(left, y, left + w, y, grid)
            canvas.drawText("$p%", 0f, y + 4 * d, text)
        }
        canvas.drawText("24 giờ trước", left, height - 4 * d, text)
        canvas.drawText("Bây giờ", left + w - text.measureText("Bây giờ"), height - 4 * d, text)

        val start = System.currentTimeMillis() - 24 * 3_600_000L
        fun x(t: Long) = left + w * ((t - start) / (24 * 3_600_000f))
        fun y(l: Int) = top + h * (100 - l) / 100
        for (s in samples) {
            line.color = if (s.charging) Color.rgb(67, 160, 71) else Color.rgb(251, 140, 0)
            canvas.drawCircle(x(s.time), y(s.level), 2 * d, line)
        }
        for ((a, b) in samples.zipWithNext()) {
            if (b.time - a.time > 30 * 60_000L) continue // mất dữ liệu thì không nối
            line.color = if (a.charging) Color.rgb(67, 160, 71) else Color.rgb(251, 140, 0)
            canvas.drawLine(x(a.time), y(a.level), x(b.time), y(b.level), line)
        }
    }
}
