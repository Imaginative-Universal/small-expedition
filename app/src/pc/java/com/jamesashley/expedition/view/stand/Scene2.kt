package com.jamesashley.expedition.kit.scene
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.*
const val TAU = (2 * Math.PI).toFloat()
val PARKED = Vector3(0f, -100f, 0f)
fun smooth(t: Float) = t.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
fun yawQuat(y: Float) = Quat(Vector3(0f, 1f, 0f), y)
fun flat(): UnlitMaterial = UnlitMaterial.create()
fun glow(color: Color4, opacity: Float = 1f): UnlitMaterial = UnlitMaterial.create().apply { setBaseColor(color); setOpacity(opacity) }
fun Entity.place(position: Vector3, rotation: Quat = Quat.identity(), scale: Float = 1f): Entity { val t = components.t; t.setPosition(position); t.quaternion = rotation; t.setScaleVector(Vector3(scale, scale, scale)); return this }
fun Entity.move(position: Vector3, rotation: Quat? = null, scale: Float? = null) { val t = components.t; t.setPosition(position); rotation?.let { t.quaternion = it }; scale?.let { t.setScaleVector(Vector3(it, it, it)) } }
val UP = Vector3(0f, 1f, 0f)
operator fun Vector3.plus(o: Vector3) = Vector3(x + o.x, y + o.y, z + o.z)
operator fun Vector3.minus(o: Vector3) = Vector3(x - o.x, y - o.y, z - o.z)
operator fun Vector3.times(s: Float) = Vector3(x * s, y * s, z * s)
fun Vector3.cross(o: Vector3) = Vector3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
fun Vector3.len() = kotlin.math.sqrt(x * x + y * y + z * z)
fun Vector3.normalized() = this * (1f / len())
