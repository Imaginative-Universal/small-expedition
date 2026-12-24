package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.scene.Dyn
import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.terrain.RockMesh
import com.pico.spatial.core.math.Vector3
import kotlin.math.max
import kotlin.math.min

/**
 * A mountain's rock sawn into level layers, [mesh], so that it can rise out of the ground whole: a layer shows only what of
 * it is over the ground, and nothing is ever seen under it. [pieces] are of the new mesh; [from] tells which facet of the old one each is a
 * part of. Pure; heavy enough for a thread of its own.
 */
internal class Layers private constructor(val mesh: RockMesh, val pieces: List<Piece>, val from: IntArray) {
    /** Bands of the old mesh for the new one. */
    fun of(band: ByteArray) = ByteArray(from.size) { band[from[it]] }

    companion object {
        fun saw(m: RockMesh, level: Level, over: IntRange = IntRange.EMPTY): Layers {
            val own = Cutter.cut(m, level, over); val whole = BooleanArray(m.count); for (p in own) if (!p.layer) for (f in p.facets) whole[f] = true
            var pos = FloatArray(m.count * 18); var n = 0; var from = IntArray(m.count * 2)
            fun add(f: Int, a: FloatArray, i: Int, j: Int, k: Int) {
                if (n == from.size) { pos = pos.copyOf(n * 18); from = from.copyOf(n * 2) }
                for ((c, q) in intArrayOf(i, j, k).withIndex()) for (d in 0..2) pos[n * 9 + c * 3 + d] = a[q * 3 + d]
                from[n++] = f
            }
            val place = IntArray(m.count); val bed = ArrayList<Int>(); val corner = FloatArray(9); val poly = FloatArray(8 * 3); var rock = 0
            for (f in 0 until m.count) {
                if (f == m.rock) rock = n
                m.pos.copyInto(corner, 0, f * 9, f * 9 + 9); place[f] = n
                if (whole[f]) { add(f, corner, 0, 1, 2); bed += -1; continue }
                val lo = Cutter.layer(min(corner[1], min(corner[4], corner[7]))); val hi = Cutter.layer(max(corner[1], max(corner[4], corner[7])))
                for (l in lo..hi) {
                    val c = clip(corner, if (l <= 0) -9f else l * Cutter.THICK, (l + 1) * Cutter.THICK, poly)
                    for (k in 1 until c - 1) { add(f, poly, 0, k, k + 1); bed += l }
                }
            }
            if (m.rock >= m.count) rock = n
            val at = from.copyOf(n)
            val mesh = RockMesh(pos.copyOf(n * 9), FloatArray(n * 3) { m.normal[at[it / 3] * 3 + it % 3] }, ByteArray(n) { m.paint[at[it]] }, ByteArray(n) { m.band[at[it]] }, FloatArray(n * 3) { m.shade[at[it / 3] * 3 + it % 3] }, rock)
            val kept = own.filter { !it.layer }.map { p -> p.moved(mesh, IntArray(p.facets.size) { place[p.facets[it]] }) }
            val all = kept + Cutter.beds(mesh, (0 until n).filter { bed[it] >= 0 }) { bed[it] }
            return Layers(mesh, Cutter.topped(all), at)
        }

        /** The part of the triangle [t] between two heights, into [to]; how many corners it has. Both facets at an edge get the very same point. */
        private fun clip(t: FloatArray, lo: Float, hi: Float, to: FloatArray): Int {
            var n = 0
            fun put(x: Float, y: Float, z: Float) { if (n > 0 && to[n * 3 - 3] == x && to[n * 3 - 2] == y && to[n * 3 - 1] == z) return; to[n * 3] = x; to[n * 3 + 1] = y; to[n * 3 + 2] = z; n++ }
            fun cross(a: Int, b: Int, y: Float) {
                // Always from the lower end.
                val i = if (t[a + 1] < t[b + 1]) a else b; val j = if (i == a) b else a; val k = (y - t[i + 1]) / (t[j + 1] - t[i + 1]); put(t[i] + (t[j] - t[i]) * k, y, t[i + 2] + (t[j + 2] - t[i + 2]) * k)
            }
            for (e in 0..2) {
                val a = e * 3; val b = (e + 1) % 3 * 3; val ya = t[a + 1]; val yb = t[b + 1]
                if (ya in lo..hi) put(t[a], ya, t[a + 2])
                if (yb > ya) { if (ya < lo && yb > lo) cross(a, b, lo); if (ya < hi && yb > hi) cross(a, b, hi) } else if (yb < ya) { if (ya > hi && yb < hi) cross(a, b, hi); if (ya > lo && yb < lo) cross(a, b, lo) }
            }
            if (n > 1 && to[0] == to[n * 3 - 3] && to[1] == to[n * 3 - 2] && to[2] == to[n * 3 - 1]) n--
            return n
        }
    }
}

/** Like the kit's Solids, with a [floor]: what lies under that height is cut off, so that nothing shows below a table while the mountain sinks. */
internal class Floored(cap: Int, centre: Vector3, half: Vector3, name: String) : Dyn(cap, 1, centre, half, name) {
    var floor = NONE
    /** What reaches over this height is left out. */
    var ceil = -NONE
    val pen = Pen(::add)
    var lost = 0; private set
    /** Bytes the last [send] gave to the SDK. */
    var sent = 0; private set
    private val past = IntArray(4); private var at = 0; private var first = 4
    fun send(): Boolean {
        var used = n; for (h in past) used = max(used, h); val bytes = (if (used > 0 && first > 0) cap else used) * 176
        val ok = end(); sent = if (ok) bytes else 0
        if (ok && used > 0) { past[at] = n; at = (at + 1) and 3; if (first > 0) first-- }
        return ok
    }
    private fun add(p: FloatArray, c: FloatArray) {
        if (p[1] <= floor && p[4] <= floor && p[7] <= floor && p[10] <= floor) return
        if (p[1] > ceil || p[4] > ceil || p[7] > ceil || p[10] > ceil) return
        if (n >= cap) { lost++; return }
        for (k in 0..3) { val i = k * 3; color(c[i], c[i + 1], c[i + 2]); put(n * 4 + k, p[i], max(p[i + 1], floor), p[i + 2]) }
        n++
    }
    companion object { const val NONE = -1e6f }
}
