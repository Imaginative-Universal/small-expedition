package com.jamesashley.expedition.play

import com.jamesashley.expedition.TheGame
import com.jamesashley.expedition.audio.Sounds
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.PickTargets
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.platform.Rooms
import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.sim.Trek
import com.jamesashley.expedition.ui.Say
import com.jamesashley.expedition.ui.Spoken
import com.jamesashley.expedition.view.Between
import com.jamesashley.expedition.view.PeakView
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Vector3
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.coroutines.CoroutineContext

/**
 * "Walk over to them." and "Bring it here" as they ship: the real TheGame, Climb, Place, Trip, Mountain and Passage, compiled by Gradle, played frame by frame on the
 * PC. Stand-ins: what draws, what sounds, and the SDK's entities (the other files of this folder). The buttons are pressed through what the cards call.
 * `BUILD=<classes> ALSO="<the files of this folder>" bash tools/studio/across.sh WalkGame`.
 */
class WalkGame {
    /** The app's folder and its small store, in memory. */
    class Around(private val folder: java.io.File) : android.content.ContextWrapper(null) {
        private var kept: HashMap<String, android.content.SharedPreferences>? = null; private var dir: java.io.File? = null
        fun open(f: java.io.File) { dir = f; kept = HashMap() }
        override fun getExternalFilesDir(t: String?) = dir
        override fun getFilesDir() = dir
        override fun getSystemService(n: String): Any? = null
        override fun getSystemServiceName(c: Class<*>): String = ""
        override fun getSharedPreferences(n: String, m: Int) = kept!!.getOrPut(n) { val v = HashMap<String, Any?>()
            fun <T> fake(c: Class<T>, f: (String, Array<Any?>) -> Any?): T { @Suppress("UNCHECKED_CAST") return java.lang.reflect.Proxy.newProxyInstance(c.classLoader, arrayOf(c)) { _, k, a -> f(k.name, a ?: arrayOf()) } as T }
            var e: android.content.SharedPreferences.Editor? = null
            e = fake(android.content.SharedPreferences.Editor::class.java) { k, a -> if (k.startsWith("put")) v[a[0] as String] = a[1]; if (k == "commit") true else if (k == "apply") null else e }
            fake(android.content.SharedPreferences::class.java) { k, a -> if (k == "edit") e else if (k == "contains") a[0] in v else if (k == "getAll") v else if (k.startsWith("get")) v[a[0]] ?: a[1] else null } }
    }

    private inner class Play(tris: FloatArray, var eye: P3, id: Int = 2) {
        private val due = ConcurrentLinkedQueue<Runnable>()
        private val main = object : CoroutineDispatcher() { override fun dispatch(context: CoroutineContext, block: Runnable) { due += block } }
        val folder: java.io.File = java.nio.file.Files.createTempDirectory("walkgame").toFile().also { it.deleteOnExit() }
        val spots = HashMap<Any, P3>(); val root = Entity()
        val ctx = SceneContext(blank(Around::class.java).also { it.open(folder) }, root, blank(com.jamesashley.expedition.kit.audio.Sfx::class.java), blank(com.jamesashley.expedition.kit.platform.Walls::class.java)) { null }.also { c -> c.scope = CoroutineScope(main + SupervisorJob())
            SceneContext::class.java.getDeclaredField("targets").let { unsafe.putObject(c, unsafe.objectFieldOffset(it), object : PickTargets(root) { override fun put(k: Any, x: Float, y: Float, z: Float, r: Float) { spots[k] = P3(x, y, z) } }) } }
        val game: TheGame; val between: Between
        init {
            PeakView.all.clear(); com.jamesashley.expedition.view.BaseView.all.clear(); PeakView.made = 0; Kit.menu = ""; Trip.left = null; set(Mountain::class.java, null, "made", 0)
            game = TheGame(); game.ctx = ctx; between = Between(ctx)
            set(TheGame::class.java, game, "trip", Trip(ctx.context).also { it.choose(id) }); set(TheGame::class.java, game, "surfaces", RoomSurfaces(ctx)); set(TheGame::class.java, game, "album", Album(ctx.context))
            set(TheGame::class.java, game, "places", Places(ctx) { null }.also { it.flags.take(Furniture(tris, emptyList(), eye)) }); set(TheGame::class.java, game, "sounds", Sounds(ctx)); set(TheGame::class.java, game, "between", between); game.toured = true
        }
        var clock = 0f; private var told: Climb? = null
        fun frame() {
            clock += DT; ctx.time += DT; ctx.eye = Vector3(eye.x, eye.y, eye.z); spots.clear(); ctx.pinch.frame(DT)
            while (true) (due.poll() ?: break).run()
            // Android's own classes are empty on the PC: the display's rate is told to each new climb.
            game.current?.let { if (it is Climb && it !== told) { told = it; set(Climb::class.java, it, "hertz\$delegate", lazyOf(72f)) } }; game.update(DT)
        }
        /** Until [ok], at most [most] seconds of the game; what other threads work out may take its time. */
        fun until(most: Float, what: String, act: () -> Unit = {}, ok: () -> Boolean) { val t = clock + most; val w = System.nanoTime() + 60_000_000_000L
            while (!ok()) { assertTrue("$what: not within $most s", clock < t && System.nanoTime() < w); act(); frame(); Thread.sleep(1) } }
        fun run(seconds: Float) { val t = clock + seconds; while (clock < t) { frame(); Thread.sleep(0, 200_000) } }
        val climb get() = game.current as? Climb
        val run get() = get(Climb::class.java, climb!!, "run") as Trek
        /** Where the rules have the mountain stand: there whoever falls comes down. */
        val rules: Stand get() { val b = get(Trek::class.java, run, "below"); return get(b!!::class.java, b, "stand") as Stand }
        val walk get() = get(Climb::class.java, climb!!, "walk") as Walk
        val said get() = (get(TheGame::class.java, game, "said") as androidx.compose.runtime.State<*>).value as Spoken?
        /** Where the line stands, as degrees beside the mountain. */
        val aside: Float get() { val v = get(TheGame::class.java, game, "saidAt") as Vector3; val m = game.trip.stand!!.foot; return Tour.angle(P3(eye.x, 0f, eye.z), P3(v.x - eye.x, 0f, v.z - eye.z), P3(m.x, 0f, m.z)) }
        fun looks(at: P3) { val d = (at - eye).unit(); ctx.look = Vector3(d.x, d.y, d.z); ctx.face = ctx.look; ctx.yaw = kotlin.math.atan2(-d.x, -d.z) }
        /** The mountain stands on [to] and has risen; the one before it stood at [last]. */
        fun begin(to: Stand, last: Stand?) { game.trip.stand = to; set(TheGame::class.java, game, "stood", last); looks(to.foot); game.go(TheGame.CLIMB); until(20f, "the mountain rises") { climb != null && PeakView.all.any { it.risen && it.at === to } }; run(0.5f) }
        fun settings(name: String) { Kit.menu = "settings"; TheGame::class.java.getDeclaredMethod(name).let { it.isAccessible = true; it.invoke(game) }; Kit.menu = "" }
    }

    private val chair = P3(0f, 1.15f, 0f); private val table = Stand(P3(0f, 0.75f, -2.4f), 0f, Base.Top); private val here = Stand(P3(0.72f, 0.70f, -0.1f), -1.4f, Base.Top)
    private fun far(id: Int = 2) = Play(Rooms.virtual(), chair, id).also { it.begin(table, here) }

    @Test fun line_mountainOutOfReach_standsOnItsSide() { val p = far(); assertEquals(Say.WALK, p.said?.line); assertEquals(Say.BRING, p.said?.button); assertNotNull(p.said?.start); assertTrue("${p.aside} degrees beside it", p.aside < 5f); p.run(12f); assertEquals("it stays", Say.WALK, p.said?.line) }
    @Test fun line_mountainInReach_isNotSaid() { val p = Play(Rooms.virtual(), chair); p.begin(here, null); p.run(2f); assertNull(p.said) }
    @Test fun line_playerWalksOver_goesAndStaysAway() { val p = far(); p.until(6f, "the line goes", { p.eye = P3(0f, 1.6f, p.eye.z - 0.9f * DT) }) { p.said == null }; val far = p.eye.z - table.foot.z; assertTrue("$far m from the mountain", far in 0.9f..1.2f); p.run(0.8f); assertFalse("they are there", p.walk.on); p.eye = chair; p.run(3f); assertNull(p.said) }
    @Test fun line_ropeTakenByLookAndPinch_goes() { val p = far(); p.until(20f, "something to pinch") { p.run.cue != null }; val at = p.run.cue!!.at; p.looks(at); p.frame(); val key = p.spots.entries.minByOrNull { it.value.to(at) }!!.key
        p.until(3f, "the line goes", { if (!p.ctx.pinch.down) p.ctx.pinch.press(key, "pointer") }) { p.said == null }; assertFalse(p.walk.on) }

    @Test fun button_pressedTwice_bringsTheSameExpeditionBackOnce() {
        val p = far(); val made = PeakView.made; val press = p.said!!.start!!; press(); press(); p.frame(); press(); assertNull("the line goes at once", p.said); val old = p.climb
        p.until(20f, "it stands at the old place") { p.climb !== old && PeakView.all.any { it.risen && it.at?.foot?.x == here.foot.x } }; p.run(2f)
        assertEquals("one mountain made", made + 1, PeakView.made); assertEquals("the same expedition", 2, p.game.trip.id); assertEquals(here.foot.x, p.game.trip.stand!!.foot.x, 1e-4f); assertEquals(here.foot.z, p.game.trip.stand!!.foot.z, 1e-4f)
        assertEquals("the far one went into the snow, once", listOf(table), p.between.gone); assertNull("in reach now", p.said); assertFalse(p.walk.on); press(); p.run(1f); assertEquals("a late press does nothing", made + 1, PeakView.made)
    }
    @Test fun button_oldPlaceOutOfReach_bringsItToAnotherPlaceInReach() { val p = Play(Rooms.virtual(), chair); p.begin(table, Stand(P3(2.6f, 0.7f, 1.5f), 0f, Base.Top)); val old = p.climb; p.said!!.start!!(); p.until(20f, "it comes") { p.climb !== old && p.climb != null && PeakView.all.any { it.risen } }; p.run(1f); assertTrue("in reach, ${p.game.trip.stand!!.foot}", Ways.reaches(p.game.trip.stand!!, chair)); assertNull(p.said) }
    @Test fun button_mountainCannotBeMade_lineComesBack() { val p = far(); val old = p.climb; java.io.File(p.folder, "break").writeText(""); set(Mountain::class.java, null, "made", 0); p.said!!.start!!(); p.run(3f); assertEquals("it was tried", 1, get(Mountain::class.java, null, "made")); assertNotNull("the line is back", p.said); assertEquals(Say.WALK, p.said!!.line); assertTrue(p.climb === old); assertEquals(table, p.game.trip.stand)
        // And a second press, which works, brings it.
        java.io.File(p.folder, "break").delete(); p.said!!.start!!(); p.until(20f, "it comes after all") { p.climb !== old && p.climb != null && PeakView.all.any { it.risen && it.at?.foot?.x == here.foot.x } } }
    @Test fun button_thenARopeIsTaken_theClimbStaysWhereItIs() { val p = far(); val old = p.climb; p.said!!.start!!(); p.walk.step(DT, chair, true); p.run(6f); assertTrue(p.climb === old); assertEquals(table, p.game.trip.stand); assertNull(p.said) }

    // ---- The height is set to the eye of whoever arrives.

    /** A cabinet 0.52 m high, 2.4 m off, and a mountain on rock over it, made for somebody who stands. */
    private fun cabinet(eye: P3): Pair<Play, Stand> { val s = com.jamesashley.expedition.kit.platform.Soup(); fun p(x: Float, z: Float): Vector3 { return Vector3(x, 0f, z) }; s.quad(p(-3f, -3f), p(3f, -3f), p(3f, 3f), p(-3f, 3f)); s.box(0f, 0f, -2.4f, 0.6f, 0.52f, 0.4f)
        val p = Play(s.result(), eye); val f = p.game.places.room!!; val at = f.fit(f.pieces.single(), P3(0f, 1.6f, -1.68f), com.jamesashley.expedition.play.Camps.Asks(Levels.of(2)))!!.stand; assertEquals(Base.Rock, at.on); p.begin(at, here); return p to at }
    private fun Play.walksTo(e: P3) = until(9f, "they walk over", { val d = P3(e.x - eye.x, 0f, e.z - eye.z); val l = d.len(); eye = if (l < 0.013f) e else P3(eye.x + d.x / l * 0.0125f, e.y, eye.z + d.z / l * 0.0125f) }) { eye == e }

    @Test fun settle_everyEye_setOnceAndTheClimbBegins() {
        for (h in listOf(0.9f, 1.1f, 1.3f, 1.5f, 1.7f, 1.85f)) { val (p, at) = cabinet(P3(0f, h, 0f)); val old = p.climb; val want = Lift.settled(p.game.places.room, at, P3(0f, h, -1.68f), p.game.trip.level); p.walksTo(P3(0f, h, -1.68f))
            if (want == null) { p.run(8f); assertTrue("eye $h: it stays", p.climb === old) } else { p.until(20f, "eye $h: it is set") { p.climb !== old && PeakView.all.any { it.risen && it.at !== at } }; p.run(8f); assertEquals("once", listOf(at), p.between.gone) }
            val s = p.game.trip.stand!!; println("eye %.2f: %s, %.2f under it, %.2f m of rock, ${if (want == null) "stays" else "set"}".format(h, s.on, h - s.foot.y, s.drop)); assertEquals(want?.foot?.y ?: at.foot.y, s.foot.y, 1e-3f); assertEquals(at.foot.x, s.foot.x, 1e-4f); assertEquals(at.foot.z, s.foot.z, 1e-4f)
            assertEquals("the rules know what it stands on", s, p.rules); assertTrue("in reach", Ways.reaches(s, p.eye)); assertNull("eye $h", p.said); assertFalse(p.walk.on); val v = com.jamesashley.expedition.view.BaseView.all; if (s.on == Base.Rock) { assertEquals("one base", listOf(s), v.map { it.stand }); assertEquals(1f, v[0].high, 1e-3f) } else assertTrue("no base is left", v.isEmpty()) ; p.game.dispose() }
    }
    @Test fun settle_somethingIsTakenMeanwhile_itStaysWhereItIs() { val (p, at) = cabinet(P3(0f, 1.2f, 0f)); val old = p.climb; val e = P3(0f, 1.2f, -1.68f); p.walksTo(e); p.until(2f, "it is wanted") { p.walk.on && !p.walk.asks && get(Mountains::class.java, p.game.mountains, "making") != null && p.game.mountains.settled(Lift.settled(p.game.places.room, at, e, p.game.trip.level)!!) }
        p.walk.step(DT, e, true); p.run(8f); assertTrue(p.climb === old); assertEquals(at, p.game.trip.stand); assertTrue(p.between.gone.isEmpty()); assertFalse(p.walk.on) }
    @Test fun settle_thenRestart_keepsTheHeight() { val (p, at) = cabinet(P3(0f, 1.4f, 0f)); p.walksTo(P3(0f, 1.4f, -1.68f)); val old = p.climb; p.until(20f, "it is set") { p.climb !== old && p.climb != null && PeakView.all.any { it.risen && it.at !== at } }; p.run(1f); val s = p.game.trip.stand!!; val now = p.climb; val made = PeakView.made
        TheGame::class.java.declaredMethods.first { it.name == "change" }.let { it.isAccessible = true; it.invoke(p.game) }; p.until(20f, "it rises again") { p.climb !== now && p.climb != null && PeakView.all.any { it.risen && it.at === s } }; p.run(4f); assertEquals("the same one", made, PeakView.made); assertEquals(s, p.game.trip.stand); assertEquals("after Restart too", s, p.rules); assertEquals(1f, com.jamesashley.expedition.view.BaseView.all.single { it.stand === s }.high, 1e-3f) }
    @Test fun base_growsWithTheMountain_andGoesWithIt() { val (p, at) = cabinet(P3(0f, 1.6f, -1.68f)); val b = com.jamesashley.expedition.view.BaseView.all.single(); assertEquals(1f, b.high, 1e-3f); p.settings("moveMountain"); var last = 1f; p.until(8f, "the tent waits", { assertTrue("only down", b.high <= last + 1e-4f); last = b.high }) { p.game.current is Place }; p.run(1f); assertEquals(0f, b.high, 0.01f); assertTrue(at.drop > 0.3f) }

    /** From one summit over to the low cabinet: the rock stands before the first of the six lands on it, carries the mountain without a gap, and is set to the player when they come. */
    @Test fun crossing_toALowCabinet_rockFirst_thenTheMountain_thenTheHeight() {
        val s = com.jamesashley.expedition.kit.platform.Soup(); fun p(x: Float, z: Float): Vector3 { return Vector3(x, 0f, z) }; s.quad(p(-3f, -3f), p(3f, -3f), p(3f, 3f), p(-3f, 3f)); s.box(0f, 0f, -2.4f, 0.6f, 0.52f, 0.4f)
        val p = Play(s.result(), P3(0f, 1.15f, 0f)); p.begin(here, null); val old = p.climb; val views = com.jamesashley.expedition.view.BaseView.all; assertTrue(views.isEmpty())
        p.game.passage.summit(here.foot + P3(0f, 0.45f, 0f)); TheGame::class.java.getDeclaredMethod("onward").let { it.isAccessible = true; it.invoke(p.game) }
        p.until(20f, "the rope waits") { p.game.passage.on }; assertEquals(Base.Rock, p.game.passage.crossing!!.way.stand.on); var landed = false; var low = 1f; var least = 9f; var full = false; var most = 0
        p.until(60f, "the next mountain rises", { val c = p.game.passage.crossing; val stand = c?.way?.stand ?: p.game.trip.stand!!; val b = views.firstOrNull { it.stand === stand }; most = maxOf(most, views.size)
            if (c != null && (0 until 6).any { c.t(it) >= 1f } && !landed) { landed = true; low = b?.high ?: 0f }; if (b != null && b.high > 0.999f) full = true; if (landed && full) least = minOf(least, b?.high ?: 0f) }) { p.climb !== old && p.climb != null && PeakView.all.any { it.risen && it.at?.on == Base.Rock } }
        assertTrue(landed); assertEquals("the first lands on rock that stands", 1f, low, 1e-3f); assertEquals("and it never sinks under them", 1f, least, 1e-3f); println("crossing: rock whole at the first landing, at most $most bases"); p.run(1f); assertEquals(Say.WALK, p.said?.line)
        val at = p.game.trip.stand!!; val now = p.climb; p.walksTo(P3(0f, 1.25f, -1.68f)); p.until(20f, "it is set") { p.climb !== now && p.climb != null && PeakView.all.any { it.risen && it.at !== at } }; p.run(6f); val to = p.game.trip.stand!!
        assertEquals(Camps.under(p.game.trip.level), 1.25f - to.foot.y, Lift.GOOD); assertEquals(at.ground.y, to.ground.y, 0.02f); assertNull(p.said); assertTrue(views.size <= 1); assertEquals(to, p.rules); assertEquals("expedition 3 all the time", 3, p.game.trip.id); assertEquals("each went once", 2, p.between.gone.size)
    }

    @Test fun leaving_restart_leavesNoLine() { val p = far(); assertNotNull(p.said); p.game.dispose(); assertNull(p.said) }
    @Test fun leaving_moveTheMountain_leavesNoLine() { val p = far(); p.settings("moveMountain"); p.until(8f, "the tent waits") { p.game.current is Place }; p.run(2f); assertNull(p.said) }
    @Test fun leaving_moveTheMountainWhileItIsBrought_bringsNothing() { val p = far(); p.said!!.start!!(); p.settings("moveMountain"); p.until(8f, "the tent waits") { p.game.current is Place }; p.run(4f); assertTrue(p.game.current is Place); assertEquals(emptyList<Stand>(), p.between.gone); assertNull(p.said) }
    @Test fun leaving_anotherExpeditionFromTheJournal_leavesNoLine() { val p = far(); p.game.trip.choose(5); p.game.go(TheGame.PLACE); p.until(8f, "the tent waits") { p.game.current is Place }; p.run(2f); assertNull(p.said) }
    @Test fun leaving_climbAgainFromTheChair_asksAgain() { val p = far(); val old = p.climb; TheGame::class.java.declaredMethods.first { it.name == "change" }.let { it.isAccessible = true; it.invoke(p.game) }; p.until(20f, "it rises again") { p.climb !== old && p.climb != null && PeakView.all.any { !it.risen } }; p.run(4f); assertEquals(Say.WALK, p.said?.line) }

    /** The mountain is won from across the room, or the player has sat down again: the next one comes to them, and nobody is asked to walk. */
    @Test fun leaving_onwardFromTheChair_theNextOneComesToThePlayer() { for (id in listOf(0, 2)) { val p = far(id); val old = p.climb; TheGame::class.java.getDeclaredMethod("onward").let { it.isAccessible = true; it.invoke(p.game) }; p.until(40f, "the next one rises") { p.climb !== old && p.climb != null && PeakView.all.any { it.risen } }; p.run(3f)
        val s = p.game.trip.stand!!; assertTrue("$id: ${s.foot}", com.jamesashley.expedition.play.Ways.reaches(s, chair)); assertNull(p.said); assertEquals("the old one sinks where it stood", table.foot, p.between.gone.single().foot); assertEquals(if (id == 0) 1 else 0, p.game.trip.stage) } }
    @Test fun dusk_waitsUntilThePlayerIsThere() { val p = far(0); val day = p.run.level.day; assertTrue("Free Climb has a dusk", day > 0f); p.run(20f); assertEquals(1f, p.run.daylight, 0.01f); p.eye = P3(0f, 1.6f, -1.6f); p.run(1f); val then = p.run.daylight; p.run(15f); assertTrue("${p.run.daylight} from $then", p.run.daylight < then - 0.02f) }
    @Test fun autoplay_cannotWalk_hasItBrought() { val p = Play(Rooms.virtual(), chair); SceneContext::class.java.getDeclaredField("autoplay").let { it.isAccessible = true; it.setBoolean(p.ctx, true) }; p.begin(table, here); val old = p.climb; p.until(20f, "it is brought", { p.game.autoplay(p.clock, DT) }) { p.climb !== old && p.climb != null && PeakView.all.any { it.risen && it.at?.foot?.x == here.foot.x } }; assertNull(p.said) }

    private companion object {
        const val DT = 1 / 72f
        val unsafe = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe").let { it.isAccessible = true; it.get(null) as sun.misc.Unsafe }
        @Suppress("UNCHECKED_CAST") fun <T> blank(c: Class<T>): T = unsafe.allocateInstance(c) as T
        fun get(c: Class<*>, o: Any?, f: String): Any? = c.getDeclaredField(f).let { it.isAccessible = true; it.get(o) }
        fun set(c: Class<*>, o: Any?, f: String, v: Any?) = c.getDeclaredField(f).let { it.isAccessible = true; it.set(o, v) }
    }
}
