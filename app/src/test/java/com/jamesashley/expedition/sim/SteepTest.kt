package com.jamesashley.expedition.sim

import org.junit.Assert.*
import org.junit.Test

/** Rules 5 to 7 and criterion 20; criteria 2 to 4 without the input path. */
class SteepTest {
    private fun Player.takeOff(r: Rope, by: Float = .15f, h: Int = 1): Grab { at[h] = r.at(.5f); val g = grab(h); slide(h, at[h] + P3(0f, -by, 0f)); release(h); return g }

    @Test fun directRope_isTuggedOnce_andNobodyCrossesIt() {
        val p = begun(Phase.Second); p.wait(2.2f); val r = p.tie(p.flag(1), p.flag(2))!!; assertFalse(r.climbable); assertTrue(p.all<Event.Tied>().last().steep); assertTrue(p.until(1f) { p.run.climbers[0].state == ClimberState.Tug })
        p.wait(40f); val e = p.all<Event.TooSteep>(); assertEquals(1, e.size); assertEquals(0, e[0].climber); assertEquals(0, p.all<Event.SteppedOn>().size)
        val c = p.run.climbers[0]; assertEquals(ClimberState.Wait, c.state); assertTrue("points at the stone", c.pointing!!.to(p.stone(2)) < 1e-5f); assertEquals(Phase.Second, p.run.phase)
    }
    @Test fun steepRopeWithATuggerOut_isOffWithin12s_meterExact() {
        val p = begun(Phase.Second); p.wait(2.2f); val was = p.run.meter; val r = p.tie(p.flag(1), p.flag(2))!!; assertTrue(p.until(10f) { p.run.climbers[0].state == ClimberState.Tug && p.run.climbers[0].ropeT > .2f })
        assertEquals(Grab.Hold, p.takeOff(r)); val t = p.run.time; assertTrue(p.until(1.2f) { p.run.ropes.none { it === r } }); assertTrue(p.run.time - t > .9f); assertEquals(was, p.run.meter, 0f)
        assertEquals(ClimberState.Wait, p.run.climbers[0].state); assertEquals(1, p.all<Event.TakenBack>().size)
    }
    @Test fun movedBackFirst_theRopeStays() {
        val p = begun(Phase.Second); val r = p.tie(p.flag(1), p.flag(2))!!; p.at[1] = r.at(.5f); val s = p.at[1]; p.grab(1); p.slide(1, s + P3(0f, -.2f, 0f)); assertTrue(r.loose); p.slide(1, s + P3(0f, -.05f, 0f)); assertFalse(r.loose); p.release(1); p.wait(1.5f); assertTrue(r in p.run.ropes)
    }
    @Test fun lostWhileLoose_theRopeStays() {
        val p = begun(Phase.Second); val r = p.tie(p.flag(1), p.flag(2))!!; p.at[1] = r.at(.5f); p.grab(1); p.slide(1, p.at[1] + P3(0f, -.2f, 0f)); p.lost[1] = true; p.wait(.6f); assertFalse(r.held || r.loose); p.lost[1] = false; p.frame(); p.release(1); p.wait(1.5f); assertTrue(r in p.run.ropes)
    }
    @Test fun bothHops_showFlag3NextFrame_fixTheRopes_andFlag2IsPlantedIn35s() {
        val p = begun(Phase.Second); p.string(2); assertEquals(1, p.all<Event.FlagShown>().count { it.flag == 3 }); assertEquals(1.25f, p.run.coil, .01f); assertEquals(1.25f, p.run.meter, .01f); assertEquals(2, p.run.coilOn.flag)
        assertTrue(p.run.ropes.all { it.fixed }); val hop = p.run.ropes.last(); p.takeOff(hop, .2f); p.wait(1.5f); assertTrue(hop in p.run.ropes); assertTrue(p.until(33f) { p.run.phase == Phase.Third })
    }
    @Test fun coil2_directRopeLeavesOneHopButNotTwo_aPegInsteadOfTheStoneFits() {
        val p = begun(Phase.Second); p.tie(p.flag(1), p.flag(2)); assertEquals(.34f, p.run.meter, .01f); assertNotNull(p.tie(p.flag(1), p.stone(2))); assertNull(p.tie(p.stone(2), p.flag(2)))
        val q = begun(Phase.Second); val mid = q.stone(2) + (q.flag(1) + q.flag(2) - q.stone(2) * 2f) // the mirror place
        q.tie(q.flag(1), mid); assertEquals(AnchorKind.Peg, q.run.ropes.last().b.kind); assertNotNull(q.tie(mid, q.flag(2))); assertNotNull(q.run.way(3).firstOrNull())
    }
    @Test fun steepStart_climberStaysOnALedge_whenOccupiedRopeIsPulled() {
        val p = begun(Phase.Third); p.string(3); assertTrue(p.until(3f) { p.run.climbers.any { it.state == ClimberState.Walk } }); val r = p.run.ropes.first { q -> p.run.climbers.any { it.rope == q.id } }
        p.takeOff(r, .3f); p.wait(1.5f); assertTrue(r in p.run.ropes)
    }

    /** From the code review: the party climbs on from the stone while the way below it is taken away. */
    @Test fun flag2PlantedButCutOffBelow_theMissingRopesLedgePulses_andTyingItGoesOn() {
        val p = begun(Phase.Second); p.wait(2.2f); val low = p.tie(p.flag(1), p.stone(2))!!
        assertTrue(p.until(40f) { p.run.climbers.all { it.rope == -1 && it.at.to(p.stone(2)) < .12f } }); p.takeOff(low); p.wait(.5f); assertFalse(low in p.run.ropes)
        p.tie(p.stone(2), p.flag(2)); assertTrue(p.until(20f) { p.run.phase == Phase.Third }); assertTrue(p.run.way(3).isEmpty()); p.wait(1f)
        assertEquals(CueKind.Anchor, p.run.cue!!.kind); assertTrue(p.run.cue!!.at.to(p.flag(1)) < 1e-4f)
        p.tie(p.flag(1), p.stone(2)); p.frame(); assertFalse(p.run.way(3).isEmpty())
    }

    /** Criterion 20. */
    @Test fun third_emptyRopeCanBeHalvedByAPeg_withinTheCoil_flag2sRopesCannotGo() {
        val p = begun(Phase.Third); val s = p.stone(3); val f = p.flag(3); assertTrue(p.string(3)); val long = p.run.ropes.last(); assertEquals(GustStage.None, p.run.gust.stage); assertTrue(p.run.climbers.none { it.rope == long.id })
        p.takeOff(long); p.frame(); assertTrue(long !in p.run.ropes); val mid = (s + f) * .5f
        val a = p.tie(s, mid)!!; val b = p.tie(mid, f)!!; assertEquals(AnchorKind.Peg, a.b.kind); assertTrue(a.b === b.a); assertEquals(1.25f - 1.22f, p.run.meter, .011f); assertTrue(a.exposure < .05f && b.exposure < .05f)
        // The lower of flag 2's ropes: by rule 8 the leader may be on the upper one, walking back to the stone.
        val old = p.run.ropes.first { it.a.flag == 1 }; assertTrue(p.run.climbers.none { it.rope == old.id }); p.each = { assertFalse("a fixed rope never hangs loose", old.loose) }; assertEquals(Grab.Hold, p.takeOff(old, .2f)); p.wait(1.5f); assertTrue(old in p.run.ropes)
    }
}
