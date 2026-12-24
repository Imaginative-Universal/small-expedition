package com.jamesashley.expedition.audio

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The music's way to the speaker, with made-up outputs that fail, on a made-up clock. */
class ReelTest {
    private enum class Fault { None, Write, Nothing, Play, Make }
    private var now = 0L; private var slept = 0; private var made = 0; private var closed = 0; private var isOpen = { true }; private val heard = ArrayList<Float>(); private val madeAt = ArrayList<Float>(); private val log = ArrayList<String>()
    private val seconds get() = now / 1e9f

    /** Outlet number n fails as [fault] says, a [Fault.Write] after [good] blocks. */
    private inner class Fake(val fault: Fault, val good: Int) : Outlet {
        private var blocks = 0
        override val depth = Fader.AHEAD; override val played get() = (blocks * Fader.BLOCK - Fader.AHEAD).coerceAtLeast(0); override val gaps = 0
        override fun volume(v: Float) {}
        override fun play() { if (fault == Fault.Play) error("play") }
        override fun pause() {}
        override fun write(x: FloatArray, n: Int): Int {
            if (fault == Fault.Nothing) return 0; if (fault == Fault.Write && blocks >= good) return -6
            blocks++; now += Fader.BLOCK * 1_000_000_000L / RATE; for (i in 0 until n) heard.add(x[i]); return n
        }
        override fun close() { closed++ }
    }
    private fun reel(until: Float, band: Band = BAND, fault: (Int) -> Fake) = Reel(band, { madeAt += seconds; val f = fault(made++); if (f.fault == Fault.Make) error("no track"); f }, { seconds < until }, { isOpen() }, { 1f }, {}, { log += it }, { now }, { now += it * 1_000_000L; slept++ })

    @Test fun a_broken_output_is_replaced_and_the_music_goes_on_from_there() {
        val all = FloatArray(Part.values().size) { 1f }
        val a = Band().apply { tune(); want(all) }; reel(9f, a) { if (it == 0) Fake(Fault.Write, 200) else Fake(Fault.None, 0) }.run()
        assertEquals(2, made); assertEquals(2, closed); assertTrue("back after ${madeAt[1] - 200 * BLOCK_S} s", madeAt[1] - 200 * BLOCK_S in 0.39f..0.5f)
        // One block was refused and is lost; before and after it every sample is the band's own, in order.
        val b = Band().apply { tune(); want(all) }; val block = FloatArray(Fader.BLOCK * 2); val whole = ArrayList<Float>(); val n = heard.size / block.size
        for (i in 0..n) { b.render(block, Fader.BLOCK); if (i != 200) for (x in block) whole.add(x) }
        assertArrayEquals(whole.toFloatArray(), heard.toFloatArray(), 0f)
    }

    @Test fun it_gives_up_quietly_and_costs_nothing_then() {
        for (f in listOf(Fault.Make, Fault.Play, Fault.Nothing)) {
            now = 0; made = 0; closed = 0; slept = 0; madeAt.clear(); log.clear(); heard.clear()
            reel(600f) { Fake(f, 0) }.run()
            assertEquals("$f", Reel.TRIES, made); assertEquals("$f: none is left open", if (f == Fault.Make) 0 else made, closed); assertEquals(0, heard.size)
            val waits = madeAt.zipWithNext { x, y -> y - x }; assertTrue("$f: $waits", waits.zipWithNext().all { (x, y) -> y > x * 0.95f } && waits.first() > 0.39f && waits.last() < 7f)
            assertTrue("$f: it sleeps between any two looks: $slept in 600 s", slept <= 600_000 / Reel.IDLE_MS + 10); assertTrue("$f: ${log.size} lines", log.size <= 3 * Reel.TRIES + 1)
        }
    }

    @Test fun after_a_rest_it_tries_again() {
        isOpen = { seconds !in 60f..90f }; reel(100f) { if (it < Reel.TRIES) Fake(Fault.Make, 0) else Fake(Fault.None, 0) }.run()
        assertEquals(Reel.TRIES + 1, made); assertTrue("at ${madeAt.last()}", madeAt.last() in 90f..90.2f); assertTrue(heard.size > 8 * 2 * RATE)
    }

    @Test fun nothing_is_made_while_the_game_stands_still() {
        isOpen = { seconds !in 1f..50f }; reel(60f) { if (it == 0) Fake(Fault.Write, 80) else Fake(Fault.None, 0) }.run() // breaks at 0.93 s, just before the headset is taken off
        assertEquals(2, made); assertTrue("at ${madeAt[1]}", madeAt[1] in 50f..50.2f)
    }

    /** One that breaks now and then never uses up its tries. */
    @Test fun failures_far_apart_do_not_add_up() { val good = (8f / BLOCK_S).toInt(); reel(200f) { Fake(Fault.Write, good) }.run(); assertTrue("$made", made in 20..25); assertTrue(madeAt.zipWithNext { x, y -> y - x }.all { it < 8.6f }) }

    private companion object { const val BLOCK_S = Fader.BLOCK / RATE.toFloat(); val BAND by lazy { Band().apply { tune() } } }
}
