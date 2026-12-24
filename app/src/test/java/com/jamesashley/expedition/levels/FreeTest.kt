package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.*
import org.junit.Assert.*
import org.junit.Test

/** Free Climb: every seed gives a mountain that stands, and the same one again. 2,000 seeds, and how long they take: FreeLong in app/src/pc. */
class FreeTest {
    @Test fun sixtySeeds_allStand_andFewNeedTheStandIn() { val r = Seeded.run(0 until 60); println(r); assertTrue("${r.stood} stand-ins", r.stood <= 2) }

    @Test fun everyIdea_comesUp_andTheStageKeepsItsCount() {
        val seen = HashSet<Idea>()
        for (i in 0 until 60) for (n in intArrayOf(1, 3, 6, 9)) { val v = Free.attempt(i, n, 0)?.level ?: continue; val s = Stage.of(n); seen += v.ideas; assertEquals(s.ideas, v.ideas.size); assertEquals(s.flags, v.legs.size); assertTrue(v.day > 30f) }
        assertEquals(Idea.entries.toSet(), seen)
    }

    @Test fun sameSeed_isTheSameMountain() {
        val a = Levels.free(77, 6); val b = Levels.free(77, 6)
        assertEquals(a.ledges.map { it.key to it.at }, b.ledges.map { it.key to it.at }); assertEquals(a.legs.map { it.coil }, b.legs.map { it.coil })
    }

    @Test fun standIns_stand() { for (i in 0 until 4) assertEquals("[]", Check().faults(Free.standIn(i)).toString()) }
}

/** Many seeds, a stage each, and what they cost. */
internal class Seeded(val n: Int, val stood: Int, val mean: Float, val longest: Float, val slow: Int, val tries: Map<Int, Float>) {
    override fun toString() = "free: stand-ins $stood of $n; mean %.1f ms, longest %.1f ms, over 50 ms: $slow; tries by stage $tries".format(mean, longest)
    companion object {
        fun run(seeds: IntRange): Seeded {
            val check = Check(); val tries = java.util.TreeMap<Int, ArrayList<Int>>(); var stood = 0; val took = ArrayList<Float>(); Free.page(-1, 9) // the first call loads classes
            for (i in seeds) {
                val stage = 1 + i % 10; val t = System.nanoTime(); var k = 0; var p: Page? = null; while (k < Free.TRIES && p == null) p = Free.attempt(i, stage, k++); took += (System.nanoTime() - t) / 1e6f
                if (p == null) { stood++; p = Free.page(i, stage) }
                assertEquals("seed $i stage $stage", "[]", check.faults(p).toString()); assertEquals(0, p.level.id); tries.getOrPut(stage) { ArrayList() } += k
            }
            return Seeded(took.size, stood, took.average().toFloat(), took.max(), took.count { it > 50 }, tries.mapValues { it.value.average().toFloat() })
        }
    }
}
