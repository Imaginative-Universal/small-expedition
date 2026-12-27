package com.jamesashley.expedition.play

import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.view.TitleHill
import org.junit.Assert.assertEquals
import org.junit.Test

/** Whom a look or a pinch on the title's mountain means. */
class GreetingTest {
    /** The seven steps of the ridge, 0.64 m ahead, the foot 0.45 m under the eye, as view/TitleView has them. */
    private val at = (0 until TitleHill.STEPS).map { P3(TitleHill.stepX(it) * 0.001f, -0.45f + TitleHill.stepY(it) * 0.001f + 0.018f, -0.64f) }

    @Test fun test_a_look_or_a_pinch_at_each_means_that_one_from_wherever_the_player_sits() {
        for (x in listOf(-0.15f, 0f, 0.15f)) for (y in listOf(-0.12f, 0f, 0.12f)) for (i in at.indices) {
            val eye = P3(x, y, 0f)
            assertEquals(i, Meant.looked(eye, (at[i] - eye).unit(), at))
            assertEquals(i, Meant.touched(at[i] + P3(0.008f, 0.01f, 0.02f), at))
        }
    }

    @Test fun test_a_look_at_the_card_or_a_hand_away_from_them_means_nobody() {
        assertEquals(-1, Meant.looked(P3.ZERO, P3(0f, -0.12f, -0.75f).unit(), at))
        assertEquals(-1, Meant.touched(at[3] + P3(0f, 0f, 0.10f), at))
        assertEquals(-1, Meant.looked(P3.ZERO, P3(0f, 0f, -1f), emptyList()))
    }
}
