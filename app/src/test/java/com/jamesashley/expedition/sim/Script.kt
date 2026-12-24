package com.jamesashley.expedition.sim

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Shared by the tests: fixture rooms and a scripted player who uses only grab, move and release. */
val EYE = P3(0f, 1.5f, 0f)
/** A look at nothing: no anchor, no ghost, no hover. */
val AWAY = P3(0f, 0.6f, 0.8f)

/** Loose points with normals, as a scan would give them. */
class Spots(private val all: List<Spot>, private val solid: Boolean = false) : Surfaces {
    constructor(vararg s: Spot) : this(s.toList())
    override val source = "fixture"
    var asked = 0
    override fun near(p: P3, r: Float): Spot? { asked++; return all.filter { it.at.to(p) <= r }.minByOrNull { it.at.to(p) } }
    override fun several(p: P3, r: Float, n: Int): List<Spot> { asked++; return all.filter { it.at.to(p) <= r }.sortedBy { it.at.to(p) }.take(n) }
    /** A spot counts as hit when the line passes within 5 cm. */
    override fun along(eye: P3, look: P3, max: Float): Spot? {
        asked++
        return all.filter { val v = it.at - eye; val s = v dot look; s > 0f && s <= max && (v - look * s).len() < 0.05f }.minByOrNull { it.at.to(eye) }
    }
}

/** A level square shelf. */
class Shelf(private val c: P3, private val half: Float) : Surfaces {
    override val source = "shelf"
    override fun near(p: P3, r: Float): Spot? {
        val q = P3(p.x.coerceIn(c.x - half, c.x + half), c.y, p.z.coerceIn(c.z - half, c.z + half)); return if (q.to(p) <= r) Spot(q, P3.UP) else null
    }
    override fun along(eye: P3, look: P3, max: Float): Spot? {
        if (look.y >= -0.01f) return null
        val s = (c.y - eye.y) / look.y; val q = eye + look * s
        return if (s in 0f..max && abs(q.x - c.x) <= half && abs(q.z - c.z) <= half) Spot(q, P3.UP) else null
    }
}

/** A room that is only known once [room] is set, as a late scan. */
class Late(var room: Surfaces = NoSurfaces) : Surfaces {
    override val source get() = room.source
    override fun near(p: P3, r: Float) = room.near(p, r)
    override fun several(p: P3, r: Float, n: Int) = room.several(p, r, n)
    override fun along(eye: P3, look: P3, max: Float) = room.along(eye, look, max)
}

/** Random spots round the play space with random, not quite unit normals; now and then no answer, or a senseless one. */
fun randomRoom(seed: Int, count: Int = 400, odd: Boolean = true): Surfaces {
    val r = Random(seed)
    fun f(a: Float, b: Float) = a + r.nextFloat() * (b - a)
    val room = Spots(List(count) {
        val at = P3(f(-1.5f, 1.5f), f(0.7f, 2.4f), f(-2.4f, 0.3f)); val n = if (r.nextFloat() < 0.5f) P3(f(-.2f, .2f), 1f, f(-.2f, .2f)) else P3(f(-1f, 1f), f(-1f, 1f), f(-1f, 1f))
        Spot(at, n.unit() * f(0.97f, 1.03f))
    })
    if (!odd) return room
    return object : Surfaces {
        override val source = "random"
        private fun wild(s: Spot?): Spot? = when (r.nextInt(40)) { 0 -> null; 1 -> Spot(P3(Float.NaN, 0f, 0f), P3.UP); 2 -> s?.let { Spot(it.at, P3.ZERO) }; else -> s }
        override fun near(p: P3, r: Float) = wild(room.near(p, r))
        override fun several(p: P3, r: Float, n: Int) = room.several(p, r, n).mapNotNull { wild(it) }
        override fun along(eye: P3, look: P3, max: Float) = wild(room.along(eye, look, max))
    }
}

fun red(a: P3, b: P3, tu: Tuning = Tuning()) = Curve(tu).also { it.set(a, b) }.red
/** Turned sideways about the vertical by [deg]. */
fun P3.turned(deg: Float): P3 { val a = Math.toRadians(deg.toDouble()).toFloat(); return P3(x * cos(a) + z * sin(a), y, -x * sin(a) + z * cos(a)) }
/** The unit line [deg] degrees off [this] (a unit line), upward. */
fun P3.raised(deg: Float): P3 {
    val a = Math.toRadians(deg.toDouble()).toFloat(); val up = (P3.UP - this * (this dot P3.UP)).unit(); return (this * cos(a) + up * sin(a)).unit()
}

/** Plays at [dt] a frame, in the call order of Api.kt. Keeps every event with its time. */
class Player(val run: Roping, var dt: Float = 1f / 72, var eye: P3 = EYE, yaw: Float = 0f) {
    private val deg = Math.toDegrees(yaw.toDouble()).toFloat()
    /** Up and behind: nothing of the game is there. */
    val away = AWAY.turned(deg)
    private val resting = Array(2) { eye + P3(if (it == 0) -0.30f else 0.30f, -0.50f, 0.25f).turned(deg) }
    val at = arrayOf(resting[0], resting[1])
    val lost = BooleanArray(2)
    /** An open palm held out, and how flat. */
    val palm = arrayOfNulls<P3>(2); var flat = 1f
    var look = away
    val events = ArrayList<Pair<Float, Event>>()
    var nanos = 0L; var frames = 0; var worst = 0L
    /** Called after every frame. */
    var each: (Player) -> Unit = {}
    private val fresh = ArrayList<Event>()

    fun frame() {
        val t0 = System.nanoTime()
        for (h in 0..1) run.move(h, if (lost[h]) null else at[h], eye, look)
        for (h in 0..1) run.palm(h, palm[h], P3.UP, if (palm[h] == null) 0f else flat)
        run.step(dt)
        val t = System.nanoTime() - t0; nanos += t; frames++; worst = maxOf(worst, t)
        fresh.clear(); run.drain(fresh); for (e in fresh) events.add(run.time to e); each(this)
    }
    fun wait(s: Float) { var t = 0f; while (t < s - 1e-4f) { frame(); t += dt } }
    /** False when [most] seconds pass first. */
    fun until(most: Float, done: () -> Boolean): Boolean { var t = 0f; while (!done()) { if (t > most) return false; frame(); t += dt }; return true }
    fun grab(h: Int) = run.grab(h, at[h], eye, look)
    fun release(h: Int) = run.release(h)
    fun lookAt(p: P3) { look = (p - eye).unit() }
    /** Metres a second. */
    var reach = 0.6f
    fun slide(h: Int, to: P3, speed: Float = reach) {
        val from = at[h]; val n = maxOf(1, (from.to(to) / speed / dt).toInt()); for (i in 1..n) { at[h] = from + (to - from) * (i / n.toFloat()); frame() }
    }
    fun rest(h: Int) { at[h] = resting[h] }
    inline fun <reified T : Event> all() = events.map { it.second }.filterIsInstance<T>()
    inline fun <reified T : Event> timeOf() = events.first { it.second is T }.first

    /** By hand: pinch [from], carry the end to [to], open. The new rope, or null. */
    fun tie(from: P3, to: P3, h: Int = 1): Rope? {
        val was = run.ropes.map { it.id }; look = away; at[h] = from; frame(); grab(h); slide(h, to); wait(0.25f); release(h); frame(); rest(h)
        return run.ropes.firstOrNull { it.id !in was }
    }
    /** By gaze: look at [from], pinch, look at [to], open. */
    fun tieByLook(from: P3, to: P3, h: Int = 1): Rope? {
        val was = run.ropes.map { it.id }; rest(h); lookAt(from); frame(); grab(h); wait(0.2f); lookAt(to); wait(0.4f); release(h); frame(); look = away
        return run.ropes.firstOrNull { it.id !in was }
    }
    /** Strings the solver's way to [flag]. */
    fun string(flag: Int, look: Boolean = flag == 3): Boolean {
        var a: Anchor = if (flag == 1) run.anchors[0] else run.way(flag - 1).last()
        for (b in run.way(flag)) { (if (look) tieByLook(a.at, b.at) else tie(a.at, b.at)) ?: return false; a = b }
        return true
    }

    private val holds = arrayOfNulls<Rope>(2)
    /** One frame of a careful player: holds every rope with somebody on it from the warning on, and lifts who hangs. */
    fun guard() {
        val g = run.gust.stage
        if (g == GustStage.None) for (h in 0..1) if (holds[h] != null) { release(h); holds[h] = null }
        val c = run.climbers.firstOrNull { it.state == ClimberState.Dangle }; val h = holds.indexOfFirst { it == null }
        if (c != null && h >= 0) {
            look = away; at[h] = c.at; if (grab(h) == Grab.Lift) slide(h, c.at + P3(0f, 0.04f, 0f)); release(h); rest(h); return
        }
        if (g != GustStage.None && h >= 0) {
            val r = run.ropes.firstOrNull { r -> !r.held && r.exposure > 0.05f && run.climbers.any { it.rope == r.id } }
            if (r != null) { lookAt(r.at(0.5f)); if (grab(h) == Grab.Hold) holds[h] = r else release(h) }
        }
        frame(); look = away
    }
    /** The whole run. True if it ended with all six at flag 3. */
    fun playAll(): Boolean {
        if (!until(6f) { run.way(1).isNotEmpty() } || !string(1)) return false
        if (!until(30f) { run.way(2).isNotEmpty() } || !string(2)) return false
        if (!until(1f) { run.way(3).isNotEmpty() } || !string(3)) return false
        var t = 0f; while (run.result == null && t < 200f) { val was = run.time; guard(); t += maxOf(run.time - was, 0.001f) }
        return run.result.let { it != null && it.flag == 3 && it.count == 6 && !it.dusk }
    }
}

/** A run at flag 3 with one climber hanging from the first long rope. */
fun withDangler(): Player {
    val p = Player(Expedition(NoSurfaces, EYE, 0f, 1, startAt = Phase.Third)); check(p.string(3))
    check(p.until(20f) { p.run.climbers.any { it.state == ClimberState.Dangle } }); return p
}
/** A run at the start of [at]. */
fun begun(at: Phase, room: Surfaces = NoSurfaces, tu: Tuning = Tuning()) =
    Player(Expedition(room, EYE, 0f, 1, tu, if (at == Phase.First) Phase.Camp else at)).also { p -> check(p.until(6f) { p.run.phase == at }) }
val Player.camp get() = run.anchors[0].at
fun Player.flag(n: Int) = run.way(n).last().at
fun Player.stone(n: Int) = run.way(n).first().at
