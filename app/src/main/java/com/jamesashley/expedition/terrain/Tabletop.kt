package com.jamesashley.expedition.terrain

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * The real surface a mountain stands on, in the mountain's frame (its foot at 0, 0, 0, x to its right, z toward the player):
 * [outline] is a simple polygon of x and z pairs at the height of the foot, either way round, open at the end. [below]: how
 * high what lies under the edge is, negative, or null when unknown: nothing hangs lower than that.
 */
class Tabletop(outline: FloatArray, val below: Float? = null) {
    /** Tidied, and turned so that the inside lies to the left of each side, seen with z up the page. */
    internal val rim: FloatArray = tidy(outline).let { if (area(it) < 0f) turned(it) else it }
    init { require(rim.size >= 6) { "an outline needs three corners" } }

    /** Metres beyond the edge, negative on the surface. */
    fun beyond(x: Float, z: Float): Float {
        var best = 1e9f; var inside = false; val n = rim.size / 2; var j = n - 1
        for (i in 0 until n) {
            val ax = rim[j * 2]; val az = rim[j * 2 + 1]; val bx = rim[i * 2]; val bz = rim[i * 2 + 1]
            val ux = bx - ax; val uz = bz - az; val t = (((x - ax) * ux + (z - az) * uz) / (ux * ux + uz * uz + 1e-12f)).coerceIn(0f, 1f)
            best = min(best, hypot(x - ax - ux * t, z - az - uz * t))
            if ((az > z) != (bz > z) && x < (bx - ax) * (z - az) / (bz - az) + ax) inside = !inside
            j = i
        }
        return if (inside) -best else best
    }

    companion object {
        private fun area(p: FloatArray): Float { var a = 0f; val n = p.size / 2; for (i in 0 until n) { val j = (i + 1) % n; a += p[i * 2] * p[j * 2 + 1] - p[j * 2] * p[i * 2 + 1] }; return a / 2 }
        private fun turned(p: FloatArray): FloatArray { val n = p.size / 2; return FloatArray(p.size) { p[(n - 1 - it / 2) * 2 + it % 2] } }
        /** Without corners that are none: closer than 4 mm to the line between their neighbours. */
        private fun tidy(p: FloatArray): FloatArray {
            val all = ArrayList<Int>(); for (i in 0 until p.size / 2) all += i
            var i = 0; var kept = 0
            while (all.size > 3 && kept < all.size) {
                val n = all.size; val a = all[(i + n - 1) % n]; val b = all[i % n]; val c = all[(i + 1) % n]
                val ux = p[c * 2] - p[a * 2]; val uz = p[c * 2 + 1] - p[a * 2 + 1]; val l = hypot(ux, uz)
                val off = if (l < 1e-5f) 0f else abs((p[b * 2] - p[a * 2]) * uz - (p[b * 2 + 1] - p[a * 2 + 1]) * ux) / l
                if (off < 0.004f) { all.removeAt(i % n); kept = 0; i = if (n > 1) i % (n - 1) else 0 } else { kept++; i = (i + 1) % n }
            }
            return FloatArray(all.size * 2) { p[all[it / 2] * 2 + it % 2] }
        }

        /**
         * The outline of a surface known only by asking: [holds] says whether it is there at x, z of the mountain's frame. Looks
         * [reach] far to each side in steps of [step] and takes the stretch that holds the middle of the foot (or lies nearest to it);
         * null when there is none. What runs on past [reach] ends there, out of the foot's sight.
         */
        fun trace(below: Float? = null, reach: Float = 0.75f, step: Float = 0.03f, holds: (Float, Float) -> Boolean): Tabletop? {
            val n = (2 * reach / step).toInt() + 1; val on = BooleanArray(n * n)
            for (j in 1 until n - 1) for (i in 1 until n - 1) on[j * n + i] = holds(-reach + i * step, -reach + j * step)
            // One lost sample is a hole in the scan, not in the table.
            for (j in 1 until n - 1) for (i in 1 until n - 1) { val o = j * n + i; if (!on[o] && listOf(o - 1, o + 1, o - n, o + n).count { on[it] } >= 3) on[o] = true }
            var s = -1; var far = 1e9f; for (o in on.indices) if (on[o]) { val d = hypot((o % n) * step - reach, (o / n) * step - reach); if (d < far) { far = d; s = o } }
            if (s < 0) return null
            val mine = BooleanArray(n * n); val stack = IntArray(n * n); var top = 0; stack[top++] = s; mine[s] = true
            while (top > 0) { val o = stack[--top]; for (q in intArrayOf(o - 1, o + 1, o - n, o + n)) if (on[q] && !mine[q]) { mine[q] = true; stack[top++] = q } }
            // Round its outer rim along the sides of its cells, the inside to the left.
            var c = mine.indexOfFirst { it }; var x = c % n; var y = c / n; val x0 = x; val y0 = y; var dx = 1; var dy = 0; val out = ArrayList<Float>()
            fun at(i: Int, j: Int) = i in 0 until n && j in 0 until n && mine[j * n + i]
            do {
                out += -reach + (x - 0.5f) * step; out += -reach + (y - 0.5f) * step
                x += dx; y += dy
                // The cells ahead to the left and to the right of the way.
                val lx = if (dx == 1) x else if (dx == -1) x - 1 else if (dy == 1) x - 1 else x; val ly = if (dx == 1) y else if (dx == -1) y - 1 else if (dy == 1) y else y - 1
                val rx = lx + dy; val ry = ly - dx
                if (!at(lx, ly)) { val t = dx; dx = -dy; dy = t } else if (at(rx, ry)) { val t = dx; dx = dy; dy = -t }
            } while ((x != x0 || y != y0) && out.size < 8 * n * n)
            // The steps of the cells go: a corner stays only when it is one of the surface.
            val p = simple(out.toFloatArray(), step * 1.05f); return if (p.size >= 6 && abs(area(p)) > 0.01f) Tabletop(p, below) else null
        }
        private fun simple(p: FloatArray, tol: Float): FloatArray {
            val n = p.size / 2; if (n < 4) return p
            val keep = BooleanArray(n); var a = 0; for (i in 0 until n) if (p[i * 2] + p[i * 2 + 1] < p[a * 2] + p[a * 2 + 1]) a = i
            var b = a; var far = -1f; for (i in 0 until n) { val d = hypot(p[i * 2] - p[a * 2], p[i * 2 + 1] - p[a * 2 + 1]); if (d > far) { far = d; b = i } }
            keep[a] = true; keep[b] = true
            fun cut(i: Int, j: Int) { // i to j, going up and round
                val m = (j - i + n) % n; if (m < 2) return
                val ax = p[i * 2]; val az = p[i * 2 + 1]; val ux = p[j * 2] - ax; val uz = p[j * 2 + 1] - az; val l = max(sqrt(ux * ux + uz * uz), 1e-6f); var w = -1; var most = tol
                for (k in 1 until m) { val q = (i + k) % n; val d = abs((p[q * 2] - ax) * uz - (p[q * 2 + 1] - az) * ux) / l; if (d > most) { most = d; w = q } }
                if (w >= 0) { keep[w] = true; cut(i, w); cut(w, j) }
            }
            cut(a, b); cut(b, a)
            val all = (0 until n).filter { keep[it] }; return FloatArray(all.size * 2) { p[all[it / 2] * 2 + it % 2] }
        }
    }
}
