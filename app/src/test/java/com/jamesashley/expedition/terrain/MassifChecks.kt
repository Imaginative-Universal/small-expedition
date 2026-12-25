package com.jamesashley.expedition.terrain

import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.*
import org.junit.Assert.*
import org.junit.Test
import java.util.Random
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

/** The mountain's promises to the climb on the [all] given: ledges, air, one closed piece, limits. [MassifTest] takes one, MassifLong (app/src/pc) all. */
abstract class MassifChecks(private val all: List<Massif>, private val long: Boolean = false) {
    protected fun each(go: (Massif) -> Unit) { for (m in all) go(m) }
    protected fun Massif.name(k: String) = "level ${level.id} $k"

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
            if (hypot(b.at.x - a.at.x, b.at.z - a.at.z) < 0.05f) continue
            val c = m.level.rope(a.key, b.key); val e0 = c.at(0f); val e1 = c.at(1f); val free = Tuning().rimRock
            for (i in 1..99) { val p = c.at(i / 100f); if (p.to(e0) < free || p.to(e1) < free) continue
                assertTrue("${m.name("${a.key}-${b.key}")} at $i%: ${m.parts(p)}; over ${lips(m).minByOrNull { it.to(p) }} from its ring ${p - lips(m).minByOrNull { it.to(p) }!!}", m.ground(p) > 0f && m.depth(p) > -0.004f) }  // over a third ledge it may brush the snow of the lip
        }
    }

    /** Where a rope of the way leaves a ledge its end is over the lip, clear of rock, and there is no ledge left beyond it. */
    @Test fun test_rims_clean_where_ropes_leave() = each { m ->
        for ((a, b) in ways(m.level)) if (hypot(b.at.x - a.at.x, b.at.z - a.at.z) >= 0.20f) for ((l, o) in listOf(a to b, b to a)) {
            val e = m.level.rope(l.key, o.key).at(0f); val way = P3(o.at.x - e.x, 0f, o.at.z - e.z).unit(); val d = m.depth(e)
            assertTrue("${m.name("${l.key} to ${o.key}")}: ${m.parts(e)}", d > 0.0025f)
            for (h in 0..3) { val p = e + P3(0f, 0.01f * h, 0f) + way * 0.01f; assertTrue("${m.name("${l.key} to ${o.key}")} $h cm up: ${m.parts(p)}", m.depth(p) > 0.002f) }
        }
    }

    /** Nothing beside the cloud or the foot: every piece of either mesh reaches into the rest. But for the stones and scraps beyond the snow's edge: they lie on the table itself, small, low, and at most 9 cm out. */
    @Test fun test_nothing_floats() = each { m ->
        for (q in listOfNotNull(m.mesh, m.cloud, if (long) m.wall else null)) {
            val ids = HashMap<P3, Int>(); val at = ArrayList<P3>(); val id = IntArray(q.count * 3) { val p = P3(q.pos[it * 3], q.pos[it * 3 + 1], q.pos[it * 3 + 2]); ids.getOrPut(p) { at += p; at.size - 1 } }
            val r = IntArray(at.size) { it }; fun root(a: Int): Int { var x = a; while (r[x] != x) { r[x] = r[r[x]]; x = r[x] }; return x }
            for (f in 0 until q.count) { r[root(id[f * 3])] = root(id[f * 3 + 1]); r[root(id[f * 3 + 1])] = root(id[f * 3 + 2]) }
            val box = HashMap<Int, FloatArray>()
            for ((i, p) in at.withIndex()) { val b = box.getOrPut(root(i)) { floatArrayOf(9f, 9f, 9f, -9f, -9f, -9f) }; val c = floatArrayOf(p.x, p.y, p.z); for (k in 0..2) { b[k] = minOf(b[k], c[k]); b[k + 3] = maxOf(b[k + 3], c[k]) } }
            val all = box.values.toList(); val seen = BooleanArray(all.size); val stack = ArrayList<Int>(); val big = all.indices.maxByOrNull { all[it][4] - all[it][1] }!!; stack += big; seen[big] = true
            while (stack.isNotEmpty()) { val a = all[stack.removeAt(stack.size - 1)]; for (i in all.indices) if (!seen[i] && (0..2).all { all[i][it] <= a[it + 3] + 0.002f && all[i][it + 3] >= a[it] - 0.002f }) { seen[i] = true; stack += i } }
            if (q === m.mesh) { val rest = all.indices.filter { seen[it] }; for (i in all.indices) if (!seen[i]) { val b = all[i]; if (b[1] == 0f && b[4] < 0.022f && b[3] - b[0] < 0.06f && b[5] - b[2] < 0.06f && rest.any { r -> (intArrayOf(0, 2)).all { b[it] <= all[r][it + 3] + 0.09f && b[it + 3] >= all[r][it] - 0.09f } }) seen[i] = true } }
            assertEquals(m.name((if (q === m.cloud) "cloud, loose " else if (q === m.wall) "wall, loose " else "loose ") + all.indices.filter { !seen[it] }.map { all[it].toList() }), 0, seen.count { !it })
        }
    }

    /** The rock as drawn has no hairline: its facets share their edges to the last bit. */
    @Test fun test_drawn_rock_has_no_cracks() = each { m ->
        val q = m.mesh; val e = HashMap<Pair<P3, P3>, Int>(); fun p(i: Int) = P3(q.pos[i * 3], q.pos[i * 3 + 1], q.pos[i * 3 + 2])
        for (f in 0 until m.skin.tris) for (k in 0..2) { val a = p(f * 3 + k); val b = p(f * 3 + (k + 1) % 3); e.merge(a to b, 1, Int::plus); e.merge(b to a, -1, Int::plus) }
        assertEquals(m.name("open edges"), 0, e.values.count { it != 0 })
    }

    /** The flag at the last goal is the highest thing the player sees, from the seat at a table and from the eye that a cloud is hung to: over the goal by [Crown]'s 2.4 degrees. */
    @Test fun test_nothing_tops_the_flag() = each { m ->
        val g = Shape.goal(m.level); val top = g.y + Shape.FLAG; val far = 0.75f - g.z
        for ((name, eye) in listOf("seat" to P3(0f, 0.45f, 0.75f), "cloud" to P3(0f, top - far * 0.0425f, 0.75f))) {
            fun up(x: Float, y: Float, z: Float) = Math.toDegrees(kotlin.math.atan2((y - eye.y).toDouble(), kotlin.math.hypot(x - eye.x, z - eye.z).toDouble()))
            val flag = up(g.x, top, g.z); var most = -90.0; var at = 0; for (i in 0 until m.mesh.count * 3) { val u = up(m.mesh.pos[i * 3], m.mesh.pos[i * 3 + 1], m.mesh.pos[i * 3 + 2]); if (u > most) { most = u; at = i } }
            assertTrue(m.name("from the $name the rock at ${m.mesh.pos[at * 3]} ${m.mesh.pos[at * 3 + 1]} ${m.mesh.pos[at * 3 + 2]} stands ${most - flag} degrees over the flag"), most - flag < 0.6)
        }
    }

    /** The cloth of the goal's banner (view/PeakLive.kt: 5.6 to 11.9 cm over the ledge, 10 cm long) stands free against the sky, from the seat: wholly on 1, 3, 6 and 8, and by four fifths elsewhere. */
    @Test fun test_the_cloth_stands_free() = each { m ->
        if (m.level.id > 0) {
            val l = m.level.ledge(m.level.legs.last { it.flag }.goal); val p = l.at - P3(l.out.x, 0f, l.out.z).unit() * 0.049f; val eye = P3(0f, 0.45f, 0.75f); var hit = 0
            for (j in 0..6) for (i in 0..9) if (m.along(eye, (p + P3(Shape.way(m.level) * (0.006f + 0.0105f * i), 0.117f - 0.0098f * j, 0f) - eye).unit(), 2f) != null) hit++
            assertTrue(m.name("rock behind $hit of 70 points of the cloth"), hit <= if (m.level.id in listOf(1, 3, 6, 8)) 0 else 14)
        }
    }

    /** The basket's handle (sim/Hoist.kt hangs it: 8.5 cm before the ledge, 5 cm beside, 1 cm under its top) and the rope as far as it is pulled, 30 cm: no rock before them, seen from the seat, and none nearer than 2 cm. (Pulled right down it comes 1 cm over the camp's own ledge on 7: the level's, not the rock's.) */
    @Test fun test_no_rock_before_the_handle() = each { m ->
        m.level.haul?.let { h ->
            val top = m.level.ledge(h.top); val eye = P3(0f, 0.45f, 0.75f); val o = P3(top.out.x, 0f, top.out.z).unit(); val pulley = top.at + o * 0.085f + P3(0f, 0.13f, 0f)
            for (side in intArrayOf(1, -1)) for (pull in 0..6) {
                val p = pulley + P3(side * 0.05f, 0f, 0f) + P3(eye.x - pulley.x, 0f, eye.z - pulley.z).unit() * 0.035f + P3(0f, -0.14f - 0.05f * pull, 0f); if (p.y < 0.05f) continue
                assertTrue(m.name("the handle ${pull * 5} cm down is ${m.ground(p)} from the rock"), m.ground(p) > 0.020f)
                assertTrue(m.name("rock before the handle ${pull * 5} cm down, side $side: ${m.along(eye, (p - eye).unit(), eye.to(p) - 0.005f)?.at}"), m.along(eye, (p - eye).unit(), eye.to(p) - 0.005f) == null)
            }
        }
    }

    /** Hob's way up beside the wall (sim/Hoist.kt swings it out from the rock until it is 3 cm clear, 16 cm at the most): 10 cm are enough here, and he is seen from the seat all the way. */
    @Test fun test_the_basket_comes_up_clear() = each { m ->
        m.level.haul?.let { h ->
            val top = m.level.ledge(h.top); val low = m.level.ledge(h.bottom); val eye = P3(0f, 0.45f, 0.75f); val o = P3(top.out.x, 0f, top.out.z).unit()
            val from = low.at + P3(low.out.x, 0f, low.out.z).unit() * 0.036f + P3(0f, 0.0045f, 0f); val to = top.at + o * 0.036f + P3(0f, 0.005f, 0f); fun way(u: Float, s: Float) = from + (to - from) * u + o * (s * 4 * u * (1 - u))
            var s = 0f; while (s < 0.16f && (2..9).any { m.depth(way(it / 10f, s)) < 0.03f }) s += 0.02f
            println("basket ${m.level.id}: swings out %.0f mm, nearest rock %.0f mm".format(s * 1000, (2..9).minOf { m.depth(way(it / 10f, s)) } * 1000))
            assertTrue(m.name("the basket must swing out $s"), s <= 0.10f)
            for (u in 2..9) { val p = way(u / 10f, s); assertTrue(m.name("rock before the basket at $u tenths: ${m.along(eye, (p - eye).unit(), eye.to(p) - 0.025f)?.at}"), m.along(eye, (p - eye).unit(), eye.to(p) - 0.025f) == null) }
        }
    }

    /** No mountain of Free Climb wears what one of the eight wears. */
    @Test fun test_free_climb_is_none_of_the_eight() {
        val eight = com.jamesashley.expedition.levels.Levels.all.map { Guise.of(it).toString() }; for (g in Guise.ROUND) assertFalse("$g", g.toString() in eight); assertEquals(Guise.ROUND.size, Guise.ROUND.map { "$it" }.toSet().size)
    }

    /** The wall runs over the back edge of every ledge but the camp's, for three quarters of its width at least, or a rope of others passes there; nothing of it stands where climbers do. */
    @Test fun test_rock_runs_over_the_back_edge() = each { m ->
        val q = m.mesh; fun p(i: Int) = P3(q.pos[i * 3], q.pos[i * 3 + 1], q.pos[i * 3 + 2])
        val lines = m.level.ledges.let { l -> l.indices.flatMap { i -> (i + 1 until l.size).filter { l[it].at.to(l[i].at) < 0.50f }.flatMap { j -> val c = m.level.rope(l[i].key, l[j].key); List(61) { c.at(it / 60f) } } } }
        for (l in m.level.ledges) if (l !== m.level.camp) { val s = Shelf(l, 0f, 0f, 0f); var there = 0; var all = 0
            val near = (q.rock until m.solid).map { f -> List(3) { p(f * 3 + it) } }.filter { t -> t.all { it.to(l.at) < 0.13f } && t.any { it.y > l.at.y + 0.003f } }
            for (t in near) for (a in t) if (a.y > l.at.y + 0.0030f) assertTrue(m.name("${l.key} at ${s.u(a)} ${s.v(a)}, ${a.y - l.at.y} high"), s.v(a) < -0.0285f)
            for (i in -6..6) { val u = 0.010f * i; if (lines.any { s.v(it) < -0.030f && abs(s.u(it) - u) < 0.03f && it.y - l.at.y in -0.02f..0.03f && it.to(l.at) < 0.13f }) continue; all++; if (near.any { t -> t.minOf { s.u(it) } <= u && t.maxOf { s.u(it) } >= u }) there++ }
            assertTrue(m.name("${l.key}: rock behind it at $there of $all"), all < 6 || there >= all * 3 / 4) }
    }

    /** What one sees of the flat top is a quarter less than 14.6 x 11.7 cm, and still 8 cm deep to reach for. */
    @Test fun test_tops_are_small_and_wide_enough() = each { m ->
        for (l in m.level.ledges) if (l !== m.level.camp) { val r = m.rim(l.key); var area = 0f; val n = r.size / 2; for (i in 0 until n) { val j = (i + 1) % n; area += (r[i * 2] * r[j * 2 + 1] - r[j * 2] * r[i * 2 + 1]) / 2 }
            val deep = (0 until n).maxOf { r[it * 2 + 1] } - (0 until n).minOf { r[it * 2 + 1] }; assertTrue(m.name("${l.key} $area m2, $deep deep"), abs(area) < 0.0131f && deep in 0.080f..0.096f) }
    }

    /** Other skies: the same facets, other light. */
    @Test fun test_bands_for_every_sky() = each { m ->
        for (s in Sky.values()) for (sunk in if (long) listOf(false, true) else listOf(false)) { val q = if (sunk) m.cloud else m.mesh; val b = m.bands(s, sunk); assertEquals(m.name("$s"), q.count, b.size)
            if (s == m.level.sky) assertArrayEquals(q.band, b) else assertFalse(m.name("$s"), q.band.contentEquals(b))
            }
    }

    /** On a wall the foot is seen from below: whatever is met first from there faces down. */
    @Test fun test_underside_closed() = each { m ->
        val q = m.mesh; val r = Random(5); var met = 0; var open = 0
        repeat(1500) {
            val x = -0.45f + 0.9f * r.nextFloat(); val z = -0.3f + 0.65f * r.nextFloat(); var y = 9.0; var n = 0f
            for (f in 0 until q.count) { val o = f * 9; val ax = q.pos[o].toDouble(); val az = q.pos[o + 2].toDouble(); val bx = q.pos[o + 3].toDouble(); val bz = q.pos[o + 5].toDouble(); val cx = q.pos[o + 6].toDouble(); val cz = q.pos[o + 8].toDouble()
                val s = (bx - ax) * (cz - az) - (bz - az) * (cx - ax); if (abs(s) < 1e-12) continue
                val u = ((bx - x) * (cz - z) - (bz - z) * (cx - x)) / s; val v = ((cx - x) * (az - z) - (cz - z) * (ax - x)) / s; val w = 1 - u - v; if (u < 0 || v < 0 || w < 0) continue
                val h = q.pos[o + 1] * u + q.pos[o + 4] * v + q.pos[o + 7] * w; if (h < y) { y = h; n = q.normal[f * 3 + 1] } }
            if (y < 9.0) { met++; if (n > 0f) open++ }
        }
        println("level ${m.level.id} from below: $met met, $open open"); assertTrue(m.name("open from below: $open of $met"), open * 200 <= met)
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
        val least = HashMap<Int, Float>(); for ((p, i) in up) { val d = m.depth(p); val k = root(i); least[k] = minOf(least[k] ?: 9f, d) }
        // Pine tiers hang on their trunk, a millimetre or two off its corners.
        val loose = least.maxBy { it.value }; val where = (0 until q.count).filter { root(id[it * 3]) == loose.key }
        assertTrue("${m.name("trimming")}: ${loose.value}, facets $where, paint ${where.map { q.paint[it] }.toSet()}, at ${up.filter { root(it.value) == loose.key }.keys}", loose.value < 0.035f)
    }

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

    @Test fun test_limits_facets_and_foot() = each { m -> assertTrue(m.name("${m.mesh.count} facets"), m.mesh.count <= 12000 && m.cloud.count <= 12000); assertTrue(m.name("foot"), m.mesh.pos.indices.filter { it % 3 == 1 }.all { m.mesh.pos[it] > -0.004f }) }

    @Test fun test_depth_is_quick() {
        val m = all[0]; val r = Random(1); val p = Array(4096) { P3(-0.45f + 0.9f * r.nextFloat(), 0.7f * r.nextFloat(), -0.2f + 0.5f * r.nextFloat()) }; var sum = 0f
        repeat(20) { for (q in p) sum += m.depth(q) }; val t = System.nanoTime(); repeat(20) { for (q in p) sum += m.depth(q) }; val ns = (System.nanoTime() - t) / (20 * 4096)
        val eye = P3(0f, 0.45f, 0.8f); repeat(3) { for (q in p) m.along(eye, (q - eye).unit(), 2f) }; val u = System.nanoTime(); for (q in p) m.along(eye, (q - eye).unit(), 2f); println("depth $ns ns, along ${(System.nanoTime() - u) / 4096} ns ($sum)")
        assertTrue("$ns ns", ns < 20000)
    }

    /** On a real table the snow bends over its edge: one closed body, nothing flat in the air, clear of the climb, the rock above as it was. */
    @Test fun test_spill_over_the_edge() = each { m ->
        for ((n, t) in if (long) TABLES else TABLES.drop(1)) {
            val w = m.standing(t); val q = w.mesh; val s = w.snow; fun p(i: Int) = P3(q.pos[i * 3], q.pos[i * 3 + 1], q.pos[i * 3 + 2])
            fun say(k: String) = m.name("$n: $k")
            assertTrue(say("${q.count} facets"), q.count <= 12000); assertTrue(say("snow"), s.count() in 100..Spill.MOST)
            val e = HashMap<Pair<P3, P3>, Int>(); for (f in s) for (k in 0..2) { val a = p(f * 3 + k); val b = p(f * 3 + (k + 1) % 3); e.merge(a to b, 1, Int::plus); e.merge(b to a, -1, Int::plus) }
            assertEquals(say("open edges"), 0, e.values.count { it != 0 })
            val low = s.minOf { f -> (0..2).minOf { p(f * 3 + it).y } }; assertTrue(say("hangs $low"), low in -0.112f..-0.04f)
            for (f in s) for (k in 0..2) { val c = p(f * 3 + k); assertTrue(say("snow at $c"), c.y < Spill.CUT + 0.022f && t.beyond(c.x, c.z) > -0.06f); }
            // Where the thinned snow cuts a corner it may reach into the table by less than a centimetre.
            val into = s.minOf { f -> (0..2).minOf { val c = p(f * 3 + it); if (c.y < -0.004f) t.beyond(c.x, c.z) else 0f } }; println(say("into the table ${-into * 1000} mm")); assertTrue(say("in the table $into"), into > -0.010f)
            // What the rock as built had below the cut is gone beyond the edge; above it, it is all there.
            for (f in 0 until q.rock) { val c = (p(f * 3) + p(f * 3 + 1) + p(f * 3 + 2)) * (1 / 3f); if (c.y < Spill.CUT - 0.002f) assertTrue(say("left in the air at $c"), t.beyond(c.x, c.z) < 0.002f) }
            fun over(r: RockMesh) = (0 until r.rock).filter { f -> (0..2).all { r.pos[f * 9 + it * 3 + 1] > 0.07f } }.map { f -> r.pos.copyOfRange(f * 9, f * 9 + 9).toList() }
            assertEquals(say("rock above"), over(m.mesh), over(q))
            for ((a, b) in ways(m.level)) { val c = m.level.rope(a.key, b.key); for (i in 0..50) { val r = c.at(i / 50f); if (r.y < Spill.CUT + 0.035f) for (f in s) assertTrue(say("rope ${a.key}-${b.key}"), p(f * 3).to(r) > 0.008f) } }
            for (l in m.level.ledges) for (f in s) { val c = p(f * 3); assertFalse(say("over ${l.key}: $c"), hypot(c.x - l.at.x, c.z - l.at.z) < 0.05f && c.y > l.at.y - 0.004f) }
            for (y in Sky.values()) assertEquals(say("$y"), q.count, w.bands(y).size)
        }
        // Nothing hangs lower than what lies below; a surface larger than the foot, or none known, changes nothing.
        val shallow = m.standing(Tabletop(TABLES[0].second.rim, -0.05f)).mesh; val deep = (1 until shallow.pos.size step 3).minOf { shallow.pos[it] }; assertTrue(m.name("onto the ground: $deep"), deep >= -0.0501f)
        assertSame(m.mesh, m.standing(null).mesh); assertSame(m.mesh, m.standing(Tabletop(box(-2f, -2f, 2f, 2f))).mesh)
    }

    /** The outline found by asking a scan is the surface asked about, to one step. */
    @Test fun test_outline_traced_from_a_scan() {
        fun near(a: Tabletop, name: String, on: (Float, Float) -> Boolean) { for (i in -34..34) for (j in -34..34) { val x = i * 0.02f; val z = j * 0.02f; val d = a.beyond(x, z); if (abs(d) > 0.045f) assertEquals("$name at $x $z: $d", on(x, z), d < 0) } }
        for ((n, t) in TABLES) { val on = { x: Float, z: Float -> t.beyond(x, z) < 0f }; near(Tabletop.trace { x, z -> on(x, z) }!!, n, on) }
        val el = { x: Float, z: Float -> x in -0.5f..0.5f && z in -0.4f..0.2f && !(x > 0.1f && z > -0.1f) }; near(Tabletop.trace(holds = el)!!, "an L", el)
        assertNull(Tabletop.trace { _, _ -> false }); assertTrue(Tabletop.trace { _, _ -> true }!!.beyond(0.6f, 0.6f) < 0f)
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
        private fun box(x0: Float, z0: Float, x1: Float, z1: Float) = floatArrayOf(x0, z0, x1, z0, x1, z1, x0, z1)
        /** 1.2 x 0.6 m with the mountain near the front edge, the same near a corner, and a round one 0.8 m wide. */
        val TABLES = listOf("edge" to Tabletop(box(-0.60f, -0.45f, 0.60f, 0.15f), -0.72f), "corner" to Tabletop(box(-0.95f, -0.42f, 0.25f, 0.18f), -0.72f),
            "round" to Tabletop(FloatArray(48) { val a = it / 2 * 2 * Math.PI / 24; (if (it % 2 == 0) 0.4 * Math.cos(a) else 0.4 * Math.sin(a) - 0.05).toFloat() }, -0.72f))
        /** Ledges the pages hide from the first view on purpose. */
        private val hidden = setOf("hollow", "notch", "shelter")
        private fun lips(m: Massif) = m.level.ledges.map { it.at }
        fun ways(v: Level) = v.legs.indices.flatMap { i -> val from = if (i == 0) v.camp.key else v.legs[i - 1].goal; (listOf(from) + v.legs[i].way).zipWithNext { a, b -> v.ledge(a) to v.ledge(b) } }
    }
}
