package com.jamesashley.expedition.terrain

import com.jamesashley.expedition.sim.Ground
import com.jamesashley.expedition.sim.LedgeSpec
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.rope
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** A solid cut by planes: inside where every n.p <= d. [p] holds nx, ny, nz, d, load for each; load > 0 lets snow lie on that face. */
internal class Block(val p: FloatArray, /** How deep the chisel goes: 1 as elsewhere. */ val rough: Float = 1f, /** [Shape.ROCK], or [Shape.ICE] or [Shape.SNOW] all through. */ val kind: Int = Shape.ROCK) {
    val n = p.size / STEP
    fun at(x: Float, y: Float, z: Float): Float {
        var m = -1e9f; var i = 0
        while (i < p.size) { val v = p[i] * x + p[i + 1] * y + p[i + 2] * z - p[i + 3]; if (v > m) m = v; i += STEP }
        return m
    }
    /** The same while it is not more than [over]; else only something more than [over]: most blocks are out of the question after a plane or two. */
    fun at(x: Float, y: Float, z: Float, over: Float): Float {
        var m = -1e9f; var i = 0; val p = p; val e = p.size
        while (i < e) { val v = p[i] * x + p[i + 1] * y + p[i + 2] * z - p[i + 3]; if (v > m) { m = v; if (v > over) return v }; i += STEP }
        return m
    }
    companion object { const val STEP = 5 }
}

/** Collects planes, each made unit. */
internal class Cut {
    private var a = FloatArray(12 * Block.STEP); private var n = 0
    fun plane(nx: Float, ny: Float, nz: Float, d: Float, load: Float = 0f): Cut {
        val l = sqrt(nx * nx + ny * ny + nz * nz); if (n == a.size) a = a.copyOf(n * 2); a[n++] = nx / l; a[n++] = ny / l; a[n++] = nz / l; a[n++] = d / l; a[n++] = load; return this
    }
    /** The plane through [q] with outward normal [n]. */
    fun through(n: P3, q: P3, load: Float = 0f) = plane(n.x, n.y, n.z, n dot q, load)
    fun block(rough: Float = 1f, kind: Int = Shape.ROCK) = Block(a.copyOf(n), rough, kind)
    /** How far from [o] along the unit [n] the solid goes. */
    fun reach(o: P3, n: P3): Float {
        var t = 1f; for (i in 0 until this.n step Block.STEP) { val k = a[i] * n.x + a[i + 1] * n.y + a[i + 2] * n.z; if (k > 1e-3f) t = min(t, (a[i + 3] - a[i] * o.x - a[i + 1] * o.y - a[i + 2] * o.z) / k) }
        return t
    }
}

/** One ledge's own frame: u to its right as it looks out, v outward, w up from its top. */
internal class Shelf(val spec: LedgeSpec, val halfW: Float, val front: Float, val back: Float) {
    val o = spec.out.unit(); val r = P3(o.z, 0f, -o.x); val c = spec.at
    /** The ledge's outline, u and v in turn, counter-clockwise seen from above, front last. */
    var rim = FloatArray(0)
    /** How far the snow hangs down at each point of [rim]. */
    var lip = FloatArray(0)
    /** What kind of top it has, all of one mountain alike: a [CUSHION] of snow with a cornice, a split [STEP] of rock, [SCREE], a narrow bare [LIP], or a [SHELF] of ice. */
    var kind = CUSHION; var crack = 0f
    /** Where its flat top ends behind; on the last one a little sooner, no rope goes on from there. */
    var rear = REAR
    /** Seen from a chair only its edge shows: snow hangs over it, whatever its [kind]. */
    var laden = false
    /** Metres to the ledge's slab, negative inside. */
    fun slab(x: Float, y: Float, z: Float): Float {
        val dx = x - c.x; val dz = z - c.z; val dy = y - c.y; val far = dx * dx + dy * dy + dz * dz; if (far > 0.09f) return sqrt(far) - 0.13f
        val u = dx * r.x + dz * r.z; val v = dx * o.x + dz * o.z; var best = 1e9f; var into = false; val n = rim.size / 2; var j = n - 1
        for (i in 0 until n) {
            val ax = rim[j * 2]; val ay = rim[j * 2 + 1]; val ex = rim[i * 2] - ax; val ey = rim[i * 2 + 1] - ay; val px = u - ax; val py = v - ay
            val k = ((px * ex + py * ey) / (ex * ex + ey * ey)).coerceIn(0f, 1f); val qx = px - ex * k; val qy = py - ey * k; val d = qx * qx + qy * qy; if (d < best) best = d
            if ((ay > v) != (ay + ey > v) && u < ex * (v - ay) / ey + ax) into = !into
            j = i
        }
        val side = if (into) -sqrt(best) else sqrt(best); val tall = max(dy, -dy - THICK)
        return if (side > 0f && tall > 0f) sqrt(side * side + tall * tall) else max(side, tall)
    }
    fun world(u: Float, v: Float, w: Float) = P3(c.x + r.x * u + o.x * v, c.y + w, c.z + r.z * u + o.z * v)
    companion object { private const val THICK = 0.010f; /** Where a ledge's flat top ends behind, but for the camp's: there the wall's rock runs over it ([Trim]). Nobody stands further back than 3 cm. */ const val REAR = 0.0435f; const val CUSHION = 0; const val STEP = 1; const val SCREE = 2; const val LIP = 3; const val SHELF = 4 }
    fun u(p: P3) = (p - c) dot r
    fun v(p: P3) = (p - c) dot o
    /** Adds to [k] the plane a u + b v + e w <= d. */
    fun cut(k: Cut, a: Float, b: Float, e: Float, d: Float, load: Float = 0f): Cut {
        val n = P3(r.x * a + o.x * b, e, r.z * a + o.z * b); return k.plane(n.x, n.y, n.z, d + (n dot c), load)
    }
}

/** Something solid as a function of space, for [Skinner]: below nought inside. [at] leaves the slope in [gx], [gy], [gz]. */
internal interface Field {
    val x0: Float; val x1: Float; val y0: Float; val y1: Float; val z0: Float; val z1: Float
    /** Heights the grid must have a layer at. */
    val layers: List<Float> get() = emptyList()
    var rough: Boolean
    val gx: Float; val gy: Float; val gz: Float; val stuff: Int; val cellA: Int; val cellB: Int
    /** Tells where the next points are; not nought: all of them are that far from the surface. */
    fun focus(x: Float, y: Float, z: Float, rad: Float): Float
    fun at(x: Float, y: Float, z: Float): Float
    fun across(a0: Int, b0: Int, a1: Int, b1: Int): P3
    /** The same once more: [at] and [focus] remember things, so each thread needs its own. */
    fun twin(): Field
}

/**
 * The mountain as a function of space: below zero in the rock. Peaks and ridges are blocks cut by planes, chiselled by two
 * sizes of tilted cells, under snow where snow would lie; then the air over and before every ledge is taken away and the
 * ledges put back. [at] leaves the slope and the stuff of the surface nearest by in [gx], [gy], [gz], [stuff].
 */
internal class Shape(val level: Level, private val ban: Set<String> = emptySet(), /** For a camp on a wall: no snow round the foot; the rock goes on below it, back and down into the wall. */ val hung: Boolean = false, /** Already made the same: only what [at] and [focus] remember is new. */ like: Shape? = null) : Field {
    override fun twin() = Shape(level, ban, hung, this)
    /** How each ledge is carried, by its key: to [ban] when it turns out not to hold. */
    val picks = HashMap<String, String>()
    private var rnd = Random(level.seed * 7919L + 17)
    private fun r(a: Float, b: Float) = a + (b - a) * rnd.nextFloat()

    val shelves: List<Shelf>
    val guise = Guise.of(level); private val mark = guise.a; private var marks: Marks? = null
    /** The highest place of the mountain, metres. */
    val summit get() = max(high, marks?.tips?.maxOf { it.y } ?: 0f)
    val beaks get() = marks?.beaks.orEmpty()
    /** The tip of [crown]'s white horn, if there is one. */
    private var white: P3? = null
    /** Whether thin rock is meant there: at a peak's tip and on a mark. */
    fun fine(x: Float, y: Float): Boolean {
        val p = level.peaks; for (i in p.indices) { val q = p[i].tip; if (y > q.y - 0.07f && abs(x - q.x) < 0.07f) return true }
        val w = white; if (w != null && y > w.y - 0.09f && abs(x - w.x) < 0.05f) return true
        val m = marks?.tips ?: return false; for (i in m.indices) { val q = m[i]; if (y > q.y - 0.30f && abs(x - q.x) < 0.09f) return true }
        return false
    }
    private val high = max(level.peaks.maxOf { it.tip.y }, level.ledges.maxOf { it.at.y })
    private val lid = lid(level)
    private val body = ArrayList<Block>()
    /** What carries the ledges: [open] sky does not cut it, only the [air] of ledges and ropes does. */
    private val arms = ArrayList<Block>()
    private val air = ArrayList<Block>()
    private val open = ArrayList<Block>()
    /** Points of the way's ropes, to ask what hides them. */
    /** The ropes of the way as they hang, every centimetre or so, with the ledges each belongs to. */
    private val lines = ArrayList<Triple<P3, P3, List<P3>>>()
    private val beads = ArrayList<P3>(); private val heads = ArrayList<P3>()
    /** What the rock below a hung camp keeps within: four floats a plane. */
    private var under = FloatArray(0)
    /** The highest any rock reaches. */
    private var roof = 0f
    private val ribs = ArrayList<Block>()
    private val tight = ArrayList<Block>()
    /** Those of [tight] made by ropes: an arm they cross is cut in two. */
    private val bores = ArrayList<Block>()
    private val big = Cells(level.seed * 31 + 1, 0.100f, 0.170f, 0.100f, 0.024f, 0.24f, 0f)
    private val small = Cells(level.seed * 31 + 2, 0.045f, 0.075f, 0.045f, 0.0050f, 0.14f, 0.6f)
    override val x0: Float; override val x1: Float; override val y1: Float; override val z0: Float; override val z1: Float
    override val y0 get() = -0.008f - (if (hung) 27 * Skinner.STEP else 0f)
    override val layers get() = shelves.map { it.c.y + TOP - 0.004f }

    override var gx = 0f; override var gy = 0f; override var gz = 0f
    override var stuff = ROCK
    /** The chisel cells of the last point: where they change there is a step in the rock. */
    override var cellA = 0; override var cellB = 0

    init { if (like != null) {
        shelves = like.shelves; marks = like.marks; white = like.white; body += like.body; arms += like.arms; air += like.air; open += like.open; ribs += like.ribs; tight += like.tight; under = like.under; roof = like.roof
        x0 = like.x0; x1 = like.x1; y1 = like.y1; z0 = like.z0; z1 = like.z1; big.like(like.big); small.like(like.small)
    } else {
        shelves = level.ledges.mapIndexed { i, l ->
            // On the last one all of them stand in a row, 67 mm to each side.
            if (i == 0) Shelf(l, 0.080f, 0.050f, 0.072f) else Shelf(l, r(0.064f, 0.068f) + (if (l.at == goal(level)) 0.005f else 0f), r(0.042f, 0.045f), r(0.046f, 0.052f))
        }
        // The top is the mountain's own: whoever sees one ledge knows which mountain it is.
        for ((i, s) in shelves.withIndex()) { if (s.c == goal(level)) s.rear = Shelf.REAR - 0.002f; s.kind = top(level); s.laden = level.id == 2 && s.spec !== level.camp && s.c != goal(level) && s.c.y > 0.43f; s.crack = 0.022f * (if (Math.floorMod(level.seed / 4 + i, 2) == 0) 1 else -1) }
        // The air first: what is built after it can keep out of it, so that no half-cut horn is left hanging over a ledge.
        for (s in shelves) clear(s)
        for (l in level.legs.indices) {
            var a = if (l == 0) level.camp else level.ledge(level.legs[l - 1].goal)
            val from = a; for (way in level.legs[l].ways) { a = from; for (k in way) { val b = level.ledge(k); corridor(a, b); a = b } }
        }
        for (s in shelves) repeat(9) { beads += s.world(0.04f * (it / 3 - 1), 0f, 0.03f) }; for (s in shelves) for (i in -1..1) heads += s.world(0.02f * i, 0f, 0.03f)
        // Where another ledge hangs close over the line from a ledge to the player's eye, its bracket leaves that line free.
        val eye = P3(0f, 0.45f, 0.79f)
        for (s in shelves) {
            val p = s.world(0f, 0f, 0.03f); val e = (eye - p).unit()
            if (shelves.none { val q = it.c - p; val t = q dot e; it !== s && "sight ${it.spec.key}" !in ban && t in 0.04f..0.40f && it.c.to(p + e * t) < 0.10f && it.c.y > p.y + e.y * t }) continue
            val side = P3(e.z, 0f, -e.x).unit(); val up = e.cross(side); val k = Cut()
            k.through(e, p + e * 0.34f); k.through(e * -1f, p); k.through(side, p + side * 0.021f); k.through(side * -1f, p - side * 0.021f); k.through(up, p + up * 0.021f); k.through(up * -1f, p - up * 0.021f)
            tight += k.block(); air += k.block()
        }
        val marks = mark?.let { Marks(level, guise, shelves) { p, room -> airy(p, room) } }; this.marks = marks
        for (k in level.peaks) { val was = body.size; val top = roof; peak(if (k.tip.y > lid - 0.006f) P3(k.tip.x, lid - (if (mark == Mark.Fall) 0.080f else 0.006f), k.tip.z) else k.tip, k.footX, k.footZ, k.radius); if (marks != null && marks.replaces(k.tip)) { while (body.size > was) body.removeAt(body.size - 1); roof = top } }
        if (marks != null) { body += marks.blocks; open += marks.voids; arms += marks.wedged; roof = max(roof, marks.tips.maxOf { it.y } + 0.02f) }
        // All the walls before any support, so that an arm finds the rock right behind its own ledge.
        for (s in shelves) wall(s)
        // The rock's cells come from one row of numbers: a box higher by the horn would chisel the whole mountain anew, and move the rock behind the first ledge that catches a look beside it.
        val plain = roof
        if (mark == null || mark == Mark.Fall) shelves.firstOrNull { it.c == goal(level) }?.let { crown(it) }
        val high = if (mark == null) plain else roof
        // Each from numbers of its own: another arm for one ledge changes nothing at the others.
        val shared = rnd; for ((i, s) in shelves.withIndex()) { rnd = Random(level.seed * 7919L + 1000 + i); support(s) }; rnd = shared
        // Broken ridges tie every ledge's horn to the peak it leans on: one mountain, not a row of towers.
        for (s in shelves) level.peaks.minByOrNull { val x = it.footX - s.c.x; val z = it.footZ - s.c.z; x * x + z * z - 0.02f * it.tip.y }?.let {
            arete(s.world(0f, -s.back - 0.06f, s.c.y * r(-0.30f, -0.12f)), P3(it.footX, it.tip.y * r(0.45f, 0.62f), it.footZ))
        }
        for (i in 1 until level.peaks.size) { val a = level.peaks[i - 1]; val b = level.peaks[i]; arete(P3(a.footX, a.tip.y * r(0.4f, 0.6f), a.footZ), P3(b.footX, b.tip.y * r(0.4f, 0.6f), b.footZ)) }
        val xs = level.peaks.flatMap { listOf(it.footX - it.radius * 1.35f, it.footX + it.radius * 1.35f, it.tip.x) } + shelves.flatMap { listOf(it.c.x - 0.13f, it.c.x + 0.13f) }
        val zs = level.peaks.flatMap { listOf(it.footZ - it.radius * 1.35f, it.footZ + it.radius * 1.35f, it.tip.z) } + shelves.flatMap { listOf(it.c.z - 0.13f, it.c.z + 0.13f) }
        x0 = xs.min() - 0.09f; x1 = xs.max() + 0.09f; z0 = max(zs.min() - 0.09f, -0.36f).let { if (hung) min(it, -BACK - 0.025f) else it }; z1 = min(zs.max() + 0.09f, 0.42f)
        y1 = roof + 0.02f
        if (hung) belly()
        big.lay(x0, 0f, z0, x1, high + 0.02f, z1); small.lay(x0, 0f, z0, x1, high + 0.02f, z1)
    } }

    /** A half bowl of slanted planes, wide enough at the foot for every ledge, that runs down to a point at the wall. */
    private fun belly() {
        val q = Random(level.seed * 7919L + 5); val mid = (shelves.minOf { it.c.x } + shelves.maxOf { it.c.x }) / 2; val out = ArrayList<Float>(); val n = 7
        for (i in 0 until n) {
            val a = (-78f + 156f * i / (n - 1) + 7f * (2 * q.nextFloat() - 1)) * PI.toFloat() / 180; val d = P3(sin(a), 0f, cos(a))
            // Low ledges must stand on it whole; what stands higher is carried from behind.
            val far = shelves.maxOf { s -> val w = max(0f, s.c.y - 0.10f) * 0.6f; max(max((s.world(s.halfW, s.front, 0f) - P3(mid, 0f, -BACK)) dot d, (s.world(-s.halfW, s.front, 0f) - P3(mid, 0f, -BACK)) dot d), max((s.world(s.halfW, -s.back, 0f) - P3(mid, 0f, -BACK)) dot d, (s.world(-s.halfW, -s.back, 0f) - P3(mid, 0f, -BACK)) dot d)) - w } + 0.012f
            val near = 0.05f + 0.05f * q.nextFloat(); val m = P3(d.x * (HANG + 0.035f), -(far - near), d.z * (HANG + 0.035f)).unit(); val at = P3(mid, 0.035f, -BACK) + d * far
            out += m.x; out += m.y; out += m.z; out += m dot at
        }
        under = out.toFloatArray()
    }
    private fun below(x: Float, y: Float, z: Float): Float { var m = -1e9f; var i = 0; while (i < under.size) { val v = under[i] * x + under[i + 1] * y + under[i + 2] * z - under[i + 3]; if (v > m) { m = v; low = i }; i += 4 }; return m }
    private var low = 0

    /** Knocks [n] flat chips off the upright edges of a solid round the line from [lo] to [hi], each [least]..[most] of its thickness deep. */
    private fun chip(c: Cut, lo: P3, hi: P3, n: Int, least: Float = 0.03f, most: Float = 0.14f, load: Float = 0f) {
        val turn = r(0f, 6.28f)
        for (i in 0 until n) {
            val a = turn + i * 2.4f; val d = P3(cos(a), r(-0.10f, 0.42f), sin(a)).unit(); val o = lo + (hi - lo) * r(0.1f, 0.85f)
            val t = c.reach(o, d); if (t < 0.02f) continue
            c.through(d, o + d * (t * (1f - r(least, most))), if (d.y > 0.25f) load else 0f)
        }
    }

    /** A steep horn from [tip] to the ground, [rad] wide there, of [n] unequal sides, chipped. */
    private fun horn(tip: P3, foot: P3, rad: Float, n: Int, chips: Int, load: Float, along: P3 = P3.ZERO, long: Float = 0f, kind: Int = ROCK) {
        val c = Cut(); val turn = r(0f, 6.28f); val tilt = long * r(0.4f, 1.0f) * (if (rnd.nextBoolean()) 1f else -1f)
        for (i in 0 until n) {
            val a = turn + (i + r(-0.28f, 0.28f)) * 2 * PI.toFloat() / n; val out = P3(cos(a), 0f, sin(a)); val lie = along * (long * (out dot along)) + P3(0f, tilt * (out dot along), 0f); val at = foot + out * (rad * r(0.80f, 1.08f)) + P3(lie.x, 0f, lie.z) * 1.6f
            // Through the point on the ground and the tip, level across; a ridge [long] to both sides [along] has two tips.
            val side = P3(-out.z, 0f, out.x); var nn = side.cross(tip + lie - at).unit(); if (nn dot out < 0) nn = nn * -1f
            c.through(nn, at, if (nn.y > 0.17f) load * (0.5f + 0.8f * rnd.nextFloat()) else 0f)
        }
        roof = max(roof, tip.y + abs(tilt))
        chip(c, foot, foot + (tip - foot) * 0.9f, chips, load = load)
        c.plane(0f, 0f, -1f, BACK); body += c.block(if (kind == ICE) 0.3f else 1f, kind)
    }

    /** A main peak: a steep horn, a broader shoulder about it, and ridges that run out from below the tip. */
    private fun peak(tip: P3, fx: Float, fz: Float, rad: Float) {
        val foot = P3(fx, 0f, fz)
        horn(tip, foot, rad * 0.66f, 6, 7, 1f)
        horn(P3(tip.x * 0.6f + fx * 0.4f + r(-0.03f, 0.03f), tip.y * r(0.62f, 0.74f), tip.z * 0.6f + fz * 0.4f), foot, rad, 7, 7, 0.7f)
        val m = 5; val t2 = r(0f, 6.28f)
        for (i in 0 until m) {
            val a = t2 + (i + r(-0.25f, 0.25f)) * 2 * PI.toFloat() / m; val out = P3(cos(a), 0f, sin(a)); val side = P3(-out.z, 0f, out.x)
            val h = tip.y * r(0.70f, 0.92f); val reach = rad * r(1.0f, 1.25f); val steep = r(1.7f, 2.8f); val lean = r(-0.35f, 0.35f)
            val q = P3(foot.x + (tip.x - foot.x) * 0.8f, h, foot.z + (tip.z - foot.z) * 0.8f)
            val c = Cut(); val fall = h / reach
            c.through(P3(out.x * fall + side.x * (steep + lean), 1f, out.z * fall + side.z * (steep + lean)), q, 0.5f)
            c.through(P3(out.x * fall - side.x * (steep - lean), 1f, out.z * fall - side.z * (steep - lean)), q, 0.5f)
            c.through(out * -1f, q + out * -0.03f); c.plane(0f, 0f, -1f, BACK)
            body += c.block()
        }
    }

    /** How many of them [b] hides from the player. */
    private fun hides(b: Block): Int {
        var n = 0; for (i in beads.indices) if (over(b, beads[i])) n++; for (i in heads.indices) if (over(b, heads[i])) n += 2 // a ledge out of sight is worse than a piece of rope
        return n
    }
    private fun over(b: Block, p: P3): Boolean {
        var x = 0f - p.x; var y = 0.45f - p.y; var z = 0.78f - p.z; val l = sqrt(x * x + y * y + z * z); if (l >= 1e-6f) { val k = 1f / l; x *= k; y *= k; z *= k }
        for (i in 1..16) { val t = i * 0.02f; if (b.at(p.x + x * t, p.y + y * t, p.z + z * t, 0.004f) < 0.004f) return true }
        return false
    }

    /** Whether the climb needs this place free: ropes, the air of ledges. */
    fun needed(x: Float, y: Float, z: Float) = hit(air, x, y, z, 0.010f) || hit(tight, x, y, z, 0.010f)
    /** Whether one of [all] comes nearer than [room]. */
    private fun hit(all: ArrayList<Block>, x: Float, y: Float, z: Float, room: Float): Boolean { for (i in all.indices) if (all[i].at(x, y, z, room) < room) return true; return false }
    private fun airy(p: P3, room: Float) = hit(air, p.x, p.y, p.z, room)

    /** A ridge from [a] to [b], falling steeply to both sides; lower where it would run into the air of the climb. */
    private fun arete(a0: P3, b0: P3) {
        var a = a0; var b = b0; var n = 0
        while (n < 6 && (0..8).any { airy(a + (b - a) * (it / 8f), 0.012f) }) { a = P3(a.x, a.y * 0.82f, a.z); b = P3(b.x, b.y * 0.82f, b.z); n++ }
        val flat = P3(b.x - a.x, 0f, b.z - a.z); if (flat.len() < 0.04f) return
        val go = flat.unit(); val side = P3(-go.z, 0f, go.x); val c = Cut(); val rise = (b.y - a.y) / flat.len()
        for (k in -1..1 step 2) { c.through(P3(side.x * k * r(1.5f, 2.6f) - go.x * rise, 1f, side.z * k * r(1.5f, 2.6f) - go.z * rise), a, 0.5f) }
        c.through(go * -1f + P3(0f, 0.25f, 0f), a + go * -0.02f); c.through(go + P3(0f, 0.25f, 0f), b + go * 0.02f)
        chip(c, P3((a.x + b.x) / 2, 0f, (a.z + b.z) / 2), (a + b) * 0.5f, 5, 0.03f, 0.10f, 0.5f)
        c.plane(0f, 0f, -1f, BACK); body += c.block()
    }

    private fun solid(x: Float, y: Float, z: Float): Float {
        var m = 1e9f; for (i in body.indices) m = min(m, body[i].at(x, y, z, m)); for (i in open.indices) m = max(m, -open[i].at(x, y, z, -m)); for (i in air.indices) m = max(m, -air[i].at(x, y, z, -m)); return m
    }

    private fun ahead(c: P3, a: P3, d: Float) = solid(c.x + a.x * d, c.y + a.y * d, c.z + a.z * d)
    /**
     * What a ledge rests on: a rib of the mountain that runs down to its foot, its front just under the ledge's; where another
     * ledge lies below, a bracket that leans back into the rock. Behind the ledge the rock stands up.
     */
    private fun support(s: Shelf) {
        val under = shelves.any { it !== s && it.c.y < s.c.y - 0.03f && abs(s.u(it.c)) < 0.17f && s.v(it.c) in -0.10f..0.30f }
        val w = s.halfW; val hf = s.front; val hb = s.back
        // The bracket: full size under the lip, then in toward the face. Cut clean, so the ledge sits well.
        val k = Cut(); val t0 = r(0.15f, 0.45f); val t1 = r(0.15f, 0.45f); val nose = r(-0.4f, 0.4f) * w; val d = r(0.05f, 0.085f)
        s.cut(k, 0f, 0f, 1f, TOP); s.cut(k, 0f, 1f, 0f, hf); s.cut(k, 1f, 0f, -r(0.10f, 0.35f), w); s.cut(k, -1f, 0f, -r(0.10f, 0.35f), w)
        // Two faces that meet in an edge off the middle, each going in at its own slant.
        s.cut(k, t0, 1f, -r(0.10f, 0.26f), hf + t0 * nose + 0.007f); s.cut(k, -t1, 1f, -r(0.10f, 0.26f), hf - t1 * nose + 0.007f)
        s.cut(k, 1f, 1f, -0.2f, w + hf - 0.030f); s.cut(k, -1f, 1f, -0.2f, w + hf - 0.026f)
        // Back into its own wall: a rope that passes under the ledge may cut every arm, but not this.
        s.cut(k, 0f, -1f, 0.3f, hb + 0.070f)
        s.cut(k, r(-0.5f, 0.5f), 0.9f, -1f, d + 0.4f * hf)
        val made = if (marks != null && s.spec.ground == Ground.Ice) ICE else ROCK
        ribs += k.block(1f, made)
        // What carries it, part of the mountain's own rough rock: a column to the ground or an arm back into the rock, whichever is
        // shorter, meets less of the air of ropes and other ledges, and hides less of the ropes from the player.
        val col = Cut(); s.cut(col, 0f, 0f, 1f, TOP - 0.004f)
        val lean = r(0.12f, 0.24f); val turn = r(-0.35f, 0.35f); val f0 = hf - 0.020f
        s.cut(col, turn, 1f, lean, f0); s.cut(col, turn - 0.9f, 1f, lean, f0 + 0.66f * w); s.cut(col, turn + 0.9f, 1f, lean, f0 + 0.66f * w)
        s.cut(col, 1f, 0.25f, r(0.16f, 0.42f), w - 0.006f); s.cut(col, -1f, 0.25f, r(0.16f, 0.42f), w - 0.006f); s.cut(col, 0f, -1f, 1.1f, hb + 0.02f)
        chip(col, s.world(0f, -0.03f, -s.c.y), s.world(0f, -0.03f, -0.06f), 5, 0.04f, 0.16f); col.plane(0f, 0f, -1f, BACK)
        var pick = col.block(1f, made); var cut = (4..(s.c.y * 100).toInt()).count { airy(s.world(0f, 0f, -it * 0.01f), 0.03f) } > 0
        // Nor may it fill the air a mark is known by.
        val fills = marks != null && (4..(s.c.y * 100).toInt()).any { val q = s.world(0f, -0.05f, -it * 0.01f); marks!!.voids.any { b -> b.at(q.x, q.y, q.z) < 0f } }
        var best = 0.16f + (if (fills) 0.8f else 0f) + (if (under) 0.3f else 0f) + (if (cut) 1f else 0f) + 0.04f * hides(pick); val skew = r(-0.2f, 0.2f); var column = true; var note = ""
        // Straight back if it can, else slantwise toward where there is rock.
        for (way in 0..6) for (t in floatArrayOf(0.5f, 0.8f, 1.1f, 1.5f, 2.1f, 3.0f)) {
            val yaw = (way + 1) / 2 * (if (way % 2 == 0) 0.5f else -0.5f); val o = P3(s.o.x * cos(yaw) + s.o.z * sin(yaw), 0f, s.o.z * cos(yaw) - s.o.x * sin(yaw))
            val z = if (way == 0) s else Shelf(LedgeSpec("", s.c, o), 0.050f, 0.040f, s.back)
            val a = (o * -1f + P3(0f, -t, 0f)).unit(); var d = 0.03f
            // Rock that goes on for a while, not the edge of some other horn.
            while (d < 0.6f && (ahead(s.c, a, d) > -0.030f || ahead(s.c, a, d + 0.03f) > -0.030f || ahead(s.c, a, d + 0.06f) > -0.025f)) d += 0.01f
            if ("${s.spec.key} column" in ban || "${s.spec.key} $way $t" in ban || d >= 0.6f || s.c.y + a.y * d < 0.02f) continue
            val bad = (4..(d * 100).toInt()).count { airy(s.c + a * (it * 0.01f), 0.015f) }; val far = d + max(d - 0.24f, 0f) * 4f + bad * 0.02f + 0.07f * ((way + 1) / 2) + (if ((3..(d * 100).toInt()).any { val q = s.c + a * (it * 0.01f) + P3(0f, -0.02f, 0f); bores.any { b -> b.at(q.x, q.y, q.z) < 0.02f } }) 0.6f else 0f) + (if (marks != null && (4..(d * 100).toInt()).count { val q = s.c + a * (it * 0.01f); marks!!.voids.any { b -> b.at(q.x, q.y, q.z) < 0f } } > 8) 0.3f else 0f); if (far >= best) continue
            val c = Cut(); val g = 1f / t; val f1 = z.front - 0.016f; z.cut(c, 0f, 0f, 1f, TOP - 0.004f)
            z.cut(c, skew, 1f, -g, f1); z.cut(c, 0.8f, 1f, -g, f1 + 0.55f * z.halfW); z.cut(c, -0.8f, 1f, -g, f1 + 0.55f * z.halfW); z.cut(c, 1f, 0.45f, 0f, z.halfW); z.cut(c, -1f, 0.45f, 0f, z.halfW)
            z.cut(c, 0f, -1f, 1.1f, hb + 0.03f); z.cut(c, 0f, -1f, 0f, max(d / sqrt(1 + t * t) + 0.02f, hb + 0.02f)); c.through(a, s.c + a * (d + 0.07f)); c.plane(0f, 0f, -1f, BACK)
            // Its front broken, unless ropes cut into it already.
            if (bad == 0) chip(c, s.c + a * 0.05f, s.c + a * d, 4, 0.10f, 0.26f)
            val b = c.block(1f, made); val cost = far + 0.04f * hides(b); if (cost < best) { best = cost; pick = b; cut = bad > 0; column = false; note = "$way $t" }
        }
        picks[s.spec.key] = "${s.spec.key} $note"
        // One that must go through such air is left whole; only the rope's own bore goes through it.
        if (cut && !column || "${s.spec.key} " in ban || column && ban.any { it.startsWith(s.spec.key + " ") }) ribs += pick else arms += pick

        // The outline of the ledge itself, for the lip.
        // It bites in and juts out between the room to stand and the rim where the rules let ropes leave ([rim] in sim), never past it.
        val rear = if (s.spec === level.camp) hb + 0.02f else s.rear; val uMax = if (s.spec === level.camp) 0.0870f else 0.0730f; val vMax = if (s.spec === level.camp) 0.0560f else 0.0510f
        fun jut(least: Float, most: Float, out: Boolean) = if (out) most - (most - least) * r(0f, 0.25f) else least + (most - least) * r(0f, 0.3f)
        val corner = if (s.c == goal(level)) 0.067f else 0.0615f; val odd = rnd.nextBoolean(); val p = ArrayList<Float>(); fun add(u: Float, v: Float) { p += u; p += v }
        // The back runs into the wall, unless a rope of other ledges passes there: then it ends behind the room to stand.
        val near = lines.filter { it.first != s.c && it.second != s.c }.flatMap { it.third }.filter { abs(it.y - s.c.y) < 0.018f }
        for (i in 0..5) { val u = w * (-1f + 0.4f * i); add(u, if (near.any { abs(s.u(it) - u) < 0.4f * w + 0.004f && s.v(it) in -rear - 0.01f..-0.040f }) -0.0415f else -rear) }
        add(jut(w - 0.001f, uMax, odd), -hb * r(0.35f, 0.6f)); add(jut(w - 0.001f, uMax, !odd), hf * r(-0.1f, 0.2f)); add(jut(w - 0.001f, uMax, odd), hf * r(0.55f, 0.75f))
        add(max(w - r(0.002f, 0.007f), corner), hf + r(0f, 0.003f))
        for (i in 0..4) add(w * (0.66f - 0.33f * i + r(-0.09f, 0.09f)), jut(hf - 0.0005f, vMax, (i % 2 == 0) == odd))
        add(-max(w - r(0.002f, 0.007f), corner), hf + r(0f, 0.003f))
        add(-jut(w - 0.001f, uMax, !odd), hf * r(0.45f, 0.7f)); add(-jut(w - 0.001f, uMax, odd), hf * r(-0.2f, 0.1f)); add(-jut(w - 0.001f, uMax, !odd), -hb * r(0.4f, 0.65f))
        // Toward a near ledge a rope ends short of the rim: there the snow keeps back too, but for the room to stand.
        for ((a, b, l) in lines) for ((at, end) in listOf(a to l.first(), b to l.last())) if (at == s.c) {
            val u = s.u(end); val v = s.v(end); val d = sqrt(u * u + v * v); if (d < 1e-3f) continue
            val gu = u / d; val gv = v / d; val most = max(d + 0.033f, 0.0605f * abs(gu) + 0.0405f * abs(gv))
            for (i in 0 until p.size / 2) { val over = p[i * 2] * gu + p[i * 2 + 1] * gv - most; if (over > 0f) { p[i * 2] -= gu * over; p[i * 2 + 1] -= gv * over } }
        }
        // Split across: the front gapes there.
        if (s.kind == Shelf.STEP && s.spec.ground == Ground.Rock && i0(s) % 2 == 1) { val i = (0 until p.size / 2).filter { p[it * 2 + 1] > 0.03f }.minBy { abs(p[it * 2] - s.crack) }; p[i * 2] = s.crack; p[i * 2 + 1] = min(p[i * 2 + 1], 0.0412f) }
        s.rim = p.toFloatArray()
        s.lip = FloatArray(s.rim.size / 2) { val d = if ((it % 3 == 0) == odd) r(0.0070f, 0.0105f) else r(0.0028f, 0.0055f); if (s.kind == Shelf.CUSHION || s.laden) d * 0.35f + 0.0080f else if (s.kind == Shelf.SHELF) 0.0110f else d * 0.30f + 0.0010f }
    }

    private fun i0(s: Shelf) = shelves.indexOf(s)

    /** The wall behind a ledge: a horn of its own, off the middle. */
    private fun wall(s: Shelf) {
        val hb = s.back
        val high = shelves.all { it.c.y <= s.c.y + 0.03f }
        var side = r(-0.03f, 0.03f); val back = -hb - r(0.045f, 0.065f); var lx = r(0.025f, 0.05f)
        var h = if (high) r(0.13f, 0.17f) else r(0.09f, 0.16f)
        if (mark != null && mark != Mark.Fall && s.c.y > 0.33f || mark == Mark.Roof && s.spec === level.camp || mark == Mark.Fall && s.spec.ground == Ground.Ice) h *= 0.45f
        // Lower than the flag at the goal, its slant along the ledge counted in.
        if (h > lid - s.c.y - 0.012f - lx) { lx = 0.012f; h = min(h, max(lid - s.c.y - 0.012f, 0.046f)) }
        // As high as the air of the others allows; where a rope comes up behind the ledge, beside it.
        val full = h; var best = 0f; var at = side
        for (e in floatArrayOf(side, 0.05f, -0.05f, 0.08f, -0.08f, 0.105f, -0.105f)) {
            var q = full
            while (q > 0.045f && (0..3).any { val w = q * (1f - it * 0.22f); airy(s.world(e, back, w), 0.012f) || airy(s.world(e - lx, back, w), 0.006f) || airy(s.world(e + lx, back, w), 0.006f) }) q -= 0.012f
            if (q > best + 0.02f) { best = q; at = e }
            if (best > 0.085f) break
        }
        h = best; side = at
        // Where a white horn, a cap or a needle stands beside the flag, a second tip behind it only spoils the outline.
        if (level.id > 0 && s.c == goal(level) && (mark == null || mark == Mark.Fall || mark == Mark.Towers || mark == Mark.Burst)) h = min(h, 0.030f)
        val tip = s.world(side, back, h); val far = max(tip.y * r(0.34f, 0.44f), 0.10f)
        horn(tip, s.world(side * 1.5f, back - far * 0.30f, -s.c.y), far, 7, 7, if (high) 1.5f else 1f, s.r, lx, if (mark == Mark.Fall && s.spec.ground == Ground.Ice) ICE else ROCK)
    }

    /** A white horn, on the plain mountain the picture of the game, on the frozen fall the rock beside the ice: beside the goal, where the flag's cloth does not fly, some 4 cm wide beside the cloth and as high as the flag allows. */
    private fun crown(s: Shelf) {
        // As many of the shared numbers as the peak that stood here before took: the ridges after it, and the rock behind the first ledge that catches a look beside it, stay where they were.
        if (mark == null) repeat(11) { rnd.nextFloat() }
        val top = P3(s.c.x - way(level) * (if (mark == null) 0.100f else 0.080f), lid + (if (mark == null) 0.007f else -0.002f), s.c.z - (if (mark == null) 0.110f else 0.055f)); val own = Random(level.seed * 7919L + 77); fun r(a: Float, b: Float) = a + (b - a) * own.nextFloat()
        for ((slim, drop) in if (mark == null) listOf(0.42f to 0.24f, 0.55f to 0.22f) else listOf(0.34f to 0.17f)) {
            // The horn, and lower down a broader one about its foot.
            // Its broadest face toward the player and the light, the next one in the shade.
            val c = Cut(); val n = 5; val turn = 1.33f; val tip = if (slim < 0.5f) top else top - P3(-0.012f * way(level), 0.125f, 0.015f)
            for (i in 0 until n) { val a = turn + (i + r(-0.1f, 0.1f)) * 2 * PI.toFloat() / n; val o = P3(cos(a), 0f, sin(a)); val k = slim * r(0.88f, 1.12f); c.through(o + P3(0f, k, 0f), tip, 1.8f); c.through(o + P3(0f, 0.10f, 0f), tip + P3(o.x * k * drop, -drop, o.z * k * drop)) }
            c.plane(0f, 0f, -1f, BACK); body += c.block(0.4f)
        }
        roof = max(roof, top.y); white = top
    }

    /** Takes away what is over a ledge, what hides it, and what a rope from it would run into. */
    private fun clear(s: Shelf) {
        val w = s.halfW; val hf = s.front; val hb = s.back
        val a = Cut()
        s.cut(a, 0f, 0f, -1f, -TOP); s.cut(a, 0f, -1f, -0.16f, hb)
        s.cut(a, 1f, -0.45f, -0.22f, w + 0.45f * hb - 0.012f); s.cut(a, -1f, -0.45f, -0.22f, w + 0.45f * hb - 0.012f)
        s.cut(a, 0f, -1.1f, 1f, 0.082f + 1.1f * hb); s.cut(a, 0f, 1f, 0f, 0.4f)
        // Rock well over the player's eye hides nothing: what stands behind a higher ledge further out may stay.
        s.cut(a, 0f, 0f, 1f, max(0.12f, OVER - s.c.y))
        air += a.block()
        val y = Cut(); s.cut(y, 0f, 0f, -1f, -0.03f); s.cut(y, 0f, -1f, -0.16f, hb); s.cut(y, 1f, -0.3f, -0.2f, w); s.cut(y, -1f, -0.3f, -0.2f, w); s.cut(y, 0f, 0f, 1f, max(0.12f, OVER - s.c.y))
        open += y.block()
        val b = Cut()
        s.cut(b, 0f, 0f, 1f, 0.004f); s.cut(b, 0f, -1.2f, -1f, -1.2f * (hf - 0.002f)); s.cut(b, 0f, 1f, 0f, 0.24f)
        s.cut(b, 1f, -0.3f, 0f, w); s.cut(b, -1f, -0.3f, 0f, w)
        air += b.block()
        val t = Cut()
        s.cut(t, 0f, 0f, -1f, -TOP); s.cut(t, 0f, 0f, 1f, 0.071f); val rimmed = if (s.spec === level.camp) 0.098f else 0.084f; s.cut(t, 1f, 0f, 0f, rimmed); s.cut(t, -1f, 0f, 0f, rimmed)
        s.cut(t, 0f, -1f, 0f, 0.048f); s.cut(t, 0f, 1f, 0f, 0.135f)
        tight += t.block()
    }

    /** Room for a rope and those on it between two ledges of the way. */
    private fun corridor(from: LedgeSpec, to: LedgeSpec) {
        val a = from.at; val b = to.at; val d = sqrt((b.x - a.x) * (b.x - a.x) + (b.z - a.z) * (b.z - a.z)); if (d < 0.05f) return
        val line = level.rope(from.key, to.key)  // from rim to rim, as the rules hang it
        lines += Triple(a, b, List(61) { line.at(it / 60f) })
        val n = 4
        fun pt(t: Float) = line.at(t)
        // At each rim the rope's first steps, level and upward, are free of any rock.
        for ((e, o) in listOf(pt(0f) to b, pt(1f) to a)) {
            val go = P3(o.x - e.x, 0f, o.z - e.z).unit(); val side = P3(go.z, 0f, -go.x); val k = Cut()
            k.through(go, e + go * 0.035f); k.through(go * -1f, e - go * 0.010f); k.through(side, e + side * 0.014f); k.through(side * -1f, e - side * 0.014f); k.through(P3(0f, -1f, 0f), e + P3(0f, if (mark == Mark.Roof) -0.009f else -0.006f, 0f)); k.through(P3.UP, e + P3(0f, 0.050f, 0f))
            tight += k.block(); air += k.block()
        }
        val t0 = 0.020f / line.span; val t1 = 1f - t0; if (t1 < t0 + 0.05f) return
        for (i in 0..12) { val p = pt(t0 + (t1 - t0) * i / 12); beads += p }
        for (i in 0 until n) {
            val p = pt(t0 + (t1 - t0) * i / n); val q = pt(t0 + (t1 - t0) * (i + 1) / n); val m = (p + q) * 0.5f
            val run = (q - p).unit(); val side = P3(run.z, 0f, -run.x).unit(); val up = run.cross(side).let { if (it.y < 0) it * -1f else it }
            val h = (q - p).len() / 2 + 0.006f; val k = Cut()
            k.through(run, m + run * h); k.through(run * -1f, m - run * h)
            k.through(side + up * -0.35f, m + side * 0.024f); k.through(side * -1f + up * -0.35f, m - side * 0.024f)
            k.through(up * -1f, m - up * 0.023f); k.through(up, m + up * 0.055f)
            air += k.block()
            // How near it comes to the bracket of a ledge it does not belong to.
            val e0 = q - p; val by = shelves.filter { it.c != a && it.c != b }.minOfOrNull { val c = it.c + P3(0f, -0.03f, 0f); c.to(p + e0 * (((c - p) dot e0) / (e0 dot e0)).coerceIn(0f, 1f)) } ?: 9f
            if (by >= 0.07f) { tight += k.block(); bores += k.block() }
            else if (by >= 0.045f) {
                // Close by another ledge only the rope itself gets through, so that the ledge keeps its bracket.
                val o = Cut(); o.through(run, m + run * h); o.through(run * -1f, m - run * h); o.through(side, m + side * 0.0135f); o.through(side * -1f, m - side * 0.0135f); o.through(up * -1f, m - up * 0.0135f); o.through(up, m + up * 0.032f)
                tight += o.block()
            }
            // And nothing of the mountain stands between the rope and the player.
            val e = P3(-m.x, 0.45f - m.y, 0.78f - m.z).let { it - run * (it dot run) }.unit(); val n = run.cross(e).unit(); val f = Cut()
            f.through(run, m + run * h); f.through(run * -1f, m - run * h); f.through(n, m + n * 0.022f); f.through(n * -1f, m - n * 0.022f); f.through(e * -1f, m); f.through(e, m + e * 0.30f)
            open += f.block()
            val sky = Cut(); sky.through(run, m + run * h); sky.through(run * -1f, m - run * h); sky.through(side + P3(0f, -0.25f, 0f), m + side * 0.024f); sky.through(side * -1f + P3(0f, -0.25f, 0f), m - side * 0.024f); sky.plane(0f, -1f, 0f, -m.y)
            open += sky.block()
        }
    }

    /** The blocks that matter within [rad] of a point: [at] looks at no others until told again. */
    private var nb = 0; private val lb = arrayOfNulls<Block>(256)
    private var nr = 0; private val lr = arrayOfNulls<Block>(64)
    private var no = 0; private val lo = arrayOfNulls<Block>(256)
    private var na = 0; private val la = arrayOfNulls<Block>(256)
    private var ns = 0; private val ls = arrayOfNulls<Block>(64)
    private var nt = 0; private val lt = arrayOfNulls<Block>(256)
    private val scratch = FloatArray(512)
    /** Returns a bound: the surface is at least this far from the point (0 when it may be within [rad]); sign as [at]. */
    override fun focus(x: Float, y: Float, z: Float, rad: Float): Float {
        var m = 1e9f
        for (i in body.indices) { val v = body[i].at(x, y, z, m + 2 * rad + 0.002f); scratch[i] = v; if (v < m) m = v }
        nb = 0; for (i in body.indices) if (scratch[i] <= m + 2 * rad + 0.001f) lb[nb++] = body[i]
        var s = 1e9f; ns = 0; nr = 0
        for (i in arms.indices) { val b = arms[i]; val v = b.at(x, y, z, max(s, rad + 0.17f)); if (v < s) s = v; if (v <= rad + (if (y - rad < 0.08f) 0.16f else 0.001f)) lr[nr++] = b }
        for (i in ribs.indices) {
            val v = ribs[i].at(x, y, z, max(s, rad + DEEP)); if (v < s) s = v; if (v <= rad + DEEP) ls[ns++] = ribs[i]
        }
        var a = 1e9f; no = 0; for (i in open.indices) { val b = open[i]; val v = b.at(x, y, z, max(a, rad)); if (v < a) a = v; if (v <= rad) lo[no++] = b }
        na = 0; for (i in air.indices) { val b = air[i]; val v = b.at(x, y, z, max(a, rad)); if (v < a) a = v; if (v <= rad) la[na++] = b }
        nt = 0; for (i in tight.indices) { val b = tight[i]; val v = b.at(x, y, z, max(a, rad)); if (v < a) a = v; if (v <= rad) lt[nt++] = b }
        // The skirt adds up to 12 cm of width low down, the chisel takes at most DEEP.
        val low = if (!hung && y - rad < 0.075f) 0.14f else 0.01f
        if (m > rad + low && s > rad + low - 0.01f) return min(m - low, s - low + 0.01f)
        if (m < -rad - DEEP && a > rad && (if (hung) below(x, y, z) < -rad - DEEP else y > rad)) return m
        return 0f
    }

    private fun grad(b: Block, x: Float, y: Float, z: Float, k: Float): Float {
        var m = -1e9f; var j = 0; var i = 0; val p = b.p
        while (i < p.size) { val v = p[i] * x + p[i + 1] * y + p[i + 2] * z - p[i + 3]; if (v > m) { m = v; j = i }; i += Block.STEP }
        gx = p[j] * k; gy = p[j + 1] * k; gz = p[j + 2] * k; load = p[j + 4]
        return m
    }
    private var load = 0f
    /** While only the side of a point counts, not how far. */
    override var rough = false

    override fun at(x: Float, y: Float, z: Float): Float {
        var f = 1e9f; var b: Block? = null
        for (i in 0 until nb) { val v = lb[i]!!.at(x, y, z, f); if (v < f) { f = v; b = lb[i] } }
        stuff = ROCK; cellA = 0; cellB = 0; gx = 0f; gy = 1f; gz = 0f
        if (b != null) {
            grad(b, x, y, z, 1f)
            val base = f; val bx = gx; val by = gy; val bz = gz
            if (rough && (base > 0.0005f || base < -DEEP)) f = base  // the chisel cannot change the side
            else if (base > -0.06f && base < 0.03f) {
                big.at(x, y, z); small.at(x, y, z); cellA = big.id; cellB = small.id
                val q = b.rough; f = base + (big.v + small.v) * q; gx += (big.gx + small.gx) * q; gy += (big.gy + small.gy) * q; gz += (big.gz + small.gz) * q; stuff = b.kind
                if (load > 0f) {
                    // Snow lies smooth over the chisel marks above a ragged line.
                    val line = high * (0.92f - 0.75f * load * by) - 0.07f * (rag(x, z, 0.055f) - 0.5f) * 2f
                    val s = base + 0.004f + max(0f, line - y) * 0.30f
                    if (s < f) { f = s; gx = bx; gy = by; gz = bz; stuff = SNOW }
                }
            } else { f = base; stuff = b.kind }
            if (!hung && y < 0.08f && base < 0.16f) {
                val lift = 0.004f + 0.030f * rag(x, z, 0.075f) + 0.008f * rag(x + 5f, z, 0.03f)
                val s = (y + 0.40f * base - lift) / 1.08f
                if (s < f) { f = s; gx = bx * 0.4f; gy = 1f + by * 0.4f; gz = bz * 0.4f; stuff = SNOW }
            }
        }
        for (i in 0 until no) { val v = lo[i]!!.at(x, y, z, -f); if (-v > f) { f = -v; grad(lo[i]!!, x, y, z, -1f); stuff = ROCK } }
        for (i in 0 until nr) {
            val v = lr[i]!!.at(x, y, z, if (!hung && y < 0.08f) max(f, 0.16f) else f)
            if (!hung && y < 0.08f && v < 0.16f) {
                val s = (y + 0.40f * v - 0.004f - 0.030f * rag(x, z, 0.075f) - 0.008f * rag(x + 5f, z, 0.03f)) / 1.08f
                if (s < f) { f = s; grad(lr[i]!!, x, y, z, 0.4f); gy += 1f; stuff = SNOW }
            }
            if (v >= f || rough && v > 0f) continue
            if (v < -0.06f) { f = v; grad(lr[i]!!, x, y, z, 1f); stuff = lr[i]!!.kind; continue }
            if (cellA == 0) { big.at(x, y, z); small.at(x, y, z); cellA = big.id; cellB = small.id }
            val w = 0.7f * lr[i]!!.rough; val c = v + (big.v + small.v) * w; if (c < f) { f = c; grad(lr[i]!!, x, y, z, 1f); gx += w * (big.gx + small.gx); gy += w * (big.gy + small.gy); gz += w * (big.gz + small.gz); stuff = lr[i]!!.kind }
        }
        for (i in 0 until na) { val v = la[i]!!.at(x, y, z, -f); if (-v > f) { f = -v; grad(la[i]!!, x, y, z, -1f); stuff = ROCK } }
        for (i in 0 until ns) { val v = ls[i]!!.at(x, y, z, f); if (v < f) { f = v; grad(ls[i]!!, x, y, z, 1f); stuff = ls[i]!!.kind } }
        for (i in 0 until nt) { val v = lt[i]!!.at(x, y, z, -f); if (-v > f) { f = -v; grad(lt[i]!!, x, y, z, -1f) } }
        if (hung) {
            var u = below(x, y, z); val i = low
            if (u > f - 0.03f) {
                if (y < 0.03f) { if (cellA == 0) { big.at(x, y, z); small.at(x, y, z); cellA = big.id; cellB = small.id }; u += big.v * 0.8f + small.v }
                if (u > f) { f = u; gx = under[i]; gy = under[i + 1]; gz = under[i + 2]; stuff = ROCK; if (y < 0.03f) { gx += big.gx * 0.8f + small.gx; gy += big.gy * 0.8f + small.gy; gz += big.gz * 0.8f + small.gz } }
            }
        } else if (-y > f) { f = -y; gx = 0f; gy = -1f; gz = 0f }
        val l = sqrt(gx * gx + gy * gy + gz * gz); if (l > 1e-6f) { gx /= l; gy /= l; gz /= l }
        return f
    }

    /** The way across the step between two chisel cells, from the first toward the second. */
    override fun across(a0: Int, b0: Int, a1: Int, b1: Int): P3 = if (a0 != a1) big.across(a0, a1) else small.across(b0, b1)

    /** 0..1, in flat patches of [size] with straight tilted tops. */
    private fun rag(x: Float, z: Float, size: Float): Float {
        val u = x / size + 40f; val v = z / size + 40f; val i = u.toInt(); val j = v.toInt(); val a = u - i; val b = v - j
        val p = hash(i, j); val q = hash(i + 1, j + 1)
        return if (a > b) { val k = hash(i + 1, j); p + (k - p) * a + (q - k) * b } else { val k = hash(i, j + 1); p + (k - p) * b + (q - k) * a }
    }
    private fun hash(i: Int, j: Int): Float { var h = i * 374761393 + j * 668265263 + level.seed * 1274126177; h = (h xor (h ushr 13)) * 1274126177; return ((h xor (h ushr 16)) and 0xFFFF) / 65535f }

    companion object { const val ROCK = 0; const val SNOW = 1; const val ICE = 2; const val DEEP = 0.045f; const val OVER = 0.56f; /** How far a hung mountain runs down the wall below its foot. */ const val HANG = 0.26f; const val BACK = 0.25f
        /** The rock under a ledge ends this far below the ledge's top; lip and shadow line lie between. */
        const val TOP = -0.013f
        /** The top of the flag at the goal over its ledge (view: the pole at a goal). */
        const val FLAG = 0.110f
        /** No rock stands higher than this: the flag at the last goal is the highest thing the player sees. */
        fun lid(level: Level) = goal(level).y + FLAG
        /** The kind of ledge [level] has, one of [Shelf]'s. */
        fun top(level: Level): Int = when (level.id) { 1, 5 -> Shelf.CUSHION; 2, 7 -> Shelf.STEP; 3 -> Shelf.SCREE; 4, 8 -> Shelf.LIP; 6 -> Shelf.SHELF; else -> Math.floorMod(level.seed, 5) }
        /** Which way the cloth of the goal's flag flies in calm air: 1 right, -1 left (view/PeakLive.kt, EDGE). */
        fun way(level: Level) = if (goal(level).x > 0.24f) -1f else 1f
        /** Where the last flag is planted. */
        fun goal(level: Level): P3 = level.legs.lastOrNull { it.flag }?.let { level.ledge(it.goal).at } ?: level.ledges.maxBy { it.at.y }.at }
}

/** Space in cells about random sites, in each a tilted plane that says how deep the rock is chiselled there: never less than 0. */
internal class Cells(private val seed: Int, private val cx: Float, private val cy: Float, private val cz: Float, private val amp: Float, private val tilt: Float, private val calm: Float) {
    private var nx = 0; private var ny = 0; private var nz = 0; private var ox = 0f; private var oy = 0f; private var oz = 0f
    private var s = FloatArray(0)
    var v = 0f; var gx = 0f; var gy = 0f; var gz = 0f; var id = 0

    /** The same cells as [o]'s. */
    fun like(o: Cells) { nx = o.nx; ny = o.ny; nz = o.nz; ox = o.ox; oy = o.oy; oz = o.oz; s = o.s }
    fun lay(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float) {
        ox = x0 - 2 * cx; oy = y0 - 2 * cy; oz = z0 - 2 * cz
        nx = ((x1 - x0) / cx).toInt() + 5; ny = ((y1 - y0) / cy).toInt() + 5; nz = ((z1 - z0) / cz).toInt() + 5
        s = FloatArray(nx * ny * nz * 7); val r = Random(seed.toLong())
        var o = 0
        for (k in 0 until nz) for (j in 0 until ny) for (i in 0 until nx) {
            s[o] = ox + (i + 0.5f + 0.42f * (2 * r.nextFloat() - 1)) * cx; s[o + 1] = oy + (j + 0.5f + 0.42f * (2 * r.nextFloat() - 1)) * cy; s[o + 2] = oz + (k + 0.5f + 0.42f * (2 * r.nextFloat() - 1)) * cz
            s[o + 3] = amp * r.nextFloat()
            s[o + 4] = tilt * (2 * r.nextFloat() - 1); s[o + 5] = tilt * 0.7f * (2 * r.nextFloat() - 1); s[o + 6] = tilt * (2 * r.nextFloat() - 1)
            // Some cells leave the rock as it was: calm faces between the broken ones.
            if (r.nextFloat() < calm) for (e in 3..6) s[o + e] = 0f
            o += 7
        }
    }

    fun at(x: Float, y: Float, z: Float) {
        val i = ((x - ox) / cx).toInt().coerceIn(1, nx - 2); val j = ((y - oy) / cy).toInt().coerceIn(1, ny - 2); val k = ((z - oz) / cz).toInt().coerceIn(1, nz - 2)
        var best = 1e9f; var at = 0
        // The own row of cells first. A site keeps 0.08 of a cell away from the cell's sides, so the other rows are mostly too far off to be looked at.
        val v0 = (y - oy) / cy - j; val w0 = (z - oz) / cz - k
        for (cc in 0..2) for (bb in 0..2) {
            val b = if (bb == 0) j else if (bb == 1) j - 1 else j + 1; val c = if (cc == 0) k else if (cc == 1) k - 1 else k + 1
            val dv = if (bb == 0) 0f else max(0f, if (bb == 1) v0 + 0.079f else 1.079f - v0); val dw = if (cc == 0) 0f else max(0f, if (cc == 1) w0 + 0.079f else 1.079f - w0)
            if (dv * dv + dw * dw > best) continue
            var o = ((c * ny + b) * nx + i - 1) * 7
            for (a in 0..2) {
                val dx = (x - s[o]) / cx; val dy = (y - s[o + 1]) / cy; val dz = (z - s[o + 2]) / cz; val d = dx * dx + dy * dy + dz * dz
                if (d < best) { best = d; at = o }; o += 7
            }
        }
        id = at + 1
        v = s[at + 3] + s[at + 4] * (x - s[at]) + s[at + 5] * (y - s[at + 1]) + s[at + 6] * (z - s[at + 2])
        if (v < 0f) { v = 0f; gx = 0f; gy = 0f; gz = 0f } else { if (v > amp) { v = amp; gx = 0f; gy = 0f; gz = 0f } else { gx = s[at + 4]; gy = s[at + 5]; gz = s[at + 6] } }
    }

    fun across(a: Int, b: Int): P3 {
        val i = a - 1; val j = b - 1
        return P3((s[j] - s[i]) / (cx * cx), (s[j + 1] - s[i + 1]) / (cy * cy), (s[j + 2] - s[i + 2]) / (cz * cz)).unit()
    }
}
