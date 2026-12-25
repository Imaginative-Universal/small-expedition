package com.jamesashley.expedition.play

import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.platform.FakeHand
import com.jamesashley.expedition.kit.platform.FakePose
import com.jamesashley.expedition.kit.platform.Joint
import com.jamesashley.expedition.kit.platform.PinchReader
import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif
import com.pico.spatial.core.math.Vector3
import org.junit.Test
import java.util.Random
import kotlin.math.*

/**
 * Hands of many kinds on expedition 3, which cannot be begun without an open palm: joints -> HandPose, PalmRead, Palms -> Trek, as they ship. The hand is held under the
 * ledge the ghost palm shows until somebody stands on it, then carried to where it shows, until somebody steps off. WHAT=PalmThird bash tools/studio/first-rope.sh
 * The people are made up; only the curls of Usual come from a real hand (headset, 2026-12-24).
 */
class PalmThird {
    /** Sleeve: the wrist and with it the hand is lost every second or so. Fist, Relaxed: hands that hold out nothing, and lie palm up at the ledge. */
    enum class Sort { Usual, Left, Small, Stiff, Stiffer, Shaking, Trembling, Sleeve, Tilt35, Tilt45, Tilt55, Fist, Relaxed }
    private class Went(val on: Float, val off: Float, val met: Boolean)

    private val unsafe = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe").let { it.isAccessible = true; it.get(null) as sun.misc.Unsafe }
    @Suppress("UNCHECKED_CAST") private fun <T> blank(c: Class<T>): T = unsafe.allocateInstance(c) as T
    private val rock by lazy { Massif(Levels.of(3)) }

    private fun play(sort: Sort, seed: Int, kind: Boolean, story: Boolean = false): Went {
        val r = Random(seed * 7919L + 13); fun f(a: Float, b: Float) = a + r.nextFloat() * (b - a)
        val eye = P3(0f, 1.06f + f(-0.08f, 0.5f), 0f); val stand = Stand(P3(f(-0.1f, 0.1f), eye.y - Camps.under(Levels.of(3)), -Camps.NEAR - f(0f, 0.1f)), 0f, Base.Cloud)
        val run = Trek(Levels.of(3).placed(stand.foot, stand.yaw), rock.placed(stand, NoSurfaces), eye, Tuning())
        val ctx = SceneContext(blank(android.content.ContextWrapper::class.java), blank(com.pico.spatial.core.ecs.Entity::class.java), blank(com.jamesashley.expedition.kit.audio.Sfx::class.java), blank(com.jamesashley.expedition.kit.platform.Walls::class.java)) { null }
        ctx.eye = Vector3(eye.x, eye.y, eye.z); ctx.eyeHeight = eye.y; ctx.handsLive = true
        val palms = Palms(ctx, kind); val k = if (sort == Sort.Left) 0 else 1; val side = if (k == 1) 1f else -1f
        val pose = FakePose(); val curl = when (sort) { Sort.Stiff -> f(0.36f, 0.50f); Sort.Stiffer -> f(0.50f, 0.58f); Sort.Fist -> f(0.80f, 1f); Sort.Relaxed -> f(0.62f, 0.75f); else -> f(0.08f, 0.28f) }
        for (i in 0..3) pose.curl[i] = (curl + f(-0.04f, 0.04f)).coerceAtLeast(0f); pose.thumb = if (sort == Sort.Fist) 0.8f else 0.1f; pose.touch = -1
        val tilt = when (sort) { Sort.Tilt35 -> 35f; Sort.Tilt45 -> 45f; Sort.Tilt55 -> 55f; else -> f(0f, 20f) } * PI.toFloat() / 180
        // Turned about the forearm, as somebody whose arm does not turn further; the usual ones a little nose up or down as well.
        pose.roll = side * (PI.toFloat() - tilt); pose.pitch = f(-0.1f, 0.1f)
        val size = if (sort == Sort.Small) f(0.62f, 0.75f) else 1f; val hz = f(4f, 7f); val shake = when (sort) { Sort.Shaking -> f(0.002f, 0.005f); Sort.Trembling -> f(0.006f, 0.010f); else -> 0.0008f }
        val pinch = PinchReader(); val err = Array(Joint.N) { FloatArray(3) }; var out = 0f; var at = P3(side * 0.2f, eye.y - 0.45f, -0.25f); var clock = 0f; var met = false; val b = k * Joint.N
        val events = ArrayList<Event>(); var on = -1f; var off = -1f; val seat = P3(f(-0.03f, 0.03f), -f(0.02f, 0.06f), f(0f, 0.05f))
        fun frame() {
            val dt = (1f / 82f) * f(0.8f, 1.25f); clock += dt; ctx.time += dt; run.byEyes = true
            val s = shake * sin(clock * hz * 2 * PI.toFloat()); val t = at + P3(s, s * 0.6f, 0f); val buf = ctx.jointPos
            pose.wrist = Vector3(0f, 0f, 0f); FakeHand.write(pose, buf, b, k == 0); val o = buf[b + Joint.PALM]!!
            out -= dt; if (sort == Sort.Sleeve && out < -0.25f && r.nextFloat() < dt / 1.2f) out = f(0.1f, 0.5f)
            for (j in 0 until Joint.N) { val e = err[j]; val a = exp(-dt / 0.05f); for (i in 0..2) e[i] = e[i] * a + (r.nextGaussian() * 0.0035 / sqrt(3f) * sqrt(1 - a * a)).toFloat(); val v = buf[b + j]!!
                buf[b + j] = if (out > 0f) null else Vector3(t.x + (v.x - o.x) * size + e[0], t.y + (v.y - o.y) * size + e[1], t.z + (v.z - o.z) * size + e[2]) }
            ctx.poses[k].update(buf, dt); ctx.pinches[k] = pinch.read(dt, buf[b + Joint.tip(0)], buf[b + Joint.THUMB_TIP], buf[b + Joint.PALM])
            run.move(k, null, eye, (at - eye).unit()); palms.feed(run, dt); run.step(dt); if (ctx.poses[k].bends > 0f || ctx.poses[k].leans > 0f) met = true
            events.clear(); run.drain(events); for (e in events) { if (story) println("%6.2f $e".format(clock)); if (e is Event.SteppedOnPalm && on < 0f) on = clock; if (e is Event.SteppedOffPalm && off < 0f) off = clock }
        }
        var c: Cue? = null; while (clock < 12f && c == null) { frame(); c = run.hint()?.takeIf { it.flat && it.to != null } }
        val cue = c ?: return Went(-9f, -9f, false); val from = cue.at; val to = cue.to!!
        val t0 = clock; val a = at; while (clock < t0 + 0.9f) { val q = (clock - t0) / 0.9f; at = a + (from + seat - a) * (q * q * (3 - 2 * q)); frame() }
        val t1 = clock; on = -1f; while (clock < t1 + 10f && on < 0f) frame(); if (story) println("%6.2f at the ledge since %.2f: ${palms.read[k].let { "on ${it.on} open ${it.open} level ${it.level}" }}, hand's speed ${palms.read[k].speed}".format(clock, t1))
        if (on < 0f) return Went(-1f, -1f, met)
        val t2 = clock; while (clock < t2 + 2.5f) frame()
        val t3 = clock; val d = at; off = -1f; while (clock < t3 + 1.6f) { val q = (clock - t3) / 1.6f; at = d + (to + seat - d) * (q * q * (3 - 2 * q)); frame() }
        val t4 = clock; while (clock < t4 + 8f && off < 0f) frame()
        return Went(on - t1, if (off < 0f) -1f else max(0f, off - t4), met)
    }

    @Test fun handsOfManyKinds() {
        System.getenv("STORY")?.takeIf { it.isNotBlank() }?.let { val (s, n) = it.split(' '); play(Sort.valueOf(s), n.toInt(), true, true); return }
        val n = System.getenv("PEOPLE")?.toIntOrNull() ?: 60; val bad = ArrayList<String>()
        println("| Hand | somebody steps on | half of them within | nine of ten within | and is set down | without being met halfway | needed it |")
        for (s in Sort.entries) {
            val old = (0 until n).count { play(s, it, false).on >= 0f } * 100f / n; val all = (0 until n).map { play(s, it, true) }
            val on = all.filter { it.on >= 0f }.map { it.on }.sorted(); val p = on.size * 100f / n
            println("| $s | %.0f%% | %.1f s | %.1f s | %.0f%% | %.0f%% | %.0f%% |".format(p, on.getOrElse(on.size / 2) { Float.NaN }, on.getOrElse(on.size * 9 / 10) { Float.NaN }, all.count { it.off >= 0f } * 100f / n, old, all.count { it.met } * 100f / n))
            if (s == Sort.Fist && p > 0f) bad += "a fist carries"
            if (s !in listOf(Sort.Fist, Sort.Relaxed, Sort.Tilt55) && p < 95f) bad += "$s %.0f".format(p)
        }
        org.junit.Assert.assertEquals("[]", bad.toString())
    }
}
