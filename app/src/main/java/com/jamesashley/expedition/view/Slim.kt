package com.jamesashley.expedition.view

import android.util.Log
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.scene.Pen
import com.pico.spatial.core.ecs.BoundingBox
import com.pico.spatial.core.ecs.resource.MeshIndexSizeType
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.MeshVertexAttribute
import com.pico.spatial.core.ecs.resource.MeshVertexAttributeType
import com.pico.spatial.core.ecs.resource.PrimitiveType
import com.pico.spatial.core.ecs.resource.RawMesh
import com.pico.spatial.core.ecs.resource.RawMeshDescriptorBuilder
import com.pico.spatial.core.ecs.resource.RawMeshStreamAttribute
import com.pico.spatial.core.ecs.resource.RawMeshStreamLayout
import com.pico.spatial.core.math.Vector3
import java.nio.ByteBuffer
import kotlin.math.max

/**
 * A mesh of up to [cap] quads written anew when wanted, 64 bytes a quad where the kit's `Dyn` takes 176: a place in three floats and a linear
 * colour in four bytes, the figures' layout. Draw with [pen], or corner by corner with [color], [point] and [done], between [begin] and [send].
 * Use the `flat` material. [centre] and [half]: a box round everywhere it can be, for the SDK's culling. Main thread; no garbage of its own.
 */
internal class Slim(private val cap: Int, centre: Vector3, half: Vector3, name: String) {
    private val out = FloatArray(cap * QUAD); private var n = 0; private var ink = 0f
    val mesh: MeshResource
    /** What lies under [floor] is cut off, so that nothing shows below a table while the mountain sinks; what reaches over [ceil] is left out. */
    var floor = NONE; var ceil = -NONE
    val pen = Pen(::add)
    val count get() = n
    val full get() = n >= cap
    /** Quads that did not fit, since the start. */
    var lost = 0; private set
    /** Bytes the last [send] gave to the SDK. */
    var sent = 0; private set

    init {
        require(cap in 1..16383) { "$name: $cap quads do not fit a 16-bit index" }
        val desc = RawMeshDescriptorBuilder().use { b ->
            b.streamLayout(RawMeshStreamLayout(bufferSlot = 0, stride = 16))
                .streamAttribute(RawMeshStreamAttribute(MeshVertexAttribute.POSITION, MeshVertexAttributeType.FLOAT3, recordByteOffset = 0))
                .streamAttribute(RawMeshStreamAttribute(MeshVertexAttribute.COLOR, MeshVertexAttributeType.UBYTE4, isNormalized = true, recordByteOffset = 12))
                .vertexCount(cap * 4).indexCount(cap * 6).indexType(MeshIndexSizeType.UNSIGNED_SHORT).isDynamic(true).boundingBox(BoundingBox(center = centre, halfExtent = half))
                .addSubMesh(0, cap * 6, 0, name, PrimitiveType.TRIANGLES)
                .build()
        }
        mesh = desc.use { d -> RawMesh.create(d).use { raw ->
            check(raw.populateVertexBuffer(0) { bb -> bb.asFloatBuffer().put(out); true }) { "$name: vertex write refused" }
            check(raw.populateIndicesBuffer { bb ->
                for (q in 0 until cap) { val v = q * 4; val o = q * 12
                    bb.putShort(o, v.toShort()); bb.putShort(o + 2, (v + 1).toShort()); bb.putShort(o + 4, (v + 2).toShort())
                    bb.putShort(o + 6, v.toShort()); bb.putShort(o + 8, (v + 2).toShort()); bb.putShort(o + 10, (v + 3).toShort()) }
                true
            }) { "$name: index write refused" }
            MeshResource.createWithRawMesh(raw, name)
        } }
    }

    fun begin() { n = 0 }
    fun color(r: Float, g: Float, b: Float) { ink = pack(r, g, b) }
    /** Corner [k] of 0..3 of the quad being written; [done] ends it. */
    fun point(k: Int, x: Float, y: Float, z: Float) { val o = n * QUAD + k * 4; out[o] = x; out[o + 1] = y; out[o + 2] = z; out[o + 3] = ink }
    fun done() { n++ }
    private fun add(p: FloatArray, c: FloatArray) {
        if (p[1] <= floor && p[4] <= floor && p[7] <= floor && p[10] <= floor) return
        if (p[1] > ceil || p[4] > ceil || p[7] > ceil || p[10] > ceil) return
        if (n >= cap) { lost++; return }
        for (k in 0..3) { val i = k * 3; ink = pack(c[i], c[i + 1], c[i + 2]); point(k, p[i], max(p[i + 1], floor), p[i + 2]) }
        n++
    }

    // The renderer goes round several copies: what was drawn lately and is not now is blanked in each, and the first uploads write all of it, for a copy may hold what another mesh left there (Dyn).
    private val past = IntArray(4); private var at = 0; private var whole = 4; private var holdUntil = Long.MIN_VALUE; private var floats = 0
    private val write: (ByteBuffer) -> Boolean = { bb -> bb.asFloatBuffer().put(out, 0, floats); true }
    /** Uploads what was drawn. False: refused, send again next frame. */
    fun send(): Boolean {
        sent = 0; var used = n; for (h in past) used = max(used, h); if (used == 0) return true
        if (whole > 0) used = cap
        val t0 = System.nanoTime(); if (t0 < holdUntil) return false
        if (used > n) out.fill(0f, n * QUAD, used * QUAD)
        floats = used * QUAD
        val ok = try { mesh.updateRawMeshVertexBuffer(0, write) } catch (e: RuntimeException) { false }
        val ms = (System.nanoTime() - t0) / 1_000_000
        // The renderer has no free copy: let it be for a moment.
        if (ms > 100) { holdUntil = System.nanoTime() + 200_000_000L; Log.w(Kit.TAG, "slim: upload blocked $ms ms (ok=$ok, cap $cap); holding uploads") }
        if (ok) { sent = floats * 4; past[at] = n; at = (at + 1) and 3; if (whole > 0) whole-- }
        return ok
    }

    companion object {
        const val NONE = -1e6f; private const val QUAD = 16
        /** Bytes r, g, b, a in memory. Alpha 254: with 255 the bits could be a not-a-number, which a copy may change. */
        fun pack(r: Float, g: Float, b: Float): Float = Float.fromBits((254 shl 24) or (byte(b) shl 16) or (byte(g) shl 8) or byte(r))
        private fun byte(v: Float): Int { val i = (v * 255f + 0.5f).toInt(); return if (i < 0) 0 else if (i > 255) 255 else i }
    }
}
