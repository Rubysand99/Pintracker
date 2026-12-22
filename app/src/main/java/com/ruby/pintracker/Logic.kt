package com.ruby.pintracker

/** Phần tính toán thuần Kotlin, test được trên máy tính. */
data class Sample(val time: Long, val level: Int, val charging: Boolean)

enum class Alert { NONE, HIGH, LOW }

object Logic {
    fun encode(s: Sample) = "${s.time},${s.level},${if (s.charging) 1 else 0}"

    fun decode(line: String): Sample? {
        val p = line.split(",")
        if (p.size != 3) return null
        val time = p[0].toLongOrNull() ?: return null
        val level = p[1].toIntOrNull()?.takeIf { it in 0..100 } ?: return null
        return Sample(time, level, p[2] == "1")
    }

    /** Chỉ báo đúng lúc pin vừa chạm ngưỡng, không lặp lại liên tục. */
    fun alert(prev: Sample?, now: Sample, high: Int, low: Int): Alert = when {
        now.charging && now.level >= high &&
            (prev == null || !prev.charging || prev.level < high) -> Alert.HIGH
        !now.charging && now.level <= low &&
            (prev == null || prev.charging || prev.level > low) -> Alert.LOW
        else -> Alert.NONE
    }

    /** Tốc độ %/giờ của đợt sạc hoặc xả hiện tại; null nếu chưa đủ dữ liệu. */
    fun ratePerHour(samples: List<Sample>): Double? {
        val last = samples.lastOrNull() ?: return null
        var first: Sample = last
        for (i in samples.size - 2 downTo 0) {
            val s = samples[i]
            // Đổi trạng thái sạc hoặc mất dữ liệu quá 30 phút thì dừng
            if (s.charging != last.charging || first.time - s.time > 30 * 60_000L) break
            first = s
        }
        val ms = last.time - first.time
        val diff = last.level - first.level
        if (ms < 5 * 60_000L || diff == 0) return null
        return diff * 3_600_000.0 / ms
    }

    /** Số phút còn lại tới khi đầy (đang sạc) hoặc hết (đang xả). */
    fun minutesLeft(samples: List<Sample>): Int? {
        val last = samples.lastOrNull() ?: return null
        val rate = ratePerHour(samples) ?: return null
        if (last.charging != (rate > 0)) return null
        val remain = if (last.charging) 100 - last.level else last.level
        return (remain / kotlin.math.abs(rate) * 60).toInt()
    }
}
