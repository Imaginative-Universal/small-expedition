package com.jamesashley.expedition.play

import android.util.Log
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.platform.HandPose
import com.jamesashley.expedition.sim.Hands
import com.jamesashley.expedition.sim.P3
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sqrt

/**
 * The open palms the party can walk on (rule Palm): read from the hands' skeletons ([PalmRead]; `ctx.skeleton` must be on),
 * or the carved hand of the gaze way ([wood]). Feeds [Hands.palm] for both hands every frame.
 */
class Palms(private val ctx: SceneContext) {
    /** What was read of each hand (0 left, 1 right), for the view and the log. */
    val read = arrayOf(PalmRead(), PalmRead())
    /**
     * Where the carved wooden hand is wanted (the middle of its palm), or null when it is put away. It glides there no
     * faster than climbers can stand, and shows itself in the place of a hand that holds no palm out ([woodHand]).
     */
    var wood: P3? = null
    /** Where the carved hand is now. */
    var woodAt: P3? = null
        private set
    /** The hand it stands in for, or -1. */
    var woodHand = -1
        private set
    private var speed = 0f
    private var said = 0f

    /** Each frame, before the simulation's step. */
    fun feed(to: Hands, dt: Float) {
        for (k in 0..1) { val p = ctx.poses[k]; read[k].update(p, dt) }
        glide(dt)
        for (k in 0..1) {
            val r = read[k]
            if (k == woodHand) to.palm(k, woodAt, P3.UP, 1f) else to.palm(k, if (r.on) r.at else null, r.normal, if (r.on) r.flat else 0f)
        }
        said += dt
        if (said >= 1f) {
            said = 0f
            for (k in 0..1) if (ctx.poses[k].tracked) read[k].let { r -> Log.i(Kit.TAG, "pose: palm $k ${if (r.on) "OPEN" else "no"} open %.2f level %.2f flat %.2f, curls %s, pinch %.2f, up %.2f, %.2f m/s".format(r.open, r.level, r.flat, ctx.poses[k].curl.joinToString(" ") { "%.2f".format(it) }, ctx.poses[k].pinch[0], ctx.poses[k].normal.y, r.speed)) }
        }
    }

    private fun glide(dt: Float) {
        val want = wood
        if (want == null) { woodAt = null; woodHand = -1; speed = 0f; return }
        if (woodHand < 0 || read[woodHand].on) woodHand = if (!read[0].on) 0 else if (!read[1].on) 1 else -1
        val at = woodAt; if (at == null) { woodAt = want; return }
        val d = want - at; val far = d.len(); if (far < 0.0005f) { speed = 0f; return }
        // Eases off as well as on: it stops on the place, not past it.
        speed = min(min(speed + SPEED * dt / 0.3f, SPEED), sqrt(2f * SPEED / 0.3f * far))
        woodAt = at + d * min(1f, speed * dt / far)
    }

    private companion object {
        /** Metres a second. */
        const val SPEED = 0.30f
    }
}

/**
 * One hand's palm as a ledge, from its [HandPose]. It counts only when held out on purpose: every finger straight, thumb and
 * forefinger apart, the palm facing up. A relaxed hand curls its fingers by a third, a reaching one faces down, a pinching
 * one has its tips together. Once open it is easier to keep than it was to start, so a tremble does not drop the party.
 */
class PalmRead {
    /** The palm is a ledge now. */
    var on = false
        private set
    /** The middle of the palm's skin, and the way out of it, both smoothed. */
    var at = P3.ZERO
        private set
    var normal = P3.UP
        private set
    /** 0..1: how straight the fingers are, how level the palm is, and both together. */
    var open = 0f
        private set
    var level = 0f
        private set
    val flat get() = open * level
    /** Metres a second, smoothed. */
    var speed = 0f
        private set
    private var clock = 0f
    private var lost = 0f
    private var fresh = true

    fun update(p: HandPose, dt: Float) {
        if (!p.tracked) {
            // A blink of the tracking is bridged here; what a longer loss means is the simulation's rule.
            lost += dt; if (lost > BLINK) { on = false; clock = 0f; open = 0f; level = 0f; speed = 0f; fresh = true }
            return
        }
        lost = 0f
        val v = p.velocity; val n = P3(p.normal.x, p.normal.y, p.normal.z)
        val ease = if (fresh) 1f else 1f - exp(-dt / EASE)
        var a = 0f; var b = 0f; for (c in p.curl) { if (c > a) { b = a; a = c } else if (c > b) b = c }
        // The two most bent fingers: one that sags a little is not a hand that closes.
        val straight = ((BENT - (a + b) / 2) / (BENT - STRAIGHT)).coerceIn(0f, 1f) * ((TOGETHER - p.pinch[0]) / 0.2f).coerceIn(0f, 1f)
        open += (straight - open) * ease
        level += (((n.y - STEEP) / (LEVEL - STEEP)).coerceIn(0f, 1f) - level) * ease
        speed += (sqrt(v.x * v.x + v.y * v.y + v.z * v.z) - speed) * ease
        // A resting hand is smoothed more than a moving one, which must not lag behind the player's own.
        val follow = if (fresh) 1f else 1f - exp(-dt / (EASE / (1f + speed / 0.10f)))
        normal = (normal + (n - normal) * ease).unit()
        val skin = P3(p.palm.x, p.palm.y, p.palm.z) + n * SKIN
        at = at + (skin - at) * follow
        fresh = false
        val yes = if (on) open > KEEP && level > KEEP_LEVEL else open > START && level > START
        clock = if (yes == on) 0f else clock + dt
        if (clock >= (if (on) FALLS else RISES)) { on = !on; clock = 0f }
    }

    companion object {
        /** Mean curl of the two most bent fingers: straight at or under the first, not open from the second on. */
        const val STRAIGHT = 0.10f; const val BENT = 0.28f
        /** Thumb to forefinger (HandPose.pinch) from which it is no open hand. */
        const val TOGETHER = 0.75f
        /** The up part of the palm's direction: 0 at the first (57 degrees tilted), 1 from the second on (23 degrees). */
        const val STEEP = 0.55f; const val LEVEL = 0.92f
        /** How open and how level to begin, and to go on; for how long. */
        const val START = 0.55f; const val KEEP = 0.20f; const val KEEP_LEVEL = 0.05f; const val RISES = 0.15f; const val FALLS = 0.20f
        /** Smoothing, s; from the palm's joint to its skin, m; a loss it bridges, s. */
        const val EASE = 0.06f; const val SKIN = 0.015f; const val BLINK = 0.15f
    }
}
