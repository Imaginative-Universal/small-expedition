package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.*
import org.junit.Assert.*
import org.junit.Test

/** The eight expeditions as designed: every one stands before [Check]. */
class LevelsTest {
    private fun stands(n: Int) { val p = Pages.all[n - 1]; assertEquals(n, p.level.id); assertEquals("[]", Check().faults(p).toString()) }
    @Test fun firstRope_stands() = stands(1)
    @Test fun longWayDown_stands() = stands(2)
    @Test fun helpingHand_stands() = stands(3)
    @Test fun windyRidge_stands() = stands(4)
    @Test fun nightClimb_stands() = stands(5)
    @Test fun icefall_stands() = stands(6)
    @Test fun heavyLoad_stands() = stands(7)
    @Test fun seventhClimber_stands() = stands(8)

    @Test fun byNumber_isTheSameLevel() { assertEquals(8, Levels.all.size); for (i in 1..8) assertEquals(i, Levels.of(i).id) }

    @Test fun beforeThePalmIsTaught_noDeadEndNeedsIt() { for (p in Pages.all.take(2)) { assertFalse(Idea.Palm in p.level.ideas); assertEquals("[]", Check(handsOff = true).faults(p).toString()) } }

    /** The simulation sees the level turned and set down; the climb must be the same. */
    @Test fun placedLevel_isTheSameClimb() {
        for (p in Pages.all) { val v = p.level; val q = v.placed(P3(1f, .7f, -2f), 1.1f)
            for (a in v.ledges) for (b in v.ledges) if (a !== b) assertEquals(Hang.steepest(a.at, b.at, Tuning()), Hang.steepest(q.ledge(a.key).at, q.ledge(b.key).at, Tuning()), .01f) }
    }
}
