package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif
import org.junit.Assert.*
import org.junit.Test

/**
 * Three skills play the expeditions by hand and by gaze in made-up rooms, in the real rock. Minutes, not seconds: run it by
 * name. BOT_ROOMS (200) and BOT_LEVELS ("1 2") narrow it.
 */
class BotsTest {
    private val rooms = System.getenv("BOT_ROOMS")?.toIntOrNull() ?: 200
    private val only = System.getenv("BOT_LEVELS")?.split(' ')?.mapNotNull { it.toIntOrNull() }

    /** Ideas the run knows by now: a level that needs another cannot be won yet. */
    private val known = setOf(Idea.Zip, Idea.Wind, Idea.Night, Idea.Haul)
    private fun playable(p: Page) = p.palms.isEmpty() && (Idea.Ice in known || p.level.legs.indices.none { p.level.iceOn(it) })

    @Test fun expeditions_careful_average_andClumsy() {
        val bad = ArrayList<String>()
        for (p in Pages.all) {
            if (only != null && p.level.id !in only) continue
            if (!playable(p)) { println("bots ${p.level.id}: not yet, the run lacks an idea it needs"); continue }
            val rock = Massif(p.level)
            for (s in Skill.entries) for (gaze in listOf(false, true)) {
                val all = (0 until rooms).toList().parallelStream().map { it to Bot(p, rock, s, gaze, it).climb() }.toList()
                val won = all.count { it.second.done }; val time = all.map { it.second.seconds }.sorted(); val lost = all.firstOrNull { !it.second.done }
                val name = "${p.level.id} ${s.name} ${if (gaze) "gaze" else "hand"}"
                println("bots $name: $won of $rooms; %.0f s (%.0f..%.0f), idle %.1f, stuck %.1f, refused %.1f a climb".format(time[rooms / 2], time.first(), time.last(), all.maxOf { it.second.idle }, all.maxOf { it.second.stuck }, all.sumOf { it.second.refused } / rooms.toFloat()) +
                    (lost?.let { "; lost room ${it.first} in leg ${it.second.leg + 1} after ${it.second.last}" } ?: ""))
                if (won < rooms * (if (s == Skill.Clumsy) .9f else if (s == Skill.Average) .97f else 1f)) bad += "$name wins $won"
                if (all.any { it.second.stuck > 10.5f }) bad += "$name stuck"
                if (s == Skill.Careful && all.any { it.second.idle > 10f }) bad += "$name idle"
            }
        }
        assertEquals("[]", bad.toString())
    }
}
