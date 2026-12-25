package com.jamesashley.expedition.play

import com.jamesashley.expedition.kit.platform.Ground
import com.jamesashley.expedition.kit.platform.Soup
import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.terrain.Massif
import com.pico.spatial.core.math.Vector3
import org.junit.Test
import kotlin.math.*
import kotlin.random.Random

/**
 * Step 2 of production/reviews/joins-the-room.md, a count and no part of the game: how often is there ONE place on a real wall, else on a real top, for an
 * outcrop beside the mountain: 5 to 25 cm clear of its rock, 0.4 to 0.7 m from the eye, no higher than the highest ledge, 12 x 10 cm of it truly there.
 *   WHAT=Outcrop bash tools/studio/first-rope.sh        ROOM=shots/<name>/<n>-room.f32: the triangles of a real or the emulator's room (tools/studio/extra.sh survey)
 */
class Outcrop {
    private class Rock(level: Level) {
        val high = level.ledges.maxOf { it.at.y }
        /** The rock's outside as points 2 cm apart, in its own frame. */
        val points: List<P3> = Massif(level).mesh(Base.Top).pos.let { p -> val seen = HashSet<Int>(); val out = ArrayList<P3>(); for (i in 0 until p.size / 3) { val x = p[i * 3]; val y = p[i * 3 + 1]; val z = p[i * 3 + 2]; if (y > -0.02f && seen.add(((x / 0.02f).roundToInt() + 500) * 1000000 + ((y / 0.02f).roundToInt() + 100) * 1000 + (z / 0.02f).roundToInt() + 500)) out += P3(x, y, z) }; out }
        fun gap(p: P3): Float { var m = 9f; for (q in points) { val d = q.to(p); if (d < m) m = d }; return m }
    }
    private class Found(val at: P3, val on: Base, val over: Float, val sameTop: Boolean)

    private fun search(g: Ground, eye: P3, s: Stand, rock: Rock): List<Found> {
        val out = ArrayList<Found>(); val c = cos(s.yaw); val n = sin(s.yaw)
        /** Clear of the rock by 5 to 25 cm, measured from the edge of the outcrop, 6 cm from its middle. */
        fun beside(p: P3): Boolean { val x = p.x - s.foot.x; val z = p.z - s.foot.z; return rock.gap(P3(c * x - n * z, p.y - s.foot.y, n * x + c * z)) - 0.06f in 0.05f..0.25f }
        for (f in g.faces) { var u = f.u0 + 0.06f; while (u <= f.u1 - 0.06f) {
            val x = g.ex - f.nx * f.away + f.nz * u; val z = g.ez - f.nz * f.away - f.nx * u; var y = s.foot.y + 0.06f
            while (y <= s.foot.y + rock.high) { val p = P3(x, y, z)
                if (p.to(eye) in 0.4f..0.7f && beside(P3(x + f.nx * 0.05f, y, z + f.nz * 0.05f)) && (0..8).all { k -> val a = (k % 3 - 1) * 0.06f; g.solidAt(x + f.nz * a, y + (k / 3 - 1) * 0.05f, z - f.nx * a) || g.solidAt(x + f.nz * a - f.nx * 0.03f, y + (k / 3 - 1) * 0.05f, z - f.nx * a - f.nz * 0.03f) } &&
                    g.filled(x, y, z, atan2(f.nx, f.nz), -0.06f, 0.06f, -0.05f, 0.10f, 0.09f, 0.15f) == 0f) out += Found(p, Base.Wall, y - s.foot.y, false)
                y += 0.04f }
            u += 0.04f } }
        if (out.isEmpty()) for (i in -17..17) for (j in -17..17) { val x = eye.x + i * 0.04f; val z = eye.z + j * 0.04f
            g.eachLevel(x, z) { y -> val p = P3(x, y, z); if (y > s.foot.y - 0.15f && y <= s.foot.y + rock.high && p.to(eye) in 0.4f..0.7f && beside(p + P3(0f, 0.03f, 0f))) {
                val yaw = atan2(eye.x - x, eye.z - z)
                if (g.cover(x, z, y, yaw, 0.12f, 0.10f) > 0.95f && g.filled(x, y, z, yaw, -0.06f, 0.06f, 0.09f, 0.22f, -0.05f, 0.05f) == 0f) out += Found(p, Base.Top, y - s.foot.y, s.on == Base.Top && abs(y - s.foot.y) < 0.03f) } } }
        return out
    }

    /** The made-up furnished rooms of CampsTest: four walls and six boxes. */
    private fun furnished(rnd: Random): FloatArray {
        fun r(a: Float, b: Float) = a + rnd.nextFloat() * (b - a)
        val half = r(1f, 3f); val s = Soup()
        fun p(x: Float, y: Float, z: Float) = Vector3(x, y, z)
        s.quad(p(-half, 0f, -half), p(half, 0f, -half), p(half, 0f, half), p(-half, 0f, half))
        for ((x, z) in listOf(1f to 0f, -1f to 0f, 0f to 1f, 0f to -1f)) { val a = p(x * half - z * half, 0f, z * half + x * half); val b = p(x * half + z * half, 0f, z * half - x * half); s.quad(a, b, p(b.x, 2.6f, b.z), p(a.x, 2.6f, a.z)) }
        repeat(6) { s.box(r(-1.8f, 1.8f), 0f, r(-1.8f, 1.8f).let { z -> if (abs(z) < 0.5f) z + 1f else z }, r(0.1f, 0.6f), r(0.3f, 1.4f), r(0.1f, 0.5f)) }
        return s.result()
    }

    @Test fun howOftenIsThereAPlace() {
        val rocks = Levels.all.map { Rock(it) }; val asks = Levels.all.map { Camps.Asks(it) }
        fun count(name: String, places: List<Triple<Ground, P3, Float>>) {
            val by = Base.entries.associateWith { IntArray(6) }; var ms = 0L; var worst = 0L
            for ((i, p) in places.withIndex()) { val (g, eye, yaw) = p; val s = Camps.suggest(g, eye, yaw, asks[i % 8]).stand
                val t = System.nanoTime(); val f = search(g, eye, s, rocks[i % 8]); val d = System.nanoTime() - t; if (i > 40 || places.size < 50) { ms += d; worst = max(worst, d) }
                val n = by[s.on]!!; n[0]++; if (f.isNotEmpty()) n[1]++; if (f.any { it.on == Base.Wall }) n[2]++; if (f.any { it.on == Base.Top && !it.sameTop }) n[3]++
                // Of use: off the ground the mountain itself stands on, 8 cm at the least.
                if (f.any { it.over >= 0.08f }) n[4]++; if (f.isNotEmpty() && f.all { it.sameTop }) n[5]++ }
            val all = IntArray(6) { k -> by.values.sumOf { it[k] } }
            println("$name: ${places.size} places to sit or stand, %.1f ms a search, worst %.1f".format(ms / 1e6 / max(1, places.size - (if (places.size < 50) 0 else 41)), worst / 1e6))
            for ((on, n) in by.entries.map { it.key.toString() to it.value } + ("all" to all)) if (n[0] > 0) println("  mountain on $on, ${n[0]}: a place %.0f%%; on a wall %.0f%%, on another top %.0f%%, only on the very table it stands on %.0f%%; one at least 8 cm over the mountain's foot %.0f%%".format(*listOf(1, 2, 3, 5, 4).map { n[it] * 100f / n[0] }.toTypedArray()))
        }
        System.getenv("ROOM")?.takeIf { it.isNotBlank() }?.let { f ->
            val b = java.nio.ByteBuffer.wrap(java.io.File(f).readBytes()).order(java.nio.ByteOrder.LITTLE_ENDIAN).asFloatBuffer(); val tris = FloatArray(b.remaining()).also { b.get(it) }; val floor = (1 until tris.size step 3).map { tris[it] }.sorted()[tris.size / 300]
            for ((name, high) in listOf("seated" to 1.15f, "standing" to 1.60f)) { val out = ArrayList<Triple<Ground, P3, Float>>()
                for (iz in 0..8) for (ix in -4..5) { val e = P3(ix * 0.5f, floor + high, -iz * 0.4f); val g = Ground(tris, e.x, e.y, e.z); if (g.filled(e.x, e.y - 0.35f, e.z, 0f, -0.12f, 0.12f, -0.2f, 0.2f, -0.12f, 0.12f) <= 0.1f) for (q in 0..3) out += Triple(g, e, q * 1.5708f) }
                count("$f, $name", out) }
            return }
        for ((name, high) in listOf("200 furnished rooms, seated" to 1.06f, "200 furnished rooms, standing" to 1.65f)) count(name, (0 until 200).map { seed -> val rnd = Random(seed); val t = furnished(rnd); Triple(Ground(t, 0f, high, 0f), P3(0f, high, 0f), rnd.nextFloat() * 6f - 3f) })
    }
}
