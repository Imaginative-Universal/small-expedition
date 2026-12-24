package com.jamesashley.expedition.film

import com.jamesashley.expedition.sim.P3
import java.awt.image.BufferedImage
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.tan

/** The poster's colours in linear light, by their place in view.Paint; the parka is given by whoever draws. */
internal object Ink {
    private val hex = intArrayOf(0xD62B1F, 0x1F6FC0, 0xFFC914, 0x8A4FB0, 0x1E9E5A, 0xF0629A, 0xFF7A00, 0x5E7487, 0xF8FAFB, 0xF0E2BF, 0xB58A2C, 0x152F4A, 0x9ED9E8, 0x8C9296, 0x9A5B34)
    const val RED = 0; const val YELLOW = 2; const val ROPE = 6; const val STONE = 7; const val SNOW = 8; const val CANVAS = 9; const val BRASS = 10; const val INK = 11; const val FELT = 13; const val WOOD = 14
    private val lin = FloatArray(hex.size * 3) { ((hex[it / 3] shr (16 - 8 * (it % 3)) and 255) / 255f).pow(2.2f) }
    private val curve = IntArray(4097) { ((it / 4096f).pow(1 / 2.2f) * 255).toInt() }
    fun of(paint: Int, channel: Int) = lin[paint * 3 + channel]
    /** Linear light to a packed screen colour. */
    fun pack(r: Float, g: Float, b: Float): Int = (curve[(r.coerceIn(0f, 1f) * 4096).toInt()] shl 16) or (curve[(g.coerceIn(0f, 1f) * 4096).toInt()] shl 8) or curve[(b.coerceIn(0f, 1f) * 4096).toInt()]
    fun pack(paint: Int, k: Float = 1f) = pack(of(paint, 0) * k, of(paint, 1) * k, of(paint, 2) * k)
}

/** Where a picture is taken from. [wide]: degrees across. */
internal class Eye(val at: P3, look: P3, val wide: Float) {
    val z = (look - at).unit(); val x = z.cross(P3.UP).unit(); val y = x.cross(z)
}

/** Flat facets into a picture twice as fine as the one that is kept. One for each thread and size. */
internal class Raster(val w: Int, val h: Int) {
    private val W = w * 2; private val H = h * 2
    private val depth = FloatArray(W * H); private val c = IntArray(W * H)
    private var e = Eye(P3.ZERO, P3(0f, 0f, -1f), 90f); private var k = 1f

    fun start(eye: Eye, back: Int) { e = eye; k = W / 2f / tan(Math.toRadians(eye.wide / 2.0)).toFloat(); depth.fill(0f); c.fill(back) }

    /** A facet seen from the side its corners run counter-clockwise on; [both]: from either. */
    fun tri(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, cx: Float, cy: Float, cz: Float, rgb: Int, both: Boolean = false) {
        val p = e.at; val x = e.x; val y = e.y; val z = e.z
        val a0 = ax - p.x; val a1 = ay - p.y; val a2 = az - p.z; val b0 = bx - p.x; val b1 = by - p.y; val b2 = bz - p.z; val c0 = cx - p.x; val c1 = cy - p.y; val c2 = cz - p.z
        val da = a0 * z.x + a1 * z.y + a2 * z.z; val db = b0 * z.x + b1 * z.y + b2 * z.z; val dc = c0 * z.x + c1 * z.y + c2 * z.z
        if (da < 0.03f || db < 0.03f || dc < 0.03f) return
        val ia = 1 / da; val ib = 1 / db; val ic = 1 / dc
        val sax = W / 2f + (a0 * x.x + a1 * x.y + a2 * x.z) * ia * k; val say = H / 2f - (a0 * y.x + a1 * y.y + a2 * y.z) * ia * k
        val sbx = W / 2f + (b0 * x.x + b1 * x.y + b2 * x.z) * ib * k; val sby = H / 2f - (b0 * y.x + b1 * y.y + b2 * y.z) * ib * k
        val scx = W / 2f + (c0 * x.x + c1 * x.y + c2 * x.z) * ic * k; val scy = H / 2f - (c0 * y.x + c1 * y.y + c2 * y.z) * ic * k
        val area = (sbx - sax) * (scy - say) - (sby - say) * (scx - sax)
        if (abs(area) < 1e-4f || !both && area > 0f) return
        val y0 = max(0, ceil(min(say, min(sby, scy)) - 0.5f).toInt()); val y1 = min(H - 1, floor(max(say, max(sby, scy)) - 0.5f).toInt())
        val inv = 1 / area
        // One over the depth is a plane on the screen: it is stepped along the row.
        val ux = (scy - say) * inv; val uy = -(scx - sax) * inv; val vx = -(sby - say) * inv; val vy = (sbx - sax) * inv
        val dzx = (ib - ia) * ux + (ic - ia) * vx; val dzy = (ib - ia) * uy + (ic - ia) * vy
        for (row in y0..y1) {
            val py = row + 0.5f; var lo = Float.MAX_VALUE; var hi = -Float.MAX_VALUE
            fun edge(x0: Float, y0: Float, x1: Float, y1: Float) { if ((y0 <= py) != (y1 <= py)) { val q = x0 + (py - y0) / (y1 - y0) * (x1 - x0); if (q < lo) lo = q; if (q > hi) hi = q } }
            edge(sax, say, sbx, sby); edge(sbx, sby, scx, scy); edge(scx, scy, sax, say)
            val x0 = max(0, ceil(lo - 0.5f).toInt()); val x1 = min(W - 1, floor(hi - 0.5f).toInt()); if (x0 > x1) continue
            var iz = ia + dzx * (x0 + 0.5f - sax) + dzy * (py - say); var i = row * W + x0
            for (q in x0..x1) { if (iz > depth[i]) { depth[i] = iz; c[i] = rgb }; iz += dzx; i++ }
        }
    }
    fun quad(a: P3, b: P3, c: P3, d: P3, rgb: Int, both: Boolean = false) { tri(a.x, a.y, a.z, b.x, b.y, b.z, c.x, c.y, c.z, rgb, both); tri(a.x, a.y, a.z, c.x, c.y, c.z, d.x, d.y, d.z, rgb, both) }

    /** Where [p] is in the kept picture, or null behind the eye. */
    fun spot(p: P3): FloatArray? { val d = p - e.at; val z = d dot e.z; if (z < 0.03f) return null; return floatArrayOf(w / 2f + (d dot e.x) / z * k / 2, h / 2f - (d dot e.y) / z * k / 2) }
    /** Nothing drawn lies before [p]. */
    fun open(p: P3, slack: Float = 0.004f): Boolean { val s = spot(p) ?: return false; val x = (s[0] * 2).toInt(); val y = (s[1] * 2).toInt(); if (x !in 0 until W || y !in 0 until H) return false; val z = (p - e.at) dot e.z; return depth[y * W + x] <= 1 / (z - slack) }

    fun into(im: BufferedImage, ox: Int, oy: Int) {
        val row = IntArray(w)
        for (y in 0 until h) {
            var i = y * 2 * W; var j = i + W
            for (x in 0 until w) {
                val a = c[i]; val b = c[i + 1]; val d = c[j]; val f = c[j + 1]; i += 2; j += 2
                val rb = (a and 0xFF00FF) + (b and 0xFF00FF) + (d and 0xFF00FF) + (f and 0xFF00FF); val g = (a and 0xFF00) + (b and 0xFF00) + (d and 0xFF00) + (f and 0xFF00)
                row[x] = (rb shr 2 and 0xFF00FF) or (g shr 2 and 0xFF00)
            }
            im.setRGB(ox, oy + y, w, 1, row, 0, w)
        }
    }
}
