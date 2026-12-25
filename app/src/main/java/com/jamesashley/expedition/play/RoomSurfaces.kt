package com.jamesashley.expedition.play

import android.util.Log
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.platform.Ground
import com.jamesashley.expedition.kit.platform.RoomData
import com.jamesashley.expedition.kit.platform.RoomSource
import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Spot
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.sim.Surfaces
import com.jamesashley.expedition.terrain.Tabletop
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * The real room behind the simulation's [Surfaces] (ADR-0004): the scan mesh and the detected planes together. Started at
 * the title, polled every frame, and better whenever more is known: nobody waits for it, and nothing is settled by a time
 * limit. Where nothing real is known it answers nothing. Main thread only.
 */
class RoomSurfaces(private val ctx: SceneContext) : Surfaces {
    private var from: RoomSource? = null
    private var waited = 0f
    /** The flag file is there and the survey has not been made. Asked once: looking for a file does not belong in a frame. */
    private var toSurvey = false
    /** Samples within reach of [several]'s question, and their squared distances. */
    private var ids = IntArray(4096)
    private var far = FloatArray(4096)

    /** Starts the scan (again, once the player has given the permission). Costs nothing: nothing is known yet. */
    fun start() {
        val r = RoomSource(ctx); waited = 0f; toSurvey = ctx.flag("survey")
        runCatching { r.start() }.onSuccess { from = r }.onFailure { Log.w(Kit.TAG, "surfaces: no room ($it)"); runCatching { r.stop() } }
    }
    /** Takes a better room when one has been made (on the kit's worker thread). Not called while the game is held. */
    fun poll(dt: Float) {
        val r = from ?: return; waited += dt
        if (r.poll(dt) && toSurvey && source.startsWith(SCAN)) { toSurvey = false; survey(r.room!!) }
    }
    /** Waits for the scan mesh, for no more than [WAIT] s of play. Only the slice's climb needs it: [CampPlacer] takes what comes. */
    suspend fun settle() {
        while (Kit.paused || (from != null && !source.startsWith(SCAN) && waited < WAIT)) kotlinx.coroutines.delay(50)
        Log.i(Kit.TAG, "surfaces: the climb starts on $source, %.1f s of play after the scan began".format(waited))
    }
    fun stop() { from?.stop(); from = null }

    override val source: String get() = from?.room?.source ?: "none"
    /** Where things could stand round the player; null while nothing real is known. A new one comes with every better room. */
    val ground: Ground? get() = from?.ground

    /** The outline of the real surface the camp at [stand] is on, for Massif.standing; null when it is on none. Some milliseconds: on a worker. */
    fun tabletop(stand: Stand): Tabletop? = Camps.tabletop(ground, stand)

    /** The room itself, for [Places] (play/LookRound.kt); a new object with every better room, null while nothing real is known. */
    val data: RoomData? get() = from?.room
    private fun real(): RoomData? = from?.room

    /**
     * What [Camps.suggest] would find had the player been elsewhere in this room: 90 places, each with the eye as at launch and
     * seated, each facing all four ways (flag file "survey"; the other build's idea). Off the main thread; the log is the
     * result. It ends with "survey: go" lines, places as moves from the launch for tools/studio/extra.sh to stand at and take pictures:
     * up to four with a real top, each on another piece of furniture, and a wall for each eye height; then "survey: all done".
     */
    private fun survey(room: RoomData) {
        class Way(val eye: Float, val x: Float, val z: Float, val quarter: Int, val pick: Camps.Pick)
        val now = ctx.eyeHeight; val low = room.floorY + SEATED
        Thread {
            // The room itself for the PC (app/src/pc/.../play/Outcrop.kt): nine floats a triangle, little endian.
            runCatching { val b = java.nio.ByteBuffer.allocate(room.tris.size * 4).order(java.nio.ByteOrder.LITTLE_ENDIAN); b.asFloatBuffer().put(room.tris); java.io.File(ctx.context.getExternalFilesDir(null), "room.f32").writeBytes(b.array()) }
            val tops = ArrayList<Pair<String, Way>>(); val go = ArrayList<Pair<String, Way>>()
            for ((name, eye) in listOf("launch" to now, "seated" to low)) {
                val n = IntArray(Base.entries.size); var ahead = 0; var full = 0; var ms = 0L; var worst = 0L
                var wall: Way? = null
                for (iz in 0..8) for (ix in -4..5) {
                    val x = ix * 0.5f; val z = -iz * 0.4f; val t0 = System.nanoTime()
                    val g = Ground(room.tris, x, eye, z); val t1 = System.nanoTime()
                    if (g.filled(x, eye - 0.35f, z, 0f, -0.12f, 0.12f, -0.2f, 0.2f, -0.12f, 0.12f) > 0.1f) { full++; continue }
                    // Facing ahead, and the best of facing all four ways: a player sits down facing something.
                    val at = P3(x, eye, z); val ways = (0..3).map { Way(eye, x, z, it, Camps.suggest(g, at, it * 1.5708f)) }
                    val b = ways.minBy { it.pick.cost }; val on = b.pick.stand.on.ordinal
                    ms += t1 - t0; worst = maxOf(worst, t1 - t0)
                    n[on]++; if (ways[0].pick.stand.on != Base.Cloud) ahead++
                    for (w in ways) if (w.pick.stand.on == Base.Top) tops += name to w else if (w.pick.stand.on == Base.Wall && w.pick.cost < (wall?.pick?.cost ?: 99f)) wall = w
                    Log.i(Kit.TAG, "survey: eye %.2f right %.1f forward %.1f: ahead ${ways[0].pick.stand.on}, level %.2f m2, ${g.faces.size} walls; best facing ${b.quarter * 90} ".format(eye, x, -z, g.levelArea) + b.pick)
                }
                val all = n.sum()
                Log.i(Kit.TAG, "survey: $name eye %.2f (%.2f over the floor) done: of $all places ($full more are inside furniture) ${n[0]} on a top, ${n[1]} on a wall, ${n[2]} on cloud; $ahead real without turning round; map %.0f ms, worst %.0f".format(eye, eye - room.floorY, ms / 1e6 / all.coerceAtLeast(1), worst / 1e6))
                wall?.let { go += "$name-wall" to it }
            }
            // The best first, then the best that stands well away from those: three places on one table prove one table.
            val apart = ArrayList<Pair<String, Way>>()
            for (t in tops.sortedBy { it.second.pick.cost }) if (apart.size < 4 && apart.none { it.second.pick.stand.foot.to(t.second.pick.stand.foot) < APART }) apart += t
            go.addAll(0, apart.mapIndexed { i, (name, w) -> "$name-top${'a' + i}" to w })
            // Turned: degrees to the right, as the emulator's camera counts them.
            for ((name, w) in go) Log.i(Kit.TAG, "survey: go $name right %.1f forward %.1f down %.2f turned ${(if (w.quarter > 2) 4 - w.quarter else -w.quarter) * 90} expect ".format(w.x, -w.z, now - w.eye) + w.pick)
            Log.i(Kit.TAG, "survey: all done, ${go.size} places to stand")
        }.apply { priority = Thread.MIN_PRIORITY; name = "survey" }.start()
    }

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
        var count = 0
        d.forNear(p.x, p.y, p.z, r) { id ->
            val o = id * 3
            val x = d.pos[o] - p.x; val y = d.pos[o + 1] - p.y; val z = d.pos[o + 2] - p.z
            val q = x * x + y * y + z * z
            if (q <= r * r) {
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

    private fun closest(d: RoomData, x: Float, y: Float, z: Float, r: Float): Int = d.nearest(x, y, z, r)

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
        /** A seated player's eye over the floor, metres (the owner's, 2026-12). */
        const val SEATED = 1.06f
        /** Metres between two feet that count as on different furniture. */
        const val APART = 0.8f
        /** Samples lie about 2 cm apart within 1.6 m of the player, some 5 cm further off. */
        const val ASIDE = 0.06f
        /** [several]: spots this share of the radius apart. */
        const val SPREAD = 0.35f
        /** [along]: where the line starts looking, its step, how wide it looks, how near a hit must have a sample. */
        const val START = 0.30f; const val STEP = 0.12f; const val SEEK = 0.14f; const val ON = 0.07f
        /** Cosine to the normal under which a surface is only skimmed (about 7 degrees). */
        const val SKIM = 0.12f
    }
}
