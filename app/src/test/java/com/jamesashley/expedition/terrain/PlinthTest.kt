package com.jamesashley.expedition.terrain

import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.P3
import org.junit.Assert.*
import org.junit.Test

/** The rock under a lifted mountain ([Plinth]), under two mountains; PlinthLong (pc) asks all nine. */
class PlinthTest : PlinthChecks(two) { private companion object { val two: List<Massif> by lazy { listOf(3, 6).map { Massif(Levels.of(it)) } } } }

abstract class PlinthChecks(private val all: List<Massif>) {
    private val drops = floatArrayOf(0.05f, 0.20f, 0.43f, 0.60f)
    private val tops = listOf("small" to Plinth.top(0.40f, 0.35f), "turned" to Plinth.top(0.55f, 0.40f, 0.5f), "aside" to Plinth.top(0.80f, 0.40f, -0.2f, 0.10f, -0.05f), "large" to Plinth.top(1.60f, 0.90f))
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
        for (f in 0 until q.count) if (q.normal[f * 3 + 1] > 0.7f) { val v = List(3) { p(q, f * 3 + it) }; if (v.all { it.y > -d + 0.03f && it.y < 0f }) { val a = (v[1] - v[0]).cross(v[2] - v[0]).len() / 2; assertTrue("$n: a shelf of ${a * 1e4f} cm2 at ${v[0]}", a < 0.0004f) } }
    }

    @Test fun test_base_is_small_and_always_the_same() = each { n, m, d, t, q ->
        // As the view bakes it: place, normal and color, 40 bytes a corner.
        assertTrue("$n: ${q.count} facets", q.count * 3 * 40 <= 120_000); assertArrayEquals(n, q.pos, Plinth.under(m, d, t)!!.pos, 0f)
    }

    @Test fun test_no_base_without_a_drop_or_a_top() { val m = all[0]; assertNull(Plinth.under(m, 0f, tops[0].second)); assertNull(Plinth.under(m, -0.1f, tops[0].second)); assertNull(Plinth.under(m, Float.NaN, tops[0].second)); assertNull(Plinth.under(m, 0.43f, Plinth.top(0.10f, 0.10f))) }
}
