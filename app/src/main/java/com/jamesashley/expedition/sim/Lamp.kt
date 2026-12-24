package com.jamesashley.expedition.sim

import kotlin.math.exp

/** The lantern's light (full-game-rules.md, "Night"): where the player looks, and round the camp and every planted flag. Asked once a frame. */
internal class Lamp(private val trek: Trek) {
    private val w = trek.w; private val tu = trek.tu
    /** It is night, and the rule applies. */
    val on get() = Idea.Night in trek.level.ideas && trek.sky == Sky.Night && w.phase == Phase.Climb
    private val wide get() = if (trek.byEyes) tu.lampWide else tu.lampFace
    val shown: Lantern? get() { val l = trek.look; return if (on && l != null) Lantern(trek.eye, l, wide) else null }

    /** Somebody has stood in the dark and been found by the light: until then the mark comes sooner. */
    var taught = false; private set

    fun step(dt: Float) {
        val night = on; val k = 1 - exp(-dt / EASE)
        for (a in w.anchors) a.lit += ((if (night) light(a.at) else 1f) - a.lit) * k
        for (c in trek.party.all) { if (!night || light(c.at) >= HALF) { if (c.shade >= tu.lampFirst) taught = true; c.shade = 0f } else c.shade += dt; c.dark = c.shade >= tu.lampGrace }
    }
    /** 1 in the light, 0 in the dark, less toward the edge. */
    private fun light(p: P3): Float {
        var most = trek.look?.let { edge(angle(trek.eye, it, p), wide, wide * SOFT) } ?: 0f
        for (a in w.anchors) if (most < 1f && (a.planted || a.kind == AnchorKind.Camp)) most = maxOf(most, edge(a.at.to(p), tu.lampPool, tu.lampPool * SOFT))
        return most
    }
    private fun edge(d: Float, full: Float, none: Float) = ((none - d) / (none - full)).coerceIn(0f, 1f)
    private companion object { /** Seconds a ledge takes to brighten; where the light ends, of its width; light enough to walk by. */ const val EASE = 0.1f; const val SOFT = 1.6f; const val HALF = 0.4f }
}
