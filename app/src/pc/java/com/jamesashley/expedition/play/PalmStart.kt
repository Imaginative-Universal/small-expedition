package com.jamesashley.expedition.play

import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.platform.FakeHand
import com.jamesashley.expedition.kit.platform.FakePose
import com.jamesashley.expedition.kit.platform.Joint
import com.jamesashley.expedition.kit.platform.PinchReader
import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.P3
import com.pico.spatial.core.math.Vector3
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Random
import kotlin.math.*

/**
 * People at the very start: the tent waits, a ghost hand lies open under it, and they hold out their own. Joints -> HandPose, PinchReader ->
 * CampPlacer, as they ship; the hands are made up and so are all the numbers about people. No room is known here, so every camp is a cloud;
 * tables are CampsTest's. PEOPLE=300 by default:   bash tools/studio/palm-start.sh
 */
class PalmStart {
    /** Newcomer: beside and under the ghost hand, tilted, fingers a little bent. Tremor, Lost: the same with that on top. Both: two palms as a bowl, one goes away.
     *  Turned: turns the palm over in mid-air. Closed: makes a fist over the place at once. Idle: hands at rest or waving about, wants nothing. Pinch: takes it with the fingers. */
    enum class Kind { Newcomer, Tremor, Both, Lost, Turned, Closed, Idle, Pinch }
    private class Went(val took: Float, val set: Float, val early: Boolean, val byPalm: Boolean, val lostIt: Int, val off: Float)

    private val unsafe = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe").let { it.isAccessible = true; it.get(null) as sun.misc.Unsafe }
    @Suppress("UNCHECKED_CAST") private fun <T> blank(c: Class<T>): T = unsafe.allocateInstance(c) as T

    private fun play(kind: Kind, seed: Int, story: Boolean = false): Went {
        val r = Random(seed * 104729L + kind.ordinal); fun f(a: Float, b: Float) = a + r.nextFloat() * (b - a)
        val eye = P3(0f, 1.06f + f(-0.1f, 0.6f), 0f)
        val root = blank(com.pico.spatial.core.ecs.Entity::class.java)
        val ctx = SceneContext(blank(android.content.ContextWrapper::class.java), root, blank(com.jamesashley.expedition.kit.audio.Sfx::class.java), blank(com.jamesashley.expedition.kit.platform.Walls::class.java)) { null }
        SceneContext::class.java.getDeclaredField("targets").let { unsafe.putObject(ctx, unsafe.objectFieldOffset(it), object : com.jamesashley.expedition.kit.PickTargets(root) { override fun put(key: Any, x: Float, y: Float, z: Float, r: Float) {} }) }
        ctx.eye = Vector3(eye.x, eye.y, eye.z); ctx.eyeHeight = eye.y; ctx.handsLive = true
        val placer = CampPlacer(ctx, RoomSurfaces(ctx), Levels.of(1)); val busy = CampPlacer::class.java.getDeclaredField("asking").also { it.isAccessible = true }
        val main = if (r.nextFloat() < 0.1f) 0 else 1; val sx = if (main == 1) 1f else -1f
        val noise = if (kind == Kind.Tremor) f(0.004f, 0.007f) else f(0.002f, 0.005f); val shake = if (kind == Kind.Tremor) f(0.004f, 0.010f) else 0.001f; val hz = f(4f, 8f)
        val bent = f(0f, 0.12f); val tilt = f(-0.35f, 0.35f); val lean = f(-0.25f, 0.35f)
        val pose = Array(2) { FakePose() }; val err = Array(2) { Array(Joint.N) { FloatArray(3) } }; val out = FloatArray(2); val pinch = Array(2) { PinchReader() }
        val at = Array(2) { P3((if (it == 1) 1f else -1f) * 0.2f, eye.y - 0.5f, -0.25f) }
        // 0 at rest: palm down, half bent; 1 open and up; 2 turned over; 3 a fist, still up; 4 a pinch.
        val shape = IntArray(2); val mix = Array(2) { FakePose() }
        var clock = 0f; var took = -1f; var set = -1f; var early = false; var byPalm = false; var gone = 0; var was = false; var wants = false; var gaze = P3(0f, eye.y - 0.1f, -0.5f)
        fun say(s: String) { if (story) println("%6.2f %s".format(clock, s)) }
        fun frame() {
            val dt = (1f / 82f) * f(0.8f, 1.25f); clock += dt; ctx.time += dt
            val d = (gaze - eye).unit(); ctx.look = Vector3(d.x, d.y, d.z); ctx.yaw = atan2(-d.x, -d.z)
            for (k in 0..1) {
                val p = pose[k]; val m = mix[k]; val side = if (k == 1) 1f else -1f
                when (shape[k]) {
                    0 -> { m.set(0.35f, 0.3f); m.touch = -1; m.roll = 0f; m.pitch = -0.1f }
                    1 -> { m.set(bent, 0.05f); m.touch = -1; m.roll = side * (PI.toFloat() + tilt); m.pitch = lean }
                    2 -> { m.set(bent, 0.05f); m.touch = -1; m.roll = side * 0.2f; m.pitch = lean }
                    3 -> { m.set(0.95f, 0.8f); m.touch = -1; m.roll = side * (PI.toFloat() + tilt); m.pitch = lean }
                    else -> { m.set(0.25f, 0.3f); m.curl[0] = 0.42f; m.touch = 0; m.touchK = 0.8f; m.roll = 0f; m.pitch = 0.1f }
                }
                val q = 1f - exp(-dt / 0.12f); for (i in 0..3) p.curl[i] += (m.curl[i] - p.curl[i]) * q; p.thumb += (m.thumb - p.thumb) * q; p.roll += (m.roll - p.roll) * q; p.pitch += (m.pitch - p.pitch) * q
                p.touch = 0; p.touchK += ((if (m.touch == 0) m.touchK else 0f) - p.touchK) * q
                // The hand is where its palm is to be, or its fingertips when it pinches.
                val s = shake * sin(clock * hz * 2 * PI.toFloat() + k); val t = at[k] + P3(s, s * 0.6f, 0f)
                val buf = ctx.jointPos; val b = k * Joint.N; p.wrist = Vector3(0f, 0f, 0f); FakeHand.write(p, buf, b, k == 0)
                val o = if (shape[k] == 4) { val i = buf[b + Joint.tip(0)]!!; val u = buf[b + Joint.THUMB_TIP]!!; Vector3((i.x + u.x) / 2, (i.y + u.y) / 2, (i.z + u.z) / 2) } else buf[b + Joint.PALM]!!
                p.wrist = Vector3(t.x - o.x, t.y - o.y, t.z - o.z); FakeHand.write(p, buf, b, k == 0)
                out[k] -= dt; if (out[k] < -0.3f && r.nextFloat() < dt / (if (kind == Kind.Lost) 1.5f else 10f)) out[k] = f(0.1f, if (kind == Kind.Lost) 0.7f else 0.3f)
                if (out[k] > 0f) { for (j in 0 until Joint.N) buf[b + j] = null } else for (j in 0 until Joint.N) { val e = err[k][j]; val a = exp(-dt / 0.05f); for (i in 0..2) e[i] = e[i] * a + (r.nextGaussian() * noise / sqrt(3f) * sqrt(1 - a * a)).toFloat(); buf[b + j] = buf[b + j]!!.let { Vector3(it.x + e[0], it.y + e[1], it.z + e[2]) } }
                ctx.poses[k].update(buf, dt); ctx.pinches[k] = pinch[k].read(dt, buf[b + Joint.tip(0)], buf[b + Joint.THUMB_TIP], buf[b + Joint.PALM], thing = ctx.atThing[k])
            }
            ctx.atThing.fill(false)
            placer.update(dt); val end = System.nanoTime() + 200_000_000L; while (busy.getBoolean(placer) && System.nanoTime() < end) Thread.onSpinWait()
            if (placer.held && !was) { if (took < 0f) took = clock; byPalm = placer.palm != null; say("taken, by palm $byPalm") }
            if (was && !placer.held && placer.placed == null) { gone++; say("gone from the hand") }
            was = placer.held
            if (placer.placed != null && set < 0f) { set = clock; early = !wants; say("set down${if (early) " though nobody wanted it" else ""}") }
        }
        fun run(s: Float, each: (Float) -> Unit = {}) { val t = clock; while (clock < t + s && set < 0f) { each(((clock - t) / s).coerceIn(0f, 1f)); frame() } }
        fun go(k: Int, to: () -> P3, s: Float) { val from = at[k]; run(s) { q -> val e = q * q * (3 - 2 * q); at[k] = from + (to() - from) * e } }
        run(f(1f, 3f))
        val t0: Float
        if (kind == Kind.Idle) {
            // Twenty seconds: resting, reaching about palm down, showing somebody the tent, a loose fist.
            t0 = clock
            while (clock < t0 + 20f && set < 0f) { val k = r.nextInt(2); shape[k] = intArrayOf(0, 0, 2, 3, 0)[r.nextInt(5)]; val a = P3(f(-0.35f, 0.35f), eye.y - f(0.05f, 0.55f), -f(0.2f, 0.55f)); go(k, { a }, f(0.4f, 1.2f)); run(f(0.2f, 1.5f)) }
            return Went(took, set, early, byPalm, gone, 0f)
        }
        if (kind == Kind.Pinch) {
            var tries = 0; t0 = clock
            while (took < 0f && tries++ < 6) { shape[main] = 0; val e = P3(f(-0.05f, 0.05f), f(-0.05f, 0.05f), f(-0.03f, 0.03f)); go(main, { placer.tent + e }, f(0.6f, 1.1f)); shape[main] = 4; run(0.6f); if (took < 0f) { shape[main] = 0; run(0.6f) } }
            wants = true; val p = at[main]; go(main, { p + P3(0f, -0.15f, -0.15f) }, 1.2f); shape[main] = 0; run(1f)
            return Went(if (took < 0f) -1f else took - t0, set, early, byPalm, gone, 0f)
        }
        // The hand comes open under the ghost hand: beside it by up to 7 cm, and up to 10 cm lower.
        val by = P3(f(-0.07f, 0.07f), -f(-0.02f, 0.10f), f(-0.06f, 0.06f)); val ghost = placer.showPalm ?: (placer.tent - P3(0f, 0.06f, 0f)); val aim = ghost + by
        gaze = placer.tent; shape[main] = 1
        if (kind == Kind.Both) { shape[1 - main] = 1; val a = at[1 - main]; val goal = aim - P3(sx * 0.09f, 0f, 0f); val from = at[main]; val s = f(0.7f, 1.4f); run(s) { q -> val e = q * q * (3 - 2 * q); at[main] = from + (aim - from) * e; at[1 - main] = a + (goal - a) * e } } else go(main, { aim }, f(0.7f, 1.4f))
        t0 = clock; run(f(1.5f, 4f)); val taken = took
        if (kind == Kind.Both) { val k = r.nextInt(2); shape[k] = 0; val a = at[k]; go(k, { a + P3((if (k == 1) 1f else -1f) * 0.25f, -0.35f, 0.1f) }, 0.8f); if (k == main) { val o = at[1 - main]; run(0.5f) { at[1 - main] = o } } }
        val k = if (kind == Kind.Both) (if (shape[main] == 1) main else 1 - main) else main
        if (kind == Kind.Turned) { shape[k] = 2; run(1.5f); val back = gone; val far = placer.tent.to(P3(0f, eye.y - 0.1f, -0.5f)); return Went(if (taken < 0f) -1f else max(0f, taken - t0), set, early, byPalm, back, far) }
        // Down over the outline, as near as the arm goes without stretching.
        wants = true; val t1 = clock; val high = f(0.02f, 0.12f); val o = placer.offer ?: placer.suggest(); val reach = f(0.42f, 0.58f)
        val flat = P3(o.foot.x - eye.x, 0f, o.foot.z - eye.z).unit(); val goal = P3(eye.x + flat.x * reach, o.foot.y + high, eye.z + flat.z * reach); gaze = o.foot
        go(k, { goal }, f(0.9f, 2f)); if (kind == Kind.Closed) shape[k] = 3; val t2 = clock; run(6f)
        return Went(if (taken < 0f) -1f else max(0f, taken - t0), if (set < 0f) -1f else max(0f, set - (if (kind == Kind.Closed) t2 else t2)), early, byPalm, gone, 0f)
    }

    @Test fun aPalmTakesTheCamp_andSetsItDown() {
        System.getenv("STORY")?.takeIf { it.isNotBlank() }?.let { s -> val (k, n) = s.split(' '); for (i in n.split(',')) { println("person $i"); play(Kind.valueOf(k), i.toInt(), true) }; return }
        val n = System.getenv("PEOPLE")?.toIntOrNull() ?: 300; val bad = ArrayList<String>()
        for (kind in Kind.entries) {
            val all = (0 until n).map { play(kind, it) }
            fun pc(f: (Went) -> Boolean) = all.count(f) * 100f / n
            fun who(f: (Went) -> Boolean) = all.indices.filter { f(all[it]) }.take(6).joinToString(" ")
            fun mid(v: List<Float>, q: Float) = v.sorted().let { if (it.isEmpty()) Float.NaN else it[((it.size - 1) * q).toInt()] }
            val line = when (kind) {
                Kind.Idle -> { if (pc { it.took >= 0f && it.byPalm } > 0f) bad += "Idle took"; "taken by a palm nobody held out %.1f%% (${who { it.took >= 0f && it.byPalm }}), by a pinch %.1f%%, set down %.1f%%".format(pc { it.took >= 0f && it.byPalm }, pc { it.took >= 0f && !it.byPalm }, pc { it.set >= 0f }) }
                Kind.Turned -> { if (pc { it.took >= 0f } < 95f || pc { it.set >= 0f } > 0f) bad += "Turned"; "taken %.1f%%; of all, set down by turning away in mid-air %.1f%% (${who { it.set >= 0f }}), floated back %.1f%% (not: ${who { it.lostIt == 0 }}), %.2f m from where they waited".format(pc { it.took >= 0f }, pc { it.set >= 0f }, pc { it.lostIt > 0 }, mid(all.map { it.off }, 0.95f)) }
                Kind.Pinch -> { if (pc { it.took >= 0f && it.set >= 0f && !it.byPalm } < 95f) bad += "Pinch"; "taken %.1f%%, and set down %.1f%%, by a palm %.1f%%".format(pc { it.took >= 0f }, pc { it.set >= 0f }, pc { it.byPalm }) }
                else -> { val ok = pc { it.byPalm && it.took in 0f..2f && it.set in 0f..3f && !it.early }; if (ok < 95f) bad += "$kind %.1f".format(ok)
                    "all as meant %.1f%%; taken within 2 s %.1f%% (median %.2f s; not: ${who { it.took !in 0f..2f }}), set down within 3 s of getting there %.1f%% (median %.2f s; not: ${who { it.set !in 0f..3f }}), too early %.1f%% (${who { it.early }}), lost on the way %.1f%% (${who { it.lostIt > 0 }})".format(ok, pc { it.took in 0f..2f }, mid(all.filter { it.took >= 0f }.map { it.took }, .5f), pc { it.set in 0f..3f }, mid(all.filter { it.set >= 0f }.map { it.set }, .5f), pc { it.early }, pc { it.lostIt > 0 }) }
            }
            println("$kind, $n people: $line")
        }
        assertEquals("[]", bad.toString())
    }
}
