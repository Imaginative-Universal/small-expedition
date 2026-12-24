package com.jamesashley.expedition.bots

import com.jamesashley.expedition.film.Skill
import com.jamesashley.expedition.levels.Free
import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.terrain.Massif
import org.junit.Assert.*
import org.junit.Test

/**
 * The film studio's bot plays the expeditions and Free Climb in made-up rooms, in the real rock: three skills, by hand and by
 * gaze. Minutes, not seconds, and not in Gradle:
 *   ONLY="sim levels terrain figure film bots" SIM_OUT=bots bash tools/studio/simtest.sh bots.BotsTest
 * BOT_ROOMS (40), BOT_LEVELS ("1 2") and BOT_SEEDS (24) narrow or widen it.
 */
class BotsTest {
    private val rooms = System.getenv("BOT_ROOMS")?.toIntOrNull() ?: 40
    private val only = System.getenv("BOT_LEVELS")?.split(' ')?.mapNotNull { it.toIntOrNull() }

    @Test fun expeditions_careful_average_andClumsy() {
        val bad = ArrayList<String>()
        for (p in Pages.all) {
            if (only != null && p.level.id !in only) continue
            val rock = Massif(p.level)
            for (s in Skill.values()) for (gaze in listOf(false, true)) {
                val all = (0 until rooms).toList().parallelStream().map { it to climb(p, rock, s, gaze, it) }.toList()
                val won = all.count { it.second.done }; val time = all.map { it.second.seconds }.sorted(); val idle = all.maxByOrNull { it.second.idle }!!; val name = "${p.level.id} $s ${if (gaze) "gaze" else "hand"}"
                println("bots $name: $won of $rooms; %.0f s (%.0f..%.0f), idle %.0f from %.0f s (median %.0f)".format(time[rooms / 2], time.first(), time.last(), idle.second.idle, idle.second.idleAt, all.map { it.second.idle }.sorted()[rooms / 2]) +
                    all.count { it.second.done && it.second.up < 6 }.let { n -> if (n > 0) "; $n won with fewer than six counted" else "" } +
                    all.filter { !it.second.done }.take(2).joinToString("") { "; lost room ${it.first} in leg ${it.second.leg + 1}: ${it.second.stopped ?: "dusk ${it.second.dusk}"}" })
                if (won < rooms * (if (s == Skill.clumsy) .9f else if (s == Skill.average) .95f else 1f)) bad += "$name wins $won"
            }
        }
        assertEquals("[]", bad.toString())
    }

    /** Free Climb: the careful are home with a quarter of the day to spare; how the others fare is printed, for the clock. */
    @Test fun freeClimb_careful_haveAQuarterOfTheDayToSpare() {
        val seeds = System.getenv("BOT_SEEDS")?.toIntOrNull() ?: 24; val bad = ArrayList<String>()
        for (stage in listOf(1, 3, 5, 8)) {
            val pages = (0 until seeds).map { Free.page(1000 + it, stage) }
            val runs = pages.parallelStream().map { p -> val rock = Massif(p.level); Skill.values().map { s -> climb(p, rock, s, s.ordinal % 2 == 1, p.level.seed) } }.toList()
            for (s in Skill.values()) {
                val all = runs.map { it[s.ordinal] }; val share = all.zip(pages).map { (c, p) -> c.seconds / p.level.day }.sorted()
                println("free stage $stage $s: ${all.count { it.done }} of ${all.size}, dark for ${all.count { it.dusk }}; median %.0f s, %.2f of the day (most %.2f), idle %.0f".format(all.map { it.seconds }.sorted()[all.size / 2], share[share.size / 2], share.last(), all.maxOf { it.idle }))
                all.forEachIndexed { i, c -> val v = pages[i].level; if (!c.done || s == Skill.careful && c.seconds > .75f * v.day) { val w = "stage $stage $s seed ${1000 + i} ${v.ideas}: ${c.seconds} of ${v.day} s, leg ${c.leg + 1}, ${c.stopped ?: "dusk ${c.dusk}"}"; println("   $w"); if (s == Skill.careful) bad += w } }
            }
        }
        assertEquals("[]", bad.toString())
    }
}
