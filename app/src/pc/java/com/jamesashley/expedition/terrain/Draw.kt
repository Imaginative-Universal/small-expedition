package com.jamesashley.expedition.terrain

import com.jamesashley.expedition.sim.*
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.*

/** A small software renderer: flat facets with the art bible's tones over a plain room, to look at what is made. */
internal class Draw(private val eye: P3, look: P3, private val w: Int = 1200, private val h: Int = 1000, fov: Float = 62f) {
    private val s = 2; private val W = w * s; private val H = h * s
    private val fz = (look - eye).unit(); private val fx = fz.cross(P3.UP).unit(); private val fy = fx.cross(fz); private val k = W / 2f / tan(Math.toRadians(fov / 2.0)).toFloat()
    private val zb = FloatArray(W * H) { 1e9f }; private val c = FloatArray(W * H * 3)
    init { for (y in 0 until H) for (x in 0 until W) { val g = 0.50f - 0.12f * y / H; val o = (y * W + x) * 3; c[o] = g * 1.04f; c[o + 1] = g * 0.98f; c[o + 2] = g * 0.88f } }

    /** The table: a plain at y = 0. */
    /** The room's wall behind the camp, for what is not covered. */
    fun wall() { for (y in 0 until H) for (x in 0 until W) { val d = fx * ((x - W / 2f) / k) + fy * ((H / 2f - y) / k) + fz; if (d.z < -1e-4f) { val t = (-0.2502f - eye.z) / d.z; if (t < zb[y * W + x]) { val o = (y * W + x) * 3; val g = 0.52f - 0.05f * (eye + d * t).y; c[o] = g; c[o + 1] = g * 0.99f; c[o + 2] = g * 0.94f; zb[y * W + x] = t } } } }
    /** A real board of this outline, 2.5 cm thick, over a floor. */
    fun board(t: Tabletop, floor: Float = -0.72f) {
        for (y in 0 until H) for (x in 0 until W) { val d = fx * ((x - W / 2f) / k) + fy * ((H / 2f - y) / k) + fz; if (d.y > -1e-4f) continue; val o = (y * W + x) * 3
            val a = -eye.y / d.y; val p = eye + d * a; if (t.beyond(p.x, p.z) <= 0f) { c[o] = 0.36f; c[o + 1] = 0.27f; c[o + 2] = 0.19f; zb[y * W + x] = a - 0.0003f; continue }
            val b = (floor - eye.y) / d.y; if (b < zb[y * W + x]) { val q = eye + d * b; val g = if (((q.x + 9) / 0.2f).toInt() % 2 == 0) 0.20f else 0.18f; c[o] = g * 1.1f; c[o + 1] = g; c[o + 2] = g * 0.85f; zb[y * W + x] = b } }
        val r = t.rim; val n = r.size / 2
        for (i in 0 until n) { val j = (i + 1) % n; val a = P3(r[i * 2], 0f, r[i * 2 + 1]); val b = P3(r[j * 2], 0f, r[j * 2 + 1]); val e = P3(0f, 0.025f, 0f); tri(a, a - e, b - e, 0.24f, 0.17f, 0.12f); tri(a, b - e, b, 0.24f, 0.17f, 0.12f); tri(a, b - e, a - e, 0.24f, 0.17f, 0.12f); tri(a, b, b - e, 0.24f, 0.17f, 0.12f) }
    }
    fun table() { for (y in 0 until H) for (x in 0 until W) { val d = fx * ((x - W / 2f) / k) + fy * ((H / 2f - y) / k) + fz; if (d.y < -1e-4f) { val t = -eye.y / d.y; val p = eye + d * t; if (abs(p.x) < 0.75f && p.z > -0.5f && p.z < 0.55f) { val o = (y * W + x) * 3; c[o] = 0.36f; c[o + 1] = 0.27f; c[o + 2] = 0.19f; zb[y * W + x] = t - 0.0005f } } } }

    fun tri(a: P3, b: P3, d: P3, r: Float, g: Float, l: Float, s0: Float = 1f, s1: Float = 1f, s2: Float = 1f) {
        if ((b - a).cross(d - a) dot (a - eye) > 0f) return
        val za = (a - eye) dot fz; val zc = (b - eye) dot fz; val zd = (d - eye) dot fz; if (za < 0.02f || zc < 0.02f || zd < 0.02f) return
        val ax = W / 2f + ((a - eye) dot fx) / za * k; val ay = H / 2f - ((a - eye) dot fy) / za * k; val bx = W / 2f + ((b - eye) dot fx) / zc * k; val by = H / 2f - ((b - eye) dot fy) / zc * k; val dx = W / 2f + ((d - eye) dot fx) / zd * k; val dy = H / 2f - ((d - eye) dot fy) / zd * k
        val ar = (bx - ax) * (dy - ay) - (by - ay) * (dx - ax); if (abs(ar) < 1e-6f) return
        for (y in max(0, floor(min(ay, min(by, dy))).toInt())..min(H - 1, ceil(max(ay, max(by, dy))).toInt())) for (x in max(0, floor(min(ax, min(bx, dx))).toInt())..min(W - 1, ceil(max(ax, max(bx, dx))).toInt())) {
            val px = x + 0.5f; val py = y + 0.5f; val u = ((px - ax) * (dy - ay) - (py - ay) * (dx - ax)) / ar; val v = ((bx - ax) * (py - ay) - (by - ay) * (px - ax)) / ar; val t = 1 - u - v
            if (u < -1e-5f || v < -1e-5f || t < -1e-5f) continue
            val iz = t / za + u / zc + v / zd; val z = 1 / iz; val i = y * W + x; if (z >= zb[i]) continue; zb[i] = z
            val e = (t * s0 / za + u * s1 / zc + v * s2 / zd) * z; c[i * 3] = r * e; c[i * 3 + 1] = g * e; c[i * 3 + 2] = l * e
        }
    }
    fun mesh(m: RockMesh, sky: Sky, ao: Float = AO) {
        fun p(i: Int) = P3(m.pos[i], m.pos[i + 1], m.pos[i + 2])
        for (f in 0 until m.count) { val q = m.paint[f].toInt(); val b = m.band[f].toInt(); fun sh(i: Int) = 1 - ao + ao * m.shade[f * 3 + i]
            tri(p(f * 9), p(f * 9 + 3), p(f * 9 + 6), lin(q, 0) * Tones.of(sky, q, b, 0), lin(q, 1) * Tones.of(sky, q, b, 1), lin(q, 2) * Tones.of(sky, q, b, 2), sh(0), sh(1), sh(2)) }
    }
    fun ball(p: P3, r: Float, rgb: Int, up: Float = 1f) {
        fun at(i: Int, j: Int): P3 { val a = 2 * PI.toFloat() * i / 10; val b = PI.toFloat() * j / 6; return p + P3(cos(a) * sin(b) * r, cos(b) * r * up, -sin(a) * sin(b) * r) }
        for (i in 0 until 10) for (j in 0 until 6) { val n = (at(i, j) + at(i + 1, j + 1) - p * 2f).unit(); val l = 0.65f + 0.35f * n.y; val x = srgb(rgb shr 16) * l; val y = srgb(rgb shr 8) * l; val z = srgb(rgb) * l; tri(at(i, j), at(i, j + 1), at(i + 1, j + 1), x, y, z); tri(at(i, j), at(i + 1, j + 1), at(i + 1, j), x, y, z) }
    }
    /** Six 3 cm stand-ins on a ledge. */
    fun party(s: Shelf) { val col = intArrayOf(0xD62B1F, 0x1F6FC0, 0xFFC914, 0x8A4FB0, 0x1E9E5A, 0xF0629A); for (i in 0 until 6) { val b = s.world(-0.045f + 0.018f * i, if (i % 2 == 0) 0.018f else -0.012f, 0f); ball(b + P3(0f, 0.009f, 0f), 0.0065f, col[i], 1.4f); ball(b + P3(0f, 0.022f, 0f), 0.0075f, col[i]) } }
    /** The flag at the goal, as high as the game's. */
    /** The goal's banner at its true size and place, as view/PeakLive.kt flies it before the party is there: 5.6 to 11.9 cm over the ledge, 10 cm long. */
    fun flag(l: com.jamesashley.expedition.sim.LedgeSpec, way: Float) {
        val o = P3(l.out.x, 0f, l.out.z).unit(); val p = l.at - o * 0.049f; val top = p + P3(0f, 0.119f, 0f); rod(p, top + P3(0f, 0.004f, 0f), 0.0024f, 0x9A5B34)
        fun q(x: Float, y: Float) = p + P3(way * x, y, 0f)
        fun both(a: P3, b: P3, c: P3) { tri(a, b, c, srgb(0xD6), srgb(0x2B), srgb(0x1F)); tri(a, c, b, srgb(0xD6), srgb(0x2B), srgb(0x1F)) }
        both(q(0f, 0.119f), q(0f, 0.056f), q(0.08f, 0.056f)); both(q(0f, 0.119f), q(0.08f, 0.056f), q(0.08f, 0.119f)); both(q(0.08f, 0.119f), q(0.08f, 0.0875f), q(0.103f, 0.112f)); both(q(0.08f, 0.0875f), q(0.08f, 0.056f), q(0.103f, 0.063f))
    }
    fun rope(c: Line) { var q = c.at(0f); for (i in 1..40) { val p = c.at(i / 40f); rod(q, p, 0.002f, 0xFF7A00); q = p } }
    private fun rod(a: P3, b: P3, r: Float, rgb: Int) { val d = (b - a).unit(); val u = d.cross(if (abs(d.y) < 0.9f) P3.UP else P3(1f, 0f, 0f)).unit(); val v = d.cross(u); for (i in 0 until 6) { fun o(j: Int) = u * (cos(j * 1.0472f) * r) + v * (sin(j * 1.0472f) * r)
        val l = 0.7f + 0.3f * (o(i).y / r); tri(a + o(i), a + o(i + 1), b + o(i + 1), srgb(rgb shr 16) * l, srgb(rgb shr 8) * l, srgb(rgb) * l); tri(a + o(i), b + o(i + 1), b + o(i), srgb(rgb shr 16) * l, srgb(rgb shr 8) * l, srgb(rgb) * l) } }

    fun save(name: String) {
        val im = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
        for (y in 0 until h) for (x in 0 until w) { var v = 0; for (q in 0..2) { var e = 0f; for (j in 0 until s) for (i in 0 until s) e += c[((y * s + j) * W + x * s + i) * 3 + q].coerceIn(0f, 1f); v = v shl 8 or ((e / (s * s)).pow(1 / 2.2f) * 255).roundToInt() }; im.setRGB(x, y, v) }
        File("shots/terrain").mkdirs(); ImageIO.write(im, "png", File("shots/terrain/$name.png"))
    }
    companion object {
        var AO = 0f
        private val hex = intArrayOf(0xD62B1F, 0x1F6FC0, 0xFFC914, 0x8A4FB0, 0x1E9E5A, 0xF0629A, 0xFF7A00, 0x5E7487, 0xF8FAFB, 0xF0E2BF, 0xB58A2C, 0x152F4A, 0x9ED9E8, 0x8C9296, 0x9A5B34)
        private fun srgb(v: Int) = ((v and 255) / 255f).pow(2.2f)
        private fun lin(p: Int, ch: Int) = srgb(hex[p] shr (16 - 8 * ch))

        fun view(m: Massif, name: String, eye: P3, at: P3, cloud: Boolean = false, ropes: Boolean = false, fov: Float = 62f, extras: Boolean = true, wall: Boolean = false) {
            val d = Draw(eye, at, fov = fov); if (!cloud && !wall) d.table(); d.mesh(if (cloud) m.cloud else if (wall) m.wall else m.mesh, m.level.sky)
            if (wall) d.wall()
            val sh = Shape(m.level).shelves
            if (extras) for ((i, s) in sh.withIndex()) { d.ball(s.c + P3(0f, 0.003f, 0f), 0.003f, 0xFF2090); if (i == 0 || i == sh.size / 2 || i == sh.size - 1) d.party(s) }
            if (ropes) d.flag(m.level.legs.last { it.flag }.let { m.level.ledge(it.goal) }, Shape.way(m.level))
            if (ropes) { var a = m.level.camp; for (l in m.level.legs) for (k in l.way) { val b = m.level.ledge(k); d.rope(m.level.rope(a.key, b.key)); a = b } }
            d.save(name)
        }
        /** Its black outline from the seated eye, as a stranger would be shown it. */
        fun black(m: Massif, name: String) { val d = Draw(P3(0f, 0.45f, 0.80f), P3(0f, 0.34f, 0f), fov = 82f); d.c.fill(0.9f); d.mesh(m.mesh, m.level.sky); for (i in d.zb.indices) if (d.zb[i] < 1e8f) d.c.fill(0f, i * 3, i * 3 + 3); d.save(name) }
        /** The mountain on the board [t], seen from [eye]. */
        fun on(m: Massif, t: Tabletop, name: String, eye: P3, at: P3, fov: Float) { val d = Draw(eye, at, fov = fov); d.board(t); d.mesh(m.standing(t).mesh, m.level.sky)
            var a = m.level.camp; for (l in m.level.legs) for (k in l.way) { val b = m.level.ledge(k); d.rope(m.level.rope(a.key, b.key)); a = b }; d.party(Shape(m.level).shelves[0]); d.save(name) }
        /** [m] lifted [drop] over the top [t] of a cabinet that stands on [floor], with the rock under it. */
        fun lifted(m: Massif, drop: Float, t: Tabletop, floor: Float, name: String, eye: P3, at: P3, fov: Float) {
            val up = P3(0f, drop, 0f); val d = Draw(eye + up, at + up, fov = fov); d.board(t, floor + drop); val r = t.rim; val n = r.size / 2; val low = P3(0f, floor + drop, 0f)
            for (i in 0 until n) { val j = (i + 1) % n; val a = P3(r[i * 2], -0.025f, r[i * 2 + 1]); val b = P3(r[j * 2], -0.025f, r[j * 2 + 1]); val e = P3(0f, low.y + 0.025f, 0f); val l = if (i % 2 == 0) 1f else 0.8f
                for ((p, q) in listOf(a to b, b to a)) { d.tri(p, q, q + e, 0.62f * l, 0.58f * l, 0.52f * l); d.tri(p, q + e, p + e, 0.62f * l, 0.58f * l, 0.52f * l) } }
            fun up(q: RockMesh) = RockMesh(FloatArray(q.pos.size) { q.pos[it] + if (it % 3 == 1) drop else 0f }, q.normal, q.paint, q.band, q.shade, q.rock)
            d.mesh(up(m.standing(Plinth.rim(m, drop, t)).mesh), m.level.sky); Plinth.under(m, drop, t)?.let { d.mesh(up(it), m.level.sky, 0.6f) }; d.save(name)
        }
        fun front(m: Massif, name: String, cloud: Boolean = false, ropes: Boolean = false, extras: Boolean = true) = view(m, name, P3(0f, 0.45f, 0.80f), P3(0f, 0.29f, 0f), cloud, ropes, fov = 82f, extras = extras)
        fun left(m: Massif, name: String) = view(m, name, P3(-0.85f, 0.62f, 0.80f), P3(0f, 0.27f, 0f))
        fun side(m: Massif, name: String) = view(m, name, P3(1.15f, 0.40f, 0.15f), P3(0f, 0.30f, 0f))
    }
}
