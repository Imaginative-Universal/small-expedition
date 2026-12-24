package com.jamesashley.expedition.film

import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.P3
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** A turn and a shift, row by row. */
internal class Mat(val m: FloatArray = floatArrayOf(1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f, 0f)) {
    operator fun times(o: Mat): Mat { val r = FloatArray(12); for (i in 0..2) for (j in 0..3) { var s = if (j == 3) m[i * 4 + 3] else 0f; for (k in 0..2) s += m[i * 4 + k] * o.m[k * 4 + j]; r[i * 4 + j] = s }; return Mat(r) }
    fun x(a: Float, b: Float, c: Float) = m[0] * a + m[1] * b + m[2] * c + m[3]
    fun y(a: Float, b: Float, c: Float) = m[4] * a + m[5] * b + m[6] * c + m[7]
    fun z(a: Float, b: Float, c: Float) = m[8] * a + m[9] * b + m[10] * c + m[11]
    companion object {
        fun at(p: P3, k: Float = 1f) = Mat(floatArrayOf(k, 0f, 0f, p.x, 0f, k, 0f, p.y, 0f, 0f, k, p.z))
        /** About x, then z inside it, y outermost: as art/sxm.py poses. */
        fun turn(x: Float, y: Float, z: Float): Mat {
            val cx = cos(x); val sx = sin(x); val cy = cos(y); val sy = sin(y); val cz = cos(z); val sz = sin(z)
            return Mat(floatArrayOf(cy, 0f, sy, 0f, 0f, 1f, 0f, 0f, -sy, 0f, cy, 0f)) * Mat(floatArrayOf(1f, 0f, 0f, 0f, 0f, cx, -sx, 0f, 0f, sx, cx, 0f)) * Mat(floatArrayOf(cz, -sz, 0f, 0f, sz, cz, 0f, 0f, 0f, 0f, 1f, 0f))
        }
        fun about(p: P3, r: Mat) = at(p) * r * at(p * -1f)
    }
}

/** One of art/'s .sxm models. */
internal class Model(name: String) {
    class Part(val name: String, val pivot: P3, val v: FloatArray, val f: IntArray, val paint: IntArray, val shade: FloatArray)
    val parts = ArrayList<Part>()
    init {
        val b = ByteBuffer.wrap(File("app/src/main/assets/models/$name.sxm").readBytes()).order(ByteOrder.LITTLE_ENDIAN); b.position(4)
        repeat(b.int) {
            val s = ByteArray(b.int); b.get(s); val p = P3(b.float, b.float, b.float); val v = FloatArray(b.int * 6) { b.float }; val n = b.int
            val f = IntArray(n * 4); val paint = IntArray(n); val shade = FloatArray(n)
            for (i in 0 until n) { for (k in 0..3) f[i * 4 + k] = b.short.toInt() and 0xFFFF; paint[i] = b.get().toInt() and 255; shade[i] = (b.get().toInt() and 255) / 200f; b.short }
            parts.add(Part(String(s), p, v, f, paint, shade))
        }
    }
    val pivots = parts.associate { it.name to it.pivot }
    companion object { private val all = HashMap<String, Model>(); fun of(name: String) = synchronized(all) { all.getOrPut(name) { Model(name) } } }
}

/** What the light of the sky does to things that move (art bible, section 3). */
internal fun tint(sky: com.jamesashley.expedition.sim.Sky) = when (sky.name) { "Dawn" -> floatArrayOf(1f, .94f, .92f); "Dusk" -> floatArrayOf(1f, .90f, .84f); "Storm" -> floatArrayOf(.88f, .92f, .95f); "Night" -> floatArrayOf(.50f, .58f, .80f); else -> floatArrayOf(1f, 1f, 1f) }
private val KEY = P3(-0.45f, 0.75f, 0.55f).unit()

internal fun Raster.part(p: Model.Part, m: Mat, parka: Int, t: FloatArray, mirror: Boolean = false, plain: Boolean = false) {
    val n = p.v.size / 6; val q = FloatArray(n * 3); val s = if (mirror) -1f else 1f
    for (i in 0 until n) { val x = (p.v[i * 6] + p.pivot.x) * s; val y = p.v[i * 6 + 1] + p.pivot.y; val z = p.v[i * 6 + 2] + p.pivot.z; q[i * 3] = m.x(x, y, z); q[i * 3 + 1] = m.y(x, y, z); q[i * 3 + 2] = m.z(x, y, z) }
    val g = m.m
    for (i in p.paint.indices) {
        val a = p.f[i * 4]; val b = p.f[i * 4 + 1]; val c = p.f[i * 4 + 2]; val d = p.f[i * 4 + 3]
        val nx = p.v[a * 6 + 3] * s; val ny = p.v[a * 6 + 4]; val nz = p.v[a * 6 + 5]; val wx = g[0] * nx + g[1] * ny + g[2] * nz; val wy = g[4] * nx + g[5] * ny + g[6] * nz; val wz = g[8] * nx + g[9] * ny + g[10] * nz
        val l = if (plain) p.shade[i] else p.shade[i] * (0.50f + 0.12f * wy + 0.62f * max(0f, wx * KEY.x + wy * KEY.y + wz * KEY.z)); val k = if (p.paint[i] == 255) parka else p.paint[i]
        val rgb = Ink.pack(Ink.of(k, 0) * l * t[0], Ink.of(k, 1) * l * t[1], Ink.of(k, 2) * l * t[2])
        val b2 = if (mirror) d else b; val d2 = if (mirror) b else d
        tri(q[a * 3], q[a * 3 + 1], q[a * 3 + 2], q[b2 * 3], q[b2 * 3 + 1], q[b2 * 3 + 2], q[c * 3], q[c * 3 + 1], q[c * 3 + 2], rgb); if (c != d || mirror) tri(q[a * 3], q[a * 3 + 1], q[a * 3 + 2], q[c * 3], q[c * 3 + 1], q[c * 3 + 2], q[d2 * 3], q[d2 * 3 + 1], q[d2 * 3 + 2], rgb)
    }
}
internal fun Raster.model(m: Model, at: Mat, t: FloatArray, only: (String) -> Boolean = { true }) { for (p in m.parts) if (only(p.name)) part(p, at, Ink.RED, t) }

/** What a figure is doing at one moment: enough to draw it later on another thread. */
internal class Pose(val id: Int, val state: ClimberState, val clock: Float, val at: P3, val facing: P3, val slope: Float, val walked: Float, val onRope: Boolean, val grip: Float, val cheer: Float, val wave: Float, val gaze: P3?, val point: P3?, val front: Boolean)

/** Simple poses for judging, not the game's: figure/ has those. */
internal object Puppets {
    private val names = arrayOf("ada", "bram", "cora", "dot", "evan", "fitz", "hob")
    private val chain = mapOf("head" to "torso", "pack" to "torso", "upper_arm" to "torso", "forearm" to "upper_arm", "shin" to "thigh", "scarf1" to "torso", "scarf2" to "scarf1", "scarf3" to "scarf2")
    private val limbs = setOf("upper_arm", "forearm", "thigh", "shin")

    fun draw(r: Raster, p: Pose, t: Float, light: FloatArray) {
        val m = Model.of(names[p.id]); val j = HashMap<String, FloatArray>(); fun turn(n: String, x: Float, y: Float = 0f, z: Float = 0f) { j[n] = floatArrayOf(x, y, z) }
        val own = t + p.id * 1.37f; var face = if ((own * 0.27f) % 1f < 0.035f) "blink" else "open"; var up = 0f; var lean = 0f; var roll = 0f; val hill = p.slope.coerceIn(-1.3f, 1.3f)
        fun arms(x: Float, z: Float, fx: Float = 0f) { turn("upper_arm", x, 0f, z); turn("upper_arm_r", x, 0f, -z); turn("forearm", fx); turn("forearm_r", fx) }
        when (p.state) {
            ClimberState.Walk, ClimberState.Crouch, ClimberState.Freeze -> {
                val s = sin(p.walked / 0.024f * 2 * PI.toFloat()); turn("thigh", -0.7f * s - 0.25f * max(0f, hill)); turn("thigh_r", 0.7f * s - 0.25f * max(0f, hill)); turn("shin", 0.5f * max(0f, s)); turn("shin_r", 0.5f * max(0f, -s))
                up = 0.0008f * abs(s); lean = 0.08f + 0.18f * hill
                if (p.state != ClimberState.Walk) { lean = 0.6f; arms(-1.1f, 0f, -0.5f); face = "worry"; up = -0.001f } else if (p.onRope && hill > 0.5f) { turn("upper_arm", -1.4f - 0.4f * s); turn("upper_arm_r", -1.4f + 0.4f * s); face = "effort" } else if (p.onRope) arms(0f, 0.75f) else { turn("upper_arm", 0.5f * s); turn("upper_arm_r", -0.5f * s) }
            }
            ClimberState.Tug -> { lean = -0.35f + 0.15f * sin(own * 11); arms(-1.5f, 0f); face = "effort" }
            ClimberState.Dangle, ClimberState.Held -> { up = -0.030f; arms(0f, 2.5f); turn("thigh", 0.5f * sin(own * 9)); turn("thigh_r", -0.5f * sin(own * 9)); face = if (p.state == ClimberState.Held) "joy" else "fright" }
            ClimberState.Fall, ClimberState.Fly -> { arms(-0.6f, 1.8f); lean = 0.5f; roll = own * 7 % 6.28f * (if (p.state == ClimberState.Fall) 1f else 0f); face = if (p.state == ClimberState.Fall) "fright" else "joy" }
            ClimberState.Zip -> { up = -0.030f; arms(0f, 2.5f); turn("thigh", -0.6f); turn("thigh_r", -0.6f); face = "joy" }
            ClimberState.Cheer -> { up = 0.006f * abs(sin(own * 5.4f)); arms(0f, 2.3f + 0.2f * sin(own * 15)); face = "joy" }
            else -> turn("torso", 0f, 0f, 0.04f * sin(own * 1.9f))
        }
        if (p.cheer > 0f && p.state != ClimberState.Cheer) { arms(0f, 2.3f); face = "joy" }
        if (p.wave > 0f) { turn("upper_arm_r", 0f, 0f, -2.3f); turn("forearm_r", 0f, 0f, 0.4f * sin(own * 13)); face = "joy" }
        val yaw = atan2(p.facing.x, p.facing.z)
        val to = p.gaze ?: p.point; if (to != null) { val d = to - p.at; var a = atan2(d.x, d.z) - yaw; while (a > PI) a -= 2 * PI.toFloat(); while (a < -PI) a += 2 * PI.toFloat(); turn("head", -atan2(d.y - 0.02f, kotlin.math.hypot(d.x, d.z)).coerceIn(-0.5f, 0.9f), a.coerceIn(-1.3f, 1.3f)) }
        turn("torso", (j["torso"]?.get(0) ?: 0f) + lean, 0f, j["torso"]?.get(2) ?: 0f)
        val root = Mat.at(p.at + P3(0f, up + if (p.onRope && p.state == ClimberState.Walk) 0.002f else 0f, 0f)) * Mat.turn(0f, yaw, 0f) * (if (roll != 0f) Mat.about(P3(0f, 0.015f, 0f), Mat.turn(roll, 0f, 0f)) else Mat())
        val done = HashMap<String, Mat>()
        fun mat(n: String, right: Boolean): Mat = done.getOrPut(if (right) n + "_r" else n) {
            val above = chain[n]?.let { mat(it, right && it in limbs) } ?: root; val q = j[if (right && n in limbs) n + "_r" else n]; val pv = m.pivots[n]
            if (q == null || pv == null) above else above * Mat.about(if (right && n in limbs) P3(-pv.x, pv.y, pv.z) else pv, Mat.turn(q[0], q[1], q[2]))
        }
        val parka = if (p.id == 6) Ink.FELT else p.id
        for (q in m.parts) {
            if (q.name.startsWith("face_")) { if (q.name == "face_$face") r.part(q, mat("head", false), parka, light); continue }
            val base = q.name.substringBefore('.').removeSuffix("_r"); val glass = q.name.endsWith("glass")
            if (q.name.endsWith("_r")) { r.part(q, mat(base, true), parka, light); continue }
            r.part(q, mat(base, false), parka, light, plain = glass); if (base in limbs && base + "_r" !in m.pivots) r.part(q, mat(base, true), parka, light, mirror = true)
        }
    }
}
