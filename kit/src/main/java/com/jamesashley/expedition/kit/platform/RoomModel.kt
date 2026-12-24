package com.jamesashley.expedition.kit.platform

import android.util.Log
import com.pico.spatial.core.math.Vector3
import kotlin.math.cbrt
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

/** Triangles, nine floats each, in a growable array: the stand-in room's walls and furniture. */
class Soup {
    private var v = FloatArray(9 * 256)
    private var n = 0

    fun tri(a: Vector3, b: Vector3, c: Vector3) {
        if (n + 9 > v.size) v = v.copyOf(v.size * 2)
        v[n] = a.x; v[n + 1] = a.y; v[n + 2] = a.z
        v[n + 3] = b.x; v[n + 4] = b.y; v[n + 5] = b.z
        v[n + 6] = c.x; v[n + 7] = c.y; v[n + 8] = c.z
        n += 9
    }

    fun quad(a: Vector3, b: Vector3, c: Vector3, d: Vector3) { tri(a, b, c); tri(a, c, d) }

    /** A box standing on y = [y0], centred on ([cx], [cz]), half-sizes [hx] and [hz], [h] tall (five faces: no bottom). */
    fun box(cx: Float, y0: Float, cz: Float, hx: Float, h: Float, hz: Float) {
        val x0 = cx - hx; val x1 = cx + hx; val z0 = cz - hz; val z1 = cz + hz; val y1 = y0 + h
        fun p(x: Float, y: Float, z: Float) = Vector3(x, y, z)
        quad(p(x0, y0, z0), p(x1, y0, z0), p(x1, y1, z0), p(x0, y1, z0))
        quad(p(x0, y0, z1), p(x1, y0, z1), p(x1, y1, z1), p(x0, y1, z1))
        quad(p(x0, y0, z0), p(x0, y0, z1), p(x0, y1, z1), p(x0, y1, z0))
        quad(p(x1, y0, z0), p(x1, y0, z1), p(x1, y1, z1), p(x1, y1, z0))
        quad(p(x0, y1, z0), p(x1, y1, z0), p(x1, y1, z1), p(x0, y1, z1))
    }

    fun result(): FloatArray = v.copyOf(n)
}

/** The three ways to get a room's triangles when there is no scan mesh. */
object Rooms {
    /** A 4 x 4 x 2.6 m room round the player (x and z from -2 to 2) with a sofa, a table, a shelf and a crate. */
    fun virtual(): FloatArray {
        val s = Soup()
        fun p(x: Float, y: Float, z: Float) = Vector3(x, y, z)
        val h = 2.6f
        s.quad(p(-2f, 0f, -2f), p(2f, 0f, -2f), p(2f, 0f, 2f), p(-2f, 0f, 2f))
        s.quad(p(-2f, h, -2f), p(2f, h, -2f), p(2f, h, 2f), p(-2f, h, 2f))
        s.quad(p(-2f, 0f, -2f), p(2f, 0f, -2f), p(2f, h, -2f), p(-2f, h, -2f))
        s.quad(p(-2f, 0f, 2f), p(2f, 0f, 2f), p(2f, h, 2f), p(-2f, h, 2f))
        s.quad(p(-2f, 0f, -2f), p(-2f, 0f, 2f), p(-2f, h, 2f), p(-2f, h, -2f))
        s.quad(p(2f, 0f, -2f), p(2f, 0f, 2f), p(2f, h, 2f), p(2f, h, -2f))
        s.box(0.3f, 0f, 1.5f, 0.9f, 0.8f, 0.4f)     // sofa behind the player
        s.box(1.35f, 0f, -1.2f, 0.45f, 0.75f, 0.3f) // table
        s.box(-1.8f, 0f, -0.8f, 0.2f, 1.9f, 0.45f)  // shelf on the left wall
        s.box(-1.1f, 0f, -1.5f, 0.25f, 0.5f, 0.25f) // crate
        return s.result()
    }

    /** The real walls ([WallSpan], heights above the floor) with a floor and a ceiling closed over their footprint; null if too small. */
    fun fromSpans(spans: List<WallSpan>, floorY: Float): FloatArray? {
        if (spans.isEmpty()) return null
        val s = Soup()
        var x0 = Float.MAX_VALUE; var x1 = -Float.MAX_VALUE; var z0 = Float.MAX_VALUE; var z1 = -Float.MAX_VALUE
        var top = floorY + 2.2f
        for (w in spans) {
            val hw = w.width / 2
            val ax = w.along.x * hw; val az = w.along.z * hw
            val y0 = w.base.y + floorY
            val a = Vector3(w.base.x - ax, y0, w.base.z - az); val b = Vector3(w.base.x + ax, y0, w.base.z + az)
            s.quad(a, b, Vector3(b.x, y0 + w.height, b.z), Vector3(a.x, y0 + w.height, a.z))
            x0 = min(x0, min(a.x, b.x)); x1 = max(x1, max(a.x, b.x)); z0 = min(z0, min(a.z, b.z)); z1 = max(z1, max(a.z, b.z))
            top = max(top, y0 + w.height)
        }
        if (x1 - x0 < 1.5f || z1 - z0 < 1.5f) return null
        s.quad(Vector3(x0, floorY, z0), Vector3(x1, floorY, z0), Vector3(x1, floorY, z1), Vector3(x0, floorY, z1))
        s.quad(Vector3(x0, top, z0), Vector3(x1, top, z0), Vector3(x1, top, z1), Vector3(x0, top, z1))
        return s.result()
    }
}

/**
 * The room as surface samples: [far] points with normals, area-weighted over the triangles ([tris], nine floats each),
 * and a coarse grid (cells about [cs] metres) for asking what lies near a spot. Built off the main thread (pure).
 * With [eye], the surfaces within [NEAR] metres of it are sampled about every 2 cm instead ([DENSE] a square metre).
 * [source] says where the triangles came from ("scan mesh", "wall planes", "scan mesh and planes", "virtual room").
 */
class RoomData(val tris: FloatArray, val source: String, private val far: Int = 40000, private val eye: Vector3? = null) {
    /** How many samples there are. */
    var n = 0
        private set
    var pos = FloatArray(far * 3)
        private set
    var nrm = FloatArray(far * 3)
        private set
    val triangleCount = tris.size / 9

    // Bounds of everything, and the "usual" extent (outliers cut) the probes may fly in.
    var minX = Float.MAX_VALUE; var minY = Float.MAX_VALUE; var minZ = Float.MAX_VALUE
    var maxX = -Float.MAX_VALUE; var maxY = -Float.MAX_VALUE; var maxZ = -Float.MAX_VALUE
    var loX = 0f; var hiX = 0f; var loZ = 0f; var hiZ = 0f
    var floorY = 0f; var ceilY = 2.6f
    var area = 0f

    // The grid.
    var cs = 0.2f
    var nx = 1; var ny = 1; var nz = 1
    private var ox = 0f; private var oy = 0f; private var oz = 0f
    lateinit var cellStart: IntArray
    lateinit var cellIds: IntArray
    /** The distance [nearest] found. */
    var lastD = 0f

    init {
        sample(tris)
        bounds()
        grid()
    }

    private fun sample(t: FloatArray) {
        val count = t.size / 9
        val cum = DoubleArray(count)
        var total = 0.0
        for (i in 0 until count) { total += areaOf(t, i * 9); cum[i] = total }
        area = total.toFloat()
        require(count > 0 && total > 0.5) { "no surface" }
        val rnd = Random(11)
        scatter(t, cum, far, 0f, rnd)
        val e = eye ?: run { pos = pos.copyOf(n * 3); nrm = nrm.copyOf(n * 3); return }
        // Close to the player, more: over the triangles that come near, cut small first, or most of a floor would be tried in vain.
        val small = Tris()
        for (i in 0 until count) cut(t, i * 9, e, small, 0)
        val c = small.result(); val m = c.size / 9; if (m == 0) { pos = pos.copyOf(n * 3); nrm = nrm.copyOf(n * 3); return }
        val sums = DoubleArray(m); total = 0.0
        for (i in 0 until m) { total += areaOf(c, i * 9); sums[i] = total }
        if (total > 0.0) scatter(c, sums, (total * DENSE).toInt().coerceAtMost(TRIES), NEAR, rnd)
        pos = pos.copyOf(n * 3); nrm = nrm.copyOf(n * 3)
    }

    private fun areaOf(t: FloatArray, o: Int): Double {
        val ux = t[o + 3] - t[o]; val uy = t[o + 4] - t[o + 1]; val uz = t[o + 5] - t[o + 2]
        val vx = t[o + 6] - t[o]; val vy = t[o + 7] - t[o + 1]; val vz = t[o + 8] - t[o + 2]
        val cx = uy * vz - uz * vy; val cy = uz * vx - ux * vz; val cz = ux * vy - uy * vx
        val a = 0.5 * sqrt((cx * cx + cy * cy + cz * cz).toDouble())
        return if (a.isFinite()) a else 0.0
    }
    private fun reaches(t: FloatArray, o: Int, e: Vector3): Boolean {
        fun off(k: Int, v: Float): Float { val lo = min(t[o + k], min(t[o + 3 + k], t[o + 6 + k])); val hi = max(t[o + k], max(t[o + 3 + k], t[o + 6 + k])); return if (v < lo) lo - v else if (v > hi) v - hi else 0f }
        val x = off(0, e.x); val y = off(1, e.y); val z = off(2, e.z)
        return x * x + y * y + z * z < NEAR * NEAR
    }

    /** Puts what of a triangle comes near [e] in [out], in pieces no longer than about half a metre. */
    private fun cut(t: FloatArray, o: Int, e: Vector3, out: Tris, deep: Int) {
        if (!reaches(t, o, e)) return
        fun edge(a: Int, b: Int): Float { val x = t[o + a] - t[o + b]; val y = t[o + a + 1] - t[o + b + 1]; val z = t[o + a + 2] - t[o + b + 2]; return x * x + y * y + z * z }
        if (deep >= 7 || max(edge(0, 3), max(edge(3, 6), edge(6, 0))) < 0.25f) { out.add(if (t.size == 9) t else t.copyOfRange(o, o + 9)); return }
        fun mid(a: Int, b: Int) = FloatArray(3) { (t[o + a + it] + t[o + b + it]) / 2 }
        val p = t.copyOfRange(o, o + 3); val q = t.copyOfRange(o + 3, o + 6); val r = t.copyOfRange(o + 6, o + 9)
        val pq = mid(0, 3); val qr = mid(3, 6); val rp = mid(6, 0)
        cut(p + pq + rp, 0, e, out, deep + 1); cut(pq + q + qr, 0, e, out, deep + 1); cut(rp + qr + r, 0, e, out, deep + 1); cut(pq + qr + rp, 0, e, out, deep + 1)
    }

    /** [tries] points over the triangles of [t], by area ([cum]: summed up); with [within] only those that near the [eye] are kept. */
    private fun scatter(t: FloatArray, cum: DoubleArray, tries: Int, within: Float, rnd: Random) {
        val total = cum[cum.size - 1]
        for (i in 0 until tries) {
            val r = rnd.nextDouble() * total
            var lo = 0; var hi = cum.size - 1
            while (lo < hi) { val mid = (lo + hi) ushr 1; if (cum[mid] < r) lo = mid + 1 else hi = mid }
            val o = lo * 9
            var a = rnd.nextFloat(); var b = rnd.nextFloat()
            if (a + b > 1f) { a = 1f - a; b = 1f - b }
            val c = 1f - a - b
            val x = t[o] * c + t[o + 3] * a + t[o + 6] * b; val y = t[o + 1] * c + t[o + 4] * a + t[o + 7] * b; val z = t[o + 2] * c + t[o + 5] * a + t[o + 8] * b
            if (within > 0f) { val dx = x - eye!!.x; val dy = y - eye.y; val dz = z - eye.z; if (dx * dx + dy * dy + dz * dz > within * within) continue }
            if (n * 3 + 3 > pos.size) { pos = pos.copyOf(pos.size * 2); nrm = nrm.copyOf(nrm.size * 2) }
            val k = n * 3; n++
            pos[k] = x; pos[k + 1] = y; pos[k + 2] = z
            val ux = t[o + 3] - t[o]; val uy = t[o + 4] - t[o + 1]; val uz = t[o + 5] - t[o + 2]
            val vx = t[o + 6] - t[o]; val vy = t[o + 7] - t[o + 1]; val vz = t[o + 8] - t[o + 2]
            val nx0 = uy * vz - uz * vy; val ny0 = uz * vx - ux * vz; val nz0 = ux * vy - uy * vx
            val l = sqrt(nx0 * nx0 + ny0 * ny0 + nz0 * nz0)
            if (l < 1e-9f) { nrm[k] = 0f; nrm[k + 1] = 1f; nrm[k + 2] = 0f } else { nrm[k] = nx0 / l; nrm[k + 1] = ny0 / l; nrm[k + 2] = nz0 / l }
        }
    }

    private fun bounds() {
        for (i in 0 until n) {
            val x = pos[i * 3]; val y = pos[i * 3 + 1]; val z = pos[i * 3 + 2]
            if (x < minX) minX = x; if (x > maxX) maxX = x
            if (y < minY) minY = y; if (y > maxY) maxY = y
            if (z < minZ) minZ = z; if (z > maxZ) maxZ = z
        }
        fun pct(off: Int, q: Float): Float {
            val a = FloatArray(n) { pos[it * 3 + off] }
            a.sort()
            return a[(q * (n - 1)).toInt().coerceIn(0, n - 1)]
        }
        loX = pct(0, 0.01f); hiX = pct(0, 0.99f); loZ = pct(2, 0.01f); hiZ = pct(2, 0.99f)
        floorY = pct(1, 0.02f); ceilY = pct(1, 0.98f)
        if (ceilY - floorY < 1.6f) ceilY = floorY + 2.4f
    }

    private fun grid() {
        var c = if (eye == null) 0.4f else 0.2f
        val w = maxX - minX + 0.02f; val h = maxY - minY + 0.02f; val d = maxZ - minZ + 0.02f
        while ((w / c + 1) * (h / c + 1) * (d / c + 1) > 250_000f) c *= 1.25f
        cs = c
        ox = minX - 0.01f; oy = minY - 0.01f; oz = minZ - 0.01f
        nx = (w / c).toInt() + 1; ny = (h / c).toInt() + 1; nz = (d / c).toInt() + 1
        val cells = nx * ny * nz
        val start = IntArray(cells + 1)
        val of = IntArray(n)
        for (i in 0 until n) {
            val cell = cellOf(pos[i * 3], pos[i * 3 + 1], pos[i * 3 + 2])
            of[i] = cell; start[cell + 1]++
        }
        for (k in 0 until cells) start[k + 1] += start[k]
        val fill = start.copyOf(cells)
        val ids = IntArray(n)
        for (i in 0 until n) ids[fill[of[i]]++] = i
        cellStart = start; cellIds = ids
    }

    fun cx(x: Float) = ((x - ox) / cs).toInt().coerceIn(0, nx - 1)
    fun cy(y: Float) = ((y - oy) / cs).toInt().coerceIn(0, ny - 1)
    fun cz(z: Float) = ((z - oz) / cs).toInt().coerceIn(0, nz - 1)
    private fun cellOf(x: Float, y: Float, z: Float) = (cz(z) * ny + cy(y)) * nx + cx(x)

    /** Calls [f] with the id of every sample in the grid cells that touch the cube of half-size [r] round the spot. */
    inline fun forNear(x: Float, y: Float, z: Float, r: Float, f: (Int) -> Unit) {
        val x0 = cx(x - r); val x1 = cx(x + r); val y0 = cy(y - r); val y1 = cy(y + r); val z0 = cz(z - r); val z1 = cz(z + r)
        for (iz in z0..z1) for (iy in y0..y1) for (ix in x0..x1) {
            val cell = (iz * ny + iy) * nx + ix
            for (k in cellStart[cell] until cellStart[cell + 1]) f(cellIds[k])
        }
    }

    /** The nearest sample within [r] of the spot (its distance in [lastD]), or -1. */
    fun nearest(x: Float, y: Float, z: Float, r: Float): Int {
        var best = -1; var bd = r * r
        forNear(x, y, z, r) { id ->
            val dx = pos[id * 3] - x; val dy = pos[id * 3 + 1] - y; val dz = pos[id * 3 + 2] - z
            val d = dx * dx + dy * dy + dz * dz
            if (d < bd) { bd = d; best = id }
        }
        lastD = sqrt(bd)
        return best
    }

    fun hasPointWithin(x: Float, y: Float, z: Float, r: Float): Boolean = nearest(x, y, z, r) >= 0

    /** Whether the straight line a to b keeps [r] clear of every sample. */
    fun segmentClear(a: Vector3, b: Vector3, r: Float): Boolean {
        val dx = b.x - a.x; val dy = b.y - a.y; val dz = b.z - a.z
        val len = sqrt(dx * dx + dy * dy + dz * dz)
        val steps = max(2, (len / 0.15f).toInt())
        for (i in 1..steps) {
            val k = i.toFloat() / steps
            if (hasPointWithin(a.x + dx * k, a.y + dy * k, a.z + dz * k, r)) return false
        }
        return true
    }

    val extent get() = max(hiX - loX, hiZ - loZ)
    fun volumeCell() = cbrt((nx * ny * nz).toFloat())

    companion object {
        /** Within this of the eye the samples are dense: about so many a square metre, from no more than so many tries. */
        const val NEAR = 1.6f; const val DENSE = 2500f; private const val TRIES = 400_000
        /** Square metres of [tris] that come within [NEAR] of [eye]: whether a new scan is worth a new room. */
        fun nearArea(tris: FloatArray, eye: Vector3): Float {
            var a = 0f
            for (o in 0..tris.size - 9 step 9) {
                val x = (tris[o] + tris[o + 3] + tris[o + 6]) / 3 - eye.x; val y = (tris[o + 1] + tris[o + 4] + tris[o + 7]) / 3 - eye.y; val z = (tris[o + 2] + tris[o + 5] + tris[o + 8]) / 3 - eye.z
                if (x * x + y * y + z * z > 4f * NEAR * NEAR) continue
                val ux = tris[o + 3] - tris[o]; val uy = tris[o + 4] - tris[o + 1]; val uz = tris[o + 5] - tris[o + 2]
                val vx = tris[o + 6] - tris[o]; val vy = tris[o + 7] - tris[o + 1]; val vz = tris[o + 8] - tris[o + 2]
                val cx = uy * vz - uz * vy; val cy = uz * vx - ux * vz; val cz = ux * vy - uy * vx
                a += 0.5f * sqrt(cx * cx + cy * cy + cz * cz)
            }
            return a
        }
    }
}

/**
 * The real room as well as it is known: the scan mesh and the detected planes together, whichever there are. Nothing is
 * decided for good: it looks again whenever pieces have come or changed, or the player has moved, and takes the new room
 * if it differs. Call [start] once and [poll] each frame; [room] and [ground] are null until something real is known, and
 * [version] counts the changes. The main thread only copies lists; everything else runs on a worker thread.
 */
class RoomSource(private val ctx: com.jamesashley.expedition.kit.SceneContext, private val samples: Int = 40000) {
    var room: RoomData? = null
        private set
    /** Where things could stand, round where the player was when it was made. */
    var ground: Ground? = null
        private set
    var version = 0
        private set
    private class Next(val room: RoomData, val ground: Ground, val near: Float)
    private val scan = RoomScan(ctx.context)
    @Volatile private var pending: Next? = null
    @Volatile private var building = false
    @Volatile private var same = false
    private var clock = 0f; private var wait = FIRST; private var fewer = 0
    private var scans = 0; private var planes = 0
    private var near = 0f; private var polls = 0; private var polled = 0f
    /** What the pieces were when a room was last made of them or found no better. Worker only. */
    private var known = 0L
    /** Looks at the pieces since the start, and those that found the very same ones. */
    @Volatile private var looks = 0
    @Volatile private var again = 0
    /** The slowest look since the last report: all of it, what of that this thread was really running, and its slowest part. */
    private var longest = 0L; private var ran = 0L; private var slowest = ""
    /** One worker for all rooms: starting a thread for each cost the frame it was started in. */
    private var worker: java.util.concurrent.ExecutorService? = null

    fun start() {
        if (worker == null) worker = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "room").apply { priority = Thread.MIN_PRIORITY; isDaemon = true } }
        // Loads the classes a look needs before the first frame that needs them.
        worker?.execute { runCatching { RoomScan.triangles(emptyList(), Rigid(Vector3(0f, 0f, 0f), Vector3(1f, 0f, 0f), Vector3(0f, 1f, 0f), Vector3(0f, 0f, 1f))) } }
        scan.start()
    }
    fun stop() { scan.stop(); worker?.shutdownNow(); worker = null }

    /** True on the frame a better room is taken. */
    fun poll(dt: Float): Boolean {
        val c0 = android.os.Debug.threadCpuTimeNanos(); val t0 = System.nanoTime(); lapAt = t0; lapMost = 0
        val r = look(dt); lap("the rest")
        val all = System.nanoTime() - t0
        if (all > longest) { longest = all; ran = android.os.Debug.threadCpuTimeNanos() - c0; slowest = lapOf }
        polls++; polled += dt
        // Written by the worker: putting such a line together costs more than the look it tells of.
        if (polled >= 30f) {
            val l = longest; val c = ran; val w = slowest; val n = polls; longest = 0; polls = 0; polled = 0f
            worker?.execute { Log.i(TAG, "room: worst look %.2f ms on the main thread in $n frames, %.2f of it running, most in $w; $again of $looks looks so far found the same pieces".format(l / 1e6, c / 1e6)) }
        }
        return r
    }

    private var lapAt = 0L; private var lapMost = 0L; private var lapOf = ""
    private fun lap(what: String) { val t = System.nanoTime(); if (t - lapAt >= lapMost) { lapMost = t - lapAt; lapOf = what }; lapAt = t }

    private fun look(dt: Float): Boolean {
        pending?.let { p ->
            pending = null; room = p.room; ground = p.ground; near = p.near; version++; wait = FIRST; fewer = 0
            lap("taking the new room")
            return true
        }
        clock += dt
        if (building) return false
        if (same) { same = false; wait = (wait * 1.7f).coerceAtMost(SLOWEST); clock = 0f; return false }
        val e = ctx.eye; val g = ground
        val moved = g != null && (kotlin.math.hypot(e.x - g.ex, e.z - g.ez) > MOVED || kotlin.math.abs(e.y - g.ey) > ROSE)
        if (clock < (if (moved) 1f else wait)) return false
        val sc = scan.changes; val wc = ctx.walls.changes
        if (sc == scans && wc == planes && !moved) return false
        clock = 0f; scans = sc; planes = wc
        val pieces = scan.pieces(); val flats = ctx.walls.planes(); lap("listing the pieces")
        if (pieces.isEmpty() && flats.isEmpty()) return false
        val frame = runCatching { Rigid.of(ctx.root) }.getOrNull() ?: return false
        lap("asking where the root is")
        val work = worker ?: return false
        building = true
        val had = near; val old = room?.source; val level = g?.levelArea ?: 0f; val flat = g?.faces?.size ?: 0
        work.execute {
            try {
                val t0 = System.nanoTime(); looks++
                // The same room told again: making it anew left 20 MB of garbage every 12 s, and the collector takes its time from the frames.
                val mark = RoomScan.mark(pieces) * 31 + Walls.mark(flats)
                if (!moved && mark == known) { again++; same = true; return@execute }
                val mesh = RoomScan.triangles(pieces, frame); val sheets = Walls.triangles(flats, frame)
                val source = if (mesh.isEmpty()) "wall planes" else if (sheets.isEmpty()) "scan mesh" else "scan mesh and planes"
                val tris = if (mesh.isEmpty()) sheets else if (sheets.isEmpty()) mesh else mesh + sheets
                val now = RoomData.nearArea(tris, e)
                val gr = Ground(tris, e.x, e.y, e.z).also { it.tops = Walls.tops(flats, frame) }
                // A table alone is a small part of a room's area: what is level in reach counts for itself.
                val alike = source == old && kotlin.math.abs(now - had) < 0.03f * had && kotlin.math.abs(gr.levelArea - level) < 0.02f + 0.05f * level && gr.faces.size == flat
                // Much less than before is a scan in the middle of being redone, unless it stays so.
                val less = source == old && now < 0.6f * had && ++fewer < 4
                // One that is taken for unfinished counts anew each time.
                known = if (less && !moved) 0L else mark
                if (tris.size < 9 || (!moved && (alike || less))) same = true
                else {
                    val r = RoomData(tris, source, samples, e)
                    Log.i(TAG, "room: now from $source (${r.triangleCount} triangles, ${r.n} samples, %.1f m2 near, floor %.2f, ceiling %.2f; level in reach %.2f m2, ${gr.faces.size} flat walls near), made in %.0f ms".format(now, r.floorY, r.ceilY, gr.levelArea, (System.nanoTime() - t0) / 1e6))
                    pending = Next(r, gr, now)
                }
            } catch (t: Throwable) { Log.w(TAG, "room: unusable ($t)"); same = true } finally { building = false }
        }
        lap("handing it to the worker")
        return false
    }

    private companion object {
        val TAG get() = com.jamesashley.expedition.kit.Kit.TAG
        /** Seconds between looks while the room is still changing, and once it no longer does. */
        const val FIRST = 0.4f; const val SLOWEST = 12f
        /** How far the player's eye goes, level and up or down, before the room is made anew round it. */
        const val MOVED = 0.5f; const val ROSE = 0.3f
    }
}
