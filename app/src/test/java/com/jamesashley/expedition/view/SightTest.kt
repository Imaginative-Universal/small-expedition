package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.sim.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

/** GDD rule 11: whoever hangs is in the player's sight. Checked against the stones as they are drawn, not the outline the simulation uses. */
class SightTest {
    /**
     * The drawn stones of a run, four corners of 3 numbers a quad. A stone on a table is a thin slab; [deep]: the
     * table's block goes under it, 30 cm down, because nobody should hang where the player looks through real wood.
     */
    private fun stones(run: Expedition, deep: Boolean = false): List<FloatArray> {
        val quads = ArrayList<FloatArray>(); val pen = Pen { p, _ -> quads.add(p.copyOf()) }; val live = Live(8, com.pico.spatial.core.math.Vector3(EYE.x, EYE.y, EYE.z), 0f)
        for (a in run.anchors) if (a.kind != AnchorKind.Peg) {
            val wall = live.onWall(false, a.real, a.normal); val dx = if (wall) a.normal.x else 0f; val dz = if (wall) a.normal.z else 1f
            pen.reset(); pen.frame(a.at.x, a.at.y, a.at.z, dx, dz, 0.001f)
            Props.ledge(pen, when { a.kind == AnchorKind.Camp -> if (a.real) Props.CAMP_FLAT else Props.CAMP_FLOAT; !a.real -> Props.FLOAT; wall -> Props.WALL; else -> Props.FLAT })
            if (deep && a.real && !wall) for ((x, z) in listOf(0.066f to 0f, -0.066f to 0f, 0f to 0.044f, 0f to -0.044f)) {
                val u = if (x == 0f) 0.066f else 0f; val v = if (z == 0f) 0.044f else 0f; val c = a.at + P3(x, 0f, z)
                quads.add(floatArrayOf(c.x - u, c.y, c.z - v, c.x + u, c.y, c.z + v, c.x + u, c.y - 0.3f, c.z + v, c.x - u, c.y - 0.3f, c.z - v))
            }
        }
        return quads
    }

    /** Whether the segment from [from] to [to] meets the triangle of corners [i], [j], [k] of [q]. */
    private fun meets(q: FloatArray, i: Int, j: Int, k: Int, from: P3, to: P3): Boolean {
        fun c(n: Int) = P3(q[n * 3], q[n * 3 + 1], q[n * 3 + 2])
        val a = c(i); val u = c(j) - a; val v = c(k) - a; val d = to - from
        val h = d.cross(v); val det = u dot h; if (abs(det) < 1e-12f) return false
        val s = from - a; val x = (s dot h) / det; if (x < 0f || x > 1f) return false
        val e = s.cross(u); val y = (d dot e) / det; if (y < 0f || x + y > 1f) return false
        return (v dot e) / det in 0f..0.999f
    }
    private fun hidden(quads: List<FloatArray>, eye: P3, p: P3) = quads.any { meets(it, 0, 1, 2, eye, p) || meets(it, 0, 2, 3, eye, p) }

    /** Metres of rope [r], hanging still, from which a body shows head and waist past the drawn stones. */
    private fun open(quads: List<FloatArray>, eye: P3, r: Cord): Float {
        val q = FloatArray(3); val n = (0..50).count { i -> r.still(i / 50f, q); val at = P3(q[0], q[1], q[2])
            floatArrayOf(-0.008f, 0f, 0.008f).none { x -> hidden(quads, eye, at + P3(x, 0f, 0f)) || hidden(quads, eye, at + P3(x, -0.022f, 0f)) } }
        return n / 51f * r.length
    }
    /** How much of a body at [at] the drawn stones leave in sight: 0 nothing, 1 the head, 2 head and waist. */
    private fun shows(quads: List<FloatArray>, eye: P3, at: P3) = if (hidden(quads, eye, at)) 0 else if (hidden(quads, eye, at + P3(0f, -0.022f, 0f))) 1 else 2
    /** The most any place on rope [r], hanging still, shows. */
    private fun most(quads: List<FloatArray>, eye: P3, r: Cord): Int { val q = FloatArray(3); return (0..50).maxOf { r.still(it / 50f, q); shows(quads, eye, P3(q[0], q[1], q[2])) } }
    /** Of the [covered] runs, those where some other place on the rope would have shown more. */
    private var better = 0
    /** Runs in which head or waist was hidden, but a stone covered all but 5 cm of the rope from where the player's head was. */
    private var covered = 0
    /**
     * Head and waist are never hidden where the rope has 5 cm in the open, the player's head having moved by [lean] since the
     * climb began; returns whether the boots ever were. Without a [lean] 8 mm to either side must be clear as well (a pebble
     * on the ledge may cover that much from elsewhere).
     */
    private fun check(seed: Int, lean: P3 = P3.ZERO): Boolean { var boots = false
        val run = Expedition(if (seed == 0) NoSurfaces else randomRoom(seed, 2000), EYE, 0f, seed, startAt = Phase.Third); val p = Player(run)
        assertTrue("seed $seed", p.string(3)); p.eye = EYE + lean; assertTrue("seed $seed", p.until(60f) { p.all<Event.Slipped>().isNotEmpty() })
        val c = run.climbers.first { it.state == ClimberState.Dangle }; val quads = stones(run); assertTrue(quads.size > 100)
        p.wait(0.5f) // the skid
        val bare = open(stones(run, deep = true), p.eye, (c as Walker).on!!)
        repeat(12) { // to six seconds after the slip: the blow ends and the rope hangs still again
            if (run.gust.stage == GustStage.None) for (side in if (lean == P3.ZERO) floatArrayOf(-0.008f, 0f, 0.008f) else floatArrayOf(0f)) {
                for (down in floatArrayOf(0f, 0.022f)) {
                    val away = hidden(quads, p.eye, c.at + P3(side, -down, 0f)); if (away && bare < 0.05f) { covered++; val deep = stones(run, deep = true); if (most(deep, p.eye, c.on!!) > shows(deep, p.eye, c.at)) better++; return false }
                    assertTrue("seed $seed, leaning $lean, ${it / 2f + 0.5f} s after the slip, $down m below the rope, $side aside, $bare m open", !away) }
                boots = boots || hidden(quads, p.eye, c.at + P3(side, -0.045f, 0f))
            }
            p.wait(0.5f)
        }
        assertTrue(c.state == ClimberState.Dangle); return boots
    }

    @Test fun whoeverSlips_emptyRoom_isNotHiddenByAnyDrawnStone() { assertTrue(!check(0)); assertTrue(covered == 0) }
    /** A player slouches, leans and steps aside while the party climbs. */
    @Test fun whoeverSlips_afterThePlayerMoved_isNotHiddenByAnyDrawnStone() {
        val moves = ArrayList<P3>(); for (x in floatArrayOf(-0.2f, -0.1f, 0f, 0.1f, 0.2f)) for (y in floatArrayOf(-0.15f, -0.1f, -0.05f, 0.05f)) moves.add(P3(x, y, 0f)); moves.add(P3(0f, 0f, 0.2f)); moves.add(P3(0f, 0f, -0.15f))
        moves.add(P3(-0.1f, -0.12f, 0f)); moves.add(P3(-0.25f, -0.175f, 0f)); moves.add(P3(-0.2f, -0.175f, 0f)) // just below the stone, where the rock is narrow
        val bad = moves.mapNotNull { m -> runCatching { check(0, m) }.exceptionOrNull()?.message }; assertTrue("${bad.size} of ${moves.size}: $bad", bad.isEmpty()); println("empty room: $covered of ${moves.size} covered, a better place in $better"); assertTrue("$covered, $better", covered <= 1 && better == 0)
        covered = 0; better = 0; var runs = 0
        for (s in 1..60) for (m in listOf(P3(-0.2f, -0.1f, 0f), P3(0.2f, -0.1f, 0f), P3(0f, -0.1f, 0f), P3(0f, 0f, -0.15f), P3(0.1f, -0.15f, 0f), P3(-0.1f, -0.05f, 0f), P3(0f, 0f, 0.2f))) { check(s, m); runs++ }
        println("head or waist hidden, the rope all but covered: $covered of $runs rooms and head positions; a better place in $better"); assertTrue("$covered, $better", covered <= runs / 60 && better <= runs / 100)
    }
    /** In a room that turns the layout, the six still stand on the snow as it is drawn. */
    @Test fun sixOnALedge_inAnyRoom_standOnTheDrawnSnow() {
        var turned = 0; var off = 0; var looked = 0; var worst = ""
        for (s in 0..200) {
            val run = Expedition(if (s == 0) NoSurfaces else randomRoom(s, 2000), EYE, 0f, s, startAt = Phase.Third); val p = Player(run); p.wait(1f); val quads = stones(run)
            val on = run.flag2(); if (kotlin.math.abs(run.heading()) > 0.1f) turned++
            for (c in run.climbers) if (c.at.to(on) < 0.09f && looked++ >= 0 && !hidden(quads, c.at + P3(0f, 0.02f, 0f), c.at + P3(0f, -0.02f, 0f))) { off++; worst = "room $s climber ${c.id}" }
        }
        println("layouts turned in $turned of 201 rooms, feet beside the snow: $off"); assertTrue("$turned", turned > 10); assertEquals(201 * 6, looked); assertTrue("$off, last $worst", off == 0)
    }
    private fun Expedition.flag2() = way(2).last().at
    /** How far the solver turned the layout, from flag 1 as seen from the camp, against the unturned one's. */
    private fun Expedition.heading(): Float { val a = way(1).last().at - anchors[0].at; val b = STRAIGHT; return kotlin.math.atan2(a.x * b.z - a.z * b.x, a.x * b.x + a.z * b.z) }
    private val STRAIGHT = Expedition(NoSurfaces, EYE, 0f, 1, startAt = Phase.Third).let { it.way(1).last().at - it.anchors[0].at }

    @Test fun whoeverSlips_anyRoom_isNotHiddenByAnyDrawnStone() { val n = (1..60).count { check(it) }; println("boots hidden in $n of 60 rooms, rope covered in $covered"); assertTrue("$n", n <= 10); assertTrue("$covered", covered == 0) }
}
