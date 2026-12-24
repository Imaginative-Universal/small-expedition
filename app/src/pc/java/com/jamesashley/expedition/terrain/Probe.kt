package com.jamesashley.expedition.terrain
import com.jamesashley.expedition.levels.Levels
import org.junit.Test
class Probe {
    @Test fun horns() { for (i in 0..23) { val v = Levels.free(100 + i, 1 + i / 2); val s = Shape(v); val t = s.shelves.maxByOrNull { it.c.y }!!
        fun top(l: Shelf): Float { var best = 0f; for (a in -12..12) for (b in 0..14) for (h in 0..25) { val q = l.world(a * 0.01f, -l.back - b * 0.01f, h * 0.01f); s.focus(q.x, q.y, q.z, 0.001f).let { f -> if ((if (f != 0f) f else s.at(q.x, q.y, q.z)) < 0f) best = maxOf(best, h * 0.01f) } }; return best }
        println("$i: highest ledge %.2f at x %.2f z %.2f, highest tip %.2f, grid to %.2f, rock behind to +%.2f; ledges with under 4 cm behind: ${s.shelves.count { top(it) < 0.04f }} of ${s.shelves.size}".format(t.c.y, t.c.x, t.c.z, v.peaks.maxOf { it.tip.y }, s.y1, top(t))) } }
}
