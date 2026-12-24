package com.jamesashley.expedition.film

import com.jamesashley.expedition.sim.*
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/** How somebody plays. [think]: seconds before each thing they do. [off]: how far beside the mark the hand goes, metres. [drop]: how often a rope is let go in the air. [fooled]: tries the ropes that are too steep first. */
internal enum class Skill(val think: Float, val off: Float, val drop: Float, val fooled: Boolean) { careful(1.0f, 0.008f, 0f, false), average(1.8f, 0.022f, 0.08f, true), clumsy(3.0f, 0.045f, 0.25f, true) }

/** What the film's player does, frame by frame, with nothing but the commands a real hand has. [red]: hops that look right and are too steep. */
internal class Bot(val run: Run, private val hands: Hands, private val step: (Float) -> Unit, private val foot: P3, private val gaze: Boolean, private val skill: Skill, seed: Int, private val red: List<Pair<String, String>>, private val each: (Bot) -> Unit) {
    private val rnd = Random(seed); private val home = foot + P3(0f, 0.45f, 0.75f)
    var eye = home; var look = P3(0f, -0.2f, -1f).unit(); private var aim = foot + P3(0f, 0.3f, 0f)
    private val rest = Array(2) { home + P3(if (it == 0) -0.20f else 0.20f, -0.40f, -0.20f) }
    val at = arrayOf(rest[0], rest[1]); val closed = BooleanArray(2)
    val said = ArrayList<Pair<Float, String>>(); private val fresh = ArrayList<Event>()
    /** Seconds since the camp appeared when something last happened, and when the hands last did something. */
    var busy = 0f; private set
    var stopped: String? = null; private set
    /** Where the eyes are, for the film's mark. */
    val mark get() = aim
    private val dt = 1f / 60

    private fun note(s: String) { said.add(run.time to s) }
    private fun off() = P3(rnd.nextFloat() - .5f, rnd.nextFloat() - .5f, rnd.nextFloat() - .5f) * (2 * skill.off)
    private fun frame() {
        val t = run.time; eye = home + P3(0.018f * sin(t * 0.43f) + 0.008f * sin(t * 1.1f), 0.008f * sin(t * 0.61f + 1f), 0.012f * sin(t * 0.37f + 2f))
        val want = (aim - eye).unit(); look = (look + (want - look) * minOf(1f, dt / 0.06f)).unit()
        for (h in 0..1) hands.move(h, at[h], eye, look)
        step(dt); fresh.clear(); run.drain(fresh); for (e in fresh) said(e); each(this)
    }
    private fun wait(s: Float) { var t = 0f; while (t < s) { frame(); t += dt; if (run.result != null) return } }
    private fun go(h: Int, to: P3, pace: Float = 0.55f, bow: Float = 0f) {
        val from = at[h]; val n = max(6, (max(0.22f, from.to(to) / pace) / dt).toInt())
        for (i in 1..n) { val k = i / n.toFloat(); val e = k * k * k * (k * (k * 6 - 15) + 10); at[h] = from + (to - from) * e + P3(0f, bow * 4 * e * (1 - e), 0.5f * bow * 4 * e * (1 - e)); frame() }
    }
    private fun named(e: Anchor) = e.key.ifEmpty { e.kind.name.lowercase() }
    private fun who(i: Int) = arrayOf("Ada", "Bram", "Cora", "Dot", "Evan", "Fitz", "Hob")[i]
    private fun said(e: Event) {
        when (e) {
            is Event.Grabbed -> {}
            is Event.DryClick -> note("pinched at nothing"); is Event.Tied -> note("rope tied: ${run.ropes.firstOrNull { it.id == e.rope }?.let { named(it.a) + " to " + named(it.b) } ?: "?"}${if (e.steep) ", TOO STEEP" else ""}")
            is Event.Recoiled -> note("rope sprang back"); is Event.TooSteep -> note("${who(e.climber)} tugs: too steep"); is Event.TakenBack -> note("rope taken back")
            is Event.SteppedOn -> if (run.climbers.count { it.rope >= 0 } <= 1) note("${who(e.climber)} steps out") else return
            is Event.FlagShown -> note("flag ${e.flag} appears"); is Event.FlagPlanted -> note("FLAG ${e.flag} PLANTED by ${who(e.climber)}"); is Event.GustWarn -> note("wind is coming"); is Event.GustBlow -> note("wind blows"); is Event.GustEnd -> note("wind is over")
            is Event.Slipped -> note("${who(e.climber)} slips"); is Event.Rescued -> note("${who(e.climber)} rescued"); is Event.Fell -> note("${who(e.climber)} falls"); is Event.Waved -> note("${who(e.climber)} waves"); is Event.DuskWarn -> note("dusk is near")
            is Event.Done -> note("DONE: flag ${e.result.flag}, ${e.result.count} there, ${"%.0f".format(e.result.seconds)} s"); is Event.Zipped -> note("${who(e.climber)} zips down${if (e.last) ", the last" else ""}"); is Event.Caught -> note("${who(e.climber)} caught")
            is Event.SteppedOnPalm -> note("${who(e.climber)} steps on the palm"); is Event.SteppedOffPalm -> note("${who(e.climber)} steps off the palm"); is Event.Ice -> note(arrayOf("ice groans", "ice cracks", "ice falls")[e.stage.coerceIn(0, 2)])
            is Event.Hauled -> note(if (e.up) "basket up a notch" else "basket slips"); is Event.Wasted -> note("wrong rope pulses: no way on with it"); is Event.Found -> note("found: ${e.what}")
        }
    }
    private fun anchor(key: String) = run.anchors.firstOrNull { it.key == key }
    private fun joined(a: String, b: String) = run.ropes.any { it.a.key == a && it.b.key == b || it.a.key == b && it.b.key == a }

    /** One rope from [a] to [b]; [air]: let go on the way. */
    private fun tie(a: Anchor, b: Anchor, air: Boolean): Boolean {
        val was = run.ropes.size; val h = if ((a.at.x + b.at.x) / 2 < foot.x - 0.12f) 0 else 1
        aim = a.at; wait(0.3f); val to = if (air) a.at + (b.at - a.at) * 0.55f + P3(0f, 0.03f, 0.10f) else b.at + off()
        if (gaze) { closed[h] = true; hands.grab(h, at[h], eye, look); wait(0.25f); aim = to; wait(0.75f) }
        else {
            go(h, a.at + P3(0f, 0.012f, 0.012f) + off() * 0.6f); wait(0.1f); closed[h] = true
            if (hands.grab(h, at[h], eye, look) != Grab.Pull) { wait(0.3f); hands.release(h); closed[h] = false; busy = run.time; return false }
            aim = b.at; go(h, to, bow = 0.03f); wait(0.25f)
        }
        closed[h] = false; hands.release(h); frame(); busy = run.time; wait(0.2f); if (!gaze) go(h, rest[h], 0.8f); return run.ropes.size > was
    }
    /** Nothing to string: look on, steady a rope in the wind, pull up who hangs. */
    private fun watch() {
        val c = run.climbers.firstOrNull { it.state == ClimberState.Dangle }
        if (c != null && skill != Skill.clumsy) {
            aim = c.at; wait(0.35f); val h = 1; if (!gaze) go(h, c.at); closed[h] = true
            if (hands.grab(h, at[h], eye, look) == Grab.Lift) go(h, at[h] + P3(0f, 0.05f, 0f)); hands.release(h); closed[h] = false; busy = run.time; if (!gaze) go(h, rest[h]); return
        }
        val g = run.gust.stage; val r = run.ropes.firstOrNull { q -> !q.held && q.exposure > 0.05f && run.climbers.any { it.rope == q.id } }
        if (g != GustStage.None && r != null && skill == Skill.careful) {
            aim = r.at(.5f); wait(0.25f); if (!gaze) go(1, r.at(.5f)); closed[1] = true; hands.grab(1, at[1], eye, look); var t = 0f; while (run.gust.stage != GustStage.None && t < 8f) { frame(); t += dt }; hands.release(1); closed[1] = false; busy = run.time; if (!gaze) go(1, rest[1]); return
        }
        val f = run.climbers.firstOrNull { it.front } ?: run.climbers[0]; aim = f.at + P3(0f, 0.02f, 0f); wait(0.1f)
    }

    fun play(most: Float) {
        val level = run.level!!; aim = level.camp.at; while (run.phase == Phase.Camp && run.time < 8f) frame()
        var leg = -1; val tried = HashSet<Pair<String, String>>(); var failed = 0; var unhelped = 0; var thought = false; val again = HashMap<Pair<String, String>, Int>()
        while (run.result == null) {
            if (run.time > most) { stopped = "not done after ${most.toInt()} s"; break }
            if (run.time - max(said.lastOrNull()?.first ?: 0f, busy) > 45f) { stopped = "nothing has happened for 45 s on leg ${run.leg + 1}"; break }
            if (run.leg != leg) { leg = run.leg; failed = 0; thought = false; anchor(level.legs[leg].goal)?.let { aim = it.at } }
            val from = if (leg == 0) level.camp.key else level.legs[leg - 1].goal; val way = listOf(from) + level.legs[leg].way
            val hop = way.zipWithNext().firstOrNull { (a, b) -> !joined(a, b) }
            val steep = run.ropes.any { !it.fixed && (!it.climbable && !it.zip || it.wasted > 0f) }
            if (hop == null || steep || run.gust.stage != GustStage.None || run.climbers.any { it.state == ClimberState.Dangle }) { watch(); continue }
            if (!thought) { wait(skill.think); thought = true; continue }
            val lure = if (skill.fooled) red.firstOrNull { it !in tried && it.first in way && it.second in way && !joined(it.first, it.second) && way.indexOf(it.second) > way.indexOf(it.first) + 1 && it.first == hop.first } else null
            val go = lure ?: hop; val a = anchor(go.first); val b = anchor(go.second); if (a == null || b == null) { stopped = "no ledge ${go.first} or ${go.second}"; break }
            if (lure != null) tried += lure
            // The same rope a third time, or two tries that sprang back: a person stops, looks, and does what the ghost hand shows.
            if (lure == null && ((again[hop] ?: 0) >= 2 || failed >= 2)) {
                again.remove(hop); failed = 0; val from0 = run.time; note("player is stuck and waits for a hint; the party is at ${run.climbers.groupBy { c -> run.anchors.minByOrNull { it.at.to(c.at) }!!.let(::named) }.entries.joinToString { "${it.key} ${it.value.size}" }}")
                while (run.time - from0 < 14f && run.cue?.let { it.kind == CueKind.GhostHand && it.to != null } != true) { frame(); if (run.result != null) return }
                val q = run.cue?.takeIf { it.kind == CueKind.GhostHand && it.to != null }; if (q == null) { note("NO HINT in 14 s (cue: ${run.cue?.kind})"); if (++unhelped >= 3) { stopped = "stuck, and no hint three times"; break }; continue }
                val x = run.anchors.minByOrNull { it.at.to(q.at) }!!; val y = run.anchors.minByOrNull { it.at.to(q.to!!) }!!
                note("the ghost hand shows ${named(x)} to ${named(y)}, after %.0f s".format(run.time - from0)); if (!tie(x, y, false)) { note("the hint did not work"); if (++unhelped >= 3) { stopped = "stuck, and the hint failed three times"; break } }; thought = false; continue
            }
            val air = rnd.nextFloat() < skill.drop
            if (!tie(a, b, air) && !air && lure == null) { if (++failed >= 4) { stopped = "could not string ${go.first} to ${go.second} in 4 tries (${"%.2f".format(run.meter)} m left of ${"%.2f".format(run.coil)})"; break } } else if (!air) { failed = 0; if (lure == null) again[hop] = (again[hop] ?: 0) + 1 }
            thought = false; wait(0.15f)
        }
        val end = run.time; var t = 0f; while (t < 4f) { frame(); t += dt }; stopped?.let { said.add(end to "STOPPED: $it") }
    }
}
