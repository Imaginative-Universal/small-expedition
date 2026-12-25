package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.kit.scene.flat
import com.jamesashley.expedition.kit.scene.place
import com.jamesashley.expedition.kit.scene.smooth
import com.jamesashley.expedition.sim.P3
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.math.Vector3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The room as a map: lines of equal height on everything upright, and rings round the player on everything level, cut from the room's triangles ([tris], nine
 * floats each). Some ten milliseconds, off the main thread; then it does not change. Example: `TourView.show(Contours(room.tris, floorY, eye))`.
 */
class Contours(tris: FloatArray, private val floorY: Float, private val eye: P3) {
    /** By direction from the player: the pieces of line of a sector, [SIZE] floats each (two ends, the surface's normal, when it is drawn), the first drawn first. */
    internal val sectors: Array<FloatArray>
    private val found = Array(SECTORS) { Grow() }
    private class Grow { var a = FloatArray(4096); var n = 0; fun add(v: Float) { if (n == a.size) a = a.copyOf(n * 2); a[n++] = v } }

    init {
        val f = FloatArray(3)
        for (o in 0..tris.size - 9 step 9) {
            val ux = tris[o + 3] - tris[o]; val uy = tris[o + 4] - tris[o + 1]; val uz = tris[o + 5] - tris[o + 2]; val vx = tris[o + 6] - tris[o]; val vy = tris[o + 7] - tris[o + 1]; val vz = tris[o + 8] - tris[o + 2]
            var nx = uy * vz - uz * vy; var ny = uz * vx - ux * vz; var nz = ux * vy - uy * vx; val l = sqrt(nx * nx + ny * ny + nz * nz); if (!(l > 1e-9f)) continue; nx /= l; ny /= l; nz /= l
            val mx = (tris[o] + tris[o + 3] + tris[o + 6]) / 3; val my = (tris[o + 1] + tris[o + 4] + tris[o + 7]) / 3; val mz = (tris[o + 2] + tris[o + 5] + tris[o + 8]) / 3
            // To the side the player is on, so that the line lies on the surface and not in it.
            if ((eye.x - mx) * nx + (eye.y - my) * ny + (eye.z - mz) * nz < 0f) { nx = -nx; ny = -ny; nz = -nz }
            val level = abs(ny) > 0.8f; if (my - floorY > HIGHEST || my - floorY < -0.3f) continue
            if (level) { var least = 99f; for (i in 0..2) least = min(least, hypot(tris[o + i * 3] - eye.x, tris[o + i * 3 + 2] - eye.z)); if (least < FAR) rings(tris, o, nx, ny, nz, my) }
            else { for (i in 0..2) f[i] = (tris[o + i * 3 + 1] - floorY) / STEP; if (hypot(mx - eye.x, mz - eye.z) < FAR) for (k in ceil(min(f[0], min(f[1], f[2]))).toInt()..floor(max(f[0], max(f[1], f[2]))).toInt()) if (k > 0) cut(tris, o, f, k.toFloat(), nx, ny, nz, AFTER) }
        }
        sectors = Array(SECTORS) { s -> val g = found[s]; val n = g.n / SIZE; val order = (0 until n).sortedBy { g.a[it * SIZE + 9] }.take(MOST); val out = FloatArray(order.size * SIZE); for ((i, q) in order.withIndex()) g.a.copyInto(out, i * SIZE, q * SIZE, q * SIZE + SIZE); out }
    }
    /** Rings on a level triangle: a large one is cut into strips first, since a ring is round and its sides are not. */
    private fun rings(t: FloatArray, o: Int, nx: Float, ny: Float, nz: Float, y: Float) {
        val f = FloatArray(3); val long = max(hypot(t[o + 3] - t[o], t[o + 5] - t[o + 2]), max(hypot(t[o + 6] - t[o], t[o + 8] - t[o + 2]), hypot(t[o + 6] - t[o + 3], t[o + 8] - t[o + 5])))
        val n = ceil(long / 0.15f).toInt().coerceIn(1, 60); val q = FloatArray(9); val late = if (y - floorY < 0.12f) 0f else AFTER
        fun p(i: Int, j: Int, at: Int) { val a = i.toFloat() / n; val b = j.toFloat() / n; for (k in 0..2) q[at + k] = t[o + k] + (t[o + 3 + k] - t[o + k]) * a + (t[o + 6 + k] - t[o + k]) * b }
        fun one() { for (i in 0..2) f[i] = hypot(q[i * 3] - eye.x, q[i * 3 + 2] - eye.z) / RING; for (k in ceil(min(f[0], min(f[1], f[2]))).toInt()..floor(max(f[0], max(f[1], f[2]))).toInt()) if (k in 1..(FAR / RING).toInt()) cut(q, 0, f, k.toFloat(), nx, ny, nz, late) }
        for (i in 0 until n) for (j in 0 until n - i) { p(i, j, 0); p(i + 1, j, 3); p(i, j + 1, 6); one(); if (i + j < n - 1) { p(i + 1, j, 0); p(i + 1, j + 1, 3); p(i, j + 1, 6); one() } }
    }
    /** The line on which [f], given at the three corners, is [k]. */
    private fun cut(t: FloatArray, o: Int, f: FloatArray, k: Float, nx: Float, ny: Float, nz: Float, late: Float) {
        var n = 0; var ax = 0f; var ay = 0f; var az = 0f
        for (i in 0..2) { val j = (i + 1) % 3; if ((f[i] < k) == (f[j] < k)) continue; val u = (k - f[i]) / (f[j] - f[i])
            val x = t[o + i * 3] + (t[o + j * 3] - t[o + i * 3]) * u; val y = t[o + i * 3 + 1] + (t[o + j * 3 + 1] - t[o + i * 3 + 1]) * u; val z = t[o + i * 3 + 2] + (t[o + j * 3 + 2] - t[o + i * 3 + 2]) * u
            if (n++ == 0) { ax = x; ay = y; az = z; continue }
            // A large triangle's line runs through several sectors, and it is to be drawn bit by bit.
            val long = sqrt((x - ax) * (x - ax) + (y - ay) * (y - ay) + (z - az) * (z - az)); if (long < 0.004f) return; val parts = ceil(long / 0.20f).toInt()
            for (p in 0 until parts) { val a = p.toFloat() / parts; val b = (p + 1f) / parts; val x0 = ax + (x - ax) * a; val y0 = ay + (y - ay) * a; val z0 = az + (z - az) * a; val x1 = ax + (x - ax) * b; val y1 = ay + (y - ay) * b; val z1 = az + (z - az) * b
                val mx = (x0 + x1) / 2 - eye.x; val mz = (z0 + z1) / 2 - eye.z; val g = found[sector(mx, mz)]
                g.add(x0); g.add(y0); g.add(z0); g.add(x1); g.add(y1); g.add(z1); g.add(nx); g.add(ny); g.add(nz); g.add(late + hypot(mx, mz) / RUNS) }
            return }
    }

    internal companion object {
        const val SECTORS = 12; const val SIZE = 10; /** Pieces a sector shows at most: two quads each. */ const val MOST = 420
        private const val STEP = 0.20f; private const val RING = 0.35f; private const val HIGHEST = 1.7f; private const val FAR = 4f
        /** Metres a second the lines run outward; furniture and walls begin so much after the floor. */ private const val RUNS = 2.2f; private const val AFTER = 0.7f
        fun sector(x: Float, z: Float) = Math.floorMod(floor(atan2(x, z) / (2 * PI.toFloat()) * SECTORS).toInt(), SECTORS)
    }
}

/**
 * The guided look round the room (design/across-the-room.md, 1): map lines run over the real surfaces the player looks at, floor first, and flags go up on the
 * furniture that carries a mountain. Opaque solid colors: snow with an ink edge reads on a white wall and on a dark sofa. Main thread. Example:
 * `view.build(); view.show(contours); each frame: view.flag(i, x, y, z, age); view.draw(dt, look, on = !tour.done)`; [gone] true: nothing is left to see.
 */
class TourView(private val ctx: SceneContext, root: Entity) {
    private val own = Entity().also { root.addChild(it) }; private val meshes = Meshes(); private var map: Contours? = null
    private val parts = arrayOfNulls<Slim>(Contours.SECTORS); private var cloths: Slim? = null
    /** How far the lines of a sector have run, seconds; how wide they are, 0..1; what the renderer has. */
    private val run = FloatArray(Contours.SECTORS); private var wide = 1f; private val has = IntArray(Contours.SECTORS) { -1 }; private var turn = 0
    private val fx = FloatArray(FLAGS); private val fy = FloatArray(FLAGS); private val fz = FloatArray(FLAGS); private val age = FloatArray(FLAGS); private var flags = 0; private var before = 0; private var t = 0f; private var stay = 1f
    private val waves = FloatArray(FLAGS)
    /** Bytes given to the renderer in the last frame. */
    var sent = 0; private set
    val gone get() = wide <= 0f && stay <= 0f

    /** Makes the meshes, one after another: [pause] lets a frame pass between two. */
    suspend fun build(pause: suspend () -> Unit = {}) {
        val mat = meshes.keep(flat()); val mid = Vector3(ctx.eye.x, ctx.eye.y - 0.8f, ctx.eye.z); val half = Vector3(5f, 2.5f, 5f)
        cloths = Slim(FLAGS * 70, mid, half, "tour flags").also { own.addChild(ModelEntity(meshes.keep(it.mesh), mat)) }; pause()
        for (i in parts.indices) { parts[i] = Slim(Contours.MOST * 2, mid, half, "contours $i").also { own.addChild(ModelEntity(meshes.keep(it.mesh), mat)) }; pause() }
    }
    /** The lines of a room. A newer room in the middle of the tour would make them jump: the first good one stays. */
    fun show(m: Contours) { if (map == null) { map = m; has.fill(-1) } }

    /** Flag [i] stands at (x, y, z), its foot on the furniture; [age] seconds since it went up, below 0 not yet; [waves] 0..1: it calls. Call for each flag, then [draw]. */
    fun flag(i: Int, x: Float, y: Float, z: Float, age: Float, waves: Float = 0f) { if (i >= FLAGS) return; fx[i] = x; fy[i] = y; fz[i] = z; this.age[i] = age; this.waves[i] = waves; flags = max(flags, i + 1) }

    /** [on]: the tour goes on; false: the lines draw in, and the flags too unless they [keep]. */
    fun draw(dt: Float, look: P3, on: Boolean, keep: Boolean = false) {
        if (meshes.gone) return; t += dt; sent = 0; lines(dt, look, on); stay = if (on || keep) min(1f, stay + dt / 0.3f) else max(0f, stay - dt / 0.3f)
        val m = cloths ?: return; if (flags == 0 && before == 0) return
        m.begin(); for (i in 0 until flags) if (age[i] >= 0f) flag(m.pen, ctx.eye, fx[i], fy[i], fz[i], smooth(min(1f, age[i] / 0.35f)) * (1f + 0.25f * sin(PI.toFloat() * min(1f, age[i] / 0.55f))) * stay, waves[i], t, i)
        if (m.send()) { sent += m.sent; before = flags; flags = 0 }
    }

    private fun lines(dt: Float, look: P3, on: Boolean) {
        val m = map ?: return; if (wide <= 0f) return
        if (!on) wide = max(0f, wide - dt / 1.0f)
        // Those in view run on; a sector never seen stays empty.
        val s = floor(atan2(look.x, look.z) / (2 * PI.toFloat()) * Contours.SECTORS - 0.5f).toInt()
        if (on) for (d in -1..2) { val i = Math.floorMod(s + d, Contours.SECTORS); run[i] += dt }
        // At most [SENDS] sector a frame, in turn: 53 KB, beside the 180 KB that the six may take.
        var n = 0
        for (q in 0 until Contours.SECTORS) { val i = (turn + q) % Contours.SECTORS; val a = m.sectors[i]; var count = 0; while (count < a.size / Contours.SIZE && a[count * Contours.SIZE + 9] <= run[i]) count++
            if (count == has[i] && (on || count == 0)) continue; if (n == SENDS) { turn = i; break }
            val out = parts[i] ?: continue; out.begin(); if (wide > 0f) for (k in 0 until count) piece(out, a, k * Contours.SIZE); if (out.send()) has[i] = count; sent += out.sent; n++ }
        if (wide <= 0f) for (i in has.indices) if (has[i] > 0) { val out = parts[i] ?: continue; out.begin(); if (out.send()) has[i] = 0 else wide = 1e-3f; sent += out.sent }
    }
    /** A ribbon on the surface, snow with ink along one side. */
    private fun piece(out: Slim, a: FloatArray, o: Int) {
        val dx = a[o + 3] - a[o]; val dy = a[o + 4] - a[o + 1]; val dz = a[o + 5] - a[o + 2]; val l = 1f / sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-5f); val nx = a[o + 6]; val ny = a[o + 7]; val nz = a[o + 8]
        val sx = (dy * nz - dz * ny) * l; val sy = (dz * nx - dx * nz) * l; val sz = (dx * ny - dy * nx) * l; val far = hypot(a[o] - ctx.eye.x, a[o + 2] - ctx.eye.z)
        // Wider further away, so that it does not flicker there.
        val w = (0.0035f + 0.0014f * far) * wide; val e = w * 0.55f; val x = a[o] + nx * OFF; val y = a[o + 1] + ny * OFF; val z = a[o + 2] + nz * OFF
        out.color(Paint.SNOW.r, Paint.SNOW.g, Paint.SNOW.b); strip(out, x, y, z, dx, dy, dz, sx, sy, sz, 0f, w)
        out.color(Paint.INK.r, Paint.INK.g, Paint.INK.b); strip(out, x, y, z, dx, dy, dz, sx, sy, sz, -e, 0f)
    }
    private fun strip(out: Slim, x: Float, y: Float, z: Float, dx: Float, dy: Float, dz: Float, sx: Float, sy: Float, sz: Float, a: Float, b: Float) {
        out.point(0, x + sx * a, y + sy * a, z + sz * a); out.point(1, x + dx + sx * a, y + dy + sy * a, z + dz + sz * a); out.point(2, x + dx + sx * b, y + dy + sy * b, z + dz + sz * b); out.point(3, x + sx * b, y + sy * b, z + sz * b); out.done()
    }

    /** Destroys what it made. A second call does nothing. */
    fun close() { meshes.close(own) }

    companion object {
        const val FLAGS = 8; private const val SENDS = 1; private const val OFF = 0.006f
        /** The flags' size against those on a mountain, and the pole's height, metres. */
        const val SIZE = 4f; const val TALL = 0.25f
        /** A flag of furniture's size, turned to the eye. [k] 0..1.25 its size, [call] 0..1: it waves. */
        internal fun flag(pen: Pen, eye: Vector3, x: Float, y: Float, z: Float, k: Float, call: Float, t: Float, i: Int, tall: Float = TALL) {
            if (k < 0.02f) return; pen.reset(); pen.frame(x, y, z, eye.x - x, eye.z - z, 0.001f * k); if (call > 0f) pen.turnZ(0.16f * call * sin(t * 6f))
            pen.paint(Paint.INK); val top = tall * 1000f; pen.shade = true
            pen.tube(0f, 0f, 0f, 0f, top + 8f, 0f, 5.5f, 4.5f, 6, 2); pen.paint(Paint.YELLOW); pen.ball(0f, top + 14f, 0f, 9f, 9f, 9f, 7, 3)
            // The cloth of the game's flags, larger: its middle is drawn 62 over the pole's foot when it is up.
            pen.push(); pen.shift(3f, top - 62f * SIZE - 22f * SIZE * 0.25f - 12f, 0f); pen.scale(SIZE); PeakLive.flag(pen, 1f, 1f, 0.25f * call, t, i); pen.pop(); pen.reset()
        }
    }
}
