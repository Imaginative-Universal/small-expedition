package com.jamesashley.expedition.view

import com.jamesashley.expedition.sim.P3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/** The map lines of the look round, on floors cut into many small triangles, as a scan has them. */
class ContoursTest {
    private val eye = P3(0f, 1.2f, 0f); private val half = 2.6f

    /** A floor in squares of [cell] metres, two triangles each; a sofa on it; four walls. */
    private fun room(cell: Float): FloatArray {
        val t = ArrayList<Float>()
        fun quad(a: P3, b: P3, c: P3, d: P3) { for (v in listOf(a, b, c, a, c, d)) { t += v.x; t += v.y; t += v.z } }
        val n = (2 * half / cell).roundToInt()
        for (i in 0 until n) for (j in 0 until n) { val x = -half + i * cell; val z = -half + j * cell; quad(P3(x, 0f, z), P3(x + cell, 0f, z), P3(x + cell, 0f, z + cell), P3(x, 0f, z + cell)) }
        quad(P3(-0.9f, 0.45f, -2.4f), P3(0.9f, 0.45f, -2.4f), P3(0.9f, 0.45f, -1.6f), P3(-0.9f, 0.45f, -1.6f)); quad(P3(-0.9f, 0f, -1.6f), P3(0.9f, 0f, -1.6f), P3(0.9f, 0.45f, -1.6f), P3(-0.9f, 0.45f, -1.6f))
        for ((x, z) in listOf(1f to 0f, -1f to 0f, 0f to 1f, 0f to -1f)) { val a = P3((x - z) * half, 0f, (z + x) * half); val b = P3((x + z) * half, 0f, (z - x) * half); quad(a, b, b + P3(0f, 2.6f, 0f), a + P3(0f, 2.6f, 0f)) }
        return t.toFloatArray()
    }
    private class Line(val mid: P3, val long: Float, val level: Boolean)
    private fun lines(c: Contours) = c.sectors.flatMap { a -> (0 until a.size / Contours.SIZE).map { k -> val o = k * Contours.SIZE
        Line(P3((a[o] + a[o + 3]) / 2, (a[o + 1] + a[o + 4]) / 2, (a[o + 2] + a[o + 5]) / 2), hypot(hypot(a[o + 3] - a[o], a[o + 4] - a[o + 1]), a[o + 5] - a[o + 2]), abs(a[o + 7]) > 0.8f) } }
    /** Metres of line of each ring on the floor, by its number. */
    private fun rings(all: List<Line>) = all.filter { it.level && it.mid.y < 0.1f }.groupBy { (hypot(it.mid.x, it.mid.z) / RING).roundToInt() }.mapValues { (_, l) -> l.sumOf { it.long.toDouble() }.toFloat() }.toSortedMap()

    @Test fun fineFloor_everyRingShownIsWhole() {
        for (cell in listOf(0.10f, 0.05f, 0.03f)) {
            val rings = rings(lines(Contours(room(cell), 0f, eye))); println("floor in squares of ${(cell * 100).roundToInt()} cm: rings ${rings.keys}")
            assertTrue("nothing on the floor", rings.isNotEmpty()); assertEquals("nearest first, none left out between", (1..rings.lastKey()).toList(), rings.keys.toList())
            // Rings that lie wholly in the room.
            for ((k, long) in rings) if (k * RING < half - 0.05f) { val round = 2 * PI.toFloat() * k * RING; assertEquals("ring $k at squares of $cell m", round, long, 0.03f * round) }
        }
    }

    @Test fun fineFloor_leavesTheLinesOfSofaAndWalls() {
        val all = lines(Contours(room(0.03f), 0f, eye)); val sofa = all.filter { abs(it.mid.x) < 0.95f && it.mid.z in -2.45f..-1.55f && it.mid.y > 0.1f }.sumOf { it.long.toDouble() }
        val wall = all.filter { !it.level && maxOf(abs(it.mid.x), abs(it.mid.z)) > half - 0.02f }.sumOf { it.long.toDouble() }
        // Two heights along the sofa's front; five round the room, 20.8 m each.
        assertTrue("sofa $sofa m", sofa > 3.4); assertTrue("walls $wall m", wall > 80.0)
    }

    @Test fun fineFloor_noSectorHasMoreThanItsMeshHolds() { for (a in Contours(room(0.03f), 0f, eye).sectors) assertTrue("${a.size / Contours.SIZE}", a.size / Contours.SIZE <= Contours.MOST) }

    @Test fun fineFloor_whatIsLeftOutIsCounted() { val c = Contours(room(0.03f), 0f, eye); assertEquals(c.pieces.sum() - c.dropped.sum(), c.sectors.sumOf { it.size / Contours.SIZE }); assertTrue(c.dropped[0] > 0) }

    private companion object { /** Metres between two rings, as in Contours. */ const val RING = 0.35f }
}
