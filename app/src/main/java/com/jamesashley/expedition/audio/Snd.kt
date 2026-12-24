package com.jamesashley.expedition.audio

import kotlin.math.abs
import kotlin.math.sin

/**
 * The sounds: how each is made and how loud it plays. A small wooden and brass world, close to the ear: soft attacks, little
 * above 4 kHz. [level]: volume at half a metre. [gapMs]: never again sooner than this. [priority]: the lowest is dropped
 * when SoundPool's 12 streams are full (loops have 5). [wobble]: how far the pitch strays each time. [seam] > 0: it loops.
 * Together under 40 seconds: every one is written to the cache at launch.
 */
internal enum class Snd(
    val seconds: Float, val level: Float, val peak: Float = 0.6f, val gapMs: Long = 60, val priority: Int = 2,
    val wobble: Float = 0.06f, val seam: Float = 0f, private val make: Tape.() -> Unit,
) {
    // Loops first: the title needs the bed and the tune at once.
    /** Mountain air. */
    BED(5f, 0.16f, peak = 0.5f, seam = 1f, make = {
        noise(0f, 6f, 1f, 70f, 420f) { 0.8f + 0.2f * sin(TAU * 2f * it) }
        whistle(0f, 6f, 0.10f, 500f, 760f, 0.12f)
    }),
    /** The title's little waltz: music box over plucked strings, five bars in G. */
    TUNE(6.8f, 0.24f, make = {
        val beat = 0.42f
        val at = floatArrayOf(0f, 1f, 2f, 3f, 4.5f, 5f, 6f, 7f, 8f, 9f, 10f, 11f, 12f)
        val note = intArrayOf(74, 79, 83, 81, 79, 78, 76, 79, 84, 83, 81, 78, 79)
        for (i in at.indices) box(at[i] * beat, note[i], if (at[i] % 3f == 0f) 0.55f else 0.42f)
        val bass = intArrayOf(55, 50, 48, 50, 55); val mid = intArrayOf(62, 66, 64, 66, 62); val top = intArrayOf(67, 69, 67, 72, 67)
        for (b in bass.indices) {
            pluck(b * 3 * beat, bass[b], 0.45f)
            if (b < 4) for (k in 1..2) { pluck((b * 3 + k) * beat, mid[b], 0.15f); pluck((b * 3 + k) * beat, top[b], 0.12f) }
        }
        box(12f * beat, 71, 0.25f); box(12f * beat, 67, 0.25f)
    }),
    /** The gust, warning and blow: its level, pitch and side are played live. */
    WIND(4f, 0.45f, peak = 0.7f, seam = 1f, make = {
        whistle(0f, 5f, 0.5f, 290f, 640f, 0.22f)
        noise(0f, 5f, 0.35f, 90f, 520f) { 1f }
    }),
    /** Rope running off the coil: fibres and a soft wooden ratchet, played faster as it gets longer. */
    PAYOUT(1.2f, 0.30f, seam = 0.2f, make = {
        noise(0f, 1.4f, 0.22f, 700f, 2600f) { x -> 0.5f + 0.5f * abs(sin(TAU * 14f * x)) }
        for (i in 0 until 28) wood(i * 0.05f, 420f + 60f * rnd.nextFloat(), 0.35f + 0.25f * rnd.nextFloat())
    }),

    // The hand.
    GRAB(0.14f, 0.28f, make = { wood(0f, 330f, 0.8f); noise(0f, 0.08f, 0.25f, 300f, 1800f) { (1f - it) * (1f - it) } }),
    DRY(0.08f, 0.20f, gapMs = 120, make = { wood(0f, 760f, 0.6f); wood(0.022f, 560f, 0.3f) }),
    CLINK(0.7f, 0.30f, make = { brass(0f, 1480f, 0.5f, 0.10f); brass(0.055f, 1865f, 0.7f, 0.13f); wood(0f, 420f, 0.35f) }),
    /** The peg is knocked in, before its clink. */
    KNOCK(0.3f, 0.26f, make = { wood(0f, 470f, 0.6f); wood(0.11f, 540f, 0.8f); brass(0.11f, 1250f, 0.12f, 0.04f) }),
    RECOIL(0.45f, 0.26f, make = {
        var p = 0.0
        each(0f, 0.24f) { _, t -> val x = t / 0.24f; p += TAU64 * (470f - 300f * x) / RATE; 0.4f * sin(p).toFloat() * sin(TAU * 0.5f * x) }
        noise(0f, 0.26f, 0.30f, 300f, 2200f) { x -> x * (1f - x) * 4f }
        tone(0.25f, 125f, 0.6f, 0.045f, 0.004f); wood(0.25f, 260f, 0.25f)
    }),
    TAKEBACK(0.5f, 0.26f, make = {
        noise(0f, 0.36f, 0.35f, 500f, 2600f) { x -> x * (1f - x * x) * 2.4f }
        for (i in 0 until 7) wood(0.30f * (1f - (1f - i / 7f) * (1f - i / 7f)), 380f + 45f * i, 0.30f)
        wood(0.37f, 300f, 0.6f)
    }),

    // Ropes and feet.
    CREAK(0.5f, 0.20f, gapMs = 350, priority = 1, wobble = 0.2f, make = { creak(0f, 0.46f, 38f, 75f, 420f, 0.6f) }),
    /** Too steep: longer, lower, and it gives up at the end. */
    GROAN(0.9f, 0.32f, gapMs = 400, make = { creak(0f, 0.55f, 26f, 62f, 290f, 0.7f); creak(0.52f, 0.34f, 58f, 24f, 250f, 0.5f) }),
    SNAP(0.15f, 0.12f, gapMs = 90, priority = 1, wobble = 0.12f, make = { brass(0f, 2050f, 0.4f, 0.018f); wood(0.028f, 900f, 0.35f) }),
    STEP(0.07f, 0.14f, gapMs = 70, priority = 0, wobble = 0.24f, make = { tone(0f, 240f, 0.6f, 0.012f); wood(0f, 520f, 0.25f) }),

    // Flags.
    FLUTTER(0.9f, 0.24f, make = {
        var t = 0f
        for (i in 0 until 9) { noise(t, 0.085f, 0.6f - 0.05f * i, 160f, 1500f) { x -> x * (1f - x) * 4f }; t += 0.062f + 0.006f * i }
    }),
    HORN(1.1f, 0.24f, peak = 0.55f, make = { horn(0f, 0.24f, 67, 0.4f); horn(0.24f, 0.8f, 72, 0.5f) }),

    // The one voice; VOICE in Sounds.kt pitches it for each climber.
    CHEER(0.45f, 0.24f, priority = 3, make = { say(0f, 0.42f, 0.6f, 0.06f, 760f, 2300f, 480f, 2800f) { x -> 430f + 230f * sin(TAU * 0.5f * (0.15f + 0.6f * x)) } }),
    YELP(0.32f, 0.32f, priority = 4, make = { say(0f, 0.30f, 0.6f, 0.05f, 950f, 1700f, 700f, 1500f) { x -> 520f + 330f * sin(TAU * 0.5f * (0.1f + 0.75f * x)) } }),
    /** "O-hee!": down, then up and held. */
    CALL(0.8f, 0.32f, priority = 4, wobble = 0.04f, make = {
        say(0f, 0.26f, 0.5f, 0.04f, 620f, 1150f, 600f, 1200f) { x -> 500f - 40f * x }
        say(0.27f, 0.50f, 0.6f, 0.04f, 480f, 2100f, 430f, 2600f) { x -> 640f + 40f * sin(TAU * 0.5f * x) }
    }),
    SIGH(0.7f, 0.26f, priority = 3, make = { say(0f, 0.66f, 0.6f, 0.30f, 900f, 1600f, 560f, 1100f) { x -> 560f - 210f * x } }),
    HM(0.45f, 0.24f, gapMs = 400, make = { say(0f, 0.38f, 0.6f, 0.03f, 340f, 900f, 340f, 900f) { x -> if (x < 0.4f) 420f - 40f * x else 404f + 330f * (x - 0.4f) } }),

    // Trouble and weather.
    TUMBLE(1.2f, 0.34f, priority = 4, make = {
        var t = 0f
        for (i in 0 until 10) { wood(t, 720f * (1f - 0.062f * i), 0.75f - 0.05f * i); t += 0.055f + 0.010f * i }
        noise(t, 0.20f, 0.35f, 90f, 700f) { (1f - it) * (1f - it) }; tone(t, 115f, 0.6f, 0.05f, 0.004f)
    }),
    GUST(2.4f, 0.40f, peak = 0.7f, priority = 4, make = {
        noise(0f, 2.4f, 0.6f, 70f, 380f) { x -> if (x < 0.18f) x / 0.18f else { val y = (1f - x) / 0.82f; y * y } }
        noise(0.1f, 2.0f, 0.25f, 400f, 1500f) { x -> if (x < 0.15f) x / 0.15f else { val y = (1f - x) / 0.85f; y * y * y } }
    }),
    BELL(2.8f, 0.34f, priority = 4, wobble = 0f, make = {
        tone(0f, 262f, 0.30f, 0.9f, 0.006f); tone(0f, 523f, 0.45f, 0.65f, 0.004f); tone(0f, 624f, 0.20f, 0.45f, 0.004f)
        tone(0f, 784f, 0.14f, 0.35f, 0.003f); tone(0f, 1049f, 0.16f, 0.22f, 0.002f); tone(0f, 1397f, 0.06f, 0.10f, 0.002f)
    }),

    // The end.
    /** All six up. */
    WARM(3.6f, 0.32f, priority = 4, wobble = 0f, make = {
        val run = intArrayOf(67, 71, 74, 79, 78, 79)
        for (i in run.indices) { box(i * 0.19f, run[i], 0.4f); if (i % 2 == 0) pluck(i * 0.19f, 55, 0.35f) }
        horn(1.14f, 0.5f, 67, 0.16f); horn(1.64f, 1.5f, 71, 0.16f); horn(1.64f, 1.5f, 62, 0.12f)
        box(1.14f, 81, 0.4f); pluck(1.14f, 50, 0.4f)
        for (n in intArrayOf(67, 74, 79, 83)) box(1.64f + (n - 67) * 0.004f, n, 0.32f)
        pluck(1.64f, 43, 0.5f); pluck(1.64f, 55, 0.35f)
    }),
    /** Dusk: down to rest, not sad. */
    GENTLE(3.6f, 0.28f, priority = 4, wobble = 0f, make = {
        val run = intArrayOf(79, 76, 74, 71)
        for (i in run.indices) box(i * 0.42f, run[i], 0.42f)
        pluck(0f, 48, 0.35f); pluck(0.84f, 50, 0.35f)
        for (n in intArrayOf(62, 67, 71)) box(1.76f + (n - 62) * 0.012f, n, 0.34f)
        pluck(1.76f, 43, 0.45f)
    });

    /** Its samples, [seconds] long. Slow: for a worker thread. */
    fun render(): FloatArray = Tape(seconds + seam, name.hashCode()).also(make).close(seam, peak)

    /** What the log calls it. */
    val label = name.lowercase()
}
