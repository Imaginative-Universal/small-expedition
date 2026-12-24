package com.jamesashley.expedition.sim

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

/** Criteria 15 and 16: rule 2's table, lost hands, and what the other hand may do. */
class GrabTest {
    private val up = P3(0f, 1f, 0f)
    /** Where on [r], from its start, the straight distance to the start is [d]. */
    private fun along(r: Rope, d: Float): P3 { var t = 0f; while (r.at(t).to(r.a.at) < d) t += .0005f; return r.at(t) }
    private fun Player.hopFrom1() = run.ropes.first { it.a.flag == 1 }
    private fun Player.pinch(at: P3, h: Int = 1): Grab { this.at[h] = at; frame(); return grab(h) }
    private fun Player.pulled(a: P3, far: Boolean) { val q = run.pull!!; assertTrue(q.from.at.to(a) < 1e-5f); assertEquals(far, q.far) }

    @Test fun hand1_danglingClimber_beatsRopeAndAnchor() {
        val p = withDangler(); val c = p.run.climbers.first { it.state == ClimberState.Dangle }; p.wait(.5f) // the skid into sight is over
        assertEquals(Grab.Lift, p.pinch(c.at + P3(0f, 0f, .07f))); assertEquals(ClimberState.Held, c.state)
    }
    @Test fun hand2_anchorWithin5cm_beatsANearerRope() {
        val p = begun(Phase.Third); val r = p.hopFrom1(); assertEquals(Grab.Pull, p.pinch(along(r, .04f))); p.pulled(r.a.at, false)
    }
    @Test fun hand2_shortRope_leavesTheAnchorAQuarterOfIt() {
        val p = begun(Phase.Second); val f = p.flag(1); val r = p.tie(f, f + P3(.13f, 0f, 0f))!!; assertTrue(r.length / 4 < .04f)
        assertEquals(Grab.Hold, p.pinch(along(r, .045f))); p.release(1); p.frame(); assertEquals(Grab.Pull, p.pinch(along(r, .02f)))
    }
    @Test fun hand3_ropeWithin6cm_beatsAnAnchorAt8() {
        val p = begun(Phase.Third); val r = p.hopFrom1(); assertEquals(Grab.Hold, p.pinch(along(r, .08f))); assertTrue(r.held)
    }
    @Test fun hand4_anchorWithin10cm_isPulled() { val p = begun(Phase.Third); assertEquals(Grab.Pull, p.pinch(p.flag(3) + up * .09f)); p.pulled(p.flag(3), false) }
    @Test fun hand5_nearestAnchorInTheZone_isPulled() { val p = begun(Phase.Third); assertEquals(Grab.Pull, p.pinch(p.flag(3) + up * .13f)); p.pulled(p.flag(3), false) }
    @Test fun hand5_noAnchor_nearestRopeInTheZone_isHeld() {
        val p = begun(Phase.Third); p.string(3); val r = p.run.ropes.last(); assertEquals(Grab.Hold, p.pinch(r.at(.5f) + up * .12f)); assertTrue(r.held)
    }
    @Test fun hand5_noAnchor_climberFromBelow_isLifted() {
        // Later gusts take climbers further out than the first one's last in line.
        val p = withDangler(); fun out() = p.run.climbers.firstOrNull { c -> c.state == ClimberState.Dangle && c.clock > .5f && p.run.anchors.all { it.at.to(c.at - up * .12f) > .15f } }
        assertTrue(p.until(60f) { out() != null }); assertEquals(Grab.Lift, p.pinch(out()!!.at - up * .12f))
    }

    private fun Player.pinchAt(l: P3): Grab { look = l; rest(1); frame(); return grab(1) }
    private fun Player.to(q: P3) = (q - eye).unit()

    @Test fun gaze1_danglingClimberWithin7Degrees_beatsTheRope() {
        val p = withDangler(); val c = p.run.climbers.first { it.state == ClimberState.Dangle }; assertEquals(Grab.Lift, p.pinchAt(p.to(c.at).raised(6f)))
    }
    @Test fun gaze2_anchorWithin4Degrees_beatsARopeOnTheLine() {
        val p = begun(Phase.Third); val r = p.hopFrom1(); var t = 0f; while (angle(EYE, p.to(r.a.at), r.at(t)) < 3f) t += .001f
        assertEquals(Grab.Pull, p.pinchAt(p.to(r.at(t)))); p.pulled(r.a.at, true)
    }
    @Test fun gaze3_ropeWithin4Degrees_beatsAnAnchorAt5() {
        val p = begun(Phase.Third); val r = p.hopFrom1(); var t = 0f; while (angle(EYE, p.to(r.a.at), r.at(t)) < 5f) t += .001f
        assertEquals(Grab.Hold, p.pinchAt(p.to(r.at(t)))); assertTrue(r.held)
    }
    @Test fun gaze4_anchorWithin7Degrees_isPulled() { val p = begun(Phase.Third); assertEquals(Grab.Pull, p.pinchAt(p.to(p.flag(3)).raised(6.5f))); p.pulled(p.flag(3), true) }
    @Test fun gazeAtNothing_isADryClick() {
        val p = begun(Phase.Third); assertEquals(Grab.Nothing, p.pinchAt(p.to(p.flag(3)).raised(8f))); p.frame(); assertEquals(1, p.all<Event.DryClick>().size)
    }

    @Test fun objectAt14cm_theHandDecides_at16cm_theGaze() {
        for ((d, near) in listOf(.14f to true, .16f to false)) {
            val p = begun(Phase.Third); p.lookAt(p.camp); assertEquals(Grab.Pull, p.pinch(p.flag(3) + up * d)); p.pulled(if (near) p.flag(3) else p.camp, !near)
        }
    }

    @Test fun whatSwells_isWhatAPinchGrabs() {
        val rnd = Random(5); var hits = 0; val p = begun(Phase.Third); p.string(3); p.lost[0] = true
        repeat(400) {
            p.at[1] = EYE + P3(rnd.nextFloat() - .5f, rnd.nextFloat() * 1.2f - .6f, -rnd.nextFloat() * 1.5f); p.look = P3(rnd.nextFloat() - .5f, rnd.nextFloat() - .5f, -1f).unit()
            p.frame(); val v = p.run.hover; val g = p.grab(1)
            when (v?.target) {
                Target.Anchor -> { assertEquals(Grab.Pull, g); assertEquals(v.id, p.run.pull!!.from.id); hits++ }
                Target.Rope -> { assertEquals(Grab.Hold, g); assertTrue(p.run.ropes.first { it.id == v.id }.held); hits++ }
                Target.Climber -> assertEquals(Grab.Lift, g)
                Target.Basket -> fail("the slice has none")
                null -> assertTrue(g == Grab.Nothing || g == Grab.Greet)
            }
            p.run.cancel(); p.release(1)
        }
        assertTrue(hits > 100)
    }

    @Test fun otherHandDuringAPull_holdsARope_butAnAnchorIsADryClick() {
        val p = begun(Phase.Third); val r = p.hopFrom1(); assertEquals(Grab.Pull, p.pinch(p.flag(3), 0))
        // Nobody stands at the camp.
        assertEquals(Grab.Nothing, p.pinch(p.camp)); p.frame(); assertEquals(1, p.all<Event.DryClick>().size); p.release(1)
        assertEquals(Grab.Hold, p.pinch(r.at(.5f))); assertNotNull(p.run.pull)
    }
    @Test fun climberInTheFingers_whenNothingIsGrabbed_waves() {
        val p = begun(Phase.Second); p.wait(.5f); assertEquals(Grab.Pull, p.pinch(p.camp, 0)); val c = p.run.climbers[4]
        assertEquals(Grab.Greet, p.pinch(c.at)); p.frame(); assertTrue(c.wave > 0f); assertEquals(1, p.all<Event.Waved>().size); assertEquals(0, p.all<Event.DryClick>().size)
    }

    @Test fun climberInTheFingers_whenTheLedgeIsGrabbed_wavesToo() {
        val p = begun(Phase.Second); p.wait(.5f); val c = p.run.climbers[4]
        assertEquals(Grab.Pull, p.pinch(c.at)); assertTrue(c.wave > 0f || p.run.climbers.any { it.wave > 0f }); p.frame(); assertEquals(1, p.all<Event.Waved>().size)
    }

    @Test fun restingFistPullsFromAfar_theWorkingHandTakesOver() {
        val p = begun(Phase.Second); p.wait(.5f); p.rest(0); p.lookAt(p.flag(1)); assertEquals(Grab.Pull, p.grab(0)); p.wait(.3f); assertTrue(p.run.pull!!.far)
        p.at[1] = p.camp; assertEquals(Grab.Pull, p.grab(1)); assertEquals(1, p.run.pull!!.hand); assertFalse(p.run.pull!!.far)
        p.release(0); p.frame(); assertNotNull(p.run.pull); assertEquals(1, p.run.pull!!.hand)
    }

    // ---- criterion 16 ----

    private fun lostInAPull(s: Float): Player {
        val p = begun(Phase.First); p.at[1] = p.camp; p.grab(1); p.slide(1, p.camp + P3(0f, 0f, -.3f)); p.wait(.2f); p.lost[1] = true; p.wait(s); return p
    }
    @Test fun lostFor04s_backClosed_thePullGoesOn() {
        val p = lostInAPull(.4f); val end = p.run.pull!!.end; assertTrue("frozen", end.to(p.camp + P3(0f, 0f, -.3f)) < 1e-4f)
        p.lost[1] = false; p.wait(.3f); assertNotNull(p.run.pull); p.release(1); p.frame(); assertEquals(1, p.run.ropes.size)
    }
    @Test fun lostFor04s_backOpen_recoils() {
        val p = lostInAPull(.4f); p.run.move(1, p.at[1], EYE, AWAY); p.release(1); p.lost[1] = false; p.frame()
        assertEquals(0, p.run.ropes.size); assertNull(p.run.pull); assertEquals(.75f, p.run.meter, 0f); assertEquals(1, p.all<Event.Recoiled>().size)
    }
    @Test fun lostFor04s_releaseBeforeTheMove_recoilsToo() {
        val p = lostInAPull(.4f); p.lost[1] = false; p.release(1); p.frame(); assertEquals(0, p.run.ropes.size); assertEquals(.75f, p.run.meter, 0f)
    }
    @Test fun lostFor06s_recoils_andTheLateOpeningDoesNothing() {
        val p = lostInAPull(.6f); assertNull(p.run.pull); assertEquals(.75f, p.run.meter, 0f); p.lost[1] = false; p.wait(.1f); p.release(1); p.frame(); assertEquals(0, p.run.ropes.size)
    }
    @Test fun menuOpened_recoilsThePull() { val p = lostInAPull(0f); p.run.cancel(); p.frame(); assertNull(p.run.pull); assertEquals(0, p.run.ropes.size) }
}
