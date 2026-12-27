package com.jamesashley.expedition.view

import android.util.Log
import com.jamesashley.expedition.figure.Figure
import com.jamesashley.expedition.figure.sdk.Models
import com.jamesashley.expedition.figure.sdk.OneMesh
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.kit.scene.Solids
import com.jamesashley.expedition.kit.scene.flat
import com.jamesashley.expedition.kit.scene.place
import com.jamesashley.expedition.kit.scene.smooth
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.Sky
import com.jamesashley.expedition.terrain.Tones
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.math.Vector3
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

/**
 * The title's poster, cut from card, under the panel and nearer than it: a small mountain at dawn on its cloud, six
 * climbers roped together on the way up its ridge, the seventh dark beside the flag they are after, the sun behind. The figures are read while the
 * mountain is baked: all of it is there from the first frame.
 */
class TitleView(private val ctx: SceneContext, private val root: Entity, private val worn: (Int) -> com.jamesashley.expedition.figure.Worn = { com.jamesashley.expedition.figure.Worn.NONE }) {
    private val meshes = Meshes()
    private lateinit var peak: Prop; private lateinit var cloud: Prop; private lateinit var sun: Prop; private lateinit var pole: Prop; private lateinit var rope: Prop
    private lateinit var cloth: Solids; private var shadow: Prop? = null; private var gloves: Gloves? = null
    private var party: List<Figure>? = null; private var draw: OneMesh? = null
    private val light = Tint.props(Sky.Dawn); private var t = 0f; private var since = 0f; private var y = 0f

    suspend fun build() = coroutineScope {
        val t0 = System.nanoTime(); val read = async(Dispatchers.Default) { Models.rigs(ctx.context.assets) }; val mat = meshes.keep(flat()); y = ctx.eyeHeight - DOWN
        val at = Vector3(0f, y + 0.10f, -AHEAD); val half = Vector3(0.35f, 0.25f, 0.25f)
        peak = Prop(meshes.keep(bake("title mountain", TitleHill::draw)), mat, root); delay(PAUSE)
        cloud = Prop(meshes.keep(bake("title cloud", TitleHill::cloud)), mat, root); delay(PAUSE)
        sun = Prop(meshes.keep(bake("title sun") { it.shade = false; Scenery.sun(it, Paint.YELLOW) }), mat, root); delay(PAUSE)
        val flag = withContext(Dispatchers.IO) { Models.read(ctx.context.assets, "pennant") }
        pole = Prop(meshes.keep(bake("title pole") { it.model(flag) { p -> p == "pole" }; PeakLive.bands(it, 78f, 1.6f) }), mat, root); delay(PAUSE)
        rope = Prop(meshes.keep(bake("title rope", TitleHill::rope)), mat, root); delay(PAUSE)
        shadow = Prop(meshes.keep(bake("title shadow") { Contact.oval(it, 0.235f, 0.085f, 0.075f, Sky.Dawn) }), meshes.keep(Contact.material()), root); delay(PAUSE)
        if (ctx.autoplay) gloves = Gloves(ctx, root, meshes, mat)
        cloth = Solids(CLOTH, at, half, "title flag"); meshes.keep(cloth.mesh)
        root.addChild(ModelEntity(cloth.mesh, mat).place(Vector3(0f, 0f, 0f)))
        Log.i(Kit.TAG, "title view: the mountain in ${(System.nanoTime() - t0) / 1000000} ms, 7 mesh entities")
        val rigs = read.await()
        if (!meshes.gone) {
            val d = OneMesh(root, FIGURES, at, half); val s = Tones.toward(Sky.Dawn); d.light.from(s.x, s.y, s.z); draw = d
            party = rigs.map { r -> Figure(r).also { it.worn = worn(it.id) } }
            Log.i(Kit.TAG, "title view: the seven after ${(System.nanoTime() - t0) / 1000000} ms, at most ${FIGURES * 64 / 1024} KB a frame")
        }
    }

    /** The middle of each climber by id, in the root's frame; empty until all of them stand there. */
    val middles: List<com.jamesashley.expedition.sim.P3> get() = if (party == null || size < 1f) emptyList() else (0..HOB).map { i ->
        if (i == HOB) com.jamesashley.expedition.sim.P3((TitleHill.TOP_X - 11f) * 0.001f, y + TitleHill.TOP_Y * 0.001f + WAIST, -AHEAD)
        else (TitleHill.STEPS - 2 - i).let { com.jamesashley.expedition.sim.P3(TitleHill.stepX(it) * 0.001f, y + TitleHill.stepY(it) * 0.001f + WAIST, -AHEAD) } }
    /** Who is looked at, and waves; -1: nobody. */ var greets = -1

    /** Takes everything off the scene and frees it. */
    fun dispose() { val first = !meshes.gone; meshes.close(root); if (first) draw?.close(); draw = null; party = null }

    fun draw(dt: Float, fade: Float) {
        if (meshes.gone) return
        // Once whole it stays whole while its chapter goes, if somebody takes it on ([Between.take]).
        gloves?.draw(); if (fade >= 1f) whole = true; paint(dt, if (outlives && whole) 1f else fade)
    }
    /** Set by a chapter that hands this view to [Between.take] when it goes, so that the player never looks at nothing. */
    var outlives = false
    private var whole = false; private var size = 0f
    /** The chapter has gone and the camp is not there yet: all stays as it was. */
    internal fun stay(dt: Float) { gloves?.hide(); paint(dt, size) }
    /** The camp comes in: this goes. True when nothing is left. */
    internal fun leave(dt: Float): Boolean { if (meshes.gone) return true; paint(dt, (size - dt / OUT).coerceAtLeast(0f)); return size <= 0f }

    private fun paint(dt: Float, fade: Float) {
        if (meshes.gone) return
        size = fade; t += dt; val k = smooth(fade)
        peak.put(0f, y, -AHEAD, k); cloud.put(0f, y, -AHEAD, k); shadow?.put(0f, y - UNDER, -AHEAD + 0.02f, k)
        // The sun comes up behind the mountain while the title comes in.
        val up = smooth(t / 1.6f)
        sun.put(TitleHill.SUN_X * 0.001f * k, y + (0.055f + (TitleHill.SUN_Y * 0.001f - 0.055f) * up) * k, -AHEAD - 0.045f, 0.62f * k)
        val fx = (TitleHill.TOP_X + 4f) * 0.001f * k; val fy = y + TitleHill.TOP_Y * 0.001f * k; pole.put(fx, fy, -AHEAD, FLAG * k)
        cloth.begin(); val pen = cloth.pen; pen.eye(ctx.eye); pen.frame(fx, fy, -AHEAD, 0f, 1f, 0.001f * FLAG * k); PeakLive.flag(pen, 1f, 1f, 0.12f, t, 0); pen.reset(); cloth.go()

        val all = party ?: return; val d = draw ?: return
        since += dt; d.begin(ctx.eye); rope.put(0f, y, -AHEAD, k)
        val turn = (since / WAVE_EVERY).toInt(); val into = since - turn * WAVE_EVERY
        for ((i, f) in all.withIndex()) {
            // Six on the rope, Ada leads. Hob is not with them: somebody small and dark is up by the flag already.
            val hob = i == HOB; val step = TitleHill.STEPS - 2 - i
            f.state = ClimberState.Wait
            f.wave = if (i == greets && !hob || turn % 6 == ORDER[i] && into in 0.4f..2.2f) 1f else 0f
            f.clock = since; f.fade = k; val c = if (hob) DARK else light; f.tintR = c[0]; f.tintG = c[1]; f.tintB = c[2]
            // Side on to the way up, the head a little to the player.
            f.faceX = if (hob) -0.55f else 0.72f; f.faceZ = if (hob) 0.83f else 0.70f
            if (hob) f.place((TitleHill.TOP_X - 11f) * 0.001f * k, y + TitleHill.TOP_Y * 0.001f * k, -AHEAD + 0.001f) else f.place(TitleHill.stepX(step) * 0.001f * k, y + TitleHill.stepY(step) * 0.001f * k, -AHEAD + 0.001f)
            f.step(dt, ctx.eye.x, ctx.eye.y, ctx.eye.z); d.add(f)
        }
        d.end()
    }

    private companion object {
        /** The foot under the eye, metres: sun and flag then stay clear of the card's lower edge, also for somebody who sits 15 cm lower or higher than at the launch. */ const val DOWN = 0.45f; const val AHEAD = 0.64f; const val FLAG = 0.62f; const val WAVE_EVERY = 2.8f; /** Seconds it takes to go when it outlived its chapter. */ const val OUT = 0.40f
        /** The cloud's shadow lies this far under the foot, metres. */ const val UNDER = 0.022f
        const val CLOTH = 40; const val FIGURES = 3400; const val PAUSE = 12L
        /** What white becomes: ink, a shade lighter, so that hood, pack and arm still part from each other. */
        val DARK = floatArrayOf(0.026f, 0.041f, 0.085f)
        /** Who waves when, by climber: Cora first, she always does; never Hob. */
        val ORDER = intArrayOf(1, 4, 0, 2, 5, 3, 9); const val HOB = 6; /** Half a climber's height, metres. */ const val WAIST = 0.018f
    }
}

/** The title's mountain in millimetres, its foot's middle at the origin: a ridge with a step for each of the seven, ribs and gullies under it. */
internal object TitleHill {
    const val STEPS = 7; const val TOP_X = 76f; const val TOP_Y = 134f; const val SUN_X = 128f; const val SUN_Y = 118f
    fun stepX(i: Int) = -146f + 29f * i
    fun stepY(i: Int) = 32f + 12.4f * i
    private const val DOWNS = 6; private const val WAY = 9f

    /** The crest from left to right: x and y. */
    private val crest: FloatArray = ArrayList<Float>().apply {
        addAll(listOf(-214f, 2f, -186f, 15f))
        for (i in 0 until STEPS) addAll(listOf(stepX(i) - 9.5f, stepY(i), stepX(i) + 9.5f, stepY(i)))
        addAll(listOf(50f, 116f, TOP_X - 20f, TOP_Y, TOP_X + 8f, TOP_Y, 92f, 112f, 106f, 104f, 119f, 84f, 134f, 64f, 150f, 60f, 166f, 40f, 184f, 24f, 212f, 2f))
    }.toFloatArray()
    private fun rough(i: Int, j: Int): Float { val v = kotlin.math.sin(i * 12.9898f + j * 78.233f) * 43758.547f; return v - kotlin.math.floor(v) }

    fun draw(pen: Pen) {
        val tint = Tint().set(Sky.Dawn).rgb; val sun = Tones.toward(Sky.Dawn); val n = crest.size / 2; pen.shade = false
        fun tone(p: Paint, b: Int) { val o = (p.ordinal * 4 + b) * 3; pen.color(tint[o], tint[o + 1], tint[o + 2]) }
        // Down the front, row by row: ribs stand forward and gullies back, more so toward the foot.
        val at = Array(n) { i -> Array(DOWNS + 1) { j ->
            val x = crest[i * 2]; val y = crest[i * 2 + 1]
            if (j == 0) floatArrayOf(x, y, WAY) else {
                val d = floatArrayOf(0f, 0.20f, 0.42f, 0.63f, 0.83f, 1f)[j.coerceAtMost(5)]
                val rib = floatArrayOf(-1f, 0.4f, 1f, -0.3f, 0.8f)[(i * 3 + i / 5) % 5] * (3f + 13f * d) * (y / 130f + 0.25f).coerceAtMost(1f); val wild = rough(i, j) - 0.5f
                if (j == DOWNS) floatArrayOf(x * 1.05f, -3f, WAY + 14f + y * 0.50f + 16f + 12f * rough(i, 9)) else
                floatArrayOf(x * (1f + 0.03f * d) + 20f * wild * d.coerceAtLeast(0.35f) * (y / 60f).coerceAtMost(1f), y * (1f - d) + (if (j < 5) 5f * (rough(j, i) - 0.5f) else 0f), WAY + 14f * d + y * 0.50f * d + rib + 4f * wild)
            }
        } }
        fun face(a: FloatArray, b: FloatArray, c: FloatArray, snow: Boolean) {
            val ux = b[0] - a[0]; val uy = b[1] - a[1]; val uz = b[2] - a[2]; val vx = c[0] - a[0]; val vy = c[1] - a[1]; val vz = c[2] - a[2]
            var nx = uy * vz - uz * vy; var ny = uz * vx - ux * vz; var nz = ux * vy - uy * vx; val l = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz); if (l < 1e-3f) return
            nx /= l; ny /= l; nz /= l; if (nz < 0f && ny < 0.5f) { nx = -nx; ny = -ny; nz = -nz }
            tone(if (snow) Paint.SNOW else Paint.STONE, Tones.band(nx * sun.x + ny * sun.y + nz * sun.z)); pen.quad(a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2], c[0], c[1], c[2], nx, ny, nz)
        }
        for (i in 0 until n - 1) {
            // The way itself: bright snow with a lip.
            val x0 = crest[i * 2]; val y0 = crest[i * 2 + 1]; val x1 = crest[i * 2 + 2]; val y1 = crest[i * 2 + 3]; val level = kotlin.math.abs(y1 - y0) < 0.1f
            tone(Paint.SNOW, if (level) Tones.LIGHT else if (y1 > y0) Tones.SHADE else Tones.LIGHT); pen.quad(x0, y0, WAY, x1, y1, WAY, x1, y1, -WAY, x0, y0, -WAY, 0f, 1f, 0f)
            tone(Paint.SNOW, Tones.MID); pen.quad(x0, y0, WAY + 0.6f, x1, y1, WAY + 0.6f, x1, y1 - 4.5f, WAY + 0.6f, x0, y0 - 4.5f, WAY + 0.6f, 0f, 0f, 1f)
            // The back is one dark card: nobody sees it.
            tone(Paint.STONE, Tones.DEEP); pen.quad(x0, y0, -WAY, x1, y1, -WAY, x1, -3f, -WAY - 1f, x0, -3f, -WAY - 1f, 0f, 0f, -1f)
            for (j in 0 until DOWNS) {
                val a = at[i][j]; val b = at[i + 1][j]; val c = at[i + 1][j + 1]; val d = at[i][j + 1]
                // Snow: the apron at the foot, the summit's cap with its torn edge, and a patch on a shoulder here and there.
                val high = (y0 + y1) / 2; val cap = high > 92f && j == 0; val torn = high > 92f && j == 1 && i % 2 == 0; val patch = j in 1..3 && rough(i, j + 20) > 0.86f
                val s = j == DOWNS - 1 || cap || patch
                if (torn) { face(a, d, b, true); face(b, d, c, false) } else if ((i + j) % 2 == 0) { face(a, d, c, s); face(a, c, b, s && !patch) } else { face(a, d, b, s && !patch); face(b, d, c, s) }
            }
        }
        pen.shade = true
    }

    /** From one to the next, waist high. */
    fun rope(pen: Pen) {
        pen.shade = false
        for (i in 0 until STEPS - 2) {
            val h = 11f; val m = 6; var px = stepX(i); var py = stepY(i) + h
            for (q in 1..m) { val u = q.toFloat() / m; val x = stepX(i) + (stepX(i + 1) - stepX(i)) * u; val y = stepY(i) + (stepY(i + 1) - stepY(i)) * u + h - 16f * u * (1 - u); pen.paint(Paint.ROPE, if (q % 2 == 0) 1f else 0.7f); pen.tube(px, py, 3f, x, y, 3f, 0.95f, 0.95f, 5); px = x; py = y }
        }
        pen.shade = true
    }

    /** What it stands on: a few fat lobes, as under the real ones. */
    fun cloud(pen: Pen) {
        val sky = Sky.Dawn; val tone = FloatArray(12) { Tones.of(sky, Paint.SNOW.ordinal, it / 3, it % 3) }; pen.shade = false
        fun lobe(x: Float, z: Float, w: Float, d: Float, up: Float, turn: Float) = Bank.lobe(pen, tone, sky, x, z, w, d, up, turn, 20f)
        lobe(0f, 22f, 214f, 74f, 3f, 0.2f)
        for (i in 0 until 9) { val u = (i * 0.618034f) % 1f; val x = -212f + 53f * i; val out = 1f - (x / 212f) * (x / 212f); lobe(x, 14f + 74f * kotlin.math.sqrt(out.coerceAtLeast(0f)), 42f + 13f * u, 26f + 10f * u, 8f + 13f * ((i * 0.38f) % 1f), i * 0.9f) }
        pen.shade = true
    }
}
