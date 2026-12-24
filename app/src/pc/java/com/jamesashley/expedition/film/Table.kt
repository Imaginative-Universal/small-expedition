package com.jamesashley.expedition.film

import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.terrain.Massif
import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/** How one climb went. */
internal class Climb(val level: Int, val name: String, val gaze: Boolean, val skill: Skill, val seed: Int, val stopped: String?, val seconds: Float, val flag: Int, val there: Int, val dusk: Boolean, val idle: Float, val open: Float, val atLedge: Float, val refused: Map<String, Int>, val back: Int, val wrong: Int, val steep: Int, val aloft: List<String>)

/** Many climbs without pictures, and the table of all of them. */
internal object Table {
    fun climbs(ids: List<Int>, who: List<Skill>): List<Climb> {
        val pool = Executors.newFixedThreadPool(5)
        val all = ids.flatMap { id -> val page = Pages.all.first { it.level.id == id }; val m = pool.submit(Callable { Massif(page.level) }); listOf(false, true).flatMap { gaze -> who.flatMap { sk -> (1..3).map { seed -> pool.submit(Callable {
            val massif = m.get(); try {
                val st = Stage(page, massif); var n = 0; st.play(gaze, sk, seed) { if (n++ % 6 == 0) st.judge.look(st.run) }; val b = st.bot; val r = st.run.result; fun c(s: String) = b.said.count { s in it.second }
                Climb(id, page.level.name, gaze, sk, seed, b.stopped, r?.seconds ?: st.run.time, r?.flag ?: 0, r?.count ?: 0, r?.dusk == true, b.idle, st.judge.open, st.judge.atLedge, b.refused, c("sprang back"), c("wrong rope"), c("TOO STEEP"), st.aloft)
            } catch (e: Throwable) { Climb(id, page.level.name, gaze, sk, seed, "BROKE: $e at ${e.stackTrace.firstOrNull()}", 0f, 0, 0, false, 0f, 0f, 0f, emptyMap(), 0, 0, 0, emptyList()) } }) } } } }
        return all.map { it.get() }.also { pool.shutdown() }
    }

    private const val IDLE = 12f; private const val DIP = 15f
    /** All levels, both ways, three skills, three seeds, into production/qa/film-table.md; prints what changed since the last one. */
    fun write() {
        val to = File("production/qa/film-table.md"); val old = if (to.exists()) to.readLines().filter { it.startsWith("| ") }.map { l -> l.trim('|', ' ').split("|").map { it.trim() } }.filter { it.size > 5 && it[0].firstOrNull()?.isDigit() == true }.associate { it.take(3).joinToString(" | ") to it.last() } else emptyMap()
        val rows = climbs(Pages.all.map { it.level.id }, Skill.values().toList()).groupBy { Triple(it.level, it.gaze, it.skill) }; val out = ArrayList<String>(); val changed = ArrayList<String>(); val whys = LinkedHashSet<String>(); val loose = LinkedHashSet<String>()
        for ((k, l) in rows) {
            val done = l.filter { it.stopped == null && !it.dusk }; val refused = l.flatMap { it.refused.entries }.groupBy({ it.key }, { it.value }).mapValues { it.value.sum() }.entries.sortedByDescending { it.value }
            val bad = listOfNotNull(if (done.size < l.size) "${l.size - done.size} of ${l.size} not finished" else null, l.count { it.aloft.isNotEmpty() }.let { if (it > 0) "$it of ${l.size} end with somebody not on a ledge" else null }, if (l.any { it.idle > IDLE }) "idle" else null, if (l.any { it.open > DIP }) "rope through rock" else null, if (l.any { it.atLedge > DIP }) "rope through its ledge" else null)
            val verdict = if (bad.isEmpty()) "good" else bad.joinToString(", "); val head = "${k.first} ${l[0].name} | ${if (k.second) "gaze" else "hands"} | ${k.third}"
            val time = if (done.isEmpty()) "-" else done.map { "%.0f".format(it.seconds).toInt() }.sorted().let { if (it.first() == it.last()) "${it.first()} s" else "${it.first()} to ${it.last()} s" }
            out += "| $head | ${done.size}/${l.size} | $time | %.0f s | %.0f mm | %.0f mm | ${if (refused.isEmpty()) "none" else refused.take(3).joinToString { "${it.key} x${it.value}" }} | $verdict |".format(l.maxOf { it.idle }, l.maxOf { it.open }, l.maxOf { it.atLedge })
            if (old[head] != verdict && old.isNotEmpty()) changed += "CHANGED $head: ${old[head] ?: "new"} -> $verdict"
            for (c in l) if (c.aloft.isNotEmpty()) loose += "- ${c.level} ${c.name}, ${if (c.gaze) "gaze" else "hands"}, ${c.skill}, seed ${c.seed}: ${c.aloft.joinToString()}"
            for (c in l) c.stopped?.let { whys += "- ${c.level} ${c.name}, ${if (c.gaze) "gaze" else "hands"}, ${c.skill}, seed ${c.seed}: $it" }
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
""")
        out.forEach(::println); whys.forEach(::println); loose.forEach { println("LOOSE $it") }; println("$good of $all climbs reach the end"); if (old.isEmpty()) println("first table") else if (changed.isEmpty()) println("NO VERDICT CHANGED") else changed.forEach(::println)
    }
}
