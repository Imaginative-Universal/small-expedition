package com.jamesashley.expedition.audio

import kotlin.random.Random

/** What one instrument plays in a [Piece]: notes by seconds, not beats ([Note.beat], [Note.len]). The rest as in [Part]. */
internal class Line(val tool: Tool, val gain: Float, val pan: Float, val room: Float, val notes: List<Note>)

/**
 * A few seconds of music for one moment, played once by the [Band] in its own instruments while the theme is silent: one for each
 * thing that is found on a summit, in the mood of Ada's line in levels/Pages.kt; one for the dawn of the last. All are cut from the
 * theme's first bar, D G B A. Second 0 is when the figures' scene begins (figure/Finale.kt); the notes sit on what they do in it.
 */
internal enum class Piece(val seconds: Float, vararg val lines: Line) {
    /** They are all up: the theme's last two bars. Only where the figures have no scene; else a horn call, and the scene's own bars. */
    UP(2.4f,
        Line(Tool.Horn, 0.17f, -0.10f, 0.45f, at("0:74:.8:.5 .55:78:.7:.25 .82:79:1:1.1")),
        Line(Tool.Reed, 0.13f, 0.05f, 0.35f, at("0:66:.8:.7 0:72:.8:.7 .82:67:1:1.0 .82:71:1:1.0")),
        Line(Tool.Bass, 0.42f, 0.20f, 0.20f, at("0:50:1 .28:62:.35 .55:57:.6 .82:55:1 1.1:62:.35 1.38:55:.6"))),

    /** 1, "He dropped a mitten. We follow.": up it goes, everyone hops, and off, with the tune still open. */
    MITTEN(4.1f,
        Line(Tool.Box, 0.44f, 0.10f, 0.35f, at("0.45:74:.7 .70:79:.8 .95:83:.9 1.25:81:1 1.70:83:.7 1.91:84:.7 2.12:86:.9 2.54:83:.6 2.75:79:.7 3.05:81:.7 3.32:86:1")),
        Line(Tool.Bass, 0.44f, 0.20f, 0.20f, at("1.25:50:1 1.70:55:1 1.91:62:.5 2.12:59:.8 2.33:62:.5 2.54:52:.9 2.75:64:.5 3.05:57:.8 3.32:50:1 3.6:57:.4"))),

    /** 2, "His campfire is cold.": the tune sets out in the minor and shivers; the cup is empty. */
    COLD(4.6f,
        Line(Tool.Zither, 0.42f, -0.10f, 0.45f, at("0.4:62:.8 .65:67:.8 .9:70:.9 1.2:69:1") + shiver(1.35f, 1.55f, 81, 82)),
        Line(Tool.Glass, 0.22f, 0.35f, 0.70f, at("0.9:91:.6 1.2:93:.9 2.9:86:.7")),
        Line(Tool.Reed, 0.09f, -0.30f, 0.60f, at("1.2:62:1:2.6 1.2:69:.6:2.4")),
        Line(Tool.Bass, 0.40f, 0.20f, 0.20f, at("3.0:55:.7 3.35:50:.9"))),

    /** 3, "His other mitten. Best hurry.": two halves of the tune, left and right, come together, clap, and run. */
    PAIR(4.9f,
        Line(Tool.Box, 0.42f, -0.55f, 0.35f, at("0.35:74:.8 .95:83:.8 1.5:81:1 1.85:83:.7 2.18:83:.7 2.5:86:.9")),
        Line(Tool.Zither, 0.46f, 0.55f, 0.30f, at("0.65:67:.8 1.2:71:.8 1.5:69:1 1.85:67:.7 2.18:67:.7 2.5:71:.9 2.95:74:.8 3.15:76:.8 3.35:78:.9 3.55:81:.9 3.75:84:1")),
        Line(Tool.Bass, 0.44f, 0.10f, 0.20f, at("1.5:50:1 1.85:55:.9 2.18:55:.9 2.5:55:1 2.95:52:.8 3.15:52:.6 3.35:50:.9 3.55:50:.7 3.75:50:1"))),

    /** 4, "His rope, cut.": one note goes with it from hand to hand, and the tune's fourth never comes. */
    CUT(5.0f,
        Line(Tool.Zither, 0.48f, -0.10f, 0.55f, at("0.4:50:.5 1.1:62:.8 1.75:67:.8 2.4:71:.9")),
        Line(Tool.Reed, 0.11f, 0f, 0.55f, at("3.0:52:1:1.7 3.0:59:.8:1.7 3.2:64:.6:1.5"))),

    /** 5, "His lantern, still lit.": it goes up and shines; a horn calls far out, and all listen. */
    LANTERN(4.7f,
        Line(Tool.Glass, 0.24f, 0.25f, 0.70f, at("0.3:79:.5 .75:86:.6 1.2:91:.7 1.55:95:.8 1.85:98:.9 4.1:91:.5")),
        Line(Tool.Reed, 0.12f, -0.20f, 0.55f, at("0.7:62:.8:3.2 1.5:69:.7:2.4 1.75:74:.8:2.2")),
        Line(Tool.Horn, 0.10f, -0.60f, 0.95f, at("2.3:62:.8:.35 2.7:67:1:.9"))),

    /** 6, "Half of Hob's ski. We did not say much.": two chords, three notes down, and one up as Ada lifts her head. */
    SKI(4.9f,
        Line(Tool.Reed, 0.14f, 0f, 0.50f, at("0.3:60:.8:1.8 .3:64:.8:1.8 .3:67:.6:1.8 2.3:59:.8:2.1 2.3:62:.8:2.1 2.3:67:.7:2.1")),
        Line(Tool.Zither, 0.42f, -0.10f, 0.55f, at("0.8:71:.7 1.6:69:.7 2.4:67:.8 3.6:74:.7"))),

    /** 7, "A fire, still warm. He is close.": the harmonium glows, the kettle bubbles, and the tune looks up. */
    WARM(4.8f,
        Line(Tool.Reed, 0.15f, 0.05f, 0.35f, at("0.1:60:.8:1.9 .1:64:.8:1.9 .1:67:.8:1.9 2.1:59:.9:1.0 2.1:62:.9:1.0 2.1:67:.8:1.0 3.2:60:.9:1.2 3.2:62:.9:1.2 3.2:66:.9:1.2")),
        Line(Tool.Zither, 0.42f, -0.15f, 0.30f, at("0.4:67:.7 1.0:72:.8 1.3:71:.7 1.6:67:.6 2.1:74:.8 2.6:71:.6")),
        Line(Tool.Box, 0.26f, 0.35f, 0.45f, at("2.2:91:.5 2.42:95:.5 2.65:93:.5 2.9:98:.6 3.2:86:.8 3.45:88:.8 3.7:90:.9 3.95:93:1")),
        Line(Tool.Bass, 0.40f, 0.20f, 0.20f, at("0.1:48:1 .8:60:.4 1.2:55:.6 2.1:55:.9 2.6:62:.4 3.2:50:1 3.7:57:.5"))),

    /**
     * Hob is found (figure/Meeting.kt): he whistles his three notes and breaks off as he looks up; the music box says them again, and as he is held it
     * finds the fourth, which he never had; a bell as he flies into the basket. Second 0 is when they reach him.
     */
    HOB(STILL,
        Line(Tool.Reed, 0.12f, 0f, 0.50f, at("0.6:55:.6:1.1 .6:62:.6:1.1 1.75:50:.8:1.2 1.75:57:.7:1.2 1.75:66:.7:1.2")),
        Line(Tool.Box, 0.40f, -0.05f, 0.55f, at("0.90:74:.5 1.18:79:.6 1.46:83:.7 1.75:81:1")),
        Line(Tool.Glass, 0.20f, 0.20f, 0.75f, at("1.75:93:.7 2.4:98:.6"))),

    /**
     * The storm is over: the light comes down from the summit in [DAWN] seconds, slowly at first (view/PeakView.kt), and a run of
     * bells comes down with it, a note for each tenth of the way. On the last the light is at the camp and the theme begins.
     */
    LIGHT(DAWN + 0.6f,
        Line(Tool.Glass, 0.26f, 0.25f, 0.75f, falls(intArrayOf(98, 95, 93, 91, 86, 83), 0)),
        Line(Tool.Box, 0.34f, -0.05f, 0.55f, falls(intArrayOf(81, 79, 74, 71), 6)),
        Line(Tool.Reed, 0.15f, 0f, 0.50f, at("0.9:67:.5:3.5 1.7:74:.6:2.7 2.5:71:.8:1.9 3.2:62:.9:1.2 3.2:79:.5:1.2")),
        Line(Tool.Horn, 0.10f, -0.20f, 0.70f, at("2.6:71:.7:.9 3.6:69:.8:.8")));

    companion object {
        /** By the summit scene's number; 8 has none of its own: there the whole theme is played, and all seven sing it. */
        fun of(scene: Int): Piece? = when (scene) { 1 -> MITTEN; 2 -> COLD; 3 -> PAIR; 4 -> CUT; 5 -> LANTERN; 6 -> SKI; 7 -> WARM; else -> null }
    }
}

/** Seconds for which all stands still when Hob is found; he whistles at [HOB_WHISTLES] until he looks up, speaks at [HOB_SPEAKS], held, and flies at [HOB_FLIES] (HUGS, LIFT in figure/Meeting.kt). */
internal const val STILL = 3f
internal const val HOB_WHISTLES = 0f
internal const val HOB_SPEAKS = 1.85f
internal const val HOB_FLIES = 2.4f
/** Seconds the light of the last morning takes from the summit to the camp: DAWN in view/PeakView.kt. */
internal const val DAWN = 4.5f
/** The first bell of [Piece.LIGHT], seconds: what is asked for now is heard only when the buffer has run out ([Fader.AHEAD_S]). */
private const val FIRST_BELL = 0.50f

/** Notes from "second:midi:how hard:seconds held", the last only for what is blown. */
private fun at(s: String): List<Note> = s.split(" ").map { n -> val w = n.split(":"); Note(w[0].toFloat(), w[1].toInt(), w[2].toFloat(), w.getOrNull(3)?.toFloat() ?: 1f) }.sortedBy { it.beat }

/** Two notes in turn, very fast and uneven, swelling and dying. */
private fun shiver(from: Float, long: Float, a: Int, b: Int): List<Note> {
    val r = Random(21); val out = ArrayList<Note>(); var t = 0f; var k = 0
    while (t < long) { val x = t / long; out += Note(from + t, if (k++ % 2 == 0) a else b, 0.42f * kotlin.math.sin(3.1416f * x) + 0.05f, 0.1f); t += 0.065f + 0.02f * r.nextFloat() }
    return out
}

/** Bells at the moments when the light has done the [first]th tenth of its way and those after: it goes x (0.45 + 0.55 x) of the way in x of the time. */
private fun falls(midi: IntArray, first: Int) = midi.mapIndexed { i, n ->
    val way = (first + i) / 10f; val x = (-0.45f + kotlin.math.sqrt(0.45f * 0.45f + 4f * 0.55f * way)) / (2f * 0.55f)
    Note(FIRST_BELL + x * (DAWN - FIRST_BELL), n, 0.55f + 0.04f * (first + i), 1f)
}
