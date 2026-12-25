package com.jamesashley.expedition.play

import android.util.Log
import com.jamesashley.expedition.audio.Wayfare
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.platform.Rigid
import com.jamesashley.expedition.kit.platform.RoomData
import com.jamesashley.expedition.kit.platform.Walls
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.ui.Say
import com.jamesashley.expedition.view.Contours
import com.jamesashley.expedition.view.TourView
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.sense.base.SemanticLabelType
import com.pico.spatial.sense.plane.PlaneAnchor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

/** The headset's planes as [Furniture] wants them. */
internal object Sheets {
    /**
     * Every level plane with a name that may carry something, in [frame]'s space. Flat is what its corners say, not its orientation: the headset calls a
     * sofa's top ARBITRARY now and then, and the emulator calls every table top HORIZONTAL_DOWNWARD. Any thread.
     */
    fun of(planes: List<PlaneAnchor>, frame: Rigid): List<Sheet> = planes.mapNotNull { a -> runCatching {
        val label = name(a.semantics) ?: return@runCatching null
        val t = a.transform; val o = t.position; val n = a.vertices.size; if (n < 3) return@runCatching null; val p = FloatArray(n * 3); var k = 0
        for (v in a.vertices) { val r = t.quaternion.rotateVector(v); frame.at(o.x + r.x, o.y + r.y, o.z + r.z, p, k); k += 3 }
        var y = 0f; var low = 99f; var high = -99f; for (i in 0 until n) { val h = p[i * 3 + 1]; y += h; low = min(low, h); high = maxOf(high, h) }
        if (high - low > FLAT) null else Walls.outline(p)?.let { Sheet(y / n, it, label) }
    }.onFailure { Log.w(Kit.TAG, "furniture: a plane unreadable: $it") }.getOrNull() }

    private fun name(s: SemanticLabelType): Label? = when (s) {
        SemanticLabelType.TABLE -> Label.Table; SemanticLabelType.SOFA -> Label.Sofa; SemanticLabelType.BED -> Label.Bed; SemanticLabelType.CABINET -> Label.Cabinet; SemanticLabelType.CHAIR -> Label.Chair
        SemanticLabelType.REFRIGERATOR, SemanticLabelType.WASHING_MACHINE -> Label.Appliance; SemanticLabelType.FLOOR -> Label.Floor; SemanticLabelType.UNKNOWN -> Label.Other; else -> null }
    /** Its corners lie within so much of one height. */
    private const val FLAT = 0.10f
}

/**
 * The places of the real room for as long as the game runs: a new [Furniture] whenever the headset knows the room better, on a thread of its own, and the
 * flags that come of it. [data]: the room now (`RoomSurfaces.data`), null while nothing is known. Main thread. Example: `val places = Places(ctx) { surfaces.data };
 * each frame: places.poll(dt)`.
 */
class Places(private val ctx: SceneContext, private val data: () -> RoomData?) {
    val flags = Flags()
    /** Sits, and has never got up. */
    val chair = Chair()
    /** The latest room; ask it on [worker] only. */
    val room get() = flags.room
    /** Goes up when a flag has come or gone. */
    var version = 0; private set
    private var of: RoomData? = null; private var told = -1; private var ate = P3.ZERO; private var wait = 0f; private var busy = false; private var said = ""

    /** Once a frame while the game is not held. */
    fun poll(dt: Float) {
        val e = P3(ctx.eye.x, ctx.eye.y, ctx.eye.z); room?.let { chair.step(dt, e, e.y - it.floor) }
        wait -= dt; val d = data() ?: return; if (busy || wait > 0f) return
        // A better room, other planes, or a player who has gone elsewhere: what is in reach is another question there.
        val n = ctx.walls.changes; if (d === of && n == told && hypot(e.x - ate.x, e.z - ate.z) < MOVED && abs(e.y - ate.y) < MOVED) return
        val first = room == null; of = d; told = n; ate = e; wait = AGAIN; busy = true
        val planes = ctx.walls.planes(); val frame = Rigid.of(ctx.root)
        worker.execute {
            val t0 = System.nanoTime(); val f = runCatching { Furniture(d.tris, Sheets.of(planes, frame), e).also { it.offers } }.onFailure { Log.w(Kit.TAG, "furniture: not read ($it)") }.getOrNull(); val ms = (System.nanoTime() - t0) / 1e6
            ctx.scope.launch { busy = false; if (f == null) return@launch; if (flags.take(f)) version++; log(f, e, d, ms, first) }
        }
    }
    /** One line for the headset's log: each piece's size, height, label and distance; again only when it says something new. */
    private fun log(f: Furniture, e: P3, d: RoomData, ms: Double, first: Boolean) {
        val key = f.offers.joinToString { "${it.label} %.1f %.1f".format(it.over, it.wide) }; if (key == said && !first) return; said = key
        Log.i(Kit.TAG, "furniture: ${f.pieces.size} pieces carry a mountain, ${f.refused} tops do not, ${flags.all.size} flags; ${if (f.sits) "seated" else "standing"}, eye %.2f over the floor; ${d.source}, %.0f ms: ".format(e.y - f.floor, ms) + f.offers.joinToString("; ") { it.said(e) })
    }

    companion object {
        /** The thread that alone asks a [Furniture] anything after it is made. */
        internal val worker = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "furniture").apply { isDaemon = true; priority = Thread.MIN_PRIORITY } }
        private const val AGAIN = 1.5f; private const val MOVED = 0.35f
    }
}

/**
 * The guided look round the room as a chapter plays it: [Tour] with its lines, flags, words and sounds. [say]: `the.say` of the cards' patch; [sound]:
 * `the.sounds::across`; [cheer]: a flag went up at that place, the six turn there and cheer. Example, in a chapter:
 * `look.build(); each frame: if (!look.done) look.update(dt)`; then [close], or go on drawing with [after].
 */
internal class LookRound(private val ctx: SceneContext, root: Entity, private val places: Places, private val data: () -> RoomData?,
                         private val say: (String?, (() -> Unit)?) -> Unit, private val sound: (Float, Wayfare, Boolean) -> Unit, private val cheer: (P3) -> Unit = {}) {
    val tour = Tour(); private val view = TourView(ctx, root); private var start = false; private var fresh = true; private var asked = false; private var newest: P3? = null; private var said = 0f; private var ended = false
    /** The tour is over: the game goes on, while the lines still draw in ([after]). */
    val done get() = tour.done
    private val way = object : Wayfare {
        override val lines get() = if (tour.done || !asked) 0f else if (tour.time < 4f) 0.8f else 0.4f
        override val linesAt: P3? get() = P3(ctx.eye.x + ctx.look.x * 1.5f, room()?.floor ?: 0f, ctx.eye.z + ctx.look.z * 1.5f)
        override val places get() = tour.found
        override val placeAt get() = newest
        override val looked get() = tour.done
    }
    private fun room() = places.room

    /** Makes the meshes, one a frame. */
    suspend fun build() = view.build { delay(12) }

    /** Once a frame while the game is not held, after [Places.poll]. */
    fun update(dt: Float) {
        val eye = P3(ctx.eye.x, ctx.eye.y, ctx.eye.z); val look = P3(ctx.look.x, ctx.look.y, ctx.look.z); val f = room(); val d = data()
        if (!asked && f != null && d != null) { asked = true; Places.worker.execute { val c = runCatching { Contours(d.tris, f.floor, eye) }.getOrNull(); if (c != null) ctx.scope.launch { view.show(c) } } }
        // The debug build's player looks about by itself, once, to both sides.
        if (ctx.autoplay) ctx.fakeLook = com.pico.spatial.core.math.Vector3(-kotlin.math.sin(1.1f * kotlin.math.sin(tour.time * 0.7f)), -0.35f, -kotlin.math.cos(1.1f * kotlin.math.sin(tour.time * 0.7f)))
        tour.step(dt, eye, look, places.flags, start); tour.risen?.let { newest = it.at; cheer(it.at); Log.i(Kit.TAG, "tour: flag ${tour.found} at %.1f s on ".format(tour.time) + it.piece.said(eye)) }
        if (!tour.done) say(if (tour.found == 0) Say.LOOK else Say.places(tour.found)) { start = true }
        draw(dt, look, !tour.done); sound(dt, way, fresh); fresh = false
        said += dt; if (said >= 1f) { said = 0f; Log.i(Kit.TAG, "pose: tour %.0f s, looked round %.0f deg, ${tour.found} of ${places.flags.all.size} flags seen, ${view.sent / 1024} KB".format(tour.time, tour.swept)) }
        if (tour.done && !ended) { ended = true; if (ctx.autoplay) ctx.fakeLook = null; say(null, null); Log.i(Kit.TAG, "tour: done after %.1f s by ${tour.end}, ${tour.found} seen, ${places.flags.all.size} places".format(tour.time)) }
    }
    /** After the tour, once a frame until the chapter ends: the lines draw in; the flags stay and show where the six can be set down. */
    fun after(dt: Float, flags: Boolean = true) { draw(dt, P3(ctx.look.x, ctx.look.y, ctx.look.z), false, flags); sound(dt, way, false) }
    private fun draw(dt: Float, look: P3, on: Boolean, keep: Boolean = true) { val all = places.flags.all; for (i in all.indices) { val g = all[i]; view.flag(i, g.at.x, g.at.y, g.at.z, if (g.up) g.age else -1f, 0.3f); if (!on) grow(g, dt) }; view.draw(dt, look, on, keep) }
    /** Flags found after the tour go up without it. */
    private fun grow(g: Flag, dt: Float) { g.up = true; g.age += dt }
    fun close() { say(null, null); view.close() }
}
