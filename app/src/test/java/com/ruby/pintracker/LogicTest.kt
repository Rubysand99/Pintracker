package com.ruby.pintracker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LogicTest {
    private fun s(min: Int, level: Int, charging: Boolean) = Sample(min * 60_000L, level, charging)

    @Test fun encodeDecode() {
        assertEquals(s(1, 50, true), Logic.decode(Logic.encode(s(1, 50, true))))
        assertNull(Logic.decode("hong"))
        assertNull(Logic.decode("1,200,0"))
    }

    @Test fun alertOnlyOnce() {
        assertEquals(Alert.HIGH, Logic.alert(s(0, 79, true), s(1, 80, true), 80, 20))
        assertEquals(Alert.NONE, Logic.alert(s(1, 80, true), s(2, 81, true), 80, 20))
        assertEquals(Alert.LOW, Logic.alert(s(0, 21, false), s(1, 20, false), 80, 20))
        assertEquals(Alert.NONE, Logic.alert(s(1, 20, false), s(2, 19, false), 80, 20))
    }

    @Test fun estimate() {
        assertEquals(120, Logic.minutesLeft(listOf(s(0, 50, false), s(15, 45, false), s(30, 40, false))))
    }

    @Test fun noEstimateWithoutData() {
        assertNull(Logic.minutesLeft(listOf(s(0, 50, false))))
    }
}
