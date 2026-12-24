package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.Sky
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.terrain.RockMesh
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

/** The mountain's pieces, its skies, its rise and its coil, on the real levels. */
class PeakTest {
    private val rocks = Levels.all.map { it to Massif(it) }

    @Test fun pieces_everyLevel_holdEveryFacetOnce_andStayUnderTheUpload() {
        for ((l, r) in rocks) for (m in listOf(r.mesh, r.cloud)) {
            val all = Cutter.cut(m, l); val seen = IntArray(m.count); for (p in all) for (f in p.facets) seen[f]++
            assertTrue("${l.id}", seen.all { it == 1 }); assertTrue(all.all { it.facets.size in 1..Cutter.MOST })
            println("level ${l.id}: ${m.count} facets, ${all.size} pieces: ${all.groupBy { it.part }.map { (k, v) -> "$k ${v.size} (${v.sumOf { it.facets.size }})" }}")
        }
    }

    @Test fun ledges_everyLevel_haveTheirOwnPieceWithARimAsWideAsALedge() {
        for ((l, r) in rocks) {
            val all = Cutter.cut(r.mesh, l).filter { it.part == Part.Ledge }; assertEquals("${l.id}", l.ledges.map { it.key }, all.map { it.key })
            assertEquals(l.ledges.indices.toList(), all.map { it.order }.sorted())
            for (p in all) {
                val rim = Cutter.rim(r.mesh, p); val reach = (0 until rim.size / 2).maxOf { hypot(rim[it * 2], rim[it * 2 + 1]) }
                assertTrue("${l.id} ${p.key}: ${rim.size / 2} points, $reach", rim.size / 2 >= 8 && reach in 0.055f..(if (p.key == l.camp.key) 0.135f else 0.105f))
                // Nothing of another ledge or of the rock behind it comes along.
                for (f in p.facets) for (k in 0..2) assertTrue("${l.id} ${p.key}", abs(r.mesh.pos[f * 9 + k * 3 + 1] - p.pivot.y) < 0.03f)
            }
        }
    }

    @Test fun pines_everyLevel_areWholeTrees() {
        for ((l, r) in rocks) {
            val m = r.mesh; val of = Cutter.cut(m, l).filter { it.part == Part.Pines }.flatMap { it.facets.toList() }.toSet()
            for (f in 0 until m.count) if (m.paint[f].toInt() == RockMesh.PINE || m.paint[f].toInt() == RockMesh.WOOD) assertTrue("${l.id}", f in of)
            assertTrue(of.none { m.paint[it].toInt() == RockMesh.STONE })
        }
    }

    @Test fun tint_noonLightSnow_isPlainSnow_andNightIsDarker() {
        val o = (Paint.SNOW.ordinal * 4) * 3; assertEquals(Paint.SNOW.r, Tint().set(Sky.Noon).rgb[o], 1e-4f)
        val n = Tint().set(Sky.Night).rgb; val d = Tint().set(Sky.Noon).rgb; assertTrue(n.indices.all { n[it] <= d[it] + 1e-6f })
        val half = Tint().set(Sky.Noon, Sky.Night, 0.5f).rgb; assertEquals((n[o] + d[o]) / 2, half[o], 1e-4f)
    }

    @Test fun rise_everyPiece_startsAtNothingAndEndsWhole() {
        for ((l, r) in rocks) for (p in Cutter.cut(r.mesh, l)) { assertEquals(0f, Rise.of(p, 0.1f), 0f); assertEquals("${l.id} ${p.part} ${p.order}", 1f, Rise.of(p, Rise.LONG), 1e-4f); for (i in 0..60) assertTrue(Rise.of(p, i / 20f) <= 1.11f) }
        assertEquals(1f, Rise.tent(Rise.LONG), 1e-3f); assertEquals(1f, Rise.party(Rise.LONG), 0f)
    }

    @Test fun loops_meter_countDownAndTagTheLast() {
        assertEquals(-1, PeakView.loops(0f, 1f)); assertEquals(0, PeakView.loops(0.05f, 0.05f)); assertEquals(6 + 1, PeakView.loops(1f, 1f)); assertEquals(1, PeakView.loops(0.1f, 1f))
        var last = 9; for (i in 100 downTo 0) { val n = PeakView.loops(i / 100f, 1f); assertTrue(n <= last); last = n }
    }

    @Test fun scenery_everyLevel_drawsOnlyFiniteQuads() {
        var n = 0; val pen = Pen { p, c -> n++; assertTrue(p.all { it.isFinite() } && c.all { it.isFinite() && it >= 0f }) }
        for ((_, r) in rocks) { Scenery.card(pen, r.mesh, true); Scenery.slabs(pen, r.mesh, -200f, Tint().set(Sky.Dawn)) }
        Scenery.peg(pen); Scenery.cloud(pen, 180f, 1); Scenery.lightning(pen); Scenery.rays(pen); assertTrue(n > 500)
    }
}
