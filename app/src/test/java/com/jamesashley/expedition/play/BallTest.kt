package com.jamesashley.expedition.play

import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.*
import org.junit.Assert.*
import org.junit.Test

/** The haul's red ball hangs near the rope's end that is held up to the player: whichever is nearer to the fingers is taken. */
class BallTest {
    private fun hauls(): List<Level> = Real.levels.filter { it.haul != null } + (1..12).flatMap { row -> (1..3).map { Levels.free(row, it, false) } }.filter { it.haul != null }.take(8)
    private fun Player.toward(p: P3) = (p - EYE).unit()

    @Test fun aPinchAtTheBall_isNeverSentToTheRopesEnd() {
        var open = 0; var beside = 0
        for (l in hauls()) {
            val p = trek(l.placed(FOOT, 0f), Real.rock(l, Stand(FOOT, 0f, Base.Top))); if (!p.trek.hoist!!.open) continue; open++
            val ball = p.run.basket!!.handle; val end = Grabber.raised(p.run, EYE)!!
            for (x in -1..1) for (y in -1..1) for (z in -1..1) {
                val at = ball + P3(x * 0.02f, y * 0.02f, z * 0.02f); val look = p.toward(ball); if (at.to(end) <= at.to(ball) || p.trek.wants(at, EYE, look) == null) continue
                if (at.to(end) < Tuning().handZone) beside++
                assertNull("${l.name} $x $y $z, ${at.to(ball)} from the ball, ${at.to(end)} from the end", Grabber.endFor(p.run, at, EYE, look))
            }
            p.look = p.toward(ball); p.at[1] = ball; p.frame(); assertEquals(l.name, Grab.Hold, p.grab(1)); assertTrue(l.name, p.run.basket!!.held)
        }
        println("ball: $open hauls open at the start, $beside places at a ball that were within reach of the end"); assertTrue("$open", open >= 3); assertTrue("the case is there", beside > 0)
    }
    @Test fun aPinchAtTheRopesEnd_stillTakesTheRope() {
        var n = 0
        for (l in hauls()) {
            val p = trek(l.placed(FOOT, 0f), Real.rock(l, Stand(FOOT, 0f, Base.Top))); val end = Grabber.raised(p.run, EYE)!!
            // The fingers come down on it from above, out of the ring's own reach.
            val at = end + P3(0f, 0.09f, 0f); val b = p.run.basket!!; val y = at.y.coerceIn(b.handle.y, b.pulley.y); if (at.to(P3(b.handle.x, y, b.handle.z)) <= at.to(end)) continue
            if (p.run.anchors.any { it.at.to(at) <= Tuning().handZone }) continue
            n++; assertEquals(l.name, end, Grabber.endFor(p.run, at, EYE, p.toward(end)))
        }
        assertTrue("$n", n > 0)
    }
}

/** What a small story says in words, and when it is quiet. */
class TellingTest {
    private fun StoryWords.go(s: Float, camp: Boolean = false, open: Boolean = false, pulled: Boolean = false, over: Boolean = false, tells: Boolean = true, lead: Int = 2) { var t = 0f; while (t < s) { step(0.1f, if (tells) lead else -1, camp, open, pulled, over); t += 0.1f } }
    private val two = com.jamesashley.expedition.ui.Say.TWO_LEFT; private val ways = com.jamesashley.expedition.ui.Say.TWO_WAYS

    @Test fun itsName_comesWithTheScene_andGoes() { val w = StoryWords(); w.go(1f); assertNull(w.line); w.go(0.2f, camp = true); assertEquals(two, w.line); assertFalse(w.names); w.go(5f); assertEquals("the scene is broken off, the name stays", two, w.line); w.go(3f); assertNull(w.line); w.go(3f, camp = true); assertNull("once", w.line) }
    @Test fun eachStory_hasItsOwnWords() { val w = StoryWords(); w.go(1f, camp = true, lead = 1); assertEquals(com.jamesashley.expedition.ui.Say.STRAP, w.line); w.go(8f, open = true, lead = 1); assertEquals(com.jamesashley.expedition.ui.Say.STRAP_WAYS, w.line)
        val p = StoryWords(); p.go(1f, camp = true, lead = 0); assertEquals(com.jamesashley.expedition.ui.Say.PAGE, p.line); p.go(8f, open = true, lead = 0); assertEquals(com.jamesashley.expedition.ui.Say.PAGE_WAYS, p.line)
        val f = StoryWords(); f.go(1f, camp = true, lead = 3); assertEquals(com.jamesashley.expedition.ui.Say.FRONT, f.line); f.go(8f, open = true, lead = 3); assertEquals(com.jamesashley.expedition.ui.Say.FRONT_WAYS, f.line)
        val k = StoryWords(); k.go(1f, camp = true, lead = 4); assertEquals(com.jamesashley.expedition.ui.Say.KNOT, k.line); k.go(8f, open = true, lead = 4); assertEquals(com.jamesashley.expedition.ui.Say.KNOT_WAYS, k.line) }
    @Test fun atTheFork_bothLedgesHaveNames_untilOneIsTied_andTheQuestionGoesWithThePull() {
        val w = StoryWords(); w.go(0.2f, camp = true); w.go(9f); w.go(1f, open = true); assertTrue(w.names); assertEquals(ways, w.line)
        w.go(0.3f, open = true, pulled = true); assertTrue("they are needed most while the rope is in the hand", w.names); assertNull(w.line); w.go(2f, open = true); assertNull("not twice", w.line)
        w.go(1f); assertFalse(w.names); w.go(1f, open = true); assertTrue("untied again", w.names)
    }
    @Test fun aQuickPlayer_readsTheNameFirst_andThenTheQuestion() { val w = StoryWords(); w.go(1f, camp = true, open = true); assertEquals(two, w.line); assertTrue(w.names); w.go(7f, open = true); assertEquals(ways, w.line); w.go(13f, open = true); assertNull(w.line); assertTrue(w.names) }
    @Test fun nothing_whereNoStoryIsTold_orTheClimbIsOver_orAnotherLineStands() { for (k in 0..1) { val w = StoryWords(); w.go(1f, camp = true, open = true, over = k == 0, tells = k == 0); assertNull(w.line); assertFalse(w.names) } }
}
