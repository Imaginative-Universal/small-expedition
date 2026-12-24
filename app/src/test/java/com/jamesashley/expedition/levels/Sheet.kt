package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.*

/** A tool, not a test: prints the numbers of design/levels/ as they stand in [Pages], one fact a line. Run it like Nudge.kt. */
fun main() {
    val tu = Tuning()
    fun f(v: Float) = "%.2f".format(java.util.Locale.ROOT, v)
    fun cm(v: Float) = Math.round(v * 100)
    for (p in Pages.all) {
        val v = p.level; val id = v.id; fun hop(a: String, b: String) = v.ledge(a).at to v.ledge(b).at
        for (l in v.ledges) println("L|$id|${l.key}|${cm(l.at.x)}|${cm(l.at.y)}|${cm(l.at.z)}")
        for (l in v.peaks) println("P|$id|${cm(l.tip.x)}, ${cm(l.tip.y)}, ${cm(l.tip.z)}|${cm(l.footX)}, ${cm(l.footZ)}|${cm(l.radius)}")
        for ((i, l) in v.legs.withIndex()) {
            val hops = (listOf(v.start(i)) + l.way).zipWithNext().filter { it !in p.palms }
            println("G|$id|${i + 1}|${f(l.coil)}|${f(hops.map { (a, b) -> hop(a, b).let { Hang.length(it.first, it.second, tu) } }.sum())}|${if (v.iceOn(i)) "again" else ""}")
            for ((a, b) in hops) hop(a, b).let { (q, r) -> println("C|$id|$a-$b ${if (a to b in p.zips) "zip, falls ${cm(q.y - r.y)} over ${cm(Hang.run(q, r, tu))}" else f(Hang.steepest(q, r, tu))}") }
        }
        for ((a, b) in p.red) hop(a, b).let { (q, r) -> println("C|$id|$a-$b ${f(Hang.steepest(q, r, tu))} (red)") }
        for ((a, b) in p.shut) hop(a, b).let { (q, r) -> println("C|$id|$a-$b on foot ${f(Hang.steepest(q, r, tu))} (cannot be walked back)") }
        for (o in p.pays) println("C|$id|also in leg ${o.leg + 1}: ${v.start(o.leg)}-${o.way.joinToString("-")}, ${f((listOf(v.start(o.leg)) + o.way).zipWithNext().map { (a, b) -> hop(a, b).let { Hang.length(it.first, it.second, tu) } }.sum())} m")
        for (o in p.dear) println("C|$id|too dear in leg ${o.leg + 1}: ${v.start(o.leg)}-${o.way.joinToString("-")}, ${f((listOf(v.start(o.leg)) + o.way).zipWithNext().map { (a, b) -> hop(a, b).let { Hang.length(it.first, it.second, tu) } }.sum())} m")
    }
}
