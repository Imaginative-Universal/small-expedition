package com.pico.spatial.core.ecs
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.*
class BoundingBox(val center: Vector3, val halfExtent: Vector3)
class TransformComponent(var p: Vector3 = Vector3(0f, 0f, 0f), var quaternion: Quat = Quat.identity(), var s: Vector3 = Vector3(1f, 1f, 1f)) { fun setPosition(v: Vector3) { p = v }; fun setScaleVector(v: Vector3) { s = v } }
class Bag { val t = TransformComponent(); @Suppress("UNCHECKED_CAST") operator fun <T> get(c: Class<T>): T? = t as T; fun set(x: Any) {} }
open class Entity { val components = Bag(); val kids = ArrayList<Entity>(); var up: Entity? = null; fun addChild(e: Entity) { kids += e; e.up = this }; fun removeFromParent() { up?.kids?.remove(this) }; fun destroy(b: Boolean) {} }
class ModelEntity(val mesh: MeshResource, val mat: Material) : Entity()
