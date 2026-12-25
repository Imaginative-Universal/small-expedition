package com.jamesashley.expedition.play

import com.jamesashley.expedition.audio.Wayfare
import com.jamesashley.expedition.kit.PickTargets
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.platform.Ground
import com.jamesashley.expedition.kit.platform.Hands
import com.jamesashley.expedition.kit.platform.Rooms
import com.jamesashley.expedition.kit.platform.Soup
import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.NoSurfaces
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.sim.Trek
import com.jamesashley.expedition.terrain.Massif
import com.pico.spatial.core.math.Vector3
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

/**
 * From one summit to the next mountain, as [Passage] ships: made-up rooms, a player by hand or by the system's look and pinch, the chapters changed as kit/Chapters.kt
 * does it. What is reckoned costs what it takes on this PC; what the renderer needs for a mountain cannot be measured here and is [MADE], from the headset's log of
 * 2026-12-24. `ALSO="...Passage.kt ...AcrossRooms.kt" bash tools/studio/across.sh AcrossRooms`; ROOMS=200.
 */
class AcrossRooms {
    private val unsafe = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe").let { it.isAccessible = true; it.get(null) as sun.misc.Unsafe }
    @Suppress("UNCHECKED_CAST") private fun <T> blank(c: Class<T>): T = unsafe.allocateInstance(c) as T
    private enum class Who { Hand, Look }

    /** The game round a passage: one main thread that runs what is due once a frame, and a planner whose thoughts arrive as late as they took. */
    private inner class World(tris: FloatArray, var eye: P3, val sits: Boolean, start: Int = 1, val slow: Float = 0f, val never: Boolean = false, val free: Boolean = false, val busy: Long = 0L) : Voyage {
        var clock = 0f; private val due = ArrayList<Pair<Float, Runnable>>(); private var late = 0f; private var thinking = false
        private val main = object : CoroutineDispatcher() { override fun dispatch(context: CoroutineContext, block: Runnable) { synchronized(due) { due += (if (thinking) Float.MAX_VALUE else clock) to block } } }
        /** [busy]: a real thread that has something else to do for so many ms first. */
        private val real = if (busy > 0) java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r).apply { isDaemon = true } } else null
        override val planner = object : CoroutineDispatcher() { override fun dispatch(context: CoroutineContext, block: Runnable) {
            if (real != null) { real.execute(block); return }
            val t0 = System.nanoTime(); thinking = true; block.run(); thinking = false; val s = (System.nanoTime() - t0) / 1e9f; late = maxOf(late, s)
            synchronized(due) { for (i in due.indices) if (due[i].first == Float.MAX_VALUE) due[i] = clock + s to due[i].second } } }
        val scope = CoroutineScope(main + Job()); var key: Any? = null
        override val ctx = blank(com.pico.spatial.core.ecs.Entity::class.java).let { root -> SceneContext(blank(android.content.ContextWrapper::class.java), root, blank(com.jamesashley.expedition.kit.audio.Sfx::class.java), blank(com.jamesashley.expedition.kit.platform.Walls::class.java)) { null }.also { c -> c.scope = scope
            SceneContext::class.java.getDeclaredField("targets").let { unsafe.putObject(c, unsafe.objectFieldOffset(it), object : PickTargets(root) { override fun put(k: Any, x: Float, y: Float, z: Float, r: Float) { key = k } }) } } }
        init { occupy(busy) }
        fun occupy(ms: Long) { real?.execute { Thread.sleep(ms) } }
        override var room = Furniture(tris, emptyList(), eye); val all = Flags().also { it.take(room) }; override val flags get() = all.all; override var version = 0; override val seated get() = sits; override val plain = never
        override var now = start; override val after get() = if (free) 0 else now + 1; override var climbing = true
        override var stand: Stand? = Camps.suggest(Ground(tris, eye.x, eye.y, eye.z), eye, 0f, Camps.Asks(of(start))).stand
        // As play/Trip.kt has it: in Free Climb the number stays 0 and the stage goes up; from the summit on, 0 means the mountain after this one.
        var stage = 0; var up = false; private fun stageOf() = if (up) stage + 1 else stage
        fun of(e: Int): Level = if (free) frees.getOrPut(stageOf()) { Levels.free(7, stageOf() + 1) } else Levels.of(e)
        fun nameOf(e: Int) = if (free) "0/${stageOf()}" else "$e"
        override suspend fun level(e: Int): Level = of(e)
        // As play/Mountain.kt has it: one made ahead, one being made, and the one climbed last.
        private var early: String? = null; private var making: String? = null; private var last: String? = null; var lost = 0; var climbed = nameOf(start)
        val aheads = ArrayList<Int>(); var made: Stand? = null; var ready = -1f; var line: String? = null; val heard = ArrayList<String>()
        override fun ahead(e: Int, on: Base) { val n = nameOf(e); if (early == n) return; if (making != null) { lost++; making = null; ready = -1f; made = null }; last = null; early = n; aheads += e }
        override fun prepare(e: Int, stand: Stand) { assertEquals("the mountain of the next expedition", now, e); early = null; making = nameOf(e); val t0 = System.nanoTime(); val r = rock(of(e)); r.mesh(stand.on); Trek(of(e).placed(stand.foot, stand.yaw), r.placed(stand, NoSurfaces), eye); made = stand; ready = clock + (System.nanoTime() - t0) / 1e9f + MADE + slow }
        override val teaches = true; override fun crossed() {}
        override fun say(line: String?, at: P3?) { this.line = line }
        var calls = 0; private var flagsHeard = 0
        override fun hear(dt: Float, way: Wayfare, fresh: Boolean) { if (way.places < flagsHeard) calls++; flagsHeard = way.places; val s = (if (way.ropeAt != null) "rope " else "") + (if (way.tied) "tied " else "") + (0 until 6).count { way.slides(it) != null }.let { if (it > 0) "slides" else "" }; if (heard.lastOrNull() != s) heard += s }
        var left = 0
        val seen = object : PassageSight { override suspend fun build() = true; override fun begin(level: Level) {}; override fun leave() { left++ }; override fun draw(dt: Float, c: Crossing, sunk: Boolean, ups: Float) {}; override fun hide() {}; override fun close() {} }
        val passage = Passage(this, seen)

        /** The chapters: the old mountain fades, is taken off, and the next is waited for. */
        var gone = -1f; var sunkAt = -1f; var acrossAt = -1f; var rose = -1f; var asked = 0f; private var building = false; private val waits = ArrayList<Pair<() -> Boolean, () -> Unit>>()
        private suspend fun wait(ok: () -> Boolean) = suspendCancellableCoroutine<Unit> { c -> waits += ok to { c.resume(Unit) } }
        fun sink() { assertEquals("sinks once", -1f, sunkAt, 0f); sunkAt = clock; gone = 0.45f }
        fun frame(walk: () -> Unit = {}) {
            clock += DT; ctx.time += DT; ctx.eye = Vector3(eye.x, eye.y, eye.z); walk(); ctx.pinch.frame(DT)
            // As long as something is due.
            while (true) { val b = synchronized(due) { val i = due.indexOfFirst { it.first <= clock }; if (i < 0) null else due.removeAt(i).second } ?: break; b.run() }
            for (w in waits.toList()) if (w.first()) { waits.remove(w); w.second() }
            passage.draw(DT); passage.crossing?.let { if (it.across && acrossAt < 0f) acrossAt = clock }
            if (gone >= 0f) { gone -= DT; if (gone < 0f && !building) { building = true; scope.launch { if (last == nameOf(now)) { made = stand; ready = clock } else if (made?.foot != stand?.foot) prepare(now, stand!!); last = null; wait { ready in 0f..clock }; making = null; climbed = nameOf(now); passage.landed(); rose = clock; passage.risen(); building = false } } }
        }
        fun summit() { val l = of(now).placed(stand!!.foot, stand!!.yaw); passage.summit(l.ledge(l.legs.last().goal).at); acrossAt = -1f; rose = -1f; sunkAt = -1f; made = null; ready = -1f; up = true }
        /** "Climb again" on the card: TheGame's `again`, then the chapter with the mountain climbed last. */
        fun again() { passage.end(); up = false; last = nameOf(now); rose = -1f; sunkAt = -1f; sink() }
        /** Another expedition from the Journal: the tent first, which breaks a crossing off (Place.build), then its mountain at [at]. */
        fun journal(e: Int) { now = e; up = false; climbing = false; passage.end(); left = 0 }
        fun camp(at: Stand) { stand = at; climbing = true; made = null; ready = -1f; rose = -1f; sunkAt = -1f; prepare(now, at); sink() }
        /** One press on Next. */
        var begun: Boolean? = null
        fun next() { begun = null; asked = clock; if (free) stage++ else now++; up = false; scope.launch { begun = passage.begin { sink() } } }
        fun until(most: Float, walk: () -> Unit = {}, ok: () -> Boolean): Boolean { val t = clock + most; while (!ok()) { if (clock > t) return false; frame(walk) }; return true }
    }

    /** What the player does: 1.2 m a second with the hand, 0.9 on foot; the look turns there in 0.15 s. */
    private inner class Player(val w: World, val who: Who) {
        var look = P3(0f, -0.3f, -1f).unit(); var hand = w.eye + P3(0.15f, -0.4f, -0.25f); private var held = false
        fun act() {
            val c = w.passage.crossing ?: return; if (c.phase >= Crossing.Phase.Flies) { w.ctx.pinches[1] = null; if (held) w.ctx.pinch.lift(); held = false; return }
            val has = c.phase == Crossing.Phase.Held; val to = if (has) w.passage.goal else w.passage.end; look = (look + ((to - w.eye).unit() - look) * (DT / 0.15f)).unit(); w.ctx.look = Vector3(look.x, look.y, look.z)
            if (who == Who.Look) { if (!held && c.phase == Crossing.Phase.Waits && Tour.angle(w.eye, look, to) < 5f && w.key != null && c.since > 0.3f) held = w.ctx.pinch.press(w.key!!, "pointer") else if (held && c.hot && c.since > 0.4f) { w.ctx.pinch.lift(); held = false }; return }
            val shoulder = w.eye + P3(0f, -0.2f, 0f); val v = to - shoulder; val want = if (v.len() > 0.65f) shoulder + v.unit() * 0.6f else to; if (!w.sits && v.len() > 0.65f) w.eye = w.eye + P3(v.x, 0f, v.z).unit() * (0.9f * DT)
            val m = want - hand; hand = if (m.len() < 1.2f * DT) want else hand + m.unit() * (1.2f * DT)
            val near = hand.to(w.passage.end) < 0.06f; held = if (has) !(c.hot && c.since > 0.4f && (hand.to(to) < 0.2f || c.since > 8f || w.sits && m.len() < 0.02f)) else (near || w.sits && m.len() < 0.02f && Tour.angle(w.eye, look, to) < 4f) && c.since > 0.4f
            w.ctx.pinches[1] = Hands.Pinch(Vector3(hand.x, hand.y, hand.z), held, held)
        }
    }

    private fun furnished(seed: Int): FloatArray { val rnd = Random(seed); fun r(a: Float, b: Float): Float { return a + rnd.nextFloat() * (b - a) }
        val s = Soup(); fun p(x: Float, y: Float, z: Float): Vector3 { return Vector3(x, y, z) }
        val half = r(1f, 3f)
        s.quad(p(-half, 0f, -half), p(half, 0f, -half), p(half, 0f, half), p(-half, 0f, half))
        for ((x, z) in listOf(1f to 0f, -1f to 0f, 0f to 1f, 0f to -1f)) { val a = p(x * half - z * half, 0f, z * half + x * half); val b = p(x * half + z * half, 0f, z * half - x * half); s.quad(a, b, p(b.x, 2.6f, b.z), p(a.x, 2.6f, a.z)) }
        repeat(6) { s.box(r(-1.8f, 1.8f), 0f, r(-1.8f, 1.8f).let { z -> if (abs(z) < 0.5f) z + 1f else z }, r(0.1f, 0.6f), r(0.3f, 1.4f), r(0.1f, 0.5f)) }; return s.result() }

    /** One change of mountain; seconds from the last one's landing to the mountain, or null when there is no other place. */
    private fun change(w: World, who: Who, name: String, reached: Boolean = true): Float? {
        w.summit(); val from = w.stand!!; if (reached) { w.scope.launch { w.passage.reached() }; repeat(220) { w.frame() } }
        w.next(); assertTrue("$name: an answer", w.until(4f) { w.begun != null }); if (w.begun == false) { assertFalse(w.passage.on); return null }
        val p = Player(w, who); assertTrue("$name: ${w.passage.crossing?.phase} by ${w.passage.crossing?.by}, look ${Tour.angle(w.eye, p.look, w.passage.goal)}", w.until(40f, p::act) { w.rose >= 0f }); val s = w.stand!!
        assertEquals("$name: made for the place it stands on", w.made!!.foot, s.foot); assertTrue("$name: another place", hypot(s.foot.x - from.foot.x, s.foot.z - from.foot.z) > Across.SHORTEST - 0.15f)
        assertTrue("$name: not under their feet", w.rose >= w.acrossAt); assertEquals("$name: they leave once", 1, w.left); w.left = 0
        assertTrue("$name: over", w.until(3f) { !w.passage.on }); assertNull("$name: the words go", w.line)
        return w.rose - w.acrossAt
    }
    private fun rooms(who: Who, eye: P3, sits: Boolean) { var none = 0; val whole = ArrayList<Float>(); val gaps = ArrayList<Float>()
        for (i in 0 until ROOMS) { val w = World(furnished(i), eye, sits); val g = change(w, who, "room $i"); if (g == null) none++ else { gaps += g; whole += w.rose - w.asked } }
        println("$who${if (sits) " from the chair" else ""}: ${gaps.size} crossings, $none rooms without a second place; the mountain %.1f s after the last landing in the middle, %.1f s at the latest; from Next to the mountain %.1f s in the middle, %.1f s at the longest".format(gaps.sorted()[gaps.size / 2], gaps.max(), whole.sorted()[whole.size / 2], whole.max())); assertTrue("${gaps.max()} s", gaps.max() <= 3f); assertTrue("${whole.max()} s in all", whole.max() <= 15f) }

    @Test fun byHand_inEveryRoom_theMountainComesWithinThreeSeconds() = rooms(Who.Hand, P3(0f, 1.65f, 0f), false)
    @Test fun byTheSystemsPinch_inEveryRoom_theMountainComesWithinThreeSeconds() = rooms(Who.Look, P3(0f, 1.65f, 0f), false)
    @Test fun fromTheChair_byTheSystemsPinch() = rooms(Who.Look, P3(0f, 1.15f, 0f), true)
    @Test fun fromTheChair_byHand() = rooms(Who.Hand, P3(0f, 1.15f, 0f), true)
    @Test fun theWholeJourney_isMadeInTheMadeUpRoom() { for (who in Who.values()) { val w = World(Rooms.virtual(), P3(0f, 1.65f, 0f), false); val gaps = (2..8).map { change(w, who, "$who to $it") }; println("$who, expeditions 2 to 8: seconds from landing to mountain ${gaps.map { g -> g?.let { "%.1f".format(it) } }}"); assertTrue(gaps.all { it != null && it <= 3f }) } }

    @Test fun nextPressedBeforeThePlaceIsChosen_crossesAllTheSame() { val g = change(World(Rooms.virtual(), P3(0f, 1.65f, 0f), false), Who.Hand, "at once", reached = false); assertTrue("$g", g != null && g <= 3f) }
    @Test fun nextPressedWhileThePlaceIsBeingChosen_makesOneMountain() { val w = World(Rooms.virtual(), P3(0f, 1.65f, 0f), false); w.summit(); w.scope.launch { w.passage.reached() }; w.next(); assertTrue(w.until(4f) { w.begun != null }); assertEquals(true, w.begun); assertEquals(listOf(2), w.aheads) }
    /** full-24 on the emulator, 2026-12-25: the thread was busy, the time ran out, and that was taken for "there is no other place". */
    @Test fun search_notFinishedInTime_isNotNowhere() {
        val w = World(Rooms.virtual(), P3(0f, 1.65f, 0f), false, busy = 2500L); w.summit(); w.next(); val t = System.nanoTime(); while (w.begun == null && System.nanoTime() - t < 9_000_000_000L) { w.frame(); Thread.sleep(5) }
        assertEquals("the crossing begins all the same", true, w.begun); assertTrue(w.passage.on)
    }
    /** Begun at the last rope: at the summit the answer is there, and Next does not ask from the beginning. */
    @Test fun search_begunAtTheLastRope_isJoinedAndNotBegunAgain() {
        val w = World(Rooms.virtual(), P3(0f, 1.65f, 0f), false, busy = 1200L); val l = w.of(w.now).placed(w.stand!!.foot, w.stand!!.yaw); fun hunt() = Passage::class.java.getDeclaredField("hunt").let { it.isAccessible = true; it.get(w.passage) as Hunt? }
        w.passage.soon(l.ledge(l.legs.last().goal).at); assertTrue(w.passage.near); repeat(30) { w.frame(); Thread.sleep(5) }; val first = hunt()!!
        w.summit(); w.next(); repeat(5) { w.frame(); Thread.sleep(5) }; assertTrue("the same search", hunt() === first); assertFalse(first.stopped)
        val t = System.nanoTime(); while (w.begun == null && System.nanoTime() - t < 5_000_000_000L) { w.frame(); Thread.sleep(5) }; assertEquals(true, w.begun); assertTrue(first.over)
    }
    /** At the summit a room that is still being read, or a busy thread, costs nothing: what was found before is taken. */
    @Test fun search_foundBefore_isTakenWhenTheThreadIsBusy() {
        val w = World(Rooms.virtual(), P3(0f, 1.65f, 0f), false, busy = 1L); val l = w.of(w.now).placed(w.stand!!.foot, w.stand!!.yaw); w.passage.soon(l.ledge(l.legs.last().goal).at); repeat(120) { w.frame(); Thread.sleep(5) }
        w.occupy(4000L); w.summit(); w.next(); val t = System.nanoTime(); while (w.begun == null && System.nanoTime() - t < 3_000_000_000L) { w.frame(); Thread.sleep(5) }
        assertEquals(true, w.begun); val s = (System.nanoTime() - t) / 1e9; assertTrue("$s s", s < 1.0)
    }
    @Test fun search_nobodyWaitsAnyMore_isStopped() {
        val w = World(Rooms.virtual(), P3(0f, 1.65f, 0f), false, busy = 600L); w.summit(); w.next(); repeat(20) { w.frame() }; w.passage.end(); val h = Passage::class.java.getDeclaredField("hunt").let { it.isAccessible = true; it.get(w.passage) as Hunt }
        val t = System.nanoTime(); while (h.ended == 0L && System.nanoTime() - t < 5_000_000_000L) { w.frame(); Thread.sleep(5) }; assertTrue("stopped", h.stopped); assertFalse("not told as finished", h.over); assertTrue("thought for ${h.thought} ms", h.thought < 60.0); assertFalse(w.passage.on)
    }
    @Test fun aSlowMountain_isWaitedForByTheSix() { val w = World(Rooms.virtual(), P3(0f, 1.65f, 0f), false, slow = 7f); w.summit(); w.next(); w.until(4f) { w.begun != null }; val p = Player(w, Who.Look); assertTrue(w.until(20f, p::act) { w.acrossAt >= 0f }); repeat(200) { w.frame() }; assertTrue("they stand there", w.passage.on); assertTrue(w.rose < 0f); assertTrue(w.until(12f) { w.rose >= 0f }); assertTrue(w.rose >= w.ready) }
    @Test fun aLostFlag_isReplacedByAnother_andNoneLeftMeansThePresentPlace() {
        val w = World(Rooms.virtual(), P3(0f, 1.65f, 0f), false); w.summit(); val here = w.stand!!; w.next(); w.until(4f) { w.begun != null }; val first = w.passage.crossing!!.way.flag; w.all.all.remove(first); w.version++; repeat(40) { w.frame() }
        assertTrue(w.passage.on); assertTrue(w.passage.crossing!!.way.flag !== first)
        // Bare floor is still there: that is the last resort. Then nothing is known any more.
        w.all.all.clear(); w.version++; repeat(40) { w.frame() }; assertEquals(Ways.BARE, w.passage.crossing!!.way.flag.number); w.version++; repeat(40) { w.frame() }; assertTrue("no new scan takes the floor away", w.passage.on)
        w.passage.crossing!!.replace(Ways.pick(w.room, listOf(first), here.foot + P3(0f, 0.5f, 0f), here.foot, null, w.eye, P3(0f, -0.3f, -1f), false)!!); w.room = Furniture(FloatArray(0), emptyList(), w.eye); w.version++; assertTrue(w.until(3f) { w.sunkAt >= 0f }); assertFalse(w.passage.on); assertEquals(here, w.stand); assertTrue(w.until(6f) { w.rose >= 0f }); assertEquals(here.foot.x, w.made!!.foot.x, 1e-4f) }
    @Test fun theMenuMovesTheMountainMeanwhile_nothingSinksLater() { val w = World(Rooms.virtual(), P3(0f, 1.65f, 0f), false); w.summit(); w.next(); w.until(4f) { w.begun != null }; val p = Player(w, Who.Look); assertTrue(w.until(9f, p::act) { w.passage.crossing!!.phase == Crossing.Phase.Slides }); w.climbing = false; w.passage.end(); repeat(700) { w.frame() }; assertEquals(-1f, w.sunkAt, 0f); assertFalse(w.passage.on) }
    @Test fun freeClimb_goesOnFromPlaceToPlace() {
        for (who in Who.values()) { val w = World(Rooms.virtual(), P3(0f, 1.65f, 0f), false, start = 0, free = true)
            for (k in 1..4) { val g = change(w, who, "free climb, mountain ${k + 1}"); assertTrue("$g", g != null && g <= 3f); assertEquals("0/$k", w.climbed); assertEquals("a mountain begun and thrown away", 0, w.lost) } }
    }
    @Test fun freeClimb_nextPressedAtOnce_keepsTheMountainBeingMade() {
        val w = World(Rooms.virtual(), P3(0f, 1.65f, 0f), false, start = 0, free = true, slow = 4f); w.summit(); w.next(); assertTrue(w.until(4f) { w.begun != null }); val p = Player(w, Who.Look); assertTrue(w.until(20f, p::act) { w.made != null })
        // The cheer's own preparation comes late: it must not begin the same or another mountain.
        w.scope.launch { w.passage.reached() }; assertTrue(w.until(30f, p::act) { w.rose >= 0f }); assertEquals("0/1", w.climbed); assertEquals(0, w.lost); assertEquals(1, w.aheads.size)
    }
    @Test fun climbAgain_onTheCard_theSameMountainOnTheSamePlace_andNoRope() {
        for (free in listOf(false, true)) for (wait in listOf(0, 3, 220)) { val w = World(Rooms.virtual(), P3(0f, 1.65f, 0f), false, start = if (free) 0 else 1, free = free); w.summit(); val here = w.stand!!; val name = w.climbed
            w.scope.launch { w.passage.reached() }; repeat(wait) { w.frame() }; w.again(); assertTrue(w.until(6f) { w.rose >= 0f }); repeat(300) { w.frame() }
            assertEquals(here, w.stand); assertEquals("free $free after $wait frames", name, w.climbed); assertFalse(w.passage.on); assertNull(w.passage.crossing); assertEquals(0, w.lost)
            // And from its summit the way goes on as ever.
            val g = change(w, Who.Look, "after climbing again"); assertTrue("$g", g != null && g <= 3f) }
    }
    @Test fun journal_whileTheRopeWaits_breaksItOff_andTheChosenMountainStandsWhereTheTentIs() {
        for (phase in listOf(Crossing.Phase.Waits, Crossing.Phase.Held, Crossing.Phase.Slides)) { val w = World(Rooms.virtual(), P3(0f, 1.65f, 0f), false); w.summit(); val here = w.stand!!; w.next(); assertTrue(w.until(4f) { w.begun != null }); val p = Player(w, Who.Look); assertTrue(w.until(9f, p::act) { w.passage.crossing!!.phase == phase })
            w.journal(5); repeat(500) { w.frame() }; assertFalse(w.passage.on); assertEquals("$phase: nothing sinks later", -1f, w.sunkAt, 0f); w.camp(here); assertTrue(w.until(6f) { w.rose >= 0f }); assertEquals("5", w.climbed); assertEquals(here.foot.x, w.made!!.foot.x, 1e-4f)
            val g = change(w, Who.Hand, "from 5 after the journal"); assertTrue("$g", g != null && g <= 3f) }
    }
    @Test fun flagOutOfView_callsEveryThreeSecondsUntilItIsSeen() {
        val w = World(Rooms.virtual(), P3(0f, 1.65f, 0f), false); w.summit(); w.next(); assertTrue(w.until(4f) { w.begun != null }); val c = w.passage.crossing!!; val at = P3(c.way.land.x, c.way.end.y, c.way.land.z); val away = (w.eye - at).unit(); w.ctx.look = Vector3(away.x, 0f, away.z)
        assertEquals("the six turn to it at once", 1, w.left); repeat(72 * 5) { w.frame() }; assertEquals("at 0.3 and 3.3 s", 2, w.calls); assertTrue(w.passage.trail.n > 0)
        val to = (at - w.eye).unit(); w.ctx.look = Vector3(to.x, to.y, to.z); repeat(72 * 2) { w.frame() }; assertTrue(w.passage.trail.found); assertEquals(0, w.passage.trail.n); val heard = w.calls; repeat(72 * 4) { w.frame() }; assertEquals("no more calls", heard, w.calls)
    }
    @Test fun withNocross_theMountainsChangeAsBefore() { val w = World(Rooms.virtual(), P3(0f, 1.65f, 0f), false, never = true); w.summit(); w.next(); assertTrue(w.until(1f) { w.begun != null }); assertEquals(false, w.begun) }
    @Test fun whoDoesNothing_isToldAndThenCarriedOn() { val w = World(Rooms.virtual(), P3(0f, 1.65f, 0f), false); w.summit(); w.next(); w.until(4f) { w.begun != null }; w.ctx.look = Vector3(0f, 0.7f, 0.7f); val t = w.clock; assertTrue(w.until(11f) { w.line != null }); assertEquals(com.jamesashley.expedition.ui.Say.CARRY, w.line); assertEquals(7f, w.clock - t, 0.3f); assertTrue(w.until(13f) { w.sunkAt >= 0f }); println("nothing done: line after 7 s, all across after %.1f s; heard: ${w.heard}".format(w.sunkAt - t)); assertTrue(w.until(6f) { w.rose >= 0f }) }

    private companion object {
        const val DT = 1 / 72f; val ROOMS = (System.getenv("ROOMS") ?: "200").toInt()
        /** Seconds the headset took for all of a mountain, its rock being there: 1.67, 1.66 and 1.50 on 2026-12-24, the wait for the rock in them. */ const val MADE = 1.7f
        val rocks = HashMap<Level, Massif>(); fun rock(l: Level) = rocks.getOrPut(l) { Massif(l) }; val frees = HashMap<Int, Level>()
    }
}
