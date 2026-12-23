package com.ruby.pintracker

import org.junit.Assert.assertEquals
import org.junit.Test

class UsageTest {
    private val dump = """Statistics since last charge:
  Estimated power use (mAh):
    Capacity: 5000, Computed drain: 812, actual drain: 750-800
    Global
      screen: 300 apps: 0 duration: 2h 3m 4s
      cpu: 120 apps: 110
    UID u0a123: 55.5 fg: 40 bg: 5 ( screen=30 cpu=25 )
    UID 1000: 12.0 ( cpu=12.0 )
    UID u0a7: 1.5E-4 ( cpu=1.5E-4 )

  All kernel wake locks:"""

    @Test fun parse() {
        val text = Usage.section(dump.lineSequence())
        val r = Usage.parse(text)
        assertEquals(812.0, r.total!!, 0.0)
        assertEquals(listOf("u0a123", "1000", "u0a7"), r.apps.map { it.key })
        assertEquals(listOf("screen", "cpu"), r.parts.map { it.key })
    }

    @Test fun mergesRepeatedRows() {
        val r = Usage.parse("Estimated power use (mAh):\n Capacity: 5000, Computed drain: 812\n cpu: 1203\n cpu: 842\n UID 1000: 12\n UID 1000: 3")
        assertEquals(listOf(Item("cpu", 1203.0)), r.parts)
        assertEquals(listOf(Item("1000", 12.0)), r.apps)
        assertEquals(5000.0, r.capacity!!, 0.0)
    }

    @Test fun uid() {
        assertEquals(10123, Usage.uid("u0a123"))
        assertEquals(1000, Usage.uid("1000"))
    }
}
