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
 * on from the same note; [hold] is told, so that the sounds do the same. A track that fails is replaced ([Reel]). [stop] ends it.
 */
internal class MusicOut(private val hold: (Boolean) -> Unit) : Player {
    /** Where the recordings are; before [start]. Without it the band plays everything. */
    @Volatile var shelf: Shelf? = null
    private val band = Band { shelf?.open(it) }
    private var tuned = false
    private var running = false
    /** Which thread may go on: one that was stopped never comes back to life when the next begins. */
    @Volatile private var turn = 0
    @Volatile private var fed = 0L
    @Volatile private var level = 0f
    private var thread: Thread? = null

    override val pass get() = band.pass
    /** Earlier by what is still in the buffer. */
    override fun cue(wait: Float, hush: Float, over: Handover) = band.cue((wait - Fader.AHEAD_S).coerceAtLeast(0f), hush, over)
    override fun strike(p: Piece?, wait: Float) = band.strike(p, wait - Fader.AHEAD_S)
    override fun record(r: Record, gain: Float) = band.record(r, gain)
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
        Reel(band, ::Track, { turn == mine }, ::open, { level }, hold, { Log.i(Kit.TAG, it) }).run()
    }

    private class Track : Outlet {
        private val track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
            .setBufferSizeInBytes(maxOf(AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_FLOAT), Fader.AHEAD * BYTES))
            .setTransferMode(AudioTrack.MODE_STREAM).build().also { it.setVolume(0f) }
        override val depth = track.bufferSizeInFrames
        override val played get() = track.playbackHeadPosition
        override val gaps get() = track.underrunCount
        override fun volume(v: Float) { track.setVolume(v) }
        override fun play() = track.play()
        override fun pause() = track.pause()
        override fun write(x: FloatArray, n: Int) = track.write(x, 0, n, AudioTrack.WRITE_BLOCKING)
        override fun close() { runCatching { track.pause(); track.flush() }; track.release() }
    }

    private companion object {
        const val BYTES = 8
        const val LOST = 6
    }
}
