package com.jamesashley.expedition.view

import android.graphics.Bitmap
import android.util.Log
import com.jamesashley.expedition.figure.Cast
import com.jamesashley.expedition.figure.Figure
import com.jamesashley.expedition.figure.Worn
import com.jamesashley.expedition.figure.sdk.Models
import com.jamesashley.expedition.figure.sdk.OneMesh
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.scene.BakeMesh
import com.jamesashley.expedition.kit.scene.PARKED
import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.kit.scene.Solids
import com.jamesashley.expedition.kit.scene.TAU
import com.jamesashley.expedition.kit.scene.flat
import com.jamesashley.expedition.kit.scene.move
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
import com.jamesashley.expedition.sim.NoSurfaces
import com.jamesashley.expedition.sim.Phase
import com.jamesashley.expedition.sim.Result
import com.jamesashley.expedition.sim.Run
import com.jamesashley.expedition.sim.Sky
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.sim.Tie
import com.jamesashley.expedition.sim.Tuning
import com.jamesashley.expedition.sim.deepest
import com.jamesashley.expedition.sim.rope
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.terrain.Standing
import com.jamesashley.expedition.terrain.Tabletop
import com.jamesashley.expedition.terrain.RockMesh
import com.jamesashley.expedition.terrain.Tones
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
    /** Shows colours as baked. */
    private val plain = meshes.keep(flat())
    /** The same for all that stands still, the rock and its sky: it steps back while the light is on the find ([honour]). */
    private val land = meshes.keep(flat()); private var landAt = 1f
    /** How bright the land is drawn now: the rock under a lifted mountain ([BaseView]) steps back with it. */
    internal val lit get() = landAt
    /** For things that stand together: gives them the sky's one tint, and at night the lantern's as far as its pool reaches them. */
    private inner class Shade {
        val mat = meshes.keep(flat()); private var r = -1f; private var g = 0f; private var b = 0f
        fun light(l: Float, y: Float) {
            tintAt(y, tint)
            // What the light is on shows its own colours whole, whatever the sky; all else steps back.
            val h = if (this === byFind) live.praise else 0f; val d = if (this === byFind) 1f else 1f - Praise.BACK * live.praise
            val w = Tint.GLOW; val nr = (tint[0] + (w[0] - tint[0]) * l).let { it + (1f - it) * h } * d; val ng = (tint[1] + (w[1] - tint[1]) * l).let { it + (1f - it) * h } * d; val nb = (tint[2] + (w[2] - tint[2]) * l).let { it + (1f - it) * h } * d
            if (abs(nr - r) + abs(ng - g) + abs(nb - b) < 0.004f) return
            r = nr; g = ng; b = nb; mat.setBaseColor(Color4(r, g, b, 1f))
        }
    }
    private val byTent = Shade(); private val byFind = Shade(); private val byBasket = Shade(); private val byPulley = Shade(); private val byHand = Shade()
    private val shed = Shed(ctx.context)
    /** The seven, in a mesh of their own. */
    /** The figures of now; a new cast each Restart. The sounds read it. */
    internal lateinit var cast: Cast; private set
    /** What each of the seven wears for good, by climber id ([Cast.worn]); may be set before [build]. After a change: [dress]. Example: `view.worn = { lives.worn(it) }`. */
    var worn: (Int) -> Worn = { Worn.NONE }; set(v) { field = v; if (::cast.isInitialized) cast.worn = v }
    /** Whose small story a mountain with a choice of two ways tells ([Cast.due]); set as [worn] is. */
    var due: () -> Int = { -1 }; set(v) { field = v; if (::cast.isInitialized) cast.due = v }
    private fun story(what: String) { Log.i(Kit.TAG, "story: $what") }
    /** Reads [worn] again. Main thread. */
    fun dress() { if (::cast.isInitialized) cast.dress() }
    private var figures: OneMesh? = null
    private lateinit var level: Level; private lateinit var stand: Stand; private lateinit var mesh: RockMesh
    private lateinit var live: PeakLive
    private lateinit var moving: Slim; private lateinit var still: Slim
    private var hands: Slim? = null
    private var pool: Pool? = null; private var patch: Slim? = null; private var cap = POOL
    private var made = 0; private var clock = 0f; private var top = 0.6f

    var quick = false
    /** While true, [build] makes one mesh at a time with frames between them, for a mountain made during the climb before it. May change while it builds. */
    var calm = false
    private var rise = 0f
    /** The mountain stands, and the first climber looks out of the tent. */
    val risen get() = rise >= Rise.LONG
    /** Time spent inside the SDK's mesh uploads since it was last set to 0, ns: the rest of [draw] is our own writing. */
    var uploadNs = 0L

    // ---- making it

    /** A piece of rock in each of its bakings, by place in [skies]; [now] the one that shows. */
    private class Rock(val piece: Piece, /** Null until that sky's is made ([finish]). */ val coats: Array<Prop?>, /** Its lowest and highest corner over the foot, metres. */ val lo: Float, val hi: Float, /** Half of its facets are over this. */ val mid: Float) { /** The baking it comes from while the [front] still crosses it, or -1. */ var from = -1; var now = 0; var swell = 1f; var fallen = 0f; var tipped = false; /** How far it leans, and that as a turn. */ var lean = -1f; var turn: Quat? = null }
    private val rocks = ArrayList<Rock>()
    private var skies: List<Sky> = emptyList()

    private fun prop(m: MeshResource, by: Shade? = null): Prop { made++; return Prop(m, by?.mat ?: land, root) }
    /** A thing baked in millimetres, turned like the mountain where [draw] says so; [use] gets it. */
    private fun thing(name: String, by: Shade? = null, draw: (Pen) -> Unit, use: (Prop) -> Unit) = Job(name, { b -> val p = Pen(b::quadC); p.scale(0.001f); draw(p) }) { use(prop(it, by)) }
    private fun model(name: String, by: Shade?, extra: (Pen) -> Unit = {}, lift: Float = 0f, only: (String) -> Boolean = { true }, use: (Prop) -> Unit) = thing(name, by, { it.model(shed[name], lift = lift, only = only); extra(it) }, use)

    /** The light on the rock by sky, in the order of [skies]; those of later skies come with [finish]. */
    private val bands = ArrayList<ByteArray>(); private lateinit var bandsOf: (Int) -> ByteArray; private lateinit var tints: List<Tint>
    private val rims = HashMap<String, FloatArray>(); private var tips: List<P3> = emptyList(); private var drift = FloatArray(4); private var cloudsAt: List<P3> = emptyList(); /** The lip of the foot's snow ([Hem]), part of the foot's first piece. */ private var hem = FloatArray(0)
    private lateinit var poolOf: (ByteArray) -> Pool

    /**
     * Makes what the mountain needs to rise and to be climbed under its first sky, all under [root]; the coats of later skies are made while
     * it is climbed ([finish]). [run] is the run to be drawn, [rock] its level's rock, [stand] where it was put; [standing]: the same rock on that very
     * table, its snow over the edge, or null; [table]: that table, so that the shadow at the foot ends with it.
     */
    suspend fun build(run: Run, rock: Massif, stand: Stand, standing: Standing? = null, table: Tabletop? = null) = stand(run, rock, stand, standing, table)

    /** Done when all of [prepare] but the props is there. */
    private var prepared: CompletableDeferred<Unit>? = null
    /** Somebody waits for it: no more pauses for the sake of what else is on the screen. */
    private var asked = false; private var stood = false
    /** The mesh the pieces were cut from. */
    private var source: RockMesh? = null

    /**
     * The first of two steps, for the time in which the player still looks for a place: everything that does not depend on where the mountain will stand,
     * out of sight and with frames between any two meshes. [on]: the likeliest base; a wrong guess costs only the pieces that differ. Then [stand],
     * from any coroutine and at any time after this was called: it waits for what is still missing. Main thread. Neither step knows the run before [stand].
     */
    suspend fun prepare(rock: Massif, on: Base) {
        val done = CompletableDeferred<Unit>(); prepared = done
        try { coroutineScope {
            val works = Works(meshes); begin(rock); parts(works, rock, on, null)
            works.make(tent() + coats(0)) { if (asked) 0L else APART }
            Log.i(Kit.TAG, "peak: level ${level.id} prepared for $on, ${rocks.size} pieces; ${works.told()}")
        } } catch (e: Throwable) { done.completeExceptionally(e); throw e }
        done.complete(Unit); furnish { if (asked && !stood) 100L else if (asked) 0L else APART }
    }

    /** The second step, or both at once if [prepare] was not called: the edge of the table, the light on the party, and the pieces of the foot that are other than was guessed. */
    suspend fun stand(run: Run, rock: Massif, stand: Stand, standing: Standing? = null, table: Tabletop? = null) = coroutineScope {
        asked = true; val works = Works(meshes); val ahead = prepared
        if (ahead == null) begin(rock) else ahead.await()
        this@PeakView.table = table; this@PeakView.stand = stand; level = run.level ?: rock.level.placed(stand.foot, stand.yaw)
        var kept = 0
        if (ahead == null) parts(works, rock, stand.on, standing)
        else works.wait(works.away(this, "the foot") {
            if ((standing?.mesh ?: rock.mesh(stand.on)) !== source) {
                // Only what differs is made anew: pieces with the same facets in the same light keep their mesh.
                val was = HashMap<Long, Prop>(); for (r in rocks) r.coats[0]?.let { was[print(r.piece)] = it }
                survey(rock, stand.on, standing); drifts[0] = null
                for (r in rocks) r.coats[0] = was.remove(print(r.piece))?.also { kept++ }
                Log.i(Kit.TAG, "peak: new " + rocks.filter { it.coats[0] == null }.joinToString { "${it.piece.part} ${it.piece.order}${it.piece.key} ${it.piece.facets.size}" })
            } else kept = rocks.size
        })
        works.wait(works.away(this, "the place") { settle(stand) })
        if (meshes.gone) throw kotlinx.coroutines.CancellationException("the view has gone")
        val solid = rock.placed(stand, NoSurfaces); val knobs = Tuning(); cast.ground = { solid.depth(it) }
        live = PeakLive(CAP, stand, level, rims, top, cast, tips) { a, b -> deepest(solid, level.rope(a, b), knobs) <= knobs.rockDip }
        live.rock = (source ?: rock.mesh(stand.on)).pos; live.litter = litter; live.tintAt = PeakLive.Tinting(::tintAt); works.breathe("the live part")
        works.make((if (ahead == null) tent() else emptyList()) + coats(0) + shadow(0)) { if (calm) APART else 0L }
        paintSky(level.sky); skyNow = level.sky; stood = true
        Log.i(Kit.TAG, "peak: level ${level.id}, ${mesh.count} facets in ${rocks.size} pieces, $kept of them made ahead, skies $skies, on ${stand.on}; $made entities, rock ${mesh.count * BAKED / 1024} KB a sky; at most ${(max(CAP, STILL) + (if (patch != null) POOL else 0) + (if (hands != null) HAND_CAP else 0)) * QUAD / 1024 + FIGURES * 64 / 1024} KB a frame; built in ${works.told()}")
    }

    /** What [level] asks for, before anything is made. */
    private fun begin(rock: Massif) {
        level = rock.level; rockLevel = rock.level; top = rock.summit
        skies = (listOf(level.sky) + level.legs.mapNotNull { it.sky } + (if (level.day > 0f) listOf(Sky.Dusk) else emptyList())).distinct(); tints = skies.map { Tint().set(it, Looks.key(level)) }
    }
    /** The models, the figures, the moving meshes, and the rock reckoned. */
    private suspend fun parts(works: Works, rock: Massif, on: Base, standing: Standing?) = coroutineScope {
        val shelf = works.away(this, "the models") {
            shed.load("tie_ring", "pennant", "tent_open", "rope_coil", "lantern", "lantern_lit", "peg", "hand_wood")
            level.find?.let { f -> FINDS[f.what]?.let { shed.load(it) } }; if (level.haul != null) shed.load("basket", "pulley")
        }
        val rigs = works.away(this, "the figures") { Models.rigs(ctx.context.assets) }
        val ground = works.away(this, "the rock") { survey(rock, on, standing) }
        val gap: suspend (String) -> Unit = { what -> if (asked) works.breathe(what) else { works.breathe(what); delay(APART) } }
        // With time to spare the reckoning goes first: beside it every mesh takes the main thread longer.
        if (!asked) { works.wait(shelf); works.wait(rigs); works.wait(ground) }
        // Moving meshes: their box holds all that the player can reach, wherever the mountain will stand.
        val centre = Vector3(ctx.eye.x, ctx.eye.y - 0.3f, ctx.eye.z); val half = Vector3(6f, 3f, 6f) // the next mountain is made while the player still stands at this one, up to four metres off
        moving = Slim(CAP, centre, half, "peak moving").also { meshes.keep(it.mesh); made++; val e = ModelEntity(it.mesh, plain).place(Vector3(0f, 0f, 0f)); root.addChild(e); movingBody = e }; gap("the moving mesh")
        still = dyn("peak still", STILL, centre, half); gap("the still ropes")
        if (ctx.autoplay) { hands = dyn("peak hands", HAND_CAP, centre, half); gap("the hands") }
        if (skies.size > 1 || Sky.Night in skies) {
            cap = if (skies.size > 1) FRONT else POOL; val e = Slim(cap, centre, half, "peak pool"); meshes.keep(e.mesh); made++; root.addChild(ModelEntity(e.mesh, plain).place(Vector3(0f, 0f, 0f)).also { patchBody = it }); patch = e; gap("the pool")
        }
        cast = Cast(works.wait(rigs)); cast.worn = worn; cast.due = due; for (s in cast.stories) s.said = ::story
        if (meshes.gone) throw kotlinx.coroutines.CancellationException("the view has gone")
        party = Entity().place(Vector3(0f, 0f, 0f)).also { root.addChild(it) }; figures = OneMesh(party!!, FIGURES, centre, half); made++; gap("the figures")
        if (skies.any { Umbra.sunny(it) }) { sheet = Solids(Umbra.ROUND, centre, half, "peak long shadow").also { meshes.keep(it.mesh); made++; sheetBody = ModelEntity(it.mesh, sheer).place(PARKED); root.addChild(sheetBody!!) }; gap("the long shadow") }
        works.wait(shelf); works.wait(ground)
    }

    /** All that is only reckoned, away from the main thread: the rock sawn and lit and its pieces, in the mountain's own frame. */
    private fun survey(rock: Massif, on: Base, standing: Standing?) {
        val t0 = System.nanoTime(); source = standing?.mesh ?: rock.mesh(on); rocks.clear(); rimsOwn.clear(); bands.clear(); hem = FloatArray(0)
        // Snow over the edge of a table: whatever fails there, the mountain is drawn as built.
        var over: ((Int) -> ByteArray)? = null; var first: ByteArray? = null
        val sawn = standing?.takeIf { on == Base.Top || on == Base.Rock }?.let { o -> try { val s = Layers.saw(o.mesh, rock.level, o.snow); val own = { i: Int -> s.of(o.bands(skies[i])) }; first = own(0); over = own; s } catch (e: Exception) { Log.w(Kit.TAG, "peak: the snow over the table's edge failed, drawn as built", e); null } } ?: Layers.saw(rock.mesh(on), rock.level)
        mesh = sawn.mesh; val pieces = sawn.pieces; high = pieces[0].top; val m = mesh; val t1 = System.nanoTime()
        /* The depth is the rock's own, whatever its foot stands on, or every piece would change with the table. */ val far = if (on != Base.Wall) Depth.far(rock.mesh) else Depth.far(m); val own = over ?: { i: Int -> sawn.of(rock.bands(skies[i], on)) }
        bandsOf = { i -> Depth.bands(m, if (i == 0) first ?: own(0) else own(i), skies[i], pieces, rock.level, far) }
        bands.add(bandsOf(0)); val t2 = System.nanoTime()
        for (p in pieces) {
            var lo = 9f; var hi = -9f; val mids = FloatArray(p.facets.size)
            for ((n, f) in p.facets.withIndex()) { val a = m.pos[f * 9 + 1]; val b = m.pos[f * 9 + 4]; val c = m.pos[f * 9 + 7]; lo = min(lo, min(a, min(b, c))); hi = max(hi, max(a, max(b, c))); mids[n] = (a + b + c) / 3 }
            mids.sort(); rocks.add(Rock(p, arrayOfNulls(skies.size), lo, hi, mids[mids.size / 2])); if (p.part == Part.Ledge) rimsOwn[p.key] = Cutter.rim(m, p)
        }
        tipsOwn = rock.level.peaks.map { k -> var at = k.tip; for (i in 0 until m.count * 3) { val o = i * 3; if (abs(m.pos[o] - k.tip.x) < 0.10f && m.pos[o + 1] > at.y) at = P3(m.pos[o], m.pos[o + 1], m.pos[o + 2]) }; at }
        if (on == Base.Top) { hem = Hem.lip(m, pieces); footOutline = Hem.outline(m, pieces, ROUND, FOOT_Z) }
        // The snow the rock comes up through: it lies where the finished mountain has none, and goes as the foot fills it.
        drifting = on == Base.Top
        if (drifting) drift = Hem.drift(m, pieces, footOutline, FOOT_Z, table)
        umbras = if (on == Base.Top) skies.filter { Umbra.sunny(it) }.map { Umbra(m, it, FOOT_Z) } else emptyList()
        poolOf = { Pool(if (on == Base.Wall) rock.rooted else rock.body, m, this.stand, it, Looks.key(level)) }
        sunRight = sunPlace(1f); sunLeft = sunPlace(-1f); if (Sky.Storm in skies) cloudsAt = cloudPlaces()
        Log.i(Kit.TAG, "peak: reckoned in ${(System.nanoTime() - t0) / 1000000} ms: sawing ${(t1 - t0) / 1000000}, light ${(t2 - t1) / 1000000}, the rest ${(System.nanoTime() - t2) / 1000000}")
    }
    /** What of the reckoning turns and moves with the [stand]: some milliseconds. */
    private fun settle(stand: Stand) {
        rims.clear(); for ((k, r) in rimsOwn) rims[k] = turned(r); tips = tipsOwn.map { PeakLive.toRoot(it, stand) }
        for (u in umbras) u.fit(footOutline, table); litter = if (stand.on == Base.Top) Litter(stand, table, footOutline, FOOT_Z) else null; front = Front(mesh, bands, tints.map { it.rgb }, stand); if (skies[0] == Sky.Night) pool = poolOf(bands[0])
    }
    private val rimsOwn = HashMap<String, FloatArray>(); private var tipsOwn: List<P3> = emptyList(); private var drifting = false
    /** A number for all that a piece's first mesh is made of, whatever the order of its facets. */
    private fun print(p: Piece): Long {
        val m = mesh; val band = bands[0]; var sum = 0L
        for (f in p.facets) { var h = 1125899906842597L; for (k in 0..8) h = h * 31 + m.pos[f * 9 + k].toRawBits(); for (k in 0..2) h = h * 31 + m.shade[f * 3 + k].toRawBits(); h = h * 31 + m.paint[f] * 4 + band[f]; h = h xor (h ushr 29); sum += h * -7046029254386353131L }
        if (p.ground && !p.hang && p.order == 0) for (v in hem) sum = sum * 31 + v.toRawBits()
        return sum * 31 + p.part.ordinal + p.key.hashCode() * 7L + p.pivot.hashCode() * 131L
    }

    /** The rock and its drift under sky number [i], whose [bands] are there. */
    private fun coats(i: Int): List<Job> {
        val band = bands[i]; val tint = tints[i]; val home = rockLevel!!; val all = ArrayList<Job>(); val m = mesh
        for ((n, r) in rocks.withIndex()) if (r.coats[i] == null) all += Job("rock $n", { rockInto(it, m, r.piece, tint, band, home) }) { r.coats[i] = prop(it) }
        if (drifting && drifts[i] == null) { val tone = Looks.snow(Looks.key(level), skies[i]); val far = drift
            all += thing("rise drift", null, { it.shade = false; it.frame(0f, 0f, 0f, 0f, 1f, 1f); Bank.sheet(it, tone, far, FOOT_Z) }) { drifts[i] = it } }
        return all
    }
    /** The shadow at the foot under sky number [i]: it ends with the table, so it waits for the place. */
    private fun shadow(i: Int): List<Job> = if (stand.on != Base.Top) emptyList() else listOf(shadeAt(i, false))
    /** The same in two sheets ([Thrift]): never seen while all runs well, so it is made with what comes after the rise. */
    private fun thin(i: Int): List<Job> = if (stand.on != Base.Top) emptyList() else listOf(shadeAt(i, true))
    private fun shadeAt(i: Int, few: Boolean) = Job(if (few) "contact shadow, two sheets" else "contact shadow", { b -> val p = Pen(b::quadC); Contact.draw(p, footOutline, FOOT_Z, SOFT, skies[i], few) { x, z -> table?.let { it.beyond(x, z) < 0f } ?: true } }, /* No table under any of the foot: then it stands without one. */ none = { Log.i(Kit.TAG, "peak: no table under the foot, no shadow there"); made++ }) { if (few) thins[i] = Prop(it, dimFew, root) else shadows[i] = Prop(it, dim, root); made++ }
    private val dimFew = meshes.keep(Contact.material(true)); private val thins = arrayOfNulls<Prop>(Sky.values().size)
    private val dim = meshes.keep(Contact.material()); private val shadows = arrayOfNulls<Prop>(Sky.values().size); private var footOutline = FloatArray(0); private var table: Tabletop? = null; private var shadowOn = 0

    /** The skies whose coats are there; no other is ever painted. */
    private var ready = 1; private var begun = false; private var hurry = false
    /**
     * The coats of the later skies, one mesh at a time with frames between them, while the first leg is climbed. A sky that is asked for before
     * its coat is there waits for it, and what is left is then made as fast as a frame each. [draw] begins this by itself once the mountain stands.
     */
    internal suspend fun finish(now: Boolean = true) {
        if (begun) return; begun = true
        furnish(null); Works(meshes).make(weather(0)); furnished = true; Works(meshes).make(thin(0)) { APART }
        if (skies.size < 2) return
        while (!now && !risen && !meshes.gone) delay(50)
        laterSkies(Works(meshes))
    }
    /** The props, once; the first sky's scenery is cut after the finished rock and comes with [finish]. Whoever comes second waits for them. */
    private suspend fun furnish(gently: (() -> Long)?) {
        furnishing?.let { it.await(); return }
        val done = CompletableDeferred<Unit>(); furnishing = done
        try { val works = Works(meshes); works.make(props(), gently); Log.i(Kit.TAG, "peak: props made in ${works.told()}"); done.complete(Unit) } catch (e: Throwable) { done.completeExceptionally(e); throw e }
    }
    private var furnishing: CompletableDeferred<Unit>? = null
    /** The props are there: the rise waits for them at [PROPS] if it must. */
    private var furnished = false
    private suspend fun laterSkies(works: Works) {
        try {
            coroutineScope { for (i in 1 until skies.size) {
                val band = works.wait(works.away(this, "the light") { bandsOf(i) }); val lamp = if (skies[i] == Sky.Night && pool == null) works.wait(works.away(this, "the pool") { poolOf(band) }) else null
                bands.add(band); if (lamp != null) pool = lamp
                works.make(coats(i) + shadow(i) + thin(i) + weather(i)) { if (hurry) 12L else APART }; ready = i + 1
                Log.i(Kit.TAG, "peak: the coat for ${skies[i]} is there" + if (hurry) ", asked for already" else "")
            } }
            Log.i(Kit.TAG, "peak: later skies made in ${works.told()}")
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) { Log.e(Kit.TAG, "peak: no coat for ${skies.drop(ready)}, the sky stays as it is", e) }
    }

    /**
     * Back to the start of the same expedition with a new [run], without making one mesh: ropes, pegs, flags, finds, falls
     * and sky as new, and the short rise. [run] must be of the same level on the same stand. Between two [draw]s, main thread.
     */
    fun reset(run: Run) {
        if (meshes.gone) return
        level = run.level ?: level; crossed = false; homeward = false; quick = true; came = false; rise = 0f; clock = 0f; dawdle = 0f; dark0 = 0f; for (p in shadows) p?.hide(); for (p in thins) p?.hide(); shadowOn = 0; dawned = 0f; shed1 = 0f; cast1 = -1f
        cast = Cast(cast.figures.map { it.rig }).also { it.ground = cast.ground }; cast.worn = worn; cast.due = due; for (s in cast.stories) s.said = ::story; live.reset(cast)
        // Until the empty mesh has reached the screen, four sends long, the old ropes are out of sight.
        stillBody?.move(PARKED); going = false; away = 1f; patchBody?.move(Vector3(0f, 0f, 0f))
        val home = skies.indexOf(level.sky).coerceAtLeast(0)
        for (r in rocks) { for (c in r.coats) c?.hide(); r.now = home; r.from = -1; r.swell = 1f; r.fallen = 0f; r.tipped = false }
        for (p in pegs) { p.prop.hide(); spare.add(p.prop) }; pegs.clear(); if (furnished) { promise.hide(); wooden.hide() }; promised = false
        for (c in coils) c.hide(); coilOn = null; coilSize = 0f; coilShown = -1; coilHop = 0f
        for (p in poles) p.hide(); poleSize.fill(0f); find?.hide(); mound?.hide(); foundSize = 0f; lamp.hide(); lampLit.hide(); tent.hide()
        basket?.hide(); block?.hide(); wheel?.hide(); gallows?.hide()
        for (p in suns) p.hide(); card?.hide(); slate?.hide(); bolt?.hide(); for ((p, _) in clouds) p.hide(); shown.fill(0f)
        skyNow = level.sky; paintSky(level.sky)
        Log.i(Kit.TAG, "peak: level ${level.id} from the start again")
    }
    /** The hand of light; made when all else stands. */
    private var guide: Guide? = null
    /** [PeakLive.teaches]. */ var teaches: (com.jamesashley.expedition.sim.Cue) -> Boolean = { true }
    private var stillBody: Entity? = null; private var movingBody: Entity? = null; private var patchBody: Entity? = null; private var party: Entity? = null; private val drifts = arrayOfNulls<Prop>(Sky.values().size)
    /** How high the rock is; how far under its place it is now, 0 or less; how much of it is still there when the chapter goes, 1 .. 0. */
    /** The camp stands on the ground until its ledge lifts it. */
    private var stay = false
    /** At a wall: how high the rock stands out of it, metres. */
    private var line = 0f
    private var high = 0.8f; private var drop = 0f; private var away = 1f; private var going = false

    private fun dyn(name: String, cap: Int, centre: Vector3, half: Vector3): Slim {
        made++; return Slim(cap, centre, half, name).also { meshes.keep(it.mesh); val e = ModelEntity(it.mesh, plain).place(Vector3(0f, 0f, 0f)); if (name == "peak still") stillBody = e; root.addChild(e) }
    }

    /** One piece under one sky into [b], with that sky's [band]s of light, about its own pivot; a ledge carries its tie ring, which takes no tint. Any thread. */
    private fun rockInto(b: BakeMesh, mesh: RockMesh, piece: Piece, tint: Tint, band: ByteArray, home: Level) {
        val p = FloatArray(12); val c = FloatArray(12)
        for (f in piece.facets) {
            val o = (mesh.paint[f] * 4 + band[f]) * 3
            for (k in 0..3) {
                val q = min(k, 2); val i = f * 9 + q * 3; val a = Tint.open(mesh.shade[f * 3 + q])
                p[k * 3] = mesh.pos[i] - piece.pivot.x; p[k * 3 + 1] = mesh.pos[i + 1] - piece.pivot.y; p[k * 3 + 2] = mesh.pos[i + 2] - piece.pivot.z
                for (r in 0..2) c[k * 3 + r] = tint.rgb[o + r] * a
            }
            b.quadC(p, c)
        }
        if (piece.ground && !piece.hang && piece.order == 0) { val o = (Paint.SNOW.ordinal * 4 + Tones.SHADE) * 3; for (k in 0..11) c[k] = tint.rgb[o + k % 3]; for (q in 0 until hem.size / 12) { hem.copyInto(p, 0, q * 12, q * 12 + 12); b.quadC(p, c) } }
        if (piece.part == Part.Ledge) {
            val l = home.ledge(piece.key)
            if (l.ground != Ground.Snow) { val pen = Pen(b::quadC); pen.frame(0f, 0f, 0f, l.out.x, l.out.z, 0.001f); pen.model(shed["tie_ring"], atan2(l.out.x, l.out.z)) }
        }
    }
    private fun turned(r: FloatArray): FloatArray { val c = cos(stand.yaw); val s = sin(stand.yaw); return FloatArray(r.size) { i -> val x = r[i and 1.inv()]; val z = r[i or 1]; if (i % 2 == 0) c * x + s * z else -s * x + c * z } }

    // ---- props

    private lateinit var tent: Prop
    private lateinit var lamp: Prop; private lateinit var lampLit: Prop
    private lateinit var wooden: Prop
    private var basket: Prop? = null; private var block: Prop? = null; private var wheel: Prop? = null; private var gallows: Prop? = null; private var wheelTurn = 0f; private var wheelAt = 0f
    private var find: Prop? = null; private var mound: Prop? = null; private var foundSize = 0f
    private val coils = ArrayList<Prop>(); private var coilOn: Anchor? = null; private var coilSize = 0f; private var coilShown = -1; private var coilHop = 0f
    private val poles = ArrayList<Prop>(); private val poleSize = FloatArray(PeakLive.FLAGS)
    /** A peg or a hold in the room: a small ledge that comes and goes with its anchor. */
    private class Peg(val anchor: Anchor, val prop: Prop, var size: Float) { var here = true; var swell = 1f }
    private val pegs = ArrayList<Peg>(); private val spare = ArrayList<Prop>(); private lateinit var pegMesh: MeshResource; private lateinit var promise: Prop

    private fun tent(): List<Job> {
        val all = ArrayList<Job>()
        all += model("tent_open", byTent) { tent = it }
        all += model("lantern", byTent) { lamp = it }; all += model("lantern_lit", null, extra = Scenery::rays, only = { it != "mound" }) { lampLit = it }
        return all
    }
    /** What is not seen before the rock has nearly risen ([PROPS]). */
    private fun props(): List<Job> {
        val all = ArrayList<Job>()
        all += model("hand_wood", byHand) { wooden = it }
        // As many loops as are left, bottom up, and the red tag when there are few. Wide and low, so that it never hides a climber.
        for (n in 1..LOOPS) for (tag in if (n <= 2) TAGS else NO_TAG)
            all += thing("rope_coil", null, { it.model(shed["rope_coil"], wide = 1.2f, high = 0.6f) { p -> if (p == "tag") tag else p.last().digitToInt() <= n } }) { coils.add(it) }
        fun many(name: String, draw: (Pen) -> Unit, use: (MeshResource) -> Unit) { all += Job(name, { b -> val p = Pen(b::quadC); p.scale(0.001f); draw(p) }, use = use) }
        many("pennant pole", { it.model(shed["pennant"]) { p -> p == "pole" }; PeakLive.bands(it, 78f, 1.6f) }) { m -> repeat(level.legs.size) { poles.add(prop(m)) } }
        many("peg ledge", { Scenery.peg(it); it.model(shed["tie_ring"]); it.push(); it.shift(0f, -10f, -20f); it.model(shed["peg"]); it.pop() }) { m -> pegMesh = m; repeat(3) { spare.add(prop(m)) }; promise = prop(m) }
        level.find?.let { f -> FINDS[f.what]?.let { all += model(it, byFind, lift = 0.5f, only = { p -> p != "mound" }) { p -> find = p }; if (shed[it].parts.any { p -> p.name == "mound" }) all += model(it, byFind, only = { p -> p == "mound" }) { p -> mound = p } } ?: Log.w(Kit.TAG, "peak: no model for the find '${f.what}'") }
        if (level.haul != null) { all += model("basket", byBasket) { basket = it }; all += model("pulley", byPulley, only = { it == "block" }) { block = it }
            // Baked about its own axle, which the model has 24 mm under the hook.
            all += thing("pulley wheel", byPulley, { it.shift(0f, AXLE, 0f); it.model(shed["pulley"]) { p -> p == "wheel" } }) { wheel = it }
            all += thing("gallows", byPulley, { Scenery.gallows(it, HOOK_UP, HOOK_OUT) }) { gallows = it }
        }
        return all
    }

    // ---- scenery

    private val suns = ArrayList<Prop>(); private var card: Prop? = null; private val clouds = ArrayList<Pair<Prop, P3>>(); private var bolt: Prop? = null; private var moon: Prop? = null; /** The storm's own dark sky. */ private var slate: Prop? = null
    private fun sunny(s: Sky) = s == Sky.Dawn || s == Sky.Noon || s == Sky.Dusk
    /** What sky number [i] is the first to bring. */
    private fun weather(i: Int): List<Job> {
        val all = ArrayList<Job>(); val sky = skies[i]
        if (sunny(sky) && (0 until i).none { sunny(skies[it]) }) for (p in arrayOf(Paint.YELLOW, Paint.ROPE, Paint.RED)) all += thing("sun $p", null, { it.scale(0.71f); it.shade = false; Scenery.sun(it, p) }) { suns.add(it) }
        if (sky == Sky.Night) all += thing("night card", null, { Scenery.card(it, mesh, true) }) { card = it }
        if (sky == Sky.Night) all += thing("moonlit edge", null, { Scenery.moonlit(it, mesh) }) { moon = it }
        if (sky == Sky.Storm) {
            all += thing("storm card", null, { Scenery.card(it, mesh, false) }) { slate = it }
            for ((n, p) in cloudsAt.withIndex()) all += thing("cloud $n", null, { Scenery.cloud(it, CLOUDS[n], n, n >= FAR_CLOUDS) }) { clouds.add(it to p) }
            all += thing("lightning", null, Scenery::lightning) { bolt = it }
        }
        return all
    }
    private fun cloudPlaces(): List<P3> {
        // Three far behind the ridge; the near ones hang over the mountain's shoulders, half a metre before those, clear of every ledge and of the last flag.
        val home = rockLevel!!.ledges.map { it.at }
        fun clear(x: Float, y: Float) = home.minOf { max(abs(it.x - x) - 0.17f, if (y > it.y) y - it.y - 0.19f else it.y - 0.02f - y - 0.09f) }
        val at = arrayListOf(P3(-0.34f, top * 0.92f, -0.255f), P3(0.36f, top * 1.00f, -0.260f), P3(0.02f, top * 1.13f, -0.265f))
        for (side in floatArrayOf(-1f, 1f)) (0 until 30).map { P3(side * (0.26f + 0.06f * (it % 5)), top * (0.80f + 0.08f * (it / 5)), 0.17f) }.maxByOrNull { min(clear(it.x, it.y), 0.02f) - 0.05f * abs(it.x) }?.let { if (clear(it.x, it.y) > 0f) at += it }
        return at
    }

    // ---- the frame

    private var fade = 1f; private var came = false
    /** Puts [p] at a place of the mountain's frame, turned with it by [more] beside, [size] times as big; [fade] draws all toward the foot. */
    private fun put(p: Prop, x: Float, y: Float, z: Float, size: Float, more: Float = 0f, turn: Quat? = null) {
        val c = cos(stand.yaw); val s = sin(stand.yaw)
        p.put(stand.foot.x + c * x + s * z, stand.foot.y + y, stand.foot.z - s * x + c * z, size * away, turn ?: if (p.out || size * away < 0.01f) null else yawQuat(stand.yaw + more))
    }
    /** The same on a ledge: [u] to its right as one looks at it, [v] out from the face, metres. */
    private fun on(p: Prop, a: Anchor, u: Float, v: Float, size: Float, up: Float = 0f, turn: Boolean = false) {
        val w = live.yawOf(a); val c = cos(w); val s = sin(w)
        val x = a.at.x + c * u + s * v - stand.foot.x; val z = a.at.z - s * u + c * v - stand.foot.z; val k = over(a.at.y + up)
        p.put(stand.foot.x + x, a.at.y + up + drop, stand.foot.z + z, size * k, if (p.out && !turn || size * k < 0.01f) null else yawQuat(w))
    }

    /** A thing at height [y] goes with the mountain, and is gone as its ledge comes to the ground: how big it still is. */
    private fun over(y: Float) = if (stand.on == Base.Wall) { if (going && !stay) ((line - Rise.EDGE * 0.3f - (y - stand.foot.y)) / 0.03f).coerceIn(0f, 1f) else 1f } else if (drop >= 0f || stay) 1f else
        // What hangs higher than the summit, as 8's pulley, would still stand over the ground when the rock has gone.
        ((y + drop - stand.foot.y) / 0.02f).coerceIn(0f, 1f) * if (going) (away / 0.12f).coerceIn(0f, 1f) else 1f

    /** Once a frame. [events] are this frame's, oldest first; [fade] 0..1 is the chapter coming in or going. */
    fun draw(run: Run, events: List<Event>, dt: Float, fade: Float) {
        if (meshes.gone) return // after Quit the kit still turns a few frames
        clock += dt; even = !even; if (Thrift.on && wood > 0f) wood = max(0f, wood - dt / 0.5f) else if (!Thrift.on) wood = 1f; val before = rise; if (!begun) ctx.scope.launch { finish(false) }
        // It comes by rising, not by growing from nothing as well: what stood there before it stands on. Only when it goes does it follow [fade].
        away = if (came) smooth(fade) else 1f; if (fade >= 1f) came = true
        rise += dt * if (quick) Rise.LONG / QUICK else 1f; if (!furnished) rise = min(rise, PROPS)
        // On a table or a cloud all sinks with the rock, whole; at a wall the rock goes back into it from the top down, and what stands on it goes with its layer.
        val wall = stand.on == Base.Wall; this.fade = 1f; line = if (going || away < 1f) Rise.lineAt(away, high) else Rise.line(rise, high)
        drop = if (wall) 0f else min(Rise.drop(rise, high), -(high + 0.01f) * (1f - away))
        if (away < 1f && !going) { going = true; stillBody?.move(PARKED); patchBody?.move(PARKED) }
        if (wall) moving.ceil = if (going) stand.foot.y + line - Rise.EDGE * 0.5f else -Slim.NONE
        if (!wall) { if (drop != sunk) { sunk = drop; val at = Vector3(0f, drop, 0f); movingBody?.move(at); party?.move(at) }; moving.floor = if (drop < 0f) stand.foot.y - drop else Slim.NONE }
        probe?.invoke(0); sky(run, dt); probe?.invoke(1); rock(run, dt, before); probe?.invoke(2); camp(run, dt); if (furnished) { anchors(run, dt); coil(run, dt); things(run, dt); probe?.invoke(3); weather(run, dt) }; longShadow(run, dt); probe?.invoke(4)
        val night = night(run, dt); shades(night); probe?.invoke(5); live.lap = probe
        moving.begin(); live.storm = skyNow == Sky.Storm; live.night = night
        if (skyNow != toned) { toned = skyNow; Gale.tones(skyNow, Looks.key(level), live.snow) }; live.leaving = going; live.drop = drop; live.wane = if (going) smooth((away / 0.4f).coerceIn(0f, 1f)) else 1f; live.left = if (homeward) Int.MAX_VALUE else if (crossed) Figure.HOB else 0
        meet(); eye = if (drop == 0f) ctx.eye else Vector3(ctx.eye.x, ctx.eye.y - drop, ctx.eye.z)
        if (guide == null && furnished && risen) { guide = Guide(root, meshes); live.guide = guide; live.teaches = { teaches(it) } }
        live.draw(moving.pen, run, events, dt, eye, this.fade, rise); probe?.invoke(6)
        send(night)
        tell(dt); probe?.invoke(7)
    }
    /** For a measurement on the PC only: called after each of [STEPS]. */
    internal var probe: ((Int) -> Unit)? = null

    /** Where the moving meshes hang; the eye from there. */
    private var sunk = 0f; private var eye = Vector3(0f, 0f, 0f); private var toned: Sky? = null; /** The beat: all else goes up in the even frames, the climbers in the odd ones. */ private var even = false
    /** How much is left of the trees behind the middle, which go under [Thrift]. */ private var wood = 1f
    private val spot = FloatArray(5); private val facing by lazy { yawQuat(stand.yaw) }
    /** The mountain itself: rising, its ledges swelling under a hand, its ice tipping and falling. */
    private fun rock(run: Run, dt: Float, before: Float) {
        for (i in rocks.indices) {
            val r = rocks[i]; val p = r.piece; Rise.sit(p, drop, if (stand.on == Base.Wall) 1f else Rise.ground(rise) * smooth(away * 4f), spot, Rise.hang(rise, away)); val x = spot[0]; var y = spot[1]; val z = spot[2]; var turn: Quat? = null; var k = spot[4]
            if (p.part == Part.Ledge) {
                val a = anchor(run, p.key)
                if (a != null) {
                    val hot = run.pull == null && run.hover?.let { it.target == com.jamesashley.expedition.sim.Target.Anchor && it.id == a.id } == true
                    r.swell += ((if (hot) 1.06f else 1f) - r.swell) * (dt / 0.07f).coerceAtMost(1f)
                    // Groan, then crack: it tips four degrees; at 1 its pieces fall instead ([PeakLive]), and it comes back when the ice has frozen again.
                    r.fallen = (r.fallen + (if (a.crack >= 1f) dt / 0.04f else -dt / 0.35f)).coerceIn(0f, 1f)
                    if (a.crack > 0f || r.fallen > 0f) { val lean = 0.07f * smooth((a.crack - 0.5f) * 4f) + 0.5f * r.fallen; if (r.lean != lean) { r.lean = lean; r.turn = yawQuat(stand.yaw) * Quat(X, lean) }; turn = r.turn; y -= 0.25f * r.fallen * r.fallen; k *= 1f - r.fallen }
                    k *= r.swell
                }
                if (turn != null) { put(r.coats[r.now]!!, x, y, z, k, turn = turn); r.tipped = true; continue }
                // Whole again: level once more.
                if (r.tipped) { r.tipped = false; turn = yawQuat(stand.yaw) }
            }
            if (p.part == Part.Pines && p.pivot.z < 0f) { if (wood <= 0f) { r.coats[r.now]!!.hide(); continue }; k *= smooth(wood) }
            val c = cos(stand.yaw); val s = sin(stand.yaw); val hot = r.swell; var deep = spot[3] * hot; var zz = z
            // Out of a wall: only its depth grows, from the wall's own face.
            if (stand.on == Base.Wall) { val q = Rise.out(line, p.lo); if (q == 0f) { r.coats[r.now]!!.hide(); continue }; deep *= q; zz = BACK + (z - BACK) * q }
            // The foot's snow spreads from the camp, where the player has just put the tent, not from the middle.
            val from = if (p.ground && !p.hang) 1f - spot[3] else 0f; val xx = x + campX * from; zz += campZ * from
            r.coats[r.now]!!.grow(stand.foot.x + c * xx + s * zz, stand.foot.y + y, stand.foot.z - s * xx + c * zz, spot[3] * hot, k, facing, deep)
        }
        if (stand.on == Base.Top) { val which = place(skyNow).coerceAtLeast(0); for (i in drifts.indices) if (i != which) drifts[i]?.hide(); val it = drifts[which]!!; val k = Rise.ground(rise) * smooth(away * 4f); val q = max(if (rise < Rise.LONG) 1f - smooth((rise - 1.7f) / 0.5f) else 0f, if (going) smooth((1f - away) * 3f) else 0f); if (q > 0.02f && k > 0.02f) spread(it, k, q) else it.hide() }
        if (stand.on == Base.Top) { val i = place(skyNow).coerceAtLeast(0); if (i != shadowOn && sweep >= 0.5f) { shadows[shadowOn]?.hide(); thins[shadowOn]?.hide(); shadowOn = i }; val k = Rise.ground(rise) * smooth(away * 4f)
            val few = thins[shadowOn]; val it = if (Thrift.step == 1 && few != null) few else if (Thrift.step < Thrift.MOST) shadows[shadowOn] else null
            if (it !== few) few?.hide(); if (it !== shadows[shadowOn]) shadows[shadowOn]?.hide(); if (it != null) spread(it, k, 1f) }
        // Snow is thrown up where the rock breaks through.
        if (drop < -0.02f && (rise > 0.35f || going) && (clock * 14f).toInt() != ((clock - dt) * 14f).toInt()) { val n = (clock * 14f).toInt(); val a = n * 2.399f; val w = PeakLive.toRoot(P3(cos(a) * 0.26f, 0f, 0.03f + sin(a) * 0.13f), stand); live.scraps.puff(w.x, w.y + 0.012f - drop, w.z, 3, 0.16f, Paint.SNOW) }
    }
    /** [it], made about the foot's middle, [k] of its size, with the camp's place fixed. */
    private fun spread(it: Prop, k: Float, high: Float) { val c = cos(stand.yaw); val s = sin(stand.yaw); val x = campX * (1f - k); val z = campZ * (1f - k); it.grow(stand.foot.x + c * x + s * z, stand.foot.y, stand.foot.z - s * x + c * z, k, high, facing) }
    private val campX get() = rockLevel?.camp?.at?.x ?: 0f; private val campZ get() = rockLevel?.camp?.at?.z ?: 0f
    private fun anchor(run: Run, key: String): Anchor? { for (i in run.anchors.indices) if (run.anchors[i].key == key) return run.anchors[i]; return null }

    // ---- skies

    private fun place(s: Sky): Int { for (i in skies.indices) if (skies[i] == s) return i; return -1 }

    private var skyNow = Sky.Dawn; private val tint = FloatArray(3)
    private lateinit var front: Front; private var sweep = 1f; /** Seconds until the line of a new sky starts. */ private var dawdle = 0f; /** How long it has been night, seconds. */ private var dark0 = 0f; private val tintFrom = FloatArray(3) { 1f }; private val tintTo = FloatArray(3) { 1f }
    /** The tint of a thing at height [y]: the new sky's where its [front] has been. */
    private fun tintAt(y: Float, to: FloatArray) { val l = if (::front.isInitialized) front.at(y - stand.foot.y) else 1f; for (q in 0..2) to[q] = tintFrom[q] + (tintTo[q] - tintFrom[q]) * l }
    /** The sky this moment asks for: the level's, or that of the last leg that brought its own. */
    private fun skyOf(run: Run): Sky { var s = level.sky; for (i in 0..run.leg.coerceAtMost(level.legs.size - 1)) level.legs[i].sky?.let { s = it }; return s }
    private fun paintSky(s: Sky) { if (::front.isInitialized) front.stop(); sweep = 1f; Tint.props(s).copyInto(tintTo); tintTo.copyInto(tintFrom); shine(s); shades(false) }

    /** Turns the light on the figures to where the sky's comes from. */
    private fun shine(s: Sky) { val l = Tones.toward(s); val c = cos(stand.yaw); val n = sin(stand.yaw); figures?.light?.from(c * l.x + n * l.z, l.y, -n * l.x + c * l.z) }

    /**
     * A new sky comes as a line over the mountain ([Front]): the light of a morning slowly, from the summit down to the camp;
     * the night from the foot up. The day's end climbs the same way in the last third of the clock.
     */
    private fun sky(run: Run, dt: Float) {
        // One whose coat is not there yet is waited for; the climb goes on under the old one.
        var want = skyOf(run); if (place(want) >= ready) { hurry = true; want = skyNow }
        if (want != skyNow) { skyNow = want; sweep = 0f; dawdle = FIRST; for (i in rocks.indices) rocks[i].from = -1; tintTo.copyInto(tintFrom); Tint.props(want).copyInto(tintTo); shine(want) }
        // First something is seen to bring it ([weather]), then the line starts.
        if (dawdle > 0f) { dawdle -= dt; front.set(skies.indexOf(skyNow), skyNow, 0f); return }
        if (sweep < 1f) {
            sweep = min(1f, sweep + dt / if (skyNow == Sky.Dawn) DAWN else SWEEP)
            // Slowly over the summit, where everybody stands, then faster.
            front.set(skies.indexOf(skyNow), skyNow, if (skyNow == Sky.Dawn) sweep * (0.45f + 0.55f * sweep) else sweep)
        } else if (level.day > 0f && skyNow != Sky.Night && skyNow != Sky.Storm && place(Sky.Dusk) in 0 until ready) {
            val late = ((0.40f - run.daylight) / 0.35f).coerceIn(0f, 1f)
            if (late > 0f && skyNow != Sky.Dusk) { Tint.props(skyNow).copyInto(tintFrom); Tint.props(Sky.Dusk).copyInto(tintTo); front.set(skies.indexOf(Sky.Dusk), Sky.Dusk, late) } else return
        } else return
        if (sweep >= 1f && !front.on && front.lost > 0) Log.w(Kit.TAG, "peak: the line to $skyNow had no room for ${front.lost} triangles in all")
        for (i in rocks.indices) {
            val r = rocks[i]; val past = front.past(r.lo, r.hi); if (past) r.from = -1
            // In the frames in which the line is sent, or a piece would stand for one frame in neither light.
            if ((even || !front.on) && r.now != front.to && (past || front.at(r.mid) >= 0.5f)) { if (!past) r.from = r.now; r.coats[r.now]!!.hide(); r.now = front.to }
        }
    }
    /** What the line has already changed of the pieces it is crossing. */
    private fun crossing(p: Slim) { 
        if (rise < Rise.LONG) return
        front.eye(ctx.eye.x, ctx.eye.y, ctx.eye.z)
        for (i in rocks.indices) { val r = rocks[i]; if (r.fallen > 0f || r.tipped || wood < 1f && r.piece.part == Part.Pines && r.piece.pivot.z < 0f) continue; if (r.from >= 0) front.draw(p, r.piece, r.from, true) else if (r.now != front.to && !front.ahead(r.lo, r.hi)) front.draw(p, r.piece, r.now, false) }
    }

    /** How far to a side the paper sun stands: as near as it can without hiding behind the rock, metres. */
    private var sunRight = 0.27f; private var sunLeft = 0.27f; private var upRight = 0f; private var upLeft = 0f
    /** The level in the mountain's own frame. */
    private var rockLevel: Level? = null
    private fun sunPlace(way: Float): Float {
        var best = 0.27f; var least = 8f; val y = top * 0.72f + 0.26f; val goal = rockLevel?.let { l -> l.legs.lastOrNull { it.flag }?.let { g -> l.ledges.firstOrNull { it.key == g.goal }?.at } }
        for (i in 0..8) {
            val x = 0.27f + 0.05f * i; var high = 0f
            // Nor behind the goal's flag and those who will cheer under it, whichever way it flies.
            if (goal != null && abs(goal.x * 1.16f - way * x) < 0.20f) high = 9f
            // The rock stands before it, so its outline is met a sixth nearer to the middle, as the chair sees it.
            for (k in 0 until mesh.count * 3) if (abs(mesh.pos[k * 3] * 1.16f - way * x) < 0.075f) high = max(high, SEAT_Y + (mesh.pos[k * 3 + 1] - SEAT_Y) * 1.16f)
            if (high < y - 0.05f) return x; if (high < least) { least = high; best = x }
        }
        // No side is free: over the skyline.
        val up = (least + 0.09f - y).coerceIn(0f, 0.15f); if (way > 0f) upRight = up else upLeft = up
        return best
    }

    // ---- the shadow over the table

    private var litter: Litter? = null
    private var umbras: List<Umbra> = emptyList(); private var umbra: Umbra? = null; private var sheet: Solids? = null; private var sheetBody: Entity? = null
    private val sheer = meshes.keep(Contact.sheer())
    /** Seconds this sky's morning has lasted; how much of the shadow is there, as drawn and as it was sent; how long it was when sent; frames it is still owed, and until the next look. */
    private var dawned = 0f; private var shed1 = 0f; private var shedAt = -1f; private var cast1 = -1f; private var due1 = 0; private var wait1 = 0f; private var redone = 0; private var told = false
    /** How far a morning's sun has climbed, 0..1: slowly where the day begins with it, sooner where it comes at the end of a climb. */
    private fun morning() = smooth(dawned / if (level.sky == Sky.Dawn) Umbra.MORNING else Umbra.MORNING * 0.35f)
    /** On a real table, under a sun, and never in the lighter setting. The sheet is written four times a second at most. */
    private fun longShadow(run: Run, dt: Float) {
        val now = if (skyNow != Sky.Dusk && front.on && front.to in skies.indices && skies[front.to] == Sky.Dusk) Sky.Dusk else skyNow
        if (skyNow == Sky.Dawn && rise > 2f && dawdle <= 0f) dawned += dt
        val s = sheet ?: return; if (umbras.isEmpty()) return
        val wanted = if (Thrift.on || going) null else { var u: Umbra? = null; for (i in umbras.indices) if (umbras[i].sky == now) u = umbras[i]; u }
        // Another light throws another shadow: the old one pales first.
        if (wanted === umbra && wanted != null) shed1 = min(1f, shed1 + dt / 1.2f) else { shed1 = max(0f, shed1 - dt / 0.6f); if (shed1 == 0f && umbra !== wanted) { umbra = wanted; cast1 = -1f } }
        if (abs(shed1 - shedAt) > 0.004f) { if (shedAt <= 0f && shed1 > 0f) sheetBody?.move(Vector3(0f, 0f, 0f)); if (shed1 == 0f) sheetBody?.move(PARKED); shedAt = shed1; sheer.setOpacity(Umbra.THIN * smooth(shed1)) }
        val u = umbra ?: return; val base = Umbra.usual(u.sky); val low = if (u.sky == Sky.Dawn) 1f - morning() else if (level.day > 0f) 1f - run.daylight else 0f
        val long = (base + (Umbra.LONGEST - base) * low) * (1f + drop / high).coerceIn(0f, 1f); wait1 -= dt
        if (wait1 <= 0f && abs(long - cast1) > 0.004f) { cast1 = long; wait1 = if (rise < Rise.LONG) 0f else 0.25f; due1 = SENDS; redone++; if (!told && long > 0.05f) { told = true; Log.i(Kit.TAG, "peak: long shadow first made: ${u.sky}, %.2f m long, at most %.0f%% dark".format(long, 100f * Umbra.THIN)) } }
        if (due1 > 0 && even) { val pen = s.pen; s.begin(); pen.reset(); pen.frame(stand.foot.x, stand.foot.y, stand.foot.z, sin(stand.yaw), cos(stand.yaw), 1f); pen.shade = false; u.draw(pen, cast1); if (s.go()) { due1--; shadeSent = s.sent } }
    }

    /** What the sky brings: the paper sun, the night card, the storm's clouds and its lightning. Each grows from behind the ridge. */
    private val shown = FloatArray(3); private var sunBy: Sky? = null; private var sunFrom = P3.ZERO
    private fun weather(run: Run, dt: Float) {
        for (i in 0..2) { val on = rise > 2f && when (i) { 0 -> skyNow != Sky.Night && skyNow != Sky.Storm; 1 -> skyNow == Sky.Night; else -> skyNow == Sky.Storm }; shown[i] = (shown[i] + (if (on && !going) dt else -dt) / 0.7f).coerceIn(0f, 1f) }
        val back = if (stand.on == Base.Wall) -0.12f else -0.27f
        if (suns.size == 3) {
            // It stands on the light's side, and with a clock it sinks behind the ridge and reddens.
            val low = if (level.day > 0f) run.daylight else 1f; val which = if (low < 0.12f) 2 else if (low < 0.35f) 1 else 0
            for (i in suns.indices) if (i != which) suns[i].hide()
            val by = if (skyNow == Sky.Night || skyNow == Sky.Storm) level.sky else skyNow; if (by != sunBy) { sunBy = by; sunFrom = Tones.toward(by) }; val l = sunFrom; val x = if (l.x >= 0f) sunRight else -sunLeft
            val up = if (skyNow == Sky.Dawn) smooth(1f - dawdle / FIRST) else if (shown[0] < 1f && !sunny(skyNow)) shown[0] else 1f
            val climb = if (by == Sky.Dawn) 0.72f + 0.28f * morning() else 1f; val rest = top * 0.72f + (if (l.x >= 0f) upRight else upLeft) + 0.26f * (0.35f + 0.65f * low)
            live.sun(stand, x, rest * (0.55f + 0.45f * up) * climb, back + 0.02f, shown[0] > 0f)
            put(suns[which], x, rest * (0.55f + 0.45f * up) * climb, back + 0.02f, Rise.pop(shown[0]) * (1f - live.praise))
        }
        moon?.let { put(it, 0f, 0f, 0f, if (shown[1] >= 1f && !going) 1f else 0f) }
        card?.let { put(it, 0f, 0f, back, Rise.pop(shown[1], 0.03f)) }; slate?.let { put(it, 0f, 0f, back - 0.006f, Rise.pop(shown[2], 0.03f)) }
        // They close in from both sides, and part to them.
        for (i in clouds.indices) { val (p, at) = clouds[i]; val gone = 1f - smooth(shown[2]); put(p, at.x + (if (i < FAR_CLOUDS) 0.010f else 0.030f) * sin(clock * 0.25f + i * 2f) + (if (at.x < 0f) -0.34f else 0.34f) * gone, at.y, at.z, smooth(shown[2] * 2.5f)) }
        bolt?.let { val t = clock % 23f; put(it, 0.36f, top * 1.08f - 0.20f, -0.23f, if (shown[2] >= 1f && t > 20f && t < 20.25f) 1f else 0f) }
    }

    // ---- what stands on the ledges

    private fun camp(run: Run, dt: Float) {
        val a = run.anchors.firstOrNull() ?: return; tentAt = a.at
        // The tent has stood since it was put down (CampView): the rock lifts it.
        val up = if (risen) 0f else max(a.at.y - stand.foot.y + drop, if (stand.on == Base.Cloud) Bank.CAMP else 0f) - (a.at.y - stand.foot.y) - drop
        stay = !going; on(tent, a, TENT_U, TENT_V, 1f, up = up)
        val night = skyNow == Sky.Night || level.day > 0f && run.daylight < 0.2f; 
        (if (night) lamp else lampLit).hide(); on(if (night) lampLit else lamp, a, LAMP_U, LAMP_V, 1f, up = up); stay = false
        // The leg's flags, each behind its ledge's middle.
        if (furnished) for (i in run.anchors.indices) {
            val f = run.anchors[i]; val g = live.flagOf(f); if (g <= 0) continue; val n = (g - 1).coerceIn(0, poles.size - 1)
            poleSize[n] = (poleSize[n] + if (rise > 2.6f) dt / 0.35f else 0f).coerceAtMost(1f)
            on(poles[n], f, 0f, PeakLive.POLE_Z * 0.001f, Rise.pop(poleSize[n]) * if (g == live.goal) PeakLive.GOAL else 1f)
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
        promise.put(at.at.x, at.at.y, at.at.z, (0.62f + 0.05f * sin(clock * 7f)) * away, yawQuat(yaw))
    }
    private var promised = false

    /** The coil shows the rope left, and hops when a loop goes; a new coil grows on its own ledge after the old one has shrunk away. */
    private fun coil(run: Run, dt: Float) {
        val moved = coilOn != null && coilOn?.id != run.coilOn.id
        coilSize = (coilSize + (if (moved) -dt else if (rise > 2.4f) dt else 0f) / 0.3f).coerceIn(0f, 1f)
        if (coilOn == null || moved && coilSize <= 0f) { coilOn = run.coilOn; coilSize = 0f }
        val a = coilOn ?: return
        val n = if (moved) coilShown else loops(run.meter - run.reel, run.coil)
        if (n != coilShown) { if (coilShown in coils.indices) coils[coilShown].hide(); coilShown = n; coilHop = 1f }
        coilHop = max(0f, coilHop - dt / 0.22f); if (n !in coils.indices) return
        val camp = a.kind == AnchorKind.Camp
        on(coils[n], a, if (camp) COIL_U else -0.050f, COIL_V, Rise.pop(coilSize, 0.10f) * (1f + 0.16f * coilHop), up = 0.010f * sin(3.14f * coilHop))
    }

    /** Two seconds of light on what they found, while they hold it up at the top; on 8 that is Hob himself. */
    private fun honour() {
        val s = cast.scene; val h = cast.held; val calls = cast.hailT; val hob = s == 8 || calls >= 0f; val k = if (going) 0f else if (calls >= 0f) Praise.at(calls + Praise.FROM) else if (s == 0 || !h.on && !hob) 0f else Praise.at(cast.sceneT); live.praise = k
        if (k > 0f) { if (hob) { val f = cast.figures[Figure.HOB]; live.praised(f.x, f.y + 0.020f, f.z, 1.3f, true) } else { val m = cast.shown; if (m != null) live.praised(m.x, m.y + 0.008f, m.z, if (h.size < 0.1f) LARGE else h.size, false) else live.praised(h.x, h.y + 0.012f, h.z, h.size, false) } }
        val d = 1f - Praise.BACK * k; if (abs(d - landAt) > 0.004f || d == 1f && landAt != 1f) { landAt = d; land.setBaseColor(Color4(d, d, d, 1f)) }
    }

    private fun things(run: Run, dt: Float) {
        honour()
        find?.let { p ->
            val a = level.find?.let { anchor(run, it.ledge) }
            if (a != null && (a.planted || a.flag == 0 && run.phase == Phase.Done)) foundSize = (foundSize + dt / 0.4f).coerceAtMost(1f)
            if (a == null || !cast.held.on) findAt = a?.at; if (a != null) { val k = Rise.pop(foundSize, 0.10f); mound?.let { on(it, a, cast.findU, cast.findV, k) }; val h = cast.held
                if (h.on) { p.put(h.x, h.y + drop, h.z, k * h.size * over(h.y), if (h.tip == 0f && h.turn == 0f) yawQuat(h.yaw) else yawQuat(h.yaw) * Quat(Z, h.turn) * Quat(X, h.tip)); val m = cast.shown; if (m != null) findAt = m else if (findAt.let { f -> f == null || abs(f.x - h.x) + abs(f.y - h.y) + abs(f.z - h.z) > 0.002f }) findAt = P3(h.x, h.y, h.z) } else on(p, a, cast.findU, cast.findV, k) }
        }
        val b = if (level.haul != null) run.basket else null; live.basket = b
        if (b != null) {
            val y = stand.yaw; val k = Rise.things(rise) * over(b.pulley.y); val kb = Rise.things(rise) * over(b.at.y); basketAt = b.at; pulleyAt = b.pulley
            basket?.put(b.at.x, b.at.y + drop, b.at.z, kb, basket?.let { if (it.out) null else yawQuat(y) }); block?.put(b.pulley.x, b.pulley.y + drop, b.pulley.z, k, block?.let { if (it.out) null else yawQuat(y) })
            // Rope over a wheel of 12 mm: it turns by what goes over it.
            val far = b.pulley.y - b.at.y; wheelTurn = -far / 0.011f
            wheel?.let { w -> val on = !w.out || wheelTurn != wheelAt; wheelAt = wheelTurn; w.put(b.pulley.x, b.pulley.y + drop - 0.001f * AXLE * k, b.pulley.z, k, if (on && k >= 0.01f) yawQuat(y) * Quat(Z, wheelTurn % TAU) else null) }
        }
        level.haul?.let { u -> anchor(run, u.top)?.let { a -> gallows?.let { on(it, a, 0f, 0f, Rise.things(rise)) } } }
        val h = run.palm
        if (h != null && h.wooden) { val d = ctx.eye; handAt = h.at; wooden.put(h.at.x, h.at.y + drop, h.at.z, over(h.at.y), yawQuat(atan2(d.x - h.at.x, d.z - h.at.z))) } else wooden.hide()
    }

    // ---- night

    private val litBy = PeakLive.Light { x, y, z -> pool?.lit(x, y, z) ?: 1f }
    /** What the party sees of the player ([com.jamesashley.expedition.figure.Player]): fingertips, thumbs, the way the hands lie, the look. For the eye only; the rules hear nothing of it. */
    private fun meet() {
        val p = cast.player; p.none(); if (going || drop < 0f) return
        for (k in 0..1) { val h = ctx.poses[k]; if (!h.tracked) continue
            h.indexTip?.let { p.tip(k, it.x, it.y, it.z, ctx.pinches[k]?.closed == true) }; h.thumbTip?.let { val w = h.wrist; p.thumb(k, w.x + (it.x - w.x) * 0.72f, w.y + (it.y - w.y) * 0.72f, w.z + (it.z - w.z) * 0.72f) }
            val f = h.forward; p.ahead(k, f.x, f.y, f.z) }
        val l = ctx.look; p.look(l.x, l.y, l.z)
    }

    private val beam = FloatArray(4)
    /** Moves the lantern's pool; false when it is not night. */
    private fun night(run: Run, dt: Float): Boolean {
        val p = pool ?: return false; val on = skyNow == Sky.Night && risen && !going
        p.power = smooth((sweep - 0.7f) / 0.3f)
        if (on) live.lit = litBy
        if (!on) { if (skyNow != Sky.Night) dark0 = 0f; return false }
        val l = run.lantern; val ex = l?.eye?.x ?: ctx.eye.x; val ey = l?.eye?.y ?: ctx.eye.y; val ez = l?.eye?.z ?: ctx.eye.z; var lx = l?.look?.x ?: ctx.look.x; var ly = l?.look?.y ?: ctx.look.y; var lz = l?.look?.z ?: ctx.look.z
        // The first seconds of a night it lies on the party, then it glides to where the player looks, and one sees that it follows.
        if (dark0 < PARTY + 1f) { if (rise >= Rise.LONG) dark0 += dt; var x = 0f; var y = 0f; var z = 0f; var n = 0
            for (i in cast.figures.indices) { val f = cast.figures[i]; if (f.visible) { x += f.x; y += f.y; z += f.z; n++ } }
            val at = if (n > 0) P3(x / n, y / n, z / n) else tentAt; if (at != null) { val k = smooth(dark0 - PARTY); val v = ((at - P3(ex, ey, ez)).unit() * (1f - k) + P3(lx, ly, lz) * k).unit(); lx = v.x; ly = v.y; lz = v.z } }
        p.aim(ex, ey, ez, lx, ly, lz, l?.wide ?: WIDE, dt)
        p.spot(beam); live.beam(ex, ey, ez, beam)
        return true
    }

    /** Tent and props in the sky's tint, or as much in the lantern's as they stand in its pool: each at its own middle. */
    private fun shades(night: Boolean) {
        val p = if (night) pool else null
        byTent.light(if (p == null) 0f else tentAt?.let { p.lit(it.x, it.y + 0.02f, it.z) } ?: 0f, tentAt?.y ?: stand.foot.y)
        byFind.light(if (p == null) 0f else findAt?.let { p.lit(it.x, it.y + 0.01f, it.z) } ?: 0f, findAt?.y ?: stand.foot.y)
        byBasket.light(if (p == null) 0f else basketAt?.let { p.lit(it.x, it.y + 0.02f, it.z) } ?: 0f, basketAt?.y ?: stand.foot.y)
        byPulley.light(if (p == null) 0f else pulleyAt?.let { p.lit(it.x, it.y, it.z) } ?: 0f, pulleyAt?.y ?: stand.foot.y)
        byHand.light(if (p == null) 0f else handAt?.let { p.lit(it.x, it.y, it.z) } ?: 0f, handAt?.y ?: stand.foot.y)
    }
    private var tentAt: P3? = null; private var findAt: P3? = null; private var basketAt: P3? = null; private var pulleyAt: P3? = null; private var handAt: P3? = null

    // ---- the photograph

    /**
     * The party's photograph for the result card, 5 to 3: those who reached the last flag, round it, with what they found,
     * under this expedition's sky ([Darkroom]). Null when the run was lost or nobody is up there: the card then keeps its
     * wood-cut. Call it once, on the main thread, when [run] has its [result]; the work is done on another.
     */
    suspend fun photograph(run: Run, result: Result): Bitmap? {
        if (result.dusk || result.count == 0 || meshes.gone) return null
        val rigs = cast.figures.map { it.rig }; cast.dress(); val marks = cast.figures.map { it.worn }; val there = result.there.copyOf(); val sky = skyNow; val pole = shed["pennant"]
        val thing = level.find?.takeIf { f -> anchor(run, f.ledge)?.let { it.planted || it.flag == 0 } == true }?.let { FINDS[it.what] }?.let { shed[it] }
        return withContext(Dispatchers.Default) {
            val t0 = System.nanoTime(); val px = Darkroom.develop(rigs, there, sky, pole, thing, Looks.key(level), worn = marks)
            Log.i(Kit.TAG, "peak: photograph of ${there.count { it }} under $sky, find ${thing != null}, ${(System.nanoTime() - t0) / 1000000} ms")
            Bitmap.createBitmap(px, Darkroom.W, Darkroom.H, Bitmap.Config.ARGB_8888)
        }
    }

    // ---- uploads

    private inline fun timed(send: () -> Boolean): Boolean { val t = System.nanoTime(); val ok = send(); uploadNs += System.nanoTime() - t; return ok }
    private var drawn = 0; private var toSend = 0; private var dark = 0; /** Uploads the resting lantern still owes. */ private var owed = 0
    private var worst = 0; private var tellClock = 0f

    /**
     * A change to the still ropes must be sent four times (ADR-0003), and a send may be refused: those go in the even
     * frames beside the moving mesh, never with the climbers, and are owed until they were accepted.
     */
    private var unseen = 0
    /** The six have left on the long rope (play/Passage.kt) and are drawn there; Hob stays. */
    var crossed = false
    /** All seven are on the rope home ([com.jamesashley.expedition.play.HomewardView] draws them), or have come home. */
    var homeward = false
    /** Bytes given to the renderer in the last frame. */
    var gave = 0; private set
    private fun here(g: com.jamesashley.expedition.figure.Figure) = g.visible && !homeward && !(crossed && g.id < Figure.HOB)
    private fun send(night: Boolean) {
        var bytes = 0; frames++
        if (live.cords.changes != drawn) { drawn = live.cords.changes; still.begin(); live.cords.settled(still.pen, STILL); toSend = SENDS }
        // Before the party is there its mesh is sent empty a few times and then not at all: the camp's own six are still being sent.
        var any = false; for (i in cast.figures.indices) if (here(cast.figures[i])) any = true; if (any) unseen = 0
        // The climbers have one frame and all else the next. When a body goes further than the eye forgives they go in every frame, but beside ropes that have just come to rest only the fastest.
        val party = figures; val mine = !even || stir.seen(cast.figures, eye) > (if (Thrift.on) Stir.FEWER else Stir.STEP) * (if (toSend > 0) 3f else 1f)
        if (mine && party != null && unseen <= SENDS + 1 && Hold.open()) {
            party.begin(eye); for (i in cast.figures.indices) { val g = cast.figures[i]; if ((crossed || homeward) && !here(g)) continue; if (drop >= 0f && !going || stand.on == Base.Wall && g.y < moving.ceil || drop < 0f && g.y + drop > stand.foot.y - 0.004f) party.add(g) }
            val ok = party.end(); uploadNs += party.callNs
            if (ok) { stir.keep(cast.figures); if (!any) unseen++ }; bytes += note(0, party.bytes)
        }
        if (even || drop < 0f || going || live.quick) { timed { moving.send() }; bytes += note(1, moving.sent) }
        if (even && toSend > 0) { if (timed { still.send() }) { toSend--; if (toSend == 0) { live.cords.shown(); if (!going) stillBody?.move(Vector3(0f, 0f, 0f)) } }; bytes += note(2, still.sent) }
        patch?.let { p ->
            // After the last of the night it is sent empty until every buffer has forgotten it.
            val lit = night || front.on
            if (lit) dark = SENDS + 1
            // The lantern's light goes when it or the eye has moved, the line between two skies and what changes with it ([sky]) while it runs.
            if (night && !front.on && sweep >= 1f) { if (pool?.stirred() == true) owed = SENDS } else owed = SENDS
            if (even && dark > 0 && owed > 0) { p.begin(); if (night && sweep > 0.7f) pool?.draw(p, fade); if (front.on && !going) crossing(p); if (timed { p.send() }) { owed--; if (!lit) dark-- }; bytes += note(3, p.sent) }
        }
        // Only the autoplay has these: no player ever pays for them.
        if (even) hands?.let { h ->
            h.begin(); if (ctx.faking) { h.pen.eye(ctx.eye); for (i in 0..1) if (ctx.fake[i] != null) Mitts.hand(h.pen, ctx.jointPos, i) }
            timed { h.send() }; bytes += note(4, h.sent)
        }
        bytes += note(5, shadeSent); shadeSent = 0
        worst = max(worst, bytes); total += bytes; gave = bytes
    }
    private val stir = Stir(); private var frames = 0; private var total = 0L; private var shadeSent = 0
    private val calls = IntArray(MESHES.size); private val load = LongArray(MESHES.size)
    private fun note(i: Int, bytes: Int): Int { if (bytes > 0) { calls[i]++; load[i] += bytes }; return bytes }

    private fun tell(dt: Float) {
        tellClock += dt; if (tellClock < 10f) return
        Log.i(Kit.TAG, "peak: worst upload ${worst / 1024} KB a frame, now ${moving.count} moving, ${still.count} still, ${patch?.count ?: 0} pool quads, ${moving.lost + still.lost + (figures?.lost ?: 0)} lost; sky $skyNow, ${pegs.size} pegs")
        val n = max(1, frames)
        Log.i(Kit.TAG, "peak: sent in $n frames: " + MESHES.indices.filter { calls[it] > 0 }.joinToString { "${MESHES[it]} ${calls[it]} times ${load[it] / calls[it] / 1024} KB" } + "; a frame %.2f uploads, ${total / n / 1024} KB; ${Hold.blocks} waited over 100 ms so far".format(calls.sum() / n.toFloat()))
        if (sheet != null) Log.i(Kit.TAG, "peak: long shadow ${if (shed1 > 0f) "%.2f m long, %.0f%% dark".format(cast1, 100f * Umbra.THIN * smooth(shed1)) else "not there"}, rewritten $redone times, sent ${calls[5]} times, ${load[5] / 1024} KB in ${tellClock.toInt()} s")
        tellClock = 0f; worst = 0; frames = 0; total = 0L; redone = 0; calls.fill(0); load.fill(0L)
    }

    /** Takes everything off the scene and frees it. */
    fun dispose() { pegs.clear(); rocks.clear(); meshes.close(root); figures?.close() }

    companion object {
        private val MESHES = arrayOf("party", "live", "still ropes", "pool", "test hands", "long shadow")
        internal val STEPS = arrayOf("start", "sky", "rock", "camp and things", "weather", "light", "live", "sending", "the party's own")
        /** The place in the coils' list: 1, 1 tagged, 2, 2 tagged, 3 .. [LOOPS]; -1 for none. A full coil shows a loop a decimetre, six at most. */
        internal fun loops(meter: Float, coil: Float): Int {
            if (coil <= 0f || meter <= 0.02f) return -1
            val full = ceil(coil / 0.10f - 0.01f).toInt().coerceIn(1, LOOPS); val n = ceil(full * meter / coil - 0.02f).toInt().coerceIn(1, full)
            return if (n > 2) n + 1 else (n - 1) * 2 + if (n < full) 1 else 0
        }
        private const val LOOPS = 6
        /** The light's size where what they lift is not the find as it lay (figure/Plays.kt, COIL, SKI). */ private const val LARGE = 1.6f
        private val TAGS = booleanArrayOf(false, true); private val NO_TAG = booleanArrayOf(false)
        /** The model of each thing a level can hide. */
        internal val FINDS = mapOf("mitten" to "mitten", "campfire" to "campfire_cold", "rope end" to "rope_cut", "lantern" to "lantern_lit", "ski" to "ski_broken")
        /** The wall behind a mountain that hangs on one, metres before the foot. */
        private const val BACK = -com.jamesashley.expedition.terrain.Shape.BACK
        private val X = Vector3(1f, 0f, 0f); private val Z = Vector3(0f, 0f, 1f)
        /** Quads a mesh, 64 bytes each ([Slim]), as the figures have. */
        /** Millimetres: the wheel under the pulley's hook; the hook over a ledge and before its middle (sim/Hoist.kt: HIGH, AWAY). */
        private const val AXLE = 24f; private const val HOOK_UP = 130f; private const val HOOK_OUT = 85f
        /** The chair's eye over the foot, metres. */ private const val SEAT_Y = 0.45f
        private const val CAP = 1150; const val STILL = 1000; private const val FIGURES = 3400; private const val POOL = 800; /** The same with a line between two skies in it. */ private const val FRONT = 1200; private const val HAND_CAP = 400; private const val QUAD = 64; /** The same of a baked mesh. */ private const val BAKED = 176
        /** The storm's clouds, mm wide: three behind, two before. */ private val CLOUDS = floatArrayOf(400f, 370f, 430f, 230f, 210f); private const val FAR_CLOUDS = 3
        /** What brings a new sky is seen this long before the line starts; how long the light lies on the party first, seconds. */ private const val FIRST = 0.9f; private const val PARTY = 3f
        /** The shadow at the foot: directions, its middle and how far it reaches, metres. */ private const val ROUND = 72; private const val FOOT_Z = 0.03f; private const val SOFT = 0.075f
        /** Seconds into the rise at which the props are needed. */ private const val PROPS = 1.95f
        /** Milliseconds between two meshes that are made during a climb. */ private const val APART = 45L
        private const val SENDS = 4; private const val QUICK = 1.2f; /** How long a new sky takes, and a morning, seconds. */ private const val SWEEP = 2.2f; private const val DAWN = 4.5f; private const val WIDE = 6f
        /** The tent stands at the left and back of the camp, its lamp beside the door; the coil has the right. */
        internal const val TENT_U = -0.040f; internal const val TENT_V = -0.032f; private const val LAMP_U = 0.004f; private const val LAMP_V = 0.008f
        /** The coil lies at the back edge, behind the party. */
        private const val COIL_U = 0.062f; private const val COIL_V = -0.036f
    }
}
