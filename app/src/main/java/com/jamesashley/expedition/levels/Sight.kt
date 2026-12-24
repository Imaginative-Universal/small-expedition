package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.*

/*
 * What the player sees of the ropes (production/reviews/c1-merged.md, 2 and 3): the ways of a mountain, all strung, must not cross
 * each other in the picture, and no rope may run behind rock. Asked from the chair and standing up.
 */

/** Where a player looks from: seated, and on their feet at the same mountain. */
internal val Bounds.eyes: List<P3> get() = listOf(eye, P3(eye.x, eye.y + rise, eye.z))
/** The ropes of all ways that hang at the same time, leg by leg; not the line home, which runs before everything. */
internal fun strung(p: Page): List<Pair<String, String>> {
    val v = p.level; val out = ArrayList<Pair<String, String>>()
    for (i in v.legs.indices) if (v.legs[i].flag) for (r in (listOf(v.start(i)) + v.legs[i].way).zipWithNext()) if (r !in p.palms) out += r
    return out
}

/** Pairs of ropes that cross as seen from [eye]. Two that meet on a ledge may touch there. */
internal fun crossings(p: Page, tu: Tuning, eye: P3): List<String> {
    val ropes = strung(p); val out = ArrayList<String>()
    val seen = ropes.map { (a, b) -> val c = p.level.rope(a, b, tu); FloatArray(2 * STEPS + 2) { k -> val q = c.at((k / 2) / STEPS.toFloat()); val z = eye.z - q.z; if (k % 2 == 0) (q.x - eye.x) / z else (q.y - eye.y) / z } }
    for (i in ropes.indices) for (j in 0 until i) {
        val meet = setOf(ropes[i].first, ropes[i].second).firstOrNull { it == ropes[j].first || it == ropes[j].second }
        var hit = false
        for (k in 0 until STEPS) for (l in 0 until STEPS) if (!hit && cross(seen[i], k * 2, seen[j], l * 2)) {
            // Within a tenth of the rope from the ledge both start at is the knot, not a crossing.
            val near = meet != null && (if (ropes[i].first == meet) k <= KNOT else k >= STEPS - 1 - KNOT) && (if (ropes[j].first == meet) l <= KNOT else l >= STEPS - 1 - KNOT)
            if (!near) hit = true
        }
        if (hit) out += "${ropes[j].first}-${ropes[j].second} and ${ropes[i].first}-${ropes[i].second}"
    }
    return out
}
private fun cross(p: FloatArray, i: Int, q: FloatArray, j: Int): Boolean {
    fun side(ax: Float, ay: Float, bx: Float, by: Float, cx: Float, cy: Float) = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax)
    val a = side(p[i], p[i + 1], p[i + 2], p[i + 3], q[j], q[j + 1]); val b = side(p[i], p[i + 1], p[i + 2], p[i + 3], q[j + 2], q[j + 3])
    val c = side(q[j], q[j + 1], q[j + 2], q[j + 3], p[i], p[i + 1]); val d = side(q[j], q[j + 1], q[j + 2], q[j + 3], p[i + 2], p[i + 3])
    return a * b < 0 && c * d < 0
}

/** Every rope of the ways, the line home as well. */
internal fun lines(p: Page): List<Pair<String, String>> = p.level.legs.indices.flatMap { i -> (listOf(p.level.start(i)) + p.level.legs[i].way).zipWithNext() }.filter { it !in p.palms }.distinct()
/** A rope may dip out of sight behind the rim it is tied to: this share of it. */
internal const val DIPPED = 0.11f
/** How much of each rope of the ways is not seen, as a share, where [free] says whether a point is. */
internal fun covered(p: Page, tu: Tuning, free: (P3) -> Boolean): Map<Pair<String, String>, Float> = lines(p).associateWith { (a, b) ->
    val c = p.level.rope(a, b, tu); (1 until STEPS).count { !free(c.at(it / STEPS.toFloat())) } / (STEPS - 1f)
}
private const val STEPS = 20; private const val KNOT = 2
