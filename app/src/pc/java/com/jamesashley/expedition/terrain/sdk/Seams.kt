package com.jamesashley.expedition.view

import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.terrain.RockMesh
import kotlin.math.*

/**
 * How well the pieces of the drawn mountain meet: every facet goes through its piece's pivot and the float matrix its entity
 * gets, then the two sides of every edge that two pieces share are compared. Run by seams.sh; not part of simtest.sh, which
 * does not compile view/.
 */
fun main() {
    val spot = FloatArray(5); val yaw = 0.6f; val foot = P3(0.37f, 0.72f, -1.13f); val c = cos(yaw); val s = sin(yaw)
    for (v in Levels.all) {
        val rock = Massif(v)
        for ((what, m) in listOf("rock" to rock.mesh, "cloud" to rock.cloud, "wall" to rock.wall)) {
            val pieces = Cutter.cut(m, v); val of = arrayOfNulls<Piece>(m.count); for (p in pieces) for (f in p.facets) of[f] = p
            /** The corner as the entity puts it into the room. */
            fun world(i: Int, t: Float): P3 { val p = of[i / 3]!!; Rise.at(p, t, spot); val x = m.pos[i * 3] - p.pivot.x; val y = m.pos[i * 3 + 1] - p.pivot.y; val z = m.pos[i * 3 + 2] - p.pivot.z
                val w = spot[3]; val h = spot[4]; val tx = foot.x + (c * spot[0] + s * spot[2]); val tz = foot.z + (-s * spot[0] + c * spot[2]); return P3(c * w * x + s * w * z + tx, h * y + (foot.y + spot[1]), -s * w * x + c * w * z + tz) }
            fun raw(i: Int) = P3(m.pos[i * 3], m.pos[i * 3 + 1], m.pos[i * 3 + 2])
            val edge = HashMap<Pair<P3, P3>, Int>(); for (f in 0 until m.rock) for (k in 0..2) edge[raw(f * 3 + k) to raw(f * 3 + (k + 1) % 3)] = f * 3 + k
            var seams = 0; var apart = 0; var bits = 0; var worst = 0f; var alone = 0; var joints = 0; var rising = 0f; var holes = 0
            for ((e, i) in edge) {
                if (e.first == e.second) continue
                val j = edge[e.second to e.first]
                if (j == null) { alone++; val d = e.second - e.first; val l = d dot d; if (edge.keys.any { val q = it.first - e.first; val t = (q dot d) / l; t > 0.001f && t < 0.999f && (q - d * t).len() < 5e-5f }) joints++; continue }
                if (i > j || of[i / 3] === of[j / 3]) continue
                seams++; val a = i; val b = i / 3 * 3 + (i + 1) % 3; val a2 = j / 3 * 3 + (j + 1) % 3; val g = max(world(a, Rise.LONG).to(world(a2, Rise.LONG)), world(b, Rise.LONG).to(world(j, Rise.LONG)))
                worst = max(worst, g); if (g > 5e-5f) apart++; if (g > 0f) bits++
                // Seen from nine heads: do both copies of a corner fall on the same 256th of a pixel? If not, the edge can show pinholes.
                if (g > 0f) for (h in 0..8) { val ex = foot.x + s * 0.8f + 0.03f * (h % 3); val ey = foot.y + 0.45f + 0.02f * (h / 3); val ez = foot.z + c * 0.8f
                    fun px(p: P3): Pair<Int, Int> { val qx = p.x - ex; val qy = p.y - ey; val qz = p.z - ez; val far = -(s * qx + c * qz); return ((c * qx - s * qz) / far * 1100f * 256f).roundToInt() to (qy / far * 1100f * 256f).roundToInt() }
                    if (px(world(a, Rise.LONG)) != px(world(a2, Rise.LONG)) || px(world(b, Rise.LONG)) != px(world(j, Rise.LONG))) holes++ }
                for (n in 1..29) rising = max(rising, world(a, n * 0.1f).to(world(a2, n * 0.1f)))
            }
            println("level ${v.id} $what: ${pieces.size} pieces, $seams seam edges; at rest $apart apart by over 0.05 mm, worst %.6f mm, $bits not bit for bit the same, %.1f a view can show pinholes; $alone edges without a partner, $joints T-joints; widest while rising %.1f mm".format(worst * 1000, holes / 9f, rising * 1000))
        }
    }
}
