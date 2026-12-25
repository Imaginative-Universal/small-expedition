package com.jamesashley.expedition.figure

import com.jamesashley.expedition.figure.CastTest.Fake
import com.jamesashley.expedition.figure.CastTest.Man
import com.jamesashley.expedition.sim.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max

/** A rope that is no good: one of them shows why, within two seconds, and nobody waits for it. */
class BalkTest {
    private val dt = 1f / 72f
    private class Stone(override val id: Int, override val at: P3) : Anchor { override val kind = if (id == 0) AnchorKind.Camp else AnchorKind.Stone; override val normal = P3.UP; override val real = false; override val flag = 0; override val planted = false }
    /** Straight from [p] to [q]; more than 1.2 up for each one along is too steep. */
    private open class Straight(val p: P3, val q: P3) : Line {
        private val run = kotlin.math.hypot(q.x - p.x, q.z - p.z); override val length get() = p.to(q); override val steepest get() = abs(q.y - p.y) / run; override val climbable get() = steepest <= 1.2f; override fun slope(t: Float) = (q.y - p.y) / run
        override fun point(t: Float, out: FloatArray, o: Int) { out[o] = p.x + (q.x - p.x) * t; out[o + 1] = p.y + (q.y - p.y) * t; out[o + 2] = p.z + (q.z - p.z) * t }
    }
    private class Hand(override val from: Anchor, override val end: P3, override val taut: Boolean = false, override val zip: Boolean = false) : Straight(from.at + P3(0.05f, 0f, 0f), end), Pull { override val hand = 1; override val far = false; override val tie = Tie.Recoil; override val target: Anchor? = null; override val ledge: Spot? = null; override val ghost: Line? = null }
    private class Tied(override val a: Anchor, override val b: Anchor) : Straight(a.at + P3(0.05f, 0f, 0f), b.at), Rope { override val id = 9; override val fixed = false; override val held = false; override val loose = false; override val exposure = 0f; override val sway = 0f; override val tug = 0f }
    private val high = P3(0.15f, 0.5f, 0f); private val level = P3(0.5f, 0.1f, 0f)
    private inner class Party {
        val men = PastimeTest.party().take(6); val r = Fake(men); val c = Cast(Kit.rigs); val camp = Stone(0, P3.ZERO); val top = Stone(1, high); var fast = 0f; private val was = arrayOfNulls<P3>(6)
        init { r.anchors = listOf(camp, top); r.tied = camp; r.level = CastTest.camp(); run(3f); fast = 0f }
        fun run(s: Float, each: () -> Unit = {}) { for (i in 0 until (s / dt).toInt().coerceAtLeast(1)) { r.time += dt; c.step(r, dt, 0f, 0.3f, 0.7f); for (f in c.figures) if (f.id < 6) { val p = P3(f.x, f.y, f.z); was[f.id]?.let { fast = max(fast, it.to(p) / dt) }; was[f.id] = p }; each() } }
    }

    @Test fun step_redRopeInTheHand_oneTriesSlidesBackAndShakesTheHeadWithinTwoSeconds() {
        val p = Party(); p.r.pull = Hand(p.camp, high); p.run(0.5f); assertEquals(-1, p.c.tries); var began = -1f; var over = -1f; var t = 0f; var up = 0f; var end = 9f; var who = -1; var most = 0
        p.run(3.5f) { t += dt; if (p.c.tries >= 0) { if (began < 0f) { began = t; who = p.c.tries }; up = max(up, p.c.figures[who].y); end = p.c.figures[who].y; most = max(most, (0..5).count { p.c.tale(it) == Deed.Balk }) } else if (began >= 0f && over < 0f) over = t }
        assertTrue("began at $began", began in 0f..0.3f); assertTrue("took ${over - began} s", over - began in 1.4f..Balk.LASTS); assertEquals(Refusal.Steep, p.c.refusal); assertEquals("one is enough", 1, most); assertTrue("$up m up the rope", up > 0.010f); assertEquals("down again", 0f, end, 0.002f); assertTrue("${p.fast} m/s", p.fast < 0.7f)
        // Once for each pull.
        p.run(3f) { assertEquals(-1, p.c.tries) }
    }
    @Test fun step_letGoAtOnce_heTriesItAllTheSame() { val p = Party(); p.r.pull = Hand(p.camp, high); p.run(0.3f); p.r.pull = null; p.run(0.2f); assertTrue(p.c.tries >= 0) }
    @Test fun step_notLongEnough_heShowsHowMuchIsMissing() { val p = Party(); p.r.pull = Hand(p.camp, level, taut = true); p.run(1.2f); assertTrue(p.c.tries >= 0); assertEquals(Refusal.Long, p.c.refusal); p.run(0.5f) { for (f in p.c.figures) assertTrue("nobody walks on air", f.y < 0.003f) } }
    @Test fun step_goodRopeOrZipLine_nobodyShakesTheHead() { for (h in listOf<(Party) -> Pull>({ Hand(it.camp, level) }, { Hand(it.camp, P3(0.15f, -0.5f, 0f), zip = true) })) { val p = Party(); p.r.pull = h(p); p.run(2f) { assertEquals(-1, p.c.tries) }; p.r.pull = null; p.run(1f) { assertEquals(-1, p.c.tries) } } }
    @Test fun step_shakesTheHead_towardThePlayer() { val p = Party(); p.r.pull = Hand(p.camp, high); p.run(0.62f); val k = p.c.tries; assertTrue(k >= 0); while (p.c.taleT(k) < 1.2f) p.run(dt); val f = p.c.figures[k]; assertEquals(atan2(0f - f.x, 0.7f - f.z), f.heading, 0.35f) }
    /** The rules send one out to the red part: he is drawn at the rope's foot all the while, and tries it again. */
    @Test fun step_tiedRed_theOneWhoTugsPlaysItAtTheFoot() {
        val p = Party(); p.r.wires = listOf(Tied(p.camp, p.top)); val m = p.men[2]; m.state = ClimberState.Tug; m.rope = 9; var plays = 0; var before = false; var t = 0f
        p.run(5f) { t += dt; m.ropeT = (t * 0.1f).coerceAtMost(0.4f); m.at = P3(0.05f + 0.1f * m.ropeT, 0.5f * m.ropeT, 0f); val on = p.c.tale(2) == Deed.Balk; if (on && !before) plays++; before = on; if (t > 0.5f) { val f = p.c.figures[2]; assertTrue("at ${f.x}, ${f.y} after $t s", abs(f.x - 0.05f) < 0.025f && f.y < 0.022f) } }
        assertEquals("tries", 2, plays); m.state = ClimberState.Wait; m.rope = -1; m.at = P3(0.05f, 0f, 0f); p.run(dt); assertEquals(-1, p.c.tries); assertTrue("${p.fast} m/s", p.fast < 0.8f)
    }
    @Test fun step_somebodyIsWanted_heIsFreeInThatFrame() { val p = Party(); p.r.pull = Hand(p.camp, high); p.run(1.2f); val k = p.c.tries; assertTrue(k >= 0); p.men[k].state = ClimberState.Walk; p.men[k].rope = 3; p.run(dt); assertNull(p.c.tale(k)); assertEquals(-1, p.c.tries) }
    @Test fun step_gustComes_itIsOver() { val p = Party(); p.r.pull = Hand(p.camp, high); p.run(1.2f); assertTrue(p.c.tries >= 0); p.r.gust = Gust(GustStage.Warn, 0f, 1, 0f); p.run(dt); assertEquals(-1, p.c.tries) }
}
