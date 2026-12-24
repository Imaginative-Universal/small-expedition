package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif
import kotlin.random.Random

/** How a made-up player plays: seconds before each deed, how often it is a wrong one, how far a hand misses, metres. */
enum class Skill(val wait: ClosedFloatingPointRange<Float>, val wrong: Float, val miss: Float, /** Sees at once which rope is in the way and takes it back. */ val mends: Boolean) {
    Careful(.3f..1.0f, 0f, .03f, true), Average(.8f..2.5f, .20f, .07f, true), Clumsy(1.5f..4.5f, .45f, .13f, false)
}

/** What came of one climb. */
class Climbed(val done: Boolean, val seconds: Float, /** The longest time with nothing to string, hold or catch, before the last flag. */ val idle: Float,
              /** The longest time with no way to the goal and no rope that could be tied. */ val stuck: Float, val ropes: Int, val refused: Int, val leg: Int, val last: String)

/** Rooms no two alike: nothing at all, a wall behind, a table with things on it, and answers that make no sense. */
internal fun room(seed: Int): Surfaces {
    val r = Random(seed); fun f(a: Float, b: Float) = a + r.nextFloat() * (b - a)
    return when (seed % 4) {
        0 -> NoSurfaces
        1 -> Wall(FOOT.z - f(.12f, .60f))
        2 -> Clutter(List(1 + r.nextInt(6)) { P3(f(-.7f, .7f), FOOT.y + f(.02f, .5f), FOOT.z + f(-.4f, .4f)) to f(.03f, .12f) })
        else -> randomRoom(seed)
    }
}
private class Wall(private val z: Float) : Surfaces {
    override val source = "wall"
    override fun near(p: P3, r: Float): Spot? = if (kotlin.math.abs(p.z - z) <= r) Spot(P3(p.x, p.y, z), P3(0f, 0f, 1f)) else null
    override fun along(eye: P3, look: P3, max: Float): Spot? { if (look.z > -.01f) return null; val s = (z - eye.z) / look.z; return if (s in 0f..max) Spot(eye + look * s, P3(0f, 0f, 1f)) else null }
}
/** A table top at the mountain's foot with flat things of some size on it. */
private class Clutter(things: List<Pair<P3, Float>>) : Surfaces {
    private val all = listOf(Shelf(FOOT, .8f)) + things.map { Shelf(it.first, it.second) }
    override val source = "table"
    override fun near(p: P3, r: Float) = all.mapNotNull { it.near(p, r) }.minByOrNull { it.at.to(p) }
    override fun along(eye: P3, look: P3, max: Float) = all.mapNotNull { it.along(eye, look, max) }.minByOrNull { it.at.to(eye) }
}

/** Plays [page] in its real rock. One [Massif] serves all climbs of a level. */
internal class Bot(private val page: Page, private val rock: Massif, private val skill: Skill, private val gaze: Boolean, private val seed: Int, private val dt: Float = 1f / 30) {
    private val r = Random(seed * 31L + skill.ordinal * 7 + if (gaze) 1 else 0); private val tu = Tuning()
    private val yaw = (r.nextFloat() - .5f) * .7f; private val level = page.level.placed(FOOT, yaw)
    private val trek = Trek(level, rock.placed(Stand(FOOT, yaw, Base.Top), room(seed)), EYE, tu); private val p = Player(trek, dt)
    private var idle = 0f; private var mostIdle = 0f; private var stuck = 0f; private var mostStuck = 0f; private var refused = 0; private var last = "camp"

    fun climb(limit: Float = 300f): Climbed {
        p.each = { watch() }
        p.until(6f) { trek.phase == Phase.Climb }
        while (trek.result == null && trek.time < limit) {
            pause(skill.wait.start + r.nextFloat() * (skill.wait.endInclusive - skill.wait.start)); if (trek.result != null) break
            if (trek.through) { p.frame(); continue }
            if (r.nextFloat() < skill.wrong) blunder() else good()
        }
        val res = trek.result
        return Climbed(res != null && !res.dusk && res.flag == level.legs.count { it.flag } && res.count == trek.climbers.size, trek.time, mostIdle, mostStuck, p.all<Event.Tied>().size, refused, trek.leg, last)
    }

    private fun watch() {
        sound(p, "level ${level.id} ${skill.name} gaze $gaze seed $seed at ${trek.time}")
        val live = trek.phase == Phase.Climb; val busy = trek.pull != null || trek.gust.stage != GustStage.None || trek.climbers.any { it.state == ClimberState.Dangle }
        val final = trek.leg == level.legs.size - 1 && trek.anchors.any { it.key == level.legs.last().goal && it.planted }
        idle = if (live && trek.through && !busy && !final) idle + p.dt else 0f; mostIdle = maxOf(mostIdle, idle)
        val todo = trek.todo
        val way = trek.through || todo != null && trek.meter + .002f >= Hang.length(todo.first.at, todo.second.at, tu)
        stuck = if (live && !way && !busy && trek.ropes.none { it.held }) stuck + p.dt else 0f; mostStuck = maxOf(mostStuck, stuck)
    }
    /** Waits, but not with folded hands: holds ropes in the wind, lifts who hangs. */
    private fun pause(s: Float) { val t = trek.time + s; while (trek.result == null && (trek.time < t || trek.gust.stage != GustStage.None)) { val was = trek.time; if (Idea.Wind in level.ideas) p.guard() else p.frame(); if (trek.time == was) break } }

    private fun at(key: String) = level.ledge(key).at
    private fun joined(a: String, b: String) = trek.ropes.any { it.a.key == a && it.b.key == b || it.a.key == b && it.b.key == a }
    private fun string(a: P3, b: P3): Rope? {
        val off = P3(r.nextFloat() - .5f, r.nextFloat() - .5f, r.nextFloat() - .5f) * (2 * skill.miss * .57f)
        val made = if (gaze) p.tieByLook(a, b) else p.tie(a, b + off); if (made == null) refused++; return made
    }
    /** The next rope of the page's way; a rope that is in its way comes back first. */
    private fun good() {
        val leg = trek.leg; val way = level.legs[leg].way; var a = page.level.start(leg)
        // The page's way, or the game's own next rope once something else hangs.
        var next: Pair<String, String>? = null
        for (b in way) { if (!joined(a, b)) { next = a to b; break }; a = b }
        val todo = trek.todo
        val own = trek.ropes.filter { !it.fixed }; val odd = own.filter { q -> (listOf(page.level.start(leg)) + way).zipWithNext().none { (x, y) -> q.a.key == x && q.b.key == y || q.a.key == y && q.b.key == x } }
        if (odd.isNotEmpty() && todo != null && trek.ropes.none { it.wasted > 0f }) { last = "${todo.first.key}-${todo.second.key}"; string(todo.first.at, todo.second.at); return }
        val n = next ?: return; val need = Hang.length(at(n.first), at(n.second), tu)
        if (trek.meter + .001f < need) { if (skill.mends) odd.lastOrNull()?.let { back(it) }; return }
        last = "${n.first}-${n.second}"; string(at(n.first), at(n.second))
    }
    private fun back(q: Rope) {
        last = "back"; val m = q.at(.5f)
        if (gaze) { p.rest(1); p.lookAt(m); p.frame() } else { p.at[1] = m; p.look = p.away; p.frame() }
        p.grab(1); p.slide(1, p.at[1] + P3(0f, .17f, 0f)); p.release(1); p.frame(); p.rest(1); p.look = p.away
    }
    /** A rope the page warns of, any two ledges, bare rock or air, or a good rope taken away. */
    private fun blunder() {
        val some = trek.anchors[r.nextInt(trek.anchors.size)].at
        when (r.nextInt(5)) {
            0, 1 -> { val w = (page.red + page.wrong + page.pays.flatMap { it.way.zipWithNext() }).ifEmpty { return good() }; val (a, b) = w[r.nextInt(w.size)]; last = "blunder $a-$b"; string(at(a), at(b)) }
            2 -> { last = "blunder any"; string(some, trek.anchors[r.nextInt(trek.anchors.size)].at) }
            3 -> { last = "blunder rock"; val q = level.ledges[0].at; string(some, FOOT + P3(r.nextFloat() * .8f - .4f, r.nextFloat() * .7f, r.nextFloat() * .3f - .1f) + (q - q)) }
            else -> trek.ropes.lastOrNull { !it.fixed }?.let { back(it) } ?: good()
        }
    }
}
