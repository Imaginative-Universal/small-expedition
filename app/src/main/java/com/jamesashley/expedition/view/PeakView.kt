package com.jamesashley.expedition.view

import android.util.Log
import com.jamesashley.expedition.figure.Cast
import com.jamesashley.expedition.figure.sdk.Models
import com.jamesashley.expedition.figure.sdk.OneMesh
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.scene.BakeMesh
import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.kit.scene.Solids
import com.jamesashley.expedition.kit.scene.TAU
import com.jamesashley.expedition.kit.scene.flat
import com.jamesashley.expedition.kit.scene.place
import com.jamesashley.expedition.kit.scene.smooth
import com.jamesashley.expedition.kit.scene.yawQuat
import com.jamesashley.expedition.sim.Anchor
import com.jamesashley.expedition.sim.AnchorKind
import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.sim.Event
import com.jamesashley.expedition.sim.Ground
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Phase
import com.jamesashley.expedition.sim.Run
import com.jamesashley.expedition.sim.Sky
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.sim.Tie
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.terrain.RockMesh
import com.jamesashley.expedition.terrain.Tones
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Draws an expedition of the full game: the mountain, all that stands on it and all that moves (design/art-bible.md). Reads
 * sim/Api.kt and the finished rock only, and writes nothing back.
 *
 * The rock is baked in [Piece]s of at most 120 KB, once for every sky the level will have, and nothing of it is ever sent
 * again: a new sky sweeps over the mountain by showing the other baking of one piece after another. What moves is one mesh
 * a frame ([PeakLive]) and the figures another; ropes that hang still are a second, sent only when they change and never in the same frame; the
 * lantern's pool is a third, at night only. The mountain rises by itself from the first [draw]: until [risen] the
 * simulation should wait. Set [quick] before [build] for the short rise after a Restart.
 */
class PeakView(private val ctx: SceneContext, private val root: Entity) {
    private val meshes = Meshes()
    /** [plain] shows colours as baked; [tinted] gives tent and props the sky's one tint. */
    private val plain = meshes.keep(flat()); private val tinted = meshes.keep(flat())
    private val shed = Shed(ctx.context)
    /** The seven, in a mesh of their own. */
    private lateinit var cast: Cast; private var figures: OneMesh? = null
    private lateinit var level: Level; private lateinit var stand: Stand; private lateinit var mesh: RockMesh
    private lateinit var live: PeakLive
    private lateinit var moving: Solids; private lateinit var still: Solids
    private var hands: Solids? = null
    private var pool: Pool? = null; private var patch: Patch? = null
    private var made = 0; private var clock = 0f; private var top = 0.6f

    var quick = false
    private var rise = 0f
    /** The mountain stands, and the first climber looks out of the tent. */
    val risen get() = rise >= Rise.LONG
    /** Time spent inside the SDK's mesh uploads since it was last set to 0, ns: the rest of [draw] is our own writing. */
    var uploadNs = 0L

    // ---- making it

    /** A piece of rock in each of its bakings, by place in [skies]; [now] the one that shows. */
    private class Rock(val piece: Piece, val coats: List<Prop>) { var now = 0; var swell = 1f; var fallen = 0f; var tipped = false }
    private val rocks = ArrayList<Rock>()
    private var skies: List<Sky> = emptyList()

    private fun baked(name: String, draw: (Pen) -> Unit) = meshes.keep(bake(name, draw))
    private fun prop(m: MeshResource, tint: Boolean = false): Prop { made++; return Prop(m, if (tint) tinted else plain, root) }
    private suspend fun model(name: String, tint: Boolean = true, extra: (Pen) -> Unit = {}, only: (String) -> Boolean = { true }): Prop { val p = prop(baked(name) { it.model(shed[name], stand.yaw, only = only); extra(it) }, tint); delay(PAUSE); return p }

    /** Makes everything under [root], a mesh a frame. [run] is the run to be drawn, [rock] its level's rock, [stand] where it was put. */
    suspend fun build(run: Run, rock: Massif, stand: Stand) {
        val t0 = System.nanoTime(); this.stand = stand
        level = run.level ?: rock.level.placed(stand.foot, stand.yaw)
        shed.load("tie_ring", "pennant", "tent_folded", "tent_half", "tent_open", "rope_coil", "lantern", "lantern_lit", "peg")
        level.find?.let { f -> FINDS[f.what]?.let { shed.load(it) } }
        if (level.haul != null) shed.load("basket", "pulley")
        shed.load("hand_wood")
        mesh = withContext(Dispatchers.Default) { if (stand.on == Base.Cloud) rock.cloud else rock.mesh }
        val pieces = withContext(Dispatchers.Default) { Cutter.cut(mesh, rock.level) }
        top = rock.level.peaks.maxOf { it.tip.y }
        skies = (listOf(level.sky) + level.legs.mapNotNull { it.sky } + (if (level.day > 0f) listOf(Sky.Dusk) else emptyList())).distinct()

        // Moving meshes: from the floor under the mountain to well above it, and out to the player's hands.
        val centre = Vector3((stand.foot.x + ctx.eye.x) / 2, stand.foot.y + 0.5f, (stand.foot.z + ctx.eye.z) / 2); val half = Vector3(1.8f, 1.6f, 1.8f)
        moving = dyn("peak moving", CAP, centre, half); delay(PAUSE)
        still = dyn("peak still", STILL, centre, half); delay(PAUSE)
        cast = Cast(withContext(Dispatchers.Default) { Models.rigs(ctx.context.assets) })
        if (meshes.gone) throw kotlinx.coroutines.CancellationException("the view has gone")
        figures = OneMesh(root, FIGURES, centre, half); made++; delay(PAUSE)
        if (ctx.autoplay) { hands = dyn("peak hands", HAND_CAP, centre, half); delay(PAUSE) }

        val bake = BakeMesh(); val tints = skies.map { Tint().set(it) }; val rims = HashMap<String, FloatArray>()
        for ((n, p) in pieces.withIndex()) {
            val coats = tints.map { t -> prop(rockMesh(bake, "rock $n", p, t, rock.level)).also { delay(PAUSE) } }
            rocks.add(Rock(p, coats)); if (p.part == Part.Ledge) rims[p.key] = turned(Cutter.rim(mesh, p))
        }
        live = PeakLive(CAP, stand, level, rims, top, cast)
        if (Sky.Night in skies) {
            pool = withContext(Dispatchers.Default) { Pool(rock, mesh, stand) }
            val e = Patch(POOL, centre, half, "peak pool"); meshes.keep(e.mesh); made++; root.addChild(ModelEntity(e.mesh, plain).place(Vector3(0f, 0f, 0f))); patch = e; delay(PAUSE)
        }
        props(); scenery()
        paintSky(level.sky); skyNow = level.sky
        Log.i(Kit.TAG, "peak: level ${level.id}, ${mesh.count} facets in ${pieces.size} pieces, ${skies.size} skies $skies, on ${stand.on}; $made entities, rock ${mesh.count * QUAD / 1024 * skies.size} KB once; at most ${(max(CAP, STILL) + (if (patch != null) POOL else 0) + (if (hands != null) HAND_CAP else 0)) * QUAD / 1024 + FIGURES * 64 / 1024} KB a frame; built in ${(System.nanoTime() - t0) / 1000000} ms")
    }

    private fun dyn(name: String, cap: Int, centre: Vector3, half: Vector3): Solids {
        made++; return Solids(cap, centre, half, name).also { meshes.keep(it.mesh); root.addChild(ModelEntity(it.mesh, plain).place(Vector3(0f, 0f, 0f))) }
    }

    /** One piece under one sky, about its own pivot; a ledge carries its tie ring, which takes no tint. */
    private fun rockMesh(b: BakeMesh, name: String, piece: Piece, tint: Tint, home: Level): MeshResource {
        b.clear(); val p = FloatArray(12); val c = FloatArray(12)
        for (f in piece.facets) {
            val o = (mesh.paint[f] * 4 + mesh.band[f]) * 3
            for (k in 0..3) {
                val q = min(k, 2); val i = f * 9 + q * 3; val a = Tint.open(mesh.shade[f * 3 + q])
                p[k * 3] = mesh.pos[i] - piece.pivot.x; p[k * 3 + 1] = mesh.pos[i + 1] - piece.pivot.y; p[k * 3 + 2] = mesh.pos[i + 2] - piece.pivot.z
                for (r in 0..2) c[k * 3 + r] = tint.rgb[o + r] * a
            }
            b.quadC(p, c)
        }
        if (piece.part == Part.Ledge) {
            val l = home.ledge(piece.key)
            if (l.ground != Ground.Snow) { val pen = Pen(b::quadC); pen.frame(0f, 0f, 0f, l.out.x, l.out.z, 0.001f); pen.model(shed["tie_ring"], atan2(l.out.x, l.out.z)) }
        }
        return meshes.keep(checkNotNull(b.build(name)) { "no facets in $name" })
    }
    private fun turned(r: FloatArray): FloatArray { val c = cos(stand.yaw); val s = sin(stand.yaw); return FloatArray(r.size) { i -> val x = r[i and 1.inv()]; val z = r[i or 1]; if (i % 2 == 0) c * x + s * z else -s * x + c * z } }

    // ---- props

    private lateinit var roll: Prop; private lateinit var half: Prop; private lateinit var tent: Prop
    private lateinit var lamp: Prop; private lateinit var lampLit: Prop
    private lateinit var wooden: Prop
    private var basket: Prop? = null; private var block: Prop? = null; private var wheel: Prop? = null; private var wheelTurn = 0f
    private var find: Prop? = null; private var foundSize = 0f
    private val coils = ArrayList<Prop>(); private var coilOn: Anchor? = null; private var coilSize = 0f; private var coilShown = -1; private var coilHop = 0f
    private val poles = ArrayList<Prop>(); private val poleSize = FloatArray(PeakLive.FLAGS)
    /** A peg or a hold in the room: a small ledge that comes and goes with its anchor. */
    private class Peg(val anchor: Anchor, val prop: Prop, var size: Float) { var here = true; var swell = 1f }
    private val pegs = ArrayList<Peg>(); private val spare = ArrayList<Prop>(); private lateinit var pegMesh: MeshResource; private lateinit var promise: Prop

    private suspend fun props() {
        roll = model("tent_folded"); half = model("tent_half"); tent = model("tent_open")
        lamp = model("lantern"); lampLit = model("lantern_lit", tint = false, extra = Scenery::rays) { it != "mound" }
        wooden = model("hand_wood")
        // As many loops as are left, bottom up, and the red tag when there are few.
        for (n in 1..LOOPS) for (tag in if (n <= 2) TAGS else NO_TAG) coils.add(model("rope_coil", tint = false) { if (it == "tag") tag else it.last().digitToInt() <= n })
        val pole = baked("pennant pole") { it.model(shed["pennant"], stand.yaw) { p -> p == "pole" } }; repeat(level.legs.size) { poles.add(prop(pole)) }; delay(PAUSE)
        pegMesh = baked("peg ledge") { Scenery.peg(it); it.model(shed["tie_ring"], stand.yaw); it.push(); it.shift(0f, -10f, -20f); it.model(shed["peg"], stand.yaw); it.pop() }
        repeat(3) { spare.add(prop(pegMesh)) }; promise = prop(pegMesh); delay(PAUSE)
        level.find?.let { f -> FINDS[f.what]?.let { find = model(it) } ?: Log.w(Kit.TAG, "peak: no model for the find '${f.what}'") }
        if (level.haul != null) { basket = model("basket"); block = model("pulley") { it == "block" }; wheel = model("pulley") { it == "wheel" } }
    }

    // ---- scenery

    private val suns = ArrayList<Prop>(); private var card: Prop? = null; private val clouds = ArrayList<Pair<Prop, P3>>(); private var bolt: Prop? = null; private var slabs: Prop? = null
    private suspend fun scenery() {
        if (skies.any { it == Sky.Dawn || it == Sky.Noon || it == Sky.Dusk }) for (p in arrayOf(Paint.YELLOW, Paint.ROPE, Paint.RED)) { suns.add(prop(baked("sun $p") { it.scale(0.71f); it.shade = false; Props.sun(it, p) })); delay(PAUSE) }
        if (Sky.Night in skies) { card = prop(baked("night card") { Scenery.card(it, mesh, true) }); delay(PAUSE) }
        if (Sky.Storm in skies) {
            // Two of the five hang before the mountain, where no ledge is near behind them.
            val home = level.ledges.map { l -> val d = l.at - stand.foot; val c = cos(stand.yaw); val s = sin(stand.yaw); P3(c * d.x - s * d.z, d.y, s * d.x + c * d.z) }
            fun clear(x: Float, y: Float) = home.minOf { max(abs(it.x - x) - 0.15f, abs(it.y + 0.02f - y) - 0.09f) }
            val front = (0 until 40).map { P3(-0.42f + 0.21f * (it % 5), top * (0.62f + 0.06f * (it / 5)), 0.27f) }.filter { clear(it.x, it.y) > 0f }.sortedByDescending { clear(it.x, it.y) }
            val at = arrayListOf(P3(-0.38f, top * 0.92f, -0.20f), P3(0.36f, top * 1.08f, -0.22f), P3(0.02f, top * 1.20f, -0.24f))
            front.firstOrNull()?.let { a -> at += a; front.firstOrNull { abs(it.x - a.x) > 0.3f }?.let { at += it } }
            for ((i, p) in at.withIndex()) { clouds.add(prop(baked("cloud $i") { Scenery.cloud(it, 200f - 18f * i, i) }) to p); delay(PAUSE) }
            bolt = prop(baked("lightning", Scenery::lightning)); delay(PAUSE)
        }
        if (stand.on == Base.Wall) { val back = (0 until mesh.count * 3).minOf { mesh.pos[it * 3 + 2] } * 1000f; slabs = prop(baked("wall slabs") { Scenery.slabs(it, mesh, back, Tint().set(level.sky)) }); delay(PAUSE) }
    }

    // ---- the frame

    private var fade = 1f
    /** Puts [p] at a place of the mountain's frame, turned with it by [more] beside, [size] times as big; [fade] draws all toward the foot. */
    private fun put(p: Prop, x: Float, y: Float, z: Float, size: Float, more: Float = 0f, turn: Quat? = null) {
        val c = cos(stand.yaw); val s = sin(stand.yaw); val k = fade
        p.put(stand.foot.x + (c * x + s * z) * k, stand.foot.y + y * k, stand.foot.z + (-s * x + c * z) * k, size * k, turn ?: if (p.out) null else yawQuat(stand.yaw + more))
    }
    /** The same on a ledge: [u] to its right as one looks at it, [v] out from the face, metres. */
    private fun on(p: Prop, a: Anchor, u: Float, v: Float, size: Float, up: Float = 0f, turn: Boolean = false) {
        val w = live.yawOf(a); val c = cos(w); val s = sin(w)
        val x = a.at.x + c * u + s * v - stand.foot.x; val z = a.at.z - s * u + c * v - stand.foot.z; val k = fade
        p.put(stand.foot.x + x * k, stand.foot.y + (a.at.y + up - stand.foot.y) * k, stand.foot.z + z * k, size * k, if (p.out && !turn) null else yawQuat(w))
    }

    /** Once a frame. [events] are this frame's, oldest first; [fade] 0..1 is the chapter coming in or going. */
    fun draw(run: Run, events: List<Event>, dt: Float, fade: Float) {
        if (meshes.gone) return // after Quit the kit still turns a few frames
        clock += dt; this.fade = smooth(fade); val before = rise
        rise += dt * if (quick) Rise.LONG / QUICK else 1f
        sky(run, dt); rock(run, dt, before); camp(run, dt); anchors(run, dt); coil(run, dt); things(run, dt); weather(run, dt)
        val night = night(run, dt)
        moving.begin(); live.storm = skyNow == Sky.Storm; live.night = night; tint.copyInto(live.tint)
        live.draw(moving.pen, run, events, dt, ctx.eye, this.fade, rise)
        send(night)
        tell(dt)
    }

    /** The mountain itself: rising, its ledges swelling under a hand, its ice tipping and falling. */
    private fun rock(run: Run, dt: Float, before: Float) {
        for (i in rocks.indices) {
            val r = rocks[i]; val p = r.piece; var k = Rise.of(p, rise); var y = p.pivot.y; var turn: Quat? = null
            if (p.part == Part.Ledge) {
                val born = Rise.ledgeAt(p.order); if (before < born && rise >= born) { val w = PeakLive.toRoot(p.pivot, stand); live.scraps.puff(w.x, w.y + 0.004f, w.z, 2, 0.08f, Paint.SNOW) }
                val a = anchor(run, p.key)
                if (a != null) {
                    val hot = run.pull == null && run.hover?.let { it.target == com.jamesashley.expedition.sim.Target.Anchor && it.id == a.id } == true
                    r.swell += ((if (hot) 1.06f else 1f) - r.swell) * (dt / 0.07f).coerceAtMost(1f)
                    // Groan, then crack: it tips four degrees; at 1 it falls, and comes back when the ice has frozen again.
                    r.fallen = (r.fallen + (if (a.crack >= 1f) dt else -dt) / 0.35f).coerceIn(0f, 1f)
                    if (a.crack > 0f || r.fallen > 0f) { turn = yawQuat(stand.yaw) * Quat(X, 0.07f * smooth((a.crack - 0.5f) * 4f) + 0.5f * r.fallen); y -= 0.25f * r.fallen * r.fallen; k *= 1f - r.fallen }
                    k *= r.swell
                }
                if (turn != null) { put(r.coats[r.now], p.pivot.x, y, p.pivot.z, k, turn = turn); r.tipped = true; continue }
                // Whole again: level once more.
                if (r.tipped) { r.tipped = false; turn = yawQuat(stand.yaw) }
            }
            put(r.coats[r.now], p.pivot.x, y, p.pivot.z, k, turn = turn)
        }
    }
    private fun anchor(run: Run, key: String): Anchor? { for (i in run.anchors.indices) if (run.anchors[i].key == key) return run.anchors[i]; return null }

    // ---- skies

    private var skyNow = Sky.Dawn; private var skyClock = 9f; private val tint = FloatArray(3); private val tintTo = FloatArray(3) { 1f }
    /** The sky this moment asks for: the level's, or that of the last leg that brought its own. */
    private fun skyOf(run: Run): Sky { var s = level.sky; for (i in 0..run.leg.coerceAtMost(level.legs.size - 1)) level.legs[i].sky?.let { s = it }; return s }
    private fun paintSky(s: Sky) { Tint.props(s).copyInto(tint); tint.copyInto(tintTo); shine(s); tinted.setBaseColor(Color4(tint[0], tint[1], tint[2], 1f)) }

    /** Turns the light on the figures to where the sky's comes from. */
    private fun shine(s: Sky) { val l = Tones.toward(s); val c = cos(stand.yaw); val n = sin(stand.yaw); figures?.light?.from(c * l.x + n * l.z, l.y, -n * l.x + c * l.z) }

    /** A new sky sweeps from the light's side over the mountain in some two seconds; the day's end creeps over it in its last third. */
    private fun sky(run: Run, dt: Float) {
        val want = skyOf(run)
        if (want != skyNow) { skyNow = want; skyClock = 0f; Tint.props(want).copyInto(tintTo); shine(want) }
        skyClock += dt
        val dusk = level.day > 0f && skyNow != Sky.Night && skyNow != Sky.Storm
        val late = if (dusk) ((0.40f - run.daylight) / 0.35f).coerceIn(0f, 1f) else 0f
        if (skyClock < SWEEP + 1f || late > 0f) {
            val from = if (Tones.toward(skyNow).x >= 0f) 1f else -1f; val a = skies.indexOf(skyNow); val b = skies.indexOf(Sky.Dusk)
            for (i in rocks.indices) {
                val r = rocks[i]; val u = (0.5f - from * r.piece.pivot.x).coerceIn(0f, 1f) * 0.8f + 0.2f * (r.piece.order % 4) / 4f
                val to = if (late > u && b >= 0) b else if (skyClock > u * SWEEP) a else r.now
                if (to != r.now) { r.coats[r.now].hide(); r.now = to }
            }
            var moved = false; val end = Tint.props(Sky.Dusk)
            for (q in 0..2) { val t = tintTo[q] + (end[q] - tintTo[q]) * late; val d = t - tint[q]; if (abs(d) > 0.002f) { tint[q] += d * (dt / 0.6f).coerceAtMost(1f); moved = true } }
            if (moved) tinted.setBaseColor(Color4(tint[0], tint[1], tint[2], 1f))
        }
    }

    /** What the sky brings: the paper sun, the night card, the storm's clouds and its lightning. Each grows from behind the ridge. */
    private val shown = FloatArray(3)
    private fun weather(run: Run, dt: Float) {
        for (i in 0..2) { val on = rise > 2f && when (i) { 0 -> skyNow != Sky.Night && skyNow != Sky.Storm; 1 -> skyNow == Sky.Night; else -> skyNow == Sky.Storm }; shown[i] = (shown[i] + (if (on) dt else -dt) / 0.7f).coerceIn(0f, 1f) }
        val back = if (stand.on == Base.Wall) -0.12f else -0.27f
        if (suns.size == 3) {
            // It stands on the light's side, and with a clock it sinks behind the ridge and reddens.
            val low = if (level.day > 0f) run.daylight else 1f; val which = if (low < 0.12f) 2 else if (low < 0.35f) 1 else 0
            for (i in suns.indices) if (i != which) suns[i].hide()
            val l = Tones.toward(if (skyNow == Sky.Night || skyNow == Sky.Storm) level.sky else skyNow); val x = (if (l.x >= 0f) 1f else -1f) * 0.27f
            put(suns[which], x, top * 0.72f + 0.26f * (0.35f + 0.65f * low), back + 0.02f, Rise.pop(shown[0]))
        }
        card?.let { put(it, 0f, 0f, back, Rise.pop(shown[1], 0.03f)) }
        for (i in clouds.indices) { val (p, at) = clouds[i]; put(p, at.x + 0.012f * sin(clock * 0.25f + i * 2f), at.y, at.z, Rise.pop(shown[2])) }
        bolt?.let { val t = clock % 23f; put(it, 0.36f, top * 1.08f - 0.20f, -0.23f, if (shown[2] >= 1f && t > 20f && t < 20.25f) 1f else 0f) }
        slabs?.let { put(it, 0f, 0f, 0f, Rise.pop((rise - 0.9f) / 0.9f)) }
    }

    // ---- what stands on the ledges

    private fun camp(run: Run, dt: Float) {
        val a = run.anchors.firstOrNull() ?: return
        on(roll, a, TENT_U, -0.008f, Rise.roll(rise)); on(half, a, TENT_U, TENT_V, Rise.half(rise)); on(tent, a, TENT_U, TENT_V, Rise.tent(rise))
        val night = skyNow == Sky.Night || level.day > 0f && run.daylight < 0.2f; val k = Rise.things(rise)
        (if (night) lamp else lampLit).hide(); on(if (night) lampLit else lamp, a, LAMP_U, LAMP_V, k)
        // The leg's flags, each behind its ledge's middle.
        for (i in run.anchors.indices) {
            val f = run.anchors[i]; if (f.flag <= 0) continue; val n = (f.flag - 1).coerceIn(0, poles.size - 1)
            poleSize[n] = (poleSize[n] + if (rise > 2.6f) dt / 0.35f else 0f).coerceAtMost(1f)
            on(poles[n], f, 0f, PeakLive.POLE_Z * 0.001f, Rise.pop(poleSize[n]))
        }
    }

    private fun anchors(run: Run, dt: Float) {
        for (i in pegs.indices) pegs[i].here = false
        for (i in run.anchors.indices) {
            val a = run.anchors[i]; if (a.key.isNotEmpty() || a.kind == AnchorKind.Camp || a.kind == AnchorKind.Palm) continue
            var p: Peg? = null; for (j in pegs.indices) if (pegs[j].anchor.id == a.id) { p = pegs[j]; break }
            if (p == null) { p = Peg(a, spare.removeLastOrNull() ?: prop(pegMesh), if (promised) 0.6f else 0.02f); pegs.add(p) }
            p.here = true
        }
        var i = 0
        while (i < pegs.size) {
            val p = pegs[i]; p.size = (p.size + (if (p.here) dt else -dt) / 0.3f).coerceIn(0f, 1f)
            if (!p.here && p.size <= 0f) { p.prop.hide(); spare.add(p.prop); pegs.removeAt(i); continue }
            val hot = run.pull == null && run.hover?.id == p.anchor.id && run.hover?.target == com.jamesashley.expedition.sim.Target.Anchor
            p.swell += ((if (hot) 1.12f else 1f) - p.swell) * (dt / 0.07f).coerceAtMost(1f)
            on(p.prop, p.anchor, 0f, 0f, Rise.pop(p.size, 0.10f) * p.swell); i++
        }
        // The small ledge that letting go would make, breathing.
        val pull = run.pull; val at = pull?.ledge; promised = at != null && (pull.tie == Tie.Catch || pull.tie == Tie.Peg)
        if (!promised || at == null) { promise.hide(); return }
        val n = at.normal; val yaw = if (abs(n.x) + abs(n.z) > 0.3f) atan2(n.x, n.z) else stand.yaw
        promise.put(at.at.x, at.at.y, at.at.z, (0.62f + 0.05f * sin(clock * 7f)) * fade, yawQuat(yaw))
    }
    private var promised = false

    /** The coil shows the rope left, and hops when a loop goes; a new coil grows on its own ledge after the old one has shrunk away. */
    private fun coil(run: Run, dt: Float) {
        val moved = coilOn != null && coilOn?.id != run.coilOn.id
        coilSize = (coilSize + (if (moved) -dt else if (rise > 2.4f) dt else 0f) / 0.3f).coerceIn(0f, 1f)
        if (coilOn == null || moved && coilSize <= 0f) { coilOn = run.coilOn; coilSize = 0f }
        val a = coilOn ?: return
        val n = if (moved) coilShown else loops(run.meter, run.coil)
        if (n != coilShown) { if (coilShown in coils.indices) coils[coilShown].hide(); coilShown = n; coilHop = 1f }
        coilHop = max(0f, coilHop - dt / 0.22f); if (n !in coils.indices) return
        val camp = a.kind == AnchorKind.Camp
        on(coils[n], a, if (camp) 0.056f else -0.042f, if (camp) 0.012f else 0.006f, Rise.pop(coilSize, 0.10f) * (1f + 0.16f * coilHop), up = 0.010f * sin(3.14f * coilHop))
    }

    private fun things(run: Run, dt: Float) {
        find?.let { p ->
            val a = level.find?.let { anchor(run, it.ledge) }
            if (a != null && (a.planted || a.flag == 0 && run.phase == Phase.Done)) foundSize = (foundSize + dt / 0.4f).coerceAtMost(1f)
            if (a != null) on(p, a, 0.040f, -0.016f, Rise.pop(foundSize, 0.10f))
        }
        val b = run.basket
        if (b != null) {
            val y = stand.yaw; val k = Rise.things(rise) * fade
            basket?.put(b.at.x, b.at.y, b.at.z, k, basket?.let { if (it.out) null else yawQuat(y) }); block?.put(b.pulley.x, b.pulley.y, b.pulley.z, k, block?.let { if (it.out) null else yawQuat(y) })
            // Rope over a wheel of 12 mm: it turns by what goes over it.
            val far = b.pulley.y - b.at.y; wheelTurn = -far / 0.011f
            wheel?.put(b.pulley.x, b.pulley.y - 0.024f * k, b.pulley.z, k, yawQuat(y) * Quat(Z, wheelTurn % TAU))
        }
        val h = run.palm
        if (h != null && h.wooden) { val d = ctx.eye; wooden.put(h.at.x, h.at.y, h.at.z, fade, yawQuat(atan2(d.x - h.at.x, d.z - h.at.z))) } else wooden.hide()
    }

    // ---- night

    private val litBy: (Float, Float, Float) -> Float = { x, y, z -> pool?.lit(x, y, z) ?: 1f }
    /** Moves the lantern's pool; false when it is not night. */
    private fun night(run: Run, dt: Float): Boolean {
        val p = pool ?: return false; val on = skyNow == Sky.Night && risen
        if (on) live.lit = litBy
        if (!on) return false
        val l = run.lantern
        if (l != null) p.aim(l.eye, l.look, l.wide, dt) else p.aim(P3(ctx.eye.x, ctx.eye.y, ctx.eye.z), P3(ctx.look.x, ctx.look.y, ctx.look.z), WIDE, dt)
        return true
    }

    // ---- uploads

    private inline fun timed(send: () -> Boolean): Boolean { val t = System.nanoTime(); val ok = send(); uploadNs += System.nanoTime() - t; return ok }
    private var drawn = 0; private var toSend = 0; private var turn = false; private var dark = 0; private var pools = 0
    private var worst = 0; private var tellClock = 0f

    /**
     * A change to the still ropes must be sent four times (ADR-0003), and a send may be refused: those take turns with the
     * moving mesh, frame by frame, and the turn passes only when one was accepted.
     */
    private fun send(night: Boolean) {
        var bytes: Int
        if (live.cords.changes != drawn) { drawn = live.cords.changes; still.begin(); live.cords.settled(still.pen); toSend = SENDS; turn = true }
        if (toSend > 0 && turn) { if (timed { still.send() }) { toSend--; turn = false; if (toSend == 0) live.cords.shown() }; bytes = still.sent }
        else { if (timed { moving.send() }) turn = true; bytes = moving.sent }
        figures?.let { f ->
            f.begin(ctx.eye); for (i in cast.figures.indices) f.add(cast.figures[i])
            f.end(); uploadNs += f.callNs; bytes += f.bytes
        }
        patch?.let { p ->
            // After the last of the night it is sent empty until every buffer has forgotten it.
            if (night) dark = SENDS + 1
            if (dark > 0) { p.begin(); if (night) pool?.draw(p, fade); if (timed { p.end() }) { if (!night) dark--; bytes += (if (pools < SENDS) POOL else p.count) * QUAD; pools++ } }
        }
        hands?.let { h ->
            h.begin(); if (ctx.faking) { h.pen.eye(ctx.eye); for (i in 0..1) if (ctx.fake[i] != null) Mitts.hand(h.pen, ctx.jointPos, i) }
            timed { h.send() }; bytes += h.sent
        }
        worst = max(worst, bytes)
    }

    private fun tell(dt: Float) {
        tellClock += dt; if (tellClock < 10f) return
        Log.i(Kit.TAG, "peak: worst upload ${worst / 1024} KB a frame, now ${moving.count} moving, ${still.count} still, ${patch?.count ?: 0} pool quads, ${moving.lost + still.lost + (figures?.lost ?: 0)} lost; sky $skyNow, ${pegs.size} pegs")
        tellClock = 0f; worst = 0
    }

    /** Takes everything off the scene and frees it. */
    fun dispose() { pegs.clear(); rocks.clear(); meshes.close(root); figures?.close() }

    companion object {
        /** The place in the coils' list: 1, 1 tagged, 2, 2 tagged, 3 .. [LOOPS]; -1 for none. A full coil shows a loop a decimetre, six at most. */
        internal fun loops(meter: Float, coil: Float): Int {
            if (coil <= 0f || meter <= 0.02f) return -1
            val full = ceil(coil / 0.10f - 0.01f).toInt().coerceIn(1, LOOPS); val n = ceil(full * meter / coil - 0.02f).toInt().coerceIn(1, full)
            return if (n > 2) n + 1 else (n - 1) * 2 + if (n < full) 1 else 0
        }
        private const val LOOPS = 6
        private val TAGS = booleanArrayOf(false, true); private val NO_TAG = booleanArrayOf(false)
        /** The model of each thing a level can hide. */
        internal val FINDS = mapOf("mitten" to "mitten", "campfire" to "campfire_cold", "rope end" to "rope_cut", "lantern" to "lantern_lit", "ski" to "ski_broken")
        private val X = Vector3(1f, 0f, 0f); private val Z = Vector3(0f, 0f, 1f)
        /** Quads a mesh, 176 bytes each: 1000 are 172 KB; the figures have 64 bytes a quad. */
        private const val CAP = 1000; private const val STILL = 1000; private const val FIGURES = 3400; private const val POOL = 800; private const val HAND_CAP = 320; private const val QUAD = 176
        private const val SENDS = 4; private const val PAUSE = 12L; private const val QUICK = 1.2f; private const val SWEEP = 1.8f; private const val WIDE = 6f
        /** The tent stands at the left and back of the camp, its lamp beside the door; the coil has the right. */
        private const val TENT_U = -0.040f; private const val TENT_V = -0.032f; private const val LAMP_U = 0.004f; private const val LAMP_V = 0.008f
    }
}
