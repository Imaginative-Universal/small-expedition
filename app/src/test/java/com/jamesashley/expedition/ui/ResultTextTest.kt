package com.jamesashley.expedition.ui

import com.jamesashley.expedition.sim.Result
import org.junit.Assert.assertEquals
import org.junit.Test

class ResultTextTest {
    private fun result(flag: Int, count: Int, dusk: Boolean = false, ropeLeft: Float = 0.16f, seconds: Float = 114f) =
        Result(flag, BooleanArray(6) { it < count }, ropeLeft, seconds, dusk)

    private fun heading(flag: Int, count: Int, dusk: Boolean = false) = resultText(result(flag, count, dusk)).heading

    @Test fun allSixAtFlagThree_namesTheSummit() = assertEquals("ALL SIX ON THE SUMMIT", heading(3, 6))

    @Test fun duskAtFlagTwo_usesNumberWords() = assertEquals("DUSK · FOUR REACHED FLAG 2", heading(2, 4, dusk = true))

    @Test fun someAtFlagThree_namesTheSummit() = assertEquals("DUSK · THREE ON THE SUMMIT", heading(3, 3, dusk = true))

    @Test fun oneClimber_isSingularWording() {
        assertEquals("DUSK · ONE REACHED FLAG 1", heading(1, 1, dusk = true))
        assertEquals("DUSK · ONE ON THE SUMMIT", heading(3, 1, dusk = true))
    }

    @Test fun allSixAtALowerFlag_saysAll() = assertEquals("DUSK · ALL SIX REACHED FLAG 2", heading(2, 6, dusk = true))

    @Test fun nobodyThere_saysNoOne() = assertEquals("DUSK · NO ONE REACHED FLAG 2", heading(2, 0, dusk = true))

    @Test fun noFlag_saysSo() = assertEquals("DUSK · NO FLAG REACHED", heading(0, 0, dusk = true))

    @Test fun detail_showsMetresAndMinutes() =
        assertEquals("Rope left 0.16 m · 1:54", resultText(result(3, 6)).detail)

    @Test fun detail_padsSecondsAndNeverShowsNegativeRope() =
        assertEquals("Rope left 0.00 m · 2:05", resultText(result(3, 6, ropeLeft = -0.0001f, seconds = 125.9f)).detail)
}
