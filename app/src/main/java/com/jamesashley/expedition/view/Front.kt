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
    private var up = false; private var line = 0f; private var glow = 0f

    /** Puts the line [part] 0..1 of its way toward sky number [to]. */
    fun set(to: Int, sky: Sky, part: Float) {
        on = part < 1f; if (to != this.to) lost = 0; this.to = to; up = rises(sky); glow = if (sky == Sky.Dawn || sky == Sky.Noon) 1f else 0f
        val long = high - low + 2 * HALF; line = if (up) low - HALF + long * part else high + HALF - long * part
    }
    fun stop() { on = false }
    /** 1 where the new sky is already, 0 where the old one still is. */
    fun at(y: Float): Float = if (!on) 1f else smooth((if (up) line + HALF - y else y - line + HALF) / (2 * HALF))
    /** All between [lo] and [hi] has the new sky. */
    fun past(lo: Float, hi: Float) = !on || at(lo) >= 1f && at(hi) >= 1f
    fun ahead(lo: Float, hi: Float) = on && at(lo) <= 0f && at(hi) <= 0f

    /** Triangles that found no room in any frame of this change. */
    var lost = 0; private set
    private val a = FloatArray(9)
    private var ex = 0f; private var ey = 0f; private var ez = 0f
    /** The eye, in the root's frame: what looks away from it is left out. */
    fun eye(x: Float, y: Float, z: Float) { val dx = x - stand.foot.x; val dz = z - stand.foot.z; ex = c * dx - s * dz; ey = y - stand.foot.y; ez = s * dx + c * dz }
    /** The part of [piece] that its baking has wrong: it came from sky [now], and [turned] shows the new one already. */
    fun draw(to: Patch, piece: Piece, now: Int, turned: Boolean) {
        val fine = if (turned) 1f else 0f
        for (f in piece.facets) {
            val o = f * 9; if (at(m.pos[o + 1]) == fine && at(m.pos[o + 4]) == fine && at(m.pos[o + 7]) == fine) continue
            val nx = m.normal[f * 3]; val ny = m.normal[f * 3 + 1]; val nz = m.normal[f * 3 + 2]
            if ((ex - m.pos[o]) * nx + (ey - m.pos[o + 1]) * ny + (ez - m.pos[o + 2]) * nz < -0.02f) continue
            for (k in 0..8) a[k] = m.pos[o + k] + m.normal[f * 3 + k % 3] * UP
            val was = (m.paint[f] * 4 + bands[now][f]) * 3; val be = (m.paint[f] * 4 + bands[this.to][f]) * 3
            split(to, tones[now], was, tones[this.to], be, Tint.open(m.shade[f * 3]), a[0], a[1], a[2], a[3], a[4], a[5], a[6], a[7], a[8], 0)
        }
    }
    /** Only what a line of light itself crosses is cut, between its highest and its lowest corner, so that the line stays level. */
    private fun split(to: Patch, was: FloatArray, w: Int, be: FloatArray, b: Int, open: Float, ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, cx: Float, cy: Float, cz: Float, deep: Int) {
        val lo = min(ay, min(by, cy)); val hi = max(ay, max(by, cy))
        if (glow > 0f && deep < 4 && hi - lo > 1.6f * HALF && hi > line - HALF && lo < line + HALF) {
            val ab = abs(ay - by); val bc = abs(by - cy); val ca = abs(cy - ay)
            if (ab >= bc && ab >= ca) { val x = (ax + bx) / 2; val y = (ay + by) / 2; val z = (az + bz) / 2; split(to, was, w, be, b, open, ax, ay, az, x, y, z, cx, cy, cz, deep + 1); split(to, was, w, be, b, open, x, y, z, bx, by, bz, cx, cy, cz, deep + 1) }
            else if (bc >= ca) { val x = (cx + bx) / 2; val y = (cy + by) / 2; val z = (cz + bz) / 2; split(to, was, w, be, b, open, ax, ay, az, bx, by, bz, x, y, z, deep + 1); split(to, was, w, be, b, open, ax, ay, az, x, y, z, cx, cy, cz, deep + 1) }
            else { val x = (ax + cx) / 2; val y = (ay + cy) / 2; val z = (az + cz) / 2; split(to, was, w, be, b, open, ax, ay, az, bx, by, bz, x, y, z, deep + 1); split(to, was, w, be, b, open, x, y, z, bx, by, bz, cx, cy, cz, deep + 1) }
            return
        }
        val la = at(ay); val lb = at(by); val lc = at(cy); if (to.full) { lost++; return }
        put(to, 0, was, w, be, b, open, la, ax, ay, az); put(to, 1, was, w, be, b, open, lb, bx, by, bz); put(to, 2, was, w, be, b, open, lc, cx, cy, cz)
    }
    private fun put(to: Patch, k: Int, was: FloatArray, w: Int, be: FloatArray, b: Int, open: Float, l: Float, x: Float, y: Float, z: Float) {
        val g = 4f * l * (1f - l) * glow
        to.color((was[w] + (be[b] - was[w]) * l) * open + 0.55f * g, (was[w + 1] + (be[b + 1] - was[w + 1]) * l) * open + 0.24f * g, (was[w + 2] + (be[b + 2] - was[w + 2]) * l) * open + 0.03f * g)
        to.corner(k, stand.foot.x + c * x + s * z, stand.foot.y + y, stand.foot.z - s * x + c * z)
    }

    companion object {
        /** Half the line's width, and how far over the rock it is drawn, metres. */
        const val HALF = 0.03f; private const val UP = 0.0004f
        fun rises(sky: Sky) = sky == Sky.Night || sky == Sky.Dusk
    }
}
