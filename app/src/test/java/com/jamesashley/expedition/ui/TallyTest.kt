package com.jamesashley.expedition.ui

import com.jamesashley.expedition.sim.Event
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Tie
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TallyTest {
    private val at = P3.ZERO
    private fun card(level: Int, up: Int = 6, left: Float = 0.2f, free: FreeClimb? = null, lost: Lost? = null) =
        ResultCard(level, List(6) { it < up }, left, 60f, lost = lost, free = free)

    private fun tally(vararg e: Event) = Tally().also { t -> e.forEach(t::saw) }
    private fun tied(n: Int) = Array<Event>(n) { Event.Tied(at, it + 1, Tie.Anchor, false) }

    @Test fun aCatch_comesFirst_andNamesWho() {
        val t = tally(*tied(3), Event.SteppedOnPalm(at, 2), Event.Rescued(at, 3))
        assertEquals("You caught Dot in the dark.", t.line(card(5), HashSet()))
    }

    @Test fun whatWasSaid_isNotSaidAgain() {
        val told = HashSet<String>()
        val t = tally(*tied(3), Event.Rescued(at, 3))
        assertEquals("You caught Dot at dawn.", t.line(card(1), told))
        assertEquals("Not one wasted rope at dawn.", t.line(card(1), told))
        assertEquals("Three ropes tied at dawn.", t.line(card(1), told))
    }

    @Test fun nothingIsClaimedThatDidNotHappen() {
        val t = tally(*tied(2), Event.TakenBack(at), Event.GustBlow(at, 1), Event.Slipped(at, 4), Event.Fell(at, 4))
        assertEquals(listOf("Evan fell on the ridge. Be ready.", "Two ropes tied on the ridge."), t.lines(card(4)))
    }

    @Test fun whenSomebodyIsBelow_theCardNamesThemInstead() {
        assertEquals("", tally(*tied(2)).line(card(2, up = 4), HashSet()))
        assertEquals("", tally(*tied(2)).line(card(2, up = 2, lost = Lost.Dusk), HashSet()))
    }

    @Test fun everyLine_isEightWordsAtMost_andItsExpeditionsOwn() {
        val t = tally(*tied(12), Event.Rescued(at, 0), Event.Caught(at, 1), Event.SteppedOnPalm(at, 1), Event.GustBlow(at, 1), Event.GustBlow(at, -1), Event.Hauled(at, true))
        val u = tally(*tied(1), Event.Fell(at, 5), Event.SteppedOnPalm(at, 5), Event.GustBlow(at, 1))
        val all = (1..8).map { card(it, left = 0.01f) } + card(0, left = 0.01f, free = FreeClimb(3, 60, 50, 1))
        val seen = HashMap<String, Int>()
        for (c in all) for (line in t.lines(c) + u.lines(c) + tally().lines(c)) {
            assertTrue(line, line.split(' ').size <= 8)
            assertEquals(line, c.level, seen.getOrPut(line) { c.level })
        }
    }
}
