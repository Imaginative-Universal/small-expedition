package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.kit.scene.TAU
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * The model railway's scenery, in millimetres, baked once. Each stands at the origin with +z toward the player (or out of
 * the wall) and the ledge's top at y 0. Everything is faceted like cut card.
 */
internal object Props {
    /** How a stone meets the room: lying on a surface, standing out of a wall, or in the air. */
    const val FLAT = 0; const val WALL = 1; const val FLOAT = 2; const val PEG = 3; const val CAMP_FLAT = 4; const val CAMP_FLOAT = 5
    const val KINDS = 6

    /** Where the coil stands on a stone and on the camp's, the flag's pole, the tent. */
    const val COIL_X = -62f; const val COIL_Z = 6f; const val CAMP_COIL_X = -84f; const val CAMP_COIL_Z = 4f
    const val POLE_Z = -34f; const val POLE_H = 112f
    const val TENT_X = -30f; const val TENT_Z = -88f

    fun ledge(pen: Pen, kind: Int) = when (kind) {
        FLAT -> stone(pen, FLAT, 66f, 44f, 0f, 0f, 3)
        WALL -> stone(pen, WALL, 66f, 44f, 0f, 0f, 5)
        FLOAT -> stone(pen, FLOAT, 66f, 44f, 0f, 0f, 7)
        CAMP_FLAT -> stone(pen, FLAT, 100f, 88f, -26f, -46f, 11)
        CAMP_FLOAT -> stone(pen, FLOAT, 100f, 88f, -26f, -46f, 13)
        else -> peg(pen)
    }

    /** The title's ledge: long and shallow, for the tent and a row of six. */
    fun titleLedge(pen: Pen) = stone(pen, FLOAT, 222f, 66f, 14f, -4f, 17)

    /** A flat facet, its normal turned away from (cx, cy, cz). */
    private fun Pen.facet(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, cx: Float, cy: Float, cz: Float, dx: Float, dy: Float, dz: Float,
                          mx: Float, my: Float, mz: Float) {
        val ux = cx - ax; val uy = cy - ay; val uz = cz - az; val vx = dx - bx; val vy = dy - by; val vz = dz - bz
        var nx = uy * vz - uz * vy; var ny = uz * vx - ux * vz; var nz = ux * vy - uy * vx
        val s = if (nx * ((ax + cx) / 2 - mx) + ny * ((ay + cy) / 2 - my) + nz * ((az + cz) / 2 - mz) < 0f) -1f else 1f
        nx *= s; ny *= s; nz *= s
        quad(ax, ay, az, bx, by, bz, cx, cy, cz, dx, dy, dz, nx, ny, nz)
    }

    private fun rough(i: Int, seed: Int): Float { val v = sin(i * 12.9898f + seed * 78.233f) * 43758.547f; return v - kotlin.math.floor(v) }

    /** Half sizes [w] and [d] round ([mid], [back]), shallow so that a rope that droops from its middle soon comes clear; a snow cap that hangs over grey-blue rock. */
    private fun stone(pen: Pen, kind: Int, w: Float, d: Float, mid: Float, back: Float, seed: Int) {
        val n = 14
        // Height, width and middle of each ring down the rock: snow top, snow lip, then rock.
        val ys: FloatArray; val ks: FloatArray; val zs: FloatArray
        when (kind) {
            FLAT -> { ys = floatArrayOf(0f, -1.6f, -1.6f, -6f); ks = floatArrayOf(0.86f, 0.95f, 0.98f, 1.04f); zs = floatArrayOf(0f, 0f, 0f, 0f) }
            WALL -> { ys = floatArrayOf(0f, -3.5f, -4f, -12f, -24f, -44f); ks = floatArrayOf(0.95f, 1.02f, 0.96f, 0.8f, 0.5f, 0.14f); zs = floatArrayOf(0f, 0f, 0f, -8f, -24f, -38f) }
            else -> { ys = floatArrayOf(0f, -3.5f, -4f, -11f, -21f, -36f); ks = floatArrayOf(0.95f, 1.02f, 0.96f, 0.72f, 0.4f, 0.08f); zs = floatArrayOf(0f, 0f, 0f, 0f, 3f, -2f) }
        }
        fun px(i: Int, r: Int) = mid + cos(TAU * (i % n) / n) * w * ks[r] * (0.92f + 0.16f * rough(i % n, seed + max(0, r - 2)))
        fun pz(i: Int, r: Int): Float {
            val z = back + zs[r] + sin(TAU * (i % n) / n) * d * ks[r] * (0.92f + 0.16f * rough(i % n, seed + 40 + max(0, r - 2)))
            return if (kind == WALL) max(z, -40f) else z
        }
        fun py(i: Int, r: Int) = ys[r] - when { r == 1 && kind != FLAT -> 3.5f * rough(i % n, seed + 9); r > 2 -> 4f * rough(i % n, seed + r); else -> 0f }
        pen.paint(Paint.SNOW)
        for (i in 0 until n step 2) pen.quad(mid, 0.3f, back, px(i, 0), 0f, pz(i, 0), px(i + 1, 0), 0f, pz(i + 1, 0), px(i + 2, 0), 0f, pz(i + 2, 0), 0f, 1f, 0f)
        val rock = (ys.size - 1)
        for (r in 0 until rock) for (i in 0 until n) {
            if (r == 0) pen.paint(Paint.SNOW) else pen.paint(Paint.STONE, 0.82f + 0.42f * rough(i + r * 31, seed))
            pen.facet(px(i, r), py(i, r), pz(i, r), px(i + 1, r), py(i + 1, r), pz(i + 1, r), px(i + 1, r + 1), py(i + 1, r + 1), pz(i + 1, r + 1), px(i, r + 1), py(i, r + 1), pz(i, r + 1), mid, -12f, back + zs[r])
        }
        // Boulders with their own snow, at the back so that they never hide a climber.
        val big = kind == FLAT || w > 100f
        for (b in 0 until if (big) 3 else 2) {
            val a = -PI.toFloat() / 2 + (b - 0.8f) * 0.85f; val s = (if (big) 9f else 7f) * (0.8f + 0.5f * rough(b, seed + 5))
            val x = mid + cos(a) * w * 0.86f; val z = max(back + sin(a) * d * 0.82f, if (kind == WALL) -32f else -1000f)
            pen.paint(Paint.STONE); pen.ball(x, s * 0.35f, z, s, s * 0.8f, s * 0.85f, 6, 3)
            pen.paint(Paint.SNOW); pen.ball(x, s * 0.78f, z, s * 0.76f, s * 0.42f, s * 0.68f, 6, 3)
        }
        bolt(pen)
    }

    /** The brass eye that ropes tie to. */
    private fun bolt(pen: Pen) {
        pen.paint(Paint.BRASS)
        pen.tube(0f, 0f, 0f, 0f, 2.4f, 0f, 4f, 3.4f, 8, 2)
    }

    /** A brass piton hanging in the air, its head a plate wide enough for six. */
    private fun peg(pen: Pen) {
        pen.push(); pen.turnX(-PI.toFloat() / 2)
        pen.paint(Paint.BRASS, 1.25f)
        pen.lathe(0f, 0f, 0f, floatArrayOf(-3.6f, 62f, -2.6f, 66f, -0.8f, 66f, 0f, 63f), 4, 20, 1f, 0.7f)
        pen.paint(Paint.BRASS)
        pen.lathe(0f, 0f, 0f, floatArrayOf(-86f, 1f, -74f, 5f, -16f, 9f, -12f, 15f, -7f, 15f, -3.6f, 22f), 6, 10)
        pen.pop()
        pen.paint(Paint.SNOW)
        for (i in 0..2) { val a = 0.7f + i * 2.1f; pen.disc3(cos(a) * 40f, 0.5f, sin(a) * 26f, 9f + 3f * i, 6f + 2f * i) }
        pen.paint(Paint.BRASS)
        // The eye under the plate.
        for (i in 0 until 10) {
            val a = TAU * i / 10; val b = TAU * (i + 1) / 10
            pen.tube(0f, -22f + 13f * cos(a), 13f * sin(a), 0f, -22f + 13f * cos(b), 13f * sin(b), 2.6f, 2.6f, 5)
        }
        bolt(pen)
    }
    /** A level patch of snow. */
    private fun Pen.disc3(x: Float, y: Float, z: Float, rx: Float, rz: Float) { push(); shift(x, y, z); turnX(-PI.toFloat() / 2); disc(0f, 0f, 0f, rx, rz, 8); pop() }

    /** A ridge tent with its door open, guy lines pegged out; its lantern is [lantern]. */
    fun tent(pen: Pen) {
        val w = 44f; val h = 70f; val l = 44f; val n = 4
        // The sides sag a little between ridge and hem.
        fun sag(k: Float) = -7f * sin(k * PI.toFloat())
        for (side in -1..1 step 2) for (j in 0 until n) for (i in 0 until 3) {
            val k0 = j.toFloat() / n; val k1 = (j + 1f) / n; val z0 = l - 2 * l * i / 3; val z1 = l - 2 * l * (i + 1) / 3
            val x0 = side * (w * k0 + sag(k0) * 0.8f); val x1 = side * (w * k1 + sag(k1) * 0.8f); val y0 = h * (1 - k0) + sag(k0) * 0.5f; val y1 = h * (1 - k1) + sag(k1) * 0.5f
            pen.paint(if (j == n - 1) Paint.RED else Paint.CANVAS, if (i == 1) 0.93f else 1f)
            pen.facet(x0, y0, z0, x0, y0, z1, x1, y1, z1, x1, y1, z0, 0f, 20f, 0f)
        }
        // Dark inside, seen between two flaps folded back.
        pen.paint(Paint.INK, 0.8f)
        pen.quad(0f, h - 4f, l - 5f, -w * 0.5f, h * 0.46f, l - 5f, 0f, 0f, l - 5f, w * 0.5f, h * 0.46f, l - 5f, 0f, 0f, 1f)
        pen.quad(-w * 0.5f, h * 0.46f, l - 5f, -w + 3f, 0f, l - 5f, w - 3f, 0f, l - 5f, w * 0.5f, h * 0.46f, l - 5f, 0f, 0f, 1f)
        pen.paint(Paint.CANVAS)
        pen.quad(0f, h * 0.99f, -l + 1f, -w * 0.5f, h * 0.46f, -l + 1f, -w, 0f, -l + 1f, 0f, 0f, -l + 1f, 0f, 0f, -1f)
        pen.quad(0f, h * 0.99f, -l + 1f, w * 0.5f, h * 0.46f, -l + 1f, w, 0f, -l + 1f, 0f, 0f, -l + 1f, 0f, 0f, -1f)
        for (s in -1..1 step 2) {
            pen.paint(Paint.CANVAS)
            pen.facet(0f, h, l, s * w * 0.45f, h * 0.45f, l, s * w * 0.99f, 0f, l + 1f, s * w * 0.62f, 0f, l + 9f, 0f, 20f, 0f)
            pen.paint(Paint.CANVAS, 0.8f)
            pen.facet(0f, h, l, s * w * 0.62f, 0f, l + 9f, s * w * 0.36f, 0f, l + 5f, s * w * 0.2f, h * 0.5f, l + 4f, 0f, 20f, 0f)
        }
        pen.paint(Paint.BRASS)
        pen.tube(0f, 0f, l + 2f, 0f, h + 7f, l + 2f, 1.5f, 1.5f, 6, 2); pen.tube(0f, 0f, -l - 1f, 0f, h + 7f, -l - 1f, 1.5f, 1.5f, 6, 2)
        pen.paint(Paint.ROPE)
        pen.tube(0f, h + 5f, l + 2f, 17f, 0f, l + 32f, 0.8f, 0.8f, 4)
        for (s in -1..1 step 2) for (e in -1..1 step 2) pen.tube(s * w * 0.55f, h * 0.42f, e * l * 0.8f, s * (w + 15f), 0f, e * l * 0.95f, 0.8f, 0.8f, 4)
    }

    /** The lantern on the tent's front pole; [lit] glows, in flat unshaded colour. */
    fun lantern(pen: Pen, lit: Boolean) {
        pen.paint(Paint.BRASS)
        pen.tube(0f, 0f, 0f, 0f, 2.4f, 0f, 6f, 6f, 8, 3); pen.tube(0f, 13f, 0f, 0f, 17f, 0f, 6.4f, 1.6f, 8, 3); pen.tube(0f, 17f, 0f, 0f, 23f, 0f, 0.7f, 0.7f, 4)
        if (lit) { pen.shade = false; pen.paint(Paint.YELLOW, 1f, 0.35f) } else pen.paint(Paint.INK, 1f, 0.12f)
        pen.tube(0f, 2.4f, 0f, 0f, 13f, 0f, if (lit) 5.4f else 4.8f, if (lit) 5.4f else 4.8f, 8)
        if (lit) {
            // Rays of paper round it, in place of a glow.
            pen.paint(Paint.YELLOW)
            for (i in 0 until 8) { val a = TAU * (i + 0.5f) / 8; val c = cos(a); val s = sin(a)
                pen.quad(c * 10f - s * 1.4f, 8f + s * 10f + c * 1.4f, 0f, c * 17f, 8f + s * 17f, 0f, c * 17f, 8f + s * 17f, 0f, c * 10f + s * 1.4f, 8f + s * 10f - c * 1.4f, 0f, 0f, 0f, 1f) }
        }
        pen.shade = true
    }

    /** A flag's pole; its pennant is alive and drawn elsewhere. */
    fun pole(pen: Pen) {
        pen.paint(Paint.CANVAS); pen.tube(0f, -2f, 0f, 0f, POLE_H, 0f, 1.7f, 1.3f, 6)
        pen.paint(Paint.BRASS); pen.ball(0f, POLE_H + 1.6f, 0f, 3.2f, 3.2f, 3.2f, 8, 4); pen.tube(0f, 0f, 0f, 0f, 5f, 0f, 5f, 2.4f, 8, 2)
    }

    /** [loops] turns of rope, the meter: one a `coilLoop`. */
    fun coil(pen: Pen, loops: Int) {
        val n = 12; val xyz = FloatArray((n + 1) * 3); val tone = ByteArray(n)
        val tones = floatArrayOf(Paint.ROPE.r, Paint.ROPE.g, Paint.ROPE.b, Paint.ROPE.r * DARK, Paint.ROPE.g * DARK, Paint.ROPE.b * DARK)
        for (k in 0 until loops) {
            val rad = 14.5f + 1.8f * rough(k, 3); val ox = 2.4f * (rough(k, 5) - 0.5f); val oz = 2.4f * (rough(k, 6) - 0.5f)
            for (i in 0..n) { val a = TAU * i / n + k; xyz[i * 3] = ox + cos(a) * rad; xyz[i * 3 + 1] = 2.2f + k * 3.7f; xyz[i * 3 + 2] = oz + sin(a) * rad }
            pen.cord(xyz, n + 1, 2.4f, 4, TAU / 8, tone, tones)
        }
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

    /** The second strand of a rope is this much darker than the first (art bible, section 2). */
    const val DARK = 0.35f
}
