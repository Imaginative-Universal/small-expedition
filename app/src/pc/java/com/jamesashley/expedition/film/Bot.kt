package com.jamesashley.expedition.film

import com.jamesashley.expedition.levels.Page
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.sim.Target
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/** How somebody plays. [think]: seconds before each thing they do. [off]: how far beside the mark the hand goes, metres. [drop]: how often a rope is let go in the air. [fooled]: tries the ropes that are too steep first. [miss]: how often a flier is missed. */
internal enum class Skill(val think: Float, val off: Float, val drop: Float, val fooled: Boolean, val miss: Float) { careful(1.0f, 0.008f, 0f, false, 0f), average(1.8f, 0.022f, 0.08f, true, 0.3f), clumsy(3.0f, 0.045f, 0.25f, true, 0.7f) }

/** What the film's player does, frame by frame, with nothing but the commands a real hand has and what [Run] shows. */
internal open class Bot(val run: Run, protected val hands: Hands, private val step: (Float) -> Unit, protected val foot: P3, protected val gaze: Boolean, private val skill: Skill, seed: Int, private val page: Page, private val each: (Bot) -> Unit) {
    protected val level = run.level!!; protected val tu = Tuning()
    protected val rnd = Random(seed); private val home = foot + P3(0f, 0.45f, 0.75f)
    var eye = home; var look = P3(0f, -0.2f, -1f).unit(); protected var aim = foot + P3(0f, 0.3f, 0f)
    protected val rest = Array(2) { home + P3(if (it == 0) -0.20f else 0.20f, -0.40f, -0.20f) }
    val at = arrayOf(rest[0], rest[1]); val closed = BooleanArray(2)
    /** The open palm of a hand, or null. */
    val palm = arrayOfNulls<P3>(2)
    val said = ArrayList<Pair<Float, String>>(); val fresh = ArrayList<Event>()
    /** When the hands last did something, and the longest they had nothing to do, with when that began. */
    var busy = 0f; private set
    /** When somebody last got a centimetre further. */
    protected var moved = 0f; private val was = Array(7) { P3.ZERO }
    var idle = 0f; private set
    var idleAt = 0f; private set
    /** Ropes let go at a ledge that did not hold, by the two ledges. */
    val refused = LinkedHashMap<String, Int>()
    var stopped: String? = null; protected set
    /** When each leg began. */
    val legs = ArrayList<Float>()
    /** On this leg (0 is the first) the first rope goes to a peg on the way, such that what is left is too short for the page's way. -1: never. */
    var strayLeg = -1
    /** Whether that peg could be made: null while it was not tried. */
    var pegged: Boolean? = null; private set
    /** Ghost hands that ask for more rope than there is, "x to y": how much it needs and how much is left. */
    val greedy = LinkedHashMap<String, Pair<Float, Float>>(); private var greedyFor = 0f
    /** The ghost hand shows a rope: from one anchor to another. It also shows the pull at the basket's handle, which is none. */
    protected fun ropeHint(c: Cue) = c.kind == CueKind.GhostHand && !c.flat && c.to != null && run.anchors.any { it.at.to(c.at) < 0.01f } && run.anchors.any { it.at.to(c.to!!) < 0.01f }
    private fun hint() {
        val c = run.cue; val to = c?.to; if (c == null || to == null || !ropeHint(c) || run.pull != null || run.phase != Phase.Climb) { greedyFor = 0f; return }
        val x = run.anchors.minByOrNull { it.at.to(c.at) }!!; val y = run.anchors.minByOrNull { it.at.to(to) }!!; val need = Hang.length(x.at, y.at, tu)
        if (need <= run.meter + 0.002f) { greedyFor = 0f; return }
        // Half a second, so that a hint about to change does not count.
        greedyFor += dt; val k = "leg ${run.leg + 1}, ${name(x)} to ${name(y)}"; if (greedyFor > 0.5f && k !in greedy) { greedy[k] = need to run.meter; note("HINT ASKS FOR TOO MUCH: ${name(x)} to ${name(y)} needs %.2f m, %.2f m left".format(need, run.meter)) }
    }
    /** Where the eyes are, for the film's mark. */
    val mark get() = aim
    val dt = 1f / 60
    /** By gaze: the most seconds they look on until what they mean is what lights, before they pinch or let go. 0: they do not look at that. */
    var patient = 0f
    private fun lights(ok: () -> Boolean) { if (gaze && patient > 0f) until(patient, ok) }
    private fun lit(t: Target, id: Int = -1) = run.hover.let { it != null && it.target == t && (id < 0 || it.id == id) }

    protected fun note(s: String) { said.add(run.time to s) }
    protected fun off() = P3(rnd.nextFloat() - .5f, rnd.nextFloat() - .5f, rnd.nextFloat() - .5f) * (2 * skill.off)
    protected open fun saw() {}
    protected fun frame() {
        val t = run.time; eye = home + P3(0.018f * sin(t * 0.43f) + 0.008f * sin(t * 1.1f), 0.008f * sin(t * 0.61f + 1f), 0.012f * sin(t * 0.37f + 2f))
        val want = (aim - eye).unit(); look = (look + (want - look) * minOf(1f, dt / 0.06f)).unit()
        for (h in 0..1) { hands.move(h, at[h], eye, look); hands.palm(h, palm[h], P3.UP, if (palm[h] != null) 0.9f else 0f) }
        step(dt); fresh.clear(); run.drain(fresh); for (e in fresh) said(e)
        for ((i, c) in run.climbers.withIndex()) if (i < 7 && (c.at - was[i]).len() > 0.01f) { was[i] = c.at; moved = run.time }
        hint(); while (run.phase == Phase.Climb && legs.size <= run.leg) legs += run.time; saw()
        if (closed[0] || closed[1] || palm[0] != null || palm[1] != null) busy = run.time
        if (run.phase == Phase.Climb && run.time - busy > idle) { idle = run.time - busy; idleAt = busy }
        each(this)
    }
    protected fun wait(s: Float) { var t = 0f; while (t < s) { frame(); t += dt; if (run.result != null) return } }
    protected fun until(most: Float, done: () -> Boolean): Boolean { var t = 0f; while (!done()) { if (t > most || run.result != null) return done(); frame(); t += dt }; return true }
    protected fun go(h: Int, to: P3, pace: Float = 0.55f, bow: Float = 0f) {
        val from = at[h]; val n = max(6, (max(0.22f, from.to(to) / pace) / dt).toInt())
        for (i in 1..n) { val k = i / n.toFloat(); val e = k * k * k * (k * (k * 6 - 15) + 10); at[h] = from + (to - from) * e + P3(0f, bow * 4 * e * (1 - e), 0.5f * bow * 4 * e * (1 - e)); if (palm[h] != null) palm[h] = at[h]; frame() }
    }
    protected fun pinch(h: Int): Grab { closed[h] = true; busy = run.time; return hands.grab(h, at[h], eye, look) }
    protected fun open(h: Int) { hands.release(h); closed[h] = false; busy = run.time }
    protected fun name(a: Anchor) = a.key.ifEmpty { a.kind.name.lowercase() }
    protected fun who(i: Int) = Judge.WHO[i]
    private fun said(e: Event) {
        when (e) {
            is Event.Grabbed -> {}
            is Event.DryClick -> note("pinched at nothing"); is Event.Tied -> note("rope tied: ${run.ropes.firstOrNull { it.id == e.rope }?.let { name(it.a) + " to " + name(it.b) } ?: "?"}${if (e.steep) ", TOO STEEP" else ""}")
            is Event.Recoiled -> note("rope sprang back"); is Event.TooSteep -> note("${who(e.climber)} tugs: too steep"); is Event.TakenBack -> note("rope taken back")
            is Event.SteppedOn -> if (run.climbers.count { it.rope >= 0 } <= 1) note("${who(e.climber)} steps out")
            is Event.FlagShown -> note("flag ${e.flag} appears"); is Event.FlagPlanted -> note("FLAG ${e.flag} PLANTED by ${who(e.climber)}"); is Event.GustWarn -> note("wind is coming"); is Event.GustBlow -> note("wind blows"); is Event.GustEnd -> note("wind is over")
            is Event.Slipped -> note("${who(e.climber)} slips"); is Event.Rescued -> note("${who(e.climber)} rescued"); is Event.Fell -> note("${who(e.climber)} falls"); is Event.Waved -> note("${who(e.climber)} waves"); is Event.DuskWarn -> note("dusk is near")
            is Event.Done -> note("DONE: flag ${e.result.flag}, ${e.result.count} there, ${"%.0f".format(e.result.seconds)} s"); is Event.Zipped -> note("${who(e.climber)} zips down${if (e.last) ", the last" else ""}"); is Event.Caught -> note("${who(e.climber)} caught")
            is Event.SteppedOnPalm -> note("${who(e.climber)} steps on the palm"); is Event.SteppedOffPalm -> note("${who(e.climber)} steps off the palm"); is Event.Ice -> note(arrayOf("ice groans", "ice cracks", "ice falls")[e.stage.coerceIn(0, 2)])
            is Event.Hauled -> note(if (e.up) "basket up a notch" else "basket slips"); is Event.HobFound -> note("Hob is found: all stands still"); is Event.Wasted -> note("wrong rope pulses: no way on with it"); is Event.Found -> note("found: ${e.what}")
        }
    }

    // ---- what is where ----

    protected fun anchor(key: String) = run.anchors.firstOrNull { it.key == key }
    protected fun by(c: Climber) = run.anchors.minByOrNull { it.at.to(c.at) }!!
    private fun stands(c: Climber) = c.state == ClimberState.Wait || c.state == ClimberState.Cheer || c.state == ClimberState.Tug
    protected fun standing(a: Anchor) = run.climbers.count { it.rope < 0 && stands(it) && by(it) === a }
    private fun joined(a: String, b: String) = run.ropes.any { it.a.key == a && it.b.key == b || it.a.key == b && it.b.key == a }
    /** All ledges of the page's way up to the end of this leg, camp first; where the leg starts in it; and how far each climber is. */
    private val path get() = listOf(level.camp.key) + level.legs.take(run.leg + 1).flatMap { it.way }
    private val start get() = path.size - 1 - level.legs[run.leg].way.size
    private fun reached(c: Climber, path: List<String>): Int {
        val r = if (c.rope >= 0) run.ropes.firstOrNull { it.id == c.rope } else null
        return if (r != null) minOf(path.lastIndexOf(r.a.key), path.lastIndexOf(r.b.key)) else path.lastIndexOf(by(c).key)
    }

    // ---- ropes ----

    /** One rope from [a] to [b]; [air]: let go on the way. */
    private fun tie(a: Anchor, b: Anchor, air: Boolean): Boolean {
        val was = run.ropes.map { it.id }.toSet(); val h = if ((a.at.x + b.at.x) / 2 < foot.x - 0.12f) 0 else 1
        aim = a.at; wait(0.3f); val to = if (air) a.at + (b.at - a.at) * 0.55f + P3(0f, 0.03f, 0.10f) else b.at + off()
        if (gaze) { lights { lit(Target.Anchor, a.id) }; pinch(h); wait(0.25f); aim = to; wait(0.75f); if (!air) lights { run.pull.let { it == null || it.target === b } } }
        else {
            go(h, a.at + P3(0f, 0.012f, 0.012f) + off() * 0.6f); wait(0.1f)
            val got = pinch(h); if (got != Grab.Pull) { note("at ${name(a)} the pinch takes ${got.name.lowercase()}, not a rope${run.basket?.let { b -> ", basket handle %.0f mm away".format(b.handle.to(at[h]) * 1000) } ?: ""}${run.ropes.firstOrNull { it.held }?.let { ", holds rope " + name(it.a) + " to " + name(it.b) } ?: ""}, %.0f mm from the anchor".format(at[h].to(a.at) * 1000)); wait(0.3f); open(h); return false }
            aim = b.at; go(h, to, bow = 0.03f); wait(0.25f)
        }
        val p = run.pull; val end = p?.let { "${it.tie.name.lowercase()}${it.target?.let { t -> " " + name(t) } ?: ""}${if (it.taut) ", taut" else ""}, %.0f mm from ${name(b)}".format(it.end.to(b.at) * 1000) } ?: "nothing in the hand"
        open(h); frame(); wait(0.2f); if (!gaze) go(h, rest[h], 0.8f)
        val ok = run.ropes.any { it.id !in was }; if (!ok && !air) note("no rope ${name(a)} to ${name(b)}: letting go meant $end"); if (!ok && !air) refused.merge("${name(a)}-${name(b)}", 1, Int::plus); return ok
    }
    /** A rope from [a] that ends at a peg short of [b], with too little left for the way itself. */
    private fun stray(a: Anchor, b: Anchor): Boolean {
        val h = if ((a.at.x + b.at.x) / 2 < foot.x - 0.12f) 0 else 1; val way = Hang.length(a.at, b.at, tu); val side = (b.at - a.at).cross(P3.UP).unit(); val coil = run.meter
        aim = a.at; wait(0.35f); if (!gaze) go(h, a.at + P3(0f, 0.012f, 0.012f)); if (pinch(h) != Grab.Pull) { open(h); note("no stray peg: the rope was not taken"); return false }
        for (f in listOf(0.55f, 0.7f, 0.4f, 0.85f)) for (up in listOf(0f, -0.04f, 0.04f, -0.08f)) for (s in listOf(0f, 0.05f, -0.05f)) {
            val q = a.at + (b.at - a.at) * f + P3(0f, up, 0.02f) + side * s; aim = q; if (gaze) wait(0.75f) else { go(h, q, 1.2f); wait(0.5f) }
            val p = run.pull ?: return false; val l = p.ledge?.at ?: continue
            if (p.tie != Tie.Peg || !Hang.climbable(a.at, l, tu) || coil - Hang.length(a.at, l, tu) - tu.pegCost >= way) continue
            val was = run.ropes.map { it.id }.toSet(); open(h); frame(); wait(0.2f); if (!gaze) go(h, rest[h], 0.8f)
            val ok = run.ropes.any { it.id !in was }; note(if (ok) "STRAY PEG made on purpose, %.2f m left, the way needs %.2f m".format(run.meter, way) else "no stray peg: it did not hold"); return ok
        }
        aim = a.at; if (gaze) wait(0.6f) else go(h, a.at); open(h); frame(); if (!gaze) go(h, rest[h]); note("no stray peg: no place for one that leaves too little"); return false
    }
    /** Pinches [q] in its middle, pulls it away and opens: it comes off. */
    private fun take(q: Rope) {
        note("player takes a rope back: ${name(q.a)} to ${name(q.b)}"); 
        // An anchor in line with the middle of the rope wins the pinch: then another part of the rope.
        for (t in listOf(.5f, .3f, .7f)) {
            aim = q.at(t); wait(0.35f); lights { lit(Target.Rope, q.id) }; if (!gaze) go(1, q.at(t)); val got = pinch(1); frame(); if (got == Grab.Hold) break
            val p = run.pull; fun off(x: P3): Float { val u = (x - eye).unit(); val v = look.unit(); return Math.toDegrees(kotlin.math.acos((u.x * v.x + u.y * v.y + u.z * v.z).coerceIn(-1f, 1f)).toDouble()).toFloat() }
            note("at the rope ${name(q.a)} to ${name(q.b)} (at $t) the pinch takes ${got.name.lowercase()}" + (p?.let { ": a rope from ${name(it.from)}, by ${if (it.far) "gaze" else "hand"}; that ledge is %.1f degrees off the look, the rope %.1f".format(off(it.from.at), (0..20).minOf { k -> off(q.at(k / 20f)) }) } ?: "")); if (t != .7f) { open(1); frame() }
        }
        go(1, at[1] + P3(0f, 0.09f, 0.14f)); open(1); frame(); if (!gaze) go(1, rest[1]) else at[1] = rest[1]
    }

    // ---- the palm ----

    protected fun beside(a: Anchor) = a.at + P3(eye.x - a.at.x, 0f, eye.z - a.at.z).unit() * 0.085f
    protected fun tap(a: Anchor) { aim = a.at; wait(0.35f); lights { lit(Target.Anchor, a.id) }; pinch(1); wait(0.15f); open(1); frame() }
    /** They step on at [a] and off at [b]. The clumsy do not wait for all of them. */
    private fun carry(a: Anchor, b: Anchor): Boolean {
        val h = if (a.at.x < foot.x - 0.12f) 0 else 1; val on = { run.palm?.aboard ?: 0 }; val pace = if (skill == Skill.clumsy) 0.40f else 0.24f
        note("player holds out ${if (gaze) "the carved hand" else "a palm"}: ${name(a)} to ${name(b)}"); aim = a.at + P3(0f, 0.02f, 0f)
        if (gaze) tap(a) else { at[h] = beside(a) + P3(0f, -0.12f, 0.25f); palm[h] = at[h]; go(h, beside(a) + off() * 0.5f, 0.3f) }
        val most = standing(a); until(if (skill == Skill.clumsy) 2.2f else 9f) { on() > 0 && standing(a) == 0 }; if (on() == 0) until(3f) { on() > 0 }
        val got = on(); if (got == 0) { palm[h] = null; if (!gaze) go(h, rest[h]); note("nobody steps on (${most} wait)"); refused.merge("palm ${name(a)}-${name(b)}", 1, Int::plus); return false }
        aim = b.at; if (gaze) tap(b) else go(h, beside(b) + off() * 0.5f, pace, 0.05f)
        val all = until(9f) { on() == 0 }; if (!all) { note("${on()} still on the palm"); refused.merge("palm off at ${name(b)}", 1, Int::plus) }
        palm[h] = null; frame(); if (!gaze) go(h, rest[h], 0.8f); return all
    }

    /** Home, and the game shows an open palm at the last ledge: they are taken onto it. */
    private fun welcome(): Boolean {
        val c = run.cue; val g = anchor(level.legs[run.leg].goal); if (c == null || !c.flat || g == null || c.to == null || c.to!!.to(g.at) > 0.01f || run.anchors.any { it.at.to(c.at) < 0.01f }) return false
        wait(skill.think); note("player holds out ${if (gaze) "the carved hand" else "a palm"} at ${name(g)}"); aim = g.at
        if (gaze) tap(g) else { val h = if (g.at.x < foot.x - 0.12f) 0 else 1; at[h] = beside(g) + P3(0f, -0.12f, 0.25f); palm[h] = at[h]; go(h, beside(g) + off() * 0.5f, 0.3f) }
        until(12f) { false }; for (h in 0..1) palm[h] = null; return true
    }

    // ---- the basket ----

    /** Down the rope in strokes, one hand and then the other. */
    /** [asked]: the ghost hand shows it, so on any leg. */
    private fun haul(asked: Boolean = false): Boolean {
        val b = run.basket ?: return false; if (!asked && !level.legs[run.leg].basket || b.up >= 1f) return false
        note("player hauls the basket (%.0f%%)".format(b.up * 100)); var h = 1; var n = 0; val up = b.up
        while ((run.basket?.up ?: 1f) < 1f && n++ < 14 && run.result == null) {
            val k = run.basket!!.handle; aim = k; wait(if (n == 1) 0.35f else 0.05f); lights { lit(Target.Basket) }; if (!gaze) go(h, k + off() * 0.4f, 0.9f)
            pinch(h); frame(); go(h, at[h] + P3(0f, -0.26f, 0.03f), if (skill == Skill.clumsy) 0.8f else 0.5f)
            // The other hand takes hold before this one lets go; the clumsy let go first.
            val o = 1 - h; if (skill != Skill.clumsy) { val k2 = run.basket?.handle ?: break; if (!gaze) go(o, k2, 1.2f); pinch(o); frame() }
            open(h); if (gaze) at[h] = rest[h]; if (skill == Skill.clumsy) wait(0.4f); h = o
        }
        for (q in 0..1) if (closed[q]) open(q); if (!gaze) for (q in 0..1) go(q, rest[q], 0.9f)
        val now = run.basket?.up ?: 1f; if (now <= up + 0.01f) { note("the basket does not move"); refused.merge("haul", 1, Int::plus) }; return now > up + 0.01f
    }

    // ---- while they climb ----

    /** Nothing to string: catch who flies, pull up who hangs, steady a rope in the wind, light whoever has stopped in the dark; else look on. */
    private var strayed = 0f
    private val missed = HashSet<Pair<Int, Int>>()
    private fun watch() {
        val f = run.climbers.firstOrNull { it.state == ClimberState.Fly && it.clock > skill.think * 0.4f }
        if (f != null && missed.none { it.first == f.id && it.second == run.leg }) {
            if (rnd.nextFloat() < skill.miss) { missed += f.id to run.leg; note("player misses ${who(f.id)}"); return }
            aim = f.at; wait(0.25f); lights { lit(Target.Climber, f.id) || f.state != ClimberState.Fly }; if (!gaze) go(0, f.at, 0.9f); pinch(0); wait(0.3f); open(0); frame(); if (!gaze) go(0, rest[0]); return
        }
        val c = run.climbers.firstOrNull { it.state == ClimberState.Dangle }
        if (c != null && skill != Skill.clumsy) {
            aim = c.at; wait(0.35f); lights { lit(Target.Climber, c.id) || c.state != ClimberState.Dangle }; if (!gaze) go(1, c.at)
            if (pinch(1) == Grab.Lift) go(1, at[1] + P3(0f, 0.05f, 0f)); open(1); if (!gaze) go(1, rest[1]) else at[1] = rest[1]; return
        }
        val r = run.ropes.firstOrNull { q -> !q.held && q.exposure > 0.05f && run.climbers.any { it.rope == q.id && it.state != ClimberState.Zip } }
        if (run.gust.stage != GustStage.None && r != null && skill == Skill.careful) {
            aim = r.at(.5f); wait(0.25f); lights { lit(Target.Rope, r.id) || run.gust.stage == GustStage.None }; if (!gaze) go(1, r.at(.5f)); pinch(1); until(8f) { run.gust.stage == GustStage.None }; open(1); if (!gaze) go(1, rest[1]); return
        }
        val dark = run.climbers.firstOrNull { it.state == ClimberState.Freeze }
        // The carved hand has taken them up again though nobody asked: whoever sees it sends them back to the ledge.
        val p = run.palm; if (p == null || !p.wooden || p.aboard == 0) strayed = run.time else if (run.time - strayed > skill.think + 3f) {
            val b = run.anchors.minByOrNull { it.at.to(p.at) }!!; note("the carved hand has taken ${p.aboard} along unasked; player sends it back to ${name(b)}"); refused.merge("carved hand took them unasked", 1, Int::plus)
            tap(b); until(6f) { (run.palm?.aboard ?: 0) == 0 }; strayed = run.time; return
        }
        val g = dark ?: run.climbers.firstOrNull { it.front } ?: run.climbers[0]; aim = g.at + P3(0f, 0.02f, 0f); wait(0.1f)
    }

    open fun play(most: Float) {
        aim = level.camp.at; while (run.phase == Phase.Camp && run.time < 8f) frame()
        var leg = -1; val tried = HashSet<Pair<String, String>>(); var failed = 0; var unhelped = 0; var thought = false; val again = HashMap<Pair<String, String>, Int>(); var carries = 0; var hauls = 0
        val zips = Idea.Zip in level.ideas; val palms = Idea.Palm in level.ideas; val ice = Idea.Ice in level.ideas
        var clock = -1f; var still = 0
        while (run.result == null) {
            // The bot must never think for ever without time passing.
            if (run.time == clock) { if (++still > 50) { stopped = "the bot goes round in circles at ${"%.1f".format(run.time)} s"; break } } else { clock = run.time; still = 0 }
            if (run.time > most) { stopped = "not done after ${most.toInt()} s"; break }
            if (run.time - max(said.lastOrNull { !it.second.endsWith(" waves") }?.first ?: 0f, busy) > 40f) { stopped = "nothing has happened for 40 s on leg ${run.leg + 1}"; break }
            if (run.leg != leg) { leg = run.leg; failed = 0; carries = 0; hauls = 0; thought = false; anchor(level.legs[leg].goal)?.let { aim = it.at } }
            // The ghost hand pulls at the basket's handle: whatever way they came, that is what is missing.
            val load = run.basket; if (load != null && load.up < 1f && level.legs[leg].basket && run.cue.let { it?.kind == CueKind.GhostHand && it.at.to(load.handle) < 0.03f }) { haul(); continue }
            val path = path; val s = start; val far = run.climbers.minOf { reached(it, path) }
            val hop = (s until path.size - 1).firstOrNull { i -> i >= far && !joined(path[i], path[i + 1]) }?.let { path[it] to path[it + 1] }
            val steep = run.ropes.any { !it.fixed && (!it.climbable && !it.zip || it.wasted > 0f && !ice) }
            if (steep || run.gust.stage != GustStage.None && run.climbers.any { it.rope >= 0 && it.state != ClimberState.Zip } || run.climbers.any { it.state == ClimberState.Dangle || it.state == ClimberState.Fly }) { watch(); continue }
            // Two tries did not help, and somebody stands in the dark: light comes first.
            if (failed >= 2 && run.climbers.any { it.state == ClimberState.Freeze }) { watch(); continue }
            if (hop == null) {
                if (welcome()) continue
                // The page's way is strung, but not from where they stand: the ghost hand shows the rope from there.
                val shown = run.cue?.takeIf { ropeHint(it) && run.time - max(busy, moved) > 4f }
                if (shown != null) {
                    val x = run.anchors.minByOrNull { it.at.to(shown.at) }!!; val y = run.anchors.minByOrNull { it.at.to(shown.to!!) }!!
                    note("they stand beside the way; the ghost hand shows ${name(x)} to ${name(y)}")
                    if (tie(x, y, false)) unhelped = 0 else { note("the hint did not work"); if (++unhelped >= 3) { stopped = "stuck, and the hint failed three times"; break } }; continue
                }
                // Whoever the palm left behind is fetched; then the basket.
                val cue = run.cue; val lost = cue?.takeIf { palms && it.kind == CueKind.Anchor }?.let { q -> run.anchors.firstOrNull { it.at.to(q.at) < 0.01f } }; val goal = anchor(path.last())
                if (lost != null && goal != null && lost !== goal && standing(lost) > 0 && carries++ < 4) { carry(lost, goal); continue }
                if (hauls < 4 && run.basket != null && level.legs[leg].basket && run.basket!!.up < 1f) { hauls++; haul(); continue }
                watch(); continue
            }
            if (!thought) { wait(skill.think); thought = true; continue }
            val a = anchor(hop.first); val b = anchor(hop.second); if (a == null || b == null) { stopped = "no ledge ${hop.first} or ${hop.second}"; break }
            val zip = zips && a.at.y - b.at.y >= tu.zipFall * Hang.run(a.at, b.at, tu); val long = Hang.length(a.at, b.at, tu)
            if (hop in page.palms || palms && !zip && !Hang.climbable(a.at, b.at, tu)) {
                val coming = run.climbers.any { it.rope >= 0 || it.state == ClimberState.Walk }
                if (standing(a) == 0 || coming && skill != Skill.clumsy) { watch(); continue }
                if (!carry(a, b) && ++carries >= 4) { stopped = "the palm could not carry them from ${hop.first} to ${hop.second} in 4 tries"; break }; thought = false; continue
            }
            if (ice && long > run.meter + 0.002f) {
                // The rope behind them is the one to use again.
                val q = run.ropes.firstOrNull { r -> run.climbers.none { it.rope == r.id } && max(path.lastIndexOf(r.a.key), path.lastIndexOf(r.b.key)).let { it in 0..far } }
                if (failed >= 6) { stopped = "no rope comes back from behind"; break }
                if (q != null) { val n = run.ropes.size; take(q); until(1f) { run.ropes.size < n }; if (run.ropes.size == n) { failed++; refused.merge("take back ${name(q.a)}-${name(q.b)}", 1, Int::plus) }; continue }
                // The rope is short and none lies behind them: they look on for a while, then wait for the hint.
                if (run.time - busy < 6f || run.time - moved < 4f) { watch(); continue }; failed = 2
            }
            if (leg == strayLeg && pegged == null) { pegged = stray(a, b); thought = false; continue }
            val way = path.subList(s, path.size)
            val lure = if (skill.fooled) page.red.firstOrNull { it !in tried && it.first == hop.first && it.second in way && !joined(it.first, it.second) && way.indexOf(it.second) > way.indexOf(it.first) + 1 } else null
            // The same rope a third time, or two tries that sprang back: a person stops, looks, and does what the ghost hand shows.
            if (lure == null && ((again[hop] ?: 0) >= 2 || failed >= 2)) {
                again.remove(hop); failed = 0; val from = run.time; note("player is stuck and waits for a hint; the party is at ${run.climbers.groupBy { name(by(it)) }.entries.joinToString { "${it.key} ${it.value.size}" }}")
                until(14f) { run.climbers.firstOrNull { it.state == ClimberState.Freeze }?.let { aim = it.at }; run.cue?.let { it.kind == CueKind.GhostHand && it.to != null } == true }; if (run.result != null) break
                val q = run.cue?.takeIf { it.kind == CueKind.GhostHand && it.to != null }; if (q == null) { note("NO HINT in 14 s (cue: ${run.cue?.kind})"); if (++unhelped >= 3) { stopped = "stuck, and no hint three times"; break }; continue }
                if (!q.flat && !ropeHint(q)) { note("the ghost hand shows the pull at the basket"); if (haul(true)) unhelped = 0 else { note("the hint did not work"); wait(0.5f); if (++unhelped >= 3) { stopped = "stuck, and the hint failed three times"; break } }; thought = false; continue }
                val x = run.anchors.minByOrNull { it.at.to(q.at) }!!; val y = run.anchors.minByOrNull { it.at.to(q.to!!) }!!
                // A pinch now would catch whoever is still in the air.
                until(6f) { run.climbers.none { it.state == ClimberState.Fly || it.state == ClimberState.Held } }
                note("the ghost hand shows ${name(x)} to ${name(y)}, after %.0f s%s".format(run.time - from, if (q.flat) "" else ": needs %.2f m, %.2f m left".format(Hang.length(x.at, y.at, tu), run.meter)))
                val did = if (q.flat) carry(x, y) else tie(x, y, false)
                // It worked: they look on while the party goes there, and at night light the way.
                if (did && !q.flat) { val was = run.leg; val since = run.time; while (run.time - since < 14f && run.leg == was && run.result == null && standing(y) < run.climbers.size && !(ice && standing(y) > 0 && run.time - moved > 1.5f)) watch() }
                if (!did) { note("the hint did not work"); if (++unhelped >= 3) { stopped = "stuck, and the hint failed three times"; break } } else unhelped = 0; thought = false; continue
            }
            if (lure != null) tried += lure
            val air = rnd.nextFloat() < skill.drop; val to = lure?.let { anchor(it.second) } ?: b
            if (!tie(a, to, air)) { if (!air && lure == null) failed++ } else if (!air) { failed = 0; if (lure == null) again[hop] = (again[hop] ?: 0) + 1 }
            thought = false; wait(0.15f)
        }
        val end = run.time; var t = 0f; while (t < 4f) { frame(); t += dt }; stopped?.let { said.add(end to "STOPPED: $it") }
    }
}
