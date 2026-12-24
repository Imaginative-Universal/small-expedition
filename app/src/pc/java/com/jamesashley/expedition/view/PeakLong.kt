package com.jamesashley.expedition.view

import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.terrain.Massif

/** [PeakChecks] on all eight expeditions: bash app/src/pc/java/com/jamesashley/expedition/view/view.sh long */
class PeakLong : PeakChecks(all) {
    private companion object { val all: List<Pair<Level, Massif>> by lazy { Levels.all.map { it to Massif(it) } } }
}
