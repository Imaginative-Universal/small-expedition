package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.scene.smooth
import kotlin.math.sqrt

/**
 * The light on the find when they hold it up at the summit. Colours are opaque and nothing glows, so it is made the other way about: for two
 * seconds all round it steps back, the find shows its own colours whole, and paper rays stand behind it.
 */
internal object Praise {
    /** How much darker the rest is. */ const val BACK = 0.45f
    /** Seconds of the scene's clock: when it is large in their hands, how long the light comes, stays and goes. */
    const val FROM = 0.35f; const val COME = 0.30f; const val STAY = 2.0f; const val GO = 0.5f
    /** How much of it there is [t] seconds into the scene. */
    fun at(t: Float) = smooth((t - FROM) / COME) * (1f - smooth((t - FROM - COME - STAY) / GO))
    /** How far a thing stands outside the light, 0 whoever holds the find .. 1. */
    fun away(x: Float, y: Float, z: Float) = smooth((sqrt(x * x + y * y + z * z) - 0.030f) / 0.060f)
}
