package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.P3

/**
 * Free Climb's mountains as the game asks for them: thought up once, however many threads ask, and kept. With a limit in time the
 * same seed could else be one mountain to the thread that makes the rock and another to the one that hangs the ropes.
 */
internal class Frees(private val patience: Patience = Patience(), private val clock: () -> Long = System::nanoTime, private val quiet: () -> Boolean = { Thread.currentThread().priority < Thread.NORM_PRIORITY }) {
    private inner class Asked(val seed: Int, val stage: Int, val fork: Boolean) {
        /** Somebody waits for it. */
        @Volatile var wanted = false
        val level: Level by lazy {
            val from = clock(); fun seconds() = (clock() - from) / 1e9f
            val before = synchronized(asked) { (stage - Free.BACK until stage).mapNotNull { ways[seed to it] } }
            val t = Free.think(seed, stage, if (fork) Free.FORK_THROWS else patience.throws, before, fork) { patience.over(seconds(), wanted) }
            synchronized(asked) { ways[seed to stage] = way(t.page); while (ways.size > WAYS) ways.remove(ways.keys.first()) }
            Levels.log("free climb: row $seed mountain $stage thought up in %.0f ms, ${t.throws} throws${if (t.alike > 0) ", ${t.alike} too like one before" else ""}${if (t.proven) ", a proven one taken" else ""}${if (wanted) ", waited for" else ""}".format(seconds() * 1000)); t.page.level
        }
    }
    private val asked = LinkedHashMap<Triple<Int, Int, Boolean>, Asked>()
    /** The ways of the mountains made, for longer than the mountains: the next ones of the row must not be like them. */
    private val ways = LinkedHashMap<Pair<Int, Int>, List<P3>>()
    fun of(seed: Int, stage: Int, fork: Boolean = false): Level {
        val a = synchronized(asked) { val a = asked.getOrPut(Triple(seed, stage, fork)) { Asked(seed, stage, fork) }; if (asked.size > KEPT) asked.remove(asked.keys.first()); a }
        if (!quiet()) a.wanted = true
        return a.level
    }
    private companion object { /** More than the game has in hand at once (play/Trip.kt keeps four). */ const val KEPT = 8; const val WAYS = 2 * Free.BACK }
}
