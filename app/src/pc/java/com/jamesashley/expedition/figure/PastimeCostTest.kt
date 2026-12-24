package com.jamesashley.expedition.figure

import com.jamesashley.expedition.figure.CastTest.Fake
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max

/** What a waiting party costs. Here and not beside [PastimeTest]: Android's unit tests have no java.lang.management. */
class PastimeCostTest {
    private fun men() = PastimeTest.party()
    private fun Cast.tick(r: Fake) = step(r, 1f / 72f, 0f, 0.3f, 0.65f)

    /** What it costs: the whole party a frame, posed and written, and the quads in hand. */
    @Test fun cost_ofAFrame() {
        val r = Fake(men()); val c = Cast(Kit.rigs); val b = Batch(6000); var most = 0; var sum = 0L; var n = 0; var worst = 0; var plain = 0
        for (k in 0..1) { sum = 0; n = 0; for (i in 0 until 90 * 72) { val t = System.nanoTime(); c.tick(r); b.begin(); b.eye(0f, 0.3f, 0.65f); for (f in c.figures) f.write(b); sum += System.nanoTime() - t; n++; if (c.figures.all { it.deed == null }) plain = max(plain, b.count); most = max(most, b.count); worst = max(worst, c.figures.sumOf { it.toys }) } }
        println("waiting party of seven on this PC: ${sum / n / 1000} us a frame, at most $most quads (${most * 64 / 1024} KB), $plain with nothing in hand, at most $worst things in hand"); assertTrue(most < 3400)
        val mx = java.lang.management.ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean; val me = Thread.currentThread().id
        val was = mx.getThreadAllocatedBytes(me); for (i in 0 until 2000) c.tick(r); println("${(mx.getThreadAllocatedBytes(me) - was) / 2000} bytes a frame")
    }
}
