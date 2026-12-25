package com.jamesashley.expedition.play

import com.jamesashley.expedition.figure.Scouts
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.platform.FakeHand
import com.jamesashley.expedition.kit.platform.FakePose
import com.jamesashley.expedition.kit.platform.Joint
import com.jamesashley.expedition.kit.platform.PinchReader
import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.P3
import com.pico.spatial.core.math.Vector3
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sqrt

/**
 * Hands held out while the six still look round the room: joints -> HandPose, PinchReader -> CampPlacer, as they ship, made-up hands as in [PalmStart].
 * `tools/studio/across.sh HandInTour` with ALSO=this file. An open palm anywhere under the raft takes them; hands that want nothing do not.
 */
class HandInTour {
    private val unsafe = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe").let { it.isAccessible = true; it.get(null) as sun.misc.Unsafe }
    @Suppress("UNCHECKED_CAST") private fun <T> blank(c: Class<T>): T = unsafe.allocateInstance(c) as T
    private enum class What { Palm, PalmDown, Lap, Pinch }

    /** Seconds from the hand being there until the six are taken, or -1 within [long] seconds. */
    private fun play(what: What, seed: Int, long: Float): Float {
        val r = Random(seed * 7919L + what.ordinal); fun f(a: Float, b: Float) = a + r.nextFloat() * (b - a)
        val root = blank(com.pico.spatial.core.ecs.Entity::class.java); val ctx = SceneContext(blank(android.content.ContextWrapper::class.java), root, blank(com.jamesashley.expedition.kit.audio.Sfx::class.java), blank(com.jamesashley.expedition.kit.platform.Walls::class.java)) { null }
        SceneContext::class.java.getDeclaredField("targets").let { unsafe.putObject(ctx, unsafe.objectFieldOffset(it), object : com.jamesashley.expedition.kit.PickTargets(root) { override fun put(key: Any, x: Float, y: Float, z: Float, r: Float) {} }) }
        val eye = P3(0f, f(1.1f, 1.7f), 0f); ctx.eye = Vector3(eye.x, eye.y, eye.z); ctx.eyeHeight = eye.y; ctx.handsLive = true
        val placer = CampPlacer(ctx, RoomSurfaces(ctx), Levels.of(1)); val raft = eye + P3(0f, 0.014f - Scouts.LOW, -Scouts.AWAY); val side = if (r.nextBoolean()) 1 else 0; val s = if (side == 1) 1f else -1f
        val aim = when (what) { What.Lap -> P3(s * 0.15f, eye.y - 0.6f, -0.2f); What.Pinch -> raft + P3(f(-.05f, .05f), f(-.03f, .03f), f(-.02f, .04f)); else -> raft + P3(f(-.13f, .13f), f(-.09f, -.03f), f(-.03f, .06f)) }
        val p = FakePose(); val reader = PinchReader(); val err = Array(Joint.N) { FloatArray(3) }; val bent = f(0.08f, 0.28f); val tilt = f(-0.35f, 0.35f); val lean = f(-0.25f, 0.35f); var t = 0f
        while (t < 3f + long) { val dt = (1f / 82f) * f(0.8f, 1.25f); t += dt; ctx.time += dt
            // They look at the room, and at the six when the hand comes.
            val d = if (t < 3f && what != What.Lap) P3(kotlin.math.sin(t), -0.1f, -1f).unit() else (raft + P3(0f, .2f * kotlin.math.sin(t), 0f) - eye).unit(); ctx.look = Vector3(d.x, d.y, d.z); ctx.yaw = kotlin.math.atan2(-d.x, -d.z)
            val out = t > 3f; val up = out && what == What.Palm; val shut = out && what == What.Pinch && t > 3.6f; val q = 1f - exp(-dt / 0.12f)
            for (i in 0..3) p.curl[i] += ((if (up) bent else if (shut && i == 0) 0.42f else 0.3f) - p.curl[i]) * q; p.thumb += ((if (up) 0.05f else 0.3f) - p.thumb) * q
            p.roll += ((if (up) s * (PI.toFloat() + tilt) else 0f) - p.roll) * q; p.pitch += ((if (up) lean else 0.1f) - p.pitch) * q; p.touch = 0; p.touchK += ((if (shut) 0.8f else 0f) - p.touchK) * q
            val at = if (out) aim else P3(s * 0.2f, eye.y - 0.6f, -0.2f); val buf = ctx.jointPos; val b = side * Joint.N; p.wrist = Vector3(0f, 0f, 0f); FakeHand.write(p, buf, b, side == 0)
            val o = if (what == What.Pinch) { val i = buf[b + Joint.tip(0)]!!; val u = buf[b + Joint.THUMB_TIP]!!; Vector3((i.x + u.x) / 2, (i.y + u.y) / 2, (i.z + u.z) / 2) } else buf[b + Joint.PALM]!!
            p.wrist = Vector3(at.x - o.x, at.y - o.y, at.z - o.z); FakeHand.write(p, buf, b, side == 0)
            for (j in 0 until Joint.N) { val e = err[j]; val a = exp(-dt / 0.05f); for (i in 0..2) e[i] = e[i] * a + (r.nextGaussian() * 0.004 / sqrt(3f) * sqrt(1 - a * a)).toFloat(); buf[b + j] = buf[b + j]!!.let { Vector3(it.x + e[0], it.y + e[1], it.z + e[2]) } }
            ctx.poses[side].update(buf, dt); ctx.pinches[side] = reader.read(dt, buf[b + Joint.tip(0)], buf[b + Joint.THUMB_TIP], buf[b + Joint.PALM], thing = ctx.atThing[side]); ctx.atThing.fill(false)
            placer.rests(raft); placer.update(dt); if (placer.held) return if (t < 3f) -2f else t - 3f }
        return -1f
    }
    private fun all(what: What, long: Float): List<Float> { val l = (0 until 200).map { play(what, it, long) }.sorted(); val got = l.filter { it >= 0f }; println("$what: ${got.size} of 200 took them" + if (got.isEmpty()) "" else ", after %.1f s in the middle, %.1f s at the latest".format(got[got.size / 2], got.last())); return l }

    @Test fun openPalmUnderTheRaft_takesThem() { val l = all(What.Palm, 4f); assertTrue("${l.count { it < 0f }} were not noticed", l.count { it < 0f } <= 4) }
    @Test fun pinchAtTheRaft_takesThem() { val l = all(What.Pinch, 4f); assertTrue("${l.count { it < 0f }} were not noticed", l.count { it < 0f } <= 4) }
    @Test fun handThatWantsNothing_doesNotEndTheLooking() { assertTrue(all(What.PalmDown, 10f).all { it == -1f }); assertTrue(all(What.Lap, 10f).all { it == -1f }) }
}
