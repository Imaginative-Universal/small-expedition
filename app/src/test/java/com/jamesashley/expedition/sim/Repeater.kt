package com.jamesashley.expedition.sim

import kotlin.random.Random

/** How the repeater pinches: with the fingers at the thing, with the fingers from afar, or with the system's look-and-pinch. */
internal enum class Pinch { Near, Far, System }
/** What the guide hand shows for a cue: the table of view/Signs.kt (`act`), which these tests cannot compile. Lift: a pinch that goes straight up. */
internal enum class Shows { Tie, Carry, Bring, Fetch, Hold, Pull, Lift, Look, Ring }
internal fun Run.shows(c: Cue): Shows {
    val to = c.to; val ledge = anchors.any { it.at.to(c.at) < .03f }
    return when {
        c.kind == CueKind.Look -> Shows.Look; c.kind == CueKind.Rope -> Shows.Hold; to == null -> Shows.Ring
        c.flat -> if ((palm?.aboard ?: 0) > 0) Shows.Bring else if (ledge) Shows.Carry else Shows.Fetch
        (to.x - c.at.x).let { it * it } + (to.z - c.at.z).let { it * it } < 1e-4f -> if (to.y < c.at.y) Shows.Pull else Shows.Lift
        else -> Shows.Tie
    }
}

/**
 * Somebody who does not know what a leg is about and repeats what worked before: about once a second a short pull from the ledge where the
 * climbers stand towards the flag. They notice a hint only when it has been in view for [NOTICES] seconds without a break, and then copy the very
 * motion the guide hand makes, once, knowing nothing more. Made after the owner's climb of expedition 3 on the headset (2026-12-24): 18 such pulls in 30 s.
 */
internal class Repeater(private val p: Player, private val how: Pinch, seed: Int) {
    private val rnd = Random(seed); private var was: Cue? = null; private var since = 0f; private val t0 = p.run.time; private val tr = p.trek
    /** The hint they have noticed, and after how many seconds. */
    var noticed: Cue? = null; private set
    var after = 0f; private set
    /** Pinches that gave a rope, and all of them. */
    var ropes = 0; var pinches = 0
    /** One hint copied: in which leg, what it showed, seconds until they noticed it since they could do something, and whether it got them on. */
    class Copy(val leg: Int, val shows: Shows, val waited: Float, var worked: Boolean = false, var note: String)
    val copies = ArrayList<Copy>()
    private var free = p.run.time

    private fun see() {
        val c = p.run.cue; val real = c != null && c.kind != CueKind.Coil && p.run.pull?.let { it.from.at.to(c.at) < .02f && it.target != null } != true
        val same = real && was.let { it != null && it.kind == c!!.kind && it.flat == c.flat && it.at.to(c.at) < .02f && (it.to == c.to || it.to != null && c.to != null && it.to!!.to(c.to!!) < .02f) }
        if (!same) { was = c.takeIf { real }; since = p.run.time }
        // Nothing can be done while they only walk and no hint is due.
        if (!tr.idling && c == null) free = p.run.time
        if (noticed == null && real && p.run.time - since >= NOTICES) { noticed = c; after = p.run.time - t0 }
    }
    private fun frame() { eyes?.let { p.lookAt(it) }; p.frame(); see() }
    private var eyes: P3? = null
    private fun wait(s: Float, stop: () -> Boolean = { false }) { var t = 0f; while (t < s && !stop() && p.run.result == null) { frame(); t += p.dt } }
    private fun look(at: P3?) { eyes = at; if (at == null) p.look = p.away }
    private fun off() = P3(rnd.nextFloat() - .5f, rnd.nextFloat() - .5f, rnd.nextFloat() - .5f) * .02f

    /** Pinches at [at], goes along [way] in [s] seconds with the eyes on [then], holds [hold] and opens. */
    /** What the last stroke met, for the notes. */
    var met = ""; private set
    private fun stroke(at: P3, way: P3, s: Float, then: P3? = null, hold: Float = 0f, holds: () -> Boolean = { false }): Grab {
        look(at); if (how == Pinch.Near) p.at[1] = at else p.rest(1); wait(.12f)
        val got = if (how == Pinch.System) { p.at[1] = at; p.run.point(1, at, p.eye, p.look) } else { if (how == Pinch.Near) p.at[1] = at; p.grab(1) }
        val from = p.at[1]; val n = maxOf(1, (s / p.dt).toInt()); for (i in 1..n) { if (i == n / 3 && then != null) look(then); p.at[1] = from + way * (i / n.toFloat()); frame() }
        wait(hold) { holds() }; met = "$got ${p.run.pull?.let { "from ${it.from.key} ${it.tie} ${it.target?.key} end ${"%.0f".format(it.end.to(at + way) * 1000)} mm off${if (it.taut) " taut" else ""}" }} left %.2f fails ${tr.fails}".format(tr.w.left); p.release(1); frame(); p.rest(1); return got
    }
    private fun vain() {
        val a = tr.gather; val g = tr.w.goal ?: return; var far = .02f + .2f * rnd.nextFloat(); val to = (g.at - a.at).unit(); pinches++
        // Too short for any ring: what they tie is another story (TryTest).
        while (far > .02f && tr.anchors.any { it !== a && it.at.to(a.at + to * far) < .17f }) far -= .01f
        val hold = .1f + .8f * rnd.nextFloat(); if (stroke(a.at, to * far, hold) == Grab.Pull) ropes++; wait(1f - hold + .2f * rnd.nextFloat()) { noticed != null }
    }
    /** Until they notice their first hint: false if [most] seconds have passed. */
    fun first(most: Float): Boolean { wait(.4f + .6f * rnd.nextFloat()); while (noticed == null && p.run.time - t0 < most) vain(); return noticed != null }

    /** Once they have seen that light matters, their eyes are on whoever walks in the dark, whenever their hands rest. */
    private var knowsLight = false
    private fun shine(): Boolean { if (!knowsLight || tr.lantern == null) return false; val c = tr.party.all.filter { it.state == ClimberState.Freeze }.maxByOrNull { it.gone } ?: tr.party.all.firstOrNull { it.state == ClimberState.Walk } ?: return false; look(c.at); wait(.3f); return true }

    /** The motion of [c], as the guide hand makes it. */
    private fun copy(c: Cue) {
        val to = c.to; val s = p.run.shows(c); val leg = tr.leg; val b0 = p.run.basket?.up ?: 0f; val n0 = p.run.ropes.maxOfOrNull { it.id } ?: -1 /* on ice an old one comes off as a new one is tied */; val on0 = p.run.palm?.aboard ?: 0
        val e = Copy(leg, s, p.run.time - free, note = "%.1f s, ${p.run.anchors.minByOrNull { it.at.to(c.at) }!!.key}${to?.let { q -> "-" + p.run.anchors.minByOrNull { it.at.to(q) }!!.key } ?: ""}".format(p.run.time)); copies += e
        when (s) {
            Shows.Tie -> { stroke(c.at + (if (how == Pinch.Near) off() else P3.ZERO), to!! - c.at + off(), 1.1f, to, .25f); e.worked = p.run.ropes.any { it.id > n0 }; if (!e.worked) e.note += " ($met)" }
            Shows.Pull -> { val b = p.run.basket!!.handle; stroke(b, to!! - c.at, .9f); wait(.1f); e.worked = (p.run.basket?.up ?: 1f) > b0 + .02f }
            Shows.Lift -> { val who = tr.party.all.firstOrNull { it.at.to(c.at) < .04f }; stroke(c.at, to!! - c.at, .4f); e.worked = who != null && who.state != ClimberState.Dangle && who.state != ClimberState.Fall }
            Shows.Hold -> {
                val r = tr.w.cords.minByOrNull { it.at(.5f).to(c.at) }!!; val waste = r.waste; val gust = tr.gust.stage != GustStage.None
                // It stays closed for 2 s in the picture; while the rope shakes nobody lets go.
                stroke(r.at(.5f), P3.ZERO, .1f, hold = if (gust) 6f else 1.8f) { gust && tr.gust.stage == GustStage.None }; wait(.3f)
                e.worked = if (waste) r !in p.run.ropes || r.asked else tr.party.all.none { it.on === r && it.state == ClimberState.Dangle }
            }
            Shows.Look -> { knowsLight = true; look(c.at); wait(1.2f); e.worked = tr.party.all.none { it.state == ClimberState.Freeze && it.at.to(c.at) < .05f } }
            Shows.Ring -> { stroke(c.at, P3.ZERO, .2f); wait(.3f); e.worked = p.run.cue.let { it == null || it.at.to(c.at) > .02f } }
            Shows.Carry, Shows.Bring, Shows.Fetch -> {
                // The palm beside the start, a little under it, until somebody steps on, as in the picture; some wait for all they see there.
                val side = P3(p.eye.x - c.at.x, 0f, p.eye.z - c.at.z).unit() * .06f + P3(0f, -.01f, 0f); val a = c.at + side + off(); val b = to!! + side + off(); val patient = rnd.nextInt(3) > 0
                val start = if (s == Shows.Fetch) b else a; look(start); move(start + P3(.05f, -.12f, .25f), start, .7f)
                if (s != Shows.Bring) { wait(8f) { val on = p.run.palm?.aboard ?: 0; on > on0 && (!patient || p.run.palm!!.aboard == tr.party.all.size || tr.party.all.none { it.ledge?.at?.to(if (s == Shows.Fetch) to else c.at).let { d -> d != null && d < .03f } }) || p.run.leg != leg } } else wait(.9f)
                val got = (p.run.palm?.aboard ?: 0) > 0; if (s != Shows.Fetch) { look(b); move(p.palm[1]!!, b, 1.5f); wait(8f) { (p.run.palm?.aboard ?: 0) == 0 } }
                p.palm[1] = null; p.rest(1); frame(); e.worked = got && (s == Shows.Fetch || (p.run.palm?.aboard ?: 0) == 0)
            }
        }
        look(null); was = null; noticed = null; since = p.run.time; free = p.run.time; wait(.3f + .7f * rnd.nextFloat())
    }
    private fun move(a: P3, b: P3, s: Float) { val n = maxOf(1, (s / p.dt).toInt()); for (i in 1..n) { val q = a + (b - a) * (i / n.toFloat()); p.palm[1] = q; p.at[1] = q; frame() } }

    /** The rest of the expedition, by nothing but short pulls and what the hints show. */
    fun climb(most: Float): Boolean { while (p.run.result == null && p.run.time - t0 < most) { val c = noticed; if (c != null) copy(c) else if (!shine()) vain() }; return p.run.result.let { it != null && !it.dusk } }
    companion object { const val NOTICES = 2f }
}
