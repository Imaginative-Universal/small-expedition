package com.jamesashley.expedition.figure

import com.jamesashley.expedition.figure.CastTest.Fake
import com.jamesashley.expedition.figure.CastTest.Man
import com.jamesashley.expedition.sim.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.max

/** The stories of any mountain and Free Climb's own: which mountain tells what, that each is played, and that it is over in the frame somebody is wanted. */
class LarksTest {
    private val dt = 1f / 72f
    /** Where the rules have them in the camp, mm to the right and outward: Party's slots. */
    private val slots = listOf(30.1f to -13.7f, -43.4f to 34.1f, 1.8f to -17.1f, 61.4f to -8.7f, -59.2f to 39.3f, 37.5f to -44.2f)
    private class Shelf(override val id: Int, override val at: P3) : Anchor { override val kind = AnchorKind.Stone; override val normal = P3.UP; override val real = false; override val flag = 0; override val planted = false }
    private class Cord(override val a: Anchor, override val b: Anchor) : Rope {
        override val id = 1; override val fixed = false; override val loose = false; override val held = false; override val exposure = 1f; override val sway = 0f; override val tug = 0f; override val length = 0.4f; override val steepest = 0f; override val climbable = true
        override fun slope(t: Float) = 0f; override fun point(t: Float, out: FloatArray, o: Int) { val p = a.at + (b.at - a.at) * t; out[o] = p.x; out[o + 1] = p.y; out[o + 2] = p.z }
    }
    private fun mountain(id: Int, seed: Int, ideas: Set<Idea> = emptySet(), more: List<P3> = emptyList()) = Level(id, "", ideas, Sky.Dawn, seed, listOf(LedgeSpec("camp", P3.ZERO)) + more.mapIndexed { i, p -> LedgeSpec("$i", p) }, emptyList(), listOf(Leg("camp", 1f, emptyList(), basket = Idea.Haul in ideas)))
    /** A seed that tells [k]. */
    private fun seed(k: Lark) = (0..200).first { Larks.of(mountain(0, it)) == k }

    private inner class Party(level: Level) {
        val men = slots.mapIndexed { i, s -> Man(i, at = P3(s.first * 0.001f, 0f, s.second * 0.001f)) }; val r = Fake(men); val c = Cast(Kit.rigs); val seen = Array(6) { LinkedHashSet<Deed>() }; var worst = 0f; private val was = arrayOfNulls<P3>(6)
        val camp = Shelf(0, P3.ZERO)
        init { r.level = level; r.anchors = listOf(camp); r.tied = camp }
        fun tick() { c.step(r, dt, 0.1f, 0.35f, 0.6f); for (f in c.figures) if (f.id < 6) { c.tale(f.id)?.let { seen[f.id] += it }; val p = P3(f.x, f.y, f.z); was[f.id]?.let { worst = max(worst, it.to(p) / dt) }; was[f.id] = p } }
        fun run(s: Float) { for (i in 0 until (s / dt).toInt()) tick() }
        fun until(limit: Float, what: () -> Boolean): Boolean { var s = 0f; while (s < limit) { if (what()) return true; tick(); s += dt }; return what() }
    }
    private fun lark(k: Lark) = Party(mountain(0, seed(k)))
    private fun fork() = Party(mountain(3, 1, more = listOf(P3(0.2f, 0.05f, 0f), P3(-0.2f, 0.08f, 0f)))).also { it.r.leg = 1 }
    private fun night() = Party(mountain(5, 1, setOf(Idea.Night)))

    // ---- which

    @Test fun of_mountainsInARow_neverTheSameTwiceAndMostOfThemInTen() {
        val all = listOf(emptySet(), setOf(Idea.Wind), setOf(Idea.Haul), setOf(Idea.Haul, Idea.Wind)); var rare = 0
        for (s in 0 until 900) for (a in all) { val one = Larks.of(mountain(0, s, a)); assertNotNull(one); for (b in all) assertNotEquals("seed $s", one, Larks.of(mountain(0, s + 1, b))) }
        for (s in 0 until 900) { if (Larks.of(mountain(0, s)) == Lark.Guest) rare++; if (s % 10 == 0) assertTrue("from $s", (s until s + 10).map { Larks.of(mountain(0, it)) }.toSet().size >= 5) }
        assertEquals(900 / Larks.RARE, rare)
    }
    @Test fun of_expedition_nothing() { for (id in 1..8) for (s in 0..40) assertNull(Larks.of(mountain(id, s))) }

    // ---- played

    @Test fun step_keepAway_allThrowItAndBramHasItInTheEnd() {
        val p = lark(Lark.Keep); val had = HashSet<Int>(); for (i in 0 until 9 * 72) { p.tick(); if (!p.c.capFlies) had += p.c.capOn; assertEquals("one cap", 1, p.c.figures.count { it.cap > 0 }) }
        assertEquals(setOf(Figure.BRAM, Figure.DOT, Figure.CORA, Figure.ADA), had); assertEquals(Figure.BRAM, p.c.capOn); assertTrue(p.seen[Figure.BRAM].containsAll(listOf(Deed.Leap, Deed.Hooray))); assertTrue("${p.worst} m/s", p.worst < 0.6f)
    }

    @Test fun step_tower_threeStoreysThenAHeap() {
        val p = lark(Lark.Tower); assertTrue(p.until(6f) { p.c.figures[Figure.DOT].let { it.deed == Deed.Top && it.y > 0.045f * Figure.MAN } }); p.run(0.8f); val f = p.c.figures; assertEquals(2, f.count { it.id < 6 && it.y in 0.020f * Figure.MAN..0.030f * Figure.MAN }); assertEquals(3, f.count { it.id < 6 && it.y < 0.004f })
        assertTrue("no heap", p.until(5f) { f[Figure.DOT].deed == Deed.Heap }); p.run(0.3f); assertTrue("${f.map { it.y * 1000 }}", f.all { it.id >= 6 || it.y < 0.004f }); assertTrue("${p.worst} m/s", p.worst < 1.2f); p.run(4f); for (m in p.men) assertTrue(P3(f[m.id].x, f[m.id].y, f[m.id].z).to(m.at) < 0.0035f)
    }

    @Test fun step_tower_waitsForThoseStillInTheTent() {
        val p = lark(Lark.Tower); for (i in 3..5) p.men[i].state = ClimberState.Tent; p.run(2f); assertEquals(Deed.Base, p.c.figures[Figure.ADA].deed); assertTrue(p.c.figures.none { it.deed == Deed.Top }); for (i in 3..5) p.men[i].state = ClimberState.Wait; assertTrue(p.until(4f) { p.c.figures[Figure.DOT].deed == Deed.Top })
    }

    @Test fun step_fork_twoArgueOnceAndOnlyWhileThereIsNoWay() {
        val p = fork(); assertTrue(p.until(4f) { p.c.figures.count { it.deed == Deed.Mine } == 2 }); assertEquals(1, p.c.figures.count { it.deed == Deed.Between }); p.run(12f); assertTrue(p.c.figures.none { it.deed == Deed.Mine }); assertEquals(2, p.seen.count { Deed.Mine in it })
        val q = fork(); q.r.wires = listOf(Cord(q.camp, Shelf(1, P3(0.2f, 0.05f, 0f)))); q.run(6f); assertTrue(q.seen.none { Deed.Mine in it }); val one = Party(mountain(3, 1, more = listOf(P3(0.2f, 0.05f, 0f)))).also { it.r.leg = 1 }; one.run(6f); assertTrue(one.seen.none { Deed.Mine in it })
    }

    @Test fun step_night_lanternIsSharedAndHeldOutToWhoeverIsLost() {
        val p = night(); assertTrue("after the shadows", p.until(16f) { p.c.figures[Figure.FITZ].deed == Deed.Lamp && p.c.figures.count { it.deed == Deed.Warmth } == 2 })
        val m = p.men[0]; m.state = ClimberState.Freeze; m.rope = 1; m.at = P3(0.25f, 0.05f, 0f); p.run(1f); val f = p.c.figures[Figure.FITZ]; assertEquals(Deed.Lamp, f.deed); assertEquals(0, p.c.figures.count { it.deed == Deed.Warmth }); assertTrue("he looks at ${f.faceX}, ${f.faceZ}", f.faceX > 0f)
        val day = Party(mountain(3, 1)); day.run(5f); assertTrue(day.seen.none { Deed.Lamp in it })
    }

    @Test fun step_windAndBasket_theOldTalesComeAgain() {
        val p = Party(mountain(0, 4, setOf(Idea.Wind))); assertEquals(Lark.Cap, Larks.of(p.r.level!!)); p.run(1f); assertEquals(Figure.BRAM, p.c.capOn); var flown = false; for (i in 0 until 180) { p.r.gust = Gust(GustStage.Warn, i * dt, -1, 1f); p.tick(); flown = flown || p.c.capFlies }; assertTrue(flown); assertNotEquals(Figure.BRAM, p.c.capOn)
        val q = Party(mountain(0, 4, setOf(Idea.Haul))); assertEquals(Lark.King, Larks.of(q.r.level!!)); q.r.basket = Basket(0f, P3(0f, 0.005f, 0.036f), P3(0f, 0.13f, 0.085f), P3.ZERO, 0f, false); q.run(5f); assertTrue(Deed.King in q.seen[Figure.FITZ]); assertTrue(Deed.Heft in q.seen[Figure.BRAM]); assertEquals(0f, q.c.figures[Figure.FITZ].bandage, 0f)
    }

    @Test fun step_guest_hidesFromThemAndSitsOutsideOnceTheyAreGone() {
        val p = lark(Lark.Guest); assertTrue(p.until(4f) { p.c.guestSeen }); assertTrue(p.until(4f) { p.c.figures.any { it.deed == Deed.Alarm } }); p.run(0.6f); assertFalse("gone when they look", p.c.guestSeen)
        for (m in p.men) { m.state = ClimberState.Walk; m.rope = 1; m.at = P3(0.3f + 0.03f * m.id, 0.1f, 0f) }; p.run(3f); assertTrue(p.c.guestSeen); p.run(20f); assertTrue("stays", p.c.guestSeen); assertEquals("drawn once", 1, p.c.figures.count { it.guest != null })
        p.men[0].state = ClimberState.Wait; p.men[0].rope = -1; p.men[0].at = P3(0.03f, 0f, 0f); p.run(0.7f); assertFalse("somebody is back", p.c.guestSeen)
        val other = lark(Lark.Keep); for (i in 0 until 6 * 72) { other.tick(); assertFalse(other.c.guestSeen) }
    }

    // ---- broken off

    @Test fun step_wantedInTheMiddle_leavesItInThatFrame() {
        val calls: List<Pair<String, (Party, Man) -> Unit>> = listOf("walk" to { _, m -> m.state = ClimberState.Walk; m.rope = 9 }, "fall" to { _, m -> m.state = ClimberState.Fall }, "ride" to { _, m -> m.state = ClimberState.Ride; m.clock = 1f }, "gust" to { p, _ -> p.r.gust = Gust(GustStage.Warn, 0f, -1, 1f) }, "summit" to { p, _ -> p.r.result = Result(1, BooleanArray(7) { true }, 0f, 9f, false) })
        val parts: List<Pair<Deed, () -> Party>> = listOf(Deed.Leap, Deed.Fling, Deed.Laugh, Deed.Hooray).map { it to { lark(Lark.Keep) } } + listOf(Deed.Base, Deed.Mid, Deed.Top, Deed.Heap).map { it to { lark(Lark.Tower) } } + listOf(Deed.Mine, Deed.Between).map { it to { fork() } } + listOf(Deed.Lamp, Deed.Warmth).map { it to { night() } }
        for ((what, call) in calls) for ((d, make) in parts) {
            val p = make(); assertTrue("$d is never played", p.until(9f) { p.c.figures.any { it.deed == d && it.deedT > 0.25f } }); val f = p.c.figures.first { it.deed == d && it.deedT > 0.25f }; val m = p.men[f.id]; val high = f.y; p.worst = 0f; call(p, m); p.tick()
            assertTrue("$d, $what: goes on", f.deed == null || !f.deed!!.tale); assertNull("$d, $what", p.c.tale(f.id)); if (!f.boxed) assertEquals("$d, $what: still in hand", 0, f.toys)
            // The others of it too, or the tower stands on nobody.
            p.tick(); if (d != Deed.Lamp && d != Deed.Warmth) assertTrue("$d, $what: the others go on", p.c.figures.none { it.id < 6 && p.c.tale(it.id) == d })
            if (what != "summit") { p.run(if (what == "gust") 1.6f else 0.5f); assertTrue("$d, $what: ${P3(f.x, f.y, f.z).to(m.at) * 1000} mm away", P3(f.x, f.y, f.z).to(m.at) < 0.0035f) }; assertTrue("$d, $what: ${p.worst} m/s from ${high * 1000} mm", p.worst < 1.6f)
        }
    }

    /** Only drawing: the rules' own people are not touched, and it fits. */
    @Test fun step_stories_leaveTheRulesAloneAndFitTheMesh() {
        var most = 0; val b = Batch(3400); for (p in Lark.entries.map { lark(if (it == Lark.King || it == Lark.Cap) Lark.Guest else it) } + fork() + night()) { val at = p.men.map { it.at }
            for (i in 0 until 9 * 72) { p.tick(); if (i % 5 == 0) { b.begin(); b.eye(0.1f, 0.35f, 0.6f); for (f in p.c.figures) f.write(b); most = max(most, b.count + b.lost) } }; for ((i, m) in p.men.withIndex()) { assertSame(at[i], m.at); assertEquals(ClimberState.Wait, m.state); assertEquals(-1, m.rope) } }
        println("Free Climb's: at most $most quads"); assertTrue("$most", most <= 3400)
    }
}
