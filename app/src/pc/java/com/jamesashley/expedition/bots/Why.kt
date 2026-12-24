package com.jamesashley.expedition.bots

import com.jamesashley.expedition.film.Skill
import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.sim.Tuning
import com.jamesashley.expedition.terrain.Massif

/**
 * A tool, not a test: the waits of over ten seconds on some levels, one line for each kind, the worst of it.
 * Arguments: rooms, then levels; "hurry=5", "soon=6" and "cheer=1" try other numbers for [Tuning.trekHurry], [Tuning.trekSoon] and [Tuning.cheer].
 */
fun main(a: Array<String>) {
    val rooms = a[0].toInt(); val ids = a.drop(1).mapNotNull { it.toIntOrNull() }.ifEmpty { (1..8).toList() }
    val t = Tuning(); val given = a.filter { "=" in it }.associate { it.substringBefore("=") to it.substringAfter("=").toFloat() }
    val tu = t.copy(trekHurry = given["hurry"] ?: t.trekHurry, trekSoon = given["soon"] ?: t.trekSoon, cheer = given["cheer"] ?: t.cheer)
    for (id in ids) { val page = Pages.all[id - 1]; val rock = Massif(page.level)
        val jobs = Skill.values().flatMap { s -> listOf(false, true).flatMap { g -> (0 until rooms).map { Triple(s, g, it) } } }; val all = jobs.zip(jobs.onTwo { (s, g, i) -> climb(page, rock, s, g, i, tu = tu) })
        println("== $id ${page.level.name}: ${all.count { it.second.done }} of ${all.size}")
        for ((what, of) in listOf<Pair<String, (Climbed) -> Span?>>("IDLE" to { it.waits.idle }, "EMPTY" to { it.waits.empty }, "HANDS" to { it.waits.blind })) {
            val long = all.mapNotNull { (j, c) -> of(c)?.takeIf { it.long > 10f }?.let { j to it } }
            println("  $what over 10 s: ${long.size} climbs" + if (what == "EMPTY" || what == "HANDS") ", worst of all %.1f s".format(all.maxOf { of(it.second)?.long ?: 0f }) else "")
            for ((k, l) in long.groupBy { it.first.first to it.second.leg }) { val w = l.maxByOrNull { it.second.long }!!; println("    ${k.first} leg ${k.second + 1}, ${l.size}x, worst room ${w.first.third} ${if (w.first.second) "gaze" else "hand"}: ${w.second}") }
        }
        for ((j, c) in all) if (!c.done || c.missing.isNotEmpty()) println("  LOST or MISSING: ${j.first} ${if (j.second) "gaze" else "hand"} room ${j.third}: done ${c.done}, missing ${c.missing}, ${c.stopped ?: ""}")
    }
}
