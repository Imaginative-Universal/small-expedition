package com.jamesashley.expedition.audio

/** What those on the player's hand are at (figure/Aloft.kt), and one of them ([Show.trick]). */
internal enum class OnHand { Land, Hold, Ride, Greet, Show, Doze }
internal enum class Trick { /** The first foot on the skin. */ Toe, Kiss, Handstand }

/**
 * What is heard from the open palm, all of it small and near: the first foot and a word that it holds, one "oh" when they all hold on, Dot's kiss, a little
 * applause for the handstand, sleepers, a clap when a mitten meets the player's fingertip and a word for a look that is answered. One at a time, [REST] seconds apart, none
 * twice in a row; only the clap is always heard, since the player has done it. [say]: a sound, by whom, how fast, how loud. Allocates nothing. Main thread only.
 */
internal class Palmside(private val say: (Sound, Int, Float, Float) -> Unit) {
    private var mode: OnHand? = null; private var clock = 0f; private var freeAt = 0f; private var last: Sound? = null
    private val before = FloatArray(MOST) { -1f }; private var touches = 0; private var answers = 0; private var fresh = true
    /** Who has just stepped on, and when it is heard; the hop onto the hand of the one who tried it, and the word after it. */
    private var who = -1; private var stepAt = 0f; private var hopAt = 0f; private var hopper = -1
    private var dozeAt = 0f
    private val later = IntArray(MOST) { -1 }; private var joyAt = 0f; private var joy = -1

    fun reset() { mode = null; clock = 0f; freeAt = 0f; last = null; before.fill(-1f); fresh = true; who = -1; hopper = -1; joy = -1; later.fill(-1) }

    /** [climber] has stepped on, by the rules. True: its boot is heard from here, when it is seen to come down. */
    fun boards(climber: Int, show: Show): Boolean {
        if (show.onHand != OnHand.Land || climber !in 0 until MOST) return false
        if (hopper >= 0 || who >= 0) { later[climber] = 1; return true }
        if (show.onHandT > 0.1f) return false
        who = climber; stepAt = clock + TOE; return true
    }

    /** Once a frame. [busy]: something else is to be heard now, wind or trouble or music that ends. */
    fun step(dt: Float, show: Show, busy: Boolean) {
        clock += dt; val now = show.onHand
        // The boots.
        if (who >= 0 && clock >= stepAt) { val w = who; who = -1; if (show.trick(w) == Trick.Toe) { say(Snd.PAT, w, 1.5f, 0.35f); hopper = w; hopAt = clock + HOP } else say(Snd.PAT, w, 1.1f, 1f) }
        if (hopper >= 0 && clock >= hopAt) { say(Snd.PAT, hopper, 1.1f, 1f); joy = if (now == OnHand.Land) hopper else -1; joyAt = clock + 0.12f; hopper = -1 }
        if (who < 0 && hopper < 0) for (i in 0 until MOST) if (later[i] >= 0) { later[i] = -1; say(Snd.PAT, i, 1.1f + 0.05f * (i % 3), 0.8f); break }
        if (joy >= 0 && clock >= joyAt) { murmur(Word.HELLO.by(joy), joy, 1f, 0.5f, busy); joy = -1 }

        if (now != mode) { mode = now; dozeAt = clock + 1.6f; if (now == OnHand.Hold) murmur(Snd.OH, 0, 1f, 1f, busy) }
        if (now == OnHand.Doze && clock >= dozeAt) { dozeAt = clock + 5f; if (last === Snd.SNORE) murmur(Snd.DREAM, CORA, 1f, 1f, busy) else murmur(Snd.SNORE, BRAM, 0.88f, 0.6f, busy) }
        for (i in 0 until MOST) {
            val k = show.trick(i); val t = if (k == null) -1f else show.trickT(i); val b = if (t < before[i]) -1f else before[i]; before[i] = t
            if (k == Trick.Kiss && b < KISSED && t >= KISSED) murmur(Snd.KISS, i, 1f, 1f, busy)
            if (k == Trick.Handstand && now == OnHand.Show && b < UPSIDE && t >= UPSIDE) murmur(Snd.APPLAUSE, i, 1f, 1f, busy)
        }
        val n = show.touches; val a = show.answers
        if (fresh) fresh = false else {
            if (n > touches) { val w = show.touched.coerceAtLeast(0); say(Snd.FIVE, w, 1f, 1f); murmur(Word.JOY.by(w), w, 1f, 0.55f, busy) }
            if (a > answers && show.answering >= 0) murmur(Word.HELLO.by(show.answering), show.answering, 1f, 0.6f, busy)
        }
        touches = n; answers = a
    }

    /** One word outside the list, under the same rule. */
    fun word(snd: Sound, who: Int, gain: Float) = murmur(snd, who, 1f, gain, false)
    /** Others speak there for so long. */
    fun rest(seconds: Float) { freeAt = maxOf(freeAt, clock + seconds) }

    private fun murmur(snd: Sound, who: Int, rate: Float, gain: Float, busy: Boolean) {
        if (busy || clock < freeAt || snd === last) return
        last = snd; freeAt = clock + snd.seconds + REST; say(snd, who, rate, gain)
    }

    companion object {
        const val MOST = 7
        /** Seconds of quiet between two voices on the hand. */
        const val REST = 2f
        /** The foot is on the skin after this, the hop is done that much later (TRIES, HOPS in figure/Aloft.kt); the kiss leaves, she stands on her hands. */
        private const val TOE = 0.22f; private const val HOP = 0.64f; private const val KISSED = 0.85f; private const val UPSIDE = 0.95f
        private const val BRAM = 1; private const val CORA = 2
    }
}
