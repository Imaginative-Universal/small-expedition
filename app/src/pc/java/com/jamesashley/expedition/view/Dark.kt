@file:JvmName("DarkKt")

package com.jamesashley.expedition.view

import com.jamesashley.expedition.sim.Sky
import com.jamesashley.expedition.terrain.Tones
import kotlin.math.abs
import kotlin.math.pow

/** How far a colour in four bytes is from the same in floats, in steps of 255 as the eye gets them (sRGB), over every paint, band and sky of the eight levels. */
fun main() {
    fun seen(v: Float) = 255 * (if (v <= 0.0031308f) 12.92f * v else 1.055f * v.pow(1 / 2.4f) - 0.055f)
    for (sky in Sky.values()) { var most = 0f; var what = ""; for (level in 1..8) { val t = Tint().set(sky, level); for (i in t.rgb.indices) for (k in floatArrayOf(0.82f, 1f)) { val v = (t.rgb[i] * k).coerceIn(0f, 1f); val d = abs(seen(v) - seen((v * 255f + 0.5f).toInt() / 255f)); if (d > most) { most = d; what = "${Paint.values()[i / 12]} band ${i / 3 % 4} channel ${i % 3} of level $level, %.4f".format(v) } } }; println("$sky: at most %.1f of 255, $what".format(most)) }
}
