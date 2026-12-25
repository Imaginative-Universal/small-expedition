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
            PeakView.all.clear(); PeakView.made = 0; Kit.menu = ""; Trip.left = null; set(Mountain::class.java, null, "made", 0)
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
    @Test fun line_playerWalksOver_goesAndStaysAway() { val p = far(); p.until(6f, "the line goes", { p.eye = P3(0f, 1.6f, p.eye.z - 0.9f * DT) }) { p.said == null }; val far = p.eye.z - table.foot.z; assertTrue("$far m from the mountain", far in 0.9f..1.2f); p.eye = chair; p.run(3f); assertNull(p.said) }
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

    @Test fun leaving_restart_leavesNoLine() { val p = far(); assertNotNull(p.said); p.game.dispose(); assertNull(p.said) }
    @Test fun leaving_moveTheMountain_leavesNoLine() { val p = far(); p.settings("moveMountain"); p.until(8f, "the tent waits") { p.game.current is Place }; p.run(2f); assertNull(p.said) }
    @Test fun leaving_moveTheMountainWhileItIsBrought_bringsNothing() { val p = far(); p.said!!.start!!(); p.settings("moveMountain"); p.until(8f, "the tent waits") { p.game.current is Place }; p.run(4f); assertTrue(p.game.current is Place); assertEquals(emptyList<Stand>(), p.between.gone); assertNull(p.said) }
    @Test fun leaving_anotherExpeditionFromTheJournal_leavesNoLine() { val p = far(); p.game.trip.choose(5); p.game.go(TheGame.PLACE); p.until(8f, "the tent waits") { p.game.current is Place }; p.run(2f); assertNull(p.said) }
    @Test fun leaving_climbAgainFromTheChair_asksAgain() { val p = far(); val old = p.climb; TheGame::class.java.declaredMethods.first { it.name == "change" }.let { it.isAccessible = true; it.invoke(p.game, p.game.trip.level.sky, 2) }; p.until(20f, "it rises again") { p.climb !== old && p.climb != null && PeakView.all.any { !it.risen } }; p.run(4f); assertEquals(Say.WALK, p.said?.line) }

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
