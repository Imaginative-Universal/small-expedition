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
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Plays the game by fake hands and fake gaze through the real input path. Only sets `ctx.fake` and `ctx.fakeLook`, and
 * reads the run to choose its next move; it never calls a simulation command. Logs "autoplay: step N (what)" when the
 * run shows that the step came true, and "autoplay: STUCK at step N (what, state)" when it did not come in time.
 *
 * The script ([play]) is one coroutine that runs a frame at a time: each [frame] waits for the next call of [title] or
 * [climb]. It lives through the title, the climb and the climb after Restart. The flag file "start3" plays [outcomes]
 * instead of [slice], and "dusk" plays [nightfall].
 */
class Autoplay(private val game: TheGame) {
    private val ctx get() = game.ctx
    private val tun = Tuning()

    // ---- The calls from the game.

    private var now: Run? = null
    private val run: Run get() = now!!
    /** An event, when it was seen, and for a slip the rope it happened on. */
    private class Seen(val e: Event, val time: Float, val frame: Int, val rope: Int)
    private val seen = ArrayList<Seen>()
    private var titles = 0
    private var yaw0 = 0f
    /** The run as the last step left it, to hold against the run after the menu. */
    private var wasDay = 1f
    private val wasAt = Array(6) { P3.ZERO }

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

    private var waiting: Continuation<Unit>? = null
    private var started = false
    private var done = false
    private var frames = 0
    /** Seconds of script. Stands still while chapters change. */
    private var clock = 0f

    private suspend fun frame() = suspendCoroutine<Unit> { waiting = it }

    private fun tick(dt: Float) {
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

    private suspend fun pause(secs: Float) { val until = clock + secs; while (clock < until) frame() }
    private suspend fun settle(n: Int = 3) { repeat(n) { frame() } }
    private suspend fun await(secs: Float, ok: () -> Boolean): Boolean {
        val until = clock + secs
        while (!ok()) { if (clock >= until) return false; frame() }
        return true
    }

    private fun finish() {
        if (done) return
        done = true
        ctx.fake[0] = null; ctx.fake[1] = null; ctx.fakeLook = null
        Log.i(Kit.TAG, "autoplay: done")
    }

    // ---- The hands.

    /** One fake hand. [at] is its pinch point, the middle between the thumb and index tips, which is what the kit reports. */
    private inner class Arm(val k: Int) {
        var at = P3.ZERO
        /** 0 open .. 1 the fingertips meet. */
        var grip = 0f
        var want = 0f
        var shown = false
        private var hide = false
        private var from = P3.ZERO
        private var goal: () -> P3 = { P3.ZERO }
        private var t = 1f
        private var secs = 1f
        private val fake = FakePose()
        private val joints = arrayOfNulls<Vector3>(Joint.N)
        val there get() = t >= 1f

        /** Starts moving to [target], which may move itself, at a human pace unless [secs] says otherwise. */
        fun send(secs: Float? = null, target: () -> P3) {
            if (!shown) { shown = true; at = rest(k); grip = 0f; want = 0f }
            hide = false; from = at; goal = target; t = 0f
            this.secs = secs ?: (0.35f + PACE * at.to(target()))
        }
        /** Down to the side, open; the left hand then leaves the view, which the game reads as a lost hand. */
        fun park() { if (!shown) return; want = 0f; send { rest(k) }; hide = k == 0 }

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
            FakeHand.write(fake, joints, 0, k == 0)
            val i = joints[Joint.tip(0)]; val th = joints[Joint.THUMB_TIP]
            if (i != null && th != null) fake.wrist = Vector3(at.x - (i.x + th.x) / 2, at.y - (i.y + th.y) / 2, at.z - (i.z + th.z) / 2)
            ctx.fake[k] = fake
        }
    }
    private val left = Arm(0)
    private val right = Arm(1)

    private var look: (() -> P3)? = null
    private var dir: P3? = null

    /** Moves the hands and the gaze on, and hands them to the kit (they arrive on the next frame). */
    private fun show(dt: Float) {
        if (done) return
        left.show(dt); right.show(dt)
        val want = wanted()
        val was = dir ?: P3(ctx.face.x, ctx.face.y, ctx.face.z)
        val d = (was + (want - was) * (1f - exp(-dt / GLANCE))).unit()
        dir = d
        ctx.fakeLook = Vector3(d.x, d.y, d.z)
    }
    private fun wanted(): P3 {
        val at = look?.invoke() ?: return P3(ctx.face.x, ctx.face.y, ctx.face.z)
        return (at - eye()).unit()
    }
    private suspend fun looked() = await(1.2f) { val d = dir; d != null && angle(d, wanted()) < 0.8f }

    private fun eye() = P3(ctx.eye.x, ctx.eye.y, ctx.eye.z)
    /** A place from the eye, turned as the player was when the climb began: right, up, back. */
    private fun local(x: Float, y: Float, z: Float): P3 {
        val c = cos(yaw0); val s = sin(yaw0); val e = eye()
        return P3(e.x + x * c + z * s, e.y + y, e.z - x * s + z * c)
    }
    private fun side(k: Int) = if (k == 0) -1f else 1f
    private fun rest(k: Int) = local(0.28f * side(k), -0.52f, -0.22f)
    private fun shoulder(k: Int) = local(0.18f * side(k), -0.25f, 0f)
    private fun inReach(p: P3, k: Int = 1) = p.to(shoulder(k)) < REACH

    private suspend fun arrive(a: Arm) { await(4f) { a.there }; settle(2) }
    private suspend fun shut(a: Arm) { a.want = 1f; await(1f) { a.grip >= 1f }; settle() }
    private suspend fun loosen(a: Arm) { a.want = 0f; await(1f) { a.grip <= 0f }; settle() }

    // ---- Reading the run.

    private fun mark() = seen.size
    private inline fun <reified T : Event> find(from: Int, ok: (T) -> Boolean): Seen? {
        for (i in from until seen.size) { val e = seen[i].e; if (e is T && ok(e)) return seen[i] }
        return null
    }
    private inline fun <reified T : Event> count(from: Int, end: Int = seen.size): Int {
        var n = 0
        for (i in from until end) if (seen[i].e is T) n++
        return n
    }

    private fun rope(id: Int): Rope? = run.ropes.firstOrNull { it.id == id }
    private fun joined(a: Anchor, b: Anchor): Rope? =
        run.ropes.firstOrNull { (it.a.id == a.id && it.b.id == b.id) || (it.a.id == b.id && it.b.id == a.id) }
    private fun shown(flag: Int) = run.anchors.any { it.flag == flag }
    /** The last flag (or the camp) and the way from it to [flag]. */
    private fun chain(flag: Int): List<Anchor> {
        val before = if (flag == 1) run.anchors.first { it.kind == AnchorKind.Camp } else run.anchors.first { it.flag == flag - 1 }
        return listOf(before) + run.way(flag)
    }
    private fun hops(c: List<Anchor>) = c.zipWithNext()
    private fun riders(id: Int) = run.climbers.count { it.rope == id }
    private fun dangling() = run.climbers.any { it.state == ClimberState.Dangle }

    private fun angle(a: P3, b: P3) = Math.toDegrees(acos((a dot b).coerceIn(-1f, 1f)).toDouble()).toFloat()

    /** The point of [r] best looked at to pick it: the furthest, seen from the eye, from any anchor. */
    private fun aimAt(r: Rope): P3 {
        val e = eye(); var best = r.at(0.5f); var most = -1f
        for (i in 6..14) {
            val p = r.at(i / 20f); val d = (p - e).unit()
            val a = run.anchors.minOf { angle(d, (it.at - e).unit()) }
            if (a > most) { most = a; best = p }
        }
        return best
    }

    /** How far [p] is from everything a hand could take. */
    private fun clearance(p: P3, but: Int = -1): Float {
        var m = Float.MAX_VALUE
        for (a in run.anchors) if (a.id != but) m = min(m, a.at.to(p))
        for (r in run.ropes) if (r.a.id != but && r.b.id != but) for (i in 0..8) m = min(m, r.at(i / 8f).to(p))
        for (c in run.climbers) if (c.state == ClimberState.Dangle) m = min(m, c.at.to(p))
        return m
    }
    /** A comfortable place for hand [k] from which the gaze decides. */
    private fun freeSpot(k: Int): P3 {
        val s = side(k)
        val spots = listOf(local(0.32f * s, -0.30f, -0.32f), local(0.40f * s, -0.18f, -0.30f), local(0.34f * s, -0.46f, -0.24f), local(0.46f * s, -0.30f, -0.18f))
        return spots.firstOrNull { clearance(it) > tun.handZone + 0.04f } ?: spots.maxBy { clearance(it) }
    }
    /** Where to hold a rope's end pulled from [a] while looking elsewhere: past the recoil, clear of other anchors. */
    private fun pullSpot(a: Anchor): P3 {
        val back = (shoulder(1) - a.at).let { P3(it.x, 0f, it.z) }.unit(); val aside = P3.UP.cross(back)
        return listOf(back, (back + P3.UP * -0.7f).unit(), (back + P3.UP * 0.7f).unit(), (back + aside).unit(), (back - aside).unit())
            .map { a.at + it * (tun.cancelR + 0.07f) }
            .maxBy { p -> min(0.2f, run.anchors.filter { it.id != a.id }.minOfOrNull { it.at.to(p) } ?: 1f) }
    }

    /** Looks at the climber with the least way left, or at the ropes' last anchor. */
    private fun watch() { look = { (run.climbers.firstOrNull { it.front } ?: run.climbers[0]).at } }

    // ---- The log.

    private val passed = HashSet<Int>()
    private fun pass(n: Int, what: String) { if (passed.add(n)) Log.i(Kit.TAG, "autoplay: step $n ($what)") }
    private fun stuck(n: Int, what: String) = Log.i(Kit.TAG, "autoplay: STUCK at step $n ($what, ${state()})")
    private fun note(s: String) = Log.i(Kit.TAG, "autoplay: $s")

    private fun state(): String {
        val r = now ?: return "at the title, button there: ${Press.has("begin")}"
        val ropes = r.ropes.joinToString(" ") { "${it.a.id}-${it.b.id}:%.2f".format(it.length) + (if (it.climbable) "" else "steep") + (if (it.fixed) "fixed" else "") + (if (it.held) "held" else "") }
        val six = r.climbers.joinToString(" ") { it.state.name + (if (it.rope >= 0) "@${it.rope}" else "") }
        val p = r.pull?.let { "pull from ${it.from.id} far=${it.far} tie=${it.tie} target=${it.target?.id} ghost=${it.ghost != null} taut=${it.taut}" } ?: "no pull"
        val h = r.hover?.let { "${it.target} ${it.id}" } ?: "nothing"
        return "${r.phase} %.0f s, daylight %.2f, meter %.3f of %.2f, ropes [$ropes], climbers [$six], $p, hover $h, gust ${r.gust.stage}".format(r.time, r.daylight, r.meter, r.coil)
    }

    /** Does [act] and waits [secs] for [ok]; once more if it does not come. */
    private suspend fun step(n: Int, what: String, secs: Float, ok: () -> Boolean, detail: () -> String, act: suspend () -> Unit): Boolean {
        for (go in 0..1) {
            if (!ok()) act()
            if (await(secs, ok)) { pass(n, what + detail()); return true }
            stuck(n, what)
        }
        return false
    }

    // ---- Moves.

    /** What the last rope looked like when it was let go. */
    private var wasRed = false
    /** The last ghost lit while the rope's end stayed at the fingers. */
    private var ghostAtFingers = false

    /** Pinches [from]: with the hand at it, or by looking at it with the hand held clear. */
    private suspend fun take(a: Arm, from: Anchor, far: Boolean): Boolean {
        look = { from.at }
        val spot = if (far) freeSpot(a.k) else from.at
        a.want = 0f; a.send { spot }
        arrive(a); looked(); pause(if (far) 0.3f else 0.12f)
        // A dangling climber comes first under the gaze (rule 2): save them, or the pinch takes them instead.
        if (far && dangling() && run.hover?.id != from.id) { rescue(); look = { from.at }; a.send { spot }; arrive(a); looked() }
        shut(a)
        if (await(0.4f) { run.pull?.from?.id == from.id }) return true
        note("the pinch at anchor ${from.id} (far=$far) took no rope: ${state()}")
        loosen(a)
        return false
    }
    private suspend fun letGo(a: Arm) {
        // Still for longer than the rule looks back (Tuning.releaseBack).
        pause(tun.releaseBack + 0.2f)
        wasRed = run.pull?.climbable == false
        loosen(a)
    }

    private suspend fun tieNear(from: Anchor, to: Anchor): Boolean {
        if (!take(right, from, false)) return false
        look = { to.at }
        right.send { to.at }; arrive(right)
        await(0.5f) { run.pull?.target?.id == to.id }
        letGo(right)
        return await(0.5f) { joined(from, to) != null }
    }
    /** A hand pull tied where the eyes rest (rule 3, ghost rope). */
    private suspend fun tieGhost(from: Anchor, to: Anchor): Boolean {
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
    private suspend fun tieFar(from: Anchor, to: Anchor): Boolean {
        if (!take(right, from, true)) return false
        look = { to.at }; looked()
        await(1.5f) { run.pull.let { it != null && it.far && it.target?.id == to.id } }
        letGo(right)
        return await(0.5f) { joined(from, to) != null }
    }
    /** The way a player would choose: by hand where both ends are in reach, else by hand and eyes, else by eyes. */
    private suspend fun tie(from: Anchor, to: Anchor): Boolean = when {
        inReach(from.at) && inReach(to.at) -> tieNear(from, to)
        inReach(from.at) && to.at.to(eye()) > tun.ghostMin -> tieGhost(from, to)
        else -> tieFar(from, to)
    }

    /** Pinches a rope at its middle, moves until it hangs loose, lets go. */
    private suspend fun takeBack(id: Int, far: Boolean): Boolean {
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
    private suspend fun rescue(): Boolean {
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
    private fun windy(): List<Int> {
        val cue = run.cue?.takeIf { it.kind == CueKind.Rope }?.at
        return run.ropes.filter { it.exposure >= tun.swayMin && riders(it.id) > 0 }
            .sortedByDescending { r -> riders(r.id) * r.exposure + if (cue != null && r.at(0.5f).to(cue) < 0.08f) 100f else 0f }.map { it.id }
    }
    /** A warning young enough to take hold in, with someone to hold for. */
    private fun warned() = run.gust.stage == GustStage.Warn && run.gust.clock < 1.3f && windy().isNotEmpty()

    /** [ropes] held; [ridden]: somebody was on one of them in the blow; [slips] on them, and [all] anywhere. */
    private class Hold(val ropes: List<Int>, val ridden: Boolean, val slips: Int, val all: Int)

    /** Pinches up to two ropes in the warning, one with each hand, and opens when the blow has ended. */
    private suspend fun holdGust(): Hold {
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
    private suspend fun nextWarning(secs: Float): Boolean {
        val until = clock + secs
        ready()
        while (clock < until && run.result == null) {
            if (warned()) return true
            if (dangling()) { rescue(); ready() } else frame()
        }
        return false
    }
    private fun ready() { val s = freeSpot(1); right.want = 0f; right.send { s }; watch() }

    /** Looks after the party until the run ends: holds each gust, lifts each climber. */
    private suspend fun carry(secs: Float, until: () -> Boolean): Boolean {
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
    private suspend fun press(a: Arm, name: String, at: P3): Boolean {
        look = { at }; a.want = 0f; a.send { at }
        arrive(a); looked(); pause(0.2f)
        a.want = 1f; await(1f) { a.grip >= 1f }
        val there = Press.button(name)
        a.want = 0f
        return there
    }

    /** The menu for [secs]. Menu is the bar's right-hand button: its middle is a button and a gap from the bar's. */
    private suspend fun menu(secs: Float) = overlay("menu", 212f, "menu/Resume", 6f, secs)

    /**
     * Presses [open], [x] dp from the bar's middle, for [secs], then [close], [y] dp above its panel's middle; what changed meanwhile, or null when it did not open. The kit calls no scene
     * under the menu, so a coroutine of the scene's own turns the script's frames until it closes.
     */
    private suspend fun overlay(open: String, x: Float, close: String, y: Float, secs: Float): String? {
        val pump = pump()
        try {
            val m = mark(); val dp = ctx.mPerDp
            press(left, open, Boards.on(ctx, Boards.bar(ctx), x * dp, 0f))
            if (!await(4f) { Kit.paused }) return null
            return closed(m, close, y) { pause(secs) }
        } finally { pump.cancel() }
    }

    /** With the game just paused: does [wait], closes the panel by its button [close], and says whether anything moved since. */
    private suspend fun closed(m: Int, close: String, y: Float, wait: suspend () -> Unit): String {
        val dp = ctx.mPerDp
        val day = wasDay; val at = wasAt.copyOf(); val t0 = clock; val time = run.time
        wait()
        for (go in 0..2) {
            if (!Kit.paused) break
            press(left, close, Boards.on(ctx, Boards.menu(ctx), 0f, y * MENU_SCALE * dp))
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

    /** The app is left from outside, by the home key and then by the headset's sleep (tools/studio/extra.sh). Flag file `leave`. */
    private suspend fun leaveSteps() {
        for (how in listOf("home", "sleep")) {
            val pump = pump()
            try {
                Log.i(Kit.TAG, "leave: ready for $how")
                if (!await(60f) { Kit.paused }) { Log.i(Kit.TAG, "leave: round $how NOT PAUSED"); continue }
                val said = closed(mark(), "menu/Resume", 6f) { await(60f) { !Kit.away }; pause(6f) }
                Log.i(Kit.TAG, "leave: round $how $said")
            } finally { pump.cancel() }
        }
    }

    // ---- The scripts.

    private suspend fun play() {
        if (leaving) { quitStep(); return }
        if (now == null) begin()
        while (now == null) frame()
        note("playing from ${run.phase}, ${if (ctx.flag("dusk")) "nightfall" else if (run.phase == Phase.Third) "the other outcomes" else "the slice"}")
        settle(5)
        if (ctx.flag("soak")) { soak(); return }
        if (ctx.flag("leave")) { leaveSteps(); return }
        if (ctx.flag("dusk")) nightfall() else if (run.phase == Phase.Third) outcomes() else slice()
        left.park(); right.park(); pause(1f)
    }

    /** The climb started again [SOAK] times, for the memory reading of tools/studio/extra.sh. Flag file `soak`. */
    private suspend fun soak() {
        for (n in 0..SOAK) {
            pause(1f)
            Log.i(Kit.TAG, "soak: round $n")
            if (n == 0 || n == SOAK / 2 || n == SOAK) pause(8f) // the memory is read here
            if (n == SOAK) return
            val was = now
            game.go(TheGame.CLIMB)
            while (now === was) frame()
        }
    }

    /** 33: a press on the bar right after the launch, as untracked hands make one, opens nothing (Host.BAR_WAKES). */
    private suspend fun earlyPressStep() {
        val what = "Restart pressed right after the launch opened nothing"
        await(1f) { Press.has("restart") }
        val t = ctx.time
        if (t > BAR_WAKES - 0.2f || !Press.button("restart")) { note("33 not tried: %.2f s after the build".format(t)); return }
        // Opened, the menu stops this script: then the step is missing and the run ends paused.
        pause(1f)
        if (!Kit.paused) pass(33, "$what: %.2f s after the build".format(t)) else stuck(33, what)
    }

    /** 0: the title's Begin. */
    private suspend fun begin() {
        yaw0 = 0f // panels stand by the launch frame
        earlyPressStep()
        for (go in 0..1) {
            look = { Boards.on(ctx, Boards.title(ctx), 0f, 0f) }
            await(5f) { Press.has("begin") }; pause(1.5f)
            press(right, "begin", Boards.on(ctx, Boards.title(ctx), 0f, -114f * ctx.mPerDp))
            // The title stops calling when the climb is on its way, and the climb calls once it is built.
            if (await(5f) { now != null }) { pass(0, "begin pressed"); return }
            stuck(0, "begin pressed")
        }
    }

    private suspend fun slice() {
        if (run.phase == Phase.Camp || run.phase == Phase.First) lesson()
        await(20f) { shown(2) }
        if (shown(2)) steepAndZigzag()
        if (await(60f) { shown(3) && run.phase >= Phase.Third }) farAndWind()
        menuStep()
        val over = carry(170f) { run.result != null }
        endStep(13, over)
        againStep()
        restartStep()
    }

    /** 1 and 2: one rope by hand to flag 1 (AC1). */
    private suspend fun lesson() {
        watch()
        await(15f) { run.phase == Phase.First && shown(1) }
        val (camp, flag) = chain(1).let { it.first() to it.last() }
        val m = mark(); val before = run.meter
        step(1, "first rope tied, meter as AC1", 2f, { joined(camp, flag) != null && abs(run.meter - 0.31f) <= 0.01f },
            { ": %.3f to %.3f, climbable=${joined(camp, flag)?.climbable}".format(before, run.meter) }) { if (joined(camp, flag) == null) tie(camp, flag) }
        val tied = find<Event.Tied>(m) { true }
        right.park(); watch()
        step(2, "flag 1 planted", 16f, { find<Event.FlagPlanted>(0) { it.flag == 1 } != null },
            { find<Event.FlagPlanted>(0) { it.flag == 1 }.let { p -> ": by ${(p?.e as? Event.FlagPlanted)?.climber}, %.1f s after the tie (AC1: 12)".format((p?.time ?: 0f) - (tied?.time ?: 0f)) } }) { }
    }

    /** 3 to 6: the rope that is too steep, taking it back, the way by the stone. */
    private suspend fun steepAndZigzag() {
        val c = chain(2); val a = c.first(); val b = c.last()
        if (joined(a, b) == null && !shown(3)) {
            val before = run.meter; var m = mark(); var red = false; var steep = false
            fun crossed() = find<Event.FlagPlanted>(0) { it.flag == 2 } != null || run.climbers.any { it.at.to(b.at) < 0.05f }
            step(3, "steep rope from flag 1 to flag 2 tied and tugged, nobody crossed", 24f,
                { steep && joined(a, b)?.climbable == false && find<Event.TooSteep>(m) { true } != null && !crossed() },
                { ": red while pulled=$red, tugged by ${(find<Event.TooSteep>(m) { true }?.e as? Event.TooSteep)?.climber}" }) {
                if (joined(a, b) == null) {
                    m = mark()
                    tie(a, b); red = wasRed
                    steep = find<Event.Tied>(m) { it.steep } != null
                    right.park(); watch()
                }
            }
            val tugger = (find<Event.TooSteep>(m) { true }?.e as? Event.TooSteep)?.climber
            // AC2: they come back by themselves, the rope still tied.
            if (tugger != null) {
                val home = await(12f) { run.climbers[tugger].let { it.rope == -1 && it.at.to(a.at) < 0.08f } } && joined(a, b) != null
                note("climber $tugger ${if (home) "walked back to flag 1, the steep rope still tied" else "did NOT come back to flag 1 by themselves"}")
            }
            val taken = mark()
            step(4, "steep rope taken back, meter restored", 2f,
                { joined(a, b) == null && find<Event.TakenBack>(taken) { true } != null && abs(run.meter - before) <= 0.001f },
                { ": meter %.4f, was %.4f, climber ${tugger ?: "?"} %.2f m from flag 1".format(run.meter, before, tugger?.let { run.climbers[it].at.to(a.at) } ?: -1f) }) {
                joined(a, b)?.let { r -> takeBack(r.id, !inReach(r.at(0.5f))) }
            }
        }
        val from = mark()
        step(5, "both hops by the stone tied, flag 3 shown", 2f,
            {
                hops(c).all { (p, q) -> joined(p, q)?.fixed == true } && shown(3) &&
                    (run.anchors.any { it.real } || abs(run.coil - 1.25f) <= 0.01f)
            },
            {
                val t = seen.lastOrNull { it.e is Event.Tied }; val f = find<Event.FlagShown>(0) { it.flag == 3 }
                ": coil %.3f, ${(f?.frame ?: 0) - (t?.frame ?: 0)} frames after the tie, ropes fixed, ${run.anchors.count { it.real }} anchors on real surfaces".format(run.coil)
            }) { for ((p, q) in hops(c)) if (joined(p, q) == null) tie(p, q) }
        val tied = seen.lastOrNull { it.e is Event.Tied }?.time ?: run.time
        right.park(); watch()
        step(6, "flag 2 planted", 40f, { find<Event.FlagPlanted>(from) { it.flag == 2 } != null },
            { ": %.1f s after the way was tied (AC4: 35)".format((find<Event.FlagPlanted>(from) { it.flag == 2 }?.time ?: 0f) - tied) }) { }
    }

    /** 7 to 11: the far ends, the first gust, a rescue, a gust held. */
    private suspend fun farAndWind() {
        val c = chain(3); val ways = hops(c)
        val (a, b) = ways.first()
        ghostAtFingers = false
        step(7, "ghost rope from flag 2 to the far stone, tied by letting go", 1f, { joined(a, b) != null && ghostAtFingers },
            { ": the end stayed at the fingers, %.2f m, e %.2f".format(joined(a, b)?.length ?: 0f, joined(a, b)?.exposure ?: 0f) }) { if (joined(a, b) == null) tieGhost(a, b) }
        if (joined(a, b) == null) tieFar(a, b)
        val (p, q) = ways.last()
        var byGaze = false
        step(8, "tied to flag 3 by gaze alone", 1f, { byGaze && ways.all { (x, y) -> joined(x, y) != null } },
            { ": hand %.2f m from everything, %.2f m of rope, meter %.3f".format(clearance(right.at), joined(p, q)?.length ?: 0f, run.meter) }) {
            for ((x, y) in ways.drop(1)) if (joined(x, y) == null) byGaze = tieFar(x, y)
        }
        right.park()
        look = { (joined(a, b) ?: run.ropes.last()).at(0.5f) }

        fun ended() = find<Event.GustEnd>(0) { true }
        fun slips(): Int { val e = ended() ?: return -1; return count<Event.Slipped>(0, seen.indexOf(e)) }
        val nine = "first gust not held, exactly one slipped"
        if (!await(tun.gustForce + 25f) { ended() != null }) { stuck(9, nine); await(20f) { ended() != null } }
        if (slips() == 1) pass(9, nine) else stuck(9, "$nine: ${slips()} slipped")

        val who = (find<Event.Slipped>(0) { true }?.e as? Event.Slipped)?.climber
        step(10, "that climber pinched, lifted and back on the rope", 1f,
            { who != null && find<Event.Rescued>(0) { it.climber == who } != null && run.climbers[who].state !in HANGING },
            { ": climber $who ${run.climbers[who ?: 0].state}" }) { if (dangling()) rescue() }

        for (go in 0..1) {
            val h = if (nextWarning(45f)) holdGust() else null
            val what = "a gust held from its warning to its end, nobody slipped on that rope"
            if (h != null && h.ropes.isNotEmpty() && h.ridden && h.slips == 0) { pass(11, "$what: ropes ${h.ropes}, ${h.all} slipped elsewhere"); break }
            stuck(11, "$what: held ${h?.ropes}, ridden ${h?.ridden}, slips ${h?.slips}")
            if (run.result != null) break
        }
    }

    /** 12: the menu changes nothing (AC10). */
    private suspend fun menuStep() {
        val what = "menu open 5 s, daylight and climbers unchanged"
        for (go in 0..1) {
            carry(12f) { run.gust.stage == GustStage.None && !dangling() }
            if (run.result != null) { stuck(12, "$what: the run had ended"); return }
            val said = menu(5f)
            if (said != null && said.startsWith("same")) { pass(12, "$what; $said"); return }
            stuck(12, "$what: ${said ?: "it did not open"}")
        }
    }

    /** 13 or 24: the run is over and its panel is up. */
    private suspend fun endStep(n: Int, over: Boolean) {
        val what = "result shown"
        val up = over && await(4f) { game.result.value === run.result && Press.has("again") }
        val r = run.result
        if (!up || r == null) { stuck(n, "$what: over=$over, panel up=${Press.has("again")}"); return }
        pass(n, "$what: flag ${r.flag}, ${r.count} there, rope left %.2f, %.0f s, dusk=${r.dusk}".format(r.ropeLeft, r.seconds))
        if (n == 13 && (r.flag != 3 || r.count != 6)) note("AC9 NOT met: it asks for all six at flag 3")
        look = { Boards.on(ctx, Boards.result(ctx), 0f, 0f) }
        pause(2f)
    }

    /** 14: the panel's Restart (AC9). Never its Quit: that ends the app before the log is read. */
    private suspend fun againStep() {
        val what = "Restart pressed, new run in Camp without the title"
        val old = run; val at = titles
        for (go in 0..1) {
            press(left, "again", Boards.on(ctx, Boards.result(ctx), 0f, -57f * Boards.RESULT_SCALE * ctx.mPerDp))
            if (await(6f) { run !== old }) {
                if (run.phase == Phase.Camp && titles == at) { pass(14, "$what; ${run.climbers.count { it.state == ClimberState.Tent }} in the tent"); return }
                stuck(14, "$what: titles seen ${titles - at}"); return
            }
            stuck(14, what)
        }
    }

    /** 20 to 26, from flag 2 with the ways before it strung: what [slice] does not show. */
    private suspend fun outcomes() {
        await(5f) { shown(3) }
        if (!shown(3)) { stuck(20, "flag 3 shown"); return }
        val c = chain(3); val ways = hops(c)
        // The last hop first: the party, and with it the wind, starts when the first hop is there, and the hand must be free.
        step(20, "rope to flag 3 strung", 1f, { ways.all { (p, q) -> joined(p, q)?.climbable == true } },
            { ": meter %.3f".format(run.meter) }) { for ((p, q) in ways.reversed()) if (joined(p, q) == null) tieFar(p, q) }

        val first = "first gust held from its warning, nobody slipped"
        val h = if (nextWarning(tun.gustForce + 25f)) holdGust() else null
        if (h != null && h.ropes.isNotEmpty() && h.ridden && h.all == 0 && count<Event.GustWarn>(0) == 1) pass(21, "$first: ropes ${h.ropes}")
        else stuck(21, "$first: held ${h?.ropes}, ridden ${h?.ridden}, slips ${h?.all}, gusts ${count<Event.GustWarn>(0)}")

        right.park(); watch()
        fallStep()
        shortenStep(ways.first().first, ways.first().second)
        recoilStep(ways.first().first)
        windMenuStep()
        endStep(24, carry(170f) { run.result != null })
    }

    /** 27: nobody ties a rope to flag 3, so the light runs out (rule 14): the gentle end, reached flags kept. */
    private suspend fun nightfall() {
        dryStep()
        askStep("restart", 0f); askStep("quit", -212f)
        right.park(); watch()
        val over = await(tun.daylight + 15f) { run.result != null }
        if (over && run.result?.dusk != true) stuck(27, "the light ran out: the run ended another way")
        else endStep(27, over)
    }

    /** 28: a pinch at nothing, looking at nothing, clicks dry and does nothing else (rule 2). */
    private suspend fun dryStep() {
        step(28, "a pinch in the empty air clicked dry", 1f, { find<Event.DryClick>(0) { true } != null && count<Event.Grabbed>(0) == 0 }, { "" }) {
            val up = local(0f, 0.8f, -0.8f); val spot = freeSpot(1); look = { up }
            right.want = 0f; right.send { spot }; arrive(right); looked(); shut(right); loosen(right)
        }
    }

    /** 29 and 30: the bar's Restart and Quit ask first, and "Keep playing" goes on with the same run. [x]: the button's place on the bar, dp. */
    private suspend fun askStep(which: String, x: Float) {
        val n = if (which == "restart") 29 else 30; val what = "$which asked first, then kept playing"; val old = run
        val said = overlay(which, x, "menu/$which/Keep playing", -23f, 2f)
        if (said != null && said.startsWith("same") && run === old) pass(n, "$what; $said") else stuck(n, "$what: ${said ?: "it did not open"}")
    }

    /** 31: the bar's Restart, answered with Restart. The kit builds a new scene, whose own Autoplay goes on in [quitStep]. */
    private suspend fun restartStep() {
        leaving = true
        if (!leave("restart", 0f, "menu/restart/Restart")) { leaving = false; stuck(31, "the bar's Restart, answered with Restart") }
    }

    /** 31's proof and 32: a new run at the camp without the title; then the bar's Quit, answered with Quit. The app ending is Android's to log. */
    private suspend fun quitStep() {
        leaving = false
        val what = "the bar's Restart, answered with Restart: a new run at the camp without the title"
        if (now != null && await(12f) { run.phase == Phase.Camp || run.phase == Phase.First } && titles == 0) pass(31, what) else stuck(31, "$what: titles seen $titles")
        pause(2f)
        if (leave("quit", -212f, "menu/quit/Quit")) pass(32, "the bar's Quit, answered with Quit") else stuck(32, "the bar's Quit, answered with Quit")
    }

    /** Presses [open] on the bar, then the answer [yes]; true when both buttons were there. This script ends with it. */
    private suspend fun leave(open: String, x: Float, yes: String): Boolean {
        val pump = pump()
        try {
            val dp = ctx.mPerDp
            press(left, open, Boards.on(ctx, Boards.bar(ctx), x * dp, 0f))
            if (!await(4f) { Kit.paused }) return false
            pause(1.5f)
            val there = press(left, yes, Boards.on(ctx, Boards.menu(ctx), 0f, -115f * MENU_SCALE * dp))
            if (there) done = true
            return there
        } finally { pump.cancel() }
    }

    /** 25: a rope let go of where it began springs back to the coil (rule 3); its sound is heard nowhere else in the script. */
    private suspend fun recoilStep(from: Anchor) {
        val what = "a rope let go of at its start sprang back"
        for (go in 0..1) {
            if (!carry(40f) { run.gust.stage == GustStage.None && !dangling() }) { stuck(25, "$what: never calm"); if (run.result != null) return; continue }
            val m = mark(); val had = run.meter; val ropes = run.ropes.size
            if (take(right, from, true)) { pause(0.4f); letGo(right) }
            if (await(1f) { find<Event.Recoiled>(m) { true } != null } && run.ropes.size == ropes && abs(run.meter - had) < 0.001f) {
                pass(25, "$what: meter %.3f, was %.3f".format(run.meter, had)); right.park(); return
            }
            stuck(25, "$what: ${state()}")
        }
    }

    /** 26: the menu opened while the wind blows or rises. The kit pauses every sound with it; the gust waits. */
    private suspend fun windMenuStep() {
        val what = "menu opened in the wind, the gust waited"
        for (go in 0..1) {
            if (!nextWarning(20f)) { stuck(26, "$what: no warning came"); continue }
            val said = menu(2f)
            // menu() returns before the run's next step: the gust is as it was when the menu opened.
            val g = run.gust
            if (said != null && said.startsWith("same") && g.stage != GustStage.None) { pass(26, "$what: ${g.stage}, %.2f s in; $said".format(g.clock)); return }
            stuck(26, "$what: ${g.stage}, ${said ?: "it did not open"}")
        }
    }

    /** 22: nobody holds, nobody lifts (AC8, second run). */
    private suspend fun fallStep() {
        val what = "a gust not held, a climber left dangling fell and walked out of the tent"
        for (go in 0..1) {
            val m = mark()
            if (!await(50f) { find<Event.Slipped>(m) { true } != null }) { stuck(22, "$what: nobody slipped"); continue }
            val slip = find<Event.Slipped>(m) { true }!!; val id = (slip.e as Event.Slipped).climber
            look = { run.climbers[id].at }
            if (!await(tun.dangleFirst + 3f) { find<Event.Fell>(m) { it.climber == id } != null }) { stuck(22, "$what: climber $id did not fall"); continue }
            val fell = find<Event.Fell>(m) { it.climber == id }!!
            val camp = run.anchors.first { it.kind == AnchorKind.Camp }
            var tent = false
            val out = await(tun.respawn + 6f) {
                val s = run.climbers[id].state
                if (s == ClimberState.Tent) tent = true
                tent && s != ClimberState.Tent && s != ClimberState.Fall && run.climbers[id].at.to(camp.at) < 0.25f
            }
            if (out) { pass(22, "$what: climber $id, fell %.1f s after the slip, out %.1f s after the fall".format(fell.time - slip.time, run.time - fell.time)); return }
            stuck(22, "$what: climber $id fell and did not come out, in the tent=$tent")
        }
    }

    /** 23: the long rope from [a] to [b] comes back between gusts and goes up again as two short ones by a peg. */
    private suspend fun shortenStep(a: Anchor, b: Anchor) {
        val what = "an empty rope to flag 3 taken back and strung shorter by a peg"
        var peg: Anchor? = null; var kind: Tie? = null
        val long = joined(a, b)?.length ?: 0f
        for (go in 0..1) {
            val calm = {
                val warn = seen.lastOrNull { it.e is Event.GustWarn }?.time ?: 0f
                val r = joined(a, b)
                run.gust.stage == GustStage.None && (r == null || riders(r.id) == 0) && (run.time - warn < tun.gustGap - 3f || windy().isEmpty())
            }
            if (!carry(90f, calm)) { stuck(23, "$what: the rope was never empty in a calm"); if (run.result != null) return; continue }
            joined(a, b)?.let { takeBack(it.id, true) }
            if (joined(a, b) == null) {
                if (peg == null) { val made = placePeg(a, (a.at + b.at) * 0.5f, b); peg = made?.first; kind = made?.second }
                peg?.let { if (joined(it, b) == null) tieFar(it, b) }
            }
            val p = peg; val r1 = p?.let { joined(a, it) }; val r2 = p?.let { joined(it, b) }
            if (r1 != null && r2 != null && r1.climbable && r2.climbable && max(r1.length, r2.length) < long) {
                pass(23, "$what: %.2f m is now %.2f and %.2f by a $kind, e %.2f and %.2f, meter %.3f".format(long, r1.length, r2.length, r1.exposure, r2.exposure, run.meter))
                return
            }
            stuck(23, "$what: peg ${p?.id}")
        }
        // Whatever failed, leave the party a way on.
        if (joined(a, b) == null && peg?.let { joined(a, it) != null && joined(it, b) != null } != true) tieFar(a, b)
    }

    /** Pulls a rope from [from] by hand to [at], in the air or on a surface there, looking where no ghost rope lights. */
    private suspend fun placePeg(from: Anchor, at: P3, not: Anchor): Pair<Anchor, Tie>? {
        val m = mark()
        if (!take(right, from, false)) return null
        right.send { at }
        for (aside in asides(at, from.id)) {
            look = { aside }
            arrive(right); looked(); pause(tun.ghostDwell + 0.15f)
            val p = run.pull ?: break
            if (p.ghost == null && (p.tie == Tie.Peg || p.tie == Tie.Catch)) break
        }
        if (run.pull?.ghost != null) note("a ghost rope would not clear: ${state()}")
        letGo(right)
        await(0.5f) { find<Event.Tied>(m) { true } != null }
        val tied = find<Event.Tied>(m) { true }?.e as? Event.Tied ?: return null
        val r = rope(tied.rope) ?: return null
        val end = if (r.a.id == from.id) r.b else r.a
        return if (end.id == not.id || tied.tie == Tie.Anchor) null else end to tied.tie
    }

    /**
     * Points to look at while the fingers are at [p]: near enough to them that the wall behind lights no ghost rope, and
     * as far as may be from every anchor but [but] (rule 3, ghost rope).
     */
    private fun asides(p: P3, but: Int): List<P3> {
        val e = eye(); val d = (p - e).unit(); val r = d.cross(P3.UP).unit(); val u = r.cross(d)
        val off = Math.toRadians(tun.gazeWide - 1.0).toFloat()
        return (0 until 12).map { i -> val a = i * Math.PI.toFloat() / 6f; (d + (r * cos(a) + u * sin(a)) * off).unit() }
            .sortedByDescending { v -> run.anchors.filter { it.id != but }.minOfOrNull { angle(v, (it.at - e).unit()) } ?: 90f }
            .take(5).map { e + it }
    }

    /** The kit calls no scene under the menu: this turns the script's frames until it closes. */
    private fun pump(): Job = ctx.scope.launch {
        var last = System.nanoTime()
        while (true) {
            delay(11)
            val t = System.nanoTime(); val dt = ((t - last) / 1e9f).coerceAtMost(0.1f); last = t
            if (Kit.paused && !done) { tick(dt); show(dt) }
        }
    }

    private companion object {
        const val SOAK = 20
        /** Restart was pressed on the bar: the next scene's script goes on from there. */
        var leaving = false
        /** Seconds to close or open the fingers; seconds of travel per metre; how fast the eyes turn. */
        const val PINCH = 0.2f; const val PACE = 1.5f; const val GLANCE = 0.07f
        /** From the shoulder to the pinch point with a little lean, metres. */
        const val REACH = 0.80f
        val HANGING = listOf(ClimberState.Dangle, ClimberState.Held, ClimberState.Fall)
    }
}
