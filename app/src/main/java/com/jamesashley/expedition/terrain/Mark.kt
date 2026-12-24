package com.jamesashley.expedition.terrain

import com.jamesashley.expedition.sim.Ground
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.rope
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/** The one thing a mountain is known by from its black outline alone. Free Climb will draw from these by seed. */
internal enum class Mark {
    /** A thin crest like a saw, every tooth and its snow leaning downwind, +x. */
    Saw,
    /** A frozen fall: tall columns of ice side by side, the ledges of ice growing out of them. */
    Fall,
    /** A flat-topped plateau cut in two by a gorge that shows the sky, down almost to the snow. */
    Gorge,
    /** Two towers, and nothing between them: only a hand spans it. */
    Towers,
    /** A tall sheer wall whose top stands far out to the left, over the camp. */
    Roof,
    /** One huge horn that bends over to the left like a claw or a new moon, open sky in its bend. */
    Hook;

    companion object {
        /** The mark of each expedition that has one so far; the others are as they were. */
        fun of(level: Level): Mark? = when (level.id) { 2 -> Gorge; 3 -> Towers; 4 -> Saw; 6 -> Fall; 5 -> Hook; 7 -> Roof; else -> null }
    }
}

/** Builds the blocks of a [mark]. Its random numbers are its own: nothing else of the mountain changes with it. */
internal class Marks(private val level: Level, private val mark: Mark, private val shelves: List<Shelf>, private val airy: (P3, Float) -> Boolean) {
    private val rnd = Random(level.seed * 7919L + 4242)
    private fun r(a: Float, b: Float) = a + (b - a) * rnd.nextFloat()
    val blocks = ArrayList<Block>()
    /** Air that belongs to the mark: no rock but what carries a ledge may stand in it. */
    val voids = ArrayList<Block>()
    /** Highest points, for the grid and for what must not be planed off as too thin. */
    val tips = ArrayList<P3>()
    /** The teeth that carry blown snow: the tip, and the way down along the back. Too fine for the skin, [Trim] draws them. */
    val beaks = ArrayList<Pair<P3, P3>>()
    /** Whether the horn of peak [i] gives way to the mark. */
    fun replaces(tip: P3) = when (mark) { Mark.Saw -> tip.y > 0.40f; Mark.Fall -> abs(tip.x) < 0.10f; Mark.Gorge -> true; Mark.Towers, Mark.Roof, Mark.Hook -> tip.y > 0.40f }

    /** Every rope a player could think of here, on the way or not: between any two ledges less than 45 cm apart. */
    private val ropes: List<List<P3>> by lazy { val l = level.ledges; l.indices.flatMap { i -> (i + 1 until l.size).filter { l[it].at.to(l[i].at) < 0.45f }.map { j -> val c = level.rope(l[i].key, l[j].key); List(41) { c.at(it / 40f) } } } }

    init { when (mark) { Mark.Saw -> saw(); Mark.Fall -> fall(); Mark.Gorge -> gorge(); Mark.Towers -> towers(); Mark.Roof -> roof(); Mark.Hook -> hook() } }

    private fun saw() {
        val high = floatArrayOf(0.665f, 0.725f, 0.765f, 0.80f, 0.765f, 0.72f, 0.675f); val n = high.size; val w = 0.122f; val x0 = -0.425f
        for (i in 0 until n) {
            val tip = P3(x0 + (i + 0.80f) * w + r(-0.010f, 0.010f), high[i] + r(-0.012f, 0.012f), -0.125f + r(-0.018f, 0.018f)); tips += tip
            val c = Cut(); val thin = r(0.13f, 0.17f); val skew = r(-0.08f, 0.08f); val q = r(0.80f, 0.90f)
            // Nearly four steps of the skin's grid thick at the tip and not chiselled: thinner ones came and went with where the grid lay.
            // A long back to windward, under snow; a lee side that hangs over; two faces close together.
            c.through(P3(-1f, q, 0f), tip, 2.4f); c.through(P3(1f, -r(0.20f, 0.28f), 0f), tip + P3(0.006f, 0f, 0f))
            c.through(P3(skew, thin, 1f), tip + P3(0f, 0f, 0.0185f)); c.through(P3(skew, thin, -1f), tip - P3(0f, 0f, 0.0185f))
            // Its back ends in the notch before the next tooth: the body carries on from there.
            c.through(P3(-1f, r(0.10f, 0.22f), 0f), tip + P3(-w * 1.25f, -0.13f, 0f)); c.plane(0f, 0f, -1f, Shape.BACK); blocks += c.block(0f)
            beaks += tip to P3(q, 1f, 0f).unit() * -1f
        }
        // The body under the teeth, in three lengths that do not quite line up.
        for ((a, b, h) in listOf(Triple(-0.41f, -0.12f, 0.50f), Triple(-0.17f, 0.20f, 0.60f), Triple(0.13f, 0.42f, 0.53f))) {
            val c = Cut(); val m = P3((a + b) / 2, h, -0.125f + r(-0.012f, 0.012f)); val s = r(-0.08f, 0.08f)
            c.through(P3(s, r(0.20f, 0.28f), 1f), m + P3(0f, 0f, 0.020f), 0.4f); c.through(P3(s, r(0.20f, 0.28f), -1f), m - P3(0f, 0f, 0.020f))
            c.through(P3(-1f, r(0.10f, 0.18f), 0f), P3(a, h, 0f)); c.through(P3(1f, r(0.10f, 0.18f), 0f), P3(b, h, 0f)); c.through(P3(-1f, 0.9f, 0f), P3(a + 0.05f, h, 0f)); c.through(P3(1f, 0.9f, 0f), P3(b - 0.05f, h, 0f)); c.through(P3(r(-0.15f, 0.15f), 1f, 0f), m, 0.6f)
            c.plane(0f, 0f, -1f, Shape.BACK); blocks += c.block(0.5f)
        }
    }

    /** How high a column of [rad] may stand there without coming near one. */
    private fun under(x: Float, z: Float, rad: Float): Float = ropes.minOf { c -> c.minOf { p -> if (hypot(p.x - x, p.z - z) < rad + 0.022f) p.y - 0.024f else 9f } }

    private fun fall() {
        // Row by row toward the player, each lower than the one behind: the pipes of an organ.
        val n = 9
        for ((row, z) in floatArrayOf(-0.085f, -0.030f, 0.028f).withIndex()) for (i in 0 until n) {
            val u = (i - (n - 1) / 2f) / ((n - 1) / 2f); val x = 0.165f * u + (if (row % 2 == 1) 0.018f else 0f) + r(-0.005f, 0.005f)
            val h = floatArrayOf(0.775f, 0.56f, 0.40f)[row] - floatArrayOf(0.10f, 0.10f, 0.08f)[row] * abs(u) + (if (i % 2 == 0) 0.020f else -0.020f) + r(-0.014f, 0.014f)
            pipe(P3(x, h, z + r(-0.006f, 0.006f)), r(0.021f, 0.027f))
        }
        // And under every ledge of ice the fall comes down in front as well, to the snow, but for the ways of ropes.
        for (s in shelves) if (s.spec.ground == Ground.Ice) for (row in 0..1) for (i in -2..2) {
            val at = s.world(0.027f * i + (if (row == 1) 0.013f else 0f) + r(-0.004f, 0.004f), -s.back + 0.012f - 0.036f * row, -0.030f - 0.012f * abs(i) + r(-0.01f, 0.01f)); val rad = r(0.017f, 0.022f)
            var y = at.y; while (y > 0.01f && !airy(P3(at.x, y, at.z), rad + 0.004f)) y -= 0.01f
            if (y <= 0.01f) pipe(at, rad)
        }
        // Rock behind them holds them up.
        val c = Cut(); val m = P3(0f, 0.60f, -0.10f); c.through(P3(0f, 0.16f, 1f), m); c.through(P3(1f, 0.30f, 0f), m + P3(0.10f, 0f, 0f)); c.through(P3(-1f, 0.30f, 0f), m - P3(0.10f, 0f, 0f)); c.through(P3(0.1f, 1f, 0f), m, 0.5f); c.plane(0f, 0f, -1f, Shape.BACK); blocks += c.block()
    }
    /** One column, six-sided, a little wider at the foot, its top broken off aslant. */
    private fun pipe(want: P3, rad: Float) {
        val top = P3(want.x, min(want.y, under(want.x, want.z, rad)), want.z); if (top.y < 0.06f) return
        val c = Cut(); val turn = r(0f, 1f); tips += top
        for (k in 0 until 6) { val a = turn + (k + r(-0.12f, 0.12f)) * PI.toFloat() / 3; c.through(P3(cos(a), 0.022f, sin(a)), top + P3(cos(a), 0f, sin(a)) * (rad * r(0.88f, 1.05f))) }
        c.through(P3(r(-0.45f, 0.45f), 1f, r(0.1f, 0.5f)), top, 0.6f); c.plane(0f, 0f, -1f, Shape.BACK); blocks += c.block(0.10f, Shape.ICE)
    }

    /** A cliff from [a] to [b] and [back] to [front], flat on top at [h], its upright edges broken here and there. */
    private fun cliff(a: Float, b: Float, h: Float, back: Float, front: Float, steep: Float = 0.10f, tilt: Float = 0.04f, fall: Float = 0f) {
        val c = Cut(); val x = (a + b) / 2; val z = (back + front) / 2; fun k() = steep * r(0.7f, 1.4f)
        c.through(P3(fall + r(-tilt, tilt), 1f, r(-0.02f, 0.05f)), P3(x, h, z), 0.7f); c.through(P3(-1f, k(), r(-0.1f, 0.1f)), P3(a, h, z)); c.through(P3(1f, k(), r(-0.1f, 0.1f)), P3(b, h, z))
        c.through(P3(r(-0.10f, 0.10f), k(), 1f), P3(x, h, front)); c.through(P3(r(-0.10f, 0.10f), k(), -1f), P3(x, h, back))
        for (e in intArrayOf(-1, 1)) { val s = r(0.5f, 1.4f); c.through(P3(e.toFloat(), k(), s), P3(if (e < 0) a + 0.025f else b - 0.025f, h, front)) }
        c.plane(0f, 0f, -1f, Shape.BACK); blocks += c.block(); tips += P3(x, h, z)
    }

    private fun gorge() {
        // Both halves were one table once: the same height nearly, the same steps outward.
        cliff(-0.415f, -0.10f, 0.570f, -0.20f, 0.020f); cliff(-0.485f, -0.12f, 0.430f, -0.22f, 0.085f); cliff(-0.52f, -0.13f, 0.215f, -0.21f, 0.120f)
        cliff(-0.12f, 0.345f, 0.640f, -0.21f, -0.015f); cliff(-0.10f, 0.425f, 0.445f, -0.23f, -0.005f); cliff(-0.09f, 0.31f, 0.285f, -0.12f, 0.110f)
        // Down to a thin line above the snow, right through the mountain, along the player's line of sight.
        val c = Cut(); c.through(P3(1f, -0.09f, -0.14f), P3(-0.055f, 0.62f, -0.05f)); c.through(P3(-1f, -0.06f, 0.14f), P3(-0.165f, 0.56f, -0.05f)); c.plane(0f, -1f, 0f, -0.050f); voids += c.block()
    }

    /** A tower with a steep cap: [rad] at the top, wider at the foot, [n] sides. */
    private fun tower(x: Float, z: Float, rad: Float, h: Float, cap: Float, lean: Float) {
        val c = Cut(); val n = 7; val turn = r(0f, 1f); val top = P3(x, h, z)
        for (k in 0 until n) { val a = turn + (k + r(-0.18f, 0.18f)) * 2 * PI.toFloat() / n; val o = P3(cos(a), 0f, sin(a)); c.through(o + P3(0f, r(0.05f, 0.13f), 0f), top + o * (rad * r(0.90f, 1.06f))) }
        val m = 5; val tip = P3(x + lean, h + cap, z)
        for (k in 0 until m) { val a = turn + (k + r(-0.2f, 0.2f)) * 2 * PI.toFloat() / m; val o = P3(cos(a), 0f, sin(a)); val q = top + o * (rad * 0.98f); val s = P3(-o.z, 0f, o.x); var nn = s.cross(tip - q).unit(); if (nn.y < 0) nn = nn * -1f; c.through(nn, q, 0.9f) }
        c.plane(0f, 0f, -1f, Shape.BACK); blocks += c.block(0.8f); tips += tip
    }

    private fun towers() {
        tower(-0.335f, 0.010f, 0.095f, 0.555f, 0.125f, -0.020f); tower(0.205f, -0.070f, 0.115f, 0.640f, 0.140f, 0.022f)
        // One low saddle joins them at the foot.
        cliff(-0.30f, 0.24f, 0.200f, -0.16f, 0.05f, 0.35f, 0.10f)
        // The gap, as wide as an open hand, down to the saddle: what hangs in it hangs from a tower.
        val c = Cut(); c.through(P3(1f, -0.02f, 0f), P3(0.072f, 0.40f, 0f)); c.through(P3(-1f, -0.02f, 0f), P3(-0.212f, 0.40f, 0f)); c.plane(0f, -1f, 0f, -0.225f); voids += c.block()
    }

    /** A block that is the convex [ring] of places (x, y), seen from the front, between [front] and [back] at its middle; snow on what looks up. */
    private fun slab(ring: List<P3>, front: Float, back: Float, rough: Float, lean: Float = 0.10f) {
        val c = Cut(); val m = ring.fold(P3.ZERO) { a, b -> a + b } * (1f / ring.size)
        for (i in ring.indices) { val a = ring[i]; val b = ring[(i + 1) % ring.size]; val d = b - a; if (d.len() < 1e-4f) continue; var q = P3(d.y, -d.x, 0f).unit(); if (((m - a) dot q) > 0) q = q * -1f; c.through(q, a, if (q.y > 0.15f) 0.9f else 0f) }
        c.through(P3(r(-lean, lean), r(0.02f, 0.16f), 1f), P3(m.x, m.y, front)); c.through(P3(r(-lean, lean), r(0f, 0.12f), -1f), P3(m.x, m.y, back)); c.plane(0f, 0f, -1f, Shape.BACK); blocks += c.block(rough)
    }

    private fun hook() {
        // A new moon: the round of the back about [o], the bend about [i], both running out into the tip.
        val o = P3(-0.020f, 0.545f, 0f); val ro = 0.275f; val i = P3(-0.190f, 0.520f, 0f); val ri = 0.161f; val n = 7
        fun on(c: P3, rad: Float, deg: Float) = c + P3(cos(deg * PI.toFloat() / 180), sin(deg * PI.toFloat() / 180), 0f) * rad
        val outer = List(n + 1) { on(o, ro, -12f + 167f * it / n) }; val inner = List(n + 1) { on(i, ri, -12f + 132f * it / n) }
        for (k in 0 until n) {
            val t = k / (n - 1f); val z = -0.085f; val half = 0.075f - 0.048f * t
            // Each piece reaches a little into the one before it.
            val a = if (k == 0) outer[0] else outer[k] + (outer[k - 1] - outer[k]) * 0.12f; val b = if (k == 0) inner[0] else inner[k] + (inner[k - 1] - inner[k]) * 0.12f
            slab(listOf(a, outer[k + 1], inner[k + 1], b), z + half, z - half, if (k < 3) 0.7f else 0.15f, 0.05f); tips += outer[k + 1]
        }
        // What it grows out of.
        slab(listOf(outer[0] + P3(0f, 0.03f, 0f), P3(0.335f, 0.20f, 0f), P3(0.37f, 0f, 0f), P3(-0.20f, 0f, 0f), P3(-0.13f, 0.30f, 0f), inner[0] + P3(0f, 0.03f, 0f)), 0.005f, -0.19f, 1f)
        slab(listOf(P3(-0.02f, 0.335f, 0f), P3(0f, 0f, 0f), P3(-0.42f, 0f, 0f), P3(-0.39f, 0.24f, 0f), P3(-0.30f, 0.31f, 0f)), 0.045f, -0.17f, 1f)
        // The sky in the bend, down to that shoulder.
        val v = Cut(); for (k in 0 until 12) { val d = on(P3.ZERO, 1f, 30f * k + 10f); v.through(d, i + d * (ri * 0.97f)) }; v.plane(0f, 0f, 1f, 0.02f); voids += v.block()
    }

    private fun roof() {
        // The wall, sheer from the snow to the top.
        cliff(-0.215f, 0.40f, 0.685f, -0.22f, -0.045f, 0.03f, 0.01f, 0.09f)
        // The roof: thick where it leaves the wall, its underside rising outward to a blunt prow.
        val c = Cut(); c.through(P3(0.09f, 1f, 0f), P3(-0.30f, 0.720f, -0.10f), 0.8f); c.through(P3(-0.42f, -1f, 0f), P3(-0.215f, 0.360f, 0f)); c.through(P3(-1f, 0.22f, 0.25f), P3(-0.505f, 0.66f, -0.05f)); c.plane(1f, 0f, 0f, -0.05f)
        c.through(P3(-0.16f, 0.08f, 1f), P3(-0.215f, 0.66f, -0.040f)); c.through(P3(-0.15f, 0f, -1f), P3(-0.30f, 0.66f, -0.205f)); blocks += c.block(0.6f); tips += P3(-0.47f, 0.70f, -0.10f); tips += P3(-0.32f, 0.70f, -0.10f)
        // Under it, beside the wall, there is only sky.
        val v = Cut(); v.through(P3(1f, 0f, 0f), P3(-0.225f, 0f, 0f)); v.through(P3(0.42f, 1f, 0f), P3(-0.225f, 0.350f, 0f)); v.plane(0f, -1f, 0f, -0.115f); v.plane(0f, 0f, 1f, 0.30f); voids += v.block()
    }
}
