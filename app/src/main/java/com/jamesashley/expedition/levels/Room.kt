package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Shape
import kotlin.math.abs

/**
 * How deep each of the page's ropes dips into the mountain's rock, metres, negative where it hangs clear. It asks the rock's
 * shape before it is made into facets: a few milliseconds instead of most of a second, and a few millimetres off the
 * Massif's answer, so ask for some to spare.
 */
internal fun dips(p: Page, tu: Tuning = Tuning(), ropes: Set<Pair<String, String>> = p.ropes, s: Shape = Shape(p.level)): Map<Pair<String, String>, Float> {
    val out = LinkedHashMap<Pair<String, String>, Float>(); val f = FloatArray(3)
    for (r in ropes) {
        val c = p.level.rope(r.first, r.second, tu); val a = c.at(0f); val b = c.at(1f); val n = (c.span / 0.015f).toInt().coerceIn(8, 60); var worst = -1f
        for (i in 1 until n) {
            c.point(i / n.toFloat(), f); val x = f[0]; val y = f[1]; val z = f[2]; if (a.to(x, y, z) < tu.rimRock || b.to(x, y, z) < tu.rimRock) continue
            val far = s.focus(x, y, z, 0.03f); worst = maxOf(worst, -(if (far != 0f) far else s.at(x, y, z)))
        }
        out[r] = worst
    }
    return out
}

private fun P3.to(x: Float, y: Float, z: Float): Float { val a = x - this.x; val b = y - this.y; val c = z - this.z; return kotlin.math.sqrt(a * a + b * b + c * c) }

/** Points of whoever stands on [ledge], in the middle and a step to each side: first the three heads, then the three middles. */
internal fun Level.heads(ledge: String): List<P3> {
    val l = ledge(ledge); val side = P3(l.out.z, 0f, -l.out.x)
    return listOf(HEAD, MIDDLE).flatMap { h -> listOf(-0.035f, 0f, 0.035f).map { l.at + side * it + P3(0f, h, 0f) } }
}
/** Whether they are seen, when [free] says which of [heads] are: two heads of three, and one of the middles (as film/Judge.kt asks). */
internal fun Level.seen(ledge: String, free: (P3) -> Boolean): Boolean { val h = heads(ledge); return h.take(3).count(free) >= 2 && h.drop(3).any(free) }
/** The ledges of the ways, or those [of] them, that the rock's shape hides from [eye]. The shape is a few millimetres off the Massif: the tests ask that. */
internal fun hidden(p: Page, eye: P3 = Bounds().eye, of: List<String> = (listOf(p.level.camp.key) + p.level.legs.flatMap { it.ways.flatten() }).distinct(), s: Shape = Shape(p.level), near: Float = INTO): List<String> {
    return of.filter { !p.level.seen(it) { h -> s.between(h, eye, near) == null } }
}
/** The first place on the way from [h] to [eye] that has the rock's shape nearer than [near], but for the way's first centimetres; null when there is none. */
internal fun Shape.between(h: P3, eye: P3, near: Float = INTO, from: Float = 0f): P3? {
    val d = eye.to(h); val u = (eye - h).unit(); var t = maxOf(0.004f, from)
    while (t < d - 0.2f) { val x = h.x + u.x * t; val y = h.y + u.y * t; val z = h.z + u.z * t; val far = focus(x, y, z, 0.03f); val g = if (far != 0f) far else at(x, y, z); if (g < minOf(near, t * 0.25f)) return P3(x, y, z); t += maxOf((g - maxOf(near, 0f)) * 0.7f, 0.004f) }
    return null
}
/** What of the shape is between [h], on the rope [r], and [eye]. Behind the rim of its own ledge the look goes on: another ledge's bracket may stand there too. [slabs]: what the slabs say. */
private fun Shape.veil(v: Level, r: Pair<String, String>, h: P3, eye: P3, near: Float, slabs: Veil): Veil {
    val u = (eye - h).unit(); var from = 0f; var said = slabs
    while (true) {
        val q = between(h, eye, near, from) ?: return said
        if (v.owner(q, r) == Veil.Other) return Veil.Other
        said = Veil.Rim; from = (q - h).dot(u) + 0.008f
    }
}
/** What of the ledges' slabs is between [h], on the rope [r], and [eye]: the shape knows nothing of ice, which is laid on it. */
internal fun Level.over(r: Pair<String, String>, h: P3, eye: P3, tu: Tuning): Veil {
    var rim = false; val dy = eye.y - h.y
    for (l in ledges) {
        val wide = if (l.ground == Ground.Ice) 1.3f else 1.2f; val w = (if (l === camp) tu.campW else tu.rimW) * wide; val d = (if (l === camp) tu.campD else tu.rimD) * wide
        // The part of the look that is as high as the slab: a level look stays in it for long.
        var from = 0.01f; var to = 1f; val low = l.at.y - DEEP - h.y; val high = l.at.y + UP - h.y
        if (abs(dy) < 1e-4f) { if (low > 0f || high < 0f) continue } else { from = maxOf(from, minOf(low / dy, high / dy)); to = minOf(to, maxOf(low / dy, high / dy)) }
        if (from >= to) continue
        val x = h.x - l.at.x; val z = h.z - l.at.z; val ex = eye.x - h.x; val ez = eye.z - h.z
        val out = (x * l.out.x + z * l.out.z) / d; val side = (x * l.out.z - z * l.out.x) / w; val outBy = (ex * l.out.x + ez * l.out.z) / d; val sideBy = (ex * l.out.z - ez * l.out.x) / w
        for (k in 0..PARTS) { val t = from + (to - from) * k / PARTS; val o = out + outBy * t; val s = side + sideBy * t; if (if (o < 0f) abs(s) < 1f && o * d > -BACK else o * o * o * o + s * s * s * s < 1f) { if (l.key != r.first && l.key != r.second) return Veil.Other; rim = true; break } }
    }
    return if (rim) Veil.Rim else Veil.None
}
/**
 * The maker's quicker look, for a point by its numbers and only for the ledges from number [first] on: at three depths of a slab, which a level look
 * may slip between ([buried] asks again). It is asked for thousands of points, so it makes nothing. The first ledge is the camp.
 */
internal fun List<LedgeSpec>.over(r: Pair<String, String>, hx: Float, hy: Float, hz: Float, eye: P3, tu: Tuning, first: Int = 0): Veil {
    var rim = false
    for (i in first until size) {
        val l = this[i]; val wide = if (l.ground == Ground.Ice) 1.3f else 1.2f; val w = (if (i == 0) tu.campW else tu.rimW) * wide; val d = (if (i == 0) tu.campD else tu.rimD) * wide
        for (k in SLAB.indices) {
            val t = (l.at.y - SLAB[k] - hy) / (eye.y - hy); if (t <= 0.01f || t >= 1f) continue
            val x = hx + (eye.x - hx) * t - l.at.x; val z = hz + (eye.z - hz) * t - l.at.z
            val out = (x * l.out.x + z * l.out.z) / d; val side = (x * l.out.z - z * l.out.x) / w
            if (out * out * out * out + side * side * side * side < 1f) { if (l.key != r.first && l.key != r.second) return Veil.Other; rim = true }
        }
    }
    return if (rim) Veil.Rim else Veil.None
}
/** Rock at [q] is the rim a rope [r] is tied to only when one of its own ledges is the nearest: else it is the bracket of another ledge, that hangs before the rope. */
internal fun Level.owner(q: P3, r: Pair<String, String>): Veil { val k = ledges.minByOrNull { it.at.to(q) }!!.key; return if (k == r.first || k == r.second) Veil.Rim else Veil.Other }
/** How far behind its middle a ledge's top runs on into the wall, square, and what its snow may stand up, metres. */
private const val BACK = 0.080f; private const val UP = 0.002f
/** How thick a slab counts, metres, and in how many parts a look through it is taken. */
private const val DEEP = 0.020f; private const val PARTS = 12
/** How far under a ledge's top its slab is asked for, metres. Slabs count wider than the ledges are built: their rims are ragged. */
private val SLAB = floatArrayOf(0.002f, 0.010f, 0.018f)
/** The ropes of the ways of which the rock's shape hides more than [DIPPED] from a seated or a standing player, and by what share. */
internal fun buried(p: Page, tu: Tuning = Tuning(), b: Bounds = Bounds(), s: Shape = Shape(p.level), near: Float = INTO): Map<Pair<String, String>, Float> {
    val out = HashMap<Pair<String, String>, Float>()
    // Slabs first, they are cheap.
    for (e in b.eyes) for ((r, share) in covered(p, tu) { r, h -> p.level.over(r, h, e, tu).let { if (it == Veil.Other) it else s.veil(p.level, r, h, e, near, it) } }) if (share > DIPPED) out[r] = maxOf(out[r] ?: 0f, share)
    return out
}
/** The look must go this far into the shape to count as stopped, metres. */
private const val INTO = -0.001f
/** A head and a middle over the ledge's top, metres. */
private const val HEAD = 0.020f; private const val MIDDLE = 0.012f
