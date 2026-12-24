package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif

/** A tool, not a test: which ropes cross, and which run behind rock, seated and standing. Arguments: levels, or f<seed>-<stage>. */
fun main(a: Array<String>) {
    val tu = Tuning(); val b = Bounds()
    for (k in a.toList().ifEmpty { (1..8).map { "$it" } }) {
        val p = if (k[0] == 'f') k.drop(1).split('-').let { Free.page(it[0].toInt(), it[1].toInt()) } else Pages.all[k.toInt() - 1]
        val rock = Massif(p.level).placed(Stand(P3.ZERO, 0f, Base.Top), NoSurfaces); println("== $k ${p.level.name}: ${Check().faults(p)}")
        val mine = Rock(p)
        if (System.getenv("WHERE") != null) for (e in b.eyes) for ((r, h) in covered(p, tu) { r, h -> mine.veil(r, h, e) }) if (h > DIPPED) {
            val c = p.level.rope(r.first, r.second, tu)
            println("   eye %.2f ${r.first}-${r.second}: ".format(e.y) + (1..19).mapNotNull { i -> val q = c.at(i / 20f); val w = rock.along(e, (q - e).unit(), e.to(q) - 0.006f) ?: return@mapNotNull null; val x = w.at; val near = p.level.ledges.minByOrNull { it.at.to(x) }!!
                "%d%% by (%.0f %.0f %.0f) %s %.0f mm in front".format(i * 5, x.x * 100, x.y * 100, x.z * 100, near.key, x.to(q) * 1000) })
        }
        for ((n, e) in listOf("seated", "standing").zip(b.eyes)) {
            println("   $n: cross ${crossings(p, tu, e)}")
            println("   $n: behind rock " + covered(p, tu) { r, h -> mine.veil(r, h, e) }.filter { it.value > 0 }.map { (r, s) -> "${r.first}-${r.second} %.0f%%".format(s * 100) })
        }
    }
}
