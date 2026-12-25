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
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The room as a map: lines of equal height on everything upright, and rings round the player on everything level, cut from the room's triangles ([tris], nine
 * floats each). Some ten milliseconds, off the main thread; then it does not change. Example: `TourView.show(Contours(room.tris, floorY, eye))`.
 */
class Contours(tris: FloatArray, private val floorY: Float, private val eye: P3) {
    /** By direction from the player: the pieces of line of a sector, [SIZE] floats each (two ends, the surface's normal, when it is drawn, 1 for every third line, which is broader as on a map), the first drawn first. */
    internal val sectors: Array<FloatArray>
    /** The same before they are chosen: floor, level tops, upright things, by sector; and where something upright goes on over [WALL]: a wall, not a sofa. */
    private val found = Array(3 * SECTORS) { Grow() }; private val walls = HashSet<Int>()
    /** Pieces found and pieces left out for want of room, of the floor, the furniture and the walls. For the log. */
    val pieces = IntArray(3); val dropped = IntArray(3)
    private class Grow { var a = FloatArray(4096); var n = 0; fun add(v: Float) { if (n == a.size) a = a.copyOf(n * 2); a[n++] = v } }

    init {
        val f = FloatArray(3)
        for (o in 0..tris.size - 9 step 9) {
            val ux = tris[o + 3] - tris[o]; val uy = tris[o + 4] - tris[o + 1]; val uz = tris[o + 5] - tris[o + 2]; val vx = tris[o + 6] - tris[o]; val vy = tris[o + 7] - tris[o + 1]; val vz = tris[o + 8] - tris[o + 2]
            var nx = uy * vz - uz * vy; var ny = uz * vx - ux * vz; var nz = ux * vy - uy * vx; val l = sqrt(nx * nx + ny * ny + nz * nz); if (!(l > 1e-9f)) continue; nx /= l; ny /= l; nz /= l
            val mx = (tris[o] + tris[o + 3] + tris[o + 6]) / 3; val my = (tris[o + 1] + tris[o + 4] + tris[o + 7]) / 3; val mz = (tris[o + 2] + tris[o + 5] + tris[o + 8]) / 3
            // To the side the player is on, so that the line lies on the surface and not in it.
            if ((eye.x - mx) * nx + (eye.y - my) * ny + (eye.z - mz) * nz < 0f) { nx = -nx; ny = -ny; nz = -nz }
            val level = abs(ny) > 0.8f; if (level && my - floorY > HIGHEST || my - floorY < -0.3f) continue
            if (level) { var least = 99f; for (i in 0..2) least = min(least, hypot(tris[o + i * 3] - eye.x, tris[o + i * 3 + 2] - eye.z)); if (least < FAR) rings(tris, o, nx, ny, nz, my) }
            else { for (i in 0..2) f[i] = (tris[o + i * 3 + 1] - floorY) / STEP; if (hypot(mx - eye.x, mz - eye.z) < FAR) for (k in ceil(min(f[0], min(f[1], f[2]))).toInt()..floor(max(f[0], max(f[1], f[2]))).toInt()) if (k > 0 && k * STEP < TOP) cut(tris, o, f, k.toFloat(), nx, ny, nz, AFTER, UPRIGHT); if (hypot(mx - eye.x, mz - eye.z) < FAR && WALL in min(f[0], min(f[1], f[2]))..max(f[0], max(f[1], f[2]))) cut(tris, o, f, WALL, nx, ny, nz, AFTER, PROBE) }
        }
        val by = Array(SECTORS) { s -> sorted(s) }; val last = lastRing(by); sectors = Array(SECTORS) { s -> choose(by[s], last) }
    }
    private class Bit(val a: FloatArray, val o: Int) { val long = hypot(hypot(a[o + 3] - a[o], a[o + 4] - a[o + 1]), a[o + 5] - a[o + 2]); val at = a[o + 9]
        /** Which ring it is a piece of; for pieces on the floor, whose time is their distance. */ val ring get() = (at * RUNS / RING).roundToInt() }
    /** What was found in sector [s], by floor, furniture and walls. */
    private fun sorted(s: Int): Array<List<Bit>> { val by = Array(3) { ArrayList<Bit>() }
        for (part in 0..2) { val g = found[part * SECTORS + s]; for (o in 0 until g.n step SIZE) by[if (part == UPRIGHT && near(g.a, o)) 2 else min(part, 1)] += Bit(g.a, o) }
        return Array(3) { by[it] } }
    /** Pieces the floor may have: what the shares of furniture and walls leave. */
    private fun free(b: Array<List<Bit>>) = MOST - min(b[1].size, SHARE[1]) - min(b[2].size, SHARE[2])
    /**
     * The farthest ring on the floor that has room in every sector, and all before it. A ring is shown whole or not at all, all the way round: single pieces left out
     * are gaps. Each sector keeps the shares of furniture and walls free first.
     */
    private fun lastRing(by: Array<Array<List<Bit>>>): Int { var last = (FAR / RING).toInt()
        for (b in by) { val free = free(b); while (last > 1 && b[0].count { it.ring <= last } > free) last-- }
        return last }
    /** What a sector shows: the floor's rings up to [last]; furniture and walls each have a share, and what is left over goes to the furniture first. Of too many the longest stay: a scan of thin triangles has crumbs by the hundred. */
    private fun choose(by: Array<List<Bit>>, last: Int): FloatArray {
        val floor = by[0].filter { it.ring <= last }.sortedBy { it.at }.take(free(by)); var left = MOST - floor.size; val take = intArrayOf(floor.size, 0, 0)
        for (i in 1..2) { take[i] = min(left, min(by[i].size, SHARE[i])); left -= take[i] }; for (i in 1..2) { val more = min(left, by[i].size - take[i]); take[i] += more; left -= more }
        val all = ArrayList<Bit>(floor); for (i in 0..2) { pieces[i] += by[i].size; dropped[i] += by[i].size - take[i]; if (i > 0) all += if (take[i] == by[i].size) by[i] else by[i].sortedByDescending { it.long }.take(take[i]) }
        all.sortBy { it.at }; val out = FloatArray(all.size * SIZE); for ((i, b) in all.withIndex()) b.a.copyInto(out, i * SIZE, b.o, b.o + SIZE); return out
    }
    private fun cell(x: Float, z: Float) = floor(x / 0.12f).toInt() * 4096 + floor(z / 0.12f).toInt()
    /** The piece at [o] is on a wall. */
    private fun near(a: FloatArray, o: Int): Boolean { val x = (a[o] + a[o + 3]) / 2; val z = (a[o + 2] + a[o + 5]) / 2; for (i in -1..1) for (j in -1..1) if (cell(x + i * 0.12f, z + j * 0.12f) in walls) return true; return false }
    /** Rings on a level triangle: a large one is cut into strips first, since a ring is round and its sides are not. */
    private fun rings(t: FloatArray, o: Int, nx: Float, ny: Float, nz: Float, y: Float) {
        val f = FloatArray(3); val long = max(hypot(t[o + 3] - t[o], t[o + 5] - t[o + 2]), max(hypot(t[o + 6] - t[o], t[o + 8] - t[o + 2]), hypot(t[o + 6] - t[o + 3], t[o + 8] - t[o + 5])))
        val n = ceil(long / 0.15f).toInt().coerceIn(1, 60); val q = FloatArray(9); val late = if (y - floorY < 0.12f) 0f else AFTER
        fun p(i: Int, j: Int, at: Int) { val a = i.toFloat() / n; val b = j.toFloat() / n; for (k in 0..2) q[at + k] = t[o + k] + (t[o + 3 + k] - t[o + k]) * a + (t[o + 6 + k] - t[o + k]) * b }
        fun one() { for (i in 0..2) f[i] = hypot(q[i * 3] - eye.x, q[i * 3 + 2] - eye.z) / RING; for (k in ceil(min(f[0], min(f[1], f[2]))).toInt()..floor(max(f[0], max(f[1], f[2]))).toInt()) if (k in 1..(FAR / RING).toInt()) cut(q, 0, f, k.toFloat(), nx, ny, nz, late, if (late == 0f) FLOOR else TOPS) }
        for (i in 0 until n) for (j in 0 until n - i) { p(i, j, 0); p(i + 1, j, 3); p(i, j + 1, 6); one(); if (i + j < n - 1) { p(i + 1, j, 0); p(i + 1, j + 1, 3); p(i, j + 1, 6); one() } }
    }
    /** The line on which [f], given at the three corners, is [k]. */
    private fun cut(t: FloatArray, o: Int, f: FloatArray, k: Float, nx: Float, ny: Float, nz: Float, late: Float, part: Int) {
        var n = 0; var ax = 0f; var ay = 0f; var az = 0f
        for (i in 0..2) { val j = (i + 1) % 3; if ((f[i] < k) == (f[j] < k)) continue; val u = (k - f[i]) / (f[j] - f[i])
            val x = t[o + i * 3] + (t[o + j * 3] - t[o + i * 3]) * u; val y = t[o + i * 3 + 1] + (t[o + j * 3 + 1] - t[o + i * 3 + 1]) * u; val z = t[o + i * 3 + 2] + (t[o + j * 3 + 2] - t[o + i * 3 + 2]) * u
            if (n++ == 0) { ax = x; ay = y; az = z; continue }
            // A large triangle's line runs through several sectors, and it is to be drawn bit by bit.
            val long = sqrt((x - ax) * (x - ax) + (y - ay) * (y - ay) + (z - az) * (z - az)); if (part == PROBE) { for (p in 0..ceil(long / 0.10f).toInt()) { val u = min(1f, p * 0.10f / max(long, 1e-4f)); walls += cell(ax + (x - ax) * u, az + (z - az) * u) }; return }
            if (long < 0.0015f) return; val parts = ceil(long / 0.20f).toInt()
            for (p in 0 until parts) { val a = p.toFloat() / parts; val b = (p + 1f) / parts; val x0 = ax + (x - ax) * a; val y0 = ay + (y - ay) * a; val z0 = az + (z - az) * a; val x1 = ax + (x - ax) * b; val y1 = ay + (y - ay) * b; val z1 = az + (z - az) * b
                val mx = (x0 + x1) / 2 - eye.x; val mz = (z0 + z1) / 2 - eye.z
                // On a far top seen nearly from the side a line is thinner than a pixel and comes out dotted: none there.
                if (abs(ny) > 0.8f && eye.y - y0 < FLAT * hypot(mx, mz)) continue
                val g = found[part * SECTORS + sector(mx, mz)]
                g.add(x0); g.add(y0); g.add(z0); g.add(x1); g.add(y1); g.add(z1); g.add(nx); g.add(ny); g.add(nz); g.add(late + hypot(mx, mz) / RUNS); g.add(if (k.toInt() % 3 == 0) 1f else 0f) }
            return }
    }

    internal companion object {
        const val SECTORS = 12; const val SIZE = 11; /** Pieces a sector shows at most: two quads each. */ const val MOST = 420
        private const val FLOOR = 0; private const val TOPS = 1; private const val UPRIGHT = 2; private const val PROBE = 3; /** In [STEP]s: 1.4 m over the floor. */ private const val WALL = 7f
        /** Pieces a sector keeps for the furniture and the walls, second and third; the floor has the rest, at least the first. */ private val SHARE = intArrayOf(130, 180, 110)
        private const val STEP = 0.20f; private const val RING = 0.35f; private const val HIGHEST = 1.7f; /** Lines round upright things only as high as furniture, or a wall looks like ruled paper. */ private const val TOP = 1.05f; private const val FAR = 4f; /** Tops seen at a flatter angle than this have no lines, height by distance. */ private const val FLAT = 0.18f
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
    private val parts = arrayOfNulls<Slim>(Contours.SECTORS); private var cloths: Slim? = null; private var steps: Slim? = null; private var trod = 0; private var faint = 0f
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
        cloths = Slim(FLAGS * 250, mid, half, "tour flags").also { own.addChild(ModelEntity(meshes.keep(it.mesh), mat)) }; pause()
        steps = Slim(PRINTS * 44, mid, half, "tour prints").also { own.addChild(ModelEntity(meshes.keep(it.mesh), mat)) }; pause()
        for (i in parts.indices) { parts[i] = Slim(Contours.MOST * 2, mid, half, "contours $i").also { own.addChild(ModelEntity(meshes.keep(it.mesh), mat)) }; pause() }
    }
    /** The lines of a room. A newer room in the middle of the tour would make them jump: the first good one stays. */
    fun show(m: Contours) { if (map == null) { map = m; has.fill(-1) } }

    /** Flag [i] stands at (x, y, z), its foot on the furniture; [age] seconds since it went up, below 0 not yet; [waves] 0..1: it calls. Call for each flag, then [draw]. */
    fun flag(i: Int, x: Float, y: Float, z: Float, age: Float, waves: Float = 0f) { if (i >= FLAGS) return; fx[i] = x; fy[i] = y; fz[i] = z; this.age[i] = age; this.waves[i] = waves; flags = max(flags, i + 1) }

    /** Hob's prints: [n] of them in [at], five floats each (x, y, z and the way it goes, x and z), their sizes in [big], [fade] 0..1 how whole (play/Tracks.kt). Sent only when one is new or they fade. After [draw]. */
    internal fun prints(at: FloatArray, big: FloatArray, n: Int, fade: Float) {
        val m = steps ?: return; if (meshes.gone || n == trod && fade == faint) return; val p = m.pen; m.begin(); p.eye(ctx.eye)
        for (i in 0 until min(n, PRINTS)) { val o = i * 5; print(p, ctx.eye, at[o], at[o + 1], at[o + 2], at[o + 3], at[o + 4], big[i] * smooth(fade)) }
        p.reset(); if (m.send()) { trod = n; faint = fade }; sent += m.sent
    }

    /** [on]: the tour goes on; false: the lines draw in, and the flags too unless they [keep]. */
    fun draw(dt: Float, look: P3, on: Boolean, keep: Boolean = false) {
        if (meshes.gone) return; t += dt; sent = 0; lines(dt, look, on); stay = if (on || keep) min(1f, stay + dt / 0.3f) else max(0f, stay - dt / 0.3f)
        val m = cloths ?: return; if (flags == 0 && before == 0) return
        m.begin(); for (i in 0 until flags) if (age[i] >= 0f) flag(m.pen, ctx.eye, fx[i], fy[i], fz[i], smooth(min(1f, age[i] / 0.35f)) * (1f + 0.25f * sin(PI.toFloat() * min(1f, age[i] / 0.55f))) * stay, waves[i], t, i)
        if (m.send()) { sent += m.sent; before = flags; flags = 0 }
    }

    private fun lines(dt: Float, look: P3, on: Boolean) {
        val m = map ?: return
        // Drawn in: one sector after another is blanked, not all in one frame (217 KB).
        if (wide <= 0f) { for (i in has.indices) if (has[i] > 0) { val out = parts[i] ?: continue; out.begin(); if (out.send()) has[i] = 0; sent += out.sent; return }; return }
        if (!on) wide = max(0f, wide - dt / 1.0f)
        // Those in view run on; a sector never seen stays empty.
        val s = floor(atan2(look.x, look.z) / (2 * PI.toFloat()) * Contours.SECTORS - 0.5f).toInt()
        if (on) for (d in -1..2) { val i = Math.floorMod(s + d, Contours.SECTORS); run[i] += dt }
        // At most [SENDS] sectors a frame, in turn: about 100 KB.
        var n = 0
        for (q in 0 until Contours.SECTORS) { val i = (turn + q) % Contours.SECTORS; val a = m.sectors[i]; var count = 0; while (count < a.size / Contours.SIZE && a[count * Contours.SIZE + 9] <= run[i]) count++
            // The front of the lines is yellow: how many have gone white counts as news too.
            var cold = count; while (cold > 0 && a[(cold - 1) * Contours.SIZE + 9] > run[i] - HOT) cold--; val key = count * 1000 + cold
            if (key == has[i] && (on || count == 0)) continue; if (n == SENDS) { turn = i; break }
            val out = parts[i] ?: continue; out.begin(); for (k in 0 until count) piece(out, a, k * Contours.SIZE, k >= cold); if (out.send()) has[i] = key; sent += out.sent; n++ }
    }
    /** A ribbon on the surface, snow with ink along both sides: one of the two shows on any wall. */
    private fun piece(out: Slim, a: FloatArray, o: Int, hot: Boolean) {
        val dx = a[o + 3] - a[o]; val dy = a[o + 4] - a[o + 1]; val dz = a[o + 5] - a[o + 2]; val l = 1f / sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-5f); val nx = a[o + 6]; val ny = a[o + 7]; val nz = a[o + 8]
        val sx = (dy * nz - dz * ny) * l; val sy = (dz * nx - dx * nz) * l; val sz = (dx * ny - dy * nx) * l; val far = hypot(a[o] - ctx.eye.x, a[o + 2] - ctx.eye.z)
        // Wider further away, so that it does not flicker there.
        // A line on a level top is seen from the side and looks thinner than it is.
        val lie = if (ny > 0.8f) (0.5f * far / (ctx.eye.y - a[o + 1]).coerceAtLeast(0.05f)).coerceIn(1f, 2.2f) else 1f
        val w = lie * (if (a[o + 10] > 0f) 0.0050f + 0.0022f * far else 0.0028f + 0.0013f * far) * wide; val e = w + (0.0022f + 0.0011f * far) * wide
        // Two layers, the ink under the snow, and both farther off the surface the farther away: at a flat angle they would flicker into it.
        val low = OFF + 0.003f * far; val top = low + 0.002f + 0.0015f * far; val c = if (hot) Paint.YELLOW else Paint.SNOW
        out.color(Paint.INK.r, Paint.INK.g, Paint.INK.b); strip(out, a[o] + nx * low, a[o + 1] + ny * low, a[o + 2] + nz * low, dx, dy, dz, sx, sy, sz, -e, e)
        out.color(c.r, c.g, c.b); strip(out, a[o] + nx * top, a[o + 1] + ny * top, a[o + 2] + nz * top, dx, dy, dz, sx, sy, sz, -w, w)
    }
    private fun strip(out: Slim, x: Float, y: Float, z: Float, dx: Float, dy: Float, dz: Float, sx: Float, sy: Float, sz: Float, a: Float, b: Float) {
        out.point(0, x + sx * a, y + sy * a, z + sz * a); out.point(1, x + dx + sx * a, y + dy + sy * a, z + dz + sz * a); out.point(2, x + dx + sx * b, y + dy + sy * b, z + dz + sz * b); out.point(3, x + sx * b, y + sy * b, z + sz * b); out.done()
    }

    /** Destroys what it made. A second call does nothing. */
    fun close() { meshes.close(own) }

    companion object {
        /** One print: a boot's sole and heel in a small cake of snow with an ink edge, millimetres at size 1. The toe goes the way (dx, dz). It leans to the [eye], or from a chair it is only a line. */
        internal fun print(pen: Pen, eye: Vector3, x: Float, y: Float, z: Float, dx: Float, dz: Float, k: Float) {
            if (k < 0.02f) return; var nx = eye.x - x; var ny = eye.y - y; var nz = eye.z - z; val far = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.01f)
            nx /= far; nz /= far; ny = ny / far + LEAN; val l = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.01f); nx /= l; ny /= l; nz /= l; val h = hypot(nx, nz).coerceAtLeast(1e-4f)
            // Across and up in the print's own plane, as Pen.aim has them; turned so that up is the way it goes.
            val across = (dx * nz - dz * nx) / h; val up = (dx * -nx * ny - dz * nz * ny) / h
            pen.reset(); pen.aim(x, y, z, nx, ny, nz, 0.00145f * k); pen.turnZ(atan2(-across, up)); pen.shade = false
            pen.paint(Paint.INK); pen.disc(0f, 0f, 0f, 17f, 26f, 12); pen.paint(Paint.SNOW); pen.disc(0f, 0f, 1.5f, 14.5f, 23.5f, 12)
            pen.paint(Paint.INK); pen.disc(0f, 6f, 3f, 7.5f, 11f, 10); pen.disc(0f, -12f, 3f, 6f, 5.5f, 8)
        }
        private const val LEAN = 0.55f
        const val PRINTS = 22; const val FLAGS = 8; private const val SENDS = 2; /** Seconds the front stays yellow. */ private const val HOT = 0.22f; private const val OFF = 0.006f
        /** The flags' size against those on a mountain, and the pole's height, metres. */
        const val SIZE = 4f; const val TALL = 0.25f
        /** A flag of furniture's size, turned to the eye. [k] 0..1.25 its size, [call] 0..1: it waves. */
        internal fun flag(pen: Pen, eye: Vector3, x: Float, y: Float, z: Float, k: Float, call: Float, t: Float, i: Int, tall: Float = TALL) {
            if (k < 0.02f) return; pen.reset(); pen.frame(x, y, z, eye.x - x, eye.z - z, 0.001f * k); if (call > 0f) pen.turnZ(0.16f * call * sin(t * 6f))
            val top = tall * 1000f; pen.shade = true
            // A little snow at its foot, with an ink edge: it stands on the real furniture and does not float before it.
            pen.paint(Paint.INK); pen.ball(0f, 0f, 0f, 45f, 5f, 45f, 12, 2); pen.paint(Paint.SNOW); pen.ball(0f, 2f, 0f, 39f, 13f, 39f, 12, 3); pen.paint(Paint.INK)
            pen.tube(0f, 0f, 0f, 0f, top + 8f, 0f, 5.5f, 4.5f, 6, 2); PeakLive.bands(pen, top, 6.2f); pen.paint(Paint.YELLOW); pen.ball(0f, top + 14f, 0f, 9f, 9f, 9f, 7, 3)
            // The cloth of the game's flags, larger: its middle is drawn 62 over the pole's foot when it is up.
            pen.push(); pen.shift(3f, top - 62f * SIZE - 22f * SIZE * 0.25f - 12f, 0f); pen.scale(SIZE); PeakLive.flag(pen, 1f, 1f, 0.25f * call, t, i); pen.pop(); pen.reset()
        }
    }
}
