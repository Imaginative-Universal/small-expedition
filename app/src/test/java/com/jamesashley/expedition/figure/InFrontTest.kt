package com.jamesashley.expedition.figure

import com.jamesashley.expedition.figure.TwoLeftTest.Hill
import com.jamesashley.expedition.figure.TwoLeftTest.Reach
import com.jamesashley.expedition.sim.P3
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

/** In Front (design/small-stories.md, B 4) from the camp to the flag, both ways, and what stays. What every story shares is tested with [TwoLeftTest]. */
class InFrontTest {
    private fun hill(flip: Boolean = false) = Hill(flip = flip, tale = Figure.DOT)
    private val D = Figure.DOT; private val E = Figure.EVAN

    @Test fun step_camp_sheBarsHisWayAndHeHasALamp() {
        val h = hill(); h.run(3f); assertSame(h.c.first, h.c.story); assertTrue(h.until(12f) { h.c.first.part == Story.Part.None })
        assertTrue("${h.seen[D]}", Deed.Bar in h.seen[D]); assertTrue("${h.seen[E]}", h.seen[E].containsAll(listOf(Deed.Lend, Deed.Sink))); assertTrue("${h.worst} m/s", h.worst < 0.6f)
        assertNull(h.c.lark); assertEquals(false, h.c.figures[D].front); assertEquals(false, h.c.figures[D].light)
    }
    /** She is before him as the player sees them, and the basket and the others hide neither, from whatever side the camp is looked at. */
    @Test fun step_campWithABasket_hidesNeitherOfThem() {
        for (basket in listOf(false, true)) for (deg in -80..80 step 10) { val w = Math.toRadians(deg.toDouble()); val eye = P3(0.7f * kotlin.math.sin(w).toFloat(), 0.5f, 0.7f * kotlin.math.cos(w).toFloat())
            val h = Hill(tale = D, eye = eye); if (basket) h.run.basket = com.jamesashley.expedition.sim.Basket(0f, P3(0f, 0.004f, 0.036f), P3.ZERO, P3.ZERO, 0f, false); assertTrue("$deg", h.until(12f) { h.deed(D) == Deed.Bar })
            val x = eye.x; val z = eye.z - 0.036f; val l = hypot(x, z)
            fun aside(f: Figure): Float { return (f.x * z - (f.z - 0.036f) * x) / l }
            fun before(f: Figure): Float { return (f.x * x + (f.z - 0.036f) * z) / l }
            val d = h.c.figures[D]; val e = h.c.figures[E]; val say = "from $deg, basket $basket: ${d.x} ${d.z}, ${e.x} ${e.z}"
            assertTrue(say, before(d) - before(e) > 0.018f); for (f in listOf(d, e)) { assertTrue(say, hypot(f.x / 0.076f, f.z / 0.052f) <= 1f); if (basket) assertTrue(say, abs(aside(f)) >= (if (f === e) 0.024f else 0.027f) || before(f) > 0.018f) }
            assertTrue(h.until(12f) { h.c.first.part == Story.Part.None }); assertTrue(Deed.Sink in h.seen[E]) }
    }
    /** Neither is he behind the haul rope, to whichever side it runs up: he is on the other side, or before the basket. */
    @Test fun step_campWithABasket_theRopeIsNotAcrossHim() {
        for (to in listOf(-0.35f, 0.35f)) for (deg in -80..80 step 10) { val w = Math.toRadians(deg.toDouble()); val eye = P3(0.7f * kotlin.math.sin(w).toFloat(), 0.5f, 0.7f * kotlin.math.cos(w).toFloat()); val h = Hill(tale = D, eye = eye)
            h.run.basket = com.jamesashley.expedition.sim.Basket(0f, P3(0f, 0.004f, 0.036f), P3(to, 0.4f, -0.05f), P3.ZERO, 0f, false); assertTrue("$to, $deg", h.until(12f) { h.deed(D) == Deed.Bar }); val z = eye.z - 0.036f; val l = hypot(eye.x, z); val e = h.c.figures[E]
            val aside = (e.x * z - (e.z - 0.036f) * eye.x) / l; val before = (e.x * eye.x + (e.z - 0.036f) * z) / l; val rope = (to * z + 0.086f * eye.x) / l; assertTrue("rope to $to, from $deg: ${e.x} ${e.z}", abs(rope) < 0.05f || aside * rope < 0f || before > 0.006f) }
    }
    @Test fun due_onlyThatStoryIsTold() { val h = hill(); h.run(3f); for (s in listOf(h.c.two, h.c.strap, h.c.page)) assertFalse(s.tells); val o = Hill(); o.run(3f); assertFalse(o.c.first.tells); assertNull(o.c.figures[D].front); assertNull(o.c.figures[D].light) }
    @Test fun step_beforeTheFork_sheHasTheFirstLedgeAndHeTheSecond() {
        for (flip in listOf(false, true)) { val h = hill(flip); h.before(); h.run(3.6f); assertTrue(h.c.first.visible); assertEquals(Deed.Tug, h.deed(D)); assertEquals(Deed.Tug, h.deed(E))
            h.run.pull = Reach(h.low, h.one.at, h.one); h.run(0.2f); assertEquals(Deed.Hop, h.deed(D)); assertEquals(Deed.Sink, h.deed(E)); h.run.pull = Reach(h.low, h.two.at, h.two); h.run(0.2f); assertEquals(Deed.Sink, h.deed(D)); assertEquals(Deed.Hop, h.deed(E)) }
    }
    @Test fun step_dotsLedge_sheIsAloneAtTheRim_andEverybodyIsBehindHer() {
        val h = hill(); h.before(); h.run(3.6f); h.tie(1); h.over(1); assertTrue(h.until(3f) { h.deed(D) == Deed.Brave }); h.run(1.2f); assertEquals(Deed.Lend, h.deed(E)); assertEquals(false, h.c.figures[D].front)
        val d = h.c.figures[D]; for (f in h.c.figures) if (f.id < 6 && f !== d) { assertTrue(Rig.NAMES[f.id], f.z < d.z); assertTrue(Rig.NAMES[f.id], hypot(f.x - d.x, f.z - d.z) > 0.036f) }
        assertTrue(h.until(4f) { h.c.figures[D].front == true }); assertTrue(h.until(4f) { h.deed(D) == null })
        h.flag(1); assertTrue(h.until(3f) { h.deed(D) == Deed.Wide }); h.run(1f); assertEquals(Deed.Hooray, h.deed(E)); for (f in h.c.figures) if (f.id < 6 && f !== d) assertTrue(Rig.NAMES[f.id], f.z < d.z); h.run(6f); assertNull(h.deed(D)); assertEquals(true, d.front); assertEquals(false, d.light)
    }
    @Test fun step_evansLedge_theOthersLineUpBehindTheLamp() {
        val h = hill(); h.before(); h.run(3.6f); h.tie(2); h.over(2); assertTrue(h.until(4f) { h.deed(E) == Deed.Lend }); assertEquals(1, h.c.figures[E].let { h.tick(); it.deedN }); assertTrue(h.until(3f) { h.deed(D) == Deed.Bear }); h.run(1.6f)
        for (f in h.c.figures) if (f.id < 6 && f.id != D) assertEquals(Rig.NAMES[f.id], Deed.File, h.deed(f.id)); val row = h.c.figures.filter { it.id < 6 }.sortedBy { it.x }; assertTrue("she is at its head", row.first().id == D || row.last().id == D); for (i in 1..5) assertTrue(row[i].x - row[i - 1].x > 0.019f)
        assertEquals(true, h.c.figures[D].light); assertTrue(h.until(5f) { h.deed(D) == null })
        h.flag(2); assertTrue(h.until(3f) { h.deed(D) == Deed.Shine }); var most = 0; val was = HashSet<Int>(); h.run(6.5f) { val l = h.c.figures.filter { it.lit > 0.9f }; most = max(most, l.size); for (f in l) was += f.id }
        assertEquals("each face", setOf(0, 1, 2, 4, 5), was); assertEquals("one at a time", 1, most); assertNull(h.deed(D)); assertEquals(true, h.c.figures[D].light); assertEquals(false, h.c.figures[D].front); for (f in h.c.figures) assertEquals(0f, f.lit, 0f)
    }
    @Test fun step_quickPlayer_theLampIsThere() { val h = hill(); h.before(); h.run(0.4f); h.tie(2); h.over(2); h.run(0.5f); h.flag(2); h.run(TwoLeftTest.DT * 1.5f); assertEquals(true, h.c.figures[D].light) }
    /** What stays of her own way: at a ledge she waits before the others, and goes when a rope is tied there; not in the camp, and nobody else. */
    @Test fun step_wornFront_sheWaitsAtTheRim_untilARopeIsTied() {
        val h = Hill(tale = -1); h.c.worn = { Worn(front = it == D) }; val d = h.c.figures[D]; val o = Hill(tale = -1); o.c.worn = { Worn.NONE }; for (i in 0 until 400) { h.tick(); o.tick(); assertEquals("not in the camp", o.c.figures[D].z, d.z, 0f) }
        // [Hill.on] puts them there from the middle of a pastime: with her habit nobody is faster than without it, and from then on nobody hurries.
        for (i in listOf(h, o)) { i.worst = 0f; i.run.leg = 1; i.on(i.low); i.run(0.5f) }; assertEquals(o.worst, h.worst, 0.05f); h.worst = 0f; h.run(4.5f); for (f in h.c.figures) if (f.id < 6 && f !== d) { assertTrue("${Rig.NAMES[f.id]} ${f.z}, ${d.z}", f.z < d.z); assertTrue(hypot(f.x - d.x, f.z - d.z) > 0.019f) }
        assertTrue("beside the ring", hypot(d.x - h.low.at.x, d.z - h.low.at.z) > 0.03f)
        h.run.ropes = listOf(TwoLeftTest.Cord(h.low, h.one)); h.run(3f); assertTrue(hypot(d.x - h.men[D].at.x, d.z - h.men[D].at.z) < 0.012f); assertTrue("${h.worst} m/s", h.worst < 0.6f)
    }
    @Test fun step_scenes_nobodyStandsInAnybody() {
        for (way in 1..2) for (flip in listOf(false, true)) { val h = hill(flip); var least = 1f; var who = ""
            fun look(what: String) { for (a in h.c.figures) for (b in h.c.figures) if (a.id < b.id && b.id < 6) { val d = hypot(a.x - b.x, a.z - b.z); if (d < least) { least = d; who = "$what: ${Rig.NAMES[a.id]} in ${Rig.NAMES[b.id]}" } } }
            h.before(); h.run(1.5f); h.run(4f) { look("fork") }; h.tie(way); h.over(way); h.run(if (way == 1) 1.2f else 4.2f); h.run(2f) { look("ledge $way") }; h.run(7f); h.flag(way); h.run(1.4f); h.run(2.5f) { look("flag $way") }
            assertTrue("$who, $least m", least > 0.019f) }
    }
    @Test fun write_withAllThatIsWorn_fitsTheMesh() {
        for (way in 1..2) { val h = hill(); h.c.worn = { Worn(true, 2, strap = it == Figure.BRAM, roll = it == D, ring = it == Figure.ADA, front = it == D && way == 1, lamp = it == D && way == 2) }; val b = Batch(6000); var most = 0
            fun look() { b.begin(); b.eye(TwoLeftTest.EYE.x, TwoLeftTest.EYE.y, TwoLeftTest.EYE.z); for (f in h.c.figures) if (f.visible) f.write(b); most = max(most, b.count) }
            h.run(7f) { look() }; h.before(); h.run(5f) { look() }; h.tie(way); h.run(0.5f) { look() }; h.over(way); h.run(8f) { look() }; h.flag(way); h.run(5f) { look() }
            println("In Front, way $way: at most $most quads"); assertTrue("$most", most < 3100) }
    }
}
