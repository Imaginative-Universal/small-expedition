package com.jamesashley.expedition.kit

import com.jamesashley.expedition.kit.platform.TipPinch
import com.pico.spatial.core.math.Vector3
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The pinch from the fingertips: the owner's first play (2026-12-24) saw no hand at all through the SDK's own. */
class TipPinchTest {
    private fun at(mm: Float) = Vector3(mm / 1000f, 0f, 0f)
    private val thumb = at(0f)
    private val palm = Vector3(0f, -0.09f, 0f)

    @Test fun test_pinch_closes_near_and_opens_later() {
        val p = TipPinch()
        p.read(at(30f), thumb, palm); assertFalse("3 cm apart is open", p.closed)
        assertTrue("2 cm closes, firmly", p.read(at(20f), thumb, palm)); assertTrue(p.closed)
        assertFalse("3 cm: still closed, on its way open", p.read(at(30f), thumb, palm)); assertTrue(p.closed)
        p.read(at(36f), thumb, palm); assertFalse(p.closed)
    }

    @Test fun test_pinch_a_fist_does_not_close_it() {
        val p = TipPinch()
        p.read(at(15f), thumb, Vector3(0f, -0.04f, 0f)); assertFalse(p.closed)
    }

    @Test fun test_pinch_without_a_palm_still_works() { val p = TipPinch(); p.read(at(15f), thumb, null); assertTrue(p.closed) }

    /** A short dropout is the reader's to bridge: a hand back half closed reads as it was. */
    @Test fun test_pinch_goes_on_from_what_it_was() { val p = TipPinch(); p.read(at(30f), thumb, palm, true); assertTrue(p.closed) }
}
