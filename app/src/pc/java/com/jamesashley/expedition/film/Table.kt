package com.jamesashley.expedition.film

import com.jamesashley.expedition.levels.Page
import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.terrain.Massif
import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/** How one climb went. */
internal class Climb(val level: Int, val name: String, val gaze: Boolean, val skill: Skill, val seed: Int, val stopped: String?, val seconds: Float, val flag: Int, val there: Int, val dusk: Boolean, val idle: Float, val open: Float, val atLedge: Float, val refused: Map<String, Int>, val back: Int, val wrong: Int, val steep: Int, val aloft: List<String>, val greedy: Map<String, Pair<Float, Float>>, /** The leg with a stray peg, from 0; -1 for none. */ val stray: Int, val pegged: Boolean?)

/** Many climbs without pictures, and the table of all of them. */
internal object Table {
    fun climbs(ids: List<Int>, who: List<Skill>): List<Climb> {
        val pool = Executors.newFixedThreadPool(5)
        val all = ids.flatMap { id -> val page = Pages.all.first { it.level.id == id }; val m = pool.submit(Callable { Massif(page.level) }); listOf(false, true).flatMap { gaze -> who.flatMap { sk -> (1..3).map { seed -> pool.submit(Callable { one(page, m.get(), gaze, sk, seed, -1) }) } } } }
        return all.map { it.get() }.also { pool.shutdown() }
    }
    /** An average player who, on one leg, first ties a rope to a peg that leaves too little for the way: every level, every leg, both ways. */
    fun strays(): List<Climb> {
        val pool = Executors.newFixedThreadPool(5)
        val all = Pages.all.flatMap { page -> val m = pool.submit(Callable { Massif(page.level) }); listOf(false, true).flatMap { gaze -> page.level.legs.indices.map { leg -> pool.submit(Callable { one(page, m.get(), gaze, Skill.average, 1, leg) }) } } }
        return all.map { it.get() }.also { pool.shutdown() }
    }
    private fun one(page: Page, massif: Massif, gaze: Boolean, sk: Skill, seed: Int, stray: Int): Climb { val id = page.level.id
            try {
                val st = Stage(page, massif); st.stray = stray; var n = 0; st.play(gaze, sk, seed) { if (n++ % 6 == 0) st.judge.look(st.run) }; val b = st.bot; val r = st.run.result; fun c(s: String) = b.said.count { s in it.second }
                return Climb(id, page.level.name, gaze, sk, seed, b.stopped, r?.seconds ?: st.run.time, r?.flag ?: 0, r?.count ?: 0, r?.dusk == true, b.idle, st.judge.open, st.judge.atLedge, b.refused, c("sprang back"), c("wrong rope"), c("TOO STEEP"), st.aloft, b.greedy, stray, b.pegged)
            } catch (e: Throwable) { return Climb(id, page.level.name, gaze, sk, seed, "BROKE: $e at ${e.stackTrace.firstOrNull()}", 0f, 0, 0, false, 0f, 0f, 0f, emptyMap(), 0, 0, 0, emptyList(), emptyMap(), stray, null) }
    }

    private const val IDLE = 12f; private const val DIP = 15f
    /** All levels, both ways, three skills, three seeds, into production/qa/film-table.md; prints what changed since the last one. */
    fun write() {
        val to = File("production/qa/film-table.md"); val old = if (to.exists()) to.readLines().filter { it.startsWith("| ") }.map { l -> l.trim('|', ' ').split("|").map { it.trim() } }.filter { it.size > 4 && it[0].firstOrNull()?.isDigit() == true }.associate { it.take(3).joinToString(" | ") to it.last() } else emptyMap()
        val rows = climbs(Pages.all.map { it.level.id }, Skill.values().toList()).groupBy { Triple(it.level, it.gaze, it.skill) }; val out = ArrayList<String>(); val changed = ArrayList<String>(); val whys = LinkedHashSet<String>(); val loose = LinkedHashSet<String>()
        for ((k, l) in rows) {
            val done = l.filter { it.stopped == null && !it.dusk }; val refused = l.flatMap { it.refused.entries }.groupBy({ it.key }, { it.value }).mapValues { it.value.sum() }.entries.sortedByDescending { it.value }
            val bad = listOfNotNull(if (done.size < l.size) "${l.size - done.size} of ${l.size} not finished" else null, l.count { it.aloft.isNotEmpty() }.let { if (it > 0) "$it of ${l.size} end with somebody not on a ledge" else null }, l.count { it.greedy.isNotEmpty() }.let { if (it > 0) "$it of ${l.size} with a hint for more rope than is left" else null }, if (l.any { it.idle > IDLE }) "idle" else null, if (l.any { it.open > DIP }) "rope through rock" else null, if (l.any { it.atLedge > DIP }) "rope through its ledge" else null)
            val verdict = if (bad.isEmpty()) "good" else bad.joinToString(", "); val head = "${k.first} ${l[0].name} | ${if (k.second) "gaze" else "hands"} | ${k.third}"
            val time = if (done.isEmpty()) "-" else done.map { "%.0f".format(it.seconds).toInt() }.sorted().let { if (it.first() == it.last()) "${it.first()} s" else "${it.first()} to ${it.last()} s" }
            out += "| $head | ${done.size}/${l.size} | $time | %.0f s | %.0f mm | %.0f mm | ${if (refused.isEmpty()) "none" else refused.take(3).joinToString { "${it.key} x${it.value}" }} | $verdict |".format(l.maxOf { it.idle }, l.maxOf { it.open }, l.maxOf { it.atLedge })
            if (old[head] != verdict && old.isNotEmpty()) changed += "CHANGED $head: ${old[head] ?: "new"} -> $verdict"
            for (c in l) if (c.aloft.isNotEmpty()) loose += "- ${c.level} ${c.name}, ${if (c.gaze) "gaze" else "hands"}, ${c.skill}, seed ${c.seed}: ${c.aloft.joinToString()}"
            for (c in l) c.stopped?.let { whys += "- ${c.level} ${c.name}, ${if (c.gaze) "gaze" else "hands"}, ${c.skill}, seed ${c.seed}: $it" }
        }
        val greedy = ArrayList<String>(); fun tell(c: Climb) { for ((w, v) in c.greedy) greedy += "- ${c.level} ${c.name}, ${if (c.gaze) "gaze" else "hands"}, ${c.skill}, seed ${c.seed}${if (c.stray >= 0) ", stray peg on leg ${c.stray + 1}" else ""}: $w needs %.2f m, %.2f m left%s".format(v.first, v.second, if (c.stopped != null) "; the climb ends there: ${c.stopped}" else "; they get on all the same") }
        rows.values.flatten().forEach(::tell); val strays = ArrayList<String>(); val pegs = strays()
        for (c in pegs) {
            tell(c); val how = when { c.pegged == null -> "no rope to tie first on this leg"; c.pegged == false -> "no such peg possible"; c.stopped != null -> "NOT FINISHED: ${c.stopped}"; else -> "%.0f s".format(c.seconds) }
            val verdict = if (c.pegged != true && c.stopped == null) "not tested" else listOfNotNull(if (c.stopped != null) "not finished" else null, if (c.greedy.isNotEmpty()) "hint for more rope than is left" else null).ifEmpty { listOf("good") }.joinToString(", ")
            val head = "${c.level} ${c.name} | ${if (c.gaze) "gaze" else "hands"} | stray peg on leg ${c.stray + 1}"; strays += "| $head | $how | ${c.greedy.size} | $verdict |"; if (old[head] != verdict && old.isNotEmpty()) changed += "CHANGED $head: ${old[head] ?: "new"} -> $verdict"
        }
        val good = rows.values.sumOf { l -> l.count { it.stopped == null && !it.dusk } }; val all = rows.values.sumOf { it.size }; to.parentFile.mkdirs()
        to.writeText("""# Every expedition, played by the film's bot

Written by `bash tools/studio/film.sh night` on ${java.time.LocalDateTime.now().withNano(0).toString().replace('T', ' ')}, game build `${System.getProperty("game") ?: "?"}`. $good of $all climbs reach the end.
Three seeds a row. The bot knows the page's way; average and clumsy players also try ropes that are too steep and let go in the air.
Idle: the longest stretch without a pinch or an open palm (over ${IDLE.toInt()} s is marked). Rope in rock: the deepest place on the way, and within 10 cm of the ledge it hangs from (over ${DIP.toInt()} mm is marked). Refused: ropes let go at a ledge that did not hold, all seeds together.

| Level | Way | Player | Done | Time | Idle | Rope in rock | At its ledge | Refused ties | Verdict |
|---|---|---|---|---|---|---|---|---|---|
${out.joinToString("\n")}

${if (whys.isEmpty()) "Every climb was finished." else "## Not finished\n\n" + whys.joinToString("\n")}

${if (loose.isEmpty()) "Everybody stands on a ledge at the end of every finished climb." else "## Not on a ledge 4 s after the end\n\n" + loose.joinToString("\n")}

## A stray peg first

An average player ties the first rope of one leg to a peg short of the ledge, on purpose, so that what is left is too short for the page's way; then they play on and do what the hints say. "Not tested": the leg has no such rope, or no place for such a peg.

| Level | Way | Case | Time | Hints for too much rope | Verdict |
|---|---|---|---|---|---|
${strays.joinToString("\n")}

${if (greedy.isEmpty()) "No ghost hand asked for more rope than was left." else "## Hints that ask for more rope than is left\n\n" + greedy.joinToString("\n")}
""")
        out.forEach(::println); whys.forEach(::println); loose.forEach { println("LOOSE $it") }; greedy.forEach { println("HINT $it") }; strays.filter { !it.endsWith("| not tested |") }.forEach(::println); println("${pegs.count { it.pegged == true && it.stopped == null }} of ${pegs.count { it.pegged == true }} climbs with a stray peg reach the end; ${pegs.count { it.pegged != true }} not tested"); println("$good of $all climbs reach the end"); if (old.isEmpty()) println("first table") else if (changed.isEmpty()) println("NO VERDICT CHANGED") else changed.forEach(::println)
    }
}
