package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.P3
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * The six on the long rope from one piece of furniture to the next (design/across-the-room.md, 2). One after another they leap up to it, slide over the gap, leap off on a spot of their own round
 * the landing, turn round and wave the next one on; Evan is last and does not want to; then all cheer to the player. They are as large as it takes to be seen from where the player stands (the
 * farther the larger, [MOST] at most), and shrink to the size of the mountain when the player comes near or [home] is set. The rope and the clock are the caller's: climber number i of the row is on the rope from
 * i times `next` seconds on, for `ride` seconds, as play/Crossing.kt has it, so its sounds fit. Knows nothing of the SDK or of play/Crossing.kt. No allocation in [step]. Main thread only.
 * Example: `slide.begin(cast.figures)` in the frame the rope is tied, and from then on instead of the mountain's own six
 * `slide.step(dt, eye, c.line, Ways.POINTS, c.way.land, clock, c.ride, Across.NEXT); for (f in slide.figures) if (f.visible) draw.add(f)`,
 * where clock is `c.since` while they slide, below 0 before that, and the time since the last landing plus all rides after it.
 */
class Slide(rigs: List<Rig>) {
    val figures: List<Figure> = rigs.take(Crew.N).map { Figure(it) }
    /** How many are across; and who is on the rope and furthest along, -1 for nobody: the camera and the sound may follow. */
    var landed = 0; private set
    var rider = -1; private set
    /** Shrink to the mountain's own size, wherever the player is. */
    var home = false

    private val at = FloatArray(3); private val dir = FloatArray(3); private val off = FloatArray(3 * Crew.N); private val sx = FloatArray(Crew.N); private val sy = FloatArray(Crew.N); private val sz = FloatArray(Crew.N)
    private val big = FloatArray(Crew.N) { Figure.MAN }; private var eye = P3.ZERO; private var t = 0f; private var small = 0f

    /** They set out from where [from], the mountain's own six, stand now, and as large; who is missing there starts from the place of the first. */
    fun begin(from: List<Figure>) {
        val a = from.firstOrNull { it.visible } ?: from.first(); t = 0f; landed = 0; rider = -1; home = false; small = 0f
        for (i in 0 until Crew.N) { val f = from.firstOrNull { it.id == i && it.visible } ?: a; sx[i] = f.x; sy[i] = f.y; sz[i] = f.z; big[i] = f.big }
    }

    /** The point of [rope] at [k], 0..1 of its [n] points, into [at], and the way it runs there into [dir]. */
    private fun point(rope: FloatArray, n: Int, k: Float) {
        val q = k.coerceIn(0f, 1f) * (n - 1); val i = min(q.toInt(), n - 2); val u = q - i; var l = 0f
        for (j in 0..2) { val a = rope[i * 3 + j]; val d = rope[i * 3 + 3 + j] - a; at[j] = a + d * u; dir[j] = d; l += d * d }; l = sqrt(l).coerceAtLeast(1e-4f); for (j in 0..2) dir[j] /= l
    }

    /** [rope]: x, y, z of [points] points as it hangs now, from the old mountain to over [land], where they come down. [clock], [ride], [next]: see above, seconds. */
    fun step(dt: Float, e: P3, rope: FloatArray, points: Int, land: P3, clock: Float, ride: Float, next: Float, fade: Float = 1f) {
        t += dt; if (eye.to(e) > 0.02f) eye = e; small = if (home) min(1f, small + dt / 0.6f) else 0f; val h = soft(small); rider = -1; landed = 0; val o1 = points * 3 - 3
        var wx = rope[o1] - rope[0]; var wz = rope[o1 + 2] - rope[2]; val w = sqrt(wx * wx + wz * wz).coerceAtLeast(0.01f); wx /= w; wz /= w; for (q in 0 until Crew.N) if (clock - next * q >= ride) landed++
        for (q in 0 until Crew.N) { val i = ROW[q]; val f = figures[i]; val own = clock - next * q; val o = i * 3
            // From where they are to be, not from where they were drawn: no frame of the wrong size.
            if (own in 0f..ride) point(rope, points, ease(own / ride)) else { at[0] = if (own < 0f) sx[i] else land.x; at[1] = if (own < 0f) sy[i] else land.y; at[2] = if (own < 0f) sz[i] else land.z }
            val dx = at[0] - e.x; val dy = at[1] - e.y; val dz = at[2] - e.z; val seen = sqrt(dx * dx + dy * dy + dz * dz); val grown = (Figure.MAN * seen / NEAR).coerceIn(Figure.MAN, MOST)
            big[i] += (grown + (Figure.MAN - grown) * h - big[i]) * min(1f, dt / 0.25f); val s = big[i] * 0.001f
            f.tight = true; f.big = big[i]; f.fade = fade; f.clock = t; f.wave = 0f; f.cheer = 0f; f.deed = null; f.pointing = null; f.gazing = null; f.dread = false; f.left = 1f; f.onRope = false; f.state = ClimberState.Wait
            if (own < 0f) { // Waits its turn.
                f.place(sx[i], sy[i], sz[i]); f.faceX = wx; f.faceZ = wz
                if (i == Figure.EVAN && own > -1.6f) { f.deed = Deed.Eek; f.deedT = own + 1.6f; val g = seen.coerceAtLeast(0.1f); f.faceX -= 0.8f * dx / g; f.faceZ -= 0.8f * dz / g }
                else if (own > -0.45f) { f.deed = Deed.Toe; f.deedT = own + 0.45f } else if (q % 2 == 1) f.pointing = land else { f.deed = Deed.Shade; f.deedT = t; f.deedN = i }
                continue }
            if (own < ride) {
                val l = min(1f, own / LEAP); val m = soft(l); val gx = land.x - at[0]; val gz = land.z - at[2]; f.faceX = dir[0]; f.faceZ = dir[2]; f.dread = i == Figure.EVAN; if (rider < 0) rider = i
                // Over the landing a low rope would drag their boots through the top: there they pull them up.
                val low = if (gx * gx + gz * gz < REACH * REACH) max(at[1], land.y + HANGS * s) else at[1]; off[o] = at[0]; off[o + 1] = low - HANGS * s; off[o + 2] = at[2]
                if (l < 1f) { f.cheer = 1f; f.place(sx[i] + (at[0] - sx[i]) * m, sy[i] + (off[o + 1] - sy[i]) * m + 0.010f * big[i] * 4f * l * (1f - l), sz[i] + (at[2] - sz[i]) * m) }
                else { f.state = ClimberState.Zip; f.onRope = true; f.ropeT = own / ride; f.place(at[0], low, at[2]) }
                continue }
            // Off with a leap, onto a ring as wide as they are large.
            val g0 = own - ride; val l = min(1f, g0 / OFF); val m = soft(l); val rx = land.x + (wx * RING[i * 2] + wz * RING[i * 2 + 1]) * s; val rz = land.z + (wz * RING[i * 2] - wx * RING[i * 2 + 1]) * s
            f.place(off[o] + (rx - off[o]) * m, off[o + 1] + (land.y - off[o + 1]) * m + 0.014f * big[i] * 4f * l * (1f - l), off[o + 2] + (rz - off[o + 2]) * m); f.faceX = -wx; f.faceZ = -wz
            if (l < 1f) { f.cheer = 1f; continue }
            val ex = e.x - rx; val ez = e.z - rz; val g = sqrt(ex * ex + ez * ez).coerceAtLeast(0.01f)
            if (landed == Crew.N) { f.gazing = eye; f.faceX = ex; f.faceZ = ez; f.deed = Deed.Hooray; f.deedT = clock - next * (Crew.N - 1) - ride + 0.09f * i; f.deedN = i }
            // Over here, the next one! Whoever has just come does it with both arms, the others with one.
            else { f.faceX = -wx + 0.7f * ex / g; f.faceZ = -wz + 0.7f * ez / g; val c = g0 - OFF; if (c < 1.5f) { f.deed = Deed.Come; f.deedT = c; f.deedN = i } else f.wave = 1f }
        }
        for (f in figures) f.step(dt, e.x, e.y, e.z)
    }
    /** As play/Crossing.kt's `at`: off slowly, and slowly in. */
    private fun ease(u: Float) = (if (u < 0.5f) 2f * u * u else 1f - 2f * (1f - u) * (1f - u)) * 0.6f + u * 0.4f

    companion object {
        /** Their size at the most, times the model's: some 10 cm tall. Up to [NEAR] metres from the eye they have the mountain's size. */
        const val MOST = 4.5f; const val NEAR = 0.75f
        /** The leap to the rope, during the ride's first moments, and off it after the ride, seconds. */
        const val LEAP = 0.28f; const val OFF = 0.34f
        /** From the rope down to the boots of who hangs on it, mm of the model. So near to the landing they pull the boots up, m. */
        private const val HANGS = 26f; private const val REACH = 0.24f
        /** Who goes when. */
        private val ROW = intArrayOf(Figure.DOT, Figure.ADA, Figure.CORA, Figure.FITZ, Figure.BRAM, Figure.EVAN)
        /** By climber, mm of the model: along the way and to its right. */
        private val RING = floatArrayOf(6f, 26f, 34f, -14f, 6f, -26f, 34f, 14f, -14f, -34f, -14f, 34f)
    }
}
