package com.jamesashley.expedition.kit.platform

import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.jamesashley.expedition.kit.Kit
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.lifecycle.Cancellable
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.sense.base.AnchorUpdate
import com.pico.spatial.sense.mesh.MeshAnchor
import com.pico.spatial.sense.mesh.MeshTrackingManager
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * The headset's mesh of the room (MeshTrackingManager), for "Outside"'s point cloud. Modelled on monsters-pico's
 * RoomMesh (proven on a PICO 4 Ultra by off-the-page, 2026-12-04; the emulator eyrie_62 gives its virtual bedroom as
 * about 67,500 triangles). Waits for [SPATIAL_PERMISSION] the way [Walls] does. Only collects anchors; [triangles]
 * reads them when asked.
 */
class RoomScan(private val context: Context) {
    private val anchors = ConcurrentHashMap<UUID, MeshAnchor>()
    private var sub: Cancellable? = null
    private val main = Handler(Looper.getMainLooper())
    private var started = false
    private var heard = false

    /** Goes up with every piece that comes, changes or goes. */
    @Volatile var changes = 0
        private set

    fun start() {
        if (started) return
        if (context.checkSelfPermission(SPATIAL_PERMISSION) != PackageManager.PERMISSION_GRANTED) {
            main.postDelayed({ start() }, 500) // a player's first launch: they are just answering the question
            return
        }
        started = true
        runCatching {
            // Subscribe first, then start: updates before start can be lost.
            sub = MeshTrackingManager.subscribeAnchorUpdate { u ->
                if (u.event == AnchorUpdate.Event.REMOVED) anchors.remove(u.anchor.anchorUUID) else anchors[u.anchor.anchorUUID] = u.anchor
                changes++
                if (!heard) { heard = true; Log.i(Kit.TAG, "room scan: the first mesh piece has arrived (${u.event})") }
            }
            MeshTrackingManager.start()
        }.onSuccess { Log.i(Kit.TAG, "room scan: mesh tracking ${runCatching { MeshTrackingManager.state }.getOrNull()}") }
            .onFailure { Log.w(Kit.TAG, "room scan: no mesh tracking ($it)") }
    }

    fun stop() {
        main.removeCallbacksAndMessages(null)
        sub?.cancel(); sub = null
        if (started) runCatching { MeshTrackingManager.stop() }
        started = false
    }

    /** The pieces now. Cheap: they are finished objects, so [triangles] can read them on another thread. */
    fun pieces(): List<MeshAnchor> = anchors.values.toList()

    companion object {
        /** One number for all that [pieces] hold: equal when the same room was only told again. Reads finished lists, makes nothing. */
        fun mark(pieces: List<MeshAnchor>): Long {
            var all = pieces.size.toLong()
            for (a in pieces) {
                var h = mark(a.transform, a.vertices); val ix = a.indices
                for (i in ix.indices) h = h * 31 + ix[i]
                all += h * -7046029254386353131L // a sum: the pieces come in no order
            }
            return all
        }
        fun mark(t: com.pico.spatial.core.math.Transform, points: List<Vector3>): Long {
            val o = t.position; val q = t.quaternion
            var h = o.hashCode() * 31L + q.hashCode()
            for (i in points.indices) { val v = points[i]; h = ((h * 31 + v.x.toRawBits()) * 31 + v.y.toRawBits()) * 31 + v.z.toRawBits() }
            return h
        }

        /** All the pieces' triangles in [frame]'s space, nine floats each. Off the main thread: a room is some 100,000 numbers. */
        fun triangles(pieces: List<MeshAnchor>, frame: Rigid): FloatArray {
            val out = Tris()
            for (a in pieces) runCatching {
                val pose = a.transform; val o = pose.position; val q = pose.quaternion
                val verts = a.vertices; val pos = FloatArray(verts.size * 3); var k = 0
                for (v in verts) { val r = q.rotateVector(v); frame.at(o.x + r.x, o.y + r.y, o.z + r.z, pos, k); k += 3 }
                val n = verts.size; var ia = 0; var ib = 0; var c = 0
                for (i in a.indices) {
                    when (c) { 0 -> ia = i; 1 -> ib = i; else -> if (ia in 0 until n && ib in 0 until n && i in 0 until n) out.tri(pos, ia, ib, i) }
                    c = (c + 1) % 3
                }
            }.onFailure { Log.w(Kit.TAG, "room scan: a piece unreadable: $it") }
            return out.result()
        }
    }
}

/** How a space lies in another: read once on the main thread ([of]), then used anywhere without the SDK. */
class Rigid(private val o: Vector3, private val x: Vector3, private val y: Vector3, private val z: Vector3) {
    fun at(px: Float, py: Float, pz: Float, out: FloatArray, k: Int) {
        out[k] = o.x + x.x * px + y.x * py + z.x * pz
        out[k + 1] = o.y + x.y * px + y.y * py + z.y * pz
        out[k + 2] = o.z + x.z * px + y.z * py + z.z * pz
    }
    companion object {
        /** The tracking space as [frame] sees it. */
        fun of(frame: Entity): Rigid {
            val o = frame.convertPositionFrom(Vector3(0f, 0f, 0f), null)
            fun axis(x: Float, y: Float, z: Float): Vector3 { val p = frame.convertPositionFrom(Vector3(x, y, z), null); return Vector3(p.x - o.x, p.y - o.y, p.z - o.z) }
            return Rigid(o, axis(1f, 0f, 0f), axis(0f, 1f, 0f), axis(0f, 0f, 1f))
        }
    }
}

/** Triangles, nine floats each, in a growable array. */
class Tris {
    private var v = FloatArray(9 * 1024); private var n = 0
    fun tri(p: FloatArray, a: Int, b: Int, c: Int) {
        if (n + 9 > v.size) v = v.copyOf(v.size * 2)
        for (i in 0..2) { v[n + i] = p[a * 3 + i]; v[n + 3 + i] = p[b * 3 + i]; v[n + 6 + i] = p[c * 3 + i] }
        n += 9
    }
    fun add(t: FloatArray) { while (n + t.size > v.size) v = v.copyOf(v.size * 2); t.copyInto(v, n); n += t.size }
    fun result(): FloatArray = v.copyOf(n)
}
