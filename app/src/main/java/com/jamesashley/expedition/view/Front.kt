package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.scene.smooth
import com.jamesashley.expedition.sim.Sky
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.terrain.RockMesh
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * The line between two skies on the mountain: light comes down from the summit, night and dusk climb up from the foot. The
 * pieces of rock it has more than half passed change to their other baking; of those it is crossing, the facets on the smaller side
 * are drawn again a hair above the rock in the other colours, and the line itself, a few centimetres wide, glows when it brings light.
 * Heights are over the foot, metres. [bands] and [tones]: each sky's, in the order of the bakings.
 */
internal class Front(private val m: RockMesh, private val bands: List<ByteArray>, private val tones: List<FloatArray>, private val stand: Stand) {
    private val c = cos(stand.yaw); private val s = sin(stand.yaw)
    private var low = 1e9f; private var high = -1e9f
    init { for (i in 0 until m.count * 3) { low = min(low, m.pos[i * 3 + 1]); high = max(high, m.pos[i * 3 + 1]) } }
    /** It is on its way (or stands still half way, at dusk). */
    var on = false; private set
    var to = 0; private set
    private var up = false; private var line = 0f; private var glow = 0f; /** Half its width, metres: a morning's is thinner, for its glow is cut in as well. */ private var half = HALF

    /** Puts the line [part] 0..1 of its way toward sky number [to]. */
    fun set(to: Int, sky: Sky, part: Float) {
        on = part < 1f; if (to != this.to) lost = 0; this.to = to; up = rises(sky); half = if (sky == Sky.Dawn) 0.64f * HALF else HALF; glow = if (sky == Sky.Dawn || sky == Sky.Noon) 1f else 0f
        val long = high - low + 2 * half; line = if (up) low - half + long * part else high + half - long * part
    }
    fun stop() { on = false }
    /** 1 where the new sky is already, 0 where the old one still is. */
    fun at(y: Float): Float = if (!on) 1f else smooth((if (up) line + half - y else y - line + half) / (2 * half))
    /** All between [lo] and [hi] has the new sky. */
    fun past(lo: Float, hi: Float) = !on || at(lo) >= 1f && at(hi) >= 1f
    fun ahead(lo: Float, hi: Float) = on && at(lo) <= 0f && at(hi) <= 0f

    /** Triangles that found no room in any frame of this change. */
    var lost = 0; private set
    private val poly = FloatArray(12 * 3); private val part = FloatArray(14 * 3)
    private var ex = 0f; private var ey = 0f; private var ez = 0f
    /** The eye, in the root's frame: what looks away from it is left out. */
    fun eye(x: Float, y: Float, z: Float) { val dx = x - stand.foot.x; val dz = z - stand.foot.z; ex = c * dx - s * dz; ey = y - stand.foot.y; ez = s * dx + c * dz }
    /** The part of [piece] that its baking has wrong: it came from sky [now], and [turned] shows the new one already. */
    fun draw(to: Slim, piece: Piece, now: Int, turned: Boolean) {
        val fine = if (turned) 1f else 0f; val all = piece.facets; var i = 0
        while (i < all.size) {
            val f = all[i]; var end = i + 1
            // What was one face before it was sawn ([Layers]) lies in the mesh as a fan: it is drawn as one again.
            while (end < all.size && end - i < 9 && fan(f, all[end - 1], all[end])) end++
            var n = 2; for (k in 0..5) poly[k] = m.pos[f * 9 + k]
            for (q in i until end) { for (k in 0..2) poly[n * 3 + k] = m.pos[all[q] * 9 + 6 + k]; n++ }
            i = end
            var same = true; for (k in 0 until n) if (at(poly[k * 3 + 1]) != fine) { same = false; break }
            if (same) continue
            // Splinters too small to see leave their room to others.
            var big = 0f; for (k in 1 until n) big = max(big, abs(poly[k * 3] - poly[0]) + abs(poly[k * 3 + 1] - poly[1]) + abs(poly[k * 3 + 2] - poly[2])); if (big < 0.005f) continue
            val nx = m.normal[f * 3]; val ny = m.normal[f * 3 + 1]; val nz = m.normal[f * 3 + 2]
            if ((ex - poly[0]) * nx + (ey - poly[1]) * ny + (ez - poly[2]) * nz <= 0f) continue
            for (k in 0 until n) { poly[k * 3] += nx * UP; poly[k * 3 + 1] += ny * UP; poly[k * 3 + 2] += nz * UP }
            val was = (m.paint[f] * 4 + bands[now][f]) * 3; val be = (m.paint[f] * 4 + bands[this.to][f]) * 3; val open = Tint.open(m.shade[f * 3])
            var lo = 9f; var hi = -9f; for (k in 0 until n) { lo = min(lo, poly[k * 3 + 1]); hi = max(hi, poly[k * 3 + 1]) }
            // A line of light is cut in at its own height, so that it stays level and equally bright.
            if (glow > 0f && lo < line - 0.002f && hi > line + 0.002f) { emit(to, part, half(n, true), now, was, be, open); emit(to, part, half(n, false), now, was, be, open) } else emit(to, poly, n, now, was, be, open)
        }
    }
    private fun fan(first: Int, last: Int, next: Int): Boolean {
        for (k in 0..2) if (m.pos[next * 9 + k] != m.pos[first * 9 + k] || m.pos[next * 9 + 3 + k] != m.pos[last * 9 + 6 + k] || m.normal[next * 3 + k] != m.normal[first * 3 + k]) return false
        return m.paint[next] == m.paint[first] && same(first, next)
    }
    private fun same(a: Int, b: Int): Boolean { for (i in bands.indices) if (bands[i][a] != bands[i][b]) return false; return true }
    /** What of [poly] is over or under the line, into [part]. */
    private fun half(n: Int, over: Boolean): Int {
        var c = 0
        for (k in 0 until n) {
            val a = k * 3; val b = (k + 1) % n * 3; val ya = poly[a + 1]; val yb = poly[b + 1]
            if (if (over) ya >= line else ya <= line) { for (q in 0..2) part[c * 3 + q] = poly[a + q]; c++ }
            if ((ya < line) != (yb < line) && ya != line && yb != line) { val u = (line - ya) / (yb - ya); for (q in 0..2) part[c * 3 + q] = poly[a + q] + (poly[b + q] - poly[a + q]) * u; c++ }
        }
        return c
    }
    private fun emit(to: Slim, p: FloatArray, n: Int, now: Int, w: Int, b: Int, open: Float) {
        var k = 1
        while (k < n - 1) {
            if (to.full) { lost++; return }
            put(to, 0, tones[now], w, tones[this.to], b, open, p, 0); put(to, 1, tones[now], w, tones[this.to], b, open, p, k); put(to, 2, tones[now], w, tones[this.to], b, open, p, k + 1); put(to, 3, tones[now], w, tones[this.to], b, open, p, min(k + 2, n - 1)); to.done(); k += 2
        }
    }
    private fun put(to: Slim, k: Int, was: FloatArray, w: Int, be: FloatArray, b: Int, open: Float, p: FloatArray, i: Int) {
        val x = p[i * 3]; val y = p[i * 3 + 1]; val z = p[i * 3 + 2]; val l = at(y); val g = 4f * l * (1f - l) * glow
        to.color((was[w] + (be[b] - was[w]) * l) * open + 0.55f * g, (was[w + 1] + (be[b + 1] - was[w + 1]) * l) * open + 0.24f * g, (was[w + 2] + (be[b + 2] - was[w + 2]) * l) * open + 0.03f * g)
        to.point(k, stand.foot.x + c * x + s * z, stand.foot.y + y, stand.foot.z - s * x + c * z)
    }

    companion object {
        /** Half the line's width, and how far over the rock it is drawn, metres. */
        const val HALF = 0.03f; private const val UP = 0.0004f
        fun rises(sky: Sky) = sky == Sky.Night || sky == Sky.Dusk
    }
}
