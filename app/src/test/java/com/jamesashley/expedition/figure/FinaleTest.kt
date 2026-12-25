package com.jamesashley.expedition.figure

import com.jamesashley.expedition.figure.CastTest.Fake
import com.jamesashley.expedition.figure.CastTest.Man
import com.jamesashley.expedition.sim.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.max
import kotlin.math.sqrt

/** The little scenes on the summit: each is played through, nobody falls off or stands in another, and all of it ends when something calls. */
class FinaleTest {
    private val dt = 1f / 72f
    private class Top(override val at: P3) : Anchor { override val id = 1; override val key = "top"; override val kind = AnchorKind.Stone; override val normal = P3.UP; override val real = false; override val flag = 1; override val planted = true }
    private val finds = listOf("", "mitten", "campfire", "mitten", "rope end", "lantern", "ski", "campfire", "ski")
    /** A summit just won on expedition [id], whose ledge looks [turn] radians aside. On 8 they stand on a palm. */
    private fun won(id: Int, turn: Float = 0f, seconds: Float = 60f, who: (Int) -> Boolean = { true }): Pair<Fake, Cast> {
        val s = kotlin.math.sin(turn); val k = kotlin.math.cos(turn); val palm = id == 8
        val men = (if (palm) PastimeTest.party() else PastimeTest.party().take(6)).filter { who(it.id) }.map { m -> val a = m.at; Man(m.id, if (palm) ClimberState.Ride else ClimberState.Wait, P3(k * a.x + s * a.z, 0f, -s * a.x + k * a.z)) }
        val r = Fake(men); r.level = Level(id, "", emptySet(), Sky.Dawn, 1, listOf(LedgeSpec("top", P3.ZERO, P3(s, 0f, k))), emptyList(), listOf(Leg("top", 1f, emptyList())), 0f, if (id in 1..8) Find(finds[id], if (palm) "elsewhere" else "top") else null); r.anchors = listOf(Top(P3.ZERO)); r.phase = Phase.Done
        if (palm) r.palm = Palm(0, P3.ZERO, P3.UP, 1f, men.size, false)
        r.result = Result(1, BooleanArray(7) { i -> men.any { it.id == i } }, 0.5f, seconds, false); return r to Cast(Kit.rigs)
    }
    private fun Cast.tick(r: Run) = step(r, dt, 0f, 0.05f, 0.6f)
    private fun Cast.until(r: Run, s: Float) { var t = 0f; while (t < s) { t += dt; tick(r) } }

    /** Every ledge gives at least this much room (terrain/Shape.kt), mm: to both sides, to the front. */
    private val side = 62f; private val front = 41f
    @Test fun step_everySummit_growsAtOnceAndPlaysBeforeTheCard() {
        for (id in (1..7) + listOf(0)) for (turn in listOf(-1.18f, -0.8f, -0.4f, 0f, 0.4f, 0.8f, 1.18f)) for (won in if (id == 0) listOf(60f, 60.1f, 60.2f) else listOf(60f)) {
            val (r, c) = won(id, turn, won); var t = 0f; var from = -1f; var to = -1f; var close = 9f; var pair = ""; var brush = 0f; var tight = false; var out = -99f; var glad = 0; var grown = -1f; var step = 0f
            while (t < 12f) { t += dt; c.tick(r); if (c.scene > 0 && from < 0f) from = t; if (from > 0f && c.scene == 0 && to < 0f) to = t; if (grown < 0f && c.figures.all { it.id == 6 || it.big == 1.5f }) grown = t
                if (c.sceneT > -0.4f && from > 0f) for (m in r.climbers) { val f = c.figures[m.id]; val u = (f.x * kotlin.math.cos(turn) - f.z * kotlin.math.sin(turn)) * 1000f; val v = (f.x * kotlin.math.sin(turn) + f.z * kotlin.math.cos(turn)) * 1000f; out = max(out, max(kotlin.math.abs(u) - side, max(v - front, -23f - v)))
                    for (o in r.climbers) if (o.id > m.id && kotlin.math.abs(f.y - c.figures[o.id].y) < 0.022f) { val g = c.figures[o.id]; val d = sqrt((f.x - g.x) * (f.x - g.x) + (f.z - g.z) * (f.z - g.z)); if (c.sceneT < 0.15f) { if (d < 0.0115f) tight = true } else if (d < close) { close = d; pair = "${Rig.NAMES[m.id]} and ${Rig.NAMES[o.id]} at ${c.sceneT}" } } }
                if (tight) brush += dt; tight = false; if (to > 0f && c.figures.any { it.cheer > 0f }) glad++ }
            val say = "$id at $won, ledge turned $turn"; assertTrue("$say: began at $from", from < 0.1f); assertTrue("$say: over at $to", to in 4.5f..6.1f); assertTrue("$say: grown at $grown", grown in 0.4f..1.1f)
            // At the end everybody has their own piece of the view, and all is as big as it was.
            val a = r.climbers.map { c.figures[it.id] }.sortedBy { it.x }; step = a.zipWithNext { p, q -> (q.x - p.x) * 1000f }.min(); assertTrue(a.all { it.big == 1.5f })
            println("$say: over at ${"%.1f".format(to)} s, nearest ${"%.1f".format(close * 1000)} mm $pair, side by side ${"%.1f".format(step)} mm"); assertTrue("$say: $out mm off the ledge", out <= -0.9f)
            assertTrue("$say: for $brush s two are in each other as they run to their places", brush < 0.25f)
            assertTrue("$say: $pair ${close * 1000} mm apart", close > (if (id == 0) 0.0115f else 0.0145f)); assertTrue("$say: $step mm side by side", step > 13f); if (id > 0) assertEquals("$say: cheers after it", id != 4 && id != 6, glad > 0)
        }
    }

    /** While they show it: how much of a face is behind somebody else's hood, as the player sees it, over all six and the worst of them. */
    @Test fun step_showing_noFaceBehindAnother() {
        for (id in 1..7) for (turn in listOf(-1.18f, -0.8f, -0.4f, 0f, 0.4f, 0.8f, 1.18f)) { val (r, c) = won(id, turn); while (c.sceneT < 2.2f) c.tick(r); val f = c.figures.filter { it.id < 6 }
            val at = f.map { val o = Bone.Head.ordinal * 12; val u = 7f * Kit.rigs[it.id].size; P3(it.bones[o + 3] + it.bones[o + 1] * u, it.bones[o + 7] + it.bones[o + 5] * u, it.bones[o + 11] + it.bones[o + 9] * u) }; val eye = P3(0f, 0.05f, 0.6f); var worst = 99f; var who = ""
            for (i in f.indices) for (j in f.indices) if (i != j && at[j].to(eye) < at[i].to(eye) - 0.002f) { val a = (at[i] - eye).unit(); val b = (at[j] - eye).unit(); val d = a.to(b) * 600f; if (d < worst) { worst = d; who = "${Rig.NAMES[f[i].id]} behind ${Rig.NAMES[f[j].id]}" } }
            // A face is 18 mm wide on the summit, and a hood 24.
            assertTrue("$id turned $turn: $who, $worst mm", worst > (if (kotlin.math.abs(turn) > 1f) 11f else 15f)) }
    }

    /** Behind the party there is the flag, and nobody stands in what was found, before the scene or in it. */
    @Test fun step_flagAndFind_nobodyStandsInThem() {
        for (id in 1..7) for (turn in listOf(-1.18f, -0.8f, -0.5f, 0f, 0.5f, 0.8f, 1.18f)) { val (r, c) = won(id, turn); val res = r.result; r.result = null; r.phase = Phase.Climb; r.leg = 1; c.until(r, 1f); val s = kotlin.math.sin(turn); val k = kotlin.math.cos(turn); val x = k * c.findU + s * c.findV; val z = -s * c.findU + k * c.findV
            fun check(w: String, least: Float) { for (m in r.climbers) { val f = c.figures[m.id]; val d = sqrt((f.x - x) * (f.x - x) + (f.z - z) * (f.z - z)); assertTrue("$id, $turn, $w: ${Rig.NAMES[m.id]} ${d * 1000} mm from the find", d > least)
                val px = -0.026f * s; val pz = -0.026f * k; val e = sqrt((f.x - px) * (f.x - px) + (f.z - pz) * (f.z - pz)); if (w == "scene") assertTrue("$id, $turn: ${Rig.NAMES[m.id]} ${e * 1000} mm from the pole", e > 0.013f) } }
            check("waiting", 0.021f); r.result = res; r.phase = Phase.Done; c.until(r, 1.45f); check("scene", 0.0165f) }
    }

    /** While the light is on it: high over everybody's head, held by one, and nobody else's hat before the light's disc. */
    @Test fun step_everyFind_isAloneOverAllHeads() {
        for (id in 1..7) for (turn in listOf(-0.8f, 0f, 0.8f)) { val (r, c) = won(id, turn); while (c.sceneT < 0.9f) c.tick(r)
            while (c.sceneT < 2.6f) { c.tick(r); val s = c.shown!!; val up = c.figures.filter { it.id < 6 }.sortedByDescending { it.y }; val heads = up.map { val o = Bone.Head.ordinal * 12; it to it.bones[o + 7] + 0.013f * it.big }; val first = up[0]
                assertTrue("$id turned $turn: nobody lifts it", first.y > 0.02f); val held = if (id == 3) 2 else if (id == 5) 2 else 1
                for ((f, top) in heads.drop(held)) assertTrue("$id turned $turn at ${c.sceneT}: ${Rig.NAMES[f.id]}'s hat ${(s.y + 0.008f - top) * 1000} mm under the middle of the light", s.y + 0.008f - top > 0.024f) } }
    }

    /** What was found goes into the hands and down again beside them, and it never jumps. */
    @Test fun held_goesFromHandToHandAndDown() {
        for (id in 1..8) { val (r, c) = won(id); var t = 0f; var top = 0f; var worst = 0f; var x = 0f; var y = 0f; var z = 0f; var was = false
            while (t < 10f) { t += dt; c.tick(r); val h = c.held; if (h.on) { if (was) worst = max(worst, sqrt((h.x - x) * (h.x - x) + (h.y - y) * (h.y - y) + (h.z - z) * (h.z - z))) else { x = c.findU; y = 0f; z = c.findV; worst = sqrt((h.x - x) * (h.x - x) + h.y * h.y + (h.z - z) * (h.z - z)) }; was = true; x = h.x; y = h.y; z = h.z; top = max(top, h.y) } }
            assertEquals("$id", id != 8, was); if (id !in listOf(1, 3, 5)) { if (was) assertEquals("$id: stays", 0f, top, 0f); continue }
            assertTrue("$id: ${worst * 1000} mm in a frame", worst < 0.009f); assertTrue("$id: only ${top * 1000} mm up", top > 0.026f); assertEquals("$id: lies again", 0f, y, 0.0005f) }
    }

    /** A second after anything calls there is no part, nothing in hand, and in the very frame for whoever was called. */
    @Test fun step_called_theSceneIsOver() {
        val calls: List<Pair<String, (Fake, Man) -> Unit>> = listOf("walk" to { _, m -> m.state = ClimberState.Walk; m.rope = 1 }, "fall" to { _, m -> m.state = ClimberState.Fall }, "tent" to { _, m -> m.state = ClimberState.Tent }, "run over" to { r, _ -> r.result = null; r.phase = Phase.Climb })
        for ((what, call) in calls) for (id in listOf(0) + (1..8)) for (at in listOf(0.2f, 1.6f, 3.4f)) { val (r, c) = won(id); c.until(r, 1.4f + at); assertTrue("$id", c.scene > 0)
            val high = c.held.on && c.held.y > 0.001f; call(r, r.climbers[1] as Man); c.tick(r); assertEquals("$id, $what at $at", 0, c.scene); assertEquals(0f, c.sceneT, 0f)
            for (f in c.figures) { assertTrue("$id, $what at $at: ${Rig.NAMES[f.id]} plays ${f.deed}", f.deed?.rite != true) }; for (f in c.figures) if (f.state != ClimberState.Tent) assertEquals("still in hand", 0, f.toys)
            if (high && r.result != null) { c.until(r, 0.6f); assertEquals("$id, $what at $at: hangs in the air", 0f, c.held.y, 0.0005f) }; c.until(r, 2f); for (f in c.figures) assertTrue(f.x.isFinite() && f.y.isFinite()) }
    }

    /** The player puts their head in: whoever is near holds the hat, and the thing does not hang in the air. */
    @Test fun step_playerLeansInToSee_hatsAreHeldAndTheFindFalls() {
        val (r, c) = won(1); c.until(r, 3.6f); assertTrue("up ${c.held.y}", c.held.y > 0.02f); var z = 0.6f; var t = 0f; var hats = 0; while (t < 2.5f) { t += dt; z = max(0.22f, z - 0.6f * dt); c.step(r, dt, 0f, 0.05f, z); hats = max(hats, c.figures.count { it.windy && it.deed == null }) }
        assertTrue("nobody holds a hat", hats > 0); assertEquals(0, c.scene); assertEquals(0f, c.held.y, 0.0005f); assertTrue(c.figures.all { it.deed == null })
    }

    /** On the palm: they follow it, sit down to tea and stay; a palm that tilts makes them hold on, and still again they go on. */
    @Test fun step_seventh_allSitInThePalm() {
        val (r, c) = won(8); var t = 0f; val at = P3(0.05f, 0.1f, 0.05f); val seats = r.climbers.map { it.at }
        fun palm(p: P3, steady: Float) { r.palm = Palm(0, p, P3.UP, steady, 7, false); for ((i, m) in r.climbers.withIndex()) (m as Man).at = seats[i] + p }
        while (t < 9f) { t += dt; palm(at * (t / 9f), 1f); c.tick(r) }; assertEquals(8, c.scene); assertTrue(c.figures.all { it.deed == Deed.Seven && it.toys == 1 })
        for (f in c.figures) assertTrue("${Rig.NAMES[f.id]} at ${f.x}, ${f.y}, ${f.z}", kotlin.math.abs(f.x - at.x) < 0.050f && kotlin.math.abs(f.y - at.y) < 0.004f && kotlin.math.abs(f.z - at.z) < 0.050f)
        for (i in 0..30) { palm(at, 0.1f); c.tick(r) }; assertTrue(c.figures.all { it.deed == Deed.Cling && it.toys == 0 })
        for (i in 0..60) { palm(at, 1f); c.tick(r) }; assertTrue(c.figures.all { it.deed == Deed.Seven })
        for (m in r.climbers) { (m as Man).state = ClimberState.Wait }; r.palm = null; c.tick(r); assertEquals(0, c.scene); assertTrue(c.figures.all { it.deed == null })
    }

    @Test fun sceneOf_freeClimb_oneOfThreeByMountainAndTime() {
        val seen = HashMap<Int, Int>(); for (seed in 0..40) for (s in 0..40) { val k = Finale.sceneOf(0, seed, 60f + s * 1.7f, 6); assertEquals(k, Finale.sceneOf(0, seed, 60f + s * 1.7f, 6)); seen.merge(k, 1, Int::plus) }
        assertEquals(setOf(Finale.RING, Finale.TOSS, Finale.HURRAH), seen.keys); for ((k, n) in seen) assertTrue("$k: $n of 1681", n in 400..720); assertEquals(Finale.HURRAH, Finale.sceneOf(0, 0, 60f, 3))
        for (s in listOf(60f, 60.1f, 60.2f)) { val (r, c) = won(0, seconds = s); c.until(r, 2.4f); assertEquals(Finale.sceneOf(0, 1, s, 6), c.scene); c.until(r, 4.4f); assertEquals(0, c.scene) }
    }

    /** Not everybody is up there, whoever would lead least of all: somebody else does. */
    @Test fun step_someAreMissing_othersTakeTheParts() {
        for (id in 0..8) for (gone in listOf(setOf(2), setOf(1, 3), setOf(0, 1, 2, 3, 4))) { val (r, c) = won(id) { it !in gone }; c.until(r, 4f); assertTrue("$id without $gone", c.scene > 0); assertTrue(r.climbers.any { c.figures[it.id].deed != null }); c.until(r, 6f) }
    }

    /** No part makes anybody jump, played or broken off. */
    @Test fun parts_playedAndBrokenOff_nobodyJumps() {
        for (id in listOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10)) for (cut in listOf(99f, 1.1f, 2.6f)) {
            val (r, c) = won(if (id > 8) 0 else id, seconds = if (id == 9) 60.1f else if (id == 10) 60.2f else 60f); val was = Array(7) { FloatArray(9) }; val now = FloatArray(9); var worst = 0f; var say = ""; var t = 0f; var known = false
            while (t < 9f) { t += dt; val near = if (t > 1.4f + cut) max(0.16f, 0.6f - 1.2f * (t - 1.4f - cut)) else 0.6f; c.step(r, dt, 0f, 0.05f, near)
                for (m in r.climbers) { val f = c.figures[m.id]; f.mitten(false, now, 0); f.mitten(true, now, 3); val h = Bone.Head.ordinal * 12; for (q in 0..2) now[6 + q] = f.bones[h + q * 4 + 3]
                    if (known) for (k in 0..2) { var s = 0f; for (q in 0..2) { val e = now[k * 3 + q] - was[m.id][k * 3 + q]; s += e * e }; if (sqrt(s) > worst) { worst = sqrt(s); say = "${Rig.NAMES[m.id]} ${f.deed} at ${c.sceneT}" } }; now.copyInto(was[m.id]) }; known = t > 0.6f }
            assertTrue("$id cut at $cut: ${worst * 1000} mm in a frame, $say", worst < 0.0145f)
        }
    }

    /** 3: Bram, below, gets half a pancake out of the mitten; 4: Evan, on Bram's shoulders, holds up the coil. Both are as long as they were. */
    @Test fun step_threeAndFour_bramEatsAndEvanLeads() {
        for (turn in listOf(-0.8f, 0f, 0.8f)) {
            val (r, c) = won(3, turn); while (c.sceneT < 1f) c.tick(r); val bram = c.figures[Figure.BRAM]; assertEquals(Deed.Half, bram.deed); assertEquals(1, c.figures.count { it.deed == Deed.Half }); assertEquals(1, c.figures.count { it.deed == Deed.Base })
            val b = Batch(1200); fun n(): Int { b.begin(); b.eye(0f, 0.2f, 0.6f); bram.write(b); return b.count }
            var had = 0; var last = 0f; while (c.scene == 3) { last = c.sceneT; if (last in 3f..3.3f) had = maxOf(had, n()); c.tick(r) }; assertTrue("$had quads", had > 0); assertEquals(4.6f, last, 0.05f)
            val (s, d) = won(4, turn); while (d.sceneT < 1.5f) d.tick(s); val evan = d.figures[Figure.EVAN]; assertEquals(Deed.Show, evan.deed); assertTrue("over the others", d.figures.filter { it.id < 6 && it.id != 4 }.all { it.y < evan.y - 0.02f }); while (d.scene == 4) { last = d.sceneT; d.tick(s) }; assertEquals(4.6f, last, 0.05f)
        }
    }
}
