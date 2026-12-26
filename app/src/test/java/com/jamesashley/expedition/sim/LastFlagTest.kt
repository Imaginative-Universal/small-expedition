package com.jamesashley.expedition.sim

import org.junit.Assert.*
import org.junit.Test

/** [Trek.homeward]: the rope home hangs in the room, so the climb ends with its last flag and not at the tent. */
class LastFlagTest {
    private fun play(l: Level, on: Boolean): Player {
        val p = trek(l.placed(FOOT, 0f), Real.rock(l, Stand(FOOT, 0f, Base.Top))); p.trek.homeward = on
        var n = 0; while (p.run.result == null && n++ < 90) if (!p.next()) { if (p.trek.farewell) p.palm[1] = null; p.wait(2f) }
        return p
    }
    @Test fun on_theRunEndsWithTheLastFlag_andAllSevenAreThere() {
        val l = Real.levels.first { !it.legs.last().flag }; val flags = l.legs.count { it.flag }; val p = play(l, true); val r = p.run.result!!
        assertEquals("the last stretch is not begun", l.legs.size - 2, p.run.leg); assertFalse(p.trek.farewell); assertEquals(flags, r.flag); assertFalse(r.dusk); assertEquals(7, r.there.size); assertTrue(r.there.joinToString(), r.there.all { it }); assertEquals(Phase.Done, p.run.phase)
        assertEquals(flags, p.all<Event.FlagPlanted>().size); assertEquals(1, p.all<Event.Done>().size); assertTrue("they stand at the last flag", p.trek.party.all.all { it.ledge === p.trek.w.flags[flags] })
    }
    @Test fun off_theyClimbHome() {
        val l = Real.levels.first { !it.legs.last().flag }; val p = trek(l.placed(FOOT, 0f), Real.rock(l, Stand(FOOT, 0f, Base.Top)), l.legs.size - 2)
        assertFalse("off unless asked for", p.trek.homeward); var n = 0; while (p.run.leg < l.legs.size - 1 && n++ < 60) if (!p.next()) p.wait(2f); assertEquals(l.legs.size - 1, p.run.leg); assertNull(p.run.result)
    }
    @Test fun on_aClimbWhoseLastStretchHasAFlag_isWhole() { val l = Real.levels.first(); val p = play(l, true); assertEquals(l.legs.size, p.run.result!!.flag); assertEquals(l.legs.size - 1, p.run.leg) }
}
