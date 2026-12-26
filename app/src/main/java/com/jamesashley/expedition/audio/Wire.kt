package com.jamesashley.expedition.audio

import java.util.Locale
import kotlin.math.abs

/**
 * Writes down everything [to] is told, one line each, so that a run can be heard again on the PC with the picture the emulator recorded without
 * sound (tools/studio/soundtrack.sh reads the lines). [ms]: any clock in milliseconds. What slides is written ten times a second at most.
 *
 *   mix: + 12 step_2 0.2130 -0.110 1.020 0 5     stream 12 begins: loudness, side, rate, 1 if it goes round, rank
 *   mix: = 12 0.1000 -0.110 1.020                it is now so loud, there, and so fast
 *   mix: - 12                                    it is cut off
 */
internal class Wire(private val to: Speaker, private val ms: () -> Long, private val log: (String) -> Unit) : Speaker {
    private class Told { var id = 0; var round = false; var at = 0L; var v = 0f; var pan = 0f; var rate = 1f }
    private val told = Array(24) { Told() }; private var next = 0

    override fun ready(sound: Sound) = to.ready(sound)
    override fun play(sound: Sound, volume: Float, pan: Float, rate: Float, gapMs: Long, loop: Boolean, priority: Int): Int {
        val id = to.play(sound, volume, pan, rate, gapMs, loop, priority); if (id == 0) return 0
        // What goes round is kept until it is stopped; of the others the oldest is forgotten.
        for (k in told.indices) { next = (next + 1) % told.size; if (told[next].id == 0 || !told[next].round) break }
        val o = told[next]; o.id = id; o.round = loop; o.at = ms(); o.v = volume; o.pan = pan; o.rate = rate
        log(String.format(Locale.ROOT, "mix: + %d %s %.4f %.3f %.3f %d %d", id, sound.label, volume, pan, rate, if (loop) 1 else 0, priority)); return id
    }
    override fun volume(stream: Int, volume: Float, pan: Float) { to.volume(stream, volume, pan); val o = of(stream) ?: return; tell(o, volume, pan, o.rate) }
    override fun rate(stream: Int, rate: Float) { to.rate(stream, rate); val o = of(stream) ?: return; tell(o, o.v, o.pan, rate) }
    override fun stop(stream: Int) { to.stop(stream); val o = of(stream) ?: return; o.id = 0; log("mix: - $stream") }

    private fun of(stream: Int): Told? { if (stream != 0) for (o in told) if (o.id == stream) return o; return null }
    private fun tell(o: Told, v: Float, pan: Float, rate: Float) {
        val cut = v == 0f && o.v != 0f; val now = ms()
        if (!cut && (now - o.at < EVERY || abs(v - o.v) <= 0.06f * maxOf(v, o.v) && abs(pan - o.pan) < 0.03f && abs(rate - o.rate) < 0.01f)) return
        o.at = now; o.v = v; o.pan = pan; o.rate = rate
        log(String.format(Locale.ROOT, "mix: = %d %.4f %.3f %.3f", o.id, v, pan, rate))
    }
    private companion object { const val EVERY = 100L }
}

/** The same for the music: `mix: cue 1.350 0.500`, `mix: strike MITTEN 1.350` (`none` ends a piece), and, when it changes, `mix: feed` with the level and then each part's. */
internal class WiredPlayer(private val to: Player, private val log: (String) -> Unit) : Player {
    private val was = FloatArray(Part.values().size); private var loud = -1f; private var disc = Record.None; private var turned = 0f
    override fun record(r: Record, gain: Float) { to.record(r, gain); if (r != disc || gain != turned) { disc = r; turned = gain; log(String.format(Locale.ROOT, "mix: record %s %.3f", r.name, gain)) } }
    override val pass get() = to.pass
    override fun cue(wait: Float, hush: Float, over: Handover) { to.cue(wait, hush, over); log(String.format(Locale.ROOT, "mix: cue %.3f %.3f %s", wait, hush, over.name)) }
    override fun strike(p: Piece?, wait: Float) { to.strike(p, wait); log(String.format(Locale.ROOT, "mix: strike %s %.3f", p?.name ?: "none", wait)) }
    override fun feed(gains: FloatArray, level: Float) {
        to.feed(gains, level); var same = level == loud; for (i in was.indices) if (was[i] != gains[i]) same = false
        if (same) return
        loud = level; gains.copyInto(was)
        val s = StringBuilder("mix: feed ").append(String.format(Locale.ROOT, "%.3f", level)); for (g in gains) s.append(String.format(Locale.ROOT, " %.3f", g)); log(s.toString())
    }
}
