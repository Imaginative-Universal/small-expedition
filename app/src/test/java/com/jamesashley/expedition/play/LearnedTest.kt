package com.jamesashley.expedition.play

import com.jamesashley.expedition.sim.Cue
import com.jamesashley.expedition.sim.CueKind
import com.jamesashley.expedition.sim.Event
import com.jamesashley.expedition.sim.GustStage
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Target
import com.jamesashley.expedition.sim.Tie
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The hand of light teaches a thing until the player has done it, and then stays away. */
class LearnedTest {
    private val kept = HashMap<String, Int>()
    private fun learned(climbed: Int = 0) = Learned({ kept[it] ?: 0 }, { k, v -> kept[k] = v }, { it <= climbed })
    private val a = P3(0f, 1f, 0f); private val b = P3(0.3f, 1.1f, 0f)
    private fun tied() = Event.Tied(b, 0, Tie.entries.first(), false)

    @Test fun test_two_ropes_and_the_hand_stays_away_also_after_a_new_launch() {
        val l = learned()
        assertTrue(l.shows(Skill.Tie, 0f, true))
        assertNull(l.saw(tied(), 0, GustStage.None)); assertTrue(l.shows(Skill.Tie, 0f, true))
        assertEquals(Skill.Tie, l.saw(tied(), 0, GustStage.None))
        assertFalse(l.shows(Skill.Tie, 5f, true)); assertFalse(l.shows(Skill.Tie, 30f, false))
        assertFalse(learned().shows(Skill.Tie, 5f, false))
        // What has not been done yet is still taught.
        assertTrue(l.shows(Skill.Carry, 0f, false)); assertTrue(l.shows(null, 0f, false))
    }
    @Test fun test_whoever_is_stuck_for_long_sees_it_again() {
        val l = learned(1)
        assertFalse(l.shows(Skill.Tie, Teach.AGAIN - 1f, false)); assertTrue(l.shows(Skill.Tie, Teach.AGAIN, false))
        assertTrue(l.shows(Skill.Tie, Teach.AGAIN_FIRST, true))
    }
    @Test fun test_whoever_has_climbed_before_this_was_counted_knows_it() {
        val l = learned(4)
        for (s in listOf(Skill.Tie, Skill.Place, Skill.Cross, Skill.Carry, Skill.Steady, Skill.Lift)) assertTrue("$s", l.knows(s))
        assertFalse(l.knows(Skill.Haul)); assertFalse(l.knows(Skill.TakeBack))
    }
    @Test fun test_a_ride_counts_when_all_have_got_off_elsewhere() {
        val l = learned(); l.begin()
        l.saw(Event.SteppedOnPalm(a, 0), 1, GustStage.None); assertNull(l.saw(Event.SteppedOffPalm(a, 0), 0, GustStage.None))
        l.saw(Event.SteppedOnPalm(a, 0), 1, GustStage.None); l.saw(Event.SteppedOnPalm(a, 1), 2, GustStage.None)
        assertNull(l.saw(Event.SteppedOffPalm(b, 0), 1, GustStage.None)); assertEquals(Skill.Carry, l.saw(Event.SteppedOffPalm(b, 1), 0, GustStage.None))
    }
    @Test fun test_a_gust_counts_only_if_a_rope_was_held_and_nobody_slipped() {
        val l = learned(); l.begin()
        assertNull(l.saw(Event.GustEnd(a), 0, GustStage.None))
        l.saw(Event.Grabbed(a, Target.Rope), 0, GustStage.Blow); l.saw(Event.Slipped(a, 2), 0, GustStage.Blow); assertNull(l.saw(Event.GustEnd(a), 0, GustStage.None))
        l.saw(Event.Grabbed(a, Target.Rope), 0, GustStage.Warn); assertEquals(Skill.Steady, l.saw(Event.GustEnd(a), 0, GustStage.None))
    }
    @Test fun test_somebody_who_comes_up_without_the_players_hand_teaches_nothing() {
        val l = learned(); l.begin()
        assertNull(l.saw(Event.Rescued(a, 1), 0, GustStage.None))
        l.saw(Event.Grabbed(a, Target.Climber), 0, GustStage.None); assertEquals(Skill.Lift, l.saw(Event.Rescued(a, 1), 0, GustStage.None))
    }
    @Test fun test_what_each_cue_teaches() {
        fun of(k: CueKind, to: P3?, flat: Boolean = false, farewell: Boolean = false) = Learned.of(Cue(k, a, to, flat), farewell)
        assertEquals(Skill.Tie, of(CueKind.GhostHand, b)); assertEquals(Skill.Carry, of(CueKind.GhostHand, b, true)); assertNull(of(CueKind.GhostHand, b, true, true))
        assertEquals(Skill.Haul, of(CueKind.GhostHand, a + P3(0f, -0.05f, 0f)))
        assertEquals(Skill.Steady, of(CueKind.Rope, null)); assertEquals(Skill.TakeBack, of(CueKind.Rope, b))
        assertEquals(Skill.Lift, of(CueKind.Anchor, a + P3(0f, 0.1f, 0f))); assertEquals(Skill.Carry, of(CueKind.Anchor, b, true)); assertNull(of(CueKind.Coil, null))
    }
}
