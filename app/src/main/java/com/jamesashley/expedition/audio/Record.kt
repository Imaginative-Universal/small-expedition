package com.jamesashley.expedition.audio

import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/**
 * The recorded music (design/sound-sheet.md, "Recordings"): what plays while they climb. They play at the title too, and after a summit's own bars. The [Band] keeps every
 * [Piece], the song of the seven and Hob in the storm, and plays in a recording's place where that cannot be had. Made by tools/music/cut_loops.py, which prints [frames] and [back]:
 * a recording plays from its beginning to [frames] and goes on from [back], again and again. [lufs]: how loud it is heard at gain 1;
 * the band is -29, the wind and the voices about -27 (production/listen/loudness.md).
 */
internal enum class Record(val file: String, val frames: Int, val back: Int, val lufs: Float) {
    None("", 0, 0, 0f),
    Day("climb-day", 3377929, 731887, -25f), Alps("alps", 3687607, 175343, -25f), Himalaya("himalaya", 3461959, 562159, -25f),
    Night("night", 4495380, 801519, -27f), Storm("storm", 3558363, 427759, -28f), Home("way-home", 4191535, 222447, -26f);

    /** From the file's samples to what is heard. */
    val gain = 10f.pow((lufs - FILE_LUFS) / 20f)

    companion object {
        /** Frames in a file after [frames]: the same music as after [back], to compare. */
        const val EXTRA = 8192
        /** For the mountains of Free Climb by day, in turn, until each range has its own. The expeditions have had [Day] all along: it comes last. */
        val DAYS = arrayOf(Alps, Himalaya, Day)
    }
}

/** How loud every file is made. */
private const val FILE_LUFS = -20f

/** One recording being played, from its beginning; it goes round by itself. Read by the music's thread, which never waits for it. */
internal interface Groove {
    /** Puts the next frames (left, right, ...) into [to], [frames] at the most; how many there were, 0 while it is not ready. */
    fun read(to: FloatArray, frames: Int): Int
    /** It cannot be played. */
    val broken: Boolean
    fun close()
}

/** Where the recordings are. Null: there is none of [r]. */
internal fun interface Shelf { fun open(r: Record): Groove? }

/** How the music goes on after a [Player.cue]. */
internal enum class Handover {
    /** All falls silent with the band: something happened. */
    Cut,
    /** The band is silent first; a recording fades away in [Turntable.CROSS] seconds. The next one comes in at the theme's first bar. */
    Wait,
    /** The same, and the band plays on while it fades. */
    Fade,
    /** The next recording, from its beginning, comes in while the last one goes, or the band, which plays on till then. */
    Over,
}

/**
 * Plays the [Record]s into the [Band]'s blocks. Another one comes in while the last one goes, over [CROSS] seconds, as loud together as each alone;
 * the last one waits for the next to be ready. A recording that fails is not asked for again, and [plays] says no, so that the band goes on.
 * Plain Kotlin, one thread; no allocation while it plays.
 */
internal class Turntable(private val shelf: Shelf) {
    /** [x]: 0 not heard yet or no more, 1 all of it. [level] glides to what is wanted; [last]: how loud the last block ended. */
    private class Platter(val r: Record, val groove: Groove, var level: Float) { var x = 0f; var last = 0f; var ready = false }
    private var now: Platter? = null; private var old: Platter? = null; private var anew = false
    private val failed = BooleanArray(Record.values().size)
    private var buffer = FloatArray(0)

    /** Whether [r] is a recording that can be had. */
    fun plays(r: Record) = r != Record.None && !failed[r.ordinal]

    /** What plays now goes, also when the same one is wanted: that begins again. */
    fun next() { anew = true }

    /** Silent, now. */
    fun clear() { now?.groove?.close(); old?.groove?.close(); now = null; old = null; anew = false }

    /** Adds the next [frames] of [want], [level] 0..1 loud, to [out]; [fade] is over all of it. */
    fun mix(want: Record, level: Float, fade: Float, out: FloatArray, frames: Int) {
        val r = if (plays(want)) want else Record.None
        if (old == null && (anew || r != (now?.r ?: Record.None))) {
            anew = false; old = now; now = null
            if (r != Record.None) { val g = shelf.open(r); if (g == null) failed[r.ordinal] = true else now = Platter(r, g, level) }
        }
        if (now == null && old == null) return
        if (buffer.size < frames * 2) buffer = FloatArray(frames * 2)
        val step = frames / RATE.toFloat()
        now?.let { p -> p.level += (level - p.level) * (1f - exp(-step / GLIDE)); if (!play(p, if (p.ready) step / CROSS else 0f, fade, out, frames)) now = null }
        old?.let { p -> if (!play(p, if (now?.ready != false) -step / CROSS else 0f, fade, out, frames) || p.x <= 0f) { p.groove.close(); old = null } }
    }

    /** One block of [p], which comes in or goes by [dx]. False: it is broken, and closed. */
    private fun play(p: Platter, dx: Float, fade: Float, out: FloatArray, frames: Int): Boolean {
        if (p.groove.broken) { failed[p.r.ordinal] = true; p.groove.close(); return false }
        val n = p.groove.read(buffer, frames); if (n > 0) p.ready = true
        p.x = (p.x + dx).coerceIn(0f, 1f); val a = p.last; val b = sin(p.x * HALF_PI) * p.level * p.r.gain * fade; p.last = b
        for (i in 0 until n) { val k = a + (b - a) * i / frames; out[i * 2] += buffer[i * 2] * k; out[i * 2 + 1] += buffer[i * 2 + 1] * k }
        return true
    }

    companion object {
        /** Seconds from one recording to the next. */
        const val CROSS = 2.4f
        /** Seconds, nearly, in which one follows how loud it should be. */
        private const val GLIDE = 0.6f
        private const val HALF_PI = 1.5707964f
    }
}
