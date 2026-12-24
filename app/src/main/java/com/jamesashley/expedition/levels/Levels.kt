package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.Level

/** Every mountain there is, in its own frame (docs/architecture/full-game.md). */
object Levels {
    /** The eight expeditions, in order. */
    val all: List<Level> by lazy { Pages.all.map { it.level } }
    /** Expedition [id], 1 to 8. */
    fun of(id: Int): Level = all.first { it.id == id }
    /**
     * Free Climb's mountain for [seed] at [stage] (1 and up): always the same one, always one that stands. Some milliseconds, seldom
     * tens: it looks at the rock's shape as well, so call it where the Massif is made, off the main thread. */
    fun free(seed: Int, stage: Int): Level = Free.page(seed, stage).level
}
