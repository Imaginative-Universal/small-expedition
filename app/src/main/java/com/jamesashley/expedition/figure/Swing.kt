package com.jamesashley.expedition.figure

import kotlin.math.min
import kotlin.math.sin

/**
 * One link that lags behind what it hangs on: a scarf's, a hood's tip, a lantern on its stick. It springs toward the way
 * it was made to point, as [stiff] as 0..1, and otherwise toward the ground and away from the wind it feels. [quick]: how
 * fast it answers, 1/s; [air]: how much a wind of a metre a second counts against its weight. No allocation.
 */
internal class Swing(private val stiff: Float, private val quick: Float, private val air: Float, private val weight: Float) {
    /** The way it points now, unit, in the mesh's frame. */
    val d = FloatArray(3)
    private val v = FloatArray(3); private val was = FloatArray(3); private val t = FloatArray(3); private val r = FloatArray(3); private val wind = FloatArray(3)
    private var fresh = true

    fun forget() { fresh = true }

    /**
     * Moves it on and turns [bone] of [m]'s twelve floats at [o] after it. ([x], [y], [z]): the way it points in the bone's
     * frame when at rest. [lead]: the link above, which it follows. The wind is (wx, wy, wz) m/s; [size] times the real
     * size, so a figure drawn bigger does not flutter more.
     */
    fun step(mat: Mat, m: FloatArray, o: Int, x: Float, y: Float, z: Float, lead: Swing?, wx: Float, wy: Float, wz: Float, clock: Float, dt: Float, size: Float) {
        mat.way(m, o, x, y, z, r, 0); unit(r, 0)
        wind[0] = wx; wind[1] = wy; wind[2] = wz
        if (!fresh && dt > 1e-4f) for (q in 0..2) wind[q] -= ((m[o + q * 4 + 3] - was[q]) / (dt * size)).coerceIn(-1.2f, 1.2f)
        for (q in 0..2) was[q] = m[o + q * 4 + 3]
        val blow = min(4f, air * (kotlin.math.abs(wind[0]) + kotlin.math.abs(wind[1]) + kotlin.math.abs(wind[2])))
        for (q in 0..2) t[q] = r[q] * stiff + (wind[q] * air).coerceIn(-4f, 4f) * (1f - stiff * 0.6f)
        t[1] -= weight
        // A flag in the wind is never still.
        t[1] += 0.22f * blow * sin(clock * 17f + x * 3f + stiff * 9f) * (1f - stiff)
        unit(t, 0, r[0], r[1], r[2])
        if (lead != null) { for (q in 0..2) t[q] = t[q] * 0.62f + lead.d[q] * 0.38f; unit(t, 0) }
        if (fresh) { t.copyInto(d); v.fill(0f); fresh = false }
        else {
            var left = min(dt, 0.1f)
            while (left > 1e-5f) { // short steps: a spring this quick must not be asked a long question
                val h = min(left, 0.012f); left -= h
                for (q in 0..2) { v[q] += ((t[q] - d[q]) * quick * quick - v[q] * quick * 0.75f) * h; d[q] += v[q] * h }
            }
            unit(d, 0, t[0], t[1], t[2])
        }
        mat.swing(m, o, r, 0, d, 0)
    }
}
