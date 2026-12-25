package com.jamesashley.expedition.view

import android.util.Log
import com.jamesashley.expedition.kit.Kit

/**
 * The lighter setting, one switch for all of the view: half the storm's streaks, half the chips, less loose snow on the ropes, no trees behind the middle
 * of the rock, one sheet of lantern light instead of two, sent every second frame. Nothing the rules tell the player by goes: the lantern's edge stays where it is.
 * The dark at the mountain's foot keeps two sheets of ten; if that does not help it goes whole, the second [step].
 * Each step is taken when the frame rate stays under [LOW] for [LONG] seconds, says so in the log, and stays until the game is closed, or it would come and go. Main thread.
 */
object Thrift {
    /** 0 all is drawn, 1 the lighter setting, 2 without the shadow at the foot as well. */
    var step = 0; private set
    val on get() = step > 0
    const val MOST = 2
    private const val LOW = 68f; private const val LONG = 3; private const val GAP = 0.25f
    /** Where a step is written down; a test on the PC, which has no Android log, puts its own here. */
    internal var note: (String) -> Unit = { Log.i(Kit.TAG, it) }
    private var last = 0L; private var frames = 0; private var clock = 0f; private var slow = 0

    /** Once a frame while a climb runs. [now]: nanoseconds; [rate]: the display's own frames a second: a display that shows fewer than [LOW] anyway (the emulator's 60) proves nothing. */
    fun tick(now: Long = System.nanoTime(), rate: Float = 72f) {
        val dt = (now - last) / 1e9f; last = now
        if (step >= MOST || rate < LOW) return
        // A pause, a menu, a new chapter: count anew.
        if (dt <= 0f || dt > GAP) { frames = 0; clock = 0f; slow = 0; return }
        frames++; clock += dt; if (clock < 1f) return
        val fps = frames / clock; frames = 0; clock = 0f
        slow = if (fps < LOW) slow + 1 else 0
        if (slow >= LONG) to(step + 1, "%.0f frames a second, under %.0f for %d s".format(fps, LOW, LONG))
    }
    /** By hand, for a flag file or a test. */
    fun set(to: Boolean, why: String = "asked for") { if (to != on) to(if (to) 1 else 0, why) }
    /** Straight to a [step]. */
    fun to(to: Int, why: String = "asked for") { val n = to.coerceIn(0, MOST); if (n == step) return; step = n; slow = 0; frames = 0; clock = 0f; note("thrift: step $n of $MOST, ${SAID[n]}, $why") }
    private val SAID = arrayOf("full drawing", "lighter drawing, two sheets of shadow at the foot", "no shadow at the foot")

    /** Of [n] small things that only please the eye. */
    internal fun some(n: Int) = if (on) (n + 1) / 2 else n
}
