package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif

/** A tool, not a test: for each page, the seed whose rock leaves its ropes the most room, by the shape first and then by the real Massif. Run it like Nudge.kt after terrain/ has changed. */
fun main(args: Array<String>) {
    val tu = Tuning()
    fun room(p: Page): Pair<Float, String> { val rock = Massif(p.level).placed(Stand(P3.ZERO, 0f, Base.Cloud), NoSurfaces); return p.ropes.map { (a, b) -> tu.rockDip - deepest(rock, p.level.rope(a, b, tu), tu) to "$a-$b" }.minByOrNull { it.first }!! }
    fun unseen(p: Page): List<String> { val rock = Massif(p.level).placed(Stand(P3.ZERO, 0f, Base.Cloud), NoSurfaces); val eye = Bounds().eye
        return (listOf(p.level.camp.key) + p.level.legs.flatMap { it.way }).distinct().filter { k -> !p.level.seen(k) { h -> rock.along(eye, (h - eye).unit(), eye.to(h) - .002f) == null } } }
    for (p in Pages.all) if (args.isEmpty() || p.level.id.toString() in args) {
        val v = p.level; val now = room(p); println("${v.id}: hidden ${unseen(p)}"); blocks(p); println("${v.id}: seed ${v.seed} leaves %.1f mm (${now.second})".format(now.first * 1000)); if (now.first >= .012f && unseen(p).isEmpty()) continue
        val some = (1..300).toList().parallelStream().map { val q = p.with(v.ledges, v.legs, v.peaks, it); it to dips(q, tu).values.max() + hidden(q).size }.toList().sortedBy { it.second }.take(8)
        val best = some.map { (n, d) -> Triple(n, d, room(p.with(v.ledges, v.legs, v.peaks, n))) }.maxByOrNull { it.third.first - if (unseen(p.with(v.ledges, v.legs, v.peaks, it.first)).isEmpty()) 0f else 1f }!!
        println("SEED ${v.id} ${best.first}: %.1f mm (${best.third.second}), shape %.1f, hidden ${unseen(p.with(v.ledges, v.legs, v.peaks, best.first))}".format(best.third.first * 1000, best.second * 1000))
    }
}
/** What stands before the heads on each ledge of [p]'s ways: how far short of the head the look ends, and near which ledge. */
internal fun blocks(p: Page) {
    val rock = Massif(p.level).placed(Stand(P3.ZERO, 0f, Base.Cloud), NoSurfaces); val eye = Bounds().eye
    for (k in p.level.legs.flatMap { it.way }.distinct()) for ((i, h) in p.level.heads(k).withIndex()) {
        val q = rock.along(eye, (h - eye).unit(), eye.to(h) - .002f) ?: continue
        println("   $k head $i: rock ${"%.0f".format(q.at.to(h) * 1000)} mm before it at ${q.at.x}, ${q.at.y}, ${q.at.z}, by ${p.level.ledges.minByOrNull { it.at.to(q.at) }!!.key}; by the shape ${k in hidden(p)}")
    }
}
