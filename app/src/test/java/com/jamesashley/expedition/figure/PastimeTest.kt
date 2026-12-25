package com.jamesashley.expedition.figure

import com.jamesashley.expedition.figure.CastTest.Fake
import com.jamesashley.expedition.figure.CastTest.Man
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.sim.Target
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.max
import kotlin.math.sqrt

/** What they do while nobody needs them, and that it stops when somebody does. */
class PastimeTest {
    private val dt = 1f / 72f
    private fun men() = party()
    companion object {
        /** Seven who wait, where the rules set them on a ledge. */
        internal fun party() = List(7) { Man(it, at = if (it == 6) P3(0.01f, 0f, 0.0376f) else P3((it % 3 - 1) * 0.04f + (if (it < 3) -0.01f else 0.01f), 0f, if (it < 3) 0.02f else -0.02f)) }
    }
    private fun Cast.tick(r: Fake) = step(r, dt, 0f, 0.3f, 0.65f)

    @Test fun step_partyWaits_everyPieceIsPlayedNeverTwoAlikeAndNotAtOnce() {
        val r = Fake(men()); val c = Cast(Kit.rigs); val seen = HashSet<Deed>(); var t = 0f; var first = -1f; var most = 0; var some = 0; var n = 0
        while (t < 400f) { t += dt; c.tick(r); val now = c.figures.mapNotNull { it.deed }; if (now.isNotEmpty() && first < 0f) first = t; seen += now; most = max(most, now.size); n++; if (now.isNotEmpty()) some++
            assertEquals("two alike at $t: $now", now.size, now.toSet().size); for (f in c.figures) f.deed?.let { assertTrue("${Rig.NAMES[f.id]} $it", it.who < 0 || it.who == f.id) } }
        assertTrue("first after $first s", first in 3f..3.1f); assertEquals("at once", Pastime.BUSY, most); assertTrue("busy ${some * 100 / n}% of the time", some * 100 / n in 50..68)
        assertEquals(Deed.entries.filter { !it.rite }.toSet() - Deed.Stretch - Deed.Trip, seen); println("somebody is at something ${some * 100 / n}% of the time")
    }

    /** One frame after anything is asked of one of them, there is nothing of it left: no act, no prop, and the partner has let go. */
    @Test fun step_oneIsNeeded_breaksOffInThatFrame() {
        val calls: List<Pair<String, (Fake, Man) -> Unit>> = listOf("walk" to { _, m -> m.state = ClimberState.Walk; m.rope = 1 }, "tug" to { _, m -> m.state = ClimberState.Tug; m.rope = 1 }, "fall" to { _, m -> m.state = ClimberState.Fall }, "ride" to { _, m -> m.state = ClimberState.Ride }, "freeze" to { _, m -> m.state = ClimberState.Freeze },
            "cheer" to { _, m -> m.cheer = 1f }, "wave" to { _, m -> m.wave = 1f }, "hand near" to { _, m -> m.gazing = P3(0f, 0.1f, 0.1f) }, "steps aside" to { _, m -> m.walked += 0.001f }, "hover" to { r, m -> r.hover = Hover(0, Target.Climber, m.id, m.at) },
            "wind" to { r, _ -> r.gust = Gust(GustStage.Warn, 0f, 1, 1f) }, "summit" to { r, _ -> r.result = Result(1, BooleanArray(7) { true }, 0f, 9f, false) }, "ice" to { r, m -> r.anchors = listOf(Crack(m.at)) })
        for ((what, call) in calls) for (d in Deed.entries) if (!d.rite && d != Deed.Stretch && d != Deed.Trip) {
            val r = Fake(men()); val c = Cast(Kit.rigs); var t = 0f; while (t < 400f && c.figures.none { it.deed == d && it.deedT > 0.9f }) { t += dt; c.tick(r) }
            val f = c.figures.first { it.deed == d }; val m = r.climbers.first { it.id == f.id } as Man; call(r, m); c.tick(r)
            assertNull("$d, $what", f.deed); assertEquals("$d, $what: still in hand", 0, f.toys)
            if (d.who < 0) { c.tick(r); assertTrue("$d, $what: the partner goes on", c.figures.none { it.deed != null && it.deed!!.who < 0 }) }
        }
    }
    private class Crack(override val at: P3) : Anchor { override val id = 1; override val kind = AnchorKind.Stone; override val normal = P3.UP; override val real = false; override val flag = 0; override val planted = false; override val crack = 0.2f }

    /** Nothing jumps: neither while they play nor when it is broken off in the middle. */
    @Test fun deeds_playedAndBrokenOff_nobodyJumps() {
        for (d in Deed.entries) if (!d.rite) for (cut in listOf(0.3f, 0.6f, 2f)) {
            val f = Figure(Kit.rigs[if (d.who >= 0) d.who else if (d == Deed.Trip) 0 else 1]); f.state = ClimberState.Wait; f.mateX = 0.02f; for (i in 0..40) f.step(dt, 0f, 0.2f, 0.6f)
            val was = FloatArray(9); val now = FloatArray(9); spot(f, was); var t = 0f; var worst = 0f; var at = 0f
            while (t < d.long + 0.5f) { t += dt; f.deed = if (t < d.long * cut) d else null; f.deedT = t; f.step(dt, 0f, 0.2f, 0.6f); for (x in f.bones) assertTrue("$d", x.isFinite()); spot(f, now)
                for (k in 0..2) { var s = 0f; for (q in 0..2) { val e = now[k * 3 + q] - was[k * 3 + q]; s += e * e }; if (sqrt(s) > worst) { worst = sqrt(s); at = t } }; now.copyInto(was) }
            assertTrue("$d cut at $cut: ${worst * 1000} mm in a frame at $at s", worst < 0.0085f)
        }
    }
    private fun spot(f: Figure, o: FloatArray) { f.mitten(false, o, 0); f.mitten(true, o, 3); val h = Bone.Head.ordinal * 12; for (q in 0..2) o[6 + q] = f.bones[h + q * 4 + 3] }

    /** Now and then somebody points where the rope should go, another each time, and the others look there; not while the player pulls. */
    @Test fun step_ropeWanted_onePointsNowAndThenAndOthersLook() {
        val men = men(); val r = Fake(men); val c = Cast(Kit.rigs); val to = P3(0.3f, 0.2f, 0f); men[0].pointing = to; val who = LinkedHashSet<Int>(); var on = 0; var n = 0; var looks = 0; var first = -1f; var t = 0f
        while (t < 60f) { t += dt; c.tick(r); val p = c.figures.filter { it.pointing != null }; assertTrue(p.size <= 1); n++; if (p.isNotEmpty()) { on++; who += p[0].id; assertEquals(to, p[0].pointing); if (first < 0f) first = t }; looks = max(looks, c.figures.count { it.watch != null }) }
        assertTrue("first after $first s", first < 2f); assertTrue("${on * 100 / n}% of the time", on * 100 / n in 20..45); assertTrue("only $who", who.size >= 4); assertEquals("all others look", 6, looks)
        // The ghost hand knows better; and the arm goes down when it is no more wanted.
        val end = P3(-0.2f, 0.1f, 0f); r.cue = Cue(CueKind.GhostHand, P3.ZERO, end); while (t < 90f && c.figures.none { it.pointing === end }) { t += dt; c.tick(r) }; assertTrue(c.figures.any { it.pointing === end })
        men[0].pointing = null; r.cue = null; c.tick(r); assertTrue(c.figures.none { it.pointing != null || it.watch != null })
    }

    @Test fun step_camp_theyComeOutOfTheDoorOneByOne() {
        val men = List(6) { Man(it, ClimberState.Tent, men()[it].at) }; val r = Fake(men); r.level = CastTest.camp(3); r.anchors = listOf(Crack(P3.ZERO).let { a -> object : Anchor by a { override val key = "camp"; override val crack = 0f } }); r.phase = Phase.Camp
        val c = Cast(Kit.rigs); var t = 0f; var most = 0; val did = HashSet<Deed>(); var waved = false; val from = arrayOfNulls<P3>(6)
        while (t < 9f) { t += dt; for (m in men) if (t > (m.id + 0.5f) * 4f / 6f) m.state = ClimberState.Wait; if (t > 4f) r.phase = Phase.Climb; c.tick(r); most = max(most, c.figures.count { it.deed != null || it.wave > 0f })
            for (f in c.figures.take(6)) { f.deed?.let { if (it.ordinal >= Deed.Stretch.ordinal) did += it }; if (f.id == Figure.CORA && f.wave > 0f) waved = true; if (from[f.id] == null && f.size > 0f) from[f.id] = P3(f.x, f.y, f.z) } }
        for (p in from) assertTrue("$p", p!!.to(P3(-0.040f, 0f, 0.004f)) < 0.008f)
        assertEquals(setOf(Deed.Stretch, Deed.Trip), did); assertTrue(waved); assertTrue("$most in the show at once", most <= Pastime.SHOW); for (m in men) assertTrue("${Rig.NAMES[m.id]} is not at their place", P3(c.figures[m.id].x, 0f, c.figures[m.id].z).to(m.at) < 0.02f)
    }
}
