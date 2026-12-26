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
    for (i in v.legs.indices) if (v.legs[i].flag) for (w in v.legs[i].ways) for (r in (listOf(v.start(i)) + w).zipWithNext()) if (r !in p.palms) out += r
    return out
}

/** A rope as [eye] sees it: its two ledges, and the picture of it in [STEPS] straight bits. */
internal class Seen() {
    constructor(rope: Pair<String, String>, c: Curve, eye: P3) : this() { set(rope, c, eye) }
    var rope = "" to ""; private set
    /** Its points in the mountain's frame, both ends too, x, y and z in turn; and their picture. */
    private val p = FloatArray(3 * STEPS + 3); private val at = FloatArray(2 * STEPS + 2)
    /** Takes another rope: the maker hangs thousands, and most of them are thrown away at once. */
    fun set(rope: Pair<String, String>, c: Curve, eye: P3) {
        this.rope = rope
        for (k in 0..STEPS) { c.point(k / STEPS.toFloat(), p, 3 * k); val z = eye.z - p[3 * k + 2]; at[2 * k] = (p[3 * k] - eye.x) / z; at[2 * k + 1] = (p[3 * k + 1] - eye.y) / z }
    }
    /** How much of it is not seen, as a share, where [by] says what hides a point: [gone]. */
    inline fun gone(by: (Float, Float, Float) -> Veil): Float = share { by(p[3 * it + 3], p[3 * it + 4], p[3 * it + 5]) }
    /** Whether the two cross. Two that meet on a ledge may touch there: within a tenth of the rope from it is the knot, not a crossing. */
    fun crosses(o: Seen): Boolean {
        val meet = if (rope.first == o.rope.first || rope.first == o.rope.second) rope.first else if (rope.second == o.rope.first || rope.second == o.rope.second) rope.second else null
        for (k in 0 until STEPS) for (l in 0 until STEPS) if (cross(at, k * 2, o.at, l * 2) && !(meet != null && knot(meet, k) && o.knot(meet, l))) return true
        return false
    }
    private fun knot(l: String, k: Int) = if (rope.first == l) k <= KNOT else k >= STEPS - 1 - KNOT
}
/** Pairs of ropes that cross as seen from [eye]. */
internal fun crossings(p: Page, tu: Tuning, eye: P3): List<String> {
    val seen = strung(p).map { Seen(it, p.level.rope(it.first, it.second, tu), eye) }; val out = ArrayList<String>()
    for (i in seen.indices) for (j in 0 until i) if (seen[i].crosses(seen[j])) out += "${seen[j].rope.first}-${seen[j].rope.second} and ${seen[i].rope.first}-${seen[i].rope.second}"
    return out
}
private fun cross(p: FloatArray, i: Int, q: FloatArray, j: Int): Boolean {
    fun side(ax: Float, ay: Float, bx: Float, by: Float, cx: Float, cy: Float) = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax)
    val a = side(p[i], p[i + 1], p[i + 2], p[i + 3], q[j], q[j + 1]); val b = side(p[i], p[i + 1], p[i + 2], p[i + 3], q[j + 2], q[j + 3])
    val c = side(q[j], q[j + 1], q[j + 2], q[j + 3], p[i], p[i + 1]); val d = side(q[j], q[j + 1], q[j + 2], q[j + 3], p[i + 2], p[i + 3])
    return a * b < 0 && c * d < 0
}

/** Every rope of the ways, the line home as well. */
internal fun lines(p: Page): List<Pair<String, String>> = p.level.legs.indices.flatMap { i -> p.level.legs[i].ways.flatMap { (listOf(p.level.start(i)) + it).zipWithNext() } }.filter { it !in p.palms }.distinct()
/** How much of a rope may be out of sight, as a share. Near its ends, for [BEHIND] of its length, it may go behind the rim of the ledge it is tied to; behind anything else nowhere. */
internal const val DIPPED = 0.06f
private const val BEHIND = 0.21f
/** What hides a point of a rope from the player: nothing, perhaps a rim it is tied to, or another ledge. */
internal enum class Veil { None, Rim, Other }
/** How much of each rope of the ways is not seen, as a share, where [by] says what hides a point of the rope between two ledges. */
internal fun covered(p: Page, tu: Tuning, by: (Pair<String, String>, P3) -> Veil): Map<Pair<String, String>, Float> = lines(p).associateWith { r -> val c = p.level.rope(r.first, r.second, tu); gone((1 until STEPS).map { c.at(it / STEPS.toFloat()) }) { by(r, it) } }
internal fun gone(points: List<P3>, by: (P3) -> Veil): Float = share { by(points[it]) }
/** The points between a rope's ends of which [veil] says that they are hidden, as a share; at the ends a rim does not count. */
private inline fun share(veil: (Int) -> Veil): Float {
    val rim = (BEHIND * STEPS).toInt(); var n = 0
    for (i in 0 until STEPS - 1) when (veil(i)) { Veil.None -> {}; Veil.Rim -> if (i in rim until STEPS - 1 - rim) n++; Veil.Other -> n++ }
    return n / (STEPS - 1f)
}
private const val STEPS = 20; private const val KNOT = 2
