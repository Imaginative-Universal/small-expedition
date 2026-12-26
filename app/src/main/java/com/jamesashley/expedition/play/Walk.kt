package com.jamesashley.expedition.play

import com.jamesashley.expedition.sim.Hands
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Stand
import kotlin.math.hypot

/**
 * A mountain on furniture that is not in reach from where the player is (design/across-the-room.md, 2): until they have come near, have taken a rope from afar, or
 * have had the mountain brought to them, a line asks them over and the dusk waits. Once they are there and stand or sit still, [arrived] asks once whether the
 * mountain is at a good height for their eye. Knows no SDK. Example:
 * `walk.begin(stand, eye, crossed); each frame: walk.hold(run); feed(run); run.step(dt); walk.step(dt, eye, touched); say(if (walk.asks) Say.WALK else null);
 * if (walk.arrived) { val to = Lift.settled(...); if (to == null) walk.stays() else { walk.moves(); set(to, { walk.free }) { walk.failed() } } }`.
 */
internal class Walk {
    /** The player is still away from it, or it is on its way to them. */
    var on = false; private set
    /** The line and its button are wanted: not while the mountain is being brought, nor beside it, unless it is out of reach there too. */
    val asks get() = on && !moving && (!close || stuck)
    /** Seconds it has been asked for. */
    var time = 0f; private set
    /** In this frame: they are beside it and still, and nothing has been taken. Never twice for one mountain. */
    var arrived = false; private set
    /** Nothing on the mountain has been taken yet. */
    var free = true; private set
    private var moving = false; private var stand: Stand? = null; private var waits = false; private var may = false
    private var close = false; private var stuck = false; private var calm = 0f; private var beside = 0f; private var at = P3.ZERO

    /** A mountain stands at [stand]; the player's eye is at [eye]. [crossed]: it has come by the rope, and nobody has put it there; [settled]: its height has been set for this player already. */
    fun begin(stand: Stand, eye: P3, crossed: Boolean = false, settled: Boolean = false) {
        this.stand = stand; on = !Ways.reaches(stand, eye); moving = false; time = 0f; arrived = false; free = true; waits = on || crossed; may = !settled
        close = near(stand, eye); stuck = false; calm = 0f; beside = 0f; at = eye
    }
    /** Before the hands are given to [run]: no daylight is lost, no wind blows and no ice breaks while they are on their way. */
    fun hold(run: Hands) { if (on) run.pause() }
    /** After [run] has been stepped. [grabbed]: the player has taken something on the mountain, or somebody is on their hand. */
    fun step(dt: Float, eye: P3, grabbed: Boolean) {
        arrived = false; val s = stand ?: return; if (grabbed) { free = false; on = false; waits = false; return }
        if (!waits) return; if (on) time += dt; if (moving) return
        close = near(s, eye); if (!close) { stuck = false; calm = 0f; beside = 0f; at = eye; return }
        beside += dt; if (at.to(eye) > STILL) { at = eye; calm = 0f } else calm += dt
        if (calm < CALM && beside < FIDGETS) return
        if (may) { may = false; arrived = true } else stays(eye)
    }
    private fun stays(eye: P3) { stuck = !Ways.reaches(stand!!, eye); if (!stuck) { on = false; waits = false } }
    /** After [arrived]: the height is good, or cannot be better. */
    fun stays() = stays(at)
    /** After [arrived]: the mountain is set anew at another height, and nothing is asked meanwhile. */
    fun moves() { moving = true; on = true; waits = true }
    /** The button is pressed: false when it has been already, or is not there any more. */
    fun bring(): Boolean { if (!asks) return false; moving = true; return true }
    /** It could not be brought or set anew: the line comes back, if they are not beside it. */
    fun failed() { moving = false }

    companion object {
        /** Beside it, seen from above: whatever the height of the eye. */
        private fun near(s: Stand, eye: P3) = hypot(s.foot.x - eye.x, s.foot.z - eye.z) <= Camps.FAR + 0.05f
        /** Still: so long within so many metres; and whoever is never still has arrived after so many seconds. */
        const val CALM = 0.5f; private const val STILL = 0.04f; private const val FIDGETS = 3f
        /** Where the last mountain stood, [last], for the mountain of [level] and an eye at [eye]; null when that is not in reach (any more), and another place is to be found. */
        fun back(last: Stand?, eye: P3, level: Level?): Stand? = last?.let { Camps.fit(it, eye, level) }?.takeIf { Ways.reaches(it, eye) }
        /** The next mountain when no rope has carried them to it: where the last one stood, [last], or, when the player has gone from there, as to their chair, at [near]. */
        fun next(last: Stand, eye: P3, level: Level?, near: () -> Stand): Stand = back(last, eye, level) ?: near()
    }
}
