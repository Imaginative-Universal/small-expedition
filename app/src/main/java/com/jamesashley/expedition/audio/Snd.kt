package com.jamesashley.expedition.audio

import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The sounds: how each is made and how loud it plays. A small wooden and brass world, close to the ear: soft attacks, little
 * above 4 kHz. [level]: volume at half a metre. [gapMs]: never again sooner than this. [priority]: the lowest is dropped
 * when SoundPool's 12 streams are full (loops have 5). [wobble]: how far the pitch strays each time. [seam] > 0: it loops.
 * Every one is kept in the cache ([Store]): after a change here, [RECIPE] must change. What the climbers say is in Folk.kt, the music in Score.kt.
 */
internal enum class Snd(
    override val seconds: Float, override val level: Float, override val peak: Float = 0.6f, override val gapMs: Long = 60,
    override val priority: Int = 2, override val wobble: Float = 0.06f, override val seam: Float = 0f, private val make: Tape.() -> Unit,
) : Sound {
    // Loops first: the title needs the bed at once.
    /** Mountain air. */
    BED(5f, 0.16f, peak = 0.5f, seam = 1f, make = {
        noise(0f, 6f, 1f, 70f, 420f) { 0.8f + 0.2f * sin(TAU * 2f * it) }
        whistle(0f, 6f, 0.10f, 500f, 760f, 0.12f)
    }),
    /** The wind of the heights: thin, over the rocks. Level and pitch follow the highest climber. */
    RIDGE(4f, 0.12f, peak = 0.6f, seam = 1f, make = {
        whistle(0f, 5f, 0.5f, 560f, 1080f, 0.14f)
        noise(0f, 5f, 0.30f, 350f, 1500f) { 0.75f + 0.25f * sin(TAU * 1.5f * it) }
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
    /** A wheel running down a rope: its hum and the fibres under it. Level, pitch and side follow the rider. */
    ZIPLINE(1.2f, 0.30f, seam = 0.2f, make = {
        each(0f, 1.4f) { _, t -> val m = 0.7f + 0.3f * sin(TAU * 22.5f * t); m * (0.30f * sin(TAU * 340f * t) + 0.16f * sin(TAU * 680f * t) + 0.08f * sin(TAU * 1022.5f * t)) }
        noise(0f, 1.4f, 0.42f, 700f, 2700f) { x -> 0.65f + 0.35f * abs(sin(TAU * 15.75f * x)) }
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
    CRUNCH(0.15f, 0.15f, gapMs = 70, priority = 0, wobble = 0.24f, make = {
        for (i in 0 until 7) noise(0.012f * i + 0.006f * rnd.nextFloat(), 0.020f, 0.5f - 0.05f * i, 700f, 3200f) { x -> (1f - x) * (1f - x) }
        tone(0.004f, 210f, 0.22f, 0.018f, 0.004f)
    }),
    ICESTEP(0.10f, 0.10f, gapMs = 70, priority = 0, wobble = 0.2f, make = { brass(0f, 2350f, 0.4f, 0.014f); wood(0.004f, 1180f, 0.35f) }),
    /** Bottom first into deep snow. */
    PUFF(0.5f, 0.26f, make = {
        noise(0f, 0.45f, 0.7f, 200f, 1500f) { x -> if (x < 0.06f) x / 0.06f else { val y = (1f - x) / 0.94f; y * y * y } }
        tone(0f, 165f, 0.35f, 0.045f, 0.006f)
    }),
    /** A soft boot on a hand. */
    PAT(0.18f, 0.26f, gapMs = 90, wobble = 0.12f, make = { tone(0f, 205f, 0.6f, 0.028f, 0.004f); noise(0f, 0.07f, 0.5f, 180f, 1000f) { x -> (1f - x) * (1f - x) } }),
    /** "This rope...?": two small notes, the second higher, D and G. */
    TICK(0.32f, 0.20f, gapMs = 300, wobble = 0.01f, make = { wood(0f, 587f, 0.45f); tone(0f, 587f, 0.3f, 0.05f, 0.002f); wood(0.13f, 784f, 0.6f); tone(0.13f, 784f, 0.4f, 0.05f, 0.002f) }),

    // The haul.
    RATCHET(0.18f, 0.28f, wobble = 0.03f, make = { brass(0f, 1560f, 0.35f, 0.022f); wood(0f, 610f, 0.8f); wood(0.034f, 470f, 0.45f) }),
    SLIPBACK(0.36f, 0.24f, make = { noise(0f, 0.15f, 0.40f, 350f, 1900f) { x -> x }; wood(0.14f, 330f, 0.8f); tone(0.14f, 168f, 0.5f, 0.04f, 0.003f); brass(0.145f, 1180f, 0.14f, 0.03f) }),

    // Ice, to be told apart with the eyes shut: it groans; a crack; two, higher ([Director]); gone: a break that falls and lies still.
    ICE_GROAN(1.4f, 0.32f, priority = 4, make = {
        bend(0f, 1.25f, 430f, 300f, 0.35f) { x -> sin(TAU * 0.5f * x) * (0.7f + 0.3f * sin(TAU * 9f * x)) }
        bend(0.1f, 1.1f, 1130f, 850f, 0.10f) { x -> sin(TAU * 0.5f * x) }
        creak(0.05f, 1.1f, 13f, 34f, 230f, 0.55f)
    }),
    ICE_CRACK(0.6f, 0.38f, priority = 4, make = {
        noise(0f, 0.035f, 1f, 600f, 3800f) { x -> (1f - x) * (1f - x) * (1f - x) }
        wood(0f, 690f, 0.8f); wood(0.011f, 1500f, 0.4f)
        bend(0.012f, 0.42f, 1500f, 480f, 0.20f) { x -> (1f - x) * (1f - x) } // it runs off through the sheet
    }),
    ICE_FALL(1.7f, 0.36f, priority = 4, make = {
        noise(0f, 0.05f, 0.9f, 500f, 3600f) { x -> (1f - x) * (1f - x) }; wood(0f, 430f, 0.7f); bend(0f, 0.30f, 1100f, 300f, 0.18f) { x -> (1f - x) * (1f - x) }
        noise(0.05f, 0.9f, 0.40f, 160f, 1100f) { x -> x * (1f - x) * (1f - x) * 6.7f }
        for (i in 0 until 18) { val t = 0.12f + 0.055f * i + 0.04f * rnd.nextFloat(); brass(t, 1050f + 1500f * rnd.nextFloat(), 0.30f - 0.012f * i, 0.03f + 0.04f * rnd.nextFloat()) }
        for (i in 0 until 5) wood(0.55f + 0.09f * i, 460f - 45f * i, 0.5f - 0.07f * i)
        tone(0.6f, 170f, 0.5f, 0.07f, 0.006f)
    }),

    // Flags and finds.
    FLUTTER(0.9f, 0.24f, make = {
        var t = 0f
        for (i in 0 until 9) { noise(t, 0.085f, 0.6f - 0.05f * i, 160f, 1500f) { x -> x * (1f - x) * 4f }; t += 0.062f + 0.006f * i }
    }),
    /** The theme's first step, D to G. */
    HORN(1.1f, 0.24f, peak = 0.55f, make = { horn(0f, 0.24f, 62, 0.4f); horn(0.24f, 0.8f, 67, 0.5f) }),
    /** Something lies there: up the chord, and a last note that waits. */
    FOUND(2.0f, 0.30f, priority = 4, wobble = 0f, make = {
        pluck(0f, 55, 0.35f); box(0f, 79, 0.4f); box(0.14f, 83, 0.4f); box(0.28f, 86, 0.45f); box(0.62f, 93, 0.32f); box(0.62f, 81, 0.2f)
    }),

    // In trouble they all cry alike, pitched for each by VOICE in Director.kt: the player must know it at once.
    YELP(0.32f, 0.32f, priority = 4, make = { say(0f, 0.30f, 0.6f, 0.05f, 950f, 1700f, 700f, 1500f) { x -> 520f + 330f * sin(TAU * 0.5f * (0.1f + 0.75f * x)) } }),
    /** "O-hee!": down, then up and held. */
    CALL(0.8f, 0.32f, priority = 4, wobble = 0.04f, make = {
        say(0f, 0.26f, 0.5f, 0.04f, 620f, 1150f, 600f, 1200f) { x -> 500f - 40f * x }
        say(0.27f, 0.50f, 0.6f, 0.04f, 480f, 2100f, 430f, 2600f) { x -> 640f + 40f * sin(TAU * 0.5f * x) }
    }),

    // What they do while they wait ([Idle]): small, and the first to be dropped.
    /** A snowball lands in the snow behind whoever ducked. */
    PLOP(0.30f, 0.17f, gapMs = 500, priority = 0, make = {
        noise(0f, 0.26f, 0.7f, 220f, 1700f) { x -> if (x < 0.05f) x / 0.05f else { val y = (1f - x) / 0.95f; y * y * y * y } }
        tone(0f, 230f, 0.40f, 0.022f, 0.003f)
        for (i in 0 until 4) noise(0.07f + 0.035f * i, 0.018f, 0.20f - 0.04f * i, 800f, 2800f) { x -> (1f - x) * (1f - x) }
    }),
    /** Tea into a tin cup: the drops ring higher as it fills. */
    POUR(1.25f, 0.13f, gapMs = 500, priority = 0, make = {
        noise(0f, 1.15f, 0.10f, 700f, 2400f) { x -> sin(TAU * 0.5f * x) }
        for (i in 0 until 26) { val x = i / 26f; val t = 0.04f + 1.05f * x + 0.02f * rnd.nextFloat(); val hz = (520f + 620f * x) * (0.92f + 0.16f * rnd.nextFloat()); bend(t, 0.05f, hz, hz * 1.25f, 0.42f - 0.15f * x) { y -> (1f - y) * (1f - y) * minOf(1f, y / 0.08f) } }
    }),
    /** One snore, and the breath let go. */
    SNORE(1.5f, 0.15f, gapMs = 500, priority = 0, wobble = 0.04f, make = {
        noise(0f, 0.80f, 0.8f, 170f, 780f) { x -> val f = 0.5f + 0.5f * sin(TAU * (24f + 6f * x) * 0.80f * x); sin(TAU * 0.5f * x) * f * f }
        each(0f, 0.80f) { _, t -> val x = t / 0.80f; 0.16f * sin(TAU * 118f * t) * sin(TAU * 0.5f * x) }
        whistle(0.92f, 0.52f, 0.22f, 620f, 900f, 0.06f)
    }),
    /** Ada over the guy rope: it twangs, "oh!", and flat into the snow. */
    TRIP(0.62f, 0.14f, gapMs = 500, priority = 1, wobble = 0.03f, make = {
        utter(FOLK[0], listOf("_ 0 0 .10", "o 7 -2 .26").map { Syllable(it) })
        for (i in s.indices) s[i] *= 0.7f
        bend(0f, 0.24f, 176f, 150f, 0.5f) { x -> (1f - x) * (1f - x) }; wood(0f, 340f, 0.25f)
        tone(0.27f, 140f, 0.6f, 0.04f, 0.005f); noise(0.26f, 0.22f, 0.45f, 180f, 1300f) { x -> (1f - x) * (1f - x) * (1f - x) }
    }),
    /** The pancake, back in the pan. */
    SLAP(0.40f, 0.19f, gapMs = 500, priority = 0, make = {
        noise(0f, 0.05f, 0.7f, 250f, 1900f) { x -> (1f - x) * (1f - x) }; tone(0f, 260f, 0.45f, 0.030f, 0.002f); brass(0.004f, 720f, 0.10f, 0.07f)
        noise(0.05f, 0.33f, 0.12f, 1200f, 3000f) { x -> (1f - x) * (0.6f + 0.4f * rnd.nextFloat()) }
    }),
    /** Two wooden needles. */
    NEEDLES(1.0f, 0.11f, gapMs = 500, priority = 0, make = { for (i in 0 until 6) { val t = 0.17f * i + 0.012f * rnd.nextFloat(); wood(t, 980f + 90f * (i % 2), 0.45f); wood(t + 0.045f, 1240f, 0.25f) } }),
    /** A ski on the ground, twice. */
    CLACK(0.35f, 0.19f, gapMs = 500, priority = 0, make = { wood(0f, 410f, 0.8f); tone(0f, 205f, 0.35f, 0.030f, 0.002f); wood(0.12f, 455f, 0.4f); wood(0.185f, 480f, 0.2f) }),

    // Trouble and weather.
    TUMBLE(1.2f, 0.48f, priority = 4, make = {
        var t = 0f
        for (i in 0 until 10) { wood(t, 720f * (1f - 0.062f * i), 0.75f - 0.05f * i); t += 0.055f + 0.010f * i }
        noise(t, 0.20f, 0.35f, 90f, 700f) { (1f - it) * (1f - it) }; tone(t, 115f, 0.6f, 0.05f, 0.004f)
    }),
    /** The gust, still far off, from its side: it comes on over the ridge. Before anything moves. */
    RUSH(1.8f, 0.26f, priority = 3, make = {
        noise(0f, 1.8f, 0.55f, 260f, 1300f) { x -> if (x < 0.72f) { val y = x / 0.72f; 0.12f + 0.88f * y * y } else { val y = (1f - x) / 0.28f; y * y } }
        whistle(0.1f, 1.7f, 0.30f, 420f, 760f, 0.12f)
    }),
    /** A rope that a hand holds in the wind: long, low, under load; it does not give. */
    STRAIN(1.1f, 0.30f, gapMs = 500, wobble = 0.10f, make = {
        creak(0f, 0.95f, 30f, 46f, 210f, 0.65f); creak(0.10f, 0.85f, 17f, 25f, 330f, 0.35f)
        each(0f, 1.05f) { _, t -> val x = t / 1.05f; 0.16f * sin(TAU * 196f * t + 1.2f * sin(TAU * 11f * t)) * sin(TAU * 0.5f * x) }
    }),
    /** The wind drops: the rope lets go of its load, settles, and hangs still. */
    EASE(1.2f, 0.26f, priority = 3, wobble = 0.02f, make = {
        noise(0f, 0.9f, 0.40f, 180f, 900f) { x -> (1f - x) * (1f - x) }
        creak(0f, 0.34f, 60f, 16f, 300f, 0.45f); wood(0.36f, 392f, 0.45f); wood(0.52f, 330f, 0.25f)
        pluck(0.36f, 55, 0.35f); pluck(0.40f, 62, 0.20f)
    }),
    GUST(2.4f, 0.40f, peak = 0.7f, priority = 4, make = {
        noise(0f, 2.4f, 0.6f, 70f, 380f) { x -> if (x < 0.18f) x / 0.18f else { val y = (1f - x) / 0.82f; y * y } }
        noise(0.1f, 2.0f, 0.25f, 400f, 1500f) { x -> if (x < 0.15f) x / 0.15f else { val y = (1f - x) / 0.85f; y * y * y } }
    }),
    BELL(2.8f, 0.34f, priority = 4, wobble = 0f, make = {
        tone(0f, 262f, 0.30f, 0.9f, 0.006f); tone(0f, 523f, 0.45f, 0.65f, 0.004f); tone(0f, 624f, 0.20f, 0.45f, 0.004f)
        tone(0f, 784f, 0.14f, 0.35f, 0.003f); tone(0f, 1049f, 0.16f, 0.22f, 0.002f); tone(0f, 1397f, 0.06f, 0.10f, 0.002f)
    }),

    // Hob, whom they look for.
    /** Somewhere far off somebody whistles the theme's first three notes, and stops. Its level is by expedition: [Director]. */
    WHISTLE(2.3f, 0.12f, peak = 0.5f, priority = 1, wobble = 0f, make = { whistled(intArrayOf(86, 91, 95), floatArrayOf(0.02f, 0.48f, 0.94f), 1.55f, 0.6f); far() }),
    /** Hob, close by, quicker; he breaks off on the third note: somebody is there. */
    WHISTLED(0.64f, 0.16f, peak = 0.5f, priority = 5, wobble = 0f, make = { whistled(intArrayOf(86, 91, 95), floatArrayOf(0.01f, 0.20f, 0.39f), 0.62f, 0.6f) }),

    /** Hob, alone on his ledge, with all the voice he has: his three notes, D, G, B, and he stays on the last. Nobody has heard him speak before. */
    HAIL(1.10f, 0.36f, gapMs = 2000, priority = 6, wobble = 0f, make = { utter(FOLK[6], "o 5.4 5.4 .15|_ 0 0 .04|o 10.4 10.4 .16|_ 0 0 .03|o-a 13.4 14.4 .16|a 14.4 14.4 .36|a-o 14.4 11.4 .16".split("|").map { Syllable(it) }) }),
    /** Dot, for every hand's breadth he comes up: "one!" It is made on G; the haul takes it up the scale. */
    COUNT(0.17f, 0.20f, gapMs = 200, priority = 3, wobble = 0f, make = { utter(FOLK[3], "i 4.3 4.3 .05|e 4.3 5.3 .09".split("|").map { Syllable(it) }) }),

    // On the player's hand: tiny, and near.
    /** Three of them at once, when the hand is too fast. */
    OH(0.42f, 0.15f, gapMs = 1000, make = { for ((p, y) in listOf(2 to "u-o 3 8 .16|o 8 5 .16", 5 to "o 0 5 .14|o 5 3 .16", 1 to "u-o 1 5 .15|o 5 3 .22")) utter(FOLK[p], y.split("|").map { Syllable(it) }) }),
    /** A smack into the mitten, and off it goes. */
    KISS(0.30f, 0.17f, gapMs = 1000, make = {
        noise(0f, 0.10f, 0.22f, 2200f, 4200f) { x -> x * x }
        bend(0.095f, 0.075f, 620f, 1750f, 0.7f) { x -> (1f - x) * (1f - x) }
        noise(0.095f, 0.03f, 0.5f, 900f, 4200f) { x -> (1f - x) * (1f - x) }
    }),
    /** A mitten on a fingertip. */
    FIVE(0.20f, 0.22f, gapMs = 150, make = { noise(0f, 0.07f, 0.9f, 300f, 2400f) { x -> (1f - x) * (1f - x) * (1f - x) }; tone(0f, 250f, 0.45f, 0.022f, 0.003f) }),
    /** Five pairs of mittens. */
    APPLAUSE(1.7f, 0.20f, gapMs = 1000, make = {
        for (k in 0 until 5) { var t = 0.05f * k; val every = 0.17f + 0.018f * k; while (t < 1.55f) {
            val loud = 0.55f * min(1f, t / 0.25f + 0.4f) * min(1f, (1.65f - t) / 0.5f)
            noise(t, 0.045f, loud, 260f + 50f * k, 1700f + 250f * k) { x -> (1f - x) * (1f - x) }; t += every * (0.92f + 0.16f * rnd.nextFloat()) } }
    }),
    /** Somebody hums in their sleep. */
    DREAM(1.05f, 0.12f, gapMs = 1000, make = { utter(FOLK[2], "m 0 2 .34|m-u 2 -2 .30|m -2 -5 .38".split("|").map { Syllable(it) }) }),

    // The small stories of 2, 4, 6 and 7 ([Tale]).
    /** Bram puts his weight into it. */
    HEAVE(0.55f, 0.17f, gapMs = 400, make = { utter(FOLK[1], "m 0 3 .20|u 3 -2 .30".split("|").map { Syllable(it) }) }),
    /** Heels that slide through the snow, and dig in. */
    SCUFF(0.9f, 0.18f, gapMs = 1000, make = { for (i in 0 until 5) noise(0.17f * i, 0.15f, 0.7f - 0.08f * i, 350f + 40f * i, 2100f) { x -> sin(TAU * 0.5f * x) }; tone(0.72f, 170f, 0.4f, 0.03f, 0.004f) }),
    /** Teeth. */
    CHATTER(0.95f, 0.13f, gapMs = 1000, make = { var t = 0f; var i = 0; while (t < 0.88f) { wood(t, 1250f + 130f * (i % 3), 0.35f + 0.25f * sin(TAU * 1.1f * t).coerceAtLeast(0f)); t += 0.052f + 0.012f * rnd.nextFloat(); i++ } }),
    /** A boot, down on the ice with all she has. */
    STAMP(0.45f, 0.24f, make = { tone(0f, 150f, 0.8f, 0.035f, 0.002f); wood(0f, 610f, 0.5f); brass(0.004f, 1720f, 0.14f, 0.07f); noise(0f, 0.06f, 0.4f, 300f, 2200f) { x -> (1f - x) * (1f - x) } }),
    /** All the air out. */
    PHEW(0.62f, 0.16f, gapMs = 1000, make = { noise(0f, 0.60f, 0.8f, 500f, 2300f) { x -> (if (x < 0.12f) x / 0.12f else (1f - x) / 0.88f).let { it * sqrt(it) } }; bend(0.02f, 0.4f, 760f, 330f, 0.14f) { x -> sin(TAU * 0.5f * x) } }),
    /** The cap goes, turning over. */
    FLIT(0.95f, 0.18f, gapMs = 1000, make = { for (i in 0 until 7) noise(0.02f + 0.115f * i, 0.10f, 0.65f - 0.07f * i, 420f + 60f * i, 2300f) { x -> sin(TAU * 0.5f * x) }; bend(0f, 0.55f, 420f, 1100f, 0.12f) { x -> sin(TAU * 0.5f * x) } }),
    /** Tea, too hot. */
    SLURP(0.62f, 0.14f, gapMs = 1000, make = { noise(0f, 0.42f, 0.6f, 900f, 3400f) { x -> x * (0.65f + 0.35f * sin(TAU * 13f * x)) }; bend(0.05f, 0.37f, 520f, 1250f, 0.12f) { x -> x }; bend(0.46f, 0.07f, 480f, 300f, 0.4f) { x -> 1f - x } }),

    // Free Climb's own stories, and the six when their mountain comes.
    /** All six at once: air in, and up it goes. */
    GASP(0.42f, 0.24f, gapMs = 1000, priority = 3, make = {
        for (p in 0..5) utter(FOLK[p], "_ 0 0 ${0.012f * ((p * 5) % 6)}|u-a ${p % 3} ${7 + p % 4} .10|a-e ${7 + p % 4} ${9 + p % 3} .15".split("|").map { Syllable(it) })
        noise(0f, 0.26f, 1.2f, 700f, 3600f) { x -> x * (1f - x) * 4f }
    }),
    /** Two who cannot stop laughing, mittens before their mouths. */
    GIGGLE(0.95f, 0.14f, gapMs = 1000, make = {
        for ((p, y) in listOf(3 to "i 7 5 .07|_ 0 0 .05|i 6 4 .07|_ 0 0 .05|i 7 5 .07|_ 0 0 .06|i 4 2 .07|_ 0 0 .06|i 2 0 .12", 2 to "_ 0 0 .16|e 7 5 .08|_ 0 0 .06|e 6 4 .08|_ 0 0 .07|e 4 2 .08|_ 0 0 .07|e 2 -1 .13")) utter(FOLK[p], y.split("|").map { Syllable(it) })
    }),
    // The first minute: the six and the player's open hand (Tentside).
    /** "Over here!", three of them, across each other. */
    HITHER(1.05f, 0.23f, gapMs = 2000, priority = 3, make = {
        for ((p, y) in listOf(3 to "i 2 8 .11|_ 0 0 .05|i 5 10 .20|_ 0 0 .16|i 4 9 .11|_ 0 0 .04|i 7 11 .22", 2 to "_ 0 0 .17|e-i 1 7 .16|_ 0 0 .06|a-i 5 9 .30", 5 to "_ 0 0 .40|o 0 7 .15|_ 0 0 .05|o-a 5 9 .32")) utter(FOLK[p], y.split("|").map { Syllable(it) })
    }),
    /** A boot of nothing at all on a warm palm: flesh gives, and does not ring. */
    SKIN(0.16f, 0.24f, gapMs = 25, priority = 2, wobble = 0.12f, make = { bend(0f, 0.12f * near(0.1f), 172f, 96f, 0.75f) { x -> (1f - x) * (1f - x) * (if (x < 0.06f) x / 0.06f else 1f) }; noise(0f, 0.045f, 0.32f, 140f, 720f) { x -> (1f - x) * (1f - x) } }),
    /** Two more who should not laugh now, and do. */
    TITTER(0.85f, 0.13f, gapMs = 1000, make = {
        for ((p, y) in listOf(5 to "o 7 9 .06|_ 0 0 .06|o 5 7 .06|_ 0 0 .05|o 7 9 .06|_ 0 0 .07|o 4 5 .07|_ 0 0 .06|o 2 0 .14", 4 to "_ 0 0 .22|u 5 7 .07|_ 0 0 .07|u 3 5 .07|_ 0 0 .06|u 5 3 .08|_ 0 0 .06|u 1 -2 .15")) utter(FOLK[p], y.split("|").map { Syllable(it) })
    }),
    /** Six breaths drawn in, and kept. */
    BREATH(0.50f, 0.17f, gapMs = 800, priority = 3, make = {
        noise(0f, 0.46f, 0.7f, 900f, 3000f) { x -> x * sqrt(x) * (if (x > 0.9f) (1f - x) / 0.1f else 1f) }; noise(0.05f, 0.40f, 0.4f, 1800f, 5200f) { x -> x * x * (if (x > 0.88f) (1f - x) / 0.12f else 1f) }
        bend(0.06f, 0.38f, 500f, 900f, 0.07f) { x -> x * (1f - x) * 4f }
    }),
    /** The poles go into one another, piece by piece, and stand. */
    POLES(0.55f, 0.24f, make = { for ((i, t) in floatArrayOf(0f, 0.085f, 0.16f, 0.225f).withIndex()) { wood(t, 560f + 95f * i, 0.45f + 0.08f * i); tone(t, 300f + 40f * i, 0.2f, 0.02f) }; wood(0.33f, 392f, 0.9f); tone(0.33f, 196f, 0.4f, 0.05f, 0.003f) }),
    /** The cloth fills and is taut. */
    CANVAS(0.45f, 0.26f, make = { noise(0f, 0.10f, 0.5f, 300f, 2400f) { x -> x * x }; noise(0.09f, 0.26f, 0.9f, 160f, 1700f) { x -> (1f - x) * (1f - x) * (1f - x) }; tone(0.09f, 118f, 0.8f, 0.06f, 0.004f) }),

    /** "Here! Here! Take it!" Ada, on Bram's shoulders, with the rope's end over her head: the one call of the first minute that nobody may miss. */
    HERE(1.12f, 0.36f, gapMs = 2000, priority = 5, wobble = 0.02f, make = { utter(FOLK[0], "i 7 12 .15|_ 0 0 .07|i 7 12 .15|_ 0 0 .08|e-a 9 16 .22|a-i 16 12 .34".split("|").map { Syllable(it) }) }),

    // 7: Fitz and the lantern.
    /** It goes over, and round, and round, and lies. */
    CLATTER(1.05f, 0.22f, gapMs = 1000, priority = 3, make = {
        val hz = floatArrayOf(1480f, 1130f, 1720f, 1290f, 1560f, 1210f, 1430f); var t = 0f
        for (i in hz.indices) { val k = 1f - 0.12f * i; brass(t, hz[i], 0.5f * k, 0.05f); wood(t, 420f + 70f * (i % 3), 0.5f * k); t += 0.17f - 0.012f * i }
        noise(0f, 0.09f, 0.4f, 300f, 2600f) { x -> (1f - x) * (1f - x) }
    }),
    /** "Oh." Fitz, to a lantern. */
    MIFFED(0.55f, 0.24f, gapMs = 1000, priority = 3, make = { utter(FOLK[5], "o 3 9 .12|o 9 6 .08|o 6 -3 .32".split("|").map { Syllable(it) }) }),

    /** Somebody else. */
    SHY(0.24f, 0.10f, gapMs = 1000, wobble = 0.03f, make = { utter(SOMEBODY, listOf(Syllable("u 1 3 .20"))) }),
    SHY_WAVES(0.72f, 0.11f, gapMs = 1000, wobble = 0.03f, make = { utter(SOMEBODY, "m-u 3 3 .20|_ 0 0 .05|u 0 0 .42".split("|").map { Syllable(it) }) }),

    // While the camp stands and its mountain is not ready ([Tentside.waits]).
    /** Snow that gathers round the tent: goes round; its level and pitch rise with the wait. */
    DRIFT(3f, 0.26f, peak = 0.6f, seam = 0.8f, make = { noise(0f, 3.8f, 0.55f, 260f, 1250f) { x -> 0.72f + 0.28f * sin(TAU * 3.8f / 3f * 2f * x) }; whistle(0f, 3.8f, 0.30f, 520f, 900f, 0.16f) }),
    /** One step of what is on its way: D of the band's middle, played up from there ([Tentside]). */
    BUD(0.9f, 0.17f, gapMs = 200, priority = 3, wobble = 0f, make = { box(0f, 74, 0.45f); tone(0.004f, 293.7f, 0.30f, 0.16f, 0.02f); tone(0f, 1174.7f, 0.05f, 0.10f, 0.01f) }),

    // The room (Roomside).
    /** A contour line that is being drawn, a soft pencil over paper, with a grain of the music's notes in it. Level and pitch follow how fast. */
    CONTOUR(2f, 0.20f, peak = 0.5f, seam = 0.4f, make = {
        noise(0f, 2.4f, 0.60f, 450f, 1700f) { x -> val a = abs(sin(TAU * 21f * x)); (0.35f + 0.65f * a * a) * (0.75f + 0.25f * sin(TAU * 2.4f * x)) }
        for (i in 0 until 26) tone(i * 0.09f + 0.02f * rnd.nextFloat(), floatArrayOf(587.3f, 784f, 987.8f)[rnd.nextInt(3)], 0.05f + 0.05f * rnd.nextFloat(), 0.02f, 0.004f)
    }),
    /** A long rope drawn tight, D of the band's bass; slack it is played lower. */
    HUM(2f, 0.24f, peak = 0.5f, seam = 0.4f, make = { each(0f, 2.4f) { _, t -> (0.8f + 0.2f * sin(TAU * 1.5f * t)) * (0.42f * sin(TAU * 146.8f * t) + 0.30f * sin(TAU * 293.9f * t) + 0.16f * sin(TAU * 440.8f * t) + 0.06f * sin(TAU * 734.5f * t)) } }),
    /** Tied, and it rings from one end of the room to the other. */
    TWANG(1.2f, 0.30f, gapMs = 400, priority = 4, wobble = 0f, make = { wood(0f, 440f, 0.4f); tone(0f, 146.8f, 0.8f, 0.32f, 0.003f); tone(0f, 293.7f, 0.5f, 0.24f, 0.003f); tone(0.002f, 440.5f, 0.25f, 0.15f); tone(0.002f, 587.3f, 0.14f, 0.10f) }),

    // The hand of light that shows the way (view/Guide.kt).
    /** It is there: G and D, low and soft, as if somebody lit a lamp. */
    LIGHT(1.3f, 0.10f, gapMs = 1500, wobble = 0f, make = { each(0f, 1.3f) { _, t -> val a = min(1f, t / 0.16f); val z = (1f - t / 1.3f).coerceAtLeast(0f); a * a * (3f - 2f * a) * z * z * (0.5f * sin(TAU * 196f * t) + 0.45f * sin(TAU * 293.7f * t) + 0.16f * sin(TAU * 392.4f * t) + 0.05f * sin(TAU * 588f * t)) } }),
    /** The climber of light steps on its palm: the B that was missing from the chord. */
    LIGHTER(0.8f, 0.09f, gapMs = 1500, wobble = 0f, make = { each(0f, 0.8f) { _, t -> val a = min(1f, t / 0.05f); val z = (1f - t / 0.8f).coerceAtLeast(0f); a * z * z * (0.7f * sin(TAU * 493.9f * t) + 0.25f * sin(TAU * 246.9f * t) + 0.06f * sin(TAU * 988.5f * t)) } }),

    // 1: Evan has rock under him again.
    /** "Mmmm", into the rock. */
    HUG(0.52f, 0.18f, gapMs = 400, priority = 3, wobble = 0f, make = { utter(FOLK[4], "m 0 5 .18|m-o 5 -2 .30".split("|").map { Syllable(it) }) }),
    /** And a little tune, for nothing has happened. */
    HUMS(0.62f, 0.15f, gapMs = 400, priority = 3, wobble = 0f, make = { utter(FOLK[4], "m 5 5 .11|_ 0 0 .05|m 7 7 .11|_ 0 0 .05|m 5 5 .09|m 3 0 .16".split("|").map { Syllable(it) }) }),

    // 5: Dot's shadow animals on the tent, and she speaks for them.
    /** A hare: hop, hop. */
    HARE(0.42f, 0.19f, gapMs = 200, priority = 3, wobble = 0f, make = { utter(FOLK[3], "i 5 9 .07|_ 0 0 .09|i 7 12 .07|_ 0 0 .02|i 12 10 .10".split("|").map { Syllable(it) }) }),
    /** A wolf, as big as she can. */
    WOLF(0.72f, 0.25f, gapMs = 400, priority = 4, wobble = 0f, make = { utter(FOLK[3], "o -12 -10 .22|o-a -10 -5 .24|a -5 -9 .22".split("|").map { Syllable(it) }); noise(0f, 0.70f, 0.22f, 180f, 800f) { x -> (1f - x) * (0.55f + 0.45f * sin(TAU * 21f * x)) } }),
    /** It bites: "am!" */
    SNAP_AT(0.20f, 0.24f, gapMs = 200, priority = 4, make = { utter(FOLK[3], "a 2 -4 .09|m -4 -5 .06".split("|").map { Syllable(it) }); wood(0.085f, 620f, 0.35f) }),
    /** Evan believes it. */
    SQUEAK(0.30f, 0.21f, gapMs = 400, priority = 4, wobble = 0f, make = { utter(FOLK[4], "i 9 17 .11|i 17 14 .15".split("|").map { Syllable(it) }) }),

    // 6: Bram has to sneeze, on ice that groans.
    /** "ah", and again. */
    AH(0.36f, 0.19f, gapMs = 100, priority = 4, wobble = 0f, make = { utter(FOLK[1], "a -3 1 .16|a-o 1 -1 .17".split("|").map { Syllable(it) }) }),
    /** "aaaAAAH", up and up; it does not end, it is ended: a mitten. */
    AHH(0.57f, 0.26f, gapMs = 400, priority = 5, wobble = 0f, make = { utter(FOLK[1], "a -1 3 .20|a 3 11 .37".split("|").map { Syllable(it) }) }),
    /** The mitten, and what is left of it behind. */
    NOSE(0.20f, 0.22f, gapMs = 400, priority = 5, wobble = 0f, make = { noise(0f, 0.06f, 0.7f, 140f, 900f) { x -> (1f - x) * (1f - x) }; utter(FOLK[1], "_ 0 0 .03|m 6 2 .11".split("|").map { Syllable(it) }) }),
    /** Six breaths let go of at last. */
    RELIEF(0.75f, 0.18f, gapMs = 1000, priority = 4, make = { noise(0f, 0.72f, 0.7f, 320f, 1700f) { x -> (if (x < 0.15f) x / 0.15f else (1f - x) / 0.85f).let { it * sqrt(it) } }; utter(FOLK[1], "_ 0 0 .08|o 1 -5 .40".split("|").map { Syllable(it) }) }),
    /** And Evan. */
    TSCHI(0.20f, 0.14f, gapMs = 1000, priority = 5, wobble = 0f, make = { utter(FOLK[4], "i 13 16 .05|_ 0 0 .11".split("|").map { Syllable(it) }); noise(0.05f, 0.10f, 0.8f, 1900f, 5200f) { x -> (1f - x) * (1f - x) } }),

    // From one mountain to the next.
    /** The old one goes down into the snow. */
    SINK(1.8f, 0.34f, priority = 4, wobble = 0.03f, make = {
        noise(0f, 1.75f, 0.60f, 130f, 720f) { x -> if (x < 0.16f) x / 0.16f else { val y = (1f - x) / 0.84f; y * y } }
        noise(0.05f, 1.1f, 0.35f, 700f, 2400f) { x -> if (x < 0.2f) x / 0.2f else { val y = (1f - x) / 0.8f; y * y * y } }
        bend(0.1f, 0.9f, 230f, 95f, 0.35f) { x -> sin(TAU * 0.5f * x) }
        tone(0.95f, 120f, 0.35f, 0.07f, 0.02f)
    }),
    /** The new one comes up through it: the foot, two shoulders, the summit, then the ledges, one by one (Rise in view/Cut.kt). */
    RISE(3f, 0.34f, priority = 4, wobble = 0f, make = {
        noise(0f, 2.3f, 0.60f, 110f, 460f) { x -> min(1f, x / 0.12f) * min(1f, (1f - x) / 0.35f) * (0.75f + 0.25f * sin(TAU * 21f * x) * sin(TAU * 8f * x)) }
        noise(0.1f, 2.0f, 0.14f, 700f, 2200f) { x -> sin(TAU * 0.5f * x) }
        for (i in 0 until 26) wood(0.2f + 1.7f * rnd.nextFloat(), 210f + 260f * rnd.nextFloat(), 0.14f + 0.14f * rnd.nextFloat())
        for ((t, hz) in listOf(0.58f to 150f, 1.14f to 165f, 1.38f to 185f, 1.86f to 130f)) { tone(t, hz, if (t > 1.8f) 0.65f else 0.40f, 0.075f, 0.008f); noise(t, 0.22f, 0.25f, 160f, 900f) { x -> (1f - x) * (1f - x) } }
        for ((i, n) in intArrayOf(62, 67, 71, 74, 79).withIndex()) wood(1.95f + 0.11f * i, hz(n), 0.30f)
    }),
    /** The card: a sheet turned over and laid down. */
    PAPER(0.5f, 0.16f, priority = 3, make = {
        for (i in 0 until 14) noise(0.018f * i + 0.008f * rnd.nextFloat(), 0.022f, 0.20f + 0.35f * rnd.nextFloat() * sin(TAU * 0.5f * i / 14f), 1000f, 3600f) { x -> (1f - x) * (1f - x) }
        noise(0f, 0.30f, 0.25f, 600f, 2600f) { x -> sin(TAU * 0.5f * x) }; noise(0.31f, 0.09f, 0.40f, 220f, 1500f) { x -> (1f - x) * (1f - x) }; tone(0.31f, 190f, 0.20f, 0.02f, 0.004f)
    }),

    /** The find, stamped on the photograph: a wooden stamp with a rubber face, a sheet, a table; and it comes off again. */
    SEAL(0.42f, 0.28f, priority = 3, wobble = 0.02f, make = {
        noise(0f, 0.035f, 0.8f, 240f, 1500f) { x -> (1f - x) * (1f - x) }; tone(0f, 128f, 0.9f, 0.045f, 0.002f); tone(0.002f, 236f, 0.4f, 0.028f, 0.002f); wood(0.006f, 390f, 0.35f)
        noise(0.17f, 0.05f, 0.16f, 500f, 2100f) { x -> x * (1f - x) * 4f }; wood(0.215f, 520f, 0.10f)
    }),

    // The end.
    /** All six up, for whoever has turned the music off: else the band plays [Piece.UP]. */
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

    override val slot get() = ordinal
    override fun render(): FloatArray = take(0)
    /** The [n]th take: from 1 on every layer is struck a little differently. */
    fun take(n: Int): FloatArray = Tape(seconds + seam, name.hashCode() + n, if (n == 0) 0f else 1f).also(make).close(seam, peak)
    override val rest get() = when (this) { HORN, FLIT, OH, STAMP, PHEW, CHATTER, GIGGLE, TITTER, CLATTER, MIFFED, SHY, SHY_WAVES -> REST; else -> 0f }

    override val label = name.lowercase()
}
