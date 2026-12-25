package com.jamesashley.expedition.view

import android.util.Log
import com.jamesashley.expedition.figure.Crew
import com.jamesashley.expedition.figure.Figure
import com.jamesashley.expedition.figure.Perch
import com.jamesashley.expedition.figure.Scouts
import com.jamesashley.expedition.figure.sdk.Models
import com.jamesashley.expedition.figure.sdk.OneMesh
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.kit.scene.Solids
import com.jamesashley.expedition.kit.scene.TAU
import com.jamesashley.expedition.kit.scene.flat
import com.jamesashley.expedition.kit.scene.place
import com.jamesashley.expedition.kit.scene.smooth
import com.jamesashley.expedition.kit.scene.yawQuat
import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.sim.LedgeSpec
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Sky
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.terrain.Tones
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * The folded tent in the player's hand, and at the place it would be put down a drawing that says without words "here will
 * stand a mountain": the ring of its foot (cut straight at a wall, a bank of cloud on nothing), the dashed outline of
 * its height, and an arrow at its front, where the camp and the player will be. Reads play/CampPlacer.kt's values.
 * Put down, the tent hops to where the camp will be, unfolds, and lives there until its mountain is ready.
 */
class CampView(private val ctx: SceneContext, private val root: Entity) {
    private val meshes = Meshes()
    private val mat = meshes.keep(flat())
    private lateinit var folded: Prop; private lateinit var half: Prop
    private lateinit var tentOpen: Prop; private lateinit var lamp: Prop; private lateinit var bank: Prop; private val scraps = Scraps(24)
    /** What each of the six wears for good, by climber id; may be set before [build]. Example: `view.worn = { lives.worn(it) }`. */
    var worn: (Int) -> com.jamesashley.expedition.figure.Worn = { com.jamesashley.expedition.figure.Worn.NONE }; set(v) { field = v; crew?.worn = v }
    /** The six round the tent, and the bit of cloud they stand on while it waits. */
    private var crew: Crew? = null; private var people: OneMesh? = null; private lateinit var raft: Prop; private var tint = FloatArray(3) { 1f }
    /** What is dark under the waiting tent's cloud, and under the tent where it stands on the real table. */
    private var shade: Prop? = null
    /** What swells and breathes until the mountain can rise ([Swell]). */
    private val swells = arrayOfNulls<Prop>(Swell.DRIFTS)
    private lateinit var lines: Solids; private var sketch: Sketch? = null
    private var t = 0f; private var swell = 1f; private var open = 0f
    /** The drawing's place glides after the offer's; [size] 0 none .. 1 whole. */
    private var x = 0f; private var y = 0f; private var z = 0f; private var yaw = 0f; private var size = 0f; private var on = Base.Top

    /** [sky]: the light the mountain will have; its cloud is painted in it. [level]: whose outline and ledges are sketched; none: any mountain. */
    suspend fun build(sky: Sky = Sky.Dawn, level: Level? = null) {
        sketch = level?.let { Sketch(it) }
        val shed = Shed(ctx.context); shed.load("tent_folded", "tent_half", "tent_open", "lantern")
        folded = Prop(meshes.keep(bake("tent folded") { it.model(shed["tent_folded"]) }), mat, root); delay(12)
        half = Prop(meshes.keep(bake("tent half") { it.model(shed["tent_half"]) }), mat, root); delay(12)
        tentOpen = Prop(meshes.keep(bake("tent open") { it.model(shed["tent_open"]) }), mat, root); delay(12)
        lamp = Prop(meshes.keep(bake("tent lamp") { it.model(shed["lantern"]) }), mat, root); delay(12)
        bank = Prop(meshes.keep(bake("cloud bank") { Bank.draw(it, sky, level?.let { Looks.key(it) } ?: 0) }), mat, root); delay(12)
        val tone = Looks.snow(level?.let { Looks.key(it) } ?: 0, sky); val ru = Crew.RAFT_U; val rv = Crew.RAFT_V
        raft = Prop(meshes.keep(bake("raft") { it.shade = false; it.reset(); it.frame(0f, 0f, 0f, 0f, 1f, 1f); Bank.lobe(it, tone, sky, 0f, 0f, ru, rv, 0f, 0.2f, 0.016f)
            for (i in 0 until 7) { val u = (i - 3) / 3.4f; Bank.lobe(it, tone, sky, u * ru, rv * (if (i % 2 == 0) 0.55f else 0.35f), 0.040f + 0.008f * (i * 0.6f % 1f), 0.026f, -0.004f, i * 0.9f, 0.026f) } }), mat, root); delay(12)
        shade = Prop(meshes.keep(bake("tent shadow") { Contact.oval(it, ru, rv, 0.040f, sky) }), meshes.keep(Contact.material()), root); delay(12)
        for (i in 0 until Swell.DRIFTS) { swells[i] = Prop(meshes.keep(bake("swell $i") { Swell.draw(it, i, tone, sky) }), mat, root); delay(12) }
        val rigs = withContext(Dispatchers.Default) { Models.rigs(ctx.context.assets) }
        val e = ctx.eye
        // The hand of light must be there when the six first ask for a hand; what is not made here comes a few frames apart.
        for (i in 0 until 40) { if (guide.ready) break; guide.ahead(); delay(12) }
        if (ctx.autoplay) gloves = Gloves(ctx, root, meshes, mat)
        lines = Solids(CAP, Vector3(e.x, e.y - 0.4f, e.z), Vector3(3f, 2.2f, 3f), "camp lines"); meshes.keep(lines.mesh)
        root.addChild(ModelEntity(lines.mesh, mat).place(Vector3(0f, 0f, 0f)))
        if (meshes.gone) return
        val sun = Tones.toward(sky); people = OneMesh(root, PEOPLE, Vector3(e.x, e.y - 0.4f, e.z), Vector3(3f, 2.2f, 3f)).also { it.light.from(sun.x, sun.y, sun.z) }; tint = Tint.props(sky); crew = Crew(rigs).also { it.worn = worn }
        Log.i(Kit.TAG, "camp view: 12 entities, at most ${(CAP * 176 + PEOPLE * 64) / 1024} KB a frame")
    }

    /**
     * The guided look round (play/LookRound.kt), once a frame instead of [draw]: nothing of the camp but the six on their raft. They are this view's six, raft and mesh;
     * the first [draw] afterwards takes them over where they stand, and the tent swells up among them. [look], [risen], [over]: as in [Scouts.step].
     */
    fun scout(dt: Float, look: P3, risen: P3?, over: Boolean, fade: Float, ahead: Float? = null, goal: P3? = null) {
        if (meshes.gone) return; val c = crew ?: return; val d = people ?: return; val e = ctx.eye; val k = smooth(fade); t += dt; swell = 0f; gloves?.draw()
        val s = scouts ?: Scouts(emptyList(), c.figures).also { scouts = it }; s.step(dt, P3(e.x, e.y, e.z), look, risen, over, k, ahead, goal); val turn = yawQuat(s.turn)
        raft.put(s.middleX, s.middleY, s.middleZ, k, turn); shade?.put(s.middleX, s.middleY - UNDER, s.middleZ, k, turn)
        d.begin(e); for (f in c.figures) if (f.visible) { f.tintR = tint[0]; f.tintG = tint[1]; f.tintB = tint[2]; d.add(f) }; d.end()
        // Its meshes are made now, a few frames each: when the six wait for a hand it shows at once.
        guide.draw(null, P3.ZERO, P3.ZERO, e, dt)
    }
    private var scouts: Scouts? = null
    /** Where the folded tent would lie on the raft of the six while they look round, null while they do not. */
    val raftAt: P3? get() = scouts?.let { P3(it.middleX, it.middleY + 0.014f, it.middleZ) }

    /** Once a frame: [tent] where the tent is, [held] in a hand, [hot]: a pinch now would take it; [offer] where the mountain would stand; [fade] 0..1 the chapter coming in or going.
     * [palm]: the middle of the player's open palm while they ride on it: no cloud under them then; [showPalm]: where the guide hand lies open, palm up, to show that; [settling] 0..1:
     * how nearly the palm has been still long enough, the outline under it grows firmer with it. [normal], [ahead], [right]: the way out of that palm, the way its fingers point
     * (none: away from the player), whether it is the right one; [near]: the middle of the hand that is nearest to the waiting tent, whatever it does.
     * [mark]: where the camp of that [offer] is, right under the hand (play/CampPlacer.campOf): a small cloud is drawn small about this, not about its foot. [nowhere]: they are carried where no mountain
     * fits; the last outline then folds down to a little dashed ring under the hand, and they look about for a better place.
     * [placed]: where it was put down, from then on; [camp]: the camp's ledge as its level has it, to stand where it will be lifted from. */
    fun draw(tent: P3, held: Boolean, hot: Boolean, offer: Stand?, dt: Float, fade: Float, placed: Stand? = null, camp: LedgeSpec? = null, palm: P3? = null, showPalm: P3? = null, settling: Float = 0f,
        normal: P3 = P3.UP, ahead: P3? = null, right: Boolean = true, near: P3? = null, mark: P3? = null, nowhere: Boolean = false) {
        if (meshes.gone) return
        if (scouts != null) { scouts = null; crew?.join() }
        riding = (riding + (if (palm != null) dt else if (placed == null) -dt else 0f) / 0.15f).coerceIn(0f, 1f); firm += ((if (palm != null) settling else 0f) - firm) * (dt / 0.08f).coerceAtMost(1f)
        t += dt; val k = smooth(fade); gloves?.draw()
        swell += ((if (hot && !held) 1.16f else 1f) - swell) * (dt / 0.07f).coerceAtMost(1f)
        if (palm != null) { perch.at = palm; perch.normal = normal; perch.right = right; if (ahead != null) perch.ahead = ahead else { val dx = palm.x - ctx.eye.x; val dz = palm.z - ctx.eye.z; val l = hypot(dx, dz).coerceAtLeast(1e-3f); perch.ahead = P3(dx / l, 0f, dz / l) } }
        aboard = if (palm != null) perch else null; crew?.near(near)
        lost = nowhere && held && placed == null; lone = (lone + (if (lost) dt / FOLD else -dt / 0.18f)).coerceIn(0f, 1f); if (lone <= 0f) search = 0f else search += dt
        // On a palm the tent stays folded and they stand round it, as where they waited.
        val hangs = held && palm == null
        open = (open + (if (hangs) dt else -dt) / 0.18f).coerceIn(0f, 1f)
        // It lies across the player's view and bobs a little until it is taken.
        val face = yawQuat(atan2(ctx.eye.x - tent.x, ctx.eye.z - tent.z)); val bob = if (held) 0f else 0.004f * sin(t * 2.2f)
        // Put down, it stays whole whatever the chapters do, until its mountain has taken over ([stay], [leave]).
        if (placed != null) { last = placed; lastCamp = camp; stand(tent, placed, camp, dt, 1f); return }
        last = null; lastCamp = null; left = 0f; gone = 0; for (p in swells) p?.hide()
        down = 0f; tentOpen.hide(); lamp.hide()
        follow(offer, dt, mark); spot(camp, size); val low = tent.y - (if (open < 0.5f) 0.014f else 0.020f) + bob; six(P3(tent.x, low, tent.z), hangs, hot && !held, if (size > 0.3f) ground else null, -1f, dt, k)
        val up = Crew.TILT * (crew?.heave ?: 0f)
        folded.put(tent.x, tent.y - 0.014f + bob + 0.068f * sin(up), tent.z, if (open < 0.5f) (1f - 0.3f * open) * swell * BIG * k else 0f, if (up > 0f) tilted(atan2(ctx.eye.x - tent.x, ctx.eye.z - tent.z), -up) else face)
        // The crew rolls it along the hand it lies on.
        crew?.let { c -> if (c.pack > 0f) folded.put(c.packX, c.packY, c.packZ, c.packBig * k, yawQuat(c.packTurn)) }
        raft.put(tent.x, low, tent.z, under() * k, face)
        shade?.put(tent.x, low - UNDER, tent.z, under() * k, face)
        half.put(tent.x, tent.y - 0.020f, tent.z, if (open >= 0.5f) (0.7f + 0.3f * open) * BIG * k else 0f, face)
        lines.begin(); val pen = lines.pen; pen.reset(); pen.eye(ctx.eye); pen.shade = false
        asked = if (held) 0f else asked + dt
        // A pinch works from the start, but the six ask for an open hand: the ring that says "pinch" waits until Bram tries to lift the tent.
        if (!held && (hot || asked > PINCH_AT)) call(pen, tent.x, tent.y + bob, tent.z, hot, k); pen.reset()
        ghost(showPalm, dt, k)
        if (size > 0.01f) {
            if (on != Base.Cloud) foot(pen, k, on == Base.Wall)
            height(pen, k); arrow(pen, k)
        }
        if (lone > 0.01f) ring(pen, tent.x, low - RING_UNDER * (1f + open), tent.z, k)
        cloud(k)
        pen.shade = true; lines.go()
    }

    /** How far the cloud under them has gone, for they ride on the player's palm, 0..1; how firm the outline is under it. */
    private val perch = Perch(); private var aboard: Perch? = null
    private var riding = 0f; private var firm = 0f
    /** How much of their cloud is there. */
    private fun under() = smooth(crew?.raft ?: 0f) * (1f - smooth(riding))
    /** The hand of light that shows how: it comes from the player's side, open, palm up, to the edge of their cloud, and a climber of light steps on. Then once more. */
    private fun ghost(at: P3?, dt: Float, k: Float) {
        if (at != null) { gx = at.x; gy = at.y; gz = at.z }
        val a = atan2(ctx.eye.x - gx, ctx.eye.z - gz); val p = P3(gx + sin(a) * NEARER, gy, gz + cos(a) * NEARER)
        guide.draw(if (at != null) Act.Fetch else null, p + P3(sin(a) * 0.05f, -0.10f, cos(a) * 0.05f), p, ctx.eye, dt, k, min(1f, asked / PINCH_AT), 1f, CLOUD)
    }
    private var asked = 0f
    private val guide by lazy { Guide(root, meshes, true) }
    private var gloves: Gloves? = null
    private var gx = 0f; private var gy = 0f; private var gz = 0f

    private var last: Stand? = null; private var lastCamp: LedgeSpec? = null; private var left = 0f
    /** The tent was put down: there is something to hand over to the mountain. */
    val standing get() = last != null
    /** The chapter has gone, the mountain is not drawn yet: tent, cloud and outline stay as they are. */
    internal fun stay(dt: Float) { val s = last ?: return; if (!meshes.gone) stand(P3(fromX, fromY, fromZ), s, lastCamp, dt, 1f) }
    /** The mountain draws its own tent from now on and rises into the outline, which goes from the foot up as the rock fills it. True when nothing is left. */
    internal fun leave(dt: Float): Boolean {
        if (meshes.gone || last == null) return true
        left += dt; t += dt; swelling(1f - smooth((left - 0.45f) / 0.55f)); folded.hide(); half.hide(); tentOpen.hide(); lamp.hide(); raft.hide(); shade?.hide(); gloves?.hide()
        // Whoever is not in the tent yet runs in now, before the rock lifts it. One mesh a frame: the mountain sends its own besides.
        down = max(down + dt, Crew.IN_AT + 2f * left); if (crew?.away != false) gone++; turn = !turn
        if (gone < 10) six(P3(fromX, fromY, fromZ), false, false, ground, down, dt, 1f, turn)
        if (turn && gone < 10) return false
        lines.begin(); val pen = lines.pen; pen.reset(); pen.eye(ctx.eye); pen.shade = false
        if (on != Base.Cloud && left < 0.7f) foot(pen, 1f, on == Base.Wall)
        height(pen, 1f); pen.shade = true; lines.go()
        // The mountain's own cloud spreads over this one, which sinks into it.
        if (on == Base.Cloud) { val q = 1f - smooth((left - 0.45f) / 0.45f); if (q > 0.02f) bank.grow(x, y, z, 0.97f, q, yawQuat(yaw)) else bank.hide() }
        return left > GONE
    }
    /** Frames since the last of the six went in; the outline and the six take turns at being sent. */
    private var gone = 0; private var turn = false
    /** How much of the outline is left at the height [h], 1 .. 0. */
    private fun rest(h: Float) = if (left <= 0f) 1f else 1f - smooth((left - 0.45f - 2.0f * h) / 0.35f)

    private fun tilted(yaw: Float, roll: Float): Quat { val a = sin(yaw / 2); val b = cos(yaw / 2); val c = sin(roll / 2); val d = cos(roll / 2); return Quat(a * c, a * d, b * c, b * d) }
    /** Where the tent would stand in the place that is drawn now, and which way it would look. */
    private var ground: P3? = null; private var groundTurn = 0f
    private fun spot(camp: LedgeSpec?, size: Float) {
        val c = cos(yaw); val n = sin(yaw); groundTurn = yaw + if (camp != null) atan2(camp.out.x, camp.out.z) else 0f; val tc = cos(groundTurn); val tn = sin(groundTurn)
        val mx = camp?.at?.x ?: -0.30f; val mz = camp?.at?.z ?: 0.19f; val lx = c * mx + n * mz + tc * PeakView.TENT_U + tn * PeakView.TENT_V; val lz = -n * mx + c * mz - tn * PeakView.TENT_U + tc * PeakView.TENT_V
        // A cloud that is only offered is small about the camp's mark ([cloud]), so the tent's place is the same, small or whole.
        ground = P3(x + lx, y + if (on == Base.Cloud) Bank.CAMP else 0f, z + lz)
    }
    /** How big an offered cloud is; whole once the tent has landed on it. */
    private fun small() = OFFER + (1f - OFFER) * smooth(down / UP)
    /** The camp's mark from the foot's middle, as they are drawn; none told: the tent's place serves. */
    private var marked = false; private var markX = 0f; private var markZ = 0f
    private fun pinX() = if (marked) markX else (ground?.x ?: x) - x
    private fun pinZ() = if (marked) markZ else (ground?.z ?: z) - z
    /** The six, on by [dt]. */
    /** Told each frame what the six do, for their voices: seconds, the party, whether the tent is held, seconds since it was put down. */
    var heard: ((Float, Crew, Boolean, Float) -> Unit)? = null
    private fun six(tent: P3, held: Boolean, hot: Boolean, spot: P3?, down: Float, dt: Float, k: Float, send: Boolean = true) {
        val c = crew ?: return; val d = people ?: return; val e = ctx.eye
        // Put down, they wait outside until it comes, looking up at where the summit will be, and leap into the tent then (figure/Crew.kt).
        if (abs(there.x - x) + abs(there.y - y - LOOK) + abs(there.z - z) > 0.001f) there = P3(x, y + LOOK, z)
        c.step(dt, tent, held, hot, spot, groundTurn, down, e.x, e.y, e.z, k, if (last == null) Float.NaN else if (left > 0f) left else -1f, there, if (down < 0f) aboard else null)
        if (lone > 0.4f && last == null) about(c, tent)
        if (send) { d.begin(e); for (f in c.figures) if (f.visible) { f.tintR = tint[0]; f.tintG = tint[1]; f.tintB = tint[2]; d.add(f) }; d.end() }
        heard?.invoke(dt, c, held, down)
    }

    private var there = P3.ZERO
    /** They look about, each somewhere else and not all at once, for a place where it would fit: down and round them, with a turn of the whole body where they stand. */
    private val looks = arrayOfNulls<P3>(Figure.HOB); private val looked = IntArray(Figure.HOB) { -1 }
    private fun about(c: Crew, tent: P3) {
        for (i in looks.indices) { val n = ((search + 0.17f * i) / 1.1f).toInt(); val f = c.figures[i]
            if (looks[i] == null || n != looked[i]) { looked[i] = n; val a = atan2(ctx.eye.x - tent.x, ctx.eye.z - tent.z) + LOOKS[(n + 2 * i) % LOOKS.size]; looks[i] = P3(tent.x + 0.45f * sin(a), tent.y - 0.12f, tent.z + 0.45f * cos(a)) }
            f.gazing = looks[i]; f.wave = 0f; f.cheer = 0f }
    }

    /** Seconds since it was put down, and where from. */
    private var rollX = 0f; private var rollY = 0f; private var rollZ = 0f; private var rollBig = BIG; private var rollTurn = 0f
    private var down = 0f; private var fromX = 0f; private var fromY = 0f; private var fromZ = 0f
    /** Down, open, and then a little life for as long as it takes: the cloth breathes, now and then a gust shakes it and throws up snow. */
    private fun stand(tent: P3, s: Stand, camp: LedgeSpec?, dt: Float, k: Float) {
        if (down == 0f) { fromX = tent.x; fromY = tent.y - 0.014f; fromZ = tent.z
            // It leaves from just where it was drawn last: from a palm as small and turned as it lay there (the crew forgets that in [six], further down).
            val p = crew; val lay = p != null && p.pack > 0f
            rollX = if (lay) p!!.packX else fromX; rollY = if (lay) p!!.packY else fromY; rollZ = if (lay) p!!.packZ else fromZ; rollBig = if (lay) p!!.packBig else BIG; rollTurn = if (lay) p!!.packTurn else atan2(ctx.eye.x - tent.x, ctx.eye.z - tent.z) }
        val before = down; down += dt; follow(s, dt, null)
        val c = cos(s.yaw); val n = sin(s.yaw); val turn = s.yaw + if (camp != null) atan2(camp.out.x, camp.out.z) else 0f; val tc = cos(turn); val tn = sin(turn)
        val mx = camp?.at?.x ?: -0.30f; val mz = camp?.at?.z ?: 0.19f; val u = PeakView.TENT_U; val v = PeakView.TENT_V
        val ax = s.foot.x + c * mx + n * mz; val az = s.foot.z - n * mx + c * mz; val ay = s.foot.y + if (s.on == Base.Cloud) Bank.CAMP else 0f
        val gx = ax + tc * u + tn * v; val gz = az - tn * u + tc * v
        // A hop, a thump, up go the poles, and it stands.
        val h = smooth(down / HOP); val gust = max(0f, sin((down - 1.2f) * 2.6f)).let { it * it * it } * if (down > 1.2f) 1f else 0f
        val x = fromX + (gx - fromX) * h; val y = fromY + (ay - fromY) * h + 0.05f * sin(PI.toFloat() * h); val z = fromZ + (gz - fromZ) * h
        // Under the cloud it came from until that is gone, then under the tent, on a real table only.
        val here = under(); val lands = if (s.on == Base.Top) smooth((down - HOP * 0.6f) / 0.3f) else 0f
        if (here > 0.02f && lands < 0.02f) shade?.put(fromX, fromY - UNDER, fromZ, here, yawQuat(atan2(ctx.eye.x - fromX, ctx.eye.z - fromZ))) else if (lands > 0f) shade?.put(gx, ay, gz, 0.48f * lands * k, yawQuat(turn)) else shade?.hide()
        swelling(k)
        val face = yawQuat(turn); raft.put(fromX, fromY, fromZ, under(), yawQuat(atan2(ctx.eye.x - fromX, ctx.eye.z - fromZ)))
        ground = P3(gx, ay, gz); groundTurn = turn; six(P3(x, y, z), false, false, ground, down, dt, k)
        var round = (turn - rollTurn) % TAU; if (round > PI) round -= TAU else if (round < -PI) round += TAU
        folded.put(rollX + (gx - rollX) * h, rollY + (ay - rollY) * h + 0.05f * sin(PI.toFloat() * h), rollZ + (gz - rollZ) * h, if (down < HOP) (rollBig + (1f - rollBig) * h) * k else 0f, yawQuat(rollTurn + round * h))
        half.put(gx, ay, gz, if (down >= HOP && down < UP) (0.75f + 0.25f * smooth((down - HOP) / (UP - HOP))) * k else 0f, face)
        if (down >= UP) {
            val pop = 0.85f + 0.15f * Rise.pop((down - UP) / 0.35f, 0.5f); val breath = 0.012f * sin(down * 2.4f) + 0.022f * gust * sin(down * 31f)
            tentOpen.grow(gx, ay, gz, pop * (1f - 0.5f * breath) * k, pop * (1f + breath) * k, yawQuat(turn + 0.012f * gust * sin(down * 27f)))
        } else tentOpen.hide()
        lamp.put(ax + tc * LAMP_U + tn * LAMP_V, ay, az - tn * LAMP_U + tc * LAMP_V, Rise.pop((down - UP - 0.35f) / 0.3f, 0.15f) * k, yawQuat(turn + 0.10f * sin(down * 3f)))
        fun at(t: Float) = before < t && down >= t
        if (at(HOP)) scraps.puff(gx, ay + 0.004f, gz, 8, 0.12f, Paint.SNOW); if (at(UP)) scraps.puff(gx, ay + 0.02f, gz, 6, 0.10f, Paint.SNOW)
        if (gust > 0.9f && down - puffed > 1f) { puffed = down; scraps.puff(gx + tn * 0.03f, ay + 0.003f, gz + tc * 0.03f, 5, 0.09f, Paint.SNOW) }
        if (before == 0f) puffed = 0f
        lines.begin(); val pen = lines.pen; pen.reset(); pen.eye(ctx.eye); pen.shade = false
        if (size > 0.01f) { if (on != Base.Cloud) foot(pen, k, on == Base.Wall); height(pen, k) }
        scraps.draw(pen, ctx.eye, dt, 0.10f * c * gust, -0.10f * n * gust, k); cloud(k)
        pen.shade = true; lines.go()
    }
    private var puffed = 0f; private var swelled = 0f
    /** The snow over the mountain to come; [k] 1 .. 0 as the rock takes its place. Out of a wall nothing comes from below. */
    private fun swelling(k: Float) {
        val on = last?.on ?: on; if (on == Base.Wall) return; swelled = if (left > 0f) down.coerceAtLeast(swelled) else down; val c = cos(yaw); val n = sin(yaw); val s = swelled - HOP
        for (i in 0 until Swell.DRIFTS) { val p = swells[i] ?: continue; val w = Swell.wide(i, s); if (w <= 0.01f || k <= 0.01f) { p.hide(); continue }
            val mx = Swell.x(i); val mz = Swell.z(i); p.grow(x + c * mx + n * mz, y + if (on == Base.Cloud) 0.018f else 0.001f, z - n * mx + c * mz, w, Swell.high(i, s) * k, yawQuat(yaw)) }
    }

    /** On nothing real: a low bank of cloud, breathing, in the mountain's own snow and shade, so that it is plainly no table. */
    private fun cloud(k: Float) {
        if (on != Base.Cloud || size <= 0.01f) { bank.hide(); return }
        // Smaller while it is only an offer; it spreads when the tent has landed.
        val s = k * (smooth(size) + 0.08f * sin(PI.toFloat() * size)) * small(); bank.grow(x + pinX() * (1f - s), y + Bank.CAMP * (1f - s), z + pinZ() * (1f - s), s * (1f + 0.006f * sin(t * 1.3f)), s * (1f + 0.030f * sin(t * 1.3f + 1f)), yawQuat(yaw))
    }

    private fun follow(o: Stand?, dt: Float, mark: P3?) {
        // Another kind of place, or one far off: the old drawing goes before the new one comes.
        val far = o != null && size > 0f && (o.on != on || hypot(o.foot.x - x, o.foot.z - z) > 0.45f || kotlin.math.abs(o.foot.y - y) > 0.12f)
        size = (size + (if (o != null && !far) dt / 0.25f else -dt / (if (lost) FOLD else 0.12f))).coerceIn(0f, 1f); if (o != null) marked = marked && placedNow() || mark != null
        if (o == null || far && size > 0f) return
        if (size <= dt / 0.25f + 1e-4f) { x = o.foot.x; y = o.foot.y; z = o.foot.z; yaw = o.yaw; on = o.on; if (mark != null) { markX = mark.x - x; markZ = mark.z - z }; return }
        val k = (dt / 0.09f).coerceAtMost(1f); var d = (o.yaw - yaw) % TAU; if (d > PI) d -= TAU; if (d < -PI) d += TAU
        x += (o.foot.x - x) * k; y += (o.foot.y - y) * k; z += (o.foot.z - z) * k; yaw += d * k
        if (mark != null) { markX += (mark.x - o.foot.x - markX) * k; markZ += (mark.z - o.foot.z - markZ) * k }
    }
    private fun placedNow() = last != null

    /** "Take this": a snow ring with an ink edge closes on the tent; yellow and still when a pinch would take it. */
    private fun call(pen: Pen, x: Float, y: Float, z: Float, hot: Boolean, k: Float) {
        pen.face(ctx.eye, x, y, z); pen.shift(0f, 0f, -0.03f)
        val u = (t / 1.3f) % 1f; val r = (if (hot) 0.075f else 0.115f - 0.040f * smooth(u)) * k; val w = (if (hot) 0.006f else 0.0045f * sin(PI.toFloat() * u)) * k
        pen.paint(if (hot) Paint.YELLOW else Paint.SNOW); pen.band(0f, 0f, 0f, r - w, r, 28); pen.paint(Paint.INK); pen.band(0f, 0f, 0f, r, r + w * 0.45f, 28)
    }

    private fun frame(pen: Pen, k: Float) { val s = k * (smooth(size) + 0.10f * sin(PI.toFloat() * size))
        // Where nothing fits it closes on the hand, not on its own middle.
        val q = if (lost) 1f - smooth(size) else 0f; pen.frame(x + pinX() * q, y + 0.002f, z + pinZ() * q, sin(yaw), cos(yaw), s) }

    /** Nothing fits here: what is left of the outline is a small dashed ring under the hand, in the same snow and ink; it turns to and fro, searching. It opens again into the next outline. */
    private fun ring(pen: Pen, x: Float, y: Float, z: Float, k: Float) {
        val q = smooth(lone); val own = RING * (1f + 0.55f * open); val r = (own + (0.17f - own) * (1f - q)) * (1f + 0.05f * sin(search * 3.2f)); val w = 0.0050f * q * k; val n = 10; val run = 0.55f * sin(search * 1.5f); if (w < 2e-4f) return
        pen.reset(); pen.eye(ctx.eye); pen.shade = false
        for (i in 0 until n) for (j in 0 until 4) { val a = TAU * (i + 0.15f * j) / n + run; val b = TAU * (i + 0.15f * (j + 1)) / n + run; val e = 0.0014f * q * k
            pen.paint(Paint.INK); arc(pen, x, y - 0.0006f, z, r - w - e, r + e, a, b); pen.paint(Paint.SNOW); arc(pen, x, y, z, r - w, r, a, b) }
    }
    private fun arc(pen: Pen, x: Float, y: Float, z: Float, r0: Float, r1: Float, a: Float, b: Float) = pen.quad(x + cos(a) * r0, y, z + sin(a) * r0, x + cos(b) * r0, y, z + sin(b) * r0, x + cos(b) * r1, y, z + sin(b) * r1, x + cos(a) * r1, y, z + sin(a) * r1, 0f, 1f, 0f)
    private var lost = false; private var lone = 0f; private var search = 0f

    /** The foot's edge, dashed snow with an ink edge, turning slowly; at a wall its back is a straight line. */
    private fun foot(pen: Pen, k: Float, wall: Boolean) {
        frame(pen, k); val n = 72; val run = t * 0.035f
        fun px(a: Float, r: Float) = cos(a) * WIDE * r
        fun pz(a: Float, r: Float): Float { val v = sin(a) * DEEP * r; return if (wall) v.coerceAtLeast(-DEEP * 0.72f * r) else v }
        for (i in 0 until n) {
            if (i % 3 == 2) continue
            val a = TAU * i / n + run; val b = a + TAU / n * 1.02f; val w = 1f + 0.05f * sin(a * 5f - run * 5f); val q = 1f + 0.05f * sin(b * 5f - run * 5f)
            pen.paint(Paint.SNOW); pen.quad(px(a, w * 0.965f), 0f, pz(a, w * 0.965f), px(b, q * 0.965f), 0f, pz(b, q * 0.965f), px(b, q), 0f, pz(b, q), px(a, w), 0f, pz(a, w), 0f, 1f, 0f)
            pen.paint(Paint.INK); pen.quad(px(a, w), 0f, pz(a, w), px(b, q), 0f, pz(b, q), px(b, q * 1.016f), 0f, pz(b, q * 1.016f), px(a, w * 1.016f), 0f, pz(a, w * 1.016f), 0f, 1f, 0f)
        }
    }

    /** The mountain to come, dashed against the room: one tall peak and its shoulder, with a snow line. */
    private fun height(pen: Pen, k: Float) {
        frame(pen, k); val back = if (on == Base.Wall) -DEEP * 0.6f else -0.04f; val up = if (lost) smooth(size) else 0.5f + 0.5f * smooth(size)
        val own = sketch
        if (own != null) {
            val p = own.ridge; for (i in 0 until p.size / 2 - 1) dashes(pen, p[i * 2], p[i * 2 + 1] * up, p[i * 2 + 2], p[i * 2 + 3] * up, back, 0.0050f, 0f)
            val q = own.snow; for (i in 0 until q.size / 4) stroke(pen, q[i * 4], q[i * 4 + 1] * up, back, q[i * 4 + 2], q[i * 4 + 3] * up, back, 0.0030f)
            val h = own.hatch; for (i in 0 until h.size / 4) stroke(pen, h[i * 4], h[i * 4 + 1] * up, back, h[i * 4 + 2], h[i * 4 + 3] * up, back, 0.0024f)
            // The ledges come one after another from the camp up.
            val l = own.lips; val n = own.each; for (i in 0 until l.size / (n * 3)) { val w = smooth(size * 2.2f - i * 0.10f); if (w > 0f) for (j in 0 until n - 1) { val o = (i * n + j) * 3; stroke(pen, l[o], l[o + 1] * up, l[o + 2], l[o + 3], l[o + 4] * up, l[o + 5], 0.0042f * w) } }
            return
        }
        for (i in 0 until PEAK.size / 2 - 1) {
            val ax = PEAK[i * 2]; val ay = PEAK[i * 2 + 1] * up; val bx = PEAK[i * 2 + 2]; val by = PEAK[i * 2 + 3] * up
            dashes(pen, ax, ay, bx, by, back, 0.0050f, i * 0.4f)
        }
        for (i in 0 until SNOWLINE.size / 2 - 1) dashes(pen, SNOWLINE[i * 2], SNOWLINE[i * 2 + 1] * up, SNOWLINE[i * 2 + 2], SNOWLINE[i * 2 + 3] * up, back, 0.0032f, 0f)
    }
    private fun dashes(pen: Pen, ax: Float, ay: Float, bx: Float, by: Float, z: Float, w: Float, from: Float) {
        val dx = bx - ax; val dy = by - ay; val l = hypot(dx, dy).coerceAtLeast(1e-4f); val ux = dx / l; val uy = dy / l; val n = (l / 0.036f).toInt().coerceAtLeast(1); val step = l / n
        for (i in 0 until n) {
            val a = step * (i + 0.12f * (1f - firm)); val b = step * (i + 0.80f + 0.20f * firm); val here = w * (1f + 0.7f * firm) * rest(ay + uy * a); if (here < 2e-4f) continue; val nx = -uy * here / 2; val ny = ux * here / 2
            val x0 = ax + ux * a; val y0 = ay + uy * a; val x1 = ax + ux * b; val y1 = ay + uy * b
            // Ink outside, snow inside: one of the two shows in any room, so the ink is as broad as the snow.
            pen.paint(Paint.INK); val e = INKED; pen.quad(x0 - nx * e, y0 - ny * e, z - 0.001f, x1 - nx * e, y1 - ny * e, z - 0.001f, x1 + nx * e, y1 + ny * e, z - 0.001f, x0 + nx * e, y0 + ny * e, z - 0.001f, 0f, 0f, 1f)
            pen.paint(Paint.SNOW); pen.quad(x0 - nx, y0 - ny, z, x1 - nx, y1 - ny, z, x1 + nx, y1 + ny, z, x0 + nx, y0 + ny, z, 0f, 0f, 1f)
        }
    }

    /** One line of snow with an ink edge, upright, whichever way it runs. */
    private fun stroke(pen: Pen, ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, wide: Float) {
        val w = wide * rest((ay + by) / 2); if (w < 2e-4f) return
        val dx = bx - ax; val dy = by - ay; val l = hypot(dx, dy).coerceAtLeast(1e-4f); val nx = -dy / l * w / 2; val ny = dx / l * w / 2; val e = INKED; val b = 0.001f
        pen.paint(Paint.INK); pen.quad(ax - nx * e, ay - ny * e, az - b, bx - nx * e, by - ny * e, bz - b, bx + nx * e, by + ny * e, bz - b, ax + nx * e, ay + ny * e, az - b, 0f, 0f, 1f)
        pen.paint(Paint.SNOW); pen.quad(ax - nx, ay - ny, az, bx - nx, by - ny, bz, bx + nx, by + ny, bz, ax + nx, ay + ny, az, 0f, 0f, 1f)
    }

    /** The front: a yellow arrow with an ink edge on the ground, that nods toward the player. */
    private fun arrow(pen: Pen, k: Float) {
        frame(pen, k); pen.shift(0f, 0.001f, DEEP + 0.045f + 0.010f * sin(t * 3f))
        for (i in 0..1) {
            val g = if (i == 0) 0.005f else 0f; val h = i * 0.0012f; pen.paint(if (i == 0) Paint.INK else Paint.YELLOW)
            pen.quad(-0.034f - g * 2f, h, -g, 0f, h, 0.036f + g * 1.4f, 0f, h, 0.036f + g * 1.4f, 0.034f + g * 2f, h, -g, 0f, 1f, 0f)
        }
    }

    /** Takes everything off the scene and frees it. */
    fun dispose() { val first = !meshes.gone; meshes.close(root); if (first) people?.close(); people = null; crew = null }

    private companion object {
        /** How much nearer to the player than the tent the hand of light comes; how far the cloud's near edge reaches to the side there, metres; from when a ring says "pinch", seconds: Bram lifts the tent then (Crew.LIFT_AT). */
        const val NEARER = 0.075f; const val CLOUD = 0.12f; const val PINCH_AT = 14f
        /** The waiting cloud's shadow lies this far under it, metres. */ const val UNDER = 0.028f
        /** An upright line with its ink, times the snow alone. */ const val INKED = 2.9f
        const val CAP = 800; const val PEOPLE = 2800; const val OFFER = 0.72f; const val BIG = 1.55f; const val GONE = 2.6f
        /** Put down: when it has landed, and when the poles are up, seconds. */
        /** How high they look for the mountain, metres. */ const val LOOK = 0.24f
        /** How long the outline takes to fold where nothing fits, s; the ring that is left, and how far under the tent, metres; more while they hang from it. */ const val FOLD = 0.35f; const val RING = 0.058f; const val RING_UNDER = 0.030f
        val LOOKS = floatArrayOf(-1.1f, 0.5f, 1.3f, -0.4f, 0.9f)
        const val HOP = 0.40f; const val UP = 0.75f; const val LAMP_U = 0.004f; const val LAMP_V = 0.008f
        /** Half the foot's width and depth, metres (full-game.md: 0.9 by 0.5). */
        const val WIDE = 0.44f; const val DEEP = 0.25f
        val PEAK = floatArrayOf(-0.42f, 0.0f, -0.30f, 0.20f, -0.22f, 0.26f, -0.06f, 0.56f, 0.02f, 0.68f, 0.11f, 0.52f, 0.20f, 0.36f, 0.27f, 0.38f, 0.36f, 0.18f, 0.43f, 0.0f)
        val SNOWLINE = floatArrayOf(-0.09f, 0.50f, -0.04f, 0.45f, 0.01f, 0.51f, 0.06f, 0.44f, 0.13f, 0.48f)
    }
}
