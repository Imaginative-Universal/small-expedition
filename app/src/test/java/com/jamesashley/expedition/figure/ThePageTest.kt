package com.jamesashley.expedition.figure

import com.jamesashley.expedition.figure.TwoLeftTest.Hill
import com.jamesashley.expedition.figure.TwoLeftTest.Reach
import com.jamesashley.expedition.sim.P3
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.max

/** The Page (design/small-stories.md, B 1) from the camp to the flag, both ways. What every story shares is tested with [TwoLeftTest]. */
class ThePageTest {
    private fun hill(flip: Boolean = false) = Hill(flip = flip, tale = Figure.ADA)
    private val A = Figure.ADA; private val F = Figure.FITZ

    @Test fun step_camp_heHoldsItOutAndSheDoesNotLookUp() {
        val h = hill(); h.run(3f); assertSame(h.c.page, h.c.story); assertTrue(h.until(12f) { h.c.page.part == Story.Part.None })
        assertTrue("${h.seen[A]}", Deed.Write in h.seen[A]); assertTrue("${h.seen[F]}", h.seen[F].containsAll(listOf(Deed.Proffer, Deed.Shrug))); assertFalse(Deed.Halt in h.seen[A]); assertTrue("${h.worst} m/s", h.worst < 0.6f)
        assertNull(h.c.lark); assertEquals(false, h.c.figures[A].pencil); assertEquals(false, h.c.figures[A].ring)
    }
    /** Where the load is hauled up, its basket stands before the middle of the camp: they tell it where the player sees both, from whatever side the camp is looked at. */
    @Test fun step_campWithABasket_hidesNeitherOfThem() {
        for (deg in -80..80 step 10) { val w = Math.toRadians(deg.toDouble()); val eye = P3(0.7f * kotlin.math.sin(w).toFloat(), 0.5f, 0.7f * kotlin.math.cos(w).toFloat())
            val h = Hill(tale = Figure.ADA, eye = eye); h.run.basket = com.jamesashley.expedition.sim.Basket(0f, P3(0f, 0.004f, 0.036f), P3.ZERO, P3.ZERO, 0f, false); assertTrue("$deg", h.until(12f) { h.deed(F) == Deed.Proffer })
            val b = h.run.basket!!.at; val x = eye.x - b.x; val z = eye.z - b.z; val l = kotlin.math.hypot(x, z)
            fun aside(f: Figure): Float { return ((f.x - b.x) * z - (f.z - b.z) * x) / l }
            val a = h.c.figures[A]; val m = h.c.figures[F]
            for (f in listOf(a, m)) { val before = ((f.x - b.x) * x + (f.z - b.z) * z) / l; val say = "from $deg: ${Rig.NAMES[f.id]} at ${f.x} ${f.z}"; assertTrue(say, kotlin.math.abs(aside(f)) >= 0.027f || before > 0.018f); assertTrue(say, kotlin.math.hypot(f.x / 0.076f, f.z / 0.052f) <= 1f) }
            assertTrue("from $deg: beside each other", kotlin.math.abs(aside(a) - aside(m)) > 0.026f); h.run(1f)
            for (o in h.c.figures) if (o.id < 6 && o.id != A && o.id != F) for (f in listOf(a, m)) { val front = ((o.x - f.x) * x + (o.z - f.z) * z) / l; assertFalse("from $deg: ${Rig.NAMES[o.id]} before ${Rig.NAMES[f.id]}", front > 0f && kotlin.math.abs(aside(o) - aside(f)) < 0.018f) }
            assertTrue(h.until(12f) { h.c.page.part == Story.Part.None }); assertTrue(Deed.Shrug in h.seen[F]) }
    }
    @Test fun due_onlyThatStoryIsTold() { val h = hill(); h.run(3f); assertFalse(h.c.two.tells); assertFalse(h.c.strap.tells); val o = Hill(); o.run(3f); assertFalse(o.c.page.tells); assertNull(o.c.figures[A].pencil); assertNull(o.c.figures[A].ring) }
    @Test fun step_beforeTheFork_sheHasTheFirstLedgeAndHeTheSecond() {
        for (flip in listOf(false, true)) { val h = hill(flip); h.before(); h.run(3.6f); assertTrue(h.c.page.visible); assertEquals(Deed.Tug, h.deed(A)); assertEquals(Deed.Tug, h.deed(F))
            h.run.pull = Reach(h.low, h.one.at, h.one); h.run(0.2f); assertEquals(Deed.Hop, h.deed(A)); assertEquals(Deed.Sink, h.deed(F)); h.run.pull = Reach(h.low, h.two.at, h.two); h.run(0.2f); assertEquals(Deed.Sink, h.deed(A)); assertEquals(Deed.Hop, h.deed(F)) }
    }
    @Test fun step_adasLedge_sheWritesCountsAndWritesAndHeDrinksIt() {
        val h = hill(); h.before(); h.run(3.6f); h.tie(1); h.over(1); assertTrue(h.until(3f) { h.deed(A) == Deed.Write }); assertTrue(h.until(3f) { h.deed(A) == Deed.Tally }); assertEquals(Deed.Sip, h.deed(F)); assertEquals(false, h.c.figures[A].pencil)
        assertTrue(h.until(3f) { h.deed(A) == Deed.Write }); assertTrue(h.until(3f) { h.c.figures[A].pencil == true }); assertEquals("the mitten is at the hood", Deed.Tuck, h.deed(A)); assertTrue(h.until(4f) { h.deed(A) == null })
        h.flag(1); assertTrue(h.until(3f) { h.deed(A) == Deed.Leaf }); assertEquals("the full one", 0, h.c.figures[A].deedN); assertEquals(Deed.Drained, h.deed(F)); h.run(6f); assertNull(h.deed(A)); assertEquals(true, h.c.figures[A].pencil); assertEquals(false, h.c.figures[A].ring)
    }
    @Test fun step_fitzsLedge_theTinIsOnTheBookAndTheySitDown() {
        val h = hill(); h.before(); h.run(3.6f); h.tie(2); h.over(2); assertTrue(h.until(4f) { h.deed(F) == Deed.Settle }); assertEquals("she writes on", Deed.Write, h.deed(A)); h.run(ThePage.LANDS + 0.05f); assertEquals(Deed.Halt, h.deed(A)); assertEquals(false, h.c.figures[A].ring)
        assertTrue(h.until(4f) { h.deed(A) == Deed.Sup }); assertEquals(Deed.Sup, h.deed(F)); h.tick(); assertEquals(true, h.c.figures[A].ring); h.run(5f); assertNull(h.deed(A))
        h.flag(2); assertTrue(h.until(3f) { h.deed(A) == Deed.Leaf }); assertEquals("the stained one", 1, h.c.figures[A].deedN); assertEquals(Deed.Cheers, h.deed(F)); h.run(6f); assertEquals(true, h.c.figures[A].ring); assertEquals(false, h.c.figures[A].pencil)
    }
    /** Who is quicker than the scenes still gets what was chosen. */
    @Test fun step_quickPlayer_theRingIsThere() { val h = hill(); h.before(); h.run(0.4f); h.tie(2); h.over(2); h.run(0.5f); h.flag(2); h.run(TwoLeftTest.DT * 1.5f); assertEquals(true, h.c.figures[A].ring) }
    @Test fun step_scenes_nobodyStandsInAnybody() {
        for (way in 1..2) for (flip in listOf(false, true)) { val h = hill(flip); var least = 1f; var who = ""
            fun look(what: String) { for (a in h.c.figures) for (b in h.c.figures) if (a.id < b.id && b.id < 6) { val d = kotlin.math.hypot(a.x - b.x, a.z - b.z); if (d < least) { least = d; who = "$what: ${Rig.NAMES[a.id]} in ${Rig.NAMES[b.id]}" } } }
            h.before(); h.run(1.5f); h.run(4f) { look("fork") }; h.tie(way); h.over(way); h.run(1.2f); h.run(3f) { look("ledge $way") }; h.run(6f); h.flag(way); h.run(1.4f); h.run(2.5f) { look("flag $way") }
            assertTrue("$who, $least m", least > 0.019f) }
    }
    @Test fun write_withAllThatIsWorn_fitsTheMesh() {
        for (way in 1..2) { val h = hill(); h.c.worn = { Worn(true, 2, strap = it == Figure.BRAM, roll = it == Figure.DOT, pencil = it == A && way == 1, ring = it == A && way == 2) }; val b = Batch(6000); var most = 0
            fun look() { b.begin(); b.eye(TwoLeftTest.EYE.x, TwoLeftTest.EYE.y, TwoLeftTest.EYE.z); for (f in h.c.figures) if (f.visible) f.write(b); most = max(most, b.count) }
            h.run(7f) { look() }; h.before(); h.run(5f) { look() }; h.tie(way); h.run(0.5f) { look() }; h.over(way); h.run(8f) { look() }; h.flag(way); h.run(5f) { look() }
            println("The Page, way $way: at most $most quads"); assertTrue("$most", most < 3100) }
    }
}
