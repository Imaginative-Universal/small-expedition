@file:JvmName("CountKt")

package com.jamesashley.expedition.film

import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.view.Thrift
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.resource.UnlitMaterial

/** What the mountain's view puts before the eye, at most and on average over a careful climb of each level: meshes drawn, triangles, see-through sheets and how much of a picture of 60 degrees they cover. args: levels, [thrift]. */
fun main(a: Array<String>) {
    if (a.size > 1) Thrift.set(true, "test")
    val eye = Eye(FOOT + P3(0f, .45f, .75f), FOOT + P3(0f, .28f, 0f), 60f)
    for (id in a.getOrElse(0) { "1,2,3,4,5,6,7,8" }.split(',').map { it.toInt() }) {
        var frame = 0; var n = 0; var meshes = 0; var most = 0; var tris = 0L; var mostTris = 0; var sheets = 0; val sizes = java.util.IdentityHashMap<Any, Int>(); var veil = 0f; val names = java.util.TreeMap<String, Int>(); var moving = 0
        playThrough(id, 0f) { _, _, root, _, _ -> if (frame++ % 60 == 0) { var m = 0; var t = 0; var s = 0; val now = java.util.TreeMap<String, Int>(); var dyn = 0; var now2 = 0f
            fun go(e: Entity, lost: Boolean) { val c = e.components.t; val off = lost || c.p.y < -50f
                if (e is ModelEntity && !off) { val live = e.mesh.name.let { it.startsWith("peak ") || it == "figures" }; val k = if (live) count(e) else sizes.getOrPut(e.mesh) { count(e) }; val see = (e.mat as UnlitMaterial).see < 1f; if (k > 0) { m++; t += k; if (live) dyn += k; if (see) { s++; now2 += cover(e, eye) }; now.merge(e.mesh.name.substringBeforeLast(' ').ifEmpty { e.mesh.name }, 1, Int::plus) } }
                for (k in e.kids) go(k, off) }
            go(root, false); n++; veil = maxOf(veil, now2); meshes += m; tris += t; if (m > most) { most = m; names.clear(); names.putAll(now) }; mostTris = maxOf(mostTris, t); sheets = maxOf(sheets, s); moving = maxOf(moving, dyn) } }
        println("$id: meshes ${meshes / n} mean, $most most; triangles ${tris / n} mean, $mostTris most, of them $moving moving; see-through meshes $sheets, cover %.2f pictures in all; $names".format(veil)); }
}
/** Triangles that are not collapsed to nothing. */
private fun count(e: ModelEntity): Int { val m = e.mesh.raw; val st = m.d.stride / 4; val f = m.vb.duplicate().order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer(); var n = 0
    fun same(a: Int, b: Int) = f.get(a * st) == f.get(b * st) && f.get(a * st + 1) == f.get(b * st + 1) && f.get(a * st + 2) == f.get(b * st + 2)
    for (q in 0 until m.d.v / 4) { val v = q * 4; if (!same(v, v + 1) && !same(v + 1, v + 2) && !same(v, v + 2)) n++; if (!same(v, v + 2) && !same(v + 2, v + 3) && !same(v, v + 3)) n++ }; return n }
/** The area of all its quads in the picture, in pictures. */
private fun cover(e: ModelEntity, eye: Eye): Float { val r = Raster(200, 200); r.start(eye, 0); val m = e.mesh.raw; val st = m.d.stride / 4; val f = m.vb.duplicate().order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer(); val t = e.components.t; var sum = 0f; val o = FloatArray(3)
    for (q in 0 until m.d.v / 4) { val s = Array(4) { k -> val i = (q * 4 + k) * st; t.quaternion.turn(f.get(i) * t.s.x, f.get(i + 1) * t.s.y, f.get(i + 2) * t.s.z, o); r.spot(P3(o[0] + t.p.x, o[1] + t.p.y, o[2] + t.p.z)) }; if (s.any { it == null }) continue
        var a = 0f; for (k in 0..3) { val x = s[k]!!; val y = s[(k + 1) % 4]!!; a += x[0] * y[1] - y[0] * x[1] }; sum += kotlin.math.abs(a) / 2 }; return sum / (200f * 200f) }
