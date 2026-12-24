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

    /** The same with seven on the player's hand, which moves, comes to the face and rests there, a fingertip and a look near them. */
    @Test fun cost_onTheHand() {
        val men = List(7) { CastTest.Man(it, com.jamesashley.expedition.sim.ClimberState.Ride) }; val r = Fake(men); val c = Cast(Kit.rigs); val b = Batch(6000); var most = 0; var sum = 0L; var n = 0; var bytes = 0L; val P = com.jamesashley.expedition.sim.P3.ZERO
        val mx = java.lang.management.ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean; val me = Thread.currentThread().id; for (m in men) m.clock = 5f
        for (i in 0 until 180 * 72) { val s = i / 72f % 30f; val at = P + com.jamesashley.expedition.sim.P3(if (s < 8f) 0.08f * kotlin.math.sin(s) else 0.08f * kotlin.math.sin(8f), 0f, 0.3f); for ((k, m) in men.withIndex()) m.at = at + com.jamesashley.expedition.sim.P3(if (k == 6) 0f else (k % 3 - 1) * 0.026f, 0f, if (k == 6) -0.042f else if (k < 3) 0.0143f else -0.0143f)
            r.palm = com.jamesashley.expedition.sim.Palm(1, at, com.jamesashley.expedition.sim.P3.UP, if (s in 5f..7f) 0.2f else 1f, 7, false); val ey = if (s < 8f) 0.45f else 0.17f; val ez = if (s < 8f) 0.75f else 0.54f; val p = c.player; p.none(); p.ahead(1, 0f, 0f, -1f); p.tip(0, at.x, 0.03f, 0.34f, false); p.look(0f, -0.5f, -0.866f)
            val was = mx.getThreadAllocatedBytes(me); val t = System.nanoTime(); c.step(r, 1f / 72f, at.x, ey, ez); val got = mx.getThreadAllocatedBytes(me) - was; b.begin(); b.eye(at.x, ey, ez); for (f in c.figures) f.write(b); if (i > 60 * 72) { sum += System.nanoTime() - t; n++; bytes += got }; most = max(most, b.count) }
        println("seven on the hand on this PC: ${sum / n / 1000} us a frame, at most $most quads (${most * 64 / 1024} KB), ${bytes / n} bytes a frame"); assertTrue(most < 3400)
    }

    /** What the ways of sdk/FigureDraw.kt would send in five minutes of waiting, by their own rules: one mesh (half as often while all rest), and movers and resters apart. */
    @Test fun uploads_oneMeshOrTwo() {
        for (head in listOf(0f, 0.05f)) { // the player's head still, and swaying by so much, m, in 6 s
            val r = Fake(men()); val c = Cast(Kit.rigs); val b = Batch(6000); val dt = 1f / 72f; var t = 0f; var n = 0; var sentA = 0; var bytesA = 0L; var sentE = 0; var bytesE = 0L; var skipped = false; val calm = IntArray(7); val rests = BooleanArray(7); var toSend = 0; var turn = false; var movers = 0; var lx = 9f; var rest = 0L
            fun size(on: (Int) -> Boolean): Int { b.begin(); for (f in c.figures) if (on(f.id)) f.write(b); return b.count * 64 }
            while (t < 300f) { t += dt; val ex = head * kotlin.math.sin(t * 1.05f); c.step(r, dt, ex, 0.3f, 0.65f); b.eye(ex, 0.3f, 0.65f); if (t < 5f) continue; n++
                val all = c.figures.all { it.resting }; if (all && !skipped) skipped = true else { skipped = false; sentA++; bytesA += size { true } }
                var changed = kotlin.math.abs(ex - lx) > 0.03f; var going = 0; for (f in c.figures) { val i = f.id; calm[i] = if (f.resting) calm[i] + 1 else 0; val k = calm[i] > 20; if (k != rests[i]) { rests[i] = k; changed = true }; if (k) rest++ else going++ }
                if (changed) { lx = ex; toSend = 4; turn = true }
                if (toSend > 0 && turn) { turn = false; toSend--; sentE++; bytesE += size { rests[it] } } else { turn = true; if (going > 0 || movers > 0) { movers = if (going > 0) 4 else movers - 1; sentE++; bytesE += size { !rests[it] } } } }
            println("head sways ${head * 1000} mm: one mesh sends in ${sentA * 100 / n}% of the frames, ${bytesA / n / 1024} KB a frame; two in ${sentE * 100 / n}%, ${bytesE / n / 1024} KB a frame; ${"%.1f".format(rest / n.toFloat())} of 7 rest")
        }
    }
}
