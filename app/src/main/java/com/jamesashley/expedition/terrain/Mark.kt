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
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** The one thing a mountain is known by from its black outline alone. Free Climb draws from these by seed: [Guise]. */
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
    Hook,
    /** The highest and wildest: burst into splinters that fan out from one root, a cleft down the middle, the tallest needle leaning. */
    Burst;

}

/** What a mountain wears: one mark, or a cross of two, [a] on the left and [b], turned round, on the right. Neither: the plain peak everybody knows. */
internal class Guise(val a: Mark?, val b: Mark? = null) {
    override fun toString() = listOfNotNull(a, b).joinToString("+").ifEmpty { "Plain" }
    companion object {
        /** Expedition 1 is the plain peak, the measure for the others. */
        fun of(level: Level): Guise = when (level.id) {
            0 -> ROUND[Math.floorMod(level.seed, ROUND.size)]
            2 -> Guise(Mark.Gorge); 3 -> Guise(Mark.Towers); 4 -> Guise(Mark.Saw); 5 -> Guise(Mark.Hook); 6 -> Guise(Mark.Fall); 7 -> Guise(Mark.Roof); 8 -> Guise(Mark.Burst); else -> Guise(null)
        }
        /** Free Climb's: from one mountain to the next the seed goes up by one, so fifteen in a row are fifteen different ones. No two neighbours share a mark. */
        val ROUND = listOf(Guise(Mark.Fall), Guise(Mark.Hook, Mark.Burst), Guise(Mark.Saw), Guise(Mark.Roof, Mark.Towers), Guise(null), Guise(Mark.Gorge, Mark.Hook), Guise(Mark.Burst), Guise(Mark.Towers),
            Guise(Mark.Hook, Mark.Hook), Guise(Mark.Gorge), Guise(Mark.Towers, Mark.Roof), Guise(Mark.Hook), Guise(Mark.Burst, Mark.Gorge), Guise(Mark.Roof), Guise(Mark.Burst, Mark.Towers))
    }
}

/** Builds the blocks of a [guise]. Its random numbers are its own: nothing else of the mountain changes with it. */
internal class Marks(private val level: Level, guise: Guise, private val shelves: List<Shelf>, private val airy: (P3, Float) -> Boolean) {
    private val mark = guise.a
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
    fun replaces(tip: P3) = when (mark) { null -> false; Mark.Saw -> tip.y > 0.40f; Mark.Fall -> abs(tip.x) < 0.10f; Mark.Gorge -> true; Mark.Towers, Mark.Roof, Mark.Hook, Mark.Burst -> tip.y > 0.40f }

    /** Every rope a player could think of here, on the way or not: between any two ledges less than 45 cm apart. */
    private val ropes: List<List<P3>> by lazy { val l = level.ledges; l.indices.flatMap { i -> (i + 1 until l.size).filter { l[it].at.to(l[i].at) < 0.45f }.map { j -> val c = level.rope(l[i].key, l[j].key); List(41) { c.at(it / 40f) } } } }

    private fun make(mark: Mark?) { when (mark) { null -> {}; Mark.Saw -> saw(); Mark.Fall -> fall(); Mark.Gorge -> gorge(); Mark.Towers -> towers(); Mark.Roof -> roof(); Mark.Hook -> hook(); Mark.Burst -> burst() } }
    init {
        val b = guise.b
        if (level.id != 0 || mark == null) make(mark)
        // The wind blows one way only, and the fall comes down where its ledges of ice are.
        else if (mark == Mark.Saw || mark == Mark.Fall) make(mark)
        // Turned toward the camp, no two quite the same size.
        else if (b == null) worn((if (level.camp.at.x > 0f) -1 else 1) * r(0.92f, 1.06f), r(0.92f, 1.04f), 0f, 0f) { make(mark) }
        else { val mid = r(-0.03f, 0.03f); worn(r(0.56f, 0.64f), r(0.86f, 1.04f), mid - 0.205f, mid) { make(mark) }; worn(-r(0.56f, 0.64f), r(0.86f, 1.04f), mid + 0.205f, mid, 1f) { make(b) } }
    }

    /** What [go] builds, [sx] times as wide (less than 0: turned round), [sy] times as high and [dx] further right; its air keeps to its own [side] of [mid], when it has one. */
    private fun worn(sx: Float, sy: Float, dx: Float, mid: Float, side: Float = -1f, go: () -> Unit) {
        val nb = blocks.size; val nv = voids.size; val nt = tips.size; go()
        fun turned(b: Block, air: Boolean): Block {
            val c = Cut(); val p = b.p
            for (i in p.indices step Block.STEP) c.plane(p[i] / sx, p[i + 1] / sy, p[i + 2], p[i + 3] + p[i] * dx / sx, p[i + 4])
            if (air && dx != 0f) c.plane(-side, 0f, 0f, -side * mid)
            return c.block(b.rough, b.kind)
        }
        for (i in nb until blocks.size) blocks[i] = turned(blocks[i], false); for (i in nv until voids.size) voids[i] = turned(voids[i], true)
        for (i in nt until tips.size) tips[i] = P3(tips[i].x * sx + dx, tips[i].y * sy, tips[i].z)
    }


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
        val outer = List(n + 1) { on(o, ro, -12f + 155f * it / n) }; val inner = List(n + 1) { on(i, ri, -12f + 121f * it / n) }
        for (k in 0 until n) {
            val t = k / (n - 1f); val z = -0.085f; val half = 0.075f - 0.048f * t
            // Each piece reaches a little into the one before it.
            val a = if (k == 0) outer[0] else outer[k] + (outer[k - 1] - outer[k]) * 0.12f; val b = if (k == 0) inner[0] else inner[k] + (inner[k - 1] - inner[k]) * 0.12f
            slab(listOf(a, outer[k + 1], inner[k + 1], b), z + half, z - half, if (k < 3) 0.7f else 0.15f, 0.05f); tips += outer[k + 1]
        }
        // The point droops.
        val end = P3(-0.312f, 0.612f, 0f); slab(listOf(outer[n] + (outer[n - 1] - outer[n]) * 0.2f, end + P3(-0.004f, 0.006f, 0f), end, inner[n] + (inner[n - 1] - inner[n]) * 0.2f), -0.061f, -0.109f, 0f, 0.03f); tips += end + P3(0.03f, 0.05f, 0f)
        // What it grows out of.
        slab(listOf(outer[0] + P3(0f, 0.03f, 0f), P3(0.335f, 0.20f, 0f), P3(0.37f, 0f, 0f), P3(-0.20f, 0f, 0f), P3(-0.13f, 0.30f, 0f), inner[0] + P3(0f, 0.03f, 0f)), 0.005f, -0.19f, 1f)
        slab(listOf(P3(-0.02f, 0.335f, 0f), P3(0f, 0f, 0f), P3(-0.42f, 0f, 0f), P3(-0.39f, 0.24f, 0f), P3(-0.30f, 0.31f, 0f)), 0.045f, -0.17f, 1f)
        // The sky in the bend, down to that shoulder.
        val v = Cut(); for (k in 0 until 12) { val d = on(P3.ZERO, 1f, 30f * k + 10f); v.through(d, i + d * (ri * 0.97f)) }; v.plane(0f, 0f, 1f, 0.02f); voids += v.block()
    }

    private fun burst() {
        // Each splinter: where it leaves the ground, how far it leans, how long, how wide at the foot and at its broken end, how far back.
        fun shard(x: Float, deg: Float, long: Float, w0: Float, w1: Float, z: Float, deep: Float, bite: Float) {
            val a = deg * PI.toFloat() / 180; val d = P3(sin(a), cos(a), 0f); val s = P3(cos(a), -sin(a), 0f); val foot = P3(x, 0f, 0f) - d * 0.05f; val top = P3(x, 0f, 0f) + d * long
            // Broken off aslant, with one long corner.
            slab(listOf(foot - s * w0, top - s * w1 - d * max(bite, 0f), top + s * (w1 * (if (bite > 0f) 0.55f else -0.55f)), top + s * w1 + d * min(bite, 0f), foot + s * w0), z + deep, z - deep, 0.6f, 0.08f)
            tips += top; tips += top - d * 0.12f
        }
        shard(-0.17f, -21f, 0.655f, 0.090f, 0.026f, -0.060f, 0.050f, 0.070f)
        shard(-0.095f, -9f, 0.890f, 0.105f, 0.030f, -0.105f, 0.055f, 0.110f)
        shard(0.060f, 5f, 0.610f, 0.080f, 0.026f, -0.120f, 0.050f, -0.060f)
        shard(0.115f, 15f, 0.800f, 0.090f, 0.028f, -0.085f, 0.050f, -0.090f)
        shard(0.180f, 31f, 0.610f, 0.080f, 0.024f, -0.110f, 0.045f, -0.060f)
        // The root they all burst from.
        slab(listOf(P3(-0.36f, 0f, 0f), P3(-0.31f, 0.26f, 0f), P3(-0.20f, 0.36f, 0f), P3(-0.04f, 0.31f, 0f), P3(0.02f, 0f, 0f)), 0.030f, -0.18f, 1f); slab(listOf(P3(-0.10f, 0f, 0f), P3(-0.08f, 0.30f, 0f), P3(0.20f, 0.38f, 0f), P3(0.33f, 0.24f, 0f), P3(0.37f, 0f, 0f)), 0.010f, -0.19f, 1f)
        // The cleft: sky between the needle and the rest.
        val c = Cut(); c.through(P3(1f, -0.10f, 0f), P3(0.030f, 0.50f, 0f)); c.through(P3(-1f, -0.16f, 0f), P3(-0.108f, 0.50f, 0f)); c.plane(0f, -1f, 0f, -0.375f); c.plane(0f, 0f, 1f, 0.05f); voids += c.block()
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
