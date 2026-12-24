package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif

/** A tool, not a test: tells one bot's climb. Arguments: level, skill, hand or gaze, room, and from which second on. Run it like Nudge.kt. */
fun main(a: Array<String>) {
    val page = Pages.all[a[0].toInt() - 1]; val b = Bot(page, Massif(page.level), Skill.valueOf(a[1]), a[2] == "gaze", a[3].toInt()); val from = a.getOrNull(4)?.toFloat() ?: 0f
    var said = ""; var next = 0f; var seen = 0
    val r = b.climb { p ->
        for ((t, e) in p.events.drop(seen)) if (t >= from) println("%6.1f %s %s".format(t, e.javaClass.simpleName, when (e) { is Event.Tied -> p.run.ropes.firstOrNull { it.id == e.rope }?.let { "${it.a.key}-${it.b.key}" } ?: ""; is Event.SteppedOnPalm -> "${e.climber}"; is Event.SteppedOffPalm -> "${e.climber}"; else -> "" }))
        seen = p.events.size; val t = p.run as Trek
        if (t.time >= next && t.time >= from) { next = t.time + 1f
            val now = "leg ${t.leg} meter %.2f through ${t.through} main ${t.main.key} gather ${t.gather.key} todo ${t.todo?.let { it.first.key + "-" + it.second.key }} ropes ${t.ropes.map { it.a.key + "-" + it.b.key + if (it.fixed) "!" else "" }} party ${t.climbers.map { c -> c as Walker; "${c.state}${if (c.rope >= 0) " %.2f of ${c.rope}".format(c.ropeT) else ""}@${c.ledge?.let { it.key.ifEmpty { "peg" } }}" }.groupingBy { it }.eachCount()} palm ${t.palm?.let { "${it.aboard} wooden ${it.wooden}" }} pegs ${t.anchors.filter { it.key == "" }.map { "${it.kind} %.2f %.2f %.2f".format(it.at.x - FOOT.x, it.at.y - FOOT.y, it.at.z - FOOT.z) }} last ${b.last}".format(t.meter)
            if (now != said) println("%6.1f %s".format(t.time, now)); said = now }
    }
    println("done ${r.done} after ${r.seconds}, stuck ${r.stuck}, idle ${r.idle}")
}
