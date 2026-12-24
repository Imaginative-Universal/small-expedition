package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Shape

/**
 * How deep each of the page's ropes dips into the mountain's rock, metres, negative where it hangs clear. It asks the rock's
 * shape before it is made into facets: a few milliseconds instead of most of a second, and a few millimetres off the
 * Massif's answer, so ask for some to spare.
 */
internal fun dips(p: Page, tu: Tuning = Tuning()): Map<Pair<String, String>, Float> {
    val s = Shape(p.level); val out = LinkedHashMap<Pair<String, String>, Float>(); val ends = tu.rockEnds - 0.005f; val f = FloatArray(3)
    for (r in p.ropes) {
        val a = p.level.ledge(r.first).at; val b = p.level.ledge(r.second).at; val c = Curve(tu); c.set(a, b); val n = (c.length / 0.02f).toInt(); var worst = -1f
        for (i in 1 until n) {
            c.point(i / n.toFloat(), f); val q = P3(f[0], f[1], f[2]); if (q.to(a) < ends || q.to(b) < ends) continue
            val far = s.focus(q.x, q.y, q.z, 0.03f); worst = maxOf(worst, -(if (far != 0f) far else s.at(q.x, q.y, q.z)))
        }
        out[r] = worst
    }
    return out
}
