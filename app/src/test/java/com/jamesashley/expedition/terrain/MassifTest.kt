package com.jamesashley.expedition.terrain

import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.*
import org.junit.Assert.*
import org.junit.Test
import java.util.Random
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

/** The mountain keeps its promises to the climb: ledges, air, one closed piece, limits. */
class MassifTest {
    private fun each(go: (Massif) -> Unit) { for (m in all) go(m) }
    private fun Massif.name(k: String) = "level ${level.id} $k"

    @Test fun test_ledge_top_flat_and_exact() = each { m ->
        for (l in m.level.ledges) for (i in -4..4) for (j in -4..4) {
            val s = Shelf(l, 0f, 0f, 0f); val p = s.world(0.06f * i / 4, 0.04f * j / 4, 0f)
            assertTrue("${m.name(l.key)} at $i $j: ${m.depth(p)}", abs(m.depth(p)) < 0.001f)
        }
    }

    @Test fun test_ledge_air_free_above_top() = each { m ->
        for (l in m.level.ledges) for (i in -4..4) for (j in -4..4) for (h in 1..6) {
            val p = Shelf(l, 0f, 0f, 0f).world(0.06f * i / 4, 0.04f * j / 4, 0.01f * h); assertTrue("${m.name(l.key)} at $i $j, $h cm up: ${m.parts(p)}", m.depth(p) > 0f)
        }
    }

    @Test fun test_ledge_front_open_to_player() = each { m ->
        for (l in m.level.ledges) for (h in intArrayOf(1, 3, 6)) for (i in -2..2) for (d in 4..12) {
            val p = Shelf(l, 0f, 0f, 0f).world(0.02f * i, 0.01f * d, 0.01f * h); assertTrue("${m.name(l.key)} $i, $d cm out, $h cm up: ${m.depth(p)}", m.depth(p) > -0.0015f)
        }
    }

    @Test fun test_ledge_seen_from_eye() = each { m ->
        val eye = P3(0f, 0.45f, 0.80f)
        for (l in m.level.ledges) { val to = l.at + P3(0f, 0.03f, 0f); val d = eye.to(to); val hit = m.along(eye, (to - eye).unit(), d - 0.02f); if (l.key !in hidden) assertNull("${m.name(l.key)} hidden by rock at ${hit?.at}", hit) }
    }

    @Test fun test_ropes_of_way_miss_rock() = each { m ->
        for ((a, b) in ways(m.level)) {
            val d = hypot(b.at.x - a.at.x, b.at.z - a.at.z)
            for (i in 1..49) { val t = i / 50f; val p = P3(a.at.x + (b.at.x - a.at.x) * t, a.at.y + (b.at.y - a.at.y) * t - d * d * t * (1 - t), a.at.z + (b.at.z - a.at.z) * t)
                fun over(l: LedgeSpec) = p.to(l.at) < if (l === m.level.camp) 0.115f else 0.090f  // still over the ledge it is tied to
                if (over(a) || over(b) || d < 0.05f) continue
                assertTrue("${m.name("${a.key}-${b.key}")} at $t: ${m.depth(p)}", m.depth(p) > 0f) }
        }
    }

    @Test fun test_skin_closed_one_piece() = each { m ->
        val e = HashMap<Pair<Int, Int>, Int>(); val t = m.skin.t
        for (f in 0 until m.skin.tris) for (k in 0..2) { val p = t[f * 3 + k] to t[f * 3 + (k + 1) % 3]; e[p] = (e[p] ?: 0) + 1 }
        for ((p, n) in e) { assertEquals("${m.name("edge")} used twice", 1, n); assertEquals("${m.name("edge")} open", 1, e[p.second to p.first] ?: 0) }
        val up = IntArray(m.skin.points) { it }; fun root(a: Int): Int { var x = a; while (up[x] != x) { up[x] = up[up[x]]; x = up[x] }; return x }
        for (p in e.keys) up[root(p.first)] = root(p.second)
        assertEquals(m.name("pieces"), 1, t.map(::root).toSet().size)
    }

    @Test fun test_ledges_and_trimming_hold_on_to_rock() = each { m ->
        // Under each ledge there is rock, not air; every pine, icicle and lip has a corner in or on the rock.
        for (l in m.level.ledges) assertTrue("${m.name(l.key)}: ${m.depth(l.at + P3(0f, -0.025f, 0f))}", m.depth(l.at + P3(0f, -0.025f, 0f)) < -0.005f)
        val q = m.mesh; val up = HashMap<P3, Int>(); val id = IntArray(q.count * 3) { val p = P3(q.pos[it * 3], q.pos[it * 3 + 1], q.pos[it * 3 + 2]); up.getOrPut(p) { up.size } }
        val r = IntArray(up.size) { it }; fun root(a: Int): Int { var x = a; while (r[x] != x) { r[x] = r[r[x]]; x = r[x] }; return x }
        for (f in 0 until q.count) { r[root(id[f * 3])] = root(id[f * 3 + 1]); r[root(id[f * 3 + 1])] = root(id[f * 3 + 2]) }
        val least = HashMap<Int, Float>(); for ((p, i) in up) { val d = if (abs(p.y) < 1e-4f) 0f else m.depth(p); val k = root(i); least[k] = minOf(least[k] ?: 9f, d) }
        // Pine tiers hang on their trunk, a millimetre or two off its corners.
        assertTrue("${m.name("trimming")}: ${least.values.max()}", least.values.max() < 0.035f)
    }

    /** The endless mountains keep the same promises where it matters most. */
    @Test fun test_free_climbs_hold() {
        for (n in 1..40) { val m = Massif(Levels.free(n * 13, 1 + n % 9)); for (l in m.level.ledges) { assertEquals("free $n ${l.key}", 0f, m.depth(l.at), 0.001f); assertTrue("free $n ${l.key} hangs: ${m.depth(l.at - P3(0f, 0.025f, 0f))}", m.depth(l.at - P3(0f, 0.025f, 0f)) < -0.005f)
            for (h in 1..6) assertTrue("free $n ${l.key}", m.depth(l.at + P3(0f, 0.01f * h, 0f)) > 0f) }; assertTrue(m.mesh.count < 12000) }
    }

    @Test fun test_same_seed_same_mesh() { val a = all[0].mesh; val b = Massif(all[0].level).mesh; assertArrayEquals(a.pos, b.pos, 0f); assertArrayEquals(a.paint, b.paint); assertArrayEquals(a.band, b.band) }

    @Test fun test_depth_agrees_with_mesh() = each { m ->
        val q = m.skin; val r = Random(4)
        repeat(30000) {
            val f = r.nextInt(m.skin.tris); var a = r.nextFloat(); var b = r.nextFloat(); if (a + b > 1) { a = 1 - a; b = 1 - b }
            fun c(k: Int) = q.v[q.t[f * 3] * 3 + k] * (1 - a - b) + q.v[q.t[f * 3 + 1] * 3 + k] * a + q.v[q.t[f * 3 + 2] * 3 + k] * b
            val d = m.depth(c(0), c(1), c(2))
            if (d < 0f && lips(m).any { it.to(P3(c(0), c(1), c(2))) < 0.14f }) return@repeat  // rock covered by a ledge's lip
            assertTrue("${m.name("facet $f")}: $d; ${m.parts(P3(c(0), c(1), c(2)))}", abs(d) < 0.004f)
        }
        // Off the rock too: against every facet, and the sign against a count of crossings.
        repeat(300) {
            val p = P3(-0.4f + 0.8f * r.nextFloat(), 0.01f + 0.7f * r.nextFloat(), -0.2f + 0.45f * r.nextFloat()); if (lips(m).any { it.to(p) < 0.16f }) return@repeat
            var least = 9f; var cross = 0; val v = m.skin.v; val t = m.skin.t
            for (f in 0 until m.skin.tris) { fun at(k: Int) = t[f * 3 + k].let { P3(v[it * 3], v[it * 3 + 1], v[it * 3 + 2]) }
                val a = at(0); val b = at(1); val c = at(2); least = minOf(least, slow(p, a, b, c)); if (above(p, a, b, c)) cross++ }
            if (lips(m).any { it.to(p) < least + 0.14f }) return@repeat
            val d = m.depth(p); assertEquals("${m.name("$p")}", if (cross % 2 == 1) -least else least, d, 0.004f)
        }
    }

    @Test fun test_near_and_along_land_on_rock() = each { m ->
        val r = Random(9); val eye = P3(0f, 0.45f, 0.8f); var hits = 0
        repeat(400) {
            val p = P3(-0.4f + 0.8f * r.nextFloat(), 0.05f + 0.6f * r.nextFloat(), 0.4f * r.nextFloat()); val s = m.nearest(p, 0.10f)
            if (s != null) { assertTrue("${m.name("near $p")}: ${s.at} ${m.depth(s.at)}; ${m.parts(p)}; there ${m.parts(s.at)}", abs(m.depth(s.at)) < 0.004f); assertEquals(1f, s.normal.len(), 0.01f); if (m.depth(p) > 0) assertTrue("${m.name("near $p")}: ${m.depth(p)} ${s.at.to(p)}", s.at.to(p) > m.depth(p) - 0.004f && s.at.to(p) < m.depth(p) + 0.03f) } else assertTrue("${m.name("near $p")}: ${m.depth(p)}", m.depth(p) !in 0f..0.07f)
            val h = m.along(eye, (p - eye).unit(), 2f); if (h != null) { hits++; assertTrue("${m.name("along $p")}: ${h.at} ${m.depth(h.at)}", abs(m.depth(h.at)) < 0.002f) }
        }
        assertTrue("$hits", hits > 100)
    }

    @Test fun test_placed_turns_with_stand_and_joins_room() {
        val m = all[0]; val st = Stand(P3(0.3f, 0.7f, -1.1f), 0.6f, Base.Top); val room = object : Surfaces { override val source = "table"; override fun near(p: P3, r: Float) = if (p.y - 0.7f <= r) Spot(P3(p.x, 0.7f, p.z), P3.UP) else null
            override fun along(eye: P3, look: P3, max: Float): Spot? { val t = (0.7f - eye.y) / look.y; return if (t in 0f..max) Spot(eye + look * t, P3.UP) else null } }
        val s = m.placed(st, room); val v = m.level.placed(st.foot, st.yaw)
        for (l in v.ledges) { assertEquals(l.key, 0f, s.depth(l.at), 0.001f); val h = s.near(l.at + P3(0f, 0.02f, 0f), 0.05f)!!; assertFalse(h.room); assertTrue(l.key, h.at.to(l.at) < 0.002f) }
        assertTrue(s.near(P3(1.5f, 0.75f, -1.1f), 0.1f)!!.room); assertEquals("rock and table", s.source)
        val eye = P3(0.3f, 1.2f, 0f); val l = v.ledges[1].at; val h = s.along(eye, (l - eye).unit(), 3f)!!; assertFalse(h.room)
        assertTrue(s.several(l, 0.12f, 5).size >= 3)
    }

    @Test fun test_limits_facets_size_time() {
        for (v in levels) { var ms = 99999L; var m = all[0]; repeat(3) { val t = System.nanoTime(); m = Massif(v); ms = minOf(ms, (System.nanoTime() - t) / 1000000) }; println("level ${v.id}: $ms ms, ${m.mesh.count} facets, cloud ${m.cloud.count}")
            assertTrue("$ms ms", ms < 1500); assertTrue("${m.mesh.count} facets", m.mesh.count <= 12000 && m.cloud.count <= 12000); assertTrue(m.mesh.pos.indices.filter { it % 3 == 1 }.all { m.mesh.pos[it] > -0.004f }) }
        val m = all[0]; val r = Random(1); val p = Array(4096) { P3(-0.45f + 0.9f * r.nextFloat(), 0.7f * r.nextFloat(), -0.2f + 0.5f * r.nextFloat()) }; var sum = 0f
        repeat(20) { for (q in p) sum += m.depth(q) }; val t = System.nanoTime(); repeat(20) { for (q in p) sum += m.depth(q) }; val ns = (System.nanoTime() - t) / (20 * 4096)
        val eye = P3(0f, 0.45f, 0.8f); repeat(3) { for (q in p) m.along(eye, (q - eye).unit(), 2f) }; val u = System.nanoTime(); for (q in p) m.along(eye, (q - eye).unit(), 2f); println("depth $ns ns, along ${(System.nanoTime() - u) / 4096} ns ($sum)")
        assertTrue("$ns ns", ns < 20000)
    }

    private fun slow(p: P3, a: P3, b: P3, c: P3): Float {
        fun seg(q: P3, u: P3, v: P3): Float { val d = v - u; val k = (((q - u) dot d) / ((d dot d) + 1e-20f)).coerceIn(0f, 1f); return q.to(u + d * k) }
        val n = (b - a).cross(c - a); val l = n.len(); var best = minOf(seg(p, a, b), seg(p, b, c), seg(p, c, a)); if (l < 1e-10f) return best
        val k = ((p - a) dot n) / (l * l); val q = p - n * k; if (((b - a).cross(q - a) dot n) >= 0 && ((c - b).cross(q - b) dot n) >= 0 && ((a - c).cross(q - c) dot n) >= 0) best = minOf(best, abs(k) * l)
        return best
    }
    private fun above(p: P3, a: P3, b: P3, c: P3): Boolean {
        fun s(u: P3, v: P3) = (v.x - u.x).toDouble() * (p.z - u.z) - (v.z - u.z).toDouble() * (p.x - u.x)
        val x = s(a, b); val y = s(b, c); val z = s(c, a); if (!(x > 0 && y > 0 && z > 0 || x < 0 && y < 0 && z < 0)) return false
        val n = (b - a).cross(c - a); return a.y - (n.x * (p.x - a.x) + n.z * (p.z - a.z)) / n.y > p.y
    }

    companion object {
        val levels by lazy { Levels.all }
        val all by lazy { levels.map { Massif(it) } }
        /** Ledges the pages hide from the first view on purpose. */
        private val hidden = setOf("hollow", "notch", "shelter")
        private fun lips(m: Massif) = m.level.ledges.map { it.at }
        fun ways(v: Level) = v.legs.indices.flatMap { i -> val from = if (i == 0) v.camp.key else v.legs[i - 1].goal; (listOf(from) + v.legs[i].way).zipWithNext { a, b -> v.ledge(a) to v.ledge(b) } }
    }
}
