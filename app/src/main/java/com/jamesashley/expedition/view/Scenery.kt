package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.kit.scene.TAU
import com.jamesashley.expedition.terrain.RockMesh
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
     * open at the foot; on it stars and a moon. z 0 is its own plane.
     */
    fun card(pen: Pen, m: RockMesh, stars: Boolean) {
        val n = 66; val cy = 0.12f; val r0 = outline(m, n, cy); val span = PI.toFloat() - 2 * LOW; pen.shade = false
        // The outline without its small steps, then the scallops.
        val r = FloatArray(n) { i -> var a = 0f; for (d in -5..5) a = max(a, r0[(i + d).coerceIn(0, n - 1)] * cos(d * span / n)); a }
        fun edge(i: Int): Float { var s = 0f; for (d in -3..3) s += r[(i + d).coerceIn(0, n - 1)]; return (s / 7 + 0.075f + 0.022f * abs(sin(PI.toFloat() * 11 * i / (n - 1)))) * 1000f }
        fun x(i: Int, k: Float = 1f) = cos(LOW + span * i / (n - 1)) * edge(i) * k
        fun y(i: Int, k: Float = 1f) = (cy * 1000f + sin(LOW + span * i / (n - 1)) * edge(i) * k).coerceAtLeast(0f)
        pen.paint(Paint.INK, 0.45f)
        for (i in 0 until n - 1) pen.quad(0f, cy * 1000f, 0f, x(i), y(i), 0f, x(i + 1), y(i + 1), 0f, 0f, cy * 1000f, 0f, 0f, 0f, 1f)
        pen.quad(0f, cy * 1000f, 0f, x(n - 1), y(n - 1), 0f, x(0), y(0), 0f, 0f, cy * 1000f, 0f, 0f, 0f, 1f)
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
    private const val MOON = 46

    /** A storm cloud of flat card, [w] mm wide: stone, with a paler lower edge. */
    fun cloud(pen: Pen, w: Float, turn: Int) {
        val at = if (turn % 2 == 0) floatArrayOf(-0.30f, 0.02f, 0.17f, -0.02f, 0.07f, 0.24f, 0.28f, 0.02f, 0.18f) else floatArrayOf(-0.27f, 0.01f, 0.19f, 0.05f, 0.05f, 0.21f, 0.33f, 0f, 0.14f)
        pen.shade = false
        for (k in 0..1) {
            pen.push(); pen.shift(0f, if (k == 0) -w * 0.035f else 0f, k * 1.5f)
            if (k == 0) pen.color(Paint.SNOW.r * 0.36f, Paint.SNOW.g * 0.42f, Paint.SNOW.b * 0.48f) else pen.paint(Paint.STONE, 0.5f)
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

    /**
     * Base.Wall: at both sides five flat slabs climb the wall away from the rock, each smaller than the last, with snow on
     * top. [m] tells where the rock ends; [back]: the wall's place, mm. [tint]: the sky's colours.
     */
    fun slabs(pen: Pen, m: RockMesh, back: Float, tint: Tint) {
        fun tone(p: Paint, b: Int) { val o = (p.ordinal * 4 + b) * 3; pen.color(tint.rgb[o], tint.rgb[o + 1], tint.rgb[o + 2]) }
        pen.shade = false
        for (e in -1..1 step 2) {
            var reach = 0f; for (i in 0 until m.count * 3) if (m.pos[i * 3 + 2] * 1000f < back + 90f && m.pos[i * 3 + 1] in 0.05f..0.30f) reach = max(reach, m.pos[i * 3] * e * 1000f)
            var x = reach + 8f; var y = 95f
            for (i in 0 until 5) {
                val w = 48f - 7f * i; val h = w * (0.62f + 0.13f * (i % 2)); val d = 12f - 1.4f * i; val cx = (x + w * 0.5f) * e; val f = back + d; val lean = e * h * 0.12f
                tone(Paint.STONE, if (i % 2 == 0) Tones.MID else Tones.SHADE); pen.quad(cx - w * 0.5f, y - h * 0.5f, f, cx + w * 0.5f, y - h * 0.42f, f, cx + w * 0.42f + lean, y + h * 0.5f, f, cx - w * 0.40f + lean, y + h * 0.44f, f, 0f, 0f, 1f)
                tone(Paint.STONE, Tones.DEEP); pen.quad(cx - w * 0.5f, y - h * 0.5f, f, cx + w * 0.5f, y - h * 0.42f, f, cx + w * 0.5f, y - h * 0.42f, back, cx - w * 0.5f, y - h * 0.5f, back, 0f, -1f, 0f)
                for (q in -1..1 step 2) pen.quad(cx + q * w * 0.5f, y - h * 0.46f, f, cx + q * w * 0.41f + lean, y + h * 0.47f, f, cx + q * w * 0.41f + lean, y + h * 0.47f, back, cx + q * w * 0.5f, y - h * 0.46f, back, q.toFloat(), 0f, 0f)
                tone(Paint.SNOW, Tones.LIGHT); pen.quad(cx - w * 0.43f + lean, y + h * 0.44f, f + 2f, cx + w * 0.45f + lean, y + h * 0.5f, f + 2f, cx + w * 0.45f + lean, y + h * 0.5f + 4f, back, cx - w * 0.43f + lean, y + h * 0.44f + 4f, back, 0f, 1f, 0.3f)
                tone(Paint.SNOW, Tones.MID); pen.quad(cx - w * 0.43f + lean, y + h * 0.44f - 4f, f + 2f, cx + w * 0.45f + lean, y + h * 0.5f - 4f, f + 2f, cx + w * 0.45f + lean, y + h * 0.5f, f + 2f, cx - w * 0.43f + lean, y + h * 0.44f, f + 2f, 0f, 0f, 1f)
                x += w * 0.72f + 7f; y += h * 0.75f + 9f
            }
        }
        pen.shade = true
    }
}
