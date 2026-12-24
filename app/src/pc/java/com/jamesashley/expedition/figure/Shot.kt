package com.jamesashley.expedition.figure

import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.*

/**
 * A page of small pictures, drawn in software from what [Batch] writes: the very quads and colours the headset gets.
 * Each picture has its own camera, [far] metres from its middle, so eyes, culling and perspective are the game's.
 */
internal class Shot(private val cols: Int, rows: Int, private val cell: Int, private val head: Int = 14) {
    private val s = 3
    private val w = cols * cell; private val h = rows * (cell + head)
    private val big = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
    private val g = big.createGraphics().also { it.color = Color(148, 142, 134); it.fillRect(0, 0, w, h); it.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON); it.font = Font("Arial", Font.PLAIN, 11) }
    private val n = cell * s
    private val rgb = FloatArray(n * n * 3); private val zb = FloatArray(n * n)
    private var ex = 0f; private var ey = 0f; private var ez = 0f; private val f = FloatArray(3); private val r = FloatArray(3); private val u = FloatArray(3); private var k = 0f

    /** A new picture round (x, y, z), [span] metres high, seen from [yaw] (0: from +z, their front) and [pitch] above. Gives the eye. */
    fun open(x: Float, y: Float, z: Float, span: Float, yaw: Float, pitch: Float = 0.25f, far: Float = 0.6f): FloatArray {
        f[0] = -sin(yaw) * cos(pitch); f[1] = -sin(pitch); f[2] = -cos(yaw) * cos(pitch)
        r[0] = cos(yaw); r[1] = 0f; r[2] = -sin(yaw)
        u[0] = r[1] * f[2] - r[2] * f[1]; u[1] = r[2] * f[0] - r[0] * f[2]; u[2] = r[0] * f[1] - r[1] * f[0]
        for (q in 0..2) u[q] = -u[q]; if (u[1] < 0f) for (q in 0..2) u[q] = -u[q]
        ex = x - f[0] * far; ey = y - f[1] * far; ez = z - f[2] * far; k = n / span * far
        zb.fill(1e9f); for (i in 0 until n * n) { rgb[i * 3] = 0.30f; rgb[i * 3 + 1] = 0.27f; rgb[i * 3 + 2] = 0.24f }
        return floatArrayOf(ex, ey, ez)
    }

    fun draw(b: Batch) {
        val o = b.out
        for (q in 0 until b.count) { val p = q * 16; val c = o[p + 3].toRawBits(); val cr = (c and 255) / 255f; val cg = (c shr 8 and 255) / 255f; val cb = (c shr 16 and 255) / 255f
            tri(o, p, p + 4, p + 8, cr, cg, cb); tri(o, p, p + 8, p + 12, cr, cg, cb) }
    }
    private val a = FloatArray(12)
    fun quad(p: FloatArray, cr: Float, cg: Float, cb: Float) { tri(p, 0, 3, 6, cr, cg, cb); tri(p, 0, 6, 9, cr, cg, cb) }
    /** A thin box from a to b: ropes. */
    fun rod(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, w: Float, cr: Float, cg: Float, cb: Float) {
        val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0; val l = sqrt(dx * dx + dy * dy + dz * dz); val hx = dz / l; val hz = -dx / l; val m = sqrt(hx * hx + hz * hz).coerceAtLeast(1e-4f)
        for (i in 0 until 8) { fun p(i: Int, e: Boolean, o: Int) { val a = i * PI.toFloat() / 4; val c = cos(a) * w / m; val s = sin(a) * w
            // across = h/m, up = across x way
            val ux = (hz / m) * (dy / l) * -1f; val uy = (hz / m) * (dx / l) - (hx / m) * (dz / l); val uz = (hx / m) * (dy / l)
            this.a[o] = (if (e) x1 else x0) + hx * c + ux * s; this.a[o + 1] = (if (e) y1 else y0) + uy * s; this.a[o + 2] = (if (e) z1 else z0) + hz * c + uz * s }
            p(i, false, 0); p(i + 1, false, 3); p(i + 1, true, 6); p(i, true, 9); val t = 0.55f + 0.45f * abs(cos((i + 0.5f) * PI.toFloat() / 4 - 1.5f)); quad(a, cr * t, cg * t, cb * t) }
    }
    /** A round floor at height [y]. */
    fun floor(x: Float, y: Float, z: Float, rad: Float, cr: Float = 0.62f, cg: Float = 0.68f, cb: Float = 0.76f) {
        for (i in 0 until 24) { val p = i * TAU / 24; val q = (i + 1) * TAU / 24
            a[0] = x; a[1] = y; a[2] = z; a[3] = x + cos(p) * rad; a[4] = y; a[5] = z + sin(p) * rad; a[6] = x + cos(q) * rad; a[7] = y; a[8] = z + sin(q) * rad; for (c in 0..2) a[9 + c] = a[6 + c]; quad(a, cr, cg, cb) }
    }

    private val px = FloatArray(9)
    private fun tri(v: FloatArray, i0: Int, i1: Int, i2: Int, cr: Float, cg: Float, cb: Float) {
        for (j in 0..2) { val i = if (j == 0) i0 else if (j == 1) i1 else i2; val dx = v[i] - ex; val dy = v[i + 1] - ey; val dz = v[i + 2] - ez
            val d = dx * f[0] + dy * f[1] + dz * f[2]; if (d < 0.01f) return
            px[j * 3] = n / 2f + (dx * r[0] + dy * r[1] + dz * r[2]) / d * k; px[j * 3 + 1] = n / 2f - (dx * u[0] + dy * u[1] + dz * u[2]) / d * k; px[j * 3 + 2] = d }
        val ax = px[0]; val ay = px[1]; val bx = px[3]; val by = px[4]; val cx = px[6]; val cy = px[7]
        val ar = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax); if (abs(ar) < 1e-5f) return
        for (y in max(0, floor(min(ay, min(by, cy))).toInt())..min(n - 1, ceil(max(ay, max(by, cy))).toInt())) for (x in max(0, floor(min(ax, min(bx, cx))).toInt())..min(n - 1, ceil(max(ax, max(bx, cx))).toInt())) {
            val qx = x + 0.5f - ax; val qy = y + 0.5f - ay; val s1 = (qx * (cy - ay) - qy * (cx - ax)) / ar; val s2 = ((bx - ax) * qy - (by - ay) * qx) / ar
            if (s1 < 0f || s2 < 0f || s1 + s2 > 1f) continue
            val d = 1f / ((1f - s1 - s2) / px[2] + s1 / px[5] + s2 / px[8]); val i = y * n + x
            if (d >= zb[i]) continue; zb[i] = d; rgb[i * 3] = cr; rgb[i * 3 + 1] = cg; rgb[i * 3 + 2] = cb
        }
    }

    /** Puts the picture on the page at cell [i], with [say] above it. */
    fun close(i: Int, say: String) {
        val x0 = i % cols * cell; val y0 = i / cols * (cell + head) + head
        for (y in 0 until cell) for (x in 0 until cell) { var v = 0
            for (q in 0..2) { var e = 0f; for (j in 0 until s) for (m in 0 until s) e += rgb[((y * s + j) * n + x * s + m) * 3 + q].coerceIn(0f, 1f); v = v shl 8 or ((e / (s * s)).pow(1 / 2.2f) * 255).roundToInt() }
            big.setRGB(x0 + x, y0 + y, v) }
        g.color = Color(20, 24, 30); g.drawString(say, x0 + 3, y0 - 3)
    }
    fun save(name: String) { val f = File("shots/figures"); f.mkdirs(); ImageIO.write(big, "png", File(f, "$name.png")) }
}
