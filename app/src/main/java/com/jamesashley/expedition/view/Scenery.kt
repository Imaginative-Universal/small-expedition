package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.kit.scene.TAU
import com.jamesashley.expedition.terrain.RockMesh
import com.jamesashley.expedition.sim.Sky
import com.jamesashley.expedition.terrain.Tones
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/** What stands round a mountain besides its rock, in millimetres in the mountain's frame: flat card, like a stage. */
internal object Scenery {
    /** A peg's ledge, 7 x 5 cm, on a plain brass bracket: a ledge's sign, only smaller. The top at y 0. */
    fun peg(pen: Pen) {
        val n = 10; pen.shade = false
        fun x(i: Int, k: Float) = cos(TAU * i / n) * 35f * k
        fun z(i: Int, k: Float) = sin(TAU * i / n) * 25f * k
        for (i in 0 until n) {
            val nx = cos(TAU * (i + 0.5f) / n); val nz = sin(TAU * (i + 0.5f) / n)
            pen.paint(Paint.SNOW); pen.quad(0f, 0f, 0f, x(i, 1f), 0f, z(i, 1f), x(i + 1, 1f), 0f, z(i + 1, 1f), 0f, 0f, 0f, 0f, 1f, 0f)
            pen.paint(Paint.SNOW, 0.72f); pen.quad(x(i, 1f), 0f, z(i, 1f), x(i + 1, 1f), 0f, z(i + 1, 1f), x(i + 1, 1f), -6f, z(i + 1, 1f), x(i, 1f), -6f, z(i, 1f), nx, 0f, nz)
            pen.paint(Paint.STONE, 0.14f); pen.quad(0f, -6f, 0f, x(i, 1f), -6f, z(i, 1f), x(i + 1, 1f), -6f, z(i + 1, 1f), 0f, -6f, 0f, 0f, -1f, 0f)
        }
        pen.shade = true; pen.paint(Paint.BRASS)
        for (e in -1..1 step 2) { pen.box(e * 14f, -8f, -4f, 2.5f, 2f, 20f); pen.tube(e * 14f, -9f, 12f, e * 14f, -26f, -22f, 2f, 2f, 5, 3) }
    }

    /** The lamp's eight paper rays, half as long again as the slice's, round the glass of a lantern 23 mm high. */
    fun rays(pen: Pen) {
        pen.shade = false; pen.paint(Paint.YELLOW)
        for (i in 0 until 8) { val a = TAU * i / 8; val h = 0.10f; pen.quad(cos(a - h) * 11f, 9f + sin(a - h) * 11f, 0f, cos(a) * 25f, 9f + sin(a) * 25f, 0f, cos(a) * 25f, 9f + sin(a) * 25f, 0f, cos(a + h) * 11f, 9f + sin(a + h) * 11f, 0f, 0f, 0f, 1f) }
        pen.shade = true
    }

    /** How far the mountain reaches, seen from the front, in [n] directions from (0, [cy]) from 10 degrees under level on the right round to the left, metres. */
    fun outline(m: RockMesh, n: Int, cy: Float): FloatArray {
        val r = FloatArray(n)
        for (i in 0 until m.count * 3) {
            val x = m.pos[i * 3]; val y = m.pos[i * 3 + 1] - cy; var a = atan2(y, x); if (a < -PI.toFloat() / 2) a += TAU
            val k = ((a - LOW) / (PI.toFloat() - 2 * LOW) * (n - 1)); val j = (k + 0.5f).toInt(); if (k < -0.5f || j >= n) continue
            r[j] = max(r[j], hypot(x, y))
        }
        for (i in 1 until n) if (r[i] == 0f) r[i] = r[i - 1]
        return r
    }
    private const val LOW = -0.35f

    /**
     * The night card behind the mountain: ink, flat and opaque, its edge 9 cm outside the outline in eleven soft scallops,
     * open at the foot; on it stars and a moon, or without them the slate sky of a storm. z 0 is its own plane.
     */
    fun card(pen: Pen, m: RockMesh, stars: Boolean) {
        val n = 66; val cy = 0.12f; val r0 = outline(m, n, cy); val span = PI.toFloat() - 2 * LOW; pen.shade = false
        // The outline without its small steps, then the scallops.
        val r = FloatArray(n) { i -> var a = 0f; for (d in -5..5) a = max(a, r0[(i + d).coerceIn(0, n - 1)] * cos(d * span / n)); a }
        fun edge(i: Int): Float { var s = 0f; for (d in -3..3) s += r[(i + d).coerceIn(0, n - 1)]; return (s / 7 + 0.075f + 0.022f * abs(sin(PI.toFloat() * 11 * i / (n - 1)))) * 1000f }
        fun x(i: Int, k: Float = 1f) = cos(LOW + span * i / (n - 1)) * edge(i) * k
        fun y(i: Int, k: Float = 1f) = (cy * 1000f + sin(LOW + span * i / (n - 1)) * edge(i) * k).coerceAtLeast(0f)
        // Four sheets, each a little wider and one step lighter than the one before it, all of them dark: the sky ends thinly, and never looks like a wall of snow round a cave.
        for (q in 3 downTo 0) {
            val out = STEP * q; val z = -1.5f * q
            if (!stars) { val k = 1f + 0.22f * q; pen.color(0.090f * k, 0.135f * k, 0.180f * k) } else if (q < 2) { val k = 1f + 0.35f * q; pen.color(0.018f * k, 0.066f * k, 0.182f * k) } else { val b = if (q == 2) Tones.DEEP else Tones.SHADE; pen.color(Paint.SNOW.r * Tones.of(Sky.Night, Paint.SNOW.ordinal, b, 0), Paint.SNOW.g * Tones.of(Sky.Night, Paint.SNOW.ordinal, b, 1), Paint.SNOW.b * Tones.of(Sky.Night, Paint.SNOW.ordinal, b, 2)) }
            fun px(i: Int): Float { val a = LOW + span * i / (n - 1); return x(i) + cos(a) * out * (1f + 0.35f * sin(i * 0.9f + q * 2f)) }
            fun py(i: Int): Float { val a = LOW + span * i / (n - 1); return (y(i) + sin(a) * out * (1f + 0.35f * sin(i * 0.9f + q * 2f))).coerceAtLeast(0f) }
            for (i in 0 until n - 1) pen.quad(0f, cy * 1000f, z, px(i), py(i), z, px(i + 1), py(i + 1), z, 0f, cy * 1000f, z, 0f, 0f, 1f)
            pen.quad(0f, cy * 1000f, z, px(n - 1), py(n - 1), z, px(0), py(0), z, 0f, cy * 1000f, z, 0f, 0f, 1f)
        }
        if (!stars) return
        for (i in 0 until 14) {
            val j = 8 + (i * 37 % 51); val k = if (i % 3 == 0) 0.93f else if (i % 3 == 1) 0.88f else 0.955f; val s = 2.8f + 2.7f * ((i * 0.618f) % 1f)
            if (j in MOON - 6..MOON + 6) continue
            pen.paint(Paint.SNOW)
            for (q in 0..3) { val a = TAU * q / 4 + i; pen.quad(x(j, k), y(j, k), 1.5f, x(j, k) + cos(a - 0.7f) * s * 0.35f, y(j, k) + sin(a - 0.7f) * s * 0.35f, 1.5f, x(j, k) + cos(a) * s, y(j, k) + sin(a) * s, 1.5f, x(j, k) + cos(a + 0.7f) * s * 0.35f, y(j, k) + sin(a + 0.7f) * s * 0.35f, 1.5f, 0f, 0f, 1f) }
        }
        // A crescent: between two arcs through the same two points.
        val mx = x(MOON, 0.90f); val my = y(MOON, 0.90f); val h = 10; pen.paint(Paint.CANVAS)
        for (i in 0 until h) {
            fun p(q: Int, out: Boolean): FloatArray { val a = -1.45f + 2.9f * q / h; val u = 28f * cos(a) * (if (out) 1f else 0.42f); val w = 28f * sin(a); return floatArrayOf(mx - u * 0.94f + w * 0.34f, my + w * 0.94f + u * 0.34f) }
            val a = p(i, true); val b = p(i + 1, true); val c = p(i + 1, false); val d = p(i, false)
            pen.quad(a[0], a[1], 1.5f, b[0], b[1], 1.5f, c[0], c[1], 1.5f, d[0], d[1], 1.5f, 0f, 0f, 1f)
        }
    }
    /**
     * The moon's light along the rock's edge against the sky, as one sees it from the chair, and round the arch's hole: a thin pale band on every
     * facet that ends there, mm in the mountain's frame. Edges with more rock behind them stay dark.
     */
    fun moonlit(pen: Pen, m: RockMesh) {
        val ex = 0f; val ey = 0.42f; val ez = 0.85f; val seen = HashMap<Long, Int>(); pen.shade = false
        fun front(f: Int) = (ex - m.pos[f * 9]) * m.normal[f * 3] + (ey - m.pos[f * 9 + 1]) * m.normal[f * 3 + 1] + (ez - m.pos[f * 9 + 2]) * m.normal[f * 3 + 2] > 0f
        fun corner(f: Int, k: Int): Long { val o = f * 9 + k * 3; fun q(v: Float): Long = (Math.round(v * 2000f).toLong() and 0xFFFFFL)
            return (q(m.pos[o]) shl 40) or (q(m.pos[o + 1]) shl 20) or q(m.pos[o + 2]) }
        fun side(f: Int, k: Int): Long { val a = corner(f, k); val b = corner(f, (k + 1) % 3); return minOf(a, b) * -7046029254386353131L + maxOf(a, b) }
        // Whether the look past (x, y, z) meets no rock at all, before or behind.
        fun sky(x: Float, y: Float, z: Float): Boolean {
            val dx = x - ex; val dy = y - ey; val dz = z - ez
            for (f in 0 until m.count) {
                val o = f * 9; val p = m.pos; val ax = p[o + 3] - p[o]; val ay = p[o + 4] - p[o + 1]; val az = p[o + 5] - p[o + 2]; val cx = p[o + 6] - p[o]; val cy = p[o + 7] - p[o + 1]; val cz = p[o + 8] - p[o + 2]
                val hx = dy * cz - dz * cy; val hy = dz * cx - dx * cz; val hz = dx * cy - dy * cx; val det = ax * hx + ay * hy + az * hz; if (abs(det) < 1e-9f) continue
                val sx = ex - p[o]; val sy = ey - p[o + 1]; val sz = ez - p[o + 2]; val u = (sx * hx + sy * hy + sz * hz) / det; if (u < 0f || u > 1f) continue
                val qx = sy * az - sz * ay; val qy = sz * ax - sx * az; val qz = sx * ay - sy * ax; val v = (dx * qx + dy * qy + dz * qz) / det; if (v < 0f || u + v > 1f) continue
                if ((cx * qx + cy * qy + cz * qz) / det > 0f) return false
            }
            return true
        }
        for (f in 0 until m.count) if (m.paint[f].toInt() == Paint.STONE.ordinal && front(f)) for (k in 0..2) seen.merge(side(f, k), 1, Int::plus)
        for (f in 0 until m.count) if (m.paint[f].toInt() == Paint.STONE.ordinal && front(f)) for (k in 0..2) {
            if (seen[side(f, k)] != 1) continue
            val o = f * 9; val a = o + k * 3; val b = o + (k + 1) % 3 * 3; val c = o + (k + 2) % 3 * 3
            val x = m.pos[b] - m.pos[a]; val y = m.pos[b + 1] - m.pos[a + 1]; val z = m.pos[b + 2] - m.pos[a + 2]; val l = kotlin.math.sqrt(x * x + y * y + z * z); if (l < 0.004f || m.pos[a + 1] < 0.20f) continue
            // Into the facet, from the edge toward the corner across; only an edge that looks up, or to the moon's side.
            var ix = m.pos[c] - m.pos[a]; var iy = m.pos[c + 1] - m.pos[a + 1]; var iz = m.pos[c + 2] - m.pos[a + 2]; val u = (ix * x + iy * y + iz * z) / (l * l); ix -= x * u; iy -= y * u; iz -= z * u
            val d = kotlin.math.sqrt(ix * ix + iy * iy + iz * iz); if (d < 1e-4f) continue; if (iy / d > -0.25f && !(ix / d > 0.6f && iy / d < 0.35f)) continue
            if (!sky((m.pos[a] + m.pos[b]) / 2 - ix / d * 0.004f, (m.pos[a + 1] + m.pos[b + 1]) / 2 - iy / d * 0.004f, (m.pos[a + 2] + m.pos[b + 2]) / 2 - iz / d * 0.004f)) continue
            val w = minOf(RIM, d * 0.9f) / d; val nx = m.normal[f * 3] * 0.0008f; val ny = m.normal[f * 3 + 1] * 0.0008f; val nz = m.normal[f * 3 + 2] * 0.0008f; val up = 1000f
            pen.color(0.33f, 0.47f, 0.66f)
            pen.quad((m.pos[a] + nx) * up, (m.pos[a + 1] + ny) * up, (m.pos[a + 2] + nz) * up, (m.pos[b] + nx) * up, (m.pos[b + 1] + ny) * up, (m.pos[b + 2] + nz) * up,
                (m.pos[b] + nx + ix * w) * up, (m.pos[b + 1] + ny + iy * w) * up, (m.pos[b + 2] + nz + iz * w) * up, (m.pos[a] + nx + ix * w) * up, (m.pos[a + 1] + ny + iy * w) * up, (m.pos[a + 2] + nz + iz * w) * up, m.normal[f * 3], m.normal[f * 3 + 1], m.normal[f * 3 + 2])
        }
        pen.shade = true
    }
    /** How wide the moon's band is, metres. */
    private const val RIM = 0.0035f
    private const val MOON = 46; /** How much wider each sheet is, mm. */ private const val STEP = 3.5f

    /** A storm cloud of flat card, [w] mm wide, with a paler lower edge: the [near] ones blue-black, the far ones a hazy step lighter. */
    fun cloud(pen: Pen, w: Float, turn: Int, near: Boolean) {
        val at = if (turn % 2 == 0) floatArrayOf(-0.30f, 0.02f, 0.17f, -0.02f, 0.07f, 0.24f, 0.28f, 0.02f, 0.18f) else floatArrayOf(-0.27f, 0.01f, 0.19f, 0.05f, 0.05f, 0.21f, 0.33f, 0f, 0.14f)
        pen.shade = false
        for (k in 0..1) {
            pen.push(); pen.shift(0f, if (k == 0) -w * 0.035f else 0f, k * 1.5f)
            if (k == 0) { if (near) pen.color(0.30f, 0.38f, 0.46f) else pen.color(0.44f, 0.50f, 0.56f) } else if (near) pen.color(0.030f, 0.048f, 0.075f) else pen.color(0.170f, 0.225f, 0.280f)
            for (i in 0..2) pen.disc(at[i * 3] * w, at[i * 3 + 1] * w, i * 0.3f, at[i * 3 + 2] * w, at[i * 3 + 2] * w * 0.72f, 12)
            pen.quad(-0.47f * w, -0.10f * w, 0.9f, 0.47f * w, -0.10f * w, 0.9f, 0.40f * w, 0.03f * w, 0.9f, -0.40f * w, 0.03f * w, 0.9f, 0f, 0f, 1f)
            pen.pop()
        }
        pen.shade = true
    }

    /**
     * What a haul's pulley hangs on, in a ledge's frame (z out from the face): a post at the back left, an arm out over the
     * edge and a brace. [high] and [away]: where the pulley's hook is over the ledge and before its middle, mm.
     */
    fun gallows(pen: Pen, high: Float, away: Float) {
        val x = -66f; val z = -30f; val y = high + 14f; pen.shade = true; pen.paint(Paint.WOOD)
        pen.tube(x, -4f, z, x, y + 7f, z, 3.6f, 2.8f, 6, 3); pen.tube(x * 1.06f, y, z - 0.06f * (away - z), 0f, y, away + 6f, 3.0f, 2.4f, 6, 3)
        pen.tube(x, y - 42f, z, x * 0.66f, y, z + (away - z) * 0.34f, 1.9f, 1.9f, 5, 3)
        pen.paint(Paint.ROPE); pen.tube(x, y - 4.5f, z, x, y + 4.5f, z, 4.6f, 4.6f, 7, 3)
        pen.paint(Paint.BRASS); pen.tube(0f, y + 3f, away, 0f, high - 1f, away, 1.1f, 1.1f, 5, 3)
    }

    /** A paper sun as on the posters: a disc and two sets of rays. [paint] reddens toward dusk. */
    fun sun(pen: Pen, paint: Paint) {
        val n = 16
        for (i in 0 until n) {
            val a = TAU * i / n; val long = i % 2 == 0; val tip = if (long) 98f else 80f; val half = TAU / n * 0.36f
            val c0 = cos(a - half); val s0 = sin(a - half); val c1 = cos(a + half); val s1 = sin(a + half)
            pen.paint(paint, if (long) 1f else 0.86f)
            pen.quad(c0 * 60f, s0 * 60f, 0f, cos(a) * tip, sin(a) * tip, 0f, cos(a) * tip, sin(a) * tip, 0f, c1 * 60f, s1 * 60f, 0f, 0f, 0.5f, 1f)
        }
        pen.shift(0f, 0f, 2f); pen.paint(Paint.SNOW); pen.disc(0f, 0f, 0f, 55f, 55f, 24)
        pen.shift(0f, 0f, 2f); pen.paint(paint); pen.disc(0f, 0f, 0f, 49f, 49f, 24)
        pen.shift(0f, 0f, 2f); pen.paint(Paint.BRASS); pen.disc(0f, 0f, 0f, 5f, 5f, 8)
    }

    /** One flat zigzag of paper, 160 mm high, its point at the origin. */
    fun lightning(pen: Pen) {
        val p = floatArrayOf(30f, 160f, 8f, 95f, 30f, 88f, 6f, 40f, 18f, 36f, 0f, 0f); pen.shade = false; pen.paint(Paint.YELLOW)
        for (i in 0 until 5) { val w0 = 9f * (1f - i / 5f); val w1 = 9f * (1f - (i + 1) / 5f); pen.quad(p[i * 2] - w0, p[i * 2 + 1], 0f, p[i * 2] + w0, p[i * 2 + 1], 0f, p[i * 2 + 2] + w1, p[i * 2 + 3], 0f, p[i * 2 + 2] - w1, p[i * 2 + 3], 0f, 0f, 0f, 1f) }
        pen.shade = true
    }
}
