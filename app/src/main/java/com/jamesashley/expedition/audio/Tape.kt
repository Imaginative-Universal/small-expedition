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

/** The sample rate Sfx.synth writes. */
internal const val RATE = 44100
internal const val TAU = 6.2831855f
internal const val TAU64 = 2.0 * PI
/** Partials of a climber's voice. */
internal const val HARMONICS = 9

/**
 * A strip of sound that the instruments below add layers to; [close] levels it. All places and lengths in seconds, layers
 * past the end are cut. The same [seed] gives the same sound. One thread only.
 *
 * Example: `Tape(0.2f, 1).apply { wood(0f, 500f, 1f) }.close(0f, 0.6f)`
 */
internal class Tape(seconds: Float, seed: Int, private val loose: Float = 0f) {
    val s = FloatArray((seconds * RATE).toInt())
    val rnd = Random(seed)
    private val hand = Random(seed * 31 + 7)
    /** A factor near 1, another each time, if this tape is [loose] (another take of a sound); else 1. */
    fun near(by: Float) = if (loose == 0f) 1f else 1f + loose * by * (hand.nextFloat() * 2f - 1f)
    /** The whole take a little higher or lower. */
    private val lean = near(0.07f)

    /** Adds [f] (sample number, seconds since [from]) over [len]. Inline: nothing is boxed per sample. */
    inline fun each(from: Float, len: Float, f: (Int, Float) -> Float) {
        val a = (from * RATE).toInt()
        val n = min((len * RATE).toInt(), s.size - a)
        for (i in 0 until n) s[a + i] += f(i, i / RATE.toFloat())
    }

    /** One struck partial, dying away in about 5 x [decay]. */
    fun tone(from: Float, high: Float, loud: Float, long: Float, attack: Float = 0.002f) {
        val hz = high * lean * near(0.02f); val amp = loud * near(0.45f); val decay = long * near(0.25f)
        // A point turning on a shrinking circle: no sine and no power a sample, which cost the headset's runtime seconds.
        val w = TAU64 * hz / RATE; val k = exp(-1.0 / (decay * RATE.toDouble())); val c = cos(w) * k; val d = sin(w) * k
        var x = amp.toDouble(); var y = 0.0
        each(from, decay * 7f) { _, t -> val v = y.toFloat() * min(1f, t / attack); val z = x * c - y * d; y = x * d + y * c; x = z; v }
    }

    /** Noise between about [low] and [high] Hz; [env] gives its level at 0..1 along its length. */
    inline fun noise(from: Float, len: Float, loud: Float, low: Float, high: Float, env: (Float) -> Float) {
        val amp = loud * near(0.35f); val kh = 1f - exp(-TAU * high * near(0.25f) / RATE); val kl = 1f - exp(-TAU * low / RATE)
        val gain = amp / sqrt(kh) // a narrower band is quieter: about the same loudness for the same amp
        var a = 0f; var b = 0f; var c = 0f
        each(from, len) { _, t ->
            a += kh * (rnd.nextFloat() * 2f - 1f - a); b += kh * (a - b); c += kl * (b - c)
            (b - c) * gain * env(t / len)
        }
    }

    /** A tone that slides from [hz] to [to], fast at first; [env] gives its level at 0..1 along it. */
    inline fun bend(from: Float, len: Float, hz: Float, to: Float, amp: Float, env: (Float) -> Float) {
        var p = 0.0
        each(from, len) { i, t ->
            val x = t / len
            p += TAU64 * (to + (hz - to) * (1f - x) * (1f - x)) / RATE
            amp * min(1f, i / 60f) * env(x) * (sin(p) + 0.25 * sin(2 * p)).toFloat()
        }
    }

    /** Air through a gap: noise in a narrow band that wanders between [lo] and [hi] Hz. Smaller [damp]: more of a whistle. */
    fun whistle(from: Float, len: Float, amp: Float, lo: Float, hi: Float, damp: Float) {
        var low = 0f; var band = 0f; var f = 0f; var turn = 0f
        fun at(t: Float): Float { val x = 0.5f + 0.3f * sin(TAU * 0.37f * t) + 0.2f * sin(TAU * 0.83f * t + 1f); return 2f * sin(TAU * 0.5f * (lo + (hi - lo) * x) / RATE) }
        each(from, len) { i, t ->
            if (i % 64 == 0) { f = at(t); turn = (at(t + 64f / RATE) - f) / 64f } else f += turn // it wanders slowly: straight lines of 1.5 ms
            low += f * band
            band += f * (rnd.nextFloat() * 2f - 1f - low - damp * band)
            amp * band
        }
    }

    /** A small block of wood, knocked. */
    fun wood(from: Float, hz: Float, amp: Float) {
        tone(from, hz, amp, 0.030f, 0.001f)
        tone(from, hz * 2.3f, amp * 0.4f, 0.016f, 0.001f)
        noise(from, 0.012f, amp * 0.3f, 500f, 3000f) { 1f - it }
    }

    /** A small piece of brass, tapped; [ring] is how long it sounds. */
    fun brass(from: Float, hz: Float, amp: Float, ring: Float) {
        tone(from, hz, amp, ring, 0.0015f)
        tone(from, hz * 1.51f, amp * 0.4f, ring * 0.6f, 0.0015f)
        tone(from, hz * 2.76f, amp * 0.16f, ring * 0.25f, 0.001f)
    }

    /** One tooth of a music box. */
    fun box(from: Float, note: Int, amp: Float) {
        val hz = hz(note)
        tone(from, hz, amp, 0.42f, 0.003f)
        tone(from, hz * 2f, amp * 0.2f, 0.2f, 0.003f)
        tone(from, hz * 4.02f, amp * 0.06f, 0.05f, 0.001f)
    }

    /** A plucked low string under the music box. */
    fun pluck(from: Float, note: Int, amp: Float) {
        val hz = hz(note)
        tone(from, hz, amp, 0.28f, 0.006f)
        tone(from, hz * 2f, amp * 0.35f, 0.16f, 0.004f)
        tone(from, hz * 3f, amp * 0.12f, 0.08f, 0.003f)
    }

    /** A small post horn, blown softly: it brightens as it speaks. */
    fun horn(from: Float, len: Float, note: Int, amp: Float) {
        val hz = hz(note)
        var p = 0.0
        each(from, len) { _, t ->
            p += TAU64 * hz * (1f + 0.004f * sin(TAU * 5.2f * t)) / RATE
            val up = min(1f, t / 0.05f)
            val e = amp * up * min(1f, (len - t) / 0.12f)
            e * (sin(p) + 0.5 * up * sin(2 * p) + 0.28 * up * up * sin(3 * p) + 0.12 * up * up * sin(4 * p)).toFloat()
        }
    }

    /**
     * One syllable of a climber: the pitch in Hz from [pitch] at 0..1 along it, the mouth moving from the vowel
     * ([f1], [f2]) to ([g1], [g2]), [breath] 0 sung .. 1 only air.
     */
    inline fun say(from: Float, len: Float, amp: Float, breath: Float, f1: Float, f2: Float, g1: Float, g2: Float, pitch: (Float) -> Float) {
        var p = 0.0; var air = 0f
        each(from, len) { _, t ->
            val x = t / len
            val hz = pitch(x) * (1f + 0.012f * sin(TAU * 6.5f * t))
            p += TAU64 * hz / RATE
            val a = f1 + (g1 - f1) * x; val b = f2 + (g2 - f2) * x
            var y = 0f
            for (k in 1..HARMONICS) y += (peak(hz * k, a, 260f) + 0.45f * peak(hz * k, b, 380f) + 0.02f) / sqrt(k.toFloat()) * sin(p * k).toFloat()
            air += 0.3f * (rnd.nextFloat() * 2f - 1f - air)
            amp * min(1f, t / 0.025f) * min(1f, (1f - x) / 0.35f) * (y * (1f - breath) + air * breath)
        }
    }

    /** How much of [h] Hz passes a resonance at [at] Hz. */
    fun peak(h: Float, at: Float, width: Float): Float { val d = (h - at) / width; return 1f / (1f + d * d) }

    /** Fibres that stick and slip: ticks speeding from [slow] to [fast] a second, each ringing near [hz]. */
    fun creak(from: Float, len: Float, slow: Float, fast: Float, hz: Float, amp: Float) {
        var t = 0f
        while (t < len) {
            val x = t / len
            val a = amp * sin(TAU * 0.5f * x) * (0.6f + 0.4f * rnd.nextFloat())
            val h = hz * (0.92f + 0.16f * x)
            tone(from + t, h, a, 0.010f, 0.001f)
            tone(from + t, h * 2.4f, a * 0.35f, 0.005f, 0.001f)
            t += (0.75f + 0.5f * rnd.nextFloat()) / (slow + (fast - slow) * x)
        }
    }

    /** Somebody whistles: one breath through [notes] (midi) begun at [at] seconds, the last until [end]; it slides from one to the next. */
    fun whistled(notes: IntArray, at: FloatArray, end: Float, amp: Float) {
        var p = 0.0; var hz = hz(notes[0]) * 0.94f; var level = 0f; var air = 0f; var k = 0
        each(at[0], end - at[0]) { _, u ->
            val t = at[0] + u; while (k + 1 < notes.size && t >= at[k + 1]) k++
            val since = t - at[k]; hz += (hz(notes[k]) * (1f + 0.007f * min(1f, since / 0.3f) * sin(TAU * 5.4f * t)) - hz) * 0.0011f
            // The tongue parts the notes a little; the last dies away.
            val want = (if (k + 1 < notes.size && at[k + 1] - t < 0.05f) 0.35f else 1f) * min(1f, (end - t) / 0.16f)
            level += (want - level) * 0.0014f; p += TAU64 * hz / RATE; air += 0.25f * (rnd.nextFloat() * 2f - 1f - air)
            amp * level * (sin(p) + 0.06 * sin(2 * p) + 0.10 * air).toFloat()
        }
    }

    /** As it is heard over a valley: duller, and it comes back from the rock twice. */
    fun far() {
        var a = 0f; for (i in s.indices) { a += 0.22f * (s[i] - a); s[i] = a }
        val dry = s.copyOf(); val one = (0.31f * RATE).toInt(); val two = (0.52f * RATE).toInt()
        for (i in s.indices) s[i] = dry[i] + (if (i >= one) 0.38f * dry[i - one] else 0f) + (if (i >= two) 0.20f * dry[i - two] else 0f)
    }

    /** Equal temperament, 69 = 440 Hz. */
    fun hz(note: Int) = 440f * 2f.pow((note - 69) / 12f)

    /**
     * The finished samples, their loudest at [peak]. With [seam] > 0 the last [seam] seconds are folded into the start, so
     * the result (that much shorter) loops without a click; otherwise its end fades in 8 ms.
     */
    fun close(seam: Float, peak: Float): FloatArray {
        val f = (seam * RATE).toInt(); val n = s.size - f
        val out = if (f == 0) s else FloatArray(n) { i ->
            if (i >= f) s[i] else { val k = i / f.toFloat(); s[i] * sqrt(k) + s[n + i] * sqrt(1f - k) }
        }
        if (f == 0) { val tail = min(n, RATE / 125); for (i in 0 until tail) out[n - 1 - i] *= i / tail.toFloat() }
        var top = 1e-6f
        for (x in out) top = maxOf(top, abs(x))
        for (i in out.indices) out[i] *= peak / top
        return out
    }
}
