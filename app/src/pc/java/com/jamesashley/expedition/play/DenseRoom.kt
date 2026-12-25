package com.jamesashley.expedition.play

import com.jamesashley.expedition.kit.platform.Soup
import com.jamesashley.expedition.sim.P3
import com.pico.spatial.core.math.Vector3
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * PICO's own emulator room as its scan gives it to the game, 96,414 triangles (tools/studio/rooms/emulator-room.f32.gz, fetched on 2026-12-25; nobody's home): 11.3 by 6.3 m,
 * eight pieces that carry a mountain, the player on [eye] before the bed. In it full-24 found no second place. The game writes a room of its own as `room.f32` when the flag file
 * `survey` is there (RoomSurfaces.kt): nine floats a triangle, little endian; `ROOM=<file>` reads that instead. [made]: rooms as dense, made up.
 */
internal object DenseRoom {
    val eye = P3(-0.46f, 1.44f, -1.98f)
    val tris: FloatArray by lazy { val f = java.io.File(System.getenv("ROOM") ?: "tools/studio/rooms/emulator-room.f32.gz"); read(if (f.name.endsWith(".gz")) java.util.zip.GZIPInputStream(f.inputStream()).use { it.readBytes() } else f.readBytes()) }
    private fun read(a: ByteArray): FloatArray { val b = java.nio.ByteBuffer.wrap(a).order(java.nio.ByteOrder.LITTLE_ENDIAN).asFloatBuffer(); return FloatArray(b.remaining()).also { b.get(it) } }

    private const val GRAIN = 0.082f
    /** Another [seed]: the same pieces, other clutter, another roughness. */
    fun made(seed: Int = 24): FloatArray {
        val rnd = Random(seed); val s = Soup()
        /** A sheet from [o] along [u] and [v], in small pieces, each corner up to [rough] beside its place along the normal. */
        fun sheet(o: P3, u: P3, v: P3, rough: Float, grain: Float = GRAIN) {
            val nu = (u.len() / grain).toInt().coerceAtLeast(1); val nv = (v.len() / grain).toInt().coerceAtLeast(1)
            val n = P3(u.y * v.z - u.z * v.y, u.z * v.x - u.x * v.z, u.x * v.y - u.y * v.x).unit()
            val at = Array((nu + 1) * (nv + 1)) { k -> val a = (k % (nu + 1)).toFloat() / nu; val b = (k / (nu + 1)).toFloat() / nv; val r = (rnd.nextFloat() * 2 - 1) * rough
                Vector3(o.x + u.x * a + v.x * b + n.x * r, o.y + u.y * a + v.y * b + n.y * r, o.z + u.z * a + v.z * b + n.z * r) }
            for (j in 0 until nv) for (i in 0 until nu) { val k = j * (nu + 1) + i; s.quad(at[k], at[k + 1], at[k + nu + 2], at[k + nu + 1]) }
        }
        fun box(x: Float, y: Float, z: Float, w: Float, h: Float, d: Float, turn: Float = 0f, rough: Float = 0.006f, grain: Float = GRAIN) {
            val c = cos(turn); val n = sin(turn); val ux = P3(c * w, 0f, -n * w); val uz = P3(n * d, 0f, c * d); val up = P3(0f, h, 0f); val o = P3(x - (ux.x + uz.x) / 2, y, z - (ux.z + uz.z) / 2)
            sheet(o + up, ux, uz, rough, grain); sheet(o, ux, up, rough, grain); sheet(o + uz, ux, up, rough, grain); sheet(o, uz, up, rough, grain); sheet(o + ux, uz, up, rough, grain)
        }
        // The room: 9.6 x 9.2 m, 3.3 m high.
        val x0 = -4.7f; val z0 = -4.9f; val w = 9.6f; val d = 9.2f; val h = 3.3f
        sheet(P3(x0, 0f, z0), P3(w, 0f, 0f), P3(0f, 0f, d), 0.008f); sheet(P3(x0, h, z0), P3(w, 0f, 0f), P3(0f, 0f, d), 0.008f, 0.08f)
        for (z in listOf(z0, z0 + d)) sheet(P3(x0, 0f, z), P3(w, 0f, 0f), P3(0f, h, 0f), 0.01f); for (x in listOf(x0, x0 + w)) sheet(P3(x, 0f, z0), P3(0f, 0f, d), P3(0f, h, 0f), 0.01f)
        // The eight of the log: size, height, distance.
        box(0.4f, 0f, -3.55f, 5.0f, 0.49f, 2.45f); box(-1.45f, 0f, 1.0f, 2.05f, 0.43f, 2.15f, 0.05f, 0.012f); box(3.05f, 0f, 0.5f, 0.35f, 0.86f, 3.30f); box(-3.5f, 0f, -1.9f, 1.24f, 0.52f, 1.95f, 0.1f)
        box(2.2f, 0f, 3.35f, 0.90f, 0.69f, 0.79f, 0.3f); box(-3.0f, 0f, 3.05f, 0.45f, 0.65f, 0.40f); box(1.0f, 0f, 3.15f, 0.77f, 0.38f, 0.71f, 0.5f, 0.012f); box(3.6f, 0f, -2.0f, 0.50f, 1.00f, 0.35f)
        // What lies and hangs about: on the furniture, on the floor, on the walls.
        repeat(26) { val a = rnd.nextFloat() * 6.28f; val r = 1.5f + rnd.nextFloat() * 3f; val x = sin(a) * r; val z = cos(a) * r; val hi = rnd.nextFloat() < 0.4f; val e = 0.06f + rnd.nextFloat() * 0.16f
            box(x.coerceIn(x0 + 0.2f, x0 + w - 0.2f), if (hi) 0.5f else 0f, z.coerceIn(z0 + 0.2f, z0 + d - 0.2f), e, 0.08f + rnd.nextFloat() * 0.35f, e, a, 0.004f, 0.03f) }
        box(0.9f, 2.1f, -1.4f, 0.35f, 0.35f, 0.35f, 0.4f, 0.01f, 0.03f); box(4.6f, 1.3f, -0.5f, 0.12f, 0.7f, 1.6f)
        return s.result()
    }
}
