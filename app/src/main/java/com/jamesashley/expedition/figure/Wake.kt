package com.jamesashley.expedition.figure

import kotlin.math.atan2
import kotlin.math.sin

/**
 * The snow behind somebody who slides over a room ([Slide]): balls of it that stay where they were left, sink a little and shrink. Edged in ink, for a room's wall is as pale as snow.
 * Drawn with its climber ([Figure.wake]). No allocation after it is made. Main thread only.
 * Example, once a frame, the rider's boots at (x, y, z), metres, the player's eye over (ex, ez): `wake.step(dt, onTheRope, x, y, z, big, ex, ez)`.
 */
internal class Wake(private val toys: Toys) {
    private val at = FloatArray(MOST * 3); private val age = FloatArray(MOST) { 9f }; private val size = FloatArray(MOST); private val m = FloatArray(MOST * 12); private val mat = Mat(); private var next = 0; private var due = 0f; private var shown = 0
    /** How many are there now. */
    val count get() = shown

    /** [rides]: leaves more of it. [big]: the rider's size. */
    fun step(dt: Float, rides: Boolean, x: Float, y: Float, z: Float, big: Float, ex: Float, ez: Float) {
        due -= dt
        if (rides && due <= 0f) { due = EVERY; val o = next * 3; at[o] = x; at[o + 1] = y; at[o + 2] = z; age[next] = 0f; size[next] = big * (if (next % 2 == 0) 1f else 0.72f); next = (next + 1) % MOST } else if (!rides) due = 0f
        shown = 0
        for (i in 0 until MOST) { if (age[i] >= LASTS) continue; age[i] += dt; val u = (age[i] / LASTS).coerceAtMost(1f); val s = 0.001f * size[i] * (0.55f + 0.45f * soft(u / 0.2f)) * (1f - soft((u - 0.25f) / 0.75f)); if (s < 1e-5f) continue
            val o = shown++ * 12; val p = i * 3; val side = (if (i % 2 == 0) 1f else -1f) * 0.004f * size[i] * u; val px = at[p] + side * sin(i * 1.7f); val pz = at[p + 2]
            mat.one(m, o); m[o + 3] = px; m[o + 7] = at[p + 1] - 0.012f * size[i] * u * u; m[o + 11] = pz; mat.turnY(m, o, atan2(ex - px, ez - pz)); mat.scale(m, o, s, s, s) }
    }
    fun clear() { age.fill(9f); shown = 0; due = 0f }
    fun write(b: Batch, r: Float, g: Float, bl: Float) { for (i in 0 until shown) b.add(toys.puff, m, i * 12, r, g, bl) }

    private companion object { const val MOST = 9; const val EVERY = 0.075f; const val LASTS = 0.62f }
}
