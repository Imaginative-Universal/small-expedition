package com.jamesashley.expedition.view

import com.jamesashley.expedition.figure.Batch
import com.jamesashley.expedition.figure.Deed
import com.jamesashley.expedition.figure.Figure
import com.jamesashley.expedition.figure.Finale
import com.jamesashley.expedition.figure.Rig
import com.jamesashley.expedition.figure.Sxm
import com.jamesashley.expedition.figure.Worn
import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.kit.scene.TAU
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.Sky
import com.jamesashley.expedition.terrain.Tones
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Paints the party's photograph (art bible, "The summit, brought close") in plain Kotlin: no camera, nothing of the room,
 * only the figures, the flag and the find on a made-up summit. Some 0.7 million pixels, so for a thread of its own.
 */
internal object Darkroom {
    /** The picture's size: twice the card's 280 x 168. */
    const val W = 560; const val H = 336
    private const val FINE = 2
    /** The eye: its height and distance, and how much of the summit the picture is wide, metres. */
    private const val EYE_Y = 0.052f; private const val EYE_Z = 0.32f; private const val WIDE = 0.150f; /** For 4, 5 and 6, whose towers and finds are the highest. */ private const val WIDER = 0.170f; private const val LOW = -0.010f
    /** How far each has got with their own cheer when the shutter opens, seconds: a moment in which faces show. */
    private val MOMENT = floatArrayOf(1.30f, 1.10f, 1.45f, 1.24f, 1.55f, 1.62f, 1.20f)
    /** When the shutter opens in each expedition's summit scene (figure/Finale), seconds on its clock: the moment that tells the diary's line. */
    private val SHUTTER = floatArrayOf(0f, 2.3f, 1.4f, 2.3f, 2.7f, 2.7f, 2.3f, 3.2f, 2.3f)
    private const val DOT = 3; private const val STEP = 1f / 60f; private const val GAP = 0.0235f; private const val FLAG = 0.00085f

    /**
     * The picture as [W] x [H] ARGB pixels, row by row. [rigs] by climber id; [there]: who is in it; [flag]: the pennant's
     * model, for its pole; [find]: what was found, or null. [level] 1..8: they stand as in that summit's scene, at [at]
     * seconds of it; 0 (Free Climb): they cheer. [worn]: what each wears for good, by climber id.
     */
    fun develop(rigs: List<Rig>, there: BooleanArray, sky: Sky, flag: Sxm, find: Sxm?, level: Int = 0, at: Float = SHUTTER[if (level in 0..8) level else 0], worn: List<Worn> = emptyList()): IntArray {
        val film = Film(W * FINE, H * FINE, if (level in 4..6) WIDER else WIDE)
        val night = sky == Sky.Night; val far = Tint().set(sky, level).rgb; val near = if (night) Tint().lamp().rgb else far
        backdrop(film, sky, far)

        // The summit's snow, and a flat shadow under everyone.
        val pen = Pen(film::quad); pen.shade = false
        fun snow(band: Int): FloatArray { val o = (Paint.SNOW.ordinal * 4 + band) * 3; return floatArrayOf(near[o], near[o + 1], near[o + 2]) }
        val light = snow(Tones.LIGHT); val shade = snow(Tones.MID)
        val back = -0.060f; val n = 12
        for (i in 0 until n) {
            // Its far edge is a low, uneven hump.
            fun x(k: Int) = -0.16f + 0.32f * k / n
            fun y(k: Int) = -0.004f + 0.007f * cos(x(k) * 14f) + 0.0012f * sin(k * 2.3f)
            film.quad(floatArrayOf(x(i), 0f, 0.2f, x(i + 1), 0f, 0.2f, x(i + 1), 0f, -0.03f, x(i), 0f, -0.03f), light); film.quad(floatArrayOf(x(i), 0f, -0.03f, x(i + 1), 0f, -0.03f, x(i + 1), y(i + 1), back, x(i), y(i), back), light)
        }
        fun shadow(x: Float, z: Float, r: Float) { for (i in 0 until 14) { val a = TAU * i / 14; val b = TAU * (i + 1) / 14; film.quad(floatArrayOf(x, 0.0005f, z, x + r * cos(a), 0.0005f, z + r * 0.6f * sin(a), x + r * cos(b), 0.0005f, z + r * 0.6f * sin(b), x, 0.0005f, z), shade) } }

        val sun = Tones.toward(sky); val batch = Batch(6000); batch.begin(); batch.eye(0f, EYE_Y, EYE_Z); batch.light.from(sun.x, sun.y, max(sun.z, 0.45f))
        val tint = if (night) Tint.GLOW else Tint.props(sky)
        fun pose(id: Int, x: Float, z: Float) {
            val f = Figure(rigs[id]); f.worn = worn.getOrElse(id) { Worn.NONE }; f.state = ClimberState.Cheer; f.cheer = 1f; f.place(x, 0.0005f, z); f.faceX = -x * 0.8f; f.faceZ = EYE_Z
            f.tintR = tint[0]; f.tintG = tint[1]; f.tintB = tint[2]
            repeat((MOMENT[id] / STEP).toInt()) { f.clock += STEP; f.step(STEP, 0f, EYE_Y, EYE_Z) }
            f.write(batch); shadow(x, z, 0.0095f)
        }
        // A row round the flag, the ones at its ends a little nearer; Dot jumps in front.
        val row = there.indices.filter { there[it] && it != DOT && it < rigs.size }; val dot = there.size > DOT && there[DOT]
        val gap = if (row.isEmpty()) 0f else -0.5f * GAP * (row.size % 2); val room = if (!dot) 0f else if (row.size > 5) 0.002f else 0.007f
        val atX = FloatArray(Finale.N); val atZ = FloatArray(Finale.N)
        for ((k, id) in row.withIndex()) { val u = k - (row.size - 1) / 2f; atX[id] = u * GAP + if (u * GAP < gap) -room else room; atZ[id] = 0.002f + 0.0022f * abs(u) }
        if (dot) { atX[DOT] = gap; atZ[DOT] = 0.030f }
        // Where the find lies, and how it is turned and sized, unless the scene puts it into somebody's hands.
        var findX = gap + GAP + room; var findY = 0.0005f; var findZ = 0.036f; var findYaw = 0.3f; var findSize = 1f
        if (level !in 1..8) { for (id in row) pose(id, atX[id], atZ[id]); if (dot) pose(DOT, atX[DOT], atZ[DOT]) }
        else {
            val up = BooleanArray(Finale.N) { it < rigs.size && it < there.size && there[it] }
            val scene = Finale(level, up, 0f, 0.0005f, 0f, 0f, atX, atZ, 0f, EYE_Z)
            val all = List(rigs.size) { id -> Figure(rigs[id]).also { it.worn = worn.getOrElse(id) { Worn.NONE }; it.state = if (id < Finale.N && up[id]) ClimberState.Wait else ClimberState.Tent; it.tintR = tint[0]; it.tintG = tint[1]; it.tintB = tint[2] } }
            fun move() {
                for (f in all) { val n = f.id; if (n >= Finale.N || !up[n]) continue
                    f.place(atX[n] + scene.offX[n], 0.0005f + scene.y[n], atZ[n] + scene.offZ[n]); f.walked = scene.walked[n]; f.faceX = scene.faceX[n]; f.faceZ = scene.faceZ[n]; f.glad = !scene.sad
                    f.deed = if (scene.t > 0f) scene.deed[n] else null; f.deedT = scene.t; f.deedN = scene.role[n]; f.mateX = scene.aimX[n]; f.mateZ = scene.aimZ[n]
                    val d = f.deed; f.watch = if (n != scene.lead && scene.held.on && (d == Deed.Marvel || d == Deed.Clap || d == Deed.Bow && level == 4)) scene.sight else null
                    f.step(STEP, 0f, EYE_Y, EYE_Z) }
                scene.carry(all)
            }
            move()
            var left = 1200; while (scene.t < at && left-- > 0) { scene.step(STEP, 0f, EYE_Z, 0f, 0.0005f, 0f); move() }
            for (f in all) if (f.id < Finale.N && up[f.id]) { f.write(batch); shadow(f.x, f.z, 0.0095f) }
            val h = scene.held
            if (h.on) { findX = h.x; findY = h.y; findZ = h.z; findYaw = h.yaw; findSize = h.size } else { findX = Finale.FIND_U * 0.001f; findZ = Finale.FIND_V * 0.001f }
        }
        film.batch(batch)

        val lamp = tint
        val props = Pen { p, c -> for (i in 0 until 12) c[i] *= lamp[i % 3]; film.quad(p, c) }
        props.frame(0f, 0.001f, -0.020f, 0f, 1f, FLAG); props.model(flag) { it == "pole" }
        pen.frame(0f, 0.001f, -0.020f, 0f, 1f, FLAG); pen.shade = false; PeakLive.flag(pen, 1f, 1f, 0.25f, 0.4f, 0, goal = true)
        if (find != null) { shadow(findX, findZ, 0.011f * findSize); props.frame(findX, findY, findZ, findYaw, 1f, 0.0008f * findSize); props.model(find) { it != "mound" } }
        return film.print(FINE)
    }

    private fun mix(a: Paint, b: Paint, k: Float) = floatArrayOf(a.r + (b.r - a.r) * k, a.g + (b.g - a.g) * k, a.b + (b.b - a.b) * k)

    /** The sky in one flat colour of the wood-cuts, sun or moon, and two ridges far away in the tones the mountain has under it. */
    private fun backdrop(film: Film, sky: Sky, tone: FloatArray) {
        film.fill(when (sky) {
            Sky.Dawn -> mix(Paint.ROSE, Paint.SNOW, 0.5f); Sky.Noon -> mix(Paint.BLUE, Paint.SNOW, 0.35f); Sky.Dusk -> mix(Paint.ROPE, Paint.SNOW, 0.35f)
            Sky.Night -> mix(Paint.INK, Paint.INK, 0f); Sky.Storm -> mix(Paint.STONE, Paint.SNOW, 0.25f)
        })
        val side = if (Tones.toward(sky).x >= 0f) 1f else -1f
        if (sky != Sky.Storm) { val c = if (sky == Sky.Night) Paint.CANVAS else Paint.YELLOW; film.disc(0.5f + 0.36f * side, 0.17f, 0.075f, floatArrayOf(c.r, c.g, c.b)) }
        else for (i in 0 until 46) { val u = (i * 0.618034f) % 1f; val v = (i * 0.754878f) % 1f; film.disc(u, v * 0.7f, 0.004f + 0.003f * ((i * 0.38f) % 1f), floatArrayOf(Paint.SNOW.r, Paint.SNOW.g, Paint.SNOW.b)) }
        fun rock(band: Int): FloatArray { val o = (Paint.STONE.ordinal * 4 + band) * 3; return floatArrayOf(tone[o], tone[o + 1], tone[o + 2]) }
        fun snow(band: Int): FloatArray { val o = (Paint.SNOW.ordinal * 4 + band) * 3; return floatArrayOf(tone[o], tone[o + 1], tone[o + 2]) }
        for ((i, p) in PEAKS.withIndex()) {
            val (x, y, w) = p; val lit = if (i < 3) Tones.MID else Tones.LIGHT; val dark = if (i < 3) Tones.MID else Tones.SHADE
            // Two flanks, one lit, and a cap of snow with a notched edge.
            val far = i < 3; val a = if (far) snow(Tones.MID) else rock(lit); val b = if (far) snow(Tones.SHADE) else rock(dark); val l = if (side > 0) b else a; val r = if (side > 0) a else b
            val ridge = x + 0.02f * side * -1f
            film.poly(l, x, y, ridge, 1f, x - w, 1f); film.poly(r, x, y, x + w, 1f, ridge, 1f)
            if (!far) {
                val h = 0.30f * (1f - y); val e = w * 0.30f; val m = ridge - x
                film.poly(if (side > 0) snow(Tones.SHADE) else snow(Tones.LIGHT), x, y, x + m * 0.30f, y + h * 0.9f, x - e * 0.45f, y + h * 0.72f, x - e, y + h)
                film.poly(if (side > 0) snow(Tones.LIGHT) else snow(Tones.SHADE), x, y, x + e, y + h, x + e * 0.5f, y + h * 0.70f, x + m * 0.30f, y + h * 0.9f)
            }
        }
    }
    /** Tip and half width of each, in parts of the picture: three far, two nearer. */
    private val PEAKS = listOf(Triple(0.18f, 0.48f, 0.30f), Triple(0.52f, 0.42f, 0.30f), Triple(0.86f, 0.50f, 0.28f), Triple(0.05f, 0.40f, 0.26f), Triple(0.96f, 0.36f, 0.26f))

    /** A picture with depth. Colours are linear until [print]. */
    private class Film(val w: Int, val h: Int, wide: Float) {
        private val rgb = IntArray(w * h); private val deep = FloatArray(w * h) { 1e9f }
        private val f = w * EYE_Z / wide; private val mid = h - (EYE_Y - LOW) / EYE_Z * f
        private val sx = FloatArray(4); private val sy = FloatArray(4); private val sz = FloatArray(4); private val one = FloatArray(12)

        private fun pack(r: Float, g: Float, b: Float): Int = (255 shl 24) or (byte(r) shl 16) or (byte(g) shl 8) or byte(b)
        private fun byte(v: Float) = (v.coerceIn(0f, 1f).pow(1f / 2.2f) * 255f + 0.5f).toInt()
        fun fill(c: FloatArray) = rgb.fill(pack(c[0], c[1], c[2]))
        fun disc(u: Float, v: Float, r: Float, c: FloatArray) {
            val x = u * w; val y = v * h; val q = r * w; val p = pack(c[0], c[1], c[2])
            for (j in max(0, (y - q).toInt())..min(h - 1, (y + q).toInt() + 1)) for (i in max(0, (x - q).toInt())..min(w - 1, (x + q).toInt() + 1)) if ((i - x) * (i - x) + (j - y) * (j - y) < q * q) rgb[j * w + i] = p
        }
        /** A flat shape behind everything; corners in parts of the picture. */
        fun poly(c: FloatArray, vararg at: Float) {
            val p = pack(c[0], c[1], c[2]); val n = at.size / 2; var x0 = 1f; var x1 = 0f; var y0 = 1f; var y1 = 0f
            for (k in 0 until n) { x0 = min(x0, at[k * 2]); x1 = max(x1, at[k * 2]); y0 = min(y0, at[k * 2 + 1]); y1 = max(y1, at[k * 2 + 1]) }
            for (j in max(0, (y0 * h).toInt())..min(h - 1, (y1 * h).toInt())) for (i in max(0, (x0 * w).toInt())..min(w - 1, (x1 * w).toInt())) {
                val x = (i + 0.5f) / w; val y = (j + 0.5f) / h; var inside = false; var b = n - 1
                for (a in 0 until n) { val ay = at[a * 2 + 1]; val by = at[b * 2 + 1]; if ((ay > y) != (by > y) && x < (at[b * 2] - at[a * 2]) * (y - ay) / (by - ay) + at[a * 2]) inside = !inside; b = a }
                if (inside) rgb[j * w + i] = p
            }
        }

        /** Four corners, x y z each, and one linear colour or one a corner (the first counts). */
        fun quad(p: FloatArray, c: FloatArray) = face(p, pack(c[0], c[1], c[2]))
        fun batch(b: Batch) {
            for (q in 0 until b.count) {
                for (k in 0..3) for (r in 0..2) one[k * 3 + r] = b.out[(q * 4 + k) * Batch.STRIDE + r]
                val bits = b.out[q * 4 * Batch.STRIDE + 3].toRawBits(); face(one, pack((bits and 255) / 255f, (bits ushr 8 and 255) / 255f, (bits ushr 16 and 255) / 255f))
            }
        }
        private fun face(p: FloatArray, c: Int) {
            for (k in 0..3) { val z = EYE_Z - p[k * 3 + 2]; if (z < 0.02f) return; sz[k] = 1f / z; sx[k] = w / 2f + p[k * 3] / z * f; sy[k] = mid - (p[k * 3 + 1] - EYE_Y) / z * f }
            tri(0, 1, 2, c); tri(0, 2, 3, c)
        }
        private fun tri(i: Int, j: Int, k: Int, c: Int) {
            val d = (sx[j] - sx[i]) * (sy[k] - sy[i]) - (sx[k] - sx[i]) * (sy[j] - sy[i]); if (abs(d) < 1e-6f) return
            val x0 = max(0, min(sx[i], min(sx[j], sx[k])).toInt()); val x1 = min(w - 1, max(sx[i], max(sx[j], sx[k])).toInt() + 1); val y0 = max(0, min(sy[i], min(sy[j], sy[k])).toInt()); val y1 = min(h - 1, max(sy[i], max(sy[j], sy[k])).toInt() + 1)
            for (y in y0..y1) for (x in x0..x1) {
                val a = ((x - sx[i]) * (sy[k] - sy[i]) - (sx[k] - sx[i]) * (y - sy[i])) / d; val b = ((sx[j] - sx[i]) * (y - sy[i]) - (x - sx[i]) * (sy[j] - sy[i])) / d
                if (a < 0f || b < 0f || a + b > 1f) continue
                val z = 1f / ((1f - a - b) * sz[i] + a * sz[j] + b * sz[k]); val o = y * w + x
                if (z < deep[o]) { deep[o] = z; rgb[o] = c }
            }
        }

        /** The finished picture, [n] times smaller, each pixel the mean of its [n] x [n]. */
        fun print(n: Int): IntArray = IntArray(w / n * (h / n)) { i ->
            val x = i % (w / n) * n; val y = i / (w / n) * n; var r = 0; var g = 0; var b = 0
            for (v in 0 until n) for (u in 0 until n) { val c = rgb[(y + v) * w + x + u]; r += c shr 16 and 255; g += c shr 8 and 255; b += c and 255 }
            val m = n * n; (255 shl 24) or (r / m shl 16) or (g / m shl 8) or b / m
        }
    }
}
