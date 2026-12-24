package com.jamesashley.expedition.sim

import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

/** Where ropes end, how they step over the edge, who fits on a peg, and which rope is the wrong one (full-game-rules.md, "Rope ends", "Pegs", "No dead ends"). */
class EndsTest {
    private val tu = Tuning()
    private fun wall(x: Float, y: Float) = P3(FOOT.x + x, FOOT.y + y, FOOT.z - 0.12f)
    /** A peg in the wall, tied by hand from [from]. */
    private fun Player.peg(from: String, x: Float, y: Float): Anchor { val r = tie(on(from).at, wall(x, y) + P3(0f, 0f, .01f))!!; assertEquals(AnchorKind.Peg, r.b.kind); return r.b }

    @Test fun ropes_runFromRimToRim_andTheRulesFromRingToRing() {
        val p = trek(FIRST); val r = p.hand("camp", "knee")!!; val a = p.on("camp").at; val b = p.on("knee").at
        for ((e, at, to) in listOf(Triple(r.at(0f), a, b), Triple(r.at(1f), b, a))) {
            val o = e - at; val d = P3(o.x, 0f, o.z); assertEquals(tu.rimUp, o.y, 1e-4f); assertTrue("${d.len()}", d.len() in .045f..0.105f); assertTrue("faces the other end", d.unit() dot P3(to.x - at.x, 0f, to.z - at.z).unit() > .999f)
        }
        assertEquals(Hang.length(a, b, tu), r.length, 1e-5f); assertEquals(Hang.steepest(a, b, tu), r.steepest, 1e-5f); assertTrue((r as Cord).span < r.length)
        // The pull shows the very same line before it is tied.
        val q = trek(FIRST); q.at[1] = a; q.frame(); q.grab(1); q.slide(1, b); val s = q.run.pull!!; for (t in listOf(0f, .5f, 1f)) assertTrue(s.at(t).to(r.at(t)) < 1e-4f); assertEquals(r.length, s.length, 1e-5f)
    }
    @Test fun ends_neverCross_onLedgesCloseTogether() {
        val v = level(ledges("camp 0 10 0", "near 20 14 0"), listOf(Leg("near", 1f, listOf("near")))); val c = v.rope("camp", "near"); assertTrue(c.at(1f).x > c.at(0f).x + .05f)
    }
    @Test fun climbers_walkOverTheLedge_noJumps_feetOnTheGround() {
        val p = trek(FIRST); p.hand("camp", "knee"); val was = HashMap<Int, P3>(); var worst = 0f
        p.each = { q -> for (c in q.run.climbers) { was[c.id]?.let { worst = maxOf(worst, it.to(c.at)) }; was[c.id] = c.at; if (c.onLedge()) { val l = (c as Walker).ledge!!; assertTrue("${c.at.y - l.at.y}", c.at.y - l.at.y in -1e-3f..0.006f) } } }
        assertTrue(p.until(9f) { p.run.leg == 1 }); p.hand("knee", "east"); assertTrue(p.until(25f) { p.allAt("east") }); assertTrue("moved $worst m in a frame", worst < .2f * p.dt * 1.2f)
    }
    private fun Climber.onLedge() = state == ClimberState.Wait && rope < 0

    @Test fun strayPeg_costsItsOwnRope_neverTheRightOne() {
        // Knee to a peg beside the way: the rope and the peg take what the summit needs.
        val p = trek(FIRST, leg = 1); val k = p.on("knee").at; val e = p.on("east").at; val peg = p.peg("knee", .20f, .26f); val right = p.hand("knee", "east")
        assertNotNull(right); assertTrue(p.until(3f) { p.run.ropes.any { it.wasted > 0f } }); assertEquals(listOf(true), p.run.ropes.filter { it.wasted > 0f }.map { it.a === peg || it.b === peg }); assertEquals(0f, right!!.wasted, 0f)
        assertTrue(p.until(16f) { peg !in p.run.anchors }); assertTrue(right in p.run.ropes); assertNotNull(p.hand("east", "top")); assertTrue(p.until(20f) { p.run.result != null }); assertTrue(k.to(e) > 0f)
    }
    @Test fun peg_holdsThree_theOthersQueueOnTheRope_andGoOnOrTurnBack() {
        for (taken in listOf(false, true)) {
            val p = trek(level(ledges("camp -28 6 18", "knee 8 14 20", "east 32 30 12", "top 0 54 4"), listOf(Leg("knee", .6f, listOf("knee")), Leg("top", 2f, listOf("east", "top")))), leg = 1); val peg = p.peg("knee", .06f, .27f); val r = p.run.ropes.last()
            p.each = { q -> val on = q.run.climbers.filter { (it as Walker).ledge === peg }; assertTrue("${on.size} on a peg", on.size <= tu.pegRoom); for (c in on) if (c.state == ClimberState.Wait && c.clock > 1f) { val d = c.at - peg.at; assertTrue("${d}", abs(d.x) < .035f && abs(d.z) < .025f) } }
            assertTrue(p.until(15f) { p.run.climbers.count { (it as Walker).ledge === peg } == 3 && p.run.climbers.count { (it as Walker).queue } == 3 }); p.wait(3f); val q = p.run.climbers.filter { it.rope == r.id }; assertEquals(3, q.size); for (i in q.indices) for (j in 0 until i) assertTrue(q[i].at.to(q[j].at) > .03f)
            if (taken) { // Three hang back on the rope: it can be taken all the same, and they run back first.
                p.each = {}; p.at[1] = r.at(.5f); p.look = p.away; p.frame(); assertEquals(Grab.Hold, p.grab(1)); p.slide(1, p.at[1] + P3(0f, .17f, 0f)); assertTrue(r.loose); p.release(1); assertTrue(p.until(8f) { r !in p.run.ropes }); assertTrue(p.until(12f) { p.allAt("knee") }); assertTrue(p.all<Event.Fell>().isEmpty())
            } else { p.each = {}; assertNotNull(p.hand("knee", "east")); assertTrue(p.until(15f) { p.allAt("east") || p.run.climbers.count { (it as Walker).ledge?.key == "east" } >= 5 }) }
        }
    }
    @Test fun byGaze_aPegIsMadeOnlyWhereTheEyesHaveRested() {
        for ((rest, made) in listOf(.25f to false, 1f to true)) {
            val p = trek(FIRST, leg = 1); p.lookAt(p.on("knee").at); p.frame(); assertEquals(Grab.Pull, p.grab(1)); p.wait(.2f); p.lookAt(wall(.10f, .27f)); p.wait(rest); p.release(1); p.frame()
            assertEquals("$rest", made, p.run.anchors.any { it.kind == AnchorKind.Peg }); assertEquals(if (made) 0 else 1, p.all<Event.Recoiled>().size)
        }
    }
    @Test fun byHand_aPegNeedsTheRockAtTheFingers() {
        val p = trek(FIRST, leg = 1); val n = p.run.ropes.size; p.tie(p.on("knee").at, wall(.10f, .27f) + P3(0f, 0f, tu.pegNear + .02f)); assertEquals(n, p.run.ropes.size); p.tie(p.on("knee").at, wall(.10f, .27f) + P3(0f, 0f, tu.pegNear - .02f)); assertEquals(n + 1, p.run.ropes.size)
    }
}
