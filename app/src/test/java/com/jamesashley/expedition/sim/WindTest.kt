package com.jamesashley.expedition.sim

import org.junit.Assert.*
import org.junit.Test

/** Rules 11 and 12 and criterion 17; criteria 7 and 8 without the input path. */
class WindTest {
    private val tu = Tuning()

    /** A level rope of exactly [length] from flag 2, always walked by all six: whoever arrives starts again. */
    private inner class Conveyor(length: Float) {
        val w = World(tu, P3(1f, 0f, 0f)); val party = Party(w, { EYE }) { _, _ -> }; var ended = 0
        val weather = Weather(w, party) { ended++ }
        val rope: Cord; val from: Ledge; var steady = false; var most = 0
        init {
            party.weather = weather; w.phase = Phase.Third
            for (n in 0..3) { w.flags[n] = w.add(if (n == 0) AnchorKind.Camp else AnchorKind.Flag, P3(if (n == 3) 5f else -3f + n, 0f, 0f), P3.UP, false, n); w.flags[n]!!.planted = n in 1..2; w.ways[n] = listOf(w.flags[n]!!) }
            w.coilOn = w.flags[2]!!; w.coil = 9f; from = w.flags[2]!!; var lo = 0f; var hi = 1f; repeat(30) { val d = (lo + hi) / 2; if (Hang.length(d, 0f, tu) < length) lo = d else hi = d }
            rope = w.tie(from, w.add(AnchorKind.Catch, from.at + P3(hi, 0f, 0f), P3.UP, true)); for (c in party.all) party.stand(c, from, ClimberState.Wait)
        }
        fun run(s: Float) {
            repeat((s / .02f).toInt()) {
                rope.steady = steady; party.step(.02f); weather.step(.02f); most = maxOf(most, party.all.count { it.state == ClimberState.Dangle })
                for (c in party.all) if (c.ledge != null && c.ledge !== from) party.stand(c, from, ClimberState.Wait)
            }
        }
        val slips get() = w.events.count { it is Event.Slipped }
    }

    @Test fun afterTheFirstGust_atE06_climbersSlip_neverMoreThanTwoHang() {
        val c = Conveyor(.4805f); assertTrue(c.rope.exposure in 0.6f..0.62f); c.steady = true; while (c.ended == 0) c.run(.02f); assertEquals(0, c.slips); c.steady = false
        while (c.ended < 2) c.run(.02f); assertTrue(c.slips >= 1); assertTrue(c.most <= 2)
    }
    @Test fun gripsThatEndTogether_theRearmostSlipFirst() {
        val c = Conveyor(.56f); c.steady = true; while (c.ended == 0) c.run(.02f); c.steady = false; while (c.slips == 0) c.run(.02f)
        // Those whose grip ended in this slice: two hang, the others were put back to exactly the floor.
        val out = c.party.all.filter { it.on != null && (it.state == ClimberState.Dangle || it.grip == tu.gripFloor) }.sortedBy { it.gone }
        assertTrue("${out.size} together", out.size > 2); assertEquals(out.take(2).map { it.id }, out.filter { it.state == ClimberState.Dangle }.map { it.id })
    }
    @Test fun afterTheFirstGust_atE05_nobodySlips() {
        val c = Conveyor(.45f); assertEquals(.5f, c.rope.exposure, .005f); c.steady = true; while (c.ended == 0) c.run(.02f); c.steady = false; while (c.ended < 4) c.run(.02f); assertEquals(0, c.slips)
    }
    @Test fun shortRopesOnly_firstGustComesAt20s_andStillTeaches() {
        val c = Conveyor(.35f); c.run(19.5f); assertEquals(0, c.w.events.count { it is Event.GustWarn }); c.run(1f); assertEquals(1, c.w.events.count { it is Event.GustWarn }); assertEquals(tu.firstE, c.rope.exposure, 0f)
        while (c.ended < 1) c.run(.02f); assertEquals(1, c.slips); c.run(.1f); assertTrue(c.rope.exposure < .2f); while (c.ended < 3) c.run(.02f); assertEquals(1, c.slips)
    }

    private fun third() = begun(Phase.Third).also { check(it.string(3)) }
    private fun Player.toBlowEnd() = check(until(12f) { events.any { it.second is Event.GustEnd } })

    @Test fun firstGust_notHeld_exactlyOneSlips_theLastOnTheRope() {
        val p = third(); assertTrue(p.until(6f) { p.run.gust.stage == GustStage.Warn }); assertEquals(CueKind.Rope, p.run.cue!!.kind); assertEquals(-1, p.run.gust.side); assertEquals(3f, p.run.time, .1f)
        assertTrue(p.until(3f) { p.run.gust.stage == GustStage.Blow }); val rope = p.run.ropes[3]; val last = p.run.climbers.filter { it.rope == rope.id }.minByOrNull { it.ropeT }!!
        p.toBlowEnd(); assertEquals(listOf(last.id), p.all<Event.Slipped>().map { it.climber }); assertEquals(ClimberState.Dangle, last.state)
    }
    @Test fun firstGust_notHeld_inAnyRoom_exactlyOneSlips() {
        for (s in 1..60) {
            val p = Player(Expedition(randomRoom(s, 2000), EYE, 0f, s, startAt = Phase.Third), listOf(.014f, .04f, .1f)[s % 3]); assertTrue("seed $s", p.string(3)); assertTrue("seed $s", p.until(60f) { p.all<Event.GustEnd>().isNotEmpty() }); assertEquals("seed $s", 1, p.all<Event.Slipped>().size)
        }
    }
    /** By the outline the rule itself uses; view/SightTest.kt holds it against the stones as drawn. */
    @Test fun whoeverSlips_inAnyRoom_hangsInThePlayersSight() {
        var partly = 0; var far = 0f
        for (s in 0..60) {
            val p = Player(Expedition(if (s == 0) NoSurfaces else randomRoom(s, 2000), EYE, 0f, s, startAt = Phase.Third)); assertTrue("seed $s", p.string(3))
            assertTrue("seed $s", p.until(60f) { p.all<Event.Slipped>().isNotEmpty() }); val c = p.hanging() as Walker
            p.wait(4f); assertEquals("seed $s", ClimberState.Dangle, c.state)
            val seen = p.run.party.seen(c.on!!, c.ropeT) / 10; assertTrue("seed $s, the gust over: $seen of 3 in sight", seen >= (if (s == 0) 3 else 2)); if (seen < 3) partly++
            far += kotlin.math.abs(c.ropeT - c.slipT) * c.on!!.length
        }
        println("slips in 61 rooms: boots hidden in $partly, mean skid %.2f m".format(far / 61)); assertTrue("$partly", partly <= 2)
    }
    @Test fun firstGust_heldFromWarningToEnd_nobodySlips_andTheRopeHardlySways() {
        val p = third(); assertTrue(p.until(6f) { p.run.gust.stage == GustStage.Warn }); val rope = p.run.ropes[3]; p.at[1] = rope.at(.5f); assertEquals(Grab.Hold, p.grab(1)); p.frame(); assertNull(p.run.cue)
        p.each = { assertTrue(kotlin.math.abs(rope.sway) < .001f); assertTrue(it.run.climbers.none { c -> c.rope == rope.id && c.state == ClimberState.Crouch }) }; p.toBlowEnd(); assertEquals(0, p.all<Event.Slipped>().size)
    }
    @Test fun onePinchThroughTwoGusts_steadiesOnlyTheFirst() {
        val p = third(); assertTrue(p.until(6f) { p.run.gust.stage == GustStage.Warn }); val rope = p.run.ropes[3]; p.at[1] = rope.at(.5f); p.grab(1); var first = 0; var second = 0
        p.each = { q -> val n = q.run.climbers.count { it.rope == rope.id && (it.state == ClimberState.Crouch || it.state == ClimberState.Dangle) }; if (q.all<Event.GustBlow>().size < 2) first += n else second += n }
        assertTrue(p.until(30f) { p.all<Event.GustEnd>().size == 2 }); assertTrue(rope.held); assertEquals(0, first); assertTrue(second > 0)
    }
    @Test fun twoHandsOnOneRope_steadyWhileEitherIsUnspent() {
        val p = third(); assertTrue(p.until(6f) { p.run.gust.stage == GustStage.Warn }); val rope = p.run.ropes[3]; p.at[1] = rope.at(.5f); p.grab(1); p.toBlowEnd(); p.at[0] = rope.at(.4f); assertEquals(Grab.Hold, p.grab(0))
        p.each = { q -> assertTrue(q.run.climbers.none { it.rope == rope.id && it.state == ClimberState.Crouch }) }; assertTrue(p.until(20f) { p.all<Event.GustEnd>().size == 2 })
    }

    private fun Player.hanging() = run.climbers.first { it.state == ClimberState.Dangle }
    @Test fun lifted4cm_isBackOnTheRope_andWaves() {
        val p = withDangler(); val c = p.hanging(); p.at[1] = c.at; assertEquals(Grab.Lift, p.grab(1)); p.slide(1, c.at + P3(0f, .04f, 0f)); assertTrue(c.state == ClimberState.Walk || c.state == ClimberState.Crouch); assertTrue(c.wave > 1f && c.grip > .9f); assertEquals(1, p.all<Event.Rescued>().size)
    }
    /** Two who hang at once never cover each other: seen from the eye they are a body's width apart once the rope is still. */
    @Test fun twoWhoHang_inAnyRoom_hangApart() {
        var pairs = 0; var close = 0; var least = 9f
        for (s in 0..60) {
            val p = Player(Expedition(if (s == 0) NoSurfaces else randomRoom(s, 2000), EYE, 0f, s, startAt = Phase.Third)); assertTrue("seed $s", p.string(3))
            fun two() = p.run.climbers.filter { it.state == ClimberState.Dangle }
            if (!p.until(60f) { two().size == 2 }) continue
            p.until(4f) { p.run.gust.stage == GustStage.None }; p.wait(1f); val (a, b) = two().takeIf { it.size == 2 } ?: continue
            val u = (a.at - EYE).unit(); val v = b.at - EYE; val gap = (v - u * (v dot u)).len(); pairs++
            if (gap < 0.045f) { // allowed only where neither rope has a place both apart and in the open
                close++
                for ((m, o) in listOf(a to b, b to a)) for (i in 0..50) {
                    val r = (m as Walker).on!!; val q = r.at(i / 50f) - EYE; val w = o.at - EYE; val apart = (w - q.unit() * (w dot q.unit())).len()
                    assertTrue("seed $s: climber ${m.id} could hang at ${i / 50f}", apart <= 0.055f || p.run.party.seen(r, i / 50f) < 20)
                }
            }
            least = minOf(least, gap); if (s == 0) assertTrue("empty room: $gap", gap >= 0.045f)
        }
        println("two hang in $pairs of 61 rooms: closer than 45 mm in $close, least %.3f m".format(least)); assertTrue("$pairs", pairs > 30)
    }
    @Test fun aSlipGainsNoGround() {
        val p = third(); assertTrue(p.until(20f) { p.run.climbers.any { it.state == ClimberState.Dangle } }); val c = p.hanging() as Walker; val rope = c.rope
        assertTrue("moved into sight", c.ropeT > c.slipT); val from = c.slipT; p.wait(.5f)
        p.run.party.rescue(c); assertEquals(ClimberState.Walk, c.state); assertEquals(rope, c.rope); assertEquals(from, c.ropeT, 1e-4f)
    }
    @Test fun letGoTooEarly_danglesOnWithTheTimeLeft() {
        val p = withDangler(); val c = p.hanging(); p.wait(3f); val was = c.left; assertEquals(1 - 3f / 15f, was, .01f); p.at[1] = c.at; p.grab(1); p.wait(4f); assertEquals(ClimberState.Held, c.state); assertEquals(was, c.left, 1e-5f); p.release(1); p.wait(.1f); assertEquals(ClimberState.Dangle, c.state); assertTrue(c.left < was)
    }
    @Test fun untouched_fallsWhenTheTimeEnds_andLeavesTheTent4sLater() {
        val p = withDangler(); val c = p.hanging(); val t = p.run.time; assertTrue(p.until(16f) { c.state == ClimberState.Fall }); assertEquals(15f, p.run.time - t, .1f); val f = p.run.time
        assertTrue(p.until(5f) { c.state == ClimberState.Wait }); assertEquals(4f, p.run.time - f, .1f); assertTrue(c.at.to(p.camp) < .08f); assertEquals(1, p.all<Event.Fell>().size)
    }
    @Test fun handLostInALift_danglesOnAfterTheGrace() {
        val p = withDangler(); val c = p.hanging(); p.at[1] = c.at; p.grab(1); p.lost[1] = true; p.wait(.4f); assertEquals(ClimberState.Held, c.state); p.wait(.2f); assertEquals(ClimberState.Dangle, c.state)
    }
    @Test fun gusts_alternateSides_14sApart() {
        val p = third(); assertTrue(p.until(60f) { p.guard(); p.all<Event.GustWarn>().size == 3 }); assertEquals(listOf(-1, 1, -1), p.all<Event.GustWarn>().map { it.side }); val t = p.events.filter { it.second is Event.GustWarn }.map { it.first }; assertEquals(14f, t[1] - t[0], .1f); assertEquals(14f, t[2] - t[1], .1f)
    }
}
