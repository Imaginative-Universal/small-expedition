package com.jamesashley.expedition.view

import com.jamesashley.expedition.figure.Paints
import com.jamesashley.expedition.figure.Rig
import com.jamesashley.expedition.figure.Sxm
import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.sim.Ground
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.Sky
import com.jamesashley.expedition.sim.rope
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.terrain.RockMesh
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.hypot

/** The mountain's pieces, its skies, its rise and its coil, on the [rocks] given: [PeakTest] takes one, PeakLong (app/src/pc) all. */
abstract class PeakChecks(private val rocks: List<Pair<Level, Massif>>) {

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
        val a = FloatArray(5)
        for ((l, r) in rocks) for (p in Cutter.cut(r.mesh, l)) {
            assertEquals(0f, Rise.of(p, 0.1f), 0f); for (i in 0..60) assertTrue(Rise.of(p, i / 20f) <= 1.11f)
            Rise.at(p, Rise.LONG, a); val whole = floatArrayOf(p.pivot.x, p.pivot.y, p.pivot.z, 1f, 1f)
            for (k in 0..4) assertEquals("${l.id} ${p.part} ${p.order} $k", whole[k], a[k], 1e-4f)
        }
        assertEquals(1f, Rise.party(Rise.LONG), 0f)
    }

    /** No gaps while it rises: the parts of the rock share their width and place, and those above begin where the foot ends. */
    @Test fun rise_partsOfTheRock_neverPartBesideOrOverTheFoot() {
        val a = FloatArray(5); val all = Cutter.cut(rocks[0].second.mesh, rocks[0].first).filter { it.part <= Part.Main }
        for (i in 0..60) {
            val t = i / 20f; val foot = all.first { it.part == Part.Foot }; Rise.at(foot, t, a); val wide = a[3]; val top = Cutter.FOOT * a[4]
            for (p in all) { Rise.at(p, t, a); assertEquals(0f, a[0], 0f); assertEquals(0f, a[2], 0f); assertEquals(wide, a[3], 0f); if (p.part != Part.Foot) assertEquals("${p.part} $t", top, a[1], 1e-6f) }
        }
    }

    /** The rope as it is seen ends at the lip that is drawn, on both ledges of every rope of the planned way. */
    @Test fun ropes_everyPlannedWay_endAtTheDrawnLip() {
        var near = 9f; var far = -9f; var dip = 0f; var where = ""; var ends = 0; var under = 0
        for ((l, r) in rocks) {
            val rims = Cutter.cut(r.mesh, l).filter { it.part == Part.Ledge }.associate { it.key to Cutter.rim(r.mesh, it) }
            for (leg in l.legs) for ((a, b) in leg.way.zipWithNext()) {
                val rope = l.rope(a, b); val v = FloatArray(3)
                for ((key, t) in listOf(a to 0f, b to 1f)) {
                    rope.point(t, v, 0); val c = l.ledge(key).at; val x = v[0] - c.x; val z = v[2] - c.z; val d = hypot(x, z); val rim = rims.getValue(key); val n = rim.size / 2; var edge = 0f
                    for (i in 0 until n) { val j = (i + 1) % n; val px = rim[i * 2]; val pz = rim[i * 2 + 1]; val ex = rim[j * 2] - px; val ez = rim[j * 2 + 1] - pz; val q = x * ez - z * ex; if (q == 0f) continue
                        val s = (px * ez - pz * ex) / q; val u = (px * z - pz * x) / q; if (s > 0f && u in 0f..1f) edge = maxOf(edge, s * d) }
                    val over = d - edge; near = minOf(near, over); far = maxOf(far, over)
                    assertTrue("level ${l.id} $a-$b at $key: $over", over in -0.035f..0.012f)
                    // Does it cut through the snow on its way out?
                    for (i in 0..40) { rope.point(if (t == 0f) i / 200f else 1f - i / 200f, v, 0); if (hypot(v[0] - c.x, v[2] - c.z) < edge && c.y - v[1] > dip) { dip = c.y - v[1]; where = "level ${l.id} $a-$b at $key" } }
                    ends++; if ((0..40).any { rope.point(if (t == 0f) it / 200f else 1f - it / 200f, v, 0); hypot(v[0] - c.x, v[2] - c.z) < edge && c.y - v[1] > 0.004f }) under++
                }
            }
        }
        println("rope ends against the drawn lip: %.1f to %.1f mm; deepest under the snow before the lip %.1f mm, $where; $under of $ends ends dip over 4 mm".format(near * 1000, far * 1000, dip * 1000))
    }

    /** No ice stays in the air when its ledge has fallen: all of it is in the ledge's own piece. */
    @Test fun ice_everyIceLedge_goesWithItsPiece() {
        for ((l, r) in rocks) {
            val m = r.mesh; val own = Cutter.cut(m, l).filter { it.part == Part.Ledge }.associate { it.key to it.facets.toSet() }
            for (g in l.ledges) if (g.ground == Ground.Ice) for (f in 0 until m.count) if (m.paint[f].toInt() == RockMesh.ICE && (0..2).all { abs(m.pos[f * 9 + it * 3 + 1] - g.at.y) < 0.012f && hypot(m.pos[f * 9 + it * 3] - g.at.x, m.pos[f * 9 + it * 3 + 2] - g.at.z) < 0.11f }) assertTrue("${l.id} ${g.key}", f in own.getValue(g.key))
        }
    }

    /** The photograph shows those who are there and nobody else, by the colours of their parkas. */
    @Test fun photograph_whoIsThere_isInIt() {
        fun model(n: String) = Sxm.read(ByteBuffer.wrap((listOf(File("src/main/assets/models"), File("app/src/main/assets/models")).first { it.isDirectory }.resolve("$n.sxm")).readBytes()))
        val paints = Paints(IntArray(Paint.entries.size) { Paint.entries[it].srgb }, IntArray(7) { if (it < 6) Paint.parkas[it].ordinal else Paint.hob.ordinal }); val rigs = Rig.NAMES.mapIndexed { i, n -> Rig(i, model(n), paints) }
        fun shot(vararg who: Int) = Darkroom.develop(rigs, BooleanArray(6) { it in who }, Sky.Storm, model("pennant"), null)
        fun plum(px: IntArray) = px.count { val r = it shr 16 and 255; val g = it shr 8 and 255; val b = it and 255; r > g + 35 && b > r + 15 }
        val all = shot(0, 1, 2, 3, 4, 5); assertEquals(Darkroom.W * Darkroom.H, all.size); assertTrue(all.all { it ushr 24 == 255 })
        assertTrue("Dot is there: ${plum(all)}", plum(all) > 400); assertTrue("Dot is not: ${plum(shot(0, 1))}", plum(shot(0, 1)) < 40); shot()
    }

    @Test fun loops_meter_countDownAndTagTheLast() {
        assertEquals(-1, PeakView.loops(0f, 1f)); assertEquals(0, PeakView.loops(0.05f, 0.05f)); assertEquals(6 + 1, PeakView.loops(1f, 1f)); assertEquals(1, PeakView.loops(0.1f, 1f))
        var last = 9; for (i in 100 downTo 0) { val n = PeakView.loops(i / 100f, 1f); assertTrue(n <= last); last = n }
    }

    @Test fun scenery_everyLevel_drawsOnlyFiniteQuads() {
        var n = 0; val pen = Pen { p, c -> n++; assertTrue(p.all { it.isFinite() } && c.all { it.isFinite() && it >= 0f }) }
        for ((_, r) in rocks) { Scenery.card(pen, r.mesh, true); Scenery.slabs(pen, r.mesh, -200f, Tint().set(Sky.Dawn)) }
        Scenery.peg(pen); Scenery.cloud(pen, 180f, 1); Scenery.lightning(pen); Scenery.rays(pen); assertTrue("$n", n > 100)
    }
}
