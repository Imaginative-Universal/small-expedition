package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.P3
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * The six on the long rope from one piece of furniture to the next (design/across-the-room.md, 2). One after another they leap up to it, slide over the gap, leap off on a spot of their own round
 * the landing, turn round and wave the next one on; Evan is last and does not want to; then all cheer to the player and [over] is true. They are as large as it takes to be seen from where the player stands
 * ([size]: the farther the larger, [MOST] at most), and shrink to the size of the mountain when the player comes near or [home] is set. The rope is the caller's: a line of points, ends
 * first and last. It should be [CLEAR] metres over the ground at both ends; where it is lower they let go sooner. Knows nothing of the SDK or of play/Crossing.kt. No allocation in [step]. Main thread only.
 * Example: `slide.start(rope, points, from, to)` when the rope is tied, then once a frame `slide.step(dt, eye); for (f in slide.figures) if (f.visible) draw.add(f); if (slide.over) next()`.
 */
class Slide(rigs: List<Rig>) {
    val figures: List<Figure> = rigs.take(Crew.N).map { Figure(it) }
    /** How many are across; who is on the rope or in the leap to it, -1 for nobody; and that one's way, 0..1. For the sounds and the rope's sag. */
    var landed = 0; private set
    var rider = -1; private set
    var along = 0f; private set
    /** Somebody has landed in this frame. */
    var lands = false; private set
    /** All are across and have cheered. */
    var over = false; private set
    /** Shrink to the mountain's own size, wherever the player is. */
    var home = false
    /** Seconds for the whole crossing, from [start] to [over]. */
    var long = 0f; private set

    private val pts = FloatArray(3 * POINTS); private val far = FloatArray(POINTS); private var n = 0; private var from = P3.ZERO; private var to = P3.ZERO; private var t = 0f; private var slides = 1f; private var small = 0f
    private val at = FloatArray(3); private val dir = FloatArray(3); private val off = FloatArray(3 * Crew.N); private val gone = FloatArray(Crew.N) { -1f }; private val big = FloatArray(Crew.N) { Figure.MAN }; private var eye = P3.ZERO

    /** [rope]: x, y, z of [points] points, 2 to [POINTS]; they start on the ground about [from] and land about [to]. */
    fun start(rope: FloatArray, points: Int, from: P3, to: P3) {
        n = points.coerceIn(2, POINTS); rope.copyInto(pts, 0, 0, n * 3); far[0] = 0f
        for (i in 1 until n) { val x = pts[i * 3] - pts[i * 3 - 3]; val y = pts[i * 3 + 1] - pts[i * 3 - 2]; val z = pts[i * 3 + 2] - pts[i * 3 - 1]; far[i] = far[i - 1] + sqrt(x * x + y * y + z * z) }
        this.from = from; this.to = to; t = 0f; landed = 0; rider = -1; along = 0f; over = false; home = false; small = 0f; slides = (far[n - 1] / SPEED).coerceIn(SHORT, LONG); gone.fill(-1f)
        long = FIRST + GAP * (Crew.N - 1) + SULKS + slides + LEAP + OFF + CHEERS
    }
    /** When climber number [q] in the row sets out, seconds after [start]. */
    private fun leaves(q: Int) = FIRST + GAP * q + if (q == Crew.N - 1) SULKS else 0f

    /** The point at [d] metres along the rope into [at], the way it runs there into [dir]. */
    private fun point(d: Float) {
        var i = 1; while (i < n - 1 && far[i] < d) i++; val o = i * 3; val l = (far[i] - far[i - 1]).coerceAtLeast(1e-4f); val k = ((d - far[i - 1]) / l).coerceIn(0f, 1f)
        for (q in 0..2) { val a = pts[o - 3 + q]; val b = pts[o + q]; at[q] = a + (b - a) * k; dir[q] = (b - a) / l }
    }

    fun step(dt: Float, e: P3, fade: Float = 1f) {
        lands = false; if (n < 2) return; t += dt; if (eye.to(e) > 0.02f) eye = e; small = if (home) min(1f, small + dt / 0.6f) else 0f; val h = soft(small)
        val total = far[n - 1]; var wx = to.x - from.x; var wz = to.z - from.z; val w = sqrt(wx * wx + wz * wz).coerceAtLeast(0.01f); wx /= w; wz /= w; rider = -1; var done = 0
        for (q in 0 until Crew.N) { val i = ROW[q]; val f = figures[i]; val own = t - leaves(q); val o = i * 3
            val dx = f.x - e.x; val dy = f.y - e.y; val dz = f.z - e.z; val seen = if (t <= dt) from.to(e) else sqrt(dx * dx + dy * dy + dz * dz)
            val grown = (Figure.MAN * seen / NEAR).coerceIn(Figure.MAN, MOST); val b = grown + (Figure.MAN - grown) * h; big[i] = if (t <= dt) b else big[i] + (b - big[i]) * min(1f, dt / 0.12f); val s = big[i] * 0.001f
            // Their places before and after: a bunch behind the rope's start, a ring round its end, as wide as they are large.
            val sx = from.x + (wx * BUNCH[o] + wz * BUNCH[o + 1]) * s; val sz = from.z + (wz * BUNCH[o] - wx * BUNCH[o + 1]) * s
            val rx = to.x + (wx * RING[o] + wz * RING[o + 1]) * s; val rz = to.z + (wz * RING[o] - wx * RING[o + 1]) * s
            f.tight = true; f.big = big[i]; f.fade = fade; f.clock = t; f.wave = 0f; f.cheer = 0f; f.deed = null; f.pointing = null; f.gazing = null; f.dread = false; f.left = 1f; f.onRope = false; f.state = ClimberState.Wait
            if (own < 0f) { // Waits its turn.
                f.place(sx, from.y, sz); f.faceX = wx; f.faceZ = wz
                if (q == Crew.N - 1 && landed >= Crew.N - 2) { f.deed = Deed.Eek; f.deedT = own + 9f; f.faceX += 0.8f * (e.x - sx) / seen.coerceAtLeast(0.1f); f.faceZ += 0.8f * (e.z - sz) / seen.coerceAtLeast(0.1f) }
                else if (own > -0.45f) { f.deed = Deed.Toe; f.deedT = own + 0.45f } else if (q == 1 || q == 3) f.pointing = to else { f.deed = Deed.Shade; f.deedT = t; f.deedN = i }
                continue }
            if (gone[i] < 0f && own < LEAP + slides) {
                // Up to the rope in a leap, then along it: off slowly, fast, and braked by the boots at the end.
                val k = ((own - LEAP) / slides).coerceIn(0f, 1f); val d = total * (EDGE + (1f - 2f * EDGE) * ease(k)); point(d); val l = min(1f, own / LEAP); val m = soft(l)
                rider = i; along = k; f.faceX = dir[0]; f.faceZ = dir[2]; f.dread = i == Figure.EVAN
                if (l < 1f) { f.cheer = 1f; val hang = at[1] - HANGS * s; f.place(sx + (at[0] - sx) * m, from.y + (hang - from.y) * m + 0.010f * big[i] * 4f * l * (1f - l), sz + (at[2] - sz) * m); continue }
                // Over the landing with the boots on the ground already: that is far enough.
                val gx = to.x - at[0]; val gz = to.z - at[2]
                if (gx * gx + gz * gz > REACH * REACH || at[1] - HANGS * s > to.y) { f.state = ClimberState.Zip; f.onRope = true; f.ropeT = k; f.place(at[0], at[1], at[2]); off[o] = at[0]; off[o + 1] = at[1] - HANGS * s; off[o + 2] = at[2]; continue }
            }
            if (gone[i] < 0f) { gone[i] = 0f; landed++; lands = true } else gone[i] += dt
            val l = min(1f, gone[i] / OFF); val m = soft(l)
            f.place(off[o] + (rx - off[o]) * m, off[o + 1] + (to.y - off[o + 1]) * m + 0.014f * big[i] * 4f * l * (1f - l), off[o + 2] + (rz - off[o + 2]) * m); f.faceX = -wx; f.faceZ = -wz
            if (l < 1f) { f.cheer = 1f; continue }; done++
            val ex = e.x - rx; val ez = e.z - rz; val g = sqrt(ex * ex + ez * ez).coerceAtLeast(0.01f)
            if (landed == Crew.N) { f.gazing = eye; f.faceX = ex; f.faceZ = ez; f.deed = Deed.Hooray; f.deedT = gone[i] + 0.09f * i; f.deedN = i }
            else { f.faceX = -wx + 0.7f * ex / g; f.faceZ = -wz + 0.7f * ez / g; val c = gone[i] - OFF
                // Over there, the next one! Whoever has just come does it with both arms, the others with one.
                if (c < 1.5f) { f.deed = Deed.Come; f.deedT = c; f.deedN = i } else if ((c + i * 0.7f) % 2.4f < 1.4f) f.wave = 1f else { f.deed = Deed.Clap; f.deedT = (c + i * 0.7f) % 2.4f - 1.4f; f.deedN = i } }
        }
        for (f in figures) f.step(dt, e.x, e.y, e.z)
        over = done == Crew.N && t >= long
    }
    private fun ease(k: Float): Float = k * k * (3f - 2f * k) * 0.6f + k * 0.4f

    companion object {
        /** The most points a rope may have. */
        const val POINTS = 64
        /** Their size at the most, times the model's: some 10 cm tall. Up to [NEAR] metres from the eye they have the mountain's size. */
        const val MOST = 4.5f; const val NEAR = 0.75f
        /** The rope's height over the ground at its ends, metres. */
        const val CLEAR = 0.20f
        /** m/s on the rope, and the shortest and longest slide, seconds. */
        const val SPEED = 1.9f; const val SHORT = 0.9f; const val LONG = 2.2f
        /** Until the first leaps; from one to the next; how much longer the last one takes; the leap to the rope and off it; the cheer at the end, seconds. */
        const val FIRST = 0.6f; const val GAP = 0.75f; const val SULKS = 0.7f; const val LEAP = 0.28f; const val OFF = 0.34f; const val CHEERS = 1.4f
        /** From the rope down to the boots of who hangs on it, mm of the model. Which part of the rope at each end nobody uses. */
        private const val HANGS = 26f; /** Nearer than this to the landing they may leap off, m. */ private const val REACH = 0.24f; private const val EDGE = 0.04f
        private val ROW = intArrayOf(Figure.DOT, Figure.ADA, Figure.CORA, Figure.FITZ, Figure.BRAM, Figure.EVAN)
        /** By climber, mm of the model: along the way and to its right; the third is not used. */
        private val BUNCH = floatArrayOf(-4f, 13f, 0f, -34f, 13f, 0f, -14f, -15f, 0f, 6f, -8f, 0f, -44f, -14f, 0f, -26f, 34f, 0f)
        private val RING = floatArrayOf(6f, 26f, 0f, 34f, -14f, 0f, 6f, -26f, 0f, 34f, 14f, 0f, -14f, -34f, 0f, -14f, 34f, 0f)
    }
}
