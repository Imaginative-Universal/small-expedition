package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif

/**
 * A tool, not a test: Free Climb's mountains of which the finished rock hides a rope or a climber, or cuts a rope, and by what:
 * the place in the frame of the nearest ledge (to its side, out from the face, over its top, millimetres), and whether the
 * maker's own quick look at the shape saw it. Arguments: from, until (the seeds; the stage is 1 + seed % 10).
 */
fun main(a: Array<String>) {
    val tu = Tuning(); val b = Bounds(); var bad = 0; var slow = 0L; var most = 0L; var tries = 0; var longest = 0; var stood = 0
    for (i in a[0].toInt() until a[1].toInt()) {
        val from = System.nanoTime(); var k = 0; var p: Page? = null; while (p == null && k < Free.TRIES) p = Free.attempt(i, 1 + i % 10, k++); tries += k; longest = maxOf(longest, k); if (p == null) { stood++; println("free $i: a stand-in"); p = Free.page(i, 1 + i % 10) }; val took = (System.nanoTime() - from) / 1000000; slow += took; most = maxOf(most, took)
        val v = p.level; val m = Massif(v); val rock = m.placed(Stand(P3.ZERO, 0f, Base.Cloud), NoSurfaces); val mine = Rock(p)
        val f = mine.faults().map { it.text }.filter { "rock" in it }; if (f.isEmpty()) continue
        val shape = com.jamesashley.expedition.terrain.Shape(v); bad++; println("free $i stage ${1 + i % 10} ${m.guise} ${v.sky}: $f")
        for (e in b.eyes) for ((r, share) in covered(p, tu) { r, h -> mine.veil(r, h, e) }) if (share > DIPPED) {
            val c = v.rope(r.first, r.second, tu); println("   eye %.2f ${r.first}-${r.second} %.0f%%".format(e.y, share * 100))
            for (k in 1 until 20) { val h = c.at(k / 20f); val s = rock.along(e, (h - e).unit(), e.to(h) - 0.006f) ?: continue; val l = v.ledges.minByOrNull { it.at.to(s.at) }!!; val d = s.at - l.at
                println("      %d%% by ${l.key} ${m.kind(l.key)} ${l.ground}: side %.0f, out %.0f, over %.0f; %.0f before it; quick look says ${v.over(r, h, e, tu)}, the shape is %.1f away there, first met ${shape.between(h, e, 0.02f)?.let { q -> "%.0f before it".format(q.to(h) * 1000) }}".format(k * 5, (d.x * l.out.z - d.z * l.out.x) * 1000, (d.x * l.out.x + d.z * l.out.z) * 1000, d.y * 1000, s.at.to(h) * 1000, shape.at(s.at.x, s.at.y, s.at.z) * 1000)) }
        }
    }
    println("BEHIND ${a[0]}-${a[1]}: $bad bad; thought up in ${slow / (a[1].toInt() - a[0].toInt())} ms on average, $most at most; tries ${tries / (a[1].toFloat() - a[0].toInt())} on average, $longest at most; $stood stand-ins")
}
