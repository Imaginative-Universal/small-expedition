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
    Burst,
    /** Only in Free Climb: a great arch with the sky in it. */
    Arch,
    /** Only in Free Climb: a boulder as big as a house on a neck of rock. */
    Balance,
    /** Only in Free Climb: giant stairs from one side up to the other. */
    Stairs;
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
        /**
         * Free Climb's: from one mountain to the next the seed goes up by one, so fifteen in a row are fifteen different ones; none is
         * one of the eight, and no two neighbours share a mark. A new player's first mountain is number 2 of them: the arch, the most surprising.
         */
        val ROUND = listOf(Guise(Mark.Arch, Mark.Roof), Guise(Mark.Towers, Mark.Gorge), Guise(Mark.Arch), Guise(Mark.Hook, Mark.Hook), Guise(Mark.Roof, Mark.Towers), Guise(Mark.Balance), Guise(Mark.Gorge, Mark.Hook), Guise(Mark.Stairs),
            Guise(Mark.Burst, Mark.Towers), Guise(Mark.Roof, Mark.Roof), Guise(Mark.Balance, Mark.Gorge), Guise(Mark.Hook, Mark.Burst), Guise(Mark.Arch, Mark.Towers), Guise(Mark.Stairs, Mark.Hook), Guise(Mark.Balance, Mark.Burst))
    }
}

/** Builds the blocks of a [guise]. Its random numbers are its own: nothing else of the mountain changes with it. */
internal class Marks(private val level: Level, guise: Guise, private val shelves: List<Shelf>, private val airy: (P3, Float) -> Boolean) {
    private val mark = guise.a
    /** Nothing of a mark stands higher: from the seat the goal's flag tops the mountain. */
    private val lid = Shape.lid(level)
    private val rnd = Random(level.seed * 7919L + 4242)
    private fun r(a: Float, b: Float) = a + (b - a) * rnd.nextFloat()
    val blocks = ArrayList<Block>()
    /** Air that belongs to the mark: no rock but what carries a ledge may stand in it. */
    val voids = ArrayList<Block>()
    /** Rock that hangs in the mark's own air: nothing but the ways of ropes cuts it. */
    val wedged = ArrayList<Block>()
    /** Highest points, for the grid and for what must not be planed off as too thin. */
    val tips = ArrayList<P3>()
    /** The teeth that carry blown snow: the tip, and the way down along the back. Too fine for the skin, [Trim] draws them. */
    val beaks = ArrayList<Pair<P3, P3>>()
    /** Whether the horn of peak [i] gives way to the mark. */
    fun replaces(tip: P3) = when (mark) { null -> false; Mark.Saw -> tip.y > 0.40f; Mark.Fall -> abs(tip.x) < 0.10f; Mark.Gorge -> true; Mark.Towers, Mark.Roof, Mark.Hook, Mark.Burst, Mark.Arch, Mark.Balance, Mark.Stairs -> tip.y > 0.40f }

    /** Every rope a player could think of here, on the way or not: between any two ledges less than 45 cm apart. */
    private val ropes: List<List<P3>> by lazy { val l = level.ledges; l.indices.flatMap { i -> (i + 1 until l.size).filter { l[it].at.to(l[i].at) < 0.45f }.map { j -> val c = level.rope(l[i].key, l[j].key); List(41) { c.at(it / 40f) } } } }

    private fun make(mark: Mark?) { when (mark) { null -> {}; Mark.Saw -> saw(); Mark.Fall -> fall(); Mark.Gorge -> gorge(); Mark.Towers -> towers(); Mark.Roof -> roof(); Mark.Hook -> if (level.id == 0) hook() else worn(1f, 1f, 0f, 0f) { hook() }; Mark.Burst -> burst(); Mark.Arch -> arch(); Mark.Balance -> balance(); Mark.Stairs -> stairs() } }
    init {
        val b = guise.b
        if (level.id != 0 || mark == null) make(mark)
        // The wind blows one way only, and the fall comes down where its ledges of ice are.
        else if (mark == Mark.Saw || mark == Mark.Fall) make(mark)
        // Turned toward the camp, no two quite the same size.
        else if (b == null) worn((if (level.camp.at.x > 0f) -1 else 1) * r(0.92f, 1.06f), r(0.92f, 1.04f), 0f, 0f) { make(mark) }
        else { val mid = r(-0.03f, 0.03f); worn(r(0.56f, 0.64f), r(0.86f, 1.04f), mid - 0.205f, mid) { make(mark) }; worn(-r(0.56f, 0.64f), r(0.86f, 1.04f), mid + 0.205f, mid, 1f) { make(b) } }
    }

    /** What [go] builds, [sx] times as wide (less than 0: turned round), [high] times as high, or as high as the flag lets it, and [dx] further right; its air keeps to its own [side] of [mid], when it has one. */
    private fun worn(sx: Float, high: Float, dx: Float, mid: Float, side: Float = -1f, go: () -> Unit) {
        val nb = blocks.size; val nv = voids.size; val nw = wedged.size; val nt = tips.size; go()
        fun turned(b: Block, sy: Float, air: Boolean): Block {
            val c = Cut(); val p = b.p
            for (i in p.indices step Block.STEP) c.plane(p[i] / sx, p[i + 1] / sy, p[i + 2], p[i + 3] + p[i] * dx / sx, p[i + 4])
            if (air && dx != 0f) c.plane(-side, 0f, 0f, -side * mid)
            return c.block(b.rough, b.kind)
        }
        val top = (nt until tips.size).maxOfOrNull { tips[it].y } ?: 0f; val sy = min(high, (lid - 0.008f) / max(top, 0.01f))
        for (i in nb until blocks.size) blocks[i] = turned(blocks[i], sy, false); for (i in nv until voids.size) voids[i] = turned(voids[i], sy, true); for (i in nw until wedged.size) wedged[i] = turned(wedged[i], sy, false)
        for (i in nt until tips.size) tips[i] = P3(tips[i].x * sx + dx, tips[i].y * sy, tips[i].z)
    }


    private fun saw() {
        val high = floatArrayOf(0.535f, 0.560f, 0.585f, 0.608f, 0.630f, 0.650f, 0.575f); val n = high.size; val w = 0.122f; val x0 = -0.425f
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
        for ((a, b, h) in listOf(Triple(-0.41f, -0.12f, 0.385f), Triple(-0.17f, 0.20f, 0.430f), Triple(0.13f, 0.42f, 0.420f))) {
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
        // The tallest stand as a crown on both sides of the middle, lower toward the goal.
        val n = 9; val crown = floatArrayOf(0.590f, 0.622f, 0.606f, 0.644f, 0.618f, 0.638f, 0.600f, 0.612f, 0.572f)
        for ((row, z) in floatArrayOf(-0.085f, -0.030f, 0.028f).withIndex()) for (i in 0 until n) {
            val u = (i - (n - 1) / 2f) / ((n - 1) / 2f); val x = 0.165f * u + (if (row % 2 == 1) 0.018f else 0f) + r(-0.005f, 0.005f)
            val h = if (row == 0) crown[i] + r(-0.004f, 0.004f) else floatArrayOf(0f, 0.50f, 0.37f)[row] - floatArrayOf(0f, 0.12f, 0.08f)[row] * abs(u) + (if (i % 2 == 0) 0.020f else -0.020f) + r(-0.014f, 0.014f)
            pipe(P3(x, h, z + r(-0.006f, 0.006f)), r(0.021f, 0.027f))
        }
        // And under every ledge of ice the fall comes down in front as well, to the snow, but for the ways of ropes.
        for (s in shelves) if (s.spec.ground == Ground.Ice) for (row in 0..1) for (i in -2..2) {
            val at = s.world(0.027f * i + (if (row == 1) 0.013f else 0f) + r(-0.004f, 0.004f), -s.back + 0.012f - 0.036f * row, -0.030f - 0.012f * abs(i) + r(-0.01f, 0.01f)); val rad = r(0.017f, 0.022f)
            var y = at.y; while (y > 0.01f && !airy(P3(at.x, y, at.z), rad + 0.004f)) y -= 0.01f
            if (y <= 0.01f) pipe(at, rad)
        }
        // Expedition 6 was one broad block in outline: a notch between the horn on the left and the pipes, open to the sky, along the player's line of sight.
        if (level.id == 6) { val c = Cut(); val sight = -0.16f; c.through(P3(1f, -0.20f, sight), P3(-0.120f, 0.420f, -0.10f)); c.through(P3(-1f, -0.24f, -sight), P3(-0.148f, 0.420f, -0.10f)); c.plane(0f, -1f, 0f, -0.420f); voids += c.block() }
        // Rock behind them holds them up.
        val c = Cut(); val m = P3(0f, 0.51f, -0.10f); c.through(P3(0f, 0.16f, 1f), m); c.through(P3(1f, 0.30f, 0f), m + P3(0.10f, 0f, 0f)); c.through(P3(-1f, 0.30f, 0f), m - P3(0.10f, 0f, 0f)); c.through(P3(0.1f, 1f, 0f), m, 0.5f); c.plane(0f, 0f, -1f, Shape.BACK); blocks += c.block()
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

    /**
     * Beds of rock one on the other from the snow to [top]: hard ones that stand out, broken into blocks, and soft ones between them,
     * worn back; all with the one slope the whole mountain has. [left], [right]: how far they reach at a height.
     */
    private fun beds(top: Float, left: (Float) -> Float, right: (Float) -> Float) {
        val slope = 0.055f; var y = 0f; var odd = false
        fun front(h: Float) = 0.110f - 0.215f * h
        fun back(h: Float) = -0.235f + 0.06f * h
        while (y < top - 0.02f) {
            val h = min(if (y == 0f) 0.105f else r(0.060f, 0.088f), top - y); val a = left(y + h / 2); val b = right(y + h / 2); val soft = r(0.020f, 0.028f)
            // The hard bed: one to three blocks, a crack between them, no two broken off alike.
            val parts = if (b - a > 0.30f) 3 else if (b - a > 0.15f) 2 else 1; var x = a
            for (i in 0 until parts) {
                val to = if (i == parts - 1) b else a + (b - a) * ((i + 1f) / parts + (if (odd) 0.07f else -0.07f)); val c = Cut(); val last = y + h >= top - 0.02f
                val up = h - soft * (if (last) 0f else 1f) + (if (last) r(-0.035f, 0.012f) else r(-0.006f, 0.004f)); val m = (x + to) / 2; val out = front(y) + r(-0.014f, 0.014f)
                c.through(P3(slope, 1f, 0.02f), P3(0f, y + up, 0f), 0.9f); c.through(P3(-slope, -1f, 0f), P3(0f, y - 0.004f, 0f))
                c.through(P3(-1f, r(0.02f, 0.14f), r(-0.15f, 0.15f)), P3(x + (if (i > 0) 0.005f else 0f), y + h, 0f)); c.through(P3(1f, r(0.02f, 0.14f), r(-0.15f, 0.15f)), P3(to - (if (i < parts - 1) 0.005f else 0f), y + h, 0f))
                c.through(P3(r(-0.12f, 0.12f), r(0.02f, 0.10f), 1f), P3(m, y + h, out)); c.through(P3(r(-0.1f, 0.1f), 0.05f, -1f), P3(m, y + h, back(y)))
                // A corner knocked off, at the rim more of it.
                val e = if (rnd.nextBoolean()) 1f else -1f; c.through(P3(e, if (last) 0.8f else 0.15f, 0.9f), P3(if (e > 0) to - 0.022f else x + 0.022f, y + h - (if (last) 0.012f else 0f), out - 0.004f), if (last) 0.5f else 0f)
                blocks += c.block(0.45f); if (last) tips += P3(m, y + h, -0.08f); x = to
            }
            // The soft one: all of one piece, two fingers back.
            if (y + h < top - 0.02f) { val c = Cut(); val s = 0.020f; c.through(P3(slope, 1f, 0f), P3(0f, y + h + 0.006f, 0f)); c.plane(-1f, 0f, 0f, -(a + s)); c.plane(1f, 0f, 0f, b - s); c.plane(0f, 0f, 1f, front(y) - s); c.plane(0f, 0f, -1f, -(back(y) + s)); blocks += c.block(0.3f) }
            y += h; odd = !odd
        }
    }

    private fun gorge() {
        // Both halves were one mountain once: the same beds with the same slope, worn away in steps to the outside; behind the goal the highest is left.
        beds(0.485f, { y -> if (y < 0.12f) -0.52f else if (y < 0.26f) -0.485f else if (y < 0.40f) -0.45f else -0.405f }, { -0.10f })
        beds(0.685f, { y -> if (level.id == 2 && y > 0.60f) -0.045f else -0.20f }, { y -> if (y < 0.20f) 0.43f else if (y < 0.36f) 0.40f else if (y < 0.47f) 0.355f else if (y < 0.60f) 0.215f else 0.085f })
        // The gorge: down to a thin line above the snow, in bends, along the player's line of sight.
        val ys = floatArrayOf(0.045f, 0.19f, 0.33f, 0.47f, 0.80f); val mid = floatArrayOf(-0.170f, -0.148f, -0.188f, -0.158f, -0.170f); val half = floatArrayOf(0.012f, 0.019f, 0.027f, 0.040f, 0.066f); val z = -0.05f; val sight = -0.176f
        for (i in 0 until ys.size - 1) {
            val c = Cut(); val d = ys[i + 1] - ys[i]
            c.through(P3(1f, -((mid[i + 1] + half[i + 1]) - (mid[i] + half[i])) / d, sight), P3(mid[i] + half[i], ys[i], z)); c.through(P3(-1f, ((mid[i + 1] - half[i + 1]) - (mid[i] - half[i])) / d, -sight), P3(mid[i] - half[i], ys[i], z))
            c.plane(0f, -1f, 0f, -ys[i] + 0.002f); if (i < ys.size - 2) c.plane(0f, 1f, 0f, ys[i + 1] + 0.002f); voids += c.block()
        }
        // On expedition 2 the high field on the right was one green face: a gully runs down it, dark, and beside it snow lies in a couloir.
        if (level.id == 2) {
            val g = Cut(); g.through(P3(1f, -0.12f, -0.24f), P3(0.214f, 0.400f, 0f)); g.through(P3(-1f, 0.04f, 0.24f), P3(0.178f, 0.400f, 0f)); g.through(P3(0.2f, -1f, 0.5f), P3(0.195f, 0.300f, 0f)); g.plane(0f, 0f, -1f, 0.075f); voids += g.block()
            // A shallow couloir in the cliff, narrow above, on a shelf of rock; the snow lies in it, on the shelf, and thins upward.
            val c = Cut(); c.through(P3(-1f, 0.40f, 0f), P3(0.048f, 0.345f, 0f)); c.through(P3(1f, 0.11f, 0f), P3(0.141f, 0.345f, 0f)); c.through(P3(0.08f, -1f, -0.30f), P3(0.095f, 0.345f, 0.012f)); c.through(P3(0.10f, 0f, -1f), P3(0.095f, 0.400f, -0.029f)); voids += c.block()
            val w = Cut(); w.through(P3(0.30f, 0.42f, 1f), P3(0.114f, 0.385f, -0.010f), 0f); w.through(P3(-0.60f, 0.36f, 1f), P3(0.114f, 0.385f, -0.010f), 0f); w.through(P3(-1f, 0.38f, 0f), P3(0.086f, 0.345f, 0f), 0f); w.through(P3(1f, 0.28f, 0f), P3(0.146f, 0.345f, 0f), 0f); w.plane(0f, -1f, 0f, -0.338f); w.plane(0f, 0f, -1f, 0.045f); wedged += w.block(0.12f, Shape.SNOW)
            val h = Cut(); h.through(P3(-0.28f, 0.85f, 0.50f), P3(0.100f, 0.369f, -0.004f), 0f); h.through(P3(-0.1f, 0.25f, 1f), P3(0.095f, 0.352f, 0.006f), 0f); h.through(P3(-1f, 0.2f, 0f), P3(0.046f, 0.345f, 0f), 0f); h.through(P3(1f, 0.3f, 0f), P3(0.140f, 0.345f, 0f), 0f); h.plane(0f, -1f, 0f, -0.338f); h.plane(0f, 0f, -1f, 0.045f); wedged += h.block(0.12f, Shape.SNOW)
        }
        // A block that fell in and stuck.
        val at = P3(-0.166f, 0.452f, -0.045f); val c = Cut(); val turn = 0.42f
        for ((k, w) in floatArrayOf(0.050f, 0.036f, 0.054f, 0.040f).withIndex()) { val g = turn + k * PI.toFloat() / 2; c.through(P3(cos(g), sin(g), r(-0.12f, 0.12f)), at + P3(cos(g), sin(g), 0f) * w, if (sin(g) > 0.5f) 0.9f else 0f) }
        c.through(P3(0.75f, 0.70f, 0.2f), at + P3(0.036f, 0.030f, 0f)); c.through(P3(0.15f, 0.1f, 1f), at + P3(0f, 0f, 0.042f)); c.through(P3(-0.1f, 0f, -1f), at - P3(0f, 0f, 0.050f)); wedged += c.block(0.3f)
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
        // Pointed caps, the left one's beside the flag.
        tower(-0.325f, 0.000f, 0.105f, 0.468f, 0.186f, -0.012f); tower(0.205f, -0.070f, 0.110f, 0.420f, 0.200f, 0.030f)
        // The goal is on the left one: that is the higher by far.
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
        // Expedition 8, made for its ledges: the goal in the middle with the pulley before a clear wall, the needle beside its flag, away from the cloth;
        // splinters fan out to both sides, and from the cloth to the ridge there is only sky, with the rope across it.
        if (level.id == 8) {
            shard(-0.215f, -43f, 0.430f, 0.075f, 0.018f, -0.085f, 0.045f, 0.060f)
            shard(-0.175f, -25f, 0.590f, 0.085f, 0.020f, -0.060f, 0.048f, 0.090f)
            shard(-0.130f, -10f, 0.676f, 0.100f, 0.030f, -0.085f, 0.052f, 0.130f)
            shard(0.195f, 9f, 0.665f, 0.095f, 0.028f, -0.085f, 0.052f, -0.130f)
            shard(0.235f, 24f, 0.650f, 0.085f, 0.024f, -0.110f, 0.048f, -0.090f)
            slab(listOf(P3(-0.36f, 0f, 0f), P3(-0.31f, 0.24f, 0f), P3(-0.20f, 0.42f, 0f), P3(-0.03f, 0.44f, 0f), P3(0.03f, 0f, 0f)), 0.020f, -0.18f, 1f); slab(listOf(P3(-0.10f, 0f, 0f), P3(-0.08f, 0.30f, 0f), P3(0.20f, 0.37f, 0f), P3(0.36f, 0.26f, 0f), P3(0.40f, 0f, 0f)), 0.010f, -0.19f, 1f)
            val c = Cut(); c.through(P3(1f, -0.24f, 0f), P3(0.170f, 0.50f, 0f)); c.through(P3(-1f, -0.10f, 0f), P3(-0.005f, 0.50f, 0f)); c.plane(0f, -1f, 0f, -0.375f); c.plane(0f, 0f, 1f, 0.02f); voids += c.block()
            return
        }
        // The needle stands beside the flag, away from its cloth; the others fan out from it.
        shard(-0.205f, -27f, 0.480f, 0.085f, 0.024f, -0.050f, 0.048f, 0.060f)
        shard(-0.200f, -12.5f, 0.663f, 0.095f, 0.032f, -0.095f, 0.050f, 0.140f)
        shard(0.060f, 6f, 0.560f, 0.078f, 0.024f, -0.120f, 0.050f, -0.110f)
        shard(0.125f, 17f, 0.660f, 0.092f, 0.028f, -0.085f, 0.050f, -0.125f)
        shard(0.180f, 36f, 0.540f, 0.080f, 0.024f, -0.110f, 0.045f, -0.060f)
        // The root they all burst from.
        slab(listOf(P3(-0.36f, 0f, 0f), P3(-0.31f, 0.26f, 0f), P3(-0.20f, 0.36f, 0f), P3(-0.04f, 0.31f, 0f), P3(0.02f, 0f, 0f)), 0.030f, -0.18f, 1f); slab(listOf(P3(-0.10f, 0f, 0f), P3(-0.08f, 0.30f, 0f), P3(0.20f, 0.38f, 0f), P3(0.33f, 0.24f, 0f), P3(0.37f, 0f, 0f)), 0.010f, -0.19f, 1f)
        // The cleft: sky between the needle and the rest.
        val c = Cut(); c.through(P3(1f, -0.10f, 0f), P3(0.030f, 0.50f, 0f)); c.through(P3(-1f, -0.16f, 0f), P3(-0.108f, 0.50f, 0f)); c.plane(0f, -1f, 0f, -0.375f); c.plane(0f, 0f, 1f, 0.05f); voids += c.block()
    }

    private fun arch() {
        // Half a ring and more, thick at the feet; its middle [c] high, so that the climb's ledges stand below the light.
        val c = P3(-0.02f, 0.455f, 0f); val n = 9; fun on(rad: Float, k: Int): P3 { val a = (-25f + 230f * k / n) * PI.toFloat() / 180; return c + P3(cos(a) * rad * 1.12f, sin(a) * rad, 0f) }
        val outer = List(n + 1) { on(0.325f + r(-0.014f, 0.014f), it) }; val inner = List(n + 1) { on(0.175f + r(-0.008f, 0.008f), it) }
        for (k in 0 until n) { val a = outer[k] + (outer[max(k - 1, 0)] - outer[k]) * 0.1f; val b = inner[k] + (inner[max(k - 1, 0)] - inner[k]) * 0.1f; val half = 0.075f - 0.025f * sin(PI.toFloat() * (k + 0.5f) / n); slab(listOf(a, outer[k + 1], inner[k + 1], b), -0.085f + half, -0.085f - half, 0.5f, 0.05f); tips += outer[k + 1]; tips += inner[k + 1] }
        slab(listOf(P3(-0.43f, 0f, 0f), P3(-0.39f, 0.36f, 0f), P3(-0.20f, 0.33f, 0f), P3(0.03f, 0.27f, 0f), P3(0.03f, 0f, 0f)), 0.020f, -0.19f, 1f); slab(listOf(P3(-0.05f, 0f, 0f), P3(-0.05f, 0.27f, 0f), P3(0.17f, 0.32f, 0f), P3(0.36f, 0.36f, 0f), P3(0.41f, 0f, 0f)), 0.005f, -0.19f, 1f)
        val v = Cut(); for (k in 0 until 12) { val d = P3(cos(k * PI.toFloat() / 6), sin(k * PI.toFloat() / 6), 0f); v.through(d, c + P3(d.x * 0.185f, d.y * 0.165f, 0f)) }; v.plane(0f, 0f, 1f, 0.03f); voids += v.block()
    }

    private fun balance() {
        slab(listOf(P3(-0.42f, 0f, 0f), P3(-0.36f, 0.25f, 0f), P3(-0.16f, 0.38f, 0f), P3(0.14f, 0.40f, 0f), P3(0.34f, 0.27f, 0f), P3(0.41f, 0f, 0f)), 0.010f, -0.20f, 1f)
        // The neck, worn thin, and the boulder.
        slab(listOf(P3(-0.085f, 0.34f, 0f), P3(-0.036f, 0.47f, 0f), P3(-0.050f, 0.56f, 0f), P3(0.062f, 0.56f, 0f), P3(0.044f, 0.47f, 0f), P3(0.085f, 0.34f, 0f)).let { listOf(it[0], it[1], it[4], it[5]) }, -0.035f, -0.125f, 0.3f); slab(listOf(P3(-0.036f, 0.462f, 0f), P3(-0.060f, 0.58f, 0f), P3(0.070f, 0.58f, 0f), P3(0.044f, 0.462f, 0f)), -0.035f, -0.125f, 0.3f)
        val c = P3(0.012f, 0.665f, 0f); val ring = List(8) { val a = (it + r(-0.18f, 0.18f)) * PI.toFloat() / 4 + 0.3f; c + P3(cos(a) * 0.215f, sin(a) * 0.128f, 0f) }; slab(ring, 0.030f, -0.185f, 0.9f, 0.14f); tips += ring; tips += P3(0f, 0.56f, 0f)
        for (e in intArrayOf(-1, 1)) { val v = Cut(); v.through(P3(-e.toFloat(), 0f, 0f), P3(0.004f + e * 0.052f, 0f, 0f)); v.plane(e.toFloat(), 0f, 0f, 0.24f); v.plane(0f, -1f, 0f, -0.425f); v.through(P3(-e * 0.28f, 1f, 0f), P3(e * 0.05f, 0.545f, 0f)); v.plane(0f, 0f, 1f, 0.02f); voids += v.block() }
    }

    private fun stairs() {
        val h = floatArrayOf(0.250f, 0.375f, 0.500f, 0.640f, 0.800f); for (i in h.indices) { val a = -0.42f + 0.158f * i; cliff(a - (if (i > 0) 0.02f else 0f), a + 0.168f, h[i] + r(-0.012f, 0.012f), -0.21f + 0.01f * i, 0.030f - 0.022f * i, 0.035f, 0.05f, -0.10f) }
    }

    private fun roof() {
        // The wall, sheer from the snow to the top.
        cliff(-0.215f, 0.40f, 0.560f, -0.22f, -0.045f, 0.03f, 0.01f, 0.09f)
        // A real peak stands on it, right behind the flag.
        tower(0.030f, -0.135f, 0.115f, 0.560f, 0.122f, 0.004f)
        // The roof: thick where it leaves the wall, its underside rising outward to a blunt prow.
        // On expedition 7 it is a prow, the crane the pulley seems to hang from: it leaves the wall 13 cm thick, runs out to a point that leans up a little,
        // and there is air between it and the ledge below. No plane of its face is as large as that ledge: one large calm one drew the eye from the pulley.
        if (level.id == 7) {
            val slope = 0.22f; val under = 0.95f; val root = P3(-0.205f, 0.592f, 0f); val low = P3(-0.205f, 0.460f, 0f)
            /** One length of it, from [right] to [left] (x at mid height), its face turned by [yaw] and [pitch] about [at]; the lower part of the face turned under. */
            fun length(right: Float, left: Float, yaw: Float, pitch: Float, at: P3, back: Float, rough: Float) {
                val c = Cut(); c.through(P3(slope, 1f, 0f), root, 0.6f); c.through(P3(-under, -1f, 0f), low); c.through(P3(1f, 0.30f, 0f), P3(right, at.y, 0f)); c.through(P3(-1f, -0.30f, 0.10f), P3(left, at.y, 0f))
                c.through(P3(yaw, pitch, 1f), at); c.through(P3(yaw * 0.4f, -0.70f, 1f), at - P3(0f, 0.028f, 0f)); c.through(P3(-0.10f, 0f, -1f), P3(at.x, at.y, back)); blocks += c.block(rough)
            }
            length(-0.120f, -0.268f, -0.34f, 0.10f, P3(-0.235f, 0.545f, -0.044f), -0.190f, 0.35f)
            length(-0.258f, -0.332f, 0.30f, 0.22f, P3(-0.295f, 0.575f, -0.060f), -0.170f, 0.25f)
            length(-0.322f, -0.398f, -0.55f, 0.06f, P3(-0.350f, 0.600f, -0.066f), -0.145f, 0.10f)
            // Snow along its top in two drifts, thin at both ends, a finger over the edge.
            fun drift(right: Float, left: Float, top: P3, rise: Float, hem: Float, front: P3, yaw: Float) {
                val c = Cut(); c.through(P3(rise, 1f, 0f), top, 0f); c.through(P3(-hem, -1f, 0f), top - P3(0f, 0.017f, 0f)); c.through(P3(1f, 0.5f, 0f), P3(right, top.y, 0f)); c.through(P3(-1f, 0.5f, 0f), P3(left, top.y, 0f))
                c.through(P3(yaw, 0.7f, 1f), front); c.through(P3(0f, 0f, -1f), P3(0f, 0f, -0.140f)); blocks += c.block(0.10f, Shape.SNOW)
            }
            drift(-0.212f, -0.300f, P3(-0.255f, 0.610f, 0f), 0.17f, 0.36f, P3(-0.255f, 0.602f, -0.043f), -0.30f)
            drift(-0.290f, -0.366f, P3(-0.325f, 0.624f, 0f), 0.14f, 0.05f, P3(-0.325f, 0.616f, -0.062f), 0.12f)
            for (x in floatArrayOf(-0.378f, -0.355f, -0.320f, -0.270f)) tips += P3(x, root.y - slope * (x - root.x), -0.095f)
        } else {
            val c = Cut(); c.through(P3(0.09f, 1f, 0f), P3(-0.30f, 0.625f, -0.10f), 0.8f); c.through(P3(-0.42f, -1f, 0f), P3(-0.215f, 0.360f, 0f)); c.through(P3(-1f, 0.22f, 0.25f), P3(-0.505f, 0.66f, -0.05f)); c.plane(1f, 0f, 0f, -0.05f)
            c.through(P3(-0.16f, 0.08f, 1f), P3(-0.215f, 0.66f, -0.040f)); c.through(P3(-0.15f, 0f, -1f), P3(-0.30f, 0.66f, -0.205f)); blocks += c.block(0.6f); tips += P3(-0.47f, 0.610f, -0.10f); tips += P3(-0.32f, 0.610f, -0.10f)
        }
        // Under it, beside the wall, there is only sky.
        val v = Cut(); v.through(P3(1f, 0f, 0f), P3(-0.225f, 0f, 0f)); v.through(P3(0.42f, 1f, 0f), P3(-0.225f, 0.350f, 0f)); v.plane(0f, -1f, 0f, -0.115f); v.plane(0f, 0f, 1f, 0.30f); voids += v.block()
    }
}
