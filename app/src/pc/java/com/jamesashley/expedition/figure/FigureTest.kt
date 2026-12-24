package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.P3
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class FigureTest {
    private val dt = 1f / 72f
    private val shown = ClimberState.entries - ClimberState.Tent

    private fun Figure.run(s: ClimberState, seconds: Float, each: (Float) -> Unit = {}) {
        state = s; var t = 0f
        while (t < seconds) { t += dt; clock = t; if (s == ClimberState.Walk || s == ClimberState.Crouch) walked += 0.07f * dt; each(t); step(dt, 0f, 0.2f, 0.6f) }
    }
    private fun spot(f: Figure) = FloatArray(9).also { f.mitten(false, it, 0); f.mitten(true, it, 3); val h = Bone.Head.ordinal * 12; for (q in 0..2) it[6 + q] = f.bones[h + q * 4 + 3] }

    /** From any state to any other, mittens and head never cross more than a few millimetres in a frame. */
    @Test fun step_anyChangeOfState_nobodyJumps() {
        for (id in 0..6) for (a in shown) for (b in shown) if (a != b) {
            val f = Figure(Kit.rigs[id]); f.onRope = true; f.slope = 0.4f; f.run(a, 0.9f)
            var was = spot(f); var worst = 0f; f.state = b; var t = 0f
            while (t < 0.9f) { t += dt; f.clock = t; f.step(dt, 0f, 0.2f, 0.6f); val now = spot(f); for (k in 0..2) worst = max(worst, hypot(hypot(now[k * 3] - was[k * 3], now[k * 3 + 1] - was[k * 3 + 1]), now[k * 3 + 2] - was[k * 3 + 2])); was = now }
            // A tumble at 9.5 rad/s moves a mitten 2 mm a frame by itself; the change of pose takes the rest.
            assertTrue("${Rig.NAMES[id]} $a to $b: ${worst * 1000} mm in a frame", worst < 0.0075f)
        }
    }

    /** All of a pose stays sound numbers, and no arm or leg is pulled longer than allowed. */
    @Test fun step_everyState_staysFiniteAndInReach() {
        for (rig in Kit.rigs) for (s in shown) {
            val f = Figure(rig); f.onRope = s == ClimberState.Walk; f.slope = 1.1f
            f.run(s, 6f) {
                for (x in f.bones) assertTrue("${Rig.NAMES[rig.id]} $s", x.isFinite())
                for ((a, b) in listOf(Bone.ArmL to rig.upper, Bone.ForeR to rig.fore, Bone.ThighL to rig.thigh, Bone.ShinR to rig.shin)) { val o = a.ordinal * 12; val m = f.bones
                    var n = 0f; for (q in 0 until 3) for (r in 0 until 3) n = max(n, abs(m[o + r * 4 + q])); assertTrue("${Rig.NAMES[rig.id]} $s $a $b: $n", n < 0.001f * 1.25f * (Skeleton.STRETCH + if (a.ordinal < Bone.ThighL.ordinal) Figure.BIG else 0f) * 1.05f) }
            }
        }
    }

    /** A boot on the ground does not slide: over the half of a step it stands, it goes back about as fast as they go on. */
    @Test fun walk_standingFoot_staysPut() {
        for (rig in Kit.rigs) {
            val f = Figure(rig); val boot = Bone.BootL.ordinal * 12; var slid = 0f; var gone = 0f; var was = 0f; var low = false; var t = 0f
            f.state = ClimberState.Walk
            while (t < 4f) { t += dt; f.walked = 0.06f * t; f.place(0f, 0f, 0.06f * t); f.step(dt, 0f, 0.2f, 0.6f); val z = f.bones[boot + 11]; val down = f.bones[boot + 7] < rig.ankle * 0.001f * 1.25f
                if (t > 1f && low && down) { slid += abs(z - was); gone += 0.06f * dt }; was = z; low = down }
            assertTrue("${Rig.NAMES[rig.id]} slides ${slid / gone} of the way", slid < gone * 0.5f)
        }
    }

    @Test fun batch_backFaces_leftOutAndNothingLost() {
        val b = Batch(1000)
        for (rig in Kit.rigs) { val f = Figure(rig); f.run(ClimberState.Wait, 0.5f); b.begin(); b.eye(0f, 0.2f, 0.6f); f.write(b)
            assertEquals(0, b.lost); assertTrue("${Rig.NAMES[rig.id]} ${b.count} of ${rig.quads}", b.count in rig.quads / 3..rig.quads * 7 / 10) }
    }

    /** Colours come through the four bytes: a parka lit in full is its own paint. */
    @Test fun batch_colour_isThePaintInLinearLight() {
        val b = Batch(1000); b.cull = false; b.light.floor = 1f; val f = Figure(Kit.rigs[0]); f.run(ClimberState.Wait, 0.5f); b.begin(); f.write(b)
        val red = (0 until b.count).map { b.out[it * 16 + 3].toRawBits() }
        assertTrue(red.all { it ushr 24 == 254 }); assertTrue("no parka red", red.any { abs((it and 255) - 170) < 14 && (it shr 8 and 255) < 14 })
    }

    @Test fun step_andWrite_allocateNothing() {
        val f = Kit.rigs.map(::Figure); val b = Batch(6000); val hand = P3(0.05f, 0.1f, 0.1f)
        fun frame(i: Int) { b.begin(); b.eye(0f, 0.2f, 0.6f); for (k in f.indices) { f[k].state = shown[(i / 90 + k) % shown.size]; f[k].gazing = if (i % 200 < 60) hand else null; f[k].clock = (i % 90) * dt; f[k].step(dt, 0f, 0.2f, 0.6f); f[k].write(b) } }
        for (i in 0 until 3000) frame(i)
        val mx = java.lang.management.ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean; val me = Thread.currentThread().id
        val was = mx.getThreadAllocatedBytes(me); for (i in 0 until 2000) frame(i); val used = mx.getThreadAllocatedBytes(me) - was
        assertTrue("$used bytes in 2000 frames", used < 20_000)
        val t0 = System.nanoTime(); for (i in 0 until 2000) frame(i); println("seven on this PC: ${(System.nanoTime() - t0) / 2_000_000} us a frame, ${b.count} quads")
    }
}
