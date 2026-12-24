package com.jamesashley.expedition.view

import android.util.Log
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.scene.BakeMesh
import com.jamesashley.expedition.kit.scene.PARKED
import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.kit.scene.move
import com.jamesashley.expedition.kit.scene.place
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import kotlin.math.abs

/** Draws with [paint], times [k] for a darker shade of the same colour, or part of the way ([snow]) to snow. */
internal fun Pen.paint(paint: Paint, k: Float = 1f, snow: Float = 0f) = color(
    (paint.r + (Paint.SNOW.r - paint.r) * snow) * k, (paint.g + (Paint.SNOW.g - paint.g) * snow) * k, (paint.b + (Paint.SNOW.b - paint.b) * snow) * k)

/** Bakes what [draw] draws, in millimetres, into one static mesh. */
internal fun bake(name: String, draw: (Pen) -> Unit): MeshResource {
    val m = BakeMesh(); m.clear()
    val pen = Pen(m::quadC); pen.scale(0.001f)
    draw(pen)
    return checkNotNull(m.build(name)) { "nothing baked for $name" }
}

/** The meshes and materials a view has made. The SDK keeps them until they are closed, so a view closes them when it goes (TD-002). */
internal class Meshes {
    private val all = ArrayList<MeshResource>()
    private val mats = ArrayList<UnlitMaterial>()
    /** Closed: nothing may be drawn or sent any more. */
    var gone = false
        private set

    /** A view that has gone while it was still being built stops here, and leaves nothing behind. */
    fun keep(m: MeshResource): MeshResource {
        if (gone) { runCatching { m.close() }; throw kotlinx.coroutines.CancellationException("the view has gone") }
        all.add(m); return m
    }
    fun keep(m: UnlitMaterial): UnlitMaterial { mats.add(m); return m }
    /** Destroys [root] and all that hangs on it, then closes the meshes and materials. A second call does nothing. */
    fun close(root: Entity) {
        if (gone) return
        gone = true
        runCatching { root.removeFromParent(); root.destroy(true) }.onFailure { Log.w(Kit.TAG, "view: entities not destroyed ($it)") }
        val bad = all.count { m -> runCatching { m.close() }.isFailure } + mats.count { m -> runCatching { m.close() }.isFailure }
        Log.i(Kit.TAG, "view: ${all.size} meshes closed, ${mats.size} materials" + if (bad > 0) ", $bad failed" else "")
        all.clear(); mats.clear()
    }
}

/** An entity that is only ever placed, turned and scaled; at size 0 it is parked, never scaled to nothing. */
internal class Prop(mesh: MeshResource, mat: UnlitMaterial, root: Entity) {
    private val e: Entity = ModelEntity(mesh, mat).place(PARKED).also { root.addChild(it) }
    private var x = 0f; private var y = 0f; private var z = 0f; private var s = 0f
    private var h = 0f; private var d = 0f
    val out get() = s > 0f

    fun put(ax: Float, ay: Float, az: Float, size: Float, turn: Quat? = null) {
        val k = if (size < 0.01f) 0f else size
        if (k == 0f) { if (s != 0f) e.move(PARKED); s = 0f; return }
        if (turn == null && abs(k - s) < 0.002f && abs(ax - x) + abs(ay - y) + abs(az - z) < 0.0003f) return
        x = ax; y = ay; z = az; s = k; h = k; d = k
        e.move(Vector3(ax, ay, az), turn, k)
    }
    /** The same with a height of its own: [wide] across, [high] up. */
    fun grow(ax: Float, ay: Float, az: Float, wide: Float, high: Float, turn: Quat, deep: Float = wide) {
        if (wide < 0.01f || high < 0.01f) { hide(); return }
        if (wide == s && high == h && deep == d && ax == x && ay == y && az == z) return
        x = ax; y = ay; z = az; s = wide; h = high; d = deep
        e.components[TransformComponent::class.java]?.apply { setPosition(Vector3(ax, ay, az)); quaternion = turn; setScaleVector(Vector3(wide, high, deep)) }
    }
    fun hide() = put(0f, 0f, 0f, 0f)
}
