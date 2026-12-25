package com.jamesashley.expedition.sim

import kotlin.math.exp

/** The lantern's light (full-game-rules.md, "Night"): where the player looks, and round the camp and every planted flag. Asked once a frame. */
internal class Lamp(private val trek: Trek) {
    private val w = trek.w; private val tu = trek.tu
    /** It is night, and the rule applies. */
    val on get() = Idea.Night in trek.level.ideas && trek.sky == Sky.Night && w.phase == Phase.Climb
    private val wide get() = (if (trek.byEyes) tu.lampWide else tu.lampFace) + grown
    /** Degrees more while whoever stands in the dark is not found: by a face at any time, by the eyes only while nothing but light is wanted, and then no wider than a face's. */
    private var grown = 0f
    val shown: Lantern? get() {
        val l = trek.look; if (!on || l == null) return null
        // It comes from the camp to where they look: that is how a player sees whose light it is.
        val k = beat / tu.nightRun; val to = if (k >= 1f) l else { val s = k * k * (3 - 2 * k); val c = (w.camp.at - trek.eye).unit(); (c + (l - c) * s).unit() }
        return Lantern(trek.eye, to, wide, answer, since)
    }

    // The first beat of a night: something small answers where they look (full-game-rules.md, "Night"). Nobody waits for it.

    /** Seconds of it that are over; the run to the first place on the mountain goes on however long the look is elsewhere. */
    private var beat = if (Idea.Night in trek.level.ideas && trek.level.sky == Sky.Night) 0f else 99f
    var answer: P3? = null; private set
    private var since = 0f; private var rests: P3? = null; private var rested = 0f
    private fun greet(dt: Float) {
        if (answer != null) { since += dt; if (since >= tu.nightAnswer) answer = null }
        if (beat >= tu.nightBeat || trek.leg > 0) return
        val at = trek.look?.let { place(it) }; if (beat < tu.nightRun || at != null) beat += dt
        val was = rests; if (at == null || was == null || was.to(at) > NEAR) { rests = at; rested = 0f; return }
        rested += dt; if (beat < tu.nightRun || rested < tu.nightRest || answer != null || last.let { it != null && it.to(was) <= FRESH }) return
        answer = was; last = was; since = 0f
    }
    private var last: P3? = null
    /** What the look rests on: a ledge near it, else the rock. */
    private fun place(l: P3): P3? {
        var best: P3? = null; var near = wide; for (a in w.ledges) { val d = angle(trek.eye, l, a.at); if (d <= near) { near = d; best = a.at } }
        return best ?: trek.surfaces.along(trek.eye, l, tu.lookMax)?.at
    }

    /** Somebody has stood in the dark and been found by the light: until then the mark comes sooner. */
    var taught = false; private set

    fun step(dt: Float) {
        val night = on; if (night) greet(dt) else answer = null; val late = if (trek.onlyWalks) tu.lampWiden else tu.lampHint; val k = 1 - exp(-dt / EASE); var dark = false
        for (a in w.ledges) a.lit += ((if (night) light(a.at) else 1f) - a.lit) * k
        for (c in trek.party.all) { if (!night || light(c.at) >= HALF) { if (c.shade >= tu.lampFirst) taught = true; c.shade = 0f } else c.shade += dt; c.dark = c.shade >= tu.lampGrace; if (c.shade >= late) dark = true }
        val most = if (!trek.byEyes) MOST else tu.lampFace - tu.lampWide
        grown = if (dark && (!trek.byEyes || trek.onlyWalks)) minOf(most, grown + GROWS * dt) else maxOf(0f, grown - GROWS / 4 * dt)
    }
    /** 1 in the light, 0 in the dark, less toward the edge. */
    private fun light(p: P3): Float {
        var most = trek.look?.let { edge(angle(trek.eye, it, p), wide, wide * SOFT) } ?: 0f
        for (a in w.ledges) if (most < 1f && (a.planted || a.kind == AnchorKind.Camp)) most = maxOf(most, edge(a.at.to(p), tu.lampPool, tu.lampPool * SOFT))
        return most
    }
    private fun edge(d: Float, full: Float, none: Float) = ((none - d) / (none - full)).coerceIn(0f, 1f)
    private companion object { /** Metres a look drifts at rest; what makes another place of it. */ const val NEAR = 0.05f; const val FRESH = 0.08f; /** Degrees, and degrees a second. */ const val MOST = 14f; const val GROWS = 4f; /** Seconds a ledge takes to brighten; where the light ends, of its width; light enough to walk by. */ const val EASE = 0.1f; const val SOFT = 1.6f; const val HALF = 0.4f }
}
