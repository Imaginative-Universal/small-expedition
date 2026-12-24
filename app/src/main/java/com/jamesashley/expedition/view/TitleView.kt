package com.jamesashley.expedition.view

import android.util.Log
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.scene.Solids
import com.jamesashley.expedition.kit.scene.flat
import com.jamesashley.expedition.kit.scene.place
import com.jamesashley.expedition.kit.scene.smooth
import com.jamesashley.expedition.sim.ClimberState
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.math.Vector3

/**
 * The title's small scene: the tent and the six in a row on a ledge under the panel, nearer than it and below its edge, so
 * the panel never hides them. They take turns to wave. Half as big again as in the climb.
 */
class TitleView(private val ctx: SceneContext, private val root: Entity) {
    private lateinit var mesh: Solids
    private val six = Array(6) { Puppet(it) }
    private lateinit var ledge: Prop
    private lateinit var tent: Prop
    private lateinit var lamp: Prop
    private val meshes = Meshes()
    private var t = 0f
    private var y = 0f

    suspend fun build() {
        val mat = meshes.keep(flat())
        y = ctx.eyeHeight - DOWN
        val at = Vector3(0f, y, -AHEAD)
        mesh = Solids(CAP, at, Vector3(0.4f, 0.25f, 0.3f), "title six"); meshes.keep(mesh.mesh)
        root.addChild(ModelEntity(mesh.mesh, mat).place(Vector3(0f, 0f, 0f)))
        ledge = Prop(meshes.keep(bake("title ledge", Props::titleLedge)), mat, root)
        tent = Prop(meshes.keep(bake("title tent", Props::tent)), mat, root)
        lamp = Prop(meshes.keep(bake("title lamp") { Props.lantern(it, true) }), mat, root)
        for (i in six.indices) six[i].apply { faceX = -0.12f * (i - 2.5f) / 2.5f; faceZ = 1f }
        Log.i(Kit.TAG, "title view: 4 mesh entities, largest upload ${CAP * 176 / 1024} KB")
    }

    /** Takes everything off the scene and frees it. */
    fun dispose() = meshes.close(root)

    fun draw(dt: Float, fade: Float) {
        if (meshes.gone) return
        t += dt
        val k = smooth(fade)
        ledge.put(0f, y, -AHEAD, k); tent.put(TENT_X * k, y, -AHEAD - 0.012f, k * 0.92f)
        lamp.put((TENT_X + 0.022f) * k, y + 0.037f * k, -AHEAD + 0.040f, k * 0.92f)
        mesh.begin()
        val pen = mesh.pen; pen.eye(ctx.eye)
        val turn = (t / WAVE_EVERY).toInt(); val into = t - turn * WAVE_EVERY
        for (i in six.indices) {
            val p = six[i]
            // Out of the tent one after another, then a wave each in turn; once a round all six cheer.
            p.state = if (t < 0.5f + i * 0.22f) ClimberState.Tent else if (turn % 7 == 6 && into < 1.8f) ClimberState.Cheer else ClimberState.Wait
            p.wave = if (turn % 7 == ORDER[i] && into in 0.4f..2.2f) 1f else 0f
            p.place((FIRST_X + i * GAP), y, -AHEAD + 0.030f + if (i % 2 == 0) 0f else 0.010f)
            p.step(t, dt, ctx.eye); p.draw(pen, t, ctx.eye, k, BIG)
        }
        mesh.send()
    }

    private companion object {
        const val DOWN = 0.345f; const val AHEAD = 0.66f; const val TENT_X = -0.128f; const val FIRST_X = -0.055f; const val GAP = 0.047f; const val BIG = 1.35f
        const val CAP = 1000; const val WAVE_EVERY = 2.8f
        /** Who waves when: Cora first, she always does. */
        val ORDER = intArrayOf(1, 4, 0, 2, 5, 3)
    }
}
