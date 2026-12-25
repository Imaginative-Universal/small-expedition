package com.jamesashley.expedition.sim

import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

/** What strangers did not understand (production/reviews/c1-merged.md, 3 and 6): Hob, the hand at the end, the ice, the light. */
class StrangerTest {
    private val tu = Tuning()
    private val long = ledges("camp -32 9 18", "nook -8 18 20", "ridge 18 30 18", "summit -8 48 14")
    private fun seven(leg: Int = 0, vararg more: Idea) = trek(level(long, listOf(Leg("nook", .5f, listOf("nook")), Leg("summit", .9f, listOf("ridge", "summit"), basket = true), Leg("camp", 1.2f, listOf("camp"), flag = false)), setOf(Idea.Haul, Idea.Zip, Idea.Palm, *more), haul = Haul("ridge", "nook")), leg = leg)
    private fun beside(a: Anchor) = a.at + P3(0f, 0f, .09f)
    private fun Player.state(s: ClimberState) = run.climbers.filter { it.state == s }

    // ---- Hob ----

    @Test fun hobFound_allStandsStill_forThreeSeconds_onceOnly() {
        val p = seven(0, Idea.Wind); p.hand("camp", "nook"); assertTrue(p.until(40f) { p.run.still > 0f }); val first = p.run.time; assertEquals(7, p.run.climbers.size); assertEquals(0, p.all<Event.HobFound>().size)
        // It waits for the others, not for ever, and those who are there stay.
        while (p.all<Event.HobFound>().isEmpty()) { assertEquals(tu.hobStill, p.run.still, 0f); assertTrue(p.run.time - first < tu.hobWait + .1f); p.frame() }
        val at = p.run.time; assertTrue(p.run.time - first >= tu.hobWait - .1f || p.run.climbers.count { it.id < 6 && (it as Walker).ledge?.key == "nook" } == 6)
        val e = p.all<Event.HobFound>(); assertTrue(e[0].at.to(p.run.basket!!.at) < .01f); assertEquals(tu.hobStill, p.run.still, .05f)
        while (p.run.still > 0f) {
            assertEquals(GustStage.None, p.run.gust.stage); assertEquals(99f, p.run.gustIn, 0f); assertFalse("no haul", p.trek.hoist!!.open)
            p.at[1] = p.run.basket!!.handle; p.frame(); if (p.run.still > 0f) { assertNotEquals(Grab.Hold, p.grab(1)); p.release(1); p.rest(1) }
        }
        assertEquals(tu.hobStill, p.run.time - at, .1f); assertEquals(0f, p.run.basket!!.up, 0f); p.frame(); assertTrue("then on", p.trek.hoist!!.open)
        p.wait(20f); assertEquals(1, p.all<Event.HobFound>().size); assertEquals(0f, seven(1).also { it.wait(.2f) }.run.still, 0f)
    }
    @Test fun whoeverHangs_whenHobIsFound_doesNotFallMeanwhile_andNoDaylightIsLost() {
        val l = level(long, listOf(Leg("nook", .5f, listOf("nook")), Leg("summit", .9f, listOf("ridge", "summit"), basket = true)), setOf(Idea.Haul), day = 90f, haul = Haul("ridge", "nook"))
        val p = trek(l); val r = p.hand("camp", "nook") as Cord; assertTrue(p.until(40f) { p.run.climbers[0].rope >= 0 && p.run.climbers[1].rope >= 0 }); p.wait(1f)
        val c = p.run.climbers.last { it.rope >= 0 } as Walker; c.state = ClimberState.Dangle; c.left = 1f; c.hang = 30f
        assertTrue(p.until(40f) { p.run.still > 0f }); p.frame(); val left = c.left; val day = p.run.daylight; while (p.run.still > .05f) p.frame(); assertEquals("he is not waited for for ever", 1, p.all<Event.HobFound>().size); assertEquals(left, c.left, 1e-4f); assertEquals(day, p.run.daylight, 1e-4f); assertSame(r, c.on)
        p.wait(1f); assertTrue(c.left < left); assertTrue(p.run.daylight < day)
    }

    // ---- the gust, heard before it is seen ----

    @Test fun everyGust_isCertainASecondAhead_withItsSide() {
        val p = trek(level(ledges("camp -38 11 19", "gap 38 19 17"), listOf(Leg("gap", 1f, listOf("gap"))), setOf(Idea.Wind))); assertEquals(99f, p.run.gustIn, 0f); p.hand("camp", "gap")
        var from = -1f; var side = 0; var n = 0
        while (p.run.time < 60f && p.run.result == null) { val was = p.all<Event.GustWarn>().size; p.frame(); val now = p.all<Event.GustWarn>()
            if (now.size > was) { n++; assertTrue("gust $n was not told", from >= 0f); assertEquals(tu.gustAhead, p.run.time - from, .06f); assertEquals(side, now.last().side); from = -1f }
            else if (p.run.gustIn < 99f) { if (from < 0f) from = p.run.time; side = p.run.gustSide; assertTrue(side == 1 || side == -1) } }
        assertTrue("$n", n >= 1)
    }

    // ---- the end ----

    @Test fun whoPlaysWithHands_catchesThemOnTheirOwn_theCarvedHandStaysAway() {
        val p = seven(2); p.hand("summit", "camp"); assertTrue(p.until(40f) { p.allAt("camp") }); assertTrue(p.trek.byFingers)
        // They take their time, longer than the carved hand would for others; the ghost palm shows what is wanted.
        p.wait(tu.woodComes + 4f); assertNull(p.run.palm?.takeIf { it.wooden }); assertTrue(p.run.cue!!.let { it.kind == CueKind.GhostHand && it.flat })
        p.palm[1] = beside(p.on("camp")); p.at[1] = p.palm[1]!!; assertTrue(p.until(8f) { p.run.result != null }); assertFalse(p.run.palm!!.wooden); assertEquals(7, p.run.palm!!.aboard)
        // Anywhere in front of them, and they stay on it.
        val to = P3(p.eye.x + .1f, p.eye.y - .3f, p.eye.z - .45f); while (p.palm[1]!!.to(to) > .005f) { val a = p.palm[1]!!; p.palm[1] = a + (to - a) * minOf(1f, .4f * p.dt / a.to(to)); p.at[1] = p.palm[1]!!; p.frame() }
        p.wait(2f); assertEquals(7, p.run.palm!!.aboard); assertTrue(p.run.climbers.all { it.at.to(to) < .08f })
        // The hand goes: the carved one is there in its place, and nobody falls out of the last scene.
        p.palm[1] = null; p.wait(2f); assertTrue(p.run.palm!!.wooden); assertEquals(7, p.run.palm!!.aboard); assertTrue(p.run.climbers.all { it.at.to(to) < .08f })
    }
    @Test fun byGaze_orWithNoHandSeen_theCarvedHandComesSoon_andLateForWhoeverNeverOpensTheirs() {
        for ((how, most) in listOf("gaze" to tu.woodComes, "lost" to tu.woodComes, "never" to tu.woodLate)) {
            val p = seven(2); if (how == "gaze") p.gaze("summit", "camp") else p.hand("summit", "camp"); assertEquals(how != "gaze", p.trek.byFingers)
            if (how == "lost") { p.lost[0] = true; p.lost[1] = true }; p.look = p.away; assertTrue(p.until(40f) { p.allAt("camp") }); val t = p.run.time
            assertTrue(how, p.until(most + 1f) { p.run.palm?.wooden == true }); if (how == "never") assertTrue(p.run.time - t > tu.woodComes + 3f); assertTrue(p.until(15f) { p.run.result != null }); assertEquals(7, p.run.palm!!.aboard)
        }
    }

    // ---- the ice ----

    private val cold = ledges("camp -32 9 18", "floe -8 14 20 Ice", "rock 16 20 20")
    private fun icy(coil: Float = .32f) = trek(level(cold, listOf(Leg("rock", coil, listOf("floe", "rock"))), setOf(Idea.Ice)))
    @Test fun theFirstIce_cracksInSteps_andOnlyUnderAClimber_andItsRopeSpringsBack() {
        // Rope enough for the next one, so that only the ice can take this one.
        val p = icy(.7f); p.hand("camp", "floe"); val f = p.on("floe"); val seen = LinkedHashSet<Float>(); var alone = 0
        while (p.run.time < 60f && f.crack < 1f) { val was = (f as Ledge).iced; val stood = p.trek.party.standsOn(f); p.frame(); seen += f.crack; if (was >= 0f && !stood && !p.trek.party.standsOn(f)) { alone++; assertEquals("rests while nobody is on it", was, f.iced, 1e-6f) } }
        assertEquals("$seen", 5, seen.size); assertEquals(listOf(0, 1, 1, 2), p.all<Event.Ice>().map { it.stage }); assertEquals(0, p.all<Event.Wasted>().size); assertEquals(1, p.all<Event.Recoiled>().size); assertTrue(p.run.ropes.isEmpty())
    }
    @Test fun theFirstIce_restsWhileNobodyIsOnIt() {
        val p = icy(); p.hand("camp", "floe"); val f = p.on("floe") as Ledge; assertTrue(p.until(20f) { f.iced > 2f }); for (c in p.trek.party.all) { p.trek.party.stand(c, p.trek.w.camp, ClimberState.Wait) }
        val r = p.run.ropes.single() as Cord; p.trek.drop(r); p.frame(); val was = f.iced; p.wait(tu.iceFall + 5f); assertEquals(was, f.iced, .1f); assertTrue(f.crack < 1f)
    }

    private val wide = ledges("camp -34 9 18", "floe 12 17 20 Ice", "rock 40 24 20")
    /** What pulses "take me back", or is too steep for anybody, comes back at once, also while the wind blows; a rope they need is only held then. */
    @Test fun inAGust_theRopeTheGameOffers_comesBack_butNotOneTheyNeed() {
        var seen = 0
        val far = ledges("camp -38 11 19", "gap 38 19 17", "floe 4 24 19 Ice", "rock -30 28 18")
        for (gaze in listOf(false, true)) for (k in 0..24) {
            val p = trek(level(far, listOf(Leg("gap", 1f, listOf("gap")), Leg("rock", .44f, listOf("floe", "rock"))), setOf(Idea.Ice, Idea.Wind))); p.hand("camp", "gap"); if (!p.until(60f) { p.trek.leg == 1 && p.allAt("gap") }) continue
            p.wait(k * .7f); val r = p.hand("gap", "floe") ?: continue
            if (!p.until(14f) { p.run.cue?.kind == CueKind.Rope && r.wasted > 0f && p.run.gust.stage != GustStage.None } || p.run.gust.stage == GustStage.None) continue
            if (gaze) p.lookAt(r.at(.5f)) else p.at[1] = r.at(.5f); p.frame(); if (p.grab(1) != Grab.Hold) continue; p.slide(1, p.at[1] + P3(0f, .09f, .14f)); val blows = p.run.gust.stage != GustStage.None; p.release(1); val over = p.trek.party.occupied(r as Cord); if (over) p.until(6f) { !p.trek.party.occupied(r) }; p.wait(.3f)
            if (blows) { seen++; assertTrue("gaze $gaze, after ${k * .5f} s", p.run.ropes.isEmpty()) }
        }
        println("offers in a gust: $seen"); assertTrue("$seen", seen >= 2)
        val p = trek(level(ledges("camp -38 11 19", "gap 38 19 17"), listOf(Leg("gap", 1.6f, listOf("gap"))), setOf(Idea.Wind))); val r = p.hand("camp", "gap")!!; assertTrue(p.until(8f) { p.run.gust.stage != GustStage.None })
        p.at[1] = r.at(.5f); p.frame(); assertEquals(Grab.Hold, p.grab(1)); p.slide(1, p.at[1] + P3(0f, .09f, .14f)); p.release(1); p.wait(.3f); assertTrue(r in p.run.ropes)
    }
    /** While the next rope must wait until all are over, nobody waits long, however far it is; and they keep apart. */
    @Test fun whileThePlayerCanDoNothing_theyHurryAcross() {
        val p = trek(level(wide, listOf(Leg("rock", .56f, listOf("floe", "rock"))), setOf(Idea.Ice)))
        p.hand("camp", "floe"); val t = p.run.time; var near = 9f
        assertTrue(p.until(20f) { val on = p.trek.party.all.filter { it.on != null && it.occupies && it.state == ClimberState.Walk }; for (a in on) for (b in on) if (a !== b) near = minOf(near, a.at.to(b.at)); p.all<Event.Wasted>().isNotEmpty() })
        println("held for ${p.run.time - t} s, nearest ${near * 1000} mm"); assertTrue("${p.run.time - t} s", p.run.time - t < 8f); assertTrue("two bodies apart, a body is 15 mm wide: $near", near > .030f)
    }

    // ---- the light ----

    private val dark = ledges("camp -32 9 18", "porch 0 14 20", "well 30 22 20")
    @Test fun inTheDark_theMarkAsksForALook_notForAHand_andTheLightGoesWithTheEyesInTheSameFrame() {
        val p = trek(level(dark, listOf(Leg("porch", .5f, listOf("porch")), Leg("well", .5f, listOf("well"))), setOf(Idea.Night), Sky.Night)); p.hand("camp", "porch"); p.look = p.away
        assertTrue(p.until(8f) { p.state(ClimberState.Freeze).isNotEmpty() }); val t = p.run.time; assertTrue("soon, the first time", p.until(tu.lampFirst + .5f) { p.run.cue?.kind == CueKind.Look }); assertTrue(p.run.time - t <= tu.lampFirst + .5f)
        // The hands do whatever they like, the light does not care; the eyes move, and it is there in that frame.
        val was = p.run.lantern!!.look; for (i in 0..40) { p.at[1] = p.at[1] + P3(.004f, .003f, -.005f); p.frame(); assertTrue(angle(p.eye, p.run.lantern!!.look, p.eye + was) < .01f) }
        p.lookAt(p.state(ClimberState.Freeze)[0].at); p.frame(); assertTrue(angle(p.eye, p.run.lantern!!.look, p.state(ClimberState.Freeze).firstOrNull()?.at ?: p.run.climbers.first { it.rope >= 0 }.at) < 1f); p.wait(.4f); assertTrue("and they walk", p.run.climbers.any { it.state == ClimberState.Walk })
        p.look = p.away; assertTrue(p.until(8f) { p.state(ClimberState.Freeze).isNotEmpty() }); p.wait(tu.lampFirst + .5f); assertNotEquals("later it comes later", CueKind.Look, p.run.cue?.kind)
    }

    /** A face points higher than its eyes: with only the head known the light still finds them, by the eyes it is no wider than before. */
    @Test fun withoutTheEyes_theLightIsWider_andFindsThem_tenDegreesUnderTheFace() {
        for (byEyes in listOf(true, false)) {
            val p = trek(level(dark, listOf(Leg("porch", .5f, listOf("porch")), Leg("well", .5f, listOf("well"))), setOf(Idea.Night), Sky.Night)); p.run.byEyes = byEyes; p.hand("camp", "porch"); p.look = p.away
            assertTrue(p.until(8f) { p.state(ClimberState.Freeze).isNotEmpty() }); assertEquals(if (byEyes) tu.lampWide else tu.lampFace, p.run.lantern!!.wide, 0f)
            val c = p.state(ClimberState.Freeze)[0]; val d = (c.at - p.eye).unit(); val h = kotlin.math.hypot(d.x, d.z); val a = kotlin.math.atan2(d.y, h) + Math.toRadians(10.0).toFloat(); val k = kotlin.math.cos(a) / h
            p.look = P3(d.x * k, kotlin.math.sin(a), d.z * k); p.wait(.4f); assertEquals("by the eyes $byEyes", byEyes, c.state == ClimberState.Freeze)
        }
    }

    // ---- a hand that is there before them ----

    private fun early(): Player { val l = level(ledges("camp -32 9 18", "turret 14 16 21", "knob 37 28 13"), listOf(Leg("turret", .05f, listOf("turret")), Leg("knob", .6f, listOf("knob"))), setOf(Idea.Palm)); return Player(Trek(l, ROCK, EYE, tu, 0), 1f / 72) }
    @Test fun aHandAtTheCampFromTheStart_hasTheFirstWithinTwoSeconds_andAllWithinFive() {
        for (late in listOf(0f, .8f, 1.5f)) {
            val p = early(); val at = p.trek.w.camp.at + P3(.02f, .02f, .06f); while (p.run.time < 12f && p.all<Event.SteppedOnPalm>().size < 6) { p.palm[0] = if (p.run.time >= late) at else null; p.frame() }
            val on = p.events.filter { it.second is Event.SteppedOnPalm }.map { it.first }; assertEquals(6, on.size); assertTrue("$late: $on", on[0] - late < 2f && on[5] - late < 5f)
        }
        // A hand on its way, a hand elsewhere, or a tilted one changes nothing; nor does any on a level without the palm.
        for (how in 0..2) { val p = early(); val c = p.trek.w.camp.at; p.until(3.5f) { p.palm[0] = if (how == 0) c + P3(.3f * kotlin.math.sin(p.run.time * 6f), .02f, .06f) else if (how == 1) c + P3(.3f, .1f, .1f) else c + P3(.02f, .02f, .06f); p.flat = if (how == 2) .05f else 1f; false }; assertEquals("$how", Phase.Camp, p.run.phase) }
    }
    @Test fun whoeverDoesNothing_isShownThePalm_asSoonAsTheyAreOut() {
        val p = early(); assertTrue(p.until(tu.campTime + .1f) { p.run.phase == Phase.Climb }); assertTrue(p.run.time > tu.campTime - .1f); assertTrue(p.until(.5f) { p.run.cue?.kind == CueKind.GhostHand }); assertTrue(p.run.cue!!.flat); p.wait(20f); assertEquals(CueKind.GhostHand, p.run.cue?.kind)
    }

    /** Film k12: the ring at the empty tent pulsed while all six rode on the hand. */
    @Test fun whileTheyRide_theRingAtTheCampIsSilent() {
        val p = early(); val at = p.trek.w.camp.at + P3(.02f, .02f, .06f); p.palm[0] = at; assertTrue(p.until(6f) { p.run.palm?.aboard == 6 }); var coil = 0
        for (k in 1..300) { p.palm[0] = at + P3(.0002f, .0006f, .0004f) * k.toFloat(); p.frame(); if (p.run.cue?.kind == CueKind.Coil) coil++ }; assertEquals(6, p.run.palm!!.aboard); assertEquals(0, coil)
    }

    // ---- the last goal is reached ----

    /** Film k12: a gust came when all were home on 8. Whatever the wind is about to do then, it dies away and does not come back. */
    @Test fun onceTheLastGoalIsReached_theWindIsOver() {
        val stages = HashSet<GustStage>(); var told = 0
        for (k in 0..14) {
            val p = trek(level(ledges("camp -38 11 19", "gap 38 19 17", "top 6 34 15"), listOf(Leg("gap", 1f, listOf("gap")), Leg("top", .9f, listOf("top"), flag = false)), setOf(Idea.Wind, Idea.Palm))); p.hand("camp", "gap"); assertTrue(p.until(60f) { p.trek.leg == 1 && p.allAt("gap") })
            p.wait(k * 1.1f); assertNotNull(p.hand("gap", "top")); var was = GustStage.None; var soon = false; assertTrue(p.until(60f) { if (!p.trek.over) { was = p.run.gust.stage; soon = p.run.gustIn < 99f }; p.trek.over }); stages += was; if (soon) told++
            for (i in 0 until 1200) { assertEquals("$k", GustStage.None, p.run.gust.stage); assertEquals(99f, p.run.gustIn, 0f); p.frame() }
        }
        println("wind when it ended: $stages, about to come $told"); assertTrue("$stages", GustStage.Warn in stages || GustStage.Blow in stages)
    }

    // ---- one thing at a time ----

    /** On 4 the first gust met three to five on the rope. */
    @Test fun onExpedition4_theFirstGustMeetsOneClimber_theOthersWaitUntilItIsOver() {
        for (id in listOf(4, 8)) for (holds in listOf(false, true)) {
            val p = trek(level(ledges("camp -36 11 19", "gap 16 15 17"), listOf(Leg("gap", .75f, listOf("gap"))), setOf(Idea.Wind), id = id)); val r = p.hand("camp", "gap")!!; assertTrue(p.until(8f) { p.run.gustIn < 99f }); var most = 0
            while (p.all<Event.GustEnd>().isEmpty()) { if (holds && p.run.gust.stage == GustStage.Warn && !r.held) { p.at[1] = r.at(.5f); p.frame(); assertEquals(Grab.Hold, p.grab(1)) }; p.frame(); most = maxOf(most, p.trek.party.all.count { it.occupies }) }
            if (id == 8) { assertTrue("$most", most > 1); continue }
            assertEquals(1, most); assertEquals(if (holds) 0 else 1, p.all<Event.Slipped>().size); if (holds) p.release(1)
            assertTrue("then they come", p.until(2f) { p.trek.party.all.count { it.occupies } > 1 })
        }
    }
    @Test fun theWindOfAMountain_comesFromOneSide() {
        val p = trek(level(ledges("camp -38 11 19", "gap 38 19 17"), listOf(Leg("gap", .2f, listOf("gap"))), setOf(Idea.Wind))); p.trek.w.coil = 1f; assertNotNull(p.hand("camp", "gap")); val told = HashSet<Int>()
        while (p.run.time < 60f && p.run.result == null) { if (p.run.gustSide != 0) told += p.run.gustSide; p.frame() }
        val s = p.all<Event.GustWarn>().map { it.side }; assertTrue("$s", s.size >= 2); assertEquals(setOf(-1), s.toSet()); assertEquals(setOf(-1), told)
    }
    /** On 6 a quick player had all six over the first ice before it ever cracked. */
    @Test fun theFirstCrack_comesSoonAfterTheGroan_andTheIceFallsNoEarlier() {
        val p = icy(.7f); p.hand("camp", "floe"); assertTrue(p.until(30f) { p.all<Event.Ice>().size == 4 }); val at = p.events.filter { it.second is Event.Ice }.map { it.first }
        assertTrue("$at", at[1] - at[0] <= 5f); assertEquals(20f, at[3] - at[0], .2f)
    }

    // ---- where to begin ----

    /** Two reviewers and the owner did not know where to begin on 1. */
    @Test fun onExpedition1_theGhostHandShowsAtOnce_goesWithThePinch_andIsLateAgainOnceARopeIsTied() {
        for (id in listOf(1, 2)) for (gaze in listOf(false, true)) {
            val p = trek(level(ledges("camp -32 9 18", "porch 0 14 20", "well 30 22 20"), listOf(Leg("porch", .5f, listOf("porch")), Leg("well", .5f, listOf("well"))), id = id)); p.wait(.1f)
            if (id == 2) { assertEquals(CueKind.Coil, p.run.cue?.kind); continue }
            val c = p.run.cue!!; assertEquals(CueKind.GhostHand, c.kind); assertFalse(c.flat); assertTrue(c.at.to(p.on("camp").at) < .001f && c.to!!.to(p.on("porch").at) < .001f)
            // The pinch takes the rope: gone in that frame, and while it is pulled; it springs back: there again.
            if (gaze) p.lookAt(p.on("camp").at) else p.at[1] = p.on("camp").at; p.frame(); assertEquals(Grab.Pull, p.grab(1)); p.frame(); assertNull(p.run.cue); p.wait(1f); assertNull(p.run.cue)
            p.look = p.away; p.slide(1, p.on("camp").at + P3(.12f, .16f, .10f)); p.release(1); p.wait(.2f); assertTrue(p.run.ropes.isEmpty()); assertEquals(CueKind.GhostHand, p.run.cue?.kind)
            assertNotNull(if (gaze) p.gaze("camp", "porch") else p.hand("camp", "porch")); assertTrue(p.until(20f) { p.trek.leg == 1 && p.allAt("porch") }); val t = p.run.time; assertTrue(p.until(tu.trekIdle + 1f) { p.run.cue?.kind == CueKind.GhostHand }); assertTrue(p.run.time - t > 2f)
        }
    }

    /** On 7 of 2026-12-24, 18:24, the handle hung 2 degrees from the ring of the ledge it belongs to. */
    @Test fun theBasketsHandle_standsClearOfTheRing_fromTheSeat() {
        assumeTrue(try { Class.forName("com.jamesashley.expedition.levels.Levels"); Class.forName("com.jamesashley.expedition.terrain.Massif"); true } catch (_: ClassNotFoundException) { false }); var n = 0
        for (l in Real.levels.filter { it.haul != null }) { val p = trek(l.placed(FOOT, 0f), Real.rock(l, Stand(FOOT, 0f, Base.Top))); val h = p.run.basket!!.handle; val t = p.on(l.haul!!.top); n++
            for (x in listOf(-.1f, 0f, .1f)) for (y in listOf(-.1f, 0f, .1f)) { val e = p.eye + P3(x, y, 0f); val a = angle(e, (h - e).unit(), t.at); assertTrue("level ${l.id} from $x $y: $a", a > 4f) }
            assertTrue("in the rock", p.trek.surfaces.depth(h) > .015f) }
        assertTrue(n >= 2)
    }

    // ---- Fitz in the basket ----

    /** On 7 hurt Fitz is the load. Pulled up at once, before a rope is there, he is up alone: that wins no flag, and the climb goes on as ever. */
    @Test fun onExpedition7_FitzIsPulledUp_andWinsNoFlagAlone() {
        for (id in listOf(7, 5)) for (early in listOf(true, false)) {
            val p = trek(level(ledges("camp -31 9 20", "porch 29 28 12", "lip -18 41 12", "crown 3 58 4"), listOf(Leg("porch", .8f, listOf("porch")), Leg("lip", .8f, listOf("lip"), basket = true), Leg("crown", .8f, listOf("crown"))), setOf(Idea.Haul), haul = Haul("lip", "camp"), id = id))
            val fitz = p.run.climbers[5]; assertEquals("$id", if (id == 7) ClimberState.Ride else ClimberState.Wait, fitz.state); if (id == 7) assertTrue(fitz.at.to(p.run.basket!!.at) < .03f)
            fun haul() { repeat(12) { if (!p.trek.hoist!!.done) { p.look = p.away; p.at[1] = p.run.basket!!.handle; p.frame(); assertEquals(Grab.Hold, p.grab(1)); p.slide(1, p.at[1] + P3(0f, -.2f, 0f)); p.release(1); p.rest(1) } }; assertTrue(p.trek.hoist!!.done); p.wait(.2f) }
            if (early) haul(); if (early && id == 7) assertEquals("lip", (fitz as Walker).ledge?.key)
            assertNotNull(p.hand("camp", "porch")); assertTrue(p.until(30f) { p.trek.leg == 1 }); if (!early) { haul(); p.wait(1f) }; p.wait(3f); assertEquals("no flag without a rope", 1, p.trek.leg)
            assertNotNull(p.hand("porch", "lip")); assertTrue("$id $early", p.until(30f) { p.trek.leg == 2 }); assertNotNull("$id $early to the top", p.hand("lip", "crown")); assertTrue("$id $early ${p.trek.party.all.map { "${it.state}@${it.ledge?.key}" }}", p.until(40f) { p.run.result != null }); assertEquals(6, p.run.result!!.count)
        }
    }

    // ---- the picture at the top ----

    /** Found by the bots in Free Climb (seed 1026, stage 3): some went round by a ledge that became the last goal while they stood on it, and were missing in the end. */
    @Test fun whoStandsOnTheLastGoalBeforeItIsOne_isThereInTheEnd() {
        val p = trek(level(ledges("camp -32 9 18", "near 0 14 20", "far 30 22 20"), listOf(Leg("near", 1.5f, listOf("near")), Leg("far", 1.5f, listOf("far")))))
        p.hand("camp", "far"); assertTrue(p.until(40f) { p.allAt("far") }); p.hand("far", "near"); assertTrue(p.until(20f) { p.trek.leg == 1 })
        val stayed = p.run.climbers.count { (it as Walker).ledge?.key == "far" }; assertTrue("some never left: $stayed", stayed > 0)
        var k = 0; while (p.run.result == null && k++ < 6) if (!p.next()) p.wait(5f)
        p.until(30f) { p.run.result != null }; assertEquals(6, p.run.result!!.count); assertEquals(2, p.run.result!!.flag)
    }

    // ---- no way round is a dead end ----

    /** Any one rope tied beside the way, then only what the game shows: every stretch of every level ends. Found by a newcomer who went in a circle for 280 s. */
    @Test fun afterAnyDetour_whatTheGameShows_leadsOn() {
        assumeTrue(try { Class.forName("com.jamesashley.expedition.levels.Levels"); Class.forName("com.jamesashley.expedition.terrain.Massif"); true } catch (_: ClassNotFoundException) { false })
        var n = 0; val bad = ArrayList<String>()
        for (l in Real.levels) for (i in l.legs.indices) for (b in l.ledges.map { it.key }) {
            val p = trek(l.placed(FOOT, 0f), Real.rock(l, Stand(FOOT, 0f, Base.Top)), i); val t = p.trek; p.wait(.3f); val x = t.start; val y = p.on(b) as Ledge
            if (x === y || t.w.joined(x, y) || p.hand(x.key, b) == null) continue
            p.until(25f) { p.shine(); t.leg != i || p.allAt(b) }; p.look = p.away; n++; var k = 0
            while (t.leg == i && !t.over && k++ < 30) if (!p.next() && t.leg == i && !t.over && t.todo == null && !t.pullNow) p.wait(5f)
            if (t.leg == i && !t.over) bad += "level ${l.id} leg ${i + 1} by $b"
        }
        println("detours: $n"); assertTrue("$n", n > 20); assertEquals("[]", bad.toString())
    }
}
