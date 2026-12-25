package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.P3
import kotlin.math.max
import kotlin.math.sqrt

/**
 * The party notices the player where nothing else goes on: a fingertip that comes near, without a pinch, is looked at, reached for and slapped; a look that
 * rests on one of them for [DWELL] seconds is answered with a wave, by that one only and not every time. For the eye only: the rules hear nothing of it.
 * [step] allocates only a new place of a fingertip that has moved. Main thread only.
 */
internal class Notice {
    /** Who has the fingertip, -1 nobody; where it is; it is within reach; seconds since they touched, -1 not yet. */
    var who = -1; private set
    var tip: P3? = null; private set
    var reach = false; private set
    var met = -1f; private set
    /** Who answers a look now, -1 nobody. */
    var waver = -1; private set
    /** For the names: on whom the look, and beside whom a fingertip, has rested for [RESTS] seconds, -1 nobody. Whoever is meant, busy or not: a name must be the right one. */
    val looked: Int get() = if (eyeFor >= RESTS) eyeOn else -1
    val fingered: Int get() = if (tipFor >= RESTS) tipOn else -1
    private var eyeOn = -1; private var eyeFor = 0f; private var eyeSlip = 0f; private var tipOn = -1; private var tipFor = 0f

    /** Whom look and fingertip mean, every frame, whatever goes on. [palm] as in [step]. A hand on its way to a rope passes them too soon to count. */
    fun names(dt: Float, p: Player, all: List<Figure>, palm: Int, ex: Float, ey: Float, ez: Float) {
        val e = seen(p, all, null, eyeOn, ex, ey, ez)
        if (e != eyeOn) { eyeSlip += dt; if (eyeOn < 0 || eyeSlip > SLIPS) { eyeOn = e; eyeFor = 0f; eyeSlip = 0f } } else { eyeSlip = 0f; if (e >= 0) eyeFor += dt }
        var best = -1; var least = SEES
        for (h in 0..1) { if (h == palm || !p.tipOn[h] || p.shut[h]) continue
            for (i in all.indices) { if (i >= N || !all[i].visible) continue; val q = far(all[i], p, h) * (if (i == tipOn) KEEPS else 1f); if (q < least) { least = q; best = i } } }
        if (best != tipOn) { tipOn = best; tipFor = 0f } else if (best >= 0) tipFor += dt
    }
    /** How often they touched, how often a look was answered. */
    var touches = 0; private set
    var answers = 0; private set

    private val rest = FloatArray(N) { 99f }; private val quiet = FloatArray(N) { 99f }; private var near = 0f; private var on = -1; private var held = 0f; private var slip = 0f; private var done = false; private var asked = 0; private var wave = 0f; private var since = 99f
    private val mit = FloatArray(6)

    /** Nobody has time for it, at once. */
    fun drop() { who = -1; tip = null; reach = false; met = -1f; near = 0f; waver = -1; wave = 0f; on = -1; held = 0f }

    /** [free]: who has time; [palm]: the hand they stand on, whose own fingers do not count, or -1; the eye at (ex, ey, ez). */
    fun step(dt: Float, p: Player, free: BooleanArray, figures: List<Figure>, palm: Int, ex: Float, ey: Float, ez: Float) {
        for (i in 0 until N) { rest[i] += dt; quiet[i] += dt }; since += dt
        touch(dt, p, free, figures, palm); look(dt, p, free, figures, ex, ey, ez)
    }

    private fun touch(dt: Float, p: Player, free: BooleanArray, all: List<Figure>, palm: Int) {
        var best = -1; var hand = -1; var least = SEES
        for (h in 0..1) { if (h == palm || !p.tipOn[h] || p.shut[h]) continue
            for (i in all.indices) { if (i >= N || !free[i] || !all[i].visible) continue; val q = far(all[i], p, h) * (if (i == who) KEEPS else 1f); if (q < least) { least = q; best = i; hand = h } } }
        if (best != who) { who = best; near = 0f; met = -1f; reach = false; if (best < 0) tip = null }
        if (best < 0) return
        val x = p.tip[hand * 3]; val y = p.tip[hand * 3 + 1]; val z = p.tip[hand * 3 + 2]; val o = tip; if (o == null || kotlin.math.abs(o.x - x) + kotlin.math.abs(o.y - y) + kotlin.math.abs(o.z - z) > 0.0008f) tip = P3(x, y, z)
        near += dt; val f = all[best]; val d = far(f, p, hand)
        // Once is enough for a while: after that they only look.
        if (met >= 0f) { met += dt; if (met > LAUGHS) { met = -1f; rest[best] = 0f } }
        reach = met >= 0f && met < HANDS || rest[best] > AGAIN && near > WONDERS && d < REACHES * f.big
        if (reach && met < 0f) { f.mitten(false, mit, 0); f.mitten(true, mit, 3)
            if (max(0f, minOf(at(mit, 0, x, y, z), at(mit, 3, x, y, z))) < MEETS * f.big) { met = 0f; touches++ } }
    }
    private fun at(m: FloatArray, o: Int, x: Float, y: Float, z: Float) = len(m[o] - x, m[o + 1] - y, m[o + 2] - z)
    private fun far(f: Figure, p: Player, h: Int) = len(p.tip[h * 3] - f.x, p.tip[h * 3 + 1] - f.y - CHEST * f.big, p.tip[h * 3 + 2] - f.z)
    private fun len(x: Float, y: Float, z: Float) = sqrt(x * x + y * y + z * z)

    private fun look(dt: Float, p: Player, free: BooleanArray, all: List<Figure>, ex: Float, ey: Float, ez: Float) {
        if (waver >= 0) { wave -= dt; if (wave <= 0f || !free[waver]) waver = -1 }
        val best = seen(p, all, free, -1, ex, ey, ez)
        if (best != on) { slip += dt; if (on < 0 || slip > SLIPS) { on = best; held = 0f; done = false; slip = 0f } } else slip = 0f
        if (on < 0 || done) return
        held += dt; if (held < DWELL) return
        // Asked: one look is one question. Cora's answer is the rules' own.
        done = true; if (on == Figure.CORA || on == who || since < PAUSE || quiet[on] < OWN) return
        if (asked++ % 3 == 2) return
        waver = on; wave = WAVES; quiet[on] = 0f; since = 0f; answers++
    }
    /** Who is nearest to the look, of those who are [free] (null: of all); [was]: who it was, and stays while it is close. */
    private fun seen(p: Player, all: List<Figure>, free: BooleanArray?, was: Int, ex: Float, ey: Float, ez: Float): Int {
        var best = -1; var least = WIDE
        if (p.looks) for (i in all.indices) { if (i >= N || free != null && !free[i] || !all[i].visible) continue
            val x = all[i].x - ex; val y = all[i].y + HEAD * all[i].big - ey; val z = all[i].z - ez; val l = len(x, y, z); val c = (x * p.look[0] + y * p.look[1] + z * p.look[2]) / l; if (c <= 0f) continue
            val s = sqrt(max(0f, 1f - c * c)) * (if (i == was) KEEPS else 1f); if (s < least) { least = s; best = i } }
        return best
    }

    companion object {
        const val N = 7
        /** Metres from a climber's chest: a fingertip is seen, and within reach; how near mitten and tip have met; seconds they wonder before they reach. */
        const val SEES = 0.065f; const val REACHES = 0.036f; const val MEETS = 0.0075f; const val WONDERS = 0.30f
        private const val KEEPS = 0.72f; private const val CHEST = 0.015f; private const val HEAD = 0.021f
        /** Seconds: the hand stays at the finger, they laugh, and the same one does it again. */
        const val HANDS = 0.7f; const val LAUGHS = 1.5f; const val AGAIN = 8f
        /** A look: so long, within this sine; a glance aside that does not count; the answer; how long before the next, by anyone and by the same one. */
        const val DWELL = 2f; const val RESTS = 1f; private const val WIDE = 0.032f; private const val SLIPS = 0.25f; const val WAVES = 1.6f; const val PAUSE = 10f; const val OWN = 30f
    }
}
