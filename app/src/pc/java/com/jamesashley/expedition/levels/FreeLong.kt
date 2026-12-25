package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.Sky
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/** The long version of FreeTest and RockTest, by name only: SIM_OUT=long bash tools/studio/simtest.sh levels.FreeLong. SEEDS="400" for fewer. */
class FreeLong {
    private val many = (System.getenv("SEEDS") ?: "2000").toInt()
    /** On two threads: other work shares the PC. */
    private fun <T, R> List<T>.onTwo(f: (T) -> R): List<R> { val pool = Executors.newFixedThreadPool(2); try { return map { t -> pool.submit(Callable { f(t) }) }.map { it.get() } } finally { pool.shutdown() } }

    @Test fun twoThousandSeeds_allStand_noneByAStandIn() {
        val r = (0 until 2).toList().onTwo { half -> Seeded.run(half * many / 2 until (half + 1) * many / 2) }; r.forEach { println(it) }
        assertEquals("stand-ins", 0, r.sumOf { it.stood })
    }

    /** One player's row: the same seed, stage after stage, as the game gives it. How far the ledges of two mountains are from each other: [apart]. */
    @Test fun rowsOfTen_noTwoMountainsAlike() {
        val again = java.util.concurrent.atomic.AtomicInteger(); val proven = java.util.concurrent.atomic.AtomicInteger()
        val least = (0 until many / 20).toList().onTwo { row -> val r = Free.row(row, 10); again.addAndGet(r.sumOf { it.alike }); proven.addAndGet(r.count { it.proven }); val w = r.map { way(it.page) }; w.indices.flatMap { i -> (0 until i).map { j -> apart(w[i], w[j]) } }.min() }
        println("rows of ten: ${least.size}; the two most alike are %.0f mm apart ledge by ledge, in the middle row %.0f mm; $again throws refused as too alike, $proven proven ones taken".format(least.min() * 1000, least.sorted()[least.size / 2] * 1000))
        assertTrue("two alike: ${least.min()}", least.min() > ALIKE)
    }

    @Test fun everyProven_standsInItsRock_underEverySkyItMayGet() {
        val bad = (Proven.DAY.flatten().flatMap { p -> (Sky.entries - Sky.Night).map { p to it } } + Proven.NIGHT.flatten().map { it to Sky.Night }).onTwo { (p, sky) -> "$p $sky" to (p.page(sky)?.let { Rock(it).faults().map { f -> f.text } } ?: listOf("does not stand")) }.filter { it.second.isNotEmpty() }
        assertEquals("[]", bad.toString())
    }
    /** The finished rock cuts no rope of a way and hides neither rope nor climber, in 40 rows of ten: the maker refuses such a mountain. */
    @Test fun fourHundredSeeds_standInTheirRock() {
        val n = minOf(400, many); val bad = (0 until n / 10).toList().onTwo { row -> Free.row(row, 10).mapIndexed { i, t -> "row $row stage ${1 + i}" to Rock(t.page).faults().filter { "rock" in it.text } } }.flatten().filter { it.second.isNotEmpty() }
        bad.forEach { println("${it.first}: ${it.second}") }
        assertEquals("of $n", 0, bad.size)
    }
    /** Closer than this two ways count as the same, metres. The closest pairs of 100 rows (34 and 39 mm) were looked at: other ideas, sky and landmark, no likeness. */
    private companion object { const val ALIKE = 0.03f }
}
