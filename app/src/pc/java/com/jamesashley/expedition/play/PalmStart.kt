package com.jamesashley.expedition.play

import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.platform.FakeHand
import com.jamesashley.expedition.kit.platform.FakePose
import com.jamesashley.expedition.kit.platform.Ground
import com.jamesashley.expedition.kit.platform.Joint
import com.jamesashley.expedition.kit.platform.PinchReader
import com.jamesashley.expedition.kit.platform.Soup
import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.P3
import com.pico.spatial.core.math.Vector3
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Random
import kotlin.math.*

/**
 * People at the very start: the tent waits, a ghost hand lies open under it, and they hold out their own. Joints -> HandPose, PinchReader ->
 * CampPlacer, as they ship; the hands are made up and so are all the numbers about people. No room is known, so every camp is a cloud, but to those
 * of Table and Wall. "Off the hand": from the middle of the palm (or the fingertips) to where the tent then stands. PEOPLE=300 by default:   bash tools/studio/palm-start.sh
 */
class PalmStart {
    /** Newcomer: beside and under the ghost hand, tilted, fingers a little bent. Tremor, Lost: the same with that on top. Both: two palms as a bowl, one goes away.
     *  Turned: turns the palm over in mid-air. Closed: makes a fist over the place at once. Idle: hands at rest or waving about, wants nothing. Pinch: takes it with the fingers.
     *  Moved: as Newcomer, with all eight expeditions in turn, as after "Move the mountain". Table, Wall: the same with a table of some size ahead, or a wall. PinchTable: with the fingers.
     *  Stiff: a hand that does not open flat, or is held 35 to 45 degrees askew. Bed, Room: they lift them up to the face first and look at them, over a bed (film o17), or in a room with six pieces of furniture somewhere. */
    /** Owner: pinches the tent with the finger curls of the headset log of 24 December (0.64 0.75 0.71 0.67, a least curl of 0.79 at the most), from fingers half open; the other hand rests as his did. */
    enum class Kind { Newcomer, Tremor, Both, Lost, Turned, Closed, Idle, Pinch, Moved, Table, Wall, PinchTable, Bed, Room, Stiff, Owner }
    private class Went(val took: Float, val set: Float, val early: Boolean, val byPalm: Boolean, val lostIt: Int, val off: Float) {
        /** Off the hand to the side, and down from it; whether a hand gets to every ledge of the ways; what it stands on; the expedition. */
        var aside = -1f; var fall = 0f; var reach = false; var on = ""; var level = 1; var moves = 0
        /** The camp under the eye, degrees; from the nearer shoulder, metres; and of its way from the hand what goes out from the player, and what goes to the side. */
        var steep = 0f; var arm = 0f; var slid = 0f; var side = 0f
        /** Frames with the camp in the hand; of those with a cloud less than 15 cm over something real or under it, and with nothing offered; changes from a top to a cloud or back. */
        var frames = 0; var inside = 0; var none = 0; var flips = 0; var waits = 0; var insideWaits = 0; var first = ""
    }

    private val unsafe = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe").let { it.isAccessible = true; it.get(null) as sun.misc.Unsafe }
    @Suppress("UNCHECKED_CAST") private fun <T> blank(c: Class<T>): T = unsafe.allocateInstance(c) as T

    private val CURLS = floatArrayOf(0.64f, 0.75f, 0.71f, 0.67f)
    private fun table(k: Kind) = k == Kind.Table || k == Kind.PinchTable || k == Kind.Bed

    /** A cloud at [s] stands in, under or less than 15 cm over something real: counted by itself, not with the placer's own code. */
    private fun inside(g: Ground, s: com.jamesashley.expedition.sim.Stand): Boolean {
        var n = 0; var u = -0.40f
        while (u <= 0.401f) { var v = -0.20f; while (v <= 0.201f) { var hit = false; g.eachLevel(s.foot.x + cos(s.yaw) * u + sin(s.yaw) * v, s.foot.z - sin(s.yaw) * u + cos(s.yaw) * v) { y -> if (y > s.foot.y - 0.145f && y < s.foot.y + 0.54f) hit = true }; if (hit) n++; v += 0.05f }; u += 0.05f }
        return n >= 6
    }

    private fun play(kind: Kind, seed: Int, story: Boolean = false): Went {
        val r = Random(seed * 104729L + kind.ordinal); fun f(a: Float, b: Float) = a + r.nextFloat() * (b - a)
        val eye = P3(0f, 1.06f + f(-0.1f, 0.6f), 0f)
        val root = blank(com.pico.spatial.core.ecs.Entity::class.java)
        val ctx = SceneContext(blank(android.content.ContextWrapper::class.java), root, blank(com.jamesashley.expedition.kit.audio.Sfx::class.java), blank(com.jamesashley.expedition.kit.platform.Walls::class.java)) { null }
        SceneContext::class.java.getDeclaredField("targets").let { unsafe.putObject(ctx, unsafe.objectFieldOffset(it), object : com.jamesashley.expedition.kit.PickTargets(root) { override fun put(key: Any, x: Float, y: Float, z: Float, r: Float) {} }) }
        ctx.eye = Vector3(eye.x, eye.y, eye.z); ctx.eyeHeight = eye.y; ctx.handsLive = true
        val eight = kind >= Kind.Moved; val level = Levels.of(if (eight) 1 + seed % 8 else 1); val surfaces = RoomSurfaces(ctx)
        // A table 0.8 to 1.6 m wide and 0.5 to 0.8 m deep, its edge 0.25 to 0.45 m ahead; or a wall 0.9 to 1.2 m ahead, a little askew.
        val table = table(kind); val high0 = eye.y - f(0.42f, if (eye.y > 1.3f) 0.8f else 0.55f); val edge = f(0.25f, 0.45f); val deep = if (kind == Kind.Bed) f(1.4f, 2f) else f(0.5f, 0.8f); val half = if (kind == Kind.Bed) f(0.7f, 1f) else f(0.4f, 0.8f); val mid = f(-0.2f, 0.2f); var real: Ground? = null
        if (table || kind == Kind.Wall || kind == Kind.Room) {
            val s = Soup(); fun p(x: Float, y: Float, z: Float) = Vector3(x, y, z)
            s.quad(p(-3f, 0f, -3f), p(3f, 0f, -3f), p(3f, 0f, 3f), p(-3f, 0f, 3f))
            if (table) s.box(mid, 0f, -edge - deep / 2, half, high0, deep / 2) else if (kind == Kind.Room) repeat(6) { s.box(f(-1.8f, 1.8f), 0f, f(-1.8f, 1.8f).let { z -> if (abs(z) < 0.5f) z + 1f else z }, f(0.1f, 0.6f), f(0.3f, 1.4f), f(0.1f, 0.5f)) } else { val a = f(-0.3f, 0.3f); val d = f(0.9f, 1.2f); val nx = sin(a); val nz = cos(a); fun w(u: Float, y: Float) = p(-nx * d + nz * u, y, -nz * d - nx * u)
                s.quad(w(-1.2f, 0f), w(1.2f, 0f), w(1.2f, 2.4f), w(-1.2f, 2.4f)) }
            val source = blank(com.jamesashley.expedition.kit.platform.RoomSource::class.java)
            com.jamesashley.expedition.kit.platform.RoomSource::class.java.getDeclaredField("ground").let { it.isAccessible = true; it.set(source, Ground(s.result(), eye.x, eye.y, eye.z).also { g -> real = g }) }
            RoomSurfaces::class.java.getDeclaredField("from").let { it.isAccessible = true; it.set(surfaces, source) }
        }
        val placer = CampPlacer(ctx, surfaces, level); val busy = CampPlacer::class.java.getDeclaredField("asking").also { it.isAccessible = true }
        val main = if (r.nextFloat() < 0.1f) 0 else 1; val sx = if (main == 1) 1f else -1f
        val noise = if (kind == Kind.Tremor) f(0.004f, 0.007f) else f(0.002f, 0.005f); val shake = if (kind == Kind.Tremor) f(0.004f, 0.010f) else 0.001f; val hz = f(4f, 8f)
        val owner = kind == Kind.Owner; val curls = if (owner) f(-0.08f, 0.15f) else 0f
        val stiff = kind == Kind.Stiff; val bent = if (stiff) f(0.30f, 0.58f) else f(0.08f, 0.28f); val tilt = if (stiff) f(0.6f, 0.75f) * (if (r.nextBoolean()) 1f else -1f) else f(-0.35f, 0.35f); val lean = f(-0.25f, 0.35f)
        val pose = Array(2) { FakePose() }; val err = Array(2) { Array(Joint.N) { FloatArray(3) } }; val out = FloatArray(2); val pinch = Array(2) { PinchReader() }
        val at = Array(2) { P3((if (it == 1) 1f else -1f) * 0.2f, eye.y - 0.5f, -0.25f) }
        // 0 at rest: palm down, half bent; 1 open and up; 2 turned over; 3 a fist, still up; 4 a pinch; 5 the fingers of a pinch open, the hand where it was.
        val shape = IntArray(2); val mix = Array(2) { FakePose() }
        var clock = 0f; var took = -1f; var set = -1f; var early = false; var byPalm = false; var gone = 0; var was = false; var wants = false; var gaze = P3(0f, eye.y - 0.1f, -0.5f)
        val seen = Went(0f, 0f, false, false, 0, 0f); var kindWas = ""
        if (story) android.util.Log.lines.set(ArrayList())
        fun say(s: String) { if (story) println("%6.2f %s".format(clock, s)) }
        fun frame() {
            val dt = (1f / 82f) * f(0.8f, 1.25f); clock += dt; ctx.time += dt
            val d = (gaze - eye).unit(); ctx.look = Vector3(d.x, d.y, d.z); ctx.yaw = atan2(-d.x, -d.z)
            for (k in 0..1) {
                val p = pose[k]; val m = mix[k]; val side = if (k == 1) 1f else -1f
                when (shape[k]) {
                    0, 5 -> { m.set(0.35f, 0.3f); if (owner && k != main) { m.set(0.84f, 0.6f); m.curl[0] = 0.67f }; m.touch = -1; m.roll = 0f; m.pitch = -0.1f }
                    1 -> { m.set(bent, 0.05f); m.touch = -1; m.roll = side * (PI.toFloat() + tilt); m.pitch = lean }
                    2 -> { m.set(bent, 0.05f); m.touch = -1; m.roll = side * 0.2f; m.pitch = lean }
                    3 -> { m.set(0.95f, 0.8f); m.touch = -1; m.roll = side * (PI.toFloat() + tilt); m.pitch = lean }
                    else -> { if (owner) { for (i in 0..3) m.curl[i] = (CURLS[i] + curls).coerceAtMost(0.9f); m.thumb = 0.4f } else { m.set(0.25f, 0.3f); m.curl[0] = 0.42f }; m.touch = 0; m.touchK = if (owner) 0.95f else 0.8f; m.roll = 0f; m.pitch = 0.1f }
                }
                val q = 1f - exp(-dt / 0.12f); for (i in 0..3) p.curl[i] += (m.curl[i] - p.curl[i]) * q; p.thumb += (m.thumb - p.thumb) * q; p.roll += (m.roll - p.roll) * q; p.pitch += (m.pitch - p.pitch) * q
                p.touch = 0; p.touchK += ((if (m.touch == 0) m.touchK else 0f) - p.touchK) * q
                // The hand is where its palm is to be, or its fingertips when it pinches.
                val s = shake * sin(clock * hz * 2 * PI.toFloat() + k); val t = at[k] + P3(s, s * 0.6f, 0f)
                val buf = ctx.jointPos; val b = k * Joint.N; p.wrist = Vector3(0f, 0f, 0f); FakeHand.write(p, buf, b, k == 0)
                val o = if (shape[k] >= 4) { val i = buf[b + Joint.tip(0)]!!; val u = buf[b + Joint.THUMB_TIP]!!; Vector3((i.x + u.x) / 2, (i.y + u.y) / 2, (i.z + u.z) / 2) } else buf[b + Joint.PALM]!!
                p.wrist = Vector3(t.x - o.x, t.y - o.y, t.z - o.z); FakeHand.write(p, buf, b, k == 0)
                out[k] -= dt; if (out[k] < -0.3f && r.nextFloat() < dt / (if (kind == Kind.Lost) 1.5f else 10f)) out[k] = f(0.1f, if (kind == Kind.Lost) 0.7f else 0.3f)
                if (out[k] > 0f) { for (j in 0 until Joint.N) buf[b + j] = null } else for (j in 0 until Joint.N) { val e = err[k][j]; val a = exp(-dt / 0.05f); for (i in 0..2) e[i] = e[i] * a + (r.nextGaussian() * noise / sqrt(3f) * sqrt(1 - a * a)).toFloat(); buf[b + j] = buf[b + j]!!.let { Vector3(it.x + e[0], it.y + e[1], it.z + e[2]) } }
                ctx.poses[k].update(buf, dt); ctx.pinches[k] = pinch[k].read(dt, buf[b + Joint.tip(0)], buf[b + Joint.THUMB_TIP], buf[b + Joint.PALM], thing = ctx.atThing[k])
            }
            ctx.atThing.fill(false)
            placer.update(dt); val end = System.nanoTime() + 200_000_000L; while (busy.getBoolean(placer) && System.nanoTime() < end) Thread.onSpinWait()
            if (placer.held && !was) { if (took < 0f) took = clock; byPalm = placer.palm != null; say("taken, by palm $byPalm") }
            if (story) android.util.Log.lines.get()?.let { l -> l.filter { it.startsWith("camp: ") }.forEach { say("   log $it; shapes ${shape.toList()}, curls ${ctx.poses.map { p -> p.curl.joinToString("/") { "%.2f".format(it) } }}") }; l.clear() }
            if (was && !placer.held && placer.placed == null) { gone++; say("gone from the hand") }
            was = placer.held
            real?.let { g -> if (placer.placed == null) { val o = placer.offer; val bad = o != null && "${o.on}" == "Cloud" && inside(g, o)
                if (placer.held) { seen.frames++; if (o == null) seen.none++; if (bad) { seen.inside++; if (seen.inside == 1) seen.first = "%.1f s, tent ${placer.tent}, ${CampPlacer.say(o!!)}".format(clock) }
                    if (o != null) { if (kindWas != "" && kindWas != "${o.on}") { seen.flips++; say("from $kindWas to ${CampPlacer.say(o)}, tent ${placer.tent}") }; kindWas = "${o.on}" } }
                else { seen.waits++; if (bad) seen.insideWaits++ } } }
            if (placer.placed != null && set < 0f) { set = clock; early = !wants; say("set down${if (early) " though nobody wanted it" else ""}") }
        }
        fun Went.where(k: Int): Went { this.level = level.id; frames = seen.frames; inside = seen.inside; none = seen.none; flips = seen.flips; waits = seen.waits; insideWaits = seen.insideWaits; first = seen.first; val s = placer.placed ?: return this; val m = placer.campOf(s); aside = hypot(at[k].x - m.x, at[k].z - m.z); fall = at[k].y - m.y; on = "${s.on}"; val h = hypot(at[k].x, at[k].z).coerceAtLeast(0.05f); steep = Math.toDegrees(atan2(eye.y - m.y, hypot(m.x, m.z)).toDouble()).toFloat(); slid = ((m.x - at[k].x) * at[k].x + (m.z - at[k].z) * at[k].z) / h; side = abs((m.x - at[k].x) * at[k].z - (m.z - at[k].z) * at[k].x) / h
            arm = atan2(-s.foot.x, -s.foot.z).let { w0 -> listOf(0.18f, -0.18f).minOf { m.to(P3(cos(w0) * it, eye.y - 0.25f, -sin(w0) * it)) } }
            val q = level.placed(s.foot, s.yaw); val w = atan2(eye.x - s.foot.x, eye.z - s.foot.z)
            reach = level.legs.flatMap { it.way + it.goal }.distinct().all { i -> listOf(0.18f, -0.18f).minOf { q.ledge(i).at.to(P3(eye.x + cos(w) * it, eye.y - 0.25f, eye.z - sin(w) * it)) } <= 0.80f }; return this }
        /** The place somebody chooses for the camp: on the table where there is one, else anywhere in easy reach. */
        fun place(): P3 { val high = f(0.02f, 0.12f)
            if (table) repeat(50) { val x = mid + f(-half + 0.06f, half - 0.06f); val z = -edge - f(0.06f, deep - 0.06f); if (hypot(x, z) < f(0.45f, 0.62f)) return P3(x, high0 + 0.02f + high * 0.6f, z) }
            val o = placer.offer ?: placer.suggest(); val a = f(-0.45f, 0.45f); val d = f(0.42f, 0.58f); return P3(-sin(a) * d, o.foot.y + high, -cos(a) * d) }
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
        if (kind == Kind.Pinch || kind == Kind.PinchTable || owner) {
            var tries = 0; t0 = clock
            while (took < 0f && tries++ < 6) { shape[main] = 0; val e = P3(f(-0.05f, 0.05f), f(-0.05f, 0.05f), f(-0.03f, 0.03f)); go(main, { placer.tent + e }, f(0.6f, 1.1f)); shape[main] = 4; run(0.6f); if (took < 0f) { shape[main] = 0; run(0.6f) } }
            wants = true; val p = place() + P3(0f, 0.05f, 0f); go(main, { p }, 1.2f); run(f(0.1f, 0.5f)); shape[main] = if (owner) 5 else 0; run(1f)
            return Went(if (took < 0f) -1f else took - t0, set, early, byPalm, gone, 0f).where(main)
        }
        // The hand comes open under the ghost hand: beside it by up to 7 cm, and up to 10 cm lower.
        val by = P3(f(-0.07f, 0.07f), -f(-0.02f, 0.10f), f(-0.06f, 0.06f)); val ghost = placer.showPalm ?: (placer.tent - P3(0f, 0.06f, 0f)); val aim = ghost + by
        gaze = placer.tent; shape[main] = 1
        if (kind == Kind.Both) { shape[1 - main] = 1; val a = at[1 - main]; val goal = aim - P3(sx * 0.09f, 0f, 0f); val from = at[main]; val s = f(0.7f, 1.4f); run(s) { q -> val e = q * q * (3 - 2 * q); at[main] = from + (aim - from) * e; at[1 - main] = a + (goal - a) * e } } else go(main, { aim }, f(0.7f, 1.4f))
        t0 = clock; var up = 0f; var low = 9f; var n = 0; run(if (stiff) f(3f, 4.5f) else f(1.5f, 4f)) { val y = ctx.poses[main].normal.y; up += y; low = min(low, y); n++ }; val taken = took
        if (took < 0f) say("not taken in %.1f s: bent %.2f, reads %s, pinch %.2f, palm up %.2f, least %.2f, %.2f m from the tent, pinch closed ${ctx.pinches[main]?.closed}, met ${ctx.poses[main].bends} ${ctx.poses[main].leans}".format(clock - t0, bent, ctx.poses[main].curl.joinToString(" ") { "%.2f".format(it) }, ctx.poses[main].pinch[0], up / n, low, P3(ctx.poses[main].palm.x, ctx.poses[main].palm.y, ctx.poses[main].palm.z).to(placer.tent)))
        if (kind == Kind.Both) { val k = r.nextInt(2); shape[k] = 0; val a = at[k]; go(k, { a + P3((if (k == 1) 1f else -1f) * 0.25f, -0.35f, 0.1f) }, 0.8f); if (k == main) { val o = at[1 - main]; run(0.5f) { at[1 - main] = o } } }
        val k = if (kind == Kind.Both) (if (shape[main] == 1) main else 1 - main) else main
        if (kind == Kind.Turned) { shape[k] = 2; run(1.5f); val back = gone; val far = placer.tent.to(P3(0f, eye.y - 0.1f, -0.5f)); return Went(if (taken < 0f) -1f else max(0f, taken - t0), set, early, byPalm, back, far) }
        if (kind == Kind.Bed || kind == Kind.Room) { val a = P3(f(-0.15f, 0.15f), eye.y - f(0.08f, 0.24f), -f(0.26f, 0.40f)); go(k, { a }, f(0.8f, 1.6f)); run(f(1.5f, 4f)) }
        // Down to where they want it, with an eye on the outline.
        wants = true; val goal = place(); gaze = goal
        go(k, { goal }, f(0.9f, 2f)); if (kind == Kind.Closed) shape[k] = 3; val t2 = clock; run(1f)
        // Nothing offered here: they try a hand's breadth nearer to the middle of the table, three times at most.
        var moves = 0; while (set < 0f && placer.nowhere && moves++ < 3) { val c = P3(mid, at[k].y, -edge - deep / 2); val d = (c - at[k]); val to = at[k] + d * (0.10f / max(0.10f, d.len())); go(k, { to }, 0.4f); run(0.7f) }
        // An outline somewhere else than under the hand: they go there. In a full room with none at all, they try elsewhere.
        var more = 0; while (set < 0f && more++ < 4) { val o = placer.offer; if (o != null) { val m = placer.campOf(o); if (hypot(m.x - at[k].x, m.z - at[k].z) > 0.12f) go(k, { m + P3(0f, 0.05f, 0f) }, 0.6f) } else if (kind == Kind.Room) { val e = place(); go(k, { e }, 0.8f) }; run(1f) }
        run(3f)
        if (set < 0f) say("never set down: hand ${at[k]}, table ${if (table) "%.2f high, middle %.2f, half %.2f, edge %.2f, deep %.2f".format(high0, mid, half, edge, deep) else "none"}, nowhere ${placer.nowhere}, offer ${placer.offer?.let { CampPlacer.say(it) + ", the camp ${placer.campOf(it)}" }}, eye ${eye.y}")
        return Went(if (taken < 0f) -1f else max(0f, taken - t0), if (set < 0f) -1f else max(0f, set - (if (kind == Kind.Closed) t2 else t2)), early, byPalm, gone, 0f).where(k).also { it.moves = moves }
    }

    @Test fun aPalmTakesTheCamp_andSetsItDown() {
        System.getenv("STORY")?.takeIf { it.isNotBlank() }?.let { s -> val (k, n) = s.split(' '); for (i in n.split(',')) { println("person $i"); play(Kind.valueOf(k), i.toInt(), true) }; return }
        val n = System.getenv("PEOPLE")?.toIntOrNull() ?: 300; val bad = ArrayList<String>()
        val part = System.getenv("PART")?.takeIf { it.isNotBlank() }; val file = System.getenv("EACH")?.takeIf { it.isNotBlank() }?.let { java.io.File(it).printWriter() }
        for (kind in Kind.entries) {
            if (part != null && part != "$kind") continue
            val all = (0 until n).map { play(kind, it) }
            file?.run { for ((i, w) in all.withIndex()) println("$kind $i: ${w.took} ${w.set} ${w.early} ${w.byPalm} ${w.lostIt} ${w.off} ${w.level} ${w.on} ${w.aside} ${w.fall} ${w.reach} ${w.moves}"); flush() }
            fun pc(f: (Went) -> Boolean) = all.count(f) * 100f / n
            fun who(f: (Went) -> Boolean) = all.indices.filter { f(all[it]) }.take(6).joinToString(" ")
            fun mid(v: List<Float>, q: Float) = v.sorted().let { if (it.isEmpty()) Float.NaN else it[((it.size - 1) * q).toInt()] }
            val line = when (kind) {
                Kind.Idle -> { if (pc { it.took >= 0f && it.byPalm } > 0f) bad += "Idle took"; "taken by a palm nobody held out %.1f%% (${who { it.took >= 0f && it.byPalm }}), by a pinch %.1f%%, set down %.1f%%".format(pc { it.took >= 0f && it.byPalm }, pc { it.took >= 0f && !it.byPalm }, pc { it.set >= 0f }) }
                Kind.Turned -> { if (pc { it.took >= 0f } < 95f || pc { it.set >= 0f } > 0f) bad += "Turned"; "taken %.1f%%; of all, set down by turning away in mid-air %.1f%% (${who { it.set >= 0f }}), floated back %.1f%% (not: ${who { it.lostIt == 0 }}), %.2f m from where they waited".format(pc { it.took >= 0f }, pc { it.set >= 0f }, pc { it.lostIt > 0 }, mid(all.map { it.off }, 0.95f)) }
                Kind.Pinch, Kind.PinchTable, Kind.Owner -> { if (pc { it.took >= 0f && it.set >= 0f && !it.byPalm } < 95f) bad += "$kind"; "taken %.1f%%, and set down %.1f%%, by a palm %.1f%%".format(pc { it.took >= 0f }, pc { it.set >= 0f }, pc { it.byPalm }) }
                else -> { val soon = if (kind == Kind.Stiff) 3f else 2f; val ok = pc { it.byPalm && it.took in 0f..soon && it.set in 0f..3f && !it.early }; if (ok < (if (kind == Kind.Room) 85f else 95f)) bad += "$kind %.1f".format(ok)
                    "all as meant %.1f%%; taken within 2 s %.1f%% (median %.2f s; not: ${who { it.took !in 0f..2f }}), set down within 3 s of getting there %.1f%% (median %.2f s; not: ${who { it.set !in 0f..3f }}), too early %.1f%% (${who { it.early }}), lost on the way %.1f%% (${who { it.lostIt > 0 }})".format(ok, pc { it.took in 0f..2f }, mid(all.filter { it.took >= 0f }.map { it.took }, .5f), pc { it.set in 0f..3f }, mid(all.filter { it.set >= 0f }.map { it.set }, .5f), pc { it.early }, pc { it.lostIt > 0 }) }
            }
            println("$kind, $n people: $line")
            val fr = all.sumOf { it.frames }; if (fr > 0) println("  clouds in or under things, or less than 15 cm over them: %d people of $n, %.2f%% of the time in the hand (${who { it.inside > 0 }}), and %.2f%% while it waits; nothing offered %.1f%% of the time; from one kind to another %d people, %d times, most ${all.maxOf { it.flips }}; ${all.firstOrNull { it.inside > 0 }?.first ?: ""}".format(
                all.count { it.inside > 0 }, all.sumOf { it.inside } * 100f / fr, all.sumOf { it.insideWaits } * 100f / max(1, all.sumOf { it.waits }), all.sumOf { it.none } * 100f / fr, all.count { it.flips > 0 }, all.sumOf { it.flips }))
            for ((name, some) in (if (kind >= Kind.Moved) (1..8).map { l -> "expedition $l" to all.filter { it.level == l && it.aside >= 0f } } else emptyList()) + listOf("all" to all.filter { it.aside >= 0f })) if (some.isNotEmpty() && kind != Kind.Idle && kind != Kind.Turned) {
                if (name == "all" && kind == Kind.Table) println("  nothing offered where they first held it: %.1f%%".format(some.count { it.moves > 0 } * 100f / some.size))
                val near = some.count { it.aside <= 0.05f } * 100f / some.size; val got = some.count { it.reach } * 100f / some.size
                println("  $name: off the hand to the side half %.3f, 95 of 100 %.3f m, within 5 cm %.1f%%; down from it half %.2f, 5 to 95 of 100 %.2f to %.2f; every ledge in reach %.1f%%; on ${some.groupingBy { it.on }.eachCount()}".format(mid(some.map { it.aside }, .5f), mid(some.map { it.aside }, .95f), near, mid(some.map { it.fall }, .5f), mid(some.map { it.fall }, .05f), mid(some.map { it.fall }, .95f), got))
                println("  the camp under the eye, $name: half %.0f, 90 of 100 %.0f, 95 of 100 %.0f degrees, within 41 %.0f%%, within 45 %.0f%%; from the shoulder half %.2f, 95 of 100 %.2f m; from the hand outward half %.3f, 95 of 100 %.3f, to the side 95 of 100 %.3f m, within 5 cm to the side %.1f%%".format(mid(some.map { it.steep }, .5f), mid(some.map { it.steep }, .9f), mid(some.map { it.steep }, .95f), some.count { it.steep <= 41f } * 100f / some.size, some.count { it.steep <= 45f } * 100f / some.size, mid(some.map { it.arm }, .5f), mid(some.map { it.arm }, .95f), mid(some.map { it.slid }, .5f), mid(some.map { it.slid }, .95f), mid(some.map { it.side }, .95f), some.count { it.side <= 0.05f } * 100f / some.size))
                // The aim is 95. Over a table it is missed: at its right or far end the rock would stand beside it, so the camp hops up to 15 cm.
                // The camp may slide away from the player, so that it is no steeper under the eye than 40 degrees (review c3): to the side the aims stay,
                // outward it is 15 cm and a trembling hand at most. In a room full of things (Room) nothing is promised but what CampsTest does.
                val beside = some.count { it.side <= 0.05f } * 100f / some.size; val far = some.count { it.slid > 0.17f } * 100f / some.size
                if (name == "all" && kind != Kind.Room) {
                    if (beside < (if (kind == Kind.Table) 80f else if (kind == Kind.PinchTable) 75f else 95f)) bad += "$kind beside the hand %.1f".format(beside)
                    if (far > 5f) bad += "$kind beyond the hand %.1f".format(far)
                    if (!table(kind) && some.count { it.steep <= 47f } * 100f / some.size < 90f) bad += "$kind steep"
                }
            }
        }
        file?.close(); if (part != null && Kind.entries.none { "$it" == part }) bad += "no such people: $part"
        assertEquals("[]", bad.toString())
    }
}
