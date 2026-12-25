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
 * hands. It leaves the foot as a corbel, gathers into a ribbed buttress and stands in a ring of snow. One closed mesh in the
 * mountain's frame, its paints and bands of light the mountain's own; no ledge and nothing that looks like one. No SDK, any thread.
 */
object Plinth {
    /** Less than this is no gap to fill, metres. */
    const val LEAST = 0.02f
    /** From so far down (share of the drop) everything stays over the real top; higher up the rock leans out as the foot does. */
    const val WITHIN = 0.62f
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
    fun under(m: Massif, drop: Float, top: Tabletop, sky: Sky = m.level.sky): RockMesh? {
        if (!(drop >= LEAST)) return null
        val rnd = Random(m.level.seed * 7919L + 1301); fun r(a: Float, b: Float) = a + (b - a) * rnd.nextFloat()
        // Where it stands: as far inside the top as the foot's own middle allows.
        val mid = P3(0f, 0f, 0.02f); var at = mid; var best = -9f
        for (i in -20..20) for (j in -20..20) { val x = i * 0.02f; val z = 0.02f + j * 0.02f; val g = min(-top.beyond(x, z), 0.30f) - 0.15f * hypot(x - mid.x, z - mid.z); if (g > best) { best = g; at = P3(x, 0f, z) } }
        if (-top.beyond(at.x, at.z) < 0.08f) return null

        val way = Array(N) { val a = TURN * it / N; P3(cos(a), 0f, sin(a)) }
        fun reach(a: Float): Float { val x = cos(a); val z = sin(a); var t = 0.05f; while (t < 0.64f && m.depth(mid.x + x * t, 0.002f, mid.z + z * t) < 0f) t += 0.004f; return t }
        val fine = FloatArray(N * 4) { reach(TURN * it / (N * 4)) }
        // The foot, never past it between two corners either; its spurs of snow run out free.
        val foot = FloatArray(N) { i -> max(0.05f, (-4..4).minOf { fine[(i * 4 + it + N * 4) % (N * 4)] } - 0.008f) }
        val calm = FloatArray(N) { i -> min(foot[i], (-3..3).map { foot[(i + it + N) % N] }.average().toFloat()) }
        // Measured square to the edge, not along the way out: 12 mm of the top stay free everywhere.
        val room = FloatArray(N) { val d = way[it]; var t = 0f; while (t < 0.7f && top.beyond(at.x + d.x * (t + 0.002f), at.z + d.z * (t + 0.002f)) < -0.012f) t += 0.002f; t }
        // Its lower part: as broad as the top lets it, but narrower than what it carries.
        val stand = FloatArray(N) { min(room[it] - 0.022f, calm[it] * 0.82f) }
        // Ribs and gullies from top to bottom, no two alike: buttresses three to five corners broad, a deep cleft between them.
        val rib = FloatArray(N) { r(0.90f, 1.0f) }; val cleft = BooleanArray(N); var c0 = rnd.nextInt(3); while (c0 < N - 1) { cleft[c0] = true; rib[c0] = r(0.58f, 0.74f); c0 += 3 + rnd.nextInt(3) }
        // A low base is nearly upright: spreading over a short way would make a step, and a step looks like a ledge.
        val tall = min(1f, drop / 0.43f); fun rough() = 1f - r(0f, 0.06f) * tall
        // Each buttress ends its lean at a height of its own.
        val ends = FloatArray(N); var e0 = r(0.40f, WITHIN); for (i in 0 until N) { if (cleft[i]) e0 = r(0.36f, WITHIN); ends[i] = e0 }

        val steps = if (drop < 0.10f) floatArrayOf(0f, 0.22f, 0.60f) else if (drop < 0.25f) floatArrayOf(0f, 0.12f, 0.32f, 0.58f, 0.80f) else floatArrayOf(0f, 0.08f, 0.21f, 0.38f, 0.56f, 0.76f)
        val rings = ArrayList<Array<P3>>(); val snow = min(0.020f, drop * 0.28f)
        for ((k, f) in steps.withIndex()) rings += Array(N) { i ->
            val d = way[i]; val g = if (k == 0) 0f else f + r(-0.045f, 0.045f); val lean = (1f - g / ends[i]).coerceIn(0f, 1f)
            // Slimmest a little over the middle, then it spreads again to the toes.
            val slim = 1f - 0.20f * tall * (1f - ((g - 0.55f) / 0.45f).coerceIn(0f, 1f)); val waist = stand[i] * slim * (1f + (rib[i] - 1f) * (1f - 0.45f * tall * g)) * rough()
            val out = min(calm[i] * 0.94f, foot[i]) * (1f + (rib[i] - 1f) * 0.75f) * rough()
            val rad = if (k == 0) foot[i] else waist + max(0f, out - waist) * lean * (0.45f + 0.55f * lean); val c = if (k == 0) mid else mid + (at - mid) * min(1f, g / WITHIN)
            P3(c.x + d.x * rad, if (k == 0) 0.0015f else -g * drop, c.z + d.z * rad)
        }
        rings += Array(N) { val d = way[it]; val rad = stand[it] * (1f + (rib[it] - 1f) * (1f - 0.45f * tall)); P3(at.x + d.x * rad, -drop + snow * r(0.55f, 1f), at.z + d.z * rad) }
        rings += Array(N) { val d = way[it]; val rad = min(stand[it] * (1f + (rib[it] - 1f) * (1f - 0.45f * tall)) + r(0.012f, 0.032f), room[it]); P3(at.x + d.x * rad, -drop, at.z + d.z * rad) }

        val sun = Tones.toward(sky); val pos = ArrayList<Float>(); val nor = ArrayList<Float>(); val paint = ArrayList<Byte>(); val band = ArrayList<Byte>(); val shade = ArrayList<Float>()
        // Dim right under the foot: that is what says that the mountain rests on it.
        fun open(p: P3) = (0.62f + 0.38f * (-p.y / min(drop, 0.16f))).coerceIn(0.62f, 1f)
        fun face(a: P3, b: P3, c: P3, white: Boolean) {
            val q = (b - a).cross(c - a).unit(); val t = if (q.y < -0.62f) Tones.DEEP else Tones.band(q dot sun)
            for (p in arrayOf(a, b, c)) { pos += p.x; pos += p.y; pos += p.z; shade += open(p) }; nor += q.x; nor += q.y; nor += q.z
            paint += (if (white) RockMesh.SNOW else RockMesh.STONE).toByte(); band += (if (white) min(t, Tones.SHADE) else t).toByte()
        }
        val cap = P3(mid.x, 0.0015f, mid.z); val sole = P3(at.x, -drop, at.z); val last = rings.size - 1
        for (i in 0 until N) { val j = (i + 1) % N
            face(cap, rings[0][j], rings[0][i], false); face(sole, rings[last][i], rings[last][j], false)
            for (k in 0 until last) { val u = rings[k]; val l = rings[k + 1]; val white = k == last - 1
                // Split along the shorter way across.
                if (u[i].to(l[j]) <= u[j].to(l[i])) { face(u[i], u[j], l[j], white); face(u[i], l[j], l[i], white) } else { face(u[i], u[j], l[i], white); face(u[j], l[j], l[i], white) } }
        }
        // A few stones that came down, where there is room for them.
        repeat(6) { val i = rnd.nextInt(N); val size = r(0.007f, 0.014f); val turn = r(0f, 1.5f); val high = size * r(0.9f, 1.4f); val t = stand[i] + 0.040f + size; if (t < room[i] - size) {
            val c = P3(at.x + way[i].x * t, -drop, at.z + way[i].z * t); val o = Array(4) { q -> c + P3(cos(turn - q * TURN / 4), 0f, sin(turn - q * TURN / 4)) * size }; val tip = c + P3(size * 0.3f, high, 0f)
            for (q in 0..3) { val n = (q + 1) % 4; face(o[q], o[n], tip, false); face(c, o[n], o[q], false) } } }
        return RockMesh(pos.toFloatArray(), nor.toFloatArray(), paint.toByteArray(), band.toByteArray(), shade.toFloatArray(), paint.size)
    }
}
