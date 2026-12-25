package com.pico.spatial.core.ecs.resource
import com.pico.spatial.core.ecs.BoundingBox
import com.pico.spatial.core.math.*
import java.nio.*
enum class MeshIndexSizeType { UNSIGNED_SHORT, UNSIGNED_INT }
enum class MeshVertexAttribute { POSITION, COLOR, UV0, UV1 }
enum class MeshVertexAttributeType { FLOAT2, FLOAT3, FLOAT4, UBYTE4 }
enum class PrimitiveType { TRIANGLES }
enum class MaterialCullingMode { NONE }
open class Material { fun close() {} }
class UnlitMaterial : Material() { var c = Color4(1f, 1f, 1f); var see = 1f; fun setOpacity(o: Float) { see = o }; fun setBaseColor(x: Color4) { c = x }; fun setCullingMode(m: MaterialCullingMode) {}; fun setApplyToneMapping(b: Boolean) {}; companion object { fun create() = UnlitMaterial() } }
class RawMeshStreamLayout(val bufferSlot: Int, val stride: Int)
class RawMeshStreamAttribute(val a: MeshVertexAttribute, val t: MeshVertexAttributeType, val isNormalized: Boolean = false, val recordByteOffset: Int = 0)
class Desc(val stride: Int, val v: Int, val bytes: Boolean) : AutoCloseable { override fun close() {} }
class RawMeshDescriptorBuilder : AutoCloseable { private var s = 0; private var v = 0; private var b = false
    fun streamLayout(l: RawMeshStreamLayout) = apply { s = l.stride }; fun streamAttribute(a: RawMeshStreamAttribute) = apply { if (a.t == MeshVertexAttributeType.UBYTE4) b = true }; fun vertexCount(n: Int) = apply { v = n }; fun indexCount(n: Int) = this; fun indexType(t: MeshIndexSizeType) = this; fun isDynamic(d: Boolean) = this; fun boundingBox(b: BoundingBox) = this; fun addSubMesh(a: Int, b: Int, c: Int, n: String, p: PrimitiveType) = this; fun build() = Desc(s, v, b); override fun close() {} }
class RawMesh(val d: Desc) : AutoCloseable { val vb: ByteBuffer = ByteBuffer.allocate(d.stride * d.v).order(ByteOrder.nativeOrder())
    fun populateVertexBuffer(i: Int, f: (ByteBuffer) -> Boolean) = f(vb.duplicate().order(ByteOrder.nativeOrder())); fun populateIndicesBuffer(f: (ByteBuffer) -> Boolean) = f(ByteBuffer.allocate(d.v * 6 + 64)); override fun close() {}
    companion object { fun create(d: Desc) = RawMesh(d) } }
class MeshResource(val raw: RawMesh, val name: String) { fun close() {}; fun updateRawMeshVertexBuffer(i: Int, f: (ByteBuffer) -> Boolean) = if (refuse) false else if (!weigh) f(raw.vb) else raw.vb.duplicate().order(ByteOrder.nativeOrder()).let { b -> val used = Used(b); f(b) && sent(used.bytes(raw.vb), name) }; companion object { fun createWithRawMesh(r: RawMesh, n: String) = MeshResource(r, n) } }

/** Bytes given to updates since somebody set it to 0: whole buffers, as the SDK takes them. */
var sentBytes = 0
/** True: no upload is taken, as when the renderer has no free copy. */
var refuse = false
/** False: nothing is counted, and nothing allocated for it. */
var weigh = true
val sentBy = HashMap<String, Int>()
val sentCalls = HashMap<String, Int>()
private fun sent(n: Int, name: String): Boolean { sentBytes += n; sentCalls[name] = (sentCalls[name] ?: 0) + 1; sentBy[name] = (sentBy[name] ?: 0) + n; return true }

/** How much of a buffer an update wrote: the views handed out share its bytes, so a changed mark at the end of what was put is found by looking at the last byte that is not the filler. */
class Used(b: ByteBuffer) {
    private val old = ByteArray(b.capacity()).also { b.duplicate().get(it) }
    init { val d = b.duplicate(); while (d.hasRemaining()) d.put(FILL) }
    /** Bytes up to the last one written; the rest gets back what it held. */
    fun bytes(b: ByteBuffer): Int {
        var n = b.capacity(); while (n >= 4 && b.get(n - 1) == FILL && b.get(n - 2) == FILL && b.get(n - 3) == FILL && b.get(n - 4) == FILL) n -= 4
        for (i in n until b.capacity()) b.put(i, old[i]); return n
    }
    private companion object { const val FILL: Byte = 0x7B }
}
