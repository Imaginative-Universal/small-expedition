package com.jamesashley.expedition.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * The little band: plays every [Part] of the theme live from its notes, on one clock, into stereo blocks. Plain Kotlin; [MusicOut]
 * carries it to the speaker, a script to a file. The game's thread sets [want], [level] and [cue]; one other thread calls [render].
 *
 * Example: `val band = Band().apply { tune() }; band.want(gains); band.render(out, 512)`
 */
internal class Band {
    private val parts = Part.values()
    private val wanted = FloatArray(parts.size)
    private val gain = FloatArray(parts.size)
    /** Written after [wanted], read before it: the other thread sees whole sets. */
    @Volatile private var stamp = 0
    private var read = 0
    /** How loud all of it is, 0..1: the setting times whatever ducks it. */
    @Volatile var level = 1f
    private var loud = 0f; private var fade = 1f
    /** Seconds until the theme starts again from its first bar, or below 0. */
    @Volatile private var again = -1f
    private var waiting = -1f

    private var place = 0L // samples into the pass
    private val passLen = (Theme.PASS * RATE).toLong()
    /** Passes played since the last [cue]. */
    @Volatile var pass = 0; private set
    private val next = IntArray(parts.size)
    private val starts = Array(parts.size) { p -> Array(parts[p].passes.size) { v -> LongArray(parts[p].passes[v].size) { (parts[p].passes[v][it].beat * Theme.BEAT * RATE).toLong() } } }

    private class Voice { var part = -1; var pcm: FloatArray? = null; var table: FloatArray? = null; var bright: FloatArray? = null
        var at = 0.0; var step = 0.0; var at2 = 0.0; var step2 = 0.0; var amp = 0f; var age = 0; var hold = 0; var wait = 0; var env = 0f }
    private val voices = Array(MOST) { Voice() }
    /** How many sound now. */
    var busy = 0; private set

    private class Kept(val midi: Int, val pcm: FloatArray)
    private val kept = arrayOfNulls<Array<Kept>>(Tool.values().size)
    private lateinit var reed: FloatArray; private lateinit var dull: FloatArray; private lateinit var brass: FloatArray

    private var dry = FloatArray(0); private var send = FloatArray(0)
    private val hall = Hall()

    /** Makes the instruments. Slow: for a worker thread, once, before [render]. */
    fun tune() {
        reed = wave(1f, 0.62f, 0.50f, 0.26f, 0.20f, 0.11f, 0.08f, 0.04f)
        dull = wave(1f, 0.30f, 0.10f, 0.03f); brass = wave(1f, 0.75f, 0.55f, 0.34f, 0.20f, 0.11f, 0.06f, 0.03f)
        fun keep(t: Tool, low: Int, high: Int, make: (Int) -> FloatArray) { kept[t.ordinal] = Array((high - low) / EVERY + 1) { Kept(low + it * EVERY, make(low + it * EVERY)) } }
        keep(Tool.Zither, 58, 85, ::zither); keep(Tool.Bass, 46, 70, ::bass); keep(Tool.Box, 73, 97, ::box); keep(Tool.Glass, 85, 94, ::glass)
        kept[Tool.Drum.ordinal] = arrayOf(Kept(52, drum()))
    }

    /** How loud each part should be, by [Part]'s order. */
    fun want(to: FloatArray) { for (i in wanted.indices) wanted[i] = to[i]; stamp++ }

    /** Falls silent now and starts again from the first bar in [wait] seconds. */
    fun cue(wait: Float) { pass = 0; again = wait }

    /** Fills [out] (left, right, left, ...) with the next [frames]. Allocates only when a block is larger than any before. */
    fun render(out: FloatArray, frames: Int) {
        if (dry.size < frames * 2) { dry = FloatArray(frames * 2); send = FloatArray(frames * 2) }
        dry.fill(0f, 0, frames * 2); send.fill(0f, 0, frames * 2)
        if (again >= 0f) { waiting = again; again = -1f }
        read = stamp
        val block = frames / RATE.toFloat()
        if (waiting >= 0f) {
            waiting = maxOf(0f, waiting - block)
            if (waiting == 0f && fade == 0f) { // this block is bar one
                waiting = -1f; place = 0; pass = 0; next.fill(0); fade = 1f
                for (v in voices) v.part = -1
                for (i in gain.indices) gain[i] = wanted[i]
            }
        }
        for (i in parts.indices) gain[i] += (wanted[i] - gain[i]) * (1f - exp(-block / if (wanted[i] > gain[i]) RISE else FALL))
        if (waiting < 0f) start(frames)
        busy = 0
        for (v in voices) if (v.part >= 0) { busy++; play(v, frames) }
        hall.add(send, dry, frames)
        val to = if (waiting >= 0f) 0f else 1f
        val f0 = fade; fade += (to - fade) * (1f - exp(-block / 0.07f)); if (to == 0f && fade < 0.003f) fade = 0f
        val l0 = loud; loud += (level - loud) * (1f - exp(-block / if (level < loud) 0.10f else 0.45f)); if (level == 0f && loud < 0.0005f) loud = 0f
        for (i in 0 until frames) {
            val k = (i + 1f) / frames; val g = MASTER * (l0 + (loud - l0) * k) * (f0 + (fade - f0) * k)
            out[i * 2] = soft(dry[i * 2] * g); out[i * 2 + 1] = soft(dry[i * 2 + 1] * g)
        }
    }

    /** The notes that begin in this block. */
    private fun start(frames: Int) {
        var from = place; var left = frames; var done = 0
        while (left > 0) {
            val n = min(left.toLong(), passLen - from).toInt()
            for (p in parts.indices) {
                val turn = pass % parts[p].passes.size
                val at = starts[p][turn]; val notes = parts[p].passes[turn]
                while (next[p] < at.size && at[next[p]] < from + n) {
                    val k = next[p]++
                    if (gain[p] > 0.02f || wanted[p] > 0.02f) sound(p, notes[k], done + (at[k] - from).toInt().coerceAtLeast(0))
                }
            }
            from += n; left -= n; done += n
            if (from >= passLen) { from = 0; pass++; next.fill(0) }
        }
        place = from
    }

    private fun sound(p: Int, n: Note, wait: Int) {
        // A free voice, or the plucked one nearest its end.
        var v = voices[0]; var most = -1.0
        for (o in voices) { if (o.part < 0) { v = o; break }; val done = o.pcm?.let { o.at / it.size } ?: 0.0; if (done > most) { most = done; v = o } }
        val part = parts[p]
        v.part = p; v.age = 0; v.wait = wait; v.env = 0f; v.at = 0.0; v.at2 = 0.33; v.pcm = null; v.table = null; v.bright = null
        v.hold = (n.len * Theme.BEAT * RATE).toInt(); v.amp = n.vel * part.gain
        when (part.tool) {
            Tool.Reed -> { val hz = hz(n.midi.toFloat()); v.table = reed; v.step = hz * 0.9983 / RATE; v.step2 = hz * 1.0021 / RATE }
            Tool.Horn -> { v.table = dull; v.bright = brass; v.step = hz(n.midi.toFloat()).toDouble() / RATE }
            else -> {
                val set = kept[part.tool.ordinal]!!
                var best = set[0]; for (k in set) if (abs(k.midi - n.midi) < abs(best.midi - n.midi)) best = k
                v.pcm = best.pcm; v.step = 2.0.pow((n.midi - best.midi) / 12.0)
            }
        }
    }

    private fun play(v: Voice, frames: Int) {
        val part = parts[v.part]; val g = v.amp * gain[v.part]
        val pr = (1f + part.pan) / 2f; val l = g * sqrt(1f - pr); val r = g * sqrt(pr); val wet = part.room
        val from = v.wait; v.wait = 0
        val pcm = v.pcm; val table = v.table
        if (gain[v.part] < 0.001f && wanted[v.part] == 0f) { v.part = -1; return }
        if (pcm != null) {
            for (i in from until frames) {
                val j = v.at.toInt()
                if (j + 1 >= pcm.size) { v.part = -1; return }
                val x = pcm[j] + (pcm[j + 1] - pcm[j]) * (v.at - j).toFloat()
                v.at += v.step
                put(i, x * l, x * r, wet)
            }
        } else if (table != null) {
            val bright = v.bright
            val rise = if (bright == null) 1f / (0.42f * RATE) else 1f / (0.07f * RATE)
            val fall = if (bright == null) 1f / (0.55f * RATE) else 1f / (0.16f * RATE)
            for (i in from until frames) {
                val t = v.age + i - from
                v.env = if (t < v.hold) min(1f, v.env + rise) else v.env - fall
                if (v.env <= 0f && t >= v.hold) { v.part = -1; return }
                val e = v.env * v.env * (3f - 2f * v.env)
                val x = if (bright == null) {
                    v.at += v.step; if (v.at >= 1.0) v.at -= 1.0
                    v.at2 += v.step2; if (v.at2 >= 1.0) v.at2 -= 1.0
                    e * 0.5f * (look(table, v.at) + look(table, v.at2))
                } else {
                    val late = min(1f, t / (0.5f * RATE))
                    v.at += v.step * (1.0 + 0.0045 * late * sin(TAU * 5.1f * t / RATE)); if (v.at >= 1.0) v.at -= 1.0
                    val b = e * e * (0.75f + 0.25f * late)
                    e * (look(table, v.at) * (1f - b) + look(bright, v.at) * b)
                }
                put(i, x * l, x * r, wet)
            }
        }
        v.age += frames - from
    }

    private fun put(i: Int, l: Float, r: Float, wet: Float) { dry[i * 2] += l; dry[i * 2 + 1] += r; send[i * 2] += l * wet; send[i * 2 + 1] += r * wet }

    private fun look(t: FloatArray, at: Double): Float { val x = (at * TABLE).toFloat(); val j = x.toInt(); val f = x - j; val a = t[j and (TABLE - 1)]; return a + (t[(j + 1) and (TABLE - 1)] - a) * f }

    /** One turn of a wave with these partials, its peak 1. */
    private fun wave(vararg amp: Float): FloatArray {
        val w = FloatArray(TABLE) { i -> var y = 0.0; for (k in amp.indices) y += amp[k] * sin(2 * PI * (k + 1) * i / TABLE + k * k * 0.7); y.toFloat() }
        var top = 0f; for (x in w) top = maxOf(top, abs(x)); for (i in w.indices) w[i] /= top
        return w
    }

    /** A steel string on a wooden box, plucked with a ring: two strings a hair apart, the high partials gone first. */
    private fun zither(midi: Int): FloatArray {
        val hz = hz(midi.toFloat()); val out = FloatArray((2.8f * RATE).toInt()); val ring = 1.1f * 2f.pow((64 - midi) / 24f)
        for (k in 1..12) {
            val f = hz * k * sqrt(1f + 0.00025f * k * k); if (f > 5200f) break
            val a = abs(sin(PI.toFloat() * k * 0.19f)) / k.toFloat().pow(1.25f); val d = ring / (1f + 0.45f * (k - 1))
            ping(out, f * 0.9995f, a * 0.6f, d); ping(out, f * 1.0006f, a * 0.4f, d * 0.8f)
        }
        ping(out, 310f, 0.10f, 0.02f); ping(out, 620f, 0.06f, 0.012f)
        return finish(out, 0.0022f)
    }

    /** The slice's plucked string, with enough above 180 Hz to be heard on a headset. */
    private fun bass(midi: Int): FloatArray {
        val hz = hz(midi.toFloat()); val out = FloatArray((1.9f * RATE).toInt()); val lift = (hz / 220f).coerceIn(0.35f, 1f)
        val amp = floatArrayOf(lift, 0.62f, 0.34f, 0.16f, 0.08f); val decay = floatArrayOf(0.36f, 0.28f, 0.17f, 0.10f, 0.06f)
        for (k in amp.indices) ping(out, hz * (k + 1), amp[k], decay[k])
        return finish(out, 0.005f)
    }

    /** One tooth of the slice's music box, left to ring longer. */
    private fun box(midi: Int): FloatArray {
        val hz = hz(midi.toFloat()); val out = FloatArray((2.2f * RATE).toInt())
        ping(out, hz, 1f, 0.46f); ping(out, hz * 2f, 0.2f, 0.22f); if (hz < 1300f) ping(out, hz * 4.02f, 0.06f, 0.05f)
        return finish(out, 0.003f)
    }

    /** A wet finger on a glass: slow to speak, long to go. */
    private fun glass(midi: Int): FloatArray {
        val hz = hz(midi.toFloat()); val out = FloatArray((3.6f * RATE).toInt())
        ping(out, hz, 0.7f, 0.85f); ping(out, hz * 1.0018f, 0.3f, 0.95f); ping(out, hz * 0.5f, 0.16f, 0.5f); ping(out, hz * 2.0f, 0.07f, 0.3f)
        return finish(out, 0.035f)
    }

    /** A soft beater on a small skin. */
    private fun drum(): FloatArray {
        val out = FloatArray((0.7f * RATE).toInt()); val r = Random(4); var p = 0.0; var a = 0f; var b = 0f
        for (i in out.indices) {
            val t = i / RATE.toFloat()
            p += 2 * PI * (196.0 + 60.0 * exp(-t / 0.03f)) / RATE
            a += 0.06f * (r.nextFloat() * 2f - 1f - a); b += 0.06f * (a - b)
            out[i] = (exp(-t / 0.13f) * (sin(p) + 0.60 * exp(-t / 0.07f) * sin(p * 1.59) + 0.35 * exp(-t / 0.05f) * sin(p * 2.3))).toFloat() + 1.4f * b * exp(-t / 0.035f)
        }
        return finish(out, 0.004f)
    }

    /** Adds one partial dying away with [decay] s, by turning a point: no sine a sample. */
    private fun ping(out: FloatArray, hz: Float, amp: Float, decay: Float) {
        val w = 2 * PI * hz / RATE; val r = exp(-1.0 / (decay * RATE)); val c = cos(w) * r; val s = sin(w) * r
        var x = amp.toDouble(); var y = 0.0
        val n = min(out.size, (decay * 8f * RATE).toInt())
        for (i in 0 until n) { out[i] += y.toFloat(); val z = x * c - y * s; y = x * s + y * c; x = z }
    }

    private fun finish(out: FloatArray, attack: Float): FloatArray {
        val a = (attack * RATE).toInt(); for (i in 0 until a) out[i] *= 0.5f - 0.5f * cos(PI.toFloat() * i / a)
        val z = out.size / 6; for (i in 0 until z) out[out.size - 1 - i] *= i / z.toFloat()
        var top = 1e-6f; for (x in out) top = maxOf(top, abs(x)); for (i in out.indices) out[i] /= top
        return out
    }

    /** A small wooden room: four combs and two smears a side, dark. */
    private class Hall {
        private val comb = Array(8) { FloatArray(COMB[it % 4] + if (it > 3) 37 else 0) }; private val at = IntArray(8); private val low = FloatArray(8)
        private val pass = Array(4) { FloatArray(SMEAR[it % 2] + if (it > 1) 23 else 0) }; private val on = IntArray(4)
        fun add(from: FloatArray, to: FloatArray, frames: Int) {
            for (side in 0..1) for (i in 0 until frames) {
                val x = from[i * 2] * (if (side == 0) 0.7f else 0.3f) + from[i * 2 + 1] * (if (side == 0) 0.3f else 0.7f)
                var y = 0f
                for (k in side * 4 until side * 4 + 4) {
                    val d = comb[k]; val o = d[at[k]]; y += o
                    low[k] += 0.45f * (o - low[k]); d[at[k]] = x + low[k] * 0.80f + 1e-20f
                    if (++at[k] == d.size) at[k] = 0
                }
                for (k in side * 2 until side * 2 + 2) {
                    val d = pass[k]; val o = d[on[k]]; val z = y + o * 0.5f; d[on[k]] = z; y = o - z * 0.5f
                    if (++on[k] == d.size) on[k] = 0
                }
                to[i * 2 + side] += y * 0.30f
            }
        }
        private companion object { val COMB = intArrayOf(1687, 1901, 2053, 2251); val SMEAR = intArrayOf(556, 341) }
    }

    companion object {
        /** Notes that can sound at once. */
        const val MOST = 40
        private const val TABLE = 2048
        /** Semitones between the notes that are made; the ones between are played a little faster or slower. */
        private const val EVERY = 3
        /** Seconds for a part to come in, to go. */
        private const val RISE = 1.2f
        private const val FALL = 1.0f
        /** Sets the title as loud as the slice's tune was: -29 LUFS. */
        const val MASTER = 0.185f

        fun hz(midi: Float) = 440f * 2f.pow((midi - 69f) / 12f)
        /** Straight up to 0.7, then bends: nothing ever clips. */
        fun soft(x: Float): Float { val a = abs(x); if (a <= 0.7f) return x; val y = 0.7f + 0.3f * (1f - exp(-(a - 0.7f) / 0.3f)); return if (x < 0f) -y else y }
    }
}
