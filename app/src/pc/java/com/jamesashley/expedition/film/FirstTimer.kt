package com.jamesashley.expedition.film

import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.terrain.Massif
import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/** Many new players, each through all expeditions in order, against somebody who knows the way. */
internal object FirstTimer {
    private const val FROM = "<!-- causes: kept by the next run -->"; private const val TO = "<!-- end of causes -->"
    private class Go(val level: Int, val gaze: Boolean, val seed: Int, val legs: List<Float>, val slips: List<Slip>, val stopped: String?)
    private fun times(starts: List<Float>, end: Float) = (starts + end).zipWithNext { a, b -> b - a }

    fun main(words: List<String>) {
        val n = words.firstNotNullOfOrNull { it.toIntOrNull() }
        if ("dry" in words && n != null) { val seed = words.mapNotNull { it.toIntOrNull() }.getOrNull(1) ?: 1; one(n, "gaze" in words, seed); return }
        write(n ?: 8)
    }
    /** The notes of one climb, after the expeditions before it. */
    private fun one(id: Int, gaze: Boolean, seed: Int) {
        val knows = Learnt(); for (p in Pages.all.filter { it.level.id <= id }) { val st = Stage(p, Massif(p.level)); st.meet(knows, gaze, seed) {}; if (p.level.id == id) { for ((t, s) in st.bot.said) if (!s.endsWith(" waves")) println("%6.1f  ".format(t) + s); println(st.run.result?.let { "done in %.0f s".format(it.seconds) } ?: "not done") } }
    }
    private fun write(seeds: Int) {
        val pool = Executors.newFixedThreadPool(2); val rock = Pages.all.associate { it.level.id to Massif(it.level) }
        val sure = Pages.all.flatMap { p -> listOf(false, true).flatMap { g -> (1..2).map { s -> pool.submit(Callable { val st = Stage(p, rock[p.level.id]!!); st.play(g, Skill.careful, s) {}; Triple(p.level.id, g, times(st.bot.legs, st.run.time)) }) } } }.map { it.get() }
        val new = listOf(false, true).flatMap { g -> (1..seeds).map { s -> pool.submit(Callable {
            val knows = Learnt(); Pages.all.map { p -> val st = Stage(p, rock[p.level.id]!!); try { st.meet(knows, g, s) {}; val b = st.bot as Newcomer; Go(p.level.id, g, s, times(b.legs, st.run.time), b.slips, b.stopped) } catch (e: Throwable) { Go(p.level.id, g, s, emptyList(), emptyList(), "BROKE: $e at ${e.stackTrace.firstOrNull()}") } }
        }) } }.flatMap { it.get() }; pool.shutdown()
        fun mid(l: List<Float>) = l.sorted().let { if (it.isEmpty()) 0f else it[it.size / 2] }
        class Row(val level: Int, val leg: Int, val gaze: Boolean, val time: Float, val known: Float, val lost: Float, val slowest: Float, val stuck: Int, val of: Int, val what: List<Slip>)
        val rows = Pages.all.flatMap { p -> p.level.legs.indices.flatMap { leg -> listOf(false, true).map { g ->
            val l = new.filter { it.level == p.level.id && it.gaze == g && it.legs.size > leg }; val t = l.map { it.legs[leg] }; val k = mid(sure.filter { it.first == p.level.id && it.second == g && it.third.size > leg }.map { it.third[leg] })
            Row(p.level.id, leg, g, mid(t), k, if (t.isEmpty()) 0f else t.average().toFloat() - k, t.maxOrNull() ?: 0f, l.count { it.stopped != null && it.legs.size == leg + 1 }, l.size, l.flatMap { it.slips }.filter { it.leg == leg })
        } } }.sortedByDescending { it.lost }
        fun top(l: List<Slip>, n: Int) = l.groupBy { it.what }.entries.sortedByDescending { e -> e.value.sumOf { it.cost.toDouble() } }.take(n)
        fun shown(l: List<Slip>) = l.groupingBy { it.shown }.eachCount().maxByOrNull { it.value }!!.key
        fun title(r: Row) = "${r.level} ${Pages.all.first { it.level.id == r.level }.level.name}, leg ${r.leg + 1}, ${if (r.gaze) "gaze" else "hands"}"
        val out = StringBuilder(); val done = new.count { it.stopped == null }
        out.append("""# A first-timer's climb

Written by `bash tools/studio/film.sh first` on ${java.time.LocalDateTime.now().withNano(0).toString().replace('T', ' ')}, game build `${System.getProperty("game") ?: "?"}`. ${seeds * 2} simulated new players ($seeds by hand, $seeds by gaze), each through all expeditions in order; $done of ${new.size} climbs finished within 420 s.

**A model, not people.** The player knows no page and sees only ledges in sight, the flag, the ring and colour of the rope, the cue and the cards. How fast they learn is assumed (`film/Newcomer.kt`, top). It shows where the game leaves a newcomer without an answer; how real people read a picture it cannot show.
Lost: mean time on the leg, less the time of a careful player who knows the way. Cost: seconds from the mistake until the next try or until the party got on, all players together.

## The worst three

""")
        // By hand and by gaze is one place.
        for ((i, k) in rows.map { it.level to it.leg }.distinct().take(3).withIndex()) { val both = rows.filter { it.level == k.first && it.leg == k.second }; out.append("${i + 1}. **${title(both[0]).substringBeforeLast(",")}**: ${both.joinToString("; ") { r -> "${if (r.gaze) "gaze" else "hands"} ${"%.0f".format(r.lost)} s lost on average, slowest ${"%.0f".format(r.slowest)} s, ${r.stuck} of ${r.of} gave up" }}.\n"); for ((w, l) in top(both.flatMap { it.what }, 3)) out.append("   - ${l.size} times: $w. The game showed: ${shown(l)}.\n") }
        // Written by a person or a lane after reading the climbs; a new run keeps it.
        val old = File("production/qa/first-timer.md"); val notes = if (old.exists()) old.readText().substringAfter(FROM, "").substringBefore(TO, "") else ""; out.append("\n$FROM$notes$TO\n")
        out.append("\n## Every leg, worst first\n\n| Where | Lost | Newcomer (median) | Knows the way | Slowest | Gave up | Goes wrong most | Times | Cost | The game showed |\n|---|---|---|---|---|---|---|---|---|---|\n")
        for (r in rows) { val t = top(r.what, 1).firstOrNull(); out.append("| ${title(r)} | %.0f s | %.0f s | %.0f s | %.0f s | ${r.stuck}/${r.of} | ${t?.key ?: "nothing"} | ${t?.value?.size ?: 0} | %.0f s | ${t?.let { shown(it.value) } ?: "-"} |\n".format(r.lost, r.time, r.known, r.slowest, t?.value?.sumOf { it.cost.toDouble() } ?: 0.0)) }
        out.append("\n## Mistakes over all levels\n\n| What | Times | Cost | Most often on | The game showed |\n|---|---|---|---|---|\n")
        val every = new.flatMap { g -> g.slips.map { g to it } }
        for ((w, l) in every.groupBy { it.second.what }.entries.sortedByDescending { e -> e.value.sumOf { it.second.cost.toDouble() } }) { val at = l.groupingBy { "level ${it.first.level}, leg ${it.second.leg + 1}, ${if (it.first.gaze) "gaze" else "hands"}" }.eachCount().maxByOrNull { it.value }!!; out.append("| $w | ${l.size} | %.0f s | ${at.key} (${at.value}) | ${shown(l.map { it.second })} |\n".format(l.sumOf { it.second.cost.toDouble() })) }
        val not = new.filter { it.stopped != null }; if (not.isNotEmpty()) { out.append("\n## Not finished\n\n"); for (g in not) out.append("- level ${g.level}, ${if (g.gaze) "gaze" else "hands"}, player ${g.seed}: ${g.stopped}\n") }
        // Fewer players are a quick look and leave the table alone.
        File(if (seeds < 8) "build/film/first-quick.md" else "production/qa/first-timer.md").writeText(out.toString()); println(out.lines().take(45).joinToString("\n"))
    }
}
