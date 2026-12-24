package com.jamesashley.expedition.audio

import kotlin.math.exp

/**
 * How loud the music is at this moment: whatever ducks it, the setting, and the gate that shuts under the menu. It works on the
 * speaker's side of the buffer, so the buffer can be deep and a duck is still heard at once.
 */
internal class Fader {
    private var loud = 0f; private var gate = 0f
    /** 0..1. Exactly 0 once the gate has shut. */
    var now = 0f; private set

    /** [dt] seconds later. [open]: the game goes on; [level] 0..1: how loud it should be. */
    fun step(open: Boolean, level: Float, dt: Float): Float {
        loud += (level.coerceIn(0f, 1f) - loud) * (1f - exp(-dt / if (level < loud) DOWN else UP))
        gate += ((if (open) 1f else 0f) - gate) * (1f - exp(-dt / GATE)); if (!open && gate < 0.003f) gate = 0f
        now = loud * gate; if (now < 0.0005f) now = 0f
        return now
    }

    /** Shut and silent. */
    val shut get() = gate == 0f

    companion object {
        /** Seconds to get most of the way down, up, and shut. */
        const val DOWN = 0.10f; const val UP = 0.45f; const val GATE = 0.03f

        /** Frames the music is made ahead: 279 ms. The worst single block on the emulator took 77 ms, so it could take 3.6 times that. */
        const val AHEAD = 12288
        const val AHEAD_S = AHEAD / RATE.toFloat()
        const val BLOCK = 512
    }
}
