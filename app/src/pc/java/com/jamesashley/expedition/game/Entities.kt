@file:Suppress("unused", "UNUSED_PARAMETER")
package com.pico.spatial.core.ecs

import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3

/*
 * Stand-ins for the SDK's entities, for play/WalkGame.kt only: the real ones need the headset's native library. They keep who hangs under whom and nothing else.
 * The names and shapes are the SDK's (core.jar, spatialBom 6.2.8), so that the game's own compiled classes run on them.
 */
open class Component
class TransformComponent(p: Vector3, q: Quat, s: Vector3) : Component()
open class Entity {
    class ComponentSet { operator fun <T : Component> get(c: Class<T>): T? = null; fun <T : Component> set(c: T) {}; fun <T : Component> set(k: Class<T>, c: T) {} }
    val components = ComponentSet(); private var up: Entity? = null; val kids = ArrayList<Entity>()
    fun addChild(e: Entity): Boolean { e.up?.kids?.remove(e); kids += e; e.up = this; return true }
    fun removeFromParent(): Boolean { val had = up?.kids?.remove(this) ?: false; up = null; return had }
}
