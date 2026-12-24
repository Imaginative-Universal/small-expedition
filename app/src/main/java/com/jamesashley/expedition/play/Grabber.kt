package com.jamesashley.expedition.play

import android.util.Log
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.MENU_AHEAD
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.platform.Hands.Pinch
import com.jamesashley.expedition.sim.Hands
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Run
import com.jamesashley.expedition.ui.PanelSize
import com.pico.spatial.core.math.Vector3
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * The one grab path (ADR-0002): the kit's pinch and gaze, real or fake, turned into the simulation's commands. No rule
 * and no timer of the game lives here: what a pinch takes, and how long a lost hand is forgiven, is the simulation's.
 */
class Grabber(private val ctx: SceneContext) {
    private val now = arrayOfNulls<Pinch>(2)
    /** A grab was sent and its release was not. */
    private val down = BooleanArray(2)
    /** This pinch belongs to a panel or began under the menu: it does nothing until it opens. */
    private val spent = BooleanArray(2)
    private val lost = BooleanArray(2)
    private var last = Float.NEGATIVE_INFINITY
    private var said = 0f

    /** From Chapter.hand(), each frame for both hands; null: not tracked. Only stores it. */
    fun pinch(hand: Int, p: Pinch?) { now[hand] = p }

    /** From Chapter.update(), before the simulation's step. */
    fun feed(to: Hands) {
        val eye = P3(ctx.eye.x, ctx.eye.y, ctx.eye.z); val look = P3(ctx.look.x, ctx.look.y, ctx.look.z)
        // The kit's clock runs on under the menu while this is not called, and adds 0.1 s a frame at most.
        val back = ctx.time - last > PAUSED
        last = ctx.time
        for (k in 0..1) {
            val p = now[k]
            if (p == null) { lost[k] = true; to.move(k, null, eye, look); continue }
            val at = P3(p.point.x, p.point.y, p.point.z)
            if (p.closed) {
                // Still closed from pressing Begin, Restart or Resume: not meant for the mountain.
                if (back && !down[k]) spent[k] = true
                if (!down[k] && !spent[k]) {
                    if (!atSomething(to, k, at) && onPanel(to, p.point)) { spent[k] = true; Log.i(Kit.TAG, "grab: hand $k pinched on a panel, ignored") }
                    else { down[k] = true; to.grab(k, at, eye, look) }
                }
                to.move(k, at, eye, look)
            } else {
                spent[k] = false
                val letGo = down[k]; down[k] = false
                if (letGo && !lost[k]) to.release(k)
                to.move(k, at, eye, look)
                // Back from a loss with the pinch open: the simulation hears that the hand is back first.
                if (letGo && lost[k]) to.release(k)
            }
            lost[k] = false
        }
        if (ctx.time - said >= 1f || ctx.time < said) { said = ctx.time; note(to, eye, look) }
    }

    /** The fingers are at something of the mountain: that wins over a panel the eyes happen to cross behind it. */
    private fun atSomething(to: Hands, k: Int, at: P3): Boolean {
        val h = (to as? Run)?.hover ?: return false
        return h.hand == k && h.at.to(at) <= REACH
    }

    /**
     * Whether a panel is under the pinch point or the gaze. The kit does not say which pinches the system gave to a panel,
     * so this goes by where the panels stand ([Boards]).
     */
    private fun onPanel(to: Hands, pinch: Vector3): Boolean =
        Boards.hit(ctx, Boards.bar(ctx), Boards.BAR_W * ctx.mPerDp, Boards.BAR_H * ctx.mPerDp, pinch) ||
            ((to as? Run)?.result != null && Boards.hit(ctx, Boards.result(ctx), PanelSize.RESULT_W * Boards.RESULT_SCALE * ctx.mPerDp,
                PanelSize.RESULT_H * Boards.RESULT_SCALE * ctx.mPerDp, pinch))

    /** The values the grab radii and angles are tuned from in a headset session. */
    private fun note(to: Hands, eye: P3, look: P3) {
        val hover = (to as? Run)?.hover
        for (k in 0..1) {
            val p = now[k] ?: continue
            val at = P3(p.point.x, p.point.y, p.point.z)
            val near = if (hover != null && hover.hand == k) ", would take ${hover.target} ${hover.id}, %.3f m from the hand, %.1f deg from the gaze".format(hover.at.to(at), off(eye, look, hover.at)) else ""
            Log.i(Kit.TAG, "pose: hand $k pinch %.2f %s%s at %.2f %.2f %.2f, %.1f deg from the gaze (%s)%s".format(ctx.poses[k].pinch[0],
                if (p.closed) "closed" else "open", if (p.closed && !p.firm) " not firm" else "", at.x, at.y, at.z, off(eye, look, at), if (ctx.lookFromEyes) "eyes" else "head", near))
        }
    }

    private fun off(eye: P3, look: P3, at: P3) = Math.toDegrees(acos((look.unit() dot (at - eye).unit()).coerceIn(-1f, 1f)).toDouble())

    private companion object { const val PAUSED = 0.15f; val REACH = com.jamesashley.expedition.sim.Tuning().handZone }
}

/**
 * Where the panels stand in the root's frame, for telling a press on one from a grab and for autoplay's fake hand. A
 * copy of the places in kit Host.kt (the bar, the menu) and TheGame.kt (title, result): change them together.
 */
internal object Boards {
    const val BAR_W = 640; const val BAR_H = 80; const val RESULT_SCALE = 0.8f
    /** How near a panel's face a pinch must be to be on it, and the slack round its edge, metres. */
    private const val TOUCH = 0.06f; private const val EDGE = 0.01f

    fun bar(ctx: SceneContext) = Vector3(-0.74f, ctx.eyeHeight - 0.55f, -0.58f)
    fun title(ctx: SceneContext) = ctx.ahead(0.75f, ctx.eyeHeight - 0.12f)
    fun result(ctx: SceneContext) = ctx.ahead(0.72f, ctx.eyeHeight - 0.05f, -0.50f)
    /** Where the menu opens for a face turned as now. */
    fun menu(ctx: SceneContext) = Vector3(ctx.eye.x - sin(ctx.yaw) * MENU_AHEAD, ctx.eyeHeight - 0.06f, ctx.eye.z - cos(ctx.yaw) * MENU_AHEAD)

    /** The point of the panel at [c] that is [right] and [up] metres from its middle. */
    fun on(ctx: SceneContext, c: Vector3, right: Float, up: Float): P3 {
        val a = atan2(ctx.eye.x - c.x, ctx.eye.z - c.z)
        return P3(c.x + cos(a) * right, c.y + up, c.z - sin(a) * right)
    }

    /** Whether the gaze meets the [w] x [h] metre panel at [c], or [pinch] is at it. Panels turn to the eye, upright. */
    fun hit(ctx: SceneContext, c: Vector3, w: Float, h: Float, pinch: Vector3): Boolean {
        val e = ctx.eye; val d = ctx.look
        val a = atan2(e.x - c.x, e.z - c.z)
        val rx = cos(a); val rz = -sin(a); val nx = sin(a); val nz = cos(a)
        fun inside(x: Float, y: Float, z: Float) = abs((x - c.x) * rx + (z - c.z) * rz) <= w / 2 + EDGE && abs(y - c.y) <= h / 2 + EDGE
        if (abs((pinch.x - c.x) * nx + (pinch.z - c.z) * nz) < TOUCH && inside(pinch.x, pinch.y, pinch.z)) return true
        val toward = d.x * nx + d.z * nz
        if (toward > -1e-3f) return false
        val t = ((c.x - e.x) * nx + (c.z - e.z) * nz) / toward
        return t > 0f && inside(e.x + d.x * t, e.y + d.y * t, e.z + d.z * t)
    }
}
