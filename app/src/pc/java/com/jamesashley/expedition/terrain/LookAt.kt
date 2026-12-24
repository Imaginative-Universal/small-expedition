package com.jamesashley.expedition.terrain

import com.jamesashley.expedition.levels.Levels
import org.junit.Test

/** Not a check: draws the mountains to shots/terrain/. PIC="1 5" picks levels, VIEWS="front left side cloud" views. */
class LookAt {
    @Test fun pictures() {
        val ids = (System.getenv("PIC") ?: "1").split(" ").map { it.toInt() }; val views = (System.getenv("VIEWS") ?: "front left side").split(" ")
        for (v in Levels.all + (1..3).map { Levels.free(it * 7, it * 2) }) if (v.id in ids) {
            Massif(v); val t = System.nanoTime(); val m = Massif(v); println("${v.name}: ${(System.nanoTime() - t) / 1000000} ms, ${m.mesh.count} facets, mended ${m.mended}, dropped ${m.dropped}; ${m.log}")
            for (w in views) when (w) { "front" -> Draw.front(m, "${v.id}-front"); "ropes" -> Draw.front(m, "${v.id}-ropes", ropes = true); "left" -> Draw.left(m, "${v.id}-left"); "side" -> Draw.side(m, "${v.id}-side"); "cloud" -> Draw.front(m, "${v.id}-cloud", cloud = true)
                "close" -> Draw.view(m, "${v.id}-close", com.jamesashley.expedition.sim.P3(0f, 0.45f, 0.62f), com.jamesashley.expedition.sim.P3(0f, 0.30f, 0f), fov = 44f) }
        }
    }
}
