package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.Gust
import com.jamesashley.expedition.sim.GustStage
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Palm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/** On the player's hand, and a fingertip or a look near those who wait: who plays what, and that all of it is over in the frame something calls. */
class AloftTest {
    private val dt = 1f / 72f; private val far = P3(0f, 0.45f, 0.75f)
    /** The hand and those on it, seated as sim/Carry.seat has them; [at]: where the hand is. */
    private inner class Hand(val wooden: Boolean = false, val side: Int = 1, count: Int = 6) {
        val men = List(count) { CastTest.Man(it, ClimberState.Ride) }; val r = CastTest.Fake(men); val c = Cast(Kit.rigs); var eye = far; var at = P3(0f, 0f, 0.3f); var worst = 0f; var thumbs = false; private val was = HashMap<Int, P3>()
        init { for (m in men) m.clock = 5f }
        fun tick(steady: Float = 1f) {
            r.palm = Palm(side, at, P3.UP, steady, men.count { it.state == ClimberState.Ride }, wooden)
            for ((i, m) in men.withIndex()) if (m.state == ClimberState.Ride) { m.clock += dt; m.at = at + P3(if (i == 6) 0f else (i % 3 - 1) * 0.026f, 0f, if (i == 6) -0.042f else if (i < 3) 0.0143f else -0.0143f) }
            if (!thumbs) { c.player.none(); c.player.ahead(side, 0f, 0f, -1f) }; c.step(r, dt, eye.x, eye.y, eye.z)
            for (f in c.figures) if (f.id < men.size) { val p = P3(f.x, f.y, f.z) - at; was[f.id]?.let { worst = max(worst, it.to(p) / dt) }; was[f.id] = p }
        }
        fun run(s: Float, steady: Float = 1f, go: P3 = P3.ZERO) { for (i in 0 until (s / dt).toInt()) { at += go * dt; tick(steady) } }
        fun toFace() { eye = at + P3(0f, 0.17f, 0.24f) }
    }
    private fun clear(h: Hand, least: Float) { for (a in h.c.figures) for (b in h.c.figures) if (a.id < b.id && b.id < h.men.size) { val d = hypot(a.x - b.x, a.z - b.z); assertTrue("${a.id} and ${b.id}: ${d * 1000} mm", d > least) }
        for (f in h.c.figures) if (f.id < h.men.size) assertTrue("${f.id} is on the hand", hypot(f.x - h.at.x, f.z - h.at.z) < 0.047f * f.big) }

    @Test fun step_carriedGently_twoDangleTheirLegsAndEvanLooksDown() {
        for (side in 0..1) { val h = Hand(side = side); h.run(2.2f, go = P3(0.12f, 0f, 0f)); assertEquals(Aboard.Ride, h.c.aboard); assertEquals(Deed.Dangle, h.c.figures[Figure.DOT].deed); assertEquals(Deed.Dangle, h.c.figures[Figure.CORA].deed)
            // Over the little finger's edge: a right hand has that on the left.
            assertTrue((h.c.figures[Figure.DOT].x - h.at.x) * (if (side == 1) -1f else 1f) > 0.025f); clear(h, 0.0125f)
            var over = false; for (i in 0 until 200) { h.run(0.02f, go = P3(0.12f, 0f, 0f)); if (h.c.figures[Figure.EVAN].deed == Deed.Over) over = true }; assertTrue(over) }
    }

    @Test fun step_handTooFast_allHoldOnWithinATenth_andLetGoAgain() {
        val h = Hand(); h.run(1f); h.run(0.1f, 0.2f); assertEquals(Aboard.Hold, h.c.aboard); assertTrue(h.c.figures.take(6).all { it.deed == Deed.Cling }); h.run(0.6f, 0.2f); clear(h, 0.0125f)
        h.run(0.5f); assertTrue(h.c.figures.none { it.deed == Deed.Cling })
    }

    @Test fun step_thumbKnown_evanIsAtIt() {
        val h = Hand(); h.thumbs = true; for (i in 0 until 60) { h.c.player.none(); h.c.player.ahead(1, 0f, 0f, -1f); h.c.player.thumb(1, h.at.x + 0.05f, h.at.y, h.at.z - 0.02f); h.tick(0.2f) }
        val e = h.c.figures[Figure.EVAN]; assertTrue(hypot(e.x - h.at.x - 0.05f, e.z - h.at.z + 0.02f) < 0.014f)
    }

    @Test fun step_nearTheFace_theyLookAndEachDoesTheirOwn() {
        for (wooden in listOf(false, true)) { val h = Hand(wooden); h.run(1f); assertEquals(Aboard.None, h.c.aboard); h.toFace(); h.run(2f); assertEquals(Aboard.Greet, h.c.aboard)
            val f = h.c.figures; assertEquals(Deed.Peer, f[Figure.CORA].deed); assertEquals(Deed.Kiss, f[Figure.DOT].deed); assertEquals(Deed.Lamp, f[Figure.FITZ].deed); assertEquals(Deed.Shy, f[Figure.EVAN].deed); assertTrue(f.take(6).all { it.gazing != null }); clear(h, 0.0125f)
            // Whoever comes up close is the nearest to the face.
            assertTrue(f.take(6).all { it.id == Figure.CORA || it.z < f[Figure.CORA].z }) }
    }

    @Test fun step_justOverTheLimit_noFlicker() { val h = Hand(); h.toFace(); h.run(1f); var n = 0; var last = h.c.aboard; for (i in 0 until 200) { h.eye = h.at + P3(0f, 0.02f, 0.35f + 0.02f * sin(i * 0.7f)); h.tick(); if (h.c.aboard != last) { n++; last = h.c.aboard } }; assertTrue("$n changes", n <= 1) }

    @Test fun step_handIsStill_dotShowsSomethingThenTheySleep_andWakeWhenItMoves() {
        val h = Hand(); h.run(4.5f); assertEquals(Aboard.Show, h.c.aboard); assertEquals(Deed.Handstand, h.c.figures[Figure.DOT].deed); clear(h, 0.0125f)
        h.run(7f); assertEquals(Aboard.Doze, h.c.aboard); assertTrue(h.c.figures.take(6).all { it.deed == Deed.Doze && it.face == Face.Blink }); clear(h, 0.012f); h.run(0.9f, go = P3(0.15f, 0f, 0f)); assertTrue(h.c.figures.none { it.deed == Deed.Doze })
    }

    /** Whatever they are at: called, in that very frame they do nothing any more and are where the rules have them. */
    @Test fun step_calledOffTheHand_atOnce() {
        val moods: List<Pair<String, (Hand) -> Unit>> = listOf("ride" to { h -> h.run(2.5f, go = P3(0.1f, 0f, 0f)) }, "hold" to { h -> h.run(1f, 0.1f) }, "greet" to { h -> h.toFace(); h.run(2.5f) }, "show" to { h -> h.run(4.8f) }, "doze" to { h -> h.run(12f) })
        for ((what, mood) in moods) { val h = Hand(); mood(h); val m = h.men[Figure.DOT]; assertTrue("$what: she is at something", h.c.figures[Figure.DOT].deed != null)
            m.state = ClimberState.Walk; m.at = h.at + P3(0f, 0f, -0.06f); h.tick(); val f = h.c.figures[Figure.DOT]; assertEquals(what, ClimberState.Walk, f.state); assertNull(what, f.deed); assertEquals(0, f.toys); assertFalse(f.tight); h.run(0.35f); assertTrue(what, P3(f.x, f.y, f.z).to(m.at) < 0.002f)
            // The hand has gone: all are set down.
            for (o in h.men) { o.state = ClimberState.Wait; o.at = P3(0.02f * o.id, 0.2f, 0f) }; h.r.palm = null; h.c.step(h.r, dt, h.eye.x, h.eye.y, h.eye.z); assertEquals(what, Aboard.None, h.c.aboard); assertTrue(what, h.c.figures.all { it.deed == null && it.toys == 0 })
            for (i in 0 until 60) h.c.step(h.r, dt, h.eye.x, h.eye.y, h.eye.z); for (o in h.men) { val g = h.c.figures[o.id]; assertTrue("$what ${o.id}", P3(g.x, g.y, g.z).to(o.at) < 0.003f) } }
    }

    @Test fun step_oneSteppingOff_theOthersStandReady() { val h = Hand(); h.toFace(); h.run(2f); h.men[0].state = ClimberState.Wait; h.men[0].at = P3(0f, 0f, 0.2f); h.tick(); assertEquals(Aboard.None, h.c.aboard); h.run(0.5f); assertTrue(h.c.figures.take(6).all { it.deed == null }) }

    @Test fun step_wholeRide_nobodyJumps() { val h = Hand(); h.run(1f); h.run(3f, go = P3(0.1f, 0f, 0f)); h.run(1f, 0.1f); h.run(2f, go = P3(0f, 0.1f, 0f)); h.toFace(); h.run(12f); h.eye = far; h.run(2f, go = P3(0.1f, 0f, 0f)); assertTrue("${h.worst} m/s on the hand", h.worst < 0.36f) }

    @Test fun step_firstOne_triesItWithAFoot_theOthersWaitForThat() {
        val men = List(2) { CastTest.Man(it, at = P3(-0.01f + 0.03f * it, 0f, 0.02f)) }; val r = CastTest.Fake(men); val c = Cast(Kit.rigs); val at = P3(0f, 0f, 0.085f)
        fun run(s: Float) { for (i in 0 until (s / dt).toInt()) { for (m in men) if (m.state == ClimberState.Ride) { m.clock += dt; m.at = at }; c.step(r, dt, 0f, 0.45f, 0.75f) } }
        r.palm = Palm(1, at, P3.UP, 1f, 0, false); run(1f); men[0].state = ClimberState.Ride; men[0].clock = 0f; run(0.4f); assertEquals(Deed.Toe, c.figures[0].deed); assertTrue(c.figures[0].z < 0.045f)
        men[1].state = ClimberState.Ride; men[1].clock = 0f; run(0.2f); assertTrue("the second waits", c.figures[1].z < 0.045f); run(0.8f); assertTrue(c.figures.take(2).all { hypot(it.x - at.x, it.z - at.z) < 0.03f })
    }

    // ---- a fingertip, a look

    private class Party { val men = List(6) { CastTest.Man(it, at = P3((it - 2.5f) * 0.03f, 0f, 0f)) }; val r = CastTest.Fake(men); val c = Cast(Kit.rigs)
        fun run(s: Float, set: (Player) -> Unit) { for (i in 0 until (s * 72).toInt()) { c.player.none(); set(c.player); c.step(r, 1f / 72, 0f, 0.3f, 0.75f) } }
        fun tip(n: Int, d: Float = 0.018f): (Player) -> Unit = { it.tip(1, men[n].at.x, 0.018f, d, false) }
        fun lookAt(n: Int): (Player) -> Unit = { val p = P3(men[n].at.x, 0.021f, 0f) - P3(0f, 0.3f, 0.75f); val u = p.unit(); it.look(u.x, u.y, u.z) } }

    @Test fun step_fingertip_isLookedAtThenTouchedOnce() {
        val p = Party(); p.run(1f) {}; p.run(0.2f, p.tip(5, 0.05f)); assertTrue(p.c.figures[5].gazing != null); assertNull(p.c.figures[5].touch); assertEquals(0, p.c.touches)
        p.run(1.2f, p.tip(5)); assertEquals(1, p.c.touches); assertEquals(5, p.c.touched); assertEquals(Deed.Five, p.c.figures[5].deed); p.run(3f, p.tip(5)); assertEquals("once is enough", 1, p.c.touches); assertNull(p.c.figures[5].deed)
    }
    @Test fun step_everyOneCanReach() { for (n in 0..5) { val p = Party(); p.run(1f) {}; p.run(1.6f, p.tip(n)); assertEquals(Rig.NAMES[n], 1, p.c.touches) } }
    @Test fun step_pinchingHand_isNoFinger() { val p = Party(); p.run(1f) {}; p.run(2f) { it.tip(1, p.men[5].at.x, 0.018f, 0.018f, true) }; assertEquals(0, p.c.touches) }

    @Test fun step_somebodyInNeedOrCalled_fingerIsLetGoAtOnce() {
        val calls: List<Pair<String, (Party) -> Unit>> = listOf("gust" to { p -> p.r.gust = Gust(GustStage.Warn, 0f, 1, 1f) }, "slip" to { p -> p.men[0].state = ClimberState.Dangle }, "walk" to { p -> p.men[5].state = ClimberState.Walk; p.men[5].rope = 1 }, "still" to { p -> p.r.still = 2f })
        for ((what, call) in calls) { val p = Party(); p.run(1f) {}; p.run(1f, p.tip(5)); assertTrue(p.c.figures[5].touch != null || p.c.touched == 5); call(p); p.run(0.015f, p.tip(5)); assertNull(what, p.c.figures[5].touch); assertEquals(what, -1, p.c.touched); assertTrue(what, p.c.figures[5].deed != Deed.Five) }
    }

    @Test fun step_lookRestsOnOne_onlyThatOneWaves_notEveryTime() {
        val p = Party(); p.run(1f) {}; p.run(1.8f, p.lookAt(1)); assertEquals(0, p.c.answers); p.run(0.4f, p.lookAt(1)); assertEquals(1, p.c.answers); assertEquals(1, p.c.answering); assertEquals(listOf(1), p.c.figures.filter { it.wave > 0f && it.gazing != null }.map { it.id })
        p.run(6f, p.lookAt(1)); assertEquals("one look, one answer", 1, p.c.answers); assertEquals(-1, p.c.answering); p.run(1f) {}; p.run(3f, p.lookAt(4)); assertEquals("too soon", 1, p.c.answers)
    }
    @Test fun step_glance_isNoQuestion() { val p = Party(); p.run(1f) {}; for (i in 0 until 6) { p.run(1.2f, p.lookAt(1)); p.run(0.5f, p.lookAt(4)) }; assertEquals(0, p.c.answers) }

    @Test fun step_sevenOnTheHand_fitTheMesh() {
        val h = Hand(count = 7); h.c.worn = { Worn(true, 2) }; val b = Batch(3400); var most = 0; for (f in h.c.figures) { f.tintR = 0.4f; f.tintG = 0.4f; f.tintB = 0.6f }
        fun look(n: Int) { for (i in 0 until n) { h.tick(); if (i % 9 == 0) { b.begin(); b.eye(h.eye.x, h.eye.y, h.eye.z); for (f in h.c.figures) f.write(b); most = max(most, b.count + b.lost) } } }
        look(200); h.toFace(); look(1200); println("on the hand: at most $most quads"); assertTrue("$most", most <= 3400)
    }
}
