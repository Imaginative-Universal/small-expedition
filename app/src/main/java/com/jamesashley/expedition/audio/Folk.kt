package com.jamesashley.expedition.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Anything SoundPool plays: how loud, how often, how long ([Snd] explains the fields). */
internal interface Sound {
    /** What the log and the cache call it. */
    val label: String
    val seconds: Float
    val level: Float
    val peak: Float
    val gapMs: Long
    val priority: Int
    val wobble: Float
    val seam: Float
    /** Its place in [SOUNDS]. */
    val slot: Int
    /** So long, in seconds, it is not heard again: it asks to be noticed. 0: always there, an answer to the player's hand, or a call for help. */
    val rest: Float get() = 0f
    /** The sound this is another take of ([Again]); itself, if none. */
    val of: Sound get() = this
    /** Its samples, [seconds] long. Slow: for a worker thread. */
    fun render(): FloatArray
}

/** What a climber can say. There are no words in it: only pitch, mouth and breath. */
internal enum class Word(val level: Float, val priority: Int, val gapMs: Long) {
    HELLO(0.24f, 2, 400), WORRY(0.24f, 2, 400), JOY(0.24f, 3, 60), WHOOP(0.29f, 4, 300), THANKS(0.25f, 3, 300),
    /** "Your hand?", up to the player; "mm-mm", with the head. */
    ASK(0.24f, 3, 60), NO(0.17f, 2, 60);

    /** This word as climber [who] (0..6) says it. */
    fun by(who: Int): Sound = SPOKEN[who.coerceIn(0, FOLK.size - 1) * values().size + ordinal]
}

/**
 * One climber's voice. [hz]: where their pitch rests; [size]: 1 is Ada's mouth, larger is smaller and brighter; [breath] 0 sung
 * .. 1 only air; [waver] how much the pitch trembles. [says], by [Word]: syllables between bars, each `vowels from to seconds`:
 * the vowel, or two with a dash to move between, then the pitch in semitones from [hz]; `_ 0 0 0.05` is a pause.
 */
internal class Person(val name: String, val hz: Float, val size: Float, val breath: Float, val waver: Float, vararg val says: String) {
    /** What is left of a voice above [SHARP]: a small mouth is all edge there, where the ear is sharpest, and Dot is heard all the time. */
    val edge = if (size <= 1f) 1f else size.pow(-3f)
}
/** From here on, in Hz, a small voice is softened, and in full from half as much again. */
private const val SHARP = 1900f

/** The party by climber id: Ada, Bram, Cora, Dot, Evan, Fitz, and Hob (6). */
internal val FOLK = arrayOf(
    Person("ada", 420f, 1f, 0.05f, 0.012f,
        "m 0 -1 .16|m-e -1 4 .22", "u 2 2 .10|_ 0 0 .05|o -1 -4 .26", "a-e 2 8 .16|e 8 4 .26",
        "u-o 0 10 .34|o-u 10 4 .50", "a 6 0 .22|e 1 4 .20", "m-a 2 6 .16|a 6 11 .20", "m 3 2 .12|_ 0 0 .06|m -1 -3 .16"),
    Person("bram", 270f, 0.78f, 0.08f, 0.009f,
        "m 0 -2 .16|o -2 1 .30", "o 0 -4 .44", "o-a 0 6 .24|a 6 1 .30",
        "o-a -2 7 .40|a-o 7 -1 .60", "o 4 0 .30|m 0 -2 .22", "o-a -2 1 .16|a 1 6 .22", "m 1 0 .14|_ 0 0 .07|m -3 -5 .18"),
    Person("cora", 500f, 1.12f, 0.05f, 0.012f,
        "a 2 4 .10|_ 0 0 .03|i 7 6 .19", "e 4 2 .09|_ 0 0 .04|e 2 0 .09|o 0 -3 .18", "a 3 7 .11|_ 0 0 .02|a 7 10 .11|e 10 6 .22",
        "u-i 2 9 .20|i 9 12 .25|i-u 12 5 .40", "a 7 5 .12|_ 0 0 .03|i 4 7 .20", "a 4 6 .10|_ 0 0 .04|a-i 7 12 .20", "m 4 3 .10|_ 0 0 .05|m 0 -1 .14"),
    Person("dot", 610f, 1.32f, 0.04f, 0.014f,
        "i 0 2 .07|_ 0 0 .03|i 2 4 .07|_ 0 0 .03|e 6 8 .13", "i 4 5 .07|_ 0 0 .03|i 4 5 .07|_ 0 0 .03|u 3 -1 .20",
        "i 4 7 .07|_ 0 0 .02|i 4 7 .07|_ 0 0 .02|i 7 10 .09|e 10 7 .16",
        "i 3 9 .22|i 9 7 .08|i 7 10 .40|u 10 4 .20", "e 5 3 .08|_ 0 0 .03|e 3 1 .08|_ 0 0 .03|i 4 6 .14", "i 5 7 .08|_ 0 0 .03|e 8 13 .18", "m 6 5 .09|_ 0 0 .04|m 2 1 .12"),
    Person("evan", 350f, 0.9f, 0.20f, 0.024f,
        "e 1 0 .10|_ 0 0 .07|o 0 3 .23", "u 2 3 .12|u 3 1 .12|u 1 -3 .24", "a 1 6 .18|_ 0 0 .04|a-e 6 3 .24",
        "u 2 5 .12|u 4 7 .12|u 6 10 .14|o 10 2 .50", "e 1 0 .08|_ 0 0 .05|a 5 -1 .32", "e 1 4 .12|_ 0 0 .05|e-i 4 9 .24", "m 2 1 .13|_ 0 0 .07|m -1 -4 .18"),
    Person("fitz", 440f, 1.04f, 0.04f, 0.010f,
        "o 0 0 .13|i 5 5 .13|o 9 7 .20", "o 5 5 .10|o 0 -3 .30", "a 0 0 .12|i 9 9 .12|a-e 5 12 .13|e 12 7 .24",
        "o 0 0 .15|u 7 7 .15|o 0 0 .13|u 12 12 .30|u 12 7 .22", "a 0 0 .11|i 7 7 .11|o 4 0 .22", "a 2 5 .12|o 5 10 .22", "m 3 2 .11|_ 0 0 .05|m -2 -3 .16"),
    Person("hob", 215f, 0.68f, 0.14f, 0.010f,
        "m 0 -1 .16|_ 0 0 .07|m-o -1 -4 .28", "m 0 1 .14|_ 0 0 .08|u 0 -4 .34", "o 0 3 .24|m 3 0 .22",
        "m-o -1 5 .40|o-m 5 -3 .55", "m 1 0 .12|_ 0 0 .06|o-m 2 -3 .34", "m-o 0 4 .36", "m 0 -1 .15|_ 0 0 .07|m -4 -5 .18"),
)

/** Who that is, nobody says. B and G over the band's middle: a large mouth, hardly opened, and mostly breath. */
internal val SOMEBODY = Person("somebody", 784f, 0.80f, 0.30f, 0.018f)

/** [FOLK] by [Word], in that order. */
private val SPOKEN = Array(FOLK.size * Word.values().size) { Spoken(it / Word.values().size, Word.values()[it % Word.values().size], it) }

/** Nothing that asks to be noticed does so twice within this many seconds. */
internal const val REST = 20f

/** How many more takes there are of what is heard more than 25 times in a game (`tools/studio/audio.sh game` counts). */
private val OFTEN = mapOf(Snd.STEP to 7, Snd.SNAP to 5, Snd.CREAK to 3, Snd.ICESTEP to 5, Snd.CRUNCH to 3, Snd.GRAB to 2, Snd.CLINK to 2, Snd.PAT to 4, Snd.SKIN to 3, Snd.TICK to 1, Snd.RECOIL to 1, Snd.KNOCK to 1, Snd.FLUTTER to 2)

/** Another take of a sound: the same thing done once more, never quite the same. */
internal class Again(override val of: Sound, private val take: Int, override val slot: Int, private val made: (Int) -> FloatArray) : Sound by of {
    override val label = "${of.label}_${take + 1}"
    override fun render() = made(take)
}
private val AGAIN: List<Sound> = ArrayList<Sound>().apply {
    val from = Snd.values().size + SPOKEN.size
    for ((s, n) in OFTEN) for (k in 1..n) add(Again(s, k, from + size) { s.take(it) })
    for (w in listOf(Word.HELLO, Word.JOY)) for (who in 0..5) { val s = w.by(who) as Spoken; add(Again(s, 1, from + size) { s.take(it) }) }
}

/** Every sound there is, by [Sound.slot]. */
internal val SOUNDS: List<Sound> = Snd.values().toList<Sound>() + SPOKEN + AGAIN + Taste

/** All takes of a sound, by its slot, itself first; null if there is only one. */
internal val TAKES: Array<Array<Sound>?> = Array(SOUNDS.size) { i -> val s = SOUNDS[i]; val more = AGAIN.filter { it.of === s }; if (more.isEmpty()) null else (listOf(s) + more).toTypedArray() }

/** Those of the first minute: the title's air, the six at the tent ([Tentside]), the first ropes, the first steps, the first flag. */
private val EARLY: List<Sound> = listOf<Sound>(Snd.BED, Snd.HITHER, Snd.SKIN, Snd.GRAB, Snd.PAYOUT, Snd.CLINK, Snd.RECOIL, Snd.DRY, Snd.STEP, Snd.SNAP, Snd.CRUNCH) +
    (0..5).map { Word.HELLO.by(it) } + Snd.PUFF + Snd.GIGGLE + Snd.BREATH + Snd.POLES + Snd.CANVAS + Snd.DRIFT + Snd.BUD + Snd.CONTOUR + Snd.LIGHT + Snd.LIGHTER + (0..5).map { Word.ASK.by(it) } + Snd.TITTER + Snd.HERE + Snd.KNOCK + Snd.STRAIN + Word.WORRY.by(1) + Word.WHOOP.by(3) + Word.WORRY.by(4) + Snd.FLUTTER + Snd.HORN + (0..5).map { Word.JOY.by(it) }

/** [SOUNDS] in the order they are made; the first [FIRST] are the first minute's. */
internal val ORDER: List<Sound> = EARLY + SOUNDS.filter { it !in EARLY }
internal val FIRST = EARLY.size

private class Spoken(who: Int, word: Word, at: Int) : Sound {
    private val person = FOLK[who]
    private val said = person.says[word.ordinal].split("|").map { Syllable(it) }
    override val label = "${word.name.lowercase()}_${person.name}"
    override val seconds = said.sumOf { it.len.toDouble() }.toFloat() + 0.03f
    /** Ada's joy is the longest and fullest of them, and she is glad all day: nearer to the others then. */
    override val level = word.level * (if (who == 0 && word == Word.JOY) 0.85f else 1f)
    override val peak = 0.6f
    override val gapMs = word.gapMs
    override val priority = word.priority
    override val wobble = 0.05f
    override val seam = 0f
    override val slot = Snd.values().size + at
    /** Whoever asks for a hand has to be heard until there is one. */
    override val rest = if (word == Word.ASK) 3f else if (word == Word.NO) 4f else REST
    override fun render() = take(0)
    /** From the second on the tune is a little another one, in the same time. */
    fun take(n: Int): FloatArray {
        val tape = Tape(seconds, label.hashCode() + n)
        tape.utter(person, if (n == 0) said else said.map { it.bent(tape.rnd.nextFloat() * 3f - 1f, tape.rnd.nextFloat() * 4f - 1f) })
        return tape.close(0f, peak)
    }
}

/** One syllable of a [Person.says] line. */
internal class Syllable(line: String, up: Float = 0f, on: Float = 0f) {
    private val said = line
    /** The same, begun [up] and ended [on] semitones higher. */
    fun bent(up: Float, on: Float) = Syllable(said, up, on)
    val from: Vowel; val to: Vowel; val pause: Boolean; val low: Float; val high: Float; val len: Float
    init {
        val w = line.trim().split(" ")
        pause = w[0] == "_"
        from = Vowel.of(if (pause) "o" else w[0].substringBefore('-')); to = Vowel.of(if (pause) "o" else w[0].substringAfter('-'))
        low = w[1].toFloat() + up; high = w[2].toFloat() + on; len = w[3].toFloat()
    }
}

/** Where a mouth resonates, Hz, for Ada's size; [amp]: a shut mouth is quieter. */
internal enum class Vowel(val f1: Float, val f2: Float, val amp: Float) {
    A(820f, 1450f, 1f), E(560f, 2050f, 1f), I(360f, 2500f, 1f), O(520f, 1000f, 1f), U(380f, 850f, 0.95f), M(300f, 900f, 0.6f);
    companion object { fun of(s: String) = valueOf(s.uppercase()) }
}

/** Says [said] in [p]'s voice from the start of the tape. Pitch and mouth run on from one syllable to the next without a break. */
internal fun Tape.utter(p: Person, said: List<Syllable>) {
    val mouth = p.size.toDouble().pow(0.7).toFloat()
    val gain = FloatArray(MOST)
    var ph = rnd.nextDouble(); var air = 0f; var level = 0f; var at = 0f; var from = 0
    for (k in said.indices) {
        val y = said[k]
        val n = (y.len * RATE).toInt(); val last = k == said.size - 1
        val joined = k + 1 < said.size && !said[k + 1].pause
        for (i in 0 until n) {
            if (from + i >= s.size) return
            val x = i / n.toFloat()
            // Smooth, so a glide leans into its end like a voice does.
            val hz = p.hz * 2f.pow((y.low + (y.high - y.low) * x * x * (3f - 2f * x)) / 12f) * (1f + p.waver * sin(TAU * 6.3f * at))
            val top = min(MOST, (4300f / hz).toInt()).coerceAtLeast(2)
            if (i % 32 == 0) {
                val a = (y.from.f1 + (y.to.f1 - y.from.f1) * x) * mouth; val b = (y.from.f2 + (y.to.f2 - y.from.f2) * x) * mouth
                for (h in 1..top) gain[h - 1] = (peak(hz * h, a, 240f * mouth) + 0.45f * peak(hz * h, b, 360f * mouth) + 0.02f) / sqrt(h.toFloat()) * (1f - (1f - p.edge) * ((hz * h / SHARP - 1f) * 2f).coerceIn(0f, 1f))
            }
            // Syllables swell and sink; between two that touch only half way.
            val swell = min(1f, i / (0.03f * RATE)); val sink = min(1f, (n - i) / (RATE * if (last) 0.13f else 0.035f))
            val want = if (y.pause) 0f else (y.from.amp + (y.to.amp - y.from.amp) * x) * (0.55f + 0.45f * swell) * (if (joined) 0.55f + 0.45f * sink else sink)
            level += 0.004f * (want - level)
            ph += hz / RATE; if (ph >= 1.0) ph -= 1.0
            // sin(h p) from the two before it: one sine and one cosine a sample.
            val w = 2.0 * PI * ph; val c = 2.0 * cos(w); var s1 = sin(w); var s0 = 0.0
            var v = 0f
            for (h in 0 until top) { v += gain[h] * s1.toFloat(); val s2 = c * s1 - s0; s0 = s1; s1 = s2 }
            air += 0.3f * (rnd.nextFloat() * 2f - 1f - air)
            s[from + i] += level * (v * (1f - p.breath) + air * p.breath * 1.2f)
            at += 1f / RATE
        }
        from += n
    }
}

/** The most partials of a voice: a low one needs more to reach as high. */
private const val MOST = 20
