package com.jamesashley.expedition.sim

import org.junit.Assert.*
import org.junit.Test

/**
 * The menu or Home at any moment, and the game goes on minutes later (full-game-rules.md, "A pause"): nothing is lost and nothing jumps.
 * While it is away the simulation gets no step; the first one after it is long, and the hands are somewhere else or not seen yet.
 */
class PauseTest {
    private val tu = Tuning()
    private fun Player.state(s: ClimberState) = run.climbers.filter { it.state == s }
    /** Away and back: no hand is seen for [blind] seconds. Nobody may move faster than they ever do meanwhile. */
    private fun Player.away(blind: Float = .5f, most: Float = JUMP) {
        val meter = run.meter; val pulls = run.pull != null; run.pause(); run.pause() // Home over the open menu
        assertNull(run.pull); val hands = palm.copyOf(); lost.fill(true); palm.fill(null); smooth(most)
        val was = dt; dt = .1f; frame(); dt = was; if (!pulls) assertEquals(meter, run.meter, 1e-4f)
        wait(blind); lost.fill(false); hands.copyInto(palm)
    }
    /** From now on fails when a climber is further from where they were than [most] metres a frame of 1/72 s. */
    private fun Player.smooth(most: Float) {
        val at = run.climbers.map { it.at }.toMutableList()
        each = { for ((i, c) in run.climbers.withIndex()) { if (i >= at.size) at.add(c.at); val d = c.at.to(at[i]); assertTrue("climber $i, ${c.state}: %.3f m in a frame at %.2f".format(d, run.time), d <= most * maxOf(1f, dt * 72)); at[i] = c.at } }
    }

    // ---- In a gust ----

    private val ridge = ledges("camp -36 11 19", "gap 16 15 17")
    private fun windy() = trek(level(ridge, listOf(Leg("gap", .75f, listOf("gap"))), setOf(Idea.Wind)))
    @Test fun inAGust_withTheRopeHeld_nobodySlipsBeforeTheHandIsBack() {
        val p = windy(); val r = p.hand("camp", "gap")!!; assertTrue(p.until(8f) { p.run.gust.stage == GustStage.Blow || p.run.gust.stage == GustStage.Warn && p.run.gust.clock > tu.gustWarn / 2 })
        p.at[1] = r.at(.5f); p.frame(); assertEquals(Grab.Hold, p.grab(1)); assertTrue(p.until(4f) { p.run.gust.stage == GustStage.Blow }); p.wait(.2f); val clock = p.run.gust.clock; val day = p.run.daylight
        p.away(); assertFalse(r.held); assertEquals("the gust waits", GustStage.Blow, p.run.gust.stage); assertEquals(clock, p.run.gust.clock, 1e-4f); assertEquals(day, p.run.daylight, 1e-6f); assertEquals(0, p.all<Event.Slipped>().size)
        p.at[1] = r.at(.5f); p.frame(); assertEquals(Grab.Hold, p.grab(1)); p.frame(); p.frame(); assertTrue("and goes on with the hand", p.run.gust.clock > clock); assertTrue(p.until(8f) { p.all<Event.GustEnd>().isNotEmpty() }); assertEquals(0, p.all<Event.Slipped>().size)
    }
    @Test fun inAGust_whoeverComesBackAndDoesNothing_hasItAfterTheBreath() {
        val p = windy(); p.hand("camp", "gap"); assertTrue(p.until(9f) { p.run.gust.stage == GustStage.Blow }); p.away(); val clock = p.run.gust.clock
        p.wait(tu.breath - .8f); assertEquals(clock, p.run.gust.clock, 1e-4f); p.wait(.6f); assertTrue(p.run.gust.stage == GustStage.None || p.run.gust.clock > clock)
    }
    @Test fun whoeverHangs_doesNotFallMeanwhile_andCanBeLifted() {
        val p = windy(); p.hand("camp", "gap"); assertTrue(p.until(12f) { p.state(ClimberState.Dangle).isNotEmpty() }); val c = p.state(ClimberState.Dangle)[0] as Walker; val left = c.left
        p.away(); assertEquals(ClimberState.Dangle, c.state); assertEquals(left, c.left, 1e-4f); p.at[1] = c.at; p.frame(); assertEquals(Grab.Lift, p.grab(1)); p.slide(1, c.at + P3(0f, .04f, 0f)); p.release(1); assertEquals(1, p.all<Event.Rescued>().size)
    }

    // ---- On the palm ----

    private val spires = ledges("camp -32 12 20", "turret 6 18 22")
    private fun Player.bringTo(to: P3, speed: Float = .2f) { val a = palm[1] ?: to + P3(0f, -.05f, .3f); val n = maxOf(1, (a.to(to) / speed / dt).toInt()); for (i in 1..n) { palm[1] = a + (to - a) * (i / n.toFloat()); at[1] = palm[1]!!; frame() } }
    private fun beside(a: Anchor) = a.at + P3(0f, 0f, .09f)
    private fun carried(): Player {
        val p = trek(level(spires, listOf(Leg("turret", .05f, listOf("turret"))), setOf(Idea.Palm))); p.bringTo(beside(p.on("camp"))); assertTrue(p.until(9f) { p.run.palm?.aboard == 6 }); p.bringTo(beside(p.on("camp")) + P3(.14f, .08f, .10f)); return p
    }
    @Test fun onThePalm_theyWait_andGlideToWhereTheHandIsThen() {
        val p = carried(); val was = p.run.climbers[2].at; p.away(1.5f); assertEquals(6, p.run.palm!!.aboard); assertTrue("they waited there", p.run.climbers[2].at.to(was) < .01f)
        p.palm[1] = p.palm[1]!! + P3(.12f, -.06f, .10f); p.at[1] = p.palm[1]!!; p.wait(1f); assertEquals(6, p.run.palm!!.aboard); assertTrue(p.run.climbers.all { it.at.to(p.palm[1]!!) < .06f })
        p.each = {}; p.bringTo(beside(p.on("turret"))); assertTrue(p.until(5f) { p.run.result != null }); assertEquals(6, p.run.result!!.count); assertEquals(0, p.all<Event.Fell>().size)
    }
    @Test fun onThePalm_andTheHandStaysAway_theyAreBackOnTheirLedge() {
        val p = carried(); p.smooth(JUMP); p.run.pause(); p.palm.fill(null); p.wait(tu.breath - .2f); assertEquals(6, p.run.palm!!.aboard); p.wait(tu.lossGrace + .4f); assertTrue(p.allAt("camp")); assertEquals(0, p.all<Event.Fell>().size)
    }

    // ---- A rope in the hand ----

    @Test fun withARopeInTheHand_itIsBackOnTheCoil_andNothingIsTied() {
        for (gaze in listOf(false, true)) {
            val p = windy(); val meter = p.run.meter
            if (gaze) p.lookAt(p.on("camp").at) else p.at[1] = p.on("camp").at
            p.frame(); assertEquals(Grab.Pull, p.grab(1)); if (gaze) { p.lookAt(p.on("gap").at); p.wait(.4f) } else p.slide(1, p.on("gap").at); p.away(); p.release(1); p.frame()
            assertTrue(p.run.ropes.isEmpty()); assertNull(p.run.pull); assertEquals(meter, p.run.meter, 1e-4f); p.rest(1); p.look = p.away; p.each = {}; assertNotNull(if (gaze) p.gaze("camp", "gap") else p.hand("camp", "gap"))
        }
    }

    // ---- The basket in the air ----

    private val steep = ledges("camp -32 9 18", "stair 0 20 22", "lip -26 34 14")
    @Test fun withTheBasketInTheAir_itHangsWhereItWas_andIsPulledOn() {
        val p = trek(level(steep, listOf(Leg("stair", .6f, listOf("stair")), Leg("lip", .6f, listOf("lip"), basket = true)), setOf(Idea.Haul), haul = Haul("lip", "camp")))
        p.at[1] = p.run.basket!!.handle; p.frame(); assertEquals(Grab.Hold, p.grab(1)); p.slide(1, p.at[1] + P3(0f, -.17f, 0f)); val up = p.run.basket!!.up; assertTrue(up > .1f && up > p.run.basket!!.notch); val said = p.all<Event.Hauled>().size
        p.away(); assertEquals(up, p.run.basket!!.up, 1e-4f); assertFalse(p.run.basket!!.held); assertEquals("not a word of slipping", said, p.all<Event.Hauled>().size)
        p.at[1] = p.run.basket!!.handle; p.frame(); assertEquals(Grab.Hold, p.grab(1)); assertEquals(up, p.run.basket!!.up, .01f); p.slide(1, p.at[1] + P3(0f, -.10f, 0f)); assertTrue(p.run.basket!!.up > up)
    }

    // ---- As the ice falls ----

    private val cold = ledges("camp -32 9 18", "floe -8 14 20 Ice", "rock 16 20 20")
    @Test fun asTheIceIsAboutToFall_itHolds_untilARopeCanLeadOn() {
        val p = trek(level(cold, listOf(Leg("rock", .7f, listOf("floe", "rock"))), setOf(Idea.Ice))); p.hand("camp", "floe"); assertTrue(p.until(12f) { p.allAt("floe") }); val l = p.on("floe") as Ledge
        assertTrue(p.until(tu.iceFall) { l.iced >= tu.iceFall - .3f }); val iced = l.iced; p.away(); assertEquals(iced, l.iced, 1e-4f); assertEquals(0, p.all<Event.Fell>().size)
        p.at[1] = l.at; p.frame(); assertEquals(Grab.Pull, p.grab(1)); p.release(1)
    }
    @Test fun whileTheyTumble_theyLandAsEver() {
        val p = trek(level(cold, listOf(Leg("rock", .32f, listOf("floe", "rock"))), setOf(Idea.Ice))); p.hand("camp", "floe"); assertTrue(p.until(30f) { p.all<Event.Fell>().isNotEmpty() }); p.wait(.1f); p.run.pause(); p.dt = .1f; p.frame(); p.dt = 1f / 72
        assertTrue(p.until(8f) { p.allAt("camp") }); assertEquals(6, p.all<Event.Fell>().size); assertEquals(.32f, p.run.meter, .02f)
    }

    @Test fun afterTheEnd_andInTheTent_aPauseChangesNothing() {
        val p = trek(level(ridge, listOf(Leg("gap", .75f, listOf("gap"))), setOf())); p.run.pause(); p.hand("camp", "gap"); assertTrue(p.until(40f) { p.run.result != null }); val r = p.run.result; p.run.pause(); p.wait(3f); assertSame(r, p.run.result); assertEquals(6, r!!.count)
    }
    private companion object { /** 0.8 m a second, as fast as they glide to a hand, and the steps beside. */ const val JUMP = .8f / 72 + .004f }
}
