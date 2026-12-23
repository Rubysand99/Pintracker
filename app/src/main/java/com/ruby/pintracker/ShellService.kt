package com.ruby.pintracker

import kotlin.system.exitProcess

/** Chạy trong tiến trình của Shizuku nên được phép đọc thống kê pin. */
class ShellService : IShell.Stub() {
    override fun destroy() {
        exitProcess(0)
    }

    override fun batteryStats(): String {
        val p = ProcessBuilder("dumpsys", "batterystats", "--charged").redirectErrorStream(true).start()
        return p.inputStream.bufferedReader().useLines { lines ->
            val all = lines.toList()
            Usage.section(all.asSequence()).ifEmpty { all.take(20).joinToString("\n") }
        }
    }
}
