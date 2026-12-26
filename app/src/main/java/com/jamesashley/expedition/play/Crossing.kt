package com.jamesashley.expedition.play

import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Stand
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Tells whether the player has ever got up: seated players are offered only what they reach by turning. [step] once a frame. */
class Chair {
    private var x = 0f; private var z = 0f; private var begun = false; private var away = 0f
    /** Has sat in one place since the start. */
    var never = true; private set
    /** The eye, and how high it is over the floor. */
    fun step(dt: Float, eye: P3, over: Float) {
        if (!begun) { begun = true; x = eye.x; z = eye.z }
        // For a moment is no getting up: somebody leans over, or the headset finds its place again.
        away = if (over >= Across.SITS || hypot(eye.x - x, eye.z - z) > Across.LEFT) away + dt else 0f
        if (away > 0.7f) never = false
    }
}

/**
 * The way over to one place: its [flag], the [stand] of the next mountain there, where the six [land] (its camp), and the rope as [Ways.POINTS] points in
 * [line] (x, y, z), from the summit to the top of the flag's pole. [peg]: it runs over a peg on a small cloud there, above something real.
 */
class Way(val flag: Flag, val stand: Stand, val land: P3, val line: FloatArray, val peg: P3?) {
    /** The rope's own length, metres. */
    val length: Float = run { var l = 0f; for (i in 1 until Ways.POINTS) l += Ways.piece(line, i); l }
    val end get() = P3(line[line.size - 3], line[line.size - 2], line[line.size - 1])
}

/**
 * One search for the next place, from both sides: [Ways.pick] fills it in on its own thread, and whoever waits reads how far it is. "Not found yet" is not "there is
 * none": [over] tells them apart, [best] is the best way so far, [notes] says of each flag why it was refused and how long that took. [stop] when nobody waits any more.
 */
class Hunt {
    /** The best way found until now; the last word once it is [over]. */
    @Volatile var best: Way? = null; internal set
    /** Every flag has been tried, or the right one was found. */
    @Volatile var over = false; internal set
    /** When it was asked for, when a thread took it up and when it ended, nanoseconds; 0: not yet. */
    val asked = System.nanoTime(); @Volatile var begun = 0L; internal set; @Volatile var ended = 0L; internal set
    @Volatile var stopped = false; private set
    private val lines = java.util.concurrent.ConcurrentLinkedQueue<String>()
    fun stop() { stopped = true }
    /** What has been found out since the last call. */
    fun notes(): List<String> { val out = ArrayList<String>(); while (true) out += lines.poll() ?: break; return out }
    /** Milliseconds it waited for its thread; and milliseconds it has thought. */
    val waited get() = ((if (begun == 0L) System.nanoTime() else begun) - asked) / 1e6
    val thought get() = if (begun == 0L) 0.0 else ((if (ended == 0L) System.nanoTime() else ended) - begun) / 1e6
    internal var why = ""; internal var tried = 0
    internal fun note(f: Flag, ns: Long, said: String) { tried++; lines += "flag ${f.number}, ${f.piece.label} %.2f m over the floor: $said, %.0f ms".format(f.piece.over, ns / 1e6) }
    internal fun say(s: String) { lines += s }
}

/** Which place comes next, and how the rope gets there. Pure arithmetic of some ten to hundred milliseconds: off the main thread. */
object Ways {
    /** Points of a rope. */
    const val POINTS = 33

    /**
     * The best next place. [from]: the rope's coil at the summit; [present]: the foot of the mountain they are on; [before]: the flag they came from, or null;
     * [seated]: see [Chair]; [asks]: what the next mountain wants (a `Camps.Asks`). Furniture first, for everybody: what is in reach by turning, then what the player
     * walks over to ([Walk]); a top at the height of the hands before a low one over which the mountain would be lifted, also when the low one is nearer; one whose top is well under the eye ([Across.UNDER]) before a higher one. Bare floor only when no furniture fits at all. Straight back
     * goes only whoever has no other furniture; from the chair, whoever has none in reach. Null: there is none, and the game goes on where it is; or [hunt], which can be
     * read meanwhile, was stopped.
     */
    fun pick(room: Furniture, flags: List<Flag>, from: P3, present: P3, before: Flag?, eye: P3, look: P3, seated: Boolean, asks: Any? = null, hunt: Hunt = Hunt()): Way? {
        hunt.begun = System.nanoTime()
        try { val w = search(room, flags, from, present, before, eye, look, seated, asks, hunt); if (!hunt.stopped) { hunt.best = w; hunt.over = true }; return w } finally { hunt.ended = System.nanoTime() }
    }
    private fun search(room: Furniture, flags: List<Flag>, from: P3, present: P3, before: Flag?, eye: P3, look: P3, seated: Boolean, asks: Any?, hunt: Hunt): Way? {
        // Each flag is thought through once, whatever the order asks for it again.
        val known = HashMap<Flag, Way?>()
        fun ask(f: Flag, turning: Boolean): Way? {
            if (f in known) return known[f]?.takeIf { !turning || reaches(it.stand, eye) }
            if (turning && !room.near(f.piece, eye)) return null
            val t = System.nanoTime(); hunt.why = ""; val w = way(room, f, from, present, eye, asks, false, hunt); if (hunt.stopped) return null
            known[f] = w; hunt.note(f, System.nanoTime() - t, if (w == null) hunt.why else if (reaches(w.stand, eye)) "a way, in reach" else "a way, to walk to"); return w?.takeIf { !turning || reaches(it.stand, eye) }
        }
        for (f in flags) { val d = hypot(f.at.x - present.x, f.at.z - present.z); if (d !in Across.SHORTEST..Across.LONGEST) hunt.note(f, 0L, if (d < Across.SHORTEST) "too near, %.2f m".format(d) else "too far, %.2f m".format(d)) }
        val far = flags.associateWith { hypot(it.at.x - present.x, it.at.z - present.z) }.filter { it.value in Across.SHORTEST..Across.LONGEST }
        val things = far.keys.filter { it.piece.label != Label.Floor }.sortedBy { far.getValue(it) + side(eye, look, it.at) * Across.ASIDE }
        val fresh = things.filter { it !== before }; val old = things.filter { it === before }; var high: Way? = null
        fun first(of: List<Flag>, turning: Boolean): Way? {
            // As [Furniture.fit] decides it: under that the mountain is lifted.
            val high0 = if (turning) eye.y else room.stands(eye.y); for (f in of.sortedBy { (if (turning || room.near(it.piece, eye)) eye.y else high0) - it.piece.y > Camps.LOW_HAND }) { if (hunt.stopped) return null; val w = ask(f, turning) ?: continue; if ((if (turning) eye.y else reaching(room, w.stand, eye)) - w.stand.foot.y >= Across.UNDER) return w; if (high == null) { high = w; hunt.best = w } }
            return null }
        val low = if (seated) first(fresh, true) ?: first(old, true) ?: first(fresh, false) ?: first(old, false) else first(fresh, true) ?: first(fresh, false) ?: first(old, true) ?: first(old, false)
        (low ?: high)?.let { return it }
        // A piece so near to another one's flag that it got none.
        for (p in room.pieces) if (!hunt.stopped && flags.none { it.piece === p } && hypot(p.flag.x - present.x, p.flag.z - present.z) in Across.SHORTEST..Across.LONGEST) ask(Flag(BARE, p.flag, p), false)?.let { return it }
        // A floor without a flag gets one now: the look round shows floors only where there is little furniture.
        for (f in flags.filter { it.piece.label == Label.Floor }.ifEmpty { room.floors.map { Flag(BARE, it.flag, it) } }.sortedBy { side(eye, look, it.at) })
            if (!hunt.stopped && hypot(f.at.x - present.x, f.at.z - present.z) >= Across.SHORTEST) ask(f, false)?.let { return it }
        return null
    }
    /** The number of a flag that was not among the room's: no new scan takes it away. */
    const val BARE = -1
    /** The mountain at [s] is climbed from [eye] without getting up. */
    fun reaches(s: Stand, eye: P3) = hypot(s.foot.x - eye.x, s.foot.z - eye.z) <= Camps.FAR + 0.05f && eye.y - s.foot.y in Camps.HIGH - 0.06f..Camps.LOW_HAND + 0.05f
    /** How high the eye is that climbs the mountain at [s]: the player's here, or that of whoever has got up and walked there. */
    private fun reaching(room: Furniture, s: Stand, eye: P3) = if (reaches(s, eye)) eye.y else room.stands(eye.y)

    /** The way to [f] for a player at [eye], or null: no mountain fits there now, or no rope gets there. Also asked again when the rope is tied. [turning]: only if it is in reach without getting up. [hunt] hears why not. */
    fun way(room: Furniture, f: Flag, from: P3, present: P3, eye: P3, asks: Any? = null, turning: Boolean = false, hunt: Hunt? = null): Way? {
        val s = room.refit(f.piece, eye, asks, turning) { hunt?.stopped == true }?.stand ?: run { hunt?.why = "no mountain fits"; return null }
        val off = hypot(s.foot.x - present.x, s.foot.z - present.z); if (off < Across.SHORTEST - 0.1f) { hunt?.why = "the mountain would be too near, %.2f m".format(off); return null }
        if (turning && !reaches(s, eye)) return null
        val land = Camps.mark(asks as? Camps.Asks ?: Furniture.ASKS, s)
        val r = rope(room, from, land, eye) ?: rope(room, from, land) ?: run { hunt?.why = blocked(room, from, land); return null }
        return Way(f, s, land, r.first, r.second)
    }
    /** What is in the way of the straight rope to the highest pole, for the log. */
    private fun blocked(room: Furniture, a: P3, land: P3): String {
        val l = hang(a, P3(land.x, land.y + Across.POLES.last(), land.z), 0f)
        for (i in 0 until POINTS) { val o = i * 3; if (!room.clear(l[o], l[o + 1], l[o + 2], Across.CLEAR)) return "no rope, something is in the way %.2f m along it, %.2f m over the floor (at %.2f %.2f %.2f)".format(a.to(P3(l[o], l[o + 1], l[o + 2])), l[o + 1] - room.floor, l[o], l[o + 1], l[o + 2]) }
        return "no rope, though the straight one is free"
    }

    /** A rope from [a] to a pole over [land], [Across.CLEAR] of everything real: with less slack, on a higher pole, at last over a peg in the air. [head]: nor through whoever stands there. */
    internal fun rope(room: Furniture, a: P3, land: P3, head: P3? = null): Pair<FloatArray, P3?>? {
        for (pole in Across.POLES) { val b = P3(land.x, land.y + pole, land.z); for (sag in Across.SAGS) { val l = hang(a, b, sag); if (clear(room, l, head)) return l to null } }
        for (up in Across.PEGS) for (pole in Across.POLES) for (at in PLACES) { val b = P3(land.x, land.y + pole, land.z)
            val p = P3(a.x + (b.x - a.x) * at, max(a.y, b.y) + up, a.z + (b.z - a.z) * at); if (p.y - room.floor > HIGHEST) continue
            val l = over(a, p, b); if (clear(room, l, head)) return l to p }
        return null
    }
    /** The rope [l] stays [Across.FACE] from the middle of a head at [e], and out of the neck under it. */
    internal fun passes(l: FloatArray, e: P3): Boolean { for (i in 0 until POINTS) if (l[i * 3 + 1] in e.y - 0.45f..e.y + 0.30f && hypot(l[i * 3] - e.x, l[i * 3 + 2] - e.z) < Across.FACE) return false; return true }
    private fun clear(room: Furniture, l: FloatArray, head: P3?): Boolean {
        if (head != null && !passes(l, head)) return false
        // From the far end: that is where most things stand.
        for (i in POINTS - 1 downTo 0) if (!room.clear(l[i * 3], l[i * 3 + 1], l[i * 3 + 2], Across.CLEAR)) return false; return true
    }
    /** From [a] to [b], hanging through by [sag] of its length. */
    fun hang(a: P3, b: P3, sag: Float, out: FloatArray = FloatArray(POINTS * 3)): FloatArray { val deep = 4 * sag * a.to(b)
        for (i in 0 until POINTS) { val t = i / (POINTS - 1f); out[i * 3] = a.x + (b.x - a.x) * t; out[i * 3 + 1] = a.y + (b.y - a.y) * t - deep * t * (1 - t); out[i * 3 + 2] = a.z + (b.z - a.z) * t }; return out }
    private fun over(a: P3, p: P3, b: P3): FloatArray { val out = FloatArray(POINTS * 3); val l = a.to(p); val r = p.to(b); val n = ((POINTS - 1) * l / (l + r)).toInt().coerceIn(2, POINTS - 3)
        for (i in 0 until POINTS) { val one = i <= n; val t = if (one) i.toFloat() / n else (i - n).toFloat() / (POINTS - 1 - n); val u = if (one) a else p; val v = if (one) p else b
            out[i * 3] = u.x + (v.x - u.x) * t; out[i * 3 + 1] = u.y + (v.y - u.y) * t; out[i * 3 + 2] = u.z + (v.z - u.z) * t }; return out }
    /** The length of the piece before point [i]. */
    internal fun piece(l: FloatArray, i: Int): Float { val o = i * 3; val x = l[o] - l[o - 3]; val y = l[o + 1] - l[o - 2]; val z = l[o + 2] - l[o - 1]; return sqrt(x * x + y * y + z * z) }
    /** Degrees between the look and [p], level. */
    private fun side(eye: P3, look: P3, p: P3) = Tour.angle(P3(eye.x, 0f, eye.z), P3(look.x, 0f, look.z), P3(p.x, 0f, p.z))
    private val PLACES = floatArrayOf(0.5f, 0.3f, 0.7f)
    /** No peg is nearer to a ceiling than this lets it, metres over the floor. */
    private const val HIGHEST = 2.1f
}

/** What the player does in this frame. The caller keeps one and fills it: hands 0 and 1 are the player's, 2 is the system's look-and-pinch, closed only when it is on the rope's end. */
class Doing {
    val x = FloatArray(2); val y = FloatArray(2); val z = FloatArray(2)
    /** The hand is seen; its fingers (or the system's pinch) are closed. */
    val seen = BooleanArray(3); val closed = BooleanArray(3)
    /** Only the head tells where the player looks: the flag is then met from further beside it. */
    var head = false
}

/**
 * The rope across the room (design/across-the-room.md, 2). The coil at the summit waits; the player pinches the rope's end and carries it to the flag, or
 * pinches and looks at the flag; where they let go it is tied, and the six slide over. Knows no SDK. Call [step] once a frame while the game is not held,
 * [hold] when it is. Example:
 * `val c = Crossing(way); c.step(dt, eye, look, doing); if (c.tied) refit { c.settle(it) }; if (c.done) climb(c.way.stand)`.
 */
class Crossing(way: Way) {
    enum class Phase { Waits, Held, Back, Flies, Slides, Done }
    enum class By { Hand, Look, Six }
    var way = way; private set
    var phase = Phase.Waits; private set
    /** How it was taken last, and in the end tied. */
    var by = By.Hand; private set
    /** The rope was tied in this frame: time to make the mountain, for where the player stands now. And: it was taken; it was let go elsewhere; one has landed. */
    var tied = false; private set
    var taken = false; private set
    var missed = false; private set
    var landed = -1; private set
    /** The rope's end; it is over the flag, so that letting go ties it; the ghost hand shows how. */
    var ex = 0f; private set
    var ey = 0f; private set
    var ez = 0f; private set
    var hot = false; private set
    val help get() = !taught && (phase == Phase.Waits && (clock >= Across.HELP || misses > 0) || phase == Phase.Held && !hot && since >= Across.HELP)
    /** The player has tied one before: no hand, no words. If nothing happens, the six throw it themselves as ever. */ var taught = false
    val done get() = phase == Phase.Done
    /** The rope as it hangs now, [Ways.POINTS] points. */
    val line = FloatArray(Ways.POINTS * 3)
    /** Seconds since the start; without a rope; in this phase. */
    var time = 0f; private set
    var clock = 0f; private set
    var since = 0f; private set
    private var misses = 0; private var hand = -1; private val shut = BooleanArray(3) { true }; private var lost = 0f; private var open = 0f; private var warm = 9f
    private var hx = 0f; private var hy = 0f; private var hz = 0f
    private var old: Way? = null; private var settling = 1f

    init { rest() }
    private val sx get() = way.line[0]
    private val sy get() = way.line[1]
    private val sz get() = way.line[2]
    private fun rest() { ex = sx; ey = sy; ez = sz }

    /** The game is held, or the player away: a pinch from before does not count, and a rope in the hand goes back. */
    fun hold() { shut.fill(true); if (phase == Phase.Held) back() }

    /** Another way, since a new room has taken this place away; only while the rope is not tied. */
    fun replace(w: Way) { if (phase > Phase.Back) return; way = w; if (phase != Phase.Waits) enter(Phase.Waits); hand = -1; hot = false; shut.fill(true); rest() }
    /** The same place, reckoned for where the player stood when the rope was tied. Taken until the first of the six is half across; then it is too late. */
    fun settle(w: Way): Boolean {
        if (phase < Phase.Flies || phase == Phase.Done || phase == Phase.Slides && t(0) > 0.5f) return false
        if (way.land.to(w.land) > 0.005f) { old = way; settling = 0f }; way = w; return true
    }

    fun step(dt: Float, eye: P3, look: P3, d: Doing) {
        tied = false; taken = false; missed = false; landed = -1; time += dt; since += dt
        if (settling < 1f) settling = min(1f, settling + dt / 0.4f)
        when (phase) {
            Phase.Waits -> { clock += dt; if (!take(eye, look, d) && clock >= Across.THROW) { by = By.Six; tie() } }
            Phase.Held -> carry(dt, eye, look, d)
            Phase.Back -> { clock += dt; val k = 1f - min(1f, since / Across.BACK).let { it * it * (3 - 2 * it) }; ex = sx + (hx - sx) * k; ey = sy + (hy - sy) * k; ez = sz + (hz - sz) * k; if (since >= Across.BACK) { rest(); enter(Phase.Waits) } }
            Phase.Flies -> { val u = min(1f, since / Across.FLIGHT); val n = way.line.size; ex = hx + (way.line[n - 3] - hx) * u; ey = hy + (way.line[n - 2] - hy) * u + 0.25f * 4 * u * (1 - u) * min(1f, way.length / 2f); ez = hz + (way.line[n - 1] - hz) * u; if (u >= 1f) enter(Phase.Slides) }
            Phase.Slides -> { val n = way.line.size; ex = way.line[n - 3]; ey = way.line[n - 2]; ez = way.line[n - 1]
                for (i in 0 until SIX) { val a = since - i * Across.NEXT - ride; if (a >= 0f && a - dt < 0f) landed = i }
                if (since >= ride + (SIX - 1) * Across.NEXT + Across.AFTER) enter(Phase.Done) }
            Phase.Done -> {}
        }
        for (k in 0..2) if (k == 2 || d.seen[k]) shut[k] = d.closed[k]
        hang()
    }
    private fun enter(p: Phase) { phase = p; since = 0f }

    /** Fingers that close at the rope's end, or anywhere while the look rests on it. */
    private fun take(eye: P3, look: P3, d: Doing): Boolean {
        val seen = off(eye, look, ex, ey, ez) <= Across.LOOK
        for (k in 0..2) { if (!d.closed[k] || shut[k] || k < 2 && !d.seen[k]) continue
            val near = k < 2 && far(d.x[k], d.y[k], d.z[k], ex, ey, ez) <= Across.TAKE; if (!near && !seen && k < 2) continue
            hand = k; by = if (near) By.Hand else By.Look; lost = 0f; open = 0f; warm = 9f; hot = false; taken = true; enter(Phase.Held); return true }
        return false
    }

    private fun carry(dt: Float, eye: P3, look: P3, d: Doing) {
        // One pinch, told first by the system and a moment later by the fingers: from now on the fingers have it.
        if (hand == 2 && since < 0.4f) for (j in 0..1) if (d.seen[j] && d.closed[j] && !shut[j]) { hand = j; if (far(d.x[j], d.y[j], d.z[j], sx, sy, sz) <= Across.TAKE) by = By.Hand; break }
        val aim = if (d.head) Across.AIM_HEAD else Across.AIM
        val k = hand; val n = way.line.size; val fx = way.line[n - 3]; val fy = way.line[n - 2]; val fz = way.line[n - 1]
        // The whole of the flag is the goal, pole and cloth, for a hand as for a look.
        val low = way.land.y; fun pole(y: Float) = y.coerceIn(low, fy)
        val sees = min(off(eye, look, fx, fy, fz), off(eye, look, fx, (low + fy) / 2, fz)) <= aim
        val here = k == 2 || d.seen[k]
        if (!here) { lost += dt; if (lost > Across.GRACE) { if (hot) tie() else back(); return } } else lost = 0f
        if (here && !d.closed[k]) { open += dt; if (open >= Across.OPEN) { if (hot) tie() else back(); return } } else if (here) open = 0f
        if (here && d.closed[k]) {
            val at: Boolean
            if (by == By.Hand) { ex += (d.x[k] - ex) * min(1f, dt / 0.03f); ey += (d.y[k] - ey) * min(1f, dt / 0.03f); ez += (d.z[k] - ez) * min(1f, dt / 0.03f)
                val out = far(ex, ey, ez, sx, sy, sz) > 0.10f
                // At the flag; or from the chair: held out so that it covers the flag, or carried a little and the look on the flag.
                val hx = ex - eye.x; val hy = ey - eye.y; val hz = ez - eye.z; val aims = min(ray(hx, hy, hz, fx - eye.x, fy - eye.y, fz - eye.z), ray(hx, hy, hz, fx - eye.x, (low + fy) / 2 - eye.y, fz - eye.z)) <= Across.AIM
                at = far(ex, ey, ez, fx, pole(ey), fz) <= Across.REACHED || out && (aims || sees)
            } else {
                // It goes where the look goes, and springs to the flag.
                val r = far(eye.x, eye.y, eye.z, fx, fy, fz); val l = max(1e-4f, look.len()); val q = 1f - kotlin.math.exp(-dt / 0.10f)
                val gx = if (sees) fx else eye.x + look.x / l * r; val gy = if (sees) fy else eye.y + look.y / l * r; val gz = if (sees) fz else eye.z + look.z / l * r
                ex += (gx - ex) * q; ey += (gy - ey) * q; ez += (gz - ez) * q; at = sees
            }
            warm = if (at) 0f else warm + dt
        } else warm += dt
        hot = warm <= Across.SLIP
        if (since > Across.HELD) { if (hot) tie() else back() }
    }
    /** After a miss they wait anew before they throw it themselves, as long as after the help: whoever tries is never overtaken. */
    private fun back() { misses++; clock = Across.HELP; missed = true; hot = false; hand = -1; hx = ex; hy = ey; hz = ez; enter(Phase.Back) }
    private fun tie() { tied = true; hot = false; hand = -1; hx = ex; hy = ey; hz = ez; enter(Phase.Flies) }

    /** The rope's points: a loose one to the hand, the way itself once it is tied. */
    private fun hang() {
        if (phase == Phase.Slides || phase == Phase.Done) { val o = old?.line; val k = settling * settling * (3 - 2 * settling)
            if (o == null || k >= 1f) { old = null; way.line.copyInto(line) } else for (i in line.indices) line[i] = o[i] + (way.line[i] - o[i]) * k; return }
        val x = ex - sx; val y = ey - sy; val z = ez - sz; val deep = 4 * LOOSE * sqrt(x * x + y * y + z * z)
        for (i in 0 until Ways.POINTS) { val t = i / (Ways.POINTS - 1f); line[i * 3] = sx + x * t; line[i * 3 + 1] = sy + y * t - deep * t * (1 - t); line[i * 3 + 2] = sz + z * t }
    }

    // ---- The six.

    /** How long one of them slides, seconds. */
    val ride get() = (way.length / Across.SPEED).coerceIn(Across.QUICKEST, Across.SLOWEST)
    /** How far climber [i] is across: below 0 still at the summit, 0..1 on the rope, over 1 landed. */
    fun t(i: Int) = when (phase) { Phase.Slides -> (since - i * Across.NEXT) / ride; Phase.Done -> 9f; else -> -1f }
    /** The point of the rope for [i] while it slides, into [out]: slow off, slow on. */
    fun at(i: Int, out: FloatArray) {
        val u = t(i).coerceIn(0f, 1f); val e = (if (u < 0.5f) 2 * u * u else 1 - 2 * (1 - u) * (1 - u)) * 0.6f + u * 0.4f
        val q = e * (Ways.POINTS - 1); val k = min(q.toInt(), Ways.POINTS - 2); val f = q - k; for (j in 0..2) out[j] = line[k * 3 + j] + (line[k * 3 + 3 + j] - line[k * 3 + j]) * f
    }
    /** Where [i] stands after landing, into [out]: in an arc round the pole, toward the player's side of the camp. */
    fun stands(i: Int, out: FloatArray) { val a = way.stand.yaw + (i - 2.5f) * 0.42f; out[0] = way.land.x + sin(a) * 0.055f; out[1] = way.land.y; out[2] = way.land.z + kotlin.math.cos(a) * 0.055f }
    /** The last one is across: the old mountain sinks now, and the rope with it. */
    val across get() = phase == Phase.Done || phase == Phase.Slides && t(SIX - 1) >= 1f
    /** Seconds for the figures' own clock (figure/Slide.kt): 0 when the first of them takes the rope, below before that. */
    val clocked get() = when (phase) { Phase.Slides -> since; Phase.Done -> ride + (SIX - 1) * Across.NEXT + Across.AFTER + since; Phase.Flies -> since - Across.FLIGHT; else -> -Across.FLIGHT }
    /** The last one has left the summit. */
    val left get() = phase == Phase.Done || phase == Phase.Slides && since >= (SIX - 1) * Across.NEXT + 0.35f

    private fun far(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float) = sqrt((ax - bx) * (ax - bx) + (ay - by) * (ay - by) + (az - bz) * (az - bz))
    private fun off(eye: P3, look: P3, x: Float, y: Float, z: Float) = ray(look.x, look.y, look.z, x - eye.x, y - eye.y, z - eye.z)
    /** Degrees between two directions. */
    private fun ray(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float): Float { val l = sqrt((ax * ax + ay * ay + az * az) * (bx * bx + by * by + bz * bz)); return if (l < 1e-6f) 180f else Math.toDegrees(kotlin.math.acos(((ax * bx + ay * by + az * bz) / l).coerceIn(-1f, 1f)).toDouble()).toFloat() }

    companion object { const val SIX = 6; private const val LOOSE = 0.10f }
}
