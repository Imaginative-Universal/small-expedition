package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.scene.PARKED
import com.jamesashley.expedition.kit.scene.TAU
import com.jamesashley.expedition.kit.scene.glow
import com.jamesashley.expedition.kit.scene.move
import com.jamesashley.expedition.kit.scene.place
import com.jamesashley.expedition.kit.scene.smooth
import com.jamesashley.expedition.sim.P3
import com.pico.spatial.core.ecs.BoundingBox
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.resource.MeshIndexSizeType
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.MeshVertexAttribute
import com.pico.spatial.core.ecs.resource.MeshVertexAttributeType
import com.pico.spatial.core.ecs.resource.PrimitiveType
import com.pico.spatial.core.ecs.resource.RawMesh
import com.pico.spatial.core.ecs.resource.RawMeshDescriptorBuilder
import com.pico.spatial.core.ecs.resource.RawMeshStreamAttribute
import com.pico.spatial.core.ecs.resource.RawMeshStreamLayout
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** What the guide hand shows. */
enum class Act {
    /** A pinch closes at the start, a rope of light draws out behind it, and it opens at the end. */ Tie,
    /** The open palm beside the start: a climber of light steps on, rides, and steps off at the end. */ Carry,
    /** The same with the climber on it from the start: they already stand on the player's hand. */ Bring,
    /** The open palm goes from the start to the end, where the climber steps on. */ Fetch,
    /** A pinch that closes on the start and stays. */ Hold,
    /** A pinch that goes from the start to the end, as a handle is pulled; no rope. */ Pull,
    /** The palm opens at the start and stays there. */ Offer,
}

/**
 * The hand of light that shows the player what to do: see-through, pale violet, two thirds as large as a real hand, one line all round and a faint halo that breathes once a second.
 * Nothing else in the game has that color, and no sky or lamp tints it. It always faces the eye, so each pose is baked once as one flat sheet:
 * no part of the hand lies behind another, so none shows through it. All is alpha-blended: adding light shows nothing over a lit room.
 *
 * Use: one for each view, `Guide(root, meshes)`; every frame [draw] with what it should show, or null. The first frames make its meshes, one at a time.
 * Main thread; [root] must not be turned.
 */
class Guide internal constructor(private val root: Entity, private val meshes: Meshes, /** Only the open palm is ever asked for: a third fewer meshes to wait for. */ private val palmOnly: Boolean = false) {
    private val body = meshes.keep(glow(WHITE, BODY)); private val edge = meshes.keep(glow(WHITE, EDGE)); private val halo = meshes.keep(glow(WHITE, HALO))
    private val friend = meshes.keep(glow(WHITE, FRIEND)); private val beadMat = meshes.keep(glow(WHITE, EDGE))
    private val mats = arrayOf(body, edge, halo)
    private val hand = Entity().place(PARKED).also { root.addChild(it) }; private val rider = Entity().place(PARKED).also { root.addChild(it) }
    private val poses = Array(POSES) { arrayOfNulls<Entity>(LAYERS) }; private val beads = arrayOfNulls<Entity>(BEADS)
    private var made = 0; private var wait = 0; private var pose = -1; private var strung = false; private var out = true

    private var act: Act? = null; private var at = P3.ZERO; private var to = P3.ZERO; private var clock = 0f; private var shown = 0f; private var beat = 0f; private var need = 0f; private var rim0 = 0f; private var rim1 = 0f; private var plan: Reach.Plan? = null; private val pose0 = Reach.Pose()
    /** Another way to come would be taken up soon: it is not there, or its round is ending. */
    val renews get() = act.let { it == null || it != Act.Offer && clock % LONG[it.ordinal] > LONG[it.ordinal] - 0.45f }

    init { warm() }

    /**
     * Once a frame. [act]: what to show, null for nothing (it fades out by itself); [at] to [to]: from where to where, in [root]'s frame, metres.
     * [eye]: the player's; [fade] 0..1: the chapter's. [urge] 0..1: how badly help is needed: brighter. [size]: 1 for the size it has on the mountain; more for something far away.
     * [edge] and [edgeTo]: for the open palm, how far the ledges at [at] and [to] reach to the side it is on ([side]): only its fingertips touch them, and nobody there is covered.
     * [plan]: the side it comes from, what its fingertips touch and how it leans ([Reach]), taken up when a round begins. Null, where nothing can stand in its way: from the right, or from the gap.
     */
    internal fun draw(act: Act?, at: P3, to: P3, eye: Vector3, dt: Float, fade: Float = 1f, urge: Float = 0f, size: Float = 1f, edge: Float = 0.01f, edgeTo: Float = edge, plan: Reach.Plan? = null) {
        if (meshes.gone) return
        make(); if (!ready) return; beat += dt; if (act != null) need = if (shown <= 0f) urge else need + (urge - need) * min(1f, dt / 0.4f)
        if (act != null && (act != this.act || at.to(this.at) > MOVED || to.to(this.to) > MOVED) && shown > 0f) { shown -= dt / GOES; if (shown > 0f) { paint(eye, fade, need, size); return } }
        if (act != null) {
            val first = shown <= 0f; if (first) { shown = 0f; clock = 0f; this.act = act }
            if (first || clock % LONG[act.ordinal] < 0.05f) this.plan = plan
            rim0 = edge; rim1 = edgeTo; this.at = at; this.to = to; shown = min(1f, shown + dt / COMES)
        } else shown -= dt / GOES
        if (shown <= 0f) { shown = 0f; this.act = null; hide(); return }
        val was = clock; clock += dt; val s = STEPS_ON[this.act!!.ordinal]
        if (fade > 0.5f) { if (was <= 0f) heard?.invoke(this.at, false); if (s > 0f && was < s && clock >= s) heard?.invoke(if (this.act == Act.Fetch) this.to else this.at, true) }
        paint(eye, fade, need, size)
    }

    private fun hide() { if (out) return; out = true; hand.move(PARKED); rider.move(PARKED); string(false) }
    private fun string(on: Boolean) { if (strung && !on) for (b in beads) b?.move(PARKED); strung = on }

    private fun paint(eye: Vector3, fade: Float, urge: Float, size: Float) {
        val act = act ?: return
        val long = LONG[act.ordinal]; val c = clock % long; val u = urge.coerceIn(0f, 1f)
        // Each round begins with nothing and ends with nothing, so that the start is plain.
        val round = if (act == Act.Offer) smooth(clock / 0.35f) else smooth(c / 0.35f) * (1f - smooth((c - long + 0.35f) / 0.35f)); val k = round * shown * fade
        if (k < 0.02f) { hide(); return }; out = false
        val flat = act == Act.Carry || act == Act.Bring || act == Act.Fetch || act == Act.Offer
        val go = when (act) { Act.Tie -> smooth((c - 1.1f) / 1.5f); Act.Carry -> smooth((c - 1.9f) / 1.5f); Act.Bring -> smooth((c - 0.9f) / 1.5f); Act.Fetch -> smooth((c - 0.8f) / 1.1f); Act.Pull -> smooth((c - 1.1f) / 1.1f); else -> 0f }
        val shut = when (act) { Act.Tie -> grip(c, 0.60f, 2.85f); Act.Pull -> grip(c, 0.60f, 2.45f); Act.Hold -> grip(c, 0.60f, 2.80f); else -> 1f - smooth((c0(act, c) - 0.15f) / 0.45f) }
        val step = (shut * 2f + 0.5f).toInt().coerceIn(0, 2); wear(if (flat) 3 + step else step)

        // The picture plane at the hand: right, up, and out toward the eye.
        val arc = if (act == Act.Pull) 0f else ARC * sin(PI.toFloat() * go)
        val p = plan; if (p != null && act != Act.Offer) { planned(p, act, flat, eye, go, arc, c, k, u, round, size); return }
        val bx = at.x + (to.x - at.x) * go; val by = at.y + (to.y - at.y) * go + arc; val bz = at.z + (to.z - at.z) * go
        var fx = eye.x - bx; var fy = eye.y - by; var fz = eye.z - bz; val fl = 1f / sqrt(fx * fx + fy * fy + fz * fz).coerceAtLeast(0.05f); fx *= fl; fy *= fl; fz *= fl
        val yaw = atan2(fx, fz); val pitch = -asin(fy.coerceIn(-1f, 1f)); val rx = cos(yaw); val rz = -sin(yaw); val ux = fy * rz; val uy = fz * rx - fx * rz; val uz = -fy * rx
        // An open palm keeps to the gap: it leaves the first ledge on the side of the second. On the left of a ledge it is a left hand, the same sheet from behind.
        val across = rx * (to.x - at.x) + rz * (to.z - at.z); val left = flat && act != Act.Offer && across < -0.02f; val s = if (left) -1f else 1f
        // As large to the eye far off as on the mountain: a hand across the room would be a speck.
        val large = size * Reach.distant(1f / fl); val big = large * HAND
        val ty = (if (left) yaw + PI.toFloat() else yaw) / 2; val tp = (if (left) -pitch else pitch) / 2; val turn = Quat(cos(ty) * sin(tp), sin(ty) * cos(tp), -sin(ty) * sin(tp), cos(ty) * cos(tp))
        val d0 = s * (rim0 + TIPS * big); val fits = across * s - rim0 - rim1 - (TIPS + HEEL) * big > LEAST; val d1 = if (act == Act.Fetch || !fits) s * (rim1 + TIPS * big) else -s * (rim1 + HEEL * big)
        // A pinch ends over the target and beside it, so that its ring stays in sight.
        val past = if (act == Act.Tie) smooth((go - 0.6f) / 0.4f) * big else 0f
        val dx = if (flat && act != Act.Offer) (if (act == Act.Fetch) d1 else d0 + (d1 - d0) * go) else PAST * past; val dy = (if (flat && act != Act.Offer) -UNDER * big else OVER * past) + (if (flat) 0f else 0.02f * (1f - smooth(c / 0.5f)))
        val lift = LIFT * large
        hand.move(Vector3(bx + rx * dx + ux * dy + fx * lift, by + uy * dy + fy * lift, bz + rz * dx + uz * dy + fz * lift), turn, big * (0.9f + 0.1f * round))

        glow(k, u)

        // The climber of light: on the ledge, on the palm, on the ledge.
        val on = when (act) { Act.Carry -> smooth((c - 0.95f) / 0.6f) - smooth((c - 3.55f) / 0.6f); Act.Bring -> 1f - smooth((c - 2.55f) / 0.6f); Act.Fetch -> smooth((c - 2.1f) / 0.6f); else -> -1f }
        if (on >= 0f) {
            val hop = 0.028f * sin(PI.toFloat() * on); val lip = if (act == Act.Fetch || go > 0.5f) (if (d1 > 0f) 1f else -1f) * (rim1 - 2f * INSIDE).coerceAtLeast(0f) else s * (rim0 - INSIDE).coerceAtLeast(0f); val sx = lip + (dx - lip) * on; val sy = dy * on + hop; val far = lift + 0.012f
            // Before it steps on it stands where the hand begins, afterwards where it ends.
            val g = if (act == Act.Fetch) 1f + (go - 1f) * on else go
            val qx = at.x + (to.x - at.x) * g; val qy = at.y + (to.y - at.y) * g + arc; val qz = at.z + (to.z - at.z) * g
            rider.move(Vector3(qx + rx * sx + ux * sy + fx * far, qy + uy * sy + fy * far, qz + rz * sx + uz * sy + fz * far), turn, large); friend.setOpacity(FRIEND * k)
        } else rider.move(PARKED)

        // The rope of light, from the start to the pinch; it stays for a moment when the hand has opened.
        if (act == Act.Tie && c > 1.1f) {
            // It hangs from the pinch, and falls on the ring when that opens.
            val held = 1f - smooth((c - 2.85f) / 0.3f); val ex = bx + (rx * dx + ux * dy) * held; val ey = by + uy * dy * held; val ez = bz + (rz * dx + uz * dy) * held
            val reach = at.to(P3(ex, ey, ez)); val n = (reach / (BEAD * size)).toInt().coerceIn(1, BEADS - 1); beadMat.setOpacity(EDGE * k)
            for (i in 0 until BEADS) { val b = beads[i] ?: continue; if (i > n) { if (strung) b.move(PARKED); continue }
                val v = i.toFloat() / (n + 1); val sag = 0.16f * go * v * (1f - v)
                // Each as large as its own distance asks, for the rope may run from near the player to the far side of the room.
                val px = at.x + (ex - at.x) * v; val py = at.y + (ey - at.y) * v - sag; val pz = at.z + (ez - at.z) * v; val ox = eye.x - px; val oy = eye.y - py; val oz = eye.z - pz
                val own = size * Reach.distant(sqrt(ox * ox + oy * oy + oz * oz)); val up = LIFT * own; b.move(Vector3(px + fx * up, py + fy * up, pz + fz * up), turn, own) }
            strung = true
        } else string(false)
    }
    private fun glow(k: Float, u: Float) {
        val breath = 0.5f + 0.5f * sin(beat * TAU); body.setOpacity((BODY + 0.12f * u) * k); edge.setOpacity(EDGE * k); halo.setOpacity((HALO + 0.06f * u) * (0.5f + 0.5f * breath) * k)
    }
    /** The way it is drawn as [Reach] has found it: its fingertips on the thing, the rest leaning back toward the eye. On its way, where rock stands before that, it comes nearer and is as much smaller. */
    private fun planned(p: Reach.Plan, act: Act, flat: Boolean, eye: Vector3, go: Float, arc: Float, c: Float, k: Float, u: Float, round: Float, size: Float) {
        val e = P3(eye.x, eye.y, eye.z); val o = pose0; val f = p.pull(go); val sa = at - p.a.at; val sb = to - p.b.at
        fun put(x: Float, y: Float, z: Float, s: Float) = Vector3(e.x + (x - e.x) * s, e.y + (y - e.y) * s, e.z + (z - e.z) * s)
        // Where the climber of light steps on or off: at the ledge's edge, where the fingertips are.
        val on = when (act) { Act.Carry -> smooth((c - 0.95f) / 0.6f) - smooth((c - 3.55f) / 0.6f); Act.Bring -> 1f - smooth((c - 2.55f) / 0.6f); Act.Fetch -> smooth((c - 2.1f) / 0.6f); else -> -1f }
        var sx = 0f; var sy = 0f; var sz = 0f; if (on >= 0f) { Reach.pose(o, p, flat, if (act == Act.Fetch || go > 0.5f) 1f else 0f, 0f, e, size * HAND, sa, sb); sx = o.px; sy = o.py; sz = o.pz }
        Reach.pose(o, p, flat, go, arc, e, size * HAND, sa, sb); val large = o.big / HAND
        val ty = (if (p.left) o.yaw + PI.toFloat() else o.yaw) / 2; val tp = (if (p.left) -o.pitch else o.pitch) / 2; val tr = (if (p.left) -p.roll else p.roll) / 2
        val x = cos(ty) * sin(tp); val y = sin(ty) * cos(tp); val z = -sin(ty) * sin(tp); val w = cos(ty) * cos(tp); val cr = cos(tr); val sr = sin(tr)
        val qx = x * cr + y * sr; val qy = y * cr - x * sr; val qz = w * sr + z * cr; val qw = w * cr - z * sr
        // It leans back round the line across its fingertips.
        val cf = cos(p.from); val sf = sin(p.from); val sl = sin(p.lean / 2); val lw = cos(p.lean / 2); val lx = (o.rx * sf - o.ux * cf) * sl; val ly = -o.uy * cf * sl; val lz = (o.rz * sf - o.uz * cf) * sl
        val lean = Quat(lw * qx + lx * qw + ly * qz - lz * qy, lw * qy - lx * qz + ly * qw + lz * qx, lw * qz + lx * qy - ly * qx + lz * qw, lw * qw - lx * qx - ly * qy - lz * qz)
        val turn = Quat(cos(o.yaw / 2) * sin(o.pitch / 2), sin(o.yaw / 2) * cos(o.pitch / 2), -sin(o.yaw / 2) * sin(o.pitch / 2), cos(o.yaw / 2) * cos(o.pitch / 2))
        // It comes the last bit from its own side.
        val come = Reach.COME * (1f - smooth(c / 0.5f))
        // It grows from its fingertips, which stay where they are.
        val grown = 0.9f + 0.1f * round; hand.move(put(o.px + (o.x - o.px) * grown + o.ax * come, o.py + (o.y - o.py) * grown + o.ay * come, o.pz + (o.z - o.pz) * grown + o.az * come, f), lean, o.big * f * grown); glow(k, u)
        if (on >= 0f) {
            val hop = 0.028f * sin(PI.toFloat() * on)
            rider.move(put(sx + (o.x - sx) * on, sy + (o.y - sy) * on + hop, sz + (o.z - sz) * on, f * 0.985f), turn, large * f * 0.985f); friend.setOpacity(FRIEND * k)
        } else rider.move(PARKED)

        // A rope of light behind the hand; for a handle the way it is pulled, from the handle's edge, or the hand would seem to have let go of it.
        if ((act == Act.Tie || act == Act.Pull) && c > 1.1f) {
            var from = at; if (act == Act.Pull) { val hx = o.px; val hy = o.py; val hz = o.pz; Reach.pose(o, p, flat, 0f, 0f, e, size * HAND, sa, sb); from = P3(o.px, o.py, o.pz); o.px = hx; o.py = hy; o.pz = hz }
            val droop = if (act == Act.Tie) 0.16f else 0f; val n = (from.to(P3(o.px, o.py, o.pz)) / (BEAD * size)).toInt().coerceIn(1, BEADS - 1); beadMat.setOpacity(EDGE * k)
            for (i in 0 until BEADS) { val m = beads[i] ?: continue; if (i > n) { if (strung) m.move(PARKED); continue }
                // Both ends are where the thing and the hand are; between them it comes a little nearer, clear of the rock.
                val v = i.toFloat() / (n + 1); val sag = droop * go * v * (1f - v); val s = 1f + (f - 1f) * v - NEARER * sin(PI.toFloat() * v)
                val px = from.x + (o.px - from.x) * v; val py = from.y + (o.py - from.y) * v - sag; val pz = from.z + (o.pz - from.z) * v; m.move(put(px, py, pz, s), turn, size * Reach.distant(e.to(P3(px, py, pz))) * s) }
            strung = true
        } else string(false)
    }
    private fun c0(act: Act, c: Float) = if (act == Act.Offer) clock else c
    private fun grip(c: Float, shuts: Float, opens: Float) = smooth((c - shuts) / 0.28f) * (1f - smooth((c - opens) / 0.22f))
    private fun wear(p: Int) { if (p == pose) return; if (pose >= 0) for (e in poses[pose]) e?.move(PARKED); for (e in poses[p]) e?.move(NOWHERE); pose = p }

    /** One mesh every few frames, and none while the renderer is short of copies. */
    private fun make() {
        if (ready || sheets.size < SHEETS || ++wait < APART || !Hold.open()) return
        wait = 0; val m = if (palmOnly) made + 3 * LAYERS else made; val mesh = meshes.keep(mesh("guide $m", sheets[m]))
        when {
            m < POSES * LAYERS -> { val e = ModelEntity(mesh, mats[m % LAYERS]).place(PARKED); hand.addChild(e); poses[m / LAYERS][m % LAYERS] = e }
            m < POSES * LAYERS + 1 -> rider.addChild(ModelEntity(mesh, friend).place(NOWHERE))
            else -> for (i in beads.indices) beads[i] = ModelEntity(mesh, beadMat).place(PARKED).also { root.addChild(it) }
        }
        made++
    }
    /** A mesh that is never written again, in [Slim]'s layout: 64 bytes a quad. */
    private fun mesh(name: String, s: FloatArray): MeshResource {
        val n = s.size / QUAD; val h = Vector3(0.25f, 0.25f, 0.1f)
        val desc = RawMeshDescriptorBuilder().use { b ->
            b.streamLayout(RawMeshStreamLayout(bufferSlot = 0, stride = 16))
                .streamAttribute(RawMeshStreamAttribute(MeshVertexAttribute.POSITION, MeshVertexAttributeType.FLOAT3, recordByteOffset = 0))
                .streamAttribute(RawMeshStreamAttribute(MeshVertexAttribute.COLOR, MeshVertexAttributeType.UBYTE4, isNormalized = true, recordByteOffset = 12))
                .vertexCount(n * 4).indexCount(n * 6).indexType(MeshIndexSizeType.UNSIGNED_SHORT).isDynamic(false).boundingBox(BoundingBox(center = Vector3(0f, 0f, 0f), halfExtent = h))
                .addSubMesh(0, n * 6, 0, name, PrimitiveType.TRIANGLES)
                .build()
        }
        return desc.use { d -> RawMesh.create(d).use { raw ->
            check(raw.populateVertexBuffer(0) { bb -> bb.asFloatBuffer().put(s); true }) { "$name: vertex write refused" }
            check(raw.populateIndicesBuffer { bb ->
                for (q in 0 until n) for (k in 0..5) bb.putShort((q * 6 + k) * 2, (q * 4 + ORDER[k]).toShort())
                true
            }) { "$name: index write refused" }
            MeshResource.createWithRawMesh(raw, name)
        } }
    }
    /** While something is being loaded anyway: its next mesh. False when there is none left to make, or none can be made now. */
    internal fun ahead(): Boolean { val was = made; wait = APART; make(); return made > was }
    /** All its meshes are there. */
    val ready get() = made >= if (palmOnly) 3 * LAYERS + 1 else SHEETS

    /** One bone of a picture: from a to b with a radius at each end, millimetres, z toward the eye. */
    private class Bone(val ax: Float, val ay: Float, val az: Float, val bx: Float, val by: Float, val bz: Float, val ra: Float, val rb: Float)

    internal companion object {
        private val WHITE = Color4(1f, 1f, 1f, 1f); private val NOWHERE = Vector3(0f, 0f, 0f)
        /** How solid each layer is: the inside; its one line; the halo; the climber. */
        const val BODY = 0.45f; const val EDGE = 0.95f; const val HALO = 0.16f; private const val FRIEND = 0.92f
        /** Its size, of a real hand's. */ internal const val HAND = 0.67f
        private const val COMES = 0.25f; private const val GOES = 0.2f; private const val MOVED = 0.03f
        /** From the middle of the palm to its fingertips and to its other side; so far it has to move at least; so far inside the edge the climber stands. */
        private const val TIPS = 0.075f; private const val HEEL = 0.052f; private const val LEAST = 0.04f; private const val INSIDE = 0.012f
        /** The palm lies this far under a ledge; all is drawn a little nearer to the eye than it is, so that rock does not cut it. */
        private const val UNDER = 0.045f; private const val PAST = 0.02f; private const val OVER = 0.055f; private const val LIFT = 0.05f; /** How high it goes on its way, metres. */ internal const val ARC = 0.03f; private const val BEAD = 0.024f; /** So much of its distance the middle of the rope of light comes toward the eye. */ private const val NEARER = 0.06f
        private const val POSES = 6; internal const val LAYERS = 3; private const val BEADS = 24; internal const val SHEETS = POSES * LAYERS + 2; private const val APART = 3
        /** Seconds of a round, by [Act]. */
        private val LONG = floatArrayOf(3.9f, 4.7f, 3.7f, 3.4f, 3.6f, 3.2f, 1e9f)
        /** When the climber of light lands on the palm in the first round, by [Act]; 0: nobody steps on. */
        private val STEPS_ON = floatArrayOf(0f, 1.45f, 0f, 2.60f, 0f, 0f, 0f)
        /** For the sound: where the hand has just appeared, or (true) where the climber of light has just stepped on it; not in later rounds. Set by audio/Sounds.load. */
        var heard: ((P3, Boolean) -> Unit)? = null

        /** Reckoned once for all views, away from the main thread: four corners a quad, each a place and a color in the bits of a float. */
        @Volatile internal var sheets: List<FloatArray> = emptyList(); private var begun = false
        @Synchronized private fun warm() { if (begun) return; begun = true; Thread({ sheets = reckon() }, "guide hand").also { it.isDaemon = true; it.priority = Thread.MIN_PRIORITY }.start() }

        /** The hand in its own picture, for [Reach]: from, to and both radii of every bone, metres; the open palm or the pinch as it opens. */
        internal fun shape(flat: Boolean) = if (flat) PALM else PINCH
        private val PALM by lazy { bones(palm(0f)) }; private val PINCH by lazy { bones(pinch(SHUT)) }
        private fun bones(l: List<Bone>) = FloatArray(l.size * 6) { i -> val b = l[i / 6]; 0.001f * when (i % 6) { 0 -> b.ax; 1 -> b.ay; 2 -> b.bx; 3 -> b.by; 4 -> b.ra; else -> b.rb } }

        /** For pictures and tests: the sheets, now. */
        internal fun warmed() { begun = true; if (sheets.isEmpty()) sheets = reckon() }
        internal fun reckon(): List<FloatArray> {
            val all = ArrayList<FloatArray>()
            for (p in 0 until POSES) { val f = Field(if (p < 3) pinch(SHUT + (1f - SHUT) * p / 2f) else palm((p - 3) / 2f), 3.6f, 13f)
                all += f.sheet(-99f, -LINE, IN); all += f.sheet(-LINE, 0f, RING); all += f.sheet(0f, 10f, GLOW) }
            val f = Field(climber(), 1.8f, 4f); all += f.sheet(-99f, 0f, PALE) + f.sheet(0f, 1.6f, DEEP)
            val b = Field(listOf(Bone(0f, 0f, 0f, 0.01f, 0f, 0f, 4.2f, 4.2f)), 1.5f, 5.5f); all += b.sheet(-99f, 0f, PALE) + b.sheet(0f, 3.4f, DEEP)
            return all
        }
        private const val LINE = 3.2f; internal const val QUAD = 16; private val ORDER = intArrayOf(0, 1, 2, 0, 2, 3)
        private fun ink(hex: Int) = FloatArray(3) { Math.pow(((hex shr (16 - 8 * it)) and 255) / 255.0, 2.2).toFloat() }
        private val IN = ink(0xA48EFF); /** Strong enough for snow, light enough for a night's rock. */ private val RING = ink(0x7A55F2); private val PALE = ink(0xF1EBFF); private val DEEP = ink(0x5B3BE0); private val GLOW = ink(0x9C84FF)

        /** How far the pinch is shut at its widest: it never opens as far as to be taken for a palm. */ private const val SHUT = 0.62f
        /** A right hand from the side, its pinch at the origin; [shut] 0..1. */
        private fun pinch(shut: Float): List<Bone> {
            val o = 1f - shut; val l = ArrayList<Bone>()
            fun line(ra: Float, rb: Float, vararg p: Float) { val n = p.size / 3 - 1; for (i in 0 until n) l += Bone(p[i * 3], p[i * 3 + 1], p[i * 3 + 2], p[i * 3 + 3], p[i * 3 + 4], p[i * 3 + 5], ra + (rb - ra) * i / n, ra + (rb - ra) * (i + 1) / n) }
            // The other three are folded: open, they would make it look like the palm from afar.
            line(9.5f, 8.5f, 98f, 22f, -26f, 84f, 39f, -24f, 72f, 26f, -20f)
            line(10f, 9f, 88f, 28f, -18f, 72f, 43f, -16f, 58f, 28f, -14f)
            line(10.5f, 9f, 76f, 32f, -9f, 58f, 44f, -8f, 45f, 28f, -6f)
            line(23f, 23f, 66f, 14f, -8f, 86f, 12f, -14f); line(23f, 20f, 72f, 0f, -8f, 92f, -14f, -12f); line(20f, 18f, 92f, -14f, -12f, 124f, -46f, -16f)
            line(11f, 7.5f, 54f, 26f, 2f, 33f + 8f * o, 41f + 5f * o, 6f, 12f + 10f * o, 27f + 20f * o, 4f, 2f + 6f * o, 8f + 28f * o, 0f)
            line(14f, 8f, 70f, -10f, 6f, 36f, -22f - 9f * o, 10f, 3f + 5f * o, -8f - 26f * o, 2f)
            return l
        }
        /** A right hand lying open, seen from above and in front, the fingers up to the left; the middle of its palm is the origin. [curl] 0..1: how far they are closed. */
        private fun palm(curl: Float): List<Bone> {
            val l = ArrayList<Bone>(); val e = 0.96f; val se = sin(e); val ce = cos(e); val sr = sin(ROLL); val cr = cos(ROLL)
            fun bone(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, ra: Float, rb: Float) {
                val v = ay * se + az * ce; val w = by * se + bz * ce
                l += Bone(ax * cr - v * sr, ax * sr + v * cr, az * se - ay * ce, bx * cr - w * sr, bx * sr + w * cr, bz * se - by * ce, ra, rb)
            }
            bone(0f, -30f, -16f, 0f, -72f, -18f, 32f, 20f); bone(0f, -72f, -18f, 0f, -96f, -20f, 20f, 18f)
            bone(-22f, -30f, -16f, -27f, 30f, -14f, 16f, 13f); bone(0f, -32f, -18f, 0f, 34f, -15f, 20f, 14f); bone(20f, -28f, -16f, 27f, 30f, -14f, 17f, 13f); bone(-29f, 31f, -14f, 29f, 31f, -14f, 12.6f, 12.6f)
            for (i in 0..3) {
                var x = -31.5f + 21f * i; var y = 34f; var z = -13f; val out = (i - 1.5f) * 0.19f; val long = floatArrayOf(58f, 74f, 82f, 74f)[i]; var a = 0.02f + 0.55f * curl
                for (s in 0..2) { val d = long * floatArrayOf(0.45f, 0.31f, 0.24f)[s]; val nx = x + d * cos(a) * out; val ny = y + d * cos(a); val nz = z + d * sin(a); bone(x, y, z, nx, ny, nz, 8.8f - 0.7f * s, 8.1f - 0.7f * s); x = nx; y = ny; z = nz; a += 0.10f + 1.35f * curl }
            }
            val c = curl; bone(26f, -22f, -12f, 58f - 10f * c, 2f, -6f + 10f * c, 14f, 11f); bone(58f - 10f * c, 2f, -6f + 10f * c, 74f - 44f * c, 32f - 10f * c, -2f + 24f * c, 11f, 8.5f)
            return l
        }
        private const val ROLL = 0.80f
        /** A climber with a bobble hat, feet at the origin: a shape only, about as large as the real ones. */
        private fun climber() = listOf(Bone(-3.6f, 2.4f, 0f, -3f, 11f, 0f, 2.6f, 3f), Bone(3.6f, 2.4f, 0f, 3f, 11f, 0f, 2.6f, 3f), Bone(0f, 13f, 0f, 0f, 20f, 0f, 6.6f, 5.6f),
            Bone(-5f, 21f, 0f, -11f, 15f, 0f, 2.4f, 2.4f), Bone(5f, 21f, 0f, 11.5f, 28f, 0f, 2.4f, 2.4f), Bone(0f, 32f, 0f, 0f, 33f, 0f, 7.4f, 7f), Bone(0f, 42f, 0f, 0.01f, 42f, 0f, 2.8f, 2.8f))
    }

    /** The outline of all [bones] together as one: how far each point of a grid lies outside it. Flat: with depth, seams would open for an eye a little to the side. */
    private class Field(private val bones: List<Bone>, private val g: Float, more: Float) {
        private val x0 = bones.minOf { min(it.ax - it.ra, it.bx - it.rb) } - more; private val y0 = bones.minOf { min(it.ay - it.ra, it.by - it.rb) } - more
        private val nx = ((bones.maxOf { maxOf(it.ax + it.ra, it.bx + it.rb) } + more - x0) / g).toInt() + 2; private val ny = ((bones.maxOf { maxOf(it.ay + it.ra, it.by + it.rb) } + more - y0) / g).toInt() + 2
        /** Four numbers a point: x, y, 0, how far outside. */
        private val v = FloatArray(nx * ny * 4)
        init {
        for (j in 0 until ny) for (i in 0 until nx) {
            val x = x0 + i * g; val y = y0 + j * g; var d = 1e9f
            for (b in bones) {
                val ex = b.bx - b.ax; val ey = b.by - b.ay; val t = (((x - b.ax) * ex + (y - b.ay) * ey) / (ex * ex + ey * ey).coerceAtLeast(1e-6f)).coerceIn(0f, 1f)
                val px = x - b.ax - ex * t; val py = y - b.ay - ey * t; val r = b.ra + (b.rb - b.ra) * t; val l = sqrt(px * px + py * py)
                if (l - r < d) d = l - r
            }
            val o = (j * nx + i) * 4; v[o] = x; v[o + 1] = y; v[o + 3] = d
        }
            // The bones' own distances are too short where two of them meet, which would draw specks of edge inside the hand: there the way to the outline counts.
            // And between two fingers there is no room for a halo: what a ball of [NARROW] cannot reach stays dark.
            // Small things have no halo and no fingers.
            if (more > 2 * NARROW) {
            // A crease finer than [FINE], as along a thumb that lies against the hand, would only be a string of specks: it closes.
            val fine = level(FINE); for (o in 0 until v.size step 4) if (v[o + 3] in 0f..FINE && away(v[o], v[o + 1], fine) > FINE) v[o + 3] = -0.01f
            val rim = level(0f); val round = level(NARROW)
            for (o in 0 until v.size step 4) { val d = v[o + 3]; if (d < 0f) v[o + 3] = -away(v[o], v[o + 1], rim) else if (d < NARROW) v[o + 3] = maxOf(NARROW - away(v[o], v[o + 1], round), min(d, GAP)) } }
        }
        /** The line at distance [at], as pieces of two ends. */
        private fun level(at: Float): FloatArray {
            var out = FloatArray(1024); var n = 0
            for (j in 0 until ny - 1) for (i in 0 until nx - 1) for (h in 0..1) {
                val c = if (h == 0) intArrayOf(j * nx + i, j * nx + i + 1, (j + 1) * nx + i + 1) else intArrayOf(j * nx + i, (j + 1) * nx + i + 1, (j + 1) * nx + i); var k = 0
                if (n + 4 > out.size) out = out.copyOf(out.size * 2)
                for (e in 0..2) { val p = c[e] * 4; val q = c[(e + 1) % 3] * 4; if ((v[p + 3] < at) == (v[q + 3] < at) || k == 2) continue
                    val u = (at - v[p + 3]) / (v[q + 3] - v[p + 3]); out[n + k * 2] = v[p] + (v[q] - v[p]) * u; out[n + k * 2 + 1] = v[p + 1] + (v[q + 1] - v[p + 1]) * u; k++ }
                if (k == 2) n += 4
            }
            return out.copyOf(n)
        }
        private fun away(x: Float, y: Float, l: FloatArray): Float {
            var m = 1e9f
            for (o in l.indices step 4) { val ex = l[o + 2] - l[o]; val ey = l[o + 3] - l[o + 1]; val u = (((x - l[o]) * ex + (y - l[o + 1]) * ey) / (ex * ex + ey * ey).coerceAtLeast(1e-9f)).coerceIn(0f, 1f); val dx = x - l[o] - ex * u; val dy = y - l[o + 1] - ey * u; m = min(m, dx * dx + dy * dy) }
            return sqrt(m)
        }

        private var out = FloatArray(QUAD * 256); private var n = 0; private var ink = 0f
        /** What lies between [lo] and [hi] outside the outline (inside is less than 0), as quads that meet and never overlap, all of one color. */
        fun sheet(lo: Float, hi: Float, color: FloatArray): FloatArray {
            ink = Slim.pack(color[0], color[1], color[2]); n = 0; val a = FloatArray(5 * 8); val b = FloatArray(5 * 8)
            fun whole(i: Int, j: Int): Boolean { if (i >= nx - 1) return false; for (k in 0..3) if (v[((j + k / 2) * nx + i + k % 2) * 4 + 3] !in lo..hi) return false; return true }
            for (j in 0 until ny - 1) { var i = -1; while (++i < nx - 1) {
                // Squares that lie wholly inside are drawn as one with those beside them.
                var run = 0; while (run < RUN && whole(i + run, j)) run++
                val e = i + maxOf(run, 1); val c = intArrayOf(j * nx + i, j * nx + e, (j + 1) * nx + e, (j + 1) * nx + i)
                if (run > 0) { for (k in 0..3) System.arraycopy(v, c[k] * 4, a, k * 4, 4); emit(a, 0, 1, 2, 3); i += run - 1; continue }
                for (h in 0..1) {
                    for ((k, w) in (if (h == 0) intArrayOf(0, 1, 2) else intArrayOf(0, 2, 3)).withIndex()) System.arraycopy(v, c[w] * 4, a, k * 4, 4)
                    val m = cut(b, cut(a, 3, b, lo, 1f), a, hi, -1f)
                    when { m == 3 -> emit(a, 0, 1, 2, 2); m == 4 -> emit(a, 0, 1, 2, 3); m == 5 -> { emit(a, 0, 1, 2, 3); emit(a, 0, 3, 4, 4) } }
                }
            } }
            return out.copyOf(n * QUAD)
        }
        private companion object { const val RUN = 6; const val NARROW = 6f; const val GAP = 1.3f; const val FINE = 1.6f }
        /** The part of a polygon of [m] corners on the side [s] of [at]; the number of corners in [to]. */
        private fun cut(from: FloatArray, m: Int, to: FloatArray, at: Float, s: Float): Int {
            var k = 0
            for (i in 0 until m) { val p = i * 4; val q = (i + 1) % m * 4; val dp = (from[p + 3] - at) * s; val dq = (from[q + 3] - at) * s
                if (dp >= 0f) { System.arraycopy(from, p, to, k * 4, 4); k++ }
                if (dp > 0f && dq < 0f || dp < 0f && dq > 0f) { val t = dp / (dp - dq); for (c in 0..3) to[k * 4 + c] = from[p + c] + (from[q + c] - from[p + c]) * t; k++ } }
            return k
        }
        private fun emit(a: FloatArray, i: Int, j: Int, k: Int, l: Int) {
            if ((n + 1) * QUAD > out.size) out = out.copyOf(out.size * 2)
            var c = 0
            for (p in intArrayOf(i, j, k, l)) { val o = n * QUAD + c * 4; for (e in 0..2) out[o + e] = a[p * 4 + e] * 0.001f; out[o + 3] = ink; c++ }
            n++
        }
    }
}
