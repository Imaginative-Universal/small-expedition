package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Shape

/**
 * How deep each of the page's ropes dips into the mountain's rock, metres, negative where it hangs clear. It asks the rock's
 * shape before it is made into facets: a few milliseconds instead of most of a second, and a few millimetres off the
 * Massif's answer, so ask for some to spare.
 */
internal fun dips(p: Page, tu: Tuning = Tuning(), ropes: Set<Pair<String, String>> = p.ropes): Map<Pair<String, String>, Float> {
    val s = Shape(p.level); val out = LinkedHashMap<Pair<String, String>, Float>(); val f = FloatArray(3)
    for (r in ropes) {
        val c = p.level.rope(r.first, r.second, tu); val a = c.at(0f); val b = c.at(1f); val n = (c.span / 0.015f).toInt().coerceIn(8, 60); var worst = -1f
        for (i in 1 until n) {
            c.point(i / n.toFloat(), f); val q = P3(f[0], f[1], f[2]); if (q.to(a) < tu.rimRock || q.to(b) < tu.rimRock) continue
            val far = s.focus(q.x, q.y, q.z, 0.03f); worst = maxOf(worst, -(if (far != 0f) far else s.at(q.x, q.y, q.z)))
        }
        out[r] = worst
    }
    return out
}

/** Points of whoever stands on [ledge], in the middle and a step to each side: first the three heads, then the three middles. */
internal fun Level.heads(ledge: String): List<P3> {
    val l = ledge(ledge); val side = P3(l.out.z, 0f, -l.out.x)
    return listOf(HEAD, MIDDLE).flatMap { h -> listOf(-0.035f, 0f, 0.035f).map { l.at + side * it + P3(0f, h, 0f) } }
}
/** Whether they are seen, when [free] says which of [heads] are: two heads of three, and one of the middles (as film/Judge.kt asks). */
internal fun Level.seen(ledge: String, free: (P3) -> Boolean): Boolean { val h = heads(ledge); return h.take(3).count(free) >= 2 && h.drop(3).any(free) }
/** The ledges of the ways, or those [of] them, that the rock's shape hides from [eye]. The shape is a few millimetres off the Massif: the tests ask that. */
internal fun hidden(p: Page, eye: P3 = Bounds().eye, of: List<String> = (listOf(p.level.camp.key) + p.level.legs.flatMap { it.way }).distinct()): List<String> {
    val s = Shape(p.level); return of.filter { !p.level.seen(it) { h -> s.free(h, eye) } }
}
/** Whether nothing of the rock's shape is between [h] and [eye]. */
private fun Shape.free(h: P3, eye: P3): Boolean {
    val d = eye.to(h); val u = (eye - h).unit(); var t = 0.004f
    while (t < d - 0.2f) { val q = h + u * t; val far = focus(q.x, q.y, q.z, 0.03f); val g = if (far != 0f) far else at(q.x, q.y, q.z); if (g < -0.001f) return false; t += maxOf(g * 0.7f, 0.004f) }
    return true
}
/** What of the ledges' slabs is between [h], on the rope [r], and [eye]: the shape knows nothing of ice, which is laid on it. */
internal fun Level.over(r: Pair<String, String>, h: P3, eye: P3, tu: Tuning, of: List<LedgeSpec> = ledges): Veil {
    var rim = false
    for (l in of) {
        val wide = if (l.ground == Ground.Ice) 1.3f else 1.2f; val w = (if (l === camp) tu.campW else tu.rimW) * wide; val d = (if (l === camp) tu.campD else tu.rimD) * wide
        for (deep in SLAB) {
            val t = (l.at.y - deep - h.y) / (eye.y - h.y); if (t <= 0.01f || t >= 1f) continue
            val x = h.x + (eye.x - h.x) * t - l.at.x; val z = h.z + (eye.z - h.z) * t - l.at.z
            val out = (x * l.out.x + z * l.out.z) / d; val side = (x * l.out.z - z * l.out.x) / w
            if (out * out * out * out + side * side * side * side < 1f) { if (l.key != r.first && l.key != r.second) return Veil.Other; rim = true }
        }
    }
    return if (rim) Veil.Rim else Veil.None
}
/** How far under a ledge's top its slab is asked for, metres. Slabs count wider than the ledges are built: their rims are ragged. */
private val SLAB = floatArrayOf(0.002f, 0.010f, 0.018f)
/** The ropes of the ways of which the rock's shape hides more than [DIPPED] from a seated or a standing player, and by what share. */
internal fun buried(p: Page, tu: Tuning = Tuning(), b: Bounds = Bounds()): Map<Pair<String, String>, Float> {
    val s = Shape(p.level); val out = HashMap<Pair<String, String>, Float>()
    // Slabs first, they are cheap.
    for (e in b.eyes) for ((r, share) in covered(p, tu) { r, h -> p.level.over(r, h, e, tu).let { if (it == Veil.None && !s.free(h, e)) Veil.Rim else it } }) if (share > DIPPED) out[r] = maxOf(out[r] ?: 0f, share)
    return out
}
/** A head and a middle over the ledge's top, metres. */
private const val HEAD = 0.020f; private const val MIDDLE = 0.012f
