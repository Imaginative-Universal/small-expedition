package com.jamesashley.expedition.sim

import org.junit.Assert.*
import org.junit.Test

/** Without eye tracking the look is the face's, which points beside what the eyes are on (full-game-rules.md, "Without eye tracking"). */
class FaceTest {
    private val tu = Tuning()
    private fun Player.byFace(): Player { run.byEyes = false; return this }
    /** Looks at [q] with the face [off] degrees above it. */
    private fun Player.face(q: P3, off: Float) { look = (q - eye).unit().raised(off) }
    private fun Player.lit() = run.hover?.takeIf { it.target == Target.Anchor }?.let { h -> run.anchors.first { it.id == h.id }.key }
    private fun Player.pull(from: String, to: String, off: Float): Rope? {
        val was = run.ropes.map { it.id }; rest(1); face(on(from).at, off); frame(); grab(1); wait(.2f); face(on(to).at, off); wait(.4f); release(1); frame(); look = away; return run.ropes.firstOrNull { it.id !in was }
    }

    @Test fun theEyes_areTakenAtTheirWord() { val p = trek(FIRST); p.face(p.on("knee").at, 9f); p.frame(); assertNull(p.lit()); p.face(p.on("knee").at, 5f); p.frame(); assertEquals("knee", p.lit()) }
    @Test fun aFaceTenDegreesOff_takesTheFirstRope_andTiesIt() {
        for (off in listOf(5f, 8f, 10f)) { val p = trek(FIRST).byFace(); val r = p.pull("camp", "knee", off); assertNotNull("$off", r); assertEquals("camp", r!!.a.key); assertEquals("knee", r.b.key) }
    }
    @Test fun whatARopeHasShown_holdsForTheNext() {
        val f = Face(tu); val eye = P3.ZERO; val a = P3(.2f, -.1f, -1f); val b = P3(-.2f, .1f, -1f); fun off(q: P3) = q.unit().raised(8f)
        assertFalse(f.taught); assertTrue(angle(eye, f.meant(off(a)), a) > 7.9f); f.takes(eye, off(a), a); assertTrue("at once for this pull", angle(eye, f.meant(off(b)), b) < 1f); f.ties(eye, off(b), b); f.ends()
        assertTrue(f.taught); assertTrue("${angle(eye, f.meant(off(a)), a)}", angle(eye, f.meant(off(a)), a) < 3f)
    }
    @Test fun aPullThoughtBetterOf_orTwoEndsThatDisagree_teachNothing() {
        val f = Face(tu); val eye = P3.ZERO; val a = P3(.2f, -.1f, -1f); val b = P3(-.2f, .1f, -1f)
        f.takes(eye, a.unit().raised(8f), a); f.ends(); assertFalse(f.taught); assertTrue(angle(eye, f.meant(a.unit()), a) < .1f)
        f.takes(eye, a.unit().raised(8f), a); f.ties(eye, b.unit().raised(-4f), b); f.ends(); assertFalse(f.taught)
    }
    @Test fun aLookStraightUpOrDown_isLeftAlone() { val f = Face(tu); f.takes(P3.ZERO, P3(0f, 0f, -1f), P3(0f, .1f, -1f)); for (l in listOf(P3.UP, P3.UP * -1f)) assertEquals(0f, f.meant(l).to(l), 0f) }
    @Test fun whoeverPinchesAtNothing_isGivenMoreRoom_untilARopeHangs() {
        val p = trek(FIRST).byFace(); val camp = p.on("camp").at; val l = (camp - p.eye).unit().turned(23f) // to the side where nothing else is
        val side = if (angle(p.eye, l, p.on("knee").at) > angle(p.eye, (camp - p.eye).unit().turned(-23f), p.on("knee").at)) l else (camp - p.eye).unit().turned(-23f)
        p.look = side; p.rest(1); p.frame(); var tries = 0; while (p.grab(1) == Grab.Nothing && tries < 6) { tries++; p.release(1); p.wait(.2f) }
        assertTrue("$tries", tries in 1..4); assertEquals("camp", p.run.pull!!.from.key)
    }

    @Test fun aFaceFarOff_findsThemInTheDark_afterAWhile() {
        val dark = level(ledges("camp -32 9 18", "porch 0 14 20"), listOf(Leg("porch", .5f, listOf("porch"))), setOf(Idea.Night), Sky.Night)
        for (byEyes in listOf(true, false)) {
            val p = trek(dark); p.run.byEyes = byEyes; assertNotNull(p.hand("camp", "porch")); p.each = { q -> val c = q.run.climbers.firstOrNull { it.state == ClimberState.Freeze } ?: q.run.climbers.firstOrNull { it.state == ClimberState.Walk }; if (c != null) q.look = (c.at - q.eye).unit().raised(24f) }
            assertEquals("eyes $byEyes", !byEyes, p.until(60f) { p.run.result != null })
        }
    }

    /** Two flags whose ropes hang before the first of them is won: one walk's time for both. */
    @Test fun whenTheWayIsWholeFarAhead_theFlagsBetweenDoNotAddTheirOwnTime() {
        val far = level(ledges("camp -36 8 18", "mid 0 14 20", "end 36 20 18"), listOf(Leg("mid", 1.3f, listOf("mid")), Leg("end", 1.3f, listOf("end")))); val p = trek(far)
        assertNotNull(p.hand("camp", "mid")); assertNotNull(p.hand("mid", "end")); val t = p.run.time
        assertTrue(p.until(40f) { p.run.result != null }); println("both flags in ${p.run.time - t} s"); assertTrue("${p.run.time - t}", p.run.time - t < BOTH)
    }
    private companion object { /** Seconds; 8.5 when each flag had its own. */ const val BOTH = 7f }
}
