package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.*
import kotlin.math.abs
import kotlin.random.Random

/**
 * A tool, not a test: moves a page's ledges by whole centimetres, as little as it can, until [Check] is content, and prints
 * the new numbers. After simtest.sh:
 *   java -cp "build/simtest-levels/classes;<kotlin-stdlib.jar>" com.jamesashley.expedition.levels.NudgeKt [rock] [id ...]
   LAG=0.34: and until the first rope can be aimed by a head that stops this share of the way short ([slip])
 * With "rock" the ropes must clear the mountain's rock as well (its shape as designed, before it is made into facets).
 */
fun main(all: Array<String>) {
    rock = "rock" in all; val args = all.filter { it != "rock" }
    if ("lag" in args) { for (p in Pages.all) println("${p.level.id}: a head may stop %.2f short before the first rope goes to ${slip(p).second}".format(slip(p).first)); return }
    for (p in Pages.all) if (args.isEmpty() || p.level.id.toString() in args) {
        println("== ${p.level.id} ${p.level.name}"); if (rock) buried(p).forEach { println("   behind rock: $it") }; Check().faults(p).forEach { println("   was: $it") }
        if (slip(p).first >= LAG && Check().faults(p).isEmpty() && (!rock || dips(p, true) == 0f && buried(p).isEmpty() && hidden(p).isEmpty())) { println("   stands"); Check(handsOff = true).faults(p).forEach { println("   without a palm: $it") }; continue }
        val best = run { val real = rock; rock = false; val free = (1..TRIES).toList().parallelStream().map { nudge(p, Random(it)) }.toList().sortedBy { plain(p, it) }; rock = real
            println("   without the rock: " + free.map { "%.0f".format(plain(p, it)) } + " " + free[0].level.ledges.map { "${it.key} ${cm(it.at)}" } + " " + Check().faults(free[0]).size); if (real) free.take(2).withIndex().toList() else emptyList<IndexedValue<Page>>().also { if (!real) best0 = free[0] } }
            .let { l -> if (l.isEmpty()) listOf(best0!!).stream() else l.parallelStream().map { (i, f) -> nudge(p, Random(i), f) } }.toList().minByOrNull { cost(p, it) }!!; if (rock) { dips(best, true); buried(best).forEach { println("   STILL behind rock: $it") }; hidden(best).forEach { println("   STILL hidden: $it") } }
        val left = Check().faults(best); left.forEach { println("   STILL: $it") }; Check(handsOff = true).faults(best).forEach { println("   without a palm: $it") }
        for ((o, n) in p.level.ledges.zip(best.level.ledges)) println("   ${n.key} ${cm(n.at)}" + if (o.at.to(n.at) > .004f) "   was ${cm(o.at)}" else "")
        for (k in best.level.peaks) println("   peak ${cm(k.tip)}, ${Math.round(k.footX * 100)}, ${Math.round(k.footZ * 100)}, ${Math.round(k.radius * 100)}")
        for ((o, n) in p.level.legs.zip(best.level.legs)) println("   coil ${n.coil} was ${o.coil}"); println("   head: %.2f before ${slip(best).second}, was %.2f".format(slip(best).first, slip(p).first))
    }
}
private const val TRIES = 6
private val LAG = (System.getenv("LAG") ?: "0").toFloat()
/**
 * Without eye tracking the head stops short of what the eyes are on, 0.10 to 0.35 of the way from the mountain's middle, and the game sets the look right
 * by what the pinch at the camp has shown ([Face]). The share at which the first rope then goes to another ledge that it reaches, and which one.
 */
private fun slip(p: Page): Pair<Float, String> {
    val tu = Tuning(); val v = p.level; val e = P3(0f, 0.60f, 0.76f); val mid = P3(0f, 0.3f, 0f); val a = v.camp.at; val b = v.ledge(v.legs[0].way[0]).at
    val others = v.ledges.filter { it.at != a && it.at != b && Hang.length(a, it.at, tu) <= v.legs[0].coil }; var lag = 0f
    while (lag < 0.5f) {
        fun head(q: P3) = (mid + (q - mid) * (1 - lag) - e).unit()
        val f = Face(tu); f.takes(e, head(a), a); val l = f.meant(head(b))
        fun off(q: P3) = (q - e).unit() dot l
        others.firstOrNull { off(it.at) > off(b) }?.let { return lag to it.key }; lag += 0.01f
    }
    return 0.5f to "none"
}
/** How long one search with the rock goes on; NUDGE="60" for longer. */
private val SECONDS = (System.getenv("NUDGE") ?: "45").toFloat()
private var rock = false
/** How deep the ropes of [p] dip into rock, over what is wanted, summed, in centimetres. */
private fun dips(p: Page, say: Boolean): Float {
    var sum = 0f; for ((r, d) in dips(p)) if (d > DIP) { sum += (d - DIP) * 100; if (say) println("   rock: ${r.first}-${r.second} ${d * 1000} mm") }; return sum
}
/** Stricter than RockTest asks: the rock may still be shaped a little differently. */
private const val DIP = -0.006f
private fun cm(p: P3) = "${Math.round(p.x * 100)}, ${Math.round(p.y * 100)}, ${Math.round(p.z * 100)}"
private fun cost(from: Page, p: Page): Float = plain(from, p) + rocky(p)
/** What the rock says of [p]: dear to ask. */
private fun rocky(p: Page): Float = if (!rock) 0f else dips(p, false) * 12 + buried(p).values.sumOf { 25 + 120.0 * it }.toFloat() + hidden(p).size * 40f
private fun plain(from: Page, p: Page): Float =
    Check().faults(p).sumOf { 20.0 + 10 * it.by }.toFloat() + maxOf(0f, LAG - slip(p).first) * 1500 +
        from.level.ledges.zip(p.level.ledges).sumOf { (a, b) -> (a.at.to(b.at) * 100).toDouble().let { it + it * it * .05 } }.toFloat() + from.level.peaks.zip(p.level.peaks).sumOf { (a, b) -> a.tip.to(b.tip) * 60.0 + abs(a.footX - b.footX) * 30 + abs(a.footZ - b.footZ) * 30 }.toFloat() +
        from.level.legs.zip(p.level.legs).sumOf { (a, b) -> abs(a.coil - b.coil) * 40.0 }.toFloat()

private var best0: Page? = null
/** Searches on from [start], as near to [from] as it can. */
private fun nudge(from: Page, r: Random, start: Page = from): Page {
    var now = start; var c = cost(from, now); var best = now; var bc = c; val from0 = System.nanoTime(); val long = if (rock) SECONDS else 4f
    while (true) {
        val s = (System.nanoTime() - from0) / 1e9f / long; if (s >= 1f) break
        val heat = (if (rock) 6f else 12f) * (1 - s) * (1 - s); val v = now.level
        val next = if (r.nextInt(6) == 0) { val i = r.nextInt(v.legs.size); now.with(v.ledges, v.legs.mapIndexed { j, l -> if (j != i) l else Leg(l.goal, Math.round(l.coil * 100 + r.nextInt(-5, 6)) / 100f, l.way, l.flag, l.basket, l.sky) }, v.peaks) }
        else if (rock && r.nextInt(5) == 0) { val i = r.nextInt(v.peaks.size); fun d() = r.nextInt(-2, 3) / 100f
            val x = d(); val z = d()
            now.with(v.ledges, v.legs, v.peaks.mapIndexed { j, k -> if (j != i) k else Peak(k.tip + P3(x, d(), z), k.footX + x, k.footZ + z, k.radius) }) }
        else { val i = r.nextInt(v.ledges.size); val m = if (r.nextInt(4) == 0) 5 else 1; fun d() = r.nextInt(-m, m + 1) / 100f
            now.with(v.ledges.mapIndexed { j, l -> if (j != i) l else (l.at + P3(d(), d(), d())).let { a -> LedgeSpec(l.key, a, P3(a.x, 0f, a.z + .45f).unit(), l.ground) } }, v.legs, v.peaks) }
        // The dice first: the rock is asked only for a step that would be taken if it had nothing against it.
        val most = c - (heat + .05f) * kotlin.math.ln(r.nextFloat().coerceAtLeast(1e-6f)); var n = plain(from, next); if (n > most) continue
        n += rocky(next)
        if (n <= most) { now = next; c = n; if (c < bc) { best = now; bc = c } }
    }
    return best
}
