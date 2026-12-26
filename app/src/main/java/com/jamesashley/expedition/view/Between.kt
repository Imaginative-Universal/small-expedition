package com.jamesashley.expedition.view

import android.util.Log
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.scene.PARKED
import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.kit.scene.Solids
import com.jamesashley.expedition.kit.scene.TAU
import com.jamesashley.expedition.kit.scene.flat
import com.jamesashley.expedition.kit.scene.move
import com.jamesashley.expedition.kit.scene.place
import com.jamesashley.expedition.kit.scene.smooth
import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.sim.Sky
import com.jamesashley.expedition.sim.Stand
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.math.Vector3
import kotlin.math.cos
import kotlin.math.sin

/**
 * What stays when one mountain has sunk and the next is not there yet: a drift of snow where its foot was, the party's flag
 * standing in it, and snow that whirls about it; and between the camp and its first mountain the camp itself ([take]). Belongs to the game, not to a chapter, and draws nothing until [begin].
 */
class Between(private val ctx: SceneContext) {
    private val root = Entity(); private val meshes = Meshes(); private var solids: Solids? = null
    private var stand: Stand? = null; private var sky = Sky.Dawn; private var level = 0; private var t = 0f; private var size = 0f; private var going = false; private var sent = 9

    /** Its one mesh, made with the game's shared things. */
    fun build() {
        ctx.root.addChild(root); val e = ctx.eye
        val s = Solids(CAP, Vector3(e.x, e.y - 0.4f, e.z), Vector3(3f, 2.2f, 3f), "between"); meshes.keep(s.mesh)
        val b = ModelEntity(s.mesh, meshes.keep(flat())).place(PARKED); body = b; root.addChild(b); solids = s
    }

    /** What carries the mesh, and whether it is in its place: it is taken away without an upload, for those may be refused for seconds. */
    private var body: Entity? = null; private var here = false
    private var title: TitleView? = null; private var camping = false; private var waited = 0f
    /** The title chapter goes: its [view] stands on until the camp is there ([end]) and is closed here. Its root must be the game's, not the chapter's. */
    fun take(view: TitleView) { title?.dispose(); title = view; camping = false; waited = 0f }
    private var camp: CampView? = null; private var rising = false
    /** The camp chapter goes: from now on its [view] is drawn here, and closed here. Its root must be the game's, not the chapter's. */
    fun take(view: CampView) { camp?.dispose(); camp = view; rising = false }

    /** The mountain on [stand] begins to sink; the drift is in the snow of expedition [level] under [sky]. */
    fun begin(stand: Stand, sky: Sky, level: Int = 0) { this.stand = stand; this.sky = sky; this.level = level; t = 0f; size = 0f; going = false; sent = 0; Log.i(Kit.TAG, "between: the snow whirls") }
    /** Once, right after the next mountain was drawn for the first time: its foot takes the drift's place, and its tent the camp's. */
    fun end() { rising = true; camping = true; if (stand != null && !going) { going = true; Log.i(Kit.TAG, "between: gone after %.1f s".format(t)) } }

    /** Every frame, also while no chapter is alive. */
    fun draw(dt: Float) {
        title?.let { v -> if (!camping && waited < LONGEST) { waited += dt; v.stay(dt) } else if (v.leave(dt)) { v.dispose(); title = null } }
        camp?.let { v -> if (!rising) v.stay(dt) else if (v.leave(dt)) { v.dispose(); camp = null } }
        val s = solids ?: return; if (meshes.gone) return
        val at = stand
        // Nothing is left to see from the moment the body is away, taken or not; what the uploads must clear is counted only when they were taken.
        if (at == null) { if (sent < SENDS) { s.begin(); if (s.go()) sent++ }; return }
        t += dt; if (t > LONGEST) going = true
        size = (size + if (going) -dt / OUT else dt / IN).coerceIn(0f, 1f)
        if (going && size <= 0f) { stand = null; sent = 0; body?.move(PARKED); here = false; return }
        s.begin(); val pen = s.pen; pen.reset(); pen.eye(ctx.eye); pen.shade = false
        val k = smooth(size); val y = at.ground.y + if (at.on == Base.Cloud) 0.010f else 0f
        pen.frame(at.foot.x, y, at.foot.z, sin(at.yaw), cos(at.yaw), k)
        val tone = Looks.snow(level, sky)
        Bank.lobe(pen, tone, sky, 0f, 0f, 0.150f, 0.100f, 0.030f, 0.2f, 0.004f); Bank.lobe(pen, tone, sky, -0.120f, 0.035f, 0.085f, 0.060f, 0.018f, 1.1f, 0.004f); Bank.lobe(pen, tone, sky, 0.115f, 0.030f, 0.095f, 0.065f, 0.022f, 2.3f, 0.004f)
        whirl(pen, at, y, k)
        // The flag, as tall as a planted one on a summit and a half more.
        pen.frame(at.foot.x, y + 0.026f, at.foot.z, sin(at.yaw), cos(at.yaw), 0.0015f * k); pen.paint(Paint.INK); pen.tube(0f, -8f, 0f, 0f, 80f, 0f, 1.3f, 1.1f, 5, 2); PeakLive.flag(pen, 1f, 1f, 0.35f, t, 0)
        pen.shade = true; pen.reset(); if (s.go() && !here) { here = true; body?.move(Vector3(0f, 0f, 0f)) }
    }
    /** Flakes climb round the place where the mountain was: wide at the foot, narrow where the summit stood. */
    private fun whirl(pen: Pen, at: Stand, y: Float, k: Float) {
        for (i in 0 until FLAKES) {
            val u = (i * 0.618034f) % 1f; val h = (u + t * (0.16f + 0.10f * ((i * 0.37f) % 1f))) % 1f; val a = TAU * ((i * i * 0.7549f + i * 0.5698f) % 1f) + t * (1.1f + 1.5f * h)
            val r = (0.36f * (1f - 0.75f * h) + 0.03f * sin(t * 2f + i)) * (0.5f + 0.5f * k); val big = 0.0060f * (0.6f + 0.8f * u) * k * smooth(h * 8f) * smooth((1f - h) * 5f); if (big < 3e-4f) continue
            pen.face(ctx.eye, at.foot.x + cos(a) * r, y + 0.03f + 0.46f * h, at.foot.z + sin(a) * r * 0.62f); pen.paint(Paint.SNOW, if (i % 3 == 0) 0.72f else 1f); pen.disc(0f, 0f, 0f, big, big, 6)
        }
    }

    fun dispose() { title?.dispose(); title = null; camp?.dispose(); camp = null; solids = null; meshes.close(root) }

    private companion object {
        const val CAP = 520; const val FLAKES = 96; const val SENDS = 4; const val IN = 0.40f; const val OUT = 0.55f
        /** Something went wrong with the next mountain: it does not whirl for ever. */
        const val LONGEST = 15f
    }
}
