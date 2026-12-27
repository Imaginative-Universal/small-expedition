package com.jamesashley.expedition.figure

import com.jamesashley.expedition.figure.CastTest.Fake
import com.jamesashley.expedition.figure.CastTest.Man
import com.jamesashley.expedition.sim.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs
import kotlin.math.max

/** Where only the player's open palm helps they say so: the more the longer it takes, and not a frame longer than it is wanted. */
class PleaTest {
    private val dt = 1f / 72f; private val slots = listOf(36f to -1f, -36f to 41f, 4f to -31f, 70f to 1f, -70f to 41f, 36f to -43f)
    private class Camp : Anchor { override val id = 0; override val at = P3.ZERO; override val kind = AnchorKind.Camp; override val normal = P3.UP; override val real = false; override val flag = 0; override val planted = false }
    private inner class Party {
        val men = slots.mapIndexed { i, s -> Man(i, at = P3(s.first * 0.001f, 0f, s.second * 0.001f)) }; val r = Fake(men); val c = Cast(Kit.rigs); var worst = 0f; private val was = arrayOfNulls<P3>(6)
        init { val a = Camp(); r.anchors = listOf(a); r.tied = a; r.level = Level(3, "", setOf(Idea.Palm), Sky.Dawn, 1, listOf(LedgeSpec("camp", P3.ZERO)), emptyList(), listOf(Leg("camp", 1f, emptyList()))) }
        fun ask(strength: Float) { r.cue = Cue(CueKind.GhostHand, P3.ZERO, P3(0.4f, 0.1f, 0f), true).also { it.strength = strength } }
        fun run(s: Float, look: () -> Unit = {}) { for (i in 0 until (s / dt).toInt().coerceAtLeast(1)) { r.time += dt; c.step(r, dt, 0.1f, 0.35f, 0.6f); for (f in c.figures) if (f.visible && f.id < 6) { val p = P3(f.x, f.y, f.z); was[f.id]?.let { worst = max(worst, it.to(p) / dt) }; was[f.id] = p }; look() } }
        fun count(d: Deed) = (0..5).count { c.tale(it) == d }
        /** A rope is pulled out and springs back. */
        fun fail() { val a = r.anchors[0]; r.pull = object : Pull { override val hand = 1; override val far = false; override val from = a; override val end = P3(0.1f, 0.1f, 0f); override val taut = false; override val tie = Tie.Recoil; override val target: Anchor? = null; override val ledge: Spot? = null; override val ghost: Line? = null; override val length = 0.2f; override val steepest = 0f; override val climbable = true; override fun slope(t: Float) = 0f; override fun point(t: Float, out: FloatArray, o: Int) { out.fill(0f, o, o + 3) } }
            run(0.5f); r.pull = null; run(0.45f) }
    }

    @Test fun step_onlyThePalmHelps_moreOfThemAskTheStrongerTheHint() { val p = Party(); p.run(2f); p.ask(0.2f); p.run(1.5f); val few = p.count(Deed.Please); p.ask(0.4f); p.run(1.5f); val more = p.count(Deed.Please); assertTrue("$few then $more", few in 1..2 && more > few); assertEquals(0, p.count(Deed.Offer)) }
    /** On 3 a finger pointed at the next ledge would call for one rope after another, where only the palm helps. */
    @Test fun step_onlyThePalmHelps_nobodyPointsAtTheLedge() { val p = Party(); p.men[0].pointing = P3(0.4f, 0.1f, 0f); p.run(2f); for (s in listOf(0.1f, 0.5f, 1f, 0f)) { p.ask(s); p.run(0.3f); p.run(6f) { for (f in p.c.figures) assertNull("${f.id} at strength $s", f.pointing) } } }
    @Test fun step_ropeSpringsBack_allShakeTheirHeads() { val p = Party(); p.run(2f); p.ask(0.4f); p.run(1f); p.fail(); assertEquals(6, p.count(Deed.Nope)); p.run(1.6f); assertEquals(0, p.count(Deed.Nope)); assertTrue(p.count(Deed.Please) >= 2) }
    @Test fun step_strongHint_oneTriesTheAirOneIsCarried() {
        val p = Party(); p.run(2f); p.ask(0.9f); p.run(4f); assertEquals(Deed.Void, p.c.tale(Figure.EVAN)); assertEquals(Deed.Hooray, p.c.tale(Figure.DOT)); assertTrue("${p.c.figures[Figure.DOT].y}", p.c.figures[Figure.DOT].y > 0.012f); assertTrue(p.count(Deed.Please) >= 3)
        for (f in p.c.figures) if (f.id < 6) assertTrue("${f.id} stands at ${f.x}, ${f.z}", abs(f.x) < 0.087f && f.z < 0.063f && f.z > -0.056f)
    }
    @Test fun step_openHandNear_allCheerIt() { val p = Party(); p.run(2f); p.ask(0.6f); p.run(2f); p.ask(0f); p.run(0.8f); assertEquals(6, p.count(Deed.Hooray) + p.count(Deed.Come)) }
    @Test fun step_hintGone_overAtOnce() { val p = Party(); p.run(2f); p.ask(0.9f); p.run(4f); p.r.cue = null; p.run(0.35f); assertEquals(0, p.count(Deed.Please) + p.count(Deed.Void)); p.run(1f); assertEquals(0f, p.c.figures[Figure.DOT].y, 0.002f) }
    @Test fun step_somebodyIsWanted_sheIsFreeInThatFrame() { val p = Party(); p.run(2f); p.ask(0.9f); p.run(4f); p.men[Figure.DOT].state = ClimberState.Ride; p.men[Figure.BRAM].state = ClimberState.Walk; p.run(dt); assertNull(p.c.tale(Figure.DOT)); assertNull(p.c.tale(Figure.BRAM)) }
    /** The hint for a rope is none of this. */
    @Test fun step_ropeHint_nobodyAsksForAHand() { val p = Party(); p.r.cue = Cue(CueKind.GhostHand, P3.ZERO, P3(0.4f, 0.1f, 0f), false); p.run(3f); assertEquals(0, p.count(Deed.Please)) }
}
