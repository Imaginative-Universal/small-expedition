package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.Level

/** Every mountain there is, in its own frame (docs/architecture/full-game.md). */
object Levels {
    /** The eight expeditions, in order. */
    val all: List<Level> by lazy { Pages.all.map { it.level } }
    /** Expedition [id], 1 to 8. */
    fun of(id: Int): Level = all.first { it.id == id }
    /**
     * Free Climb's mountain for [seed] at [stage] (1 and up): always one that stands, not like the nine before it
     * in the row that were asked for here, and the same one to everybody who asks. It looks
     * at the rock's shape as well, so call it where the Massif is made, off the main thread. It takes no longer than [Patience] allows:
     * less when somebody waits, which is taken from the rank of the thread that asks (play/Trip.kt makes the next mountain with the lowest).
     * With [fork] it has a choice of two ways for a story, if one is found (design/small-stories.md, A): else it is one without.
     */
    @JvmOverloads fun free(seed: Int, stage: Int, fork: Boolean = false): Level = frees.of(seed, stage, fork)
    private val frees = Frees()
    /** Where the time each mountain took is told. As it stands it goes to the system's log under "System.out". */
    @Volatile var log: (String) -> Unit = { println(it) }
}
