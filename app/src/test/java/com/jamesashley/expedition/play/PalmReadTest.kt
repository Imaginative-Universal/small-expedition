package com.jamesashley.expedition.play

import com.jamesashley.expedition.kit.platform.FakeHand
import com.jamesashley.expedition.kit.platform.FakePose
import com.jamesashley.expedition.kit.platform.HandPose
import com.jamesashley.expedition.kit.platform.Joint
import com.pico.spatial.core.math.Vector3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

/** When a hand is a ledge, on made-up hands. The limits still have to be tuned on real ones. */
class PalmReadTest {
    private val dt = 1f / 72
    private val wrist = Vector3(0f, 0.9f, -0.4f)
    private fun up(curl: Float = 0.03f, roll: Float = PI.toFloat()) = FakePose.open(wrist).also { it.set(curl, 0f); it.roll = roll }

    private inner class Hand(val left: Boolean) {
        val pose = HandPose(left); val palm = PalmRead(); val joints = arrayOfNulls<Vector3>(Joint.N * 2)
        fun show(p: FakePose?, secs: Float = 0.6f, asked: Boolean = false): PalmRead {
            repeat((secs / dt).toInt()) {
                if (p == null) joints.fill(null) else FakeHand.write(p, joints, if (left) 0 else Joint.N, left)
                pose.update(joints, dt); palm.update(pose, dt, asked)
            }
            return palm
        }
    }

    @Test fun test_palm_open_and_up_is_a_ledge_for_either_hand() {
        for (left in listOf(false, true)) {
            val r = Hand(left).show(up())
            assertTrue("left=$left open ${r.open} level ${r.level}", r.on); assertTrue(r.flat > 0.8f); assertTrue(r.normal.y > 0.95f)
            assertTrue("on the skin, over the joints", r.at.y > 0.9f && r.at.y < 0.94f)
        }
    }

    @Test fun test_palm_other_hands_are_not() {
        assertFalse("palm down, reaching", Hand(false).show(up(roll = 0f)).on)
        assertFalse("relaxed, palm up", Hand(false).show(up(0.4f)).on)
        assertFalse("fist", Hand(false).show(up(1f)).on)
        assertFalse("pinching, palm up", Hand(false).show(FakePose.pinch(wrist).also { it.roll = PI.toFloat() }).on)
        assertFalse("a stop hand", Hand(false).show(FakePose.palm(wrist)).on)
        assertFalse("on its side", Hand(false).show(up(roll = PI.toFloat() / 2)).on)
    }

    /** As the headset read real hands on 2026-12-24: the straightest, and one held out under the tent, slightly cupped. */
    @Test fun test_palm_a_real_open_hand_counts() {
        for (c in floatArrayOf(0.10f, 0.19f, 0.23f, 0.27f)) assertTrue("$c", Hand(false).show(up(c)).on)
        // The simulation lets nobody stand on a hand that reads less than its palmFlat: a cupped one held a bit askew must do.
        val r = Hand(false).show(up(0.27f, PI.toFloat() * 0.85f)); assertTrue("cupped and 27 degrees askew: ${r.flat}", r.flat >= com.jamesashley.expedition.sim.Tuning().palmFlat)
        assertFalse("the same, palm down, as every one of 347 readings at rest or at work", Hand(false).show(up(0.19f, 0f)).on)
    }

    @Test fun test_palm_that_does_not_open_flat_is_met_halfway_where_it_is_asked_for() {
        val stiff = up(0.55f); val askew = up(0.2f, PI.toFloat() * 0.75f)
        for (p in listOf(stiff, askew)) {
            val h = Hand(false); assertFalse("nobody asks", h.show(p, 4f).on); assertFalse("not at once", h.show(p, 1.2f, true).on)
            val r = h.show(p, 0.8f, true); assertTrue("held out for two seconds", r.on); assertTrue("they stand on it: ${r.flat}", r.flat >= com.jamesashley.expedition.sim.Tuning().palmFlat)
            assertFalse("a fist ends it", h.show(up(0.95f)).on); assertTrue("known from then on, asked or not", h.show(p).on)
            h.show(null, 31f); assertFalse("away for long: perhaps another player", h.show(p, 1f).on)
        }
    }

    @Test fun test_palm_no_fist_and_no_pinch_is_met_halfway() {
        assertFalse("fist", Hand(false).show(up(0.9f), 6f, true).on); assertFalse("palm down", Hand(false).show(up(0.2f, 0f), 6f, true).on)
        assertFalse("pinch, palm up", Hand(false).show(FakePose.pinch(wrist).also { it.roll = PI.toFloat() }, 6f, true).on)
        assertFalse("on its side", Hand(false).show(up(roll = PI.toFloat() / 2), 6f, true).on)
    }

    @Test fun test_palm_takes_a_moment_and_survives_a_tremble() {
        val h = Hand(false)
        assertFalse("not at once", h.show(up(), 0.08f).on); assertTrue(h.show(up(), 0.4f).on)
        assertTrue("fingers sag", h.show(up(0.19f), 0.6f).on)
        assertTrue("tilted 35 degrees", h.show(up(roll = PI.toFloat() * 0.8f), 0.6f).on)
        assertTrue("and that reads as less level", h.palm.flat < 0.8f)
        assertFalse("closed", h.show(up(0.6f), 0.6f).on)
    }

    @Test fun test_palm_lost_is_bridged_for_a_blink_only() {
        val h = Hand(false); h.show(up())
        assertTrue(h.show(null, 0.1f).on); assertFalse(h.show(null, 0.2f).on)
        h.show(up(), 0.1f); assertFalse("starts anew", h.palm.on)
    }

    @Test fun test_palm_follows_a_moving_hand_closely() {
        val h = Hand(false); val p = up(); h.show(p)
        repeat(72) { p.wrist = Vector3(p.wrist.x + 0.2f * dt, 0.9f, -0.4f); h.show(p, dt * 1.01f) }
        assertEquals("behind by", h.pose.palm.x, h.palm.at.x, 0.008f)
    }
}
