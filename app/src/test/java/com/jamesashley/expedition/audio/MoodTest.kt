package com.jamesashley.expedition.audio

import com.jamesashley.expedition.sim.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which parts play where (design/sound-sheet.md, "Music"). */
class MoodTest {
    private class Ledge(override val at: P3) : Anchor {
        override val id = 0; override val kind = AnchorKind.Camp; override val normal = P3.UP
        override val real = false; override val flag = 0; override val planted = false
    }
    private class Soul(override val id: Int, height: Float, override val rope: Int = -1, override val state: ClimberState = ClimberState.Wait) : Climber {
        override val at = P3(0f, height, -0.5f); override val clock = 0f; override val facing = P3(0f, 0f, 1f); override val slope = 0f
        override val walked = 0f; override val ropeT = 0f; override val grip = 1f; override val left = 1f; override val cheer = 0f
        override val wave = 0f; override val pointing: P3? = null; override val gazing: P3? = null; override val front = false
    }
    private class Fake(override val climbers: List<Climber>, sky: Sky? = null, override val result: Result? = null, legs: List<Leg> = emptyList(), override val leg: Int = 0) : Run {
        override val level = sky?.let { Level(1, "test", emptySet(), it, 1, listOf(LedgeSpec("camp", P3(0f, CAMP, 0f))), emptyList(), legs) }
        override val anchors = listOf(Ledge(P3(0f, CAMP, -0.5f)))
        override val phase = Phase.Climb; override val time = 0f; override val daylight = 1f; override val meter = 1f; override val coil = 1f
        override val coilOn = anchors[0]; override val ropes = emptyList<Rope>(); override val pull: Pull? = null; override val hover: Hover? = null
        override val cue: Cue? = null; override val gust = Gust(GustStage.None, 0f, 1, 0f)
        override fun way(flag: Int) = emptyList<Anchor>()
        override fun drain(to: MutableList<Event>) {}
    }
    /** Six (or [n]) climbers, [up] of them 20 cm above the camp. */
    private fun party(up: Int, n: Int = 6) = List(n) { Soul(it, if (it < up) CAMP + 0.2f else CAMP) }
    private fun heard(run: Run, passes: Int = 0) = Mood().apply { climb(run, passes) }.let { m -> m.scene to Part.values().filter { m.gains[it.ordinal] > 0f }.toSet() }

    @Test fun the_camp_has_one_voice() = assertEquals(Scene.Camp to setOf(Part.ZITHER), heard(Fake(party(0))))

    @Test fun voices_join_as_climbers_get_onto_the_mountain() {
        val n = (0..6).map { heard(Fake(party(it))).second.size }
        assertEquals(listOf(1, 2, 2, 3, 3, 4, 4), n)
    }

    @Test fun one_on_a_rope_at_the_camps_height_is_on_the_mountain() =
        assertEquals(Scene.Climb, heard(Fake(listOf(Soul(0, CAMP, rope = 3)))).first)

    @Test fun those_in_the_tent_or_falling_are_not() =
        assertEquals(Scene.Camp, heard(Fake(listOf(Soul(0, 1f, state = ClimberState.Tent), Soul(1, 1f, state = ClimberState.Fall)))).first)

    @Test fun night_and_storm_have_their_own_players() {
        assertTrue(Part.GLASS in heard(Fake(party(3), Sky.Night)).second)
        assertEquals(Scene.Storm to setOf(Part.PULSE, Part.DRONE, Part.SHARDS), heard(Fake(party(3), Sky.Storm)))
        val hob = heard(Fake(party(3, 7), Sky.Storm)).second
        assertTrue("the tune comes back with Hob", Part.ZITHER in hob && Part.PULSE in hob && Part.SHARDS !in hob)
    }

    @Test fun the_light_and_the_music_follow_the_stretch() {
        val legs = listOf(Leg("a", 1f, listOf("a"), sky = Sky.Night), Leg("b", 1f, listOf("b"), sky = Sky.Storm), Leg("c", 1f, listOf("c")), Leg("camp", 1f, listOf("camp"), flag = false, sky = Sky.Dawn))
        assertEquals(listOf(Scene.Night, Scene.Storm, Scene.Storm, Scene.Home), legs.indices.map { heard(Fake(party(6, 7), Sky.Noon, legs = legs, leg = it)).first })
        assertTrue("the way home has the tune", Part.TUNE in heard(Fake(party(6, 7), Sky.Noon, legs = legs, leg = 3)).second)
    }

    @Test fun the_summit_is_everyone_once_and_then_settles() {
        val won = Result(1, BooleanArray(6) { true }, 0f, 60f, false)
        assertTrue(Part.HORN in heard(Fake(party(6), Sky.Storm, won)).second)
        assertTrue(Part.HORN !in heard(Fake(party(6), Sky.Storm, won), passes = 1).second)
        assertEquals(Scene.Dusk, heard(Fake(party(2), null, Result(1, BooleanArray(6), 0f, 60f, true))).first)
    }

    @Test fun the_wind_goes_by_the_highest_climber() {
        assertEquals(0f, Mood.height(Fake(party(0))), 1e-4f)
        assertEquals(0.2f / Mood.FULL, Mood.height(Fake(party(1))), 1e-3f)
        assertEquals(1f, Mood.height(Fake(listOf(Soul(0, 9f)))), 0f)
    }

    private companion object { const val CAMP = -0.4f }
}
