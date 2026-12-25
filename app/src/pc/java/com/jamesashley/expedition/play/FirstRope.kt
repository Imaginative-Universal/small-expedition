package com.jamesashley.expedition.play

import com.jamesashley.expedition.kit.HANDS_LAPSE
import com.jamesashley.expedition.kit.PickTargets
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.platform.FakeHand
import com.jamesashley.expedition.kit.platform.FakePose
import com.jamesashley.expedition.kit.platform.Hands
import com.jamesashley.expedition.kit.platform.Joint
import com.jamesashley.expedition.kit.platform.PinchReader
import com.jamesashley.expedition.kit.platform.TipLesson
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.sim.Target
import com.jamesashley.expedition.terrain.Massif
import com.pico.spatial.core.math.Vector3
import android.util.Log
import java.util.Random
import kotlin.math.*

/*
 * People as they are at their first rope, played on the PC through what ships: joints -> PinchReader -> Grabber -> Trek in the real rock.
 * Only the tracker, the runtime's own pinch events and the eyes are made up. FirstRopeTest counts; tools/studio/first-rope.sh runs it.
 */

/** Which way the pinch comes in: the fingertips alone, the system's look-and-pinch alone (no hand seen), or both at once, as on the headset.
 * Lap: by the fingers, but looking at the ledge and pinching in the lap, while the other hand lies open beside the mountain. */
enum class Way { Fingers, System, Both, Lap }

/**
 * One person, by [seed]. From the headset's logs: 82 frames a second, the eye 1.06 m up, and of the owner's 14 pinches that dragged
 * something 3 broke off within 0.17 s ([breaks]). From the lead's brief: noise, losses, tip distance, how far beside. The rest is guessed.
 */
class Person(seed: Int, /** The people the first figures were taken with (production/qa/first-rope.md): tips 8-25 mm, hands always open, no tent before the rope. */ val near: Boolean = false,
    /** The owner's hands (headset, 24 December, play2-full19): one pinch in four starts only 33 to 40 mm apart, else wide open, and wide open when idle they close to 15 or less; the other one rests at 19 to 27 mm and reads as closed for long. */ val owner: Boolean = false) {
    val r = Random(seed * 7919L + 17)
    fun f(a: Float, b: Float) = a + r.nextFloat() * (b - a)
    fun chance(p: Float) = r.nextFloat() < p
    val right = !chance(0.1f)
    /** Of each joint, all three ways together, m; and how long an error lasts, s. */
    val noise = f(0.002f, 0.006f); val lasts = f(0.02f, 0.08f)
    /** The closest the tips come as the tracker sees them, and open, m. */
    /** Hands seen the last time they played left this lesson (mm), or 0. */
    val before = (System.getenv("LEARNED")?.toFloatOrNull() ?: 0f) / 1000
    val shut = (System.getenv("SHUT") ?: if (owner) "8 17" else if (near) "8 25" else "10 45").split(' ').let { f(it[0].toFloat() / 1000, it[1].toFloat() / 1000) }; val open = if (owner) (if (chance(0.25f)) f(0.033f, 0.040f) else f(0.055f, 0.070f)) else if (near) f(0.045f, 0.075f) else max(f(0.045f, 0.075f), shut + f(0.020f, 0.050f))
    /** Apart while the hand hangs relaxed: nearer than when it reaches, never as near as a touch. */
    val loose = if (near) open else shut + (open - shut) * f(0.4f, 0.9f)
    /** Seconds to close and to open the fingers, and to carry the rope over. */
    val closes = f(0.15f, 0.70f); val opens = f(0.15f, 0.60f); val carries = f(0.6f, 1.8f)
    /** Metres the hand sinks as it lets go; and how much of the way is still to go when the fingers begin to open. */
    val drops = f(0.03f, 0.10f); val early = f(0f, 0.15f)
    /** Whether the eyes are known, their error in radians, and how far the head stays behind the eyes when they are not. */
    val eyes = !chance(0.2f); val offX = g(0.022f); val offY = g(0.022f); val lag = f(0.10f, 0.35f)
    val breaks = (System.getenv("BREAKS")?.toFloatOrNull() ?: (3f / 14f))
    /** Reaches for the coil of rope and not for the ring beside it; how many do is a guess. */
    val coil = chance(0.4f)
    fun g(s: Float) = (r.nextGaussian() * s).toFloat().coerceIn(-2.5f * s, 2.5f * s)
    /** Beside [p] by up to 6 cm as seen from [eye], and up to 4 cm before or behind it; [k] of that. */
    fun beside(p: P3, eye: P3, k: Float): P3 {
        val d = (p - eye).unit(); val x = P3.UP.cross(d).unit(); val y = d.cross(x); val a = f(0f, 2 * PI.toFloat()); val l = 0.06f * sqrt(r.nextFloat()) * k
        return p + x * (l * cos(a)) + y * (l * sin(a)) + d * (f(-0.04f, 0.04f) * k)
    }
}

/** A pose's fingertip, thumb tip and palm with the wrist at the origin, worked out again only when the pose has changed: a hand is asked for three times a frame. */
private class Shape(private val left: Boolean) {
    private val buf = arrayOfNulls<Vector3>(Joint.N); private val was = FloatArray(11) { Float.NaN }; private val here = FloatArray(11)
    val tip get() = buf[Joint.tip(0)]!!; val thumb get() = buf[Joint.THUMB_TIP]!!; val palm get() = buf[Joint.PALM]!!
    fun of(p: FakePose): Shape {
        for (i in 0..3) here[i] = p.curl[i]; here[4] = p.thumb; here[5] = p.pitch; here[6] = p.roll; here[7] = p.yaw; here[8] = p.spread; here[9] = p.touch.toFloat(); here[10] = p.touchK
        if (!here.contentEquals(was)) { here.copyInto(was); val w = p.wrist; p.wrist = Vector3(0f, 0f, 0f); FakeHand.write(p, buf, 0, left); p.wrist = w }
        return this
    }
}

/** What the tracker makes of a true hand: noise that wanders, and moments without the hand. */
private class Tracker(private val p: Person, private val left: Boolean) {
    private val e = Array(3) { FloatArray(3) }; private var out = 0f; private val shape = Shape(left)
    val reader = PinchReader(TipLesson(p.before, System.getenv("NOLESSON") == null)); var lost = false; private set
    /** The same joints without any lesson: what a resting hand may read as. */
    private val plain = PinchReader()
    /** The forefinger's tip. */
    var tip = P3.ZERO; private set
    /** Frames at rest that read closed only because of a lesson, or because of a thing beside the hand. */
    var wrong = 0; private set
    var first = ""
    fun read(dt: Float, pose: FakePose, busy: Boolean, rests: Boolean, thing: Boolean, system: Boolean): Hands.Pinch? {
        out -= dt
        if (out <= 0f && p.chance(dt / (if (busy) 4f else 8f))) out = p.f(0.1f, 0.5f)
        val s = p.noise / sqrt(3f); val a = exp(-dt / p.lasts); val b = s * sqrt(1 - a * a)
        for (j in e) for (k in 0..2) j[k] = j[k] * a + (p.r.nextGaussian() * b).toFloat()
        lost = out > 0f; if (lost) { plain.read(dt, null, null, null); return reader.read(dt, null, null, null) }
        val h = shape.of(pose); val w = pose.wrist
        fun at(j: Vector3, n: Int) = Vector3(j.x + w.x + e[n][0], j.y + w.y + e[n][1], j.z + w.z + e[n][2])
        val i = at(h.tip, 0); tip = P3(i.x, i.y, i.z); val t = at(h.thumb, 1); val m = at(h.palm, 2); plain.read(dt, i, t, m)
        return reader.read(dt, i, t, m, thing = thing, system = system).also { if (rests && reader.closed && !plain.closed) { wrong++; if (wrong == 1) first = reader.lesson.let { l -> "rest reads closed: gap %.0f touch %.0f rest %.0f closes %.0f opens %.0f mm, at a thing $thing, left $left".format(reader.gap * 1000, l.touch * 1000, l.rest * 1000, l.closes * 1000, l.opens * 1000) } } }
    }
}

/** The unseen balls of the system's look-and-pinch, without the SDK's entities. */
private class Balls(root: com.pico.spatial.core.ecs.Entity) : PickTargets(root) {
    class B(val key: Any, val at: P3, val r: Float)
    var said = ArrayList<B>()
    override fun put(key: Any, x: Float, y: Float, z: Float, r: Float) { said.add(B(key, P3(x, y, z), r)) }
    /** The first ball the line meets. */
    fun hit(eye: P3, look: P3): Any? = said.mapNotNull { b -> val d = b.at - eye; val t = d dot look; val h = b.r * b.r - (d dot d) + t * t; if (h < 0f || t < 0f) null else (t - sqrt(h)) to b.key }.minByOrNull { it.first }?.second
}

/**
 * [Trek] as it is; with KINDER=1 in the environment with a rule it does not have (rope-and-party.md: "A lost hand never ties a rope"),
 * to see what that would be worth: a hand that comes back open, right at a ledge, has let go there. Before the first rope only.
 */
private class Kinder(val t: Trek, val tu: Tuning) : Run by t, com.jamesashley.expedition.sim.Hands by t {
    private val on = System.getenv("KINDER") != null; private val gone = BooleanArray(2); private var hand = -1; private var wait = 0f
    override fun move(hand: Int, at: P3?, eye: P3, look: P3) { if (at == null) gone[hand] = true; t.move(hand, at, eye, look); if (at != null && this.hand != hand) back = if (gone[hand]) hand else if (back == hand) -1 else back; if (at != null) { gone[hand] = false; here = at } }
    private var back = -1; private var here = P3.ZERO
    override fun release(hand: Int) {
        val p = t.pull
        if (on && p != null && p.hand == hand && (gone[hand] || back == hand) && t.ropes.none { !it.fixed } && t.anchors.any { it !== p.from && it.at.to(here) <= tu.catchFirst }) { this.hand = hand; wait = tu.releaseBack + 0.03f } else t.release(hand)
    }
    fun late(dt: Float) { if (hand < 0) return; wait -= dt; if (wait <= 0f) { val h = hand; hand = -1; t.release(h) } }
}

/** How one first rope went. [why]: for each attempt that tied nothing, the cause. */
class Tried(val who: Person, val took: Boolean, val ties: Int, val seconds: Float, val why: List<String>, val strange: Int, /** Pinches until the tent was taken, 0 never. */ val tent: Int, /** Frames a hand at rest read closed because of a lesson. */ val wrong: Int, /** Metres the main hand was taught, 0 nothing. */ val taught: Float,
    /** Not wanted by anybody: pulls begun before or between the attempts or by the resting hand; ropes to a ledge not meant; then, with nobody wanting a rope for 20 s, pulls with the hand in the lap, pulls with it at the ledges, ropes tied. */ val unwanted: IntArray, val story: List<String>, /** Ropes to a ledge not meant: from, to, and the one wanted. */ val pairs: List<String> = emptyList())

private val unsafe = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe").let { it.isAccessible = true; it.get(null) as sun.misc.Unsafe }
@Suppress("UNCHECKED_CAST") private fun <T> blank(c: Class<T>): T = unsafe.allocateInstance(c) as T

/** [seed]'s first rope on [home] with its [rock]; [limit] seconds of trying. [story]: tell it line by line. [raised]: everybody goes for the raised end of the rope, never for the ring or the coil. */
fun firstRope(home: Level, rock: Massif, way: Way, seed: Int, limit: Float = 40f, story: Boolean = false, tu: Tuning = Tuning(), near: Boolean = false, raised: Boolean = false, owner: Boolean = false): Tried {
    val p = Person(seed, near, owner); val told = ArrayList<String>(); val fps = 82f
    val eye0 = P3(0f, 1.06f + p.f(-0.08f, 0.12f), 0f)
    // Where the placer puts it, and where a hand does: near and far, on a table lower or higher than it would like.
    val far = p.f(Camps.NEAR, 0.85f); val side = p.f(-0.4f, 0.4f); val top = p.chance(0.5f)
    val foot = P3(-sin(side) * far, eye0.y - (if (top) p.f(0.45f, 0.75f) else Camps.under(home)), -cos(side) * far)
    val stand = Stand(foot, atan2(eye0.x - foot.x, eye0.z - foot.z), if (top) Base.Top else Base.Cloud)
    val level = home.placed(stand.foot, stand.yaw); val room = rock.placed(stand, NoSurfaces)
    // Expedition 3 begins with a way over the open palm and asks for no rope at all; its way has one, from the turret to the knob: that one.
    val third = level.id == 3; val leg = if (third) 1 else 0
    val run = Trek(level, room, eye0, tu, startLeg = leg)
    // As Climb does it. Until 2026-12-24 this was missing: those without eye tracking (a fifth) were played with the narrow cone of those who have it.
    run.byEyes = p.eyes

    val ruled = Kinder(run, tu)
    val root = blank(com.pico.spatial.core.ecs.Entity::class.java)
    val ctx = SceneContext(blank(android.content.ContextWrapper::class.java), root, blank(com.jamesashley.expedition.kit.audio.Sfx::class.java), blank(com.jamesashley.expedition.kit.platform.Walls::class.java)) { null }
    val balls = Balls(root)
    SceneContext::class.java.getDeclaredField("targets").let { unsafe.putObject(ctx, unsafe.objectFieldOffset(it), balls) }
    ctx.eyeHeight = eye0.y; ctx.lookFromEyes = p.eyes
    val placer = CampPlacer(ctx, RoomSurfaces(ctx), home); var stage = 0; var rests = true
    val grabber = Grabber(ctx)
    val main = if (p.right) 1 else 0; val other = 1 - main; val hx = if (p.right) 1f else -1f
    val trackers = arrayOf(Tracker(p, true), Tracker(p, false)); val seen = way != Way.System

    // ---- the true hands
    val pose = FakePose(); pose.pitch = p.f(-0.2f, 0.5f); pose.yaw = hx * p.f(-0.1f, 0.5f); pose.roll = hx * p.f(-0.5f, 0.3f)
    pose.curl[0] = 0.42f; for (i in 1..3) pose.curl[i] = p.f(0.10f, 0.45f); pose.thumb = 0.2f; pose.touch = 0
    val shape = Shape(!p.right); pose.wrist = Vector3(0f, 0f, 0f); pose.touchK = 0f; shape.of(pose)
    val wide = shape.tip.let { a -> val b = shape.thumb; P3(a.x, a.y, a.z).to(P3(b.x, b.y, b.z)) }
    /** Puts the hand so that the middle between its tips is at [at], the tips [gap] apart. */
    fun put(at: P3, gap: Float) {
        pose.touchK = 1f - gap / wide; shape.of(pose)
        val a = shape.tip; val b = shape.thumb; pose.wrist = Vector3(at.x - (a.x + b.x) / 2, at.y - (a.y + b.y) / 2, at.z - (a.z + b.z) / 2)
    }
    // The other one lies in the lap as a loose fist, the thumb somewhere on it.
    val rest = FakePose().set(p.f(0.45f, 0.9f), p.f(0.4f, 0.9f)); rest.touch = 0; rest.touchK = p.f(0f, 0.8f); rest.pitch = p.f(-0.6f, 0.2f); rest.wrist = Vector3(-hx * p.f(0.08f, 0.25f), eye0.y - p.f(0.48f, 0.60f), -p.f(0.15f, 0.30f))
    if (p.owner) { rest.set(0.84f, 0.6f); rest.curl[0] = 0.67f; rest.touchK = 0f; val s = Shape(p.right).of(rest); val apart = P3(s.tip.x, s.tip.y, s.tip.z).to(P3(s.thumb.x, s.thumb.y, s.thumb.z)); rest.touchK = (1f - p.f(0.019f, 0.027f) / apart).coerceIn(0f, 1f) }
    val lap = P3(hx * 0.2f, eye0.y - 0.5f, -0.25f)
    if (way == Way.Lap) { rest.set(0.1f, 0f); rest.touchK = 0f; val c = run.anchors[0].at; rest.wrist = Vector3(c.x - hx * 0.30f, c.y - 0.05f, c.z + 0.12f) }

    var hand = lap; var gap = p.loose; var busy = false; var gaze = foot + P3(0f, 0.3f, 0f)
    var clock = 0f; var t0 = -1f; val events = ArrayList<Event>(); var dryAt = -9f; var strange = 0
    val pairs = ArrayList<String>(); var took: String? = null; var tiedTo: Anchor? = null; var tied = false; var closedSeen = false; var openedAt = -1f; var lastPull: Pull? = null; var sys = false; var met = true; var broke = false
    val last = arrayOfNulls<Hands.Pinch>(2); var handsAt = -9f; var eyeN = 0f; var headAt = gaze; var sees = P3(0f, 0f, -1f)
    Log.lines.set(if (story) ArrayList() else null)
    fun say(s: String) { if (story) told.add("%6.2f %s".format(clock, s)) }

    val un = IntArray(5); var wants = false; var idle0 = 0; var goal: Anchor? = null
    var things = 0; var least = 9f; var poke: Any? = null; var heard = false
    fun frame() {
        val dt = (1f / fps) * p.f(0.8f, 1.25f); clock += dt; ctx.time += dt
        val eye = eye0 + P3(0.004f * sin(clock * 1.1f), 0.003f * sin(clock * 0.8f), 0.004f * sin(clock * 0.7f))
        ctx.eye = Vector3(eye.x, eye.y, eye.z)
        // The eyes jump to it with their own error; without them the head turns after them, part of the way.
        headAt = headAt + (gaze - headAt) * (1f - exp(-dt / 0.25f)); eyeN = eyeN * 0.9f + p.g(0.004f)
        val aim = if (p.eyes) gaze else foot + P3(0f, 0.3f, 0f) + (headAt - foot - P3(0f, 0.3f, 0f)) * (1f - p.lag)
        fun off(q: P3): P3 { val d = (q - eye).unit(); val x = P3.UP.cross(d).unit(); return (d + x * (p.offX + eyeN) + d.cross(x) * p.offY).unit() }
        val look = off(aim); val d = (aim - eye).unit()
        // The runtime goes by the eyes even where the app may not know them.
        sees = off(gaze)
        ctx.look = Vector3(look.x, look.y, look.z); ctx.yaw = atan2(-d.x, -d.z)
        for (k in 0..1) last[k] = if (!seen) null else if (k == main) trackers[k].read(dt, pose, busy, rests, ctx.atThing[k], ctx.pinch.down) else trackers[k].read(dt, rest, false, true, ctx.atThing[k], ctx.pinch.down)
        if (ctx.atThing[main]) things++; trackers[main].reader.gap.let { if (it < least) least = it }; ctx.atThing.fill(false)
        // As the host does it.
        if (last[0] != null || last[1] != null) { handsAt = ctx.time; ctx.handsLive = true } else if (ctx.time - handsAt > HANDS_LAPSE) ctx.handsLive = false
        ctx.pinches[0] = last[0]; ctx.pinches[1] = last[1]
        ctx.pinch.frame(dt); for (k in 0..1) grabber.pinch(k, last[k])
        // The runtime's Poke, as the headset showed it: a fingertip in a ball is told of as a pinch that lasts until it is out again. POKE=take: as the game heard it before.
        if (seen && last[main] != null && !sys) { val t = trackers[main].tip; val b = balls.said.firstOrNull { it.at.to(t) <= it.r }
            if (poke == null && b != null) { poke = b.key; heard = ctx.pinch.pointer(b.key, System.getenv("POKE") != "take", true); if (heard) say("a fingertip in the ball of ${b.key} takes it") } else if (poke != null && b?.key != poke) { poke = null; if (heard) ctx.pinch.lift(); ctx.pinch.out() } }
        balls.said.clear()
        when (stage) { 0 -> placer.update(dt); 1 -> grabber.wait(run); else -> { grabber.feed(ruled); ruled.late(dt); run.step(dt) } }
        if (story) Log.lines.get()?.let { l -> l.filter { it.startsWith("grab: ") && !it.contains(" at ") || it.startsWith("camp: tent") }.forEach { say("   log $it") }; l.clear() }
        events.clear(); run.drain(events)
        for (e in events) when (e) {
            is Event.Grabbed -> { say("took ${e.target}"); took = e.target.name }
            is Event.DryClick -> { say("a dry click"); dryAt = clock }
            is Event.Tied -> { val r = run.ropes.first { it.id == e.rope }; say("tied ${r.a.key} to ${r.b.key} (${e.tie}${if (e.steep) ", steep" else ""})"); tied = true; tiedTo = r.b; if (idle0 > 0) un[4]++ else if (goal == null || r.b !== goal && r.a !== goal) { un[1]++; pairs += "${r.a.key} to ${r.b.key}, wanted ${goal?.key}" } }
            is Event.Recoiled -> say("sprang back")
            else -> {}
        }
        run.pull?.let { if (lastPull !== it) { lastPull = it; if (idle0 > 0) un[1 + idle0]++ else if (!wants || it.hand == other && !sys) un[0]++; if (it.hand == other && !sys) { strange++; say("the resting hand pulls from ${it.from.key}") } } }
        if (last[main]?.closed == true || sys && ctx.pinch.down) { if (!closedSeen) say("reads closed, tips %.0f mm".format(trackers[main].reader.gap * 1000)); closedSeen = true; openedAt = -1f } else if (closedSeen && last[main] != null && openedAt < 0f) { openedAt = clock; say("reads open again") }
    }
    fun soft(k: Float) = k.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
    /** The system tells of the pinch: what the eyes meet, or nothing. */
    fun press() {
        if (way == Way.Fingers || way == Way.Lap) return
        val e = P3(ctx.eye.x, ctx.eye.y, ctx.eye.z); val l = sees; val k = balls.hit(e, l); if (k == null) met = false
        if (story) {
            fun deg(q: P3): Double = Math.toDegrees(acos(((q - e).unit() dot l).coerceIn(-1f, 1f).toDouble()))
            val n = balls.said.minByOrNull { deg(it.at) }
            say("the system's pinch on $k; eyes known ${p.eyes}; ring %.1f deg off the look, %.2f m away; %d balls; ".format(deg(gaze), gaze.to(e), balls.said.size) + (n?.let { "nearest ${it.key} %.1f deg off, %.3f m from the ring, r %.3f".format(deg(it.at), it.at.to(gaze), it.r) } ?: "none"))
        }
        if (k != null) { if (seen) ctx.pinch.pointer(k, false, true); ctx.pinch.press(k, "drag"); sys = true }
    }
    fun lift() { if (sys) { ctx.pinch.lift(); sys = false } }

    // ---- what the person does
    put(hand, gap)
    // The tent first, the first pinch of the game: taken, carried a little, let go. The hand hangs relaxed until then.
    if (!near) { val look1 = clock + p.f(1f, 3f); while (clock < look1) frame() }
    var tents = 0; var tries = 0
    while (!near && tents == 0 && tries < 12) {
        tries++; things = 0; least = 9f; rests = false; busy = true; val shut = (p.shut + p.f(-0.002f, 0.002f)).coerceAtLeast(0.006f); val g0 = gap; gaze = placer.tent
        val at = if (way == Way.Lap) lap else p.beside(placer.tent, eye0, 0.9f.pow(tries)); val start = hand; val reach = p.f(0.6f, 1.2f); var s = clock; var pressed = false
        say("tent, attempt $tries: tips will be %.0f mm apart, open %.0f, relaxed %.0f".format(shut * 1000, p.open * 1000, p.loose * 1000))
        while (clock < s + reach + p.closes) { frame(); val q = soft((clock - s) / reach); hand = start + (at - start) * q
            gap = if (clock - s < reach) g0 + (p.open - g0) * q else p.open + (shut - p.open) * soft((clock - s - reach) / p.closes); put(hand, gap)
            if (!pressed && clock > s + reach + p.closes * 0.8f) { pressed = true; press() } }
        val stay = clock + p.f(0.3f, 0.7f); while (clock < stay && !placer.held && placer.placed == null) { frame(); put(hand, gap) }
        val took1 = placer.held; if (placer.placed != null) { tents = tries; say("the tent was taken and put down at once") } else if (took1) { tents = tries; say("the tent is taken"); s = clock; val from0 = hand; val far = from0 + P3(0f, -0.05f, -0.2f)
            while (clock < s + 0.8f) { frame(); val n = from0 + (far - from0) * soft((clock - s) / 0.7f); if (sys) (n - hand).let { ctx.pinch.carry(Vector3(it.x, it.y, it.z)) }; hand = n; put(hand, gap) } }
        lift(); s = clock; while (clock < s + p.opens + p.f(0.2f, 0.6f)) { frame(); gap = shut + (p.open - shut) * soft((clock - s) / p.opens); put(hand, gap) }
        busy = false; say("   nearest %.0f mm, at the tent for $things frames, lost now ${trackers[main].lost}, ${trackers[main].reader.lesson.lessons} lessons; closes %.2f s, noise %.1f mm lasting %.0f ms".format(least * 1000, p.closes, p.noise * 1000, p.lasts * 1000))
    }
    say("tent done, taught %.0f mm".format(trackers[main].reader.lesson.touch * 1000))
    // Back to the lap, relaxed, while the mountain rises; then they look at it.
    run { val s = clock; val a = hand; val g0 = gap; stage = 1; while (clock < s + 3.02f) { frame(); val q = soft((clock - s) / 0.8f); hand = a + (lap - a) * q; gap = g0 + (p.loose - g0) * q; put(hand, gap); rests = q >= 1f } }
    stage = 2; val think = clock + p.f(1.5f, 5f); while (clock < think) { frame(); put(hand, gap) }
    rests = false
    t0 = clock; val why = ArrayList<String>(); var first = false; var ties = 0; var k = 1f
    while (clock - t0 < limit && ties == 0 && why.size < 8) {
        // Nothing to tie just now (they walk): watches until there is.
        val idle = clock; while (run.todo == null && clock < idle + 12f) frame()
        val (from: Anchor, to: Anchor) = (if (third) run.anchors.firstOrNull { it.key == "turret" }?.let { a -> run.anchors.firstOrNull { it.key == "knob" }?.let { a to it } } else run.todo) ?: return Tried(p, first, 0, clock - t0, why + "nothing to tie", strange, tents, trackers.sumOf { it.wrong }, trackers[main].reader.lesson.touch, un, told)
        // The ring is 12 mm wide and stands on the anchor (tie_ring.sxm); the coil is three times that and lies beside it (PeakView, COIL_U
        // and COIL_V): some take hold of the rope they see, at least at first.
        val o0 = level.ledges.firstOrNull { it.key == from.key }?.out ?: P3(0f, 0f, 1f); val up = P3(0f, 0.007f, 0f)
        val ring = (if (raised) Grabber.raised(run, eye0) else null) ?: from.at + (if (p.coil && why.size < 2 && run.coilOn === from) P3(o0.z * 0.062f - o0.x * 0.036f, 0.008f, -o0.x * 0.062f - o0.z * 0.036f) else up); val there = to.at + up
        wants = true; goal = to
        took = null; tied = false; tiedTo = null; closedSeen = false; openedAt = -1f; met = true; broke = false; val sg = strange; val a0 = clock
        say("attempt ${why.size + 1}: ${from.key} to ${to.key}, tips will be %.0f mm apart, noise %.1f mm".format(p.shut * 1000, p.noise * 1000))
        // Reach: the eyes go first; the fingers may begin to close before the hand is there.
        val at = if (way == Way.Lap) lap else p.beside(ring, eye0, k); val start = hand; val reach = p.f(0.6f, 1.2f); gaze = ring; busy = true; val shut = (p.shut + p.f(-0.002f, 0.002f)).coerceAtLeast(0.006f)
        val g1 = gap; var s = clock; val soon = reach * p.f(0.8f, 1.2f); var pressed = false; val told0 = p.f(0.3f, 0.7f)
        while (clock < s + max(reach, soon + p.closes)) { frame()
            hand = start + (at - start) * soft((clock - s) / reach); gap = if (clock - s < soon) g1 + (p.open - g1) * soft((clock - s) / soon) else p.open + (shut - p.open) * soft((clock - s - soon) / p.closes); put(hand, gap)
            if (!pressed && clock > s + soon + p.closes * 0.8f) { pressed = true; press() } }
        val brk = way != Way.Fingers && way != Way.Lap && p.chance(p.breaks)
        if (brk) { val e = clock + p.f(0.02f, 0.10f); while (clock < e) { frame(); put(hand, gap) }; if (sys) { say("the system's pinch breaks off"); broke = true }; lift() }
        // They look whether something hangs from their fingers.
        s = clock; fun own(): Pull? = run.pull?.takeIf { sys || way == Way.System || it.hand == main }
        while (clock < s + told0 && own() == null) { frame(); put(hand, gap) }
        var cause: String? = null
        val mine = own()?.let { it.from === from } == true
        if (why.isEmpty()) first = mine
        if (!mine) cause = if (way == Way.System && !met) "the look met nothing: the game was not told" else if (way == Way.System && broke) "the system's pinch broke off" else if (took == Target.Anchor.name && run.pull == null) "the pinch broke off at once" else if (run.pull != null) "took another ledge" else if (took != null) "took a ${took!!.lowercase()}" else if (!closedSeen) "the fingers never read as closed" else if (dryAt > a0) "closed on nothing" else "closed, but not told on"
        if (cause == null) {
            // Over to the other ledge; the eyes are there first.
            val end = if (way == Way.Lap) lap + (there - from.at) + (p.beside(there, eye0, k) - there) * 0.5f else p.beside(there, eye0, k); val from0 = hand; gaze = there; s = clock; val stop = p.carries * (1f - p.early); var was = hand
            while (clock < s + stop && run.pull != null) { frame(); val n = from0 + (end - from0) * soft((clock - s) / p.carries); if (sys) (n - was).let { ctx.pinch.carry(Vector3(it.x, it.y, it.z)) }; was = n; hand = n; put(hand, gap) }
            if (run.pull == null && tied && tiedTo === to) ties = why.size + 1
            else if (run.pull == null) cause = if (tied) "let go on the way: tied elsewhere" else if (broke) "the system's pinch broke off" else if (way == Way.System) "sprang back while it held" else if (trackers[main].lost || last[main] == null) "hand lost for too long" else "read as open while it held"
            else {
                if (p.chance(0.6f)) { val e = clock + p.f(0.05f, 0.4f); while (clock < e && run.pull != null) { frame(); put(hand, gap) } }
                // Lets go: the fingers open bit by bit while the hand goes on, and sinks.
                s = clock; val o = hand; val down = P3(p.f(-0.3f, 0.3f), -1f, p.f(0f, 0.8f)).unit(); var up = false; val push = (end - from0) * p.early
                while (clock < s + p.opens + 0.5f) { frame(); val q = (clock - s) / p.opens; gap = shut + (p.open - shut) * soft(q); val n = o + push * soft((clock - s) / 0.3f) + down * (p.drops * soft((clock - s) / (p.opens * 1.3f))); if (sys) (n - was).let { ctx.pinch.carry(Vector3(it.x, it.y, it.z)) }; was = n; hand = n; put(hand, gap); if (!up && q > 0.5f) { up = true; lift() } }
                if (tied && tiedTo === to || run.ropes.any { (it.a === from && it.b === to) || (it.a === to && it.b === from) }) ties = why.size + 1
                else cause = if (tied) "tied to another ledge" else if (run.pull != null) "does not read as open again" else if (o.to(to.at) > tu.catchFirst) "let go too far off (%.0f cm)".format(o.to(to.at) * 100).substringBefore(" (") else "sprang back at the right ledge"
            }
        }
        if (cause != null) {
            if (strange > sg && cause != "tied to another ledge") cause = "the resting hand took over"
            say("-> $cause"); why.add(cause)
            // Sees it, opens, and tries again with more care.
            lift(); s = clock; val g0 = gap; while (clock < s + p.f(0.5f, 1.1f)) { frame(); gap = g0 + (p.open - g0) * soft((clock - s) / p.opens); put(hand, gap) }
            busy = false; wants = false; k *= 0.8f
        }
    }
    // Nobody wants a rope now: ten seconds with the hand relaxed in the lap and the eyes going over the ledges, ten with it hanging about at them.
    val took0 = clock - t0; wants = false; busy = false; lift(); val easy = if (p.owner) 0.058f else p.shut + (p.open - p.shut) * 0.65f
    for (part in 1..2) { val end = clock + 10f
        while (clock < end) { val a = run.anchors[p.r.nextInt(run.anchors.size)].at; gaze = a; val from0 = hand; val g0 = gap; val to0 = if (part == 1) lap else p.beside(a, eye0, 1f); val s = clock; val stay = p.f(1f, 2.5f)
            while (clock < s + stay) { if (run.pull == null) idle0 = part; frame(); val q = soft((clock - s) / 0.8f); hand = from0 + (to0 - from0) * q; gap = g0 + (easy - g0) * q; put(hand, gap) } } }
    trackers.forEach { if (it.first != "") told.add(it.first) }
    return Tried(p, first, ties, took0, why, strange, tents, trackers.sumOf { it.wrong }, trackers[main].reader.lesson.touch, un, told, pairs)
}
