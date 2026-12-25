package com.jamesashley.expedition.kit

import com.jamesashley.expedition.kit.platform.FakeHand
import com.jamesashley.expedition.kit.platform.FakePose
import com.jamesashley.expedition.kit.platform.HandPose
import com.jamesashley.expedition.kit.platform.Joint
import com.jamesashley.expedition.kit.platform.Still
import com.jamesashley.expedition.kit.platform.SystemPinch
import com.jamesashley.expedition.kit.platform.TipPinch
import com.pico.spatial.core.math.Vector3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The system's look-and-pinch as one state, the hand told again and again, and the fake hand through the real pinch. */
class InputTest {
    /** The runtime calls a fingertip in a ball a pinch (Poke): with hands seen it is none, nor are its drag and its tap; a real one right after it is. */
    @Test fun test_pinch_a_fingertip_that_touches_is_none() {
        val s = SystemPinch(); assertFalse(s.pointer("ring", true, true)); assertFalse(s.press("ring", "drag")); s.frame(dt); assertFalse(s.down)
        assertTrue("fingers that close there", s.pointer("ring", false, true)); s.frame(dt); assertTrue(s.down); s.lift(); s.frame(dt); assertFalse(s.down)
        s.out(); s.tap("ring"); s.frame(dt); assertFalse("its tap", s.down)
        val t = SystemPinch(); assertTrue("no hand is seen", t.pointer("ring", true, false)); t.frame(dt); assertTrue(t.down)
    }

    private val dt = 0.011f

    @Test fun test_system_pinch_down_carried_up() {
        val s = SystemPinch(); s.frame(dt); assertFalse(s.down)
        s.press("a", "pointer"); s.frame(dt); assertTrue(s.down); assertEquals("a", s.key); assertEquals(1, s.count)
        s.press("a", "drag"); s.carry(Vector3(0.1f, 0f, 0f)); s.carry(Vector3(0.1f, 0f, 0f)); s.frame(dt)
        assertEquals("the drag joins it", 1, s.count); assertEquals(0.2f, s.moved.x, 1e-6f)
        s.lift(); s.lift(); s.frame(dt); assertFalse(s.down)
        s.tap("a"); s.frame(dt); assertFalse("the tap at its end is the same pinch", s.down)
    }

    @Test fun test_system_pinch_shorter_than_a_frame_shows_for_one() {
        val s = SystemPinch(); s.press("a", "pointer"); s.lift(); s.frame(dt); assertTrue(s.down); s.frame(dt); assertFalse(s.down)
        repeat(60) { s.frame(dt) }
        s.tap("b"); s.frame(dt); assertTrue("a tap alone is a pinch", s.down); assertEquals("b", s.key); s.frame(dt); assertFalse(s.down)
    }

    @Test fun test_system_pinch_the_next_waits_for_the_end_of_the_last() {
        val s = SystemPinch(); s.press("a", "pointer"); s.frame(dt)
        s.lift(); s.press("b", "pointer"); s.lift()
        s.frame(dt); assertFalse(s.down); s.frame(dt); assertTrue(s.down); assertEquals("b", s.key); s.frame(dt); assertFalse(s.down)
    }

    @Test fun test_system_pinch_whose_end_is_lost_ends() {
        val s = SystemPinch(); s.press("a", "pointer"); s.frame(0.1f)
        repeat(100) { s.frame(0.1f) }; assertTrue(s.down); repeat(30) { s.frame(0.1f) }; assertFalse(s.down)
    }

    @Test fun test_still_joints_are_a_lost_hand() {
        val s = Still(); val tip = Vector3(0.1f, 1f, -0.4f); val wrist = Vector3(0.1f, 0.9f, -0.3f)
        repeat(40) { s.read(dt, tip, wrist) }; assertFalse(s.frozen)
        repeat(10) { s.read(dt, tip, wrist) }; assertTrue(s.frozen)
        assertFalse("a hair is enough", s.read(dt, Vector3(0.1f, 1.0001f, -0.4f), wrist))
        repeat(100) { s.read(dt, null, null) }; assertFalse("no data is not frozen data", s.frozen)
    }

    /** Autoplay's hand must close and open by the rule that ships. */
    @Test fun test_fake_hand_closes_the_real_pinch() {
        for (left in listOf(false, true)) {
            val jp = arrayOfNulls<Vector3>(Joint.N * 2); val pose = HandPose(left); val pinch = TipPinch(); val f = FakePose()
            fun show(k: Float): Boolean {
                // As play/Actor.kt sets it.
                f.curl[0] = 0.30f + 0.25f * k; for (i in 1..3) f.curl[i] = 0.10f + 0.03f * i + 0.05f * k
                f.thumb = 0.15f + 0.25f * k; f.touch = 0; f.touchK = k
                FakeHand.write(f, jp, if (left) 0 else Joint.N, left); pose.update(jp, dt)
                return pinch.read(pose.indexTip!!, pose.thumbTip!!, pose.palm)
            }
            show(0f); assertFalse("open, gap ${pinch.gap}", pinch.closed)
            assertTrue("shut, gap ${pinch.gap}", show(1f)); assertTrue(pinch.closed)
            show(0f); assertFalse(pinch.closed)
        }
    }

    /** Two hands: the second pinch is told that it is not the one, so that its end ends nothing (Host.kt takes its id only if so). */
    @Test fun test_systemPinch_the_other_hand_does_not_take_over() {
        val s = SystemPinch(); assertTrue(s.press("ring", "pointer")); s.frame(dt)
        assertTrue("its own drag", s.holds("ring")); assertFalse(s.press("ring", "drag"))
        assertFalse("the other hand's", s.press("tent", "pointer")); assertFalse(s.holds("tent"))
        s.frame(dt); assertTrue(s.down); assertTrue(s.key == "ring")
        s.lift(); s.frame(dt); assertFalse(s.down); assertTrue("and then it may", s.press("tent", "pointer"))
    }
}
