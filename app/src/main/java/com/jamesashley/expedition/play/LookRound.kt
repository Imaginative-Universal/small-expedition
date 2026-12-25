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

    /** The same planes but for a trifle. */
    fun same(a: List<Sheet>, b: List<Sheet>): Boolean {
        if (a.size != b.size) return false
        fun mid(s: Sheet, o: Int): Float { var m = 0f; for (i in 0 until s.rim.size / 2) m += s.rim[i * 2 + o]; return m / (s.rim.size / 2) }
        fun wide(s: Sheet, o: Int): Float { var lo = 99f; var hi = -99f; for (i in 0 until s.rim.size / 2) { lo = min(lo, s.rim[i * 2 + o]); hi = maxOf(hi, s.rim[i * 2 + o]) }; return hi - lo }
        return a.all { p -> b.any { q -> p.label == q.label && abs(p.y - q.y) < TRIFLE && (0..1).all { o -> abs(mid(p, o) - mid(q, o)) < 2 * TRIFLE && abs(wide(p, o) - wide(q, o)) < 4 * TRIFLE } } }
    }
    private const val TRIFLE = 0.04f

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

    /** "Look around again": every flag is to be found once more. */
    fun again() { flags.forget(); version++ }
    /**
     * Once a frame while the game is not held. [rests]: a mountain is being climbed, and nobody asks for another place yet: then only a player who has walked off
     * or a room that has really changed is worth the time (ten seconds of a thread on the emulator). What was read last stays in [room] meanwhile.
     */
    fun poll(dt: Float, rests: Boolean = false) {
        val e = P3(ctx.eye.x, ctx.eye.y, ctx.eye.z); room?.let { chair.step(dt, e, e.y - it.floor) }
        wait -= dt; val d = data() ?: return; if (busy || wait > 0f) return
        val n = ctx.walls.changes; val was = of; val far = hypot(e.x - ate.x, e.z - ate.z); val first = room == null
        val moved = far >= (if (rests) WALKED else MOVED) || !rests && abs(e.y - ate.y) >= MOVED
        val mesh = if (was == null) true else if (rests) abs(d.triangleCount - was.triangleCount) > was.triangleCount * OTHER else d !== was
        val told = n != told; if (!moved && !mesh && (rests || !told)) return
        busy = true; wait = AGAIN; val planes = ctx.walls.planes(); val frame = Rigid.of(ctx.root)
        worker.execute {
            // The headset tells of its planes again and again without a change in them.
            val now = Sheets.of(planes, frame); val again = !moved && !mesh && Sheets.same(now, sheets)
            val t0 = System.nanoTime(); val f = if (again) null else runCatching { Furniture(d.tris, now, e).also { it.offers } }.onFailure { Log.w(Kit.TAG, "furniture: not read ($it)") }.getOrNull(); val ms = (System.nanoTime() - t0) / 1e6
            ctx.scope.launch {
                busy = false; this@Places.told = n; if (f == null) return@launch
                of = d; ate = e; sheets = now; wait = maxOf(AGAIN, 2f * ms.toFloat() / 1000f); scans++; spent += ms
                Log.i(Kit.TAG, "furniture: read for the ${scans}. time, %.0f ms, %.1f s in all: ${listOfNotNull("the player is %.1f m further".format(far).takeIf { moved }, "another mesh".takeIf { mesh }, "other planes".takeIf { !moved && !mesh }).joinToString(", ")}".format(ms, spent / 1000))
                if (flags.take(f)) version++; log(f, e, d, ms, first)
            }
        }
    }
    private var sheets: List<Sheet> = emptyList(); private var scans = 0; private var spent = 0.0
    /** One line for the headset's log: each piece's size, height, label and distance; again only when it says something new. */
    private fun log(f: Furniture, e: P3, d: RoomData, ms: Double, first: Boolean) {
        val key = f.offers.joinToString { "${it.label} %.1f %.1f".format(it.over, it.wide) }; if (key == said && !first) return; said = key
        Log.i(Kit.TAG, "furniture: ${f.pieces.size} pieces carry a mountain, ${f.refused} tops do not, ${flags.all.size} flags; ${if (f.sits) "seated" else "standing"}, eye %.2f over the floor; ${d.source}, %.0f ms: ".format(e.y - f.floor, ms) + f.offers.joinToString("; ") { it.said(e) })
    }

    companion object {
        /** The thread that alone asks a [Furniture] anything after it is made. */
        internal val worker = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "furniture").apply { isDaemon = true; priority = Thread.MIN_PRIORITY } }
        private const val AGAIN = 1.5f; private const val MOVED = 0.35f
        /** While a mountain is climbed: so far has somebody walked off, metres; and by such a part of its triangles the room is another one. */
        private const val WALKED = 1f; private const val OTHER = 0.05f
    }
}

/**
 * The guided look round the room as a chapter plays it: [Tour] with its lines, flags, words, sounds and the six. [say]: `the.say`; [sound]: `the.sounds::across`;
 * [six]: draws the six on their raft (`CampView.scout`): seconds, the look, the flag that has just gone up, whether it is over, where they lead ([Lead]). It needs no waiting for: the words
 * and the six are there in the first frame, lines and flags come when the headset knows the room. Example, in a chapter:
 * `look.begin(); each frame: if (!look.done) look.update(dt, placer.held) else look.after(dt)`; at the end [close].
 */
internal class LookRound(private val ctx: SceneContext, root: Entity, private val places: Places, private val data: () -> RoomData?,
                         private val say: (String?, (() -> Unit)?) -> Unit, private val sound: (Float, Wayfare, Boolean) -> Unit, /** Where the six are, null before they are drawn; whether a hand comes for them. */ private val raft: () -> P3?, private val near: () -> Boolean, private val six: (Float, P3, P3?, Boolean, Lead) -> Unit) {
    private val lead = Lead(); private val tracks = Tracks(); private var led: Flag? = null; private var fake = Float.NaN
    val tour = Tour(); private val view = TourView(ctx, root); private var start = false; private var fresh = true; private var asked = false; private var newest: P3? = null; private var said = 0f; private var ended = -1f; private var t = 0f
    /** Over, and the six have cheered: the tent's turn. While the lines still draw in, call [after]. */
    val done get() = tour.done && (tour.end == Tour.End.Taken || ended >= Across.TOUR_CHEER)
    private val way = object : Wayfare {
        override val lines get() = if (tour.done || !asked) 0f else if (tour.time < 4f) 0.8f else 0.4f
        override val linesAt: P3? get() = ahead
        override val places get() = tour.found
        override val placeAt get() = newest
        override val looked get() = tour.done
        override val beckons get() = lead.calls
        override val beckonAt get() = raft()
        override val prints get() = tracks.made
        override val printAt get() = tracks.newest
    }
    private var ahead: P3? = null; private var heard = 0f

    /** Begins; the meshes are made one a frame while it already runs. */
    fun begin() {
        Log.i(Kit.TAG, "tour: begins, the room ${if (places.room == null) "not known yet" else "known, ${places.flags.all.size} places"}, ${if (places.chair.never) "never up from the chair so far" else "has stood up"}")
        ctx.scope.launch { view.build { delay(12) } }
    }

    /** Once a frame while the game is not held, after [Places.poll]. [taken]: a hand or a pinch has the six. */
    fun update(dt: Float, taken: Boolean) {
        val eye = P3(ctx.eye.x, ctx.eye.y, ctx.eye.z); val f = places.room; val d = data(); t += dt
        val at = raft(); val turn = if (at == null) Lead.bearing(P3.ZERO, P3(ctx.look.x, 0f, ctx.look.z)) else Lead.bearing(eye, at)
        // The debug build's player turns to the six when they are off to one side.
        if (ctx.autoplay) { if (fake.isNaN()) fake = Lead.bearing(P3.ZERO, P3(ctx.look.x, 0f, ctx.look.z)); val d = Lead.turn(turn - fake); if (kotlin.math.abs(d) > 0.12f) fake += d.coerceIn(-1.4f * dt, 1.4f * dt); val a = fake; ctx.fakeLook = com.pico.spatial.core.math.Vector3(-kotlin.math.sin(a), -0.35f, -kotlin.math.cos(a)) }
        val look = P3(ctx.look.x, ctx.look.y, ctx.look.z)
        if (!asked && f != null && d != null) { asked = true; Places.worker.execute { val c = runCatching { Contours(d.tris, f.floor, eye) }.onFailure { Log.w(Kit.TAG, "tour: no lines ($it)") }.getOrNull(); if (c != null) ctx.scope.launch { view.show(c); Log.i(Kit.TAG, "tour: lines of floor, furniture and walls: ${c.pieces.toList()} pieces, ${c.dropped.toList()} left out") } } }
        heard -= dt; if (heard <= 0f) { heard = 0.1f; ahead = P3(eye.x + look.x * 1.5f, f?.floor ?: (eye.y - 1.2f), eye.z + look.z * 1.5f) }
        if (taken) tour.take(places.flags)
        tour.step(dt, eye, look, places.flags, start, lead.shown)
        val was = lead.calls; lead.step(dt, eye, look, turn, places.flags, near(), tour.done); val g = lead.goal
        if (g != null && g !== led && at != null) { led = g; tracks.begin(eye, at, g.at) }; tracks.step(dt, g != null && g === led); if (g == null) led = null
        if (lead.calls > was) Log.i(Kit.TAG, "tour: the six lead %.0f deg to the ${if ((lead.to ?: turn) > turn) "left" else "right"}, to ${g?.piece?.said(eye) ?: "that side"}".format(Math.toDegrees(kotlin.math.abs(Lead.turn((lead.to ?: turn) - turn)).toDouble())))
        tour.risen?.let { newest = it.at; Log.i(Kit.TAG, "tour: flag ${tour.found} at %.1f s on ".format(tour.time) + it.piece.said(eye)) }
        if (!tour.done) say(if (tour.found == 0) Say.LOOK else Say.places(tour.found)) { start = true }
        else if (ended < 0f) { ended = 0f; if (ctx.autoplay) ctx.fakeLook = null; say(null, null); Log.i(Kit.TAG, "tour: over after %.1f s by ${tour.end}, looked round %.0f deg, ${tour.found} flags seen, ${places.flags.all.size} places".format(tour.time, tour.swept)) }
        else ended = if (taken) Across.TOUR_CHEER else ended + dt // a hand held out while they cheer has them at once
        six(dt, look, tour.risen?.at, tour.done, lead); draw(dt, look, !tour.done); sound(dt, way, fresh); fresh = false
        said += dt; if (said >= 1f && !tour.done) { said = 0f; Log.i(Kit.TAG, "pose: tour %.0f s, looked round %.0f deg, ${tour.found} of ${places.flags.all.size} flags seen, ${view.sent / 1024} KB".format(tour.time, tour.swept)) }
    }
    /** After it, once a frame until the chapter ends: the lines draw in; the flags stay and show where the six can be set down. */
    fun after(dt: Float) { tracks.step(dt, false); draw(dt, P3(ctx.look.x, ctx.look.y, ctx.look.z), false); sound(dt, way, false) }
    private fun draw(dt: Float, look: P3, on: Boolean) {
        val all = places.flags.all
        // Those found after it go up without it.
        for (i in all.indices) { val g = all[i]; if (!on) { g.up = true; g.age += dt }; view.flag(i, g.at.x, g.at.y, g.at.z, if (g.up) g.age else -1f, 0.3f) }
        view.draw(dt, look, on, true); view.prints(tracks.at, tracks.big, tracks.n, tracks.fade)
    }
    fun close() { say(null, null); view.close() }
}
