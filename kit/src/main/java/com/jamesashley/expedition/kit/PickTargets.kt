package com.jamesashley.expedition.kit

import com.jamesashley.expedition.kit.scene.PARKED
import com.jamesashley.expedition.kit.scene.move
import com.jamesashley.expedition.kit.scene.pickableSphere
import com.jamesashley.expedition.kit.scene.place
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Vector3
import kotlin.math.abs

/**
 * The things the system's look-and-pinch can take, as unseen balls. Say them anew each frame with [put]; one not said is
 * put away, so nobody has to clean up. The one being pinched stays where it is until it is let go.
 */
open class PickTargets(private val root: Entity) {
    private class Ball(val entity: Entity, val r: Float) { var key: Any? = null; var x = 0f; var y = 0f; var z = 0f; var frame = -1 }
    private val balls = ArrayList<Ball>()
    private var frame = 0

    /** [key] (equal keys are the same thing) can be taken at [at], a ball of [r] metres. */
    fun put(key: Any, at: Vector3, r: Float) = put(key, at.x, at.y, at.z, r)
    open fun put(key: Any, x: Float, y: Float, z: Float, r: Float) {
        var free: Ball? = null; var b: Ball? = null
        for (k in balls) { if (k.r != r) continue; if (k.key == key) { b = k; break }; if (k.key == null && free == null) free = k }
        val own = b ?: free ?: Ball(Entity().place(PARKED).also { pickableSphere(it, r); root.addChild(it) }, r).also { balls += it }
        val fresh = own.key == null
        own.frame = frame; own.key = key
        if (own !== pressed && (fresh || abs(own.x - x) + abs(own.y - y) + abs(own.z - z) > 0.004f)) { own.x = x; own.y = y; own.z = z; own.entity.move(Vector3(x, y, z)) }
    }

    private var pressed: Ball? = null
    /** The key of the ball [e] is, or null. */
    internal fun keyOf(e: Entity?): Any? { if (e == null) return null; for (b in balls) if (b.key != null && b.entity == e) return b.key; return null }

    /** After the scene's update: puts away what was not said. [down]: the key being pinched. */
    internal fun sweep(down: Any?) {
        pressed = if (down == null) null else balls.firstOrNull { it.key == down } ?: pressed
        for (b in balls) if (b.key != null && b.frame != frame && b !== pressed) { b.key = null; b.entity.move(PARKED) }
        frame++
    }

    /** The key said nearest to [at], for autoplay. */
    fun nearest(at: Vector3): Any? = balls.filter { it.key != null }.minByOrNull { val x = it.x - at.x; val y = it.y - at.y; val z = it.z - at.z; x * x + y * y + z * z }?.key
}
