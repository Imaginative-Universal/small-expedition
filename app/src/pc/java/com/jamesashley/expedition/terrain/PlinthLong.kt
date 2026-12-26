package com.jamesashley.expedition.terrain

import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.P3
import org.junit.Test

/** The checks of [Plinth] under all nine mountains, and its pictures: a cabinet 0.52 m high, the foot 0.43 m over it. */
class PlinthLong : PlinthChecks(nine) {
    companion object { val nine: List<Massif> by lazy { (Levels.all + Levels.free(7, 6)).map { Massif(it) } } }
    @Test fun pictures() {
        val ids = (System.getenv("PIC") ?: "1 3 5 8").split(" ").map { it.toInt() }; val d = (System.getenv("DROP") ?: "0.43").toFloat(); val c = java.lang.management.ManagementFactory.getThreadMXBean()
        for ((name, t) in listOf("large" to Plinth.top(1.95f, 1.24f), "middle" to Plinth.top(0.90f, 0.50f), "small" to Plinth.top(0.40f, 0.35f))) {
            for (m in nine) { val b = c.currentThreadCpuTime; val q = Plinth.under(m, d, t)!!; println("$name, base of ${m.level.id}: ${q.count} facets, ${q.count * 3 * 40 / 1000} KB, ${(c.currentThreadCpuTime - b) / 1000000} ms"); val b2 = c.currentThreadCpuTime; val r = Plinth.rim(m, d, t); val b3 = c.currentThreadCpuTime; val s = m.standing(r).mesh; println("   mountain ${m.mesh.count} -> ${s.count} facets; rim ${(b3 - b2) / 1000000} ms, snow ${(c.currentThreadCpuTime - b3) / 1000000} ms") }
            for (id in ids) { val m = nine.first { it.level.id == id }
                // A standing eye, 1.60 m over the floor and 0.85 m from the mountain; and the chair, 1.15 m high, 4 m away.
                val floor = -d - 0.52f; Draw.lifted(m, d, t, floor, "base-$name-$id-near", P3(0f, floor + 1.60f, 0.85f), P3(0f, -0.02f, 0f), 80f); Draw.lifted(m, d, t, floor, "base-$name-$id-far", P3(0.9f, floor + 1.15f, 3.9f), P3(0f, -0.10f, 0f), 27f) } }
    }
}
