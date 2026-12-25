package com.jamesashley.expedition.terrain

import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.Level
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.management.ManagementFactory

/**
 * What each step of the build leaves for the garbage collector, in MB, all on one thread so that nothing is missed; and a number for
 * each mesh that changes with any corner, normal, paint, band or shade of it: SIM_OUT=alloc bash tools/studio/simtest.sh terrain.Alloc
 */
class Alloc {
    private val bean = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
    private fun bytes() = bean.getThreadAllocatedBytes(Thread.currentThread().id)
    private fun print(m: RockMesh) = ((((m.pos.contentHashCode() * 31 + m.normal.contentHashCode()) * 31 + m.paint.contentHashCode()) * 31 + m.band.contentHashCode()) * 31 + m.shade.contentHashCode())

    @Test fun test_what_a_rock_leaves_for_the_collector() {
        val was = Skinner.THREADS; val clock = Massif.clock; Skinner.THREADS = 1
        try {
            val sums = LinkedHashMap<String, Double>(); val part = LinkedHashMap<String, Double>(); var worst = 0.0; var rocks = 0
            fun free(row: Int, stage: Int): Level { val a = bytes(); val l = Levels.free(row, stage); println("thinking up free $row/$stage: %.1f MB".format((bytes() - a) / 1e6)); return l }
            val all = Levels.all + listOf(1 to 1, 1 to 4, 1 to 6, 3 to 2, 3 to 9).map { (a, b) -> free(a, b) }
            // Warm first, so that classes and tables made once are not counted.
            Massif(all[0]); Massif.clock = { bytes() * 100 }
            for (l in all) {
                val a = bytes(); val m = Massif(l); val mb = (bytes() - a) / 1e6; worst = maxOf(worst, mb); rocks++; val log = m.log.toString()
                Regex("(blocks|inside|skin|thin|near|trim)[^;(]*? (\\d+) ms").findAll(log).forEach { sums.merge(it.groupValues[1], it.groupValues[2].toDouble() / 100, Double::plus) }
                Regex("([a-z]+) ([0-9.]+) ").findAll(log.substringAfter("(").substringBefore(")")).forEach { part.merge(it.groupValues[1], it.groupValues[2].toDouble() / 100, Double::plus) }
                val b = bytes(); val cloud = m.cloud; val c = bytes(); val wall = m.wall; val d = bytes()
                println("rock ${l.id}/${l.seed}: %.1f MB, cloud %.1f, wall %.1f; print ${print(m.mesh)} ${print(cloud)} ${print(wall)}".format(mb, (c - b) / 1e6, (d - c) / 1e6))
            }
            // With its helpers, as in the game: the number of all threads together, where the machine can tell.
            val total = runCatching { bean.javaClass.getMethod("getTotalThreadAllocatedBytes").also { it.isAccessible = true } }.getOrNull() ?: runCatching { com.sun.management.ThreadMXBean::class.java.getMethod("getTotalThreadAllocatedBytes") }.getOrNull()
            if (total != null) runCatching { Skinner.THREADS = 4; val a = total.invoke(bean) as Long; for (l in all) Massif(l); println("on 4 threads, all together: mean %.1f MB".format(((total.invoke(bean) as Long) - a) / 1e6 / all.size)) }.onFailure { println("no number for 4 threads: $it") }
            println("mean MB by step: " + sums.map { (k, v) -> "$k %.1f".format(v / rocks) }.joinToString() + "; in inside and skin: " + part.map { (k, v) -> "$k %.1f".format(v / rocks) }.joinToString())
            println("mean %.1f MB, most %.1f MB".format(sums.values.sum() / rocks, worst)); assertTrue("one rock leaves $worst MB", worst < MOST)
        } finally { Skinner.THREADS = was; Massif.clock = clock }
    }
    private companion object { /** MB. The rock after the one being climbed is built meanwhile: more than this and the collector costs frames. */ const val MOST = 30.0 }
}
