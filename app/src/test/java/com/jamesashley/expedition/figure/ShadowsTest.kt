package com.jamesashley.expedition.figure

import com.jamesashley.expedition.figure.CastTest.Fake
import com.jamesashley.expedition.figure.CastTest.Man
import com.jamesashley.expedition.sim.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.max

/** The hare and the wolf on the tent of 5: once, in this order, and gone when somebody is wanted. */
class ShadowsTest {
    private val dt = 1f / 72f; private val slots = listOf(30.1f to -13.7f, -43.4f to 34.1f, 1.8f to -17.1f, 61.4f to -8.7f, -59.2f to 39.3f, 37.5f to -44.2f)
    private class Camp : Anchor { override val id = 0; override val at = P3.ZERO; override val kind = AnchorKind.Camp; override val normal = P3.UP; override val real = false; override val flag = 0; override val planted = false }
    private inner class Party(level: Int = 5) {
        val men = slots.mapIndexed { i, s -> Man(i, at = P3(s.first * 0.001f, 0f, s.second * 0.001f)) }; val r = Fake(men); val c = Cast(Kit.rigs); val seen = Array(6) { LinkedHashSet<Deed>() }; var worst = 0f; private val was = arrayOfNulls<P3>(6)
        init { val a = Camp(); r.anchors = listOf(a); r.tied = a; r.level = Level(level, "", setOf(Idea.Night), Sky.Night, 1, listOf(LedgeSpec("camp", P3.ZERO)), emptyList(), listOf(Leg("camp", 1f, emptyList()))) }
        val shadow get() = c.figures[Figure.DOT].shadow!!
        fun run(s: Float, look: () -> Unit = {}) { for (i in 0 until (s / dt).toInt().coerceAtLeast(1)) { r.time += dt; c.step(r, dt, 0.1f, 0.35f, 0.6f); for (f in c.figures) if (f.visible && f.id < 6) { c.tale(f.id)?.let { seen[f.id] += it }; val p = P3(f.x, f.y, f.z); was[f.id]?.let { worst = max(worst, it.to(p) / dt) }; was[f.id] = p }; look() } }
    }

    @Test fun step_campAtNight_hareThenWolfThenEvanHides() {
        val p = Party(); p.run(6.5f); assertEquals(listOf(Deed.Puppet, Deed.Laugh), p.seen[Figure.DOT].filter { it == Deed.Puppet || it == Deed.Laugh }); assertTrue("${p.seen[Figure.EVAN]}", p.seen[Figure.EVAN].containsAll(listOf(Deed.Alarm, Deed.Eek))); assertTrue("${p.worst} m/s", p.worst < 0.6f)
        // Once a mountain.
        p.seen[Figure.DOT].clear(); p.run(20f); assertFalse(Deed.Puppet in p.seen[Figure.DOT]); assertFalse(p.shadow.visible)
    }
    @Test fun step_aRopeWantsDot_overInThatFrameAndTheShadowGone() { val p = Party(); p.run(1.8f); assertTrue(p.shadow.visible); p.men[Figure.DOT].state = ClimberState.Walk; p.men[Figure.DOT].rope = 1; p.run(dt); for (i in 0..5) assertNotEquals(Deed.Puppet, p.c.tale(i)); assertNull(p.c.tale(Figure.EVAN)); p.run(0.2f); assertFalse(p.shadow.visible) }
    @Test fun step_somebodyLostInTheDark_theLanternIsHeldOutAtOnce() { val p = Party(); p.run(1.8f); assertTrue(p.shadow.visible); val m = p.men[Figure.ADA]; m.state = ClimberState.Freeze; m.rope = 1; m.at = P3(0.25f, 0.05f, 0f); p.run(0.3f); assertFalse(p.shadow.visible); for (i in 1..5) assertNotEquals(Deed.Puppet, p.c.tale(i)); p.run(1.5f); assertEquals(Deed.Lamp, p.c.figures[Figure.FITZ].deed) }
    @Test fun showing_untilTheWolfIsGone_andNeverOnceTheRopeIsPulled() { val p = Party(); p.run(1f); assertTrue(p.c.showing); var gone = -1f; p.run(6f) { if (gone < 0f && !p.c.showing) { gone = p.r.time; assertTrue(p.shadow.clock >= Shadows.OUT) } }; assertTrue("\$gone s", gone in 3.5f..5f)
        val q = Party(); q.run(1f); val a = q.r.anchors[0]; q.r.pull = object : Pull { override val hand = 1; override val far = false; override val from = a; override val end = P3(0.1f, 0.1f, 0f); override val taut = false; override val tie = Tie.Recoil; override val target: Anchor? = null; override val ledge: Spot? = null; override val ghost: Line? = null; override val length = 0.2f; override val steepest = 0f; override val climbable = true; override fun slope(t: Float) = 0f; override fun point(t: Float, out: FloatArray, o: Int) { out.fill(0f, o, o + 3) } }; q.run(dt); assertFalse(q.c.showing); q.r.pull = null; q.run(1f); assertFalse(q.c.showing); val o = Party(4); o.run(1f); assertFalse(o.c.showing) }
    @Test fun write_theWholeShow_fitsTheMesh() {
        fun most(p: Party, s: Float): Pair<Int, Int> { val b = Batch(3400); var all = 0; var dark = 0; p.run(s) { b.begin(); b.eye(0.1f, 0.35f, 0.6f); for (f in p.c.figures) if (f.visible) f.write(b); all = max(all, b.count + b.lost); if (p.shadow.visible) { val n = b.count + b.lost; p.shadow.write(b, 1f, 1f, 1f); dark = max(dark, b.count + b.lost - n) } }; return all to dark }
        val show = most(Party(), 6f); val without = most(Party(4), 6f); println("the shadow show: at most ${show.first} quads, of them ${show.second} the shadow's; the same six on 4: ${without.first}"); assertTrue("${show.first}", show.first < 3000)
    }
    @Test fun step_otherExpeditions_noShadows() { val p = Party(4); p.run(6f) { assertFalse(p.shadow.visible) } }
    @Test fun step_show_allStayOnTheLedge() { val p = Party(); p.run(6f) { for (f in p.c.figures) if (f.visible && f.id < 6) assertTrue("${f.id} at ${f.x}, ${f.z}", f.x > -0.087f && f.x < 0.087f && f.z < 0.063f && f.z > -0.056f) } }
}
