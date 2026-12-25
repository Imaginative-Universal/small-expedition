package com.jamesashley.expedition.figure

import com.jamesashley.expedition.figure.CastTest.Fake
import com.jamesashley.expedition.figure.CastTest.Man
import com.jamesashley.expedition.sim.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.hypot
import kotlin.math.max

/** The small stories of expeditions 2, 4, 6 and 7: that they are played, that they are over in the frame somebody is wanted, and that nobody jumps. */
class TalesTest {
    private val dt = 1f / 72f
    /** Where the rules have them in the camp, mm to the right and outward: Party's slots. */
    private val slots = listOf(36f to -1f, -36f to 41f, 4f to -31f, 70f to 1f, -70f to 41f, 36f to -43f)
    /** The same on every other ledge. */
    private val others = listOf(-50f to 20f, -10f to 20f, 30f to 20f, -30f to -20f, 10f to -20f, 50f to -20f)
    private fun ledge(id: Int, crack: Float = 0f, at: P3 = P3.ZERO, name: String = "camp") = object : Anchor { override val id = id; override val at = at; override val crack = crack; override val kind = AnchorKind.Stone; override val normal = P3.UP; override val real = false; override val flag = 0; override val planted = false; override val key = name }
    private fun rope(id: Int, a: Anchor, b: Anchor, isZip: Boolean, isHeld: Boolean = false) = object : Rope { override val id = id; override val a = a; override val b = b; override val zip = isZip; override val held = isHeld; override val fixed = false; override val loose = false; override val exposure = 1f; override val sway = 0f; override val tug = 0f
        override val length = 0.4f; override val steepest = 0f; override val climbable = true; override fun slope(t: Float) = 0f
        override fun point(t: Float, out: FloatArray, o: Int) { val p = a.at + (b.at - a.at) * t; out[o] = p.x; out[o + 1] = p.y; out[o + 2] = p.z } }

    private inner class Party(level: Int, camp: Boolean = true, seed: Int = 1, ideas: Set<Idea> = emptySet()) {
        val men = List(6) { val s = (if (camp) slots else others)[it]; Man(it, at = P3(s.first * 0.001f, 0f, s.second * 0.001f)) }; val r = Fake(men); val c = Cast(Kit.rigs); val seen = Array(7) { LinkedHashSet<Deed>() }; var worst = 0f; private val was = arrayOfNulls<P3>(7); var t = 0f
        init { r.level = Level(level, "", ideas, Sky.Dawn, seed, listOf(LedgeSpec("camp", P3.ZERO, P3(0f, 0f, 1f))), emptyList(), listOf(Leg("camp", 1f, emptyList()))); r.anchors = listOf(ledge(0)) }
        fun tick() { t += dt; c.step(r, dt, 0.1f, 0.35f, 0.6f); for (f in c.figures) if (f.id < 6) { c.tale(f.id)?.let { seen[f.id] += it }; val p = P3(f.x, f.y, f.z); was[f.id]?.let { worst = max(worst, it.to(p) / dt) }; was[f.id] = p } }
        fun run(s: Float) { for (i in 0 until (s / dt).toInt().coerceAtLeast(1)) tick() }
        fun until(limit: Float, what: () -> Boolean): Boolean { var s = 0f; while (s < limit) { if (what()) return true; tick(); s += dt }; return what() }
        fun gust(stage: GustStage, clock: Float) { r.gust = Gust(stage, clock, -1, 1f) }
    }
    private fun zip(): Party = Party(2)
    private fun ice(): Party = Party(6, false).also { it.r.anchors = listOf(ledge(0, 0.1f)) }
    private fun load(up: Float = 0f): Party = Party(7, up <= 0f).also { it.r.basket = basket(up) }
    private fun basket(up: Float, held: Boolean = up > 0f) = Basket(up, P3(0f, 0.005f - (if (up > 0f) 0.2f * (1f - up) else 0f), 0.036f), P3(0f, 0.13f, 0.085f), P3.ZERO, 0f, held)

    // ---- played

    /** Expedition 2 as it is drawn now: the player sees the camp from its side, and Dot's place at the rim is before the two. */
    @Test fun step_zipLineSeenFromTheSide_dotLeavesTheTwoInView() {
        val p = zip(); var pushed = 0f; var hidden = 0f; val ex = 0.6f; val ez = 0.12f
        for (i in 0 until (7f / dt).toInt()) { p.c.step(p.r, dt, ex, 0.35f, ez); if (p.c.tale(Figure.EVAN) != Deed.Pushed) continue; pushed += dt; if (pushed < 0.7f) continue
            val e = p.c.figures[Figure.EVAN]; val d = p.c.figures[Figure.DOT]; val vx = ex - e.x; val vz = ez - e.z; val v = kotlin.math.sqrt(vx * vx + vz * vz); val hx = d.x - e.x; val hz = d.z - e.z; if (hx * vx + hz * vz > 0f && kotlin.math.abs(hx * vz - hz * vx) / v < 0.018f) hidden += dt }
        assertTrue("$pushed s", pushed > 0.9f); assertTrue("hidden for $hidden s", hidden < 0.1f)
    }
    @Test fun step_zipLine_oneLooksDownOneIsPushedAndEndsAtThePole() {
        val p = zip(); p.run(7f); assertTrue(Deed.Down in p.seen[Figure.DOT]); assertEquals(setOf(Deed.Push, Deed.Shrug), p.seen[Figure.BRAM]); assertEquals(listOf(Deed.Pushed, Deed.Brink, Deed.Post), p.seen[Figure.EVAN].toList())
        val e = p.c.figures[Figure.EVAN]; val away = hypot(e.x - Tales.POLE_U, e.z - Tales.POLE_V); assertTrue("${away * 1000} mm from the pole", away in 0.005f..0.0095f * Figure.MAN); assertTrue("${p.worst} m/s", p.worst < 0.6f)
        // He stays there while the others go; they do not.
        p.men[0].state = ClimberState.Walk; p.men[0].rope = 1; p.run(3f); assertEquals(Deed.Post, p.c.tale(Figure.EVAN)); assertNull(p.c.tale(Figure.BRAM)); assertNull(p.c.tale(Figure.DOT))
    }

    @Test fun step_zipLine_allStayOnTheLedge() { val p = zip(); for (i in 0 until 7 * 72) { p.tick(); for (f in p.c.figures) if (f.id < 6) assertTrue("${f.id} at ${f.x * 1000}, ${f.z * 1000}", f.x > -0.076f && f.x < 0.076f && f.z < 0.0505f) } }

    @Test fun step_evanRides_blindThereAndBesideHimselfAfterwards() {
        val p = zip(); val e = p.men[Figure.EVAN]; val top = ledge(0); p.r.wires = listOf(rope(5, top, ledge(1, at = P3(0.4f, -0.3f, 0f), name = "low"), true)); e.state = ClimberState.Walk; e.rope = 5; e.ropeT = 0f; p.run(0.4f); val f = p.c.figures[Figure.EVAN]; assertTrue(f.dread); assertEquals(Face.Effort, f.face)
        val m = FloatArray(6); f.mitten(false, m, 0); f.mitten(true, m, 3); assertTrue("mittens at ${m[1] * 1000}, ${m[4] * 1000} mm", m[1] > 0.012f && m[4] > 0.012f)
        e.state = ClimberState.Zip; e.ropeT = 0.5f; p.run(0.5f); assertTrue(f.dread); e.state = ClimberState.Held; e.rope = -1; p.run(0.5f); assertFalse(f.wild); e.state = ClimberState.Walk; p.run(0.3f); assertTrue(f.wild && !f.dread); assertEquals(Face.Joy, f.face); p.run(Tales.RELIEF); assertFalse(f.wild)
    }

    @Test fun step_gust_capGoesToAnotherAndNobodyDucksBeforeTheScarves() {
        val p = Party(4); p.run(1f); assertEquals(Figure.BRAM, p.c.capOn); var flown = false; var ducked = 9f; var t = 0f; var capped = 0
        while (t < 6f) { t += dt; p.gust(if (t < 2.5f) GustStage.Warn else GustStage.Blow, if (t < 2.5f) t else t - 2.5f); p.tick(); if (p.c.capFlies) flown = true; if (ducked > 8f && p.c.figures.any { it.windy }) ducked = t; val n = p.c.figures.count { it.cap > 0 }; assertEquals("one cap, never none, never two", 1, n); if (p.c.figures.any { it.cap == 1 }) capped++ }
        assertTrue(flown); assertNotEquals(Figure.BRAM, p.c.capOn); assertFalse(p.c.capFlies); assertTrue("ducked at $ducked s", ducked > 0.7f); assertTrue(capped > 200)
        // Once a gust: only the next one takes it again.
        val on = p.c.capOn; p.gust(GustStage.None, 0f); p.run(1f); assertEquals(on, p.c.capOn); for (i in 0..200) { p.gust(GustStage.Warn, i * dt); p.tick() }; assertNotEquals(on, p.c.capOn)
    }

    @Test fun step_ropeHeldInAGust_twoThumbsUpOnce() {
        val p = Party(4); val r = rope(3, ledge(0), ledge(1, at = P3(0.4f, 0f, 0f), name = "far"), false, true); p.r.wires = listOf(r); for (i in 0..3) { p.men[i].state = ClimberState.Walk; p.men[i].rope = 3; p.men[i].at = P3(0.08f + 0.07f * i, 0f, 0f) }
        p.gust(GustStage.Blow, 0.5f); p.run(1.2f); assertEquals(2, p.c.figures.count { it.thumb }); assertTrue(p.c.figures.filter { it.thumb }.all { it.touch != null && it.face == Face.Joy }); p.run(3f); assertEquals(0, p.c.figures.count { it.thumb }); p.run(3f); assertEquals("once is enough", 0, p.c.figures.count { it.thumb })
        p.r.wires = listOf(rope(3, r.a, r.b, false)); p.tick(); p.r.wires = listOf(r); p.run(1.2f); assertEquals(2, p.c.figures.count { it.thumb }); p.r.wires = listOf(rope(3, r.a, r.b, false)); p.tick(); assertEquals("let go", 0, p.c.figures.count { it.thumb })
    }

    @Test fun step_iceGroans_firstStampsListensPoints_thenAllTiptoe() {
        val p = ice(); p.run(2.95f); val who = p.seen.indices.first { p.seen[it].isNotEmpty() }; assertEquals(listOf(Deed.Stamp, Deed.Ear, Deed.Alarm), p.seen[who].toList()); assertEquals("only one", 1, p.seen.count { it.isNotEmpty() }); p.run(0.4f); assertTrue("then the sneeze", p.until(5f) { p.c.figures.none { it.deed != null } }); p.run(0.2f); assertTrue(p.c.figures.take(6).all { it.crack > 0f && it.deed == null })
        p.run(6f); assertEquals("once for each ledge", 3, p.seen[who].count { it != Deed.Hush })
    }

    @Test fun step_iceFallsBehindThem_theyLookAtTheHoleThenAtEachOther() {
        val p = Party(6, false); val gone = P3(0.3f, 0f, 0f); p.r.anchors = listOf(ledge(0), ledge(1, 0.9f, gone, "ice")); p.run(0.5f); p.r.anchors = listOf(ledge(0), ledge(1, 1f, gone, "ice")); p.run(0.8f); assertTrue(p.c.figures.take(6).all { it.deed == Deed.Gape }); for (f in p.c.figures.take(6)) assertTrue(f.mateX > 0.2f); p.run(1.6f); assertTrue(p.c.figures.take(6).all { it.deed == Deed.Phew }); p.run(2f); assertTrue(p.c.figures.take(6).none { it.deed == Deed.Phew || it.deed == Deed.Gape })
    }

    /** The rules have him standing in the camp, or in the basket as its load: the player sees the same. */
    @Test fun step_loadInCamp_fitzHurtsHisFootAndIsLiftedIn() {
        for (rides in listOf(false, true)) { val p = load(); val m = p.men[Figure.FITZ]; if (rides) { m.state = ClimberState.Ride; m.at = p.r.basket!!.at + P3(0f, 0.012f, 0f) }
            val f = p.c.figures[Figure.FITZ]; p.run(0.1f); assertTrue("out of the door", hypot(f.x + 0.040f, f.z - 0.014f) < 0.010f); p.run(2.5f); assertEquals(Deed.Ouch, f.deed); assertTrue(f.y < 0.004f)
            assertTrue("$rides", p.until(8f) { p.c.tale(Figure.FITZ) == Deed.Patient }); assertEquals(listOf(Deed.Sprawl, Deed.Ouch, Deed.Limp, Deed.Patient), p.seen[Figure.FITZ].toList()); assertEquals(2, p.seen.count { Deed.Aid in it }); assertEquals(1f, f.bandage, 0f)
            p.run(0.3f); assertTrue("${f.x} ${f.z}", hypot(f.x, f.z - 0.036f) < 0.003f); assertTrue("${f.y}", f.y > 0.01f); assertTrue("${p.worst} m/s", p.worst < 0.8f); p.run(3f)
            // Up it goes, and with it who rides in it.
            p.r.basket = basket(0.02f); if (rides) m.at = p.r.basket!!.at + P3(0f, 0.012f, 0f); p.run(0.5f); assertNull(p.c.tale(Figure.FITZ)); if (rides) assertTrue(f.boxed) else assertTrue("still ${f.y * 1000} mm up", f.y < 0.002f) }
    }
    @Test fun step_basketPulledDuringTheStory_heSitsInItAtOnce() {
        for (after in listOf(0.4f, 1.1f, 2.5f, 5f)) { val p = load(); val m = p.men[Figure.FITZ]; m.state = ClimberState.Ride; m.at = p.r.basket!!.at + P3(0f, 0.012f, 0f); p.run(after); val b = p.r.basket!!; p.r.basket = Basket(0f, b.at, b.pulley, b.handle, 0f, true); p.run(dt); assertNull("$after", p.c.tale(Figure.FITZ)); p.run(0.5f)
            val f = p.c.figures[Figure.FITZ]; assertTrue("$after", P3(f.x, f.y, f.z).to(m.at) < 0.003f); assertEquals(1f, f.bandage, 0f); for (o in p.c.figures) if (o.id < 5) assertNull(p.c.tale(o.id)?.takeIf { it == Deed.Aid || it == Deed.Shove }) }
    }
    @Test fun step_atTheTop_heIsLiftedOutAndCured() {
        val p = load(); val m = p.men[Figure.FITZ]; m.state = ClimberState.Ride; m.at = p.r.basket!!.at; p.run(6f); val b = p.r.basket!!; p.r.basket = Basket(1f, b.at, b.pulley, b.handle, 1f, false); m.state = ClimberState.Cheer; m.at = P3(0.036f, 0f, -0.043f); p.run(3.5f)
        assertTrue("${p.seen[5]}", p.seen[5].containsAll(listOf(Deed.Limp, Deed.Cured))); assertNull(p.c.tale(5)); assertEquals(1f, p.c.figures[5].bandage, 0f); p.run(3f); assertNull("once", p.c.tale(5)); assertTrue("${p.worst} m/s", p.worst < 0.8f)
    }

    @Test fun step_haul_someReachSomePull_andNobodyCanLookWhenItSlips() {
        val p = load(0.3f); p.r.climbers.forEach { (it as Man).cheer = 1f }; p.run(1.5f); val f = p.c.figures; assertTrue(f.count { it.deed == Deed.Reach } in 1..5); assertTrue(f.any { it.hauling }); assertEquals(6, f.count { it.id < 6 && (it.deed == Deed.Reach || it.hauling) })
        // The little it gives between one hand and the next is no slip.
        p.r.basket = basket(0.295f); p.tick(); p.r.basket = basket(0.29f); p.tick(); assertEquals(0, f.count { it.deed == Deed.Eek }); var up = 0.29f; for (i in 0..12) { up -= 0.004f; p.r.basket = basket(up); p.tick() }; assertEquals(6, f.count { it.deed == Deed.Eek }); p.run(1f); assertEquals(0, f.count { it.deed == Deed.Eek })
    }

    @Test fun step_haulFromBelow_theyPushAndShadeTheirEyes() {
        val p = Party(7); for (m in p.men) m.at = P3(m.at.x, -0.3f, m.at.z); p.r.basket = Basket(0.05f, P3(0f, -0.27f, 0.036f), P3(0f, 0.13f, 0.085f), P3.ZERO, 0f, true); p.run(1f); assertTrue(p.c.figures.any { it.deed == Deed.Shove }); p.r.basket = Basket(0.5f, P3(0f, -0.12f, 0.036f), P3(0f, 0.13f, 0.085f), P3.ZERO, 0f, true); p.run(0.5f); assertTrue(p.c.figures.take(6).all { it.deed == Deed.Shade })
    }

    // ---- broken off

    /** Whatever part they are at: wanted, in that very frame nothing of it is left. Called by the rules, they are where those have them in under half a second; else they walk back, for nobody waits for them. */
    @Test fun step_wantedInTheMiddle_leavesItInThatFrame() {
        val calls: List<Pair<String, (Party, Man) -> Unit>> = listOf("walk" to { _, m -> m.state = ClimberState.Walk; m.rope = 9 }, "fall" to { _, m -> m.state = ClimberState.Fall }, "ride" to { _, m -> m.state = ClimberState.Ride; m.clock = 1f }, "freeze" to { _, m -> m.state = ClimberState.Freeze }, "gust" to { p, _ -> p.gust(GustStage.Warn, 0f) }, "summit" to { p, _ -> p.r.result = Result(1, BooleanArray(7) { true }, 0f, 9f, false) }, "still" to { p, _ -> p.r.still = 2f; p.r.basket = null })
        val parts: List<Triple<Int, Deed, () -> Party>> = listOf(Triple(3, Deed.Down, ::zip), Triple(1, Deed.Push, ::zip), Triple(4, Deed.Pushed, ::zip), Triple(4, Deed.Brink, ::zip), Triple(4, Deed.Post, ::zip), Triple(1, Deed.Shrug, ::zip), Triple(-1, Deed.Stamp, ::ice), Triple(-1, Deed.Ear, ::ice), Triple(-1, Deed.Alarm, ::ice), Triple(5, Deed.Sprawl) { load() }, Triple(5, Deed.Ouch) { load() }, Triple(5, Deed.Limp) { load() }, Triple(5, Deed.Patient) { load() }, Triple(1, Deed.Aid) { load() }, Triple(-1, Deed.Reach) { load(0.3f) })
        for ((what, call) in calls) for ((n, d, make) in parts) {
            val p = make(); assertTrue("$d is never played", p.until(9f) { p.c.figures.any { it.deed == d && it.deedT > 0.3f && (n < 0 || it.id == n) } }); val f = p.c.figures.first { it.deed == d }; val m = p.men[f.id]; p.worst = 0f; call(p, m); p.tick()
            assertTrue("$d, $what: goes on", f.deed == null || !f.deed!!.tale); assertNull("$d, $what", p.c.tale(f.id)); if (!f.boxed) assertEquals("$d, $what: still in hand", 0, f.toys); if (what == "walk" || what == "fall") assertEquals("$d, $what", m.state, f.state)
            if (what != "summit") { p.run(if (what == "gust" || what == "still") 1.5f else 0.4f); assertTrue("$d, $what: ${P3(f.x, f.y, f.z).to(m.at) * 1000} mm away", P3(f.x, f.y, f.z).to(m.at) < 0.0035f) }; assertTrue("$d, $what: ${p.worst} m/s", p.worst < 1.4f)
        }
    }

    /** Only drawing: the rules' own people are not touched. */
    /** Bram on the ice of 6: once, the whole of it, a mitten on his nose in time; and over in the frame he is wanted. */
    @Test fun step_onIce_sneezeHeldBackAndNobodyDelayed() {
        val p = ice(); assertTrue(p.until(6f) { p.c.figures[Figure.BRAM].deed == Deed.Achoo }); val m = FloatArray(3); var near = 9f; var t = 0f; var helpers = 0
        while (p.c.figures[Figure.BRAM].deed == Deed.Achoo) { p.tick(); t += dt; val b = p.c.figures[Figure.BRAM]; if (b.deedT in Sneeze.NOSE + 0.1f..Sneeze.OUT - 0.1f) for (f in p.c.figures) if (f.deed == Deed.Hush && f.deedN == 1) { helpers = 1 shl f.id
            val o = Bone.Head.ordinal * 12; val x = b.bones; val y = 5f; val hx = x[o + 3] + x[o + 1] * y; val hy = x[o + 7] + x[o + 5] * y; val hz = x[o + 11] + x[o + 9] * y; for (r in listOf(true, false)) { f.mitten(r, m, 0); near = minOf(near, hypot(hypot(m[0] - hx, m[1] - hy), m[2] - hz)) } } }
        println("the sneeze: $t s, mitten ${near * 1000} mm from the middle of his head"); assertEquals(Sneeze.LONG, t, 0.1f); assertTrue("somebody helps", helpers != 0); assertTrue("${near * 1000} mm", near < 0.022f); assertTrue("${p.worst} m/s", p.worst < 0.6f)
        assertTrue(p.men.all { it.state == ClimberState.Wait && it.walked == 0f }); assertFalse("once a mountain", p.until(9f) { p.c.figures[Figure.BRAM].deed == Deed.Achoo })
        val q = ice(); q.until(6f) { q.c.figures[Figure.BRAM].deed == Deed.Achoo }; q.run(0.8f); q.men[Figure.BRAM].state = ClimberState.Walk; q.men[Figure.BRAM].rope = 1; q.tick(); assertTrue("in that frame", q.c.figures.none { it.deed == Deed.Achoo || it.deed == Deed.Hush })
        q.men[Figure.BRAM].state = ClimberState.Wait; q.men[Figure.BRAM].rope = -1; assertTrue("the next ice has it", q.until(6f) { q.c.figures[Figure.BRAM].deed == Deed.Achoo })
    }

    @Test fun step_stories_leaveTheRulesAlone() { for (p in listOf(zip(), ice(), load(), load(0.3f))) { val at = p.men.map { it.at }; p.run(6f); for ((i, m) in p.men.withIndex()) { assertSame(at[i], m.at); assertEquals(ClimberState.Wait, m.state); assertEquals(0f, m.walked, 0f); assertEquals(-1, m.rope) } } }

    @Test fun step_otherExpeditions_noCapNoKingNoPole() { for (level in listOf(1, 3, 8)) { val p = Party(level); p.run(8f); p.gust(GustStage.Warn, 1f); p.run(1f); assertEquals(-1, p.c.capOn); assertTrue("$level: ${p.seen.toList()}", p.seen.all { s -> s.all { it == Deed.Offer || it == Deed.Base } }) } }

    /** Every part, begun and broken off in the middle: no hand and no head jumps. */
    @Test fun poses_begunAndBrokenOff_nothingJumps() {
        for (d in Deed.entries) if (d.tale) for (cut in listOf(0.4f, 1.1f, 2.7f)) {
            val f = Figure(Kit.rigs[if (d == Deed.Down) 3 else if (d == Deed.King) 5 else 1]); f.state = ClimberState.Wait; f.mateX = 0.03f; f.mateZ = 0.02f; for (i in 0..40) f.step(dt, 0f, 0.2f, 0.6f); val was = FloatArray(9); val now = FloatArray(9); spot(f, was); var t = 0f; var worst = 0f; var at = 0f
            while (t < cut + 0.6f) { t += dt; f.deed = if (t < cut) d else null; f.deedT = t; f.step(dt, 0f, 0.2f, 0.6f); for (x in f.bones) assertTrue("$d", x.isFinite()); spot(f, now); for (k in 0..2) { val e = P3(now[k * 3], now[k * 3 + 1], now[k * 3 + 2]).to(P3(was[k * 3], was[k * 3 + 1], was[k * 3 + 2])); if (e > worst) { worst = e; at = t } }; now.copyInto(was) }
            assertTrue("$d cut at $cut: ${worst * 1000} mm in a frame at $at s", worst < 0.0085f)
        }
    }
    private fun spot(f: Figure, o: FloatArray) { f.mitten(false, o, 0); f.mitten(true, o, 3); val h = Bone.Head.ordinal * 12; for (q in 0..2) o[6 + q] = f.bones[h + q * 4 + 3] }

    @Test fun write_storiesWithCapAndCup_fitTheMesh() {
        var most = 0; val b = Batch(3400); for (p in listOf(zip(), ice(), load(), load(0.3f), Party(4))) { for (i in 0 until 8 * 72) { if (p.r.level!!.id == 4) p.gust(GustStage.Warn, (i % 180) * dt); p.tick(); if (i % 5 == 0) { b.begin(); b.eye(0.1f, 0.35f, 0.6f); for (f in p.c.figures) f.write(b); most = max(most, b.count + b.lost) } } }
        println("the stories: at most $most quads"); assertTrue("$most", most <= 3400)
    }
}
