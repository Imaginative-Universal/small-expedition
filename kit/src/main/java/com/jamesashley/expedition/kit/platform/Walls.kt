package com.jamesashley.expedition.kit.platform

import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.scene.UP
import com.jamesashley.expedition.kit.scene.cross
import com.jamesashley.expedition.kit.scene.len
import com.jamesashley.expedition.kit.scene.normalized
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.lifecycle.Cancellable
import com.pico.spatial.core.math.Vector3
import com.jamesashley.expedition.kit.scene.minus
import com.jamesashley.expedition.kit.scene.plus
import com.jamesashley.expedition.kit.scene.times
import com.pico.spatial.sense.base.AnchorUpdate
import com.pico.spatial.sense.base.SemanticLabelType
import com.pico.spatial.sense.plane.PlaneAnchor
import com.pico.spatial.sense.plane.PlaneOrientation
import com.pico.spatial.sense.plane.PlaneTrackingManager
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

const val SPATIAL_PERMISSION = "com.picovr.permission.SPATIAL_DATA"
const val HAND_PERMISSION = "com.picovr.permission.HAND_TRACKING"
const val EYE_PERMISSION = "com.picovr.permission.EYE_TRACKING"

/**
 * One flat wall to draw circuits on, in the root's frame: [base] the middle of its bottom edge, [along] its horizontal
 * direction, [normal] facing into the room (towards the player), [width] and [height] in metres.
 */
class WallSpan(val base: Vector3, val along: Vector3, val normal: Vector3, val width: Float, val height: Float) {
    /** A coarse fingerprint (10 cm), to tell a changed scan from the same one read again. */
    val key get() = listOf(base.x, base.y, base.z, width, height).joinToString(",") { "%.1f".format(it) }
}

/**
 * The real walls, from PICO plane detection (umber-pico's RoomSensing, cut down to walls). Planes need the
 * [SPATIAL_PERMISSION] runtime permission: started before it is granted, detection stays paused, so this waits for it
 * and checks again every half second. The emulator gives planes too (30 triangles' worth, 2026-12-24).
 */
class Walls(private val context: Context) {
    private val anchors = ConcurrentHashMap<UUID, PlaneAnchor>()
    private var subscription: Cancellable? = null
    private val main = Handler(Looper.getMainLooper())
    private var started = false
    private var waitLogged = false
    /** Goes up with every plane that comes, changes or goes. */
    @Volatile var changes = 0
        private set

    val granted get() = context.checkSelfPermission(SPATIAL_PERMISSION) == PackageManager.PERMISSION_GRANTED

    fun start() {
        if (started) return
        if (!granted) {
            if (!waitLogged) { waitLogged = true; Log.i(Kit.TAG, "walls: waiting for $SPATIAL_PERMISSION") }
            main.postDelayed({ start() }, 500)
            return
        }
        started = true
        runCatching {
            subscription = PlaneTrackingManager.subscribeAnchorUpdate { u ->
                when (u.event) {
                    AnchorUpdate.Event.ADDED, AnchorUpdate.Event.UPDATED, AnchorUpdate.Event.LOADED -> anchors[u.anchor.anchorUUID] = u.anchor
                    AnchorUpdate.Event.REMOVED -> anchors.remove(u.anchor.anchorUUID)
                    else -> {}
                }
                changes++
            }
            PlaneTrackingManager.start()
        }.onSuccess { Log.i(Kit.TAG, "walls: plane detection ${PlaneTrackingManager.state}") }
            .onFailure { Log.w(Kit.TAG, "walls: no plane detection ($it)") }
    }

    fun stop() {
        main.removeCallbacksAndMessages(null)
        subscription?.cancel(); subscription = null
        if (started) runCatching { PlaneTrackingManager.stop() }
        started = false
    }

    /** The planes now. Cheap: they are finished objects, so [triangles] can read them on another thread. */
    fun planes(): List<PlaneAnchor> = anchors.values.toList()

    private fun world(frame: Entity, a: PlaneAnchor, v: Vector3): Vector3 {
        val t = a.transform
        val r = t.quaternion.rotateVector(v)
        return frame.convertPositionFrom(Vector3(t.position.x + r.x, t.position.y + r.y, t.position.z + r.z), null)
    }

    /**
     * The walls in [frame] (the root: the player's floor point at the origin). Vertical planes labelled wall, or
     * unlabelled ones at least 1.2 m square; doors and windows are left bare. Heights are taken from the floor plane
     * under the player when there is one (on the emulator plane heights carried an offset from the Stage).
     */
    fun spans(frame: Entity): List<WallSpan> {
        val all = anchors.values.toList()
        if (all.isEmpty()) return emptyList()
        val floor = all.filter { it.planeOrientation == PlaneOrientation.HORIZONTAL_UPWARD && it.semantics == SemanticLabelType.FLOOR }
            .map { world(frame, it, Vector3(0f, 0f, 0f)).y }.filter { kotlin.math.abs(it) < 1.2f }.minByOrNull { kotlin.math.abs(it) } ?: 0f
        val out = ArrayList<WallSpan>()
        for (a in all) {
            if (a.planeOrientation != PlaneOrientation.VERTICAL) continue
            if (a.semantics == SemanticLabelType.DOOR || a.semantics == SemanticLabelType.WINDOW) continue
            val pts = runCatching { a.vertices.map { world(frame, a, it) - Vector3(0f, floor, 0f) } }.getOrNull() ?: continue
            if (pts.size < 3) continue
            val c = pts.fold(Vector3(0f, 0f, 0f)) { s, p -> s + p } * (1f / pts.size)
            val far = pts.maxBy { Vector3(it.x - c.x, 0f, it.z - c.z).len() }
            var along = Vector3(far.x - c.x, 0f, far.z - c.z)
            if (along.len() < 0.05f) continue
            along = along.normalized()
            var n = Vector3(-along.z, 0f, along.x)
            // Facing the player, who stands at the origin.
            if (n.x * -c.x + n.z * -c.z < 0f) n = n * -1f
            along = UP.cross(n).normalized()
            val us = pts.map { (it - c).let { d -> d.x * along.x + d.z * along.z } }
            val lo = pts.minOf { it.y }.coerceAtLeast(0f); val hi = pts.maxOf { it.y }.coerceAtMost(3.2f)
            val w = us.max() - us.min(); val h = hi - lo
            val labelled = a.semantics == SemanticLabelType.WALL
            if (h < 0.6f || w < 0.6f || (!labelled && (w < 1.2f || h < 1.2f))) continue
            if (Vector3(c.x, 0f, c.z).len() > 7f) continue
            val mid = (us.max() + us.min()) / 2
            out += WallSpan(Vector3(c.x, lo, c.z) + along * mid, along, n, w, h)
        }
        return out
    }

    /**
     * The top of a real table near the player, in [frame] (height above the floor, and its centre): a horizontal
     * plane labelled table, 0.5 to 1.15 m up, its centre within 1.6 m. The nearest wins; null if there is none.
     */
    fun table(frame: Entity): Vector3? = tables(frame)
        .filter { it.y in 0.5f..1.15f && Vector3(it.x, 0f, it.z).len() < 1.6f }
        .minByOrNull { Vector3(it.x, 0f, it.z).len() }

    /** Every table top's centre in [frame], height above the floor (for the log). */
    fun tables(frame: Entity): List<Vector3> {
        val all = anchors.values.toList()
        val floor = all.filter { it.planeOrientation == PlaneOrientation.HORIZONTAL_UPWARD && it.semantics == SemanticLabelType.FLOOR }
            .map { world(frame, it, Vector3(0f, 0f, 0f)).y }.filter { kotlin.math.abs(it) < 1.2f }.minByOrNull { kotlin.math.abs(it) } ?: 0f
        return all.filter { it.semantics == SemanticLabelType.TABLE && it.planeOrientation != PlaneOrientation.VERTICAL }
            .mapNotNull { a -> runCatching { world(frame, a, Vector3(0f, 0f, 0f)) - Vector3(0f, floor, 0f) }.getOrNull() }
    }

    /** The floor plane's height in [frame] (the Stage's y = 0 is not always the floor), or null when none is found. */
    fun floor(frame: Entity): Float? = anchors.values.toList()
        .filter { it.planeOrientation == PlaneOrientation.HORIZONTAL_UPWARD && it.semantics == SemanticLabelType.FLOOR }
        .mapNotNull { runCatching { world(frame, it, Vector3(0f, 0f, 0f)).y }.getOrNull() }.filter { kotlin.math.abs(it) < 1.2f }
        .minByOrNull { kotlin.math.abs(it) }

    fun describe(): String =
        "${anchors.size} planes (${anchors.values.groupBy { "${it.planeOrientation}/${it.semantics}" }.mapValues { it.value.size }})"

    companion object {
        /** As [RoomScan.mark]: equal when the same planes were only told again. */
        fun mark(planes: List<PlaneAnchor>): Long {
            var all = planes.size.toLong()
            for (a in planes) all += ((RoomScan.mark(a.transform, a.vertices) * 31 + a.planeOrientation.ordinal) * 31 + a.semantics.ordinal) * -7046029254386353131L
            return all
        }

        /**
         * What the planes show of real surfaces, as triangles in [frame]'s space, nine floats each: every upright plane but
         * doors, windows and openings, and every level one facing up (floor, tables, beds). Nothing is made up between them.
         */
        fun triangles(planes: List<PlaneAnchor>, frame: Rigid): FloatArray {
            val out = Tris()
            for (a in planes) runCatching {
                val level = when (a.planeOrientation) { PlaneOrientation.HORIZONTAL_UPWARD -> true; PlaneOrientation.VERTICAL -> false; else -> return@runCatching }
                if (a.semantics in BARE) return@runCatching
                val t = a.transform; val o = t.position; val pts = FloatArray(a.vertices.size * 3); var k = 0
                for (v in a.vertices) { val r = t.quaternion.rotateVector(v); frame.at(o.x + r.x, o.y + r.y, o.z + r.z, pts, k); k += 3 }
                hull(pts, level, out)
            }.onFailure { Log.w(Kit.TAG, "walls: a plane unreadable: $it") }
            return out.result()
        }

        /** The level planes facing up, each with its outline, in [frame]'s space. */
        fun tops(planes: List<PlaneAnchor>, frame: Rigid): List<Top> = planes.mapNotNull { a ->
            runCatching {
                if (a.planeOrientation != PlaneOrientation.HORIZONTAL_UPWARD || a.semantics in BARE) return@runCatching null
                val t = a.transform; val o = t.position; val pts = FloatArray(a.vertices.size * 3); var k = 0; var y = 0f
                for (v in a.vertices) { val r = t.quaternion.rotateVector(v); frame.at(o.x + r.x, o.y + r.y, o.z + r.z, pts, k); y += pts[k + 1]; k += 3 }
                outline(pts)?.let { Top(y / a.vertices.size, it) }
            }.onFailure { Log.w(Kit.TAG, "walls: a plane's outline unreadable: $it") }.getOrNull()
        }

        /** The outline seen from above of a level patch's points, as x and z pairs: as they are told if that makes a simple polygon, else the convex one round them; null for none. */
        internal fun outline(p: FloatArray): FloatArray? {
            val n = p.size / 3; if (n < 3) return null
            val told = FloatArray(n * 2) { p[it / 2 * 3 + it % 2 * 2] }
            if (simple(told)) return told
            val out = Tris(); hull(p, true, out); val f = out.result(); if (f.isEmpty()) return null
            // The hull comes as a fan: its first corner, then one more with every triangle.
            val m = f.size / 9; val ring = FloatArray((m + 2) * 2); ring[0] = f[0]; ring[1] = f[2]; ring[2] = f[3]; ring[3] = f[5]
            for (i in 0 until m) { ring[(i + 2) * 2] = f[i * 9 + 6]; ring[(i + 2) * 2 + 1] = f[i * 9 + 8] }
            return ring
        }
        private fun simple(q: FloatArray): Boolean {
            val n = q.size / 2; if (n > 200) return false
            fun side(a: Int, b: Int, c: Int) = (q[b * 2] - q[a * 2]) * (q[c * 2 + 1] - q[a * 2 + 1]) - (q[b * 2 + 1] - q[a * 2 + 1]) * (q[c * 2] - q[a * 2])
            for (i in 0 until n) for (j in i + 2 until n) {
                if (i == 0 && j == n - 1) continue
                val b = i + 1; val d = (j + 1) % n
                if (side(i, b, j) * side(i, b, d) <= 0f && side(j, d, i) * side(j, d, b) <= 0f) return false
            }
            var area = 0f; for (i in 0 until n) { val j = (i + 1) % n; area += q[i * 2] * q[j * 2 + 1] - q[j * 2] * q[i * 2 + 1] }
            return kotlin.math.abs(area) > 0.02f
        }

        private val BARE = setOf(SemanticLabelType.DOOR, SemanticLabelType.WINDOW, SemanticLabelType.OPENING, SemanticLabelType.VIRTUAL_WALL, SemanticLabelType.CEILING, SemanticLabelType.HUMAN)

        /** The convex outline of a flat patch's points (three floats each) as a fan of triangles. [level]: seen from above, else from its side. */
        internal fun hull(p: FloatArray, level: Boolean, out: Tris) {
            val n = p.size / 3; if (n < 3) return
            var ax = 1f; var az = 0f
            if (!level) {
                var far = 0f
                for (i in 0 until n) for (j in 0 until i) { val x = p[i * 3] - p[j * 3]; val z = p[i * 3 + 2] - p[j * 3 + 2]; val d = x * x + z * z; if (d > far) { far = d; ax = x; az = z } }
                val l = kotlin.math.sqrt(ax * ax + az * az); if (l < 0.05f) return; ax /= l; az /= l
            }
            fun u(i: Int) = p[i * 3] * ax + p[i * 3 + 2] * az
            fun v(i: Int) = if (level) p[i * 3 + 2] else p[i * 3 + 1]
            fun left(a: Int, b: Int, c: Int) = (u(b) - u(a)) * (v(c) - v(a)) - (v(b) - v(a)) * (u(c) - u(a))
            val order = (0 until n).sortedWith(compareBy({ u(it) }, { v(it) }))
            val ring = ArrayList<Int>()
            for (half in listOf(order, order.reversed())) {
                val from = ring.size
                for (i in half) { while (ring.size - from >= 2 && left(ring[ring.size - 2], ring[ring.size - 1], i) <= 0f) ring.removeAt(ring.size - 1); ring += i }
                ring.removeAt(ring.size - 1)
            }
            for (i in 1 until ring.size - 1) out.tri(p, ring[0], ring[i], ring[i + 1])
        }
    }
}
