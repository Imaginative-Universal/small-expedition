package com.jamesashley.expedition.play

import android.util.Log
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.platform.HandPose
import com.jamesashley.expedition.sim.Hands
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Run
import kotlin.math.exp

/**
 * The open palms the party can walk on (rule Palm): read from the hands' skeletons ([PalmRead]; `ctx.skeleton` must be on).
 * Feeds [Hands.palm] for both hands every frame.
 */
class Palms(private val ctx: SceneContext, /** False: no hand is met halfway, to compare with. */ private val kind: Boolean = true) {
    /** What was read of each hand (0 left, 1 right), for the view and the log. */
    val read = arrayOf(PalmRead(), PalmRead())
    private var said = 0f

    /** Each frame, before the simulation's step. */
    fun feed(to: Hands, dt: Float) {
        for (k in 0..1) { val p = ctx.poses[k]; if (read[k].update(p, dt, asked(k, to))) Log.i(Kit.TAG, met(k, p)) }
        for (k in 0..1) {
            val r = read[k]
            to.palm(k, if (r.on) r.at else null, r.normal, if (r.on) r.flat else 0f)
        }
        said += dt
        if (said >= 1f) {
            said = 0f
            // Read by the headset sessions: keep the words.
            for (k in 0..1) if (ctx.poses[k].tracked) read[k].let { r -> Log.i(Kit.TAG, "pose: palm $k ${if (r.on) "OPEN" else "no"} open %.2f level %.2f flat %.2f, curls %s, pinch %.2f, up %.2f, %.2f m/s, met by %.2f %.2f".format(r.open, r.level, r.flat, ctx.poses[k].curl.joinToString(" ") { "%.2f".format(it) }, ctx.poses[k].pinch[0], ctx.poses[k].normal.y, r.speed, ctx.poses[k].bends, ctx.poses[k].leans)) }
        }
    }

    /** The ghost palm shows this hand where to be, and it is there. */
    private fun asked(k: Int, to: Hands): Boolean {
        val r = read[k]; if (!kind || r.on || !ctx.poses[k].tracked || r.normal.y < PalmRead.LEANS || ctx.pinches[k]?.closed == true) return false
        val c = (to as? Run)?.cue ?: return false
        return c.flat && c.at.to(r.at) <= UNDER
    }

    companion object {
        /** From the shown ledge to the palm, metres: a little more than the simulation's palmTouch. */
        const val UNDER = 0.17f
        /** For the log: the hand [k] was met halfway. */
        internal fun met(k: Int, p: HandPose) = "palm: hand $k was held out for %.1f s and did not read open: counts as open from now on. Curls %s, up %.2f, pinch %.2f; met by %.2f in the fingers, %.2f in the tilt".format(PalmRead.ASKED, p.curl.joinToString(" ") { "%.2f".format(it) }, p.normal.y, p.pinch[0], p.bends, p.leans)
    }
}

/**
 * One hand's palm as a ledge, from its [HandPose]. It counts only when held out on purpose: every finger straight, thumb and
 * forefinger apart, the palm facing up. A relaxed hand curls its fingers by a third, a reaching one faces down, a pinching
 * one has its tips together. Once open it is easier to keep than it was to start, so a tremble does not drop the party.
 * Not every hand opens flat: one held out where the game asks for it, palm up, is met halfway after a while ([ASKED]), and from then on.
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
    /** Metres a second it gets on: smoothed as a way, so that a hand that only trembles stands still. */
    var speed = 0f
        private set
    private var way = P3.ZERO
    private var clock = 0f
    private var lost = 0f
    private var fresh = true
    /** Seconds it was held out where it is asked for without reading open. */
    private var asks = 0f

    /** [asked]: the game shows this hand where to be, it is there and pinches nothing. True in the frame in which it is met halfway. */
    fun update(p: HandPose, dt: Float, asked: Boolean = false): Boolean {
        if (!p.tracked) {
            // A blink of the tracking is bridged here; what a longer loss means is the simulation's rule.
            lost += dt; if (lost > BLINK) { on = false; clock = 0f; open = 0f; level = 0f; speed = 0f; fresh = true }
            // A blink does not undo what it was held out for already.
            asks = maxOf(0f, asks - dt)
            // Away for long: perhaps it is another player's now.
            if (lost > AWAY) { p.bends = 0f; p.leans = 0f }
            return false
        }
        lost = 0f
        val v = p.velocity; val n = P3(p.normal.x, p.normal.y, p.normal.z)
        val ease = if (fresh) 1f else 1f - exp(-dt / EASE)
        var a = 0f; var b = 0f; for (c in p.curl) { if (c > a) { b = a; a = c } else if (c > b) b = c }
        // The two most bent fingers: one that sags a little is not a hand that closes.
        val bent = (a + b) / 2; var met = false
        asks = if (asked && !on && bent <= BENDS && normal.y >= LEANS && p.pinch[0] < TOGETHER) asks + dt else maxOf(0f, asks - 2 * dt)
        if (asks >= ASKED) { asks = 0f; met = true; p.bends = maxOf(p.bends, bent - STRAIGHT); p.leans = maxOf(p.leans, LEVEL - 0.05f - normal.y) }
        val straight = ((BENT + p.bends - bent) / (BENT - STRAIGHT)).coerceIn(0f, 1f) * ((TOGETHER - p.pinch[0]) / 0.2f).coerceIn(0f, 1f)
        open += (straight - open) * ease
        level += (((n.y + p.leans - STEEP) / (LEVEL - STEEP)).coerceIn(0f, 1f) - level) * ease
        way = way + (P3(v.x, v.y, v.z) - way) * (if (fresh) 1f else 1f - exp(-dt / WAY)); speed = way.len()
        // A resting hand is smoothed more than a moving one, which must not lag behind the player's own.
        val follow = if (fresh) 1f else 1f - exp(-dt / (EASE / (1f + speed / 0.10f)))
        normal = (normal + (n - normal) * ease).unit()
        val skin = P3(p.palm.x, p.palm.y, p.palm.z) + n * SKIN
        at = at + (skin - at) * follow
        fresh = false
        val yes = if (on) open > KEEP && level > KEEP_LEVEL else open > ENOUGH && level > START
        clock = if (yes == on) 0f else clock + dt
        if (clock >= (if (on) FALLS else RISES)) { on = !on; clock = 0f }
        return met
    }

    companion object {
        /**
         * Mean curl of the two most bent fingers: straight at or under the first, not open from the second on. Real hands (headset, 2026-12-24): the straightest
         * read 0.10 to 0.26 a finger, never 0; a palm held out under the tent about 0.23, which was not open enough before; at rest 0.35 to 0.85, palm down.
         */
        const val STRAIGHT = 0.25f; const val BENT = 0.45f
        /** Thumb to forefinger (HandPose.pinch) from which it is no open hand. */
        const val TOGETHER = 0.75f
        /** The up part of the palm's direction: 0 at the first (57 degrees tilted), 1 from the second on (23 degrees). */
        const val STEEP = 0.55f; const val LEVEL = 0.92f
        /** How level and how open ([ENOUGH]) to begin, and to go on; for how long. */
        const val START = 0.55f; const val ENOUGH = 0.50f; const val KEEP = 0.20f; const val KEEP_LEVEL = 0.05f; const val RISES = 0.15f; const val FALLS = 0.20f
        /** Held out for so long where it is asked for, s, with the two most bent fingers and the palm's up part no worse than this (53 degrees tilted), it counts. A loose fist reads
         *  0.75 to 0.95. Out of sight for [AWAY] s, that is forgotten. */
        const val ASKED = 1.5f; const val BENDS = 0.66f; const val LEANS = 0.60f; const val AWAY = 30f
        /** Smoothing, s; from the palm's joint to its skin, m; a loss it bridges, s. */
        const val EASE = 0.06f; const val WAY = 0.12f; const val SKIN = 0.015f; const val BLINK = 0.15f
    }
}
