package com.jamesashley.expedition.audio

import com.jamesashley.expedition.sim.P3

/** The six round the folded tent, before there is a mountain (figure/Crew.kt). Read once a frame, after they have moved. */
internal interface Camp {
    /** Where climber [who] is now; null while not to be seen. */
    fun at(who: Int): P3?
    /** Seconds into Bram's try to lift the tent; below 0 while Bram does not. */
    val lift: Float
    /** The player carries it. */
    val held: Boolean
    /** They stand about and wait for the mountain, instead of going in; [boo]: it comes, and they jump. */
    val stays: Boolean get() = false
    val boo: Boolean get() = false
    /** Seconds since it was put down where the mountain will stand; below 0 before. */
    val down: Float
}

/**
 * What is heard of them, the first voices of the game: three greet; Bram strains, up it goes with Dot on it, and down it flops; taken, Dot whoops,
 * Evan worries and Cora runs along glad; put down, two pegs, the cloth, a cheer from each, and in they go. While they wait only every second try has
 * voices, so that nobody tires of it. [say]: a sound, where, how fast, how loud. Allocates nothing but the places. Main thread only.
 */
internal class Tentside(private val say: (Sound, P3, Float, Float) -> Unit) {
    private class Due { var at = -1f; var snd: Sound = Snd.PUFF; var who = 0; var rate = 1f; var gain = 1f }
    private val due = Array(24) { Due() }
    private var clock = 0f; private var there = false; private var held = false; private var set = false; private var lift = -1f; private var tries = 0; private var voicesAt = 0f; private var carriedAt = 0f; private var turn = 0; private var inside = false; private var cold = 0f

    /** Another tent, or the same folded once more: they will greet again. */
    fun reset() { forget(); there = false; held = false; set = false; lift = -1f; tries = 0; clock = 0f; voicesAt = 0f }

    fun step(dt: Float, c: Camp) {
        clock += dt
        if (!there) {
            if ((0 until 6).none { c.at(it) != null }) return
            there = true; soon(0.40f, Word.HELLO.by(CORA), CORA, 1f, 0.9f); soon(1.00f, Word.HELLO.by(DOT), DOT, 1f, 0.8f); soon(1.55f, Word.HELLO.by(ADA), ADA, 1f, 0.8f)
        }
        val down = c.down >= 0f
        if (down && !set) putDown() else if (c.held && !held) taken() else if (held && !c.held && !down) { forget(); soon(0f, Snd.PUFF, DOT, 1f, 0.7f) }
        if (c.held && clock >= carriedAt) { carriedAt = clock + CARRIED; when (turn++ % 3) { 0 -> soon(0f, Word.WORRY.by(BRAM), BRAM, 1f, 0.7f); 1 -> soon(0f, Word.WHOOP.by(DOT), DOT, 1f, 0.5f); else -> soon(0f, Word.JOY.by(FITZ), FITZ, 1f, 0.7f) } }
        if (!c.held && !down && c.lift >= 0f && lift < 0f) heave()
        if (down && !inside) {
            if (c.boo) { inside = true; soon(0f, Snd.GASP, DOT, 1f, 1f); for (i in 0 until 6) soon(LEAPT + 0.05f * i, Snd.STEP, IN[i], 1.1f, 1f) }
            else if (c.stays) { cold += dt; if (cold - dt < SHIVERS && cold >= SHIVERS) soon(0f, Snd.CHATTER, EVAN, 1f, 0.8f) }
            else if (c.down >= GO_IN) { inside = true; for (i in 0 until 6) soon(0.05f + 0.10f * i, Snd.STEP, IN[i], 1f, 1f) }
        }
        held = c.held; set = down; lift = c.lift
        for (d in due) if (d.at >= 0f && clock >= d.at) { d.at = -1f; val p = c.at(d.who) ?: continue; say(d.snd, p, d.rate, d.gain) }
    }

    /** The times are those of Crew.up: it trembles from 0.6 s, comes up at 1.5 and drops at 2.05. */
    private fun heave() {
        tries++
        if (tries % 2 == 1) {
            soon(0.60f, Word.WORRY.by(BRAM), BRAM, 0.85f, 0.8f); soon(0.65f, Snd.STRAIN, BRAM, 1f, 0.35f); soon(1.50f, Word.WHOOP.by(DOT), DOT, 1f, 0.55f)
            soon(DROPS, Snd.PUFF, BRAM, 1f, 0.8f); soon(2.60f, Word.JOY.by(EVAN), EVAN, 1f, 0.6f)
        } else { soon(DROPS, Snd.PUFF, BRAM, 1f, 0.5f); val who = GREETS[turn++ % GREETS.size]; soon(4.4f, Word.HELLO.by(who), who, 1f, 0.7f) }
    }
    private fun taken() {
        forget(); carriedAt = clock + CARRIED; soon(0f, Snd.GRAB, DOT, 1f, 1f); if (clock < voicesAt) return
        voicesAt = clock + 3f; soon(0.10f, Word.WHOOP.by(DOT), DOT, 1f, 0.7f); soon(0.40f, Word.WORRY.by(EVAN), EVAN, 1f, 0.8f); soon(0.75f, Word.JOY.by(CORA), CORA, 1f, 0.8f)
    }
    /** Up are the poles at 0.75 s (Crew.UP). */
    private fun putDown() {
        forget(); inside = false; cold = 0f; soon(0f, Snd.PUFF, DOT, 1f, 1f); soon(0.38f, Snd.KNOCK, BRAM, 1f, 0.7f); soon(0.58f, Snd.KNOCK, FITZ, 1.12f, 0.7f); soon(0.72f, Snd.PUFF, ADA, 1.5f, 0.5f)
        for (i in 0 until 6) { soon(0.80f + 0.09f * i, Word.JOY.by(IN[i]), IN[i], 1f, 0.9f) }
    }

    private fun soon(wait: Float, snd: Sound, who: Int, rate: Float, gain: Float) { for (d in due) if (d.at < 0f) { d.at = clock + wait; d.snd = snd; d.who = who; d.rate = rate; d.gain = gain; return } }
    private fun forget() { for (d in due) d.at = -1f }

    private companion object {
        const val ADA = 0; const val BRAM = 1; const val CORA = 2; const val DOT = 3; const val EVAN = 4; const val FITZ = 5
        /** Seconds into the try when the tent falls back; between two voices while it is carried. */
        const val DROPS = 2.07f; const val CARRIED = 5f
        /** They go in (Crew.IN_AT); the leap before they run (Crew.BOO); so long out there, and teeth begin to chatter. */
        const val GO_IN = 1.55f; const val LEAPT = 0.27f; const val SHIVERS = 1.6f
        val GREETS = intArrayOf(5, 0, 4, 2); val IN = intArrayOf(3, 1, 0, 2, 5, 4)
    }
}
