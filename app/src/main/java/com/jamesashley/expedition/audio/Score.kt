package com.jamesashley.expedition.audio

import kotlin.random.Random

/** One note: [beat] from the start of the pass, [midi] 69 = 440 Hz, [vel] 0..1, [len] in beats (what is plucked rings on regardless); [who] sings it. */
internal class Note(val beat: Float, val midi: Int, val vel: Float, val len: Float, val who: Int = 0)

/** What a part plays on: [Band] makes each. */
internal enum class Tool { Zither, Bass, Box, Glass, Drum, Reed, Horn, Voice }

/**
 * The players of the one theme. All read the same clock; only how loud each is follows the game ([Mood]). [gain] is their place in
 * the mix, [pan] -1..1, [room] how much goes to the reverb, [passes] what they play, pass after pass, round and round.
 */
internal enum class Part(val tool: Tool, val gain: Float, val pan: Float, val room: Float, val passes: Array<List<Note>>) {
    /** The camp's one voice: the tune an octave down. It rests, so that it can come back. */
    ZITHER(Tool.Zither, 0.50f, -0.15f, 0.30f, arrayOf(Theme.tune(-12), Theme.tune(-12, setOf(2)), Theme.tune(-12, setOf(1, 3)))),
    /** The waltz under it: the low string on one, two plucks after. */
    WALTZ(Tool.Bass, 0.42f, 0.20f, 0.20f, arrayOf(Theme.waltz(), Theme.waltz(thin = true), Theme.waltz())),
    /** Harmonium: a chord that swells and sinks over two bars. */
    REEDS(Tool.Reed, 0.15f, 0.05f, 0.35f, arrayOf(Theme.swells(), Theme.swells(), Theme.swells())),
    /** The music box answers where the tune holds its breath. */
    ANSWER(Tool.Box, 0.26f, 0.35f, 0.45f, arrayOf(Theme.answers(0), Theme.answers(1), Theme.answers(0))),
    /** The title's music box: the tune itself. */
    TUNE(Tool.Box, 0.46f, 0.10f, 0.35f, arrayOf(Theme.tune(0), Theme.tune(0, setOf(2, 3)), Theme.tune(0))),
    /** Night: a few notes of the tune, two octaves up, far apart. */
    GLASS(Tool.Glass, 0.24f, 0.30f, 0.70f, arrayOf(Theme.night(0), Theme.night(1), Theme.night(0))),
    /** Night: one reed held under it, a fifth when it opens. */
    THREAD(Tool.Reed, 0.09f, -0.30f, 0.60f, arrayOf(Theme.thread(), Theme.thread(), Theme.thread())),
    /** Storm: a heart: strong on one, weak on three. */
    PULSE(Tool.Drum, 0.60f, 0f, 0.25f, arrayOf(Theme.pulse(), Theme.pulse(), Theme.pulse())),
    /** Storm: a bare fifth, E and B. */
    DRONE(Tool.Reed, 0.13f, 0f, 0.40f, arrayOf(Theme.drone(), Theme.drone(), Theme.drone())),
    /** Storm: the tune's first three notes, and never the fourth. */
    SHARDS(Tool.Zither, 0.40f, 0.30f, 0.65f, arrayOf(Theme.shards(0), Theme.shards(1), Theme.shards(0))),
    /** The summit's horn: the tune, broad. */
    HORN(Tool.Horn, 0.20f, -0.10f, 0.45f, arrayOf(Theme.horn(), Theme.horn(), Theme.horn())),
    /** The last summit: all seven sing the tune, each as high as they are; Hob joins late. */
    CHOIR(Tool.Voice, 0.17f, 0f, 0.40f, arrayOf(Theme.choir()));
}

/** The theme: 32 bars of three beats, A A' B A', in G. The first five bars are the slice's title tune. */
internal object Theme {
    /** Seconds a beat. */
    const val BEAT = 0.42f
    const val BARS = 32
    const val BEATS = BARS * 3
    /** Seconds a pass. */
    const val PASS = BEATS * BEAT

    /** Eight bars each: "beat:note" from the start of the eight. */
    private val A1 = line("0:74 1:79 2:83 3:81 4.5:79 5:78 6:76 7:79 8:84 9:83 10:81 11:78 12:79 14:74 15:76 17:79 18:81 19:84 20:81 21:78 23:74")
    private val A2 = line("0:74 1:79 2:83 3:81 4.5:79 5:78 6:76 7:79 8:84 9:83 10:81 11:78 12:79 13:83 14:86 15:88 17:84 18:83 19:81 20:78 21:79")
    private val B = line("0:76 1.5:78 2:79 3:78 5:74 6:76 7.5:78 8:79 9:74 12:72 13:76 14:81 15:79 17:76 18:81 19:79 20:76 21:78 22:81 23:84")
    private val EIGHTS = arrayOf(A1, A2, B, A2)

    /** A chord a bar: the bass note, then the three above it. */
    private val G = intArrayOf(55, 59, 62, 67); private val D = intArrayOf(50, 57, 62, 66); private val D7 = intArrayOf(50, 57, 60, 66)
    private val C = intArrayOf(48, 60, 64, 67); private val EM = intArrayOf(52, 59, 64, 67); private val AM = intArrayOf(57, 60, 64, 69)
    private val BM = intArrayOf(47, 59, 62, 66); private val A7 = intArrayOf(45, 61, 64, 67)
    private val CHORDS = arrayOf(
        G, D, C, D7, G, EM, AM, D7,   G, D, C, D7, G, C, D7, G,
        EM, BM, C, G, AM, EM, A7, D7,   G, D, C, D7, G, C, D7, G)

    private fun line(s: String) = s.split(" ").map { val (b, n) = it.split(":"); b.toFloat() to n.toInt() }

    /** A hand is never exact: a few thousandths of a beat late, a little louder or softer. The same every time. */
    private class Hand(seed: Int) { val r = Random(seed); fun late() = 0.02f * r.nextFloat(); fun touch(v: Float) = v * (0.86f + 0.14f * r.nextFloat()) }

    /** The tune, [up] semitones, in only these [eights] of the four. */
    fun tune(up: Int, eights: Set<Int> = setOf(0, 1, 2, 3)): List<Note> {
        val h = Hand(3 + up); val out = ArrayList<Note>()
        for (e in eights) for ((i, n) in EIGHTS[e].withIndex()) {
            val next = EIGHTS[e].getOrNull(i + 1)?.first ?: 24f
            out += Note(e * 24 + n.first + h.late(), n.second + up, h.touch(if (n.first % 3f == 0f) 1f else 0.76f), next - n.first)
        }
        return out
    }

    fun waltz(thin: Boolean = false): List<Note> {
        val h = Hand(5); val out = ArrayList<Note>()
        for (b in 0 until BARS) {
            val c = CHORDS[b]
            out += Note(b * 3 + h.late(), c[0], h.touch(1f), 1f)
            if (thin && b % 2 == 1 || b == BARS - 1) continue
            for (k in 1..2) { out += Note(b * 3 + k + h.late(), c[2], h.touch(0.34f), 1f); out += Note(b * 3 + k + 0.03f + h.late(), c[3], h.touch(0.28f), 1f) }
        }
        return out
    }

    /** Two bars a breath; where the chord changes inside it the new one takes over. */
    fun swells(): List<Note> {
        val out = ArrayList<Note>()
        for (b in 0 until BARS) for (k in 1..3) out += Note(b * 3f, CHORDS[b][k], (if (b % 2 == 0) 0.72f else 1f) * (if (k == 3) 0.8f else 1f), 2.9f)
        return out
    }

    /** High, in the tune's long notes: bars 5, 8, 13, 16 and their like, turned a little on the other pass. */
    fun answers(turn: Int): List<Note> {
        val h = Hand(7 + turn); val out = ArrayList<Note>()
        fun put(bar: Int, vararg n: Int) { for (i in n.indices) out += Note(bar * 3 + 1f + i * 0.5f + h.late(), n[i], h.touch(0.9f - 0.1f * i), 0.5f) }
        for (e in intArrayOf(0, 8, 24)) { if (turn == 0) put(e + 4, 91, 90, 91) else put(e + 4, 86, 91, 95); if (e == 0) put(e + 7, 90, 86, 84) else put(e + 7, 91, 86, 83) }
        put(16 + 1, 90, 86, 83); if (turn == 0) put(16 + 3, 86, 83, 79) else put(16 + 3, 91, 86, 83); put(16 + 5, 88, 83, 79)
        return out.sortedBy { it.beat }
    }

    fun night(turn: Int): List<Note> {
        val h = Hand(9 + turn); val out = ArrayList<Note>()
        for (b in 0 until BARS step 2) {
            if ((b / 2 + turn) % 4 == 3) continue // it stops to listen
            val c = CHORDS[b]
            out += Note(b * 3 + h.late(), c[3] + 24, h.touch(0.9f), 3f)
            if ((b / 2 + turn) % 2 == 0) out += Note(b * 3 + 2f + h.late(), c[2] + 24, h.touch(0.6f), 3f)
            else out += Note(b * 3 + 3.5f + h.late(), CHORDS[b + 1][2] + 24, h.touch(0.55f), 2f)
        }
        return out
    }

    fun thread(): List<Note> {
        val out = ArrayList<Note>()
        for (b in 0 until BARS step 4) { out += Note(b * 3f, 74, 1f, 11.6f); if (b % 8 == 4) out += Note(b * 3f + 3f, 81, 0.5f, 7.6f) }
        return out
    }

    fun pulse(): List<Note> {
        val h = Hand(11); val out = ArrayList<Note>()
        for (b in 0 until BARS) { out += Note(b * 3f + h.late(), 52, h.touch(1f), 1f); if (b % 4 != 3) out += Note(b * 3f + 2f + h.late(), 52, h.touch(0.45f), 1f) }
        return out
    }

    fun drone(): List<Note> {
        val out = ArrayList<Note>()
        for (b in 0 until BARS step 4) { out += Note(b * 3f, 52, 0.45f, 11.8f); out += Note(b * 3f + 1f, 59, 1f, 10.5f); out += Note(b * 3f + 3f, 64, if (b % 8 == 4) 0.8f else 0.45f, 8f) }
        return out
    }

    fun shards(turn: Int): List<Note> {
        val h = Hand(13 + turn); val out = ArrayList<Note>()
        for (b in 2 until BARS step 8) {
            val n = if ((b / 8 + turn) % 2 == 0) intArrayOf(74, 79, 83) else intArrayOf(71, 76, 79)
            for (i in n.indices) out += Note(b * 3 + i + h.late(), n[i], h.touch(0.9f - 0.15f * i), 1f)
        }
        return out
    }

    /** The tune's bones, eight bars each: its strong notes, over the octave a horn is warm in. */
    private val BONES = listOf(
        line("0:62 1:67 2:71 3:69 6:64 7:67 8:72 9:71 11:66 12:67 15:64 17:67 18:69 20:72 21:66"),
        line("0:62 1:67 2:71 3:69 6:64 7:67 8:72 9:71 11:66 12:67 13:71 14:74 15:76 17:72 18:71 19:69 20:66 21:67"),
        line("0:64 3:66 5:62 6:64 9:62 12:60 13:64 14:69 15:67 18:69 21:66 22:69 23:72")).let { listOf(it[0], it[1], it[2], it[1]) }

    /** The tune's bones, held. */
    fun horn(): List<Note> {
        val h = Hand(15); val out = ArrayList<Note>()
        for ((e, l) in BONES.withIndex()) for ((i, n) in l.withIndex())
            out += Note(e * 24 + n.first + h.late(), n.second, h.touch(if (n.first % 3f == 0f) 1f else 0.85f), (l.getOrNull(i + 1)?.first ?: 24f) - n.first - 0.06f)
        return out
    }

    /** The same sung by all: Dot and Cora an octave up, Bram and Hob one down. Nobody is quite together, and Hob comes in at the fifth bar, a little behind. */
    fun choir(): List<Note> {
        val h = Hand(17); val out = ArrayList<Note>()
        for ((e, l) in BONES.withIndex()) for ((i, n) in l.withIndex()) for (who in 0..6) {
            if (who == 6 && e == 0 && n.first < 12f) continue
            val up = when (who) { 2, 3 -> 12; 1, 6 -> -12; else -> 0 }; val late = 3f * h.late() + (if (who == 6) 0.12f else 0f)
            out += Note(e * 24 + n.first + late, n.second + up, h.touch(if (n.first % 3f == 0f) 1f else 0.85f), (l.getOrNull(i + 1)?.first ?: 24f) - n.first - 0.10f, who)
        }
        return out.sortedBy { it.beat }
    }
}
