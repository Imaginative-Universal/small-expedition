package com.jamesashley.expedition.terrain

import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.P3
import org.junit.Assert.*
import org.junit.Test

/** The rock under a lifted mountain ([Plinth]), under two mountains; PlinthLong (pc) asks all nine. */
class PlinthTest : PlinthChecks(two) { private companion object { val two: List<Massif> by lazy { listOf(3, 6).map { Massif(Levels.of(it)) } } } }

abstract class PlinthChecks(private val all: List<Massif>) {
    private val drops = floatArrayOf(0.05f, 0.20f, 0.43f, 0.60f)
    private val tops = listOf("small" to Plinth.top(0.40f, 0.35f), "turned" to Plinth.top(0.55f, 0.40f, 0.5f), "aside" to Plinth.top(0.80f, 0.40f, -0.2f, 0.10f, -0.05f), "large" to Plinth.top(1.60f, 0.90f), "cabinet" to Plinth.top(1.95f, 1.24f))
    private fun each(go: (String, Massif, Float, Tabletop, RockMesh) -> Unit) { for (m in all) for (d in drops) for ((n, t) in tops) go("${m.level.id} $n $d", m, d, t, Plinth.under(m, d, t)!!) }
    private fun p(q: RockMesh, i: Int) = P3(q.pos[i * 3], q.pos[i * 3 + 1], q.pos[i * 3 + 2])

    @Test fun test_base_closed_and_turned_outward() = each { n, _, _, _, q ->
        val sides = HashMap<Pair<P3, P3>, Int>(); var room = 0.0
        for (f in 0 until q.count) { val a = p(q, f * 3); val b = p(q, f * 3 + 1); val c = p(q, f * 3 + 2); for ((s, e) in listOf(a to b, b to c, c to a)) sides.merge(s to e, 1, Int::plus)
            val w = (b - a).cross(c - a); assertTrue("$n: facet $f is nothing", w.len() > 1e-9f); assertTrue(n, (w.unit() dot P3(q.normal[f * 3], q.normal[f * 3 + 1], q.normal[f * 3 + 2])) > 0.99f); room += (a dot b.cross(c)) / 6.0 }
        for ((s, k) in sides) { assertEquals("$n: side $s", 1, k); assertEquals("$n: open at $s", 1, sides[s.second to s.first] ?: 0) }
        assertTrue("$n: inside out", room > 0)
    }

    @Test fun test_base_stands_inside_the_top() = each { n, _, d, t, q ->
        var low = 9f
        for (i in 0 until q.count * 3) { val v = p(q, i); low = minOf(low, v.y); assertTrue("$n: over the foot $v", v.y <= 0.002f); if (v.y < -d * (Plinth.WITHIN + 0.04f)) assertTrue("$n: past the edge $v", t.beyond(v.x, v.z) < -0.004f) }
        assertEquals(n, -d, low, 0.0005f)
    }

    @Test fun test_base_begins_inside_the_foot() = each { n, m, _, _, q ->
        // Its uppermost ring, between the corners too: nothing of it looks out of the foot from above.
        val up = HashSet<P3>(); for (f in 0 until q.count) { val v = List(3) { p(q, f * 3 + it) }.filter { it.y > 0f }; if (v.size == 2) for (k in 0..4) up += v[0] + (v[1] - v[0]) * (k / 4f) }
        assertTrue(n, up.size > 60); val worst = up.maxOf { m.depth(it) }; assertTrue("$n: $worst", worst < 0.004f)
    }

    @Test fun test_base_offers_no_ledge() = each { n, _, d, _, q ->
        // Steps there are, but each slants by 20 degrees or more: a ledge is level, and broad.
        for (f in 0 until q.count) if (q.normal[f * 3 + 1] > 0.94f) { val v = List(3) { p(q, f * 3 + it) }; if (v.all { it.y > -d + 0.031f && it.y < 0f }) { val a = (v[1] - v[0]).cross(v[2] - v[0]).len() / 2; assertTrue("$n: a flat place of ${a * 1e4f} cm2 at ${v[0]}", a < 0.0004f) } }
    }

    /** The mountain drawn as standing on the base's rim: its snow hangs over the rock, nothing flat stands out, no ledge changes. */
    @Test fun test_snow_hangs_over_the_rim() { for (m in all) for (d in drops) for ((n, t) in tops) {
        val rim = Plinth.rim(m, d, t)!!; val w = m.standing(rim); val q = w.mesh; val s = w.snow; val k = "${m.level.id} $n $d"; assertTrue("$k: ${q.count} facets", q.count <= 12000)
        // Ledges, camp and all rock above the foot are the same, facet for facet; so are the ledges' own snow and what stands on them.
        fun over(r: RockMesh) = (0 until r.rock).filter { f -> (0..2).all { r.pos[f * 9 + it * 3 + 1] > 0.07f } }.map { f -> r.pos.copyOfRange(f * 9, f * 9 + 9).toList() }
        assertEquals("$k: rock above", over(m.mesh), over(q))
        if (q === m.mesh) continue
        for (l in m.level.ledges) for (f in s) { val c = p(q, f * 3); assertFalse("$k: snow on ${l.key}", kotlin.math.hypot(c.x - l.at.x, c.z - l.at.z) < 0.05f && c.y > l.at.y - 0.004f) }
        // Nothing thin and level beyond the rim, and nothing under the real top.
        for (f in 0 until q.rock) { val c = (p(q, f * 3) + p(q, f * 3 + 1) + p(q, f * 3 + 2)) * (1 / 3f); if (c.y < Spill.CUT - 0.002f) assertTrue("$k: flat at $c", rim.beyond(c.x, c.z) < 0.002f) }
        for (i in 1 until q.pos.size step 3) assertTrue("$k: ${q.pos[i]} under the top", q.pos[i] >= -d - 0.0005f)
        // Pines and stones that lost their ground are gone.
        for (g in m.trims) if (g.at.y < Spill.CUT && rim.beyond(g.at.x, g.at.z) > 0f) for (f in g.first until g.last) { val a = p(m.mesh, f * 3); assertFalse("$k: something in the air at ${g.at}", (q.rock until q.count).any { h -> h !in s && p(q, h * 3).to(a) < 1e-6f }) }
        val e = HashMap<Pair<P3, P3>, Int>(); for (f in s) for (j in 0..2) { val a = p(q, f * 3 + j); val b = p(q, f * 3 + (j + 1) % 3); e.merge(a to b, 1, Int::plus); e.merge(b to a, -1, Int::plus) }; assertEquals("$k: open edges", 0, e.values.count { it != 0 }) } }

    @Test fun test_base_goes_on_wider_on_a_large_top() { for (m in all) { val q = Plinth.under(m, 0.43f, Plinth.top(1.95f, 1.24f))!!; val v = List(q.count * 3) { p(q, it) }
        fun wide(a: Float, b: Float) = v.filter { it.y in a..b }.let { l -> l.maxOf { it.x } - l.minOf { it.x } }
        assertTrue("${m.level.id}: ${wide(-0.44f, -0.39f)} under ${wide(-0.06f, 0f)}", wide(-0.44f, -0.39f) > wide(-0.06f, 0f) + 0.10f)
        val top = Plinth.top(1.95f, 1.24f); assertTrue("${m.level.id}: nearer the edge than 4 cm", v.maxOf { top.beyond(it.x, it.z) } < -Plinth.EDGE + 0.001f)
        // No brim: at every place the foot's snow ends, the base is there under it.
        for (i in 0 until 90) { val a = i * 0.0698f; var t = 0.66f; while (t > 0.05f && m.depth(kotlin.math.cos(a) * t, 0.002f, 0.02f + kotlin.math.sin(a) * t) > 0f) t -= 0.004f
            val near = v.filter { it.y in -0.01f..0f }.minByOrNull { val e = kotlin.math.atan2(it.z - 0.02f, it.x) - a; kotlin.math.abs(kotlin.math.atan2(kotlin.math.sin(e), kotlin.math.cos(e))) }!!
            assertTrue("${m.level.id}: the foot's snow hangs over by ${t - kotlin.math.hypot(near.x, near.z - 0.02f)} at $a", t - kotlin.math.hypot(near.x, near.z - 0.02f) < 0.02f) } } }

    @Test fun test_base_is_small_and_always_the_same() = each { n, m, d, t, q ->
        // As the view bakes it: place, normal and color, 40 bytes a corner.
        assertTrue("$n: ${q.count} facets", q.count * 3 * 40 <= 120_000); assertArrayEquals(n, q.pos, Plinth.under(m, d, t)!!.pos, 0f)
    }

    @Test fun test_no_base_without_a_drop_or_a_top() { val m = all[0]; assertNull(Plinth.under(m, 0f, tops[0].second)); assertNull(Plinth.rim(m, 0f, tops[0].second)); assertNull(Plinth.rim(m, 0.3f, Plinth.top(0.10f, 0.10f))); assertNull(Plinth.under(m, 0.3f, Plinth.top(0.10f, 0.10f))); assertNull(Plinth.under(m, -0.1f, tops[0].second)); assertNull(Plinth.under(m, Float.NaN, tops[0].second)); assertNull(Plinth.under(m, 0.43f, Plinth.top(0.10f, 0.10f))) }
}
