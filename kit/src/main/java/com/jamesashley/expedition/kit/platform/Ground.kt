package com.jamesashley.expedition.kit.platform

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A flat stretch of real wall as seen from the place a [Ground] was made for: unit level normal ([nx], [nz]) toward the
 * player, [away] metres from the player to the wall's plane, and the stretch [u0]..[u1] along it, u = 0 being the point
 * right opposite and +u to the side ([nz], -[nx]).
 */
class Face(val nx: Float, val nz: Float, val away: Float, val u0: Float, val u1: Float) {
    val width get() = u1 - u0
}

/** One level surface: its height [y] and its outline [rim], x and z pairs in the root's frame, a simple polygon open at the end. */
class Top(val y: Float, val rim: FloatArray)

/**
 * What of the real room lies within [R] metres of one place ([ex], [ey], [ez]: the player's eye), made to be asked where a
 * thing could stand: the level surfaces as a grid of heights (each triangle is drawn into it, so that a narrow top is not
 * missed as random samples miss it), what is solid as a grid of cells, and the flat walls. Pure, no SDK; making one takes
 * some tens of milliseconds, so do it off the main thread. The answers are look-ups.
 */
class Ground(tris: FloatArray, val ex: Float, val ey: Float, val ez: Float) {
    private val side = (2 * R / CELL).toInt()
    private val heights = FloatArray(side * side * LAYERS)
    private val layers = ByteArray(side * side)
    private val vs = (2 * R / VOX).toInt()
    private val vh = ((ABOVE + BELOW) / VOX).toInt()
    private val solid = BooleanArray(vs * vs * vh)
    /** The level planes the headset found, each with its own outline; empty when only the scan is known. */
    var tops: List<Top> = emptyList()
    /** Flat walls, the largest first. Looked for when somebody first asks, for that is a good part of the work: ask on the thread that makes the map. */
    val faces: List<Face> by lazy { walls().also { up = FloatArray(0) } }
    /** Square metres of level surface between 0.8 m under the eye and the eye, for the log. */
    val levelArea: Float

    // Points on upright surfaces, for finding the walls: place relative to the eye, normal toward it, the area each stands for.
    private var up = FloatArray(6 * 1024); private var ups = 0

    init {
        for (o in 0..tris.size - 9 step 9) triangle(tris, o)
        var c = 0
        for (i in 0 until side * side) for (k in 0 until layers[i]) if (heights[i * LAYERS + k] in ey - 0.8f..ey) { c++; break }
        levelArea = c * CELL * CELL
    }

    private fun triangle(t: FloatArray, o: Int) {
        val ax = t[o]; val ay = t[o + 1]; val az = t[o + 2]; val bx = t[o + 3]; val by = t[o + 4]; val bz = t[o + 5]; val cx = t[o + 6]; val cy = t[o + 7]; val cz = t[o + 8]
        val x0 = min(ax, min(bx, cx)); val x1 = max(ax, max(bx, cx)); if (x1 < ex - R || x0 > ex + R) return
        val z0 = min(az, min(bz, cz)); val z1 = max(az, max(bz, cz)); if (z1 < ez - R || z0 > ez + R) return
        val y0 = min(ay, min(by, cy)); val y1 = max(ay, max(by, cy)); if (y1 < ey - BELOW || y0 > ey + ABOVE) return
        val ux = bx - ax; val uy = by - ay; val uz = bz - az; val wx = cx - ax; val wy = cy - ay; val wz = cz - az
        var nx = uy * wz - uz * wy; var ny = uz * wx - ux * wz; var nz = ux * wy - uy * wx
        val l = sqrt(nx * nx + ny * ny + nz * nz); if (!(l > 1e-9f)) return
        nx /= l; ny /= l; nz /= l
        if (abs(ny) > LEVEL) flat(ax, az, bx, bz, cx, cz, ax * nx + ay * ny + az * nz, nx, ny, nz, x0, x1, z0, z1, y0, y1)
        // Points over the whole triangle, no further apart than a cell of [solid].
        val long = sqrt(max(ux * ux + uy * uy + uz * uz, max(wx * wx + wy * wy + wz * wz, (cx - bx) * (cx - bx) + (cy - by) * (cy - by) + (cz - bz) * (cz - bz))))
        val s = ceil(long / STEP).toInt().coerceIn(1, 400)
        val each = l / 2 / ((s + 1) * (s + 2) / 2)
        val upright = abs(ny) < UPRIGHT
        for (i in 0..s) for (j in 0..s - i) {
            val p = i.toFloat() / s; val q = j.toFloat() / s
            val x = ax + ux * p + wx * q; val y = ay + uy * p + wy * q; val z = az + uz * p + wz * q
            val c = vox(x, y, z); if (c < 0) continue
            solid[c] = true
            if (upright && y > ey - WALL_LOW - 0.1f && y < ey + WALL_HIGH + 0.1f) {
                val h = sqrt(nx * nx + nz * nz); val away = nx * (ex - x) + nz * (ez - z); val k = if (away < 0f) -1f / h else 1f / h
                if (ups + 6 > up.size) up = up.copyOf(up.size * 2)
                up[ups] = x - ex; up[ups + 1] = y - ey; up[ups + 2] = z - ez; up[ups + 3] = nx * k; up[ups + 4] = nz * k; up[ups + 5] = each
                ups += 6
            }
        }
    }

    /** Draws a level triangle into the grid of heights: every cell whose middle it covers. */
    private fun flat(ax: Float, az: Float, bx: Float, bz: Float, cx: Float, cz: Float, d: Float, nx: Float, ny: Float, nz: Float,
                     x0: Float, x1: Float, z0: Float, z1: Float, y0: Float, y1: Float) {
        val area = (bx - ax) * (cz - az) - (bz - az) * (cx - ax); if (abs(area) < 1e-10f) return
        val i0 = ((x0 - ex + R) / CELL - 0.5f).toInt().coerceAtLeast(0); val i1 = ((x1 - ex + R) / CELL).toInt().coerceAtMost(side - 1)
        val j0 = ((z0 - ez + R) / CELL - 0.5f).toInt().coerceAtLeast(0); val j1 = ((z1 - ez + R) / CELL).toInt().coerceAtMost(side - 1)
        for (j in j0..j1) for (i in i0..i1) {
            val x = ex - R + (i + 0.5f) * CELL; val z = ez - R + (j + 0.5f) * CELL
            val a = ((bx - x) * (cz - z) - (bz - z) * (cx - x)) / area; val b = ((cx - x) * (az - z) - (cz - z) * (ax - x)) / area
            if (a < -EDGE || b < -EDGE || 1f - a - b < -EDGE) continue
            put(j * side + i, ((d - nx * x - nz * z) / ny).coerceIn(y0, y1))
        }
    }

    private fun put(cell: Int, y: Float) {
        val n = layers[cell].toInt(); val o = cell * LAYERS
        // Both faces of a board, or two scans of one table: one surface, its top.
        for (k in 0 until n) if (abs(heights[o + k] - y) < SAME) { if (y > heights[o + k]) heights[o + k] = y; return }
        if (n < LAYERS) { heights[o + n] = y; layers[cell] = (n + 1).toByte() }
    }

    private fun cell(x: Float, z: Float): Int {
        val i = ((x - ex + R) / CELL).toInt(); val j = ((z - ez + R) / CELL).toInt()
        return if (x < ex - R || z < ez - R || i >= side || j >= side) -1 else j * side + i
    }

    /** The level surface at ([x], [z]) nearest to height [y] and within [tol] of it, or NaN. */
    fun level(x: Float, z: Float, y: Float, tol: Float): Float {
        val c = cell(x, z); if (c < 0) return Float.NaN
        var best = Float.NaN; var near = tol
        for (k in 0 until layers[c]) { val h = heights[c * LAYERS + k]; val d = abs(h - y); if (d <= near) { near = d; best = h } }
        return best
    }

    /** Calls [f] with the height of every level surface at ([x], [z]). */
    inline fun eachLevel(x: Float, z: Float, f: (Float) -> Unit) { for (k in 0 until countAt(x, z)) f(heightAt(x, z, k)) }
    fun countAt(x: Float, z: Float): Int { val c = cell(x, z); return if (c < 0) 0 else layers[c].toInt() }
    fun heightAt(x: Float, z: Float, k: Int) = heights[cell(x, z) * LAYERS + k]

    /**
     * How much (0..1) of the rectangle [w] wide and [d] deep round ([x], [z]), turned by [yaw], has a level surface within
     * [tol] of [y]; the mean height found goes to [mean].
     */
    fun cover(x: Float, z: Float, y: Float, yaw: Float, w: Float, d: Float, mean: FloatArray? = null, tol: Float = TILT): Float {
        val c = cos(yaw); val s = sin(yaw)
        val nx = (w / 0.03f).toInt().coerceAtLeast(2); val nz = (d / 0.03f).toInt().coerceAtLeast(2)
        var n = 0; var sum = 0f
        for (j in 0..nz) for (i in 0..nx) {
            val a = (i.toFloat() / nx - 0.5f) * w; val b = (j.toFloat() / nz - 0.5f) * d
            val h = level(x + c * a + s * b, z - s * a + c * b, y, tol)
            if (!h.isNaN()) { n++; sum += h }
        }
        if (mean != null) mean[0] = if (n > 0) sum / n else y
        return n.toFloat() / ((nx + 1) * (nz + 1))
    }

    private fun vox(x: Float, y: Float, z: Float): Int {
        if (x < ex - R || y < ey - BELOW || z < ez - R) return -1
        val i = ((x - ex + R) / VOX).toInt(); val j = ((z - ez + R) / VOX).toInt(); val k = ((y - ey + BELOW) / VOX).toInt()
        return if (i >= vs || j >= vs || k >= vh) -1 else (k * vs + j) * vs + i
    }

    /** Whether something real is in the 6 cm cell at this point. */
    fun solidAt(x: Float, y: Float, z: Float): Boolean { val c = vox(x, y, z); return c >= 0 && solid[c] }

    /** How much (0..1) of a box has something real in it: [x0]..[x1] to the right, [y0]..[y1] up, [z0]..[z1] toward the front of a thing at ([x], [y], [z]) turned by [yaw]. */
    fun filled(x: Float, y: Float, z: Float, yaw: Float, x0: Float, x1: Float, y0: Float, y1: Float, z0: Float, z1: Float): Float {
        val c = cos(yaw); val s = sin(yaw); var n = 0; var all = 0
        val nx = steps(x1 - x0); val ny = steps(y1 - y0); val nz = steps(z1 - z0)
        for (k in 0..ny) for (j in 0..nz) for (i in 0..nx) {
            val a = x0 + (x1 - x0) * i / nx; val b = z0 + (z1 - z0) * j / nz; all++
            if (solidAt(x + c * a + s * b, y + y0 + (y1 - y0) * k / ny, z - s * a + c * b)) n++
        }
        return n.toFloat() / all
    }
    /** No wider than a cell, or a thin board slips through between two looks. */
    private fun steps(d: Float) = ceil(d / VOX).toInt().coerceAtLeast(1)

    /**
     * The flat walls: the direction and distance most of the upright area shares, then where along that plane it is
     * solid from [WALL_LOW] under the eye to [WALL_HIGH] over it; its points are taken out and the next one is looked for.
     */
    private fun walls(): List<Face> {
        val out = ArrayList<Face>(); val used = BooleanArray(ups / 6)
        val turns = 72; val outs = (R / OFF).toInt() + 1; val votes = FloatArray(turns * outs)
        val nu = (2 * R / COL).toInt(); val nv = 8
        for (round in 0 until 12) {
            votes.fill(0f)
            for (i in used.indices) {
                if (used[i]) continue
                val o = i * 6; val s = -(up[o] * up[o + 3] + up[o + 2] * up[o + 4]); if (s >= R) continue
                val a = ((atan2(up[o + 3], up[o + 4]) / (2 * PI).toFloat() + 1f) * turns).toInt() % turns
                votes[(s / OFF).toInt().coerceAtLeast(0) * turns + a] += up[o + 5]
            }
            // The best with its neighbours: a wall may lie across two boxes.
            var best = -1; var most = 0f
            for (d in 0 until outs) for (a in 0 until turns) {
                var v = 0f
                for (dd in -1..1) if (d + dd in 0 until outs) for (da in -1..1) v += votes[(d + dd) * turns + (a + da + turns) % turns]
                if (v > most) { most = v; best = d * turns + a }
            }
            if (best < 0 || most < LEAST) break
            var nx = sin((best % turns + 0.5f) / turns * 2 * PI.toFloat()); var nz = cos((best % turns + 0.5f) / turns * 2 * PI.toFloat()); var s = (best / turns + 0.5f) * OFF
            for (pass in 0..2) {
                val tol = if (pass == 0) 1.6f * OFF else THICK; val like = if (pass == 0) 0.98f else 0.96f
                var w = 0f; var sx = 0f; var sz = 0f; var sd = 0f
                for (i in used.indices) {
                    val o = i * 6; if (used[i] || up[o + 3] * nx + up[o + 4] * nz < like) continue
                    val d = -(up[o] * nx + up[o + 2] * nz); if (abs(d - s) > tol) continue
                    val a = up[o + 5]; w += a; sx += up[o + 3] * a; sz += up[o + 4] * a; sd += d * a
                }
                if (w <= 0f) break
                val l = sqrt(sx * sx + sz * sz); nx = sx / l; nz = sz / l; s = sd / w
            }
            val seen = BooleanArray(nu * nv); var taken = 0
            for (i in used.indices) {
                val o = i * 6; if (used[i]) continue
                val d = -(up[o] * nx + up[o + 2] * nz); if (abs(d - s) > THICK || up[o + 3] * nx + up[o + 4] * nz < 0.9f) continue
                used[i] = true; taken++
                val u = ((up[o] * nz - up[o + 2] * nx + R) / COL).toInt(); val v = ((up[o + 1] + WALL_LOW) / (WALL_LOW + WALL_HIGH) * nv).toInt()
                if (u in 0 until nu && up[o + 1] >= -WALL_LOW && v in 0 until nv) seen[v * nu + u] = true
            }
            if (taken == 0) break
            var from = -1; var gap = 0
            for (u in 0..nu) {
                var n = 0; if (u < nu) for (v in 0 until nv) if (seen[v * nu + u]) n++
                if (n >= nv - 2) { if (from < 0) from = u; gap = 0 }
                else if (from >= 0 && (++gap > 1 || u == nu)) {
                    val to = u - gap + 1
                    if ((to - from) * COL >= NARROW) out += Face(nx, nz, s, from * COL - R, to * COL - R)
                    from = -1; gap = 0
                }
            }
        }
        return out.sortedByDescending { it.width }
    }

    companion object {
        /** How far round the place it looks, and how far under and over the eye. */
        const val R = 1.9f; const val BELOW = 1.3f; const val ABOVE = 0.5f
        /** The grid of heights: its cells, the surfaces one above the other in each, what counts as one surface. */
        const val CELL = 0.03f; const val LAYERS = 6; const val SAME = 0.04f
        /** Cosine to straight up from which a triangle is level (30 degrees), and under which it is upright. */
        const val LEVEL = 0.866f; const val UPRIGHT = 0.26f
        /** How uneven a level surface may be to count as one, metres each way. */
        const val TILT = 0.03f
        /** Cells of what is solid, and how close the points are that fill them. */
        const val VOX = 0.06f; private const val STEP = 0.045f; private const val EDGE = 1e-3f
        /** The band of wall a mountain needs, under and over the eye. */
        const val WALL_LOW = 0.5f; const val WALL_HIGH = 0.1f
        private const val OFF = 0.05f; private const val THICK = 0.05f; private const val COL = 0.08f; private const val LEAST = 0.12f; private const val NARROW = 0.5f
    }
}
