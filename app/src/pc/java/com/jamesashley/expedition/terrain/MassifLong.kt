package com.jamesashley.expedition.terrain

import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.*
import org.junit.Assert.*
import org.junit.Test
import java.util.Random
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

/** [MassifChecks] on all eight expeditions, the random ones, the threads and the times: SIM_OUT=long bash tools/studio/simtest.sh terrain.MassifLong */
class MassifLong : MassifChecks(all) {
    /** However many threads shape the rock, it is the same rock to the last bit. */
    @Test fun test_threads_change_nothing() { for (v in Levels.all) for (hung in listOf(false, true)) {
        fun skin(n: Int): Skin { val k = Skinner(Shape(v, emptySet(), hung), n); k.hanging(); if (hung) k.root(Massif.BEHIND); return k.skin() }
        val a = skin(1); val b = skin(4); assertArrayEquals("${v.id}", a.t, b.t); assertArrayEquals("${v.id}", a.v, b.v, 0f)
    } }

    /** Every level's shape can be made at all, and those of Free Climb. */
    @Test fun test_every_shape_builds() { for (v in Levels.all + (1..20).map { Levels.free(it * 7, 1 + it % 10) }) assertEquals(v.ledges.size, Shape(v).shelves.size) }

    /** The endless mountains keep the same promises where it matters most. */
    @Test fun test_free_climbs_hold() {
        for (n in 1..40) { val m = Massif(Levels.free(n * 13, 1 + n % 9)); for (l in m.level.ledges) { assertEquals("free $n ${l.key}", 0f, m.depth(l.at), 0.001f); assertTrue("free $n ${l.key} hangs: ${m.depth(l.at - P3(0f, 0.025f, 0f))}", m.depth(l.at - P3(0f, 0.025f, 0f)) < -0.005f)
            for (h in 1..6) assertTrue("free $n ${l.key}", m.depth(l.at + P3(0f, 0.01f * h, 0f)) > 0f) }; assertTrue(m.mesh.count < 12000) }
    }

    @Test fun test_limits_facets_size_time() {
        for (v in Levels.all) { var ms = 99999L; var m = all[0]; repeat(3) { val t = System.nanoTime(); m = Massif(v); ms = minOf(ms, (System.nanoTime() - t) / 1000000) }; println("level ${v.id}: $ms ms, ${m.mesh.count} facets, cloud ${m.cloud.count}")
            assertTrue("$ms ms", ms < 1500); assertTrue("${m.mesh.count} facets", m.mesh.count <= 12000 && m.cloud.count <= 12000); assertTrue(m.mesh.pos.indices.filter { it % 3 == 1 }.all { m.mesh.pos[it] > -0.004f }) }
    }

    @Test fun test_spill_time() { for (m in all) for ((n, t) in TABLES) { var ms = 9999L; repeat(5) { val c = System.nanoTime(); m.standing(t); ms = minOf(ms, (System.nanoTime() - c) / 1000000) }; println("spill ${m.level.id} $n: $ms ms"); assertTrue("$ms ms", ms < 150) } }

    private companion object { val all: List<Massif> by lazy { Levels.all.map { Massif(it) } } }
}
