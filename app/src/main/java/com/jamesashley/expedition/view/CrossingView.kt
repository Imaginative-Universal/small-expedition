package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.scene.flat
import com.jamesashley.expedition.sim.P3
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.math.Vector3
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * The rope across the room (design/across-the-room.md, 2): the long rope from the summit to the player's fingers or to the flag, the ring round the end
 * that is to be taken, the flag that waves, the peg it runs over, and the hand of light that shows how. Main thread. Example, each frame:
 * `view.draw(dt, c.line, end, waits, hot, c.help, land, peg, fade)`.
 */
class CrossingView(private val ctx: SceneContext, root: Entity) {
    private val own = Entity().also { root.addChild(it) }; private val meshes = Meshes(); private var mesh: Slim? = null; private var guide: Guide? = null; private val way = Way(); private var mine = false
    private val tone = ByteArray(POINTS); private val back = FloatArray(POINTS * 3); private val tones = FloatArray(TONES * 6); private val plain = ByteArray(POINTS); private val edge = FloatArray(6); private var t = 0f; private var size = 0f; private var ring = 0f; private var glad = 0f
    /** Bytes given to the renderer in the last frame. */
    var sent = 0; private set

    /** Makes the meshes. */
    fun build() {
        mesh = Slim(QUADS, Vector3(ctx.eye.x, ctx.eye.y - 0.5f, ctx.eye.z), Vector3(6f, 3f, 6f), "crossing").also { own.addChild(ModelEntity(meshes.keep(it.mesh), meshes.keep(flat()))) }; guide = Guide(own, meshes)
        for (i in 0 until POINTS) tone[i] = (i % 2).toByte()
        for (q in 0 until TONES) { val k = if (q == 0) 1f else 0.74f; for (j in 0..1) { val w = if (j == 0) 1f else 0.72f; tones[q * 6 + j * 3] = Paint.ROPE.r * k * w; tones[q * 6 + j * 3 + 1] = Paint.ROPE.g * k * w; tones[q * 6 + j * 3 + 2] = Paint.ROPE.b * k * w } }
        for (j in 0..1) { edge[j * 3] = Paint.INK.r; edge[j * 3 + 1] = Paint.INK.g; edge[j * 3 + 2] = Paint.INK.b }
    }

    /**
     * [line]: the rope's points (x, y, z); [end]: its end; [waits]: nobody holds it; [hot]: letting go ties it; [help]: the hand of light shows how; [flag]:
     * where the flag stands and [tall] its pole; [rope]: how much of the rope is still there, 1 to 0, while the flag stays; [cloud]: the place is in the air, so the flag stands on a small cloud; [peg]: the rope runs over something there.
     */
    fun draw(dt: Float, line: FloatArray, end: P3, waits: Boolean, hot: Boolean, help: Boolean, flag: P3, tall: Float, cloud: Boolean, peg: P3?, fade: Float, planted: Boolean = false, rope: Float = 1f) {
        if (meshes.gone) return; val m = mesh ?: return; t += dt; size = min(1f, size + dt / 0.35f); ring += ((if (waits) 1f else 0f) - ring) * min(1f, dt / 0.12f); glad += ((if (hot) 1f else 0f) - glad) * min(1f, dt / 0.08f)
        val k = size * fade; val pen = m.pen; val eye = ctx.eye; m.begin(); pen.reset()
        if (k > 0.02f) {
            val was = pen.shade; pen.shade = false
            var long = 0f; for (i in 0..2) long += kotlin.math.abs(line[line.size - 3 + i] - line[i]); if (long > 0.03f && rope > 0.02f) {
                // The rope is what the player looks at: as thick to the eye as the ropes on the mountain, with the ink edge of all signs, a second cord behind it.
                var far = 0f; for (i in 0 until POINTS) { val o = i * 3; val x = line[o] - eye.x; val y = line[o + 1] - eye.y; val z = line[o + 2] - eye.z; val d = kotlin.math.sqrt(x * x + y * y + z * z).coerceAtLeast(0.05f); val l = BEHIND / d; far += d / POINTS; back[o] = line[o] + x * l; back[o + 1] = line[o + 1] + y * l; back[o + 2] = line[o + 2] + z * l }
                val thick = (RADIUS * far).coerceIn(THIN, THICK) * k * rope; pen.cord(back, POINTS, thick * 1.45f, 4, 0f, plain, edge); pen.cord(line, POINTS, thick, 6, 0.9f, tone, tones)
            }; pen.shade = was
            TourView.flag(pen, eye, flag.x, flag.y, flag.z, k * (1f + 0.12f * glad), if (planted) 0f else 0.6f + 0.4f * glad, t, 0, tall)
            if (cloud) cloud(pen, flag, 0.09f * k); if (peg != null && rope > 0.02f) { cloud(pen, P3(peg.x, peg.y - 0.03f, peg.z), 0.06f * k); pen.reset(); pen.paint(Paint.WOOD); pen.tube(peg.x, peg.y - 0.03f, peg.z, peg.x, peg.y + 0.02f, peg.z, 0.007f * k, 0.007f * k, 6, 2) }
            // The end that is to be taken: a knot, and a yellow ring with an ink edge that breathes round it, larger the further away.
            val far = P3(eye.x, eye.y, eye.z).to(end); val r = max(0.045f, far * 0.045f) * (1f + 0.08f * sin(t * 5f)) * max(ring, glad) * k
            if (r > 0.004f) { pen.face(eye, end.x, end.y, end.z); pen.shade = false; pen.paint(Paint.YELLOW); pen.band(0f, 0f, 0f, r * 0.84f, r, 24); pen.paint(Paint.INK); pen.band(0f, 0f, 0f, r, r * 1.07f, 24); pen.shade = was }
            pen.reset(); pen.paint(Paint.ROPE); if (rope > 0.02f) pen.ball(end.x, end.y, end.z, 0.016f * k * rope, 0.016f * k * rope, 0.016f * k * rope, 8, 4)
        }
        sent = 0; if (m.send()) sent = m.sent
        // The hand of light, as on the mountain: thought out on a worker, its fingertips on the rope's end, gone while a hand of the player's is there.
        val top = P3(flag.x, flag.y + tall, flag.z); var close = false; for (h in ctx.poses) if (h.tracked) h.indexTip?.let { if (P3(it.x, it.y, it.z).to(end) < (if (mine) AWAY else CLOSE)) close = true }; mine = close
        if (help && !mine && !way.thinking && way.differs(Act.Tie, end, top)) { val e = P3(eye.x, eye.y, eye.z)
            way.ask(Act.Tie, end, top, PeakLive.atOnce) { Reach.plan(false, true, Reach.Touch(end, KNOT), Reach.Touch(top, POLE), Guide.ARC, e, Guide.HAND, listOf(Reach.Thing(top + P3(0f, -0.03f, 0f), 0.03f, 2f)), Reach.Front(FloatArray(0), flag, 0f, e)) } }
        guide?.draw(if (help && !mine && way.plan != null && !way.differs(Act.Tie, end, top)) Act.Tie else null, end, top, eye, dt, fade, 1f, plan = way.plan)
    }
    private fun cloud(pen: com.jamesashley.expedition.kit.scene.Pen, at: P3, r: Float) { pen.reset(); pen.shade = true; pen.paint(Paint.SNOW)
        pen.ball(at.x, at.y - r * 0.35f, at.z, r, r * 0.35f, r * 0.8f, 9, 3); pen.ball(at.x - r * 0.7f, at.y - r * 0.38f, at.z + r * 0.15f, r * 0.55f, r * 0.28f, r * 0.5f, 7, 3); pen.ball(at.x + r * 0.7f, at.y - r * 0.40f, at.z, r * 0.6f, r * 0.28f, r * 0.5f, 7, 3) }

    /** Destroys what it made. A second call does nothing. */
    fun close() { meshes.close(own) }

    private companion object { /** The rope's end and the flag's pole, for the fingertips; a hand of the player's this near the end sends the hand of light away, this far off lets it back, metres. */ const val KNOT = 0.016f; const val POLE = 0.006f; const val CLOSE = 0.12f; const val AWAY = 0.17f; /** As play/Crossing.kt's Ways.POINTS. */ const val POINTS = 33; const val QUADS = 1000; const val TONES = 2; const val RADIUS = 0.0042f; /** Its radius is [RADIUS] times its middle distance from the eye, within these, metres. */ const val THIN = 0.0035f; const val THICK = 0.0095f; /** So far behind the rope its edge lies, metres. */ const val BEHIND = 0.012f }
}
