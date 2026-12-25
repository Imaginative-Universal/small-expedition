package com.jamesashley.expedition.figure

import com.jamesashley.expedition.figure.CastTest.Fake
import com.jamesashley.expedition.figure.CastTest.Man
import com.jamesashley.expedition.sim.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.max

/** The first rope's end is held up to the player where a hand can take it, and nobody is in the way of the pull. */
class OfferTest {
    private val dt = 1f / 72f; private val eye = P3(0.1f, 0.35f, 0.6f)
    private val slots = listOf(30.1f to -13.7f, -43.4f to 34.1f, 1.8f to -17.1f, 61.4f to -8.7f, -59.2f to 39.3f, 37.5f to -44.2f)
    private class Camp : Anchor { override val id = 0; override val at = P3.ZERO; override val kind = AnchorKind.Camp; override val normal = P3.UP; override val real = false; override val flag = 0; override val planted = false }

    private inner class Party(level: Int, without: Int = -1) {
        val men = slots.mapIndexed { i, s -> Man(i, at = P3(s.first * 0.001f, 0f, s.second * 0.001f)) }.filter { it.id != without }; val r = Fake(men); val c = Cast(Kit.rigs); var worst = 0f; private val was = arrayOfNulls<P3>(6)
        init { val a = Camp(); r.anchors = listOf(a); r.tied = a; r.level = Level(level, "", emptySet(), Sky.Dawn, 1, listOf(LedgeSpec("camp", P3.ZERO)), emptyList(), listOf(Leg("camp", 1f, emptyList()))) }
        fun run(s: Float, look: () -> Unit = {}) { for (i in 0 until (s / dt).toInt()) { r.time += dt; c.step(r, dt, eye.x, eye.y, eye.z); for (f in c.figures) if (f.visible && f.id < 6) { val p = P3(f.x, f.y, f.z); was[f.id]?.let { worst = max(worst, it.to(p) / dt) }; was[f.id] = p }; look() } }
        /** The end between Ada's mittens, metres. */
        fun end(): P3 { val m = FloatArray(6); c.figures[0].mitten(false, m, 0); c.figures[0].mitten(true, m, 3); return P3((m[0] + m[3]) / 2, (m[1] + m[4]) / 2, (m[2] + m[5]) / 2) }
    }
    /** play/Grabber.raised, for a coil at the origin. */
    private val point = P3(0f, Offer.UP, 0f) + P3(eye.x, 0f, eye.z).unit() * 0.03f

    @Test fun step_expeditionOne_endIsHeldWhereAHandTakesIt() {
        val p = Party(1); p.run(1.2f); assertFalse(p.c.offers); p.run(2.6f); assertTrue(p.c.offers); assertEquals(Deed.Offer, p.c.tale(0)); assertEquals(Deed.Base, p.c.tale(1)); var most = 0f; p.run(6f) { assertTrue(p.c.offers); most = max(most, p.end().to(point)) }; assertTrue("${most * 1000} mm off", most < 0.012f); assertTrue("${p.worst} m/s", p.worst < 1.2f)
    }
    @Test fun step_aRopeIsTied_bothFreeInThatFrame() {
        val p = Party(1); p.run(4f); assertTrue(p.c.offers); p.r.wires = listOf(object : Rope {
            override val id = 1; override val a = p.r.anchors[0]; override val b = p.r.anchors[0]; override val fixed = false; override val loose = false; override val held = false; override val exposure = 0f; override val sway = 0f; override val tug = 0f; override val length = 0.4f; override val steepest = 0f; override val climbable = true
            override val zip = false; override fun slope(t: Float) = 0f; override fun point(t: Float, out: FloatArray, o: Int) { out.fill(0f, o, o + 3) } })
        p.run(dt * 1.5f); assertNull(p.c.tale(0)); assertNull(p.c.tale(1)); assertFalse(p.c.offers); p.run(0.6f); assertEquals(p.men[0].at.y, p.c.figures[0].y, 0.001f); p.run(12f); assertFalse(p.c.offers)
    }
    @Test fun step_laterExpeditions_onlyAfterAWhileOfNothing() { val p = Party(3); p.run(6.5f) { assertFalse(p.c.offers) }; p.run(3f); assertTrue(p.c.offers) }
    @Test fun step_gust_heldUpNoMore() { val p = Party(1); p.run(4f); p.r.gust = Gust(GustStage.Warn, 0f, 1, 1f); p.run(dt * 1.5f); assertFalse(p.c.offers); assertNull(p.c.tale(1)) }
    @Test fun step_withoutBram_sheDoesItAlone() { val p = Party(1, 1); p.run(4f); assertEquals(Deed.Offer, p.c.tale(0)); assertFalse(p.c.offers); assertTrue("${p.end().y}", p.end().y > 0.026f) }
}
