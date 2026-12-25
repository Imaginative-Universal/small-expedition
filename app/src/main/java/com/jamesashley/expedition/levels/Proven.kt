package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.Sky

/**
 * Mountains of Free Climb known to be good, for when none is found in time: checked in their finished rock and climbed to the top by
 * all six simulated players. Found by bots/Prove.kt in app/src/pc, which must run again when the maker, a ledge or the rock
 * changes: FreeTest says at once when one no longer stands, and `bots.ProveKt again` proves them all anew. One that does not stand is
 * passed over in the game, and the next of its list is taken.
 */
internal class Proven(val seed: Int, val stage: Int, val k: Int) {
    /** By day the sky changes nothing but the light: any will do. */
    fun page(sky: Sky): Page? = Free.attempt(seed, stage, k, sky)
    override fun toString() = "$seed/$stage/$k"
    companion object {
        private fun list(vararg n: Int) = n.toList().chunked(3) { Proven(it[0], it[1], it[2]) }
        /** By [Stage.step], as seed, stage and throw. */
        val DAY = listOf(
            list(4001, 1, 0,  4002, 1, 2,  4003, 1, 1,  4004, 1, 7,  4005, 1, 2),
            list(4002, 3, 25,  4003, 3, 2,  4004, 3, 7,  4006, 3, 20,  4007, 3, 2),
            list(4002, 5, 13,  4005, 5, 23,  4006, 5, 8,  4007, 5, 0,  4008, 5, 21),
            list(4004, 8, 4,  4018, 8, 19,  4025, 8, 1,  4027, 8, 13,  4030, 8, 26),
        )
        val NIGHT = listOf(
            list(4001, 1, 7,  4002, 1, 2,  4009, 1, 2),
            list(4003, 3, 15,  4005, 3, 23,  4007, 3, 9),
            list(4002, 5, 13,  4006, 5, 14,  4007, 5, 11),
            list(4034, 8, 3,  4040, 8, 26,  4031, 8, 4),
        )
        fun of(stage: Int, night: Boolean) = (if (night) NIGHT else DAY)[Stage.step(stage)]
    }
}
