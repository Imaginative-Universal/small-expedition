package com.pico.spatial.core.math
import kotlin.math.*
data class Vector3(val x: Float, val y: Float, val z: Float)
class Color4(val red: Float, val green: Float, val blue: Float, val alpha: Float = 1f)
class Quat(val x: Float, val y: Float, val z: Float, val w: Float) {
    constructor(a: Vector3, t: Float) : this(a.x * sin(t / 2), a.y * sin(t / 2), a.z * sin(t / 2), cos(t / 2))
    operator fun times(o: Quat) = Quat(w * o.x + x * o.w + y * o.z - z * o.y, w * o.y - x * o.z + y * o.w + z * o.x, w * o.z + x * o.y - y * o.x + z * o.w, w * o.w - x * o.x - y * o.y - z * o.z)
    fun turn(px: Float, py: Float, pz: Float, o: FloatArray) { val tx = 2 * (y * pz - z * py); val ty = 2 * (z * px - x * pz); val tz = 2 * (x * py - y * px); o[0] = px + w * tx + y * tz - z * ty; o[1] = py + w * ty + z * tx - x * tz; o[2] = pz + w * tz + x * ty - y * tx }
    companion object { fun identity() = Quat(0f, 0f, 0f, 1f) }
}
