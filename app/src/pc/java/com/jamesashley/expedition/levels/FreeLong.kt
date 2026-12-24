package com.jamesashley.expedition.levels

import org.junit.Assert.*
import org.junit.Test

/** The long version of FreeTest and RockTest, by name only: SIM_OUT=long bash tools/studio/simtest.sh levels.FreeLong */
class FreeLong {
    @Test fun twoThousandSeeds_allStand_quickly() { val r = Seeded.run(0 until 2000); println(r); assertTrue("${r.stood} stand-ins", r.stood <= 20); assertTrue("on average ${r.mean} ms", r.mean < 50) }

    @Test fun fortySeeds_standInTheirRock() {
        val bad = (0 until 40).toList().parallelStream().map { i -> val p = Free.page(i, 1 + i % 10); i to Rock(p).faults().filter { "rock" in it.text } }.toList().filter { it.second.isNotEmpty() }
        // One out of sight, or cut off by rock alone, is no dead end in play (full-game-rules.md, "No dead ends", 6); a rope of the way that cannot be tied is.
        bad.forEach { println("free ${it.first} stage ${1 + it.first % 10}: ${it.second}") }
        assertEquals(0, bad.count { b -> b.second.any { "hidden" !in it.text } })
    }
}
