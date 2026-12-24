package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.*
import org.junit.Assert.*
import org.junit.Test

/** The checker itself: a sound small mountain passes, and every kind of mistake is named. */
class CheckTest {
    private val camp = LedgeSpec("camp", P3(-.10f, .11f, .16f))
    private val step = LedgeSpec("step", P3(.16f, .20f, .20f))
    private val top = LedgeSpec("top", P3(-.08f, .38f, .10f))

    private fun level(ledges: List<LedgeSpec> = listOf(camp, step, top), coil: Float = .90f, way: List<String> = listOf("step", "top"),
                      ideas: Set<Idea> = emptySet(), diary: String = "") =
        Level(1, "Test", ideas, Sky.Noon, 1, ledges, emptyList(), listOf(Leg(way.last(), coil, way)), diary = diary)
    private fun faults(p: Page) = Check().faults(p)
    private fun assertFault(p: Page, words: String) { val f = faults(p); assertTrue("wanted '$words' in $f", f.any { words in it.text }) }

    @Test fun soundLevel_passes() = assertEquals("[]", faults(Page(level(), red = listOf("camp" to "top"))).toString())

    @Test fun ledgesTooClose_isNamed() = assertFault(Page(level(listOf(camp, step, top, LedgeSpec("near", P3(.16f, .30f, .12f))))), "apart (needs")
    @Test fun ledgeOutsideTheBox_isNamed() = assertFault(Page(level(listOf(camp, step, top, LedgeSpec("off", P3(.50f, .30f, .0f))))), "outside")
    @Test fun ledgeBehindAnother_isNamed() {
        // on the line from the eye through the step, further back
        val eye = Bounds().eye; val behind = eye + (step.at - eye) * 1.45f
        assertFault(Page(level(listOf(camp, step, top, LedgeSpec("hid", behind)))), "degrees apart")
    }
    @Test fun neededLedgeOutOfReach_isNamed_unlessStrungByLooking() {
        val far = listOf(camp, step, LedgeSpec("top", P3(-.08f, .38f, -.10f)))
        assertFault(Page(level(far, coil = 1.1f)), "out of reach"); assertTrue(faults(Page(level(far, coil = 1.1f), far = setOf("top"))).none { "reach" in it.text })
    }
    @Test fun steepHop_isNamed() = assertFault(Page(level(listOf(camp, step, LedgeSpec("top", P3(.0f, .46f, .10f))))), "step-top is")
    @Test fun directRopeThatWorks_isNamed() = assertFault(Page(level(listOf(camp, step, LedgeSpec("top", P3(-.10f, .24f, .0f))), coil = 1.0f)), "fewer ropes: camp-top")
    @Test fun ropeMeantToFail_isNamedWhenItNearlyWorks() = assertFault(Page(level(), red = listOf("camp" to "step")), "should be too steep")
    @Test fun shortCoil_isNamed() = assertFault(Page(level(coil = .62f)), "is short")
    @Test fun longCoil_isNamed() = assertFault(Page(level(coil = 1.9f)), "too much")
    @Test fun ledgeWithNoWayOn_isNamed() {
        // a trap: down to it as a zip line, too steep and too far to come back from
        val pit = LedgeSpec("pit", P3(.40f, .04f, -.10f)); val high = LedgeSpec("camp", P3(-.10f, .40f, .10f)); val goal = LedgeSpec("top", P3(-.36f, .50f, .10f))
        assertFault(Page(level(listOf(high, goal, pit), coil = .80f, way = listOf("top"), ideas = setOf(Idea.Zip)), slack = 1f..4f), "no way on from pit")
    }
    @Test fun wayThatSkipsItsGoal_isNamed() {
        val v = level(); assertFault(Page(Level(1, "", emptySet(), Sky.Noon, 1, v.ledges, emptyList(), listOf(Leg("top", .9f, listOf("step"))))), "does not end")
    }
    @Test fun goalFarAside_isNamed_andSoIsAWayLowUnderTheEye() {
        assertFault(Page(level(listOf(camp, step, LedgeSpec("top", P3(-.33f, .38f, .10f))))), "degrees aside"); assertFault(Page(level(listOf(LedgeSpec("camp", P3(-.10f, .05f, .24f)), step, top))), "under the eye")
    }
    /** Up to the right, over to the left and across again: the third rope runs over the first. */
    @Test fun ropesThatCrossInThePicture_areNamed() {
        val l = listOf(LedgeSpec("camp", P3(-.20f, .20f, .10f)), LedgeSpec("a", P3(.20f, .36f, .10f)), LedgeSpec("b", P3(.20f, .14f, .10f)), LedgeSpec("top", P3(-.20f, .44f, .10f)))
        assertFault(Page(level(l, coil = 3f, way = listOf("a", "b", "top"))), "cross in the picture")
    }
    @Test fun longDiary_isNamed() = assertFault(Page(level(diary = "one two three four five six seven eight nine ten eleven twelve thirteen")), "twelve")
}
