package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif

/** A tool, not a test: for each page, the seed whose rock leaves its ropes the most room, by the shape first and then by the real Massif. Run it like Nudge.kt after terrain/ has changed. */
fun main(args: Array<String>) {
    val tu = Tuning()
    fun room(p: Page): Pair<Float, String> { val rock = Massif(p.level).placed(Stand(P3.ZERO, 0f, Base.Cloud), NoSurfaces); return p.ropes.map { (a, b) -> tu.rockDip - deepest(rock, p.level.ledge(a).at, p.level.ledge(b).at, tu) to "$a-$b" }.minByOrNull { it.first }!! }
    for (p in Pages.all) if (args.isEmpty() || p.level.id.toString() in args) {
        val v = p.level; val now = room(p); println("${v.id}: seed ${v.seed} leaves %.1f mm (${now.second})".format(now.first * 1000)); if (now.first >= .012f) continue
        val some = (1..300).toList().parallelStream().map { val q = p.with(v.ledges, v.legs, v.peaks, it); it to dips(q, tu).values.max() }.toList().sortedBy { it.second }.take(8)
        val best = some.map { (n, d) -> Triple(n, d, room(p.with(v.ledges, v.legs, v.peaks, n))) }.maxByOrNull { it.third.first }!!
        println("SEED ${v.id} ${best.first}: %.1f mm (${best.third.second}), shape %.1f".format(best.third.first * 1000, best.second * 1000))
    }
}
