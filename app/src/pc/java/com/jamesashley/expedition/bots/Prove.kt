package com.jamesashley.expedition.bots

import com.jamesashley.expedition.film.Skill
import com.jamesashley.expedition.levels.*
import com.jamesashley.expedition.sim.Sky
import com.jamesashley.expedition.terrain.Guise
import com.jamesashley.expedition.terrain.Massif

/**
 * A tool, not a test: finds the mountains of levels/Proven.kt and prints them as they are written there. Each passes [Check], stands in
 * its finished rock with nothing hidden under every sky it may get, is won with everybody by the six simulated players without more
 * than ten empty seconds, and is like no other of them, day or night. Those in the list that still pass stay; the others are named with
 * the reason and replaced. Arguments: how many by day, how many by night; or "again": only proves those in the list.
 */
fun main(a: Array<String>) {
    val again = a[0] == "again"; val known = ArrayList<Page>()
    for (night in listOf(false, true)) for (stage in listOf(1, 3, 5, 8)) {
        val old = Proven.of(stage, night); val want = if (again) old.size else a[if (night) 1 else 0].toInt(); val got = ArrayList<Proven>(); val marks = HashSet<String>()
        fun prove(p: Proven): Boolean { val (why, page) = tried(p, night, known); println("   ${if (night) "night" else "day"} $p: $why"); if (page == null) return false; val mark = "${Guise.of(page.level)}"; if (!marks.add(mark) && p !in old) { println("      a second $mark"); return false }; got += p; known += page; return true }
        for (p in old.take(want)) prove(p)
        var seed = 4000
        while (!again && got.size < want) {
            seed++; if (got.any { it.seed == seed }) continue
            val k = (0 until EARLY).firstOrNull { Free.attempt(seed, stage, it, skies(night)[0]) != null } ?: continue; val p = Proven(seed, stage, k); if (old.none { "$it" == "$p" }) prove(p)
        }
        println("${if (night) "NIGHT" else "DAY"} list(${got.joinToString(",  ") { "${it.seed}, ${it.stage}, ${it.k}" }}),")
    }
    println("PROVE: ${known.size} stand")
}
private fun skies(night: Boolean) = if (night) listOf(Sky.Night) else Sky.entries - Sky.Night
/** What is wrong with it and no page, or how long the six took and its page. */
private fun tried(p: Proven, night: Boolean, known: List<Page>): Pair<String, Page?> {
    val all = skies(night).map { it to p.page(it) }; all.firstOrNull { it.second == null }?.let { return "the maker refuses it under ${it.first}" to null }
    val pages = all.map { it.second!! }; val page = pages[0]
    for (q in pages) (Check().faults(q) + Rock(q).faults()).firstOrNull()?.let { return "${q.level.sky}: ${it.text}" to null }
    known.minOfOrNull { apart(way(it), way(page)) }?.let { if (it < LIKE) return "%.0f mm from another".format(it * 1000) to null }
    val rock = Massif(page.level); val runs = Skill.entries.flatMap { s -> listOf(false, true).map { climb(page, rock, s, it, page.level.seed) } }
    val times = "${runs.map { Math.round(it.seconds) }} s"
    if (runs.any { !it.done || it.missing.isNotEmpty() || (it.waits.blind?.long ?: 0f) > 10f }) return "${runs.count { it.done }} of ${runs.size} won, longest wait %.1f s; $times".format(runs.maxOf { it.waits.blind?.long ?: 0f }) to null
    return "all six won; $times ${Guise.of(page.level)} ${page.level.ideas}" to page
}
/** Throws in which nothing is left out yet; and how unlike two of them must be, metres a ledge. */
private const val EARLY = 30; private const val LIKE = 0.05f
