package com.jamesashley.expedition.figure

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Who does what while they wait, and the little show when they come out of the tent. Decides only; [Deeds] has the poses. The rules:
 * a piece begins after [STILL] seconds of standing, no two alike at once, at most [BUSY] at it, then all of them just stand for
 * [QUIET] seconds, so that the next one is seen; and whoever is wanted ([free] false)
 * drops it, and their partner too, in that very frame. The same party always does the same. By climber id. No allocation in
 * [step]. Main thread only.
 */
internal class Pastime {
    /** Told each frame, before [step]: who stands with nothing to do, and where, metres. */
    val free = BooleanArray(N); val x = FloatArray(N); val y = FloatArray(N); val z = FloatArray(N)

    /** What each does now or null, and since when, s; below 0 they are still on the way to each other. */
    val deed = arrayOfNulls<Deed>(N); val since = FloatArray(N)
    /** With whom, or -1. */
    val mate = IntArray(N) { -1 }
    /** How far each stands from where the rules have them, metres; walked on the way there; whether they face ([faceX], [faceZ]) instead. */
    val offX = FloatArray(N); val offZ = FloatArray(N); val walked = FloatArray(N); val turned = BooleanArray(N); val faceX = FloatArray(N); val faceZ = FloatArray(N)
    /** Waves at the player, as part of the show. */
    val hello = BooleanArray(N)

    private val stood = FloatArray(N); private val rest = FloatArray(N); private val next = IntArray(N); private val goX = FloatArray(N); private val goZ = FloatArray(N); private val way = FloatArray(N)
    /** When each last began something alone, and something for two: whoever has waited longest for it is next. */
    private val last = FloatArray(N) { it * -3f % 7f }; private val both = FloatArray(N) { it * -4f % 7f }; private var clock = 0f
    private var lull = 0f; private var hush = 0f; private var left = FEW; private var turn = 0; private var pair = 0
    private val entry = FloatArray(N) { -1f }; private val brisk = BooleanArray(N)

    fun busy(id: Int) = deed[id] != null || entry[id] >= 0f
    /** Still on the way out of the tent. */
    fun arriving(id: Int) = entry[id] >= 0f
    fun stood(id: Int) = stood[id]

    /** [id] comes out of the tent, whose door is ([dx], [dz]) metres from their place; [quick]: there is work to do, no show, straight to it. */
    fun enter(id: Int, dx: Float, dz: Float, quick: Boolean = false) { brisk[id] = quick; entry[id] = 0f; goX[id] = dx; goZ[id] = dz; offX[id] = dx; offZ[id] = dz }

    /** Drops whatever [id] is at, and lets the partner go. */
    fun drop(id: Int) { val m = mate[id]; end(id, SOON); if (m >= 0) end(m, SOON) }
    private fun end(id: Int, pause: Float) { deed[id] = null; mate[id] = -1; entry[id] = -1f; offX[id] = 0f; offZ[id] = 0f; turned[id] = false; hello[id] = false; rest[id] = max(rest[id], pause) }

    /** [play]: new pieces may begin. The player's eye is over ([ex], [ez]). */
    fun step(dt: Float, ex: Float, ez: Float, play: Boolean) {
        eyeX = ex; eyeZ = ez; clock += dt
        for (i in 0 until N) if (free[i]) { stood[i] += dt; rest[i] = max(0f, rest[i] - dt) } else { if (busy(i)) drop(i); stood[i] = 0f }
        for (i in 0 until N) if (entry[i] >= 0f) come(i, dt, ex, ez) else if (deed[i] != null) go(i, dt, ex, ez)
        var at = 0; for (i in 0 until N) if (busy(i)) at++
        // One or two pieces, and when the last of them is over a while of nothing.
        if (at > 0) hush = QUIET else { hush -= dt; if (hush <= 0f) left = FEW }
        lull -= dt; if (!play || lull > 0f || left <= 0) return
        if (at < BUSY) begin(at)
    }

    private fun begin(at: Int) {
        // Every third piece is one for two, if two are near enough.
        if (turn % 3 == 2 && at + 2 <= BUSY) {
            val a = longest(both); if (a < 0) return
            var b = -1; var least = NEAR; for (o in 0 until N) if (o != a && ready(o) && kotlin.math.abs(y[o] - y[a]) < 0.004f) { val d = dist(a, o); if (d < least) { least = d; b = o } }
            if (b >= 0) { two(a, b); left = 0; return } }
        val a = longest(last); if (a < 0) return
        deed[a] = Deed.all[a * 2 + next[a]]; next[a] = 1 - next[a]; since[a] = 0f; mate[a] = -1; way[a] = 0f; last[a] = clock; began()
    }
    private fun began() { turn++; left--; lull = LULL }
    private fun longest(since: FloatArray): Int { var a = -1; for (i in 0 until N) if (ready(i) && (a < 0 || since[i] < since[a])) a = i; return a }
    private fun ready(i: Int) = free[i] && !busy(i) && stood[i] > STILL && rest[i] <= 0f
    private fun dist(a: Int, b: Int): Float { val dx = x[a] - x[b]; val dz = z[a] - z[b]; return sqrt(dx * dx + dz * dz) }

    private fun two(a: Int, b: Int) {
        val first = Deed.Throw.ordinal + (pair % 3) * 2; for (i in 0 until N) if (deed[i]?.ordinal == first) return
        pair++; deed[a] = Deed.all[first]; deed[b] = Deed.all[first + 1]; mate[a] = b; mate[b] = a; both[a] = clock; both[b] = clock; began()
        val close = if (deed[a] == Deed.Throw) 0f else if (deed[a] == Deed.Lean) 0.0135f * Figure.MAN else 0.0185f * Figure.MAN
        goX[a] = 0f; goZ[a] = 0f; goX[b] = 0f; goZ[b] = 0f; way[a] = 0f; way[b] = 0f
        if (close > 0f) {
            // Side by side as the player sees them, each on the side they are on.
            val mx = (x[a] + x[b]) / 2f; val mz = (z[a] + z[b]) / 2f; var wx = -(mz - eyeZ); var wz = mx - eyeX; val l = sqrt(wx * wx + wz * wz).coerceAtLeast(0.01f); wx /= l; wz /= l
            val s = if ((x[a] - x[b]) * wx + (z[a] - z[b]) * wz < 0f) -1f else 1f
            goX[a] = mx + wx * s * close / 2f - x[a]; goZ[a] = mz + wz * s * close / 2f - z[a]; goX[b] = mx - wx * s * close / 2f - x[b]; goZ[b] = mz - wz * s * close / 2f - z[b]
            val t = max(sqrt(goX[a] * goX[a] + goZ[a] * goZ[a]), sqrt(goX[b] * goX[b] + goZ[b] * goZ[b])) / STROLL; way[a] = t; way[b] = t
        }
        since[a] = -way[a]; since[b] = -way[b]
    }
    private var eyeX = 0f; private var eyeZ = 0f

    private fun move(i: Int, k: Float) { val nx = goX[i] * k; val nz = goZ[i] * k; val dx = nx - offX[i]; val dz = nz - offZ[i]; walked[i] += sqrt(dx * dx + dz * dz); offX[i] = nx; offZ[i] = nz }
    private fun look(i: Int, dx: Float, dz: Float) { if (dx * dx + dz * dz > 1e-8f) { turned[i] = true; faceX[i] = dx; faceZ[i] = dz } }

    private fun go(i: Int, dt: Float, ex: Float, ez: Float) {
        val d = deed[i]!!; since[i] += dt; val t = since[i]; val m = mate[i]
        if (t >= d.long + way[i]) { end(i, PAUSE); return }
        if (way[i] > 0f && (t < 0f || t > d.long)) { val back = t > d.long; move(i, if (back) 1f - (t - d.long) / way[i] else 1f + t / way[i]); if (back) look(i, -goX[i], -goZ[i]) else look(i, goX[i], goZ[i]); return }
        if (way[i] > 0f) move(i, 1f)
        val px = x[i] + offX[i]; val pz = z[i] + offZ[i]; var vx = ex - px; var vz = ez - pz; val l = sqrt(vx * vx + vz * vz).coerceAtLeast(0.01f); vx /= l; vz /= l
        if (m >= 0 && way[i] <= 0f) look(i, x[m] - x[i], z[m] - z[i]) // across to each other
        else { // to the player, a little aside, each their own way: what they hold is to be seen
            val s = if (m >= 0) 0f else 0.32f * (i % 3 - 1); look(i, vx + vz * s, vz - vx * s) }
    }

    /** Out of the door and to their place: Ada, chin up, falls over the guy rope, Bram stretches, Cora waves, Dot runs, Evan looks out first. */
    private fun come(i: Int, dt: Float, ex: Float, ez: Float) {
        if (brisk[i]) { entry[i] += dt; val l = sqrt(goX[i] * goX[i] + goZ[i] * goZ[i]); val u = entry[i] * QUICK / max(0.001f, l); if (u >= 1f) end(i, SOON) else { move(i, 1f - u); look(i, -goX[i], -goZ[i]) }; return }
        entry[i] += dt; val far = sqrt(goX[i] * goX[i] + goZ[i] * goZ[i]); val t = entry[i] - (if (i == Figure.EVAN) 0.7f else 0f); val need = max(0.2f, far / (if (i == Figure.DOT) 0.11f else if (i == Figure.BRAM) 0.05f else 0.065f))
        val fall = i == Figure.ADA; val at = need * 0.55f; val lie = Deed.Trip.long
        val u = if (!fall) t / need else if (t < at) t / need else if (t < at + lie) 0.55f + 0.10f * min(1f, (t - at) / 0.2f) else 0.65f + (t - at - lie) / need
        if (fall && t >= at && t < at + lie) { deed[i] = Deed.Trip; since[i] = t - at } else if (deed[i] == Deed.Trip) deed[i] = null
        if (u < 1f) { move(i, 1f - max(0f, u)); if (t < 0f) look(i, ex - x[i], ez - z[i]) else look(i, -goX[i], -goZ[i]); return }
        move(i, 0f); look(i, ex - x[i], ez - z[i]); val after = t - need - (if (fall) lie - 0.10f * need else 0f)
        when (i) {
            Figure.BRAM -> { if (after < Deed.Stretch.long) { deed[i] = Deed.Stretch; since[i] = after } else end(i, SOON) }
            Figure.CORA, Figure.ADA -> { hello[i] = i == Figure.CORA && after < 1.7f; if (after > 1.8f) end(i, SOON) }
            else -> if (after > 0.4f) end(i, SOON)
        }
    }

    companion object {
        const val N = 7
        /** Seconds of standing before anything begins; between two beginnings; before the same climber begins again, after a piece and after an interruption. */
        const val STILL = 3f; const val LULL = 0.9f; const val PAUSE = 4.5f; const val SOON = 1.5f
        /** At it at once: the others stand, or nothing would stand out. How many pieces follow each other, and the quiet after them, s. The camp's show has [SHOW]. */
        const val BUSY = 2; const val FEW = 2; const val QUIET = 3.0f; const val SHOW = 4
        /** How near two must stand for a piece together, m; how fast they go to each other, m/s. */
        const val NEAR = 0.055f; const val STROLL = 0.045f; const val QUICK = 0.12f
    }
}

/**
 * The hint without a card: while a rope is wanted, now and then one of them points at the place it should go to, a different one
 * each time, and the others look there. The place is held for as long as the arm is up. No allocation.
 */
internal class Hint {
    /** Who points now, or -1, and for how long already, s. */
    var who = -1; private set
    var since = 0f; private set
    private var wait = FIRST; private var turn = 0

    /** [wanted]: there is a place to point at. True in the frame in which one begins: take note of the place then. */
    fun step(dt: Float, wanted: Boolean, p: Pastime): Boolean {
        if (who >= 0) { since += dt; if (!wanted || !p.free[who] || since > LONG) { who = -1; wait = AGAIN }; return false }
        if (!wanted) { wait = FIRST; return false }
        wait -= dt; if (wait > 0f) return false
        // Whoever is not at something; if all are, the next to be done.
        for (k in 0 until Pastime.N) { val i = (k + turn) % Pastime.N; if (p.free[i] && !p.busy(i) && p.stood(i) > 0.5f) { who = i; since = 0f; turn = i + 1; return true } }
        return false
    }
    /** Whether [id] looks there too: one after the other, and not to the very end. */
    fun follows(id: Int) = who >= 0 && id != who && since > 0.35f + 0.09f * id && since < LONG - 0.3f

    private companion object { /** Seconds: before the first, between two, how long an arm stays up. */ const val FIRST = 1.2f; const val AGAIN = 6.5f; const val LONG = 2.8f }
}
