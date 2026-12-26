package com.jamesashley.expedition.view

import com.jamesashley.expedition.terrain.RockMesh
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * The lip of the snow that lies round the foot on a table: without one its edge is cut like paper laid on the cloth. A narrow slope outside the
 * snow's outline as seen from above, for the snow's own shade tone, as every ledge has its lip. Found on a grid, so that it follows every tongue.
 * Knows no SDK; for another thread. The mountain's frame, metres.
 */
internal object Hem {
    private const val CELL = 0.009f; private const val W = 156; private const val H = 122
    /** How wide the lip is, and how high it begins: under the snow's own edge. */
    const val WIDE = 0.004f; private const val HIGH = 0.0008f; /** How far it reaches in under the snow, for the corners the grid rounds off. */ private const val IN = 0.006f

    /** How much of each cell round (x, z) the snow of [pieces] covers, softened, [W] by [H]; [hang]: the snow over the table's edge instead. */
    fun cover(m: RockMesh, pieces: List<Piece>, hang: Boolean) = cover(m, pieces) { it.ground && it.hang == hang }
    private fun cover(m: RockMesh, pieces: List<Piece>, which: (Piece) -> Boolean): FloatArray {
        var a = FloatArray(W * H)
        for (p in pieces) if (which(p)) for (f in p.facets) {
            val o = f * 9; val ax = gx(m.pos[o]); val az = gz(m.pos[o + 2]); val bx = gx(m.pos[o + 3]); val bz = gz(m.pos[o + 5]); val cx = gx(m.pos[o + 6]); val cz = gz(m.pos[o + 8])
            val d = (bx - ax) * (cz - az) - (bz - az) * (cx - ax); if (d > -1e-4f && d < 1e-4f) continue
            for (j in max(0, min(az, min(bz, cz)).toInt())..min(H - 1, max(az, max(bz, cz)).toInt() + 1)) for (i in max(0, min(ax, min(bx, cx)).toInt())..min(W - 1, max(ax, max(bx, cx)).toInt() + 1)) {
                val u = ((i - ax) * (cz - az) - (j - az) * (cx - ax)) / d; val v = ((bx - ax) * (j - az) - (bz - az) * (i - ax)) / d
                if (u >= -0.01f && v >= -0.01f && u + v <= 1.01f) a[j * W + i] = 1f
            }
        }
        // A little softer, so that the outline runs between the cells and not round them.
        val b = FloatArray(W * H); for (j in 1 until H - 1) for (i in 1 until W - 1) { var s = 0f; for (y in -1..1) for (x in -1..1) s += a[(j + y) * W + i + x] * (2 - x * x) * (2 - y * y); b[j * W + i] = s / 16f }
        return b
    }
    /** The same of all that stands or lies round the foot: snow on the table and over its edge, and the lowest rock. */
    fun reach(m: RockMesh, pieces: List<Piece>) = cover(m, pieces) { it.ground || it.layer && it.order == 0 }
    private fun gx(x: Float) = x / CELL + W / 2f
    private fun gz(z: Float) = z / CELL + H / 2f
    private fun x(i: Float) = (i - W / 2f) * CELL
    private fun z(j: Float) = (j - H / 2f) * CELL
    /** The cover of the place ([px], [pz]), 0..1. */
    fun at(a: FloatArray, px: Float, pz: Float): Float {
        val u = gx(px); val v = gz(pz); val i = u.toInt(); val j = v.toInt(); if (u < 0f || v < 0f || i >= W - 1 || j >= H - 1) return 0f; val p = u - i; val q = v - j; val o = j * W + i
        return (a[o] * (1 - p) + a[o + 1] * p) * (1 - q) + (a[o + W] * (1 - p) + a[o + W + 1] * p) * q
    }

    /** How far what stands on the table reaches from (0, [cz]) in [n] directions, from +x toward +z, metres; 0 where it goes on over the table's edge. */
    fun outline(m: RockMesh, pieces: List<Piece>, n: Int, cz: Float): FloatArray {
        val a = cover(m, pieces) { it.ground && !it.hang || it.layer && it.order == 0 }; val over = if (pieces.any { it.hang }) cover(m, pieces, true) else null
        return FloatArray(n) { i -> val c = kotlin.math.cos(6.2831855f * i / n); val s = kotlin.math.sin(6.2831855f * i / n); var r = 0.75f; while (r > 0f && at(a, c * r, cz + s * r) < HALF) r -= 0.004f
            if (over != null && (at(over, c * (r + 0.012f), cz + s * (r + 0.012f)) > 0f || at(over, c * r, cz + s * r) > 0f)) 0f else r }
    }

    /**
     * How far the sheet lies that the rock comes up through, in as many directions as [outline]: as far as the foot, with its bays filled. Where the foot goes on over the
     * edge of the [table] it ends with the foot or the edge, whichever comes first: the table alone ran on to 75 cm along its edge, a white spike far beside the mountain.
     */
    fun drift(m: RockMesh, pieces: List<Piece>, outline: FloatArray, cz: Float, table: com.jamesashley.expedition.terrain.Tabletop?): FloatArray {
        val n = outline.size; val a = if (outline.all { it > 0f }) null else reach(m, pieces)
        fun x(i: Int, q: Float) = kotlin.math.cos(6.2831855f * i / n) * q
        fun z(i: Int, q: Float) = cz + kotlin.math.sin(6.2831855f * i / n) * q
        val r = FloatArray(n) { i -> if (a == null || outline[i] > 0f) outline[i] else { var q = 0.75f; while (q > 0.05f && at(a, x(i, q), z(i, q)) < HALF) q -= 0.004f; q } }
        return FloatArray(n) { i -> var s = 0f; for (d in -2..2) s += r[(i + d + n) % n]; var q = min(s / 5, r[i] * 1.05f)
            if (table != null) while (q > 0.05f && table.beyond(x(i, q), z(i, q)) >= 0f) q -= 0.004f; q }
    }

    /** The lip as quads of twelve floats. None where the snow goes on over the table's edge. */
    fun lip(m: RockMesh, pieces: List<Piece>): FloatArray {
        val a = cover(m, pieces, false); val over = if (pieces.any { it.hang }) cover(m, pieces, true) else null
        // Where rock stands on the table the snow ends against it: no lip there, it would show as a ring before the rock has risen.
        val rock = cover(m, pieces) { it.layer && it.order == 0 }
        val out = ArrayList<FloatArray>(); val e = FloatArray(8)
        for (j in 0 until H - 1) for (i in 0 until W - 1) {
            val o = j * W + i; val c = floatArrayOf(a[o], a[o + 1], a[o + W + 1], a[o + W]); var n = 0
            // Where the outline crosses this cell's four sides.
            for (k in 0..3) { val s = c[k]; val t = c[(k + 1) % 4]; if ((s >= HALF) == (t >= HALF) || n > 3) continue; val q = (HALF - s) / (t - s)
                when (k) { 0 -> { e[n * 2] = i + q; e[n * 2 + 1] = j.toFloat() }; 1 -> { e[n * 2] = i + 1f; e[n * 2 + 1] = j + q }; 2 -> { e[n * 2] = i + 1 - q; e[n * 2 + 1] = j + 1f }; else -> { e[n * 2] = i.toFloat(); e[n * 2 + 1] = j + 1 - q } }; n++ }
            if (n != 2) continue
            val ax = x(e[0]); val az = z(e[1]); val bx = x(e[2]); val bz = z(e[3])
            if (over != null && NEAR.any { at(over, ax + it[0], az + it[1]) > 0f }) continue
            val q = FloatArray(12); var ok = true
            for ((k, p) in arrayOf(floatArrayOf(ax, az), floatArrayOf(bx, bz)).withIndex()) {
                // Away from the snow, by the cover's own fall.
                val dx = at(a, p[0] - CELL, p[1]) - at(a, p[0] + CELL, p[1]); val dz = at(a, p[0], p[1] - CELL) - at(a, p[0], p[1] + CELL); val l = sqrt(dx * dx + dz * dz); if (l < 1e-4f) { ok = false; break }
                val i0 = if (k == 0) 0 else 9; val i1 = if (k == 0) 3 else 6
                q[i0] = p[0] - dx / l * IN; q[i0 + 1] = HIGH; q[i0 + 2] = p[1] - dz / l * IN; q[i1] = p[0] + dx / l * WIDE; q[i1 + 1] = 0.0002f; q[i1 + 2] = p[1] + dz / l * WIDE
            }
            if (ok && (at(rock, q[3], q[5]) < HALF || at(rock, q[6], q[8]) < HALF)) out += q
        }
        return FloatArray(out.size * 12) { out[it / 12][it % 12] }
    }
    private const val HALF = 0.5f; private val NEAR = arrayOf(floatArrayOf(0f, 0f), floatArrayOf(0.008f, 0f), floatArrayOf(-0.008f, 0f), floatArrayOf(0f, 0.008f), floatArrayOf(0f, -0.008f))
}
