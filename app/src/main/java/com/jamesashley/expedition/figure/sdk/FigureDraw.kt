package com.jamesashley.expedition.figure.sdk

import android.util.Log
import com.jamesashley.expedition.figure.Batch
import com.jamesashley.expedition.figure.Bone
import com.jamesashley.expedition.figure.Figure
import com.jamesashley.expedition.figure.Flesh
import com.jamesashley.expedition.figure.Light
import com.jamesashley.expedition.figure.Rig
import com.jamesashley.expedition.kit.scene.Uploads
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.scene.PARKED
import com.jamesashley.expedition.kit.scene.flat
import com.jamesashley.expedition.kit.scene.place
import com.pico.spatial.core.ecs.BoundingBox
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.MeshIndexSizeType
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.MeshVertexAttribute
import com.pico.spatial.core.ecs.resource.MeshVertexAttributeType
import com.pico.spatial.core.ecs.resource.PrimitiveType
import com.pico.spatial.core.ecs.resource.RawMesh
import com.pico.spatial.core.ecs.resource.RawMeshDescriptorBuilder
import com.pico.spatial.core.ecs.resource.RawMeshStreamAttribute
import com.pico.spatial.core.ecs.resource.RawMeshStreamLayout
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import kotlin.math.max
import kotlin.math.sqrt

/**
 * How figures get onto the screen: the one thing to exchange when a measurement says so. Main thread only.
 * Each frame: [begin], [add] every [Figure] that was stepped, [end]. When the scene goes: take the root off, then [close].
 */
interface FigureDraw {
    val light: Light
    /** What the last frame cost: our own writing and the SDK's calls, ns; bytes sent; entities that are kept. */
    val writeNs: Long
    val callNs: Long
    val bytes: Int
    val entities: Int
    fun begin(eye: Vector3)
    fun add(f: Figure)
    /** False: the SDK took nothing this frame; the next one makes up for it. */
    fun end(): Boolean
    fun close()
}

/** Four corners a quad, 16 bytes each: three floats and the colour in four bytes, linear. */
private const val VERTEX_BYTES = Batch.STRIDE * 4

private fun rawMesh(name: String, quads: Int, dynamic: Boolean, box: BoundingBox, from: FloatArray): MeshResource {
    require(quads in 1..16383) { "$name: $quads quads do not fit a 16-bit index" }
    val desc = RawMeshDescriptorBuilder().use { b ->
        b.streamLayout(RawMeshStreamLayout(bufferSlot = 0, stride = VERTEX_BYTES))
            .streamAttribute(RawMeshStreamAttribute(MeshVertexAttribute.POSITION, MeshVertexAttributeType.FLOAT3, recordByteOffset = 0))
            .streamAttribute(RawMeshStreamAttribute(MeshVertexAttribute.COLOR, MeshVertexAttributeType.UBYTE4, isNormalized = true, recordByteOffset = 12))
            .vertexCount(quads * 4).indexCount(quads * 6).indexType(MeshIndexSizeType.UNSIGNED_SHORT).isDynamic(dynamic).boundingBox(box)
            .addSubMesh(0, quads * 6, 0, name, PrimitiveType.TRIANGLES)
            .build()
    }
    return desc.use { d ->
        RawMesh.create(d).use { raw ->
            check(raw.populateVertexBuffer(0) { bb -> bb.asFloatBuffer().put(from, 0, quads * 4 * Batch.STRIDE); true }) { "$name: vertex write refused" }
            check(raw.populateIndicesBuffer { bb ->
                for (q in 0 until quads) { val v = q * 4; val o = q * 12
                    bb.putShort(o, v.toShort()); bb.putShort(o + 2, (v + 1).toShort()); bb.putShort(o + 4, (v + 2).toShort())
                    bb.putShort(o + 6, v.toShort()); bb.putShort(o + 8, (v + 2).toShort()); bb.putShort(o + 10, (v + 3).toShort()) }
                true
            }) { "$name: index write refused" }
            MeshResource.createWithRawMesh(raw, name)
        }
    }
}

/**
 * All figures in one mesh of at most [cap] quads, written anew each frame without the faces that look away: one entity,
 * one upload, no parts to come apart. [centre] and [half]: a box round everywhere they can be, for the SDK's culling.
 * While all of them only stand and breathe ([Figure.resting]) and nobody is close, every other frame is neither written nor
 * sent: the mesh keeps the one before. [near]: only that many, the nearest, are drawn whole; the others without their smallest pieces.
 */
class OneMesh(private val root: Entity, cap: Int, centre: Vector3, half: Vector3, private val near: Int = Int.MAX_VALUE) : FigureDraw {
    private val batch = Batch(cap)
    private val mesh = rawMesh("figures", cap, true, BoundingBox(center = centre, halfExtent = half), batch.out)
    private val mat = flat()
    private val entity: Entity = ModelEntity(mesh, mat).place(Vector3(0f, 0f, 0f)).also { root.addChild(it) }
    override val light get() = batch.light
    override var writeNs = 0L; private set
    override var callNs = 0L; private set
    override var bytes = 0; private set
    override val entities = 1
    /** Quads that did not fit in the last frame. */
    val lost get() = batch.lost
    val quads get() = batch.count

    // The renderer goes round several copies of the mesh: what was drawn lately and is not now must be blanked in each.
    private val past = IntArray(4); private var at = 0; private var whole = 4
    private var gone = false
    /** The last frame was left out; and how many figures the last one sent had. */
    private var skipped = false; private var sentOf = 0
    private val far = FloatArray(16); private val list = arrayOfNulls<Figure>(16); private var n = 0
    private var ex = 0f; private var ey = 0f; private var ez = 0f

    override fun begin(eye: Vector3) { batch.begin(); ex = eye.x; ey = eye.y; ez = eye.z; batch.eye(ex, ey, ez); writeNs = 0; n = 0 }

    override fun add(f: Figure) {
        if (n < list.size) { list[n] = f; far[n] = (f.x - ex) * (f.x - ex) + (f.y - ey) * (f.y - ey) + (f.z - ez) * (f.z - ez); n++ }
    }

    override fun end(): Boolean {
        val t = System.nanoTime()
        var rest = whole == 0 && n > 0 && !skipped && sentOf == n; for (i in 0 until n) if (!list[i]!!.resting || far[i] < CLOSE * CLOSE) rest = false
        skipped = rest; if (rest) { callNs = 0; bytes = 0; return true }
        for (i in 0 until n) { var before = 0; for (j in 0 until n) if (far[j] < far[i] || far[j] == far[i] && j < i) before++; list[i]!!.write(batch, before >= near) }
        val count = batch.count; var used = count
        for (h in past) used = max(used, h)
        if (whole > 0) used = batch.cap // the first times all of it: a copy may hold what another mesh left there
        val out = batch.out; if (used > count) out.fill(0f, count * 4 * Batch.STRIDE, used * 4 * Batch.STRIDE)
        val t1 = System.nanoTime(); writeNs += t1 - t; callNs = 0; bytes = 0
        if (used == 0) return true
        if (gone || !Uploads.open(t1)) return false
        val floats = used * 4 * Batch.STRIDE
        val ok = runCatching { mesh.updateRawMeshVertexBuffer(0) { bb -> bb.asFloatBuffer().put(out, 0, floats); true } }.getOrDefault(false)
        callNs = System.nanoTime() - t1
        // A call that waited means the renderer has no free copy: every mesh lets it be for a moment, or each would wait its own half second (headset, 2026-12-25, 10:04:59: twelve in a row).
        Uploads.after(callNs, ok)
        if (callNs > 100_000_000L) Log.w(Kit.TAG, "figures: upload blocked ${callNs / 1_000_000} ms (ok=$ok); all uploads hold")
        if (ok) { bytes = floats * 4; past[at] = count; at = (at + 1) and 3; if (whole > 0) whole--; sentOf = n }
        return ok
    }

    override fun close() {
        if (gone) return
        gone = true; runCatching { entity.removeFromParent() }; runCatching { mesh.close() }; runCatching { mat.close() }
    }

    private companion object { /** Nearer to the eye than this, m, a hop at half the rate could be seen. */ const val CLOSE = 0.5f }
}

/** One dynamic mesh of figures: what is written into [batch] is sent, and what the renderer's copies still hold of earlier times is blanked. */
private class Sheet(root: Entity, name: String, cap: Int, centre: Vector3, half: Vector3, mat: com.pico.spatial.core.ecs.resource.UnlitMaterial) {
    val batch = Batch(cap)
    private val mesh = rawMesh(name, cap, true, BoundingBox(center = centre, halfExtent = half), batch.out)
    private val entity: Entity = ModelEntity(mesh, mat).place(Vector3(0f, 0f, 0f)).also { root.addChild(it) }
    private val past = IntArray(4); private var at = 0; private var whole = 4
    var callNs = 0L; private set
    /** Bytes sent, 0 when there was nothing to send, -1 when the SDK took none. */
    fun send(): Int {
        val count = batch.count; var used = count; for (h in past) used = max(used, h); if (whole > 0) used = batch.cap
        callNs = 0; if (used == 0) return 0
        val out = batch.out; if (used > count) out.fill(0f, count * 4 * Batch.STRIDE, used * 4 * Batch.STRIDE)
        val floats = used * 4 * Batch.STRIDE; val t = System.nanoTime(); if (!Uploads.open(t)) return -1
        val ok = runCatching { mesh.updateRawMeshVertexBuffer(0) { bb -> bb.asFloatBuffer().put(out, 0, floats); true } }.getOrDefault(false)
        callNs = System.nanoTime() - t; Uploads.after(callNs, ok)
        if (!ok) return -1
        past[at] = count; at = (at + 1) and 3; if (whole > 0) whole--; return floats * 4
    }
    fun close() { runCatching { entity.removeFromParent() }; runCatching { mesh.close() } }
}

/**
 * Movers and resters in two meshes, never both sent in one frame. Whoever has only stood and breathed for [CALM] frames goes over to the
 * second mesh and is then still, to the last corner, until something moves them; that mesh is sent [SENDS] times after a change
 * (every copy the renderer goes round needs it, ADR-0003) and then costs nothing. In those frames the movers keep the frame before.
 * The resters are written again when the eye has gone [LOOK] m, or the back sides left out would show. A way for [Bench] to measure, not yet in the game.
 */
class TwoMeshes(root: Entity, cap: Int, centre: Vector3, half: Vector3) : FigureDraw {
    private val mat = flat(); private val moving = Sheet(root, "movers", cap, centre, half, mat); private val still = Sheet(root, "resters", cap, centre, half, mat)
    override val light get() = moving.batch.light
    override var writeNs = 0L; private set
    override var callNs = 0L; private set
    override var bytes = 0; private set
    override val entities = 2
    /** Frames in which nothing at all was sent, and those the resters took from the movers. */
    var idle = 0; private set
    var taken = 0; private set
    private val list = arrayOfNulls<Figure>(16); private var n = 0; private val calm = IntArray(16); private val rests = BooleanArray(16); private var toSend = 0; private var turn = false
    private var ex = 0f; private var ey = 0f; private var ez = 0f; private var lx = 0f; private var ly = 0f; private var lz = 0f; private var movers = 0

    override fun begin(eye: Vector3) { ex = eye.x; ey = eye.y; ez = eye.z; n = 0; writeNs = 0; callNs = 0; bytes = 0 }
    override fun add(f: Figure) { if (n < list.size) list[n++] = f }

    override fun end(): Boolean {
        val t = System.nanoTime(); var changed = false; var going = 0
        for (i in 0 until n) { calm[i] = if (list[i]!!.resting) calm[i] + 1 else 0; val r = calm[i] > CALM; if (r != rests[i]) { rests[i] = r; changed = true }; if (!r) going++ }
        val dx = ex - lx; val dy = ey - ly; val dz = ez - lz; if (dx * dx + dy * dy + dz * dz > LOOK * LOOK) changed = true
        if (changed) { lx = ex; ly = ey; lz = ez; fill(still, true); toSend = SENDS; turn = true }
        // For the game two things are missing: [Figure] goes on breathing and turning its head while its picture here is frozen, so it would jump when it
        // comes back (its clock must stop too); and in the frame of the change it is in both meshes or in the old one only.
        if (toSend > 0 && turn) { turn = false; writeNs = System.nanoTime() - t; taken++; return sent(still.send(), still).also { if (it) toSend-- else turn = true } }
        turn = true; if (going == 0 && movers == 0) { idle++; writeNs = System.nanoTime() - t; return true }
        fill(moving, false); movers = if (going > 0) SENDS else movers - 1; writeNs = System.nanoTime() - t
        return sent(moving.send(), moving)
    }
    private fun fill(s: Sheet, rest: Boolean) { s.batch.begin(); s.batch.eye(ex, ey, ez); for (i in 0 until n) if (rests[i] == rest) list[i]!!.write(s.batch) }
    private fun sent(b: Int, s: Sheet): Boolean { callNs = s.callNs; bytes = max(0, b); return b >= 0 }
    override fun close() { moving.close(); still.close(); runCatching { mat.close() } }

    private companion object { const val CALM = 20; const val SENDS = 4; /** Less than [Batch]'s own allowance for an eye, 45 mm. */ const val LOOK = 0.03f }
}

/**
 * Each bone's flesh baked once into a mesh of its own, and only the entities moved: no upload, but some seventeen
 * entities a climber. The light is baked at rest and turns with the part, and a limb does not stretch.
 */
class ManyParts(private val root: Entity, rigs: List<Rig>) : FigureDraw {
    private class Part(val e: Entity, val move: TransformComponent, val bone: Int, val face: Int) { var there = false }
    private val mat = flat(); private val meshes = ArrayList<MeshResource>(); private val parts = HashMap<Rig, List<Part>>()
    override val light = Light()
    override var writeNs = 0L; private set
    override var callNs = 0L; private set
    override val bytes = 0
    override val entities get() = parts.values.sumOf { it.size }

    init {
        val batch = Batch(1200); batch.cull = false; val m = FloatArray(12); m[0] = 0.001f; m[5] = 0.001f; m[10] = 0.001f
        fun bake(name: String, f: List<Flesh>): Entity {
            batch.begin(); for (x in f) batch.add(x, m, 0, 1f, 1f, 1f)
            val mesh = rawMesh(name, batch.count, false, BoundingBox(center = Vector3(0f, 0f, 0f), halfExtent = Vector3(0.04f, 0.04f, 0.04f)), batch.out)
            meshes.add(mesh); return ModelEntity(mesh, mat).place(PARKED).also { root.addChild(it) }
        }
        fun part(e: Entity, b: Int, face: Int) = Part(e, e.components[TransformComponent::class.java]!!, b, face)
        for (r in rigs) parts[r] = r.flesh.groupBy { it.bone }.map { (b, f) -> part(bake("figure ${r.id} ${Bone.entries[b]}", f), b, -1) } +
            r.faces.mapIndexed { i, f -> part(bake("figure ${r.id} face $i", listOf(f)), Bone.Head.ordinal, i) }
    }

    override fun begin(eye: Vector3) { writeNs = 0; callNs = 0 }

    override fun add(f: Figure) {
        val all = parts[f.rig] ?: return; val b = f.bones
        for (i in all.indices) {
            val p = all[i]; val t = System.nanoTime()
            if (!f.visible || p.face >= 0 && p.face != f.face.ordinal) { if (p.there) { p.move.setPosition(PARKED); p.there = false; callNs += System.nanoTime() - t }; continue }
            val o = p.bone * 12
            val s = sqrt(b[o] * b[o] + b[o + 4] * b[o + 4] + b[o + 8] * b[o + 8]); val s1 = sqrt(b[o + 1] * b[o + 1] + b[o + 5] * b[o + 5] + b[o + 9] * b[o + 9]); val s2 = sqrt(b[o + 2] * b[o + 2] + b[o + 6] * b[o + 6] + b[o + 10] * b[o + 10])
            val at = Vector3(b[o + 3], b[o + 7], b[o + 11]); val q = quat(b[o] / s, b[o + 1] / s1, b[o + 2] / s2, b[o + 4] / s, b[o + 5] / s1, b[o + 6] / s2, b[o + 8] / s, b[o + 9] / s1, b[o + 10] / s2)
            val k = 1000f * minOf(s, s1, s2); val size = Vector3(k, k, k)
            val t1 = System.nanoTime(); writeNs += t1 - t
            p.move.setPosition(at); p.move.quaternion = q; p.move.setScaleVector(size); p.there = true
            callNs += System.nanoTime() - t1
        }
    }

    private fun quat(a: Float, b: Float, c: Float, d: Float, e: Float, f: Float, g: Float, h: Float, i: Float): Quat {
        val w = a + e + i
        return if (w > 0f) { val s = sqrt(w + 1f) * 2f; Quat((h - f) / s, (c - g) / s, (d - b) / s, s / 4f) }
        else if (a > e && a > i) { val s = sqrt(1f + a - e - i) * 2f; Quat(s / 4f, (b + d) / s, (c + g) / s, (h - f) / s) }
        else if (e > i) { val s = sqrt(1f + e - a - i) * 2f; Quat((b + d) / s, s / 4f, (f + h) / s, (c - g) / s) }
        else { val s = sqrt(1f + i - a - e) * 2f; Quat((c + g) / s, (f + h) / s, s / 4f, (d - b) / s) }
    }

    override fun end() = true
    override fun close() {
        for (l in parts.values) for (p in l) runCatching { p.e.removeFromParent() }
        parts.clear(); for (m in meshes) runCatching { m.close() }; meshes.clear(); runCatching { mat.close() }
    }
}
