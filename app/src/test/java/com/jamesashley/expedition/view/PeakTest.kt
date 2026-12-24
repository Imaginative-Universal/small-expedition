package com.jamesashley.expedition.view

import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.terrain.Massif

/** The quick version: only expedition 8, which has ice, a haul, a storm and a night. Its rock is made once for all checks. */
class PeakTest : PeakChecks(one) {
    private companion object { val one: List<Pair<Level, Massif>> by lazy { listOf(Levels.all.last().let { it to Massif(it) }) } }
}
