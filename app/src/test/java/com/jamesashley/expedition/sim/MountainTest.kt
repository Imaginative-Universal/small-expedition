package com.jamesashley.expedition.sim

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

/** Criteria 12 to 14: the solver, catches and pegs. */
class MountainTest {
    private val tu = Tuning()
    /** The table, from the eye. */
    private val table = listOf(P3(-.30f, -.40f, -.45f), P3(.12f, -.32f, -.45f), P3(.168f, -.15f, -.696f), P3(-.08f, .02f, -.66f), P3(.02f, .18f, -1.15f), P3(.38f, .34f, -1.497f))

    private fun places(r: Expedition) = listOf(r.anchors[0].at) + (1..3).flatMap { n -> r.way(n).map { it.at } }
    private fun near(a: P3, b: P3, d: Float) = assertTrue("$a is ${a.to(b)} from $b", a.to(b) <= d)

    @Test fun emptyRoom_everyAnchor_isAtItsTablePlace() {
        val r = Expedition(NoSurfaces, EYE, 0f, 1, startAt = Phase.Third); val got = places(r); assertEquals(6, got.size)
        for (i in table.indices) near(got[i], EYE + table[i], 0.002f)
        assertTrue(r.anchors.none { it.real })
    }

    @Test fun emptyRoom_turnedToTheLeft_isTheSameTableRoundTheEye() {
        val eye = P3(1f, 1.2f, -2f); val yaw = 1.1f; val got = places(Expedition(NoSurfaces, eye, yaw, 1, startAt = Phase.Third))
        val ahead = P3(-kotlin.math.sin(yaw), 0f, -kotlin.math.cos(yaw)); val right = P3(kotlin.math.cos(yaw), 0f, -kotlin.math.sin(yaw))
        for (i in table.indices) near(got[i], eye + right * table[i].x + P3(0f, table[i].y, 0f) - ahead * table[i].z, 0.002f)
    }

    @Test fun shelfSixCentimetresAway_ropeEndsInACatch_forItsLengthOnly() {
        val room = Late(); val p = begun(Phase.First, room); val end = p.camp + P3(0f, 0f, -.35f); room.room = Shelf(end + P3(0f, -.06f, 0f), .02f)
        val r = p.tie(p.camp, end)!!
        assertEquals(AnchorKind.Catch, r.b.kind); assertTrue(r.b.real); near(r.b.at, end + P3(0f, -.06f, 0f), 1e-4f); assertEquals(.75f - r.length, p.run.meter, 1e-4f)
    }

    @Test fun shelfTwelveCentimetresAway_ropeEndsInAPeg_for15More() {
        val room = Late(); val p = begun(Phase.First, room); val end = p.camp + P3(0f, 0f, -.35f); room.room = Shelf(end + P3(0f, -.12f, 0f), .02f)
        val r = p.tie(p.camp, end)!!
        assertEquals(AnchorKind.Peg, r.b.kind); assertFalse(r.b.real); near(r.b.at, end, 1e-4f); assertEquals(.75f - r.length - .15f, p.run.meter, 1e-4f)
    }

    @Test fun wall_ledgeStandsOut_andUndersideIsNotUsed() {
        for ((n, kind) in listOf(P3(0f, 0f, 1f) to AnchorKind.Catch, P3(0f, -1f, 0f) to AnchorKind.Peg)) {
            val room = Late(); val p = begun(Phase.First, room); val end = p.camp + if (n.y < 0) P3(0f, .45f, -.05f) else P3(0f, 0f, -.30f)
            room.room = Spots(Spot(end + P3(0f, 0f, -.05f), n)); val r = p.tie(p.camp, end)!!
            assertEquals(kind, r.b.kind); if (kind == AnchorKind.Catch) near(r.b.at, end + P3(0f, 0f, -.01f), 1e-3f) else assertTrue("the underside is above the eye", end.y > EYE.y)
        }
    }

    /** Flag 3 found from flag 2 with one real spot on a wall, [off] from its table place. Not a top: it is above the eye. */
    private fun flag3With(off: P3, t: Tuning = tu): Pair<Expedition, P3> {
        val spot = EYE + table[5] + off; return Expedition(Spots(Spot(spot, P3(0f, 0f, 1f))), EYE, 0f, 1, t, Phase.Third) to spot + P3(0f, 0f, .04f)
    }

    @Test fun goodSpotNearFlag3_movesTheFlagOntoIt() {
        val (r, spot) = flag3With(P3(.1f, .1f, -.1f)); val f = r.way(3).last(); near(f.at, spot, 1e-4f); assertTrue(f.real)
    }
    @Test fun spotThatMakesOneRopeEnough_isRefused() {
        val (r, spot) = flag3With(P3(0f, -.15f, 0f)); assertTrue(Hang.steepest(EYE + table[3], spot, tu) < tu.directMin)
        near(r.way(3).last().at, EYE + table[5], .002f); assertFalse(r.way(3).last().real)
    }
    /** With the default knobs no spot within `snap3` needs three stones (rise at most 0.62 of 0.75), so a lower `hopRise`, still in its safe range. */
    @Test fun spotThatNeedsThreeStones_isRefused() {
        val t = Tuning(hopRise = .20f); val (r, _) = flag3With(P3(0f, .29f, 0f), t); assertFalse(r.way(3).last().real); assertEquals(2, r.way(3).size)
        assertTrue(flag3With(P3(0f, .29f, 0f)).first.way(3).last().real)
    }
    @Test fun spotOutsideSnap3_isRefused() { assertFalse(flag3With(P3(0f, .31f, 0f)).first.way(3).last().real) }

    @Test fun table_campStandsOnIt_andFlag1KeepsItsOffset() {
        val top = EYE + P3(-.30f, -.50f, -.45f); val r = Expedition(Shelf(top, .3f), EYE, 0f, 1, startAt = Phase.Second)
        assertTrue(r.anchors[0].real); near(r.anchors[0].at, top, 1e-3f); near(r.way(1).last().at, r.anchors[0].at + P3(.42f, .08f, 0f), 1e-4f)
    }
    @Test fun tableTooLow_forFlag1InReach_isNotUsed() {
        val r = Expedition(Shelf(EYE + P3(-.30f, -.68f, -.45f), .1f), EYE, 0f, 1); assertFalse(r.anchors[0].real); near(r.anchors[0].at, EYE + table[0], 1e-3f)
    }

    @Test fun surfacesToOneSide_layoutTurnsTowardThem() {
        // A good camp spot that is only within the box after a turn of 20 degrees to the left.
        val spot = EYE + P3(-.30f, -.45f, -.45f).let { Mountain.turned(it, Math.toRadians(20.0).toFloat()) }
        val r = Expedition(Spots(Spot(spot, P3.UP)), EYE, 0f, 1); assertTrue(r.anchors[0].real); near(r.anchors[0].at, spot, 1e-4f)
    }

    /** Two wall spots, found by a search over every allowed move, for flag 2 and its stone; both pass on their own. */
    private fun way2With(flag: Spot, stone: Spot): Expedition {
        val r = Expedition(Spots(Spot(EYE + flag.at, flag.normal), Spot(EYE + stone.at, stone.normal)), EYE, 0f, 1, Tuning(turnMax = 0f), Phase.Third); assertTrue(r.way(2).last().real); return r
    }
    @Test fun stoneThatWouldSpoilFlag3sTablePlace_isRefused() {
        val r = way2With(Spot(P3(-.0389f, -.0746f, -.6031f), P3(-.225f, -.0547f, .9728f)), Spot(P3(.1867f, -.098f, -.7545f), P3(-.9202f, .3899f, .0353f)))
        assertFalse(r.way(2).first().real); assertTrue(Hang.steepest(r.way(2).first().at, r.way(3).last().at, tu) >= tu.directMin)
    }
    @Test fun stoneThatWouldCrowdTheFlag_isRefused() {
        val r = way2With(Spot(P3(-.0688f, -.0487f, -.5878f), P3(.5979f, .7517f, .2783f)), Spot(P3(.0501f, -.1413f, -.6643f), P3(-.8293f, .5165f, .2132f)))
        assertFalse(r.way(2).first().real); assertTrue(r.way(2).first().at.to(r.way(2).last().at) >= .2f)
    }

    @Test fun lateSurfaces_neverMovePlacedAnchors() {
        val room = Late(); val p = begun(Phase.First, room); val was = p.run.anchors.map { it.at }; room.room = randomRoom(4, 4000); assertTrue(p.string(1))
        assertTrue(p.until(20f) { p.run.phase == Phase.Second }); assertEquals(was, p.run.anchors.take(2).map { it.at })
    }

    @Test fun aPull_asksTheRoomTwiceAFrameAtMost_andNothingOtherwise() {
        val room = Spots(Spot(P3(3f, 0f, 3f), P3.UP)); val p = begun(Phase.Third, room); p.look = P3(.6f, .1f, -1f).unit(); room.asked = 0; p.wait(1f); assertEquals(0, room.asked)
        for (far in listOf(false, true)) { if (far) { p.rest(1); p.lookAt(p.flag(3)) } else p.at[1] = p.flag(3); p.grab(1); p.look = P3(.6f, .1f, -1f).unit(); if (!far) p.at[1] = p.flag(3) + P3(-.2f, 0f, 0f); p.frame(); room.asked = 0; val n = p.frames; p.wait(.5f); assertTrue(room.asked in 1..2 * (p.frames - n)); p.run.cancel(); p.release(1); p.frame() }
    }

    /** ADR-0004: the solver never fails, whatever the room says, also when an earlier flag moved. */
    @Test fun anyRoom_everyLayout_canBeClimbedAndOnlyByTheStones() {
        var moved = 0
        for (s in 1..1500) {
            val rnd = Random(s); val room = randomRoom(s, listOf(0, 100, 1000, 3000)[s % 4]); val eye = P3(0f, 1f + rnd.nextFloat() * .8f, 0f)
            val r = Expedition(room, eye, rnd.nextFloat() * 6f, s, startAt = Phase.Third); val all = ArrayList<Anchor>(); all.add(r.anchors[0])
            for (n in 1..3) {
                val way = r.way(n); var a = all.last(); assertTrue("seed $s", way.size in (if (n == 1) 1..1 else 2..3))
                for (b in way) { assertTrue("seed $s flag $n hop", Hang.climbable(a.at, b.at, tu)); a = b }
                if (n > 1) for (q in all) assertTrue("seed $s flag $n direct from ${q.kind}", Hang.steepest(q.at, way.last().at, tu) >= tu.directMin - 1e-4f)
                if (n == 2) { val f = all.last().at; assertTrue("seed $s chain", (way.last().at.y - f.y) / Hang.run(f, way.last().at, tu) >= tu.chainMin - 1e-4f); if (way.last().real) moved++ }
                all.addAll(way)
            }
            for (a in all) for (b in all) if (a !== b) assertTrue("seed $s: two in one place", a.at.to(b.at) >= .19f)
        }
        assertTrue("flag 2 moved only $moved times", moved > 50)
    }
}
