package com.jamesashley.expedition.kit

import com.jamesashley.expedition.kit.platform.Hands
import com.jamesashley.expedition.kit.platform.PinchReader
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

    // ---- one hand through time, at 82 frames a second as the headset gives it

    private val dt = 1f / 82
    /** Tips [mm] apart for [secs]; what the last frame read. */
    private fun PinchReader.hold(mm: Float, secs: Float): Hands.Pinch? { var p: Hands.Pinch? = null; repeat((secs / dt).toInt().coerceAtLeast(1)) { p = read(dt, at(mm), thumb, palm) }; return p }

    @Test fun test_reader_one_noisy_frame_does_not_let_go() {
        val r = PinchReader(); r.hold(60f, 0.3f); assertTrue(r.hold(15f, 0.2f)!!.closed)
        assertTrue("one frame at 4 cm", r.hold(40f, dt)!!.closed); assertTrue(r.hold(15f, 0.1f)!!.closed)
        assertFalse("4 cm for a tenth of a second is open", r.hold(40f, 0.1f)!!.closed)
    }

    @Test fun test_reader_wide_open_lets_go_at_once() { val r = PinchReader(); r.hold(15f, 0.2f); assertFalse(r.hold(60f, dt)!!.closed) }

    @Test fun test_reader_tips_that_stop_short_are_almost_a_pinch() {
        val r = PinchReader(); assertFalse(r.hold(60f, 0.3f)!!.almost)
        assertFalse("just come", r.hold(27f, 0.1f)!!.almost)
        val p = r.hold(27f, 0.3f)!!; assertTrue(p.almost); assertFalse("for everybody else it is open", p.closed)
        assertFalse("really closed is not almost", r.hold(15f, 0.2f)!!.almost)
    }

    @Test fun test_reader_a_fist_at_rest_is_not_almost_a_pinch() { val r = PinchReader(); assertFalse(r.hold(28f, 5f)!!.almost) }

    @Test fun test_reader_a_short_loss_reads_as_lost_and_goes_on_closed() {
        val r = PinchReader(); r.hold(15f, 0.2f)
        repeat(20) { assertTrue(r.read(dt, null, null, null) == null) }
        assertTrue("back half closed after a quarter of a second", r.hold(30f, dt)!!.closed)
    }
}
