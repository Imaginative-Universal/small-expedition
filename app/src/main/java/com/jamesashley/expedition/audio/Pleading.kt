package com.jamesashley.expedition.audio

/**
 * "Hold out your open hand.": the six call up to the player for it, as long as nothing else leads on (figure/Plea.kt draws them, figure/Crew.kt in front of the tent). At first one of them, now
 * and then; the longer it takes the more of them, one after another, each time with the lift of their mittens. After [PATIENT] calls they ask half as often. When a hand comes near three
 * are glad, and nobody asks. [say]: whose voice, which word, in how many seconds, how loud. Plain Kotlin, allocates nothing.
 */
internal class Pleading(private val say: (Word, Int, Float, Float) -> Unit) {
    private var next = -1f; private var clock = 0f; private var off = 99f; private var calls = 0; private var turn = 0; private var glad = -99f; private var was = false

    fun reset() { next = -1f; clock = 0f; off = 99f; calls = 0; turn = 0; glad = -99f; was = false }

    /** Once a frame. [asks]: they hold out their mittens; [strength] 0..1: how badly a hand is wanted; [near]: one comes; [busy]: somebody needs help, or something louder is on. */
    fun step(dt: Float, asks: Boolean, strength: Float, near: Boolean, busy: Boolean) {
        clock += dt; if (asks || near) off = 0f else off += dt
        if (off > FORGETS) { next = -1f; calls = 0 }
        if (near && !was && !busy && clock - glad > GLAD) { glad = clock; for (i in 0..2) say(Word.JOY, CHEERS[(turn + i) % 6], 0.10f + 0.13f * i, 0.7f) }
        was = near
        if (!asks || near || busy) { if (next >= 0f) next = maxOf(next, clock + 0.6f); return }
        if (next < 0f) next = clock + FIRST
        if (clock < next) return
        val s = strength.coerceIn(0f, 1f); val n = 1 + (s * 3.6f).toInt(); for (i in 0 until n) say(Word.ASK, ASKERS[(turn + i) % 6], 0.17f * i, 0.65f + 0.35f * s)
        turn += n; calls++; next = clock + LIFTS * (if (s > 0.5f) 2 else 3) * (if (calls >= PATIENT) 2 else 1)
    }

    companion object {
        /** Seconds until the first call; between two lifts of the mittens (Plea.lift); so long without asking, and it begins again; between two cheers. */
        const val FIRST = 0.45f; const val LIFTS = 1.9f; const val FORGETS = 4f; const val GLAD = 6f; const val PATIENT = 5
        /** Dot, Ada, Evan, Cora, Bram, Fitz: high and low by turns. */
        private val ASKERS = intArrayOf(3, 0, 4, 2, 1, 5); private val CHEERS = intArrayOf(2, 3, 0, 5, 4, 1)
    }
}
