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
    Fall;

    companion object {
        /** The mark of each expedition that has one so far; the others are as they were. */
        fun of(level: Level): Mark? = when (level.id) { 4 -> Saw; 6 -> Fall; else -> null }
    }
}

/** Builds the blocks of a [mark]. Its random numbers are its own: nothing else of the mountain changes with it. */
internal class Marks(private val level: Level, private val mark: Mark, private val shelves: List<Shelf>, private val airy: (P3, Float) -> Boolean) {
    private val rnd = Random(level.seed * 7919L + 4242)
    private fun r(a: Float, b: Float) = a + (b - a) * rnd.nextFloat()
    val blocks = ArrayList<Block>()
    /** Highest points, for the grid and for what must not be planed off as too thin. */
    val tips = ArrayList<P3>()
    /** The teeth that carry blown snow: the tip, and the way down along the back. Too fine for the skin, [Trim] draws them. */
    val beaks = ArrayList<Pair<P3, P3>>()
    /** Whether the horn of peak [i] gives way to the mark. */
    fun replaces(tip: P3) = when (mark) { Mark.Saw -> tip.y > 0.40f; Mark.Fall -> abs(tip.x) < 0.10f }

    /** Every rope a player could think of here, on the way or not: between any two ledges less than 45 cm apart. */
    private val ropes: List<List<P3>> by lazy { val l = level.ledges; l.indices.flatMap { i -> (i + 1 until l.size).filter { l[it].at.to(l[i].at) < 0.45f }.map { j -> val c = level.rope(l[i].key, l[j].key); List(41) { c.at(it / 40f) } } } }

    init { when (mark) { Mark.Saw -> saw(); Mark.Fall -> fall() } }

    private fun saw() {
        val high = floatArrayOf(0.665f, 0.725f, 0.765f, 0.80f, 0.765f, 0.72f, 0.675f); val n = high.size; val w = 0.122f; val x0 = -0.425f
        for (i in 0 until n) {
            val tip = P3(x0 + (i + 0.80f) * w + r(-0.010f, 0.010f), high[i] + r(-0.012f, 0.012f), -0.125f + r(-0.018f, 0.018f)); tips += tip
            val c = Cut(); val thin = r(0.13f, 0.17f); val skew = r(-0.08f, 0.08f); val q = r(0.80f, 0.90f)
            // A long back to windward, under snow; a lee side that hangs over; two faces close together.
            c.through(P3(-1f, q, 0f), tip, 2.4f); c.through(P3(1f, -r(0.20f, 0.28f), 0f), tip + P3(0.006f, 0f, 0f))
            c.through(P3(skew, thin, 1f), tip + P3(0f, 0f, 0.013f)); c.through(P3(skew, thin, -1f), tip - P3(0f, 0f, 0.013f))
            // Its back ends in the notch before the next tooth: the body carries on from there.
            c.through(P3(-1f, r(0.10f, 0.22f), 0f), tip + P3(-w * 1.25f, -0.13f, 0f)); c.plane(0f, 0f, -1f, Shape.BACK); blocks += c.block(0.12f)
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
}
