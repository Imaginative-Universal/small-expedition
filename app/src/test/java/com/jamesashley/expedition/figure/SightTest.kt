package com.jamesashley.expedition.figure

import com.jamesashley.expedition.figure.CastTest.Fake
import com.jamesashley.expedition.figure.CastTest.Man
import com.jamesashley.expedition.sim.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

/** Expedition 8: Hob is seen, all work while he is hauled up, and the wind has them out like flags until a hand stills the rope. */
class SightTest {
    private val dt = 1f / 72f
    private class Spot(override val id: Int, override val at: P3, override val flag: Int = 0) : Anchor { override val kind = AnchorKind.Stone; override val normal = P3.UP; override val real = false; override val planted = false; override val crack = 0f }
    private class Line(override val a: Anchor, override val b: Anchor, override var held: Boolean = false) : Rope {
        override val id = 1; override val zip = false; override val fixed = false; override val loose = false; override val exposure = 1f; override val sway = 0f; override val tug = 0f; override val length = 0.4f; override val steepest = 0f; override val climbable = true; override fun slope(t: Float) = 0f
        override fun point(t: Float, out: FloatArray, o: Int) { val p = a.at + (b.at - a.at) * t; out[o] = p.x; out[o + 1] = p.y; out[o + 2] = p.z }
    }
    private val slots = listOf(-50f to 20f, -10f to 20f, 30f to 20f, -30f to -20f, 10f to -20f, 50f to -20f)
    private val here = Spot(0, P3.ZERO); private val his = Spot(1, P3(-0.35f, 0.1f, 0f)); private val top = Spot(2, P3.ZERO, 4)
    private fun party(hob: Man? = null) = Fake(List(6) { Man(it, at = P3(slots[it].first * 0.001f, 0f, slots[it].second * 0.001f)) } + listOfNotNull(hob)).apply {
        level = Level(8, "", setOf(Idea.Wind), Sky.Storm, 1, listOf(LedgeSpec("camp", P3.ZERO, P3(0f, 0f, 1f))), emptyList(), listOf(Leg("camp", 1f, emptyList()))); anchors = listOf(here, his) }
    private fun Cast.play(r: Run, s: Float, look: () -> Unit = {}) { for (i in 0 until (s / dt).toInt()) { step(r, dt, 0f, 0.3f, 0.6f); look() } }

    /** Only when the player's rope has come to him; alone, larger than anybody, with every one of the six in their own way of being glad. */
    @Test fun step_ropeReachesHisLedge_hobJumpsUpAndAllSixReact() {
        val r = party(); val c = Cast(Kit.rigs); r.basket = Basket(0f, his.at + P3(0f, 0f, 0.036f), P3(0.1f, 0.4f, 0.036f), P3.ZERO, 0f, false); val hob = c.figures[Figure.HOB]
        c.play(r, 1f); assertEquals(-1f, c.hailT, 0f); assertEquals("not to be seen before", ClimberState.Tent, hob.state)
        r.wires = listOf(Line(here, his)); val seen = HashMap<Int, Int>(); var all = false
        c.play(r, 2.4f) { val now = c.figures.filter { it.id < 6 && it.deed == Deed.Sight }; for (f in now) seen[f.id] = f.deedN; if (now.size == 6) all = true }
        assertEquals("${c.hailT}", 2.4f, c.hailT, 0.05f); assertEquals(Deed.Hail, hob.deed); assertTrue("size ${hob.big}", hob.big > 1.8f && c.figures.all { it === hob || it.big < hob.big }); assertTrue(hypot(hob.x - his.at.x, hob.z - his.at.z) < 0.05f)
        assertTrue("all at one time", all); assertEquals("six ways", 6, seen.values.toSet().size); assertTrue("and then on with it", c.figures.none { it.id < 6 && it.deed == Deed.Sight })
        val m = FloatArray(3); var high = 0f; c.play(r, 1f) { hob.mitten(true, m, 0); high = max(high, m[1] - hob.y) }; assertTrue("waves, mitten at ${high * 1000} mm", high > 0.035f)
        // Somebody is there: he belongs to the rules from now on.
        r.climbers = r.climbers + Man(6, ClimberState.Ride, r.basket!!.at); r.still = 3f; c.play(r, 0.1f); assertEquals(-1f, c.hailT, 0f); assertEquals(Deed.Lost, hob.deed)
    }

    /** The six are on the summit, the basket a long way down and its pulley out of their reach, as on 8: each has something to do for as long as it takes. */
    @Test fun step_hauledFromTheSummit_nobodyWaits() {
        val r = party(Man(6, ClimberState.Ride, P3(0.3f, -0.2f, 0.05f))); val c = Cast(Kit.rigs); r.anchors = listOf(top, his); var up = 0f; val idle = FloatArray(6); val did = Array(6) { HashSet<String>() }; var worst = 0f
        c.play(r, 2f); for (i in 0 until (5f / dt).toInt()) { up = i * dt / 5f; r.basket = Basket(up, P3(0.3f, -0.2f + 0.2f * up, 0.05f), P3(0.3f, 0.13f, 0.05f), P3.ZERO, 0f, true); c.step(r, dt, 0f, 0.3f, 0.6f)
            if (i * dt > 1f) for (f in c.figures) if (f.id < 6) { val what = f.deed?.name ?: if (f.hauling) "haul" else null; if (what == null) idle[f.id] += dt else did[f.id].add(what) } }
        for (n in 0..5) worst = max(worst, idle[n]); println("the haul: idle at most $worst s; ${did.toList()}"); assertTrue("idle ${idle.toList()}", worst < 0.6f)
        assertTrue(did.toList().toString(), "haul" in did[Figure.BRAM] && "haul" in did[Figure.CORA] && "haul" in did[Figure.FITZ] && "Count" in did[Figure.DOT] && "Reach" in did[Figure.ADA] && "Shade" in did[Figure.EVAN])
    }

    /** Out level on the wind, both mittens on the rope; and the hand has them on their boots again within half a second. */
    @Test fun step_gustOnTheRope_flagsUntilAHandHoldsIt() {
        val man = Man(0, ClimberState.Walk, P3(0f, 0f, 0f)).apply { rope = 1; ropeT = 0.5f; facing = P3(1f, 0f, 0f) }; val r = party(); r.climbers = listOf(man); val line = Line(Spot(5, P3(-0.2f, 0f, 0f)), Spot(6, P3(0.2f, 0f, 0f))); r.wires = listOf(line); val c = Cast(Kit.rigs); val f = c.figures[0]
        fun lies(): Float { val h = Bone.Head.ordinal * 12; val u = f.bones[h + 1]; val v = f.bones[h + 5]; val w = f.bones[h + 9]; return abs(v) / kotlin.math.sqrt(u * u + v * v + w * w) } // how much of the head's up is up
        c.play(r, 1f); assertTrue("upright ${lies()}", lies() > 0.85f); r.gust = Gust(GustStage.Blow, 0.5f, 1, 1f); man.state = ClimberState.Crouch; c.play(r, 0.6f)
        assertTrue("flat ${lies()}", lies() < 0.6f); val a = FloatArray(6); f.mitten(true, a, 0); f.mitten(false, a, 3); assertTrue("both on the rope: ${a[1] * 1000}, ${a[4] * 1000} mm", abs(a[1]) < 0.006f && abs(a[4]) < 0.006f)
        line.held = true; man.state = ClimberState.Walk; c.play(r, 0.5f); assertTrue("on the boots: ${lies()}", lies() > 0.8f)
    }

    /** The lines of [Plays.face] were once in its other half, where they did nothing, and everybody smiled. */
    @Test fun face_storiesOfFear_nobodySmiles() {
        val d = Deeds(Kit.rigs[0], Pose(), Toybox(Kit.rigs[0])); assertEquals(Face.Fright, d.face(Deed.Rim, 0.2f)); assertEquals(Face.Effort, d.face(Deed.Rim, (Larks.HEAVE + Larks.POP) / 2)); assertEquals(Face.Joy, d.face(Deed.Rim, 2.4f)); assertEquals(Face.Open, d.face(Deed.Sight, 0.1f, 1))
        assertEquals(Face.Open, d.face(Deed.Achoo, 1.3f)); assertEquals(Face.Fright, d.face(Deed.Hush, 1.3f)); assertEquals(Face.Joy, d.face(Deed.Hush, 2.7f)); assertEquals(Face.Effort, d.face(Deed.Hush, 3.1f, 2)); assertEquals(Face.Fright, d.face(Deed.Hush, 3.1f))
    }

    /** What he lost has his colour, and nothing of the flag's red is left on it. */
    @Test fun dye_hisThings_noRedAndNoRope() {
        for ((n, old) in listOf("mitten" to 0, "ski_broken" to 14, "rope_cut" to 6, "lantern_lit" to 10)) { val m = Kit.model(n); val had = m.parts.sumOf { p -> p.paint.count { it == old } }; assertTrue("$n had some", had > 0); Finds.dye(n, m)
            assertEquals(n, 0, m.parts.sumOf { p -> p.paint.count { it == old } }); assertEquals(n, had, m.parts.sumOf { p -> p.paint.count { it == Paints.POSTER } }); assertEquals("$n: red", 0, m.parts.sumOf { p -> p.paint.count { it == 0 } }) }
        val other = Kit.model("lantern"); val was = other.parts.map { it.paint.toList() }; Finds.dye("lantern", other); assertEquals(was, other.parts.map { it.paint.toList() })
    }
}
