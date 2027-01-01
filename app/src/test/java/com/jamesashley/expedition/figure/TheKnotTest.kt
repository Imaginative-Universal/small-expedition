package com.jamesashley.expedition.figure

import com.jamesashley.expedition.figure.TwoLeftTest.Hill
import com.jamesashley.expedition.figure.TwoLeftTest.Reach
import com.jamesashley.expedition.sim.P3
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

/** The Knot (design/small-stories.md, B 5) from the camp to the flag, both ways, and what stays. What every story shares is tested with [TwoLeftTest]. */
class TheKnotTest {
    private fun hill(flip: Boolean = false) = Hill(flip = flip, tale = Figure.EVAN)
    private val E = Figure.EVAN; private val A = Figure.ADA; private val B = Figure.BRAM

    @Test fun step_camp_hePullsItAndShePointsAtTheSky() {
        val h = hill(); h.run(3f); assertSame(h.c.knot, h.c.story); assertTrue(h.until(12f) { h.c.knot.part == Story.Part.None })
        assertTrue("${h.seen[E]}", Deed.Test in h.seen[E]); assertTrue("${h.seen[A]}", Deed.Hurry in h.seen[A]); assertTrue("${h.worst} m/s", h.worst < 0.6f)
        assertNull(h.c.lark); for (i in 0..5) assertEquals(false, h.c.figures[i].knot); assertEquals(false, h.c.figures[E].high)
    }
    /** From whatever side the camp is looked at, the basket hides neither of the two, and both are on the ground of the camp. */
    @Test fun step_campWithABasket_hidesNeitherOfThem() {
        for (basket in listOf(false, true)) for (deg in -80..80 step 10) { val w = Math.toRadians(deg.toDouble()); val eye = P3(0.7f * kotlin.math.sin(w).toFloat(), 0.5f, 0.7f * kotlin.math.cos(w).toFloat())
            val h = Hill(tale = E, eye = eye); if (basket) h.run.basket = com.jamesashley.expedition.sim.Basket(0f, P3(0f, 0.004f, 0.036f), P3.ZERO, P3.ZERO, 0f, false); assertTrue("$deg", h.until(12f) { h.deed(A) == Deed.Hurry })
            val x = eye.x; val z = eye.z - 0.036f; val l = hypot(x, z); val e = h.c.figures[E]; val a = h.c.figures[A]; val say = "from $deg, basket $basket: ${e.x} ${e.z}, ${a.x} ${a.z}"
            for (f in listOf(e, a)) { assertTrue(say, hypot(f.x / 0.076f, f.z / 0.052f) <= 1f); if (basket) assertTrue(say, abs((f.x * z - (f.z - 0.036f) * x) / l) >= 0.024f || (f.x * x + (f.z - 0.036f) * z) / l > 0.018f) }
            assertTrue(say, hypot(e.x - a.x, e.z - a.z) > 0.024f) }
    }
    @Test fun due_onlyThatStoryIsTold() { val h = hill(); h.run(3f); for (s in listOf(h.c.two, h.c.strap, h.c.page, h.c.first)) assertFalse(s.tells); val o = Hill(); o.run(3f); assertFalse(o.c.knot.tells); for (f in o.c.figures) { assertNull(f.knot); assertNull(f.high) } }
    @Test fun step_beforeTheFork_heHasTheFirstLedgeAndSheTheSecond() {
        for (flip in listOf(false, true)) { val h = hill(flip); h.before(); h.run(3.6f); assertTrue(h.c.knot.visible); assertEquals(Deed.Tug, h.deed(E)); assertEquals(Deed.Tug, h.deed(A))
            h.run.pull = Reach(h.low, h.one.at, h.one); h.run(0.2f); assertEquals(Deed.Hop, h.deed(E)); assertEquals(Deed.Sink, h.deed(A)); h.run.pull = Reach(h.low, h.two.at, h.two); h.run(0.2f); assertEquals(Deed.Sink, h.deed(E)); assertEquals(Deed.Hop, h.deed(A)) }
    }
    @Test fun step_evansLedge_allTie_bramsComesApart_andThenEachHasAKnot() {
        val h = hill(); h.before(); h.run(3.6f); h.tie(1); h.over(1); assertTrue(h.until(4f) { h.deed(E) == Deed.Teach }); h.tick(); assertEquals(Deed.Undone, h.deed(B)); h.run(0.5f); for (i in 0..5) if (i != E && i != B) assertEquals(Rig.NAMES[i], Deed.Tie, h.deed(i))
        assertEquals("not before Bram's holds", false, h.c.figures[B].knot); assertTrue(h.until(6f) { h.c.figures[B].knot == true }); for (i in 0..5) assertEquals(Rig.NAMES[i], true, h.c.figures[i].knot); assertNotEquals(true, h.c.figures[Figure.HOB].knot); assertTrue(h.until(5f) { h.deed(E) == null })
        h.flag(1); assertTrue(h.until(4f) { h.deed(E) == Deed.Knots }); h.tick(); for (i in 0..5) assertEquals("six ropes: ${Rig.NAMES[i]}", Deed.Knots, h.deed(i)); h.run(7f); assertNull(h.deed(E)); assertEquals(true, h.c.figures[A].knot); assertEquals(false, h.c.figures[E].high)
    }
    @Test fun step_adasLedge_hePushesHisGogglesUp_andLooksDown() {
        val h = hill(); h.before(); h.run(3.6f); h.tie(2); h.over(2); h.run(0.3f); assertTrue("shut until then", h.c.figures[E].shut); assertTrue(h.until(4f) { h.deed(E) == Deed.Raise }); h.tick(); assertEquals(Deed.Onward, h.deed(A)); assertEquals(false, h.c.figures[E].high)
        assertTrue(h.until(4f) { h.c.figures[E].high == true }); assertFalse(h.c.figures[E].shut); val e = h.c.figures[E]; for (i in 0..3) if (i != A) assertTrue(Rig.NAMES[i], h.c.figures[i].z < e.z); assertTrue(h.until(6f) { h.deed(E) == null })
        h.flag(2); assertTrue(h.until(4f) { h.deed(E) == Deed.Stand }); h.run(7f); assertNull(h.deed(E)); assertEquals(true, e.high); for (i in 0..5) assertEquals(false, h.c.figures[i].knot)
    }
    @Test fun step_quickPlayer_whatStaysIsThere() { for (way in 1..2) { val h = hill(); h.before(); h.run(0.4f); h.tie(way); h.over(way); h.run(0.5f); h.flag(way); h.run(TwoLeftTest.DT * 1.5f); assertEquals(way == 1, h.c.figures[E].knot); assertEquals(way == 2, h.c.figures[E].high); assertFalse(h.c.figures[E].shut) } }
    /** Nobody else is asked about the goggles, and a story under way goes before what is worn. */
    @Test fun step_wornHigh_heIsNotAfraid() {
        for (high in listOf(false, true)) { val h = Hill(tale = -1); h.c.worn = { Worn(high = high && it == E) }; h.run(1f); var fear = 0; h.men[E].state = com.jamesashley.expedition.sim.ClimberState.Zip; h.run(0.5f) { if (h.c.figures[E].dread) fear++ }; assertEquals("goggles up: $high", !high, fear > 0) }
    }
    @Test fun step_scenes_nobodyStandsInAnybody() {
        for (way in 1..2) for (flip in listOf(false, true)) { val h = hill(flip); var least = 1f; var who = ""
            fun look(what: String) { for (a in h.c.figures) for (b in h.c.figures) if (a.id < b.id && b.id < 6) { val d = hypot(a.x - b.x, a.z - b.z); if (d < least) { least = d; who = "$what: ${Rig.NAMES[a.id]} in ${Rig.NAMES[b.id]}" } } }
            h.before(); h.run(1.5f); h.run(4f) { look("fork") }; h.tie(way); h.over(way); assertTrue(h.until(4f) { h.deed(E) != null && h.c.knot.part == Story.Part.Ledge }); h.run(4f) { look("ledge $way") }; h.run(7f); h.flag(way); h.run(1.4f); h.run(2.5f) { look("flag $way") }
            assertTrue("$who, $least m", least > 0.019f) }
    }
    @Test fun write_withAllThatIsWorn_fitsTheMesh() {
        for (way in 1..2) { val h = hill(); h.c.worn = { Worn(true, 2, strap = it == B, ring = it == A, lamp = it == Figure.DOT, knot = it < Figure.HOB, high = it == E && way == 2) }; val b = Batch(6000); var most = 0
            fun look() { b.begin(); b.eye(TwoLeftTest.EYE.x, TwoLeftTest.EYE.y, TwoLeftTest.EYE.z); for (f in h.c.figures) if (f.visible) f.write(b); most = max(most, b.count) }
            h.run(7f) { look() }; h.before(); h.run(5f) { look() }; h.tie(way); h.run(0.5f) { look() }; h.over(way); h.run(8f) { look() }; h.flag(way); h.run(5f) { look() }
            println("The Knot, way $way: at most $most quads"); assertTrue("$most", most < 3100) }
    }
}
