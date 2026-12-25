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
import org.junit.Assert.assertTrue
import org.junit.Test

/** A mountain the player has to walk over to, or has brought to them. */
class WalkTest {
    private val dt = 1 / 72f; private val chair = P3(0f, 1.15f, 0f); private val table = Stand(P3(0f, 0.75f, -2.4f), 0f, Base.Top)
    private fun walk() = Walk().also { it.begin(table, chair) }

    @Test fun begin_mountainInReach_asksNothing() { val w = Walk(); w.begin(Stand(P3(0f, 0.7f, -0.8f), 0f, Base.Top), chair); assertFalse(w.on); assertFalse(w.asks) }
    @Test fun step_playerComesNear_lineGoes() { val w = walk(); assertTrue(w.asks); w.step(dt, P3(0f, 1.6f, -0.6f), false); assertTrue("still 1.8 m off", w.asks); w.step(dt, P3(0f, 1.6f, -1.6f), false); assertFalse(w.asks); w.step(dt, chair, false); assertFalse("and does not come back", w.asks) }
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
}
