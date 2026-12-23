package com.ruby.pintracker

import android.app.Application
import android.content.Context
import java.io.File

/** Ghi lại lỗi làm văng app để lần mở sau xem được. */
object CrashLog {
    private fun file(c: Context) = File(c.filesDir, "crash.txt")

    fun install(c: Context) {
        val old = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching { file(c).writeText(e.stackTraceToString().take(1500)) }
            old?.uncaughtException(t, e)
        }
    }

    fun take(c: Context): String? {
        val f = file(c)
        if (!f.exists()) return null
        return f.readText().also { f.delete() }
    }
}

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
    }
}
