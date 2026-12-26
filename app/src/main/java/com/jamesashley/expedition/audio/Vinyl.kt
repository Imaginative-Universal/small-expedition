package com.jamesashley.expedition.audio

import android.content.res.AssetManager
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.util.Log
import com.jamesashley.expedition.kit.Kit
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt

/** The recordings in the app's assets, under `music/`. */
internal class Vinyl(private val assets: AssetManager) : Shelf {
    override fun open(r: Record): Groove = Decoding(assets, r)

    companion object {
        /** Plays every recording into its second round, unheard and as fast as it is decoded: the log says how the joins lie. For tests on the emulator. */
        fun check(assets: AssetManager) = Record.values().filter { it != Record.None }.forEach { r -> Thread({
            val g = Vinyl(assets).open(r); val b = FloatArray(4096 * 2); var n = 0L; val till = System.nanoTime() + 120_000_000_000L; val whole = r.frames + 2L * Record.EXTRA
            while (n < whole && !g.broken && System.nanoTime() < till) { val k = g.read(b, 4096); n += k; if (k == 0) Thread.sleep(5) }
            g.close(); Log.i(Kit.TAG, "record: $r checked, $n of $whole frames" + if (g.broken) ", BROKEN" else "")
        }, "record check").start() }
    }
}

/**
 * Decodes [r] on a thread of its own, [AHEAD] frames ahead, and nothing more is kept of it: two minutes would be 20 MB. Each round is
 * decoded anew from the file's beginning and what lies before [Record.back] thrown away, so that no seek has to land on a sample.
 * What the file has after its end is compared with where the next round begins, once: `off by 0` in the log says the join is where it was cut.
 */
private class Decoding(private val assets: AssetManager, private val r: Record) : Groove {
    private val ring = ShortArray(AHEAD * 2)
    /** Frames put in and taken out, ever: one thread writes each. */
    @Volatile private var put = 0L
    @Volatile private var took = 0L
    @Volatile private var over = false
    @Volatile override var broken = false; private set
    private val end = ShortArray(Record.EXTRA); private var ends = 0; private val begin = ShortArray(Record.EXTRA); private var begins = 0

    init { Thread({ runCatching { var round = 0; while (!over) round(round++) }.onFailure { if (!over) { broken = true; Log.e(Kit.TAG, "record: $r failed", it) } } }, "record").apply { isDaemon = true; start() } }

    override fun read(to: FloatArray, frames: Int): Int {
        val n = minOf(put - took, frames.toLong()).toInt(); if (n <= 0) return 0
        var j = (took % AHEAD).toInt() * 2
        for (i in 0 until n * 2) { to[i] = ring[j] / 32768f; if (++j == ring.size) j = 0 }
        took += n; return n
    }
    override fun close() { over = true }

    /** The file once, from its beginning; from the second time on only what lies after [Record.back] is kept. */
    private fun round(k: Int) {
        val t0 = System.nanoTime(); val x = MediaExtractor(); var codec: MediaCodec? = null
        try {
            assets.openFd("music/${r.file}.ogg").use { x.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            val f = x.getTrackFormat(0); x.selectTrack(0)
            check(f.getInteger(MediaFormat.KEY_SAMPLE_RATE) == RATE && f.getInteger(MediaFormat.KEY_CHANNEL_COUNT) == 2) { "$f" }
            val c = MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME)!!); codec = c
            c.configure(f, null, null, 0); c.start()
            val info = MediaCodec.BufferInfo(); val from = if (k == 0) 0 else r.back; var at = 0; var fed = false; var said = false
            val last = r.frames + if (k == 0) Record.EXTRA else 0
            while (!over && at < last) {
                if (!fed) { val i = c.dequeueInputBuffer(0); if (i >= 0) { val n = x.readSampleData(c.getInputBuffer(i)!!, 0); if (n < 0) { c.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); fed = true } else { c.queueInputBuffer(i, 0, n, x.sampleTime, 0); x.advance() } } }
                val o = c.dequeueOutputBuffer(info, WAIT_US); if (o < 0) continue
                val s = c.getOutputBuffer(o)!!.order(ByteOrder.nativeOrder()).asShortBuffer(); s.position(info.offset / 2); val n = info.size / 4
                for (i in 0 until n) {
                    val l = s.get(); val rr = s.get(); val here = at + i
                    if (here >= r.frames) { if (ends < end.size) end[ends++] = l }
                    else if (here >= from) { if (!room()) return; val j = (put % AHEAD).toInt() * 2; ring[j] = l; ring[j + 1] = rr; put++ }
                    if (k == 1 && here >= r.back && begins < begin.size) begin[begins++] = l
                }
                at += n; c.releaseOutputBuffer(o, false)
                if (!said && at > from) { said = true; Log.i(Kit.TAG, "record: $r round $k is ready after ${(System.nanoTime() - t0) / 1_000_000} ms") }
                if (k == 1 && begins == begin.size) { begins++; Log.i(Kit.TAG, "record: $r goes round, ${join()}") }
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
            }
            if (!over && at < r.frames) error("ends at $at, not ${r.frames}")
        } finally { runCatching { codec?.stop() }; codec?.release(); x.release() }
    }

    /** Waits until there is room for a frame. False: nobody listens any more. */
    private fun room(): Boolean { while (put - took >= AHEAD) { if (over) return false; Thread.sleep(NAP_MS) }; return !over }

    /** By how many frames the next round lies beside what the file has after its end. */
    private fun join(): String {
        var best = 0; var most = -2.0; val n = minOf(ends, begin.size) - 2 * SIDE; if (n < 1000) return "not compared: $ends frames"
        for (d in -SIDE..SIDE) { var ab = 0.0; var aa = 1.0; var bb = 1.0; for (i in 0 until n) { val a = end[i + SIDE].toDouble(); val b = begin[i + SIDE + d].toDouble(); ab += a * b; aa += a * a; bb += b * b }
            val c = ab / sqrt(aa * bb); if (c > most) { most = c; best = d } }
        return "off by ${abs(best)} frames, alike %.3f".format(most)
    }

    private companion object {
        /** Frames decoded ahead: 8 s. To come back to a round's beginning took 1 s on the emulator, and the headset is slower. */
        const val AHEAD = RATE * 8
        const val WAIT_US = 10_000L; const val NAP_MS = 200L; const val SIDE = 600
    }
}
