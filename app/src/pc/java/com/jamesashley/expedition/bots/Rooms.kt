package com.jamesashley.expedition.bots

import com.jamesashley.expedition.film.Bot
import com.jamesashley.expedition.film.Skill
import com.jamesashley.expedition.levels.Page
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.sim.FOOT
import com.jamesashley.expedition.terrain.Massif
import kotlin.random.Random

/** What came of one climb by the film studio's bot (film/Bot.kt). */
internal class Climbed(val done: Boolean, val seconds: Float, /** The longest time its hands did nothing. */ val idle: Float, val idleAt: Float, val refused: Map<String, Int>, val leg: Int, val stopped: String?, /** Climbers the result counts at the last flag. */ val up: Int, val dusk: Boolean, val said: List<Pair<Float, String>>, val waits: Waits, /** Ghost hands the bot did as it was shown. */ val hints: Int, /** Who is not counted at the last flag. */ val missing: List<Int>)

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

/** [skill] plays [page] in its real [rock], turned a little, in made-up room number [seed]. */
internal fun climb(page: Page, rock: Massif, skill: Skill, gaze: Boolean, seed: Int, limit: Float = 300f, tu: Tuning = Tuning(), each: (Trek) -> Unit = {}): Climbed {
    val yaw = (Random(seed).nextFloat() - .5f) * .7f; val level = page.level.placed(FOOT, yaw)
    val run = Trek(level, rock.placed(Stand(FOOT, yaw, Base.Top), room(seed)), FOOT + P3(0f, .45f, .75f), tu)
    val waits = Waits(run, tu)
    val bot = Bot(run, run, run::step, FOOT, gaze, skill, seed, page) { holds(run, tu, "level ${level.id} $skill gaze $gaze room $seed at ${run.time}"); waits.step(it.busy); each(run) }
    bot.play(limit); val r = run.result
    return Climbed(r != null && !r.dusk && r.flag == level.legs.count { it.flag }, r?.seconds ?: run.time, bot.idle, bot.idleAt, bot.refused, run.leg, bot.stopped, r?.count ?: 0, r?.dusk == true, bot.said, waits, bot.said.count { it.second.startsWith("the ghost hand shows") }, r?.there?.withIndex()?.filter { !it.value }?.map { it.index } ?: emptyList())
}

/** What must be so in every frame, whatever is played. */
private fun holds(run: Trek, tu: Tuning, at: String) {
    check(run.meter >= 0f) { "$at meter ${run.meter}" }
    for (c in run.climbers) {
        c as Walker; check(!c.at.x.isNaN() && !c.at.y.isNaN()) { "$at ${c.id} is nowhere" }
        check(c.rope < 0 || run.ropes.any { it.id == c.rope }) { "$at ${c.id} on a rope that is gone" }
        check(c.stray <= maxOf(tu.trekStrand, tu.palmStrand) + .2f) { "$at ${c.id} stranded for ${c.stray} s" }
    }
}

/** The PC is shared: many climbs on two threads, whatever the machine has. */
internal fun <T, R> List<T>.onTwo(f: (T) -> R): List<R> { val pool = java.util.concurrent.Executors.newFixedThreadPool(2); try { return map { x -> pool.submit(java.util.concurrent.Callable { f(x) }) }.map { it.get() } } finally { pool.shutdownNow() } }

/** The game's numbers, but for those named: "hurry=5", "soon=6" and "cheer=1" are [Tuning.trekHurry], [Tuning.trekSoon] and [Tuning.cheer]. */
internal fun tuned(words: List<String>): Tuning {
    val t = Tuning(); val given = words.filter { "=" in it }.associate { it.substringBefore("=") to it.substringAfter("=").toFloat() }
    return t.copy(trekHurry = given["hurry"] ?: t.trekHurry, trekSoon = given["soon"] ?: t.trekSoon, cheer = given["cheer"] ?: t.cheer)
}
