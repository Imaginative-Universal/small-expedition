package com.jamesashley.expedition.audio

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** The theme and the band that plays it (design/sound-sheet.md, "Music"). */
class MusicTest {
    private val all = FloatArray(Part.values().size) { 1f }
    private fun band() = Band().apply { tune() }
    private fun Band.play(seconds: Float): FloatArray {
        val n = (seconds * RATE / BLOCK).toInt(); val out = FloatArray(n * BLOCK * 2); val b = FloatArray(BLOCK * 2)
        for (i in 0 until n) { render(b, BLOCK); b.copyInto(out, i * BLOCK * 2) }
        return out
    }
    private fun peak(x: FloatArray, from: Int = 0) = (from until x.size).maxOf { abs(x[it]) }

    @Test fun every_note_lies_inside_its_pass_and_in_order() {
        for (p in Part.values()) for (pass in p.passes) {
            assertTrue(p.name, pass.isNotEmpty())
            for (i in pass.indices) {
                assertTrue("${p.name} $i", pass[i].beat >= 0f && pass[i].beat < Theme.BEATS && pass[i].len > 0f && pass[i].vel in 0f..1f)
                // Two notes of one chord may lie a breath apart; the band starts them in the list's order.
                if (i > 0) assertTrue("${p.name} $i out of order", pass[i].beat >= pass[i - 1].beat - 0.06f)
            }
        }
    }

    @Test fun everything_at_once_never_clips() {
        val b = band(); b.want(all)
        val x = b.play(Theme.PASS * 1.2f)
        assertTrue("peak ${peak(x)}", peak(x) in 0.05f..0.7f)
    }

    @Test fun layers_come_and_go_without_a_click() {
        val steady = band().run { want(all); play(12f) }
        val b = band(); val block = FloatArray(BLOCK * 2); var last = 0f; var before = 0f; var worst = 0f
        for (i in 0 until (Theme.PASS * 1.3f * RATE / BLOCK).toInt()) {
            val on = i / 60 % 3 != 0
            b.want(if (on) all else FloatArray(all.size))
            b.render(block, BLOCK)
            for (k in 0 until BLOCK) { val y = block[k * 2]; worst = maxOf(worst, abs(y - 2 * last + before)); before = last; last = y }
        }
        var usual = 0f; for (k in 2 until steady.size / 2) usual = maxOf(usual, abs(steady[k * 2] - 2 * steady[k * 2 - 2] + steady[k * 2 - 4]))
        assertTrue("sharpest corner $worst, in steady playing $usual", worst < usual * 1.5f)
    }

    @Test fun the_clock_goes_on_while_nobody_plays() {
        // A layer that joins late is in step with one that was there all along.
        val early = band(); early.want(all); val a = early.play(20f)
        val late = band(); late.want(FloatArray(all.size)); late.play(10f); late.want(all); val b = late.play(10f)
        val n = 4 * RATE; val x = a.copyOfRange(a.size - n, a.size); val y = b.copyOfRange(b.size - n, b.size)
        var xy = 0.0; var xx = 0.0; var yy = 0.0
        for (i in x.indices) { xy += x[i] * y[i]; xx += x[i] * x[i]; yy += y[i] * y[i] }
        assertTrue("alike ${xy / Math.sqrt(xx * yy)}", xy / Math.sqrt(xx * yy) > 0.95)
    }

    @Test fun a_cue_is_silent_first_and_then_starts_at_bar_one() {
        val b = band(); b.want(all); b.play(Theme.PASS + 5f)
        assertEquals(1, b.pass)
        b.cue(2f); val x = b.play(1.95f)
        assertEquals(0, b.pass)
        assertTrue("still sounding", peak(x, x.size / 2) < 0.002f)
        assertTrue("does not start again", peak(b.play(1.5f)) > 0.03f)
    }

    @Test fun a_piece_plays_alone_and_ends_before_the_theme() {
        for (p in Piece.values()) {
            for (l in p.lines) { assertTrue("$p", l.notes.isNotEmpty() && l.notes.all { it.beat in 0f..p.seconds && it.vel in 0f..1f }); assertTrue("$p in order", l.notes.zipWithNext().all { (x, y) -> x.beat <= y.beat }) }
            assertTrue("$p has too many lines", p.lines.size <= 6)
            val b = band(); b.want(all); b.play(6f); b.strike(p, 0.5f); b.cue(p.seconds + 6f)
            val before = b.play(0.5f); assertTrue("$p: not silent before it: ${peak(before, before.size * 9 / 10)}", peak(before, before.size * 9 / 10) < 0.02f)
            val x = b.play(p.seconds); assertTrue("$p: ${peak(x)}", peak(x) in 0.02f..0.5f)
            val rest = b.play(4.5f); assertTrue("$p rings on: ${peak(rest, rest.size * 9 / 10)}", peak(rest, rest.size * 9 / 10) < 0.004f)
            assertTrue("$p: the theme does not come", peak(b.play(2.5f)) > 0.03f)
        }
    }

    /** The eight finds tell one tune, a little more of it each time: how many of Hob's four notes the music box has, one after another, at a find's own moment. */
    @Test fun the_finds_say_his_tune_nearer_to_whole_each_time() {
        val tune = listOf(74, 79, 83, 81)
        fun notes(p: Piece) = p.lines.filter { it.tool == Tool.Box }.flatMap { it.notes }.sortedBy { it.beat }.filter { it.beat < 2f }
        val had = (1..7).map { Piece.of(it)!! }.map { p -> val n = notes(p); assertEquals("$p begins as it goes up", if (p == Piece.LANTERN) SHOWN + 0.1f else SHOWN, n[0].beat, 1e-4f); n.map { it.midi }.zip(tune).takeWhile { (a, b) -> a == b }.size }
        assertEquals(listOf(2, 2, 3, 3, 3, 3, 4), had)
        assertEquals("a wrong third", 82, notes(Piece.COLD)[2].midi); assertTrue("a late one", notes(Piece.PAIR)[2].beat > 1.1f); assertTrue("the fourth barely", notes(Piece.WARM)[3].vel <= 0.5f)
        val whole = notes(Piece.HOB); assertEquals(tune, whole.map { it.midi }); assertEquals("and held", 1f, whole[3].vel, 0f)
        for (p in listOf(Piece.LANTERN, Piece.SKI)) assertTrue("$p has it elsewhere", p.lines.any { l -> l.tool != Tool.Box && l.notes.any { it.midi == 69 } })
    }

    /** The buffer is [Fader.AHEAD_S] deep: what should be heard now is asked for too late, and its first moment is left out, not played late. */
    @Test fun a_piece_that_is_late_keeps_its_time() {
        val s = (BLOCK + 0.1f) / RATE // a block, and a hair, so that no block is lost to rounding
        val a = band().run { want(FloatArray(all.size)); cue(99f); strike(Piece.MITTEN, 0f); play(344 * s) }; val b = band().run { want(FloatArray(all.size)); cue(99f); play(86 * s); strike(Piece.MITTEN, -86f * BLOCK / RATE); play(258 * s) }
        val n = (0.8f * RATE).toInt() * 2; val x = a.copyOfRange(a.size - n, a.size); val y = b.copyOfRange(b.size - n, b.size); var xy = 0.0; var xx = 0.0; var yy = 0.0; for (i in x.indices) { xy += x[i] * y[i]; xx += x[i] * x[i]; yy += y[i] * y[i] }
        assertTrue("alike ${xy / Math.sqrt(xx * yy)}", xy / Math.sqrt(xx * yy) > 0.9)
    }

    @Test fun the_choir_is_seven_and_hob_is_late() {
        val n = Part.CHOIR.passes[0]; assertEquals((0..6).toSet(), n.map { it.who }.toSet()); assertTrue(n.first { it.who == 6 }.beat > 11f); assertTrue(n.all { it.midi in 47..90 })
    }

    @Test fun a_duck_is_quick_and_the_way_back_is_slow() {
        val f = Fader(); fun after(open: Boolean, level: Float, seconds: Float): Float { repeat((seconds / 0.0116f).toInt()) { f.step(open, level, 0.0116f) }; return f.now }
        assertEquals(1f, after(true, 1f, 3f), 0.01f)
        assertTrue("down in 0.3 s: ${f.now}", after(true, 0.4f, 0.3f) < 0.45f)
        assertTrue("not back in 0.3 s: ${f.now}", after(true, 1f, 0.3f) < 0.75f)
        assertEquals(1f, after(true, 1f, 2f), 0.02f)
        assertEquals("shut within a quarter of a second", 0f, after(false, 1f, 0.25f), 0f)
        assertTrue(f.shut)
    }

    @Test fun music_level_nought_is_silence() { val f = Fader(); repeat(400) { f.step(true, 1f, 0.0116f) }; repeat(400) { f.step(true, 0f, 0.0116f) }; assertEquals(0f, f.now, 0f) }

    /** What the buffer is for: blocks that come as late as the worst seen on the emulator (323 ms, the PC overloaded) are not heard. */
    @Test fun a_late_block_is_not_heard() {
        fun least(stall: Float): Float { // seconds of music left when it was least; one block in 200 takes [stall]
            val block = Fader.BLOCK / RATE.toFloat(); var left = Fader.AHEAD_S; var low = left
            for (i in 1..2000) { val took = if (i % 200 == 0) stall else 0.0009f; left -= took; low = minOf(low, left); left = minOf(Fader.AHEAD_S, left + block) }
            return low
        }
        assertTrue("323 ms leave ${least(0.323f)} s", least(0.323f) > 0.1f)
    }

    @Test fun the_volume_cards_music_is_as_loud_as_the_title() {
        val top = peak(Taste.raw()); assertEquals("Taste.level should be ${top / Taste.peak}", top / Taste.peak, Taste.level, Taste.level * 0.06f)
    }

    @Test fun the_settings_stay_between_nought_and_one() {
        try { Mix.music = 3f; Mix.sound = -1f; assertEquals(1f, Mix.music, 0f); assertEquals(0f, Mix.sound, 0f) } finally { Mix.music = 1f; Mix.sound = 1f }
    }

    @Test fun the_same_seed_plays_the_same() {
        val a = band(); val b = band(); a.want(all); b.want(all)
        assertArrayEquals(a.play(3f), b.play(3f), 0f)
    }

    private companion object { const val BLOCK = 512 }
}
