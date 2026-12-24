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
            b.want(if (on) all else FloatArray(all.size)); b.level = if (i / 45 % 2 == 0) 1f else 0.4f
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

    @Test fun music_level_nought_is_silence() {
        val b = band(); b.want(all); b.play(2f); b.level = 0f; b.play(3f)
        assertEquals(0f, peak(b.play(3f)), 0f)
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
