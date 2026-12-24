package com.jamesashley.expedition.play

import android.util.Log
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.platform.RoomData
import com.jamesashley.expedition.kit.platform.RoomSource
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Spot
import com.jamesashley.expedition.sim.Surfaces
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * The real room behind the simulation's [Surfaces] (ADR-0004). Started at the title, polled every frame. Invented
 * surfaces (the whole made-up room, and the floor and ceiling the kit closes over the wall planes) answer nothing.
 * Main thread only.
 */
class RoomSurfaces(private val ctx: SceneContext) : Surfaces {
    private var room: RoomSource? = null
    private var said = ""
    private var begun = 0f
    /** Samples within reach of [several]'s question, and their squared distances. */
    private var ids = IntArray(4096)
    private var far = FloatArray(4096)

    /** Starts the scan. The kit samples its first room on this thread (about 0.14 s): call it while a scene loads. */
    fun start() {
        begun = ctx.time
        val r = RoomSource(ctx)
        runCatching { r.start() }.onSuccess { room = r }
            .onFailure { Log.w(Kit.TAG, "surfaces: no room ($it)"); runCatching { r.stop() } }
        say()
    }
    /** Takes a better room when one has been sampled (on the kit's worker thread). */
    fun poll(dt: Float) { val r = room ?: return; r.poll(dt); say() }
    /** Waits for the scan mesh, the only source with tops to stand on, but no later than [WAIT] s after [start]. */
    suspend fun settle() {
        while (room != null && source != SCAN && ctx.time - begun < WAIT) kotlinx.coroutines.delay(50)
        Log.i(Kit.TAG, "surfaces: the climb starts on $source, %.1f s after the scan began".format(ctx.time - begun))
    }
    fun stop() { room?.stop(); room = null }

    override val source: String get() = room?.room?.source ?: "none"

    private fun say() {
        if (source == said) return
        said = source
        Log.i(Kit.TAG, "surfaces: from $said" + if (real() == null) " (nothing real to tie to)" else "")
    }

    private fun real(): RoomData? = room?.room?.takeIf { it.source != MADE_UP }

    override fun near(p: P3, r: Float): Spot? {
        val d = real() ?: return null
        val id = closest(d, p.x, p.y, p.z, r + ASIDE)
        if (id < 0) return null
        val s = lay(d, id, p)
        return if (s.at.to(p) <= r) s else null
    }

    override fun several(p: P3, r: Float, n: Int): List<Spot> {
        val d = real() ?: return emptyList()
        val first = near(p, r) ?: return emptyList()
        val out = ArrayList<Spot>(n); out += first
        val walls = d.source == WALLS
        var count = 0
        d.forNear(p.x, p.y, p.z, r) { id ->
            val o = id * 3
            val x = d.pos[o] - p.x; val y = d.pos[o + 1] - p.y; val z = d.pos[o + 2] - p.z
            val q = x * x + y * y + z * z
            if (q <= r * r && !(walls && level(d, id))) {
                if (count == ids.size) { ids = ids.copyOf(count * 2); far = far.copyOf(count * 2) }
                ids[count] = id; far[count] = q; count++
            }
        }
        // Samples lie on the triangles, so they need no projecting; on one flat wall projecting would give one spot n times.
        val apart = (r * SPREAD).coerceIn(0.04f, 0.10f)
        while (out.size < n) {
            var best = -1; var bd = Float.MAX_VALUE
            for (i in 0 until count) if (far[i] < bd && clear(d, ids[i], out, apart)) { bd = far[i]; best = ids[i] }
            if (best < 0) break
            out += turned(d, best, P3(d.pos[best * 3], d.pos[best * 3 + 1], d.pos[best * 3 + 2]), ctx.eye.x, ctx.eye.y, ctx.eye.z)
        }
        return out
    }

    private fun clear(d: RoomData, id: Int, from: List<Spot>, apart: Float): Boolean {
        val x = d.pos[id * 3]; val y = d.pos[id * 3 + 1]; val z = d.pos[id * 3 + 2]
        for (i in from.indices) {
            val a = from[i].at; val dx = a.x - x; val dy = a.y - y; val dz = a.z - z
            if (dx * dx + dy * dy + dz * dz < apart * apart) return false
        }
        return true
    }

    override fun along(eye: P3, look: P3, max: Float): Spot? {
        val d = real() ?: return null
        var t = START
        while (t <= max + STEP) {
            val id = closest(d, eye.x + look.x * t, eye.y + look.y * t, eye.z + look.z * t, SEEK)
            val h = if (id < 0) Float.NaN else cut(d, id, eye, look)
            // Beyond the next step: a nearer surface may still come first. NaN fails every comparison.
            if (h >= START && h <= max && h <= t + STEP) {
                val x = eye.x + look.x * h; val y = eye.y + look.y * h; val z = eye.z + look.z * h
                // Asked again at the hit: nothing there means the plane ran on past its surface's edge.
                val at = closest(d, x, y, z, ON)
                if (at >= 0) {
                    val h2 = cut(d, at, eye, look)
                    val hit = if (abs(h2 - h) <= ON && h2 <= max) h2 else h
                    return turned(d, at, P3(eye.x + look.x * hit, eye.y + look.y * hit, eye.z + look.z * hit), eye.x, eye.y, eye.z)
                }
            }
            t += STEP
        }
        return null
    }

    /** How far along the line it meets the plane of sample [id]; NaN when it only skims it. */
    private fun cut(d: RoomData, id: Int, eye: P3, look: P3): Float {
        val o = id * 3
        val nx = d.nrm[o]; val ny = d.nrm[o + 1]; val nz = d.nrm[o + 2]
        val toward = look.x * nx + look.y * ny + look.z * nz
        if (abs(toward) < SKIM) return Float.NaN
        return ((d.pos[o] - eye.x) * nx + (d.pos[o + 1] - eye.y) * ny + (d.pos[o + 2] - eye.z) * nz) / toward
    }

    /** The nearest sample that is a real surface, or -1. */
    private fun closest(d: RoomData, x: Float, y: Float, z: Float, r: Float): Int {
        if (d.source != WALLS) return d.nearest(x, y, z, r)
        var best = -1; var bd = r * r
        d.forNear(x, y, z, r) { id ->
            val dx = d.pos[id * 3] - x; val dy = d.pos[id * 3 + 1] - y; val dz = d.pos[id * 3 + 2] - z
            val q = dx * dx + dy * dy + dz * dz
            if (q < bd && !level(d, id)) { bd = q; best = id }
        }
        return best
    }

    private fun level(d: RoomData, id: Int) = abs(d.nrm[id * 3 + 1]) > 0.7f

    /**
     * [p] dropped onto the plane of sample [id], but no further from the sample than the samples are apart: past that the
     * surface has ended (a table's edge). A raw sample would make a rope's end hop as the hand slides.
     */
    private fun lay(d: RoomData, id: Int, p: P3): Spot {
        val o = id * 3
        val nx = d.nrm[o]; val ny = d.nrm[o + 1]; val nz = d.nrm[o + 2]
        val sx = d.pos[o]; val sy = d.pos[o + 1]; val sz = d.pos[o + 2]
        val k = (p.x - sx) * nx + (p.y - sy) * ny + (p.z - sz) * nz
        val ax = p.x - nx * k - sx; val ay = p.y - ny * k - sy; val az = p.z - nz * k - sz
        val aside = sqrt(ax * ax + ay * ay + az * az)
        val q = if (aside > ASIDE) ASIDE / aside else 1f
        return turned(d, id, P3(sx + ax * q, sy + ay * q, sz + az * q), ctx.eye.x, ctx.eye.y, ctx.eye.z)
    }

    /** [at] with sample [id]'s normal turned toward the eye: the kit's sign follows the triangle's winding. */
    private fun turned(d: RoomData, id: Int, at: P3, ex: Float, ey: Float, ez: Float): Spot {
        val o = id * 3
        val nx = d.nrm[o]; val ny = d.nrm[o + 1]; val nz = d.nrm[o + 2]
        val s = if (nx * (ex - at.x) + ny * (ey - at.y) + nz * (ez - at.z) < 0f) -1f else 1f
        return Spot(at, P3(nx * s, ny * s, nz * s))
    }

    private companion object {
        const val SCAN = "scan mesh"; const val WAIT = 5f
        const val MADE_UP = "virtual room"; const val WALLS = "wall planes"
        /** 40,000 samples over about 100 m2 lie some 2.5 cm from any point of a surface, rarely over 6. */
        const val ASIDE = 0.06f
        /** [several]: spots this share of the radius apart. */
        const val SPREAD = 0.35f
        /** [along]: where the line starts looking, its step, how wide it looks, how near a hit must have a sample. */
        const val START = 0.30f; const val STEP = 0.12f; const val SEEK = 0.14f; const val ON = 0.07f
        /** Cosine to the normal under which a surface is only skimmed (about 7 degrees). */
        const val SKIM = 0.12f
    }
}
