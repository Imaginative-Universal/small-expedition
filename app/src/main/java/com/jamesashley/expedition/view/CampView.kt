package com.jamesashley.expedition.view

import android.util.Log
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.kit.scene.Solids
import com.jamesashley.expedition.kit.scene.TAU
import com.jamesashley.expedition.kit.scene.flat
import com.jamesashley.expedition.kit.scene.place
import com.jamesashley.expedition.kit.scene.smooth
import com.jamesashley.expedition.kit.scene.yawQuat
import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Stand
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.math.Vector3
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * The folded tent in the player's hand, and at the place it would be put down a drawing that says without words "here will
 * stand a mountain": the ring of its foot (cut straight at a wall, a bank of round lobes on cloud), the dashed outline of
 * its height, and an arrow at its front, where the camp and the player will be. Reads play/CampPlacer.kt's values.
 */
class CampView(private val ctx: SceneContext, private val root: Entity) {
    private val meshes = Meshes()
    private val mat = meshes.keep(flat())
    private lateinit var folded: Prop; private lateinit var half: Prop
    private lateinit var lines: Solids
    private var t = 0f; private var swell = 1f; private var open = 0f
    /** The drawing's place glides after the offer's; [size] 0 none .. 1 whole. */
    private var x = 0f; private var y = 0f; private var z = 0f; private var yaw = 0f; private var size = 0f; private var on = Base.Top

    suspend fun build() {
        val shed = Shed(ctx.context); shed.load("tent_folded", "tent_half")
        folded = Prop(meshes.keep(bake("tent folded") { it.model(shed["tent_folded"]) }), mat, root); delay(12)
        half = Prop(meshes.keep(bake("tent half") { it.model(shed["tent_half"]) }), mat, root); delay(12)
        val e = ctx.eye
        lines = Solids(CAP, Vector3(e.x, e.y - 0.4f, e.z), Vector3(3f, 2.2f, 3f), "camp lines"); meshes.keep(lines.mesh)
        root.addChild(ModelEntity(lines.mesh, mat).place(Vector3(0f, 0f, 0f)))
        Log.i(Kit.TAG, "camp view: 3 entities, at most ${CAP * 176 / 1024} KB a frame")
    }

    /** Once a frame: [tent] where the tent is, [held] in a hand, [hot]: a pinch now would take it; [offer] where the mountain would stand; [fade] 0..1 the chapter coming in or going. */
    fun draw(tent: P3, held: Boolean, hot: Boolean, offer: Stand?, dt: Float, fade: Float) {
        if (meshes.gone) return
        t += dt; val k = smooth(fade)
        swell += ((if (hot && !held) 1.16f else 1f) - swell) * (dt / 0.07f).coerceAtMost(1f)
        open = (open + (if (held) dt else -dt) / 0.18f).coerceIn(0f, 1f)
        // It lies across the player's view and bobs a little until it is taken.
        val face = yawQuat(atan2(ctx.eye.x - tent.x, ctx.eye.z - tent.z)); val bob = if (held) 0f else 0.004f * sin(t * 2.2f)
        folded.put(tent.x, tent.y - 0.014f + bob, tent.z, if (open < 0.5f) (1f - 0.3f * open) * swell * BIG * k else 0f, face)
        half.put(tent.x, tent.y - 0.020f, tent.z, if (open >= 0.5f) (0.7f + 0.3f * open) * BIG * k else 0f, face)
        follow(offer, dt)
        lines.begin(); val pen = lines.pen; pen.reset(); pen.eye(ctx.eye); pen.shade = false
        if (!held) call(pen, tent, bob, hot, k)
        if (size > 0.01f) {
            when (on) { Base.Cloud -> cloud(pen, k); else -> foot(pen, k, on == Base.Wall) }
            height(pen, k); arrow(pen, k)
        }
        pen.shade = true; lines.send()
    }

    private fun follow(o: Stand?, dt: Float) {
        // Another kind of place, or one far off: the old drawing goes before the new one comes.
        val far = o != null && size > 0f && (o.on != on || hypot(o.foot.x - x, o.foot.z - z) > 0.45f || kotlin.math.abs(o.foot.y - y) > 0.12f)
        size = (size + (if (o != null && !far) dt / 0.25f else -dt / 0.12f)).coerceIn(0f, 1f)
        if (o == null || far && size > 0f) return
        if (size <= dt / 0.25f + 1e-4f) { x = o.foot.x; y = o.foot.y; z = o.foot.z; yaw = o.yaw; on = o.on; return }
        val k = (dt / 0.09f).coerceAtMost(1f); var d = (o.yaw - yaw) % TAU; if (d > PI) d -= TAU; if (d < -PI) d += TAU
        x += (o.foot.x - x) * k; y += (o.foot.y - y) * k; z += (o.foot.z - z) * k; yaw += d * k
    }

    /** "Take this": a snow ring with an ink edge closes on the tent; yellow and still when a pinch would take it. */
    private fun call(pen: Pen, a: P3, bob: Float, hot: Boolean, k: Float) {
        pen.face(ctx.eye, a.x, a.y + bob, a.z); pen.shift(0f, 0f, -0.03f)
        val u = (t / 1.3f) % 1f; val r = (if (hot) 0.075f else 0.115f - 0.040f * smooth(u)) * k; val w = (if (hot) 0.006f else 0.0045f * sin(PI.toFloat() * u)) * k
        pen.paint(if (hot) Paint.YELLOW else Paint.SNOW); pen.band(0f, 0f, 0f, r - w, r, 28); pen.paint(Paint.INK); pen.band(0f, 0f, 0f, r, r + w * 0.45f, 28)
    }

    private fun frame(pen: Pen, k: Float) = pen.frame(x, y + 0.002f, z, sin(yaw), cos(yaw), k * (smooth(size) + 0.10f * sin(PI.toFloat() * size)))

    /** The foot's edge, dashed snow with an ink edge, turning slowly; at a wall its back is a straight line. */
    private fun foot(pen: Pen, k: Float, wall: Boolean) {
        frame(pen, k); val n = 72; val run = t * 0.035f
        fun px(a: Float, r: Float) = cos(a) * WIDE * r
        fun pz(a: Float, r: Float): Float { val v = sin(a) * DEEP * r; return if (wall) v.coerceAtLeast(-DEEP * 0.72f * r) else v }
        for (i in 0 until n) {
            if (i % 3 == 2) continue
            val a = TAU * i / n + run; val b = a + TAU / n * 1.02f; val w = 1f + 0.05f * sin(a * 5f - run * 5f); val q = 1f + 0.05f * sin(b * 5f - run * 5f)
            pen.paint(Paint.SNOW); pen.quad(px(a, w * 0.965f), 0f, pz(a, w * 0.965f), px(b, q * 0.965f), 0f, pz(b, q * 0.965f), px(b, q), 0f, pz(b, q), px(a, w), 0f, pz(a, w), 0f, 1f, 0f)
            pen.paint(Paint.INK); pen.quad(px(a, w), 0f, pz(a, w), px(b, q), 0f, pz(b, q), px(b, q * 1.016f), 0f, pz(b, q * 1.016f), px(a, w * 1.016f), 0f, pz(a, w * 1.016f), 0f, 1f, 0f)
        }
    }

    /** On nothing real: a ring of fat round lobes breathes in the air, so that it is plainly a cloud and not a table. */
    private fun cloud(pen: Pen, k: Float) {
        frame(pen, k); val n = 11
        for (i in 0 until n) {
            val a = TAU * (i + 0.5f) / n; val r = 0.075f + 0.018f * ((i * 0.618f) % 1f) + 0.004f * sin(t * 1.6f + i)
            pen.push(); pen.shift(cos(a) * WIDE * 0.92f, 0f, sin(a) * DEEP * 0.92f); pen.shade = true
            pen.paint(Paint.SNOW, 0.95f); pen.push(); pen.turnX(-PI.toFloat() / 2); pen.ball(0f, 0f, 0f, r, r * 0.8f, r * 0.42f, 9, 4); pen.pop(); pen.shade = false; pen.pop()
        }
    }

    /** The mountain to come, dashed against the room: one tall peak and its shoulder, with a snow line. */
    private fun height(pen: Pen, k: Float) {
        frame(pen, k); val back = if (on == Base.Wall) -DEEP * 0.6f else -0.04f; val up = 0.5f + 0.5f * smooth(size)
        for (i in 0 until PEAK.size / 2 - 1) {
            val ax = PEAK[i * 2]; val ay = PEAK[i * 2 + 1] * up; val bx = PEAK[i * 2 + 2]; val by = PEAK[i * 2 + 3] * up
            dashes(pen, ax, ay, bx, by, back, 0.0050f, i * 0.4f)
        }
        for (i in 0 until SNOWLINE.size / 2 - 1) dashes(pen, SNOWLINE[i * 2], SNOWLINE[i * 2 + 1] * up, SNOWLINE[i * 2 + 2], SNOWLINE[i * 2 + 3] * up, back, 0.0032f, 0f)
    }
    private fun dashes(pen: Pen, ax: Float, ay: Float, bx: Float, by: Float, z: Float, w: Float, from: Float) {
        val dx = bx - ax; val dy = by - ay; val l = hypot(dx, dy); val ux = dx / l; val uy = dy / l; val n = (l / 0.036f).toInt().coerceAtLeast(1); val step = l / n
        for (i in 0 until n) {
            val a = step * (i + 0.12f); val b = step * (i + 0.80f); val nx = -uy * w / 2; val ny = ux * w / 2
            val x0 = ax + ux * a; val y0 = ay + uy * a; val x1 = ax + ux * b; val y1 = ay + uy * b
            // Ink outside, snow inside: one of the two shows in any room.
            pen.paint(Paint.INK); pen.quad(x0 - nx * 1.9f, y0 - ny * 1.9f, z - 0.001f, x1 - nx * 1.9f, y1 - ny * 1.9f, z - 0.001f, x1 + nx * 1.9f, y1 + ny * 1.9f, z - 0.001f, x0 + nx * 1.9f, y0 + ny * 1.9f, z - 0.001f, 0f, 0f, 1f)
            pen.paint(Paint.SNOW); pen.quad(x0 - nx, y0 - ny, z, x1 - nx, y1 - ny, z, x1 + nx, y1 + ny, z, x0 + nx, y0 + ny, z, 0f, 0f, 1f)
        }
    }

    /** The front: a yellow arrow with an ink edge on the ground, that nods toward the player. */
    private fun arrow(pen: Pen, k: Float) {
        frame(pen, k); pen.shift(0f, 0.001f, DEEP + 0.045f + 0.010f * sin(t * 3f))
        for (i in 0..1) {
            val g = if (i == 0) 0.005f else 0f; val h = i * 0.0012f; pen.paint(if (i == 0) Paint.INK else Paint.YELLOW)
            pen.quad(-0.034f - g * 2f, h, -g, 0f, h, 0.036f + g * 1.4f, 0f, h, 0.036f + g * 1.4f, 0.034f + g * 2f, h, -g, 0f, 1f, 0f)
        }
    }

    /** Takes everything off the scene and frees it. */
    fun dispose() = meshes.close(root)

    private companion object {
        const val CAP = 700; const val BIG = 1.25f
        /** Half the foot's width and depth, metres (full-game.md: 0.9 by 0.5). */
        const val WIDE = 0.44f; const val DEEP = 0.25f
        val PEAK = floatArrayOf(-0.42f, 0.0f, -0.30f, 0.20f, -0.22f, 0.26f, -0.06f, 0.56f, 0.02f, 0.68f, 0.11f, 0.52f, 0.20f, 0.36f, 0.27f, 0.38f, 0.36f, 0.18f, 0.43f, 0.0f)
        val SNOWLINE = floatArrayOf(-0.09f, 0.50f, -0.04f, 0.45f, 0.01f, 0.51f, 0.06f, 0.44f, 0.13f, 0.48f)
    }
}
