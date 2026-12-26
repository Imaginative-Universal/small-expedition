package com.jamesashley.expedition.play

import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Spot
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.sim.Surfaces
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * What a mountain on [com.jamesashley.expedition.sim.Base.Rock] stands among, for the rules: [rest], the mountain and the room, and straight down also the rock under it, [base]
 * (its triangles in the mountain's frame, as [Bases.make] gives them). No scan knows that rock: whoever fell beside the foot would come to lie inside it. No SDK.
 */
internal class OnBase(private val rest: Surfaces, private val base: FloatArray, private val stand: Stand) : Surfaces by rest {
    private val c = cos(stand.yaw); private val s = sin(stand.yaw)

    /** Asked straight down once a fall, not every frame. It looks from the height of the foot at least: nobody beside the mountain is lower than that and still in the air. */
    override fun along(eye: P3, look: P3, max: Float): Spot? {
        if (look.y > -0.999f) return rest.along(eye, look, max)
        val from = P3(eye.x, max(eye.y, stand.foot.y + OVER), eye.z); val y = top(from) ?: return rest.along(eye, look, max)
        val other = rest.along(from, look, max); return if (y < from.y - max || other != null && other.at.y >= y) other else Spot(P3(eye.x, y, eye.z), P3.UP, room = true)
    }
    /** The highest of the rock under [p], in the room; null beside it. */
    private fun top(p: P3): Float? {
        val dx = p.x - stand.foot.x; val dz = p.z - stand.foot.z; val x = c * dx - s * dz; val z = s * dx + c * dz; val h = p.y - stand.foot.y; var best = -1e9f; var i = 0
        while (i + 8 < base.size) {
            val ax = base[i] - x; val az = base[i + 2] - z; val bx = base[i + 3] - x; val bz = base[i + 5] - z; val ex = base[i + 6] - x; val ez = base[i + 8] - z
            val u = bx * ez - bz * ex; val v = ex * az - ez * ax; val w = ax * bz - az * bx; val all = u + v + w
            if (abs(all) > 1e-10f && (u >= 0f && v >= 0f && w >= 0f || u <= 0f && v <= 0f && w <= 0f)) { val y = (u * base[i + 1] + v * base[i + 4] + w * base[i + 7]) / all; if (y <= h && y > best) best = y }
            i += 9
        }
        return if (best < -1e8f) null else stand.foot.y + best
    }
    private companion object { /** Over the foot's own flat, metres. */ const val OVER = 0.004f }
}
