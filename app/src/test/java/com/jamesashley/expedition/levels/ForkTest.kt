package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif
import org.junit.Assert.*
import org.junit.Test

/** A fork for a story's choice (design/small-stories.md, A): the mountain that has one, and what the run says and keeps quiet about there. */
class ForkTest {
    private class Found(val page: Page, val leg: Int)
    private fun found(row: Int, stage: Int): Found? { val t = Free.think(row, stage, Free.FORK_THROWS, fork = true) { false }; val i = t.page.level.legs.indexOfFirst { it.fork != null }; return if (t.proven || i < 0) null else Found(t.page, i) }
    private val some by lazy { listOf(1, 3, 5, 8).mapNotNull { n -> (500 until 520).firstNotNullOfOrNull { found(it, n) } } }
    private fun start(f: Found): Player { val l = f.page.level.placed(FOOT, 0f); return trek(l, Massif(f.page.level).placed(Stand(FOOT, 0f, Base.Top), NoSurfaces), f.leg) }
    private fun keys(f: Found) = f.page.level.legs[f.leg].let { listOf(f.page.level.legs[f.leg - 1].goal, it.way[0], it.fork!!, it.goal) }

    @Test fun everyStage_hasForks_thatPassAllChecks() {
        assertEquals(4, some.size)
        for (f in some) { val v = f.page.level; assertEquals("[]", Check().faults(f.page).toString()); assertTrue(f.leg > 0); assertEquals(1, v.legs.count { it.fork != null }); assertFalse(Idea.Palm in v.ideas || Idea.Ice in v.ideas || Idea.Night in v.ideas) }
    }
    @Test fun aStoryPlayedAgain_alwaysHasItsFork() {
        for (row in Free.STORY) { val t = Free.think(row, 1, 1, fork = true) { true }; assertFalse("row $row", t.proven); assertEquals("row $row", 1, t.page.level.legs.count { it.fork != null }); assertEquals("[]", Check().faults(t.page).toString()) }
    }
    @Test fun whileNothingIsTied_noHintTakesASide() {
        for (f in some) { val p = start(f); val (s, a, b) = keys(f); p.each = { assertNotEquals(CueKind.GhostHand, it.run.cue?.kind); assertNull(it.run.mark); assertEquals(0, it.run.fork!!.taken) }
            p.wait(30f); assertEquals(s, p.run.fork!!.from.key); assertEquals(a, p.run.fork!!.one.key); assertEquals(b, p.run.fork!!.two.key) }
    }
    @Test fun eitherWay_leadsToTheFlag_andIsRemembered() {
        for (f in some) for (n in 1..2) { val p = start(f); val k = keys(f); val by = k[n]; assertNotNull("$by", p.hand(k[0], by)); p.frame()
            assertEquals(n, p.run.fork!!.taken); assertEquals(listOf(by, k[3]), p.run.way(f.leg + 1).map { it.key }); assertEquals(0, p.run.chose)
            assertTrue(p.until(20f) { p.trek.todo?.let { it.first.key == by && it.second.key == k[3] } == true && p.trek.gather.key == by }); assertNotNull(p.hand(by, k[3]))
            assertTrue("$by does not lead up", p.until(40f) { p.run.leg == f.leg + 1 }); assertEquals(n, p.run.chose); assertNull(p.run.fork) }
    }
    @Test fun afterTheChoice_theHintIsBack() {
        val f = some.first(); val p = start(f); val k = keys(f); p.hand(k[0], k[2]); assertTrue(p.until(60f) { p.run.cue?.kind == CueKind.GhostHand })
        assertEquals(k[3], p.trek.ledgeAt(p.run.cue!!.to!!))
    }
    private fun Trek.ledgeAt(q: P3) = anchors.first { it.at == q }.key
    @Test fun aRopeThatComesOff_opensTheChoiceAgain() {
        val f = some.first(); val p = start(f); val k = keys(f); val r = p.hand(k[0], k[1])!!; p.frame(); assertEquals(1, p.run.fork!!.taken)
        p.trek.drop(r as Cord) // as when it comes off by itself: they set out at once, and a rope with somebody on it stays
        assertTrue("$r", p.until(12f) { p.run.fork!!.taken == 0 }); p.hand(k[0], k[2]); p.frame(); assertEquals(2, p.run.fork!!.taken)
    }
}
