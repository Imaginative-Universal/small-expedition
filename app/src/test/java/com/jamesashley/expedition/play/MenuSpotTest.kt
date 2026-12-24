package com.jamesashley.expedition.play

import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.terrain.Massif
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** The menu beside a mountain (Boards.menuSpot): no rock in the cards or before them, for every expedition and every place the placer gives. */
class MenuSpotTest {
    /** Half sizes in metres, at the 0.8 mm per dp both devices report: the menu with Settings, the questions, the settings card. */
    private val cards = listOf(0.134f to 0.092f, 0.134f to 0.101f, 0.168f to 0.144f)
    private val ahead = 0.46f

    @Test fun test_menu_beside_the_mountain_is_clear_of_all_rock() {
        for (level in Levels.all) {
            val rock = Massif(level)
            for (d in listOf(0.60f, 0.66f, 0.72f, 0.80f, 0.90f, 1.10f)) for (below in listOf(0.25f, 0.45f, 0.80f)) for ((w, h) in cards) for (side in listOf(1f, -1f)) {
                val a = side * Boards.aside(d); var least = 9f
                // The mountain's frame: its foot at 0, the eye [d] before it and [below] over it, the card to the player's left, or to the right for the left-handed.
                for (i in -6..6) for (j in -6..6) {
                    val u = w * i / 6; val y = below - 0.06f + h * j / 6; val x = -ahead * sin(a) + u * cos(a); val z = d - ahead * cos(a) - u * sin(a)
                    for (f in listOf(0.5f, 0.75f, 1f)) least = min(least, rock.depth(P3(x * f, below + (y - below) * f, d + (z - d) * f)))
                }
                assertTrue("expedition ${level.id}, $d m away, $below under the eye, card $w, ${if (side > 0f) "left" else "right"}: rock at $least", least > 0f)
            }
        }
    }
}
