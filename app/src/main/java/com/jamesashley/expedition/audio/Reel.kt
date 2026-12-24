package com.jamesashley.expedition.audio

/** One opened way to the speaker: an AudioTrack ([MusicOut]), or a made-up one in a test. Any of it may throw once it is broken. */
internal interface Outlet {
    /** Frames it holds ahead. */
    val depth: Int
    /** Frames played so far. */
    val played: Int
    val gaps: Int
    fun volume(v: Float)
    fun play()
    fun pause()
    /** Waits for room and takes [n] samples; how many it took, below 0 when it is broken. */
    fun write(x: FloatArray, n: Int): Int
    fun close()
}

/**
 * Keeps an [Outlet] fed with the [band], for as long as [go]; while not [open] all stands still, sounds too ([hold]). When the
 * outlet fails (the headset slept, the sound went elsewhere) it is closed and a new one made after a short wait, then after longer
 * ones; the music goes on from where the band is, which is about where it would have been: what was lost was in the buffer. After
 * [TRIES] in a row it is quiet until the game has stood still and goes on again. Plain Kotlin: [clock] in nanoseconds, [sleep] in ms.
 */
internal class Reel(
    private val band: Band, private val make: () -> Outlet, private val go: () -> Boolean, private val open: () -> Boolean, private val level: () -> Float,
    private val hold: (Boolean) -> Unit, private val log: (String) -> Unit, private val clock: () -> Long = System::nanoTime, private val sleep: (Long) -> Unit = Thread::sleep,
) {
    private val out = FloatArray(Fader.BLOCK * 2)
    /** Failures since it last played for [WELL] seconds. */
    private var failed = 0

    fun run() {
        while (go()) {
            if (!rest(0)) return // no outlet is made while nobody would hear it
            val to = runCatching(make).onFailure { log("music: no output ($it)") }.getOrNull()
            if (to != null) { val why = runCatching { feed(to) }.getOrElse { "$it" }; runCatching { to.close() }; if (!go()) return; log("music: the output failed ($why)") }
            if (++failed < TRIES) { if (!rest(FIRST_MS shl (failed - 1).coerceAtMost(4))) return; continue }
            log("music: no output after $failed tries, quiet until the game has stood still")
            while (go() && open()) { hold(false); sleep(IDLE_MS) }
            failed = 0
        }
    }

    /** Waits [ms], and then until the game goes on; without music the sounds must still stop under the menu. False: it is all over. */
    private fun rest(ms: Long): Boolean {
        val from = clock()
        while (go()) { val o = open(); hold(!o); if (o && clock() - from >= ms * 1_000_000L) return true; sleep(IDLE_MS) }
        return false
    }

    /** Until [go] ends, or [to] breaks: why. */
    private fun feed(to: Outlet): String {
        val fader = Fader(); val depth = to.depth; log("music: ${depth * 1000L / RATE} ms ahead")
        var playing = false; var sum = 0L; var worst = 0L; var blocks = 0; var well = 0L
        var written = 0; var full = false; var left = depth; var at = clock()
        while (go()) {
            val o = open(); hold(!o)
            val now = clock(); to.volume(fader.step(o, level(), ((now - at) / 1e9f).coerceAtMost(0.05f))); at = now
            if (!o) {
                if (fader.shut) { if (playing) { to.pause(); playing = false; log("music: stands still") }; sleep(IDLE_MS) } else sleep(4)
                continue
            }
            if (!playing) { to.play(); playing = true; full = false; log("music: plays") }
            val t0 = clock()
            band.render(out, Fader.BLOCK)
            val took = clock() - t0; sum += took; if (took > worst) worst = took
            // What is left to play when the next block is ready: the least of it says how near a gap was.
            val ahead = written - to.played
            if (full) left = minOf(left, ahead) else if (ahead > depth * 3 / 4) full = true
            if (++blocks == LOG_EVERY) {
                log("music: a block of %.1f ms takes %.2f ms, worst %.2f; at least %d ms were left to play; ${to.gaps} gaps so far".format(Fader.BLOCK * 1000f / RATE, sum / 1e6 / blocks, worst / 1e6, left * 1000L / RATE))
                sum = 0; worst = 0; blocks = 0; left = depth
            }
            val n = to.write(out, out.size)
            if (n <= 0) return "it took no block: $n" // 0 as well: it should have waited for room, and would be asked again at once, for ever
            written += n / 2; well += Fader.BLOCK; if (well > WELL * RATE) failed = 0
        }
        return ""
    }

    companion object {
        /** Outlets that fail one after the other before it gives up; ms before the second, then twice as long each time, 6.4 s at the most. */
        const val TRIES = 8
        const val FIRST_MS = 400L
        /** Seconds an outlet must have played to count as sound. */
        const val WELL = 5L
        const val IDLE_MS = 40L
        private const val LOG_EVERY = 2600 // about half a minute
    }
}
