package com.jamesashley.expedition.play

import com.jamesashley.expedition.TheGame
import com.jamesashley.expedition.audio.Sounds
import com.jamesashley.expedition.figure.Figure
import com.jamesashley.expedition.film.Bot
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.PickTargets
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.platform.Hands
import com.jamesashley.expedition.kit.platform.Rooms
import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.sim.Trek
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
import kotlin.coroutines.Continuation
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

/** The rope home without a picture: what it was told last. */
@Suppress("UNUSED_PARAMETER")
internal class HomewardView(ctx: SceneContext, party: () -> List<Figure>?, load: () -> Int, private val left: () -> Unit) {
    init { last = this }
    var h: Homeward? = null; var camp: P3? = null; var sunk = false; var fade = 1f; var hidden = true; var closed = false
    suspend fun build() = true
    fun begin(camp: P3?) { this.camp = camp; hidden = false; sunk = false; left() }
    fun draw(dt: Float, h: Homeward, trail: Trail, sunk: Boolean, fade: Float = 1f) { this.h = h; this.sunk = sunk; this.fade = fade }
    fun hide() { hidden = true }
    fun close() { closed = true }
    companion object { var last: HomewardView? = null }
}

/**
 * The end of the last expedition as it ships: the real TheGame, Climb, Trip, Passage, Homecoming and Autoplay, played frame by frame on the PC. 8 is begun at its third
 * stretch and climbed by the film's bot. Stand-ins: what draws, what sounds and the SDK's entities (across's, app/src/pc/.../game, and [HomewardView] above). `bash
 * app/src/pc/java/com/jamesashley/expedition/play/homegame.sh`.
 */
class HomeGame {
    private inner class Play(tris: FloatArray, var eye: P3, vararg files: String) {
        private val due = ConcurrentLinkedQueue<Runnable>()
        private val main = object : CoroutineDispatcher() { override fun dispatch(context: CoroutineContext, block: Runnable) { due += block } }
        val folder: java.io.File = java.nio.file.Files.createTempDirectory("homegame").toFile().also { it.deleteOnExit(); for (f in files.toList() + "leg2") java.io.File(it, f).writeText("") }
        val spots = HashMap<Any, P3>(); val root = Entity()
        val ctx = SceneContext(blank(WalkGame.Around::class.java).also { it.open(folder) }, root, blank(com.jamesashley.expedition.kit.audio.Sfx::class.java), blank(com.jamesashley.expedition.kit.platform.Walls::class.java)) { null }.also { c -> c.scope = CoroutineScope(main + SupervisorJob())
            SceneContext::class.java.getDeclaredField("targets").let { unsafe.putObject(c, unsafe.objectFieldOffset(it), object : PickTargets(root) { override fun put(k: Any, x: Float, y: Float, z: Float, r: Float) { spots[k] = P3(x, y, z) } }) } }
        val game: TheGame; val between: Between
        init {
            PeakView.all.clear(); PeakView.made = 0; Kit.menu = ""; Trip.left = null; HomewardView.last = null
            game = TheGame(); game.ctx = ctx; between = Between(ctx)
            set(TheGame::class.java, game, "trip", Trip(ctx.context).also { it.choose(8) }); set(TheGame::class.java, game, "surfaces", RoomSurfaces(ctx)); set(TheGame::class.java, game, "album", Album(ctx.context))
            set(TheGame::class.java, game, "places", Places(ctx) { null }.also { it.flags.take(Furniture(tris, emptyList(), eye)) }); set(TheGame::class.java, game, "sounds", Sounds(ctx)); set(TheGame::class.java, game, "between", between); game.toured = true
            // The player has got up.
            for (i in 0..80) game.places.chair.step(DT, if (i == 0) eye + P3(3f, 0f, 0f) else eye, 1.6f)
        }
        var clock = 0f; private var told: Climb? = null
        fun frame() {
            clock += DT; ctx.time += DT; ctx.eye = Vector3(eye.x, eye.y, eye.z); spots.clear(); ctx.pinch.frame(DT)
            while (true) (due.poll() ?: break).run()
            game.current?.let { if (it is Climb && it !== told) { told = it; set(Climb::class.java, it, "hertz\$delegate", lazyOf(72f)) } }; game.update(DT)
        }
        fun until(most: Float, what: String, act: () -> Unit = {}, ok: () -> Boolean) { val t = clock + most; val w = System.nanoTime() + 60_000_000_000L
            while (!ok()) { assertTrue("$what: not within $most s", clock < t && System.nanoTime() < w); act(); frame(); Thread.sleep(0, 200_000) } }
        fun run(seconds: Float) { val t = clock + seconds; while (clock < t) { frame(); Thread.sleep(0, 200_000) } }
        val climb get() = game.current as? Climb
        val run get() = get(Climb::class.java, climb!!, "run") as Trek
        val said get() = (get(TheGame::class.java, game, "said") as androidx.compose.runtime.State<*>).value as Spoken?
        val card get() = game.result.value
        fun looks(at: P3) { val d = (at - eye).unit(); ctx.look = Vector3(d.x, d.y, d.z); ctx.face = ctx.look; ctx.yaw = kotlin.math.atan2(-d.x, -d.z) }
        /** 8 stands on [to]; climbed until its result, which the climb has not seen yet. */
        fun climbs(to: Stand) {
            game.trip.stand = to; looks(to.foot); game.go(TheGame.CLIMB); until(30f, "the mountain rises") { climb != null && PeakView.all.any { it.risen && it.at === to } }
            // What the room says is reckoned on another thread.
            Thread.sleep(400); run(0.5f); top(to)
        }
        /** The mountain on [to] is climbed to its end by the film's bot. */
        fun top(to: Stand) { val r = run; val b = Bot(r, r, r::step, to.foot, false, com.jamesashley.expedition.film.Skill.careful, 1, Pages.all.first { it.level.id == 8 }) {}
            b.play(240f); assertNotNull("8 is climbed: ${b.stopped}", r.result); assertFalse(r.result!!.dusk); assertEquals("all are there", 7, r.result!!.count)
        }
        /** The rope's end is taken by look and pinch, and let go over the flag. */
        fun carries() { val h = game.home.rope!!; val e = P3(h.rope.ex, h.rope.ey, h.rope.ez); looks(e); run(0.3f); ctx.pinch.press(spots.entries.minByOrNull { it.value.to(e) }!!.key, "pointer"); until(1f, "the rope is taken") { h.rope.phase == Crossing.Phase.Held }
            looks(h.way.end); until(3f, "it is over the flag", { looks(h.way.end) }) { h.rope.hot }; run(0.3f); ctx.pinch.lift(); until(1f, "it is tied") { h.phase != Homeward.Phase.Carry } }
    }
    /** The table of the made-up room, and the player before it. */ private val table = Stand(P3(1.35f, 0.75f, -1.2f), 0f, Base.Top); private val eye = P3(1.35f, 1.65f, -0.48f)
    private fun Play.untilCard() = until(30f, "the card") { card != null }

    @Test fun ending_roomWithAHome_ropeHomeThenTheCardBesideTheSeven() {
        val p = Play(Rooms.virtual(), eye); p.climbs(table); assertTrue("a home is known", p.game.home.known); assertEquals("it ends at the third flag", 2, p.run.leg); val climb = p.climb; val t = p.clock
        // The bot has read the events of the climb: one of them is told again, for what the climb keeps at its end.
        p.game.lives.saw(com.jamesashley.expedition.sim.Event.FlagPlanted(P3.ZERO, 3, 2))
        p.frame(); assertTrue(p.game.home.holds); assertFalse(p.game.passage.on); assertTrue("done is kept at once", p.game.trip.done(8)); assertTrue("the lives are written", p.game.lives[2].flags == 1)
        p.until(9f, "the rope") { p.game.home.rope != null }; p.frame(); println("home game: the rope is there %.1f s after the result, for ${p.game.home.rope!!.way.flag.piece.said(p.eye)}, tent at ${HomewardView.last!!.camp}".format(p.clock - t)); assertEquals("Carry the rope home.", p.said?.line); assertTrue(p.game.crossed!!.homeward)
        assertNull("no card yet", p.card); assertTrue(p.game.home.on); p.carries(); p.frame(); assertNull("the line goes", p.said); val h = p.game.home.rope!!
        p.until(20f, "all are home", { assertNull(p.card) }) { h.done }; assertEquals(setOf(Homeward.On.Wood), h.on.toSet()); p.untilCard(); println("home game: the card %.1f s after the result".format(p.clock - t))
        assertEquals("the mountain has sunk", 0f, p.game.home.mountain, 0f); assertTrue(HomewardView.last!!.sunk); assertFalse(p.game.home.on); val c = Boards.result(p.ctx); val w = h.wood!!; val e = p.eye; fun turn(x: Float, z: Float) = Math.toDegrees(kotlin.math.atan2(x - e.x, e.z - z).toDouble()).toFloat()
        // It stands beside them as the player sees it, and near enough to be read, however far off they are.
        val off = kotlin.math.abs((turn(c.x, c.z) - turn(w.x, w.z) + 540f) % 360f - 180f); val far = P3(c.x, 0f, c.z).to(P3(e.x, 0f, e.z)); println("home game: the card is %.0f degrees beside them, %.2f m from the eye".format(off, far)); assertTrue("the card is $off degrees beside them", off in 10f..40f); assertTrue("the card is $far m from the eye", far in 0.45f..1.05f)
        assertEquals("all seven", 7, p.card!!.there.count { it }); p.run(3f); assertNotNull("it stays", p.card)
        // On to Free Climb: the next mountain comes where 8 stood, and what was home goes softly.
        call(p.game, "onward"); p.until(40f, "Free Climb") { p.climb !== climb && p.climb != null && p.game.trip.id == 0 && PeakView.all.any { it.risen } }; p.run(1f); assertNull(p.game.home.rope); assertTrue(HomewardView.last!!.hidden); assertFalse(p.game.passage.on); assertNull(p.said); assertNull(p.card)
        assertFalse("no home on Free Climb", p.game.home.known); assertEquals(1f, p.game.home.mountain, 0f)
    }
    @Test fun ending_climbedAgain_endsTheSameWayTwice() { val p = Play(Rooms.virtual(), eye); p.climbs(table); p.untilCard(); val old = p.climb; val first = p.run; call(p.game, "change", p.game.trip.level.sky, 8); p.until(30f, "8 again") { p.climb !== old && p.climb != null && PeakView.all.any { it.risen } }; Thread.sleep(400); p.run(1f); assertTrue(p.game.home.known); assertNull(p.game.home.rope); assertFalse(p.game.home.holds)
        val new = p.run; assertTrue("a new run", new !== first); assertTrue("it has been told too", new.homeward); p.top(table); assertEquals("it ends at the third flag again", 2, new.leg); p.frame(); assertTrue(p.game.home.holds); p.untilCard(); assertTrue(p.game.home.rope!!.done) }
    @Test fun ending_playerDoesNothing_isOverInTime() { val p = Play(Rooms.virtual(), eye); p.climbs(table); p.frame(); val t = p.clock; p.untilCard(); println("home game: nobody touches anything, the card after %.1f s".format(p.clock - t)) }
    @Test fun ending_fileNohome_isTheOneOnTheMountain() { val p = Play(Rooms.virtual(), eye, "nohome"); p.climbs(table); present(p) }
    @Test fun ending_roomWithoutAHome_isTheOneOnTheMountain() { val s = com.jamesashley.expedition.kit.platform.Soup(); s.quad(Vector3(-3f, 0f, -3f), Vector3(3f, 0f, -3f), Vector3(3f, 0f, 3f), Vector3(-3f, 0f, 3f)); s.box(1.35f, 0f, -1.2f, 0.45f, 0.75f, 0.3f); val p = Play(s.result(), eye); p.climbs(table); present(p) }
    private fun present(p: Play) { assertFalse(p.game.home.known); assertEquals("down at the tent", 3, p.run.leg); p.frame(); val t = p.clock; assertFalse(p.game.home.holds); p.untilCard(); assertTrue("as soon as ever", p.clock - t < 6.5f); assertNull(p.game.home.rope); assertFalse(p.game.crossed!!.homeward); assertNull(HomewardView.last?.h); assertEquals(1f, p.game.home.mountain, 0f) }
    @Test fun leaving_whileTheyRide_leavesNothing() { val p = Play(Rooms.virtual(), eye); p.climbs(table); p.until(9f, "the rope") { p.game.home.rope != null }; p.carries(); p.run(1.5f); p.game.dispose(); assertNull(p.game.home.rope); assertNull(p.said); assertTrue(HomewardView.last!!.hidden); assertTrue(HomewardView.last!!.closed) }

    /** The autoplayer's own script for it, with its fake hands, as the emulator runs it. */
    @Test fun autoplay_wayHome_bringsThemHome() {
        for (gaze in listOf(false, true)) { val p = if (gaze) Play(Rooms.virtual(), eye, "gaze") else Play(Rooms.virtual(), eye); p.climbs(table); p.frame(); val a = p.game.auto; val r = p.run; a.started = true; a.climb(r, DT); var over = false; var bad: Throwable? = null
            val m = Autoplay::class.java.declaredMethods.first { it.name == "wayHome" }; m.isAccessible = true; m.invoke(a, 8, Continuation<Unit>(EmptyCoroutineContext) { over = true; bad = it.exceptionOrNull() })
            p.until(45f, "the script is over", { p.ctx.fakeLook?.let { p.ctx.look = it }; val at = a.right.at; p.ctx.pinches[1] = if (a.right.shown && !a.right.flat) Hands.Pinch(Vector3(at.x, at.y, at.z), a.right.grip >= 1f) else null; a.climb(r, DT) }) { over }
            bad?.let { throw it }; assertTrue("step 896, gaze $gaze", 896 in a.passed) } }

    private companion object {
        const val DT = 1 / 72f
        val unsafe = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe").let { it.isAccessible = true; it.get(null) as sun.misc.Unsafe }
        @Suppress("UNCHECKED_CAST") fun <T> blank(c: Class<T>): T = unsafe.allocateInstance(c) as T
        fun get(c: Class<*>, o: Any?, f: String): Any? = c.getDeclaredField(f).let { it.isAccessible = true; it.get(o) }
        fun set(c: Class<*>, o: Any?, f: String, v: Any?) = c.getDeclaredField(f).let { it.isAccessible = true; it.set(o, v) }
        fun call(o: Any, m: String, vararg a: Any?) { o.javaClass.declaredMethods.first { it.name == m }.let { it.isAccessible = true; it.invoke(o, *a) } }
    }
}
