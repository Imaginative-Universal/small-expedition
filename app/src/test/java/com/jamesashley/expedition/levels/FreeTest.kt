package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.*
import org.junit.Assert.*
import org.junit.Test

/** Free Climb: every seed gives a mountain that stands, quickly, and the same one again. */
class FreeTest {
    private val stages = 1..10

    @Test fun twoThousandSeeds_allStand_andFewNeedTheStandIn() {
        val check = Check(); val tries = HashMap<Int, IntArray>(); var stood = 0; var long = 0L; var slow = 0; var spent = 0L
        Free.page(-1, 9) // the first call loads classes
        for (i in 0 until 2000) {
            val stage = stages.first + i % stages.count(); val t = System.nanoTime(); val p = Free.page(i, stage); val took = System.nanoTime() - t; spent += took; if (took > long) long = took; if (took > 50_000_000) slow++
            assertEquals("seed $i stage $stage", "[]", check.faults(p).toString()); assertEquals(0, p.level.id)
            val n = (0 until Free.TRIES).firstOrNull { Free.attempt(i, stage, it) != null } ?: Free.TRIES
            if (n == Free.TRIES) stood++; tries.getOrPut(stage) { IntArray(3) }.let { it[0] += n; it[1] = maxOf(it[1], n); it[2]++ }
        }
        println("free: stand-ins $stood of 2000; mean ${spent / 2000 / 1000} us, longest ${long / 1000} us, over 50 ms: $slow")
        for ((s, a) in tries.toSortedMap()) println("  stage $s: tries mean ${a[0] / a[2].toFloat()}, most ${a[1]}")
        assertTrue("$stood stand-ins", stood <= 20)
        assertTrue("on average ${spent / 2000 / 1000} us", spent / 2000 < 20_000_000 && slow <= 20)
    }

    @Test fun everyIdea_comesUp_andTheStageKeepsItsCount() {
        val seen = HashSet<Idea>()
        for (i in 0 until 300) for (n in intArrayOf(1, 3, 6, 9)) { val v = Free.attempt(i, n, 0)?.level ?: continue; val s = Stage.of(n); seen += v.ideas; assertEquals(s.ideas, v.ideas.size); assertEquals(s.flags, v.legs.size); assertTrue(v.day > 30f) }
        assertEquals(Idea.entries.toSet(), seen)
    }

    @Test fun sameSeed_isTheSameMountain() {
        val a = Levels.free(77, 6); val b = Levels.free(77, 6)
        assertEquals(a.ledges.map { it.key to it.at }, b.ledges.map { it.key to it.at }); assertEquals(a.legs.map { it.coil }, b.legs.map { it.coil })
    }

    @Test fun standIns_stand() { for (i in 0 until 4) assertEquals("[]", Check().faults(Free.standIn(i)).toString()) }
}
