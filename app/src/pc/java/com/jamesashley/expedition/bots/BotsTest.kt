package com.jamesashley.expedition.bots

import com.jamesashley.expedition.film.Skill
import com.jamesashley.expedition.levels.Free
import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.terrain.Massif
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/**
 * The film studio's bot plays the expeditions and Free Climb in made-up rooms, in the real rock: three skills, by hand and by
 * gaze, on two threads. Minutes, not seconds, and not in Gradle:
 *   ONLY="sim levels terrain figure film bots" SIM_OUT=bots bash tools/studio/simtest.sh bots.BotsTest
 * BOT_ROOMS (40), BOT_LEVELS ("1 2") and BOT_SEEDS (6 mountains for each of four stages) narrow or widen it. BOT_TABLE names a
 * folder for the rows of production/qa/levels-report.md. BOT_TUNE ("soon=6 cheer=1") tries other numbers, see [tuned].
 */
class BotsTest {
    private val rooms = System.getenv("BOT_ROOMS")?.toIntOrNull() ?: 40
    private val seeds = System.getenv("BOT_SEEDS")?.toIntOrNull() ?: 6
    private val only = System.getenv("BOT_LEVELS")?.split(' ')?.mapNotNull { it.toIntOrNull() }
    private val tu = tuned(System.getenv("BOT_TUNE")?.split(' ') ?: emptyList())
    private fun table(name: String, rows: List<String>) { System.getenv("BOT_TABLE")?.let { File(it, name).writeText(rows.joinToString("\n", postfix = "\n")) } }
    private val ways = Skill.values().flatMap { s -> listOf(false, true).map { s to it } }
    private fun way(gaze: Boolean) = if (gaze) "gaze" else "hands"
    private fun List<Float>.median() = sorted()[size / 2]

    /** Won, times, waits and hints of some climbs: the columns both tables share. */
    private fun cells(all: List<Climbed>) = "${all.count { it.done }}/${all.size} | %.0f s | %.0f s | %.1f s | %.1f s | %d | %.0f s | %.1f (%d)".format(all.map { it.seconds }.median(), all.maxOf { it.seconds },
        all.maxOf { it.waits.empty?.long ?: 0f }, all.maxOf { it.waits.blind?.long ?: 0f }, all.count { (it.waits.blind?.long ?: 0f) > 10f }, all.maxOf { it.waits.idle?.long ?: 0f }, all.map { it.waits.cues }.average(), all.maxOf { it.waits.cues })

    /** Everybody wins, and nobody is missing in the picture at the top. */
    @Test fun expeditions_everySkill_winsWithEverybody() {
        val bad = ArrayList<String>(); val rows = ArrayList<String>()
        for (p in Pages.all) {
            if (only != null && p.level.id !in only) continue
            val rock = Massif(p.level); val jobs = ways.flatMap { w -> (0 until rooms).map { w to it } }
            val got = jobs.zip(jobs.onTwo { (w, i) -> climb(p, rock, w.first, w.second, i, tu = tu) })
            for (w in ways) { val all = got.filter { it.first.first == w }.map { it.second }; rows += "| ${p.level.id} ${p.level.name} | ${w.first} | ${way(w.second)} | ${cells(all)} | ${all.count { it.missing.isNotEmpty() }} |"; println(rows.last()) }
            for ((j, c) in got) if (!c.done || c.missing.isNotEmpty()) bad += "${p.level.id} ${j.first.first} ${way(j.first.second)} room ${j.second}: leg ${c.leg + 1}, missing ${c.missing}, ${c.stopped ?: "dusk ${c.dusk}"}"
        }
        table("levels.txt", rows); bad.forEach { println("   $it") }; assertEquals("[]", bad.toString())
    }

    /** No dead end; the careful are home with a quarter of the day to spare; whoever the dark caught was shown the way in time. */
    @Test fun freeClimb_noDeadEnd_andAHintBeforeDark() {
        val bad = ArrayList<String>(); val rows = ArrayList<String>()
        for (stage in listOf(1, 3, 5, 8)) {
            val pages = (0 until seeds).map { Free.page(1000 + it, stage) }
            val runs = pages.onTwo { p -> val rock = Massif(p.level); ways.map { (s, g) -> climb(p, rock, s, g, p.level.seed, tu = tu) } }
            for ((i, w) in ways.withIndex()) {
                val all = runs.map { it[i] }; val share = all.zip(pages).map { (c, p) -> c.seconds / p.level.day }
                rows += "| $stage | ${w.first} | ${way(w.second)} | ${cells(all)} | ${all.count { it.done && it.missing.isNotEmpty() }} | ${all.count { it.dusk }} | %.2f | %.2f |".format(share.median(), share.max()); println(rows.last())
                all.forEachIndexed { k, c ->
                    val v = pages[k].level; val hint = if (c.waits.cueAt < 0f) null else c.seconds - c.waits.cueAt
                    val name = "stage $stage ${w.first} ${way(w.second)} seed ${1000 + k} ${v.ideas}: ${c.seconds} of ${v.day} s, leg ${c.leg + 1}, ${c.stopped ?: "dusk ${c.dusk}"}, shown the way ${hint?.let { "%.0f s before".format(it) } ?: "never"}, missing ${c.missing}"
                    if (!c.done) println("   $name")
                    if (c.stopped != null || w.first == Skill.careful && c.seconds > .75f * v.day || c.dusk && (hint == null || hint < HINT) || c.done && c.missing.isNotEmpty()) bad += name
                }
            }
        }
        table("free.txt", rows); bad.forEach { println("   BAD $it") }; assertEquals("[]", bad.toString())
    }
    private companion object { /** Seconds before dark by which the ghost hand must first have come: a leg's ropes tied and walked. The dusk warning comes 30 s before in any case. */ const val HINT = 20f }
}
