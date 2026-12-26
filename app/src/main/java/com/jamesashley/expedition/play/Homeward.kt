package com.jamesashley.expedition.play

import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Stand
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Every number of the rope home (design/ending-across-the-room.md). Metres, seconds. What it shares with every crossing is in [Across]. */
object Homing {
    /** How many ride, Hob last. */ const val SEVEN = 7
    /** Without a rope: the ghost hand shows it; the seven throw it. After a miss so long again, but never later than the latest. */
    const val HELP = 5f; const val STILL = 7f; const val THROW = 10f; const val AGAIN = 5f; const val LATEST = 12f
    /** The leap off the rope; and so long they all stand on the hand before the card. */
    const val OFF = 0.34f; const val AFTER = 2f
    /** The flag's pole: the highest clear one first; the first only over a low top, where the others end under a standing player's chest. */
    val POLES = floatArrayOf(0.85f, 0.60f, 0.40f, 0.25f)
    /** The rope ends between so much under the eye and so much over it, if it can: the hand under it is then between chest and eye. */
    const val LOWEST = 0.30f; const val TOPMOST = 0.15f
    /** Their size, times the model's: up to so near the eye as on a mountain, the further the larger, at most the most; and so much larger still on the rope and on a hand (figure/Slide.kt). */
    const val MAN = 1.35f; const val NEAR = 0.75f; const val MOST = 4.5f; const val RIDES = 1.5f; const val HELD = 1.2f
    /** Whoever hangs on the rope reaches so far down from it at that size, and at the largest. Near the flag they pull their boots up. */ const val HANGS = 0.026f; const val BODY = 0.18f; const val PULLED = 0.24f
    /** The rope is laid so far from the head if it can, and moves out of the way of a head that comes nearer, within so many seconds. */ const val ROOMY = 0.45f; const val YIELDS = 0.35f
    /** A head moves so far without a step. And while the rope is in the player's face, because they stand where nobody was expected, the seven wait at the summit, so long at most. */ const val SWAYS = 0.05f; const val WAITS = 3f
    /** In so many places round the pole the player may stand: 10 cm apart, so that [SWAYS] to either side leaves no gap between them. */ const val ROUND = 36
    /** The card is so near and so far off at most, so much under the eye at least and at most, and so far clear of the seven. */ const val READ = 0.50f; const val READS = 0.90f; const val LOWER = 0.10f; /** The line is so much before the rope's end. */ const val BEFORE = 0.10f; const val LOWEST_CARD = 0.30f; const val BESIDE = 0.12f
    /** So far from the pole the tent comes up. */ val TENT = floatArrayOf(0.18f, 0.24f, 0.13f)
    /** Where nothing else is free of things and of the head, the rope runs over a peg on a small cloud, so far beside the straight way. */
    val ASIDES = floatArrayOf(0f, 0.45f, -0.45f, 0.90f, -0.90f, 0.30f, -0.30f, 0.65f, -0.65f)
    /** The flag stands so far from the player at best, so that a hand reaches under it; and further than this from the eye no hand does. */
    const val WELL = 0.58f; const val REACH = 0.80f; /** Whoever stands so near is there before the last one lands. */ const val STRIDE = 1.60f
    /** A palm this near the line down from the rope's end, seen from above, is under it. */ const val UNDER = 0.16f
    /** It lies there so long before whoever stands by the pole steps on, one after another. */ const val DWELL = 0.25f; const val STEPS = 0.25f; /** One step from here to there. */ const val STEP = 0.4f
    /** The last has landed, and no palm lies there: the carved hand comes so soon, so fast; and so long after the last landing all are on one hand, whatever happens. */
    const val WOOD = 0.5f; const val GLIDE = 1.2f; const val GATHERED = 3.4f
    /** The carved hand lies so far under the rope's end. */ const val BELOW = 0.22f
}

/** Whether there is a way home, and which. Pure arithmetic of some milliseconds. */
object Home {
    /** This is the last expedition, the one that ends with a way down that has no flag; and nobody has turned the ending [off] (flag file `nohome`). */
    fun wanted(off: Boolean, level: Level) = !off && level.legs.size > 1 && !level.legs.last().flag

    /** What the line "Carry the rope home." is put under, for a rope's end at [end]: nearer to [eye] than the rope of 8's pulley, which hangs before it. */
    fun line(end: P3, eye: P3): P3 { val x = eye.x - end.x; val z = eye.z - end.z; val d = hypot(x, z); val k = min(Homing.BEFORE, d / 3) / d.coerceAtLeast(0.01f); return P3(end.x + x * k, end.y, end.z + z * k) }

    /**
     * Where the middle of the result card stands, [w] x [h] metres: beside the seven at [seven], half way up from them to the eyes, so that whoever looks at them has all of it in view, to the left of them, or to the right if [right]; on the
     * other side if something real is in it there. As far off as they are, but always to be read.
     */
    fun card(room: Furniture?, eye: P3, seven: P3, w: Float, h: Float, right: Boolean): P3 {
        val d = hypot(seven.x - eye.x, seven.z - eye.z); val u = if (d < 0.05f) P3(0f, 0f, -1f) else P3((seven.x - eye.x) / d, 0f, (seven.z - eye.z) / d); val far = d.coerceIn(Homing.READ, Homing.READS); val y = ((eye.y + seven.y) / 2).coerceIn(eye.y - Homing.LOWEST_CARD, eye.y - Homing.LOWER)
        fun at(s: Float) = P3(eye.x + u.x * far - u.z * (w / 2 + Homing.BESIDE) * s, y, eye.z + u.z * far + u.x * (w / 2 + Homing.BESIDE) * s)
        fun free(p: P3) = room == null || (-1..1).all { i -> (-1..1).all { j -> room.clear(p.x - u.z * w * 0.45f * i, p.y + h * 0.45f * j, p.z + u.x * w * 0.45f * i, 0.04f) } }
        val mine = at(if (right) 1f else -1f); if (free(mine)) return mine; val other = at(if (right) -1f else 1f); return if (free(other)) other else mine
    }

    /**
     * The rope home, or null: then the ending is the one on the mountain. [first]: where the tent first stood, or null when that is not known; [from]: the coil at the
     * summit; [present]: the foot of the mountain they are on; [seated]: see [Chair]. Home is the furniture where the tent first stood, else the nearest other
     * piece a rope gets to; never the floor, and never what this mountain stands on.
     */
    fun find(room: Furniture, flags: List<Flag>, first: P3?, from: P3, present: P3, eye: P3, seated: Boolean): Way? {
        val known = flags.filter { it.piece.label != Label.Floor }; val all = known + room.pieces.filter { p -> known.none { it.piece === p } }.map { Flag(Ways.BARE, it.flag, it) }
        val free = all.filter { !holds(it.piece, present) }; val old = first?.let { t -> free.filter { holds(it.piece, t) }.maxByOrNull { it.piece.y } }
        old?.let { f -> way(room, f, first, from, present, eye, seated)?.let { return it } }
        val near = free.filter { it !== old }.sortedBy { (if (reaches(it.piece, eye)) 0f else 10f) + hypot(it.at.x - present.x, it.at.z - present.z) }
        for (f in near) way(room, f, null, from, present, eye, seated)?.let { return it }
        return null
    }
    /** [p] stands on this piece, or on a cloud over it. */
    internal fun holds(f: Piece, p: P3) = f.y < p.y + 0.12f && off(f, p.x, p.z) < 0.15f
    private fun off(f: Piece, x: Float, z: Float): Float { var m = 99f; for (i in 0 until f.spots.size / 2) m = min(m, hypot(f.spots[i * 2] - x, f.spots[i * 2 + 1] - z)); return m }
    private fun inner(p: Piece, x: Float, z: Float) = off(p, x + 0.09f, z) < 0.05f && off(p, x - 0.09f, z) < 0.05f && off(p, x, z + 0.09f) < 0.05f && off(p, x, z - 0.09f) < 0.05f
    private fun reaches(f: Piece, eye: P3) = off(f, eye.x, eye.z) <= Homing.REACH

    /** The way to one piece: the flag where the tent was, else where a hand gets under it. */
    private fun way(room: Furniture, f: Flag, tent: P3?, from: P3, present: P3, eye: P3, seated: Boolean): Way? {
        for (s in spots(f.piece, tent, eye)) {
            val d = hypot(s.x - present.x, s.z - present.z); if (d !in Across.SHORTEST..Across.LONGEST) continue
            if (seated && !Ways.reaches(Stand(s, 0f, Base.Top), eye)) continue
            if (hypot(s.x - eye.x, s.z - eye.z) < Across.FACE + 0.08f) continue
            // The seven come down here, and a hand is held out here.
            if (!room.clear(s.x, s.y + 0.22f, s.z, Across.CLEAR)) continue
            val ropes = Ropes(room, from, s); if (ropes.none) continue; val r = ropes.pick(eye) ?: continue
            // Wherever the player will stand there must be a rope that keeps clear of them, with something to spare, for nobody holds still: else this is no home.
            if (!stands(from, s, eye, seated).all { ropes.serves(it) }) continue
            return Way(f, Stand(s, atan2(eye.x - s.x, eye.z - s.z), Base.Top), s, r.first, r.second)
        }
        return null
    }
    /** Where the tent comes up on the same top: beside or behind the pole as seen from [eye], out of the way of the hand. Null: no room for it. */
    fun tent(room: Furniture, way: Way, eye: P3): P3? {
        val l = way.land; val d = hypot(l.x - eye.x, l.z - eye.z).coerceAtLeast(0.01f); val ux = (l.x - eye.x) / d; val uz = (l.z - eye.z) / d; val c = cos(PI.toFloat() / 4)
        for (r in Homing.TENT) for (s in SIDES) { val side = s[0]; val back = s[1]; val n = if (side != 0f && back != 0f) c else 1f
            val x = l.x + (ux * back - uz * side) * r * n; val z = l.z + (uz * back + ux * side) * r * n
            // The top is under all four corners (a piece's own spots are only where a whole mountain fits), and nothing stands there.
            if (room.clear(x, l.y + 0.17f, z, 0.08f) && CORNERS.all { !room.clear(x + it[0], l.y - 0.02f, z + it[1], 0.03f) }) return P3(x, l.y, z) }
        return null
    }
    private val CORNERS = arrayOf(floatArrayOf(0.07f, 0.07f), floatArrayOf(-0.07f, 0.07f), floatArrayOf(0.07f, -0.07f), floatArrayOf(-0.07f, -0.07f))
    /** Right, back. */ private val SIDES = arrayOf(floatArrayOf(1f, 1f), floatArrayOf(-1f, 1f), floatArrayOf(1f, 0f), floatArrayOf(-1f, 0f), floatArrayOf(0f, 1f))
    /** Where on the top the flag could stand, the best first, and not two next to each other. */
    private fun spots(p: Piece, tent: P3?, eye: P3): List<P3> {
        val out = ArrayList<P3>(); if (tent != null && off(p, tent.x, tent.z) < 0.10f) out += P3(tent.x, p.y, tent.z)
        val n = p.spots.size / 2; val order = (0 until n).sortedBy { abs(hypot(p.spots[it * 2] - eye.x, p.spots[it * 2 + 1] - eye.z) - Homing.WELL) }
        // First where all seven have ground under them, then at an edge.
        for (edge in 0..1) for (i in order) { if (out.size >= TRIES * (edge + 1)) break; val x = p.spots[i * 2]; val z = p.spots[i * 2 + 1]; if (out.none { hypot(it.x - x, it.z - z) < 0.15f } && (edge == 1 || inner(p, x, z))) out += P3(x, p.y, z) }
        out += p.flag; return out
    }

    /** One rope of [Ropes.pick], for whoever asks once: [steps] as there. */
    fun rope(room: Furniture, a: P3, land: P3, eye: P3, steps: Boolean = false): Pair<FloatArray, P3?>? = Ropes(room, a, land).pick(eye, steps)
    /** Where the player's head will be: here; at the coil at [a], to take it; and somewhere round the pole at [land], for nobody knows from which side they come. In a chair only here. */
    private fun stands(a: P3, land: P3, eye: P3, seated: Boolean): List<P3> { if (seated) return listOf(eye); val d = hypot(eye.x - a.x, eye.z - a.z); val out = arrayListOf(eye)
        if (d > Homing.WELL) out += P3(a.x + (eye.x - a.x) / d * Homing.WELL, eye.y, a.z + (eye.z - a.z) / d * Homing.WELL)
        for (t in 0 until Homing.ROUND) out += before(land, eye, 2 * PI.toFloat() * t / Homing.ROUND); return out }
    /** Where a player who comes from [eye] stands with a hand under the pole at [land], or so far round from there. */
    internal fun before(land: P3, eye: P3, turn: Float = 0f): P3 { val a = atan2(eye.x - land.x, eye.z - land.z) + turn; return P3(land.x + sin(a) * Homing.WELL, eye.y, land.z + cos(a) * Homing.WELL) }

    /**
     * Every rope from [a] to a pole over [land] which with those who hang on it stays [Across.CLEAR] of everything real: straight, or over a peg on a small cloud, above the
     * straight way or beside it. Made once, on any thread, in some milliseconds; then [pick] takes the best one for a head in much less than one.
     */
    class Ropes(room: Furniture, a: P3, private val land: P3) {
        /** [rank]: the straight ones first, then the pegs from near the straight way to far beside it. */
        private class One(val line: FloatArray, val peg: P3?, val rank: Int, val pole: Float, val turn: Int)
        private val all = ArrayList<One>()
        init {
            for (pole in Homing.POLES) { val b = P3(land.x, land.y + pole, land.z); for ((k, sag) in Across.SAGS.withIndex()) { val l = Ways.hang(a, b, sag); if (clear(room, l, land)) all += One(l, null, 0, pole, k) } }
            val x = land.x - a.x; val z = land.z - a.z; val d = hypot(x, z).coerceAtLeast(0.01f); var rank = 0
            for (aside in Homing.ASIDES) for (up in Across.PEGS) { rank++; for (pole in Homing.POLES) for ((k, at) in PLACES.withIndex()) { val b = P3(land.x, land.y + pole, land.z)
                val p = P3(a.x + x * at - z / d * aside, max(a.y, b.y) + up - (if (aside == 0f) 0f else Across.PEGS[0]), a.z + z * at + x / d * aside); if (p.y - room.floor > HIGHEST) continue
                val l = over(a, p, b); if (clear(room, l, land)) all += One(l, p, rank, pole, k) } }
        }
        val none get() = all.isEmpty()
        /**
         * The best rope for a head at [eye], and its peg: [Homing.ROOMY] from it if there is one, else [Across.FACE]; or null. [steps]: the player will come up to the flag with a hand
         * out, and the rope keeps clear of the way there too, if it can.
         */
        fun pick(eye: P3, steps: Boolean = false): Pair<FloatArray, P3?>? {
            val d = hypot(eye.x - land.x, eye.z - land.z); if (steps && d > Homing.WELL && d <= Homing.STRIDE) { val near = before(land, eye); pick(listOf(eye, near, eye + (near - eye) * 0.5f), Homing.ROOMY)?.let { return it } }
            return pick(listOf(eye), Homing.ROOMY) ?: pick(listOf(eye), Across.FACE)
        }
        /** For somebody who stands where none is far enough away: the one that is furthest from their head. */
        fun widest(eye: P3): Pair<FloatArray, P3?>? = all.maxByOrNull { o -> var m = 99f; for (i in 0 until Ways.POINTS) m = min(m, hypot(hypot(o.line[i * 3] - eye.x, o.line[i * 3 + 1] - eye.y), o.line[i * 3 + 2] - eye.z)); m }?.let { it.line to it.peg }
        /** What the game hangs up for a head at [eye]: [pick], or [widest] where nothing keeps its distance. */
        fun best(eye: P3, steps: Boolean = false) = pick(eye, steps) ?: widest(eye)
        /** There is one for a head at [eye] that need not hold still. */
        fun serves(eye: P3) = pick(listOf(eye), Across.FACE + Homing.SWAYS) != null
        private fun pick(heads: List<P3>, face: Float): Pair<FloatArray, P3?>? {
            // The poles, those first that end where a hand under it is between chest and eye; the tallest only over a low top.
            val e = heads[0].y - land.y; fun order(p: Float) = Homing.POLES.indexOfFirst { it == p } + if (p - e in -Homing.LOWEST..Homing.TOPMOST) 0 else Homing.POLES.size
            var best: One? = null; var least = Int.MAX_VALUE
            for (o in all) { if (o.pole > 0.60f && e <= Homing.LOWEST + 0.60f) continue; val k = (o.rank * 2 * Homing.POLES.size + order(o.pole)) * 8 + o.turn; if (k < least && heads.all { faces(o.line, land, it, face) }) { best = o; least = k } }
            return best?.let { it.line to it.peg }
        }
    }
    /** The rope [l], and whoever hangs on it, touches nothing real. */
    private fun clear(room: Furniture, l: FloatArray, land: P3) = along(l, land) { x, y, z -> room.clear(x, y, z, Across.CLEAR + 0.01f) }
    /** Nor comes nearer than [face] to the middle of a head at [e]. */
    fun faces(l: FloatArray, land: P3, e: P3, face: Float) = along(l, land) { x, y, z -> !faces(x, y, z, e, face) }
    private inline fun along(l: FloatArray, land: P3, good: (Float, Float, Float) -> Boolean): Boolean {
        for (k in 2 * Ways.POINTS - 2 downTo 0) { val o = k / 2 * 3; val q = if (k % 2 == 0) o else o + 3; val x = (l[o] + l[q]) / 2; val z = (l[o + 2] + l[q + 2]) / 2
            var y = (l[o + 1] + l[q + 1]) / 2; val low = y - (if (hypot(x - land.x, z - land.z) < Homing.PULLED) 0f else Homing.BODY); while (true) { if (!good(x, y, z)) return false; if (y <= low + 1e-4f) break; y = max(low, y - 0.06f) } }
        return true
    }
    /** Nearer than [face] to the middle of a head at [e], or to the neck and chest under it. */
    fun faces(x: Float, y: Float, z: Float, e: P3, face: Float = Across.FACE): Boolean { val d = y - e.y; val v = if (d > 0f) d else min(0f, d + 0.45f); val h = hypot(x - e.x, z - e.z); return h * h + v * v < face * face }
    private fun over(a: P3, p: P3, b: P3): FloatArray { val out = FloatArray(Ways.POINTS * 3); val l = a.to(p); val r = p.to(b); val n = ((Ways.POINTS - 1) * l / (l + r)).toInt().coerceIn(2, Ways.POINTS - 3)
        for (i in 0 until Ways.POINTS) { val one = i <= n; val t = if (one) i.toFloat() / n else (i - n).toFloat() / (Ways.POINTS - 1 - n); val u = if (one) a else p; val v = if (one) p else b
            out[i * 3] = u.x + (v.x - u.x) * t; out[i * 3 + 1] = u.y + (v.y - u.y) * t; out[i * 3 + 2] = u.z + (v.z - u.z) * t }; return out }
    private val PLACES = floatArrayOf(0.5f, 0.3f, 0.7f, 0.85f, 0.15f); private const val HIGHEST = 2.1f; private const val TRIES = 7
}

/** The player's open hands in this frame, as [Palms] reads them: where the palm is, or null when there is none, and how level it lies, 1 to 0. */
class Cup { val at = arrayOfNulls<P3>(2); val flat = FloatArray(2) }

/**
 * The rope home: the last crossing of the game. The player carries the rope's end to the flag as on every [Crossing] (this class lets one do it), or pinches and
 * looks there; the seven ride over, Hob last. With [catches] an open hand under the rope's end catches them, the carved one for whoever plays with looks, stands
 * out of reach or holds none out; without it they land beside the pole. Whatever the player does, all are over [LONGEST] seconds after the start at the latest, with
 * [catches] all seven on one hand. Knows no SDK. [step] once a frame while the game is not held, [hold] when it is. [aim]: the rope to the same flag for where
 * the player stands when it is tied, or null to keep it; [seated]: they cannot step nearer. Example:
 * `val ropes = Home.Ropes(room, from, way.land); val h = Homeward(way, true, seated, { e -> ropes.best(e, !seated) }); h.step(dt, eye, look, doing, cup); for (i in 0 until 7) h.at(i, out); if (h.done) card()`.
 */
class Homeward(way: Way, val catches: Boolean, private val seated: Boolean = false, private val aim: (P3) -> Pair<FloatArray, P3?>? = { null }) {
    enum class Phase { Carry, Flies, Rides, Gathers, Rests, Done }
    /** Where one of the seven is. */ enum class On { Summit, Rope, Pole, Palm, Wood }
    var way = way; private set
    /** The rope in the player's hand, until it is tied. */
    val rope = Crossing(way)
    var phase = Phase.Carry; private set
    var by = Crossing.By.Hand; private set
    /** Seconds since the start, and in this phase. */
    var time = 0f; private set
    var since = 0f; private set
    /** In this frame: tied; who has come off the rope, and onto what; who has stepped onto a hand; -1 for nobody. */
    var tied = false; private set
    var landed = -1; private set
    var stepped = -1; private set
    val on = Array(Homing.SEVEN) { On.Summit }
    /** The rope as it hangs now, [Ways.POINTS] points. */
    val line = FloatArray(Ways.POINTS * 3)
    val done get() = phase == Phase.Done
    /** How large each of them is now, times the model's size. */ val size = FloatArray(Homing.SEVEN) { Homing.MAN }
    /** The ghost hand shows how the rope is carried; and where the open hand is to be, or null: it is there, or the carved one is. */
    val help get() = phase == Phase.Carry && (time >= (if (taught) Homing.STILL else Homing.HELP) || !taught && rope.help)
    /** The player has carried a rope across before: the ghost hand shows it only to whoever does nothing for longer. */ var taught = false
    val cup: P3? get() = if (!catches || phase !in Phase.Flies..Phase.Gathers || wood != null || who >= 0 && under(at[who])) null else spot
    /** The hand of the player's that has them, 0 or 1, or -1; and the carved hand, or null. */
    var who = -1; private set
    var wood: P3? = null; private set
    /** The palm they stand on is tilted or fast: they sit down. */
    val sits get() = who >= 0 && steady[who] < STEADY
    /** One of them slides for so many seconds. */
    val ride get() = (if (long > 0f) long else way.length).let { it / Across.SPEED }.coerceIn(Across.QUICKEST, Across.SLOWEST)

    private val clock = FloatArray(Homing.SEVEN); private val fx = FloatArray(Homing.SEVEN); private val fy = FloatArray(Homing.SEVEN); private val fz = FloatArray(Homing.SEVEN)
    private val at = Array(2) { P3.ZERO }; private val seen = BooleanArray(2); private val speed = FloatArray(2); private val steady = FloatArray(2); private val lost = FloatArray(2)
    private var long = 0f; private var missedAt = -1f; private var hx = 0f; private var hy = 0f; private var hz = 0f; private var eye = P3.ZERO; private var right = P3(1f, 0f, 0f); private var front = P3(0f, 0f, 1f)
    private var lain = 0f; private var beat = 0f; private var over = -1f; private var woodTo = P3.ZERO; private val out = FloatArray(3)

    /** The end of the rope. */ private val end get() = way.end
    /** Where a hand under it is right. */ val spot: P3 get() = end.let { P3(it.x, max(way.land.y + 0.08f, it.y - Homing.BELOW), it.z) }

    /** The game is held: a pinch from before does not count. */
    fun hold() { if (phase == Phase.Carry) rope.hold() }
    /** Another way, since a new room has taken this place away; only while the rope is not tied. */
    fun replace(w: Way) { if (phase != Phase.Carry) return; way = w; rope.replace(w) }

    fun step(dt: Float, eye: P3, look: P3, d: Doing, c: Cup) {
        tied = false; landed = -1; stepped = -1; time += dt; since += dt; this.eye = eye; palms(dt, c)
        for (i in clock.indices) clock[i] += dt
        when (phase) {
            Phase.Carry -> { rope.step(dt, eye, look, d); if (rope.missed) missedAt = time
                val late = time >= Homing.LATEST || rope.phase != Crossing.Phase.Held && time >= Homing.THROW && (missedAt < 0f || time >= missedAt + Homing.AGAIN)
                if (rope.tied) tie(rope.by, d) else if (late) tie(if (rope.hot) rope.by else Crossing.By.Six, d) }
            Phase.Flies -> { if (since >= Across.FLIGHT) { yields(dt); if (since >= Across.FLIGHT + Homing.WAITS || moved >= 1f && Home.faces(way.line, way.land, eye, Across.FACE)) enter(Phase.Rides) } }
            Phase.Rides -> { yields(dt); rides(); if (on.none { it == On.Summit || it == On.Rope }) { over = time; enter(if (catches) Phase.Gathers else Phase.Rests) } }
            Phase.Gathers -> { if (whole()) enter(Phase.Rests) }
            Phase.Rests -> { if (since >= Homing.AFTER + (if (catches) Homing.STEP else Homing.OFF)) enter(Phase.Done) }
            Phase.Done -> {}
        }
        if (catches && phase >= Phase.Flies) { gather(dt); glide(dt) }
        for (i in size.indices) { at(i, out); val far = P3(out[0], out[1], out[2]).to(eye); val x = when (on[i]) { On.Rope -> if (ride - clock[i] > SHRINKS) Homing.RIDES else 1f; On.Palm, On.Wood -> Homing.HELD; else -> 1f }
            size[i] += ((Homing.MAN * far / Homing.NEAR).coerceIn(Homing.MAN, Homing.MOST) * x - size[i]) * min(1f, dt / 0.25f) }
        hang()
    }
    private fun enter(p: Phase) { phase = p; since = 0f }
    private fun go(i: Int, to: On) { at(i, out); fx[i] = out[0]; fy[i] = out[1]; fz[i] = out[2]; on[i] = to; clock[i] = 0f }

    // ---- The rope.

    private fun tie(how: Crossing.By, d: Doing) {
        tied = true; by = how; hx = rope.ex; hy = rope.ey; hz = rope.ez
        aimed = eye; aim(eye)?.let { way = Way(way.flag, way.stand, way.land, it.first, it.second) }; long = way.length
        val e = end; val x = P3(eye.x - e.x, 0f, eye.z - e.z).let { if (it.len() < 0.05f) P3(0f, 0f, 1f) else it.unit() }; front = x; right = P3(x.z, 0f, -x.x)
        // Whoever cannot get a hand there, or has none, has the carved one from the start. The hand that ties is a closed one, which [Cup] does not know: [d] does.
        if (catches && (by == Crossing.By.Look || hypot(eye.x - e.x, eye.z - e.z) > (if (seated) Homing.REACH else Homing.STRIDE) || !d.seen[0] && !d.seen[1])) call(spot)
        enter(Phase.Flies)
    }
    /** The rope that was, and how far it has gone over into the one that is; where the head was for which that was laid. */
    private var old: FloatArray? = null; private var moved = 1f; private var asked = 0f; private var aimed = P3.ZERO
    private fun taut() { val o = old; val k = moved * moved * (3 - 2 * moved); if (o == null || k >= 1f) { old = null; way.line.copyInto(line) } else for (i in line.indices) line[i] = o[i] + (way.line[i] - o[i]) * k }
    /** The head has come near the rope: another way for it to the same flag, if there is one. */
    private fun yields(dt: Float) {
        moved = min(1f, moved + dt / Homing.YIELDS); asked += dt; if (moved < 1f || asked < 0.25f || eye.to(aimed) < 0.05f || Home.faces(way.line, way.land, eye, Homing.ROOMY - 0.03f)) return
        aimed = eye; asked = 0f; val n = aim(eye) ?: return; if (n.first.contentEquals(way.line)) return; old = line.copyOf(); moved = 0f; way = Way(way.flag, way.stand, way.land, n.first, n.second)
    }
    private fun hang() {
        when (phase) { Phase.Carry -> { rope.line.copyInto(line); return }; Phase.Flies -> if (since >= Across.FLIGHT) { taut(); return }; else -> { taut(); return } }
        val u = min(1f, since / Across.FLIGHT); val e = end; val ex = hx + (e.x - hx) * u; val ey = hy + (e.y - hy) * u + 0.25f * 4 * u * (1 - u) * min(1f, way.length / 2f); val ez = hz + (e.z - hz) * u
        val sx = way.line[0]; val sy = way.line[1]; val sz = way.line[2]; val deep = 0.4f * (1 - u) * sqrt((ex - sx) * (ex - sx) + (ey - sy) * (ey - sy) + (ez - sz) * (ez - sz))
        // It goes taut into the shape it will have, with its peg if there is one.
        for (i in 0 until Ways.POINTS) { val t = i / (Ways.POINTS - 1f); val o = i * 3; val k = u * u * u
            line[o] = (sx + (ex - sx) * t).let { it + (way.line[o] - it) * k }; line[o + 1] = (sy + (ey - sy) * t - deep * t * (1 - t)).let { it + (way.line[o + 1] - it) * k }; line[o + 2] = (sz + (ez - sz) * t).let { it + (way.line[o + 2] - it) * k } }
    }

    // ---- The seven. Number i of the row, not of the crew.

    private fun rides() {
        for (i in on.indices) { val t = since - i * Across.NEXT
            if (on[i] == On.Summit && t >= 0f) { on[i] = On.Rope; clock[i] = t }
            else if (on[i] == On.Rope && t >= ride) { val to = if (!catches) On.Pole else if (ready()) On.Palm else if (wood.let { it != null && it.to(spot) < 0.03f }) On.Wood else On.Pole; go(i, to); landed = i } }
    }
    /** How far [i] is along the rope, 0..1; below 0 it waits at the summit, over 1 it is off. */
    fun t(i: Int) = when (on[i]) { On.Summit -> -1f; On.Rope -> clock[i] / ride; else -> 9f }
    /** Seconds since [i] came to where it is ([on]). */
    fun clock(i: Int) = clock[i]
    /** The boots of [i], into [out]. At the summit: the rope's beginning, for the caller knows better. */
    fun at(i: Int, out: FloatArray) {
        when (on[i]) {
            On.Summit -> { out[0] = way.line[0]; out[1] = way.line[1]; out[2] = way.line[2] }
            On.Rope -> { hangs(i, out); out[1] = max(out[1] - Homing.HANGS * size[i], min(out[1], way.land.y + 0.02f)) }
            On.Pole -> { val a = way.stand.yaw + (i - 3f) * 0.45f; val ring = (Homing.HANGS * size[i]).coerceIn(0.05f, 0.10f); leap(i, way.land.x + sin(a) * ring, way.land.y, way.land.z + cos(a) * ring, Homing.OFF, 0.05f, out) }
            On.Palm, On.Wood -> { val p = if (on[i] == On.Palm) at[who] else wood!!; val u = if (i == 6) 0f else (i % 3 - 1) * SEAT; val v = if (i == 6) -SEAT * 1.6f else if (i < 3) SEAT * 0.55f else -SEAT * 0.55f
                leap(i, p.x + right.x * u + front.x * v, p.y, p.z + right.z * u + front.z * v, Homing.STEP, 0.03f, out) }
        }
    }
    /** Where [i] holds on to the rope while it rides, into [out]: slowly off, and slowly in. */
    fun hangs(i: Int, out: FloatArray) { val u = t(i).coerceIn(0f, 1f); val e = (if (u < 0.5f) 2 * u * u else 1 - 2 * (1 - u) * (1 - u)) * 0.6f + u * 0.4f; val q = e * (Ways.POINTS - 1); val k = min(q.toInt(), Ways.POINTS - 2); val f = q - k
        for (j in 0..2) out[j] = line[k * 3 + j] + (line[k * 3 + 3 + j] - line[k * 3 + j]) * f }
    private fun leap(i: Int, x: Float, y: Float, z: Float, long: Float, high: Float, out: FloatArray) { val u = min(1f, clock[i] / long); val k = u * u * (3 - 2 * u); out[0] = fx[i] + (x - fx[i]) * k; out[1] = fy[i] + (y - fy[i]) * k + high * 4 * u * (1 - u); out[2] = fz[i] + (z - fz[i]) * k }

    // ---- The hands.

    /** Under the rope's end, anywhere between the furniture and the top of the pole. */
    private fun under(p: P3) = end.let { hypot(p.x - it.x, p.z - it.z) <= Homing.UNDER && p.y in way.land.y - 0.03f..it.y + 0.03f }
    private fun palms(dt: Float, c: Cup) {
        for (k in 0..1) { val p = c.at[k]
            if (p == null) { lost[k] += dt; seen[k] = false; if (lost[k] > GRACE) steady[k] = 0f; continue }
            val v = if (seen[k]) p.to(at[k]) / dt.coerceAtLeast(1e-4f) else 0f; speed[k] = if (seen[k]) speed[k] + (v - speed[k]) * (1 - exp(-dt / SMOOTH)) else 0f; at[k] = p; seen[k] = true; lost[k] = 0f
            val flat = ((c.flat[k] - TILT) / (FLAT - TILT)).coerceIn(0f, 1f); val calm = ((FAST - speed[k]) / (FAST - CALM)).coerceIn(0f, 1f); steady[k] += (flat * calm - steady[k]) * (1 - exp(-dt / SMOOTH)) }
    }
    private fun has(o: On): Boolean { for (x in on) if (x == o) return true; return false }
    /** The player's hand lies under the rope's end, open and still. */
    private fun ready() = who >= 0 && seen[who] && steady[who] >= STEADY && under(at[who])
    /** All seven on one and the same hand, and arrived. */
    private fun whole(): Boolean { val a = on[0]; if (a != On.Palm && a != On.Wood) return false; for (x in on) if (x != a) return false; return true }
    private fun call(p: P3) { if (wood == null) wood = p + front * 0.25f + P3(0f, -0.10f, 0f); woodTo = p }
    private fun glide(dt: Float) { val w = wood ?: return; val d = w.to(woodTo); val s = Homing.GLIDE * dt; wood = if (d <= s) woodTo else w + (woodTo - w) * (s / d) }

    private fun gather(dt: Float) {
        // The hand they are on, else one that lies under the rope's end.
        if (has(On.Palm)) {
            if (lost[who] > GRACE) { // It has gone: the carved one is there in its place, or they leap to it.
                if (wood == null) { wood = at[who]; woodTo = at[who] }; for (i in on.indices) if (on[i] == On.Palm) go(i, On.Wood); who = -1; if (phase < Phase.Rests && (has(On.Summit) || has(On.Rope) || has(On.Pole))) woodTo = spot } }
        else { who = -1; for (k in 0..1) if (seen[k] && steady[k] >= STEADY && under(at[k])) who = k }
        lain = if (ready()) lain + dt else 0f; beat -= dt
        if (phase >= Phase.Rests) { if (phase == Phase.Rests && has(On.Wood) && lain >= Homing.DWELL) swap(); return }
        val mine = has(On.Palm); val late = over >= 0f && time - over >= Homing.GATHERED
        if (lain >= Homing.DWELL && !late) { if (beat <= 0f) { val i = on.indexOfFirst { it == On.Wood || it == On.Pole }; if (i >= 0) { go(i, On.Palm); stepped = i; beat = if (over >= 0f) Homing.STEPS else Homing.STEPS / 2 } else if (!has(On.Wood)) wood = null }; return }
        // Nobody holds a hand there: the carved one takes those by the pole, and brings them to those the player has.
        if (over < 0f && wood == null) return
        if (over >= 0f && wood == null && time - over >= Homing.WOOD) call(spot)
        val w = wood ?: return
        if (late) { for (i in on.indices) if (on[i] != On.Wood) { go(i, On.Wood); stepped = i }; who = -1; return }
        if (has(On.Pole)) { if (w.to(spot) < 0.03f && beat <= 0f) { val i = on.indexOfFirst { it == On.Pole }; go(i, On.Wood); stepped = i; beat = Homing.STEPS }; return }
        if (over >= 0f && mine && who >= 0) { woodTo = at[who] + front * -0.10f; if (w.to(woodTo) < 0.05f && beat <= 0f) { val i = on.indexOfFirst { it == On.Wood }; if (i >= 0) { go(i, On.Palm); stepped = i; beat = Homing.STEPS / 2 } else wood = null } }
    }
    /** All stand on the carved hand, and the player holds an own one out to them: they step over at once. */
    private fun swap() { for (i in on.indices) go(i, On.Palm); wood = null; since = 0f }

    companion object {
        /** From the start to [done] at the most, seconds. */
        const val LONGEST = 25f
        /** As sim/Carry.kt has them: how level and how calm a palm is to be walked on, how quickly that is told, and how long a hand may be out of sight. */
        private const val FLAT = 0.45f; private const val TILT = 0.10f; private const val CALM = 0.32f; private const val FAST = 0.60f; private const val STEADY = 0.5f; private const val SMOOTH = 0.12f; private const val GRACE = 0.5f
        private const val SEAT = 0.030f; private const val SHRINKS = 0.45f
    }
}
