package com.jamesashley.expedition.play

import com.jamesashley.expedition.sim.Hands
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Stand

/**
 * A mountain on furniture that is not in reach from where the player is (design/across-the-room.md, 2): until they have come near, have taken a rope from afar, or
 * have had the mountain brought to them, a line asks them over and the dusk waits. Knows no SDK. Example:
 * `walk.begin(stand, eye); each frame: walk.hold(run); feed(run); run.step(dt); walk.step(dt, eye, grabbed); say(if (walk.asks) Say.WALK else null)`.
 */
internal class Walk {
    /** The player is still away from it. */
    var on = false; private set
    /** The line and its button are wanted: not while the mountain is being brought. */
    val asks get() = on && !brings
    /** Seconds it has been asked for. */
    var time = 0f; private set
    private var brings = false; private var stand: Stand? = null

    /** A mountain stands at [stand]; the player's eye is at [eye]. */
    fun begin(stand: Stand, eye: P3) { this.stand = stand; on = !Ways.reaches(stand, eye); brings = false; time = 0f }
    /** Before the hands are given to [run]: no daylight is lost, no wind blows and no ice breaks while they are on their way. */
    fun hold(run: Hands) { if (on) run.pause() }
    /** After [run] has been stepped. [grabbed]: the player has taken something on the mountain. */
    fun step(dt: Float, eye: P3, grabbed: Boolean) { val s = stand ?: return; if (!on) return; time += dt; if (grabbed || Ways.reaches(s, eye)) on = false }
    /** The button is pressed: false when it has been already, or is not there any more. */
    fun bring(): Boolean { if (!asks) return false; brings = true; return true }
    /** It could not be brought: the line comes back. */
    fun failed() { brings = false }

    companion object {
        /** Where the last mountain stood, [last], for the mountain of [level] and an eye at [eye]; null when that is not in reach (any more), and another place is to be found. */
        fun back(last: Stand?, eye: P3, level: Level?): Stand? = last?.let { Camps.fit(it, eye, level) }?.takeIf { Ways.reaches(it, eye) }
    }
}
