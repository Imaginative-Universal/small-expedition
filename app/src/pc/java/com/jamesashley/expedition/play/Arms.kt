package com.jamesashley.expedition.play

import com.jamesashley.expedition.film.Bot
import com.jamesashley.expedition.film.Skill
import com.jamesashley.expedition.bots.onTwo
import com.jamesashley.expedition.bots.room
import com.jamesashley.expedition.levels.Bounds
import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.levels.summit
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.sim.FOOT
import com.jamesashley.expedition.terrain.Massif
import kotlin.random.Random

/**
 * How long a player has a hand above the shoulder: the film studio's bot climbs the expeditions by hand, and for every height the mountain may
 * have under the eye its fingertips are held against a shoulder [SHOULDER] under the eye. The way a hand takes is the same whatever the height; a rest lies under every shoulder counted here.
 *   bash tools/studio/arms.sh        ROOMS=40 LEVELS="1 2" SKILL=clumsy EACH=1 (every long stretch) SEEN="0.08 0.15" UNDER="0.45 0.60" (tables)
 */
private const val SHOULDER = 0.25f
/** A hand down for less than this is no rest. */
private const val REST = 0.5f
/** Time over the shoulder in all, the longest stretch, and when that began. */
private class Up { var all = 0f; var most = 0f; var at = 0f; private var from = -1f; private var last = -1f
    fun step(t: Float, dt: Float, up: Boolean) { if (!up) return; all += dt; if (from < 0f || t - last > REST) from = t; last = t; if (last - from > most) { most = last - from; at = from } }
}

fun main() {
    fun env(k: String, d: String) = System.getenv(k)?.takeIf { it.isNotBlank() } ?: d
    val rooms = env("ROOMS", "40").toInt(); val only = env("LEVELS", "1 2 3 4 5 6 7 8").split(' ').map { it.toInt() }; val skill = Skill.valueOf(env("SKILL", "average"))
    val seen = env("SEEN", "0.08 0.15 0.22").split(' ').map { it.toFloat() }; val fixed = env("UNDER", "0.45 0.60").split(' ').map { it.toFloat() }
    println("| Expedition | Foot under the eye | Ledges of the ways over the shoulder | Climb, median s | Above the shoulder, median s | Share of the climb, median | 9 of 10 | Longest stretch, median s | 9 of 10 | Climbs with one over 4 s |\n|---|---|---|---|---|---|---|---|---|---|")
    for (p in Pages.all) { val v = p.level; if (v.id !in only) continue
        val unders = seen.map { "last flag %.2f under".format(it) to v.summit.at.y + it } + fixed.map { "table" to it }
        val rock = Massif(v)
        val got = (0 until rooms).toList().onTwo { seed ->
            val yaw = (Random(seed).nextFloat() - .5f) * .7f; val level = v.placed(FOOT, yaw); val tu = Tuning()
            val run = Trek(level, rock.placed(Stand(FOOT, yaw, Base.Top), room(seed)), FOOT + P3(0f, .45f, .75f), tu); val ups = unders.map { Up() }; var time = 0f
            val bot = Bot(run, run, run::step, FOOT, false, skill, seed, p) { b -> if (run.phase == Phase.Climb) { time += b.dt; val top = maxOf(b.at[0].y, b.at[1].y) - FOOT.y; for ((i, u) in ups.withIndex()) u.step(run.time, b.dt, top > unders[i].second - SHOULDER) } }
            bot.play(300f); Triple(time, ups, bot.said) }
        fun List<Float>.q(k: Float) = sorted()[((size - 1) * k).toInt()]
        for ((i, u) in unders.withIndex()) {
            val keys = v.legs.flatMap { it.way + it.goal }.distinct(); val high = keys.filter { v.ledge(it).at.y > u.second - SHOULDER }
            val share = got.map { it.second[i].all / it.first }; val most = got.map { it.second[i].most }
            println("| ${v.id} | %.2f, ${u.first} | ${high.size} of ${keys.size} | %.0f | %.1f | %.0f%% | %.0f%% | %.1f | %.1f | ${most.count { it > 4f }} of $rooms |".format(u.second, got.map { it.first }.q(.5f), got.map { it.second[i].all }.q(.5f), share.q(.5f) * 100, share.q(.9f) * 100, most.q(.5f), most.q(.9f)))
            if (System.getenv("EACH") != null) got.sortedByDescending { it.second[i].most }.take(3).forEach { g -> val w = g.second[i]; println("    %.1f s from %.0f s: ".format(w.most, w.at) + g.third.filter { it.first in w.at - 1.5f..w.at + w.most + 0.5f }.joinToString("; ") { "%.1f ".format(it.first) + it.second }.take(420)) }
        }
    }
}
