package com.jamesashley.expedition.audio

import kotlin.random.Random

/** What one instrument plays in a [Piece]: notes by seconds, not beats ([Note.beat], [Note.len]). The rest as in [Part]. */
internal class Line(val tool: Tool, val gain: Float, val pan: Float, val room: Float, val notes: List<Note>)

/**
 * A few seconds of music for one moment, played once by the [Band] in its own instruments while the theme is silent: one for each
 * thing that is found on a summit, in the mood of Ada's line in levels/Pages.kt; one for the dawn of the last. All are cut from the
 * theme's first bar, D G B A. Second 0 is when the figures' scene begins (figure/Finale.kt); the notes sit on what they do in it.
 *
 * That bar is also what Hob whistles. As each find goes up ([SHOWN]), the music box, which nobody else plays till then, says as much
 * of it as they have found of him, always in the same octave and time: two notes; a third that is wrong; the third, late and from the other
 * side; all three; the fourth far off; the fourth too low and late; the fourth, barely touched; and in [HOB] all four, held.
 */
internal enum class Piece(val seconds: Float, vararg val lines: Line) {
    /** They are all up: the theme's last two bars. Only where the figures have no scene; else a horn call, and the scene's own bars. */
    UP(2.4f,
        Line(Tool.Horn, 0.17f, -0.10f, 0.45f, at("0:74:.8:.5 .55:78:.7:.25 .82:79:1:1.1")),
        Line(Tool.Reed, 0.13f, 0.05f, 0.35f, at("0:66:.8:.7 0:72:.8:.7 .82:67:1:1.0 .82:71:1:1.0")),
        Line(Tool.Bass, 0.42f, 0.20f, 0.20f, at("0:50:1 .28:62:.35 .55:57:.6 .82:55:1 1.1:62:.35 1.38:55:.6"))),

    /** 1, "He dropped a mitten. We follow.": up it goes, everyone hops, and off; two notes, and no more. */
    MITTEN(4.1f,
        Line(Tool.Box, HIS, 0f, 0.50f, at("0.3:74:.9 .58:79:1")),
        Line(Tool.Zither, 0.46f, 0.10f, 0.35f, at("1.19:67:.6 1.67:71:.8 1.90:72:.6 2.14:74:.9 2.62:71:.7 3.09:69:.8 3.57:74:1")),
        Line(Tool.Bass, 0.44f, 0.20f, 0.20f, at("1.19:55:1 1.67:55:.9 1.90:62:.5 2.14:59:.8 2.38:62:.5 2.62:52:.9 2.86:64:.5 3.09:57:.8 3.57:50:1 3.85:57:.4"))),

    /** 2, "His campfire is cold.": the third note is the wrong one, and shivers between that and the right one; his mug is turned over, and nothing comes out. */
    COLD(4.6f,
        Line(Tool.Box, HIS, 0f, 0.50f, at("0.3:74:.8 .58:79:.9 .86:82:.8")),
        Line(Tool.Zither, 0.42f, -0.10f, 0.45f, at("0.3:50:.7") + shiver(1.35f, 1.10f, 82, 83) + at("2.5:79:.5 2.6:74:.5 2.7:70:.5 2.8:67:.5")),
        Line(Tool.Glass, 0.22f, 0.35f, 0.70f, at("1.4:94:.6 3.05:91:.4")),
        Line(Tool.Reed, 0.09f, -0.30f, 0.60f, at("1.2:62:1:2.6 1.2:70:.6:2.4")),
        Line(Tool.Bass, 0.40f, 0.20f, 0.20f, at("3.3:55:.7 3.65:50:.9"))),

    /** 3, "His other mitten. Best hurry.": two notes on the left for the one mitten, and the third, late, on the right for the other; they sway side by side, and it hurries off. */
    PAIR(4.9f,
        Line(Tool.Box, HIS, -0.55f, 0.45f, at("0.3:74:.9 .58:79:1 1.96:79:.6 2.94:79:.6")),
        Line(Tool.Box, HIS, 0.55f, 0.45f, at("1.25:83:1 2.45:83:.6 3.43:83:.7")),
        Line(Tool.Zither, 0.46f, 0.40f, 0.30f, at("1.25:67:.8 1.96:71:.6 2.45:74:.6 2.94:71:.6 3.43:74:.8 3.65:76:.8 3.85:78:.9 4.05:84:1")),
        Line(Tool.Bass, 0.44f, 0.10f, 0.20f, at("0.3:55:.7 1.25:55:1 1.96:52:.8 2.45:59:.6 2.94:52:.8 3.43:50:.9 3.65:57:.6 3.85:50:.7 4.05:50:1"))),

    /** 4, "His rope, cut.": his three notes, and once more, one for each hand it goes through; the fourth never comes. */
    CUT(5.0f,
        Line(Tool.Box, HIS, 0f, 0.50f, at("0.3:74:.8 .58:79:.9 .86:83:.9")),
        Line(Tool.Zither, 0.48f, -0.10f, 0.55f, at("0.3:50:.5 1.24:62:.8 1.58:67:.8 1.92:71:.9")),
        Line(Tool.Reed, 0.11f, 0f, 0.55f, at("2.6:52:1:2.0 2.6:59:.8:2.0 2.8:64:.6:1.8"))),

    /** 5, "His lantern, still lit.": it goes up and shines; far out a horn has the fourth note, and all listen. */
    LANTERN(4.7f,
        Line(Tool.Box, HIS, 0f, 0.55f, at("0.4:74:.9 .68:79:.9 .96:83:1")),
        Line(Tool.Glass, 0.24f, 0.25f, 0.70f, at("0.96:91:.6 1.3:95:.7 1.65:98:.9 4.1:91:.5")),
        Line(Tool.Reed, 0.12f, -0.20f, 0.55f, at("0.7:62:.8:3.2 1.5:67:.7:2.4 1.75:74:.8:2.2")),
        Line(Tool.Horn, 0.11f, -0.60f, 0.95f, at("2.1:69:1:1.3"))),

    /** 6, "Half of Hob's ski. We did not say much.": two chords, the fourth note late and an octave down, and one up as Ada lifts her head. */
    SKI(4.9f,
        Line(Tool.Box, HIS, 0f, 0.55f, at("0.3:74:.7 .58:79:.75 .86:83:.8")),
        Line(Tool.Reed, 0.14f, 0f, 0.50f, at("0.3:60:.8:1.8 .3:64:.8:1.8 .3:67:.6:1.8 2.3:59:.8:2.1 2.3:62:.8:2.1 2.3:67:.7:2.1")),
        Line(Tool.Zither, 0.44f, -0.10f, 0.55f, at("1.75:69:.9 2.5:67:.7 3.4:74:.7"))),

    /** 7, "A fire, still warm. He is close.": the fourth note, touched and let go; the harmonium glows, the kettle bubbles, and it all looks up. */
    WARM(4.8f,
        Line(Tool.Box, HIS, 0f, 0.50f, at("0.3:74:.9 .58:79:.9 .86:83:1 1.15:81:.5 1.37:83:.4")),
        Line(Tool.Reed, 0.15f, 0.05f, 0.35f, at("0.1:55:.8:1.9 .1:59:.8:1.9 .1:62:.8:1.9 2.1:60:.9:1.0 2.1:64:.9:1.0 2.1:67:.8:1.0 3.2:60:.9:1.2 3.2:62:.9:1.2 3.2:66:.9:1.2")),
        Line(Tool.Zither, 0.42f, -0.15f, 0.30f, at("2.1:72:.8 2.6:67:.6")),
        Line(Tool.Box, 0.26f, 0.35f, 0.45f, at("2.2:91:.5 2.42:96:.5 2.65:95:.5 2.9:98:.6 3.2:86:.8 3.45:88:.8 3.7:90:.9 3.95:93:1")),
        Line(Tool.Bass, 0.40f, 0.20f, 0.20f, at("0.1:55:1 1.2:50:.6 2.1:48:.9 2.6:55:.4 3.2:50:1 3.7:57:.5"))),

    /**
     * Hob is found (figure/Meeting.kt): he whistles his three notes and breaks off as he looks up; the music box says them again, and as he is held it
     * finds the fourth, which he never had, with a bell on it; another as he flies into the basket. Second 0 is when they reach him.
     */
    HOB(STILL,
        Line(Tool.Reed, 0.12f, 0f, 0.50f, at("0.6:55:.6:1.1 .6:62:.6:1.1 1.75:50:.8:1.2 1.75:57:.7:1.2 1.75:66:.7:1.2")),
        Line(Tool.Box, HIS, 0f, 0.55f, at("0.90:74:.8 1.18:79:.9 1.46:83:.9 1.75:81:1")),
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

/** Seconds into a scene when the find goes up (the first key in Finale.cast), and Hob's notes with it; on 5 it is a tenth later. How loud the music box plays them. */
internal const val SHOWN = 0.30f
private const val HIS = 0.44f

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
