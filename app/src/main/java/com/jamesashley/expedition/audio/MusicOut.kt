package com.jamesashley.expedition.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import com.jamesashley.expedition.kit.Kit
import kotlin.math.exp

/**
 * Carries the [Band] to the speaker: one stereo AudioTrack fed by its own thread. It falls silent and stands still while
 * [Kit.paused] or [Kit.away], and when nobody has called [feed] for [LOST] seconds (the scene is gone), and goes on from the same
 * note. [stop] ends it. The band is ready when [start] is called.
 */
internal class MusicOut(private val band: Band) {
    @Volatile private var running = false
    @Volatile private var fed = 0L
    private var thread: Thread? = null

    /** Once a frame while there is a scene. */
    fun feed(gains: FloatArray, level: Float) { band.want(gains); band.level = level; fed = System.nanoTime() }

    /** Off the main thread: it may wait for an older one to end. */
    fun start() {
        if (running) return
        runCatching { thread?.join(1000) } // one that was just stopped must let go of the band first
        running = true; fed = System.nanoTime()
        thread = Thread({ loop() }, "music").apply { isDaemon = true; priority = Thread.MAX_PRIORITY - 2; start() }
    }

    fun stop() { running = false }

    private fun loop() {
        val track = runCatching {
            val least = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_FLOAT)
            AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
                .setBufferSizeInBytes(maxOf(least, AHEAD * BYTES)) // deep: music may be late, never broken
                .setTransferMode(AudioTrack.MODE_STREAM).build()
        }.onFailure { Log.w(Kit.TAG, "music: no AudioTrack ($it)") }.getOrNull() ?: run { running = false; return }
        val out = FloatArray(BLOCK * 2)
        var gate = 0f; var playing = false; var sum = 0L; var worst = 0L; var blocks = 0
        runCatching {
            while (running) {
                val open = !Kit.paused && !Kit.away && System.nanoTime() - fed < LOST * 1_000_000_000L
                if (!open && gate == 0f) {
                    if (playing) { track.pause(); playing = false; Log.i(Kit.TAG, "music: stands still") }
                    Thread.sleep(40); continue
                }
                if (!playing) { track.play(); playing = true; Log.i(Kit.TAG, "music: plays") }
                val t0 = System.nanoTime()
                band.render(out, BLOCK)
                val g0 = gate
                gate += ((if (open) 1f else 0f) - gate) * GATE; if (!open && gate < 0.002f) gate = 0f
                for (i in 0 until BLOCK) { val g = g0 + (gate - g0) * (i + 1) / BLOCK; out[i * 2] *= g; out[i * 2 + 1] *= g }
                val took = System.nanoTime() - t0; sum += took; if (took > worst) worst = took
                if (++blocks == LOG_EVERY) {
                    Log.i(Kit.TAG, "music: a block of %.1f ms takes %.2f ms, worst %.2f; ${track.underrunCount} gaps so far".format(BLOCK * 1000f / RATE, sum / 1e6 / blocks, worst / 1e6))
                    sum = 0; worst = 0; blocks = 0
                }
                if (track.write(out, 0, out.size, AudioTrack.WRITE_BLOCKING) < 0) { Log.w(Kit.TAG, "music: the track refused a block"); break }
            }
        }.onFailure { Log.e(Kit.TAG, "music: failed", it) }
        running = false
        runCatching { track.pause(); track.flush(); track.release() }
    }

    private companion object {
        const val BLOCK = 512
        const val AHEAD = 4096
        const val BYTES = 8
        const val LOST = 6
        const val LOG_EVERY = 2600 // about half a minute
        val GATE = 1f - exp(-BLOCK / (0.05f * RATE))
    }
}
