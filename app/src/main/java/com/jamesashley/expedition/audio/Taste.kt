package com.jamesashley.expedition.audio

/**
 * Two bars of the title's music as one short sound: what the volume card plays for the music, which stands still while a card is
 * open. As loud as the title itself: [level] times [peak] is what the band's own samples reach (MusicTest).
 */
internal object Taste : Sound {
    override val label = "theme"
    override val seconds = 3f
    override val peak = 0.6f
    override val level = 0.203f
    override val gapMs = 0L
    override val priority = 9
    override val wobble = 0f
    override val seam = 0f
    override val slot get() = SOUNDS.size - 1

    /** The band's own samples, as loud in each ear as the two sides are. */
    fun raw(): FloatArray {
        val band = Band().apply { tune(); want(Mood().apply { title() }.gains); cue(0f) }
        val b = FloatArray(BLOCK * 2); val out = FloatArray((seconds * RATE).toInt()); var at = 0
        while (at < out.size) {
            band.render(b, BLOCK)
            if (at == 0 && band.busy == 0) continue // it falls silent first, then begins at bar one
            for (i in 0 until BLOCK) if (at < out.size) out[at++] = (b[i * 2] + b[i * 2 + 1]) * 0.5f
        }
        val tail = RATE / 2; for (i in 0 until tail) out[out.size - 1 - i] *= i / tail.toFloat()
        return out
    }

    override fun render(): FloatArray { val x = raw(); var top = 1e-6f; for (v in x) top = maxOf(top, kotlin.math.abs(v)); for (i in x.indices) x[i] *= peak / top; return x }

    private const val BLOCK = 512
}
