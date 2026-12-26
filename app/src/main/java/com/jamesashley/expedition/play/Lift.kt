package com.jamesashley.expedition.play

import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.terrain.Plinth
import com.jamesashley.expedition.terrain.Tabletop
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

/** A mountain over furniture that is too low for the hands: how high it is lifted, and when that is changed for the eye of the player who has come. Knows no SDK. */
internal object Lift {
    /** So much higher or lower than a mountain wants to be, metres, is still good: nobody sees it move for less. */
    const val GOOD = 0.12f
    /** So far inside the edge of the top its base must find a middle, metres: a little more than [Plinth.under] asks for. */
    private const val INSIDE = 0.09f

    /** [s], which stands on a base of rock, with its foot at height [y]: never under the real top, and on that itself when no rock is left. */
    fun to(s: Stand, y: Float): Stand { val top = s.ground; val drop = y - top.y
        return if (drop < Plinth.LEAST) Stand(top, s.yaw, Base.Top) else Stand(P3(top.x, y, top.z), s.yaw, Base.Rock, drop, s.rim) }

    /** A base of rock finds room on [top], which is in the mountain's frame: looked for as [Plinth.under] does. */
    fun carries(top: Tabletop): Boolean {
        var best = -9f; var room = 0f
        for (i in -20..20) for (j in -20..20) { val x = i * 0.02f; val z = 0.02f + j * 0.02f; val r = -top.beyond(x, z); val g = min(r, 0.30f) - 0.15f * hypot(x, z - 0.02f); if (g > best) { best = g; room = r } }
        return room >= INSIDE
    }

    /**
     * The mountain at [s] for a player who has come to it, their eye at [eye]: the same place at the height that [level] wants for that eye. Null when it is good as it is,
     * or when there is nothing better on this place. [room]: what is known of the real one.
     */
    fun settled(room: Furniture?, s: Stand, eye: P3, level: Level?): Stand? {
        val under = Camps.under(level); val below = eye.y - s.foot.y
        if (s.on == Base.Wall) return null
        // On the furniture itself it stays wherever a hand gets down to it; it cannot go lower either.
        val to = if (s.on == Base.Top) { if (below <= Camps.LOW_HAND || room == null) return null; room.raised(s, eye.y - under, s.foot.y) }
            else if (abs(below - under) <= GOOD) return null else Camps.fit(s, eye, level)
        if (abs(to.foot.y - s.foot.y) < 0.02f) return null
        // Up against a shelf only if the hands could not reach it where it is.
        if (room != null && to.foot.y > s.foot.y && !room.open(to) && below in Camps.HIGH..Camps.LOW_HAND) return null
        return to
    }
}
