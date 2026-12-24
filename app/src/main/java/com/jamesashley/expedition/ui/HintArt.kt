package com.jamesashley.expedition.ui

import com.jamesashley.expedition.view.Paint
import kotlin.math.hypot

/** The ideas a wordless hint card can show. */
enum class Hint { Droop, Zip, Palm, Gust, Lantern, Ice, Haul }

/*
 * The hint cards' frames as data, in the wood-cuts' manner: a field 100 wide and 75 high. Three frames an idea, told
 * by hands ([gaze] false) or by an eye, a sight line and a pinch made anywhere ([gaze] true). No Compose here.
 */
object HintArt {
    const val W = 100f
    const val H = 75f
    const val FRAMES = 3

    fun frames(idea: Hint, gaze: Boolean): List<List<Cut>> = List(FRAMES) { f ->
        val sheet = Art.Sheet()
        Scene(sheet, gaze, f).run {
            when (idea) {
                Hint.Droop -> droop()
                Hint.Zip -> zip()
                Hint.Palm -> palm()
                Hint.Gust -> gust()
                Hint.Lantern -> lantern()
                Hint.Ice -> ice()
                Hint.Haul -> haul()
            }
            pips(night = idea == Hint.Lantern)
        }
        sheet.cuts
    }

    private fun Paint.hex() = 0xFF000000.toInt() or srgb

    private class Scene(val s: Art.Sheet, val gaze: Boolean, val f: Int) {
        val ink = Paint.INK.hex()
        val skin = Paint.CANVAS.hex()
        fun sky(argb: Int) = s.poly(argb, 0f, 0f, W, 0f, W, H, 0f, H)

        /** Which frame this is: three marks, this one filled. */
        fun pips(night: Boolean) {
            for (i in 0 until FRAMES) {
                val x = 50f + (i - 1) * 7f
                s.disc(if (night) Paint.CANVAS.hex() else ink, x, 4.6f, 2.1f)
                if (i != f) s.disc(if (night) ink else Paint.CANVAS.hex(), x, 4.6f, 1.3f)
            }
        }

        /** A ledge of rock with its snow lip, the top at [y]. */
        fun ledge(x: Float, y: Float, w: Float, top: Paint = Paint.SNOW, rock: Int = Paint.STONE.hex()) {
            s.poly(rock, x, y, x + w, y, x + w * .82f, y + 7f, x + w * .55f, y + 12f, x + w * .24f, y + 7.5f)
            s.poly(top.hex(), x - 1f, y - 1f, x + w + 1f, y - 1f, x + w + .4f, y + 1.8f, x + w * .7f, y + 2.6f, x + w * .45f, y + 1.6f, x + w * .2f, y + 2.8f, x - .6f, y + 1.6f)
        }

        /** The sign for "here": a yellow ring with an ink edge. */
        fun ring(x: Float, y: Float) {
            val p = s.ellipse(x, y, 3.6f, 3.6f)
            val closed = p + floatArrayOf(p[0], p[1])
            s.line(ink, 2.6f, *closed)
            s.line(Paint.YELLOW, 1.3f, *closed)
        }

        fun rope(ax: Float, ay: Float, bx: Float, by: Float, sag: Float) {
            s.rope(ax, ay, bx, by, sag, 2.6f, ink)
            s.rope(ax, ay, bx, by, sag, 1.5f)
        }

        /** Feet on [y]. */
        fun climber(coat: Paint, x: Float, y: Float) = s.climber(coat, x, y - 2.9f * 2.6f, 2.6f)

        /** An arrow from a to b. */
        fun arrow(ax: Float, ay: Float, bx: Float, by: Float, argb: Int = ink) {
            val l = hypot(bx - ax, by - ay); val ux = (bx - ax) / l; val uy = (by - ay) / l
            s.line(argb, 1.6f, ax, ay, bx - ux * 3f, by - uy * 3f)
            s.poly(argb, bx, by, bx - ux * 5f - uy * 3f, by - uy * 5f + ux * 3f, bx - ux * 5f + uy * 3f, by - uy * 5f - ux * 3f)
        }

        /** Capsules drawn as one outlined shape: all the ink first, then all the fill. */
        private fun solid(fill: Int, vararg parts: Pair<Float, FloatArray>) {
            for ((w, p) in parts) s.line(ink, w + 1.8f, *p)
            for ((w, p) in parts) s.line(fill, w, *p)
        }

        /** A hand whose thumb and forefinger meet at [x], [y], or, [closed] false, have just let go of it. */
        fun pinch(x: Float, y: Float, closed: Boolean = true) {
            val finger = if (closed) floatArrayOf(x + 14f, y + 9f, x + 8f, y + 1f, x + 1.6f, y - .8f)
            else floatArrayOf(x + 14f, y + 9f, x + 7f, y - 3f, x - .5f, y - 6f)
            val thumb = if (closed) floatArrayOf(x + 14f, y + 17f, x + 6.5f, y + 9f, x + 1f, y + 2.4f)
            else floatArrayOf(x + 14f, y + 17f, x + 4f, y + 13f, x - 3f, y + 9f)
            solid(skin,
                4.2f to floatArrayOf(x + 20f, y + 10f, x + 17f, y + 4.5f),
                4.4f to floatArrayOf(x + 17f, y + 9f, x + 12.5f, y + 4f),
                11f to floatArrayOf(x + 15f, y + 13f, x + 19f, y + 18f),
                4.6f to finger, 4.8f to thumb)
            s.line(ink, 11.6f, x + 21f, y + 20f, x + 25f, y + 25f)
            s.line(Paint.RED, 9.8f, x + 21f, y + 20f, x + 25f, y + 25f)
        }

        /** A flat open palm with its middle at [x], [y], fingers to the left: a hand's, or the carved one on its pole. */
        fun flat(x: Float, y: Float, carved: Boolean = false) {
            val fill = if (carved) Paint.WOOD.hex() else skin
            if (carved) solid(fill, 3.4f to floatArrayOf(x + 6f, y + 6f, x + 6f, H + 6f))
            solid(fill,
                6.4f to floatArrayOf(x - 14f, y + 1f, x + 4f, y + 2f),
                8f to floatArrayOf(x - 2f, y + 3f, x + 9f, y + 2f),
                5f to floatArrayOf(x + 9f, y + 3f, x + 14f, y - 6f),
                *(if (carved) emptyArray() else arrayOf(10f to floatArrayOf(x + 6f, y + 6f, x + 10f, H + 6f))))
            s.line(if (carved) Paint.SNOW.hex() else ink, .8f, x - 13f, y + 1f, x + 2f, y + 2f)
            if (!carved) s.line(Paint.RED, 10f, x + 8.4f, y + 16f, x + 9f, y + 20f)
        }

        /** An eye at [x], [y] that looks at [tx], [ty]: a dotted sight line and a small mark where it lands. */
        fun eye(x: Float, y: Float, tx: Float, ty: Float) {
            val l = hypot(tx - x, ty - y); val ux = (tx - x) / l; val uy = (ty - y) / l
            var d = 12f
            while (d < l - 5f) { s.disc(ink, x + ux * d, y + uy * d, 1.3f); s.disc(Paint.SNOW, x + ux * d, y + uy * d, .8f); d += 5f }
            s.smooth(ink, x - 10f, y, x, y - 7.2f, x + 10f, y, x, y + 7.2f)
            s.smooth(Paint.SNOW.hex(), x - 8.4f, y, x, y - 5.8f, x + 8.4f, y, x, y + 5.8f)
            s.disc(Paint.BLUE, x + ux * 2.4f, y + uy * 1.6f, 3.8f)
            s.disc(ink, x + ux * 3f, y + uy * 2f, 1.9f)
        }

        // ---- Droop: a short rope to the stepping stone, then on from there.
        fun droop() {
            sky(Paint.BLUE.hex())
            ledge(4f, 54f, 24f); ledge(38f, 40f, 24f); ledge(72f, 24f, 24f)
            climber(Paint.RED, 9f, 53f)
            val a = 20f to 52f; val b = 50f to 38f; val c = 83f to 22f
            if (!gaze) when (f) {
                0 -> { ring(a.first, a.second); pinch(a.first, a.second) }
                1 -> { rope(a.first, a.second, b.first, b.second, 6f); ring(b.first, b.second); arrow(24f, 36f, 40f, 27f, Paint.SNOW.hex()); pinch(b.first, b.second) }
                else -> { rope(a.first, a.second, b.first, b.second, 6f); rope(b.first, b.second, c.first, c.second, 6f); ring(c.first, c.second); climber(Paint.YELLOW, 35f, 50f); pinch(c.first, c.second) }
            } else gazeRope(a, b, eyeX = 16f, eyeY = 17f, handX = 68f, handY = 53f)
        }

        /** Look, pinch; look; open. */
        private fun gazeRope(a: Pair<Float, Float>, b: Pair<Float, Float>, eyeX: Float, eyeY: Float, handX: Float, handY: Float) {
            val at = if (f == 0) a else b
            if (f > 0) rope(a.first, a.second, b.first, b.second, 6f)
            ring(at.first, at.second)
            eye(eyeX, eyeY, at.first, at.second)
            pinch(handX, handY, closed = f < 2)
        }

        // ---- Zip: from high to low, and down they ride.
        fun zip() {
            sky(Paint.CANVAS.hex())
            ledge(4f, 26f, 24f); ledge(70f, 54f, 26f)
            climber(Paint.RED, 8f, 25f)
            val a = 20f to 24f; val b = 80f to 52f
            if (f == 2) {
                rope(a.first, a.second, b.first, b.second, 0f)
                ring(b.first, b.second)
                s.line(ink, 1f, 50f, 38f, 50f, 42f)
                climber(Paint.YELLOW, 50f, 56f)
                for (i in 0..2) s.line(ink, 1.2f, 30f + i * 2f, 37f + i * 5f, 40f + i * 2f, 41.6f + i * 5f)
                if (gaze) { eye(84f, 17f, b.first, b.second); pinch(12f, 52f, closed = false) }
            } else if (gaze) gazeRope(a, b, eyeX = 84f, eyeY = 17f, handX = 12f, handY = 52f)
            else if (f == 0) { ring(a.first, a.second); pinch(a.first, a.second) }
            else { rope(a.first, a.second, b.first, b.second, 2f); ring(b.first, b.second); arrow(48f, 24f, 70f, 34f); pinch(b.first, b.second) }
        }

        // ---- Palm: an open hand is a ledge; carry them over.
        fun palm() {
            sky(Paint.BLUE.hex())
            ledge(-2f, 40f, 26f); ledge(76f, 32f, 26f)
            val x = if (f == 2) 61f else 39f
            val y = if (f == 2) 35f else 43f
            flat(x, y, carved = gaze)
            if (f == 0) { climber(Paint.YELLOW, 14f, 39f); ring(x - 6f, y - 4f) } else climber(Paint.YELLOW, x - 5f, y - 2f)
            if (f == 2) arrow(34f, 22f, 60f, 16f, Paint.SNOW.hex())
            if (gaze) { eye(17f, 17f, if (f == 2) x + 2f else x - 8f, y - 2f); pinch(70f, 53f, closed = f != 1) }
        }

        // ---- Gust: hold the rope still; lift back whoever slips.
        fun gust() {
            sky(0xFFE2AE7E.toInt())
            fun streak(x: Float, y: Float, l: Float) = s.poly(Paint.SNOW, x, y, x + l * .8f, y - 1.2f, x + l, y, x + l * .8f, y + 1.2f)
            streak(4f, 14f, 34f); streak(52f, 18f, 26f); streak(16f, 62f, 28f)
            ledge(-6f, 30f, 18f); ledge(88f, 34f, 18f)
            rope(8f, 29f, 92f, 33f, 9f)
            fun hand(x: Float, y: Float) = if (gaze) { eye(17f, 52f, x, y); pinch(66f, 52f) } else pinch(x, y)
            when (f) {
                0 -> { climber(Paint.YELLOW, 38f, 39f); arrow(60f, 52f, 82f, 52f); streak(20f, 46f, 14f) }
                1 -> { climber(Paint.YELLOW, 38f, 39f); hand(58f, 40f) }
                else -> {
                    s.line(ink, 1f, 46f, 40f, 46f, 45f)
                    s.climber(Paint.YELLOW, 46f, 46f, 2.6f)
                    arrow(34f, 56f, 34f, 40f)
                    hand(48f, 43f)
                }
            }
        }

        // ---- Lantern: the light goes where the eyes go, and they walk in it.
        fun lantern() {
            sky(Paint.INK.hex())
            val at = floatArrayOf(18f, 46f, 50f, 36f, 80f, 28f)
            val x = at[f * 2]; val y = at[f * 2 + 1]
            s.disc(Paint.YELLOW, x, y - 4f, 17f)
            s.disc(0xFFFCE7AE.toInt(), x, y - 4f, 15.4f)
            val dim = 0xFF3D4D59.toInt()
            for (i in 0..2) ledge(at[i * 2] - 12f, at[i * 2 + 1] + 2f, 24f, if (i == f) Paint.SNOW else Paint.STONE, if (i == f) Paint.STONE.hex() else dim)
            if (f > 0) rope(x - 27f, y + 10f - (f - 1) * 1f, x - 5f, y + 1f, 3f)
            climber(Paint.RED, x + 2f, y + 1f)
            eye(if (f == 2) 22f else 80f, 64f, x + if (f == 2) -8f else 8f, y + 6f)
        }

        // ---- Ice: take the rope from behind them and use it ahead.
        fun ice() {
            sky(Paint.CANVAS.hex())
            disc3()
            ledge(2f, 56f, 22f, Paint.ICE); ledge(38f, 42f, 24f, Paint.ICE); ledge(74f, 28f, 22f, Paint.ICE)
            s.line(ink, 1f, 6f, 55f, 10f, 59f, 9f, 62f, 14f, 66f)
            s.line(ink, 1f, 17f, 55f, 15f, 58f, 18f, 61f)
            climber(Paint.YELLOW, 49f, 41f)
            val behindA = 17f to 54f; val behindB = 43f to 40f
            val ahead = 57f to 40f; val top = 82f to 26f
            when (f) {
                0 -> {
                    rope(behindA.first, behindA.second, behindB.first, behindB.second, 5f)
                    ring(30f, 52f)
                    if (gaze) { eye(17f, 18f, 30f, 52f); pinch(68f, 54f) } else pinch(30f, 52f)
                }
                1 -> {
                    rope(behindA.first + 4f, 66f, 34f, 34f, -4f)
                    arrow(38f, 20f, 62f, 14f)
                    if (gaze) { eye(17f, 18f, 34f, 34f); pinch(68f, 54f) } else pinch(34f, 34f)
                }
                else -> {
                    rope(ahead.first, ahead.second, top.first, top.second, 5f)
                    ring(top.first, top.second)
                    if (gaze) { eye(17f, 18f, top.first, top.second); pinch(68f, 54f, closed = false) } else pinch(top.first, top.second)
                }
            }
        }
        private fun disc3() { for (i in 0..2) s.disc(Paint.ICE, 6f + i * 3.4f, 69f + (i % 2) * 2f, 1.4f) }

        // ---- Haul: pull the handle down, hand over hand, and the basket comes up.
        fun haul() {
            sky(0xFFF4AECD.toInt())
            s.poly(Paint.WOOD, 30f, 9f, 100f, 9f, 100f, 14f, 30f, 13f)
            val up = f * 9f
            val basket = 58f - up
            val handle = 28f + if (f == 1) 16f else if (f == 2) 8f else 0f
            rope(38f, 17f, 38f, basket - 6f, 0f)
            rope(54f, 17f, 54f, handle, 0f)
            s.disc(ink, 46f, 17f, 9.6f); s.disc(Paint.BRASS, 46f, 17f, 8.4f); s.disc(ink, 46f, 17f, 2.2f)
            s.line(Paint.SNOW, 1.2f, 46f, 17f, 46f + if (f == 1) 5f else 3f, 17f + if (f == 1) 3f else -5f)
            s.line(ink, 1f, 30f, basket, 38f, basket - 7f, 46f, basket)
            s.poly(ink, 27f, basket - 1f, 49f, basket - 1f, 46f, basket + 13f, 30f, basket + 13f)
            s.poly(Paint.WOOD, 28.6f, basket + .4f, 47.4f, basket + .4f, 45f, basket + 11.6f, 31f, basket + 11.6f)
            s.line(ink, 1.2f, 29.6f, basket + 5.6f, 46.4f, basket + 5.6f)
            s.line(ink, 5f, 49.6f, handle, 58.4f, handle)
            s.line(Paint.WOOD, 3.2f, 49.6f, handle, 58.4f, handle)
            arrow(14f, basket + 12f, 14f, basket - 3f)
            if (gaze) {
                eye(84f, 25f, 56f, handle)
                val y = if (f == 0) 40f else 53f
                pinch(68f, y)
                if (f == 0) arrow(62f, 44f, 62f, 66f)
            } else {
                pinch(54f, handle)
                if (f == 0) arrow(84f, 24f, 84f, 48f)
                if (f == 2) arrow(86f, 30f, 86f, 52f)
            }
        }
    }
}
