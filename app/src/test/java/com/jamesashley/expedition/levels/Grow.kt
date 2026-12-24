package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.Tuning

/** A tool, not a test: how Free Climb's mountains come out, stage by stage. Argument: seeds. */
fun main(a: Array<String>) {
    val n = a[0].toInt(); Free.page(-1, 9)
    for (stage in listOf(1, 3, 5, 8)) {
        var stood = 0; val tries = ArrayList<Int>(); val ledges = ArrayList<Int>(); val ropes = ArrayList<Int>(); val took = ArrayList<Float>(); val end = ArrayList<Float>(); val ideas = HashMap<String, Int>()
        for (i in 0 until n) {
            val t = System.nanoTime(); var k = 0; var p: Page? = null; while (k < Free.TRIES && p == null) p = Free.attempt(i, stage, k++); took += (System.nanoTime() - t) / 1e6f
            if (p == null) { stood++; continue }
            tries += k; ledges += p.level.ledges.size; ropes += p.level.legs.sumOf { it.way.size }; end += p.level.ledge(p.level.legs.last().goal).at.y; p.level.ideas.forEach { ideas.merge(it.name, 1, Int::plus) }
        }
        println("stage $stage: stand-ins $stood of $n; tries %.1f, ledges %.1f, hops %.1f, end at %.2f (%.2f), %.0f ms (longest %.0f); $ideas".format(tries.average(), ledges.average(), ropes.average(), end.average(), end.minOrNull() ?: 0f, took.average(), took.max()))
    }
}
