package com.jamesashley.expedition.sim

import org.junit.Assert.*
import org.junit.Test

/** Rules 3 and 4 by gaze: ghost ropes and far pulls (criteria 5 and 6 without the input path). */
class LookTest {
    private fun pulling(p: Player, from: P3, to: P3) { p.look = p.away; p.at[1] = from; p.frame(); assertEquals(Grab.Pull, p.grab(1)); p.slide(1, to) }

    @Test fun ghost_after04sOfLooking_tiesThere_whileTheEndStaysInTheFingers() {
        val p = begun(Phase.Third); val f = p.flag(2) + P3(-.15f, 0f, .05f); pulling(p, p.flag(2), f); p.lookAt(p.stone(3)); p.wait(.2f); assertNull(p.run.pull!!.ghost); p.wait(.2f)
        val q = p.run.pull!!; assertNotNull(q.ghost); assertTrue(q.end.to(f) < 1e-4f); assertEquals(Tie.Anchor, q.tie); assertTrue(q.target!!.at.to(p.stone(3)) < 1e-5f)
        assertTrue(q.ghost!!.at(1f).to(p.stone(3)) < 1e-4f); assertTrue(q.ghost!!.climbable)
        p.release(1); p.frame(); val r = p.run.ropes.last(); assertEquals(AnchorKind.Stone, r.b.kind); assertEquals(1.25f - r.length, p.run.meter, .01f)
    }
    @Test fun ghost_clearsAfterLookingElsewhere() {
        val p = begun(Phase.Third); pulling(p, p.flag(2), p.flag(2) + P3(-.15f, 0f, .05f)); p.lookAt(p.stone(3)); p.wait(.5f); p.look = p.away; p.wait(.2f); assertNotNull(p.run.pull!!.ghost)
        p.wait(.15f); assertNull(p.run.pull!!.ghost); assertEquals(Tie.Peg, p.run.pull!!.tie)
    }
    @Test fun ghost_ofAnAnchorTheMeterCannotReach_neverLights() {
        val p = begun(Phase.Third); pulling(p, p.camp, p.camp + P3(-.15f, 0f, 0f)); p.lookAt(p.flag(3)); p.wait(1f)
        assertTrue(Hang.length(p.camp, p.flag(3), Tuning()) > p.run.coil); assertNull(p.run.pull!!.ghost)
    }
    @Test fun wallBehindTheHand_isNotSelected_butItIsBesideIt() {
        val room = Late(); val p = begun(Phase.Third, room); val f = p.flag(2) + P3(-.15f, 0f, .05f)
        room.room = object : Surfaces {
            override val source = "wall"; private val z = EYE.z - 1f
            override fun near(p: P3, r: Float): Spot? = null
            override fun along(eye: P3, look: P3, max: Float): Spot? { val s = (z - eye.z) / look.z; return if (look.z < 0f && s <= max) Spot(eye + look * s, P3(0f, 0f, 1f)) else null }
        }
        pulling(p, p.flag(2), f); p.lookAt(f); p.wait(1f); assertNull(p.run.pull!!.ghost)
        p.look = P3(-.6f, .1f, -1f).unit(); p.wait(.4f); val q = p.run.pull!!; assertNotNull(q.ghost); assertEquals(Tie.Catch, q.tie)
        assertEquals("half a ledge off the wall", EYE.z - 1f + .04f, q.ledge!!.at.z, 1e-3f)
        p.release(1); p.frame(); assertEquals(AnchorKind.Catch, p.run.ropes.last().b.kind)
    }

    @Test fun gazeOnly_fromTheStoneToFlag3_ties() {
        val p = begun(Phase.Third); val r = p.tieByLook(p.stone(3), p.flag(3))!!; assertTrue(r.b.at.to(p.flag(3)) < 1e-5f && r.a.at.to(p.stone(3)) < 1e-5f)
    }
    @Test fun farPull_endGlidesAndArrives() {
        val p = begun(Phase.Third); p.rest(1); p.lookAt(p.stone(3)); p.frame(); p.grab(1); p.wait(.2f); assertTrue(p.run.pull!!.far); p.lookAt(p.flag(3)); p.frame()
        val d = p.run.pull!!.end.to(p.flag(3)); assertTrue(d > .3f); p.wait(.15f); assertTrue(p.run.pull!!.end.to(p.flag(3)) < .05f); p.wait(.4f); assertTrue(p.run.pull!!.end.to(p.flag(3)) < 1e-3f)
    }
    @Test fun farPull_atNothing_makesAPegAsFarAsTheStart() {
        val p = begun(Phase.Third); val s = p.flag(2); p.rest(1); p.lookAt(s); p.frame(); p.grab(1); p.wait(.2f); p.look = (s - EYE).unit().turned(25f); p.wait(.5f); p.release(1); p.frame()
        val r = p.run.ropes.last(); assertEquals(AnchorKind.Peg, r.b.kind); assertEquals(s.to(EYE), r.b.at.to(EYE), 1e-3f)
    }
    @Test fun farPull_openedWhileStillLookingAtTheStart_recoils() {
        val p = begun(Phase.Third); val n = p.run.ropes.size; p.rest(1); p.lookAt(p.stone(3)); p.frame(); p.grab(1); p.wait(.5f); p.release(1); p.frame(); assertEquals(n, p.run.ropes.size); assertEquals(p.run.coil, p.run.meter, 1e-5f)
    }
}
