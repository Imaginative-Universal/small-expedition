package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.*
import kotlin.math.abs
import kotlin.random.Random

/**
 * A tool, not a test: moves a page's ledges by whole centimetres, as little as it can, until [Check] is content, and prints
 * the new numbers. After simtest.sh:
 *   java -cp "build/simtest-levels/classes;<kotlin-stdlib.jar>" com.jamesashley.expedition.levels.NudgeKt [rock] [id ...]
 * With "rock" the ropes must clear the mountain's rock as well (its shape as designed, before it is made into facets).
 */
fun main(all: Array<String>) {
    rock = "rock" in all; val args = all.filter { it != "rock" }
    for (p in Pages.all) if (args.isEmpty() || p.level.id.toString() in args) {
        println("== ${p.level.id} ${p.level.name}"); Check().faults(p).forEach { println("   was: $it") }
        if (Check().faults(p).isEmpty() && (!rock || dips(p, true) == 0f)) { println("   stands"); Check(handsOff = true).faults(p).forEach { println("   without a palm: $it") }; continue }
        val best = (1..if (rock) 8 else TRIES).toList().parallelStream().map { nudge(p, Random(it)) }.toList().minByOrNull { cost(p, it) }!!; if (rock) dips(best, true)
        val left = Check().faults(best); left.forEach { println("   STILL: $it") }; Check(handsOff = true).faults(best).forEach { println("   without a palm: $it") }
        for ((o, n) in p.level.ledges.zip(best.level.ledges)) println("   ${n.key} ${cm(n.at)}" + if (o.at.to(n.at) > .004f) "   was ${cm(o.at)}" else "")
        for (k in best.level.peaks) println("   peak ${cm(k.tip)}, ${Math.round(k.footX * 100)}, ${Math.round(k.footZ * 100)}, ${Math.round(k.radius * 100)}")
        for ((o, n) in p.level.legs.zip(best.level.legs)) println("   coil ${n.coil} was ${o.coil}")
    }
}
private const val TRIES = 24
private var rock = false
/** How deep the ropes of [p] dip into rock, over what is wanted, summed, in centimetres. */
private fun dips(p: Page, say: Boolean): Float {
    var sum = 0f; for ((r, d) in dips(p)) if (d > DIP) { sum += (d - DIP) * 100; if (say) println("   rock: ${r.first}-${r.second} ${d * 1000} mm") }; return sum
}
/** Stricter than RockTest asks: the rock may still be shaped a little differently. */
private const val DIP = -0.006f
private fun cm(p: P3) = "${Math.round(p.x * 100)}, ${Math.round(p.y * 100)}, ${Math.round(p.z * 100)}"
private fun cost(from: Page, p: Page): Float =
    Check().faults(p).sumOf { 20.0 + 10 * it.by }.toFloat() + (if (rock) dips(p, false) * 12 else 0f) +
        from.level.ledges.zip(p.level.ledges).sumOf { (a, b) -> (a.at.to(b.at) * 100).toDouble().let { it + it * it * .05 } }.toFloat() + from.level.peaks.zip(p.level.peaks).sumOf { (a, b) -> a.tip.to(b.tip) * 60.0 + abs(a.footX - b.footX) * 30 + abs(a.footZ - b.footZ) * 30 }.toFloat() +
        from.level.legs.zip(p.level.legs).sumOf { (a, b) -> abs(a.coil - b.coil) * 40.0 }.toFloat()

private fun nudge(from: Page, r: Random): Page {
    var now = from; var c = cost(from, now); var best = now; var bc = c; val steps = if (rock) 2500 else 9000
    for (s in 0 until steps) {
        val heat = (if (rock) 5f else 12f) * (1 - s / steps.toFloat()); val v = now.level
        val next = if (r.nextInt(6) == 0) { val i = r.nextInt(v.legs.size); now.with(v.ledges, v.legs.mapIndexed { j, l -> if (j != i) l else Leg(l.goal, Math.round(l.coil * 100 + r.nextInt(-5, 6)) / 100f, l.way, l.flag, l.basket, l.sky) }, v.peaks) }
        else if (rock && r.nextInt(5) == 0) { val i = r.nextInt(v.peaks.size); fun d() = r.nextInt(-2, 3) / 100f
            val x = d(); val z = d()
            now.with(v.ledges, v.legs, v.peaks.mapIndexed { j, k -> if (j != i) k else Peak(k.tip + P3(x, d(), z), k.footX + x, k.footZ + z, k.radius) }) }
        else { val i = r.nextInt(v.ledges.size); val m = if (r.nextInt(4) == 0) 5 else 1; fun d() = r.nextInt(-m, m + 1) / 100f
            now.with(v.ledges.mapIndexed { j, l -> if (j != i) l else (l.at + P3(d(), d(), d())).let { a -> LedgeSpec(l.key, a, P3(a.x, 0f, a.z + .45f).unit(), l.ground) } }, v.legs, v.peaks) }
        val n = cost(from, next)
        if (n < c || r.nextFloat() < kotlin.math.exp(-(n - c) / (heat + .05f))) { now = next; c = n; if (c < bc) { best = now; bc = c } }
    }
    return best
}
