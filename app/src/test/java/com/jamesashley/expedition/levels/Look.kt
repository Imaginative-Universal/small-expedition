package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif

/** A tool, not a test: which ropes cross, and which run behind rock, seated and standing. Arguments: levels, or f<seed>-<stage>. */
fun main(a: Array<String>) {
    val tu = Tuning(); val b = Bounds()
    for (k in a.toList().ifEmpty { (1..8).map { "$it" } }) {
        val p = if (k[0] == 'f') k.drop(1).split('-').let { Free.page(it[0].toInt(), it[1].toInt()) } else Pages.all[k.toInt() - 1]
        val rock = Massif(p.level).placed(Stand(P3.ZERO, 0f, Base.Top), NoSurfaces); println("== $k ${p.level.name}: ${Check().faults(p)}")
        for ((n, e) in listOf("seated", "standing").zip(b.eyes)) {
            println("   $n: cross ${crossings(p, tu, e)}")
            println("   $n: behind rock " + covered(p, tu) { h -> rock.along(e, (h - e).unit(), e.to(h) - 0.006f) == null }.filter { it.value > 0 }.map { (r, s) -> "${r.first}-${r.second} %.0f%%".format(s * 100) })
        }
    }
}
