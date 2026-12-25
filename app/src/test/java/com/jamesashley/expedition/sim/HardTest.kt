package com.jamesashley.expedition.sim

import org.junit.Assert.*
import org.junit.Test

/** Night, Ice, Haul, the seventh climber and the ways an expedition ends (design/gdd/full-game-rules.md). Each by hand and by gaze alone. */
class HardTest {
    private val tu = Tuning()
    private fun Player.state(s: ClimberState) = run.climbers.filter { it.state == s }
    private fun Player.pull(from: String, to: String, gaze: Boolean) = if (gaze) gaze(from, to) else hand(from, to)
    /** Pinches [r] in its middle, pulls and opens. */
    private fun Player.takeBack(r: Rope, gaze: Boolean) {
        if (gaze) lookAt(r.at(.5f)) else at[1] = r.at(.5f); frame(); assertEquals(Grab.Hold, grab(1)); slide(1, at[1] + P3(0f, .09f, .14f)); release(1); wait(.3f); rest(1); look = away
    }

    // ---- Night ----

    private val dark = ledges("camp -32 9 18", "porch 0 14 20", "well 30 22 20")
    private fun night(sky: Sky = Sky.Night, vararg i: Idea = arrayOf(Idea.Night), with: Tuning = tu) = trek(level(dark, listOf(Leg("porch", .5f, listOf("porch")), Leg("well", .5f, listOf("well"))), setOf(*i), sky), tu = with)

    @Test fun outOfTheLight_theyStop_andNeverSlip_inIt_theyGoOn() {
        val p = night(); assertNotNull(p.hand("camp", "porch")); assertTrue(p.until(8f) { p.state(ClimberState.Freeze).isNotEmpty() }); p.wait(3f); val was = p.run.climbers.map { it.walked }
        p.wait(5f); assertEquals("all stand", was, p.run.climbers.map { it.walked }); assertEquals(0, p.all<Event.Slipped>().size + p.all<Event.Fell>().size); assertEquals(CueKind.Look, p.run.cue!!.kind)
        assertNotNull(p.run.lantern); assertTrue(p.until(25f) { p.lookAt((p.state(ClimberState.Freeze).firstOrNull() ?: p.run.climbers.first { it.front }).at); p.on("porch").planted && p.allAt("porch") })
    }
    @Test fun atNight_ropesGoToDarkLedges_byHandAndByGaze_andFlagsKeepTheirLight() {
        for (gaze in listOf(false, true)) { val p = night(); p.wait(.5f); assertTrue(p.on("camp").lit > .9f); assertTrue(p.on("well").lit < .1f); assertTrue(p.on("porch").lit < .1f); assertNotNull(p.pull("camp", "porch", gaze)); assertTrue(p.until(40f) { p.lookAt((p.state(ClimberState.Freeze).firstOrNull() ?: p.run.climbers[0]).at); p.on("porch").planted }); p.look = p.away; p.wait(.5f); assertTrue(p.on("porch").lit > .9f) }
    }
    @Test fun byDay_orWithoutTheIdea_nobodyStops() {
        for (p in listOf(night(Sky.Noon), night(Sky.Night, Idea.Zip))) { p.hand("camp", "porch"); assertTrue(p.until(15f) { p.on("porch").planted }); assertNull(p.run.lantern); assertTrue(p.run.anchors.all { it.lit > .99f }) }
    }
    @Test fun nightBegins_withItsStretch() {
        val p = trek(level(dark, listOf(Leg("porch", .5f, listOf("porch")), Leg("well", .5f, listOf("well"), sky = Sky.Night)), setOf(Idea.Night), Sky.Storm)); p.hand("camp", "porch"); assertNull(p.run.lantern); assertTrue(p.until(15f) { p.run.leg == 1 }); p.frame(); assertNotNull(p.run.lantern)
    }
    /** While nothing but light is wanted, a look some way beside whoever stands in the dark is enough after a moment, by the eyes too; never wider than a face's light, and not while a rope can be tied. */
    @Test fun whileOnlyLightIsWanted_itWidens_forTheEyesToo_butNoWiderThanAFaces() {
        fun Player.beside(c: Climber, deg: Float): P3 { val d = (c.at - eye).unit(); val h = kotlin.math.hypot(d.x, d.z); val a = kotlin.math.atan2(d.y, h) + Math.toRadians(deg.toDouble()).toFloat(); val k = kotlin.math.cos(a) / h; return P3(d.x * k, kotlin.math.sin(a), d.z * k) }
        fun finds(deg: Float, with: Tuning): Boolean {
            val p = night(with = with); p.hand("camp", "porch"); assertTrue(p.until(8f) { p.state(ClimberState.Freeze).isNotEmpty() }); assertTrue(p.trek.onlyWalks); val c = p.state(ClimberState.Freeze)[0]
            p.each = { assertTrue(it.run.lantern!!.wide <= tu.lampFace + 1e-3f) }; p.look = p.beside(c, deg); return p.until(tu.lampWiden + 2.5f) { c.state != ClimberState.Freeze }
        }
        assertFalse("without the rule", finds(11f, tu.copy(lampWiden = 1e9f))); assertTrue(finds(11f, tu)); assertFalse("they do have to look", finds(22f, tu))
        val p = night(); p.hand("camp", "porch"); assertTrue(p.until(25f) { p.lookAt((p.state(ClimberState.Freeze).firstOrNull() ?: p.run.climbers.first { it.front }).at); p.run.leg == 1 && p.trek.todo != null }); p.look = p.away
        assertTrue("somebody is behind in the dark", p.until(4f) { p.state(ClimberState.Freeze).isNotEmpty() }); p.wait(tu.lampWiden); val w = p.run.lantern!!.wide; assertFalse(p.trek.onlyWalks); p.wait(1f); assertTrue("$w, then ${p.run.lantern!!.wide}", p.run.lantern!!.wide <= w && w < tu.lampFace)
    }
    /** Cut off while the way to the flag is whole: all wait for them, so they come sooner than while there is still a rope to tie. */
    @Test fun whoIsCutOff_comesSooner_onceTheWayIsWhole() {
        fun comes(whole: Boolean, with: Tuning = tu): Float {
            val p = trek(level(dark + ledges("nook -30 30 6"), listOf(Leg("porch", .5f, listOf("porch")), Leg("well", .5f, listOf("well")))), tu = with); p.hand("camp", "porch"); assertTrue(p.until(25f) { p.run.leg == 1 && p.allAt("porch") })
            val c = p.trek.party.all[5]; c.ledge = p.trek.w.ledges.first { it.key == "nook" }; c.last = c.ledge; c.at = c.ledge!!.at; p.trek.party.moved = true; if (whole) assertNotNull(p.hand("porch", "well")); val t = p.run.time; assertTrue(p.until(9f) { c.state == ClimberState.Tent }); return p.run.time - t
        }
        val soon = comes(true); assertTrue("$soon", soon <= tu.strandLast + .1f); val old = comes(true, tu.copy(strandLast = 1e9f)); assertTrue("without the rule $old", old > tu.trekStrand - 1f); val rope = comes(false); assertTrue("a rope could still be tied: $rope", rope > tu.trekStrand - .5f)
    }

    // ---- Ice ----

    private val cold = ledges("camp -32 9 18", "floe -8 14 20 Ice", "rock 16 20 20")
    private fun icy(coil: Float = .32f) = trek(level(cold, listOf(Leg("rock", coil, listOf("floe", "rock"))), setOf(Idea.Ice)))
    private fun Player.stages() = all<Event.Ice>().map { it.stage }

    @Test fun ropeBehind_pulses_comesBack_andGoesInFront_theIceFallsBehindThem() {
        for (gaze in listOf(false, true)) {
            val p = icy(); assertNotNull(p.pull("camp", "floe", gaze)); assertTrue(p.until(12f) { p.all<Event.Wasted>().isNotEmpty() }); assertTrue("only once all have set out over it", p.run.climbers.none { (it as Walker).ledge?.key == "camp" }); assertTrue(p.until(4f) { p.allAt("floe") }); assertEquals(0, p.stages().first()); assertFalse("still there", 2 in p.stages()); assertEquals(CueKind.Rope, p.run.cue!!.kind)
            p.takeBack(p.run.ropes.single(), gaze); assertTrue(p.run.ropes.isEmpty()); assertNotNull("gaze $gaze", p.pull("floe", "rock", gaze)); assertTrue(p.until(30f) { p.run.result != null }); assertEquals(6, p.run.result!!.count); assertEquals(0, p.all<Event.Fell>().size)
        }
    }
    @Test fun noRopeInTime_theyTumble_andTryAgain_withAllOfTheCoil() {
        val p = icy(); p.hand("camp", "floe"); assertTrue(p.until(30f) { p.all<Event.Fell>().isNotEmpty() }); assertEquals(listOf(0, 1, 1, 2), p.stages())
        assertTrue(p.timeOf<Event.Fell>() - p.events.first { it.second is Event.Ice }.first in tu.iceFall - .1f..tu.iceFall + .1f); assertEquals(6, p.all<Event.Fell>().size); assertTrue(p.run.ropes.isEmpty()); assertEquals(.32f, p.run.meter, .02f)
        // Nothing can be tied to a ledge that is not there, nor from it.
        assertNull(p.hand("camp", "floe")); p.at[1] = p.on("floe").at; p.frame(); assertNotEquals(Grab.Pull, p.grab(1)); p.release(1); p.rest(1)
        assertTrue(p.until(5f) { p.allAt("camp") }); assertTrue(p.until(tu.iceBack + 1f) { p.on("floe").crack == 0f }); assertNotNull(p.hand("camp", "floe"))
    }
    @Test fun withARopeOn_itHoldsUntilTheLastIsOffIt() {
        val p = icy(.7f); p.hand("camp", "floe"); assertTrue(p.until(12f) { p.allAt("floe") }); val at = p.events.first { it.second is Event.Ice }.first; while (p.run.time < at + tu.iceFall - 1f) p.frame(); assertNotNull(p.hand("floe", "rock"))
        assertTrue(p.until(30f) { p.run.result != null }); assertEquals(0, p.all<Event.Fell>().size); assertEquals(6, p.run.result!!.count)
    }
    @Test fun iceWithAFlag_holds() {
        val p = trek(level(cold, listOf(Leg("floe", .4f, listOf("floe")), Leg("rock", .4f, listOf("rock"))), setOf(Idea.Ice))); p.hand("camp", "floe"); p.wait(40f); assertEquals(0, p.stages().size); assertTrue(p.allAt("floe"))
    }
    @Test fun iceIdle_theGhostHandComesSoon() { val p = icy(.7f); p.hand("camp", "floe"); assertTrue(p.until(12f) { p.allAt("floe") }); assertTrue(p.until(tu.iceIdle + .5f) { p.run.cue?.kind == CueKind.GhostHand }); assertTrue(p.run.cue!!.at.to(p.on("floe").at) < 1e-4f) }

    // ---- Haul ----

    private val steep = ledges("camp -32 9 18", "stair 0 20 22", "lip -26 34 14", "top 4 50 14")
    private fun heavy(leg: Int = 0) = trek(level(steep, listOf(Leg("stair", .6f, listOf("stair")), Leg("lip", .6f, listOf("lip"), basket = true), Leg("top", .6f, listOf("top"))), setOf(Idea.Haul), haul = Haul("lip", "camp")), leg = leg)
    /** One pull of [down] metres; the hand stays closed. */
    private fun Player.stroke(h: Int, gaze: Boolean, down: Float = .24f) {
        val k = run.basket!!.handle; if (gaze) lookAt(k) else at[h] = k; frame(); assertEquals("${run.basket!!.up} ${at[h].to(run.basket!!.handle)} ${run.phase} ${run.leg} ${run.basket!!.handle} $k", Grab.Hold, grab(h)); slide(h, at[h] + P3(0f, -down, 0f))
    }
    @Test fun handOverHand_theBasketComesUp_byHandAndByGaze() {
        for (gaze in listOf(false, true)) {
            val p = heavy(); var n = 0; var h = 1; while (p.run.basket!!.up < 1f && n++ < 14) { p.stroke(h, gaze); if (p.run.basket!!.up < 1f && !gaze) { p.at[1 - h] = p.run.basket!!.handle; p.frame(); assertEquals(Grab.Hold, p.grab(1 - h)) }; p.release(h); p.rest(h); h = 1 - h }
            assertEquals("gaze $gaze", 1f, p.run.basket!!.up, 0f); assertTrue("$n strokes", n in 5..12); assertEquals(tu.haulNotches, p.all<Event.Hauled>().count { it.up })
        }
    }
    @Test fun aLighterLoad_comesUpWithLessRope_andTheGhostHandShowsLess() {
        fun up(weight: Float): Pair<Float, Float> {
            val p = trek(level(steep, listOf(Leg("lip", 1.5f, listOf("stair", "lip"), basket = true)), setOf(Idea.Haul), haul = Haul("lip", "camp", weight))); p.stroke(1, false, .12f); val got = p.run.basket!!.up; p.release(1); p.rest(1)
            p.hand("camp", "stair"); p.hand("stair", "lip"); assertTrue(p.until(40f) { p.allAt("lip") }); p.wait(9f); val c = p.run.cue!!; return got to c.at.y - c.to!!.y
        }
        val one = up(1f); val light = up(.6f); assertEquals(one.first / .6f, light.first, .02f); assertEquals(one.second * .6f, light.second, .01f)
    }
    @Test fun theHandle_hangsUnderThePulley_toItsRight() { val b = heavy().run.basket!!; assertTrue("${b.handle} ${b.pulley}", b.handle.x > b.pulley.x + .02f); assertEquals(.22f, b.pulley.y - b.handle.y, .01f) }
    @Test fun letGo_itSlipsBackToTheNotch_andNoFurther() {
        val p = heavy(); p.stroke(1, false, .30f); val up = p.run.basket!!.up; assertTrue(up > .2f); p.release(1); p.rest(1); p.wait(4f); val b = p.run.basket!!; assertTrue("${b.up}", b.up < up); assertEquals(b.notch, b.up, 1e-4f); assertTrue(b.notch > 0f); assertTrue(p.all<Event.Hauled>().any { !it.up }); assertFalse(b.held)
    }
    @Test fun theStretchWaitsForTheBasket_andAHandShowsHow() {
        val p = heavy(1); p.hand("stair", "lip"); assertTrue(p.until(20f) { p.allAt("lip") }); p.wait(3f); assertFalse(p.on("lip").planted); val c = p.run.cue!!; assertEquals(CueKind.GhostHand, c.kind); assertTrue(c.at.to(p.run.basket!!.handle) < .02f && c.to!!.y < c.at.y)
        var h = 1; repeat(12) { if (p.run.basket!!.up < 1f) { p.stroke(h, false); p.release(h); p.rest(h); h = 1 - h } }; assertTrue(p.until(1f) { p.on("lip").planted }); assertEquals(2, p.run.leg)
    }
    @Test fun basketPathAndHandle_areClearOfTheRock() { val p = heavy(); while (p.run.basket!!.up < 1f) { val b = p.run.basket!!; assertTrue(ROCK.depth(b.at) > .02f); assertTrue(ROCK.depth(b.handle) > .02f); p.stroke(1, false, .1f); p.release(1) } }

    // ---- the seventh ----

    private val long = ledges("camp -32 9 18", "nook -8 18 20", "ridge 18 30 18", "summit -8 48 14")
    private fun seven(leg: Int = 0) = trek(level(long, listOf(Leg("nook", .5f, listOf("nook")), Leg("summit", .9f, listOf("ridge", "summit"), basket = true), Leg("camp", 1.2f, listOf("camp"), flag = false)), setOf(Idea.Haul, Idea.Zip, Idea.Palm, Idea.Ice), haul = Haul("ridge", "nook")), leg = leg)

    @Test fun hob_isFoundAtTheNook_ridesTheBasket_andWalksOnWithThem() {
        val p = seven(); assertEquals(6, p.run.climbers.size); p.hand("camp", "nook"); assertTrue(p.until(20f) { p.run.leg == 1 }); assertEquals(7, p.run.climbers.size); val hob = p.run.climbers[6]; p.frame(); assertEquals(ClimberState.Ride, hob.state); assertTrue(hob.at.to(p.run.basket!!.at) < .03f)
        assertTrue(p.until(tu.hobWait + tu.hobStill + .5f) { p.run.still == 0f }); p.hand("nook", "ridge"); p.hand("ridge", "summit"); var h = 1; repeat(12) { if (p.run.basket!!.up < 1f) { p.stroke(h, false); assertTrue(hob.at.to(p.run.basket!!.at) < .03f || p.run.basket!!.up == 1f); p.release(h); p.rest(h); h = 1 - h } }
        assertTrue(p.until(30f) { p.allAt("summit") }); assertEquals(2, p.run.leg); assertTrue(p.on("summit").planted)
        // Home: no flag, and he is the last down. Without a hand the carved one comes by itself, and it is over when all seven stand on it.
        p.hand("summit", "camp"); assertTrue(p.until(40f) { p.all<Event.Zipped>().any { it.last } }); assertEquals(6, p.all<Event.Zipped>().last().climber); assertTrue(p.until(40f) { p.run.result != null }); assertEquals(7, p.run.result!!.count); assertEquals(2, p.run.result!!.flag); assertEquals(7, p.run.palm!!.aboard); assertTrue(p.run.palm!!.wooden); p.wait(3f); assertEquals(7, p.run.palm!!.aboard)
    }
    @Test fun atHome_theyStepOnThePlayersPalm() {
        val p = seven(2); assertEquals(7, p.run.climbers.size); p.hand("summit", "camp"); assertTrue(p.until(40f) { p.allAt("camp") }); p.palm[1] = p.on("camp").at + P3(0f, 0f, .09f); p.at[1] = p.palm[1]!!; assertTrue(p.until(8f) { p.run.result != null }); assertFalse(p.run.palm!!.wooden); assertEquals(7, p.run.palm!!.aboard)
        p.palm[1] = p.palm[1]!! + P3(.1f, .1f, .1f); p.wait(1f); assertTrue("they stay on it", p.run.climbers.all { it.at.to(p.palm[1]!!) < .08f })
    }

    // ---- the carved hand ----

    @Test fun carvedHand_leavesOnceEmpty_andTakesNobodyUnasked() {
        val spires = ledges("camp -32 12 20", "turret 6 18 22", "bell 0 58 20"); val p = trek(level(spires, listOf(Leg("turret", .05f, listOf("turret")), Leg("bell", .25f, listOf("bell"))), setOf(Idea.Palm)))
        fun tap(k: String) { p.lookAt(p.on(k).at); p.frame(); p.grab(1); p.wait(.15f); p.release(1); p.frame() }
        tap("camp"); assertTrue(p.until(9f) { p.run.palm?.aboard == 6 }); tap("turret"); assertTrue(p.until(9f) { p.allAt("turret") }); p.wait(tu.woodDone + .2f); assertNull(p.run.palm); p.wait(4f); assertTrue(p.allAt("turret"))
        tap("turret"); assertTrue(p.until(9f) { p.run.palm?.aboard == 6 }); tap("bell"); assertTrue(p.until(12f) { p.run.result != null })
    }

    // ---- the end ----

    @Test fun whateverTheyDo_whenItEnds_everybodyStandsOnALedge() {
        val hill = ledges("camp -32 9 18", "perch 0 30 22", "meadow 34 10 22")
        for (s in ClimberState.values()) for (t in listOf(.1f, .8f)) {
            val p = trek(level(hill, listOf(Leg("perch", .8f, listOf("perch")), Leg("meadow", .6f, listOf("meadow"))), setOf(Idea.Zip, Idea.Palm), day = 9f)); val r = p.hand("camp", "perch") as Cord; assertTrue(p.until(9f) { p.run.daylight <= .03f })
            for (o in p.run.climbers) { o as Walker; o.ledge = null; o.on = null; o.back = null; o.last = p.trek.w.camp; o.fell = o.at; o.out = 5f
                when (s) { ClimberState.Walk, ClimberState.Crouch, ClimberState.Tug, ClimberState.Dangle, ClimberState.Zip, ClimberState.Freeze -> { o.on = r; o.dir = if (r.a === o.last) 1 else -1; o.ropeT = if (o.dir > 0) t else 1 - t; o.gone = r.span * t }; ClimberState.Wait, ClimberState.Cheer -> o.ledge = p.trek.w.camp; else -> {} }
                o.state = s }
            assertTrue("$s", p.until(6f) { p.run.result != null }); p.wait(3f); for (c in p.run.climbers) { c as Walker; assertNotNull("$s: ${c.state}", c.ledge); assertTrue("$s ${c.at.to(c.ledge!!.at)}", c.at.to(c.ledge!!.at) < .09f); assertTrue(c.onLedge) }
        }
    }
}
