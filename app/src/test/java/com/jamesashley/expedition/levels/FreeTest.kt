package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.*
import org.junit.Assert.*
import org.junit.Test

/** Free Climb: every seed gives a mountain that stands, and the same one again. 2,000 seeds, and how long they take: FreeLong in app/src/pc. */
class FreeTest {
    @Test fun sixtySeeds_allStand_andFewNeedTheStandIn() { val r = Seeded.run(0 until 60); println(r); assertTrue("${r.stood} stand-ins", r.stood <= 2) }

    @Test fun everyIdea_comesUp_andTheStageKeepsItsCount() {
        val seen = HashSet<Idea>()
        for (i in 0 until 60) for (n in intArrayOf(1, 3, 6, 9)) { val v = Free.attempt(i, n, 0)?.level ?: continue; val s = Stage.of(n); assertEquals(s.ideas, v.ideas.size); assertEquals(s.flags, v.legs.size); assertTrue(v.day > 30f) }
        // Finished mountains, not first throws: some ideas need more of those than others.
        for (i in 0 until 60) { seen += Free.page(i, 1).level.ideas; if (seen.size == Idea.entries.size) break }
        assertEquals(Idea.entries.toSet(), seen)
    }

    @Test fun aRow_hasANightEarly_thenOneInFour_andNoSkyTwiceRunning() {
        var nights = 0; var later = 0
        for (row in 0 until 300) {
            val s = (1..43).map { Skies.of(row, it) }
            assertEquals("row $row", 1, s.take(Skies.FIRST).count { it == Sky.Night }); assertTrue("row $row: $s", s.zipWithNext().none { it.first == it.second }); assertFalse(Sky.Storm in s.take(Skies.STORM - 1))
            nights += s.drop(Skies.FIRST).count { it == Sky.Night }; later += s.size - Skies.FIRST
        }
        assertEquals(.25f, nights / later.toFloat(), .01f)
    }
    @Test fun night_isClimbedByLantern_andDayWithout() {
        for (row in 0 until 6) for (n in 1..8) { val v = Free.page(row, n).level; assertEquals(Skies.of(row, n), v.sky); assertEquals("row $row stage $n", v.sky == Sky.Night, Idea.Night in v.ideas) }
        for (i in 0 until 8) for (sky in Sky.entries) assertEquals("[]", Check().faults(Free.standIn(i, sky)).toString())
    }
    @Test fun sameSeed_isTheSameMountain() {
        val a = Levels.free(77, 6); val b = Levels.free(77, 6)
        assertEquals(a.ledges.map { it.key to it.at }, b.ledges.map { it.key to it.at }); assertEquals(a.legs.map { it.coil }, b.legs.map { it.coil })
    }

    /** What is taken when the throws or the time run out has passed every check, under the sky of its place in the row. */
    @Test fun outOfThrowsOrTime_aProvenMountainIsTaken() {
        var asked = 0
        val t = Free.think(3, 9) { asked++; true }; if (!t.proven) assertEquals(1, t.throws) else assertEquals(1, asked)
        for (stage in 1..12) for (row in 0 until 4) { val q = Free.think(row, stage, 0) { false }; assertTrue(q.proven); assertEquals(0, q.throws); assertEquals(Skies.of(row, stage), q.page.level.sky); assertEquals("[]", Check().faults(q.page).toString()); assertEquals(Stage.of(stage).flags, q.page.level.legs.size) }
    }
    /** A mountain that has just been climbed does not come again: the maker throws on, and a proven one is chosen by the same rule. */
    @Test fun tooLikeOneOfTheRow_isRefused() {
        for ((row, stage) in listOf(3 to 2, 5 to 6)) {
            val a = Free.think(row, stage) { false }; val b = Free.think(row, stage, before = listOf(way(a.page))) { false }
            assertTrue("${b.alike} ${b.throws}", b.alike >= 1 && b.throws > a.throws); assertTrue(apart(way(a.page), way(b.page)) >= Free.UNLIKE); assertEquals("[]", Check().faults(b.page).toString())
            val c = Free.proven(row, stage); val d = Free.proven(row, stage, listOf(way(c))); assertTrue(apart(way(c), way(d)) >= Free.UNLIKE)
        }
        val w = Free.row(2, 10).map { way(it.page) }; for (i in w.indices) for (j in 0 until i) assertTrue("${i + 1} and ${j + 1}", apart(w[i], w[j]) >= Free.UNLIKE)
    }
    /** The game asks one by one and hands over nothing: [Frees] remembers the row. */
    @Test fun theGamesRow_isTheRowOfTheTests() { val f = Frees(Patience(waited = 1000f)); assertEquals(Free.row(2, 10).map { way(it.page) }, (1..10).map { n -> val v = f.of(2, n); listOf(v.camp.at) + v.legs.flatMap { it.way }.map { v.ledge(it).at } }) }
    @Test fun everyProven_standsByItself_andNoTwoAreAlike() {
        for (night in listOf(false, true)) for (stage in listOf(1, 3, 5, 8)) {
            val of = Proven.of(stage, night); assertTrue("$stage $night", of.size >= 3)
            for (p in of) for (sky in if (night) listOf(Sky.Night) else Sky.entries - Sky.Night) assertNotNull("$p $sky", p.page(sky))
        }
        val w = Proven.DAY.flatten().map { "$it" to way(it.page(Sky.Noon)!!) } + Proven.NIGHT.flatten().map { "$it" to way(it.page(Sky.Night)!!) }
        for (i in w.indices) for (j in 0 until i) assertTrue("${w[i].first} and ${w[j].first}", apart(w[i].second, w[j].second) >= Free.UNLIKE)
    }
    @Test fun timeRunsOut_soonerForWhoeverWaits() {
        val p = Patience(); assertFalse(p.over(p.waited - .1f, true)); assertTrue(p.over(p.waited, true)); assertFalse(p.over(p.waited, false)); assertTrue(p.over(p.ahead, false))
        // Two seconds go by whenever the clock is read: found on the first throws or not at all.
        fun taken(quiet: Boolean): String { var now = 0L; val said = ArrayList<String>(); val was = Levels.log; Levels.log = { said += it }; try { Frees(p, { now += 2_000_000_000L; now }, { quiet }).of(186, 7) } finally { Levels.log = was }; return said.single() }
        val waited = taken(false); val ahead = taken(true); assertTrue(waited, "a proven one" in waited && "waited for" in waited); assertTrue(ahead, "a proven one" in ahead && "waited for" !in ahead)
        fun throws(s: String) = Regex("(\\d+) throws").find(s)!!.groupValues[1].toInt()
        assertTrue("$waited; $ahead", throws(waited) < throws(ahead))
    }
    @Test fun everybodyWhoAsks_getsTheSameMountain() {
        var made = 0; val f = Frees(clock = { synchronized(this) { made++ }; System.nanoTime() }); val pool = java.util.concurrent.Executors.newFixedThreadPool(2)
        try { val got = List(4) { pool.submit(java.util.concurrent.Callable { f.of(12, 6) }) }.map { it.get() }; assertTrue(got.all { it === got[0] }); val n = made; f.of(12, 6); assertEquals(n, made) } finally { pool.shutdown() }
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
