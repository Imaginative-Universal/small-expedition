package com.jamesashley.expedition.play

import com.jamesashley.expedition.kit.platform.Ground
import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.P3
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

/** How long the search for the next place takes in [DenseRoom], and what in it takes so long. `ALSO="...DenseRoom.kt ...DenseSearch.kt" bash tools/studio/across.sh DenseSearch`. */
class DenseSearch {
    /** Run with JAVA=-Xint, as slow as a machine that has not yet compiled anything. */ private val interpreted = System.getenv("JAVA")?.contains("-Xint") == true
    private inline fun ms(f: () -> Unit): Double { val a = System.nanoTime(); f(); return (System.nanoTime() - a) / 1e6 }
    @Test fun costs() {
        val tris = DenseRoom.tris; val eye = DenseRoom.eye; println("dense: ${tris.size / 9} triangles"); lateinit var f: Furniture
        repeat(if (interpreted) 1 else 12) { f = Furniture(tris, emptyList(), eye) }; val n = if (interpreted) 3 else 20; val th = java.lang.management.ManagementFactory.getThreadMXBean(); val c0 = th.currentThreadCpuTime; repeat(n) { f = Furniture(tris, emptyList(), eye) }; println("dense: Furniture made in %.0f ms of processor time".format((th.currentThreadCpuTime - c0) / 1e6 / n)); val flags = Flags().also { it.take(f) }.all
        println("dense: ${f.pieces.size} pieces, ${f.refused} refused, ${flags.size} flags: " + f.pieces.joinToString("; ") { "at %.2f %.2f %.2f ".format(it.x, it.y, it.z) + it.said(eye) })
        println("dense: one Ground %.1f ms, again %.0f, without its walls".format(ms { Ground(tris, 0f, 1.44f, 0f).faces }, ms { Ground(tris, 0f, 1.99f, -1f) }))
        val asks = Camps.Asks(Levels.of(2)); val bed = f.pieces.first { it.here }.stand.foot; val from = bed + P3(0f, 0.75f, 0f)
        for (sits in listOf(true, false)) { f.rest(); val look = P3(0f, 0f, -1f); val e = if (sits) eye else DenseRoom.eye + P3(0f, 0.55f, 0f); var w: Way? = null
            val whole = ms { w = Ways.pick(f, flags, from, bed, null, e, look, sits, asks) }; println("dense: pick ${if (sits) "from the chair" else "on foot"} %.1f ms: ${w?.flag?.piece?.said(e)}".format(whole)) }
        for (g in flags) { f.rest(); var fit: Furniture.Fit? = null; var way: Way? = null; var sites = 0; val c = ms { sites = f.places(g.piece.spots).size }; val a = ms { fit = f.refit(g.piece, eye, asks) }
            val land = fit?.let { Camps.mark(asks, it.stand) }; var rope = false; val r = ms { rope = land?.let { Ways.rope(f, from, it, eye) ?: Ways.rope(f, from, it) } != null }; ms { way = Ways.way(f, g, from, bed, eye, asks) }
            println("dense: flag ${g.number} ${g.piece.said(eye)}: ${g.piece.spots.size / 2} spots, places to stand %.1f ms ($sites), fit %.1f ms (${fit?.stand?.on}), rope %.1f ms ($rope), way ${way != null}, %.1f m from here".format(c, a, r, hypot(g.at.x - bed.x, g.at.z - bed.z))) }
        assertTrue(tris.size / 9 > 40_000); assertTrue("${f.pieces.size} pieces", f.pieces.size >= 6)
    }

    /** As shipped in full-24: the search is asked on [Places]' one thread while that reads the room anew. */
    @Test fun asked_whileTheRoomIsReadAnew() {
        val tris = DenseRoom.tris; val eye = DenseRoom.eye; val f = Furniture(tris, emptyList(), eye); val flags = Flags().also { it.take(f) }.all; val bed = f.pieces.first { it.here }.stand.foot; val asks = Camps.Asks(Levels.of(2)); f.rest()
        val pick = java.util.concurrent.Callable { val t = System.nanoTime(); Ways.pick(f, flags, bed + P3(0f, 0.75f, 0f), bed, null, eye, P3(0f, 0f, -1f), true, asks); (System.nanoTime() - t) / 1e6 }
        val alone = Places.worker.submit(pick).get(); val t0 = System.nanoTime(); Places.worker.execute { Furniture(tris, emptyList(), eye) }; val own = Places.worker.submit(pick).get(); val all = (System.nanoTime() - t0) / 1e6
        println("dense: search alone %.0f ms; asked behind a scan: %.0f ms until the answer, of which it thought %.0f".format(alone, all, own))
    }

    /** Which lines of Furniture.kt and Ground.kt the reading of the room spends its time in. Meant for JAVA=-Xint. */
    @Test fun profile() { org.junit.Assume.assumeTrue(System.getenv("PROFILE") != null)
        val tris = DenseRoom.tris; val me = Thread.currentThread(); val hits = HashMap<String, Int>(); var n = 0; val done = java.util.concurrent.atomic.AtomicBoolean()
        val t = Thread { while (!done.get()) { val st = me.stackTrace; val seen = HashSet<String>(); for (e in st) if (e.fileName in listOf("Furniture.kt", "Ground.kt", "CampPlacer.kt")) seen += "${e.fileName!!.removeSuffix(".kt")}.${e.methodName}:${e.lineNumber}"; for (k in seen) hits.merge(k, 1, Int::plus); n++; Thread.sleep(1) } }.apply { isDaemon = true; start() }
        repeat(if (interpreted) 4 else 25) { Furniture(tris, emptyList(), DenseRoom.eye).offers }; done.set(true); t.join()
        println("dense: profile of $n looks: " + hits.entries.sortedByDescending { it.value }.take(45).joinToString("; ") { "${it.key} ${it.value * 100 / n}%" })
    }

    /** All that is found in many rooms, as one number a room: a faster scan must find the same. [PRINTS] was written by the scan of 2026-12-25 04:00, before it was made faster. */
    @Test fun prints() {
        fun simple(seed: Int): FloatArray { val rnd = kotlin.random.Random(seed); fun r(a: Float, b: Float): Float { return a + rnd.nextFloat() * (b - a) }; val s = com.jamesashley.expedition.kit.platform.Soup(); val h = r(1f, 3f)
            fun p(x: Float, z: Float): com.pico.spatial.core.math.Vector3 { return com.pico.spatial.core.math.Vector3(x, 0f, z) }; s.quad(p(-h, -h), p(h, -h), p(h, h), p(-h, h)); repeat(7) { s.box(r(-2f, 2f), 0f, r(-2f, 2f), r(0.1f, 0.6f), r(0.3f, 1.4f), r(0.1f, 0.5f)) }; return s.result() }
        fun print(f: Furniture, e: P3): Int { var k = f.refused * 31 + f.floor.toRawBits(); val asks = Camps.Asks(Levels.of(3))
            for (q in f.offers) { for (v in floatArrayOf(q.x, q.y, q.z, q.wide, q.deep, q.area, q.flag.x, q.flag.z)) k = k * 31 + v.toRawBits(); k = k * 31 + q.spots.contentHashCode()
                for (st in listOf(q.stand, f.refit(q, e, asks)?.stand, f.refit(q, e + P3(0.6f, 0.5f, -0.4f), asks)?.stand)) k = k * 31 + (if (st == null) 7 else (st.foot.x.toRawBits() * 31 + st.foot.y.toRawBits()) * 31 + st.foot.z.toRawBits() + st.yaw.toRawBits() * 17 + (if (st.on == com.jamesashley.expedition.sim.Base.Rock) com.jamesashley.expedition.sim.Base.Cloud else st.on).ordinal /* the rock came later, on the same places */) }
            return k }
        val out = ArrayList<Int>()
        for (i in 0 until 60) for (h in listOf(1.1f, 1.62f)) { val e = P3(0.05f * (i % 5), h, 0f); out += print(Furniture(simple(i), emptyList(), e), e) }
        for (i in 0 until 6) { val t = DenseRoom.made(i); for (e in listOf(P3(0f, 1.05f, 0f), P3(0.7f, 1.6f, -0.9f))) out += print(Furniture(t, emptyList(), e), e) }
        run { for (e in listOf(P3(0f, 1.44f, 0f), P3(0.7f, 2f, -0.9f))) out += print(Furniture(DenseRoom.tris, emptyList(), e), e) }
        val file = java.io.File(System.getenv("PRINTS") ?: "tools/studio/rooms/prints.txt"); val now = out.joinToString(" ")
        if (!file.exists()) { file.parentFile.mkdirs(); file.writeText(now); println("prints: ${out.size} written") } else { val was = file.readText().split(" ").map { it.toInt() }; val other = out.indices.filter { it >= was.size || out[it] != was[it] }; println("prints: ${out.size} rooms, ${other.size} other than before: $other"); assertTrue("$other", other.isEmpty()) }
    }

    /** The goal of 2026-12-25: every flag thought through in less than 150 ms of processor time on this PC; and there is a next place, sitting and standing. */
    @Test fun search_inTheRealRoom_isQuickAndFinds() {
        val tris = DenseRoom.tris; val eye = DenseRoom.eye; val f = Furniture(tris, emptyList(), eye); val flags = Flags().also { it.take(f) }.all; val bed = f.pieces.first { it.here }.stand.foot; val from = bed + P3(0f, 0.75f, 0f); val asks = Camps.Asks(Levels.of(2))
        val t = java.lang.management.ManagementFactory.getThreadMXBean(); fun every() { for (g in flags) { f.rest(); Ways.way(f, g, from, bed, eye, asks) } }
        repeat(3) { every() }; val t0 = t.currentThreadCpuTime; repeat(10) { every() }; val each = (t.currentThreadCpuTime - t0) / 1e7; println("dense: all ${flags.size} flags in %.0f ms of processor time".format(each)); if (!interpreted) assertTrue("$each ms", each < 150)
        for ((e, sits) in listOf(eye to true, (eye + P3(0f, 0.55f, 0f)) to false)) { val h = Hunt(); val w = Ways.pick(f, flags, from, bed, null, e, P3(0f, -0.2f, -1f), sits, asks, h); for (n in h.notes()) println("dense: ${if (sits) "sitting" else "standing"}: $n"); assertTrue("sits $sits", w != null); assertTrue(h.over) }
    }
}
