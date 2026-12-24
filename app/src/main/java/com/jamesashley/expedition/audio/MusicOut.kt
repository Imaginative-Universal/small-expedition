package com.jamesashley.expedition.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Process
import android.util.Log
import com.jamesashley.expedition.kit.Kit

/**
 * Carries the [Band] to the speaker: one stereo AudioTrack fed by its own thread, [Fader.AHEAD] frames ahead, so that a late block
 * is not heard; loudness is set on the track itself, so a duck does not wait for what is already in the buffer. It falls silent and
 * stands still while [Kit.paused] or [Kit.away], and when nobody has called [feed] for [LOST] seconds (the scene is gone), and goes
 * on from the same note; [hold] is told, so that the sounds do the same. [stop] ends it.
 */
internal class MusicOut(private val hold: (Boolean) -> Unit) : Player {
    private val band = Band()
    private var tuned = false
    private var running = false
    /** Which thread may go on: one that was stopped never comes back to life when the next begins. */
    @Volatile private var turn = 0
    @Volatile private var fed = 0L
    @Volatile private var level = 0f
    private var thread: Thread? = null

    override val pass get() = band.pass
    /** Earlier by what is still in the buffer. */
    override fun cue(wait: Float, hush: Float) = band.cue((wait - Fader.AHEAD_S).coerceAtLeast(0f), hush)
    override fun strike(p: Piece?, wait: Float) = band.strike(p, wait - Fader.AHEAD_S)
    override fun feed(gains: FloatArray, level: Float) { band.want(gains); this.level = level; fed = System.nanoTime() }

    /** At any time, again and again. */
    @Synchronized fun start() {
        if (running) return
        val old = thread
        running = true; fed = System.nanoTime(); val mine = ++turn
        thread = Thread({
            runCatching { old?.join(1000) } // one that was just stopped must let go of the band first
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            runCatching { loop(mine) }.onFailure { Log.e(Kit.TAG, "music: failed", it) }
        }, "music").apply { isDaemon = true; start() }
    }

    @Synchronized fun stop() { running = false; turn++ }

    /** Whether the game goes on. */
    private fun open() = !Kit.paused && !Kit.away && System.nanoTime() - fed < LOST * 1_000_000_000L

    private fun loop(mine: Int) {
        val t0 = System.nanoTime()
        if (!tuned) { band.tune(); tuned = true }
        Log.i(Kit.TAG, "music: ready in ${(System.nanoTime() - t0) / 1_000_000} ms")
        val track = runCatching { track() }.onFailure { Log.w(Kit.TAG, "music: no AudioTrack ($it)") }.getOrNull()
        try { if (track != null) play(track, mine) } finally { runCatching { track?.pause(); track?.flush(); track?.release() } }
        while (turn == mine) { hold(!open()); Thread.sleep(IDLE_MS) } // without music the sounds must still stop under the menu
    }

    private fun track(): AudioTrack {
        val least = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_FLOAT)
        return AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
            .setBufferSizeInBytes(maxOf(least, Fader.AHEAD * BYTES))
            .setTransferMode(AudioTrack.MODE_STREAM).build().also { it.setVolume(0f); Log.i(Kit.TAG, "music: ${it.bufferSizeInFrames * 1000 / RATE} ms ahead") }
    }

    private fun play(track: AudioTrack, mine: Int) {
        val out = FloatArray(Fader.BLOCK * 2); val fader = Fader(); val depth = track.bufferSizeInFrames
        var playing = false; var sum = 0L; var worst = 0L; var blocks = 0
        var written = 0; var full = false; var left = depth
        var at = System.nanoTime()
        while (turn == mine) {
            val open = open(); hold(!open)
            val now = System.nanoTime(); track.setVolume(fader.step(open, level, ((now - at) / 1e9f).coerceAtMost(0.05f))); at = now
            if (!open) {
                if (fader.shut) { if (playing) { track.pause(); playing = false; Log.i(Kit.TAG, "music: stands still") }; Thread.sleep(IDLE_MS) } else Thread.sleep(4)
                continue
            }
            if (!playing) { track.play(); playing = true; full = false; Log.i(Kit.TAG, "music: plays") }
            val t0 = System.nanoTime()
            band.render(out, Fader.BLOCK)
            val took = System.nanoTime() - t0; sum += took; if (took > worst) worst = took
            // What is left to play when the next block is ready: the least of it says how near a gap was.
            val ahead = written - track.playbackHeadPosition
            if (full) left = minOf(left, ahead) else if (ahead > depth * 3 / 4) full = true
            if (++blocks == LOG_EVERY) {
                Log.i(Kit.TAG, "music: a block of %.1f ms takes %.2f ms, worst %.2f; at least %d ms were left to play; ${track.underrunCount} gaps so far".format(Fader.BLOCK * 1000f / RATE, sum / 1e6 / blocks, worst / 1e6, left * 1000L / RATE))
                sum = 0; worst = 0; blocks = 0; left = depth
            }
            val n = track.write(out, 0, out.size, AudioTrack.WRITE_BLOCKING)
            if (n < 0) { Log.w(Kit.TAG, "music: the track refused a block ($n)"); break }
            written += n / 2
        }
    }

    private companion object {
        const val BYTES = 8
        const val LOST = 6
        const val IDLE_MS = 40L
        const val LOG_EVERY = 2600 // about half a minute
    }
}
