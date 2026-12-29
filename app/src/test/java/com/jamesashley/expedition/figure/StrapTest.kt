package com.jamesashley.expedition.figure

import com.jamesashley.expedition.figure.TwoLeftTest.Hill
import com.jamesashley.expedition.figure.TwoLeftTest.Reach
import com.jamesashley.expedition.sim.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.max

/** The Strap (design/small-stories.md, B 2) from the camp to the flag, both ways. What every story shares is tested with [TwoLeftTest]. */
class StrapTest {
    private fun hill(flip: Boolean = false) = Hill(flip = flip, tale = Figure.BRAM)
    private val B = Figure.BRAM; private val D = Figure.DOT

    @Test fun step_camp_itFallsOutAndIsStuffedBackAndSheHasSeenIt() {
        val h = hill(); var lay = false; assertTrue(h.until(14f) { if (h.c.strap.visible) lay = true; h.c.strap.part == Story.Part.None && h.time > 1f }); assertTrue("the bedroll was on the ground", lay); assertFalse(h.c.strap.visible)
        assertTrue("${h.seen[B]}", h.seen[B].containsAll(listOf(Deed.Snap, Deed.Gape, Deed.Stuff, Deed.Shrug))); assertTrue("${h.seen[D]}", h.seen[D].containsAll(listOf(Deed.Gape, Deed.Peek, Deed.Want))); assertTrue("${h.worst} m/s", h.worst < 0.6f)
        assertNull(h.c.lark); assertEquals(false, h.c.figures[B].strap); assertEquals(false, h.c.figures[D].roll)
    }
    /** One mountain, one story: Evan keeps his mitten, and the other way about. */
    @Test fun due_onlyThatStoryIsTold() {
        val h = hill(); h.run(3f); assertSame(h.c.strap, h.c.story); assertFalse(h.c.two.tells); assertNull(h.c.figures[Figure.EVAN].hand); assertFalse(Deed.Hide in h.seen[Figure.EVAN])
        val o = Hill(); o.run(3f); assertSame(o.c.two, o.c.story); assertNull(o.c.figures[B].strap); assertFalse(Deed.Snap in o.seen[B])
        val n = Hill(tale = -1); n.run(3f); assertNull(n.c.story)
    }
    @Test fun step_beforeTheFork_heHasTheFirstLedgeAndSheTheSecond() {
        for (flip in listOf(false, true)) { val h = hill(flip); h.before(); h.run(3.6f); assertTrue(h.c.strap.visible); assertEquals(Deed.Tug, h.deed(B)); assertEquals(Deed.Tug, h.deed(D))
            h.run.pull = Reach(h.low, h.one.at, h.one); h.run(0.2f); assertEquals(Deed.Hop, h.deed(B)); assertEquals(Deed.Sink, h.deed(D)); h.run.pull = Reach(h.low, h.two.at, h.two); h.run(0.2f); assertEquals(Deed.Sink, h.deed(B)); assertEquals(Deed.Hop, h.deed(D)) }
    }
    @Test fun step_bramsLedge_itIsSewnAndHolds() {
        val h = hill(); h.before(); h.run(3.6f); h.tie(1); h.over(1); assertTrue(h.until(3f) { h.deed(B) == Deed.Sew }); assertEquals(false, h.c.figures[B].strap); h.run(Strap.MENDED + 0.1f); assertEquals(true, h.c.figures[B].strap); assertEquals(Deed.Hoist, h.deed(B))
        assertTrue(h.until(6f) { h.deed(B) == null }); assertTrue(Deed.Hooray in h.seen[D]); h.flag(1); assertTrue(h.until(3f) { h.deed(B) == Deed.Rest }); h.run(1f); assertEquals(Deed.Hop, h.deed(D)); h.run(5f); assertNull(h.deed(B)); assertEquals(true, h.c.figures[B].strap); assertEquals(false, h.c.figures[D].roll)
    }
    @Test fun step_dotsLedge_aSpoonFirstAndThenTheBedroll() {
        val h = hill(); h.before(); h.run(3.6f); h.tie(2); h.over(2); assertTrue(h.until(3f) { h.deed(B) == Deed.Give }); assertEquals(0, h.c.figures[B].deedN); h.run(3f); assertEquals(1, h.c.figures[B].deedN); assertEquals(false, h.c.figures[D].roll)
        assertTrue(h.until(3f) { h.c.figures[D].roll == true }); assertEquals(Deed.Hooray, h.deed(D)); h.run(4f); h.flag(2); assertTrue(h.until(3f) { h.deed(D) == Deed.Perch }); h.run(0.2f); assertEquals("she sits on it", false, h.c.figures[D].roll); assertEquals(Deed.Idle, h.deed(B)); h.run(6f); assertEquals(true, h.c.figures[D].roll); assertEquals(false, h.c.figures[B].strap)
    }
    /** Who is quicker than the scenes still gets what was chosen. */
    @Test fun step_quickPlayer_theBedrollIsHers() { val h = hill(); h.before(); h.run(0.4f); h.tie(2); h.over(2); h.run(0.5f); h.flag(2); h.run(DT * 1.5f); assertEquals(true, h.c.figures[D].roll) }
    @Test fun step_scenes_nobodyStandsInAnybody() {
        for (way in 1..2) for (flip in listOf(false, true)) { val h = hill(flip); var least = 1f; var who = ""
            fun look(what: String) { for (a in h.c.figures) for (b in h.c.figures) if (a.id < b.id && b.id < 6) { val d = kotlin.math.hypot(a.x - b.x, a.z - b.z); if (d < least) { least = d; who = "$what: ${Rig.NAMES[a.id]} in ${Rig.NAMES[b.id]}" } } }
            h.before(); h.run(1.5f); h.run(4f) { look("fork") }; h.tie(way); h.over(way); h.run(1.2f); h.run(3f) { look("ledge $way") }; h.run(6f); h.flag(way); h.run(1.4f); h.run(2.5f) { look("flag $way") }
            assertTrue("$who, $least m", least > 0.019f) }
    }
    @Test fun write_withThePackAndTheBedroll_fitsTheMesh() {
        for (way in 1..2) { val h = hill(); h.c.worn = { Worn(true, 2, strap = it == B, roll = it == D) }; val b = Batch(6000); var most = 0
            fun look() { b.begin(); b.eye(TwoLeftTest.EYE.x, TwoLeftTest.EYE.y, TwoLeftTest.EYE.z); for (f in h.c.figures) if (f.visible) f.write(b); most = max(most, b.count) }
            h.run(7f) { look() }; h.before(); h.run(5f) { look() }; h.tie(way); h.run(0.5f) { look() }; h.over(way); h.run(8f) { look() }; h.flag(way); h.run(5f) { look() }
            println("The Strap, way $way: at most $most quads"); assertTrue("$most", most < 3100) }
    }
    private companion object { const val DT = TwoLeftTest.DT }
}
