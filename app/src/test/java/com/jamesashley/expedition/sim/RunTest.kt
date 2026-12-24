package com.jamesashley.expedition.sim

import org.junit.Assert.*
import org.junit.Test

/** Criterion 19: daylight, dusk and the result; where runs start. */
class RunTest {
    @Test fun duskInSecond_isDoneAtFlag1_withAllSix() {
        val p = begun(Phase.Second); p.dt = .05f; assertTrue(p.until(125f) { p.all<Event.DuskWarn>().isNotEmpty() }); assertEquals(120f, p.run.time, .1f); assertTrue(p.until(31f) { p.run.phase == Phase.Done })
        val r = p.run.result!!; assertEquals(1, r.flag); assertEquals(6, r.count); assertTrue(r.dusk); assertEquals(150f, r.seconds, .1f); assertEquals(p.run.coil, r.ropeLeft, 1e-5f); assertEquals(0f, p.run.daylight, 0f); assertEquals(1, p.all<Event.Done>().size)
    }
    @Test fun duskInThird_countsOnlyWhoReachedTheFlag() {
        val tu = Tuning(daylight = 40f); val p = begun(Phase.Third, tu = tu); p.string(3); p.dt = .02f; var there = 0 // the first is up after about 36 s, the last after 43
        assertTrue(p.until(200f) { p.guard(); there = p.run.climbers.count { c -> (c as Walker).reached[3] }; p.run.result != null })
        val r = p.run.result!!; assertTrue(r.dusk); assertTrue("$there up", there in 1..5); assertEquals(3, r.flag); assertEquals(there, r.count)
    }
    @Test fun duskWithSomebodyHanging_setsThemDownOnTheLedgeTheyLeft() {
        val p = begun(Phase.Third, tu = Tuning(daylight = 12f, duskWarn = 5f)); p.string(3); assertTrue(p.until(12f) { p.run.climbers.any { it.state == ClimberState.Dangle } }); val c = p.run.climbers.first { it.state == ClimberState.Dangle }
        assertTrue(p.until(12f) { p.run.result != null }); p.frame(); assertTrue(c.at.to(p.flag(2)) < .08f); assertEquals(2, p.run.result!!.flag); assertEquals(6, p.run.result!!.count); assertEquals(GustStage.None, p.run.gust.stage); assertEquals(0, p.all<Event.Fell>().size)
    }
    @Test fun allSixUpOnTheFrameDaylightEnds_countsAsAllUp() {
        val a = begun(Phase.Third); a.string(3); while (a.run.result == null) a.guard(); val end = a.run.result!!.seconds
        // The same run again, with daylight that ends in the very frame the sixth arrives.
        val b = Player(Expedition(NoSurfaces, EYE, 0f, 1, Tuning(daylight = end - .001f), Phase.Third)); b.until(6f) { b.run.phase == Phase.Third }; b.string(3); while (b.run.result == null) b.guard()
        assertFalse(b.run.result!!.dusk); assertEquals(6, b.run.result!!.count); assertEquals(3, b.run.result!!.flag)
    }
    @Test fun afterDone_nothingCanBeGrabbed_andTimeStands() {
        val p = begun(Phase.Second, tu = Tuning(daylight = 1f)); p.wait(1.2f); assertEquals(Phase.Done, p.run.phase); val t = p.run.time; p.at[1] = p.camp; assertEquals(Grab.Nothing, p.grab(1)); p.wait(1f); assertEquals(t, p.run.time, 0f); assertEquals(0, p.all<Event.DryClick>().size); assertNull(p.run.cue)
    }
    @Test fun startAt_stringsAndFixesTheWaysBefore() {
        for ((at, n) in listOf(Phase.Second to 1, Phase.Third to 2)) {
            val r = Expedition(NoSurfaces, EYE, 0f, 1, startAt = at); assertEquals(at, r.phase); assertEquals(if (n == 1) 1 else 3, r.ropes.size); assertTrue(r.ropes.all { it.fixed && it.climbable }); assertTrue(r.way(n).last().planted); assertFalse(r.way(n + 1).last().planted)
            assertEquals(n, r.coilOn.flag); assertEquals(r.coil, r.meter, 0f); assertTrue(r.climbers.all { it.state == ClimberState.Wait && it.at.to(r.way(n).last().at) < .06f }); val e = ArrayList<Event>(); r.drain(e); assertEquals(n + 1, (e.single() as Event.FlagShown).flag); assertEquals(1f, r.daylight, 0f)
        }
    }
    @Test fun aRopeTiedInCampPhase_isWalkedOnceFlag1Shows() {
        val p = Player(Expedition(NoSurfaces, EYE, 0f, 1)); p.wait(1f); p.at[1] = p.camp; assertEquals(Grab.Pull, p.grab(1)); p.slide(1, p.camp + P3(.4f, .08f, 0f)); p.wait(3.5f); assertEquals(Phase.First, p.run.phase); p.release(1); p.frame(); assertEquals(1, p.run.ropes.size); assertTrue(p.run.ropes[0].b.flag == 1)
    }
}
