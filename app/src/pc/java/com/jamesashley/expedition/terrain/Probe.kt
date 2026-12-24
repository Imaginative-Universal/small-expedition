package com.jamesashley.expedition.terrain
import com.jamesashley.expedition.levels.Levels
import org.junit.Test
/** Not a check: how long the parts of a mountain take, best of five; and what of a wall's mountain looks back without lying on the wall. */
class Probe {
    @Test fun times() { for (v in Levels.all) { fun best(f: () -> Unit) = (0..4).minOf { val t = System.nanoTime(); f(); (System.nanoTime() - t) / 1000000f }
        var m = Massif(v); val a = best { m = Massif(v) }; println("${v.id}: whole %.0f; shape alone %.1f; one thread %.0f, ${Skinner.THREADS} threads %.0f for sampling and skin; ${m.log}".format(a, best { Shape(v) }, best { Skinner(Shape(v), 1).let { it.hanging(); it.skin() } }, best { Skinner(Shape(v)).let { it.hanging(); it.skin() } })) } }
    @Test fun backs() { for (v in Levels.all) { val s = Massif(v).rooted.skin; var n = 0; var worst = 0f; var where = ""
        for (f in 0 until s.tris) { val p = (0..2).map { k -> val i = s.t[f * 3 + k] * 3; com.jamesashley.expedition.sim.P3(s.v[i], s.v[i + 1], s.v[i + 2]) }; val x = (p[1] - p[0]).cross(p[2] - p[0]); if (x.unit().z < -0.9f && p.any { it.z != -Shape.BACK && it.z < Massif.BEHIND }) { n++; val a = x.len() / 2 * 1e6f; if (a > worst) { worst = a; where = "$p" } } }
        println("${v.id}: $n look back off the wall, the largest %.0f mm2 $where".format(worst)) } }
}
