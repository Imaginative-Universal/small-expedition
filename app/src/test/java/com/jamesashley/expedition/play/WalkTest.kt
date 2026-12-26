package com.jamesashley.expedition.play

import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.sim.NoSurfaces
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.sim.Trek
import com.jamesashley.expedition.terrain.Massif
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** A mountain the player has to walk over to, or has brought to them. */
class WalkTest {
    private val dt = 1 / 72f; private val chair = P3(0f, 1.15f, 0f); private val table = Stand(P3(0f, 0.75f, -2.4f), 0f, Base.Top)
    private fun walk() = Walk().also { it.begin(table, chair) }

    @Test fun begin_mountainInReach_asksNothing() { val w = Walk(); w.begin(Stand(P3(0f, 0.7f, -0.8f), 0f, Base.Top), chair); assertFalse(w.on); assertFalse(w.asks) }
    @Test fun step_playerComesNear_lineGoes() { val w = walk(); assertTrue(w.asks); w.step(dt, P3(0f, 1.6f, -0.6f), false); assertTrue("still 1.8 m off", w.asks); w.step(dt, P3(0f, 1.6f, -1.6f), false); assertFalse("at once", w.asks); w.step(dt, chair, false); assertTrue("they only went past", w.asks); w.stay(P3(0f, 1.6f, -1.6f), 0.7f); assertFalse(w.on); w.stay(chair, 1f); assertFalse("and does not come back", w.asks) }
    private fun Walk.stay(eye: P3, seconds: Float, grabbed: Boolean = false): Int { var n = 0; repeat((seconds * 72).toInt()) { step(dt, eye, grabbed); if (arrived) n++ }; return n }
    @Test fun arrived_besideItAndStillForHalfASecond_once() {
        val w = walk(); assertEquals("far off", 0, w.stay(chair, 5f)); val e = P3(0f, 1.2f, -1.5f); assertEquals("not yet still", 0, w.stay(e, 0.4f)); assertEquals(1, w.stay(e, 0.4f)); w.stays(); assertFalse(w.on); assertEquals("never again", 0, w.stay(e, 5f))
    }
    @Test fun arrived_whoIsNeverStill_afterThreeSeconds() { val w = walk(); var n = 0; repeat(72 * 4) { i -> w.step(dt, P3(0.1f * kotlin.math.sin(i * 0.2f), 1.6f, -1.6f), false); if (w.arrived) n++ }; assertEquals(1, n) }
    @Test fun arrived_somethingWasTaken_never() { val w = walk(); w.step(dt, chair, true); assertEquals(0, w.stay(P3(0f, 1.6f, -1.6f), 5f)); assertFalse(w.free); val v = walk(); v.stay(P3(0f, 1.6f, -1.6f), 0.4f); v.step(dt, P3(0f, 1.6f, -1.6f), true); assertEquals(0, v.stay(P3(0f, 1.6f, -1.6f), 5f)) }
    @Test fun arrived_mountainPutThereByHand_orSetBefore_never() { val e = P3(0f, 1.3f, -1.6f); val w = Walk(); w.begin(table, e); assertEquals(0, w.stay(e, 5f)); val v = Walk(); v.begin(table, e, crossed = true); assertEquals("it came by the rope", 1, v.stay(e, 5f)); val u = Walk(); u.begin(table, e, crossed = true, settled = true); assertEquals(0, u.stay(e, 5f)) }
    @Test fun moves_nothingIsAskedMeanwhile_andTheDuskWaits() { val w = walk(); w.stay(P3(0f, 1.6f, -1.6f), 1f); w.moves(); assertTrue(w.on); assertFalse(w.asks); assertTrue(w.free); w.failed(); w.stay(P3(0f, 1.6f, -1.6f), 0.1f); assertFalse("it stays, and they are there", w.on) }
    /** Beside it, but the furniture is higher than the hands of somebody who sits: "Bring it here" comes back. */
    @Test fun asks_besideItButOutOfReach_comesBack() { val w = Walk(); val high = Stand(P3(0f, 1.3f, -2.4f), 0f, Base.Top); w.begin(high, chair); assertTrue(w.asks); val e = P3(0f, 1.1f, -1.6f); w.stay(e, 0.4f); assertFalse(w.asks); w.stay(e, 0.4f); w.stays(); assertTrue(w.asks); assertTrue(w.bring()); assertFalse(w.asks) }
    @Test fun step_ropeTakenFromAfar_lineGoes() { val w = walk(); w.step(dt, chair, true); assertFalse(w.on) }
    @Test fun bring_pressedTwice_bringsOnce_andComesBackWhenItFails() { val w = walk(); assertTrue(w.bring()); assertFalse(w.bring()); assertFalse(w.asks); assertTrue("the dusk still waits", w.on); w.failed(); assertTrue(w.asks) }
    @Test fun back_lastPlaceInReach_isTaken_elseAnotherIsLookedFor() {
        val last = Stand(P3(0.7f, 0.62f, -0.3f), 0.4f, Base.Cloud); val s = Walk.back(last, chair, Levels.of(4))!!; assertEquals(0.7f, s.foot.x, 1e-4f); assertEquals("a cloud takes the height this mountain wants", chair.y - Camps.under(Levels.of(4)), s.foot.y, 1e-3f)
        assertNull(Walk.back(last, P3(2f, 1.6f, 1.5f), Levels.of(4))); assertNull(Walk.back(null, chair, Levels.of(4)))
    }
    /** A mountain of Free Climb, which alone has a dusk: the daylight that is left, 1 to 0, after a minute and a half in which nobody does anything. */
    private fun left(walk: Walk?): Float {
        val l = (1..12).map { Levels.free(7, it) }.first { it.day > 0f }; val run = Trek(l.placed(table.foot, table.yaw), Massif(l).placed(table, NoSurfaces), chair)
        repeat(72 * 90) { walk?.hold(run); run.step(dt); walk?.step(dt, chair, false) }; return run.daylight
    }
    @Test fun hold_playerIsAway_duskWaits() { val without = left(null); assertTrue("without it: $without", without < 0.9f); assertEquals(1f, left(walk()), 0.02f) }

    /** Back in the chair after a mountain across the room: the next one comes to the player, and one in reach stays where it is. */
    @Test fun next_comesToWhoeverHasGoneFromTheLast() {
        val eye = P3(0f, 1.15f, 0f); val near = Stand(P3(0f, 0.58f, -0.75f), 0f, Base.Top); val far = Stand(P3(0.87f, 1.17f, -3.25f), 2.7f, Base.Top); val place = Stand(P3(0.1f, 0.58f, -0.73f), 0f, Base.Top)
        assertSame(place, Walk.next(far, eye, Levels.of(4)) { place }); assertEquals(near.foot, Walk.next(near, eye, Levels.of(4)) { fail("asked for another place"); place }.foot)
    }
}
