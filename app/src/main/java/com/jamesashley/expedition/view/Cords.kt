package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.kit.scene.TAU
import com.jamesashley.expedition.kit.scene.smooth
import com.jamesashley.expedition.sim.Climber
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.Line
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Rope
import com.jamesashley.expedition.sim.Run
import com.jamesashley.expedition.sim.Target
import com.jamesashley.expedition.sim.Tie
import com.jamesashley.expedition.sim.Tuning
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The ropes of a run in the states of the art bible (section 7: shape, then movement, then colour), the rope being pulled,
 * those on their way out, and the line between the climbers. Knows nothing of meshes. Each frame: [begin], [watch], then
 * [draw] last of all, since the ropes take the quads that are left of [budget]. Ropes that hang still are drawn by [settled]
 * into a mesh of their own, only when [changes] moves.
 */
internal class Cords(private val budget: Int) {
    private val knobs = Tuning()
    /** The expedition has zip lines: a pulled rope that falls enough is good at any steepness. */
    var zips = false
    /** Loose ropes stir a little, and a rope that will not hold says so (the full game; the slice's ropes hang still). */
    var lively = false
    /** The wind, signed: over 0 to the player's right. */
    var gale = 0f
    /** How far along the wind pushes for each metre up: signed as [gale]. */
    val along get() = if (gale > 0f) 0.8f else -0.8f
    private var taken = IntArray(16); private var many = 0
    private val force get() = ((abs(gale) - BOW) / (1f - BOW)).coerceIn(0f, 1f)
    /** How much of the wind gets at [r], 1 .. 0: a hand that holds it stills it within a sixth of a second. */
    private fun free(r: Rope): Float { for (i in strands.indices) if (strands[i].rope.id == r.id) return 1f - smooth(strands[i].grip); return 1f }
    /** How far the wind lifts the middle of [r] now, metres. */
    fun push(r: Rope): Float = force * free(r) * if (busy(r.id)) min(0.010f, r.length * 0.03f) else min(0.030f, r.length * 0.07f)
    /** How far [r] bucks at [u] of its way, metres up: two waves that run along it with the wind. 0 at both ends, and in a hand that holds it. */
    fun buck(r: Rope, u: Float): Float {
        val k = force * free(r); if (k <= 0f) return 0f; val v = if ((r.b.at.x - r.a.at.x) * along >= 0f) u else 1f - u
        return k * min(BUCK, r.length * 0.06f) * 4f * u * (1f - u) * (0.65f * sin(t * 13f - v * 9f + r.id) + 0.35f * sin(t * 29f - v * 17f))
    }
    /** Who is on a rope this frame. */
    fun load(run: Run) { many = 0; for (i in run.climbers.indices) { val q = run.climbers[i].rope; if (q >= 0) { if (many == taken.size) taken = taken.copyOf(many * 2); taken[many++] = q } } }
    private fun busy(id: Int): Boolean { for (i in 0 until many) if (taken[i] == id) return true; return false }
    private var t = 0f
    private var fade = 1f

    /** A rope as the view knows it: how long it has been still, and what is left of the twang of being tied. */
    private class Strand(val rope: Rope) { var calm = 0f; var twang = 1f; var seen = true; var settled = false; var fresh = false; /** How firmly a hand holds it, 0..1. */ var grip = 0f }
    private val strands = ArrayList<Strand>()
    /** Count of changes to the set of settled ropes: draw [settled] again when it differs. */
    var changes = 0
        private set
    /** Set by the owner once the settled ropes have surely reached the screen: until then new ones are drawn here too. */
    fun shown() { for (i in strands.indices) strands[i].fresh = false }

    /** Points and tones for one cord. */
    val pts = FloatArray((MAX_PIECES + 1 + 2 * ON_SNOW) * 3)
    val tone = ByteArray(MAX_PIECES + 2 * ON_SNOW)
    private val tones = FloatArray(TONES * 6)
    /** The last shape of the rope being pulled, for its recoil. */
    private val pulled = FloatArray((GONE_PIECES + 1) * 3)
    private var pulling = false
    /** A rope was tied this frame, so the pulled one does not recoil. */
    var tied = false
    /** Ropes on their way out: they run back to their start and are gone. */
    private class Gone { val pts = FloatArray((GONE_PIECES + 1) * 3); var age = 9f; /** Where the coil stands that it flies back to, if [far]. */ var far = false; var x = 0f; var y = 0f; var z = 0f }
    private val gone = Array(3) { Gone() }

    init {
        fun tones(i: Int, c: Paint, dark: Float, snow: Float) {
            for (k in 0..1) { val d = if (k == 0) 1f else dark; val o = i * 6 + k * 3
                tones[o] = (c.r + (Paint.SNOW.r - c.r) * snow) * d; tones[o + 1] = (c.g + (Paint.SNOW.g - c.g) * snow) * d; tones[o + 2] = (c.b + (Paint.SNOW.b - c.b) * snow) * d }
        }
        tones(LAID, Paint.ROPE, DARK, 0f); tones(PALE, Paint.ROPE, 0.6f, 0f); tones(STEEP, Paint.RED, 0.75f, 0f); tones(BAR, Paint.SNOW, 0.9f, 0f)
        for (q in 0..5) tones[HAUL * 6 + q] = (if (q < 3) Paint.SNOW else Paint.BLUE).let { when (q % 3) { 0 -> it.r; 1 -> it.g; else -> it.b } }
        tones(GHOST, Paint.ROPE, 0.85f, 0.5f); tones(GHOST_STEEP, Paint.RED, 0.85f, 0.5f)
    }

    /** Never shaded: a rope keeps its paints' own light under every sky (art bible, section 3), its strands make it round. */
    private fun cord(pen: Pen, xyz: FloatArray, count: Int, rad: Float, sides: Int, twist: Float, tone: ByteArray, tones: FloatArray) {
        // Every second piece keeps the light strand, so that from the chair a rope is orange with dark marks and not half black.
        var i = 1; while (i < count - 1) { if (tone[i] == LAID.toByte()) tone[i] = PALE.toByte(); i += 2 }
        val was = pen.shade; pen.shade = false; pen.cord(xyz, count, rad, sides, twist, tone, tones); pen.shade = was
    }

    /** Forgets every rope at once, for a run that starts over: its ropes may carry the old ones' numbers. */
    fun clear() { strands.clear(); for (g in gone) g.age = 9f; pulling = false; tied = false; changes++ }

    fun begin(t: Float, fade: Float) { this.t = t; this.fade = fade; tied = false }

    /** The first and the last point in [pts] of the line itself, as [sample] left them: before and after it the rope lies on the snow. */
    private var lo = 0; private var hi = 0
    /**
     * Samples [l] into [pts] in pieces of about [piece] metres and paints them by the steep rule, unless they [ride] it
     * down; returns the points. The line runs from rim to rim (`Rope ends` in full-game-rules.md); where it ends beside
     * the ledge [from] or [to] names, the rope goes on over the snow to the tie ring in the ledge's middle.
     */
    private fun sample(l: Line, piece: Float, ghost: Boolean, ride: Boolean = false, from: P3? = null, to: P3? = null): Int {
        val n = ceil(l.length / piece).toInt().coerceIn(3, MAX_PIECES)
        val laid = if (strands.size <= FEW) ON_SNOW else 1
        l.point(0f, pts, 0); lo = if (from != null && beside(from, 0)) laid else 0; hi = lo + n
        for (i in 0..n) l.point(i.toFloat() / n, pts, (lo + i) * 3)
        val end = if (to != null && beside(to, hi * 3)) laid else 0
        if (lo > 0) snow(from!!, lo, -1, lo); if (end > 0) snow(to!!, hi, 1, end)
        for (i in 0 until n) {
            val steep = !ride && abs(l.slope((i + 0.5f) / n)) > knobs.climbLimit
            tone[lo + i] = (if (ghost) { if (i % 3 == 2) -1 else if (steep) GHOST_STEEP else GHOST } else if (steep) { if (i % 3 == 2) BAR else STEEP } else LAID).toByte()
        }
        for (i in 0 until lo) tone[i] = LAID.toByte(); for (i in hi until hi + end) tone[i] = LAID.toByte()
        return hi + end + 1
    }
    /** The point at [o] of [pts] is at the rim of the ledge at [p]: neither at its middle nor away from it. */
    private fun beside(p: P3, o: Int): Boolean { val x = pts[o] - p.x; val z = pts[o + 2] - p.z; val d = x * x + z * z; return d > 0.006f * 0.006f && d < 0.13f * 0.13f && abs(pts[o + 1] - p.y) < 0.02f }
    /** From the point [at] of [pts] in [n] pieces to the tie ring of the ledge at [p], written forward or, [way] -1, backward. */
    private fun snow(p: P3, at: Int, way: Int, n: Int) {
        val o = at * 3
        for (k in 1..n) { val u = k.toFloat() / n; val q = (at + way * k) * 3; pts[q] = pts[o] + (p.x - pts[o]) * u; pts[q + 1] = pts[o + 1] + (p.y + RING - pts[o + 1]) * u; pts[q + 2] = pts[o + 2] + (p.z - pts[o + 2]) * u }
    }
    private fun rides(r: Rope) = r.zip && r.b.at.y < r.a.at.y

    private fun knot(pen: Pen, o: Int, rad: Float, c: Paint = Paint.ROPE) { pen.paint(c, if (c == Paint.ROPE) 0.85f else 1f); pen.ball(pts[o], pts[o + 1], pts[o + 2], rad, rad, rad, 5, 2) }

    /** The ropes that hang still, for a mesh of their own with [room] quads that is sent only when [changes] moves. Seen from any side. */
    fun settled(pen: Pen, room: Int) {
        pen.reset()
        var all = 0f
        for (i in strands.indices) if (strands[i].settled) all += strands[i].rope.length
        val piece = piece(all, strands.size, room)
        for (i in strands.indices) {
            val s = strands[i]; if (!s.settled) continue
            val c = sample(s.rope, piece, false, rides(s.rope), s.rope.a.at, s.rope.b.at)
            cord(pen, pts, c, ROPE_R, SIDES, LAY, tone, tones); knot(pen, 0, KNOT); knot(pen, (c - 1) * 3, KNOT)
        }
    }

    fun watch(run: Run, dt: Float) {
        val hover = run.hover
        for (i in strands.indices) strands[i].seen = false
        for (i in run.ropes.indices) {
            val r = run.ropes[i]; var s: Strand? = null
            for (j in strands.indices) if (strands[j].rope.id == r.id) { s = strands[j]; break }
            if (s == null) { s = Strand(r); strands.add(s) }
            s.seen = true; s.twang = max(0f, s.twang - dt / 0.6f); s.grip = (s.grip + (if (r.held) dt else -dt) / 0.16f).coerceIn(0f, 1f)
            val still = !r.held && !r.loose && r.tug < 0.01f && abs(r.sway) < 0.0004f && s.twang == 0f && fade >= 1f && abs(gale) < BOW && r.wasted <= 0f && ice(r) <= 0f && !(hover != null && hover.target == Target.Rope && hover.id == r.id)
            // A swaying rope passes the middle often: calm only when it has stayed there.
            s.calm = if (still) s.calm + dt else 0f
            val now = s.calm > 0.35f
            if (now != s.settled) { s.settled = now; s.fresh = now; changes++ }
        }
        var i = 0
        while (i < strands.size) {
            val s = strands[i]
            if (s.seen) { i++; continue }
            if (s.settled) changes++
            for (k in 0..GONE_PIECES) s.rope.point(k.toFloat() / GONE_PIECES, pts, k * 3)
            // What the ice let go goes back on the coil, wherever that stands: it is seen to fly there.
            leave(pts, if (ice(s.rope) > 0.99f) run.coilOn.at else null); strands.removeAt(i)
        }
    }
    /** How far the ice at either end has cracked. */
    private fun ice(r: Rope) = max(r.a.crack, r.b.crack)

    private fun leave(from: FloatArray, coil: P3? = null) {
        var g = gone[0]; for (h in gone) if (h.age > g.age) g = h
        from.copyInto(g.pts, 0, 0, g.pts.size); g.age = 0f
        g.far = coil != null; if (coil != null) { g.x = coil.x; g.y = coil.y + 0.01f; g.z = coil.z }
    }

    /** A rope flies back, or twangs from being tied, or is about to come off. */
    val hurried: Boolean get() { for (g in gone) if (g.age < (if (g.far) BACK_TIME else GONE_TIME)) return true; for (i in strands.indices) { val s = strands[i]; if (s.twang > 0.2f || s.rope.loose || s.rope.tug > 0.05f) return true }; return false }
    private fun isLive(s: Strand) = !s.settled || s.fresh

    fun draw(pen: Pen, run: Run, dt: Float) {
        val pull = run.pull; val ghost = pull?.ghost
        var all = (pull?.length ?: 0f) + (ghost?.length ?: 0f)
        for (i in strands.indices) if (isLive(strands[i])) all += strands[i].rope.length
        val left = (budget - pen.count - 40).coerceAtLeast(60)
        val piece = max(PIECE, all * SEEN_SIDES / left)
        for (i in strands.indices) {
            val s = strands[i]; val r = s.rope
            if (lively && r.zip && (rides(r) || !r.climbable)) bead(pen, r)
            if (!isLive(s)) continue
            val c = sample(r, piece, false, rides(r), r.a.at, r.b.at); val crack = ice(r)
            // The twang of tying, a climber's tug, ice giving way, a rope about to come off: all shakes, on top of the simulation's sway.
            val shake = 0.006f * s.twang * s.twang * sin(t * 48f) + 0.005f * r.tug * sin(t * 40f) + 0.0025f * crack * sin(t * 55f); val writhe = if (r.loose) 0.005f else 0f
            if (shake != 0f || writhe != 0f) for (k in lo + 1 until hi) {
                val u = (k - lo).toFloat() / (hi - lo); val env = 4f * u * (1f - u)
                pts[k * 3 + 1] += env * (shake + writhe * sin(t * 21f + u * 14f)); pts[k * 3] += env * writhe * cos(t * 17f + u * 11f)
            }
            // The wind bows a rope up and along; one with people on it leans less, and they with it ([PeakLive]).
            val force = force * free(r)
            if (force > 0f) { val high = push(r)
                for (k in lo + 1 until hi) { val u = (k - lo).toFloat() / (hi - lo); val env = 4f * u * (1f - u); pts[k * 3] += env * high * along; pts[k * 3 + 2] += env * high; pts[k * 3 + 1] += env * high + buck(r, u) } }
            race(pen, force, r.id)
            val h = run.hover
            // Take this one back: it swells and shrinks 1.5 times a second, its knots yellow.
            val waste = r.wasted > 0f && !r.held
            val fat = if (waste) 1.3f + 0.3f * sin(t * 1.5f * TAU) else if (h != null && h.target == Target.Rope && h.id == r.id) 1.6f else if (r.held) 1.35f else 1f
            cord(pen, pts, c, ROPE_R * fat * fade, SIDES, LAY, tone, tones)
            val big = KNOT * fade * if (waste) 0.6f + 0.5f * fat else 1f
            knot(pen, 0, big, if (waste) Paint.YELLOW else if (r.a.crack > 0f) Paint.ICE else Paint.ROPE); knot(pen, (c - 1) * 3, big, if (waste) Paint.YELLOW else if (r.b.crack > 0f) Paint.ICE else Paint.ROPE)
        }
        if (pull != null) {
            for (k in 0..GONE_PIECES) pull.point(k.toFloat() / GONE_PIECES, pulled, k * 3)
            val c = sample(pull, piece, false, zips && pull.zip, pull.from.at, if (ghost == null) pull.target?.at else null)
            if (pull.taut) for (k in lo + 1 until hi) pts[k * 3 + 1] += 0.0012f * sin(t * 90f + k * 2f)
            if (lively && pull.tie == Tie.Recoil && ghost == null) limp(c)
            cord(pen, pts, c, ROPE_R * fade, SIDES, LAY, tone, tones); knot(pen, 0, KNOT * fade); knot(pen, (c - 1) * 3, KNOT * (if (pull.taut || !lively) 1.25f else 1f) * fade)
            if (ghost != null) { val g = sample(ghost, max(piece, 0.012f), true); cord(pen, pts, g, GHOST_R * fade, 4, 0f, tone, tones) }
        }
        if (pull == null && pulling && !tied) leave(pulled)
        pulling = pull != null
        for (g in gone) {
            val long = if (g.far) BACK_TIME else GONE_TIME; if (g.age >= long) continue
            g.age += dt
            val way = smooth(g.age / long); val k = 1f - way * if (g.far) 0.9f else 1f; val c = GONE_PIECES + 1
            // Runs home to its start, whipping.
            for (i in 0 until c) {
                val u = i.toFloat() / GONE_PIECES * k * GONE_PIECES; val a = min(u.toInt(), GONE_PIECES - 1); val f = u - a
                for (q in 0..2) pts[i * 3 + q] = g.pts[a * 3 + q] + (g.pts[a * 3 + 3 + q] - g.pts[a * 3 + q]) * f
                if (g.far) { pts[i * 3] += (g.x - pts[i * 3]) * way; pts[i * 3 + 1] += (g.y - pts[i * 3 + 1]) * way + 0.07f * sin(PI * way); pts[i * 3 + 2] += (g.z - pts[i * 3 + 2]) * way }
                pts[i * 3 + 1] += 0.02f * (1f - k) * sin(i * 0.9f + t * 30f) * i / GONE_PIECES
            }
            tone.fill(LAID.toByte(), 0, GONE_PIECES)
            cord(pen, pts, c, ROPE_R * (0.4f + 0.6f * k) * fade, 4, LAY, tone, tones)
        }
    }

    /** Will not hold: the last pieces of the rope in [pts] turn pale, curl up 2 cm and wag. */
    private fun limp(c: Int) {
        val n = min(5, c - 2); val wag = 0.004f * sin(t * 9f); val o = (c - 1) * 3
        val dx = pts[o] - pts[o - 3]; val dz = pts[o + 2] - pts[o - 1]; val l = 1f / sqrt(dx * dx + dz * dz).coerceAtLeast(1e-4f)
        for (k in 1..n) {
            val u = k.toFloat() / n; val i = (c - 1 - n + k) * 3
            pts[i + 1] += 0.020f * u * u; pts[i] += -dz * l * wag * u; pts[i + 2] += dx * l * wag * u; tone[c - 2 - n + k] = GHOST.toByte()
        }
    }

    /** A zip line: a bead of snow runs down it every 1.2 s. */
    private fun bead(pen: Pen, r: Rope) {
        val u = (t / 1.2f) % 1f; r.point(if (r.a.at.y >= r.b.at.y) u else 1f - u, pts, 0)
        val s = 0.0048f * min(1f, min(u, 1f - u) * 8f) * fade; if (s < 2e-4f) return
        pen.paint(Paint.SNOW); pen.ball(pts[0], pts[1], pts[2], s, s, s, 6, 2)
    }

    /** The haul's rope between two places: thicker than a climber's, with the ink edge of all signs, a second cord behind it as [eye] sees it. */
    fun plain(pen: Pen, ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, eye: com.pico.spatial.core.math.Vector3) {
        val n = 12
        for (i in 0..1) { val x = if (i == 0) ax else bx; val y = if (i == 0) ay else by; val z = if (i == 0) az else bz; val dx = x - eye.x; val dy = y - eye.y; val dz = z - eye.z; val l = BEHIND / sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.05f)
            pts[i * 3] = x + dx * l; pts[i * 3 + 1] = y + dy * l; pts[i * 3 + 2] = z + dz * l }
        cord(pen, pts, 2, HAUL_R * 1.55f * fade, SIDES, 0f, PLAIN, INKED)
        for (i in 0..n) { val u = i.toFloat() / n; pts[i * 3] = ax + (bx - ax) * u; pts[i * 3 + 1] = ay + (by - ay) * u; pts[i * 3 + 2] = az + (bz - az) * u }
        tone.fill(HAUL.toByte(), 0, n); cord(pen, pts, n + 1, HAUL_R * fade, SIDES, LAY, tone, tones)
    }

    /**
     * Loose snow that races along the rope in [pts] with the wind and is torn off at its end: flat scraps that jump over it, each with a tail.
     * [force] 0..1 how hard it blows, [seed] so that no two ropes look alike.
     */
    private fun race(pen: Pen, force: Float, seed: Int) {
        if (hi <= lo || force <= 0f) return
        val way = if ((pts[hi * 3] - pts[lo * 3]) * along >= 0f) 1f else -1f; val was = pen.shade; pen.shade = false; pen.reset(); pen.paint(Paint.SNOW)
        // As many as it is long, so that the rope is seen between them.
        val dl = pts[hi * 3] - pts[lo * 3]; val dh = pts[hi * 3 + 1] - pts[lo * 3 + 1]; val many = (sqrt(dl * dl + dh * dh) / 0.045f).toInt().coerceIn(2, Thrift.some(RACERS))
        for (i in 0 until many) {
            val h = (i * 0.618034f + seed * 0.37f) % 1f; val u = (t * (1.1f + 0.7f * h) + h * 5f + i.toFloat() / many) % 1f; val q = lo + (if (way > 0f) u else 1f - u) * (hi - lo); val a = q.toInt().coerceIn(lo, hi - 1); val f = q - a; val o = a * 3
            val x = pts[o] + (pts[o + 3] - pts[o]) * f; val y = pts[o + 1] + (pts[o + 4] - pts[o + 1]) * f; val z = pts[o + 2] + (pts[o + 5] - pts[o + 2]) * f
            var dx = (pts[o + 3] - pts[o]) * way; var dy = (pts[o + 4] - pts[o + 1]) * way; val l = sqrt(dx * dx + dy * dy).coerceAtLeast(1e-4f); dx /= l; dy /= l
            val k = force * fade * (0.35f + 0.65f * sin(PI * u)); val big = (0.0035f + 0.0030f * h) * k; val tail = (0.020f + 0.020f * h) * k; val up = 0.005f + 0.007f * abs(sin(t * 9f + i * 2.1f)); val nx = -dy * big; val ny = dx * big; val py = y + up; val pz = z + 0.004f
            pen.quad(x - dx * tail, py - dy * tail, pz, x - nx, py - ny, pz, x + dx * big * 1.3f, py + dy * big * 1.3f, pz, x + nx, py + ny, pz, 0f, 0f, 1f)
        }
        pen.shade = was
    }

    /** Rule 8: those close together on one rope are joined, waist to waist; [waist] writes where a climber's is. */
    fun line(pen: Pen, run: Run, waist: (id: Int, to: FloatArray, o: Int) -> Unit) {
        val cs = run.climbers
        for (i in cs.indices) {
            val a = cs[i]; if (!roped(a)) continue
            var best: Climber? = null; var gap = 2f * knobs.spacing
            for (j in cs.indices) {
                val b = cs[j]; if (j == i || b.rope != a.rope || !roped(b)) continue
                val ahead = b.ropeT > a.ropeT || b.ropeT == a.ropeT && j < i
                val dx = b.at.x - a.at.x; val dy = b.at.y - a.at.y; val dz = b.at.z - a.at.z; val d = sqrt(dx * dx + dy * dy + dz * dz)
                if (ahead && d <= gap) { gap = d; best = b }
            }
            val b = best ?: continue
            waist(a.id, pts, 0); waist(b.id, pts, 12)
            for (k in 1..3) { val u = k / 4f; for (q in 0..2) pts[k * 3 + q] = pts[q] + (pts[12 + q] - pts[q]) * u; pts[k * 3 + 1] -= 0.016f * u * (1f - u) }
            tone.fill(LAID.toByte(), 0, 4)
            cord(pen, pts, 5, LINE_R * fade, 4, 0f, tone, tones)
        }
    }
    private fun roped(c: Climber) = c.rope >= 0 && (c.state == ClimberState.Walk || c.state == ClimberState.Crouch)

    companion object {
        /** How long the pieces of [ropes] still ropes, [all] metres together, must be to fit into [room] quads with their ends and knots. */
        fun piece(all: Float, ropes: Int, room: Int) = max(PIECE, all * SIDES / (room - ropes * (if (ropes <= FEW) 56f else 36f) - 20f).coerceAtLeast(50f))
        /** The second strand of a rope is this much darker than the first (art bible, section 2). */
        /** So dark that a rope has 3 to 1 on any rock and snow: the bright strand on dark rock, this one on sunlit rock and on snow. */
        /** In a colour of four bytes 0.01 would round up. */
        const val DARK = 0.0055f
        /** The haul's rope, and how far behind it its edge lies, metres. */ private const val HAUL_R = 0.0034f; private const val BEHIND = 0.006f
        private val PLAIN = ByteArray(2); private val INKED = FloatArray(6) { when (it % 3) { 0 -> Paint.INK.r; 1 -> Paint.INK.g; else -> Paint.INK.b } }
        const val ROPE_R = 0.002f; const val GHOST_R = 0.0013f; const val LINE_R = 0.00075f; const val KNOT = 0.0042f
        /** The knot at a tie ring, over the snow. */
        const val RING = 0.0042f
        /** Pieces of rope over the snow at each end while there are no more than [FEW] ropes: one a rope when there are more. */
        const val ON_SNOW = 3; const val FEW = 6
        /** Shortest piece of rope, its sides, how many of those face the eye, and its turn a piece: half a side, so the two colours cross. */
        const val PIECE = 0.010f; const val SIDES = 4; const val SEEN_SIDES = 2.8f; /** A quarter turn a piece with four sides: the two strands run round the rope as in a laid one. */ const val LAY = -TAU / 4
        const val MAX_PIECES = 96; const val GONE_PIECES = 16; const val GONE_TIME = 0.32f; /** The same for one that flies back to a coil elsewhere. */ const val BACK_TIME = 1.1f; private const val PI = 3.1415927f
        /** From this much wind on the ropes bow. */
        const val BOW = 0.5f; /** How far a rope bucks in a full gust, metres. */ const val BUCK = 0.014f; /** Scraps of snow on one rope. */ private const val RACERS = 9
        const val LAID = 0; const val STEEP = 1; const val BAR = 2; const val GHOST = 3; const val GHOST_STEEP = 4; const val PALE = 5; /** The haul's rope, white and blue: no way for a climber. */ const val HAUL = 6; const val TONES = 7
    }
}
