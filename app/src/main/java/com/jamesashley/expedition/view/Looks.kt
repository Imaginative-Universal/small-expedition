package com.jamesashley.expedition.view

import com.jamesashley.expedition.sim.Sky
import com.jamesashley.expedition.terrain.Tones

/**
 * A rock and a snow of its own for each of the eight expeditions, so that two mountains side by side are told apart at a glance. The
 * terrain's [Tones] say how light each band is under a sky, and that stays: only the colour leans toward one of the poster's
 * paints, at the same luminance, so every contrast the art bible asks for still holds. A mountain of Free Climb
 * wears one of [FAMILIES] ([key]), drawn by its seed: the next stage's seed is one more, so two in a row never wear the same.
 */
internal object Looks {
    /**
     * [rock] leans by [much] toward its paint, [snow] by [light], [mid] and [shade] in its bands. [lit], if given, is the paint of the rock's sunlit
     * faces and [litMuch] how far they lean to it, [midMuch] the same for the middle band: a warm family in the light and a cool one out of it.
     */
    private class Look(val rock: Paint, val much: Float, val snow: Paint, val light: Float, val mid: Float, val shade: Float, val lit: Paint = rock, val litMuch: Float = much, val midMuch: Float = much)

    private fun look(level: Int, sky: Sky): Look? = when (level) {
        // 1 is the plain dawn: rose snow on brown and slate; 5 the plain night, ink all over.
        2 -> if (sky == Sky.Noon) Look(Paint.PINE, 0.40f, Paint.PINE, 0f, 0.20f, 0.36f) else null
        3 -> if (sky == Sky.Dusk) Look(Paint.WOOD, 0.52f, Paint.CANVAS, 0.35f, 0.62f, 0.35f) else null
        4 -> if (sky == Sky.Noon) Look(Paint.BLUE, 0.42f, Paint.BLUE, 0f, 0.15f, 0.35f) else null
        6 -> if (sky == Sky.Dawn) Look(Paint.ICE, 0.75f, Paint.ICE, 0.25f, 0.80f, 0.70f) else null
        7 -> if (sky == Sky.Dusk) Look(Paint.PLUM, 0.40f, Paint.SNOW, 0.10f, 0.24f, 0.15f, Paint.ROSE, 0.30f, 0.22f) else null
        8 -> when (sky) { Sky.Storm -> Look(Paint.INK, 0.40f, Paint.FELT, 0.50f, 0.60f, 0.50f); Sky.Dawn -> Look(Paint.STONE, 0.85f, Paint.YELLOW, 0.22f, 0.50f, 0f); else -> null }
        else -> if (level >= FREE) FAMILIES[level - FREE] else null
    }
    /** What the colours of [level] are asked by: its number, or for Free Climb the family its seed draws. */
    fun key(level: com.jamesashley.expedition.sim.Level): Int = if (level.id != 0) level.id else FREE + Math.floorMod(level.seed, FAMILIES.size)
    const val FREE = 100
    /** The eight expeditions' families and four of its own, neighbours as unlike as can be; null: the sky's plain colours. A lean, never a light: contrasts stay the sky's. A night takes little more than half of it. */
    private val FAMILIES: Array<Look?> = arrayOf(
        Look(Paint.PINE, 0.45f, Paint.PINE, 0.05f, 0.25f, 0.36f), Look(Paint.PLUM, 0.40f, Paint.SNOW, 0.45f, 0.45f, 0.25f, Paint.ROSE, 0.30f, 0.22f),
        Look(Paint.BLUE, 0.45f, Paint.SNOW, 0.75f, 0.60f, 0.35f), Look(Paint.WOOD, 0.55f, Paint.CANVAS, 0.60f, 0.65f, 0.40f),
        Look(Paint.ICE, 0.95f, Paint.ICE, 0.35f, 0.80f, 0.70f), Look(Paint.BRASS, 0.55f, Paint.YELLOW, 0.20f, 0.30f, 0.10f),
        Look(Paint.PLUM, 0.50f, Paint.YELLOW, 0.25f, 0.30f, 0f, Paint.CANVAS, 0.45f, 0.30f), Look(Paint.FELT, 0.90f, Paint.FELT, 0.80f, 0.80f, 0.70f),
        Look(Paint.RED, 0.30f, Paint.CANVAS, 0.50f, 0.50f, 0.30f), null,
        Look(Paint.PINE, 0.55f, Paint.ROSE, 0.10f, 0.22f, 0.20f, Paint.BLUE, 0.35f, 0.40f), Look(Paint.WOOD, 0.35f, Paint.ICE, 0.45f, 0.60f, 0.45f, Paint.ROSE, 0.35f, 0.30f))
    val families get() = FAMILIES.size

    /** As [Tones.of], for expedition [level]. */
    fun of(level: Int, sky: Sky, paint: Int, band: Int, channel: Int): Float {
        val a = Tones.of(sky, paint, band, channel); val dark = dim(level, sky, paint, band); val l = look(level, sky) ?: return a * dark
        val white = paint == Paint.SNOW.ordinal; if (!white && paint != Paint.STONE.ordinal) return a
        val to = if (white) l.snow else if (band == Tones.LIGHT) l.lit else l.rock; val k = (if (level >= FREE && sky == Sky.Night) 0.6f else 1f) * if (!white) (when (band) { Tones.LIGHT -> l.litMuch; Tones.MID -> l.midMuch; else -> l.much }) else when (band) { Tones.LIGHT -> l.light; Tones.MID -> l.mid; else -> l.shade }
        val own = if (white) Paint.SNOW else Paint.STONE; val r = own.r * Tones.of(sky, paint, band, 0); val g = own.g * Tones.of(sky, paint, band, 1); val b = own.b * Tones.of(sky, paint, band, 2)
        val same = (R * r + G * g + B * b) / (R * to.r + G * to.g + B * to.b); val mine = of(own, channel)
        return dark * ((mine * a) * (1f - k) + of(to, channel) * same * k).coerceAtMost(1f) / mine
    }
    /** The four bands of snow, as [Bank] and the drifts take them. */
    fun snow(level: Int, sky: Sky) = FloatArray(12) { of(level, sky, Paint.SNOW.ordinal, it / 3, it % 3) }

    private fun of(p: Paint, channel: Int) = when (channel) { 0 -> p.r; 1 -> p.g; else -> p.b }
    /**
     * What a sky's rock and snow are darker than [Tones] has them. 8's rock under its storm is blue-black: the ropes, the snow and grey Hob stand out on it.
     * The night of 5, 8 and Free Climb: so that the lantern's pool is what one sees.
     */
    fun dim(level: Int, sky: Sky, paint: Int, band: Int): Float { val rock = paint == Paint.STONE.ordinal; val snow = paint == Paint.SNOW.ordinal
        return if (level == 8 && sky == Sky.Storm && rock) (if (band == Tones.LIGHT) 0.42f else 0.36f) else if (sky == Sky.Night && (level == 5 || level == 8 || level >= FREE) && (rock || snow)) (if (rock) 0.72f else 0.62f) else 1f }
    private const val R = 0.2126f; private const val G = 0.7152f; private const val B = 0.0722f
}
