package com.ruby.pintracker

import kotlin.system.exitProcess

/** Chạy trong tiến trình của Shizuku nên được phép đọc thống kê pin. */
class ShellService : IShell.Stub() {
    override fun destroy() {
        exitProcess(0)
    }

    // Đọc từng dòng: bản dump đầy đủ có thể rất lớn, giữ hết trong bộ nhớ sẽ làm văng
    override fun batteryStats(): String = try {
        val p = ProcessBuilder("dumpsys", "batterystats", "--charged").redirectErrorStream(true).start()
        try {
            val head = mutableListOf<String>()
            val found = p.inputStream.bufferedReader().useLines { lines ->
                Usage.section(lines.onEach { if (head.size < 20) head += it.take(200) })
            }
            // Giới hạn để không vượt dung lượng gửi giữa hai tiến trình
            found.ifEmpty { head.joinToString("\n") }.take(200_000)
        } finally {
            p.destroy()
        }
    } catch (e: Throwable) {
        "Lỗi khi đọc: $e"
    }
}
