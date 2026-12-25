package com.jamesashley.expedition.bots

import com.jamesashley.expedition.film.Skill
import com.jamesashley.expedition.levels.*
import com.jamesashley.expedition.sim.Sky
import com.jamesashley.expedition.terrain.Guise
import com.jamesashley.expedition.terrain.Massif

/**
 * A tool, not a test: finds the mountains of levels/Proven.kt and prints them as they are written there. Each passes [Check], stands in
 * its finished rock with nothing hidden under every sky it may get, is won with everybody by the six simulated players without more
 * than ten empty seconds, and is like no other of them, day or night. Arguments: how many by day, how many by night.
 */
fun main(a: Array<String>) {
    val known = ArrayList<Page>()
    val ways = Skill.values().flatMap { s -> listOf(false, true).map { s to it } }
    for (night in listOf(false, true)) for (stage in listOf(1, 3, 5, 8)) {
        val want = a[if (night) 1 else 0].toInt(); val got = ArrayList<Triple<Int, Int, Int>>(); val marks = HashSet<String>(); var seed = 4000
        val skies = if (night) listOf(Sky.Night) else Sky.entries.filter { it != Sky.Night }
        while (got.size < want) {
            seed++; var k = 0; var p: Page? = null; while (p == null && k < EARLY) p = Free.attempt(seed, stage, k++, skies[0]); if (p == null) continue
            val mark = "${Guise.of(p.level)}"; if (mark in marks || known.any { apart(way(it), way(p)) < LIKE }) continue
            val all = skies.map { Free.attempt(seed, stage, k - 1, it) }; if (all.any { q -> q == null || Check().faults(q).isNotEmpty() || Rock(q).faults().isNotEmpty() }) continue
            val rock = Massif(p.level); val runs = ways.map { (s, g) -> climb(p, rock, s, g, p.level.seed) }
            if (runs.any { !it.done || it.missing.isNotEmpty() || (it.waits.blind?.long ?: 0f) > 10f }) { println("   $seed/$stage/${k - 1}: ${runs.count { it.done }} of ${runs.size} won, refused"); continue }
            got += Triple(seed, stage, k - 1); known += p; marks += mark; println("   $seed/$stage/${k - 1} $mark ${p.level.ideas}: ${runs.map { Math.round(it.seconds) }} s")
        }
        println("${if (night) "NIGHT" else "DAY"} list(${got.joinToString(",  ") { "${it.first}, ${it.second}, ${it.third}" }}),")
    }
}
/** Throws in which nothing is left out yet; and how unlike two of them must be, metres a ledge. */
private const val EARLY = 30; private const val LIKE = 0.05f
