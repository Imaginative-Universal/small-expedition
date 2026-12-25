package com.jamesashley.expedition.figure

import kotlin.math.sqrt

/**
 * A plainer copy of a figure's flesh for a climber farther off: without the pieces too small to see from there (buttons,
 * straps, buckles). Tried and dropped: leaving out faces hidden inside other solids; every face shows at least a corner.
 */
internal object Lighter {
    fun far(all: List<Flesh>, least: Float): List<Flesh> = all.map { f -> val s = sizes(f); keep(f) { s[it] >= least } }.filter { it.faces > 0 }

    /** For each face how big the piece is that it belongs to: faces that share corners are one piece. */
    private fun sizes(f: Flesh): FloatArray {
        val up = IntArray(f.pts.size / 3) { it }
        fun top(i: Int): Int { var a = i; while (up[a] != a) a = up[a]; return a }
        for (i in 0 until f.faces) for (k in 1..3) up[top(f.idx[i * 4 + k])] = top(f.idx[i * 4])
        val lo = FloatArray(f.pts.size) { 1e9f }; val hi = FloatArray(f.pts.size) { -1e9f }
        for (v in up.indices) { val t = top(v) * 3; for (q in 0..2) { lo[t + q] = minOf(lo[t + q], f.pts[v * 3 + q]); hi[t + q] = maxOf(hi[t + q], f.pts[v * 3 + q]) } }
        return FloatArray(f.faces) { val t = top(f.idx[it * 4]) * 3; var s = 0f; for (q in 0..2) s += (hi[t + q] - lo[t + q]) * (hi[t + q] - lo[t + q]); sqrt(s) }
    }

    private fun keep(f: Flesh, which: (Int) -> Boolean): Flesh {
        val k = (0 until f.faces).filter(which)
        return Flesh(f.bone, f.name, f.pts, IntArray(k.size * 4) { f.idx[k[it / 4] * 4 + it % 4] }, FloatArray(k.size * 4) { f.plane[k[it / 4] * 4 + it % 4] }, FloatArray(k.size * 3) { f.rgb[k[it / 3] * 3 + it % 3] }, BooleanArray(k.size) { f.shines[k[it]] }, f.least, f.skin)
    }
}
