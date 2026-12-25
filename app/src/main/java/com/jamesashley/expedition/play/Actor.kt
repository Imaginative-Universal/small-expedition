package com.jamesashley.expedition.play

import android.util.Log
import com.jamesashley.expedition.TheGame
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.BAR_WAKES
import com.jamesashley.expedition.kit.MENU_SCALE
import com.jamesashley.expedition.kit.Press
import com.jamesashley.expedition.kit.platform.FakeHand
import com.jamesashley.expedition.kit.platform.FakePose
import com.jamesashley.expedition.kit.platform.Joint
import com.jamesashley.expedition.sim.Anchor
import com.jamesashley.expedition.sim.AnchorKind
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.CueKind
import com.jamesashley.expedition.sim.Event
import com.jamesashley.expedition.sim.GustStage
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Phase
import com.jamesashley.expedition.sim.Rope
import com.jamesashley.expedition.sim.Run
import com.jamesashley.expedition.sim.Tie
import com.jamesashley.expedition.sim.Tuning
import com.pico.spatial.core.math.Vector3
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.startCoroutine
import kotlin.coroutines.suspendCoroutine
import kotlin.math.abs
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Fake hands and fake gaze that act the way a player does, frame by frame, and the log of what came of it: what every
 * autoplay script is made of ([Autoplay]). Only sets `ctx.fake` and `ctx.fakeLook`, and reads the run; it never calls a
 * simulation command.
 */
abstract class Actor(internal val game: TheGame) {
    /** The script; one coroutine that goes on frame by frame through every chapter. */
    internal abstract suspend fun play()

    internal val ctx get() = game.ctx
    internal val tun = Tuning()

    // ---- The calls from the game.

    internal var now: Run? = null
    internal val run: Run get() = now!!
    /** An event, when it was seen, and for a slip the rope it happened on. */
    internal class Seen(val e: Event, val time: Float, val frame: Int, val rope: Int)
    internal val seen = ArrayList<Seen>()
    internal var titles = 0
    internal var yaw0 = 0f
    /** The run as the last step left it, to hold against the run after the menu. */
    internal var wasDay = 1f
    internal val wasAt = Array(6) { P3.ZERO }

    /** Each frame at the title. */
    fun title(age: Float, dt: Float) { titles++; if (done) return; tick(dt); show(dt) }

    /** Each frame of a climb, before its update. */
    fun climb(run: Run, dt: Float) {
        if (run !== now) { now = run; seen.clear(); yaw0 = 0f }
        if (done) return
        tick(dt); show(dt)
    }

    /** This frame's events, after the step. */
    fun saw(run: Run, events: List<Event>) {
        for (e in events) seen += Seen(e, run.time, frames, if (e is Event.Slipped) run.climbers[e.climber].rope else -1)
        wasDay = run.daylight
        for (i in wasAt.indices) wasAt[i] = run.climbers[i].at
    }

    // ---- The script's frames.

    internal var waiting: Continuation<Unit>? = null
    internal var started = false
    internal var done = false
    internal var frames = 0
    /** Seconds of script. Stands still while chapters change. */
    internal var clock = 0f

    internal suspend fun frame() = suspendCoroutine<Unit> { waiting = it }

    internal fun tick(dt: Float) {
        frames++; clock += dt
        if (!started) {
            started = true
            val body: suspend () -> Unit = { play() }
            body.startCoroutine(Continuation(EmptyCoroutineContext) { r ->
                r.exceptionOrNull()?.let { Log.e(Kit.TAG, "autoplay: the script failed", it) }
                finish()
            })
        } else waiting?.let { waiting = null; it.resume(Unit) }
    }

    internal suspend fun pause(secs: Float) { val until = clock + secs; while (clock < until) frame() }
    internal suspend fun settle(n: Int = 3) { repeat(n) { frame() } }
    internal suspend fun await(secs: Float, ok: () -> Boolean): Boolean {
        val until = clock + secs
        while (!ok()) { if (clock >= until) return false; frame() }
        return true
    }

    internal fun finish() {
        if (done) return
        done = true
        ctx.fake[0] = null; ctx.fake[1] = null; ctx.fakeLook = null
        Log.i(Kit.TAG, "autoplay: done")
    }

    // ---- The hands.

    /** One fake hand. [at] is its pinch point, the middle between the thumb and index tips, which is what the kit reports. */
    internal inner class Arm(val k: Int) {
        var at = P3.ZERO
        /** 0 open .. 1 the fingertips meet. */
        var grip = 0f
        var want = 0f
        var shown = false
        /** An open hand, palm up: [at] is then the middle of the palm. */
        var flat = false
        internal var hide = false
        internal var from = P3.ZERO
        internal var goal: () -> P3 = { P3.ZERO }
        internal var t = 1f
        internal var secs = 1f
        internal val fake = FakePose()
        internal val joints = arrayOfNulls<Vector3>(Joint.N)
        val there get() = t >= 1f

        /** Starts moving to [target], which may move itself, at a human pace unless [secs] says otherwise. */
        fun send(secs: Float? = null, target: () -> P3) {
            if (!shown) { shown = true; at = rest(k); grip = 0f; want = 0f }
            hide = false; from = at; goal = target; t = 0f
            this.secs = secs ?: (0.35f + PACE * at.to(target()))
        }
        /** Down to the side, open; the left hand then leaves the view, which the game reads as a lost hand. */
        fun park() { flat = false; if (!shown) return; want = 0f; send { rest(k) }; hide = k == 0 }

        fun show(dt: Float) {
            if (!shown) { ctx.fake[k] = null; return }
            t = min(1f, t + dt / secs)
            val s = t * t * t * (10f - 15f * t + 6f * t * t)
            at = if (t >= 1f) goal() else from + (goal() - from) * s
            grip += (want - grip).coerceIn(-dt / PINCH, dt / PINCH)
            if (hide && there) { shown = false; hide = false; ctx.fake[k] = null; return }
            val d = (at - shoulder(k)).unit()
            fake.curl[0] = 0.30f + 0.25f * grip
            for (f in 1..3) fake.curl[f] = 0.10f + 0.03f * f + 0.05f * grip
            fake.thumb = 0.15f + 0.25f * grip
            fake.touch = 0; fake.touchK = grip
            fake.yaw = atan2(-d.x, -d.z); fake.pitch = asin(d.y.coerceIn(-1f, 1f)) * 0.6f; fake.roll = 0f
            // The wrist only shifts the hand, so writing it at the origin gives how far the pinch point is from the wrist.
            fake.wrist = Vector3(0f, 0f, 0f)
            if (flat) {
                fake.set(0.03f, 0f); fake.touch = -1; fake.touchK = 0f; fake.pitch = 0f; fake.roll = PI.toFloat()
                FakeHand.write(fake, joints, 0, k == 0)
                joints[Joint.PALM]?.let { fake.wrist = Vector3(at.x - it.x, at.y - it.y, at.z - it.z) }
                ctx.fake[k] = fake; return
            }
            FakeHand.write(fake, joints, 0, k == 0)
            val i = joints[Joint.tip(0)]; val th = joints[Joint.THUMB_TIP]
            if (i != null && th != null) fake.wrist = Vector3(at.x - (i.x + th.x) / 2, at.y - (i.y + th.y) / 2, at.z - (i.z + th.z) / 2)
            ctx.fake[k] = fake
        }
    }
    internal val left = Arm(0)
    internal val right = Arm(1)

    internal var look: (() -> P3)? = null
    internal var dir: P3? = null

    /** Moves the hands and the gaze on, and hands them to the kit (they arrive on the next frame). */
    internal fun show(dt: Float) {
        if (done) return
        left.show(dt); right.show(dt)
        val want = wanted()
        val was = dir ?: P3(ctx.face.x, ctx.face.y, ctx.face.z)
        val d = (was + (want - was) * (1f - exp(-dt / GLANCE))).unit()
        dir = d
        ctx.fakeLook = Vector3(d.x, d.y, d.z)
    }
    internal fun wanted(): P3 {
        val at = look?.invoke() ?: return P3(ctx.face.x, ctx.face.y, ctx.face.z)
        return (at - eye()).unit()
    }
    internal suspend fun looked() = await(1.2f) { val d = dir; d != null && angle(d, wanted()) < 0.8f }

    internal fun eye() = P3(ctx.eye.x, ctx.eye.y, ctx.eye.z)
    /** A place from the eye, turned as the player was when the climb began: right, up, back. */
    internal fun local(x: Float, y: Float, z: Float): P3 {
        val c = cos(yaw0); val s = sin(yaw0); val e = eye()
        return P3(e.x + x * c + z * s, e.y + y, e.z - x * s + z * c)
    }
    internal fun side(k: Int) = if (k == 0) -1f else 1f
    internal fun rest(k: Int) = local(0.28f * side(k), -0.52f, -0.22f)
    internal fun shoulder(k: Int) = local(0.18f * side(k), -0.25f, 0f)
    internal fun inReach(p: P3, k: Int = 1) = p.to(shoulder(k)) < REACH

    internal suspend fun arrive(a: Arm) { await(4f) { a.there }; settle(2) }
    internal suspend fun shut(a: Arm) { a.want = 1f; await(1f) { a.grip >= 1f }; settle() }
    internal suspend fun loosen(a: Arm) { a.want = 0f; await(1f) { a.grip <= 0f }; settle() }

    // ---- Reading the run.

    internal fun mark() = seen.size
    internal inline fun <reified T : Event> find(from: Int, ok: (T) -> Boolean): Seen? {
        for (i in from until seen.size) { val e = seen[i].e; if (e is T && ok(e)) return seen[i] }
        return null
    }
    internal inline fun <reified T : Event> count(from: Int, end: Int = seen.size): Int {
        var n = 0
        for (i in from until end) if (seen[i].e is T) n++
        return n
    }

    internal fun rope(id: Int): Rope? = run.ropes.firstOrNull { it.id == id }
    internal fun joined(a: Anchor, b: Anchor): Rope? =
        run.ropes.firstOrNull { (it.a.id == a.id && it.b.id == b.id) || (it.a.id == b.id && it.b.id == a.id) }
    internal fun shown(flag: Int) = run.anchors.any { it.flag == flag }
    /** The last flag (or the camp) and the way from it to [flag]. */
    internal fun chain(flag: Int): List<Anchor> {
        val before = if (flag == 1) run.anchors.first { it.kind == AnchorKind.Camp } else run.anchors.first { it.flag == flag - 1 }
        return listOf(before) + run.way(flag)
    }
    internal fun hops(c: List<Anchor>) = c.zipWithNext()
    internal fun riders(id: Int) = run.climbers.count { it.rope == id }
    internal fun dangling() = run.climbers.any { it.state == ClimberState.Dangle }

    internal fun angle(a: P3, b: P3) = Math.toDegrees(acos((a dot b).coerceIn(-1f, 1f)).toDouble()).toFloat()

    /** The point of [r] best looked at to pick it: the furthest, seen from the eye, from any anchor. */
    internal fun aimAt(r: Rope): P3 {
        val e = eye(); var best = r.at(0.5f); var most = -1f
        for (i in 6..14) {
            val p = r.at(i / 20f); val d = (p - e).unit()
            val a = run.anchors.minOf { angle(d, (it.at - e).unit()) }
            if (a > most) { most = a; best = p }
        }
        return best
    }

    /** How far [p] is from everything a hand could take. */
    internal fun clearance(p: P3, but: Int = -1): Float {
        var m = Float.MAX_VALUE
        for (a in run.anchors) if (a.id != but) m = min(m, a.at.to(p))
        for (r in run.ropes) if (r.a.id != but && r.b.id != but) for (i in 0..8) m = min(m, r.at(i / 8f).to(p))
        for (c in run.climbers) if (c.state == ClimberState.Dangle) m = min(m, c.at.to(p))
        return m
    }
    /** A comfortable place for hand [k] from which the gaze decides. */
    internal fun freeSpot(k: Int): P3 {
        val s = side(k)
        val spots = listOf(local(0.32f * s, -0.30f, -0.32f), local(0.40f * s, -0.18f, -0.30f), local(0.34f * s, -0.46f, -0.24f), local(0.46f * s, -0.30f, -0.18f))
        return spots.firstOrNull { clearance(it) > tun.handZone + 0.04f } ?: spots.maxBy { clearance(it) }
    }
    /** Where to hold a rope's end pulled from [a] while looking elsewhere: past the recoil, clear of other anchors. */
    internal fun pullSpot(a: Anchor): P3 {
        val back = (shoulder(1) - a.at).let { P3(it.x, 0f, it.z) }.unit(); val aside = P3.UP.cross(back)
        return listOf(back, (back + P3.UP * -0.7f).unit(), (back + P3.UP * 0.7f).unit(), (back + aside).unit(), (back - aside).unit())
            .map { a.at + it * (tun.cancelR + 0.07f) }
            .maxBy { p -> min(0.2f, run.anchors.filter { it.id != a.id }.minOfOrNull { it.at.to(p) } ?: 1f) }
    }

    /** Looks at the climber with the least way left, or at the ropes' last anchor. */
    /** Looks on: at whoever has stopped in the dark, so that the lantern finds them, else at the first of the party. */
    internal fun watch() { look = { (run.climbers.firstOrNull { it.state == ClimberState.Freeze } ?: run.climbers.firstOrNull { it.front } ?: run.climbers[0]).at } }

    // ---- The log.

    internal val passed = HashSet<Int>()
    internal fun pass(n: Int, what: String) { if (passed.add(n)) Log.i(Kit.TAG, "autoplay: step $n ($what)") }
    internal fun stuck(n: Int, what: String) = Log.i(Kit.TAG, "autoplay: STUCK at step $n ($what, ${state()})")
    internal fun note(s: String) = Log.i(Kit.TAG, "autoplay: $s")

    internal fun state(): String {
        val r = now ?: return "at the title, button there: ${Press.has("begin")}"
        val ropes = r.ropes.joinToString(" ") { "${it.a.id}-${it.b.id}:%.2f".format(it.length) + (if (it.climbable) "" else "steep") + (if (it.fixed) "fixed" else "") + (if (it.held) "held" else "") }
        val six = r.climbers.joinToString(" ") { it.state.name + (if (it.rope >= 0) "@${it.rope}" else "") }
        val p = r.pull?.let { "pull from ${it.from.id} far=${it.far} tie=${it.tie} target=${it.target?.id} ghost=${it.ghost != null} taut=${it.taut}" } ?: "no pull"
        val h = r.hover?.let { "${it.target} ${it.id}" } ?: "nothing"
        return "${r.phase} %.0f s, daylight %.2f, meter %.3f of %.2f, ropes [$ropes], climbers [$six], $p, hover $h, gust ${r.gust.stage}".format(r.time, r.daylight, r.meter, r.coil)
    }

    /** Does [act] and waits [secs] for [ok]; once more if it does not come. */
    internal suspend fun step(n: Int, what: String, secs: Float, ok: () -> Boolean, detail: () -> String, act: suspend () -> Unit): Boolean {
        for (go in 0..1) {
            if (!ok()) act()
            if (await(secs, ok)) { pass(n, what + detail()); return true }
            stuck(n, what)
        }
        return false
    }

    // ---- Moves.

    /** What the last rope looked like when it was let go. */
    internal var wasRed = false
    /** The last ghost lit while the rope's end stayed at the fingers. */
    internal var ghostAtFingers = false

    /** Pinches [from]: with the hand at it, or by looking at it with the hand held clear. */
    internal suspend fun take(a: Arm, from: Anchor, far: Boolean): Boolean {
        look = { from.at }; ahead()
        val spot = if (far) freeSpot(a.k) else from.at
        a.want = 0f; a.send { spot }
        arrive(a); looked(); pause(if (far) 0.3f else 0.12f)
        // A dangling climber comes first under the gaze (rule 2): save them, or the pinch takes them instead.
        if (far && dangling() && run.hover?.id != from.id) { rescue(); look = { from.at }; a.send { spot }; arrive(a); looked() }
        shut(a)
        // While the mountain rises the pinch is held, as an eager player would hold it.
        if (await(if (run.time == 0f) RISING else 0.4f) { run.pull?.from?.id == from.id }) return true
        note("the pinch at anchor ${from.id} (far=$far) took no rope: ${state()}")
        loosen(a)
        return false
    }
    internal suspend fun letGo(a: Arm) {
        // Still for longer than the rule looks back (Tuning.releaseBack).
        pause(tun.releaseBack + 0.2f)
        wasRed = run.pull?.climbable == false
        loosen(a)
    }

    /** At night the eyes go first and the hand follows, so that a film shows what carries the light. */
    private suspend fun ahead() { if (run.lantern != null) pause(EYES_FIRST) }

    internal suspend fun tieNear(from: Anchor, to: Anchor): Boolean {
        if (!take(right, from, false)) return false
        look = { to.at }; ahead()
        right.send { to.at }; arrive(right)
        await(0.5f) { run.pull?.target?.id == to.id }
        letGo(right)
        return await(0.5f) { joined(from, to) != null }
    }
    /** A hand pull tied where the eyes rest (rule 3, ghost rope). */
    internal suspend fun tieGhost(from: Anchor, to: Anchor): Boolean {
        if (!take(right, from, false)) return false
        val spot = pullSpot(from)
        right.send { spot }; look = { to.at }
        arrive(right); looked()
        val lit = await(2f) { run.pull?.ghost?.at(1f)?.let { it.to(to.at) < 0.05f } == true }
        val p = run.pull
        ghostAtFingers = lit && p != null && p.end.to(right.at) < 0.03f
        if (!lit) note("no ghost rope to anchor ${to.id}: ${state()}")
        letGo(right)
        return await(0.5f) { joined(from, to) != null }
    }
    /** By gaze alone: look, pinch, look, open. */
    internal suspend fun tieFar(from: Anchor, to: Anchor): Boolean {
        if (!take(right, from, true)) return false
        look = { to.at }; looked()
        await(1.5f) { run.pull.let { it != null && it.far && it.target?.id == to.id } }
        letGo(right)
        return await(0.5f) { joined(from, to) != null }
    }
    /** The way a player would choose: by hand where both ends are in reach, else by hand and eyes, else by eyes. */
    internal suspend fun tie(from: Anchor, to: Anchor): Boolean = when {
        inReach(from.at) && inReach(to.at) -> tieNear(from, to)
        inReach(from.at) && to.at.to(eye()) > tun.ghostMin -> tieGhost(from, to)
        else -> tieFar(from, to)
    }

    /** Pinches a rope at its middle, moves until it hangs loose, lets go. */
    internal suspend fun takeBack(id: Int, far: Boolean): Boolean {
        val r = rope(id) ?: return false
        val m = mark()
        val p = if (far) aimAt(r) else r.at(0.5f)
        look = { p }
        val spot = if (far) freeSpot(1) else p
        right.want = 0f; right.send { spot }; arrive(right); looked()
        shut(right)
        if (!await(0.4f) { rope(id)?.held == true }) { note("the pinch did not take rope $id: ${state()}"); loosen(right); return false }
        val away = local(0f, -0.45f, 0.35f) - local(0f, 0f, 0f)
        val pulled = right.at + away.unit() * (tun.takeBack + 0.03f)
        right.send { pulled }; arrive(right)
        if (!await(0.5f) { rope(id)?.loose == true }) note("rope $id did not come loose: ${state()}")
        letGo(right)
        val t = clock
        val off = await(tun.scurry + 1f) { find<Event.TakenBack>(m) { true } != null && rope(id) == null }
        note("rope $id ${if (off) "off" else "NOT off"} %.1f s after the hand opened".format(clock - t))
        return off
    }

    /** Pinches the dangling climber with the least time left and lifts. */
    internal suspend fun rescue(): Boolean {
        val id = run.climbers.filter { it.state == ClimberState.Dangle }.minByOrNull { it.left }?.id ?: return false
        val m = mark()
        val far = !inReach(run.climbers[id].at)
        look = { run.climbers[id].at + P3(0f, -0.01f, 0f) }
        right.want = 0f
        if (far) { val spot = freeSpot(1); right.send { spot } } else right.send { run.climbers[id].at }
        arrive(right); looked(); shut(right)
        if (!await(0.4f) { run.climbers[id].state == ClimberState.Held }) { note("the pinch did not take climber $id: ${state()}"); loosen(right); return false }
        val up = right.at + P3(0f, tun.lift + 0.02f, 0f)
        right.send(0.5f) { up }
        val ok = await(1.5f) { find<Event.Rescued>(m) { it.climber == id } != null }
        loosen(right)
        note("climber $id ${if (ok) "lifted back" else "NOT lifted back"} ${if (far) "by gaze" else "by hand"}")
        return ok
    }

    // ---- The wind.

    /** Ropes the wind takes with someone on them, the one the lesson points at first, then the fullest. */
    internal fun windy(): List<Int> {
        val cue = run.cue?.takeIf { it.kind == CueKind.Rope }?.at
        return run.ropes.filter { it.exposure >= tun.swayMin && riders(it.id) > 0 }
            .sortedByDescending { r -> riders(r.id) * r.exposure + if (cue != null && r.at(0.5f).to(cue) < 0.08f) 100f else 0f }.map { it.id }
    }
    /** A warning young enough to take hold in, with someone to hold for. */
    internal fun warned() = run.gust.stage == GustStage.Warn && run.gust.clock < 1.3f && windy().isNotEmpty()

    /** [ropes] held; [ridden]: somebody was on one of them in the blow; [slips] on them, and [all] anywhere. */
    internal class Hold(val ropes: List<Int>, val ridden: Boolean, val slips: Int, val all: Int)

    /** Pinches up to two ropes in the warning, one with each hand, and opens when the blow has ended. */
    internal suspend fun holdGust(): Hold {
        val m = mark(); val held = ArrayList<Int>(); var ridden = false
        fun over() = find<Event.GustEnd>(m) { true } != null
        for ((i, id) in windy().take(2).withIndex()) {
            val a = if (i == 0) right else left
            for (go in 0..1) {
                val r = rope(id)
                if (r == null || over()) break
                val p = aimAt(r); val spot = freeSpot(a.k)
                look = { p }; a.want = 0f; a.send(0.35f) { spot }
                arrive(a); looked(); shut(a)
                if (await(0.25f) { rope(id)?.held == true }) { held += id; break }
                note("the pinch did not hold rope $id: ${state()}")
                loosen(a)
            }
        }
        await(tun.gustWarn + tun.gustBlow + 1f) {
            if (run.gust.stage == GustStage.Blow && held.any { riders(it) > 0 }) ridden = true
            over()
        }
        val slips = (m until seen.size).count { seen[it].e is Event.Slipped && seen[it].rope in held }
        val all = count<Event.Slipped>(m)
        left.want = 0f; right.want = 0f
        await(1f) { left.grip <= 0f && right.grip <= 0f }; settle()
        left.park()
        return Hold(held, ridden, slips, all)
    }

    /** Waits for a gust worth holding, saving whoever dangles meanwhile. */
    internal suspend fun nextWarning(secs: Float): Boolean {
        val until = clock + secs
        ready()
        while (clock < until && run.result == null) {
            if (warned()) return true
            if (dangling()) { rescue(); ready() } else frame()
        }
        return false
    }
    internal fun ready() { val s = freeSpot(1); right.want = 0f; right.send { s }; watch() }

    /** Looks after the party until the run ends: holds each gust, lifts each climber. */
    internal suspend fun carry(secs: Float, until: () -> Boolean): Boolean {
        val end = clock + secs
        ready()
        while (clock < end && !until()) when {
            run.result != null -> return until()
            warned() -> { holdGust(); ready() }
            dangling() -> { rescue(); ready() }
            else -> frame()
        }
        return until()
    }

    // ---- Panels.

    /** Moves [a] to a panel, pinches there and presses button [name] the way the system would. */
    /** The hand on the side where the bar and the cards stand. */
    internal val aside get() = if (Kit.leftHanded) right else left
    internal suspend fun press(a: Arm, name: String, at: P3): Boolean {
        look = { at }; a.want = 0f; a.send { at }
        arrive(a); looked(); pause(0.2f)
        a.want = 1f; await(1f) { a.grip >= 1f }
        val there = Press.button(name)
        a.want = 0f
        return there
    }

    /** The menu for [secs]. Menu is the bar's right-hand button: its middle is a button and a gap from the bar's. */
    internal suspend fun menu(secs: Float) = overlay("menu", "menu/Resume", 6f, secs)

    /**
     * Presses [open] on the bar, for [secs], then [close], [y] dp above its panel's middle; what changed meanwhile, or null when it did not open. The kit calls no scene
     * under the menu, so a coroutine of the scene's own turns the script's frames until it closes.
     */
    internal suspend fun overlay(open: String, close: String, y: Float, secs: Float): String? {
        val pump = pump()
        try {
            val m = mark()
            press(aside, open, Boards.on(ctx, Boards.bar(ctx), Boards.barKey(ctx, open), 0f))
            if (!await(4f) { Kit.paused }) return null
            return closed(m, close, y) { pause(secs) }
        } finally { pump.cancel() }
    }

    /** With the game just paused: does [wait], closes the panel by its button [close], and says whether anything moved since. */
    internal suspend fun closed(m: Int, close: String, y: Float, wait: suspend () -> Unit): String {
        val dp = ctx.mPerDp
        val day = wasDay; val at = wasAt.copyOf(); val t0 = clock; val time = run.time
        wait()
        for (go in 0..2) {
            if (!Kit.paused) break
            press(aside, close, Boards.on(ctx, Boards.menu(ctx), 0f, y * MENU_SCALE * dp))
            if (await(3f) { !Kit.paused }) break
            note("the menu did not close")
        }
        // This frame's climb() has been called and its step has not: the run is as the menu left it.
        val moved = (0..5).maxOf { run.climbers[it].at.to(at[it]) }
        val took = count<Event.DryClick>(m) + count<Event.Grabbed>(m)
        val same = !Kit.paused && run.daylight == day && run.time == time && moved < 1e-5f
        left.park(); watch()
        return (if (same) "same" else "CHANGED") + ": open %.1f s, daylight %.4f then %.4f, climbers moved %.5f m, the presses took $took things in the scene".format(clock - t0, day, run.daylight, moved)
    }

    /** The kit calls no scene under the menu: this turns the script's frames until it closes. */
    internal fun pump(): Job = ctx.scope.launch {
        var last = System.nanoTime()
        while (true) {
            delay(11)
            val t = System.nanoTime(); val dt = ((t - last) / 1e9f).coerceAtMost(0.1f); last = t
            if (Kit.paused && !done) { tick(dt); show(dt) }
        }
    }

    internal companion object {
        /** Seconds to close or open the fingers; seconds of travel per metre; how fast the eyes turn. */
        const val PINCH = 0.2f; const val PACE = 1.5f; const val GLANCE = 0.07f; const val RISING = 3.6f; const val EYES_FIRST = 0.6f
        /** From the shoulder to the pinch point with a little lean, metres. */
        const val REACH = 0.80f
    }
}
