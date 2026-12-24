package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.P3
import kotlin.math.exp

/**
 * The player's breath on the party ("hold their hats when you lean in", full-game-brief.md): told where the eye and the climbers
 * are, it says how hard the player blows on them now. From nearness and speed of the head alone, never the microphone. A lean
 * blows once: whoever stays close is a neighbour, not a storm, and must draw back before the next one. Pure; no SDK.
 * Each frame: [begin], [near] for everyone who is out of the tent, [end]; then ask [on] for each.
 */
class Lean {
    /** 0..1, how hard it blows now. */
    var force = 0f
        private set
    /** Metres from the eye to the nearest of them, and how fast that shrinks, m/s (above 0: coming nearer). For the log. */
    var near = FAR
        private set
    var closing = 0f
        private set
    /** Breaths so far. */
    var count = 0
        private set

    private var eye = P3.ZERO; private var was = P3.ZERO; private var known = false
    private var vx = 0f; private var vy = 0f; private var vz = 0f
    private var least = FAR; private var at = P3.ZERO
    private var armed = true; private var left = 0f

    /** The eye this frame. */
    fun begin(eye: P3) { was = this.eye; this.eye = eye; least = FAR }

    /** One of them stands at [p]. */
    fun near(p: P3) { val d = eye.to(p); if (d < least) { least = d; at = p } }

    /** All have been told: works out [force]. */
    fun end(dt: Float) {
        val d = eye - was
        // The first frame, or the system moved the origin: no head goes that fast.
        if (!known || dt <= 1e-4f || d.len() > LEAP) { vx = 0f; vy = 0f; vz = 0f; known = true }
        else { val k = 1f - exp(-dt / SMOOTH); vx += (d.x / dt - vx) * k; vy += (d.y / dt - vy) * k; vz += (d.z / dt - vz) * k }
        near = least
        // By the head's own way, not by theirs: a climber who walks up to the player is no lean.
        closing = if (least >= FAR || least < 1e-3f) 0f else ((at.x - eye.x) * vx + (at.y - eye.y) * vy + (at.z - eye.z) * vz) / least
        if (least > AGAIN) armed = true
        // A quick lean is felt a little before the head is there.
        if (armed && closing > SLOW && least - closing * AHEAD < CLOSE) { armed = false; left = LASTS; count++ }
        left = (left - dt).coerceAtLeast(0f)
        if (least > AGAIN) left = 0f
        val want = if (left > 0f) 1f else 0f
        force += (want - force) * (1f - exp(-dt / (if (want > force) RISE else FALL)))
        if (force < 0.01f && want == 0f) force = 0f
    }

    /** How hard it blows on one who stands at [p], 0..1: whoever is far off along the mountain feels nothing. */
    fun on(p: P3): Float = if (force == 0f) 0f else force * ((REACH - eye.to(p)) / (REACH - CLOSE)).coerceIn(0f, 1f)

    companion object {
        /** A face this near them blows; and only one that has been further off than [AGAIN] blows again. Metres from the eye. */
        const val CLOSE = 0.42f; const val AGAIN = 0.52f
        /** Nobody further than this feels it, m. */
        const val REACH = 0.62f
        /** The head comes nearer by more than this, m/s: a head at rest drifts by a centimetre or two. */
        const val SLOW = 0.06f
        /** So long before it arrives a lean is felt, s; it blows for so long; comes and goes in about so long. */
        const val AHEAD = 0.15f; const val LASTS = 1.8f; const val RISE = 0.10f; const val FALL = 0.35f
        private const val SMOOTH = 0.10f; private const val LEAP = 0.30f; private const val FAR = 9f
    }
}
