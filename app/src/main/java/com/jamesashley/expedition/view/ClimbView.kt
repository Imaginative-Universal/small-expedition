package com.jamesashley.expedition.view

import android.util.Log
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.scene.BakeMesh
import com.jamesashley.expedition.kit.scene.PARKED
import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.kit.scene.Solids
import com.jamesashley.expedition.kit.scene.flat
import com.jamesashley.expedition.kit.scene.move
import com.jamesashley.expedition.kit.scene.place
import com.jamesashley.expedition.kit.scene.smooth
import com.jamesashley.expedition.kit.scene.yawQuat
import com.jamesashley.expedition.sim.Anchor
import com.jamesashley.expedition.sim.AnchorKind
import com.jamesashley.expedition.sim.Event
import com.jamesashley.expedition.sim.Phase
import com.jamesashley.expedition.sim.Run
import com.jamesashley.expedition.sim.Target
import com.jamesashley.expedition.sim.Tie
import com.jamesashley.expedition.sim.Tuning
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** Bakes what [draw] draws, in millimetres, into one static mesh. */
internal fun bake(name: String, draw: (Pen) -> Unit): MeshResource {
    val m = BakeMesh(); m.clear()
    val pen = Pen(m::quadC); pen.scale(0.001f)
    draw(pen)
    return checkNotNull(m.build(name)) { "nothing baked for $name" }
}

/** The meshes and materials a view has made. The SDK keeps them until they are closed, so a view closes them when it goes (TD-002). */
internal class Meshes {
    private val all = ArrayList<MeshResource>()
    private val mats = ArrayList<UnlitMaterial>()
    /** Closed: nothing may be drawn or sent any more. */
    var gone = false
        private set

    /** A view that has gone while it was still being built stops here, and leaves nothing behind. */
    fun keep(m: MeshResource): MeshResource {
        if (gone) { runCatching { m.close() }; throw kotlinx.coroutines.CancellationException("the view has gone") }
        all.add(m); return m
    }
    fun keep(m: UnlitMaterial): UnlitMaterial { mats.add(m); return m }
    /** Destroys [root] and all that hangs on it, then closes the meshes and materials. A second call does nothing. */
    fun close(root: Entity) {
        if (gone) return
        gone = true
        runCatching { root.removeFromParent(); root.destroy(true) }.onFailure { Log.w(Kit.TAG, "view: entities not destroyed ($it)") }
        val bad = all.count { m -> runCatching { m.close() }.isFailure } + mats.count { m -> runCatching { m.close() }.isFailure }
        Log.i(Kit.TAG, "view: ${all.size} meshes closed, ${mats.size} materials" + if (bad > 0) ", $bad failed" else "")
        all.clear(); mats.clear()
    }
}

/** An entity that is only ever placed, turned and scaled; at size 0 it is parked, never scaled to nothing. */
internal class Prop(mesh: MeshResource, mat: UnlitMaterial, root: Entity) {
    private val e: Entity = ModelEntity(mesh, mat).place(PARKED).also { root.addChild(it) }
    private var x = 0f; private var y = 0f; private var z = 0f; private var s = 0f
    private var h = 0f
    val out get() = s > 0f

    fun put(ax: Float, ay: Float, az: Float, size: Float, turn: Quat? = null) {
        val k = if (size < 0.01f) 0f else size
        if (k == 0f) { if (s != 0f) e.move(PARKED); s = 0f; return }
        if (turn == null && abs(k - s) < 0.002f && abs(ax - x) + abs(ay - y) + abs(az - z) < 0.0003f) return
        x = ax; y = ay; z = az; s = k; h = k
        e.move(Vector3(ax, ay, az), turn, k)
    }
    /** The same with a height of its own: [wide] across, [high] up. */
    fun grow(ax: Float, ay: Float, az: Float, wide: Float, high: Float, turn: Quat) {
        if (wide < 0.01f || high < 0.01f) { hide(); return }
        if (wide == s && high == h && ax == x && ay == y && az == z) return
        x = ax; y = ay; z = az; s = wide; h = high
        e.components[TransformComponent::class.java]?.apply { setPosition(Vector3(ax, ay, az)); quaternion = turn; setScaleVector(Vector3(wide, high, wide)) }
    }
    fun hide() = put(0f, 0f, 0f, 0f)
}

/**
 * Draws a run: figures, ropes, props, wind, the pulses. Reads sim/Api.kt only (ADR-0001) and writes nothing back.
 * [Live] draws all that moves into one mesh each frame; ropes that hang still are in a second, sent only when they change
 * and never in the same frame as the first, so no frame uploads more than [CAP] quads. Scenery is baked.
 */
class ClimbView(private val ctx: SceneContext, private val root: Entity) {
    private val knobs = Tuning()
    private val meshes = Meshes()
    private val mat = meshes.keep(flat())
    private val eye0 = ctx.eye; private val yaw0 = 0f // the climb's heading (Climb.build)
    private val live = Live(CAP, eye0, yaw0)
    private lateinit var moving: Solids
    private lateinit var still: Solids
    private var hands: Solids? = null
    private var made = 0

    /** A ledge in the room: grows when its anchor appears, shrinks when it goes. */
    private class Stand(val anchor: Anchor, val kind: Int, val ledge: Prop, val pole: Prop?, var size: Float) { var swell = 1f; var here = true }
    private val stands = ArrayList<Stand>()
    private val ledges = arrayOfNulls<MeshResource>(Props.KINDS)
    private val spare = Array(Props.KINDS) { ArrayList<Prop>() }
    private val poles = ArrayList<Prop>()
    private val previews = arrayOfNulls<Prop>(Props.PEG + 1)
    private var previewKind = -1; private var previewX = 0f; private var previewY = 0f; private var previewZ = 0f
    private val coils = ArrayList<Prop>()
    private var coilOn: Anchor? = null; private var coilSize = 0f; private var coilShown = -1; private var coilHop = 0f
    private lateinit var tent: Prop; private lateinit var lampOff: Prop; private lateinit var lampOn: Prop
    private val suns = ArrayList<Prop>(); private var sunSize = 0f
    private var clock = 0f

    private fun baked(name: String, draw: (Pen) -> Unit) = meshes.keep(bake(name, draw))
    private fun prop(mesh: MeshResource): Prop { made++; return Prop(mesh, mat, root) }

    /** Makes the meshes and entities under [root]. */
    suspend fun build(run: Run) {
        // Two metres and more round the eye whatever the heading, from the floor to a metre above.
        val high = (eye0.y + 1.2f) / 2
        val centre = Vector3(eye0.x, high - 0.1f, eye0.z); val half = Vector3(3.2f, high + 0.1f, 3.2f)
        moving = dyn("climb moving", CAP, centre, half); still = dyn("climb still", CAP, centre, half)
        if (ctx.autoplay) hands = dyn("climb hands", HAND_CAP, centre, half)
        delay(30)
        val camp = campKind(run)
        for (k in intArrayOf(Props.FLAT, Props.WALL, Props.FLOAT, Props.PEG, camp)) {
            val m = baked("ledge $k") { Props.ledge(it, k) }; ledges[k] = m
            repeat(when (k) { camp -> 1; Props.FLOAT, Props.PEG -> 4; else -> 2 }) { spare[k].add(prop(m)) }
            if (k <= Props.PEG) previews[k] = prop(m)
        }
        delay(30)
        tent = prop(baked("tent", Props::tent)); lampOff = prop(baked("lamp") { Props.lantern(it, false) }); lampOn = prop(baked("lamp lit") { Props.lantern(it, true) })
        val pole = baked("pole", Props::pole); repeat(3) { poles.add(prop(pole)) }
        for (p in arrayOf(Paint.YELLOW, Paint.ROPE, Paint.RED)) suns.add(prop(baked("sun") { Props.sun(it, p) }))
        for (n in 1..MAX_LOOPS) { if (n % 4 == 1) delay(30); coils.add(prop(baked("coil $n") { Props.coil(it, n) })) }
        val most = CAP * QUAD_BYTES / 1024
        Log.i(Kit.TAG, "view: $made mesh entities made, at most ${made - (coils.size - 1) - (suns.size - 1) - 1 - previews.size + 1} drawn at once; largest upload $most KB a frame" +
            if (hands != null) " (and ${HAND_CAP * QUAD_BYTES / 1024} KB for the autoplay's hands)" else "")
    }

    private fun dyn(name: String, cap: Int, centre: Vector3, half: Vector3): Solids {
        made++
        return Solids(cap, centre, half, name).also { meshes.keep(it.mesh); root.addChild(ModelEntity(it.mesh, mat).place(Vector3(0f, 0f, 0f))) }
    }

    private fun campKind(run: Run) = if (run.anchors.firstOrNull { it.kind == AnchorKind.Camp }?.real == true) Props.CAMP_FLAT else Props.CAMP_FLOAT
    private fun kindOf(a: Anchor) = when {
        a.kind == AnchorKind.Camp -> if (ledges[Props.CAMP_FLAT] != null) Props.CAMP_FLAT else Props.CAMP_FLOAT
        a.kind == AnchorKind.Peg -> Props.PEG
        !a.real -> Props.FLOAT
        live.onWall(false, true, a.normal) -> Props.WALL
        else -> Props.FLAT
    }

    /** Once a frame. [events] are this frame's, oldest first; [fade] 0..1 is the chapter coming in or going. */
    fun draw(run: Run, events: List<Event>, dt: Float, fade: Float) {
        if (meshes.gone) return // after Quit the kit still turns a few frames
        clock += dt
        val k = smooth(fade)
        ledges(run, dt, k); coil(run, dt, k); camp(run, dt, k)
        moving.begin()
        live.draw(moving.pen, run, events, dt, ctx.eye, k)
        send()
        hands?.let { h ->
            h.begin()
            if (ctx.faking) { h.pen.eye(ctx.eye); for (i in 0..1) if (ctx.fake[i] != null) Mitts.hand(h.pen, ctx.jointPos, i) }
            timed { h.send() }
        }
        tell(dt)
    }

    // ---- uploads

    /** Time spent inside the SDK's mesh uploads since [Climb][com.jamesashley.expedition.play.Climb] last set it to 0, ns: the rest of [draw] is our own writing. */
    var uploadNs = 0L
    private inline fun timed(send: () -> Boolean): Boolean { val t = System.nanoTime(); val ok = send(); uploadNs += System.nanoTime() - t; return ok }

    private var drawn = 0; private var toSend = 0; private var turn = false
    private var worst = 0; private var worstHands = 0; private var tellClock = 0f

    /**
     * A change to the still ropes must be sent four times (ADR-0003), and `end` may refuse: those uploads take turns with
     * the moving mesh, frame by frame, and the turn passes only when an upload was accepted.
     */
    private fun send() {
        if (live.changes != drawn) { drawn = live.changes; still.begin(); live.settled(still.pen); toSend = SENDS; turn = true }
        if (toSend > 0 && turn) {
            if (timed { still.send() }) { toSend--; turn = false; if (toSend == 0) live.shown() }
            worst = max(worst, still.sent)
        } else { if (timed { moving.send() }) turn = true; worst = max(worst, moving.sent) }
        worstHands = max(worstHands, hands?.sent ?: 0)
    }

    private fun tell(dt: Float) {
        tellClock += dt
        if (tellClock < 10f) return
        val lost = moving.lost + still.lost
        Log.i(Kit.TAG, "view: worst upload ${worst / 1024} KB a frame, now ${moving.count} moving and ${still.count} still quads, $lost lost; ${stands.size} ledges" +
            if (worstHands > 0) "; autoplay's hands ${worstHands / 1024} KB more" else "")
        tellClock = 0f; worst = 0; worstHands = 0
    }

    // ---- props

    private fun ledges(run: Run, dt: Float, fade: Float) {
        for (i in stands.indices) stands[i].here = false
        for (i in run.anchors.indices) {
            val a = run.anchors[i]; var s: Stand? = null
            for (j in stands.indices) if (stands[j].anchor.id == a.id) { s = stands[j]; break }
            if (s == null) {
                val kind = kindOf(a); val m = ledges[kind] ?: continue
                // The ledge a rope end has just made was already there as a promise: go on from its size.
                val promised = previewKind == kind && abs(a.at.x - previewX) + abs(a.at.y - previewY) + abs(a.at.z - previewZ) < 0.06f
                s = Stand(a, kind, spare[kind].removeLastOrNull() ?: prop(m), if (a.flag > 0) poles.removeLastOrNull() else null, if (promised) 0.75f else 0.02f)
                stands.add(s)
                s.ledge.put(a.at.x, a.at.y, a.at.z, 0.02f, yawQuat(live.yawOf(a)))
            }
            s.here = true
        }
        val hover = run.hover
        var i = 0
        while (i < stands.size) {
            val s = stands[i]; val a = s.anchor
            s.size = (s.size + (if (s.here) dt else -dt) / GROW).coerceIn(0f, 1f)
            if (!s.here && s.size <= 0f) { s.ledge.hide(); s.pole?.let { it.hide(); poles.add(it) }; spare[s.kind].add(s.ledge); stands.removeAt(i); continue }
            val want = if (s.here && hover != null && hover.target == Target.Anchor && hover.id == a.id) 1.14f else if (run.pull?.target?.id == a.id) 1.1f else 1f
            s.swell += (want - s.swell) * (dt / 0.07f).coerceAtMost(1f)
            val z = spring(s.size) * s.swell * fade
            s.ledge.put(a.at.x, a.at.y, a.at.z, z)
            s.pole?.let { val w = live.yawOf(a); it.put(a.at.x + sin(w) * Props.POLE_Z * 0.001f * z, a.at.y, a.at.z + cos(w) * Props.POLE_Z * 0.001f * z, spring(s.size) * fade) }
            i++
        }
        preview(run, fade)
    }

    /** The ledge that letting go would make, small and breathing. */
    private fun preview(run: Run, fade: Float) {
        val p = run.pull; val at = p?.ledge
        val kind = when { p == null || at == null -> -1; p.tie == Tie.Peg -> Props.PEG; p.tie != Tie.Catch -> -1; live.onWall(false, true, at.normal) -> Props.WALL; else -> Props.FLAT }
        if (previewKind >= 0 && previewKind != kind) previews[previewKind]?.hide()
        previewKind = kind
        if (kind < 0 || at == null) return
        previewX = at.at.x; previewY = at.at.y; previewZ = at.at.z
        val yaw = if (kind == Props.WALL) kotlin.math.atan2(at.normal.x, at.normal.z) else yaw0
        previews[kind]?.put(previewX, previewY, previewZ, (0.62f + 0.06f * sin(clock * 7f)) * fade, yawQuat(yaw))
    }

    /** Grows past its size and settles. */
    private fun spring(k: Float) = if (k >= 1f) 1f else smooth(k) + 0.22f * sin(PI.toFloat() * k) * k

    private fun coil(run: Run, dt: Float, fade: Float) {
        // A new coil: the old one shrinks away first, then the new one grows at its own anchor.
        val moved = coilOn != null && coilOn?.id != run.coilOn.id
        coilSize = (coilSize + (if (moved) -dt else dt) / GROW).coerceIn(0f, 1f)
        if (coilOn == null || moved && coilSize <= 0f) { coilOn = run.coilOn; coilSize = 0f }
        val a = coilOn ?: return
        val n = if (moved) coilShown else ceil(run.meter / knobs.coilLoop - 0.02f).toInt().coerceIn(0, MAX_LOOPS) - 1
        if (n != coilShown) { if (coilShown in coils.indices) coils[coilShown].hide(); coilShown = n; coilHop = 1f }
        coilHop = max(0f, coilHop - dt / 0.18f)
        if (n !in coils.indices) return
        val camp = a.kind == AnchorKind.Camp; val w = live.yawOf(a)
        val x = (if (camp) Props.CAMP_COIL_X else Props.COIL_X) * 0.001f; val z = (if (camp) Props.CAMP_COIL_Z else Props.COIL_Z) * 0.001f
        coils[n].put(a.at.x + x * cos(w) + z * sin(w), a.at.y, a.at.z - x * sin(w) + z * cos(w), spring(coilSize) * (1f + 0.12f * coilHop) * fade)
    }

    private fun camp(run: Run, dt: Float, fade: Float) {
        for (i in stands.indices) {
            val s = stands[i]; if (s.anchor.kind != AnchorKind.Camp) continue
            val a = s.anchor; val w = live.yawOf(a); val k = spring(s.size) * fade; val c = cos(w); val n = sin(w)
            val x = Props.TENT_X * 0.001f * k; val z = Props.TENT_Z * 0.001f * k
            val tx = a.at.x + x * c + z * n; val tz = a.at.z - x * n + z * c
            tent.put(tx, a.at.y, tz, k, if (tent.out) null else yawQuat(w))
            // The lamp hangs beside the door, and is lit for the last of the day (rule 14).
            val lit = run.daylight * knobs.daylight < knobs.duskWarn
            val lx = x + 0.024f * k; val lz = z + 0.056f * k; val ly = a.at.y + 0.040f * k
            val on = if (lit) lampOn else lampOff
            (if (lit) lampOff else lampOn).hide()
            on.put(a.at.x + lx * c + lz * n, ly, a.at.z - lx * n + lz * c, k * if (lit) 1.15f + 0.05f * sin(clock * 11f) else 1f, if (on.out) null else yawQuat(w))
        }
        // The sun: up when the daylight starts to run, down its arc to the right, redder at the end.
        val up = run.phase != Phase.Camp && (run.phase != Phase.First)
        sunSize = (sunSize + (if (up) dt else -dt) / 0.7f).coerceIn(0f, 1f)
        val low = run.daylight * knobs.daylight / knobs.duskWarn
        val which = if (low < 0.45f) 2 else if (low < 1f) 1 else 0
        for (i in suns.indices) if (i != which) suns[i].hide()
        val arc = (8f + 112f * run.daylight) * PI.toFloat() / 180f
        val side = SUN_WIDE * cos(arc); val y = eye0.y + 0.02f + SUN_HIGH * sin(arc); val c = cos(yaw0); val n = sin(yaw0)
        val x = eye0.x + side * c - SUN_AHEAD * n; val z = eye0.z - side * n - SUN_AHEAD * c
        val dx = eye0.x - x; val dz = eye0.z - z
        suns[which].put(x, y, z, spring(sunSize) * fade * if (which == 2) 1.12f else 1f, if (suns[which].out) null else yawQuat(kotlin.math.atan2(dx, dz)))
    }

    /** Takes everything off the scene and frees it. */
    fun dispose() { stands.clear(); meshes.close(root) }

    private companion object {
        /** Quads a mesh: 1136 x 176 bytes is just under 200 KB, the most any frame uploads. */
        const val CAP = 1136; const val QUAD_BYTES = 176; const val HAND_CAP = 320
        const val SENDS = 4; const val GROW = 0.3f; const val MAX_LOOPS = 16; const val SUN_AHEAD = 1.95f
        /** Half the arc's width and its height, m: seen from the eye it passes 6.5 degrees from the summit flag at the layout table's place. */
        const val SUN_WIDE = 1.3f; const val SUN_HIGH = 0.95f
    }
}
