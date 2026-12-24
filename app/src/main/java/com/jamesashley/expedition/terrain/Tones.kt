package com.jamesashley.expedition.terrain

import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Sky

/** The light of each expedition, painted on the mountain in four flat bands (design/art-bible.md, section 3). */
object Tones {
    const val LIGHT = 0; const val MID = 1; const val SHADE = 2; const val DEEP = 3

    /** Toward the light, unit, in the mountain's frame. */
    fun toward(sky: Sky): P3 = when (sky) {
        Sky.Dawn -> P3(0.80f, 0.35f, 0.49f); Sky.Noon -> P3(0.45f, 0.74f, 0.50f); Sky.Dusk -> P3(-0.80f, 0.35f, 0.49f)
        Sky.Night -> P3(-0.35f, 0.85f, 0.40f); Sky.Storm -> P3(0f, 0.95f, 0.31f)
    }.unit()

    private val rock = arrayOf(
        floatArrayOf(1.60f, 0.70f, 0.55f, 0.66f, 0.46f, 0.50f, 0.30f, 0.26f, 0.36f, 0.15f, 0.13f, 0.20f),
        floatArrayOf(0.84f, 0.80f, 0.78f, 0.50f, 0.50f, 0.52f, 0.25f, 0.28f, 0.33f, 0.12f, 0.14f, 0.18f),
        floatArrayOf(1.75f, 0.62f, 0.42f, 0.62f, 0.40f, 0.50f, 0.26f, 0.21f, 0.36f, 0.12f, 0.10f, 0.20f),
        floatArrayOf(0.22f, 0.30f, 0.50f, 0.11f, 0.15f, 0.28f, 0.06f, 0.08f, 0.17f, 0.035f, 0.045f, 0.10f),
        floatArrayOf(0.56f, 0.58f, 0.58f, 0.38f, 0.41f, 0.43f, 0.24f, 0.27f, 0.30f, 0.14f, 0.16f, 0.19f))
    private val snow = arrayOf(
        floatArrayOf(1.00f, 0.86f, 0.82f, 0.86f, 0.62f, 0.70f, 0.42f, 0.42f, 0.66f, 0.252f, 0.252f, 0.396f),
        floatArrayOf(1.00f, 1.00f, 1.00f, 0.62f, 0.72f, 0.86f, 0.32f, 0.43f, 0.62f, 0.192f, 0.258f, 0.372f),
        floatArrayOf(1.00f, 0.74f, 0.55f, 0.92f, 0.46f, 0.40f, 0.34f, 0.28f, 0.54f, 0.204f, 0.168f, 0.324f),
        floatArrayOf(0.30f, 0.42f, 0.66f, 0.16f, 0.24f, 0.44f, 0.07f, 0.11f, 0.24f, 0.042f, 0.066f, 0.144f),
        floatArrayOf(0.80f, 0.84f, 0.87f, 0.56f, 0.62f, 0.67f, 0.36f, 0.42f, 0.48f, 0.216f, 0.252f, 0.288f))

    /** What the paint's linear red, green and blue ([channel] 0..2) are multiplied by, for a face of paint [paint] in band [band]. */
    fun of(sky: Sky, paint: Int, band: Int, channel: Int): Float =
        (if (paint == RockMesh.SNOW || paint == RockMesh.ICE) snow else rock)[sky.ordinal][band * 3 + channel] * if (paint == RockMesh.PINE) 0.62f else 1f

    internal fun band(d: Float) = if (d >= 0.60f) LIGHT else if (d >= 0.20f) MID else if (d >= -0.50f) SHADE else DEEP
}
