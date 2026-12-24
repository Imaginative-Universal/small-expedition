package com.jamesashley.expedition.sim

import kotlin.math.max

/**
 * Plays any [Level] through the Hands interface alone, by hands or by gaze: strings the ways of its legs, carries, holds and
 * plucks. It reads only what a player sees ([Run]) and the page's way. Keeps what the levels lane wants to know.
 */
class Bot(val p: Player, private val gaze: Boolean, /** Seconds to find the next thing to do. */ private val think: Float = 1f) {
    init { p.reach = 0.4f }
    private val run get() = p.run
    private val level = run.level!!
    private val tu = Tuning()
    val refused = LinkedHashMap<String, String>()
    /** Seconds with nothing for the hands to do, the longest in one go, and where that was. */
    var idle = 0f; var longest = 0f; var longestAt = ""
    /** Seconds in which something was to be done and nothing went on. */
    var stuck = 0f
    private var since = 0f
    fun on(key: String) = run.anchors.first { it.key == key }
    private fun at(c: Climber) = run.anchors.minByOrNull { it.at.to(c.at) }!!
    private fun standing(a: Anchor) = run.climbers.count { (it.state == ClimberState.Wait || it.state == ClimberState.Cheer) && at(it) === a }
    private fun joined(a: Anchor, b: Anchor) = run.ropes.firstOrNull { it.a === a && it.b === b || it.a === b && it.b === a }

    /** Plays until the end or [most] seconds. */
    fun play(most: Float): Boolean {
        while (run.result == null && run.time < most) {
            val t = run.time
            if (act()) { since = run.time; stuck += 0f } else {
                p.frame(); idle += run.time - t; val w = run.time - since; if (w > longest) { longest = w; longestAt = "leg ${run.leg + 1}" }
            }
        }
        return run.result?.dusk == false
    }

    private fun act(): Boolean {
        if (run.phase == Phase.Camp) return false
        if (wind()) return true
        if (catch()) return true
        run.ropes.firstOrNull { it.wasted > 0.15f && !it.fixed && free(it) }?.let { return off(it) }
        return fetch() || string()
    }

    // ---- ropes ----

    private fun string(): Boolean {
        val leg = level.legs[run.leg]; var a = if (run.leg == 0) level.camp.key else level.legs[run.leg - 1].goal
        for (k in leg.way) { val x = on(a); val y = on(k); if (joined(x, y) == null && !done(y)) { hop(x, y)?.let { return it } }; a = k }
        return false
    }
    private fun done(b: Anchor) = run.climbers.isNotEmpty() && standing(b) == run.climbers.size
    /** Makes the way from [a] to [b]; null: nothing to be done about it now. */
    private fun hop(a: Anchor, b: Anchor): Boolean? {
        val zip = Idea.Zip in level.ideas && a.at.y - b.at.y >= tu.zipFall * Hang.run(a.at, b.at, tu); val l = Hang.length(a.at, b.at, tu); val can = (zip || Hang.climbable(a.at, b.at, tu)) && l <= run.coil
        if (!can) return if (Idea.Palm in level.ideas) { if (standing(a) > 0 && coming(a) == 0) carry(a, b) else null } else { refuse(a, b, "cannot be climbed or is longer than the coil"); null }
        if (l > run.meter + 1e-3f) return null
        val key = "${a.key}-${b.key}"; if ((refused[key]?.length ?: 0) > 0) return null
        p.wait(think); if (run.ropes.any { it.wasted > 0f } || run.gust.stage != GustStage.None || run.pull != null) return true
        val r = if (gaze) p.tieByLook(a.at, b.at) else p.tie(a.at, b.at)
        if (r == null || r.b !== b && r.a !== b) { refuse(a, b, why(a, b)); r?.let { off(it) } }
        return true
    }
    private fun refuse(a: Anchor, b: Anchor, why: String) { refused.getOrPut("${a.key}-${b.key}") { why } }
    private fun why(a: Anchor, b: Anchor): String {
        val d = deepest((run as Trek).surfaces, level.rope(a.key, b.key, tu), tu); return when { d > tu.rockDip -> "through rock, %.0f mm deep (15 allowed)".format(d * 1000); level.ledges.any { (it.key == a.key || it.key == b.key) && it.ground == Ground.Snow } -> "snow"; Hang.length(a.at, b.at, tu) > run.meter -> "coil too short"; gaze -> "not picked by gaze" ; else -> "?" }
    }
    private fun free(r: Rope) = run.gust.stage == GustStage.None && run.climbers.none { it.rope == r.id }
    /** Takes a rope back. */
    private fun off(r: Rope): Boolean {
        val m = r.at(.5f); if (gaze) { p.rest(1); p.lookAt(m) } else { p.look = p.away; p.at[1] = m }
        p.frame(); if (p.grab(1) == Grab.Hold) p.slide(1, p.at[1] + P3(0f, .16f, 0f)); p.release(1); p.frame(); p.rest(1); p.look = p.away; return true
    }

    // ---- the palm ----

    /** On a rope that ends at [a], on the way there. */
    private fun coming(a: Anchor) = run.climbers.count { c -> c.rope >= 0 && run.ropes.first { it.id == c.rope }.let { it.a === a || it.b === a } }
    /** Whoever was left where no rope leads on: the hand goes back for them. */
    private fun fetch(): Boolean {
        val goal = on(level.legs[run.leg].goal); val cue = run.cue; if (cue?.kind != CueKind.Anchor || Idea.Palm !in level.ideas || gaze && run.palm == null && run.leg < level.legs.size - 1) return false
        val a = run.anchors.firstOrNull { it.at.to(cue.at) < .01f } ?: return false; val b = if (goal.planted || standing(goal) > 0) goal else on(if (run.leg == 0) level.camp.key else level.legs[run.leg - 1].goal)
        return if (a !== b && standing(a) > 0) carry(a, b) else false
    }

    private fun beside(a: Anchor) = a.at + (P3(p.eye.x - a.at.x, 0f, p.eye.z - a.at.z).unit()) * .085f
    private fun tap(a: Anchor) { p.rest(1); p.lookAt(a.at); p.frame(); p.grab(1); p.wait(.15f); p.release(1); p.frame(); p.look = p.away }
    private fun carry(a: Anchor, b: Anchor): Boolean {
        val leg = run.leg; val t = run.time
        if (gaze) tap(a) else { p.at[1] = beside(a) + P3(0f, -.1f, .25f); p.palm[1] = p.at[1]; glide(beside(a)) }
        if (!p.until(9f) { standing(a) == 0 && (run.palm?.aboard ?: 0) > 0 }) refuse(a, b, "palm: %d of %d aboard after 9 s".format(run.palm?.aboard ?: 0, standing(a) + (run.palm?.aboard ?: 0)))
        if (gaze) tap(b) else glide(beside(b))
        if (!p.until(9f) { (run.palm?.aboard ?: 0) == 0 }) refuse(a, b, "palm: ${run.palm?.aboard} still aboard after 9 s")
        p.palm[1] = null; p.rest(1); if (run.time - t < .5f && leg == run.leg) p.wait(.5f); return true
    }
    private fun glide(to: P3) {
        val from = p.palm[1]!!; val n = max(1, (from.to(to) / .22f / p.dt).toInt()); val out = P3(0f, 0f, 1f) * (from.to(to) * .2f)
        for (i in 1..n) { val k = i / n.toFloat(); p.palm[1] = from + (to - from) * k + out * (4 * k * (1 - k)); p.at[1] = p.palm[1]!!; p.frame() }
    }

    // ---- wind and fliers ----

    private val holds = arrayOfNulls<Rope>(2)
    private fun wind(): Boolean {
        if (run.gust.stage == GustStage.None) for (h in 0..1) if (holds[h] != null) { p.release(h); holds[h] = null; p.rest(h) }
        val h = holds.indexOfFirst { it == null }; if (h < 0) { p.frame(); return true }
        val c = run.climbers.firstOrNull { it.state == ClimberState.Dangle }
        if (c != null) {
            if (gaze) { p.rest(h); p.lookAt(c.at) } else { p.look = p.away; p.at[h] = c.at }
            p.frame(); if (p.grab(h) == Grab.Lift) p.slide(h, p.at[h] + P3(0f, .04f, 0f)); p.release(h); p.frame(); p.rest(h); p.look = p.away; return true
        }
        if (run.gust.stage == GustStage.None) return false
        val r = run.ropes.firstOrNull { r -> !r.held && r.exposure > .05f && run.climbers.any { it.rope == r.id && it.state != ClimberState.Zip } } ?: return holds.any { it != null }.also { if (it) p.frame() }
        if (gaze) { p.rest(h); p.lookAt(r.at(.5f)) } else { p.look = p.away; p.at[h] = r.at(.5f) }
        p.frame(); if (p.grab(h) == Grab.Hold) holds[h] = r else p.release(h); p.frame(); p.look = p.away; return true
    }
    private fun catch(): Boolean {
        val c = run.climbers.firstOrNull { it.state == ClimberState.Fly && it.clock > .8f } ?: return false
        if (gaze) { p.rest(0); p.lookAt(c.at) } else { p.look = p.away; p.at[0] = c.at }
        p.frame(); p.grab(0); p.wait(.3f); p.release(0); p.frame(); p.rest(0); p.look = p.away; return true
    }
}
