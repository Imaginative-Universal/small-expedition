package com.jamesashley.expedition.sim

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** The rope mathematics of rope-and-party.md, "Formulas". Doubles inside: a near-vertical rope cancels badly in floats. */
internal object Hang {
    fun run(a: P3, b: P3, tu: Tuning): Float { val x = b.x - a.x; val z = b.z - a.z; return max(sqrt(x * x + z * z), tu.minRun) }
    fun steepest(a: P3, b: P3, tu: Tuning): Float { val d = run(a, b, tu); return abs(b.y - a.y) / d + 4 * tu.droop * d }
    fun climbable(a: P3, b: P3, tu: Tuning) = steepest(a, b, tu) <= tu.climbLimit
    fun length(a: P3, b: P3, tu: Tuning): Float { val d = run(a, b, tu); return length(d, b.y - a.y, tu) }
    fun length(d: Float, h: Float, tu: Tuning): Float { val m = h / d; val q = 4 * tu.droop * d; return arc(m - q, m + q, tu) }
    /** Length of the part whose slope runs from [s0] to [s1]: the droop's slope grows by 8k a metre, whatever d is. */
    fun arc(s0: Float, s1: Float, tu: Tuning): Float = ((f(s1.toDouble()) - f(s0.toDouble())) / (8.0 * tu.droop)).toFloat()
    private fun f(s: Double): Double { val a = abs(s); val r = sqrt(1 + a * a); val v = (a * r + ln(a + r)) / 2; return if (s < 0) -v else v }
    fun exposure(length: Float, tu: Tuning) = ((length - tu.swayFree) / tu.swaySpan).coerceIn(0f, 1f)
    /** The furthest point from [a] toward [b] whose rope is no longer than [limit]. */
    fun fit(a: P3, b: P3, limit: Float, tu: Tuning): P3 {
        if (limit <= 0f) return a
        if (length(a, b, tu) <= limit) return b
        var lo = 0f; var hi = 1f; val dx = b.x - a.x; val dz = b.z - a.z; val h = b.y - a.y; val d = sqrt(dx * dx + dz * dz)
        repeat(22) { val s = (lo + hi) / 2; if (length(max(d * s, tu.minRun), h * s, tu) <= limit) lo = s else hi = s }
        return if (lo == 0f) a else P3(a.x + dx * lo, a.y + h * lo, a.z + dz * lo)
    }
}

/** Degrees between the unit line [look] from [eye] and the point (x, y, z). */
internal fun angle(eye: P3, look: P3, x: Float, y: Float, z: Float): Float {
    val dx = x - eye.x; val dy = y - eye.y; val dz = z - eye.z; val l = sqrt(dx * dx + dy * dy + dz * dz)
    if (l < 1e-5f) return 180f
    return Math.toDegrees(acos(((dx * look.x + dy * look.y + dz * look.z) / l).toDouble().coerceIn(-1.0, 1.0))).toFloat()
}
internal fun angle(eye: P3, look: P3, p: P3) = angle(eye, look, p.x, p.y, p.z)

/**
 * A drooping line between two points that may be moved ([set]); allocates nothing. What the rules ask ([length], [steepest], [slope],
 * [d], [h]) goes from tie ring to tie ring; what is seen and walked ([point], [lean], [run], [span]) from rim to rim, where the ends differ.
 */
internal open class Curve(protected val tu: Tuning) : Line {
    private var ax = 0f; private var ay = 0f; private var az = 0f; private var dx = 0f; private var dz = 0f
    /** Horizontal distance (floored) and rise. */
    var d = tu.minRun; private set
    var h = 0f; private set
    /** The same of the line as it is seen, and its length. */
    var run = tu.minRun; private set
    private var rise = 0f
    var span = 0f; private set
    override var length = 0f; protected set
    override var steepest = 0f; protected set
    override val climbable get() = steepest <= tu.climbLimit

    /** From ring [a] to ring [b]; seen from [from] to [to]. */
    fun set(a: P3, b: P3, from: P3 = a, to: P3 = b) {
        d = Hang.run(a, b, tu); h = b.y - a.y
        length = Hang.length(d, h, tu); steepest = abs(h) / d + 4 * tu.droop * d
        ax = from.x; ay = from.y; az = from.z; dx = to.x - from.x; dz = to.z - from.z
        if (from === a && to === b) { run = d; rise = h; span = length } else { run = Hang.run(from, to, tu); rise = to.y - from.y; span = Hang.length(run, rise, tu) }
    }
    override fun point(t: Float, out: FloatArray, o: Int) {
        out[o] = ax + dx * t; out[o + 2] = az + dz * t
        out[o + 1] = ay + rise * t - 4 * max(tu.droop * run * run, MIN_SAG) * t * (1 - t)
    }
    /** Slope of the line as it is seen. */
    fun lean(t: Float) = rise / run + 4 * tu.droop * run * (2 * t - 1)
    override fun slope(t: Float) = h / d + 4 * tu.droop * d * (2 * t - 1)
    /** Part of the length that is too steep. */
    val red: Float get() {
        val a = slope(0f); val b = slope(1f); val m = tu.climbLimit
        return 1f - Hang.arc(a.coerceIn(-m, m), b.coerceIn(-m, m), tu) / length
    }
    /** Where the red starts for someone who sets off from the start ([dir] 1) or the end (-1). */
    fun redFrom(dir: Int): Float {
        val m = tu.climbLimit; val q = 4 * tu.droop * d
        return if (dir > 0) { if (abs(slope(0f)) > m) 0f else ((m - h / d + q) / (2 * q)).coerceIn(0f, 1f) }
        else { if (abs(slope(1f)) > m) 1f else ((-m - h / d + q) / (2 * q)).coerceIn(0f, 1f) }
    }
    private companion object { /** Drawn only: a short rope still hangs a little. */ const val MIN_SAG = 0.005f }
}

/** How deep a rope between [a] and [b] dips into the rock away from its ends (full-game-rules.md, "Rope ends"), metres; 0 where it stays clear. */
internal fun deepest(s: Surfaces, a: P3, b: P3, tu: Tuning): Float {
    val c = Curve(tu); c.set(a, b); val n = (c.length / 0.02f).toInt().coerceIn(8, 60); var worst = 0f
    for (i in 1 until n) { val p = c.at(i / n.toFloat()); if (p.to(a) >= tu.rockEnds && p.to(b) >= tu.rockEnds) worst = max(worst, -s.depth(p)) }
    return worst
}

private fun apart(f: FloatArray, p: P3): Float { val x = p.x - f[0]; val y = p.y - f[1]; val z = p.z - f[2]; return sqrt(x * x + y * y + z * z) }

/** How deep the line [c] as it is seen dips into the rock, but for `rimRock` at its ends; 0 where it stays clear. */
internal fun deepest(s: Surfaces, c: Curve, tu: Tuning): Float {
    val a = c.at(0f); val b = c.at(1f); val n = (c.span / 0.01f).toInt().coerceIn(12, 100); var worst = 0f
    val f = FloatArray(3)
    for (i in 1 until n) { c.point(i / n.toFloat(), f, 0); if (apart(f, a) >= tu.rimRock && apart(f, b) >= tu.rimRock) worst = max(worst, -s.depth(P3(f[0], f[1], f[2]))) }
    return worst
}

/**
 * Where a rope toward [to] leaves a ledge of the rock: the point of its rim that faces there, a little over the lip. [at], [out]:
 * the ledge's; between two ledges close together it stays short of the rim, so that ends never cross.
 */
internal fun rim(at: P3, out: P3, camp: Boolean, to: P3, tu: Tuning) = rim(at, out, if (camp) tu.campW else tu.rimW, if (camp) tu.campD else tu.rimD, to, tu)
private fun rim(at: P3, out: P3, w: Float, f: Float, to: P3, tu: Tuning): P3 {
    val x = to.x - at.x; val z = to.z - at.z; val d = sqrt(x * x + z * z); if (d < 1e-4f) return at
    val k = sqrt(out.x * out.x + out.z * out.z); val ox = if (k > 0.1f) out.x / k else 0f; val oz = if (k > 0.1f) out.z / k else 1f
    val u = abs(x * oz - z * ox) / d; val v = abs(x * ox + z * oz) / d
    val r = min(min(w / max(u, 1e-4f), f / max(v, 1e-4f)), d * CLOSE) / d; return P3(at.x + x * r, at.y + tu.rimUp, at.z + z * r)
}
/** Most of the way to the other ledge that an end moves out to its rim. */
private const val CLOSE = 0.35f

/** The rope between two ledges of a level, as [Trek] hangs it: for whoever checks a level against its rock. */
internal fun Level.rope(a: String, b: String, tu: Tuning = Tuning()): Curve {
    val p = ledge(a); val q = ledge(b); return Curve(tu).also { it.set(p.at, q.at, rim(p.at, p.out, p === camp, q.at, tu), rim(q.at, q.out, q === camp, p.at, tu)) }
}

/** A ledge. [reach] caches the shortest climbable ways from it (see [World.reach]). */
internal class Ledge(override val id: Int, override var kind: AnchorKind, override val at: P3, override val normal: P3,
                     override val real: Boolean, override var flag: Int, override val key: String = "", /** Part of the mountain's rock, or a peg in it. */ val rock: Boolean = false) : Anchor {
    override var planted = false
    override var crack = 0f
    override var lit = 1f
    override var distant = false
    /** An ice ledge that has been stood on: seconds since. */
    var iced = -1f; var ground = Ground.Rock
    /** The coil that paid for this peg. */
    var coil = 0
    /** Its place in the world's list, and how many ropes tie here. */
    var ix = 0
    var ties = 0
    /** Only a palm leads on now, and no rope from here gets to any other ledge: it neither lights nor gives one. */
    var barren = false
    var reach: Reach? = null
    var waitAt: Ledge? = null; var waitAge = -1
    /** Where a rope toward [to] ends here. Holds in the room and the slice's stones have no rim. */
    fun end(to: P3, tu: Tuning): P3 = if (!rock) at else if (kind == AnchorKind.Peg) rim(at, normal, tu.pegW, tu.pegD, to, tu) else rim(at, normal, kind == AnchorKind.Camp, to, tu)
}

/** Shortest climbable distances from one ledge to all, by [Ledge.ix], and the first rope to take from there back to it. */
internal class Reach(val age: Int, n: Int) { val dist = FloatArray(n) { FAR }; val via = arrayOfNulls<Cord>(n) }
internal const val FAR = 1e6f

/** A tied rope. */
internal class Cord(override val id: Int, override val a: Ledge, override val b: Ledge, val coil: Int, tu: Tuning, right: P3) : Curve(tu), Rope {
    init { set(a.at, b.at, a.end(b.at, tu), b.end(a.at, tu)) }
    override var fixed = false
    override var held = false
    override var loose = false
    override var sway = 0f
    override var tug = 0f
    private val e = Hang.exposure(length, tu)
    /** The first gust may count a short rope as an exposed one (rule 11). */
    var lent = 0f
    override val exposure: Float get() = max(e, lent)
    /** Held by a pinch that has not been spent on an earlier gust. */
    var steady = false
    /** The front climber has tried it. */
    var tugged = false
    /** Coming off as soon as the tugging climber is back; [recoil]: by itself (rule 13), not by hand. */
    /** Somebody has ridden down it: a way that was used, nothing to tug at. */
    var ridden = false
    var leaving = false; var recoil = false
    /** Leaves the lesson without rope: it will come off by itself, nobody steps on. */
    var doomed = false
    /** The party may use it. */
    val open get() = climbable && whole
    private val whole get() = !loose && !leaving && !doomed
    override var zip = false
    override var wasted = 0f
    /** Pinched while it pulsed: it comes off as soon as nobody needs it. */
    var asked = false
    /** Marked to come off by itself (full-game-rules.md, "No dead ends"). */
    var waste = false
    /** The end the party comes to by it, once that is known: it stays so when the way behind them goes. */
    var to: Ledge? = null
    val top get() = if (a.at.y >= b.at.y) a else b
    /** The party may set off on it from [p]: on foot, or down it as a zip line. */
    fun opens(p: Ledge) = whole && (climbable || zip && p === top)
    /** Level, across the rope, toward the player's right. */
    private val nx: Float; private val nz: Float
    private var bx = 0f; private var by = 0f; private var bz = 0f; private var bt = 0.5f
    private val f = FloatArray(6)

    init {
        val x = b.at.x - a.at.x; val z = b.at.z - a.at.z; val l = max(sqrt(x * x + z * z), 1e-4f)
        val s = if (z * right.x - x * right.z < 0) -1f else 1f
        nx = s * z / l; nz = -s * x / l
    }
    fun other(p: Ledge) = if (p === a) b else a
    fun joins(p: Ledge, q: Ledge) = (a === p && b === q) || (a === q && b === p)

    override fun point(t: Float, out: FloatArray, o: Int) {
        super<Curve>.point(t, out, o)
        val s = sway * 4 * t * (1 - t)
        val k = if (t < bt) t / bt else (1 - t) / (1 - bt); val p = k * k * (3 - 2 * k)
        out[o] += nx * s + bx * p; out[o + 1] += by * p; out[o + 2] += nz * s + bz * p
    }

    /** The point at [t] as the rope hangs with no wind and no hand on it. */
    fun still(t: Float, out: FloatArray) = super<Curve>.point(t, out, 0)

    /** Eases the shape: toward [hand] where a pinch holds it at [t], back to rest without one; and toward [wind], signed metres. */
    fun ease(dt: Float, hand: P3?, t: Float, most: Float, wind: Float) {
        var x = 0f; var y = 0f; var z = 0f
        if (hand != null) {
            bt = t.coerceIn(0.1f, 0.9f); super<Curve>.point(bt, f, 0)
            x = hand.x - f[0]; y = hand.y - f[1]; z = hand.z - f[2]
            val l = sqrt(x * x + y * y + z * z); if (l > most) { val k = most / l; x *= k; y *= k; z *= k }
        }
        val k = 1 - exp(-dt * BEND)
        bx += (x - bx) * k; by += (y - by) * k; bz += (z - bz) * k
        sway += (wind - sway) * (1 - exp(-dt * SWAY)); tug = max(0f, tug - dt * TUG)
    }

    /** Nearest place on the rope to [p]: the distance; its t goes to [found]. */
    fun near(p: P3): Float {
        var best = Float.MAX_VALUE; point(0f, f, 0)
        for (i in 1..PARTS) {
            point(i / PARTS.toFloat(), f, 3)
            val x = f[3] - f[0]; val y = f[4] - f[1]; val z = f[5] - f[2]
            val px = p.x - f[0]; val py = p.y - f[1]; val pz = p.z - f[2]
            val u = ((px * x + py * y + pz * z) / max(x * x + y * y + z * z, 1e-9f)).coerceIn(0f, 1f)
            val ex = px - x * u; val ey = py - y * u; val ez = pz - z * u; val q = ex * ex + ey * ey + ez * ez
            if (q < best) { best = q; found = (i - 1 + u) / PARTS }
            f[0] = f[3]; f[1] = f[4]; f[2] = f[5]
        }
        return sqrt(best)
    }
    /** Smallest angle between the look line and the rope, in degrees; its t goes to [found]. */
    fun near(eye: P3, look: P3): Float {
        var best = 360f; var at = 0
        for (i in 0..PARTS) { val g = ang(eye, look, i / PARTS.toFloat()); if (g < best) { best = g; at = i } }
        var lo = max(0, at - 1) / PARTS.toFloat(); var hi = min(PARTS, at + 1) / PARTS.toFloat()
        repeat(8) { val m = (hi - lo) / 3; if (ang(eye, look, lo + m) < ang(eye, look, hi - m)) hi -= m else lo += m }
        found = (lo + hi) / 2; return min(best, ang(eye, look, found))
    }
    var found = 0.5f; private set
    private fun ang(eye: P3, look: P3, t: Float): Float { point(t, f, 0); return angle(eye, look, f[0], f[1], f[2]) }

    private companion object { const val PARTS = 16; /* How quickly the shape follows, per second: looks only. */ const val BEND = 22f; const val SWAY = 9f; const val TUG = 3f }
}

/** What the rules share: anchors, ropes, flags, the coil, waiting events. */
internal class World(val tu: Tuning, /** Across the layout, which the solver may have turned. */ val right: P3,
                     /** Across the launch heading: how ledges in the air or on a table are drawn. */ val across: P3 = right, /** How many flags the run has. */ val last: Int = 3) {
    val anchors = ArrayList<Ledge>(); val ropes = ArrayList<Cord>()
    /** The same two for the many loops of a frame: an array is walked without an iterator. */
    var ledges = emptyArray<Ledge>(); private set
    var cords = emptyArray<Cord>(); private set
    val events = ArrayList<Event>()
    var phase = Phase.Camp
    /** 0 is the camp; from 1 the flags shown so far, and the way to each. */
    val flags = arrayOfNulls<Ledge>(last + 1)
    val ways = Array<List<Ledge>>(last + 1) { emptyList() }
    /** [Trek]'s goal: it knows its leg. */
    var aim: Ledge? = null
    /** Ropes that fall enough are zip lines ([Idea.Zip]). */
    var zips = false
    val camp get() = flags[0]!!
    /** Goes up whenever a way may have opened or closed: every cached answer is then stale. */
    var age = 0
    var coil = 0f; var serial = 1
    lateinit var coilOn: Ledge
    private var anchorIds = 0; private var ropeIds = 0
    private var leftAge = -1; private var leftWas = 0f; private val done = ArrayList<Boolean>()

    /** The lowest flag not yet planted; flag 3 when all are; null before the first is shown. */
    val goal: Ledge? get() { aim?.let { return it }; for (n in 1..last) { val f = flags[n] ?: return flags[n - 1].takeIf { n > 1 }; if (!f.planted) return f }; return flags[last] }

    /** Rope left, without a running pull. Counted from what stands, so what comes back comes back exactly. */
    val left: Float get() {
        if (leftAge != age) {
            var s = coil
            for (r in cords) if (r.coil == serial) s -= r.length
            for (a in ledges) if (a.kind == AnchorKind.Peg && a.coil == serial) s -= tu.pegCost
            leftWas = max(0f, s); leftAge = age
        }
        return leftWas
    }

    fun add(kind: AnchorKind, at: P3, normal: P3, real: Boolean, flag: Int = 0, key: String = "", rock: Boolean = false): Ledge {
        val l = Ledge(anchorIds++, kind, at, normal, real, flag, key, rock); l.coil = serial; l.ix = anchors.size; anchors.add(l); ledges = anchors.toTypedArray(); age++; return l
    }
    fun tie(a: Ledge, b: Ledge): Cord {
        val r = Cord(ropeIds++, a, b, serial, tu, right); r.zip = zips && abs(r.h) >= tu.zipFall * r.d; a.ties++; b.ties++; ropes.add(r); cords = ropes.toTypedArray(); age++; return r
    }
    fun untie(r: Cord) { if (ropes.remove(r)) { cords = ropes.toTypedArray(); r.a.ties--; r.b.ties--; age++ } }
    fun drop(l: Ledge) { anchors.remove(l); for (i in anchors.indices) anchors[i].ix = i; ledges = anchors.toTypedArray(); age++ }
    fun joined(a: Ledge, b: Ledge): Boolean { for (r in cords) if (r.joins(a, b)) return true; return false }
    fun shortest(a: Ledge): Float { var s = Float.MAX_VALUE; for (r in cords) if (r.a === a || r.b === a) s = min(s, r.length); return s }

    /** Shortest ways to [from] from every ledge; the same both ways but for zip lines. */
    fun reach(from: Ledge): Reach {
        from.reach?.let { if (it.age == age) return it }
        val n = anchors.size; val q = Reach(age, n); done.clear(); repeat(n) { done.add(false) }
        q.dist[from.ix] = 0f
        while (true) {
            var u = -1; for (i in 0 until n) if (!done[i] && q.dist[i] < FAR && (u < 0 || q.dist[i] < q.dist[u])) u = i
            if (u < 0) break
            done[u] = true; val at = anchors[u]
            for (r in cords) if ((r.a === at || r.b === at) && r.opens(r.other(at))) {
                val v = r.other(at).ix; val s = q.dist[u] + r.length
                if (s < q.dist[v]) { q.dist[v] = s; q.via[v] = r }
            }
        }
        from.reach = q; return q
    }
    fun connected(a: Ledge, b: Ledge) = reach(b).dist[a.ix] < FAR

    /** Rule 8's distance left without a route: straight to a point of the solver's chain, then along the chain. */
    fun chainLeft(p: Ledge, goal: Ledge): Float {
        val way = ways[goal.flag]; var tail = 0f; var best = p.at.to(goal.at)
        for (i in way.size - 2 downTo -1) {
            val q = if (i >= 0) way[i] else flags[goal.flag - 1]!!
            tail += q.at.to(way[i + 1].at); best = min(best, p.at.to(q.at) + tail)
        }
        return best
    }
    /** Distance left from a ledge: along the route if there is one. */
    fun ledgeLeft(p: Ledge): Float { val g = goal ?: return 0f; val r = reach(g).dist[p.ix]; return if (r < FAR) r else chainLeft(p, g) }

    /**
     * Without a route from [p]: the ledge the party gathers at (the newest rope's, within a centimetre). Never one that
     * lies before the last planted flag: nobody climbs back down from a summit to wait (rule 8).
     */
    fun waitAt(p: Ledge): Ledge {
        if (p.waitAge == age) return p.waitAt!!
        val g = goal ?: return p; val q = reach(p); var least = Float.MAX_VALUE
        val top = flags.lastOrNull { it != null && it.planted } ?: camp; val c = reach(camp)
        val floor = if (q.dist[top.ix] < FAR && c.dist[top.ix] < FAR) c.dist[top.ix] - SAME else -1f
        for (l in ledges) if (q.dist[l.ix] < FAR && c.dist[l.ix] >= floor) least = min(least, chainLeft(l, g))
        var best = p; var newest = -2
        for (l in ledges) if (q.dist[l.ix] < FAR && c.dist[l.ix] >= floor && chainLeft(l, g) <= least + SAME) {
            var n = -1; for (r in cords) if (r.open && (r.a === l || r.b === l)) n = max(n, r.id)
            if (n > newest) { newest = n; best = l }
        }
        p.waitAge = age; p.waitAt = best; return best
    }
    private companion object { const val SAME = 0.01f }
}

/** A gentle back and forth for things in the wind, 0.5..1. */
internal fun flutter(t: Float) = 0.75f + 0.25f * sin(t * 7f)
