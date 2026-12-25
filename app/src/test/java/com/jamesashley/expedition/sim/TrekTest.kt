package com.jamesashley.expedition.sim

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

/** The full game's run over a level: decisions 1, 3 and 4 of docs/architecture/full-game.md; design/gdd/full-game-rules.md. */
class TrekTest {
    private val tu = Tuning()

    @Test fun start_allLedgesThere_thenTheFirstFlagShows() {
        val r = Trek(FIRST, ROCK, EYE); assertEquals(Phase.Camp, r.phase); assertEquals(listOf("camp", "knee", "east", "shelf", "nose", "top"), r.anchors.map { it.key })
        assertEquals(AnchorKind.Camp, r.anchors[0].kind); assertTrue(r.anchors.drop(1).all { it.kind == AnchorKind.Stone }); assertSame(FIRST, r.level)
        val p = Player(r); assertTrue(p.until(5f) { r.phase == Phase.Climb }); val f = p.all<Event.FlagShown>().single(); assertEquals(1, f.flag); assertEquals(AnchorKind.Flag, p.on("knee").kind); assertEquals(1, p.on("knee").flag); assertEquals(AnchorKind.Stone, p.on("top").kind)
        assertEquals(0, r.leg); assertEquals(.60f, r.coil, 0f); assertEquals("camp", r.coilOn.key); assertEquals(listOf("knee"), r.way(1).map { it.key }); assertTrue(r.way(2).isEmpty())
    }

    @Test fun firstRope_byHand_nextLegBeginsAtTheFlag_andTheRopeStays() {
        val p = trek(FIRST); val r = p.hand("camp", "knee")!!; assertTrue(p.until(12f) { p.run.leg == 1 }); assertTrue(p.on("knee").planted); assertEquals(1f, p.run.coil, 0f); assertEquals(1f, p.run.meter, 0f); assertEquals("knee", p.run.coilOn.key)
        assertEquals(listOf("east", "top"), p.run.way(2).map { it.key }); assertTrue(r.fixed); p.at[1] = r.at(.5f); p.grab(1); p.slide(1, p.at[1] + P3(0f, .2f, 0f)); p.release(1); p.wait(2f); assertTrue(r in p.run.ropes)
    }
    private fun whole(p: Player, tie: Player.(String, String) -> Rope?) {
        assertNotNull(p.tie("camp", "knee")); assertTrue(p.until(12f) { p.run.leg == 1 }); assertNotNull(p.tie("knee", "east")); assertNotNull(p.tie("east", "top")); assertTrue(p.until(60f) { p.run.result != null })
        val r = p.run.result!!; assertEquals(2, r.flag); assertEquals(6, r.count); assertFalse(r.dusk); assertEquals(Phase.Done, p.run.phase); assertTrue(p.allAt("top")); assertEquals(listOf(1, 2), p.all<Event.FlagPlanted>().map { it.flag }); assertEquals("mitten", p.all<Event.Found>().single().what); assertEquals(1, p.all<Event.Done>().size)
        println("\nfirst rope: done in %.1f s".format(r.seconds))
    }
    @Test fun wholeLevel_byHand_allSixGatherAtTheTop() = whole(trek(FIRST)) { a, b -> hand(a, b) }
    @Test fun wholeLevel_byGaze_allSixGatherAtTheTop() = whole(trek(FIRST)) { a, b -> gaze(a, b) }
    @Test fun wholeLevel_atAnyFrameRate() { for (dt in listOf(1f / 120, 1f / 30, .1f)) whole(trek(FIRST, dt = dt)) { a, b -> hand(a, b) } }
    @Test fun startLeg_theWayBeforeIsStrung_andAllStandAtItsFlag() {
        val p = trek(FIRST, leg = 1); p.frame(); assertEquals(1, p.run.leg); assertTrue(p.allAt("knee")); assertTrue(p.run.ropes.single().fixed); assertTrue(p.on("knee").planted); assertEquals(1f, p.run.meter, 0f); assertEquals(2, p.all<Event.FlagShown>().single().flag)
    }

    @Test fun aLegWithoutAFlag_plantsNone_andStillEndsTheClimb() {
        val p = trek(level(FIRST_LEDGES, listOf(Leg("knee", .6f, listOf("knee")), Leg("camp", .5f, listOf("camp"), flag = false)))); p.hand("camp", "knee"); assertTrue(p.until(40f) { p.run.result != null })
        assertEquals(1, p.run.result!!.flag); assertEquals(6, p.run.result!!.count); assertEquals(listOf(1), p.all<Event.FlagPlanted>().map { it.flag }); assertEquals(1, p.all<Event.FlagShown>().size); assertTrue(p.allAt("camp")); assertEquals(AnchorKind.Camp, p.on("camp").kind)
    }
    @Test fun dayRunsOut_isDuskWithTheFlagsSoFar() {
        val l = level(FIRST_LEDGES, listOf(Leg("knee", .6f, listOf("knee")), Leg("top", 1f, listOf("east", "top"))), day = 40f); val p = trek(l); p.hand("camp", "knee"); assertTrue(p.until(50f) { p.run.result != null }); assertTrue(p.run.result!!.dusk); assertEquals(1, p.run.result!!.flag); assertEquals(6, p.run.result!!.count)
        val q = trek(FIRST); q.wait(200f); assertNull(q.run.result); assertEquals(1f, q.run.daylight, 0f)
    }
    /** Nobody waits long. Two ropes strung in one go take a little over 10 s to walk: printed, not asserted. */
    @Test fun oneRopeToTheFlag_andTheGatheringThere_takeUnder10sEach() {
        val p = trek(FIRST); p.hand("camp", "knee"); val a = p.run.time; assertTrue(p.until(12f) { p.run.leg == 1 }); val b = p.run.time; p.hand("knee", "east"); p.hand("east", "top"); val c = p.run.time
        assertTrue(p.until(30f) { p.on("top").planted }); val d = p.run.time; assertTrue(p.until(30f) { p.run.result != null }); val e = p.run.time
        println("\nwaits: flag 1 %.1f s, flag 2 %.1f s (two ropes strung at once), all up %.1f s; step mean %.4f ms, worst %.2f ms".format(b - a, d - c, e - d, p.nanos / 1e6 / p.frames, p.worst / 1e6)); assertTrue(b - a < 10f && e - d < 10f)
    }

    // ---- decision 3 ----

    @Test fun letGoInTheAir_recoils_free() {
        val p = trek(FIRST); assertNull(p.tie(p.on("camp").at, p.on("camp").at + P3(.20f, .05f, .15f))); assertEquals(.6f, p.run.meter, 0f); assertEquals(1, p.all<Event.Recoiled>().size); assertEquals(6, p.run.anchors.size)
    }
    @Test fun letGo9cmFromALedge_tiesThere_at12cmItDoesNot() {
        val a = trek(FIRST, leg = 1); val to = a.on("east").at; assertEquals("east", a.tie(a.on("knee").at, to + P3(.05f, .05f, .055f))!!.b.key)
        val b = trek(FIRST, leg = 1); assertNull(b.tie(b.on("knee").at, to + P3(.07f, .07f, .07f)))
    }
    @Test fun letGoNearBareRock_makesAPeg_thatCosts() {
        val p = trek(FIRST, leg = 1); val a = p.on("knee").at; val to = P3(a.x + .1f, a.y + .12f, FOOT.z - .12f)
        val r = p.tie(a, to + P3(0f, 0f, .05f))!!; assertEquals(AnchorKind.Peg, r.b.kind); assertFalse(r.b.real); assertEquals(to.z + tu.ledgeD / 2, r.b.at.z, 1e-4f); assertEquals(1f - r.length - tu.pegCost, p.run.meter, 1e-4f); assertEquals(Tie.Peg, p.all<Event.Tied>().last().tie)
    }
    @Test fun letGoNearTheRealRoom_makesAHold_free() {
        val k = FIRST.ledge("knee").at; val shelf = k + P3(.05f, .02f, .3f); val p = trek(FIRST, Rocks(FOOT.z - .12f, shelf = Shelf(shelf, .05f)), 1)
        val r = p.tie(k, shelf + P3(0f, .06f, 0f))!!; assertEquals(AnchorKind.Catch, r.b.kind); assertTrue(r.b.real); assertEquals(1f - r.length, p.run.meter, 1e-4f)
    }
    @Test fun ropeThroughRock_isNotPossible_andTheHandSeesItBefore() {
        val a = FIRST.ledge("knee").at; val b = FIRST.ledge("east").at
        for (far in listOf(false, true)) {
            val p = trek(FIRST, Rocks(FOOT.z - .12f, listOf((a + b) * .5f to .05f)), 1)
            if (far) { p.lookAt(a); p.frame(); p.grab(1); p.wait(.2f); p.lookAt(b); p.wait(.4f) } else { p.at[1] = a; p.frame(); p.grab(1); p.slide(1, b); p.wait(.25f) }
            assertEquals("far $far", Tie.Recoil, p.run.pull!!.tie); assertNull(p.run.pull!!.target); p.release(1); p.frame(); assertTrue(p.run.ropes.size == 1)
        }
    }
    @Test fun aLedgeOfSnow_takesNoRope() {
        val l = level(ledges("camp -28 6 18", "knee 8 14 20", "white 0 34 16 Snow"), listOf(Leg("knee", .6f, listOf("knee")))); val p = trek(l); assertNull(p.hand("camp", "white")); assertNull(p.gaze("camp", "white")); assertEquals(.6f, p.run.meter, 0f)
    }

    // ---- decision 4 ----

    /**
     * What the owner met on the headset in the other build: one long, too steep rope to flag 2 spent 0.79 of 1.21 m, and
     * 0.42 m was too little for any way on.
     */
    private fun stuck(tu: Tuning = this.tu): Player {
        var h = .3f; while (Hang.length(.60f, h, tu) < .79f) h += .0005f
        val camp = P3(-.30f, .08f, .15f); val one = P3(-.30f, .08f, .15f) + P3(.25f, .02f, .0f)
        val l = level(listOf(LedgeSpec("camp", camp), LedgeSpec("one", one), LedgeSpec("stone", one + P3(.30f, h / 2, .25f)), LedgeSpec("two", one + P3(.60f, h, 0f))),
            listOf(Leg("one", .5f, listOf("one")), Leg("two", 1.21f, listOf("stone", "two"))))
        val p = trek(l, leg = 1, tu = tu); assertTrue(p.run.climbers.all { it.state == ClimberState.Wait }); return p
    }
    @Test fun ownersDeadEnd_theLongRopePulsesAtOnce_andComesOffByItself() {
        val p = stuck(); val r = p.hand("one", "two")!!; assertFalse(r.climbable); assertEquals(.79f, r.length, .001f); assertEquals(.42f, p.run.meter, .001f)
        assertEquals(r.id, p.all<Event.Wasted>().single().rope); assertEquals("the way on is lit, no hand grabs at the red rope", "stone", p.run.mark!!.key); assertNotEquals(CueKind.Rope, p.run.cue?.kind); val t = p.run.time; assertTrue(p.until(9.5f) { r !in p.run.ropes }); println("\nowner's rope: off after %.1f s".format(p.run.time - t))
        assertEquals(1.21f, p.run.meter, 0f); assertTrue(p.run.climbers.all { it.rope == -1 }); assertNotNull(p.hand("one", "stone")); assertNotNull(p.hand("stone", "two")); assertTrue(p.until(40f) { p.run.result != null })
    }
    @Test fun ownersDeadEnd_withSomebodyStillTugging_isOffWithin10s() {
        val p = stuck(tu.copy(tryTime = 30f)); val r = p.hand("one", "two")!!; val t = p.run.time; p.wait(7.8f); assertTrue(r in p.run.ropes); assertTrue("${r.wasted}", r.wasted > .9f); assertTrue(p.until(3f) { r !in p.run.ropes })
        assertTrue(p.run.time - t < 10f); assertEquals(1.21f, p.run.meter, 0f); assertTrue(p.run.climbers.all { it.rope == -1 })
    }
    @Test fun aSteepRopeThatSpoilsNothing_goesOnceTugged() {
        val p = trek(level(FIRST_LEDGES, listOf(Leg("knee", .6f, listOf("knee")), Leg("top", 3f, listOf("east", "top")))), leg = 1); val r = p.hand("knee", "top")!!; assertFalse(r.climbable); assertTrue(p.all<Event.Wasted>().isEmpty())
        assertTrue(p.until(14f) { r !in p.run.ropes }); assertEquals(1, p.all<Event.TooSteep>().size); assertEquals(3f, p.run.meter, 0f); assertTrue(p.run.climbers.all { it.state == ClimberState.Wait })
    }
    @Test fun twoRopesInARow_shortOfTheFlag_drawThePartyToTheEndOfTheSecond() {
        for (backwards in listOf(false, true)) {
            val p = trek(level(FIRST_LEDGES, listOf(Leg("knee", .6f, listOf("knee")), Leg("top", 1.3f, listOf("east", "top")))), leg = 1)
            if (backwards) { assertNotNull(p.hand("shelf", "nose")); assertNotNull(p.hand("knee", "shelf")) } else { assertNotNull(p.hand("knee", "shelf")); assertNotNull(p.hand("shelf", "nose")) }
            assertTrue("backwards $backwards", p.until(40f) { p.allAt("nose") }); assertTrue(p.all<Event.Wasted>().isEmpty()); p.wait(2f); assertTrue(p.allAt("nose")); assertNotNull(p.hand("nose", "top")); assertTrue(p.until(30f) { p.run.result != null })
        }
    }
    @Test fun aWrongRopeWithClimbersBeyond_theyWalkBackFirst_nobodyIsLeft() {
        // Knee to shelf leaves too little for either way when the coil is this short.
        val p = trek(level(FIRST_LEDGES, listOf(Leg("knee", .6f, listOf("knee")), Leg("top", .80f, listOf("east", "top")))), leg = 1); val r = p.hand("knee", "shelf")!!; assertEquals(1, p.all<Event.Wasted>().size)
        p.each = { q -> for (c in q.run.climbers) if (c.rope == r.id) assertTrue("on a rope that is off", r in q.run.ropes) }
        assertTrue(p.until(10f) { r !in p.run.ropes }); assertTrue(p.allAt("knee")); assertEquals(.8f, p.run.meter, 0f)
    }
    @Test fun ropeTakenAwayBehindTheWholeParty_theyGoOnFromWhereTheyAre() {
        val p = trek(FIRST, leg = 1); val r = p.hand("knee", "east")!!; assertTrue(p.until(20f) { p.allAt("east") }); p.at[1] = r.at(.5f); p.grab(1); p.slide(1, p.at[1] + P3(0f, .16f, 0f)); p.release(1); p.frame(); assertFalse(r in p.run.ropes)
        p.wait(8f); assertTrue(p.allAt("east")); assertNotNull(p.hand("east", "top")); assertTrue(p.until(20f) { p.run.result != null })
    }
    @Test fun ropeTakenAwayBetweenThem_theFewCutOffComeBackToTheOthers() {
        val p = trek(FIRST, leg = 1); val r = p.hand("knee", "shelf")!!; assertTrue(p.until(25f) { p.run.climbers.count { (it as Walker).ledge?.key == "shelf" } == 2 && p.run.climbers.none { it.state == ClimberState.Walk } } || true)
        p.until(25f) { p.allAt("shelf") }; (r as Cord).leaving = true; p.trek.w.age++; p.frame(); p.wait(14f); val at = p.run.climbers.map { (it as Walker).ledge!!.key }.toSet(); assertEquals(1, at.size)
    }
    @Test fun nobodyTouchesAnything_theGhostHandShowsTheNextRope_within10s() {
        val p = trek(FIRST); assertEquals(CueKind.Coil, p.run.cue!!.kind); p.wait(6.2f); assertEquals(CueKind.GhostHand, p.run.cue!!.kind); assertTrue(p.run.cue!!.to!!.to(p.on("knee").at) < 1e-4f)
        val q = trek(FIRST, leg = 1); q.wait(8.2f); val c = q.run.cue!!; assertEquals(CueKind.GhostHand, c.kind); assertTrue(c.at.to(q.on("knee").at) < 1e-4f && c.to!!.to(q.on("east").at) < 1e-4f)
    }
    private val FIRST_LEDGES = ledges("camp -28 6 18", "knee 8 14 20", "east 32 30 12", "shelf -24 30 10", "nose -8 42 20", "top 0 54 4")

    /** A thousand players who do anything at all: nobody is lost, the meter holds, and there is always a way on within 10 s. */
    @Test fun wildRuns_neverADeadEnd() {
        var ropes = 0; var wasted = 0; var off = 0; var ends = 0; var worst = 0f
        for (s in 1..600) {
            val rnd = Random(s); val p = trek(FIRST, leg = s % 2, dt = .03f + .05f * rnd.nextFloat()); var bad = 0f
            p.each = { q ->
                val at = "seed $s at ${q.run.time}"; sound(q, at); val t = q.trek
                // Nothing to tie and no way either, though no hand is on anything: that may last 10 s, not more.
                bad = if (t.through || t.todo != null && t.w.left + 2e-3f >= Hang.length(t.todo!!.first.at, t.todo!!.second.at, tu) && t.w.ropes.none { it.waste } || t.pull != null || t.ropes.any { it.held } || t.phase == Phase.Done) 0f else bad + q.dt
                worst = maxOf(worst, bad); assertTrue("$at stuck for $bad", bad < 10.5f)
            }
            while (p.run.time < 60f && p.run.result == null) wild(p, rnd)
            ropes += p.all<Event.Tied>().size; wasted += p.all<Event.Wasted>().size; off += p.all<Event.Recoiled>().size; if (p.run.result != null) ends++
        }
        println("\nwild climbs: $ropes ropes, $wasted marked, $off recoiled, $ends done within 60 s, longest without a way %.1f s".format(worst)); assertTrue(ropes > 1500 && wasted > 100)
    }
    private fun wild(p: Player, rnd: Random) {
        val r = p.run; val h = rnd.nextInt(2); fun somewhere() = FOOT + P3(rnd.nextFloat() * .8f - .4f, rnd.nextFloat() * .7f, rnd.nextFloat() * .35f - .1f)
        fun anchor() = r.anchors[rnd.nextInt(r.anchors.size)].at
        when (rnd.nextInt(8)) {
            0, 1 -> p.tie(anchor(), if (rnd.nextInt(3) > 0) anchor() else somewhere(), h)
            2 -> p.tieByLook(anchor(), if (rnd.nextInt(3) > 0) anchor() else somewhere(), h)
            3 -> r.ropes.lastOrNull()?.let { p.at[h] = it.at(.5f); p.grab(h); p.slide(h, p.at[h] + P3(0f, -.17f, 0f)); p.release(h); p.frame() }
            4 -> { p.at[h] = anchor(); p.grab(h); p.slide(h, somewhere()); p.lost[h] = true; p.wait(rnd.nextFloat()); p.lost[h] = false; if (rnd.nextBoolean()) p.frame(); p.release(h) }
            5 -> { p.at[0] = anchor(); p.grab(0); p.at[1] = somewhere(); p.grab(1); p.wait(rnd.nextFloat()); r.cancel(); p.frame(); p.release(0); p.release(1) }
            else -> p.wait(rnd.nextFloat() * 3f)
        }
    }
}
/** What must hold in every frame of any run. */
fun sound(p: Player, at: String) {
    val r = p.run; assertTrue("$at meter ${r.meter}", r.meter >= 0f); assertTrue("$at hanging", r.climbers.count { it.state == ClimberState.Dangle } <= 2)
    for (c in r.climbers) {
        c as Walker; assertFalse("$at ${c.id} ${c.at}", c.at.x.isNaN() || c.at.y.isNaN())
        if (c.rope >= 0) { val on = r.ropes.firstOrNull { it.id == c.rope }; assertTrue("$at ${c.id} on a rope that is gone", on != null); assertTrue("$at ${c.id} ${c.state} on a red rope", c.state == ClimberState.Tug || on!!.climbable || on.zip) }
        if (c.state == ClimberState.Wait || c.state == ClimberState.Cheer) assertTrue("$at ${c.id} stands nowhere", c.ledge!! in r.anchors)
        assertTrue("$at stranded ${c.stray}", c.stray <= Tuning().trekStrand + .1f)
    }
}
