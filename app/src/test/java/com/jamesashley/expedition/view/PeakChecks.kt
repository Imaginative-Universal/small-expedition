package com.jamesashley.expedition.view

import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.figure.Paints
import com.jamesashley.expedition.figure.Rig
import com.jamesashley.expedition.figure.Sxm
import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.sim.Cue
import com.jamesashley.expedition.sim.CueKind
import com.jamesashley.expedition.sim.Ground
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.P3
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

    /** On a table that ends under the foot, the snow over its edge is one hanging piece of its own, and no facet is lost. */
    @Test fun layers_overAnEdge_hangTheSnow_andKeepEveryFacet() {
        val (l, r) = rocks.first(); val s = r.standing(com.jamesashley.expedition.terrain.Tabletop(floatArrayOf(-0.6f, -0.45f, 0.27f, -0.45f, 0.27f, 0.17f, -0.6f, 0.17f))); assertTrue(s.mesh !== r.mesh)
        val sawn = Layers.saw(s.mesh, l, s.snow); val hung = sawn.pieces.filter { it.hang }; assertTrue(hung.isNotEmpty() && hung.minOf { it.lo } < -0.03f)
        assertEquals((0 until sawn.mesh.count).toList(), sawn.pieces.flatMap { it.facets.toList() }.sorted()); val seen = sawn.from.toSet()
        // Only what has no size may be missing.
        for (f in 0 until s.mesh.count) if (f !in seen) {
            val o = f * 9; val q = s.mesh.pos; val ux = q[o + 3] - q[o]; val uy = q[o + 4] - q[o + 1]; val uz = q[o + 5] - q[o + 2]; val vx = q[o + 6] - q[o]; val vy = q[o + 7] - q[o + 1]; val vz = q[o + 8] - q[o + 2]
            val x = uy * vz - uz * vy; val y = uz * vx - ux * vz; val z = ux * vy - uy * vx; assertTrue("facet $f", x * x + y * y + z * z < 1e-13f)
        }
        val a = FloatArray(5); for (p in hung) { Rise.sit(p, 0f, 1f, a); assertEquals(1f, a[3], 0f); assertEquals(1f, a[4], 0f); Rise.sit(p, -0.2f, 0.5f, a); assertEquals(1f, a[3], 0f); assertEquals(0.5f, a[4], 0f) }
        assertTrue(Layers.saw(r.mesh, l).pieces.none { it.hang })
    }

    /** The colours of the eight are their own, but as light as the terrain says: all contrast stays. */
    /** The open palm is shown as an open palm, the pull as a pull; a pinch only where a pinch is wanted. */
    @Test fun guide_everyCue_showsItsOwnGesture() {
        val a = P3(0f, 1f, 0f); val b = P3(.2f, 1.1f, 0f); fun g(flat: Boolean, to: P3 = b) = Cue(CueKind.GhostHand, a, to, flat)
        assertEquals(Act.Carry, Signs.act(g(true), false, true)); assertEquals(Act.Bring, Signs.act(g(true), true, true)); assertEquals(Act.Fetch, Signs.act(g(true), false, false))
        assertEquals(Act.Tie, Signs.act(g(false), false, true)); assertEquals(Act.Pull, Signs.act(g(false, a + P3(0f, -.05f, 0f)), false, false)); assertEquals(Act.Hold, Signs.act(Cue(CueKind.Rope, a), false, false)); assertEquals(Act.Pull, Signs.act(Cue(CueKind.Rope, a, b), false, false))
        val hangs = a + P3(0f, .08f, 0f); assertEquals(Act.Pull, Signs.act(Cue(CueKind.Anchor, a, hangs), false, true)); assertEquals(Act.Fetch, Signs.act(Cue(CueKind.Anchor, a, hangs, true), false, false))
        for (k in listOf(CueKind.Coil, CueKind.Anchor, CueKind.Look)) assertEquals(null, Signs.act(Cue(k, a), false, true)); assertEquals(null, Signs.act(null, true, true))
    }
    /** Seen from the eye no two parts of the hand lie over each other in any pose: the areas of its layers add up to the area they cover. */
    @Test fun guide_noPartOfTheHand_showsThroughAnother() {
        val all = Guide.reckon(); assertEquals(Guide.SHEETS, all.size)
        for (p in 0 until 6) {
            val n = 700; val hits = ByteArray(n * n); var sum = 0.0
            for (l in 0 until Guide.LAYERS) { val s = all[p * Guide.LAYERS + l]
                for (q in 0 until s.size / Guide.QUAD) for (h in 0..1) { val o = q * Guide.QUAD; val k = if (h == 0) intArrayOf(0, 1, 2) else intArrayOf(0, 2, 3)
                    val x = FloatArray(3) { (s[o + k[it] * 4] + .16f) * 2000f }; val y = FloatArray(3) { (s[o + k[it] * 4 + 1] + .17f) * 2000f }; val w = (x[1] - x[0]) * (y[2] - y[0]) - (x[2] - x[0]) * (y[1] - y[0]); if (w == 0f) continue; sum += kotlin.math.abs(w) / 2.0
                    fun e(i: Int, j: Int, px: Float, py: Float) = ((x[j] - x[i]) * (py - y[i]) - (y[j] - y[i]) * (px - x[i])) * if (w > 0) 1f else -1f
                    for (py in y.minOrNull()!!.toInt()..y.maxOrNull()!!.toInt()) for (px in x.minOrNull()!!.toInt()..x.maxOrNull()!!.toInt()) { val cx = px + .5137f; val cy = py + .4731f; if (e(0, 1, cx, cy) > .001f && e(1, 2, cx, cy) > .001f && e(2, 0, cx, cy) > .001f) { val i = py * n + px; hits[i]++; org.junit.Assert.assertTrue("pose $p layer $l covers a place twice", hits[i] < 2) } } } }
            val covered = hits.count { it > 0 }.toDouble(); assertEquals("pose $p", covered, sum, covered * 0.02)
        }
    }

    /** Nothing before it: at both ends the fingertips are within a centimetre of the thing's edge, in depth too, and the wrist is nearer to the eye than they are. */
    @Test fun reach_withoutRock_touchesTheThing_andLeansToThePlayer() {
        val eye = P3(0f, 1.5f, 0f); val rim = FloatArray(16) { i -> val a = i / 2 * 0.7854f; if (i % 2 == 0) .06f * kotlin.math.cos(a) else .05f * kotlin.math.sin(a) }; val none = Reach.Front(FloatArray(0), P3(0f, 1.05f, -.75f), 0f, eye)
        for (flat in listOf(false, true)) for (a in listOf(Reach.Touch(P3(-.2f, 1.15f, -.7f), .024f), Reach.Touch(P3(-.2f, 1.15f, -.7f), .03f, rim))) { val b = Reach.Touch(P3(.2f, 1.4f, -.8f), .03f, rim); val o = Reach.Pose()
            val p = Reach.plan(flat, true, a, b, .03f, eye, Guide.HAND, emptyList(), none)
            for ((go, t) in listOf(0f to a, 1f to b)) { assertEquals(1f, p.pull(go), 0f); Reach.pose(o, p, flat, go, 0f, eye, Guide.HAND); val w = if (t.wide) p.from + p.spin else p.from; val tip = P3(o.px, o.py, o.pz)
                assertTrue("$flat $go", tip.to(t.edge(o, kotlin.math.cos(w), kotlin.math.sin(w), eye.y < t.at.y)) < .01f); assertTrue("$flat $go", eye.to(tip + P3(o.ax, o.ay, o.az) * .1f) < eye.to(tip) - .03f) } }
    }

    /** They greet for a moment; then help is not held back, whatever they do on the hand. */
    @Test fun guide_whileTheyPlayOnTheHand_waitsForAMomentOnly() {
        val a = com.jamesashley.expedition.figure.Aboard.values()
        for (m in a) assertEquals("$m", m.name !in setOf("Greet", "Show", "Doze"), Signs.free(m, 0f))
        for (m in a) { org.junit.Assert.assertTrue("$m", Signs.free(m, Signs.HELP)); assertEquals("$m", Signs.free(m, 0f), Signs.free(m, Signs.HELP - 0.1f)) }
    }

    /** The snow over a table's edge is up before the foot's snow leaves the edge, and comes down only when that is there. */
    @Test fun hang_overAnEdge_neverHangsAlone() {
        for (i in 0..300) { val t = i / 100f; if (Rise.hang(t, 1f) > 0f) org.junit.Assert.assertTrue(Rise.ground(t) >= 0.999f) }
        for (i in 0..100) { val away = i / 100f; if (Rise.hang(Rise.LONG, away) > 0f) assertEquals(1f, com.jamesashley.expedition.kit.scene.smooth(away * 4f), 1e-6f) }
        assertEquals(1f, Rise.hang(Rise.LONG, 1f), 0f)
    }

    @Test fun looks_everyLevel_keepTheLightOfTheirSky_andDiffer() {
        fun light(c: FloatArray, o: Int) = 0.2126f * c[o] + 0.7152f * c[o + 1] + 0.0722f * c[o + 2]
        val all = Pages.all.map { it.level }; val seen = ArrayList<FloatArray>()
        for (l in all) for (sky in Sky.values()) {
            val own = Tint().set(sky, l.id).rgb; val plain = Tint().set(sky).rgb
            for (p in listOf(Paint.STONE, Paint.SNOW)) for (b in 0..3) { val o = (p.ordinal * 4 + b) * 3; // But for the storm on 8 and the nights, darker on purpose.
                val want = light(plain, o) * Looks.dim(l.id, sky, p.ordinal, b); assertEquals("${l.id} $sky $p $b", want, light(own, o), want * 0.06f) }
            if (sky == l.sky) seen += own
        }
        fun far(a: FloatArray, b: FloatArray): Float { var d = 0f; for (p in listOf(Paint.STONE, Paint.SNOW)) for (n in 0..2) for (c in 0..2) { val o = (p.ordinal * 4 + n) * 3 + c; d += kotlin.math.abs(Math.pow(a[o].toDouble(), 1 / 2.2) - Math.pow(b[o].toDouble(), 1 / 2.2)).toFloat() }; return d / 18 }
        for (i in seen.indices) for (j in 0 until i) { val d = far(seen[i], seen[j]); assertTrue("${all[i].id} and ${all[j].id}: $d", d > 0.03f) }
    }

    @Test fun looks_freeClimb_keepTheLightOfTheirSky_andNeverTwiceRunning() {
        fun light(c: FloatArray, o: Int) = 0.2126f * c[o] + 0.7152f * c[o + 1] + 0.0722f * c[o + 2]
        for (k in Looks.FREE until Looks.FREE + Looks.families) for (sky in Sky.values()) { val own = Tint().set(sky, k).rgb; val plain = Tint().set(sky).rgb
            for (p in listOf(Paint.STONE, Paint.SNOW)) for (b in 0..3) { val o = (p.ordinal * 4 + b) * 3; val want = light(plain, o) * Looks.dim(k, sky, p.ordinal, b); assertEquals("$k $sky $p $b", want, light(own, o), want * 0.06f) } }
        for (seed in 1..40) for (stage in 1..12) { val a = com.jamesashley.expedition.levels.Free.standIn(seed + stage).level; val b = com.jamesashley.expedition.levels.Free.standIn(seed + stage + 1).level; assertTrue("$seed $stage", Looks.key(a) != Looks.key(b)) }
    }

    @Test fun pieces_everyLevel_holdEveryFacetOnce_andStayUnderTheUpload() {
        for ((l, r) in rocks) for (m in listOf(r.mesh, r.cloud)) {
            val all = Cutter.cut(m, l); val seen = IntArray(m.count); for (p in all) for (f in p.facets) seen[f]++
            assertTrue("${l.id}", seen.all { it == 1 }); assertTrue(all.all { it.facets.size in 1..Cutter.MOST })
            println("level ${l.id}: ${m.count} facets, ${all.size} pieces: ${all.groupBy { it.part }.map { (k, v) -> "$k ${v.size} (${v.sumOf { it.facets.size }})" }}")
        }
    }

    /** At a table's edge the sheet the rock comes up through ends with the foot and with the table: it ran on along the edge to 75 cm, a white spike. */
    @Test fun riseDrift_atATablesEdge_endsWithTheFootAndTheTable() {
        val n = 72; val cz = 0.03f; var cut = 0
        for ((l, r) in rocks) for (w in listOf(0.27f, 1.2f)) {
            val top = com.jamesashley.expedition.terrain.Tabletop(floatArrayOf(-1.2f, -.45f, w, -.45f, w, .17f, -1.2f, .17f)); val o = r.standing(top) ?: continue; val s = Layers.saw(o.mesh, l, o.snow)
            val line = Hem.outline(s.mesh, s.pieces, n, cz); val all = Hem.reach(s.mesh, s.pieces); val d = Hem.drift(s.mesh, s.pieces, line, cz, top)
            for (i in 0 until n) { val c = kotlin.math.cos(6.2831855f * i / n); val z = kotlin.math.sin(6.2831855f * i / n); if (line[i] <= 0f) cut++
                var foot = 0.75f; while (foot > 0f && Hem.at(all, c * foot, cz + z * foot) < 0.5f) foot -= 0.004f
                assertTrue("${l.id} $w $i: ${d[i]} of $foot", d[i] <= maxOf(foot, line[i]) * 1.05f + 0.005f); assertTrue("${l.id} $w $i over the edge", top.beyond(c * d[i], cz + z * d[i]) < 0f) }
        }
        assertTrue("$cut directions over an edge", cut >= 5 * rocks.size)
    }

    /** Sinking, a ledge leaves nothing of its rim behind in the rock: that lay on the ground as an empty outline. */
    @Test fun ledges_theBareRimRoundTheirTop_goesWithThem() {
        for ((l, r) in rocks) { val m = r.mesh; for (p in Cutter.cut(m, l)) if (p.part <= Part.Main) for (f in p.facets) if (m.paint[f].toInt() == Paint.STONE.ordinal) for (a in l.ledges) {
            val hs = (0..2).map { m.pos[f * 9 + 1 + it * 3] - a.at.y }; if (hs.any { abs(it) > Cutter.RIM } || hs.max() > 0.001f) continue
            val x = (m.pos[f * 9] + m.pos[f * 9 + 3] + m.pos[f * 9 + 6]) / 3 - a.at.x; val z = (m.pos[f * 9 + 2] + m.pos[f * 9 + 5] + m.pos[f * 9 + 8]) / 3 - a.at.z; val o = a.out.unit(); val u = abs(x * o.z - z * o.x); val v = x * o.x + z * o.z
            assertTrue("${l.id} ${a.key} keeps a facet of its rim in the rock", u > 0.08f || v < -0.07f || v > 0.064f) } }
    }

    /** Expedition 2's gully stays dark in the far third; elsewhere the far rock has no deep tone. */
    @Test fun depth_theGullyOfTwo_staysDark() {
        for ((l, r) in rocks) if (l.id == 2 || l.id == 4) { val m = r.mesh; val was = r.bands(l.sky); val cut = Cutter.cut(m, l); val now = Depth.bands(m, was, l.sky, cut, l); val far = Depth.far(m)
            val deep = cut.filter { it.part in Part.Left..Part.Main }.flatMap { it.facets.toList() }.count { m.paint[it].toInt() == Paint.STONE.ordinal && (m.pos[it * 9 + 2] + m.pos[it * 9 + 5] + m.pos[it * 9 + 8]) / 3 < far && was[it].toInt() == com.jamesashley.expedition.terrain.Tones.DEEP && now[it].toInt() == com.jamesashley.expedition.terrain.Tones.DEEP }
            if (l.id == 2) assertTrue("$deep", deep > 20) else assertEquals(0, deep) }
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
    }

    @Test fun rise_everyPiece_startsAtNothingAndEndsWhole() {
        val a = FloatArray(5)
        for ((l, r) in rocks) for (p in Layers.saw(r.mesh, l).pieces) {
            Rise.at(p, 0f, a); assertEquals("${l.id} ${p.part} ${p.order}", 0f, a[4], 1e-6f)
            Rise.at(p, Rise.LONG, a); val whole = floatArrayOf(p.pivot.x, p.pivot.y, p.pivot.z, 1f, 1f)
            for (k in 0..4) assertEquals("${l.id} ${p.part} ${p.order} $k", whole[k], a[k], 1e-4f)
        }
        assertEquals(1f, Rise.party(Rise.LONG), 0f)
    }

    /** On a real table nothing may be seen under it, and what is over it is the finished rock, not a squashed one. */
    @Test fun rise_everyLevel_nothingUnderTheGround_andWhatShowsIsTheFinishedRock() {
        val a = FloatArray(5)
        for ((l, r) in rocks) for (m in listOf(r.mesh, r.cloud)) for (p in Layers.saw(m, l).pieces) if (!p.ground) for (i in 1..29) {
            val t = i / 10f; Rise.at(p, t, a); if (a[4] <= 0f) continue
            val low = a[1] + (p.lo - p.pivot.y) * a[4]; val high = a[1] + (p.hi - p.pivot.y) * a[4]; val d = Rise.drop(t, p.top)
            assertTrue("${l.id} ${p.part} $t: $low", low >= minOf(p.lo, 0f) - 1e-5f); assertEquals("${l.id} ${p.part} $t", p.hi + d, high, 1e-5f)
            if (p.lo + d >= 0f) assertEquals("${l.id} ${p.part} $t", 1f, a[4], 1e-3f)
        }
    }

    /** Sawing loses no rock and leaves no facet across a layer's edge. */
    @Test fun layers_everyLevel_keepTheWholeSkin() {
        fun area(m: RockMesh): Double { var s = 0.0; for (f in 0 until m.count) { val o = f * 9; val p = m.pos; val ax = p[o + 3] - p[o]; val ay = p[o + 4] - p[o + 1]; val az = p[o + 5] - p[o + 2]; val bx = p[o + 6] - p[o]; val by = p[o + 7] - p[o + 1]; val bz = p[o + 8] - p[o + 2]; val x = ay * bz - az * by; val y = az * bx - ax * bz; val z = ax * by - ay * bx; s += kotlin.math.sqrt((x * x + y * y + z * z).toDouble()) / 2 }; return s }
        for ((l, r) in rocks) for (m in listOf(r.mesh, r.cloud)) {
            val s = Layers.saw(m, l); assertEquals("${l.id}", area(m), area(s.mesh), area(m) * 1e-4); val seen = IntArray(s.mesh.count); for (p in s.pieces) for (f in p.facets) seen[f]++
            assertTrue("${l.id}", seen.all { it == 1 }); assertTrue(s.pieces.all { it.facets.size in 1..Cutter.MOST }); for (p in s.pieces) if (p.layer) assertTrue("${l.id} ${p.order}: ${p.lo} ${p.hi}", p.hi - maxOf(p.lo, 0f) <= Cutter.THICK + 1e-4f)
            println("level ${l.id}: ${m.count} facets sawn into ${s.mesh.count}, ${s.pieces.size} pieces, ${s.pieces.count { it.ground }} of them ground")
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
        for ((_, r) in rocks) Scenery.card(pen, r.mesh, true)
        Scenery.peg(pen); Scenery.cloud(pen, 180f, 1, false); Scenery.cloud(pen, 180f, 0, true); Scenery.lightning(pen); Scenery.rays(pen); assertTrue("$n", n > 100)
    }

    /** Under 68 frames a second for three seconds: the first step; three more: the second, and no third; a good second in between counts anew. */
    @org.junit.Test fun thriftTakesTwoSteps() {
        val said = ArrayList<String>(); val log = Thrift.note; Thrift.note = { said += it }
        Thrift.set(false); var now = 1_000_000_000L; fun run(seconds: Float, fps: Int) { repeat((seconds * fps).toInt()) { now += 1_000_000_000L / fps; Thrift.tick(now, 72f) } }
        try {
            run(5f, 72); org.junit.Assert.assertEquals(0, Thrift.step); run(1.5f, 60); run(3f, 72); run(1.5f, 60); org.junit.Assert.assertEquals("a good second between", 0, Thrift.step)
            run(5f, 72); run(3.3f, 60); org.junit.Assert.assertEquals(1, Thrift.step); org.junit.Assert.assertTrue(Thrift.on)
            run(5f, 72); org.junit.Assert.assertEquals("it stays", 1, Thrift.step); run(3.3f, 60); org.junit.Assert.assertEquals(2, Thrift.step); run(9f, 40); org.junit.Assert.assertEquals(2, Thrift.step)
            org.junit.Assert.assertEquals("one line a step", 2, said.size)
        } finally { Thrift.set(false); Thrift.note = log }
    }

    /** Two sheets are as dark as ten where they all lie on one another. */
    @org.junit.Test fun twoSheetsAreAsDark() = org.junit.Assert.assertEquals(Math.pow(1.0 - Contact.THIN, Contact.SHEETS.toDouble()), Math.pow(1.0 - Contact.THICK, Contact.FEW.size.toDouble()), 0.01)

    /** The snow that waits never reaches over the outline of the foot (0.88 by 0.50 m), which a table is asked to hold. */
    @org.junit.Test fun swellStaysInTheFoot() {
        for (i in 0 until Swell.DRIFTS) { var most = 0f; val x = ArrayList<Float>(); val z = ArrayList<Float>(); Swell.draw(com.jamesashley.expedition.kit.scene.Pen { p, _ -> for (k in 0..3) { x += p[k * 3]; z += p[k * 3 + 2] } }, i, FloatArray(12) { 1f }, com.jamesashley.expedition.sim.Sky.Dawn)
            for (n in 0..600) { val w = Swell.wide(i, n / 60f); for (k in x.indices) { val a = (Swell.x(i) + x[k] * w) / 0.44f; val b = (Swell.z(i) + z[k] * w) / 0.25f; most = maxOf(most, a * a + b * b) } }
            org.junit.Assert.assertTrue("drift $i reaches $most", most <= 1f) }
    }

    /** The light on the find: whole for two seconds, then gone. */
    @org.junit.Test fun praiseLastsTwoSeconds() { var whole = 0; for (n in 0..600) if (Praise.at(n / 100f) >= 0.999f) whole++; org.junit.Assert.assertTrue("$whole", whole in 198..212); org.junit.Assert.assertEquals(0f, Praise.at(0f), 0f); org.junit.Assert.assertEquals(0f, Praise.at(3.3f), 0f) }

    private val board = com.jamesashley.expedition.terrain.Tabletop(floatArrayOf(-.72f, -.42f, .62f, -.42f, .62f, .36f, -.72f, .36f), -.3f)
    private val home = com.jamesashley.expedition.sim.Stand(com.jamesashley.expedition.sim.P3(0f, 0f, 0f), 0f, com.jamesashley.expedition.sim.Base.Top); private val foot = FloatArray(72) { 0.25f }

    /** Snow and ice lie on the table or fall outside its edge: nothing hangs in the air beyond it, nothing goes under its top or lower than what lies below. */
    @org.junit.Test fun litterKeepsToTheTable() {
        val l = Litter(home, board, foot, 0.03f); var drawn = 0; var fell = 0; var most = 0; val tone = FloatArray(9) { 1f }
        val pen = com.jamesashley.expedition.kit.scene.Pen { p, _ -> for (k in 0..3) { val x = p[k * 3]; val y = p[k * 3 + 1]; val off = board.beyond(x, p[k * 3 + 2]); drawn++; if (off > 0.05f && y < -0.02f) fell++
            org.junit.Assert.assertTrue("under the table's top: $off, $y", y > -0.012f || off > -0.03f); org.junit.Assert.assertTrue("lower than the floor: $y", y > -0.36f) } }
        for (n in 0 until 900) { if (n == 60 || n == 400) l.smash(0.1f, 0.3f, 0.05f); l.wind(if (n < 500) 1f else 0f, true, 1 / 60f); l.draw(pen, tone, 1 / 60f, 1f); most = maxOf(most, l.wisps) }
        org.junit.Assert.assertTrue("$drawn drawn, $fell over the edge, $most at once", drawn > 1000 && fell > 50 && most in 10..Litter.WISPS); org.junit.Assert.assertEquals("it goes when the wind has dropped", 0, l.wisps)
    }

    /** The long shadow ends with the table, near the foot where no edge is known, and draws in as the sun climbs. */
    @org.junit.Test fun shadowEndsWithTheTable() {
        val m = one0().second.mesh; val u = Umbra(m, com.jamesashley.expedition.sim.Sky.Dawn, 0.03f); val sum = FloatArray(2)
        u.fit(foot, board); for (i in 0 until Umbra.ROUND) for ((k, q) in floatArrayOf(Umbra.LONGEST, 0.8f).withIndex()) { val r = u.reach(i, q); sum[k] += r; val a = 6.2831855f * i / Umbra.ROUND; org.junit.Assert.assertTrue("direction $i: $r", board.beyond(kotlin.math.cos(a) * r, 0.03f + kotlin.math.sin(a) * r) <= 0.002f) }
        org.junit.Assert.assertTrue("${sum[0]} then ${sum[1]}", sum[0] > sum[1] * 1.05f); u.fit(foot, null); for (i in 0 until Umbra.ROUND) org.junit.Assert.assertTrue(u.reach(i, Umbra.LONGEST) <= 0.25f + Litter.NEAR + 1e-4f)
    }
    /** k18: on 5 the last rope ended in the air, for the still ropes were measured for a larger mesh than theirs. */
    @org.junit.Test fun stillRopesFitTheirMesh() {
        var knot = 0; val pen = Pen { _, _ -> knot++ }; pen.paint(Paint.ROPE); pen.ball(0f, 0f, 0f, 0.003f, 0.003f, 0.003f, 5, 2)
        for (n in 1..14) for (long in floatArrayOf(0.12f, 0.35f, 0.62f)) { val piece = Cords.piece(n * long, n, PeakView.STILL); val laid = if (n <= Cords.FEW) Cords.ON_SNOW else 1
            val quads = n * ((kotlin.math.ceil(long / piece).toInt().coerceIn(3, Cords.MAX_PIECES) + 2 * laid) * Cords.SIDES + 2 * knot); assertTrue("$n ropes of $long m: $quads", quads <= PeakView.STILL) }
    }
    @org.junit.Test fun oneBlockHoldsAllUploads() {
        val ms = 1_000_000L; Hold.reset()
        Hold.after(20 * ms, true, 1000 * ms); org.junit.Assert.assertTrue("a quick one holds nobody", Hold.open(1000 * ms))
        Hold.after(500 * ms, false, 1000 * ms); org.junit.Assert.assertFalse(Hold.open(1199 * ms)); org.junit.Assert.assertTrue(Hold.open(1200 * ms))
        // Refused again: longer each time, up to 800 ms.
        Hold.after(500 * ms, false, 2000 * ms); org.junit.Assert.assertFalse(Hold.open(2399 * ms)); org.junit.Assert.assertTrue(Hold.open(2400 * ms))
        for (i in 0..3) Hold.after(500 * ms, false, 3000 * ms); org.junit.Assert.assertTrue("never more than 800 ms", Hold.open(3800 * ms))
        Hold.after(1 * ms, true, 4000 * ms); Hold.after(150 * ms, true, 5000 * ms); org.junit.Assert.assertTrue("taken: short again", Hold.open(5200 * ms)); Hold.reset()
    }
    private fun one0() = rocks.first()
}
