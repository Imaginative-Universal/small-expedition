package com.jamesashley.expedition.view

import com.jamesashley.expedition.sim.Sky
import com.jamesashley.expedition.terrain.Tones

/**
 * A rock and a snow of its own for each of the eight expeditions, so that two mountains side by side are told apart at a glance. The
 * terrain's [Tones] say how light each band is under a sky, and that stays: only the colour leans toward one of the poster's
 * paints, at the same luminance, so every contrast the art bible asks for still holds. Free Climb (level 0) has the plain skies.
 */
internal object Looks {
    /** [rock] leans by [much] toward its paint, [snow] by [light], [mid] and [shade] in its bands. */
    private class Look(val rock: Paint, val much: Float, val snow: Paint, val light: Float, val mid: Float, val shade: Float)

    private fun look(level: Int, sky: Sky): Look? = when (level) {
        // 1 is the plain dawn: rose snow on brown and slate; 5 the plain night, ink all over.
        2 -> if (sky == Sky.Noon) Look(Paint.PINE, 0.40f, Paint.PINE, 0f, 0.20f, 0.36f) else null
        3 -> if (sky == Sky.Dusk) Look(Paint.WOOD, 0.52f, Paint.CANVAS, 0.35f, 0.62f, 0.35f) else null
        4 -> if (sky == Sky.Noon) Look(Paint.BLUE, 0.42f, Paint.BLUE, 0f, 0.15f, 0.35f) else null
        6 -> if (sky == Sky.Dawn) Look(Paint.ICE, 0.75f, Paint.ICE, 0.25f, 0.80f, 0.70f) else null
        7 -> if (sky == Sky.Dusk) Look(Paint.PLUM, 0.52f, Paint.SNOW, 0.10f, 0.24f, 0.15f) else null
        8 -> when (sky) { Sky.Storm -> Look(Paint.FELT, 0.90f, Paint.FELT, 0.50f, 0.70f, 0.70f); Sky.Dawn -> Look(Paint.STONE, 0.85f, Paint.YELLOW, 0.22f, 0.50f, 0f); else -> null }
        else -> null
    }

    /** As [Tones.of], for expedition [level]. */
    fun of(level: Int, sky: Sky, paint: Int, band: Int, channel: Int): Float {
        val a = Tones.of(sky, paint, band, channel); val l = look(level, sky) ?: return a
        val white = paint == Paint.SNOW.ordinal; if (!white && paint != Paint.STONE.ordinal) return a
        val to = if (white) l.snow else l.rock; val k = if (!white) l.much else when (band) { Tones.LIGHT -> l.light; Tones.MID -> l.mid; else -> l.shade }
        val own = if (white) Paint.SNOW else Paint.STONE; val r = own.r * Tones.of(sky, paint, band, 0); val g = own.g * Tones.of(sky, paint, band, 1); val b = own.b * Tones.of(sky, paint, band, 2)
        val same = (R * r + G * g + B * b) / (R * to.r + G * to.g + B * to.b); val mine = of(own, channel)
        return ((mine * a) * (1f - k) + of(to, channel) * same * k).coerceAtMost(1f) / mine
    }
    /** The four bands of snow, as [Bank] and the drifts take them. */
    fun snow(level: Int, sky: Sky) = FloatArray(12) { of(level, sky, Paint.SNOW.ordinal, it / 3, it % 3) }

    private fun of(p: Paint, channel: Int) = when (channel) { 0 -> p.r; 1 -> p.g; else -> p.b }
    private const val R = 0.2126f; private const val G = 0.7152f; private const val B = 0.0722f
}
