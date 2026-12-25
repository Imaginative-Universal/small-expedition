package com.jamesashley.expedition.levels

import java.lang.management.ManagementFactory

/**
 * A tool, not a test: what thinking up Free Climb's mountains leaves for the garbage collector, and a print of each that changes
 * with any number of it: two versions of the maker are the same, seed for seed, when their prints are. Arguments: from, until
 * (the seeds; the stage is 1 + seed % 10); one more argument prints each.
 */
fun main(a: Array<String>) {
    val bean = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean; val me = Thread.currentThread().id
    Free.page(999, 5) // Classes and tables made once are not counted.
    var sum = 0L; var most = 0L; var time = 0L; var long = 0L; var all = 0
    for (i in a[0].toInt() until a[1].toInt()) {
        val b = bean.getThreadAllocatedBytes(me); val t = System.nanoTime(); val p = Free.page(i, 1 + i % 10); val ms = (System.nanoTime() - t) / 1000000; val n = bean.getThreadAllocatedBytes(me) - b
        val v = p.level; var h = 17
        for (l in v.ledges) h = listOf(h, l.key, l.at, l.out, l.ground.name).hashCode()
        for (l in v.legs) h = listOf(h, l.goal, l.coil, l.way, l.basket).hashCode()
        for (k in v.peaks) h = listOf(h, k.tip, k.footX, k.footZ, k.radius).hashCode()
        h = listOf(h, v.ideas.map { it.name }, v.sky.name, v.seed, v.day, v.haul?.top, p.red, p.zips.map { it.first }, p.palms.map { it.first }).hashCode()
        sum += n; most = maxOf(most, n); time += ms; long = maxOf(long, ms); all = all * 31 + h
        if (a.size > 2) println("$i/${1 + i % 10} $h %.1f MB $ms ms".format(n / 1e6))
    }
    val c = a[1].toInt() - a[0].toInt(); println("LEAN ${a[0]}-${a[1]}: print $all; %.1f MB on average, %.1f at most; ${time / c} ms on average, $long at most".format(sum / 1e6 / c, most / 1e6))
}
