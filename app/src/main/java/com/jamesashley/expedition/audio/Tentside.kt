package com.jamesashley.expedition.audio

import com.jamesashley.expedition.sim.P3
import kotlin.math.min
import kotlin.math.pow

/** One breath of the snow that swells, seconds: view/Swell.kt. */
internal const val BREATH = 1.9f
/** One leap of the six who wait, and three of them with the listening after, seconds: figure/Plays.kt (LEAP, STAMPS). */
internal const val LEAP = 0.62f
internal const val ROUND = 3.1f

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
    /** Seconds on the one clock by which they leap on the snow while they wait, three times and then listen ([LEAP], [ROUND]); below 0 while they do not. */
    val leaps: Float get() = -1f
    /** They ride on the player's open hand; they hold on there, for it goes too fast. */
    val aboard: Boolean get() = false
    val clings: Boolean get() = false
    /** Seconds since a hand came near that does not carry them yet, and they call it; below 0 while there is none. */
    val calls: Float get() = -1f
    /** Seconds into the gesture with which they ask for the open hand, again and again; below 0 between two. */
    val asks: Float get() = -1f
    /** 0..1: how nearly the hand has been still for long enough to be stepped off. */
    val settling: Float get() = 0f
    /** Seconds since it was put down where the mountain will stand; below 0 before. */
    val down: Float
}

/**
 * What is heard of them, the first voices of the game: three greet; Bram strains, up it goes with Dot on it, and down it flops; taken, Dot whoops,
 * Evan worries and Cora runs along glad; put down, two pegs, the cloth, a cheer from each, and in they go. While they wait only every second try has
 * voices, so that nobody tires of it. An open hand they call over; onto it they jump, six soft landings; carried, they giggle, and squeal when it goes too fast; where it comes
 * to rest they hold their breath, and the music with them ([hush]), until they hop off and the poles go up. [say]: a sound, where, how fast, how loud. Allocates nothing but the places. Main thread only.
 */
internal class Tentside(private val say: (Sound, P3, Float, Float) -> Unit) {
    private class Due { var at = -1f; var snd: Sound = Snd.PUFF; var who = 0; var rate = 1f; var gain = 1f }
    private val due = Array(32) { Due() }
    private var clock = 0f; private var there = false; private var held = false; private var set = false; private var lift = -1f; private var tries = 0; private var voicesAt = 0f; private var carriedAt = 0f; private var turn = 0; private var inside = false; private var cold = 0f
    private var rides = false; private var clings = false; private var calledAt = 0f; private var holds = false; private var squealed = 0f; private var laughs = 0; private var landing = 0f; private var asked = -1f; private var asking = 0
    /** Seconds since the tent has landed, until the mountain comes; below 0 else. As long as that the snow behind it swells ([Snd.DRIFT]), and if it takes long something is on its way, step by step ([Snd.BUD]). */
    var waits = -1f; private set; private var step = 0; private var stepAt = 0f
    /** 0..1: how far the music should stand back. */
    var hush = 0f; private set

    /** Another tent, or the same folded once more: they will greet again. */
    fun reset() { forget(); asked = -1f; asking = 0; there = false; held = false; set = false; lift = -1f; tries = 0; clock = 0f; voicesAt = 0f; rides = false; clings = false; calledAt = 0f; holds = false; squealed = 0f; landing = 0f; hush = 0f; waits = -1f }

    fun step(dt: Float, c: Camp) {
        clock += dt
        if (!there) {
            if ((0 until 6).none { c.at(it) != null }) return
            there = true; soon(0.40f, Word.HELLO.by(CORA), CORA, 1f, 0.9f); soon(1.00f, Word.HELLO.by(DOT), DOT, 1f, 0.8f); soon(1.55f, Word.HELLO.by(ADA), ADA, 1f, 0.8f)
        }
        val down = c.down >= 0f; val carried = c.held || c.aboard
        if (down && !set) putDown(rides) else if (carried && !held) { if (c.aboard) landed() else taken() } else if (held && !carried && !down) { forget(); holds = false; soon(0f, Snd.PUFF, DOT, 1f, 0.7f) }
        // Taken by the fingers first, and then set on a palm.
        else if (carried && c.aboard && !rides) landed()
        if (!down) rides = c.aboard
        if (!carried && !down && c.calls >= 0f && clock >= calledAt) { calledAt = clock + CALLS; forget(); soon(0.12f, Snd.HITHER, DOT, 1f, 1f); soon(2.9f, Word.HELLO.by(BRAM), BRAM, 1f, 0.7f) }
        // The first thing they want of the player: a hand. One asks, then two, then three.
        val q = if (carried || down || c.calls >= 0f) -1f else c.asks
        if (q >= 0f && asked < 0f) { for (k in 0..min(asking, 2)) { val who = ASKERS[turn++ % 6]; soon(0.42f + 0.17f * k, Word.ASK.by(who), who, 1f, 0.8f) }; asking++ }; asked = q
        if (c.aboard && !down) aboard(c)
        else if (carried && clock >= carriedAt) { carriedAt = clock + CARRIED; when (turn++ % 3) { 0 -> soon(0f, Word.WORRY.by(BRAM), BRAM, 1f, 0.7f); 1 -> soon(0f, Word.WHOOP.by(DOT), DOT, 1f, 0.5f); else -> soon(0f, Word.JOY.by(FITZ), FITZ, 1f, 0.7f) } }
        if (down && !inside && !c.boo && c.down >= HOP) promise(dt, c.leaps) else { waits = -1f; step = 0 }
        hush = if (holds || down && c.down < STANDS || waits >= FIRST_BUD) 1f else 0f
        if (!carried && !down && c.calls < 0f && c.lift >= 0f && lift < 0f) heave()
        if (down && !inside) {
            if (c.boo) { inside = true; forget(); soon(0f, Snd.GASP, DOT, 1f, 1f); for (i in 0 until 6) soon(LEAPT + 0.05f * i, Snd.STEP, IN[i], 1.1f, 1f) }
            else if (c.leaps >= 0f) {} else if (c.stays) { cold += dt; if (cold - dt < SHIVERS && cold >= SHIVERS) soon(0f, Snd.CHATTER, EVAN, 1f, 0.8f) }
            else if (c.down >= GO_IN) { inside = true; for (i in 0 until 6) soon(0.05f + 0.10f * i, Snd.STEP, IN[i], 1f, 1f) }
        }
        held = carried; set = down; lift = c.lift
        for (d in due) if (d.at >= 0f && clock >= d.at) { d.at = -1f; val p = c.at(d.who) ?: continue; say(d.snd, p, d.rate, d.gain) }
    }

    /** Up the chord that wants to go home, D E F# A C, and then to and fro on its last two, once as the snow breathes in and once as it breathes out, for as long as it takes: the mountain comes up in G ([Snd.RISE]). */
    private fun promise(dt: Float, leaps: Float) {
        waits = if (waits < 0f) 0f else waits + dt
        // They leap as if to wake it: six pairs of boots as one, a bell under each landing, and while they listen one that answers.
        if (leaps >= 0f) {
            for (k in 0..3) {
                val at = if (k < 3) (k + 0.76f) * LEAP else ANSWERS; val c = leaps % ROUND; if (c < at || c - dt >= at) continue
                if (k < 3) { soon(0f, Snd.CRUNCH, BRAM, 0.80f, 1.5f); soon(0f, Snd.PUFF, BRAM, 0.80f, 0.30f + 0.08f * k) }
                bud(if (k < 3) 1f else 0.7f)
            }
            return
        }
        if (step == 0) stepAt = FIRST_BUD
        if (waits < stepAt) return
        bud(1f); stepAt += if (step < CHORD.size) BREATH / 4 else BREATH / 2
    }

    private fun bud(gain: Float) {
        val k = if (step < CHORD.size) step else CHORD.size - 1 - (step - CHORD.size + 1) % 2
        soon(0f, Snd.BUD, ADA, 2f.pow(CHORD[k] / 12f), gain * if (step < CHORD.size) 0.6f + 0.1f * step else 0.6f); step++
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
    /** One after another they come down on the palm (the times of Crew's leap onto it), and the rolled tent among them. */
    private fun landed() {
        forget(); holds = false; clings = false; landing = clock + LANDED; carriedAt = clock + 2.5f; voicesAt = clock + 3f; soon(0.35f, Snd.PUFF, DOT, 1.35f, 0.35f)
        for (i in 0 until 6) soon(0.34f + 0.05f * LEAPS[i], Snd.SKIN, i, SMALL[i], 1f)
        soon(0.95f, Word.JOY.by(DOT), DOT, 1f, 0.7f); soon(1.45f, Word.HELLO.by(FITZ), FITZ, 1f, 0.7f)
    }

    /** By turns: Dot and Cora, Fitz and Evan. */
    private fun laugh(wait: Float) { if (laughs++ % 2 == 0) soon(wait, Snd.GIGGLE, CORA, 1f, 1f) else soon(wait, Snd.TITTER, FITZ, 1f, 1f) }

    private fun aboard(c: Camp) {
        // Too fast! And when it is over, that was funny.
        if (clock < landing) return // first of all they land, however the hand goes
        if (c.clings && !clings && clock >= squealed) { squealed = clock + SQUEALS; forget(); soon(0f, Snd.OH, ADA, 1.12f, 1f); soon(0.12f, Word.WHOOP.by(DOT), DOT, 1f, 0.5f) }
        if (!c.clings && clings) { laugh(0.30f); carriedAt = clock + CARRIED }
        clings = c.clings
        if (!holds && c.settling > 0.08f) { holds = true; forget(); soon(0f, Snd.BREATH, ADA, 1f, 1f) }
        else if (holds && c.settling <= 0f) { holds = false; soon(0f, Snd.PHEW, BRAM, 1f, 0.6f); carriedAt = clock + 2.5f }
        if (holds || c.clings || clock < carriedAt) return
        carriedAt = clock + CARRIED
        when (turn++ % 4) { 0 -> laugh(0f); 1 -> soon(0f, Word.JOY.by(ADA), ADA, 1f, 0.7f); 2 -> laugh(0f); else -> soon(0f, Word.WORRY.by(BRAM), BRAM, 1f, 0.6f) }
    }

    /** Up are the poles at 0.75 s (Crew.UP). [hops]: off a hand. */
    private fun putDown(hops: Boolean) {
        forget(); inside = false; cold = 0f; holds = false
        if (hops) for (i in 0 until 6) { soon(0.035f * i, Snd.SKIN, i, 1.2f * SMALL[i], 0.5f); soon(0.42f + 0.03f * i, Snd.STEP, i, SMALL[i], 1f) }
        soon(if (hops) 0.36f else 0f, Snd.PUFF, DOT, 1f, 1f); soon(0.38f, Snd.KNOCK, BRAM, 1f, 0.7f); soon(0.58f, Snd.KNOCK, FITZ, 1.12f, 0.7f); soon(0.44f, Snd.POLES, CORA, 1f, 0.9f); soon(0.68f, Snd.CANVAS, ADA, 1f, 1f)
        for (i in 0 until 6) { soon(0.80f + 0.17f * i, Word.JOY.by(IN[i]), IN[i], 1f, 0.9f) }
    }

    private fun soon(wait: Float, snd: Sound, who: Int, rate: Float, gain: Float) { for (d in due) if (d.at < 0f) { d.at = clock + wait; d.snd = snd; d.who = who; d.rate = rate; d.gain = gain; return } }
    private fun forget() { for (d in due) d.at = -1f }

    private companion object {
        const val ADA = 0; const val BRAM = 1; const val CORA = 2; const val DOT = 3; const val EVAN = 4; const val FITZ = 5
        /** Seconds into the try when the tent falls back; between two voices while it is carried. */
        const val DROPS = 2.07f; const val CARRIED = 5f
        /** They go in (Crew.IN_AT); the leap before they run (Crew.BOO); so long out there, and teeth begin to chatter. */
        const val GO_IN = 1.55f; const val LEAPT = 0.27f; const val SHIVERS = 1.6f
        /** Between two calls for the hand; two squeals; the tent stands, and the music may come back. */
        const val CALLS = 9f; const val SQUEALS = 3f; const val STANDS = 0.68f; /** The tent lands (CampView.HOP); is the mountain not there so long after that, the bells begin. */ const val HOP = 0.40f; const val FIRST_BUD = 0.78f; /** All six are on the hand. */ const val LANDED = 0.75f
        /** By climber: the turn in which they jump (Crew.ORDER), and how light they are. */
        val LEAPS = intArrayOf(2, 1, 3, 0, 5, 4); val SMALL = floatArrayOf(1f, 0.82f, 1.06f, 1.28f, 0.95f, 1.02f)
        val CHORD = intArrayOf(0, 2, 4, 7, 10); /** Into the listening. */ const val ANSWERS = 2.50f
        val ASKERS = intArrayOf(3, 0, 4, 2, 5, 1); val GREETS = intArrayOf(5, 0, 4, 2); val IN = intArrayOf(3, 1, 0, 2, 5, 4)
    }
}
