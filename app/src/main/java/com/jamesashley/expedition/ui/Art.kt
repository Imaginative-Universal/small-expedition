package com.jamesashley.expedition.ui

import com.jamesashley.expedition.view.Paint
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

/*
 * The nine wood-cut pictures as data (art bible, section 6 "Pictures"): a field 100 wide and 60 high, y down, flat shapes
 * only. No Compose and no Android here: Woodcut.kt draws it on the card, the test tree draws the same list to PNG.
 */

/** One flat shape: a filled polygon, or (with [line] > 0) a round-ended line that wide. [pts] is x, y, x, y... */
class Cut(val pts: FloatArray, val argb: Int, val line: Float = 0f)

object Art {
    const val W = 100f
    const val H = 60f

    /** The title's picture is wider: 100 x 35.5, the 496 x 176 it is given on the card. */
    const val TITLE_H = 35.5f
    fun title(): List<Cut> = Sheet().also { it.title() }.cuts

    private fun ink() = Paint.INK.hex()
    private fun Paint.hex() = 0xFF000000.toInt() or srgb
    /** The paint under a linear tone, as the mountain's bands are made (art bible, section 3). */
    private fun tone(p: Paint, r: Float, g: Float = r, b: Float = r): Int {
        fun c(shift: Int, k: Float) = ((p.srgb shr shift and 255) * k.pow(1f / 2.2f)).toInt().coerceIn(0, 255)
        return 0xFF000000.toInt() or (c(16, r) shl 16) or (c(8, g) shl 8) or c(0, b)
    }
    private fun mix(a: Int, b: Int, t: Float): Int {
        fun c(shift: Int) = ((a shr shift and 255) * (1f - t) + (b shr shift and 255) * t + 0.5f).toInt()
        return 0xFF000000.toInt() or (c(16) shl 16) or (c(8) shl 8) or c(0)
    }

    /** Picture [id]: 1..8 the expeditions, 0 Free Climb. */
    fun picture(id: Int): List<Cut> = Sheet().also {
        when (id) {
            1 -> it.firstRope()
            2 -> it.longWayDown()
            3 -> it.helpingHand()
            4 -> it.windyRidge()
            5 -> it.nightClimb()
            6 -> it.icefall()
            7 -> it.heavyLoad()
            8 -> it.seventh()
            else -> it.freeClimb()
        }
    }.cuts

    /** The same picture after dark, for a climb the night ended: every color turned down toward blue. The Night Climb is dark already. */
    fun dusk(id: Int): List<Cut> = if (id == 5) picture(id) else picture(id).map { c ->
        fun low(shift: Int, k: Float) = ((c.argb shr shift and 255) * k).toInt()
        Cut(c.pts, mix(0xFF000000.toInt() or (low(16, .50f) shl 16) or (low(8, .54f) shl 8) or low(0, .72f), ink(), .22f), c.line)
    }

    /** The same picture not yet climbed: one plate, INK and tints of it on CANVAS. */
    fun unclimbed(id: Int): List<Cut> = picture(id).map { c ->
        val light = (0.30f * (c.argb shr 16 and 255) + 0.59f * (c.argb shr 8 and 255) + 0.11f * (c.argb and 255)) / 255f
        val t = when { light < 0.22f -> 0f; light < 0.40f -> 0.34f; light < 0.66f -> 0.55f; light < 0.84f -> 0.76f; else -> 1f }
        Cut(c.pts, mix(ink(), Paint.CANVAS.hex(), t), c.line)
    }

    internal class Sheet {
        val cuts = ArrayList<Cut>()

        fun poly(argb: Int, vararg p: Float) { if (p.size >= 6) cuts += Cut(p, argb) }     // a clip can leave nothing
        fun poly(paint: Paint, vararg p: Float) = poly(paint.hex(), *p)
        fun line(argb: Int, width: Float, vararg p: Float) { cuts += Cut(p, argb, width) }
        fun line(paint: Paint, width: Float, vararg p: Float) = line(paint.hex(), width, *p)
        fun sky(argb: Int) = poly(argb, 0f, 0f, W, 0f, W, H, 0f, H)

        fun ellipse(x: Float, y: Float, rx: Float, ry: Float): FloatArray {
            val n = 40
            return FloatArray(n * 2) { i ->
                val a = (i / 2) * 2.0 * PI / n
                if (i % 2 == 0) x + rx * cos(a).toFloat() else y + ry * sin(a).toFloat()
            }
        }
        fun disc(argb: Int, x: Float, y: Float, r: Float) { cuts += Cut(ellipse(x, y, r, r), argb) }
        fun disc(paint: Paint, x: Float, y: Float, r: Float) = disc(paint.hex(), x, y, r)

        /** A rounded shape through the points (Catmull-Rom). */
        fun smooth(argb: Int, vararg p: Float) {
            val n = p.size / 2
            val out = ArrayList<Float>()
            for (i in 0 until n) for (s in 0 until 8) {
                val t = s / 8f
                for (k in 0..1) {
                    val a = p[(i + n - 1) % n * 2 + k]; val b = p[i * 2 + k]
                    val c = p[(i + 1) % n * 2 + k]; val d = p[(i + 2) % n * 2 + k]
                    out += 0.5f * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t * t * t)
                }
            }
            cuts += Cut(out.toFloatArray(), argb)
        }

        /** A peak standing on the foot with its three-toothed snow cap. */
        fun peak(x: Float, top: Float, half: Float, rock: Int, snow: Int = Paint.SNOW.hex()) {
            poly(rock, x, top, x + half, H, x - half, H)
            val y = top + (H - top) * 0.28f
            val c = half * 0.28f
            val d = (y - top) * 0.17f
            poly(snow, x, top, x + c, y, x + c * .66f, y - d, x + c * .42f, y + d, x + c * .14f, y - d,
                x - c * .12f, y + d * 1.5f, x - c * .40f, y - d * .6f, x - c * .68f, y + d, x - c, y)
        }

        /**
         * The wood-cut look: [n] slim wedges in the sky's colour along the lit flank of a peak, each fading to a point
         * uphill. [side] 1 the right flank, -1 the left.
         */
        fun gouges(x: Float, top: Float, half: Float, side: Int, sky: Int, n: Int = 6, length: Float = 9f) {
            val len = hypot(half, H - top)
            val ux = side * half / len; val uy = (H - top) / len        // down the flank
            val nx = -side * uy; val ny = side * ux                     // into the rock
            for (i in 0 until n) {
                val from = 0.36f + 0.60f * i / n + if (i % 2 == 0) 0f else 0.03f
                val deep = 1.5f + (i % 3) * 1.5f
                val px = x + ux * len * from + nx * deep
                val py = top + uy * len * from + ny * deep
                val l = length * (0.75f + 0.25f * ((i + 1) % 3) / 2f)
                poly(sky, px, py, px + ux * l + nx * 0.65f, py + uy * l + ny * 0.65f, px + ux * l - nx * 0.65f, py + uy * l - ny * 0.65f)
            }
        }

        /** A rope from a to b that hangs [sag] below the straight line in its middle. */
        fun rope(ax: Float, ay: Float, bx: Float, by: Float, sag: Float, width: Float = 1.1f, argb: Int = Paint.ROPE.hex()) {
            val n = 24
            val p = FloatArray((n + 1) * 2)
            for (i in 0..n) {
                val t = i / n.toFloat()
                p[i * 2] = ax + (bx - ax) * t
                p[i * 2 + 1] = ay + (by - ay) * t + sag * 4f * t * (1f - t)
            }
            cuts += Cut(p, argb, width)
        }

        /** A pennant on a pole standing at [x], [y]; [reach] < 0 flies to the left. */
        fun pennant(x: Float, y: Float, reach: Float = 9f, tall: Float = 11f, droop: Float = 0f) {
            line(Paint.INK, 0.9f, x, y, x, y - tall)
            poly(Paint.RED, x, y - tall, x + reach, y - tall + 2.6f + droop, x, y - tall + 5.4f)
            disc(Paint.BRASS, x, y - tall - 0.4f, 0.9f)
        }

        /** One of the party, seen small: a hood with a face, on a body. [y] is the middle of the head. */
        fun climber(coat: Paint, x: Float, y: Float, r: Float = 2.4f, body: Boolean = true, rim: Int = Paint.INK.hex()) {
            if (body) {
                poly(rim, x - r * .95f, y + r * .2f, x + r * .95f, y + r * .2f, x + r * 1.3f, y + r * 2.2f, x - r * 1.3f, y + r * 2.2f)
                poly(coat, x - r * .7f, y + r * .3f, x + r * .7f, y + r * .3f, x + r * 1.0f, y + r * 1.9f, x - r * 1.0f, y + r * 1.9f)
                line(rim, r * .45f, x - r * .45f, y + r * 2.2f, x - r * .55f, y + r * 2.9f)
                line(rim, r * .45f, x + r * .45f, y + r * 2.2f, x + r * .55f, y + r * 2.9f)
            }
            disc(rim, x, y, r * 1.2f)
            disc(coat, x, y, r)
            disc(Paint.SNOW, x, y + r * .12f, r * .62f)
            disc(Paint.CANVAS, x, y + r * .16f, r * .46f)
            disc(Paint.INK, x - r * .18f, y + r * .08f, r * .1f)
            disc(Paint.INK, x + r * .18f, y + r * .08f, r * .1f)
        }

        fun star(x: Float, y: Float, r: Float, argb: Int) {
            val w = r * 0.22f
            poly(argb, x, y - r, x + w, y - w, x + r, y, x + w, y + w, x, y + r, x - w, y + w, x - r, y, x - w, y - w)
        }

        // ---- The title: six on the rope, the seventh far ahead under his own flag.
        fun title() {
            val sky = Paint.BLUE.hex()
            poly(sky, 0f, 0f, W, 0f, W, TITLE_H, 0f, TITLE_H)
            disc(Paint.YELLOW, 12f, 9f, 5.2f)
            fun mount(x: Float, top: Float, half: Float, rock: Int) {
                val foot = TITLE_H
                poly(rock, x, top, x + half, foot, x - half, foot)
                val y = top + (foot - top) * 0.28f; val c = half * 0.28f; val d = (y - top) * 0.17f
                poly(Paint.SNOW, x, top, x + c, y, x + c * .66f, y - d, x + c * .42f, y + d, x + c * .14f, y - d,
                    x - c * .12f, y + d * 1.5f, x - c * .40f, y - d * .6f, x - c * .68f, y + d, x - c, y)
                // Gouges on the lit flank.
                val len = hypot(half, foot - top); val ux = half / len; val uy = (foot - top) / len
                for (i in 0 until 5) {
                    val from = 0.40f + 0.11f * i; val deep = 0.9f + (i % 3) * 0.8f
                    val px = x + ux * len * from - uy * deep; val py = top + uy * len * from + ux * deep
                    val l = (foot - top) * 0.17f
                    poly(sky, px, py, px + ux * l - uy * .4f, py + uy * l + ux * .4f, px + ux * l + uy * .4f, py + uy * l - ux * .4f)
                }
            }
            mount(84f, 9f, 22f, Paint.STONE.hex())
            mount(58f, 3.5f, 31f, ink())
            mount(27f, 17f, 23f, Paint.PLUM.hex())
            poly(Paint.SNOW, 0f, TITLE_H, 0f, 32f, 13f, 33.6f, 27f, 31.8f, 45f, 34f, 63f, 32.2f, 80f, 34.2f, 100f, 31.6f, 100f, TITLE_H)
            val coats = listOf(Paint.RED, Paint.BLUE, Paint.YELLOW, Paint.PLUM, Paint.PINE, Paint.ROSE)
            val at = floatArrayOf(14f, 27.4f, 22f, 24.8f, 30f, 23f, 38f, 21.4f, 45.5f, 18.8f, 52f, 15f)
            line(Paint.ROPE, 0.9f, 6f, 31f, *FloatArray(at.size) { if (it % 2 == 0) at[it] else at[it] + 2.4f }, 58f, 4.5f)
            coats.forEachIndexed { i, c -> climber(c, at[i * 2], at[i * 2 + 1], 1.7f, rim = Paint.SNOW.hex()) }
            // Hob, alone on the far peak.
            line(Paint.INK, 0.6f, 87f, 10f, 87f, 2f)
            poly(Paint.RED, 87f, 2f, 93f, 3.8f, 87f, 5.6f)
            climber(Paint.HOB, 83.4f, 7.2f, 1.5f, rim = Paint.SNOW.hex())
            poly(Paint.HOB, 81.9f, 6.4f, 82.4f, 5.2f, 84f, 4.8f, 85.4f, 5.6f, 85f, 6.6f, 83.4f, 6f)
        }

        // ---- 1. First Rope: a rope droops from the dark peak to the rose one, at dawn.
        fun firstRope() {
            val sky = Paint.CANVAS.hex()
            sky(sky)
            disc(Paint.YELLOW, 89f, 23f, 9.5f)
            peak(70f, 26f, 27f, Paint.ROSE.hex())
            gouges(70f, 26f, 27f, 1, sky, 5, 8f)
            peak(28f, 10f, 32f, ink())
            gouges(28f, 10f, 32f, 1, sky, 6, 10f)
            poly(Paint.SNOW, 0f, 60f, 0f, 54f, 14f, 56.5f, 30f, 54.5f, 47f, 58f, 62f, 55f, 80f, 58f, 100f, 54.5f, 100f, 60f)
            rope(28f, 12f, 70f, 28f, 18f, 1.3f)
            disc(Paint.BRASS, 28f, 12f, 1.3f)
            pennant(70f, 27f)
            climber(Paint.YELLOW, 45f, 31.5f, 2.3f)
        }

        // ---- 2. The Long Way Down: down the straight rope, the last one too fast.
        fun longWayDown() {
            val sky = Paint.CANVAS.hex()
            sky(sky)
            disc(Paint.YELLOW, 82f, 12f, 7f)
            peak(88f, 40f, 24f, Paint.STONE.hex())
            gouges(88f, 40f, 24f, -1, sky, 4, 6f)
            peak(16f, 4f, 36f, Paint.BLUE.hex())
            gouges(16f, 4f, 36f, 1, sky, 6, 11f)
            poly(Paint.SNOW, 0f, 60f, 0f, 55f, 24f, 58f, 46f, 53.5f, 60f, 56f, 76f, 52f, 100f, 58f, 100f, 60f)
            rope(16f, 8f, 88f, 42f, 0f, 1.2f)
            disc(Paint.BRASS, 16f, 8f, 1.4f)
            disc(Paint.BRASS, 88f, 42f, 1.4f)
            fun y(x: Float) = 8f + (x - 16f) * 34f / 72f
            for ((coat, x) in listOf(Paint.YELLOW to 34f, Paint.PLUM to 48f, Paint.PINE to 61f)) {
                line(Paint.INK, 0.6f, x, y(x), x, y(x) + 3f)
                climber(coat, x, y(x) + 4.4f, 2.2f)
            }
            for (i in 0..2) line(Paint.INK, 0.6f, 60f + i * 1.5f, 19f + i * 3f, 70f + i * 1.5f, 23.5f + i * 3f)
            climber(Paint.RED, 77f, y(77f) - 8.5f, 2.5f)
        }

        // ---- 3. A Helping Hand: a great open hand carries them across.
        fun helpingHand() {
            val sky = Paint.BLUE.hex()
            sky(sky)
            disc(Paint.SNOW, 13f, 11f, 3.6f); disc(Paint.SNOW, 18f, 12.4f, 2.6f); disc(Paint.SNOW, 8.6f, 12.6f, 2.4f)
            disc(Paint.SNOW, 80f, 8f, 2.6f); disc(Paint.SNOW, 84.4f, 9f, 2f)
            // The two sides of the gap.
            poly(Paint.STONE, 0f, 30f, 21f, 30f, 17f, 39f, 20.5f, 45f, 14f, 52f, 17f, 60f, 0f, 60f)
            poly(Paint.SNOW, 0f, 30f, 21f, 30f, 19.5f, 34f, 15f, 33f, 13f, 38f, 9f, 34.5f, 5f, 36f, 0f, 34f)
            poly(Paint.STONE, 100f, 30f, 80f, 30f, 83f, 40f, 78f, 47f, 84f, 53f, 81f, 60f, 100f, 60f)
            poly(Paint.SNOW, 100f, 30f, 80f, 30f, 81.5f, 34.5f, 86f, 33f, 89f, 39f, 92f, 34f, 96f, 36f, 100f, 33.5f)
            for (i in 0..3) {
                poly(sky, 9f - i, 42f + i * 4f, 16f - i * 1.5f, 40.6f + i * 4f, 16f - i * 1.5f, 41.8f + i * 4f)
                poly(sky, 91f + i, 42f + i * 4f, 84f + i, 40.6f + i * 4f, 84f + i, 41.8f + i * 4f)
            }
            // The hand, from below: arm, cuff, palm up, thumb as the rail at the right.
            val skin = Paint.CANVAS.hex()
            smooth(ink(), 23f, 33.2f, 27f, 30.6f, 40f, 31.4f, 58f, 31.2f, 66f, 29f, 68.6f, 21.4f, 73f, 19.6f, 76.2f, 23f,
                76f, 32f, 74f, 40f, 67f, 46f, 66f, 54f, 68f, 62f, 45f, 62f, 45.6f, 52f, 40f, 43.6f, 29f, 39.6f, 23.4f, 37f)
            smooth(skin, 24.4f, 33.6f, 28f, 31.8f, 40f, 32.6f, 58.4f, 32.4f, 67f, 30f, 69.6f, 22.2f, 72.8f, 21f, 74.8f, 23.6f,
                74.6f, 32f, 72.6f, 39.4f, 65.8f, 45.2f, 64.6f, 54f, 66.4f, 61.6f, 46.6f, 61.6f, 47f, 51.6f, 41f, 42.4f, 29.4f, 38.4f, 24.8f, 36.4f)
            // Three fingers lie together.
            line(Paint.INK, 0.8f, 24.6f, 33.8f, 30f, 34.8f, 40f, 35.4f, 50f, 35.2f)
            line(Paint.INK, 0.8f, 25.8f, 36.8f, 31f, 37.8f, 40f, 38.6f, 48f, 38.8f)
            line(Paint.INK, 0.8f, 68f, 30f, 64f, 36f, 56f, 39.6f)
            poly(Paint.RED, 45.4f, 52f, 65.8f, 52f, 66.6f, 57.4f, 45.2f, 57.4f)
            val coats = listOf(Paint.RED, Paint.BLUE, Paint.YELLOW, Paint.PLUM, Paint.PINE, Paint.ROSE)
            coats.forEachIndexed { i, c -> climber(c, 29.5f + i * 7.4f, 24.6f + if (i % 2 == 0) 0f else -0.9f, 2.3f) }
        }

        // ---- 4. The Windy Ridge: everything blown one way.
        fun windyRidge() {
            val sky = mix(tone(Paint.ROPE, 0.8f), Paint.SNOW.hex(), 0.5f)
            sky(sky)
            fun streak(x: Float, y: Float, l: Float) = poly(Paint.SNOW, x, y, x + l * .8f, y - .75f, x + l, y, x + l * .8f, y + .75f)
            streak(6f, 9f, 30f); streak(40f, 15f, 22f); streak(20f, 22f, 16f)
            poly(Paint.INK, 0f, 50f, 30f, 30f, 62f, 36f, 100f, 18f, 100f, 60f, 0f, 60f)
            poly(Paint.SNOW, 0f, 50f, 30f, 30f, 62f, 36f, 100f, 18f, 100f, 24f, 92f, 24.6f, 87f, 30f, 80f, 29f, 72f, 36f, 62f, 40.6f,
                52f, 37.6f, 45f, 40f, 38f, 35.4f, 30f, 35f, 24f, 41f, 20f, 39.6f, 13f, 47f, 8f, 46.4f)
            // Gouges along the lit flank, parallel to the last rise of the ridge.
            for (i in 0..5) {
                val x = 58f + (i % 3) * 9f + (i / 3) * 5f
                val y = 61f - (i % 3) * 4.3f - (i / 3) * 9f
                poly(sky, x, y, x + 10f, y - 4.7f, x + 0.5f, y + 1.1f)
            }
            line(Paint.ROPE, 0.9f, 20f, 33.6f, 30f, 28.6f, 38f, 33f, 47f, 32f, 55f, 34.8f, 63f, 32.4f, 71f, 34f)
            climber(Paint.YELLOW, 30f, 25.6f, 2.3f)
            climber(Paint.BLUE, 47f, 29f, 2.3f)
            climber(Paint.PINE, 63f, 29.4f, 2.3f)
            pennant(95f, 20.5f, -14f, 13f, -1f)
            streak(52f, 47f, 28f); streak(8f, 56f, 18f); streak(72f, 9f, 14f)
        }

        // ---- 5. The Night Climb: one pool of lantern light on a dark peak.
        fun nightClimb() {
            sky(ink())
            val rock = tone(Paint.STONE, 0.4f)
            peak(50f, 8f, 40f, rock, tone(Paint.SNOW, 0.30f, 0.42f, 0.66f))
            gouges(50f, 8f, 40f, -1, ink(), 6, 10f)
            // The lantern's pool: a yellow rim, and the rock inside it in the tones of noon.
            val x = 41f; val y = 37f; val r = 14f
            disc(Paint.YELLOW, x, y, r)
            val inner = ellipse(x, y, r - 1f, r - 1f)
            poly(mix(Paint.YELLOW.hex(), Paint.CANVAS.hex(), 0.55f), *inner)
            poly(Paint.STONE.hex(), *clip(floatArrayOf(50f, 8f, 90f, 60f, 10f, 60f), inner))
            poly(mix(Paint.STONE.hex(), Paint.CANVAS.hex(), 0.38f), *clip(floatArrayOf(45f, 14.5f, 54f, 36f, 48f, 60f, 10f, 60f), inner))
            poly(Paint.SNOW, *clip(floatArrayOf(20f, 40.4f, 48f, 40.4f, 47f, 43.4f, 42f, 42.6f, 37f, 45f, 32f, 43f, 27f, 44f, 20f, 43f), inner))
            poly(Paint.INK, *clip(floatArrayOf(24f, 44.4f, 46f, 43.8f, 40f, 46f), inner))
            rope(33f, 40f, 50.6f, 27f, 3f, 1f)
            climber(Paint.RED, 36f, 32.8f, 2.6f)
            val lx = 43.6f; val ly = 37.4f
            for (i in 0 until 8) {
                val a = i * PI.toFloat() / 4f
                line(Paint.YELLOW, 0.6f, lx + 2.6f * cos(a), ly + 2.6f * sin(a), lx + 3.9f * cos(a), ly + 3.9f * sin(a))
            }
            disc(Paint.INK, lx, ly, 1.8f); disc(Paint.YELLOW, lx, ly, 1.2f)
            disc(Paint.CANVAS, 14f, 12f, 6f); disc(ink(), 16.8f, 10.4f, 5.4f)
            val at = floatArrayOf(27f, 7f, 2f, 8f, 27f, 1.3f, 33f, 17f, 1.1f, 68f, 8f, 1.6f, 79f, 18f, 2.2f, 91f, 7f, 1.3f, 94f, 29f, 1.2f, 7f, 41f, 1.5f, 85f, 35f, 1f)
            for (i in at.indices step 3) star(at[i], at[i + 1], at[i + 2], Paint.SNOW.hex())
        }

        // ---- 6. The Icefall: a stair of ice, one step gone loose.
        fun icefall() {
            val sky = Paint.CANVAS.hex()
            sky(sky)
            disc(Paint.YELLOW, 80f, 14f, 6f)
            poly(Paint.STONE, 0f, 4f, 10f, 9f, 26f, 19f, 42f, 29f, 58f, 41f, 74f, 48f, 100f, 58f, 100f, 60f, 0f, 60f)
            poly(tone(Paint.STONE, 0.45f), 0f, 26f, 12f, 30f, 17f, 40f, 30f, 42f, 37f, 52f, 52f, 51f, 62f, 60f, 0f, 60f)
            fun step(x: Float, y: Float, tilt: Float) {
                val c = cos(tilt); val s = sin(tilt)
                fun turned(argb: Int, vararg p: Float) =
                    poly(argb, *FloatArray(p.size) { i -> val k = i / 2 * 2; if (i % 2 == 0) x + c * p[k] - s * p[k + 1] else y + s * p[k] + c * p[k + 1] })
                turned(Paint.ICE.hex(), 0f, 0f, 16.4f, 0f, 16.4f, 4.6f, 0f, 4.6f)
                turned(Paint.SNOW.hex(), 0f, 3f, 16.4f, 3f, 16.4f, 6f, 14.6f, 6f, 13.6f, 12f, 12.4f, 6f, 10f, 6f, 9f, 9f, 8f, 6f,
                    5.4f, 6f, 4.4f, 13.6f, 3.2f, 6f, 1.6f, 8.6f, 0f, 6f)
            }
            step(8f, 8f, 0f); step(24f, 18f, 0f); step(40f, 28f, 0f); step(59f, 38f, 14f * PI.toFloat() / 180f); step(78f, 49f, 0f)
            line(Paint.INK, 0.7f, 30f, 18f, 33f, 20.6f, 31.6f, 22.4f, 35f, 24f)
            line(Paint.INK, 0.7f, 64f, 39.4f, 67f, 42f, 66f, 43.6f, 69.4f, 46f)
            for (i in 0..2) disc(Paint.ICE, 57f + i * 1.6f, 48f + i * 3.6f, 1.2f - i * 0.25f)
            rope(12f, 8f, 46f, 28f, 5f, 1f)
            climber(Paint.PINE, 27f, 11.2f, 2.3f)
            for (i in 0..3) disc(Paint.INK, 49f + i * 2.6f, 25.4f - i * 1.8f - (i % 2) * 0.3f, 0.45f)
            climber(Paint.RED, 62f, 22f, 2.6f)
        }

        // ---- 7. The Heavy Load: hand over hand, the basket goes up.
        fun heavyLoad() {
            val sky = mix(Paint.ROSE.hex(), Paint.SNOW.hex(), 0.5f)
            sky(sky)
            disc(Paint.YELLOW, 18f, 17f, 8f)
            peak(14f, 38f, 30f, Paint.PLUM.hex())
            gouges(14f, 38f, 30f, 1, sky, 4, 7f)
            poly(Paint.INK, 63f, 10f, 100f, 10f, 100f, 60f, 60f, 60f, 62.4f, 46f, 58.4f, 36f, 61f, 24f, 59f, 15f)
            poly(Paint.SNOW, 62.4f, 10f, 66f, 6.6f, 76f, 7.8f, 88f, 5.4f, 100f, 7f, 100f, 13f, 94f, 12f, 91f, 16f, 87f, 12.4f, 76f, 13f, 73f, 18f, 70f, 12.8f)
            for (i in 0..5) poly(sky, 64f + (i % 3) * 2.4f, 19f + i * 6.4f, 65.2f + (i % 3) * 2.4f, 19f + i * 6.4f, 63.4f + (i % 3) * 2.4f, 28f + i * 6.4f)
            poly(Paint.WOOD, 46f, 6.6f, 64f, 8.4f, 64f, 11.4f, 46f, 9.2f)
            line(Paint.INK, 0.8f, 52f, 8f, 52f, 12f)
            line(Paint.ROPE, 1.1f, 47f, 12f, 47f, 40f)
            line(Paint.ROPE, 1.1f, 57f, 12f, 57f, 50f, 55.6f, 55f, 51f, 57f, 46f, 56f)
            disc(Paint.INK, 52f, 12f, 5.8f); disc(Paint.BRASS, 52f, 12f, 5f); disc(Paint.INK, 52f, 12f, 1.5f)
            line(Paint.SNOW, 0.8f, 52f, 12f, 54.6f, 8.6f)
            // The basket, its load under a red cloth.
            line(Paint.INK, 0.7f, 39f, 44.4f, 47f, 36f, 55f, 44.4f)
            smooth(Paint.RED.hex(), 40f, 45f, 41f, 40.6f, 45f, 39f, 49f, 40f, 53f, 41f, 54f, 45f, 47f, 46f)
            poly(Paint.INK, 37.6f, 43.6f, 56.4f, 43.6f, 53.4f, 55f, 40.6f, 55f)
            poly(Paint.WOOD, 38.8f, 44.6f, 55.2f, 44.6f, 52.6f, 54f, 41.4f, 54f)
            line(Paint.INK, 0.8f, 39.6f, 48f, 54.4f, 48f)
            line(Paint.INK, 0.8f, 40.6f, 51.4f, 53.4f, 51.4f)
            fun hand(y: Float) {
                line(Paint.INK, 7f, 79f, y + 17f, 60f, y + 1.4f)
                line(Paint.BLUE, 5.6f, 79f, y + 17f, 62f, y + 3f)
                line(Paint.SNOW, 5.8f, 63.4f, y + 4.2f, 62f, y + 3f)
                smooth(ink(), 53.4f, y - 2.6f, 58f, y - 4.2f, 62.6f, y - 1f, 63f, y + 4f, 59f, y + 5.2f, 54f, y + 3f)
                smooth(Paint.CANVAS.hex(), 54.4f, y - 1.8f, 58f, y - 3.2f, 61.6f, y - 0.6f, 62f, y + 3.2f, 59f, y + 4.2f, 54.8f, y + 2.2f)
                line(Paint.INK, 0.5f, 54.6f, y - 0.2f, 59f, y + 0.4f)
                line(Paint.INK, 0.5f, 54.8f, y + 1.6f, 58.6f, y + 2.2f)
            }
            hand(23f); hand(35f)
        }

        // ---- 8. The Seventh Climber: in the storm, one waits on a ledge.
        fun seventh() {
            val sky = tone(Paint.STONE, 0.6f)
            sky(sky)
            peak(56f, 2f, 42f, ink())
            gouges(56f, 2f, 42f, 1, sky, 6, 11f)
            fun body(x: Float, y: Float, w: Float, c: Int) {
                disc(c, x - w * .22f, y - 2f, w * .16f); disc(c, x + w * .08f, y - 3f, w * .2f); disc(c, x + w * .3f, y - 1f, w * .12f)
                smooth(c, x - w * .5f, y, x - w * .25f, y - 2.4f, x + w * .25f, y - 2.4f, x + w * .5f, y, x + w * .25f, y + 1.4f, x - w * .25f, y + 1.4f)
            }
            fun cloud(x: Float, y: Float, w: Float) {
                // Each cloud twice: a snow edge first, then the cloud a little above it.
                body(x, y + 0.9f, w, mix(Paint.STONE.hex(), Paint.SNOW.hex(), 0.6f))
                body(x, y, w, Paint.STONE.hex())
            }
            cloud(17f, 14f, 30f); cloud(87f, 21f, 26f)
            poly(Paint.INK, 46f, 33f, 68f, 33f, 60f, 39f, 52f, 37f)
            poly(Paint.SNOW, 46f, 31.4f, 69f, 31.4f, 67f, 34.6f, 62f, 33.8f, 58f, 36f, 52f, 34f, 47f, 34.4f)
            line(Paint.ROPE, 1f, 14f, 61f, 26f, 55f, 34f, 52.6f, 42f, 46f, 51f, 44.6f, 55f, 38f, 60f, 33f)
            val coats = listOf(Paint.ROSE, Paint.PINE, Paint.PLUM, Paint.YELLOW, Paint.BLUE, Paint.RED)
            val at = floatArrayOf(21f, 52f, 29f, 48.6f, 36f, 45.4f, 43f, 40.4f, 50f, 39f, 56f, 36.6f)
            coats.forEachIndexed { i, c -> climber(c, at[i * 2], at[i * 2 + 1] - 0.6f, 2f, rim = Paint.SNOW.hex()) }
            climber(Paint.HOB, 61f, 24.6f, 2.5f, rim = Paint.SNOW.hex())
            smooth(Paint.HOB.hex(), 57.8f, 23.6f, 58.6f, 21.6f, 61f, 20.8f, 63.4f, 21.6f, 64.2f, 23.6f, 61f, 22.8f)
            line(Paint.HOB, 1.4f, 62.6f, 21.6f, 65.4f, 21.4f, 66.4f, 23.4f)
            cloud(84f, 47f, 34f)
            for (i in 0 until 46) {
                val x = (i * 37 % 101).toFloat(); val y = (i * 23 % 59).toFloat()
                if (x in 50f..72f && y in 14f..36f) continue
                line(Paint.SNOW, if (i % 3 == 0) 0.8f else 0.5f, x, y, x - 2.6f, y + 1.3f)
            }
        }

        // ---- Free Climb: ever higher.
        fun freeClimb() {
            val sky = Paint.YELLOW.hex()
            sky(sky)
            disc(Paint.CANVAS, 17f, 17f, 8f)
            val x = floatArrayOf(11f, 28f, 46f, 65f, 87f)
            val top = floatArrayOf(43f, 34f, 24f, 13f, -7f)
            val half = floatArrayOf(17f, 20f, 23f, 26f, 30f)
            val rock = listOf(Paint.STONE, Paint.BLUE, Paint.PLUM, Paint.INK, Paint.RED)
            for (i in 0..4) {
                peak(x[i], top[i], half[i], rock[i].hex())
                gouges(x[i], top[i], half[i], 1, sky, if (i == 0) 4 else 5, 5f + i * 1.4f)
            }
            for (i in 0..3) rope(x[i], top[i] + 1f, x[i + 1], maxOf(top[i + 1], 0f) + 1f, 5f, 1.1f, Paint.SNOW.hex())
            for (i in 0..3) disc(Paint.ROPE, x[i], top[i] + 1f, 1.2f)
            climber(Paint.PINE, 56f, 18.6f, 2.2f)
        }

        /** The part of [subject] inside the convex [window] (Sutherland-Hodgman); [window] goes round as [ellipse] does. */
        fun clip(subject: FloatArray, window: FloatArray): FloatArray {
            var out: List<Pair<Float, Float>> = List(subject.size / 2) { subject[it * 2] to subject[it * 2 + 1] }
            val n = window.size / 2
            for (e in 0 until n) {
                val ax = window[e * 2]; val ay = window[e * 2 + 1]
                val bx = window[(e + 1) % n * 2]; val by = window[(e + 1) % n * 2 + 1]
                fun side(p: Pair<Float, Float>) = (bx - ax) * (p.second - ay) - (by - ay) * (p.first - ax)
                val from = out
                out = buildList {
                    for (i in from.indices) {
                        val p = from[i]; val q = from[(i + 1) % from.size]
                        val sp = side(p); val sq = side(q)
                        if (sp >= 0f) add(p)
                        if (sp >= 0f != sq >= 0f) { val t = sp / (sp - sq); add((p.first + (q.first - p.first) * t) to (p.second + (q.second - p.second) * t)) }
                    }
                }
            }
            return FloatArray(out.size * 2) { if (it % 2 == 0) out[it / 2].first else out[it / 2].second }
        }
    }
}
