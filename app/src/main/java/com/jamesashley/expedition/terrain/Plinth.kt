package com.jamesashley.expedition.terrain

import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Sky
import java.util.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * The rock a lifted mountain stands on: from inside its foot down to the real surface below, where the furniture is too low for the
 * hands. Where that is large the mountain simply goes on, wider the lower, in ribs and broken steps with snow on them; where it is small
 * the rock leans in, a crag that hangs over. One closed mesh in the mountain's frame, its paints and bands of light the mountain's own;
 * no ledge and nothing that looks like one: every step slants. No SDK, any thread.
 */
object Plinth {
    /** Less than this is no gap to fill, metres. */
    const val LEAST = 0.02f
    /** From so far down (share of the drop) everything stays over the real top; higher up the rock leans out as the foot does. */
    const val WITHIN = 0.80f
    /** So much of the top stays free round it, and so wide is the drift at its foot, metres; both less where the top is small. */
    const val EDGE = 0.040f; private const val DRIFT = 0.045f
    private const val N = 30; private const val TURN = 2 * PI.toFloat()

    /** A rectangle [wide] (x) by [deep] (z) in the mountain's frame, its middle at [x], [z], turned by [turn] about the upright. */
    fun top(wide: Float, deep: Float, turn: Float = 0f, x: Float = 0f, z: Float = 0f): Tabletop {
        val c = cos(turn); val s = sin(turn); val u = floatArrayOf(-1f, 1f, 1f, -1f); val v = floatArrayOf(-1f, -1f, 1f, 1f)
        return Tabletop(FloatArray(8) { val i = it / 2; val a = u[i] * wide / 2; val b = v[i] * deep / 2; if (it % 2 == 0) x + c * a + s * b else z - s * a + c * b })
    }

    /**
     * The base of [m], whose foot hangs [drop] metres over [top] ([top] in the mountain's frame, as for [Massif.standing]).
     * It is drawn with [Massif.mesh], not with the mountain's bank of cloud. Null: nothing to draw, for the drop is none or the top too small to stand on.
     */
    fun under(m: Massif, drop: Float, top: Tabletop, sky: Sky = m.level.sky): RockMesh? = make(m, drop, top, sky)?.first

    /**
     * The upper rim of that base as a surface for the mountain to stand on: drawn as [Massif.standing] of it, the snow of the foot
     * hangs over the rock where the base is narrower than the foot, and no flat brim stands out. It hangs no lower than the real top.
     * Null by the same rule as [under]; on a large top the base is the wider one, and [Massif.standing] gives most mountains back as built. Off the main thread.
     */
    fun rim(m: Massif, drop: Float, top: Tabletop): Tabletop? = make(m, drop, top, null)?.second

    /** The base, and its rim; without a [sky] only the rim, and an empty mesh. */
    private fun make(m: Massif, drop: Float, top: Tabletop, sky: Sky?): Pair<RockMesh, Tabletop>? {
        if (!(drop >= LEAST)) return null
        val rnd = Random(m.level.seed * 7919L + 1301); fun r(a: Float, b: Float) = a + (b - a) * rnd.nextFloat()
        // Where it stands: as far inside the top as the foot's own middle allows.
        val mid = P3(0f, 0f, 0.02f); var at = mid; var best = -9f
        for (i in -20..20) for (j in -20..20) { val x = i * 0.02f; val z = 0.02f + j * 0.02f; val g = min(-top.beyond(x, z), 0.30f) - 0.15f * hypot(x - mid.x, z - mid.z); if (g > best) { best = g; at = P3(x, 0f, z) } }
        if (-top.beyond(at.x, at.z) < 0.08f) return null

        val way = Array(N) { val a = TURN * it / N; P3(cos(a), 0f, sin(a)) }
        /** How far the foot reaches: to its first gap, or ([last]) to its outermost snow. */
        fun reach(a: Float, last: Boolean): Float { val x = cos(a); val z = sin(a); fun rock(t: Float) = m.depth(mid.x + x * t, 0.002f, mid.z + z * t) < 0f
            if (last) { var t = 0.66f; while (t > 0.05f && !rock(t)) t -= 0.004f; return t }; var t = 0.05f; while (t < 0.64f && rock(t)) t += 0.004f; return t }
        val fine = FloatArray(N * 4) { reach(TURN * it / (N * 4), false) }; val far = FloatArray(N * 4) { reach(TURN * it / (N * 4), true) }
        fun near(a: FloatArray, i: Int) = (-4..4).map { a[(i * 4 + it + N * 4) % (N * 4)] }
        fun calm(a: FloatArray, w: Int) = FloatArray(N) { i -> (-w..w).map { a[(i + it + N) % N] }.average().toFloat() }
        // The first ring is hidden in the foot, never past it between two corners either.
        val foot = FloatArray(N) { max(0.05f, near(fine, it).min() - 0.008f) }
        val most = FloatArray(N) { near(far, it).max() }; val mean = calm(FloatArray(N) { near(far, it).average().toFloat() }, 2)
        val half = -top.beyond(at.x, at.z); val edge = min(EDGE, half * 0.09f); val drift = min(DRIFT, half * 0.12f)
        // Measured square to the edge, not along the way out: 4 cm of the top stay free everywhere.
        val room = FloatArray(N) { val d = way[it]; var t = 0f; while (t < 1.2f && top.beyond(at.x + d.x * (t + 0.002f), at.z + d.z * (t + 0.002f)) < -edge) t += 0.002f; t }

        val tall = min(1f, drop / 0.43f); fun rough(k: Float) = r(-k, k) * tall
        // Ribs and gullies, no two alike: buttresses three to five corners broad, a cleft between them, each with a slope of its own.
        val cleft = BooleanArray(N); var c0 = rnd.nextInt(3); while (c0 < N - 1) { cleft[c0] = true; c0 += 3 + rnd.nextInt(3) }
        val cut = FloatArray(N) { if (cleft[it]) r(0.050f, 0.090f) else r(0f, 0.014f) }
        val slope = FloatArray(N); val ends = FloatArray(N); val broken = Array(2) { BooleanArray(N) }; val lift = FloatArray(N); var l0 = r(-0.11f, 0.11f); var s0 = r(0.19f, 0.46f); var e0 = r(0.50f, WITHIN); val b0 = booleanArrayOf(true, false)
        for (i in 0 until N) { if (cleft[i]) { s0 = r(0.19f, 0.46f); e0 = r(0.50f, WITHIN); b0[0] = !b0[0]; b0[1] = rnd.nextFloat() < 0.5f; l0 = if (l0 > 0f) r(-0.12f, -0.03f) else r(0.03f, 0.12f) }; lift[i] = l0; slope[i] = s0; ends[i] = e0; broken[0][i] = b0[0]; broken[1][i] = b0[1] }
        // Where the top is large the mountain goes on, wider the lower; where it is small the rock leans in, a crag that hangs over.
        val wish = calm(FloatArray(N) { most[it] + 0.010f + slope[it] * drop }, 1)
        val stand = FloatArray(N) { min(room[it] - drift, wish[it]) }.let { a -> val c = calm(a, 3); FloatArray(N) { min(a[it], c[it] * 1.10f) } }
        // The rim right under the foot's snow: out past all of it where the rock goes on, so that no brim hangs in the air.
        val wide = FloatArray(N) { ((stand[it] - mean[it]) / 0.05f).coerceIn(0f, 1f) }
        val rim = calm(FloatArray(N) { mean[it] + (most[it] + 0.010f - mean[it]) * wide[it] }, 1).let { a -> FloatArray(N) { if (wide[it] > 0.99f) min(max(a[it], most[it] + 0.006f), stand[it]) else a[it] } }

        // Each ring: how far down, and which share of the way out it has done in a buttress that is broken into steps: steep, a short slant, steep.
        val downs = if (drop < 0.10f) floatArrayOf(0.35f) else if (drop < 0.25f) floatArrayOf(0.14f, 0.38f, 0.54f, 0.78f) else floatArrayOf(0.07f, 0.18f, 0.31f, 0.39f, 0.52f, 0.64f, 0.72f, 0.87f)
        val outs = if (drop < 0.10f) floatArrayOf(0.35f) else if (drop < 0.25f) floatArrayOf(0.10f, 0.24f, 0.60f, 0.78f) else floatArrayOf(0.24f, 0.28f, 0.33f, 0.56f, 0.60f, 0.65f, 0.86f, 0.93f)
        val rings = ArrayList<Array<P3>>(); val snow = min(0.030f, drop * 0.28f); val lip = min(0.003f, drop * 0.05f)
        fun ring(y: (Int) -> Float, g: Float, rad: (Int) -> Float) { val c = mid + (at - mid) * min(1f, g / WITHIN); rings += Array(N) { i -> P3(c.x + way[i].x * rad(i), y(i), c.z + way[i].z * rad(i)) } }
        ring({ 0.0015f }, 0f) { foot[it] }; ring({ -lip }, 0f) { max(rim[it], foot[it] + 0.004f) }
        // Where the base is the wider one its shoulder carries the foot's last snow: a little further out, or millimeters of it would hang.
        val upper = Tabletop(FloatArray(N * 2) { val i = it / 2; val q = rings[1][i]; val far = 0.014f * wide[i]; if (it % 2 == 0) q.x + way[i].x * far else q.z + way[i].z * far }, -drop)
        if (sky == null) return RockMesh(FloatArray(0), FloatArray(0), ByteArray(0), ByteArray(0), FloatArray(0), 0) to upper
        for ((k, f) in downs.withIndex()) { val sway = FloatArray(N) { r(-0.012f, 0.012f) + (if (k == 0) r(-0.02f, 0.05f) else 0f) + lift[it] * 4 * f * (1 - f) * (if (k == 0) 0.3f else 1f) }; val knob = FloatArray(N) { r(-0.09f, 0.09f) }
            ring({ -(f + sway[it]) * drop }, f) { i ->
                val step = if (downs.size == 4) k == 0 || k < 3 && broken[0][i] else k == 0 || k in 2..3 && broken[0][i] || k in 5..6 && broken[1][i] || k == 4
                val lean = (1f - f / ends[i] + (if (f < ends[i]) knob[i] else 0f)).coerceIn(0f, 1f); val body = if (stand[i] >= rim[i]) rim[i] + (stand[i] - rim[i]) * (if (step) outs[k] else f) else stand[i] + (rim[i] - stand[i]) * lean
                max(0.05f, body - min(cut[i] * tall, body * 0.32f) * min(1f, f / 0.25f) * (1f - 0.35f * f) + min(0f, rough(0.008f))) }
        }
        val low = FloatArray(N) { max(0.05f, stand[it] - min(cut[it] * tall, stand[it] * 0.32f) * 0.60f) }; val heap = FloatArray(N) { snow * r(0.45f, 1f) }; val run = FloatArray(N) { r(0.45f, 1f) * drift }
        ring({ -drop + heap[it] }, 1f) { low[it] }; ring({ -drop }, 1f) { min(low[it] + run[it], room[it]) }

        val sun = Tones.toward(sky); val pos = ArrayList<Float>(); val nor = ArrayList<Float>(); val paint = ArrayList<Byte>(); val band = ArrayList<Byte>(); val shade = ArrayList<Float>()
        // Dim under an overhang, where that is what says that the mountain rests on it.
        fun open(p: P3) = if (wide.average() > 0.6) 1f else (0.62f + 0.38f * (-p.y / min(drop, 0.16f))).coerceIn(0.62f, 1f)
        fun face(a: P3, b: P3, c: P3, white: Boolean) {
            val q = (b - a).cross(c - a).unit(); val t = if (q.y < -0.62f) Tones.DEEP else Tones.band(q dot sun)
            for (p in arrayOf(a, b, c)) { pos += p.x; pos += p.y; pos += p.z; shade += open(p) }; nor += q.x; nor += q.y; nor += q.z
            paint += (if (white) RockMesh.SNOW else RockMesh.STONE).toByte(); band += (if (white) min(t, Tones.SHADE) else t).toByte()
        }
        val cap = P3(mid.x, 0.0015f, mid.z); val sole = P3(at.x, -drop, at.z); val last = rings.size - 1
        // The foot's snow runs down over the shoulder in tongues, and lies on the steps in patches.
        val tongue = BooleanArray(N) { !cleft[it] && rnd.nextFloat() < 0.45f }; val patch = BooleanArray(N) { rnd.nextFloat() < 0.6f }
        for (i in 0 until N) { val j = (i + 1) % N
            face(cap, rings[0][j], rings[0][i], false); face(sole, rings[last][i], rings[last][j], false)
            for (k in 0 until last) { val u = rings[k]; val l = rings[k + 1]
                fun white(a: P3, b: P3, c: P3) = k == 0 || k == last - 1 || (b - a).cross(c - a).unit().y.let { y -> k == 1 && y > 0.30f || k > 1 && y > 0.50f && patch[i] || k == 2 && y > 0.10f && tongue[i] }
                fun put(a: P3, b: P3, c: P3) = face(a, b, c, white(a, b, c))
                // Split along the shorter way across.
                if (u[i].to(l[j]) <= u[j].to(l[i])) { put(u[i], u[j], l[j]); put(u[i], l[j], l[i]) } else { put(u[i], u[j], l[i]); put(u[j], l[j], l[i]) } }
        }
        // A few stones that came down, where there is room for them.
        repeat(6) { val i = rnd.nextInt(N); val size = r(0.007f, 0.014f); val turn = r(0f, 1.5f); val high = size * r(0.9f, 1.4f); val t = stand[i] + drift + 0.012f + size; if (t < room[i] - size) {
            val c = P3(at.x + way[i].x * t, -drop, at.z + way[i].z * t); val o = Array(4) { q -> c + P3(cos(turn - q * TURN / 4), 0f, sin(turn - q * TURN / 4)) * size }; val tip = c + P3(size * 0.3f, high, 0f)
            for (q in 0..3) { val n = (q + 1) % 4; face(o[q], o[n], tip, false); face(c, o[n], o[q], false) } } }
        return RockMesh(pos.toFloatArray(), nor.toFloatArray(), paint.toByteArray(), band.toByteArray(), shade.toFloatArray(), paint.size) to upper
    }
}
