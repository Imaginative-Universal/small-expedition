package com.jamesashley.expedition.audio

import com.jamesashley.expedition.sim.P3
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.pow

/**
 * The room before and between the mountains (design/across-the-room.md): the guided scan, and the long rope from one piece of furniture to the next. Read once a frame. Whatever
 * is not going on keeps its default, so a scan and a crossing can each fill in their own half. Metres, in the frame of [Ear].
 *
 * Example: `the.sounds.across(dt, tour)` once a frame, where `tour` is a [Wayfare] that is kept and changed, not made anew.
 */
internal interface Wayfare {
    /** 0..1: how fast contour lines run over the room now, 0 none; where the newest are. */
    val lines: Float get() = 0f
    val linesAt: P3? get() = null
    /** How many places have a flag; where the newest stands. */
    val places: Int get() = 0
    val placeAt: P3? get() = null
    /** The scan is over. */
    val looked: Boolean get() = false
    /** How often the six have called the player to follow them, and where they are. */
    val beckons: Int get() = 0
    val beckonAt: P3? get() = null
    /** How many of Hob's prints there have been, and the newest. */
    val prints: Int get() = 0
    val printAt: P3? get() = null
    /** The end of the long rope while it is carried or thrown, null else; how much of it is out, m; 0..1 how nearly it is taut. */
    val ropeAt: P3? get() = null
    val ropeLong: Float get() = 0f
    val tight: Float get() = 0f
    /** It is tied at the other place. */
    val tied: Boolean get() = false
    /** Where climber [who] (0..6) is on the rope, null while not on it. */
    fun slides(who: Int): P3? = null
}

/**
 * What is heard of a [Wayfare]. Lines run like a pencil over paper. Each flag that goes up strikes the next note of a rising row (D G B D G B, [STEPS]) and has two small voices
 * cheer; when the scan is over the row is heard once more, quickly. The rope pays out as it is carried, and as it draws tight it hums, up to the D the music rests on; tied, it twangs.
 * Then the six clip in one after another, each a note higher, and land in the snow. [say]: a sound, where, how fast, how loud; [loop]: a sound that goes on, how loud (0 lets it go),
 * where, how fast, seconds to get there. Allocates nothing. Main thread only.
 */
internal class Roomside(private val say: (Sound, P3, Float, Float) -> Unit, private val loop: (Snd, Float, P3?, Float, Float) -> Unit) {
    private class Due { var at = -1f; var snd: Sound = Snd.BUD; var where = P3.ZERO; var rate = 1f; var gain = 1f }
    private val due = Array(24) { Due() }; private var clock = 0f; private var next = 0f
    private var places = 0; private var calls = 0; private var prints = 0; private var looked = false; private var tied = false; private var end: P3? = null; private var long = 0f; private var pace = 0f
    private val on = arrayOfNulls<P3>(MOST); private var gone = 0; private var speed = 0f; private var rider = -1

    /** Another scan or another rope begins. What [w] has already is old news: flags that stand are not heard again. */
    fun reset(w: Wayfare) { for (d in due) d.at = -1f; next = 0f; places = w.places; calls = w.beckons; prints = w.prints; looked = w.looked; tied = w.tied; end = null; long = 0f; pace = 0f; on.fill(null); gone = 0; speed = 0f; rider = -1 }

    fun step(dt: Float, w: Wayfare) {
        clock += dt
        val k = w.lines.coerceIn(0f, 1f); loop(Snd.CONTOUR, k.pow(0.7f), w.linesAt, 0.85f + 0.30f * k, 0.15f)
        flags(w); led(w); rope(dt, w); riders(dt, w)
        for (d in due) if (d.at >= 0f && clock >= d.at) { d.at = -1f; say(d.snd, d.where, d.rate, d.gain) }
    }

    private fun flags(w: Wayfare) {
        if (w.places < places) { places = w.places; looked = false }
        while (places < w.places) { // several in one frame go up one after another
            val p = w.placeAt ?: break; val n = places++; val t = maxOf(0f, next - clock); next = clock + t + APART
            soon(t, Snd.KNOCK, p, 1.1f, 0.8f); soon(t + 0.05f, Snd.FLUTTER, p, 1f, 0.8f); soon(t + 0.05f, Snd.BUD, p, note(n), 1.6f)
            soon(t + 0.24f, Word.JOY.by(CHEERS[n % 6]), p, 1f, 0.6f); soon(t + 0.40f, Word.JOY.by(CHEERS[(n + 3) % 6]), p, 1f, 0.45f)
        }
        if (w.looked && !looked) { val p = w.placeAt; if (p != null && places > 0) for (i in 0 until min(places, STEPS.size)) soon(maxOf(0f, next - clock) + 0.35f + 0.11f * i, Snd.BUD, p, note(i), 1f) }
        looked = w.looked
    }

    /** "Over here", each time another of them; and every other print of Hob's is heard, softly, where it appears. */
    private fun led(w: Wayfare) {
        if (w.beckons > calls) w.beckonAt?.let { val who = CHEERS[calls % 6]; say(Word.HELLO.by(who), it, 1f, 0.9f) }
        if (w.prints / 2 > prints / 2) w.printAt?.let { say(Snd.STEP, it, 0.85f, 0.6f) }
        calls = w.beckons; prints = w.prints
    }

    private fun rope(dt: Float, w: Wayfare) {
        val p = w.ropeAt
        if (p != null && end == null) { say(Snd.GRAB, p, 0.9f, 1f); long = w.ropeLong; pace = 0f }
        val v = if (p == null) 0f else abs(w.ropeLong - long) / dt.coerceAtLeast(0.001f); long = w.ropeLong; pace += (min(v, FAST) - pace) * min(1f, dt / 0.08f)
        loop(Snd.PAYOUT, if (p == null) 0f else 0.9f * pace / FAST, p, 0.70f + 0.08f * min(w.ropeLong, 4f), 0.06f)
        val t = if (p == null) 0f else w.tight.coerceIn(0f, 1f); loop(Snd.HUM, t * t, p, LOW + (1f - LOW) * t, 0.10f)
        if (w.tied && !tied) { val at = w.placeAt ?: p ?: end; if (at != null) { say(Snd.CLINK, at, 1f, 1f); say(Snd.TWANG, at, 1f, 1f); soon(0.35f, Word.JOY.by(ADA), at, 1f, 0.8f); soon(0.50f, Word.JOY.by(BRAM), at, 1f, 0.7f) }; gone = 0 }
        else if (p == null && !w.tied && !tied) end?.let { say(Snd.RECOIL, it, 0.9f, 0.8f) } // let go, and nothing there
        tied = w.tied; end = p
    }

    private fun riders(dt: Float, w: Wayfare) {
        for (i in 0 until MOST) {
            val p = w.slides(i); val old = on[i]; on[i] = p
            if (p != null && old == null) { rider = i; speed = 0f; say(Snd.SNAP, p, 1f, 1f); say(Snd.BUD, p, note(gone), 1.2f); soon(0.10f, if (gone % 2 == 0) Word.WHOOP.by(i) else Word.JOY.by(i), p, 1f, 0.8f); gone++ }
            else if (p == null && old != null) { say(Snd.PUFF, old, 1.1f, 0.6f); soon(0.12f, Snd.STEP, old, 1f, 1f); if (rider == i) rider = on.indexOfLast { it != null } }
            else if (p != null && old != null && i == rider) speed += (min(p.to(old) / dt.coerceAtLeast(0.001f), QUICK) / QUICK - speed) * min(1f, dt / 0.1f)
        }
        val p = if (rider < 0) null else on[rider]; loop(Snd.ZIPLINE, if (p == null) 0f else 0.35f + 0.65f * speed, p, 0.75f + 0.45f * speed, 0.08f)
    }

    private fun note(n: Int) = 2f.pow(STEPS[min(n, STEPS.size - 1)] / 12f)
    private fun soon(wait: Float, snd: Sound, at: P3, rate: Float, gain: Float) { for (d in due) if (d.at < 0f) { d.at = clock + wait; d.snd = snd; d.where = at; d.rate = rate; d.gain = gain; return } }

    companion object {
        /** Seconds between two flags that are found at once; m/s of the hand and of a rider at which both are as loud as they get; the hum's pitch when slack, of when taut (a G under its D). */
        const val APART = 0.45f; private const val FAST = 1.2f; private const val QUICK = 1.6f; private const val LOW = 0.667f; private const val MOST = 7
        private const val ADA = 0; private const val BRAM = 1
        /** Semitones over [Snd.BUD]'s D. Never the A: that is Hob's to find. */
        val STEPS = intArrayOf(0, 5, 9, 12, 17, 21); private val CHEERS = intArrayOf(3, 0, 2, 5, 1, 4)
    }
}
