package com.jamesashley.expedition.kit.platform

/**
 * How near one hand's thumb and forefinger read when they really touch, learned from the player: a tracker may never show them nearer
 * than 3 or 4 cm, and a fixed closing distance then hears no pinch at all. It learns only from pinches that are certain:
 * - the fingers came together at a thing that can be pinched, stayed a moment, and parted again (whether the game heard a pinch or not);
 * - the system told of a pinch while these fingers were together.
 * What it learned moves the distances within limits: [near] at a thing, where nobody means anything else, and [closes] anywhere, which
 * stays under what the same hand reads at rest ([rest]), so that no lesson makes a resting hand pinch. It never goes under the distances
 * that held before anything was learned. Pure, no SDK; one for each hand. [learned]: from an earlier launch, or 0. [learns] false: as
 * if nobody ever pinched, to compare with.
 */
class TipLesson(learned: Float = 0f, private val learns: Boolean = true) {
    private val last = FloatArray(KEEP); private var count = 0
    /** Between the tips when they touch, metres, as learned; 0 before the first lesson. */
    var touch = 0f
        private set
    /** Lessons since the launch, for the log. */
    var lessons = 0
        private set
    /** The nearest the tips come while the hand does not pinch, metres: all but the lowest twentieth of the time. */
    var rest = 0.06f
        private set
    private var rested = 0f

    // The fingers' way together and apart: where they were nearest, for how long, and whether at a thing.
    private var low = 9f; private var from = 0f; private var held = 0f; private var there = false; private var told = 0f; private var down = false

    init { if (learned in LEAST..MOST) { touch = learned; last[0] = learned; count = 1 } }

    /** What the hand reads at rest, as far as it is known: no lesson reaches beyond it, above all not one of whoever wore the headset before. */
    private val most get() = if (rested < RESTED) UNKNOWN else rest
    /** Tips closer than this, come together and at rest, at a thing: a pinch. */
    val near get() = if (touch == 0f) PinchReader.NEAR else maxOf(PinchReader.NEAR, minOf(touch + ROOM, most, FURTHEST))
    /** Tips closer than this are a pinch anywhere; what the raw distance must be under without a lesson stays [TipPinch.CLOSES]. */
    val closes get() = if (lessons == 0 || rested < RESTED) 0f else (touch + SPARE).coerceAtMost(minOf(rest - UNDER_REST, FARTHEST)).let { if (it > TipPinch.CLOSES) it else 0f }
    /**
     * Tips further apart than this have let go; a little less than the hand reads at rest, or it would stay closed there. What an earlier
     * launch taught may have been another player's: it does not count here until this one has pinched.
     */
    val opens get() = maxOf(TipPinch.OPENS, if (lessons == 0) 0f else minOf(touch + PART, most - 0.003f))

    /** Each frame the tips are seen: [even] between them, smoothed; [apart] how far they were lately; [at] a thing; [system] tells of a pinch. */
    fun see(dt: Float, even: Float, apart: Float, at: Boolean, closed: Boolean, system: Boolean) {
        val together = apart - even >= CAME
        if (!closed && !together && !system) {
            rested += dt; rest = (rest + (if (even < rest) -0.95f else 0.05f) * dt * 0.05f).coerceIn(0.005f, 0.08f)
        }
        if (low > 8f) {
            if (together && even < MOST + PART) { low = even; from = apart; held = 0f; there = at; told = 0f; down = system } else down = system
            return
        }
        if (even < low) low = even
        if (even < low + 0.005f) held += dt
        there = there || at && even < low + 0.005f
        // A system pinch that was down before these fingers came together is another hand's.
        if (system && !down) told += dt
        if (!system) down = false
        if (even > low + PART) {
            // Tips hardly nearer than this hand has them at rest: a pinch if they stayed so, else noise in a hand that lies beside a ledge.
            val stay = if (rested >= RESTED && low > rest - UNDER_REST) DOUBTED else STAYED
            if (held >= stay && low in LEAST..MOST && (there && from - low >= DEEP || told >= STAYED && from - low >= DEEPER)) learn(low)
            low = 9f
        }
    }
    /** The hand is lost, or the game was held: what was going on is not a lesson. */
    fun forget() { low = 9f }

    private fun learn(d: Float) {
        if (!learns) return
        for (i in KEEP - 1 downTo 1) last[i] = last[i - 1]
        last[0] = d; count = minOf(count + 1, KEEP); lessons++
        // The middle one: one odd lesson does not decide.
        val s = last.copyOf(count); s.sort(); touch = s[(count - 1) / 2]
    }

    companion object {
        /** Lessons that count: the last so many. */
        const val KEEP = 5
        /** No lesson nearer or further than this is believed. */
        const val LEAST = 0.004f; const val MOST = 0.046f
        /** How much the tips come together before it is a pinch, how much they part after one, and how long they stay. */
        const val CAME = 0.010f; const val PART = 0.012f; const val STAYED = 0.08f; const val DOUBTED = 0.25f
        /** How far the tips must have come together in all for a lesson: at a thing; and with only the system's pinch for a witness, which may be the other
         *  hand's while this one lies in the lap as a loose fist. */
        const val DEEP = 0.014f; const val DEEPER = 0.020f
        /** Room for noise over the learned distance, and how far [near] goes at the most. */
        const val ROOM = 0.007f; const val FURTHEST = 0.050f
        /** The same for [closes]: less, for it holds everywhere; and how far it stays under the hand at rest, known after [RESTED] s. */
        const val SPARE = 0.004f; const val FARTHEST = 0.040f; const val UNDER_REST = 0.010f; const val RESTED = 1f
        /** Before that nothing learned reaches further than this. */
        const val UNKNOWN = 0.042f
    }
}
