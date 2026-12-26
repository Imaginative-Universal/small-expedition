package com.jamesashley.expedition.sim

import org.junit.Assert.*
import org.junit.Test

/** The ideas of the full game, one at a time on small levels (design/gdd/full-game-rules.md). Each by hand and by gaze alone. */
class IdeasTest {
    private val tu = Tuning()
    private fun Player.state(s: ClimberState) = run.climbers.filter { it.state == s }

    // ---- Zip ----

    private val slope = ledges("camp -32 9 18", "perch 0 30 22", "meadow 34 10 22", "crown 34 62 11")
    private fun down(leg: Int = 1, coil: Float = .6f) = trek(level(slope, listOf(Leg("perch", .8f, listOf("perch")), Leg("meadow", coil, listOf("meadow"))), setOf(Idea.Zip)), leg = leg)

    @Test fun ropeDownhill_isRidden_evanLast_andHeShootsPastTheEnd() {
        val p = down(); p.wait(.2f); val r = p.hand("perch", "meadow")!!; assertTrue(r.zip); assertTrue(p.until(15f) { p.state(ClimberState.Fly).isNotEmpty() }); val z = p.all<Event.Zipped>()
        assertEquals(6, z.map { it.climber }.toSet().size); assertEquals(4, z.last().climber); assertEquals(listOf(true), z.filter { it.last }.map { it.last }); val c = p.state(ClimberState.Fly).single(); assertEquals(4, c.id); assertTrue(p.on("meadow").planted)
        val from = p.on("meadow").at; var far = 0f; var fast = 0f; var was = c.at; var sat = 0f; val t = p.run.time
        while (c.state == ClimberState.Fly) { p.frame(); if (c.state == ClimberState.Fly) { far = maxOf(far, c.at.to(from)); if (c.clock <= tu.flyTime) fast = maxOf(fast, c.at.to(was) / p.dt); if (c.landed > 0f) { sat += p.dt; assertEquals("on the table", FOOT.y, c.at.y, 1e-3f) }; was = c.at; assertTrue("in the rock", ROCK.depth(c.at) > 0f) } }
        assertTrue("${p.run.time - t}", p.run.time - t in tu.flyTime + .2f..tu.flyTime + tu.sits + .2f); assertEquals("he sits where he came down", tu.sits, sat, .05f); assertTrue("$far", far in .1f..0.3f); assertTrue("slow enough to catch: $fast", fast < .16f)
        assertTrue("he trots back", p.until(4f) { p.allAt("meadow") }); assertTrue(p.until(1f) { p.run.result != null }); assertEquals(0, p.all<Event.Caught>().size)
    }
    @Test fun evan_isTheOnlyLastOne_andDoesNotWaitForThoseWhoHavePassed() {
        // From the crown they could walk back to the meadow, but nobody means to; and nobody is "the last" while another is still coming.
        val p = trek(level(ledges("camp -32 9 18", "perch 0 30 22", "meadow 34 10 22", "rib 4 26 -2"), listOf(Leg("meadow", 2f, listOf("perch", "meadow")), Leg("rib", 1f, listOf("rib"))), setOf(Idea.Zip)))
        p.hand("camp", "perch"); p.hand("perch", "meadow"); assertTrue(p.until(20f) { p.run.leg == 1 }); p.hand("meadow", "rib"); assertTrue(p.until(40f) { p.run.result != null }); assertEquals(listOf(4), p.all<Event.Zipped>().filter { it.last }.map { it.climber }); assertEquals(6, p.all<Event.Zipped>().size)
    }
    @Test fun flier_isCaught_byAPinch_byGaze_andByAPalm() {
        for (way in 0..2) {
            val p = down(); p.hand("perch", "meadow"); assertTrue(p.until(15f) { p.state(ClimberState.Fly).any { it.clock > 1f } }); val c = p.state(ClimberState.Fly).single()
            when (way) { 0 -> { p.at[1] = c.at; p.frame(); assertEquals(Grab.Lift, p.grab(1)); val a = c.at; p.slide(1, p.at[1] + P3(0f, .05f, 0f)); assertTrue("goes with the hand", c.at.y > a.y + .04f); assertEquals(ClimberState.Held, c.state); p.release(1) }
                1 -> { p.lookAt(c.at); p.frame(); assertEquals(Grab.Lift, p.grab(1)); p.wait(.3f); p.release(1) }
                else -> continue }
            p.frame(); assertEquals(listOf(4), p.all<Event.Caught>().map { it.climber }); assertEquals("meadow", (c as Walker).ledge?.key); assertTrue(p.until(4f) { p.run.result != null })
        }
        val q = trek(level(slope, listOf(Leg("perch", .8f, listOf("perch")), Leg("meadow", .6f, listOf("meadow")), Leg("crown", .3f, listOf("crown"))), setOf(Idea.Zip, Idea.Palm)), leg = 1); q.hand("perch", "meadow"); assertTrue(q.until(15f) { q.state(ClimberState.Fly).any { it.clock > 1f } })
        val c = q.state(ClimberState.Fly).single(); q.palm[0] = c.at; q.wait(.2f); assertEquals(1, q.all<Event.Caught>().size); assertEquals(ClimberState.Ride, c.state)
    }
    @Test fun steepDownhill_isAZipLine_notATooSteepRope() {
        val p = down(1, 1f); val a = p.on("crown").at; val b = p.on("meadow").at; p.at[1] = a; p.grab(1); p.slide(1, b); assertTrue(p.run.pull!!.zip); p.release(1); p.frame(); val r = p.run.ropes.last(); assertFalse(r.climbable); assertTrue(r.zip); assertFalse(p.all<Event.Tied>().last().steep)
        // The same upward is no way up: nobody can walk it.
        val q = down(1, 1f); q.at[1] = b; q.grab(1); q.slide(1, a); assertFalse(q.run.pull!!.zip); q.release(1); q.frame(); assertTrue(q.all<Event.Tied>().last().steep)
    }
    @Test fun withoutTheIdea_aRopeDownhillIsWalked() {
        val p = trek(level(slope, listOf(Leg("perch", .8f, listOf("perch")), Leg("meadow", .8f, listOf("meadow")))), leg = 1); val r = p.hand("perch", "meadow")!!; assertFalse(r.zip); assertTrue(p.until(20f) { p.run.result != null }); assertEquals(0, p.all<Event.Zipped>().size)
    }

    // ---- Wind ----

    private val ridge = ledges("camp -36 11 19", "gap 16 15 17")
    private fun windy(vararg i: Idea) = trek(level(ridge, listOf(Leg("gap", .75f, listOf("gap"))), setOf(*i)))
    @Test fun gusts_comeOnTheFirstLeg_oneSlipsWhenNobodyHolds_noneWhenHeld() {
        val p = windy(Idea.Wind); val r = p.hand("camp", "gap")!!; assertTrue(p.until(8f) { p.run.gust.stage == GustStage.Warn }); assertEquals(CueKind.Rope, p.run.cue!!.kind); assertTrue(p.until(8f) { p.all<Event.GustEnd>().isNotEmpty() }); assertEquals(1, p.all<Event.Slipped>().size)
        val c = p.state(ClimberState.Dangle).single(); p.at[1] = c.at; p.frame(); assertEquals(Grab.Lift, p.grab(1)); p.slide(1, c.at + P3(0f, .04f, 0f)); p.release(1); assertEquals(1, p.all<Event.Rescued>().size); assertNotNull(r)
        for (gaze in listOf(false, true)) {
            val q = windy(Idea.Wind); val s = q.hand("camp", "gap")!!; assertTrue(q.until(8f) { q.run.gust.stage == GustStage.Warn }); if (gaze) { q.lookAt(s.at(.5f)) } else q.at[1] = s.at(.5f)
            q.frame(); assertEquals(Grab.Hold, q.grab(1)); assertTrue(q.until(8f) { q.all<Event.GustEnd>().isNotEmpty() }); assertEquals(0, q.all<Event.Slipped>().size)
        }
    }
    @Test fun withoutTheIdea_noGust() { val p = windy(); p.hand("camp", "gap"); assertTrue(p.until(30f) { p.run.result != null }); assertEquals(0, p.all<Event.GustWarn>().size) }
    @Test fun whoeverFalls_comesOutAtTheLastFlag_notAtTheCamp() {
        val l = level(ledges("camp -36 11 19", "knee -10 15 19", "gap 38 19 17"), listOf(Leg("knee", .5f, listOf("knee")), Leg("gap", .7f, listOf("gap"))), setOf(Idea.Wind)); val p = trek(l, leg = 1); p.hand("knee", "gap")
        assertTrue(p.until(40f) { p.all<Event.Fell>().isNotEmpty() }); val c = p.run.climbers.first { it.id == p.all<Event.Fell>()[0].climber } as Walker; assertTrue(p.until(6f) { c.ledge != null || c.on != null }); assertEquals(if (p.on("gap").planted) "gap" else "knee", c.last!!.key)
    }

    // ---- Palm ----

    private val spires = ledges("camp -32 12 20", "turret 6 18 22", "bell 0 58 20", "white 30 40 20 Snow")
    private fun gap(vararg i: Idea = arrayOf(Idea.Palm), leg: Int = 0) = trek(level(spires, listOf(Leg("turret", .05f, listOf("turret")), Leg("bell", .25f, listOf("bell"))), setOf(*i)), leg = leg)
    private fun beside(a: Anchor) = a.at + P3(0f, 0f, .09f)
    /** Moves the open hand there at [speed]. */
    private fun Player.bring(to: P3, speed: Float = .2f) { val a = palm[1] ?: to + P3(0f, -.05f, .3f); val n = maxOf(1, (a.to(to) / speed / dt).toInt()); for (i in 1..n) { palm[1] = a + (to - a) * (i / n.toFloat()); at[1] = palm[1]!!; frame() } }

    @Test fun palm_carriesAllSixOver_oneByOne() {
        val p = gap(); p.bring(beside(p.on("camp"))); assertTrue(p.until(6f) { p.run.palm?.aboard == 6 }); assertEquals(listOf(0, 1, 2, 3, 4, 5), p.all<Event.SteppedOnPalm>().map { it.climber }); p.wait(.5f); assertTrue(p.run.climbers.all { it.state == ClimberState.Ride && it.at.to(p.palm[1]!!) < .06f })
        val was = p.run.climbers.map { it.at }; for (i in 0..5) for (k in 0 until i) assertTrue(was[i].to(was[k]) > .02f)
        p.bring(p.palm[1]!! + P3(.2f, .1f, .1f)); assertTrue(p.run.climbers.all { it.at.to(p.palm[1]!!) < .06f }); p.bring(beside(p.on("turret"))); assertTrue(p.until(4f) { p.allAt("turret") }); assertTrue(p.on("turret").planted); assertEquals(6, p.all<Event.SteppedOffPalm>().size); assertEquals(1, p.run.leg)
        // The next stretch goes by hand too: after a cheer they step on again, without the hand going away first.
        assertTrue(p.until(8f) { p.run.palm?.aboard == 6 }); p.bring(beside(p.on("bell"))); assertTrue(p.until(5f) { p.run.result != null }); assertEquals(6, p.run.result!!.count)
    }
    @Test fun byGaze_theCarvedHandDoesTheSame() {
        val p = gap(); fun tap(k: String) { p.lookAt(p.on(k).at); p.frame(); p.grab(1); p.wait(.15f); p.release(1); p.frame() }
        tap("camp"); assertTrue(p.until(9f) { p.run.palm?.aboard == 6 }); assertTrue(p.run.palm!!.wooden); tap("turret"); assertTrue(p.until(9f) { p.allAt("turret") }); p.wait(.3f); tap("turret"); assertTrue(p.until(9f) { p.run.palm?.aboard == 6 }); tap("bell"); assertTrue(p.until(12f) { p.run.result != null })
    }
    @Test fun ropeTiedWhileTheyStandOnTheHand_theyStepOffAndTakeIt() {
        val hill = ledges("camp -32 12 20", "turret 6 18 22", "knob 34 24 18", "bell 4 60 14")
        for (gaze in listOf(true, false)) {
            val p = trek(level(hill, listOf(Leg("turret", .05f, listOf("turret")), Leg("bell", .45f, listOf("knob", "bell"))), setOf(Idea.Palm)), leg = 1); fun tap(k: String) { p.lookAt(p.on(k).at); p.frame(); p.grab(1); p.wait(.15f); p.release(1); p.frame() }
            if (gaze) tap("turret") else p.bring(beside(p.on("turret"))); assertTrue(p.until(9f) { p.run.palm?.aboard == 6 }); assertNotNull(p.tie(p.on("turret").at, p.on("knob").at, 0)); assertTrue("gaze $gaze", p.until(15f) { p.allAt("knob") })
        }
    }
    @Test fun tiltedOrFastHand_theySit_andNobodySteps() {
        val p = gap(); p.bring(beside(p.on("camp"))); p.until(6f) { p.run.palm?.aboard == 6 }; p.flat = .05f; p.wait(.6f); assertTrue(p.run.palm!!.steady < .1f); p.bring(beside(p.on("turret"))); p.wait(2f); assertEquals(6, p.run.palm!!.aboard)
        p.flat = 1f; p.bring(p.palm[1]!! + P3(0f, 0f, .3f), .9f); assertTrue(p.run.palm!!.steady < .3f); p.wait(.8f); assertTrue(p.run.palm!!.steady > .9f); assertEquals(6, p.run.palm!!.aboard)
    }
    @Test fun lostHand_setsThemBackOnTheLastLedge_aBlinkDoesNot() {
        val p = gap(); p.bring(beside(p.on("camp"))); p.until(6f) { p.run.palm?.aboard == 6 }; p.bring(beside(p.on("camp")) + P3(.15f, .1f, .1f)); val at = p.palm[1]; p.palm[1] = null; p.wait(.3f); assertEquals(6, p.run.palm!!.aboard); p.palm[1] = at; p.wait(.3f); assertEquals(6, p.run.palm!!.aboard)
        p.palm[1] = null; p.wait(.7f); assertNull(p.run.palm); assertTrue(p.allAt("camp")); assertTrue(p.all<Event.Fell>().isEmpty())
    }
    @Test fun leftBehindOnes_waitForASecondTrip_orComeAloneInTheEnd() {
        for (again in listOf(true, false)) {
            val p = gap(leg = 1); p.bring(beside(p.on("turret"))); p.until(6f) { p.run.palm?.aboard == 4 }; p.bring(beside(p.on("bell"))); assertTrue(p.until(4f) { p.run.palm?.aboard == 0 }); assertTrue(p.on("bell").planted); assertEquals(2, p.run.climbers.count { (it as Walker).ledge?.key == "turret" }); assertNull(p.run.result)
            if (again) { p.bring(beside(p.on("turret"))); assertTrue(p.until(4f) { p.run.palm?.aboard == 2 }); p.bring(beside(p.on("bell"))); assertTrue(p.until(4f) { p.run.result != null }) }
            else { p.palm[1] = null; p.wait(5.5f); assertEquals(CueKind.Anchor, p.run.cue!!.kind); assertTrue(p.until(22f) { p.run.result != null }) }
        }
    }
    @Test fun palmShown_whenRopesCannotDoIt_andNoRopeIsEverMarked() {
        val p = gap(); p.wait(.1f); val c = p.run.cue!!; assertEquals(CueKind.GhostHand, c.kind); assertTrue(c.flat); assertTrue(c.at.to(p.on("camp").at) < 1e-4f); assertTrue(c.to!!.to(p.on("turret").at) < 1e-4f); p.wait(10f); assertEquals(0, p.all<Event.Wasted>().size)
    }
    @Test fun noPalmWithoutTheIdea_andNoStepOntoSnow() {
        val p = gap(Idea.Zip); p.bring(beside(p.on("camp"))); p.wait(3f); assertNull(p.run.palm); assertTrue(p.allAt("camp"))
        val q = gap(); q.bring(beside(q.on("camp"))); q.until(6f) { q.run.palm?.aboard == 6 }; q.bring(beside(q.on("white"))); q.wait(2f); assertEquals(6, q.run.palm!!.aboard)
    }

    /** Players who do anything at all, palms and pinches together: nobody is lost, and there is always a way on. */
    @Test fun wildRuns_withZipWindAndPalm_nobodyIsLost_andNoDeadEnd() {
        val hill = listOf(Leg("perch", .8f, listOf("perch")), Leg("meadow", .7f, listOf("meadow")), Leg("crown", 1f, listOf("crown")), Leg("camp", 1.2f, listOf("camp")))
        var zips = 0; var rides = 0; var flew = 0; var worst = 0f; var ends = 0
        for (s in 1..500) {
            val rnd = kotlin.random.Random(s); val kind = s % 3
            val l = when (kind) { 0 -> level(slope, hill, setOf(Idea.Zip)); 1 -> level(slope, hill, setOf(Idea.Zip, Idea.Wind, Idea.Palm)); else -> level(spires, listOf(Leg("turret", .05f, listOf("turret")), Leg("bell", .25f, listOf("bell"))), setOf(Idea.Palm, Idea.Zip)) }
            val p = trek(l, dt = .03f + .04f * rnd.nextFloat(), leg = rnd.nextInt(l.legs.size)); var bad = 0f
            p.each = { q ->
                val at = "seed $s at ${q.run.time}"; val t = q.trek; assertTrue("$at meter", t.meter >= 0f); assertEquals(6, t.climbers.size); assertTrue("$at: ${t.palm?.aboard}", (t.palm?.aboard ?: 0) == t.climbers.count { it.state == ClimberState.Ride })
                for (c in t.climbers) { c as Walker; assertFalse("$at ${c.id} ${c.at}", c.at.x.isNaN()); assertTrue("$at ${c.id} ${c.state} ${c.at}", c.at.to(FOOT) < 1.6f); if (c.rope >= 0) assertTrue(at, t.ropes.any { it.id == c.rope }); if (c.onLedge) assertTrue(at, c.ledge!! in t.anchors); assertTrue("$at stray", c.stray <= tu.palmStrand + .1f) }
                // The ghost hand starts where somebody stands or is going to.
                t.cue?.takeIf { it.kind == CueKind.GhostHand && t.climbers.any { c -> (c as Walker).let { c.ledge != null || c.on != null } } }?.let { k -> assertTrue("$at hint from nowhere", t.climbers.any { c -> t.spot(c as Walker)?.at?.to(k.at)?.let { it < 1e-3f } == true } || t.gather.at.to(k.at) < 1e-3f || k.flat && t.palm!!.let { it.aboard > 0 && it.at.to(k.at) < .02f }) }
                val go = t.through || t.todo != null && (t.byHand || t.w.left + 2e-3f >= Hang.length(t.todo!!.first.at, t.todo!!.second.at, tu)) && t.w.ropes.none { it.waste }
                bad = if (go || t.pull != null || t.ropes.any { it.held } || t.phase == Phase.Done) 0f else bad + q.dt; worst = maxOf(worst, bad); assertTrue("$at stuck for $bad, party ${t.climbers.map { (it as Walker).ledge?.key }}", bad < 12f)
            }
            fun any() = p.run.anchors[rnd.nextInt(p.run.anchors.size)].at
            while (p.run.time < 60f && p.run.result == null) when (rnd.nextInt(9)) {
                0, 1 -> p.tie(any(), any(), 0); 2 -> p.tieByLook(any(), any(), 0)
                3, 4 -> p.bring(beside(p.run.anchors[rnd.nextInt(p.run.anchors.size)]), .1f + rnd.nextFloat() * .8f)
                5 -> { if (rnd.nextBoolean()) p.palm[1] = null else p.flat = rnd.nextFloat(); p.wait(rnd.nextFloat()) }
                6 -> { p.lookAt(any()); p.frame(); p.grab(0); p.wait(rnd.nextFloat() * .4f); p.release(0) }
                7 -> p.run.ropes.lastOrNull()?.let { p.at[0] = it.at(.5f); p.frame(); p.grab(0); p.slide(0, p.at[0] + P3(0f, -.17f, 0f)); p.release(0) }
                else -> { p.look = p.away; p.wait(rnd.nextFloat() * 3f) }
            }
            zips += p.all<Event.Zipped>().size; rides += p.all<Event.SteppedOnPalm>().size; flew += p.all<Event.Zipped>().count { it.last }; if (p.run.result != null) ends++
        }
        println("\nwild ideas: $zips zipped, $flew flew, $rides stepped on a palm, $ends done within 60 s, longest without a way %.1f s".format(worst)); assertTrue(zips > 200 && rides > 500)
    }
}
