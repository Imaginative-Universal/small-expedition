package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.Sky

/** How often the maker finds a mountain with a fork (design/small-stories.md, E 1): [args] stage, first seed, how many. Only rows whose sky at that stage is not night: a story waits for the day. */
fun main(args: Array<String>) {
    val stage = args[0].toInt(); val from = args[1].toInt(); val many = args[2].toInt(); val check = Check()
    var day = 0; var found = 0; var soon = 0; var bad = 0; val throws = ArrayList<Int>(); val took = ArrayList<Float>(); val legs = java.util.TreeMap<Int, Int>(); var seed = from
    while (day < many) {
        val s = seed++; if (Skies.of(s, stage) == Sky.Night) continue; day++
        val t = System.nanoTime(); val r = Free.think(s, stage, Free.FORK_THROWS, fork = true) { false }; val ms = (System.nanoTime() - t) / 1e6f; took += ms
        if (r.proven) continue
        found++; throws += r.throws; if (r.throws <= 30) soon++
        val f = check.faults(r.page); if (f.isNotEmpty()) { bad++; println("stage $stage seed $s: $f") }
        legs.merge(r.page.level.legs.indexOfFirst { it.fork != null }, 1, Int::plus)
    }
    throws.sort(); took.sort()
    println("FORKS stage $stage: $found of $day by day (%.0f%%), $soon within 30 throws, the middle one after ${throws.getOrNull(throws.size / 2)} throws; %.0f ms in the middle, %.0f at nine of ten, %.0f at worst; fork in leg $legs (from 0); $bad fail the checks".format(100f * found / day, took[took.size / 2], took[took.size * 9 / 10], took.last()))
}
