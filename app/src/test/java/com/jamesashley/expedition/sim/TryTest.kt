package com.jamesashley.expedition.sim

import org.junit.Assert.*
import org.junit.Test

/** What a newcomer tries, and what the game answers: a short pinch on a rope that pulses, and tries that come to nothing (full-game-rules.md, "No dead ends"). */
class TryTest {
    private val tu = Tuning()
    private fun second(coil: Float = 1f) = trek(level(ledges("camp -28 6 18", "knee 8 14 20", "east 32 30 12", "shelf -24 30 10", "nose -8 42 20", "top 0 54 4"), listOf(Leg("knee", .6f, listOf("knee")), Leg("top", coil, listOf("east", "top")))), leg = 1)
    private fun Player.pinch(r: Rope, gaze: Boolean, t: Float = .5f): Grab {
        if (gaze) { rest(1); lookAt(r.at(t)) } else { look = away; at[1] = r.at(t) }; frame(); val g = grab(1); wait(.15f); release(1); frame(); rest(1); look = away; return g
    }
    /** Pulls towards [to] and lets go short of it. */
    private fun Player.vain(from: String, to: String) { look = away; at[1] = on(from).at; frame(); assertEquals(Grab.Pull, grab(1)); slide(1, on(from).at + (on(to).at - on(from).at) * .55f + P3(0f, .02f, .12f)); wait(.3f); val n = run.ropes.size; release(1); frame(); rest(1); assertEquals(n, run.ropes.size) }

    @Test fun aShortPinchOnAPulsingRope_takesItBackAtOnce_withItsSound() {
        for (gaze in listOf(false, true)) {
            val p = second(.8f); val r = p.hand("knee", "shelf")!!; assertEquals(1, p.all<Event.Wasted>().size); assertEquals(CueKind.Rope, p.run.cue!!.kind)
            if (p.trek.party.crossed(r as Cord)) assertTrue(p.until(6f) { !p.trek.party.crossed(r) }); assertTrue("still there", r in p.run.ropes)
            assertEquals(Grab.Hold, p.pinch(r, gaze)); assertTrue(p.until(.05f) { r !in p.run.ropes }); assertEquals(1, p.all<Event.TakenBack>().size); assertEquals(.8f, p.run.meter, 0f)
        }
    }
    @Test fun withSomebodyOutOnIt_itComesOffAsSoonAsTheyAreBack_andBeforeItWouldAlone() {
        fun off(pinch: Boolean): Float {
            val p = second(.8f); val r = p.hand("knee", "shelf")!!; val t = p.run.time; p.each = { q -> for (c in q.run.climbers) if (c.rope == r.id) assertTrue("on a rope that is off", r in q.run.ropes) }
            p.wait(.2f); if (pinch) p.pinch(r, false); assertTrue(p.until(10f) { r !in p.run.ropes }); assertTrue(p.until(3f) { p.allAt("knee") }); return p.run.time - t
        }
        val alone = off(false); val asked = off(true); assertTrue("$asked, alone $alone", asked < alone - 2f)
    }
    @Test fun aGoodRope_staysOn_howeverOftenItIsPinched() {
        val p = second(); val r = p.hand("knee", "east")!!; for (gaze in listOf(false, true)) repeat(3) { p.pinch(r, gaze, .4f); p.wait(.3f) }; assertTrue(r in p.run.ropes); assertEquals(0, p.all<Event.TakenBack>().size)
    }
    @Test fun aPinchAtTheLedgeBesideAPulsingRope_isForTheLedge() {
        val p = second(.8f); val r = p.hand("knee", "shelf")!!; p.at[1] = p.on("knee").at; p.frame(); assertEquals(Grab.Pull, p.grab(1)); p.release(1); p.frame(); assertTrue(r in p.run.ropes)
    }

    @Test fun triesThatFail_bringTheOfferSooner() {
        val p = second(); val t = p.run.time; p.wait(1f); p.vain("knee", "top"); p.wait(1.5f); p.vain("knee", "nose"); assertTrue(p.until(3f) { p.run.cue?.kind == CueKind.GhostHand })
        assertTrue("${p.run.time - t}", p.run.time - t < tu.trekIdle); assertTrue(p.run.cue!!.to!!.to(p.on("east").at) < 1e-4f)
    }
    @Test fun whoeverTriesWithoutEnd_seesTheOfferBetweenTheTries() {
        val p = second(); var seen = 0; p.wait(1f); repeat(8) { p.vain("knee", if (it % 2 == 0) "top" else "nose"); p.wait(1f); if (p.run.cue?.kind == CueKind.GhostHand) seen++ }; assertTrue("$seen", seen >= 5)
    }
    @Test fun onceAWrongRopeIsBack_theBetterLedgeShowsWithin4s() {
        val p = second(); val r = p.hand("knee", "top")!!; assertFalse(r.climbable); assertTrue(p.until(12f) { r !in p.run.ropes }); val t = p.run.time; assertTrue(p.until(4f) { p.run.cue?.kind == CueKind.GhostHand }); println("offer ${p.run.time - t} s after the rope")
        assertTrue(p.run.cue!!.to!!.to(p.on("east").at) < 1e-4f)
    }
    /** A rope held out for long is a try like any other: the offer comes while they still hold it (trekTry), not before, and stays when they let go. */
    @Test fun theOfferComes_whileARopeIsHeldOutForLong_andStaysWhenItFails() {
        val p = second(); p.look = p.away; p.at[1] = p.on("knee").at; p.frame(); assertEquals(Grab.Pull, p.grab(1)); p.slide(1, p.on("knee").at + P3(-.05f, .12f, .12f)); val offer = { p.run.cue?.kind == CueKind.GhostHand }; assertFalse("not at once", p.until(tu.trekTry - 1.5f) { offer() }); assertTrue(p.until(2f) { offer() }); assertNotNull("they still pull", p.run.pull)
        p.release(1); p.frame(); p.rest(1); var gone = 0; p.each = { if (!offer()) gone++ }; p.wait(1f); assertEquals(0, gone)
    }
    @Test fun aNewStretch_beginsWithTheWholeWait() {
        val p = trek(FIRST); repeat(3) { p.vain("camp", "shelf") }; assertNotNull(p.hand("camp", "knee")); assertTrue(p.until(20f) { p.run.leg == 1 }); p.wait(tu.trekIdle - 1f); assertNotEquals(CueKind.GhostHand, p.run.cue?.kind); p.wait(1.5f); assertEquals(CueKind.GhostHand, p.run.cue?.kind)
    }
}
