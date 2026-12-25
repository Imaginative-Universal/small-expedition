package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.kit.scene.TAU
import com.jamesashley.expedition.kit.scene.smooth
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.terrain.Tabletop
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * What the mountain leaves on the player's own table: long wisps of snow that the wind drives out from its foot, over the table and down over its edge, and chips
 * of broken ice that skitter over it and melt. Opaque pieces, drawn with the rest that moves. [outline]: the foot's edge in [ROUND] directions about (0, [cz]), 0 where
 * the snow goes over the table's edge anyway; [table]: that edge, null when unknown: then nothing goes further than [NEAR] from the foot. Reckons in the mountain's frame. No garbage.
 */
internal class Litter(private val stand: Stand, private val table: Tabletop?, private val outline: FloatArray, private val cz: Float) {
    private val c = cos(stand.yaw); private val s = sin(stand.yaw); private var dice = 7
    private fun roll(): Float { dice = dice * 1103515245 + 12345; return ((dice ushr 16) and 0x7FFF) / 32767f }

    /** [far] on a grid, asked some hundred times a frame: made once, away from the main thread. */
    private val grid = FloatArray(SIDE * SIDE) { far((it % SIDE) * CELL - HALF, (it / SIDE) * CELL - HALF) }
    /** Metres beyond the edge of what is known to be table. */
    fun beyond(x: Float, z: Float): Float {
        val u = (x + HALF) / CELL; val v = (z + HALF) / CELL; if (!(u >= 0f && v >= 0f && u < SIDE - 1f && v < SIDE - 1f)) return 1f
        val i = u.toInt(); val j = v.toInt(); val a = u - i; val b = v - j; val o = j * SIDE + i
        return (grid[o] * (1f - a) + grid[o + 1] * a) * (1f - b) + (grid[o + SIDE] * (1f - a) + grid[o + SIDE + 1] * a) * b
    }
    private fun far(x: Float, z: Float): Float {
        table?.let { return it.beyond(x, z) }
        val a = atan2(z - cz, x); val i = ((a / TAU + 1f) * outline.size + 0.5f).toInt() % outline.size; return sqrt(x * x + (z - cz) * (z - cz)) - outline[i] - NEAR
    }

    // ---- snow
    private val x = FloatArray(WISPS); private val z = FloatArray(WISPS); private val fast = FloatArray(WISPS); private val long = FloatArray(WISPS); private val phase = FloatArray(WISPS); private val age = FloatArray(WISPS); private val left = FloatArray(WISPS)
    private var next = 0; private var due = 0f; private var way = 1f; private var t = 0f
    /** Wisps on the table, for a test. */ val wisps: Int get() { var n = 0; for (v in left) if (v > 0f) n++; return n }

    /** The wind of this frame, over 0 to the mountain's right, size 0..1; [blows]: snow is torn off. */
    fun wind(gale: Float, blows: Boolean, dt: Float) {
        t += dt; val w = abs(gale); if (w > 0.05f) way = if (gale > 0f) 1f else -1f
        if (blows && w > 0.12f) { due += dt * RATE * w; while (due >= 1f) { due -= 1f; tear(w) } }
        for (i in 0 until WISPS) { if (left[i] <= 0f) continue; age[i] += dt
            // It runs while it blows; when the wind drops it lies where it is for a while, and goes.
            val want = if (blows && w > 0.12f) (0.16f + 0.62f * w) * (0.75f + 0.5f * phase[i]) else 0f
            fast[i] += (want - fast[i]) * (1f - exp(-dt / (if (want > fast[i]) 0.35f else 0.22f))); if (fast[i] < 0.03f) left[i] -= dt / LIE; x[i] += way * fast[i] * dt }
    }
    private fun tear(w: Float) {
        // From the lee side of the foot, front and back, never from where it hangs over the edge.
        val a = 0.55f + (roll() - 0.5f) * 3.6f; val i = (((if (way > 0f) a else TAU / 2f - a) / TAU + 1f) * outline.size).toInt() % outline.size; val r = outline[i]; if (r <= 0f) return
        val n = next; next = (next + 1) % WISPS; val q = TAU * i / outline.size
        x[n] = cos(q) * (r - 0.02f); z[n] = cz + sin(q) * (r - 0.02f); fast[n] = 0.10f; long[n] = (0.060f + 0.090f * roll()) * (0.6f + 0.6f * w); phase[n] = roll(); age[n] = 0f; left[n] = 1f
    }

    // ---- ice
    private val ix = FloatArray(CHIPS); private val iy = FloatArray(CHIPS); private val iz = FloatArray(CHIPS); private val vx = FloatArray(CHIPS); private val vy = FloatArray(CHIPS); private val vz = FloatArray(CHIPS); private val big = FloatArray(CHIPS); private val turn = FloatArray(CHIPS); private val old = FloatArray(CHIPS) { LAST }
    private var chip = 0
    /** A ledge of ice at ([rx], [ry], [rz]), in the root's frame, goes to pieces: they come down in front and to its sides and slide out over the table. */
    fun smash(rx: Float, ry: Float, rz: Float) {
        val dx = rx - stand.foot.x; val dz = rz - stand.foot.z; val mx = c * dx - s * dz; val mz = s * dx + c * dz; val high = ry - stand.foot.y; val fall = sqrt(2f * max(0.02f, high) / FALLS)
        for (k in 0 until Thrift.some(EACH)) { val i = chip; chip = (chip + 1) % CHIPS; val a = TAU / 4 + ((k + roll()) / EACH - 0.5f) * 2.4f; val j = (a / TAU * outline.size).toInt() % outline.size; val rim = max(outline[j], 0.12f)
            // Thrown so that it lands just outside the foot's snow, whatever stands below.
            val tx = cos(a) * (rim + 0.02f); val tz = cz + sin(a) * (rim + 0.02f); ix[i] = mx; iy[i] = high; iz[i] = mz; vx[i] = (tx - mx) / fall; vz[i] = (tz - mz) / fall; vy[i] = 0f; big[i] = 0.006f + 0.008f * roll(); turn[i] = roll() * TAU; old[i] = -0.10f - 0.12f * roll() }
    }
    private fun ice(dt: Float) {
        for (i in 0 until CHIPS) { if (old[i] >= LAST) continue; old[i] += dt; if (old[i] < 0f) continue
            ix[i] += vx[i] * dt; iz[i] += vz[i] * dt; val off = beyond(ix[i], iz[i]) > 0f
            if (iy[i] > 0f || off) { vy[i] -= FALLS * dt; iy[i] += vy[i] * dt; turn[i] += dt * 9f
                if (iy[i] <= 0f && !off) { iy[i] = 0f; if (vy[i] < -0.35f) { vy[i] *= -0.28f; iy[i] = 0.0005f } else vy[i] = 0f; vx[i] *= 0.5f; vz[i] *= 0.5f }
                if (iy[i] < floor()) old[i] = LAST }
            else { val v = sqrt(vx[i] * vx[i] + vz[i] * vz[i]); val k = if (v < 1e-3f) 0f else max(0f, v - SLIDE * dt) / v; vx[i] *= k; vz[i] *= k; turn[i] += dt * v * 16f }
        }
    }
    /** How far down what falls over the edge is seen. */
    private fun floor() = max(table?.below ?: -DEEP, -DEEP)

    fun clear() { left.fill(0f); old.fill(LAST); due = 0f }

    /** Draws and moves all on. [tone]: snow in light, middle and shade (Gale.tones); [fade] 0 when nothing of it may be seen. */
    fun draw(pen: Pen, tone: FloatArray, dt: Float, fade: Float) {
        ice(dt); if (fade < 0.02f) return
        pen.reset(); pen.frame(stand.foot.x, stand.foot.y, stand.foot.z, s, c, 1f); pen.shade = false
        for (i in 0 until WISPS) { if (left[i] <= 0f) continue; val k = min(1f, age[i] / 0.25f) * smooth(left[i] * 2f) * fade; if (k < 0.02f) { if (left[i] < 0.02f) left[i] = 0f; continue }
            val half = (0.0045f + 0.0050f * phase[i]) * k; val step = long[i] / PARTS * (0.35f + 0.65f * min(1f, fast[i] / 0.3f)); var gone = true
            var px = 0f; var py = 0f; var pz = 0f; var ph = 0f
            for (j in 0..PARTS) { val nx = x[i] - way * step * j; val nz = z[i] + 0.007f * sin(nx * 34f + phase[i] * 20f + t * 1.5f); val d = beyond(nx, nz)
                // Over the edge it pours down in a curve, the slower the steeper.
                val over = max(0f, d); val f = max(fast[i], 0.15f); val low = floor(); val ny = max(low, 0.0016f - FALLS * 0.5f * over * over / (f * f)); if (ny > low) gone = false
                val h = half * SHAPE[j] * (1f - smooth(over / 0.25f))
                if (j > 0 && py > low && h + ph > 2e-4f) { val b = if (d > 0f) 0 else if (j == PARTS) 1 else 0; pen.color(tone[b * 3], tone[b * 3 + 1], tone[b * 3 + 2]); val lift = if (over > 0f) h else 0f; val was = if (py < 0f) ph else 0f
                    pen.quad(px, py + was, pz - ph, nx, ny + lift, nz - h, nx, ny - lift, nz + h, px, py - was, pz + ph, 0f, 1f, 0f) }
                px = nx; py = ny; pz = nz; ph = h }
            if (gone) left[i] = 0f }
        for (i in 0 until CHIPS) { if (old[i] < 0f || old[i] >= LAST) continue; val k = (1f - smooth((old[i] - LAST + MELT) / MELT)) * fade; if (k < 0.03f) continue
            val r = big[i] * (0.35f + 0.65f * k); val a = turn[i]; val u = cos(a); val v = sin(a); val y = iy[i] + 0.0008f; val h = big[i] * 0.55f * k
            fun qx(p: Float, q: Float) = ix[i] + (u * p - v * q) * r
            fun qz(p: Float, q: Float) = iz[i] + (v * p + u * q) * r
            val x0 = qx(-1f, -0.5f); val z0 = qz(-1f, -0.5f); val x1 = qx(0.8f, -0.8f); val z1 = qz(0.8f, -0.8f); val x2 = qx(1f, 0.6f); val z2 = qz(1f, 0.6f); val x3 = qx(-0.5f, 0.9f); val z3 = qz(-0.5f, 0.9f)
            pen.paint(Paint.ICE); pen.quad(x0, y + h, z0, x3, y + h, z3, x2, y + h, z2, x1, y + h, z1, 0f, 1f, 0f); pen.paint(Paint.ICE, 0.62f)
            side(pen, x0, z0, x1, z1, y, h); side(pen, x1, z1, x2, z2, y, h); side(pen, x2, z2, x3, z3, y, h); side(pen, x3, z3, x0, z0, y, h) }
        pen.shade = true; pen.reset()
    }
    private fun side(pen: Pen, ax: Float, az: Float, bx: Float, bz: Float, y: Float, h: Float) = pen.quad(ax, y, az, ax, y + h, az, bx, y + h, bz, bx, y, bz, bz - az, 0f, ax - bx)

    companion object {
        private const val CELL = 0.03f; private const val SIDE = 101; private const val HALF = 1.5f
        const val WISPS = 48; const val CHIPS = 28; private const val EACH = 14; private const val PARTS = 4; private val SHAPE = floatArrayOf(0.25f, 1f, 0.85f, 0.5f, 0f)
        /** Wisps torn off a second in a full blow; how long one lies when the wind has dropped, s; how far any goes from the foot where no edge is known, metres. */
        private const val RATE = 30f; private const val LIE = 2.6f; const val NEAR = 0.12f
        /** Paper falls slower than stone, m/s2; how a chip is held by the table; how long one is there, and of that melts, s; how far down it is seen, metres. */
        private const val FALLS = 3.2f; private const val SLIDE = 0.95f; private const val LAST = 5.0f; private const val MELT = 2.8f; private const val DEEP = 0.45f
    }
}
