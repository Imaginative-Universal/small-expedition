package com.jamesashley.expedition.terrain

import com.jamesashley.expedition.levels.Levels
import org.junit.Test

/** What each step of the build takes, by the clock or with CPU=1 by the processor's time of the calling thread (with ONE thread that is all of it), and a number that changes with any corner of the rock: SIM_OUT=times bash tools/studio/simtest.sh terrain.Times */
class Times {
    @Test fun times() {
        val seeds = System.getenv("FREE")?.split(" ")?.map { it.toInt() }.orEmpty()
        val levels = Levels.all + seeds.map { Levels.free(100 + it, 1 + it / 2) }
        if (System.getenv("CPU") != null) Massif.clock = { java.lang.management.ManagementFactory.getThreadMXBean().currentThreadCpuTime }
        // The first round is what a cold start sees, the last what warm code does.
        for (round in 1..(System.getenv("ROUNDS")?.toInt() ?: 4)) for (l in levels) {
            val a = System.nanoTime(); val m = Massif(l); val b = System.nanoTime()
            println("round $round ${l.id} ${m.mesh.pos.contentHashCode()} total ${(b - a) / 1000000} ms; ${m.log}")
        }
    }
}
