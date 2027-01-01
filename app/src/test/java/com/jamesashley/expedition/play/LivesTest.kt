package com.jamesashley.expedition.play

import com.jamesashley.expedition.figure.Hand
import com.jamesashley.expedition.figure.Worn
import com.jamesashley.expedition.sim.Event
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Target
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the player's climbs do to the seven stays with them, and names come up only until they are known. */
class LivesTest {
    private val kept = HashMap<String, String>()
    private fun lives() = Lives({ kept[it] ?: "" }, { k, v -> kept[k] = v })
    private val a = P3(0f, 1f, 0f)

    @Test fun test_two_catches_give_the_belt_and_it_stays_after_a_new_launch() {
        val l = lives(); l.begin(); l.saw(Event.Caught(a, 1)); assertEquals(emptyList<Int>(), l.end(2)); assertEquals(Worn.NONE, l.worn(1))
        l.saw(Event.Grabbed(a, Target.Climber)); l.saw(Event.Rescued(a, 1)); assertEquals(listOf(1), l.end(4)); assertTrue(l.worn(1).belt)
        val again = lives(); assertTrue(again.worn(1).belt); assertEquals(Deal.Caught, again[1].deal); assertEquals(4, again[1].where)
    }
    @Test fun test_a_rescue_without_the_players_hand_is_nobodys_catch() { val l = lives(); l.begin(); l.saw(Event.Rescued(a, 3)); l.end(4); assertEquals(0, l[3].caught); assertNull(l[3].deal) }
    @Test fun test_falls_give_two_patches_at_most() { val l = lives(); l.begin(); repeat(5) { l.saw(Event.Fell(a, 4)) }; l.end(5); assertEquals(2, l.worn(4).patches); assertEquals(5, l[4].falls) }
    /** Two Left (design/small-stories.md, B 3): the first way that was won with counts, for good; the hand, the diary and that one card tell it. */
    @Test fun test_the_way_that_was_taken_stays_and_is_told_once() {
        for (way in 1..2) { kept.clear(); val l = lives(); assertEquals(Hand.Own, l.worn(4).hand); assertFalse(l.chose(2, 0)); assertEquals("", l.told); assertTrue(l.chose(2, way)); assertTrue(l.told.isNotEmpty())
            val hand = if (way == 1) Hand.Knitted else Hand.Left; assertEquals(hand, l.worn(4).hand); assertEquals(Hand.Own, l.worn(2).hand); assertFalse(l.chose(2, 3 - way))
            val line = l.told; l.begin(); assertEquals("", l.told); val again = lives(); assertEquals(way, again.way(2)); assertEquals(hand, again.worn(4).hand)
            for (i in 0..6) again.named(i, false); val p = people(again) { "" }; assertEquals(hand, p[4].hand); assertEquals(line, p[if (way == 1) 2 else 4].says); assertEquals(1, p.count { it.says == line }) }
    }
    @Test fun test_ways_that_cannot_be_read_are_stories_not_told_yet() { for (s in listOf("", "x", "009", "00")) { kept["ways"] = s; assertEquals(0, lives().way(2)); assertTrue(lives().chose(2, 1)) } }
    @Test fun test_a_story_can_be_played_again_and_end_the_other_way() {
        val l = lives(); l.named(2, true); assertEquals(-1, people(l) { "" }[2].tale); l.begin(); assertTrue(l.chose(2, 2)); assertEquals("You took Evan's way.", l.took); val p = people(l) { "" }
        assertEquals(2, p[2].tale); assertEquals("he is not met yet", -1, p[4].tale); assertEquals(-1, p[1].tale); assertEquals(com.jamesashley.expedition.figure.Hand.Left, l.worn(4).hand)
        l.forget(2); assertEquals(0, lives().way(2)); assertEquals(com.jamesashley.expedition.figure.Hand.Own, l.worn(4).hand); assertTrue(l.chose(2, 1)); assertEquals(1, lives().way(2)); l.begin(); assertEquals("", l.took)
    }
    /** The Strap (B 2) comes after Two Left, and what it leaves is on Bram or on Dot. */
    @Test fun test_the_stories_come_one_after_the_other() {
        for (way in 1..2) { kept.clear(); val l = lives(); assertEquals(2, l.due); l.chose(2, 1); assertEquals(1, l.due); assertFalse(l.worn(1).strap); assertTrue(l.chose(1, way)); assertEquals(0, l.due)
            assertEquals(way == 1, l.worn(1).strap); assertEquals(way == 2, l.worn(3).roll); assertFalse(l.worn(3).strap); assertFalse(l.worn(1).roll); assertEquals(way, lives().way(1))
            for (i in 0..6) l.named(i, false); val p = people(l) { "" }; assertEquals(listOf(-1, 1, 2, 1, 2, -1, -1), p.map { it.tale }); assertEquals(1, com.jamesashley.expedition.ui.lastTale(p)); assertEquals(l.told, p[if (way == 1) 1 else 3].says) }
    }
    /** The Page (B 1) is the third: a pencil in Ada's hood, or a ring on her diary, and that one is on the page about Fitz as well. */
    @Test fun test_the_third_story_leaves_a_pencil_or_a_ring() {
        for (way in 1..2) { kept.clear(); val l = lives(); l.chose(2, 1); l.chose(1, 1); assertEquals(0, l.due); assertEquals(Worn.NONE, l.worn(0)); assertTrue(l.chose(0, way)); assertEquals(3, l.due); assertEquals(Worn(pencil = way == 1, ring = way == 2), l.worn(0)); assertEquals(Worn.NONE, l.worn(5))
            for (i in 0..6) l.named(i, false); val p = people(l) { "" }; assertEquals(listOf(0, 1, 2, 1, 2, 0, -1), p.map { it.tale }); assertEquals(0, com.jamesashley.expedition.ui.lastTale(p)); assertEquals(l.told, p[if (way == 1) 0 else 5].says); assertEquals(1, p.count { it.says == l.told })
            assertEquals(way == 1, p[0].pencil); assertEquals(if (way == 2) listOf(0, 5) else emptyList<Int>(), p.filter { it.ring }.map { it.id }) }
    }
    /** In Front (B 4) is the fourth, and both of its two are in a story already: their pages tell the latest one, and play it again. */
    @Test fun test_the_fourth_story_leaves_her_in_front_or_with_a_lamp() {
        for (way in 1..2) { kept.clear(); val l = lives(); l.chose(2, 2); l.chose(1, 2); l.chose(0, 1); assertEquals(3, l.due); assertEquals(Worn(roll = true), l.worn(3)); assertTrue(l.chose(3, way)); assertEquals(4, l.due); assertEquals(Worn(roll = true, front = way == 1, lamp = way == 2), l.worn(3)); assertEquals("Evan keeps his mitten", Worn(hand = Hand.Left), l.worn(4))
            for (i in 0..6) l.named(i, false); val p = people(l) { "" }; assertEquals(listOf(0, 1, 2, 3, 3, 0, -1), p.map { it.tale }); assertEquals(3, com.jamesashley.expedition.ui.lastTale(p)); assertEquals(l.told, p[if (way == 1) 3 else 4].says); assertEquals(1, p.count { it.says == l.told }); assertEquals(way == 1, p[3].front); assertEquals(way == 2, p[3].lamp) }
    }
    /** The Knot (B 5) is the fifth: a knot on each of the six, or Evan with his goggles up. Evan has a story of his own now, and his page tells it, whoever's way it was. */
    @Test fun test_the_fifth_story_leaves_a_knot_on_everybody_or_evans_eyes_open() {
        for (way in 1..2) { kept.clear(); val l = lives(); l.chose(2, 2); l.chose(1, 1); l.chose(0, 2); l.chose(3, 2); assertEquals(4, l.due); for (i in 0..6) assertFalse(l.worn(i).knot || l.worn(i).high); assertTrue(l.chose(4, way)); assertEquals(-1, l.due)
            for (i in 0..6) { assertEquals("$i", way == 1 && i < 6, l.worn(i).knot); assertEquals("$i", way == 2 && i == 4, l.worn(i).high) }; assertEquals("he keeps his mitten", Hand.Left, l.worn(4).hand)
            for (i in 0..6) l.named(i, false); val p = people(l) { "" }; assertEquals(listOf(0, 1, 2, 3, 4, 0, -1), p.map { it.tale }); assertEquals(4, com.jamesashley.expedition.ui.lastTale(p)); assertEquals(l.told, p[4].says); assertEquals(1, p.count { it.says == l.told }); assertEquals(way == 1, p[1].knot); assertEquals(way == 2, p[4].high) }
    }
    /** Which of two the player wants again is kept, also when that mountain is left and the game is closed. */
    @Test fun test_the_story_that_is_wanted_again_comes_first() {
        val l = lives(); l.chose(4, 1); l.chose(3, 1); l.chose(0, 1); l.chose(2, 1); l.chose(1, 1); l.forget(2); assertEquals(2, lives().due); l.forget(1); assertEquals(1, lives().due); val m = lives(); m.chose(1, 2); assertEquals("and then the other that was left", 2, m.due); assertEquals(2, lives().due); m.chose(2, 1); assertEquals(-1, lives().due)
        kept["again"] = "1"; assertEquals("it has been told", -1, lives().due); kept["again"] = "x"; assertEquals(-1, lives().due); lives().forget(6); assertEquals(-1, lives().due)
    }
    @Test fun test_a_climb_that_is_broken_off_leaves_nothing() { val l = lives(); l.begin(); l.saw(Event.Fell(a, 2)); l.begin(); l.end(1); assertEquals(0, l[2].falls) }
    @Test fun test_a_fall_is_told_before_a_flag_and_a_ride_only_if_there_is_nothing_else() {
        val l = lives(); l.begin(); l.saw(Event.FlagPlanted(a, 1, 0)); l.saw(Event.Fell(a, 0)); l.saw(Event.SteppedOnPalm(a, 0)); l.end(3); assertEquals(Deal.Fell, l[0].deal)
        l.saw(Event.SteppedOnPalm(a, 0)); l.end(4); assertEquals(Deal.Fell, l[0].deal); assertEquals(3, l[0].where)
        l.saw(Event.SteppedOnPalm(a, 5)); l.end(3); assertEquals(Deal.Rode, l[5].deal)
    }
    @Test fun test_what_cannot_be_read_is_a_new_climber() { kept["life.0"] = "rubbish"; kept["life.1"] = "1 2 x 1 0 Nothing 3 1"; val l = lives(); assertEquals(Lives.Life(), l[0]); assertTrue(l[1].named); assertNull(l[1].deal) }

    @Test fun test_a_name_comes_up_by_look_three_times_and_then_only_for_the_hand() {
        val l = lives(); val n = Names(l); fun look(id: Int, s: Float) { var t = 0f; while (t < s) { n.step(0.1f, id, -1, false); t += 0.1f } }
        repeat(3) { assertTrue("$it", n.step(0.1f, 2, -1, false)); assertEquals(2, n.who); look(2, 3f); assertEquals("not twice for one look", -1, n.who); look(-1, 3f) }
        assertTrue(l[2].named); assertFalse(n.step(0.1f, 2, -1, false)); assertTrue(n.step(0.1f, 2, 2, false)); assertEquals(3, l[2].looks)
    }
    @Test fun test_a_look_at_the_next_one_changes_the_name_at_once() { val n = Names(lives()); assertTrue(n.step(0.1f, 1, -1, false)); assertTrue(n.step(0.1f, 4, -1, false)); assertEquals(4, n.who) }
    @Test fun test_no_name_while_there_is_something_to_do() { val n = Names(lives()); n.step(0.1f, 1, -1, false); assertEquals(1, n.who); n.step(0.1f, 1, -1, true); assertEquals(-1, n.who) }

    @Test fun test_the_diary_knows_only_whose_name_was_seen() {
        val l = lives(); l.begin(); l.saw(Event.Fell(a, 2)); l.saw(Event.Fell(a, 3)); l.end(2); l.named(2, true); val p = people(l) { "page $it" }
        assertEquals(7, p.size); assertEquals("Cora", p[2].name); assertEquals("page 2", p[2].where); assertTrue(p[2].deal.isNotEmpty()); assertEquals(1, p[2].patches)
        assertNull(p[3].name); assertEquals("", p[3].deal + p[3].says + p[3].where)
    }
    @Test fun test_hob_has_a_line_for_every_expedition() { assertEquals(8, com.jamesashley.expedition.levels.HOB_SAYS.toSet().size); assertTrue(com.jamesashley.expedition.levels.HOB_SAYS.all { it.split(' ').size <= 12 }) }
}
