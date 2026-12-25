package com.jamesashley.expedition.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SayTest {
    private fun LateLine.run(seconds: Int, hinting: Boolean = true, progress: Any? = "a") = (1..seconds).map { step(1f, hinting, progress) }.last()

    @Test fun lateLine_staysAwayUntilTheHintHasStoodTenSeconds() {
        val late = LateLine()
        assertFalse(late.run(10))
        assertTrue(late.run(1))
    }

    @Test fun lateLine_beginsAnew_onProgressAndWhenTheHintGoes() {
        val late = LateLine()
        assertTrue(late.run(11))
        assertFalse(late.run(1, progress = "b"))
        assertTrue(late.run(10, progress = "b"))
        assertFalse(late.run(1, hinting = false, progress = "b"))
        assertFalse(late.run(9, progress = "b"))
    }

    @Test fun places_countsOneAndSeveral() {
        assertEquals("1 place to climb.", Say.places(1))
        assertEquals("3 places to climb.", Say.places(3))
    }
}
