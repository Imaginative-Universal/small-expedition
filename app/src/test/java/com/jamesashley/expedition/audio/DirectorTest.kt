package com.jamesashley.expedition.audio

import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.sim.Target
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every event and state of sim/Api.kt has its sound, and it comes from where the thing is. */
class DirectorTest {
    private class Played(val sound: Sound, var volume: Float, var pan: Float, val rate: Float, val loop: Boolean, var on: Boolean = true)
    /** Writes down what it is asked to play. */
    private class Book : Speaker {
        val all = ArrayList<Played>(); val takes = ArrayList<Sound>()
        override fun ready(sound: Sound) = true
        override fun play(sound: Sound, volume: Float, pan: Float, rate: Float, gapMs: Long, loop: Boolean, priority: Int): Int { takes += sound; all.add(Played(sound.of, volume, pan, rate, loop)); return all.size }
        override fun volume(stream: Int, volume: Float, pan: Float) { if (stream != 0) all[stream - 1].let { it.volume = volume; it.pan = pan } }
        override fun rate(stream: Int, rate: Float) {}
        override fun stop(stream: Int) { if (stream != 0) all[stream - 1].on = false }
        private var from = 0
        /** From here on. The loops go on. */
        fun turn() { from = all.size }
        operator fun get(s: Sound) = all.drop(from).lastOrNull { it.sound === s }
        val names get() = all.drop(from).map { it.sound.label }.toSet()
    }
    private object Head : Ear { override val x = 0f; override val y = 0f; override val z = 0f; override val yaw = 0f }
    private object Still : Player { override val pass = 0; override fun cue(wait: Float, hush: Float, over: Handover) {}; override fun strike(p: Piece?, wait: Float) {}; override fun feed(gains: FloatArray, level: Float) {} }
    /** Writes down what the music is told. */
    private class Desk : Player {
        val struck = ArrayList<Pair<Piece?, Float>>(); var cued = -1f; var loud = FloatArray(0); var level = 0f; override var pass = 0
        override fun cue(wait: Float, hush: Float, over: Handover) { cued = wait }; override fun strike(p: Piece?, wait: Float) { struck += p to wait }
        override fun feed(gains: FloatArray, level: Float) { loud = gains; this.level = level }
    }
    private class Play : Show { override var scene = 0; override var sceneT = 0f; val deeds = HashMap<Int, Idle>(); val at = HashMap<Int, Float>(); override fun idle(who: Int) = deeds[who]; override fun idleT(who: Int) = at[who] ?: 0f }

    private class Ledge(override val id: Int, override val at: P3, override val key: String) : Anchor {
        override val kind = AnchorKind.Stone; override val normal = P3.UP; override val real = false; override val flag = 0; override val planted = false
    }
    private class Soul(override val id: Int) : Climber {
        override var at = P3(0f, 0f, -0.5f); override var state = ClimberState.Wait; override var rope = -1; override var left = 1f; override var walked = 0f; override var landed = 0f
        override val clock = 0f; override val facing = P3(0f, 0f, 1f); override val slope = 0f; override val ropeT = 0f; override val grip = 1f
        override val cheer = 0f; override val wave = 0f; override val pointing: P3? = null; override val gazing: P3? = null; override val front = false
    }
    private class Fake : Run {
        override var level: Level? = null; override var leg = 0; override var climbers: List<Climber> = List(6) { Soul(it) }
        override var anchors: List<Anchor> = listOf(Ledge(0, P3(0f, 0f, -0.5f), "camp")); override var palm: Palm? = null; override var basket: Basket? = null
        override var gust = Gust(GustStage.None, 0f, 1, 0f); override var result: Result? = null
        override val phase = Phase.Climb; override var time = 0f; override var gustIn = 99f; override var gustSide = 0; override var still = 0f; override val daylight = 1f; override val meter = 1f; override val coil = 1f
        override val coilOn get() = anchors[0]; override var ropes = emptyList<Rope>(); override val pull: Pull? = null; override val hover: Hover? = null; override var cue: Cue? = null
        override fun way(flag: Int) = emptyList<Anchor>()
        override fun drain(to: MutableList<Event>) {}
        fun soul(i: Int) = climbers[i] as Soul
    }
    private val book = Book(); private var run = Fake(); private val director = Director(book, Head, Still) {}
    private fun go(seconds: Float = DT, vararg events: Event) { director.climb(run, events.toList(), DT); var t = DT; while (t < seconds) { director.climb(run, emptyList(), DT); t += DT } }

    /** What each event is heard as. No `else`: a new event does not compile until it has a line here. */
    private fun sound(e: Event): Sound? = when (e) {
        is Event.Grabbed -> Snd.GRAB; is Event.DryClick -> Snd.DRY; is Event.Tied -> if (e.tie == Tie.Peg) Snd.KNOCK else Snd.CLINK; is Event.Recoiled -> Snd.RECOIL
        is Event.TooSteep -> Snd.GROAN; is Event.TakenBack -> Snd.TAKEBACK; is Event.SteppedOn -> Snd.SNAP; is Event.FlagShown -> Snd.FLUTTER
        is Event.FlagPlanted -> Snd.HORN; is Event.GustWarn -> Snd.RUSH; is Event.GustBlow -> Snd.GUST; is Event.GustEnd -> null // the wind itself: below
        is Event.Slipped -> Snd.YELP; is Event.Rescued -> Word.THANKS.by(e.climber); is Event.Fell -> Snd.TUMBLE; is Event.Waved -> Word.HELLO.by(e.climber)
        is Event.DuskWarn -> Snd.BELL; is Event.Done -> if (e.result.dusk) Snd.GENTLE else Word.JOY.by(0) /* and the band: below */; is Event.Zipped -> Word.WHOOP.by(e.climber); is Event.Caught -> Snd.PAT
        is Event.SteppedOnPalm -> Snd.PAT; is Event.SteppedOffPalm -> Snd.PAT; is Event.Ice -> arrayOf(Snd.ICE_GROAN, Snd.ICE_CRACK, Snd.ICE_FALL)[e.stage]
        is Event.Hauled -> if (e.up) Snd.RATCHET else Snd.SLIPBACK; is Event.Wasted -> null /* ticks while it pulses: below */; is Event.Found -> Snd.FOUND; is Event.HobFound -> null // below
    }

    @Test fun every_event_is_heard_from_its_place() {
        for (side in intArrayOf(-1, 1)) {
            val p = P3(0.4f * side, 0f, -0.4f); val won = BooleanArray(6) { true }
            val all = listOf(Event.Grabbed(p, Target.Anchor), Event.DryClick(p), Event.Tied(p, 1, Tie.Anchor, false), Event.Tied(p, 1, Tie.Peg, false), Event.Recoiled(p), Event.TooSteep(p, 1), Event.TakenBack(p),
                Event.SteppedOn(p, 1), Event.FlagShown(p, 1, 0, 1), Event.FlagPlanted(p, 1, 1), Event.GustWarn(p, side), Event.GustBlow(p, side), Event.Slipped(p, 1), Event.Rescued(p, 1), Event.Fell(p, 1), Event.Waved(p, 1), Event.DuskWarn(p),
                Event.Done(p, Result(1, won, 0f, 9f, false)), Event.Done(p, Result(1, won, 0f, 9f, true)), Event.Zipped(p, 1, false), Event.Caught(p, 1), Event.SteppedOnPalm(p, 1), Event.SteppedOffPalm(p, 1),
                Event.Ice(p, 0), Event.Ice(p, 1), Event.Ice(p, 2), Event.Hauled(p, true), Event.Hauled(p, false), Event.Found(p, "mitten"))
            for (e in all) {
                val b = Book(); val r = Fake(); for (c in r.climbers) (c as Soul).at = p; val d = Director(b, Head, Still) {}
                d.climb(r, listOf(e), DT); repeat(90) { d.climb(r, emptyList(), DT) }
                val s = sound(e)!!; val heard = b[s]; assertNotNull("${e::class.java.simpleName} is silent", heard)
                if (s !== Snd.GENTLE) assertTrue("${s.label} from the wrong side: ${heard!!.pan}", heard.pan * side > 0.1f)
            }
        }
    }

    @Test fun the_wind_warns_blows_and_dies_down() {
        run.gust = Gust(GustStage.Warn, 1.5f, -1, 0f); go(1f, Event.GustWarn(P3.ZERO, -1)); assertTrue(book[Snd.WIND]!!.let { it.volume > 0.01f && it.pan < 0f })
        run.gust = Gust(GustStage.Blow, 1f, -1, 1f); go(1f); val blow = book.all.filter { it.sound === Snd.WIND }.maxOf { it.volume }
        run.gust = Gust(GustStage.None, 0f, 1, 0f); go(6f); assertTrue(blow > 0.3f); assertTrue(book.all.filter { it.sound === Snd.WIND }.none { it.on })
    }

    @Test fun the_wind_gives_way_to_a_cry() {
        run.gust = Gust(GustStage.Blow, 1f, 1, 1f); go(1f, Event.GustBlow(P3.ZERO, 1)); fun loud(): Float { return book.all.filter { it.sound === Snd.WIND && it.on }.maxOf { it.volume } }; val gust = book[Snd.GUST]!!; val before = loud(); val blast = gust.volume
        go(0.2f, Event.Slipped(P3.ZERO, 1)); assertTrue(loud() < 0.6f * before); assertTrue(gust.volume < 0.6f * blast); go(1.5f); assertEquals(before, loud(), 0.02f); assertEquals(blast, gust.volume, 0.01f)
    }

    @Test fun whoever_comes_down_puffs_once_where_they_land() {
        for (state in listOf(ClimberState.Fly, ClimberState.Fall)) {
            book.turn(); val s = run.soul(2); s.landed = 0f; s.state = state; s.at = P3(0.6f, 0f, -0.2f); go(0.5f); assertEquals("in the air, $state", null, book[Snd.PUFF])
            s.landed = 0.05f; go(0.1f); assertTrue("lands, $state", book[Snd.PUFF]!!.pan > 0f)
            book.turn(); s.landed = 1f; go(0.5f); s.landed = 0f; s.state = ClimberState.Tent; s.at = P3(-0.6f, 0f, -0.2f); go(0.1f); assertEquals("back in the tent, $state", null, book[Snd.PUFF])
        }
    }

    @Test fun a_ledge_sounds_of_what_it_is_made_of() {
        for ((g, s) in listOf(Ground.Rock to Snd.STEP, Ground.Snow to Snd.CRUNCH, Ground.Ice to Snd.ICESTEP)) {
            val b = Book(); val r = Fake(); val d = Director(b, Head, Still) {}; val w = r.soul(0)
            r.level = Level(1, "t", emptySet(), Sky.Dawn, 1, listOf(LedgeSpec("a", w.at, ground = g)), emptyList(), emptyList())
            w.rope = 1; w.state = ClimberState.Walk; d.climb(r, emptyList(), DT); w.rope = -1; w.state = ClimberState.Wait; d.climb(r, emptyList(), DT)
            assertNotNull("arrives on $g", b[s]); b.turn()
            repeat(60) { w.walked += 0.002f; d.climb(r, emptyList(), DT) }; assertNotNull("walks about on $g", b[s])
        }
    }

    @Test fun who_stands_in_the_dark_is_afraid() { go(0.5f); run.soul(4).state = ClimberState.Freeze; go(0.6f); assertNotNull(book[Word.WORRY.by(4)]) }

    @Test fun who_hangs_calls_again_and_again() { run.soul(1).state = ClimberState.Dangle; run.soul(1).rope = 1; run.soul(1).left = 0.5f; go(6f); assertTrue(book.all.count { it.sound === Snd.CALL } >= 3) }

    @Test fun a_rider_is_heard_on_the_rope() { val s = run.soul(0); s.state = ClimberState.Zip; repeat(60) { s.at = P3(-0.5f + it * 0.008f, 0f, -0.4f); go() }; assertTrue(book[Snd.ZIPLINE]!!.volume > 0.05f) }

    @Test fun hob_says_hello_when_he_joins_and_thanks_when_he_is_up() {
        go(0.5f); run.climbers = List(7) { Soul(it) }; run.soul(6).state = ClimberState.Ride
        run.basket = Basket(0.1f, P3(0f, 0f, -0.5f), P3(0.5f, 0.4f, -0.4f), P3(-0.5f, 0f, -0.4f), 0f, true); go(2.5f); assertNotNull(book[Word.HELLO.by(6)])
        go(DT, Event.Hauled(P3(-0.3f, 0f, -0.5f), true)); assertTrue("the ratchet is at the pulley", book[Snd.RATCHET]!!.pan > 0f)
        repeat(30) { run.basket = Basket(0.1f + it * 0.01f, P3.ZERO, P3.ZERO, P3(-0.5f, 0f, -0.4f), 0f, true); go() }; assertTrue("the rope runs through the hand", book[Snd.PAYOUT]!!.let { it.volume > 0.02f && it.pan < 0f })
        run.basket = Basket(1f, P3.ZERO, P3.ZERO, P3.ZERO, 1f, false); go(1f); assertNotNull(book[Word.THANKS.by(6)])
    }

    @Test fun an_unsteady_palm_frightens_and_the_carved_one_is_of_wood() {
        val p = P3(0.2f, 0f, -0.4f); run.soul(3).at = p; run.soul(3).state = ClimberState.Ride
        run.palm = Palm(1, p, P3.UP, 0.1f, 1, false); go(0.5f); assertNotNull(book[Word.WORRY.by(3)])
        book.turn(); var x = 0.6f; repeat(60) { x -= 0.004f; run.palm = Palm(0, P3(x, 0f, -0.4f), P3.UP, 1f, 0, true); go() }; go(0.2f)
        assertTrue("sets out: ${book.names}", book[Snd.CREAK] != null); assertTrue("arrives: ${book.names}", book[Snd.KNOCK] != null)
        go(DT, Event.SteppedOnPalm(p, 1)); assertNotNull("wood under the boot", book[Snd.STEP])
    }

    @Test fun at_the_end_of_the_way_home_everyone_says_thank_you() {
        run.level = Level(8, "t", emptySet(), Sky.Dawn, 1, listOf(LedgeSpec("camp", run.anchors[0].at)), emptyList(), listOf(Leg("camp", 1f, listOf("camp"), flag = false)))
        run.climbers = List(7) { Soul(it) }
        for (i in 0..6) go(0.5f, Event.SteppedOnPalm(run.anchors[0].at, i))
        for (i in 0..5) assertNotNull(book[Word.THANKS.by(i)]); assertNotNull(book[Word.JOY.by(6)])
    }

    private fun mountain(id: Int, sky: Sky, vararg legs: Leg) = Level(id, "t", emptySet(), sky, 1, listOf(LedgeSpec("camp", P3(0f, 0f, -0.5f))), emptyList(), legs.toList())
    private val won = Result(1, BooleanArray(7) { true }, 0f, 9f, false)

    @Test fun every_summit_has_its_own_bars_and_the_theme_comes_after_them() {
        for (id in 1..8) for (walk in floatArrayOf(0.8f, 1.35f)) {
            val band = Desk(); val r = Fake(); val show = Play(); val d = Director(Book(), Head, band) {}; r.climbers = List(7) { Soul(it) }
            fun step(n: Int, vararg e: Event) { d.climb(r, e.toList(), DT, show); repeat(n - 1) { if (show.scene > 0) show.sceneT += DT; d.climb(r, emptyList(), DT, show) } }
            step(10); band.struck.clear(); r.result = won; show.scene = id; show.sceneT = -walk; step(300, Event.FlagPlanted(P3.ZERO, 1, 2), Event.Done(P3.ZERO, won)); assertEquals("nothing holds the bars down", 1f, band.level, 0.01f)
            val p = Piece.of(id); assertEquals(2, band.struck.size); assertEquals(p, band.struck[1].first); assertEquals(walk, band.struck[1].second, 0.02f); assertEquals(walk + (p?.let { it.seconds + 0.4f } ?: 0f), band.cued, 0.02f)
            assertEquals("all seven sing on the last summit", id == 8, band.loud[Part.CHOIR.ordinal] > 0f); assertEquals("after the cut rope and the half ski the music is still", id == 4 || id == 6, band.loud.all { it == 0f })
            show.scene = 0; step(60); assertEquals("broken off: nothing begins again", 2, band.struck.size)
        }
    }

    @Test fun a_summit_without_a_scene_has_the_fanfare() {
        val band = Desk(); val r = Fake(); val b = Book(); val d = Director(b, Head, band) {}; d.climb(r, emptyList(), DT, Play()); band.struck.clear(); r.result = won
        d.climb(r, listOf(Event.Done(P3.ZERO, won)), DT, Play()); repeat(60) { d.climb(r, emptyList(), DT, Play()) }; assertEquals(listOf(null, Piece.UP), band.struck.map { it.first }); assertEquals(5f, band.cued, 0f); assertNotNull(b[Snd.HORN])
    }

    @Test fun the_free_climbs_summits_have_the_theme_and_their_voices() {
        for ((scene, sound) in listOf(9 to null, 10 to Word.WHOOP.by(3), 11 to Word.JOY.by(5))) {
            val band = Desk(); val b = Book(); val r = Fake(); val show = Play(); val d = Director(b, Head, band) {}; d.climb(r, emptyList(), DT, show); band.struck.clear(); r.result = won
            show.scene = scene; show.sceneT = -0.3f; repeat(300) { d.climb(r, emptyList(), DT, show); show.sceneT += DT }
            assertEquals(0.3f, band.cued, 0.01f); assertTrue(band.struck.all { it.first == null }); if (sound != null) assertNotNull("$scene", b[sound]) else assertTrue(b.names.none { it.startsWith("joy") })
        }
    }

    @Test fun without_music_the_summit_still_has_its_fanfare() { Mix.music = 0f; try { go(3f, Event.Done(P3.ZERO, won)); assertNotNull(book[Snd.WARM]) } finally { Mix.music = 1f } }

    /** After the storm: no horn over it, the bells of the light, and the theme when it has reached the camp. */
    @Test fun the_morning_after_the_storm_is_the_bands() {
        val band = Desk(); val b = Book(); val r = Fake(); val d = Director(b, Head, band) {}
        val storm = Leg("a", 1f, listOf("a"), sky = Sky.Storm); val home = Leg("camp", 1f, listOf("camp"), flag = false, sky = Sky.Dawn)
        r.level = mountain(8, Sky.Night, Leg("a", 1f, listOf("a")), storm, home); r.leg = 1; d.climb(r, emptyList(), DT); band.struck.clear()
        r.leg = 2; d.climb(r, listOf(Event.FlagPlanted(P3.ZERO, 1, 2)), DT); repeat(180) { d.climb(r, emptyList(), DT) }
        assertEquals(listOf<Pair<Piece?, Float>>(Piece.LIGHT to 0f), band.struck); assertEquals(DAWN, band.cued, 0f); assertEquals(null, b[Snd.HORN]); assertNotNull(b[Snd.FLUTTER]); assertNotNull(b[Word.JOY.by(3)]); assertEquals(1f, band.level, 0.01f)
    }

    private class Cord(override val a: Anchor, override val b: Anchor) : Rope {
        override val id = 1; override val exposure = 0.8f; override var held = false; override val fixed = false; override val loose = false; override val sway = 0f; override val tug = 0f
        override val length = 0.3f; override val steepest = 0f; override val climbable = true; override fun point(t: Float, out: FloatArray, o: Int) { out[o] = a.at.x; out[o + 1] = a.at.y; out[o + 2] = a.at.z }; override fun slope(t: Float) = 0f
    }

    /** Heard before it blows, from its side; the held rope groans; and lets go when it drops, which nobody hears where no rope was held. */
    @Test fun a_gust_comes_is_held_and_goes() {
        val c = Cord(Ledge(1, P3(-0.3f, 0f, -0.4f), "a"), Ledge(2, P3(-0.3f, 0.1f, -0.4f), "b")); run.ropes = listOf(c)
        for (hold in listOf(true, false)) {
            book.turn(); c.held = hold; run.soul(1).rope = 1; run.gust = Gust(GustStage.Warn, 0.1f, 1, 0.1f); go(2f, Event.GustWarn(P3.ZERO, 1)); assertTrue(book[Snd.RUSH]!!.pan > 0.3f); assertEquals(null, book[Snd.STRAIN])
            run.gust = Gust(GustStage.Blow, 1f, 1, 1f); go(3f, Event.GustBlow(P3.ZERO, 1)); run.gust = Gust(GustStage.None, 0f, 0, 0f); go(1f, Event.GustEnd(P3.ZERO))
            if (hold) { assertTrue(book.all.count { it.sound === Snd.STRAIN } in 2..4); assertTrue(book[Snd.EASE]!!.pan < 0f); assertNotNull(book[Word.THANKS.by(1)]) } else { assertEquals(null, book[Snd.STRAIN]); assertEquals(null, book[Snd.EASE]) }
        }
    }

    @Test fun what_is_certain_is_heard_before_it_shows() {
        run.gustIn = 1f; run.gustSide = -1; repeat(60) { run.gustIn -= DT; go() }; assertTrue(book[Snd.RUSH]!!.pan < -0.3f); assertTrue(book[Snd.WIND]!!.let { it.volume > 0.02f && it.pan < 0f })
        run.gustIn = 99f; run.gust = Gust(GustStage.Warn, 0f, -1, 0f); go(0.5f, Event.GustWarn(P3.ZERO, -1)); assertEquals("one rush a gust", 1, book.all.count { it.sound === Snd.RUSH })
    }

    @Test fun ice_cracks_once_then_twice_and_higher() {
        class Sheet(override val crack: Float) : Anchor { override val id = 3; override val at = P3(0.2f, 0f, -0.4f); override val key = "ice"; override val kind = AnchorKind.Stone; override val normal = P3.UP; override val real = false; override val flag = 0; override val planted = false }
        run.anchors = run.anchors + Sheet(0.4f); go(1f, Event.Ice(P3(0.2f, 0f, -0.4f), 1)); val one = book.all.filter { it.sound === Snd.ICE_CRACK }
        run.anchors = run.anchors.take(1) + Sheet(0.75f); go(1f, Event.Ice(P3(0.2f, 0f, -0.4f), 1)); val two = book.all.filter { it.sound === Snd.ICE_CRACK }.drop(one.size)
        assertEquals(1, one.size); assertEquals(2, two.size); assertTrue(two.all { it.rate > one[0].rate * 1.15f })
    }

    /** His flag, his find, himself, all at once: no horn, no chime, no cheer over it. He whistles while the others come up; then the band's four notes, his voice, and the storm again. */
    @Test fun all_stands_still_when_hob_is_found() {
        val band = Desk(); val b = Book(); val r = Fake(); val d = Director(b, Head, band) {}; r.level = mountain(8, Sky.Storm, Leg("a", 1f, listOf("a"))); r.time = 1f; repeat(60) { d.climb(r, emptyList(), DT) }; band.struck.clear(); b.turn()
        val spoken = { b.names.filter { n -> Word.values().any { n.startsWith(it.name.lowercase()) } }.toSet() }
        r.climbers = List(7) { Soul(it) }; r.still = 3f; d.climb(r, listOf(Event.FlagPlanted(P3.ZERO, 1, 2), Event.Found(P3.ZERO, "ski"), Event.Slipped(P3.ZERO, 1), Event.Zipped(P3.ZERO, 2, true), Event.Waved(P3.ZERO, 6)), DT); repeat(179) { d.climb(r, emptyList(), DT) }
        assertEquals("they come up", listOf<Pair<Piece?, Float>>(null to 0f), band.struck); assertTrue(band.cued > 1000f); assertEquals(2, b.all.count { it.sound === Snd.WHISTLED }); assertEquals(null, b[Snd.HORN]); assertEquals(null, b[Snd.FOUND]); assertEquals(emptySet<String>(), spoken())
        band.struck.clear(); d.climb(r, listOf(Event.HobFound(P3.ZERO)), DT); assertEquals(listOf<Pair<Piece?, Float>>(Piece.HOB to 0f), band.struck); assertEquals(3f, band.cued, 0.001f)
        repeat(108) { r.still -= DT; d.climb(r, emptyList(), DT) }; assertEquals("nobody speaks before him: ${b.names}", emptySet<String>(), spoken())
        repeat(60) { r.still -= DT; d.climb(r, emptyList(), DT) }; assertNotNull(b[Word.HELLO.by(6)]); assertNotNull(b[Word.JOY.by(0)])
        r.still = 0f; b.turn(); repeat(30) { d.climb(r, emptyList(), DT) }; d.climb(r, listOf(Event.Zipped(P3.ZERO, 2, true)), DT); repeat(30) { d.climb(r, emptyList(), DT) }; assertNotNull("and all is heard again", b[Word.WHOOP.by(2)])
    }

    /** He jumps up: his call, alone; then six voices, one after the other; then all stands still, and his tune. The storm goes on until then. */
    @Test fun hob_calls_first_and_the_six_answer() {
        val band = Desk(); val b = Book(); val r = Fake(); val d = Director(b, Head, band) {}; r.level = mountain(8, Sky.Storm, Leg("a", 1f, listOf("a"))); r.time = 1f; r.climbers = List(6) { Soul(it) }
        val s = object : Show { override val scene = 0; override val sceneT = 0f; override fun idle(who: Int): Idle? = null; override fun idleT(who: Int) = 0f; override var hail = -1f; override val hob = P3(0.2f, 0.3f, -0.5f) }
        fun step(seconds: Float, vararg e: Event) { d.climb(r, e.toList(), DT, s); repeat((seconds * 60).toInt() - 1) { if (s.hail >= 0f) s.hail += DT; d.climb(r, emptyList(), DT, s) } }
        fun joys() = (0..5).filter { b[Word.JOY.by(it)] != null }
        step(2f); assertEquals(null, b[Snd.HAIL]); b.turn(); band.struck.clear(); s.hail = 0f; step(0.2f); assertEquals(1, b.all.count { it.sound === Snd.HAIL }); assertTrue(b[Snd.HAIL]!!.pan > 0f)
        step(0.5f, Event.Waved(P3.ZERO, 2)); assertEquals("nobody speaks into it", null, b[Word.HELLO.by(2)]); assertTrue("the storm is not cut", band.struck.isEmpty() && band.level > 0.1f)
        assertEquals(emptyList<Int>(), joys()); step(1.3f); assertEquals("all six answer", 6, joys().size); assertEquals(1, b.all.count { it.sound === Snd.HAIL }); assertEquals(null, b[Snd.WHISTLED])
        r.climbers = List(7) { Soul(it) }; r.still = 3f; s.hail = -1f; step(1f); assertEquals(1, b.all.count { it.sound === Snd.WHISTLED })
    }

    /** With him in the basket: a count for every notch, never lower than the last, a pull at every other, one greeting near the top. */
    @Test fun dot_counts_him_up() {
        val b = Book(); val r = Fake(); val d = Director(b, Head, Still) {}; r.climbers = List(7) { Soul(it) }
        val s = object : Show { override val scene = 0; override val sceneT = 0f; override fun idle(who: Int): Idle? = null; override fun idleT(who: Int) = 0f; override var counts = false }
        fun notch(up: Float) { r.basket = Basket(up, P3.ZERO, P3.ZERO, P3.ZERO, up, false); d.climb(r, listOf(Event.Hauled(P3.ZERO, true)), DT, s); repeat(60) { d.climb(r, emptyList(), DT, s) } }
        notch(0.1f); assertEquals(null, b[Snd.COUNT]); s.counts = true; for (i in 1..8) notch(i / 8f)
        val counts = b.all.filter { it.sound === Snd.COUNT }; assertEquals(8, counts.size); assertTrue(counts.zipWithNext().all { (x, y) -> y.rate >= x.rate }); assertEquals(2f, counts.last().rate / counts.first().rate, 0.01f)
        assertEquals(4, b.all.count { it.sound === Snd.HEAVE }); assertNotNull(b[Word.HELLO.by(0)])
    }

    /** Someone on a palm, as figure/Aloft.kt has them. */
    private class Hand : Show {
        override val scene = 0; override val sceneT = 0f; override fun idle(who: Int): Idle? = null; override fun idleT(who: Int) = 0f
        override var onHand: OnHand? = null; override var onHandT = 0f; var who = -1; var does: Trick? = null; var t = 0f; override fun trick(who: Int) = if (who == this.who) does else null; override fun trickT(who: Int) = t
        override var touches = 0; override var touched = -1; override var answers = 0; override var answering = -1
        fun mode(m: OnHand?) { onHand = m; onHandT = 0f }; fun trick(who: Int, d: Trick?) { this.who = who; does = d; t = 0f }
    }

    @Test fun life_on_the_open_palm() {
        val h = Hand(); run.palm = Palm(1, P3(0f, 0f, -0.3f), P3.UP, 1f, 6, false); fun wait(seconds: Float, vararg e: Event) { repeat((seconds * 60).toInt()) { i -> director.climb(run, if (i == 0) e.toList() else emptyList(), DT, h); h.onHandT += DT; h.t += DT } }
        wait(1f); book.turn(); val voices = { book.all.map { it.sound } }; val at = P3(0f, 0f, -0.3f)
        // The first foot, soft; the hop; a word.
        h.mode(OnHand.Land); wait(0.15f, Event.SteppedOnPalm(at, 2)); assertEquals(null, book[Snd.PAT]); h.trick(2, Trick.Toe); wait(0.3f); val toe = book[Snd.PAT]!!; h.trick(-1, null); wait(1f, Event.SteppedOnPalm(at, 3)); assertTrue(book[Snd.PAT]!!.volume > toe.volume * 1.5f); assertEquals(3, book.all.count { it.sound === Snd.PAT }); assertNotNull(book[Word.HELLO.by(2)])
        wait(1f, Event.SteppedOnPalm(at, 4)); assertEquals("one word for all of them", listOf(true, false, false), listOf(2, 3, 4).map { book[Word.HELLO.by(it)] != null })
        // Too fast: one small cry, and not again at once.
        h.mode(OnHand.Ride); wait(3f); h.mode(OnHand.Hold); wait(1f); assertNotNull(book[Snd.OH]); h.mode(OnHand.Ride); wait(3f); h.mode(OnHand.Hold); wait(1f); assertEquals("none twice in a row", 1, voices().count { it === Snd.OH })
        // The kiss, the handstand, the sleepers.
        h.mode(OnHand.Greet); wait(3f); h.trick(3, Trick.Kiss); wait(0.75f); assertEquals(null, book[Snd.KISS]); wait(0.3f); assertNotNull(book[Snd.KISS]); wait(3f); h.mode(OnHand.Show); h.trick(3, Trick.Handstand); wait(1.2f); assertNotNull(book[Snd.APPLAUSE])
        h.trick(-1, null); wait(3f); h.mode(OnHand.Doze); wait(16f); assertEquals("snoring and dreaming in turn", listOf(Snd.SNORE, Snd.DREAM, Snd.SNORE), voices().filter { it === Snd.SNORE || it === Snd.DREAM }.takeLast(3))
        // The player's fingertip: always a clap; a look: a word.
        h.touches = 1; h.touched = 4; wait(0.1f); h.touches = 2; wait(0.1f); assertEquals(2, voices().count { it === Snd.FIVE }); wait(4f); h.answers = 1; h.answering = 5; wait(0.1f); assertNotNull(book[Word.HELLO.by(5)])
        book.turn(); wait(4f); run.gust = Gust(GustStage.Warn, 0f, 1, 0f); h.mode(OnHand.Hold); wait(1f); assertEquals("the wind comes first", null, book[Snd.OH])
    }

    private class Tent : Camp { override var lift = -1f; override var held = false; override var down = -1f; override var aboard = false; override var clings = false; override var calls = -1f; override var settling = 0f; var seen = true; override fun at(who: Int) = if (seen) P3(0.1f * who - 0.3f, 0f, -0.5f) else null }

    /** The first voices of the game: they greet, Bram strains and it flops; carried they whoop; put down, all six cheer and go in. */
    @Test fun the_six_at_the_folded_tent_are_heard() {
        val c = Tent(); fun wait(seconds: Float) { repeat((seconds * 60).toInt()) { if (c.lift >= 0f) c.lift += DT; if (c.down >= 0f) c.down += DT; director.title(DT); director.camp(DT, c, false) } }
        c.seen = false; wait(1f); assertEquals(emptySet<String>(), book.names - Snd.BED.label); c.seen = true; wait(2f); assertNotNull(book[Word.HELLO.by(2)]); assertNotNull(book[Word.HELLO.by(0)])
        book.turn(); c.lift = 0f; wait(1f); assertNotNull(book[Word.WORRY.by(1)]); assertEquals(null, book[Snd.PUFF]); wait(2f); assertNotNull(book[Word.WHOOP.by(3)]); assertNotNull(book[Snd.PUFF]); c.lift = -1f; wait(1f)
        book.turn(); c.lift = 0f; wait(3f); assertNotNull(book[Snd.PUFF]); assertEquals("every second try has no voices", emptySet<String>(), book.names - setOf(Snd.PUFF.label, Snd.BELL.label)); c.lift = -1f
        wait(18f); book.turn(); c.held = true; wait(1.5f); assertNotNull(book[Snd.GRAB]); assertNotNull(book[Word.WHOOP.by(3)]); assertNotNull(book[Word.WORRY.by(4)])
        book.turn(); c.held = false; c.down = 0f; wait(3f); assertTrue("all who have not just called", (0..5).count { book[Word.JOY.by(it)] != null } >= 5); assertEquals(2, book.all.count { it.sound === Snd.KNOCK })
        book.turn(); wait(5f); assertEquals("in the tent", emptySet<String>(), book.names - Snd.BELL.label)
    }

    /** The open hand: they call it over, land on it one by one, squeal when it goes too fast, hold their breath and the music with them, hop off, and the poles go up. */
    @Test fun the_six_ride_on_the_open_hand() {
        val band = Desk(); val b = Book(); val d = Director(b, Head, band) {}; val c = Tent(); fun wait(seconds: Float) { repeat((seconds * 60).toInt()) { if (c.calls >= 0f) c.calls += DT; if (c.down >= 0f) c.down += DT; if (c.settling > 0f) c.settling = (c.settling + DT / 0.5f).coerceAtMost(1f); d.title(DT); d.camp(DT, c, false) } }
        wait(3f); b.turn(); c.calls = 0f; wait(3.5f); assertNotNull(b[Snd.HITHER]); assertNotNull(b[Word.HELLO.by(1)]); assertEquals("they do not go on and on", 1, b.all.count { it.sound === Snd.HITHER })
        c.calls = -1f; b.turn(); c.aboard = true; wait(2f); assertEquals(6, b.all.count { it.sound.of === Snd.SKIN }); assertEquals("nothing is grabbed, no wood", null, b[Snd.KNOCK] ?: b[Snd.GRAB]); assertNotNull(b[Word.JOY.by(3)])
        b.turn(); wait(1.5f); assertTrue("somebody giggles", b[Snd.GIGGLE] != null || b[Snd.TITTER] != null); b.turn(); c.clings = true; wait(0.5f); assertNotNull(b[Snd.OH]); c.clings = false; wait(0.6f); assertTrue(b[Snd.GIGGLE] != null || b[Snd.TITTER] != null)
        val loud = band.level; b.turn(); c.settling = 0.1f; wait(0.4f); assertNotNull(b[Snd.BREATH]); assertTrue("the music waits too", band.level < 0.5f * loud); assertEquals("not a word", setOf(Snd.BREATH.label), b.names - Snd.BELL.label)
        c.settling = 0f; wait(0.2f); assertNotNull("not yet", b[Snd.PHEW]); assertEquals(loud, band.level, 0.01f); c.settling = 0.1f; wait(0.5f)
        b.turn(); c.settling = 0f; c.aboard = false; c.down = 0f; wait(3f); assertEquals("six on, six off", 12, b.all.count { it.sound.of === Snd.SKIN }); assertTrue(b.all.count { it.sound.of === Snd.STEP } >= 6); assertNotNull(b[Snd.POLES]); assertNotNull(b[Snd.CANVAS]); assertEquals(null, b[Snd.PHEW]); assertEquals(loud, band.level, 0.01f)
    }

    /** A hand that comes fast does not cost them their landing. */
    @Test fun all_six_land_on_a_hurried_hand() {
        val b = Book(); val d = Director(b, Head, Still) {}; val c = Tent(); c.aboard = true; c.clings = true; repeat(60) { d.title(DT); d.camp(DT, c, false) }
        assertEquals(6, b.all.count { it.sound.of === Snd.SKIN }); assertNotNull(b[Snd.OH])
    }

    /** The rope's end is up: Ada calls at once and over a quieter band, again after a while, never on and on, and not once it is taken. */
    @Test fun ada_calls_for_the_rope() {
        val band = Desk(); val b = Book(); val d = Director(b, Head, band) {}; val r = Fake(); r.time = 1f; val s = Teller(); fun step(x: Float) = repeat((x * 60).toInt()) { d.climb(r, emptyList(), DT, s) }
        step(2.5f); val loud = band.level; assertEquals(null, b[Snd.HERE]); s.offers = true; step(0.1f); assertNotNull(b[Snd.HERE]); assertTrue(band.level < 0.5f * loud)
        step(5f); assertEquals(1, b.all.count { it.sound === Snd.HERE }); step(35f); assertTrue(b.all.count { it.sound === Snd.HERE } in 3..4); s.offers = false; b.turn(); step(20f); assertEquals(null, b[Snd.HERE])
        val top = SOUNDS.filter { it is Snd && it.seam == 0f && it.priority >= 5 }; assertTrue(Snd.HERE in top)
    }

    /** What the log says is what was played, and it does not say it sixty times a second. */
    @Test fun the_log_tells_every_sound() {
        val b = Book(); var ms = 0L; val said = ArrayList<String>(); val w = Wire(b, { ms }) { said += it }
        val id = w.play(Snd.BED, 0.1f, -0.25f, 1f, 0, true, 5); assertEquals("mix: + $id bed 0.1000 -0.250 1.000 1 5", said.single()); said.clear()
        repeat(60) { ms += 16; w.volume(id, 0.1f + 0.01f * it, 0f); w.rate(id, 1f) }; assertTrue("${said.size}", said.size in 5..11); assertTrue(said.all { it.startsWith("mix: = $id ") })
        said.clear(); w.volume(id, 0f, 0f); w.stop(id); w.stop(id); assertEquals(listOf("mix: = $id 0.0000 0.000 1.000", "mix: - $id"), said)
        val m = Desk(); said.clear(); val p = WiredPlayer(m) { said += it }; val g = FloatArray(Part.values().size) { 0.5f }; repeat(9) { p.feed(g, 0.4f) }; p.strike(null, 0f); p.strike(Piece.UP, 1.35f); p.cue(2f, 0.5f)
        assertEquals(listOf("mix: feed 0.400" + " 0.500".repeat(g.size), "mix: strike none 0.000", "mix: strike UP 1.350", "mix: cue 2.000 0.500 Wait"), said)
    }

    @Test fun hob_whistles_nearer_with_each_expedition_until_he_is_found() {
        var last = 0f
        for (id in 1..8) {
            val b = Book(); val r = Fake(); val d = Director(b, Head, Still) {}; r.time = 1f
            r.level = Level(id, "t", emptySet(), Sky.Dawn, 1, listOf(LedgeSpec("camp", P3(0f, 0f, -0.5f)), LedgeSpec("top", P3(-0.4f, 0.3f, -0.4f))), emptyList(), listOf(Leg("top", 1f, listOf("top"))), find = Find("ski", "top"))
            repeat(60 * 60) { d.climb(r, emptyList(), DT) }; val all = b.all.filter { it.sound === Snd.WHISTLE }; assertTrue("$id: ${all.size}", all.size in 1..3); assertTrue(all[0].volume > last && all[0].volume <= 0.12f && all[0].pan < 0f); last = all[0].volume
            if (id == 8) { r.climbers = List(7) { Soul(it) }; b.turn(); repeat(60 * 120) { d.climb(r, emptyList(), DT) }; assertEquals(null, b[Snd.WHISTLE]) }
        }
    }

    /** Not ready yet: snow gathers and something comes nearer step by step; with the mountain it stops. A mountain that is ready is not waited for. */
    @Test fun the_wait_for_the_mountain_promises_something() {
        for (late in listOf(false, true)) {
            val band = Desk(); val b = Book(); val d = Director(b, Head, band) {}
            val c = object : Camp { override var lift = -1f; override var held = false; override var down = 0f; override var stays = false; override var boo = false; override fun at(who: Int) = P3(0.1f * who - 0.3f, 0f, -0.5f) }
            fun wait(seconds: Float) { repeat((seconds * 60).toInt()) { c.down += DT; c.stays = c.down >= 1.5f; d.title(DT); d.camp(DT, c, false) } }
            wait(if (late) 6f else 0.9f); val buds = b.all.filter { it.sound === Snd.BUD }
            if (late) { assertTrue("${buds.size}", buds.size in 6..9); assertTrue("up", buds.take(5).zipWithNext().all { (x, y) -> y.rate > x.rate }); assertNotNull(b[Snd.DRIFT]); assertTrue("the band waits: ${band.level}", band.level < 0.5f) }
            c.boo = true; val n = b.all.size; wait(2f); assertEquals(0, b.all.drop(n).count { it.sound === Snd.BUD }); if (!late) assertTrue(buds.isEmpty()); assertFalse("the snow is still", b[Snd.DRIFT]!!.on)
            assertEquals("nobody cheers into the gasp", 0, b.all.drop(n).count { it.sound.label.startsWith("joy") })
        }
    }

    /** Three leaps and a listening: six boots as one each time, a bell with each and one after; never teeth, never steps into the tent, and the gasp when it comes. */
    @Test fun they_leap_to_wake_it() {
        val b = Book(); val d = Director(b, Head, Still) {}
        val c = object : Camp { override var lift = -1f; override var held = false; override var down = 0f; override var leaps = -1f; override val stays get() = leaps >= 0f; override var boo = false; override fun at(who: Int) = P3(0.1f * who - 0.3f, 0f, -0.5f) }
        fun wait(seconds: Float) { repeat((seconds * 60).toInt()) { c.down += DT; c.leaps = if (c.boo || c.down < 0.75f) -1f else c.down - 0.75f; d.title(DT); d.camp(DT, c, false) } }
        wait(0.75f + ROUND); assertEquals(4, b.all.count { it.sound === Snd.BUD }); assertEquals(3, b.all.count { it.sound === Snd.CRUNCH }); assertEquals(null, b[Snd.CHATTER]); assertEquals(null, b[Snd.STEP])
        c.boo = true; wait(1f); assertEquals(1, b.all.count { it.sound === Snd.GASP })
    }

    @Test fun the_stamp_is_heard_once_it_lands() { director.stamped(); assertNotNull(book[Snd.SEAL]) }

    /** What tires: the same boot again and again, everybody at once. */
    @Test fun a_crowd_is_thinned() {
        val r = Fake(); val b = Book(); val d = Director(b, Head, Still) {}; d.climb(r, emptyList(), DT); var n = b.takes.size; fun fresh(of: (Sound) -> Boolean) = b.takes.drop(n).filter(of)
        repeat(6) { d.climb(r, listOf(Event.SteppedOn(P3.ZERO, it)), DT) }; assertEquals("six at once clip in once", 1, fresh { it.of === Snd.SNAP }.size)
        n = b.takes.size; repeat(12) { d.climb(r, listOf(Event.SteppedOn(P3.ZERO, 1)), DT); repeat(60) { d.climb(r, emptyList(), DT) } }
        val clips = fresh { it.of === Snd.SNAP }; assertTrue("${clips.size}", clips.size > 8); assertTrue("none of the last three again", clips.windowed(4).all { it.toSet().size == 4 })
        n = b.takes.size; d.climb(r, (0..5).map { Event.Rescued(P3.ZERO, it) }, DT); assertEquals("three voices, no more", 3, fresh { it.of.label.startsWith("thanks") }.size)
    }

    @Test fun the_card_lets_the_last_bars_end_or_cuts_them_short() {
        for (early in listOf(true, false)) {
            val band = Desk(); val b = Book(); val r = Fake(); val show = Play(); val d = Director(b, Head, band) {}; d.climb(r, emptyList(), DT, show); r.result = won; show.scene = 3; show.sceneT = 0f; d.climb(r, emptyList(), DT, show)
            val due = band.cued; repeat(if (early) 30 else 180) { d.climb(r, emptyList(), DT, show) }; band.struck.clear(); d.card(); assertNotNull(b[Snd.PAPER])
            if (early) { assertEquals(null, band.struck.single().first); assertTrue(band.cued < 2f) } else { assertTrue(band.struck.isEmpty()); assertEquals(due, band.cued, 0f) }
        }
    }

    /** One goes, one comes: something is always heard, and the theme waits until the new one stands. */
    @Test fun one_mountain_sinks_and_the_next_rises() {
        val band = Desk(); val b = Book(); val d = Director(b, Head, band) {}; d.climb(run, emptyList(), DT); d.whirl(DT); assertEquals("not in a climb", null, b[Snd.WIND])
        d.sink(); assertNotNull(b[Snd.SINK]); assertTrue(band.cued > 1000f); repeat(27) { d.climb(run, emptyList(), DT); d.whirl(DT) }; d.quiet()
        b.turn(); repeat(90) { d.whirl(DT) }; assertTrue(b[Snd.WIND]!!.volume > 0.05f); assertNotNull(b[Snd.BED])
        d.climb(Fake(), emptyList(), DT); assertNotNull(b[Snd.RISE]); assertEquals(2.6f, band.cued, 0f); val r = Fake(); repeat(300) { d.climb(r, emptyList(), DT); d.whirl(DT) }; assertFalse(b.all.any { it.sound === Snd.WIND && it.on })
    }

    @Test fun a_short_rise_is_cut_short() { go(1f); assertTrue(book[Snd.RISE]!!.volume > 0f); run.time = 0.1f; go(0.1f); assertEquals(0f, book[Snd.RISE]!!.volume, 0f) }

    private fun waits(vararg who: Pair<Int, Idle>, seconds: Float = 8f, d: Director = director, r: Run = run): Int { val from = book.all.size; val s = Play(); for ((i, x) in who) s.deeds[i] = x; var t = -0.2f; while (t < seconds) { for ((i, _) in who) s.at[i] = t; d.climb(r, emptyList(), DT, s); t += DT }; return book.all.drop(from).count { p -> Idle.values().any { it.snd === p.sound } } }

    @Test fun each_pastime_is_heard_once_quietly_from_where_they_stand() {
        for (x in Idle.values()) { run.soul(2).at = P3(0.4f, 0f, -0.4f); assertEquals("$x", 1, waits(2 to x)); val p = book[x.snd]!!; assertTrue("$x: ${p.pan}", p.pan > 0.1f); assertTrue("$x: ${p.volume}", p.volume < 0.23f) }
    }

    @Test fun two_pastimes_are_never_heard_within_four_seconds() { assertEquals(1, waits(1 to Idle.Tea, 2 to Idle.Nap, 3 to Idle.Balance)); assertEquals(1, waits(1 to Idle.Tea)) }

    @Test fun a_pastime_is_silent_when_something_matters() {
        run.cue = Cue(CueKind.GhostHand, P3.ZERO, P3.ZERO); assertEquals("a hint", 0, waits(1 to Idle.Tea)); run.cue = Cue(CueKind.Coil, P3.ZERO); assertEquals("the coil only glows", 1, waits(1 to Idle.Balance)); run.cue = null
        run.soul(4).state = ClimberState.Dangle; assertEquals("a call for help", 0, waits(1 to Idle.Tea)); run.soul(4).state = ClimberState.Wait
        run.gust = Gust(GustStage.Warn, 1f, 1, 0f); assertEquals("wind", 0, waits(1 to Idle.Tea)); run.gust = Gust(GustStage.None, 0f, 1, 0f)
        run.result = won; assertEquals("the summit", 0, waits(1 to Idle.Tea))
    }

    @Test fun whoever_is_called_away_stops_snoring() {
        val s = Play(); s.deeds[5] = Idle.Nap; var t = 1f; repeat(30) { s.at[5] = t; director.climb(run, emptyList(), DT, s); t += DT }
        assertTrue(book[Snd.SNORE]!!.volume > 0f); s.deeds.clear(); director.climb(run, emptyList(), DT, s); assertEquals(0f, book[Snd.SNORE]!!.volume, 0f)
    }

    /** The host does not call the game under the menu: what was still to come must not come by itself, and comes after. */
    @Test fun what_waits_to_sound_waits_under_the_menu() {
        go(DT, Event.FlagPlanted(P3(0f, 0f, -0.4f), 1, 0)); val n = book.all.size
        Thread.sleep(700); assertEquals(n, book.all.size)
        go(2f); assertNotNull(book[Word.JOY.by(0)]); assertEquals("two are enough for a flag", 2, (0..5).count { book[Word.JOY.by(it)] != null })
    }

    /** Whatever asks to be noticed rests for 20 s, also into the next climb; a call for help, and what a hand does, never. */
    @Test fun nothing_asks_twice_within_twenty_seconds() {
        fun flag(who: Int) = Event.FlagPlanted(P3(0f, 0f, -0.4f), 1, who)
        fun heard(s: Sound) = book.all.count { it.sound === s }
        go(3f, flag(0)); go(3f, flag(0)); go(3f, Event.Waved(P3.ZERO, 2)); go(3f, Event.Waved(P3.ZERO, 2)); director.quiet(); run = Fake(); go(3f, Event.Waved(P3.ZERO, 2), flag(1))
        assertEquals("the cloth, for each flag", 3, heard(Snd.FLUTTER)); assertEquals(1, heard(Snd.HORN)); assertEquals(1, heard(Word.HELLO.by(2))); assertEquals("each flag by two others", 6, (0..5).sumOf { heard(Word.JOY.by(it)) }); assertTrue((0..5).all { heard(Word.JOY.by(it)) == 1 })
        go(3f, Event.Done(P3.ZERO, won)); assertEquals("a summit always", 2, heard(Snd.HORN)); assertTrue((0..5).all { heard(Word.JOY.by(it)) == 2 }); go(20f, Event.Waved(P3.ZERO, 2)); go(1f, Event.Waved(P3.ZERO, 2)); assertEquals(2, heard(Word.HELLO.by(2)))
        repeat(4) { go(0.5f, Event.Slipped(P3.ZERO, 1), Event.Grabbed(P3.ZERO, Target.Rope)) }; assertEquals(4, heard(Snd.YELP)); assertEquals(4, heard(Snd.GRAB))
    }

    @Test fun what_is_heard_often_has_takes_and_never_the_same_twice_running() {
        for (s in SOUNDS) TAKES[s.slot]?.let { all -> assertTrue(all[0] === s); assertTrue(s.label, all.all { it.of === s && it.level == s.level && it.gapMs == s.gapMs }) }
        repeat(40) { go(0.2f, Event.Grabbed(P3.ZERO, Target.Rope)) }; val g = book.takes.filter { it.of === Snd.GRAB }; assertEquals(40, g.size); assertEquals(3, g.toSet().size); assertTrue(g.zipWithNext().all { (a, b) -> a !== b })
    }

    private class Teller : Show { override val scene = 0; override var offers = false; override val sceneT = 0f; override fun idle(who: Int): Idle? = null; override fun idleT(who: Int) = 0f; val tales = HashMap<Int, Tale>(); var t = 0f; override fun tale(who: Int) = tales[who]; override fun taleT(who: Int) = t; override var capFlies = false; override var capOn = -1; override var guestAt: P3? = null; override var spotted = 99f; override var alone = -1f }

    /** One note when it is seen, two when it waves; not oftener than all else, and not while somebody hangs. */
    @Test fun somebody_is_at_the_tent() {
        val s = Teller(); fun step(seconds: Float) { repeat((seconds * 60).toInt()) { director.climb(run, emptyList(), DT, s); s.spotted += DT; if (s.alone >= 0f) s.alone += DT } }; fun heard(x: Snd) = book.all.count { it.sound === x }
        step(2f); s.guestAt = P3(0.2f, 0f, -0.5f); step(2f); assertEquals(0, heard(Snd.SHY)); s.spotted = 0f; step(3f); assertEquals(1, heard(Snd.SHY)); assertTrue(book[Snd.SHY]!!.pan > 0f); assertEquals(0, heard(Snd.SHY_WAVES))
        s.alone = 0f; step(0.9f); assertEquals(0, heard(Snd.SHY_WAVES)); step(0.2f); assertEquals(1, heard(Snd.SHY_WAVES)); step(18f); assertEquals(1, heard(Snd.SHY_WAVES)); step(8f); assertEquals(2, heard(Snd.SHY_WAVES)); assertEquals(1, heard(Snd.SHY))
        run.soul(1).state = ClimberState.Dangle; step(40f); assertEquals(2, heard(Snd.SHY_WAVES))
    }

    /** They wait outside until the mountain comes: teeth, one gasp, and in they run. */
    @Test fun the_six_wait_for_their_mountain() {
        val c = object : Camp { override var lift = -1f; override var held = false; override var down = 0f; override var stays = false; override var boo = false; override fun at(who: Int) = P3(0.1f * who - 0.3f, 0f, -0.5f) }
        fun wait(seconds: Float) { repeat((seconds * 60).toInt()) { c.down += DT; c.stays = c.down >= 1.5f; director.title(DT); director.camp(DT, c, false) } }
        wait(5f); assertEquals(1, book.all.count { it.sound === Snd.CHATTER }); assertEquals("they stay out", null, book[Snd.STEP]); assertEquals(null, book[Snd.GASP]); c.boo = true; wait(0.2f); assertEquals(1, book.all.count { it.sound === Snd.GASP }); assertEquals(null, book[Snd.STEP]); wait(2f); assertEquals(6, book.all.count { it.sound === Snd.STEP }); assertEquals(1, book.all.count { it.sound === Snd.GASP })
    }

    /** 2, 4, 6, 7: every moment once, when it is seen; a crowd's by one of them; the wind's cap flits off, and is caught. */
    @Test fun the_small_stories_are_heard() {
        for (x in Tale.values()) { if (x.beats.isEmpty()) continue // Please: Pleading speaks for it
            val b = Book(); val d = Director(b, Head, Still) {}; val r = Fake(); val s = Teller(); fun step(seconds: Float) = repeat((seconds * 60).toInt()) { d.climb(r, emptyList(), DT, s); s.t += DT }
            step(1f); b.turn(); s.t = 0f; for (i in if (x.beats[0].one) 0..5 else 2..2) s.tales[i] = x; val first = x.beats[0]; step((first.at - 0.03f).coerceAtLeast(0f)); val own = { p: Played -> x.beats.any { it.snd === p.sound || it.word?.by(if (it.one) 0 else 2) === p.sound } }; if (first.at > 0.04f) assertEquals("$x too early", 0, b.all.count(own))
            step(maxOf(4f, x.beats.last().at + 1f)); assertEquals("$x", x.beats.size, b.all.count(own))
        }
        val s = Teller(); fun step() { repeat(60) { director.climb(run, emptyList(), DT, s) } }; s.capOn = 1; step(); assertEquals(null, book[Snd.FLIT]); s.capFlies = true; step(); assertNotNull(book[Snd.FLIT]); s.capFlies = false; s.capOn = 4; step(); assertNotNull(book[Snd.PAT]); assertNotNull(book[Word.THANKS.by(4)])
        s.tales[1] = Tale.Heft; s.t = 0f; run.soul(3).state = ClimberState.Dangle; repeat(180) { director.climb(run, emptyList(), DT, s); s.t += DT }; assertEquals("who hangs comes first", null, book[Snd.HEAVE])
    }

    @Test fun nothing_goes_on_when_the_climb_is_left() {
        run.gust = Gust(GustStage.Blow, 1f, 1, 1f); go(1f, Event.Zipped(P3.ZERO, 1, false)); director.quiet()
        assertFalse(book.all.any { it.loop && it.on }); assertFalse(book[Word.WHOOP.by(1)]!!.on)
    }

    private companion object { const val DT = 1f / 60 }
}
