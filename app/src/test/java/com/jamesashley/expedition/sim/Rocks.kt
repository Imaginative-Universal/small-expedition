package com.jamesashley.expedition.sim

import kotlin.math.max
import kotlin.math.min

/*
 * Fake rock and small levels for the full game's tests, until terrain/ is there: a wall the ledges stand out from, with round
 * boulders on it where a test wants something in the way. Levels are written in the mountain's frame, as design/levels has them.
 */

/** Rock behind the plane z = [wall] facing +z, and inside [balls]; a shelf of the real room at [shelf]. */
class Rocks(private val wall: Float, private val balls: List<Pair<P3, Float>> = emptyList(), private val shelf: Surfaces = NoSurfaces) : Surfaces {
    override val source = "rocks"
    override fun depth(p: P3): Float { var d = p.z - wall; for ((c, r) in balls) d = min(d, c.to(p) - r); return d }
    override fun near(p: P3, r: Float): Spot? {
        val out = ArrayList<Spot>(); out.add(Spot(P3(p.x, p.y, wall), P3(0f, 0f, 1f), false))
        for ((c, q) in balls) { val n = (p - c).unit(); out.add(Spot(c + n * q, n, false)) }
        shelf.near(p, r)?.let { out.add(it) }
        return out.filter { it.at.to(p) <= r }.minByOrNull { it.at.to(p) }
    }
    override fun along(eye: P3, look: P3, max: Float): Spot? {
        shelf.along(eye, look, max)?.let { return it }
        var t = 0f; while (t < max) { val p = eye + look * t; val d = depth(p); if (d < 0.001f) return near(p, 0.05f)?.takeIf { !it.room }; t += max(d * 0.9f, 0.001f) }; return null
    }
}

/** The mountain's foot in the tests: on a table 0.45 m below [EYE] and 0.75 m ahead of it. */
val FOOT = P3(0f, 1.05f, -0.75f)
private fun cm(key: String, x: Int, y: Int, z: Int, ground: Ground = Ground.Rock) = LedgeSpec(key, P3(x / 100f, y / 100f, z / 100f), P3(0f, 0f, 1f), ground)
/** "key x y z [Ice|Snow]" in centimetres, one per word group. */
fun ledges(vararg s: String) = s.map { val w = it.split(' ').filter { p -> p.isNotEmpty() }; cm(w[0], w[1].toInt(), w[2].toInt(), w[3].toInt(), if (w.size > 4) Ground.valueOf(w[4]) else Ground.Rock) }
fun level(ledges: List<LedgeSpec>, legs: List<Leg>, ideas: Set<Idea> = emptySet(), sky: Sky = Sky.Noon, day: Float = 0f, find: Find? = null, haul: Haul? = null, id: Int = 1) =
    Level(id, "test", ideas, sky, 1, ledges, emptyList(), legs, day, find, haul).placed(FOOT, 0f)

/** design/levels/01: a dome, two flags, a wrong way over the shelf. */
val FIRST = level(ledges("camp -28 6 18", "knee 8 14 20", "east 32 30 12", "shelf -24 30 10", "nose -8 42 20", "top 0 54 4"),
    listOf(Leg("knee", 0.60f, listOf("knee")), Leg("top", 1.00f, listOf("east", "top"))), find = Find("mitten", "top"))
/** The wall stands 12 cm behind the mountain's middle, behind every ledge above. */
val ROCK = Rocks(FOOT.z - 0.12f)

fun trek(level: Level, room: Surfaces = ROCK, leg: Int = 0, tu: Tuning = Tuning(), dt: Float = 1f / 72): Player {
    val p = Player(Trek(level, room, EYE, tu, leg), dt); check(p.until(6f) { p.run.phase == Phase.Climb }); return p
}
val Player.trek get() = run as Trek
fun Player.on(key: String): Anchor = run.anchors.first { it.key == key }
fun Player.hand(from: String, to: String) = tie(on(from).at, on(to).at)
fun Player.gaze(from: String, to: String) = tieByLook(on(from).at, on(to).at)
fun Player.allAt(key: String) = run.climbers.all { (it as Walker).ledge?.key == key }

/**
 * Not a test: plays every expedition on its real rock, by hand and by gaze, and writes production/qa/levels-report.md for the
 * levels lane. bash tools/studio/simtest.sh RopeTest first (it compiles), then
 *   java -cp "build/simtest-<name>/classes;<kotlin-stdlib.jar>;<junit>" com.jamesashley.expedition.sim.LevelsReportKt [id ...]
 * Levels and rock are found by name, so that sim/ and its tests still compile without the other lanes' folders.
 */
object Real {
    private const val PACK = "com.jamesashley.expedition"
    @Suppress("UNCHECKED_CAST") val levels: List<Level> by lazy { val c = Class.forName("$PACK.levels.Levels"); c.getMethod("getAll").invoke(c.getField("INSTANCE").get(null)) as List<Level> }
    private val rocks = HashMap<Level, Any>()
    /** [level] standing at [stand] in its rock, with [room] round it. */
    fun rock(level: Level, stand: Stand, room: Surfaces = NoSurfaces): Surfaces {
        val c = Class.forName("$PACK.terrain.Massif"); val m = rocks.getOrPut(level) { c.getConstructor(Level::class.java).newInstance(level) }
        return c.getMethod("placed", Stand::class.java, Surfaces::class.java).invoke(m, stand, room) as Surfaces
    }
}

/** Does what is asked for next: a rope back, a rope, a pull at the basket, a palm held out. False when nothing is for 20 s. */
internal fun Player.next(): Boolean {
    val t = trek; val leg = t.leg; look = away
    if (!until(20f) { shine(); t.leg != leg || t.over || t.pullNow || t.ropes.any { it.wasted > 0f } || t.todo?.let { t.byHand || Hang.length(it.first.at, it.second.at, t.tu) <= t.meter + .002f && t.holds(it.first) && t.holds(it.second) } == true }) return false
    look = away; if (t.leg != leg || t.over) return false
    val w = t.ropes.firstOrNull { it.wasted > 0f }; val n = t.todo
    if (w != null) { at[1] = w.at(.5f); frame(); if (grab(1) == Grab.Hold) slide(1, at[1] + P3(0f, .17f, 0f)); release(1); rest(1); wait(.5f) }
    else if (t.pullNow) { at[1] = t.basket!!.handle; frame(); grab(1); slide(1, at[1] + P3(0f, -.3f, 0f)); release(1); rest(1) }
    else if (t.byHand) { bring(n!!.first); until(6f) { (t.palm?.aboard ?: 0) == t.climbers.size }; bring(n.second); until(6f) { t.palm?.aboard == 0 }; palm[1] = null; rest(1) }
    else if (tie(n!!.first.at, n.second.at) == null) return false
    frame(); return true
}
/** The eyes, and with them the lantern, on whoever stands or goes in the dark. */
internal fun Player.shine() { if (trek.lantern == null) return; val c = trek.party.all.filter { it.state == ClimberState.Freeze }.maxByOrNull { it.gone } ?: trek.party.all.firstOrNull { it.state == ClimberState.Walk } ?: return; lookAt(c.at) }
/** The open hand beside [l], on the player's side of it. */
internal fun Player.bring(l: Anchor) {
    val to = l.at + P3(eye.x - l.at.x, 0f, eye.z - l.at.z).unit() * .07f; val a = palm[1] ?: to + P3(0f, -.05f, .3f); val n = maxOf(1, (a.to(to) / .2f / dt).toInt())
    for (i in 1..n) { palm[1] = a + (to - a) * (i / n.toFloat()); at[1] = palm[1]!!; frame() }
}
