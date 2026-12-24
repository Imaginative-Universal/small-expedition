package com.jamesashley.expedition.bots

import com.jamesashley.expedition.film.Skill
import com.jamesashley.expedition.levels.Free
import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif

/**
 * A tool, not a test: tells one climb of [BotsTest]. Arguments: level, skill, hand or gaze, room; or for Free Climb f<seed>-<stage>
 * in place of the level, and the room is its own. "state" at the end: every second what the run knows, when it changes.
 */
fun main(a: Array<String>) {
    val free = a[0].startsWith("f"); val page = if (free) a[0].drop(1).split('-').let { Free.page(it[0].toInt(), it[1].toInt()) } else Pages.all[a[0].toInt() - 1]
    val v = page.level; if (free) { println("${v.ideas} day ${v.day}"); for (l in v.ledges) println("  ${l.key} ${Math.round(l.at.x * 100)} ${Math.round(l.at.y * 100)} ${Math.round(l.at.z * 100)} ${l.ground}"); for (l in v.legs) println("  leg ${l.way} coil ${l.coil} basket ${l.basket}") }
    val told = ArrayList<Pair<Float, String>>(); var was = ""; var next = 0f
    val r = climb(page, Massif(v), Skill.valueOf(a[1]), a[2] == "gaze", if (free) v.seed else a[3].toInt(), 300f) { t ->
        if ("state" in a && t.time >= next) { next = t.time + 1f
            val now = "    leg ${t.leg + 1} left %.2f through ${t.through} main ${t.main.key} gather ${t.gather.key.ifEmpty { "peg" }} todo ${t.todo?.let { it.first.key + "-" + it.second.key }} ${if (t.byHand) "by hand" else ""} cue ${t.cue?.kind} gust ${t.gust.stage} ropes ${t.ropes.map { it.a.key + "-" + it.b.key + (if (it.fixed) "!" else "") + (if (it.wasted > 0) "?" else "") }} party ${t.climbers.map { c -> c as Walker; "${c.state}${if (c.queue) " queue" else ""}@${(c.ledge ?: c.last)?.key?.ifEmpty { "peg" }}${if (c.stray > 0) " stray" else ""}" }.groupingBy { it }.eachCount()}".format(t.meter)
            if (now != was) told += t.time to now; was = now }
    }
    for ((t, s) in (r.said + told).sortedBy { it.first }) if (!s.endsWith(" waves")) println("%6.1f %s".format(t, s))
    println("done ${r.done} after ${r.seconds} s, missing ${r.missing}, hints ${r.hints}; ${r.stopped ?: ""}\n  hands idle ${r.waits.idle}\n  nothing to do ${r.waits.empty}")
}
