package com.jamesashley.expedition.figure

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * A model file of art/ (.sxm, format in art/README.md): named parts, each about its own pivot. Lengths are turned from
 * the file's metres into millimetres. Plain Kotlin; may be read on any thread.
 * Example: `val ada = Sxm.read(ByteBuffer.wrap(context.assets.open("models/ada.sxm").use { it.readBytes() }))`.
 */
class Sxm(val parts: List<Part>) {
    /**
     * [pivot] in the model's frame; [pos] and [nor] three floats a vertex, from the pivot; [face] four vertices a face,
     * counter-clockwise from outside, split as 0 1 2 and 0 2 3 (a triangle repeats its last). [paint] is an index into
     * the palette or [PARKA]; [shade] 200 is plain.
     */
    class Part(val name: String, val pivot: FloatArray, val pos: FloatArray, val nor: FloatArray, val face: IntArray, val paint: IntArray, val shade: IntArray) {
        val faces get() = paint.size

        /**
         * Every face for a baked mesh: [draw] gets its number, its corners in the model's frame in millimetres (twelve
         * floats, used again for the next face) and its normal (three). For props: `part.each { f, p, n -> val k = part.shade[f] / 200f ... }`.
         */
        inline fun each(draw: (f: Int, p: FloatArray, n: FloatArray) -> Unit) {
            val p = FloatArray(12); val n = FloatArray(3)
            for (f in 0 until faces) {
                for (k in 0..3) for (q in 0..2) p[k * 3 + q] = pos[face[f * 4 + k] * 3 + q] + pivot[q]
                for (q in 0..2) n[q] = nor[face[f * 4] * 3 + q]
                draw(f, p, n)
            }
        }
    }

    operator fun get(name: String): Part? = parts.firstOrNull { it.name == name }

    companion object {
        /** The paint of whoever wears it. */
        const val PARKA = 255
        private const val MM = 1000f
        private const val MOST = 65535

        /** Reads a whole file from [b]'s position. Throws IllegalArgumentException on anything that is not a sound .sxm. */
        fun read(b: ByteBuffer): Sxm {
            b.order(ByteOrder.LITTLE_ENDIAN)
            require(b.remaining() >= 8 && b.get() == 'S'.code.toByte() && b.get() == 'X'.code.toByte() && b.get() == 'M'.code.toByte() && b.get() == '1'.code.toByte()) { "not an .sxm file" }
            fun count(what: String, bytes: Int): Int {
                require(b.remaining() >= 4) { "the file ends before the $what" }
                val n = b.getInt(); require(n in 0..MOST && n.toLong() * bytes <= b.remaining()) { "$n $what do not fit in the file" }; return n
            }
            val parts = List(count("parts", 1)) {
                val name = ByteArray(count("letters", 1)).also { b.get(it) }.toString(Charsets.US_ASCII)
                require(b.remaining() >= 12) { "$name: no pivot" }
                val pivot = FloatArray(3) { b.getFloat() * MM }
                val nv = count("vertices", 24); val pos = FloatArray(nv * 3); val nor = FloatArray(nv * 3)
                for (v in 0 until nv) { for (k in 0..2) pos[v * 3 + k] = b.getFloat() * MM; for (k in 0..2) nor[v * 3 + k] = b.getFloat() }
                val nf = count("faces", 12); val face = IntArray(nf * 4); val paint = IntArray(nf); val shade = IntArray(nf)
                for (f in 0 until nf) {
                    for (k in 0..3) { val i = b.getShort().toInt() and 0xFFFF; require(i < nv) { "$name: face $f names vertex $i of $nv" }; face[f * 4 + k] = i }
                    paint[f] = b.get().toInt() and 0xFF; shade[f] = b.get().toInt() and 0xFF; b.getShort()
                }
                Part(name, pivot, pos, nor, face, paint, shade)
            }
            require(!b.hasRemaining()) { "${b.remaining()} bytes left over" }
            return Sxm(parts)
        }
    }
}
