package com.ruby.pintracker

import android.content.Context
import java.io.File

/** Lịch sử pin (giữ 24 giờ) và cài đặt. */
object Store {
    private const val KEEP = 24 * 3_600_000L

    private fun file(c: Context) = File(c.filesDir, "history.csv")
    fun prefs(c: Context) = c.getSharedPreferences("pin", Context.MODE_PRIVATE)

    fun load(c: Context): List<Sample> {
        val f = file(c)
        if (!f.exists()) return emptyList()
        val min = System.currentTimeMillis() - KEEP
        return f.readLines().mapNotNull(Logic::decode).filter { it.time >= min }
    }

    fun add(c: Context, s: Sample) {
        val all = load(c) + s
        file(c).writeText(all.joinToString("\n", postfix = "\n", transform = Logic::encode))
    }

    fun clear(c: Context) { file(c).delete() }
}
