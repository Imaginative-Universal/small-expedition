package com.jamesashley.expedition.sim

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

/** Rules 8, 13 and 16 and criterion 18; criterion 1 without the input path. */
class PartyTest {
    private val tu = Tuning()

    @Test fun camp_filesOutLeaderFirst_thenFlag1Shows() {
        val p = Player(Expedition(NoSurfaces, EYE, 0f, 1)); val order = ArrayList<Int>()
        p.each = { q -> for (c in q.run.climbers) if (c.state != ClimberState.Tent && c.id !in order) order.add(c.id) }
        assertTrue(p.until(5f) { p.run.phase == Phase.First }); assertEquals(listOf(0, 1, 2, 3, 4, 5), order); assertEquals(4f, p.run.time, .03f); assertEquals(1, p.all<Event.FlagShown>().size)
        p.wait(.1f); assertTrue(p.run.climbers[0].pointing!!.to(p.flag(1)) < 1e-5f); assertEquals(CueKind.Coil, p.run.cue!!.kind)
    }

    @Test fun firstRope_leaderPlantsWithin12s_meterReads031() {
        val p = begun(Phase.First); p.string(1); assertEquals(.31f, p.run.meter, .01f); val t = p.run.time
        assertTrue(p.until(12f) { p.run.phase == Phase.Second }); assertEquals(0, p.all<Event.FlagPlanted>()[0].climber); assertEquals(8.7f, p.run.time - t, .3f)
        assertTrue(p.run.climbers[0].state == ClimberState.Cheer); assertTrue(p.run.climbers.drop(1).all { it.cheer > 1.5f }); assertEquals(1f, p.run.daylight, .01f)
    }

    /** The formulas' climb times: 13.0, 12.3 and 17.5 s at the plain pace. */
    @Test fun climbTimes_matchTheFormulas() {
        val p = begun(Phase.Second); p.string(2); val on = p.all<Event.SteppedOn>().first(); val w = p.run.climbers[on.climber]; val rope = w.rope; val t = p.timeOf<Event.SteppedOn>()
        assertTrue(p.until(20f) { w.rope != rope }); assertEquals(12.3f, p.run.time - t, .15f)
        val c = Curve(tu); fun time(a: P3, b: P3): Float { c.set(a, b); var s = 0f; for (i in 0 until 1000) { val m = c.slope((i + .5f) / 1000); s += c.d / 1000 * kotlin.math.sqrt(1 + m * m) / (tu.speed * (1 - tu.slopeSlow * kotlin.math.abs(m) / tu.climbLimit)) }; return s }
        assertEquals(13.0f, time(P3.ZERO, P3(.42f, .08f, 0f)), .15f); assertEquals(17.5f, time(P3.ZERO, P3(.5f, .16f, 0f)), .15f)
    }

    @Test fun onARope_theyWalkInFile_spacingApart() {
        val p = begun(Phase.First); p.string(1); var least = 1f
        p.each = { q -> val on = q.run.climbers.filter { it.rope >= 0 }.sortedBy { it.id }; val r = q.run.ropes.firstOrNull()
            for (i in 1 until on.size) { assertTrue(on[i - 1].ropeT > on[i].ropeT); if (r != null && on[i].clock < .1f) least = minOf(least, r.at(on[i - 1].ropeT).to(r.at(on[i].ropeT))) } }
        p.until(12f) { p.run.phase == Phase.Second }; assertEquals(tu.spacing, least, .004f)
    }

    @Test fun halfARoute_theyGoToTheLedgeWithTheLeastLeft_andWaitThere() {
        val p = begun(Phase.Second); p.tie(p.flag(1), p.stone(2)); assertTrue(p.until(40f) { p.run.climbers.all { it.rope < 0 && it.at.to(p.stone(2)) < .08f } })
        val c = p.run.climbers.first { it.front }; p.wait(.2f); assertEquals(0, c.id); assertTrue(c.pointing!!.to(p.flag(2)) < 1e-5f)
        assertNotNull(p.tie(p.stone(2), p.flag(2))); assertTrue(p.until(14f) { p.run.phase == Phase.Third })
    }

    @Test fun coilThatNoLongerReachesFlag1_givesTheLastRopeBack() {
        val p = begun(Phase.First); val r = p.tie(p.camp, p.camp + P3(-.45f, 0f, .1f))!!; assertTrue(p.run.meter < .2f); p.wait(2.5f); assertEquals(1, p.run.ropes.size)
        p.wait(.7f); assertEquals(0, p.run.ropes.size); assertEquals(.75f, p.run.meter, 0f); assertEquals(1, p.run.anchors.count { it.kind == AnchorKind.Camp }); assertTrue(p.run.anchors.none { it === r.b })
        assertTrue(p.run.climbers.all { it.rope < 0 && it.state == ClimberState.Wait }); assertTrue(p.string(1))
    }

    @Test fun noPinchFor6s_theGhostHandPlays_untilTheNextPinch() {
        val p = begun(Phase.First); p.wait(5.8f); assertEquals(CueKind.Coil, p.run.cue!!.kind); p.wait(.4f); val c = p.run.cue!!; assertEquals(CueKind.GhostHand, c.kind)
        assertTrue(c.at.to(p.camp) < 1e-5f && c.to!!.to(p.flag(1)) < 1e-5f); p.at[1] = p.camp; p.grab(1); p.frame(); assertNull(p.run.cue)
    }
    @Test fun twoDryClicks_bringTheGhostHand() {
        val p = begun(Phase.First); repeat(2) { assertEquals(Grab.Nothing, p.grab(1)); p.frame(); p.release(1); p.frame(); assertEquals(it == 1, p.run.cue!!.kind == CueKind.GhostHand) }
    }

    @Test fun strandedOnAPeg_pulsesThenClimbsDownAndLeavesTheTent() {
        val p = begun(Phase.Third); val s = p.flag(2); val r = p.tie(s, s + P3(.05f, .05f, -.28f))!!
        assertTrue(p.until(40f) { p.guard(); p.run.climbers.all { it.rope < 0 && it.state == ClimberState.Wait } && p.run.gust.stage == GustStage.None })
        assertTrue(p.run.climbers.all { it.at.to(r.b.at) < .1f }); p.at[1] = r.at(.5f); assertEquals(Grab.Hold, p.grab(1)); p.slide(1, p.at[1] + P3(0f, -.16f, 0f)); assertTrue(r.loose); p.release(1); p.frame()
        assertTrue(r !in p.run.ropes); assertTrue("the peg stays under them", r.b in p.run.anchors); val paid = p.run.meter; assertEquals(p.run.coil - .15f, paid, 1e-4f)
        p.wait(3.2f); assertEquals(CueKind.Anchor, p.run.cue!!.kind); p.wait(12f); assertTrue(p.run.climbers.all { it.state == ClimberState.Tent }); p.frame()
        assertTrue(r.b !in p.run.anchors); assertEquals(p.run.coil, p.run.meter, 1e-4f); p.wait(4.2f); assertTrue(p.run.climbers.all { it.state != ClimberState.Tent })
    }

    @Test fun handCloseToALedge_turnsHeads_andCoraWavesAtALongLook() {
        val p = begun(Phase.Second); p.wait(2.5f); p.at[0] = p.flag(1) + P3(0f, .15f, 0f); p.frame(); assertTrue(p.run.climbers.all { it.gazing != null }); p.rest(0); p.frame(); assertTrue(p.run.climbers.all { it.gazing == null })
        p.lookAt(p.run.climbers[2].at); p.wait(.9f); assertEquals(0, p.all<Event.Waved>().size); p.wait(1.5f); assertEquals(listOf(2), p.all<Event.Waved>().map { it.climber })
    }

    @Test fun noRopeOnwardFromFlag2_nobodyClimbsBackDown() {
        val p = begun(Phase.Third); val top = p.run.way(2).last(); p.wait(6f)
        assertTrue(p.run.climbers.all { it.rope == -1 && it.at.to(top.at) < 0.12f })
    }

    /** Criterion 18: a thousand players who do anything at all. */
    @Test fun thousandWildRuns_nobodyIsLost_andTheMeterNeverGoesBelowZero() {
        var ropes = 0; var taken = 0; var slips = 0; var strays = 0; var ends = 0
        for (s in 1..1000) {
            val rnd = Random(s); val start = arrayOf(Phase.Camp, Phase.Second, Phase.Third)[s % 3]
            val p = Player(Expedition(if (s % 4 == 0) randomRoom(s, 300) else NoSurfaces, EYE, 0f, s, startAt = start), .04f + .06f * rnd.nextFloat())
            p.each = { q -> sound(q, "seed $s at ${q.run.time}") }
            if (start == Phase.Camp) { p.wait(4.2f); if (rnd.nextFloat() < .7f) p.string(1) }
            while (p.run.time < 60f && p.run.result == null) wild(p, rnd)
            ropes += p.all<Event.Tied>().size; taken += p.all<Event.TakenBack>().size; slips += p.all<Event.Slipped>().size; if (p.run.result != null) ends++
            p.events.map { it.second }.filterIsInstance<Event.Fell>().let { strays += it.size }
        }
        println("\nwild runs: $ropes ropes tied, $taken taken back, $slips slips, $strays falls, $ends runs over within 60 s")
        assertTrue(ropes > 3000 && taken > 200 && slips > 100)
    }
    private fun wild(p: Player, rnd: Random) {
        val r = p.run; val h = rnd.nextInt(2); fun somewhere() = p.camp + P3(rnd.nextFloat() * 1.4f - .4f, rnd.nextFloat() * .9f - .1f, -rnd.nextFloat() * 1.1f)
        fun anchor() = r.anchors[rnd.nextInt(r.anchors.size)].at
        when (rnd.nextInt(9)) {
            0, 1 -> p.tie(anchor(), if (rnd.nextBoolean()) anchor() else somewhere(), h)
            2 -> p.tieByLook(anchor(), if (rnd.nextBoolean()) anchor() else somewhere(), h)
            3, 4 -> r.ropes.lastOrNull()?.let { p.at[h] = it.at(.5f); p.grab(h); p.slide(h, p.at[h] + P3(0f, -.17f, 0f)); p.release(h); p.frame() }
            5 -> { p.at[h] = anchor(); p.grab(h); p.slide(h, somewhere()); p.lost[h] = true; p.wait(rnd.nextFloat()); p.lost[h] = false; if (rnd.nextBoolean()) p.frame(); p.release(h) }
            6 -> { repeat(20) { p.guard() } }
            7 -> { p.at[0] = anchor(); p.grab(0); p.at[1] = somewhere(); p.grab(1); p.wait(rnd.nextFloat()); r.cancel(); p.frame(); p.release(0); p.release(1) }
            else -> p.wait(rnd.nextFloat() * 3f)
        }
    }
    private fun sound(p: Player, at: String) {
        val r = p.run; assertTrue("$at meter ${r.meter}", r.meter >= 0f); assertTrue("$at coil", r.meter <= r.coil + 1e-4f); assertEquals(6, r.climbers.size); assertTrue("$at hanging", r.climbers.count { it.state == ClimberState.Dangle || it.state == ClimberState.Held } <= 2)
        for (c in r.climbers) {
            c as Walker; assertFalse("$at ${c.id} ${c.at}", c.at.x.isNaN() || c.at.y.isNaN()); assertTrue(c.grip in 0f..1f && c.left in 0f..1f)
            when (c.state) {
                ClimberState.Walk, ClimberState.Crouch, ClimberState.Dangle, ClimberState.Held -> { val on = r.ropes.firstOrNull { it.id == c.rope }; assertTrue("$at ${c.id} on a rope that is gone", on != null); assertTrue("$at on a red rope", on!!.climbable) }
                ClimberState.Tug -> assertTrue("$at tug", r.ropes.any { it.id == c.rope && !it.climbable })
                ClimberState.Wait, ClimberState.Cheer -> { assertTrue("$at ${c.id} stands nowhere", c.ledge!! in r.anchors); assertTrue("$at stranded ${c.stray}", c.stray <= tu.strandTime) }
                ClimberState.Tent, ClimberState.Fall -> assertEquals(-1, c.rope)
                else -> throw AssertionError("$at ${c.id}: ${c.state} does not happen in the slice's run")
            }
        }
    }
}
