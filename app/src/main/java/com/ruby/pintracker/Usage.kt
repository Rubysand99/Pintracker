package com.ruby.pintracker

/** Đọc phần "Estimated power use" của `dumpsys batterystats`. */
data class Item(val key: String, val mah: Double)

data class Report(val total: Double?, val apps: List<Item>, val parts: List<Item>, val capacity: Double?)

object Usage {
    private const val NUM = """(\d+(?:\.\d+)?(?:E-?\d+)?)"""
    private val uidLine = Regex("""^\s*uid (\w+):\s*$NUM.*""", RegexOption.IGNORE_CASE)
    private val partLine = Regex("""^\s*([A-Za-z_][A-Za-z_ ]*):\s*$NUM.*""")
    private val drain = Regex("""Computed drain:\s*$NUM""", RegexOption.IGNORE_CASE)

    /** Lấy riêng đoạn thống kê để không gửi cả bản dump rất dài. */
    fun section(lines: Sequence<String>): String = lines
        .dropWhile { !it.trim().startsWith("Estimated power use") }
        .withIndex()
        .takeWhile { it.index == 0 || it.value.isNotBlank() }
        .joinToString("\n") { it.value }

    private val capacity = Regex("""Capacity:\s*$NUM""", RegexOption.IGNORE_CASE)

    // Android in thêm các bảng con (bật/tắt màn hình...) nên một mục lặp nhiều lần.
    // Số lớn nhất là tổng, các số còn lại chỉ là một phần của nó.
    private fun merge(items: List<Item>) = items.groupBy { it.key }
        .map { (key, same) -> Item(key, same.maxOf { it.mah }) }
        .sortedByDescending { it.mah }

    fun percent(mah: Double, capacity: Double) = mah * 100 / capacity

    fun parse(text: String): Report {
        var size: Double? = null
        var total: Double? = null
        val apps = mutableListOf<Item>()
        val parts = mutableListOf<Item>()
        for (line in text.lines().drop(1)) {
            if (size == null) size = capacity.find(line)?.groupValues?.get(1)?.toDouble()?.takeIf { it > 0 }
            val d = drain.find(line)
            if (d != null) {
                if (total == null) total = d.groupValues[1].toDouble()
                continue
            }
            val u = uidLine.find(line)
            if (u != null) {
                apps += Item(u.groupValues[1], u.groupValues[2].toDouble())
                continue
            }
            val p = partLine.find(line) ?: continue
            val name = p.groupValues[1].trim().lowercase()
            if (name != "capacity") parts += Item(name, p.groupValues[2].toDouble())
        }
        return Report(total, merge(apps), merge(parts), size)
    }

    /** "u0a123" -> 10123, "1000" -> 1000 */
    fun uid(key: String): Int? {
        key.toIntOrNull()?.let { return it }
        val m = Regex("""u(\d+)a(\d+)""").matchEntire(key) ?: return null
        return m.groupValues[1].toInt() * 100_000 + 10_000 + m.groupValues[2].toInt()
    }

    fun partName(key: String) = when (key) {
        "screen" -> "Màn hình"
        "cpu" -> "Bộ xử lý (CPU)"
        "wifi" -> "Wi-Fi"
        "mobile_radio", "cell standby", "mobile radio" -> "Sóng di động"
        "bluetooth" -> "Bluetooth"
        "gnss", "gps" -> "Định vị (GPS)"
        "camera" -> "Camera"
        "audio" -> "Âm thanh"
        "video" -> "Video"
        "flashlight" -> "Đèn pin"
        "sensors" -> "Cảm biến"
        "wakelock" -> "Giữ máy thức"
        "idle" -> "Máy nằm chờ"
        "ambient_display", "ambient display" -> "Màn hình luôn bật"
        "phone" -> "Cuộc gọi"
        else -> key
    }
}
