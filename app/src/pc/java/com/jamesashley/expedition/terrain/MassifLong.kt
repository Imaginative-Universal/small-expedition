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
class MassifLong : MassifChecks(all, long = true) {
    /** The rock depends on the level alone: every number of every mesh is the same, however many threads made it and whichever was first. */
    @Test fun test_same_rock_every_time_on_any_number_of_threads() {
        fun RockMesh.same(o: RockMesh) = pos.contentEquals(o.pos) && normal.contentEquals(o.normal) && paint.contentEquals(o.paint) && band.contentEquals(o.band) && shade.contentEquals(o.shade) && rock == o.rock
        fun all(l: Level): Map<String, RockMesh> { val m = Massif(l); return linkedMapOf("rock" to m.mesh, "cloud" to m.cloud, "wall" to m.wall) + TABLES.associate { (n, t) -> n to m.standing(t).mesh } }
        val was = Skinner.THREADS
        try {
            for (l in listOf(Levels.of(8), Levels.of(4), Levels.free(3, 2), Levels.free(3, 9))) {
                Skinner.THREADS = 1; val first = all(l)
                for (round in 1..3) for (n in intArrayOf(1, 2, 4)) { Skinner.THREADS = n; for ((k, q) in all(l)) assertTrue("level ${l.id} seed ${l.seed}, $k, $n threads, round $round: ${first[k]!!.count} facets and ${q.count}", first[k]!!.same(q)) }
            }
        } finally { Skinner.THREADS = was }
    }

    /** In a Free Climb no two of fifteen mountains in a row wear the same, and no two neighbours share a mark. */
    @Test fun test_free_climb_never_looks_the_same_twice_running() {
        val r = Guise.ROUND; assertEquals(15, r.map { "$it" }.toSet().size)
        for (i in r.indices) { val n = r[(i + 1) % r.size]; assertTrue("${r[i]} then $n", (listOfNotNull(r[i].a, r[i].b).toSet() intersect listOfNotNull(n.a, n.b).toSet()).isEmpty()) }
        val row = (1..10).map { "${Guise.of(Levels.free(5, it))}" }; assertEquals("$row", 10, row.toSet().size)
    }

    /** Every tooth of the ridge is whole to its tip, wherever the ledges and the skin's grid lie: they have been bitten off before. */
    @Test fun test_teeth_whole() {
        assertTrue("the ridge has teeth", all.sumOf { it.teeth.size } >= 5)
        each { m -> for (t in m.teeth) for (h in 3..12) { val p = t + P3(-0.0055f * h, -0.01f * h, 0f); assertTrue(m.name("tooth at ${t.x}, $h cm down: ${m.depth(p)}"), m.depth(p) < -0.002f) } }
    }

    /** At a wall the mountain grows out of it: closed, flush, nothing behind the wall, and each ledge and rope as free as elsewhere. */
    @Test fun test_wall_flush_closed_and_free() = each { m ->
        val q = m.wall; val back = (0 until q.count * 3).minOf { q.pos[it * 3 + 2] }; assertEquals(m.name("back"), -Shape.BACK, back, 0f); assertTrue(m.name("${q.count}"), q.count <= 12000)
        fun p(i: Int) = P3(q.pos[i * 3], q.pos[i * 3 + 1], q.pos[i * 3 + 2])
        fun open(from: Int, to: Int): Int { val e = HashMap<Pair<P3, P3>, Int>(); for (f in from until to) for (k in 0..2) { val a = p(f * 3 + k); val b = p(f * 3 + (k + 1) % 3); e.merge(a to b, 1, Int::plus); e.merge(b to a, -1, Int::plus) }; return e.values.count { it != 0 } }
        assertEquals(m.name("open edges of the rock at the wall"), 0, open(0, q.rock))
        // The slabs come last: twice five, each a stone of six corners and its snow of four.
        val slabs = 2 * 5 * ((4 * 2 + 12) + (2 * 2 + 8)); assertEquals(m.name("open edges of the slabs"), 0, open(q.count - slabs, q.count))
        var size = 0f; for (f in q.count - slabs until q.count) size += (p(f * 3) dot (p(f * 3 + 1).cross(p(f * 3 + 2)))) / 6f; assertTrue(m.name("slabs turned outward, $size"), size > 1e-4f)
        // What the rock reaches at the wall it reaches with a face, not with an edge in the air: only dimples of the chisel look back.
        for (f in 0 until q.rock) if (q.normal[f * 3 + 2] < -0.9f) { val a = List(3) { p(f * 3 + it) }; if (a.any { it.z < Massif.BEHIND && it.z != -Shape.BACK }) assertTrue(m.name("facet $f looks back"), (a[1] - a[0]).cross(a[2] - a[0]).len() / 2 < 3e-4f) }
        // Under the camp it runs back into the wall: the lower, the closer to it, and nothing spreads out flat at the foot.
        fun front(y: Float) = (0 until q.rock * 3).map(::p).filter { abs(it.y - y) < 0.02f }.maxOf { it.z }
        assertTrue(m.name("tapers: ${front(0.02f)} ${front(-0.10f)} ${front(-0.20f)}"), front(0.02f) > front(-0.10f) + 0.04f && front(-0.10f) > front(-0.20f) + 0.04f)
        val at = m.placed(Stand(P3.ZERO, 0f, Base.Wall), NoSurfaces)
        for (l in m.level.ledges) for (i in -2..2) for (j in -2..2) for (h in 0..6) { val s = Shelf(l, 0f, 0f, 0f).world(0.03f * i, 0.02f * j, 0.01f * h); val d = at.depth(s); if (h == 0) assertEquals(m.name("wall ${l.key}"), 0f, d, 0.001f) else assertTrue(m.name("wall ${l.key} $h cm up"), d > 0f) }
        for ((a, b) in ways(m.level)) if (hypot(b.at.x - a.at.x, b.at.z - a.at.z) >= 0.05f) { val c = m.level.rope(a.key, b.key); for (i in 3..97) { val s = c.at(i / 100f); assertEquals(m.name("wall ${a.key}-${b.key} at $i%"), m.depth(s).coerceAtMost(0.01f), at.depth(s).coerceAtMost(0.01f), 0.002f) } }
    }
    @Test fun test_same_seed_same_mesh() { val a = all[0].mesh; val b = Massif(all[0].level).mesh; assertArrayEquals(a.pos, b.pos, 0f); assertArrayEquals(a.paint, b.paint); assertArrayEquals(a.band, b.band) }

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
        for (v in Levels.all) { var ms = 99999L; var m = all[0]; repeat(3) { val t = own(); m = Massif(v); ms = minOf(ms, (own() - t) / 1000000) }; println("level ${v.id}: $ms ms, ${m.mesh.count} facets, cloud ${m.cloud.count}")
            assertTrue("$ms ms", ms < 1500); assertTrue("${m.mesh.count} facets", m.mesh.count <= 12000 && m.cloud.count <= 12000); assertTrue(m.mesh.pos.indices.filter { it % 3 == 1 }.all { m.mesh.pos[it] > -0.004f }) }
    }

    @Test fun test_spill_time() { for (m in all) for ((n, t) in TABLES) { var ms = 9999L; repeat(3) { val c = own(); repeat(4) { m.standing(t) }; ms = minOf(ms, (own() - c) / 4000000) }; println("spill ${m.level.id} $n: $ms ms"); assertTrue("$ms ms", ms < 150) } }

    /**
     * Nanoseconds the processor has spent on this thread: what the clock would show on a PC with nothing else to do, however busy it is.
     * The skin's helper threads are not counted: it is this thread's work, not the whole wait, and not a time for the headset.
     */
    private fun own() = java.lang.management.ManagementFactory.getThreadMXBean().currentThreadCpuTime

    private companion object { val all: List<Massif> by lazy { Levels.all.map { Massif(it) } } }
}
