package com.jamesashley.expedition.figure

import com.jamesashley.expedition.figure.CastTest.Fake
import com.jamesashley.expedition.figure.CastTest.Man
import com.jamesashley.expedition.sim.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

/** Down from a fall or a flight ([Climber.landed]): they sit on the ground the rules found for them, along its slope, and nothing of them jumps on the way there. */
class LandingTest {
    private val dt = 1f / 72f; private val eye = P3(0f, 0.3f, 0.6f)
    private class Camp(override val at: P3) : Anchor { override val id = 0; override val key = "camp"; override val kind = AnchorKind.Camp; override val normal = P3(0f, 0f, 1f); override val real = false; override val flag = 0; override val planted = false }
    /** Level 1 with its foot at the origin; [id] comes down at [to] after [air] seconds. */
    private inner class Drop(val id: Int, val state: ClimberState, val air: Float, val to: P3 = P3(0.3f, 0f, 0f), slope: P3? = null, foot: P3 = P3.ZERO, val high: Float = 0.3f) {
        val man = Man(id, state, to + P3(0f, high, 0f)); val r = Fake(listOf(man)); val c = Cast(Kit.rigs); val f get() = c.figures[id]; val up = slope ?: P3(0f, 1f, 0f)
        init { r.level = Level(1, "", emptySet(), Sky.Dawn, 1, listOf(LedgeSpec("camp", foot + P3(0f, 0.1f, 0f), P3(0f, 0f, 1f))), emptyList(), listOf(Leg("camp", 1f, emptyList())), foot = foot); r.anchors = listOf(Camp(foot + P3(0f, 0.1f, 0f)))
            c.worn = { Worn(true, 2) }; if (slope != null) c.ground = { p -> (p.x - to.x) * up.x + (p.y - to.y) * up.y + (p.z - to.z) * up.z } }
        fun tick() { man.clock += dt; val q = min(1f, man.clock / air); man.at = P3(to.x, to.y + high * (1f - q * q), to.z); man.landed = max(0f, man.clock - air); c.step(r, dt, eye.x, eye.y, eye.z) }
        /** The lowest point of [bone], or of all but what swings by itself (scarf, tip of the cap, lamp), over the ground, mm. */
        fun low(bone: Bone? = null): Float { var l = 1e9f; val a = FloatArray(3); for (k in f.rig.flesh) { if (bone != null && k.bone != bone.ordinal || k.bone in Bone.Scarf1.ordinal..Bone.Scarf3.ordinal || k.bone == Bone.Tip.ordinal || k.bone == Bone.Lamp.ordinal) continue
            for (i in k.pts.indices step 3) { at(k.bone, k.pts[i], k.pts[i + 1], k.pts[i + 2], a); l = min(l, (a[0] - to.x) * up.x + (a[1] - to.y) * up.y + (a[2] - to.z) * up.z) } }; return l * 1000f }
        fun at(b: Int, x: Float, y: Float, z: Float, o: FloatArray) { val m = f.bones; for (q in 0..2) o[q] = m[b * 12 + q * 4] * x + m[b * 12 + q * 4 + 1] * y + m[b * 12 + q * 4 + 2] * z + m[b * 12 + q * 4 + 3] }
        /** The middle of the head, metres. */
        fun head(): P3 { val a = FloatArray(3); at(Bone.Head.ordinal, 0f, 9f, 0f, a); return P3(a[0], a[1], a[2]) }
    }
    private fun each(run: (Int, ClimberState, Float) -> Unit) { for (id in 0..6) for (s in listOf(ClimberState.Fall, ClimberState.Fly)) for (air in if (s == ClimberState.Fall) listOf(0.42f, 0.7f, 0.93f, 1.17f, 1.4f) else listOf(1.1f, 3.8f, 4.1f, 4.4f)) run(id, s, air) }

    @Test fun step_landed_seatAndBootsOnTheGround() {
        var worst = 0f; var seat = 0f; var boots = 0f; var through = 0f
        each { id, s, air -> val d = Drop(id, s, air); val say = "${Rig.NAMES[id]}, $s, $air s"; while (d.man.landed <= 0f) d.tick()
            while (d.man.landed < 1.2f) { d.tick(); val l = d.low(); if (d.man.landed > 0.06f) through = min(through, l); if (d.man.landed > 0.35f) { worst = max(worst, abs(l)); val b = d.low(Bone.Torso); val f = min(d.low(Bone.BootL), d.low(Bone.BootR)); seat = max(seat, b); boots = max(boots, f); assertTrue("$say: $l mm", abs(l) < 0.4f); assertTrue("$say: seat $b mm", b < 1.2f); assertTrue("$say: boots $f mm", f < 1.5f) } } }
        println("sitting: the lowest point at most $worst mm off the ground, the seat $seat, the boots $boots; just after landing $through mm"); assertTrue("$through mm in the ground", through > -0.6f)
    }
    /** Head against the place it is at: what the pose adds to the fall, a frame. */
    @Test fun step_airLandingSitting_nothingJumps() {
        var most = 0f; var who = ""
        each { id, s, air -> val d = Drop(id, s, air); while (d.man.clock < 0.3f) d.tick(); var h = d.head() - P3(d.f.x, d.f.y, d.f.z); while (d.man.landed < 1.2f) { d.tick(); val n = d.head() - P3(d.f.x, d.f.y, d.f.z); val v = h.to(n) * 1000f; if (v > most) { most = v; who = "${Rig.NAMES[id]}, $s, $air s, landed ${d.man.landed}" }; h = n } }
        println("the head moves at most $most mm in a frame ($who)"); assertTrue("$who: $most mm", most < 8f)
    }
    /** Caught out of the air by the player's hand: from the tumble into hanging without a jump. */
    @Test fun step_caughtOutOfTheAir_nothingJumps() {
        var most = 0f; for (id in 0..6) for (k in 0..11) { val d = Drop(id, ClimberState.Fly, 9f, high = 0f); while (d.man.clock < 1f + 0.2f * k) d.tick(); d.man.state = ClimberState.Held; d.man.clock = 0f; var h = d.head(); for (i in 0..40) { d.tick(); val n = d.head(); most = max(most, h.to(n) * 1000f); h = n } }
        println("caught: the head moves at most $most mm in a frame"); assertTrue("$most mm", most < 9f)
    }
    @Test fun step_stillInTheAir_doesNotSit() {
        for (s in listOf(ClimberState.Fall, ClimberState.Fly)) { val d = Drop(4, s, 9f, high = 0f); for (i in 0..150) { d.tick(); assertFalse(d.f.landed) }; assertEquals("no furrow", 0, d.f.toys); assertTrue("the head is not still", run { val a = d.head(); for (i in 0..9) d.tick(); a.to(d.head()) > 0.001f }) }
    }
    @Test fun landed_onceForAFallAndForAFlight() {
        for (s in listOf(ClimberState.Fall, ClimberState.Fly)) { val d = Drop(1, s, 1.2f); var n = 0; var at = -1f; while (d.man.landed < 1.2f) { d.tick(); if (d.f.landed) { n++; at = d.man.landed } }; assertEquals("$s", 1, n); assertTrue("$at", at < 0.02f) }
    }
    @Test fun step_onASlope_sitsAlongIt() {
        for (id in 0..6) for (turn in 0..7) { val a = turn * PI.toFloat() / 4; val s = sin(0.6f); val up = P3(s * sin(a), cos(0.6f), s * cos(a)); val d = Drop(id, ClimberState.Fall, 1.1f, P3(0.1f, 0.2f, 0f), up); while (d.man.landed < 0.4f) d.tick()
            val say = "${Rig.NAMES[id]}, $turn"; while (d.man.landed < 1.2f) { d.tick(); val l = d.low(); assertTrue("$say: $l mm", abs(l) < 0.4f); assertTrue("$say: seat ${d.low(Bone.Torso)}", d.low(Bone.Torso) < 1.2f); assertTrue("$say: no furrow on rock", d.f.trail.isNaN()) } }
    }
    /** Where the furrow lies: only on what the mountain stands on, and toward its foot. */
    @Test fun step_furrow_onlyWhereThereIsGround() {
        fun drop(to: P3, foot: P3 = P3.ZERO) = Drop(4, ClimberState.Fly, 1.2f, to, foot = foot).also { while (it.man.landed < 0.5f) it.tick() }
        for (k in 0..7) { val a = k * PI.toFloat() / 4; val d = drop(P3(0.25f * sin(a), 0f, 0.25f * cos(a))); assertEquals("$k", 1, d.f.toys); assertEquals("toward the foot", 1f, cos(d.f.trail - a - PI.toFloat()), 0.001f)
            // What is drawn, too: the furrow's quads are the lowest there are.
            val b = Batch(900); b.eye(eye.x, eye.y, eye.z); d.f.write(b); var x = 0f; var z = 0f; var n = 0; for (q in 0 until b.count) if ((0..3).all { b.out[q * 16 + it * 4 + 1] < 0.0024f }) for (i in 0..3) { x += b.out[q * 16 + i * 4]; z += b.out[q * 16 + i * 4 + 2]; n++ }
            assertTrue("$k: $n", n > 0); assertTrue("$k: its middle is nearer to the foot", hypot(x / n, z / n) < 0.24f) }
        for ((what, d) in listOf("a ledge" to drop(P3(0.1f, 0.2f, 0f)), "the room's floor" to drop(P3(0.5f, -0.7f, 0.2f)), "a cloud" to drop(P3(0.3f, 0.04f, 0f)), "the foot itself" to drop(P3(0.005f, 0f, 0f)))) { assertTrue(what, d.f.trail.isNaN()); assertEquals(what, 0, d.f.toys) }
    }
    /** 1, before the first rope: Ada stands on Bram's shoulders. Whoever of the two has come down is where the rules say all the same, and gets up from there. */
    @Test fun step_adaOnBramsShoulders_landsWhereTheRulesSay() {
        for (n in listOf(Figure.ADA, Figure.BRAM)) { val men = List(6) { Man(it, at = P3((it % 3 - 1) * 0.04f, 0.1f, if (it < 3) 0.02f else -0.02f)) }; val r = Fake(men); r.level = Level(1, "", emptySet(), Sky.Dawn, 1, listOf(LedgeSpec("camp", P3(0f, 0.1f, 0f), P3(0f, 0f, 1f)), LedgeSpec("a", P3(0.2f, 0.3f, 0f), P3(0f, 0f, 1f))), emptyList(), listOf(Leg("a", 1f, listOf("a")))); r.anchors = listOf(Camp(P3(0f, 0.1f, 0f)))
            val c = Cast(Kit.rigs); var top = 0f; for (i in 0 until 72 * 8) { r.time += dt; for (m in men) m.clock += dt; c.step(r, dt, 0f, 0.45f, 0.7f); top = max(top, c.figures[0].y - c.figures[1].y) }; println("Ada stands $top m over Bram"); assertTrue("$top", top > 0.02f)
            val m = men[n]; m.state = ClimberState.Fall; m.clock = 0f; m.at = P3(0.1f, 0.1f, 0f); while (m.landed < 1f) { m.clock += dt; m.landed = max(0f, m.clock - 1f); m.at = P3(0.1f, 0.1f * (1f - min(1f, m.clock)), 0f); c.step(r, dt, 0f, 0.45f, 0.7f); if (m.landed > 0.1f) { val f = c.figures[n]; assertEquals("${Rig.NAMES[n]} at ${m.landed}", 0f, f.y, 0.0005f); assertEquals(0.1f, f.x, 0.0005f) } } }
    }
    /** Back to the tent he shrinks as he sat, in his place. */
    @Test fun step_toTheTent_shrinksAsHeSat() {
        for (s in listOf(P3(0f, 1f, 0f), P3(0.5f, 0.866f, 0f))) { val d = Drop(1, ClimberState.Fly, 1.2f, slope = s); while (d.man.landed < 1.2f) d.tick(); d.man.state = ClimberState.Tent; d.man.at = P3(9f, 9f, 9f); d.man.landed = 0f; var n = 0
            while (n < 200) { d.c.step(d.r, dt, eye.x, eye.y, eye.z); if (!d.f.visible) break; n++; val l = d.low(); assertTrue("frame $n: $l mm", abs(l) < 0.4f) }; assertTrue("$n frames", n in 3..60) }
    }
    @Test fun write_allSevenSittingWithAllTheyWear_fitsTheMesh() {
        val men = List(7) { Man(it, if (it % 2 == 0) ClimberState.Fall else ClimberState.Fly, P3(0.2f + 0.05f * it, 0f, 0f)) }; val r = Fake(men); r.level = CastTest.camp(8); r.anchors = listOf(Camp(P3.ZERO)); val c = Cast(Kit.rigs); c.worn = { Worn(true, 2) }; val b = Batch(3400); var most = 0
        for (i in 0 until 260) { for (m in men) { m.clock += dt; m.landed = max(0f, m.clock - 1f) }; for (f in c.figures) { f.tintR = 0.4f; f.tintG = 0.4f; f.tintB = 0.6f }; c.step(r, dt, 0f, 0.3f, 0.6f); b.begin(); b.eye(0f, 0.3f, 0.6f); for (f in c.figures) f.write(b); most = max(most, b.count + b.lost) }
        println("seven down at once: at most $most quads"); assertTrue("$most", most <= 3400)
    }
}
