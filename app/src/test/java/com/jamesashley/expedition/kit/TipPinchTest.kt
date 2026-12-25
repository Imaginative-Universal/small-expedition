package com.jamesashley.expedition.kit

import com.jamesashley.expedition.kit.platform.Hands
import com.jamesashley.expedition.kit.platform.PinchReader
import com.jamesashley.expedition.kit.platform.TipLesson
import com.jamesashley.expedition.kit.platform.TipPinch
import com.pico.spatial.core.math.Vector3
import org.junit.Assert.assertEquals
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

    /** The same at a [thing] that can be pinched, or while the [system] tells of a pinch. */
    private fun PinchReader.at(mm: Float, secs: Float, thing: Boolean = true, system: Boolean = false, palm: Vector3 = this@TipPinchTest.palm): Hands.Pinch? { var p: Hands.Pinch? = null; repeat((secs / dt).toInt().coerceAtLeast(1)) { p = read(dt, at(mm), thumb, palm, thing = thing, system = system) }; return p }

    @Test fun test_reader_tips_that_stop_short_are_a_pinch_at_a_thing_only() {
        val r = PinchReader(); r.at(60f, 0.3f); assertFalse("just come", r.at(27f, 0.1f)!!.closed); assertTrue(r.at(27f, 0.3f)!!.closed)
        val q = PinchReader(); q.at(60f, 0.3f, false); assertFalse("at nothing it is open", q.at(27f, 1f, false)!!.closed)
    }

    @Test fun test_reader_fingers_half_closed_from_the_start_are_no_pinch_at_a_thing() { val r = PinchReader(); assertFalse(r.at(28f, 5f)!!.closed) }

    @Test fun test_lesson_after_one_pinch_that_was_not_heard_the_next_one_is() {
        val r = PinchReader(); r.at(75f, 0.5f); assertFalse("38 mm is too far at first", r.at(38f, 0.4f)!!.closed); r.at(75f, 0.5f)
        assertTrue("learned ${r.lesson.touch}", r.lesson.touch in 0.036f..0.042f); assertTrue(r.at(38f, 0.4f)!!.closed); assertFalse(r.at(75f, 0.2f)!!.closed)
    }

    @Test fun test_lesson_of_an_earlier_launch_counts_from_the_first_pinch() { val r = PinchReader(TipLesson(0.038f)); r.at(75f, 0.5f); assertTrue(r.at(38f, 0.4f)!!.closed) }

    @Test fun test_lesson_never_closes_a_hand_at_rest() {
        for (learned in floatArrayOf(0.010f, 0.030f, 0.046f)) for (mm in 24..60 step 2) {
            val r = PinchReader(TipLesson(learned)); r.at(75f, 0.5f, false)
            assertFalse("taught $learned, sinks to $mm mm at nothing", r.at(mm.toFloat(), 20f, false)!!.closed)
        }
    }

    /** Person 101 of the first rope, 2026-12-24: 43 mm at rest beside a ledge, noise down to 35, and the hand had "learned" to pinch there. */
    @Test fun test_lesson_noise_in_a_resting_hand_beside_a_thing_is_none() {
        fun dip(rest: Float, low: Float, frames: Int = 12) = TipLesson().also { l -> repeat(144) { l.see(dt, rest, rest + 0.007f, true, false, false) }; repeat(frames) { l.see(dt, low, rest + 0.007f, true, false, false) }; repeat(4) { l.see(dt, low + 0.014f, rest + 0.007f, true, false, false) } }.lessons
        assertEquals("8 mm nearer than at rest for a moment", 0, dip(0.043f, 0.035f)); assertEquals("and for as long as a pinch lasts", 1, dip(0.043f, 0.035f, 30)); assertEquals("a pinch the tracker shows at 35 mm", 1, dip(0.060f, 0.035f))
    }

    @Test fun test_lesson_a_fist_learns_nothing_from_the_other_hands_pinch() {
        val r = PinchReader(); val lap = Vector3(0f, -0.04f, 0f)
        r.at(60f, 0.3f, false, palm = lap); r.at(27f, 0.4f, false, true, lap); r.at(60f, 0.3f, false, palm = lap); assertTrue(r.lesson.touch == 0f)
    }

    @Test fun test_reader_a_short_loss_reads_as_lost_and_goes_on_closed() {
        val r = PinchReader(); r.hold(15f, 0.2f)
        repeat(20) { assertTrue(r.read(dt, null, null, null) == null) }
        assertTrue("back half closed after a quarter of a second", r.hold(30f, dt)!!.closed)
    }
}
