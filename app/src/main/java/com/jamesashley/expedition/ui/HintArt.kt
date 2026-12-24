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

        /**
         * A hand whose thumb and forefinger meet at [x], [y], or, [closed] false, have just let go of it. It comes from
         * the lower right, or from the lower left when [mirrored].
         */
        fun pinch(x: Float, y: Float, closed: Boolean = true, mirrored: Boolean = false) {
            val side = if (mirrored) -1f else 1f
            fun p(vararg d: Float) = FloatArray(d.size) { if (it % 2 == 0) x + side * d[it] else y + d[it] }
            // Closed, the two arch apart and meet at their tips: the hole between them is what says "pinch".
            val finger = if (closed) p(15f, 9f, 9f, -2.6f, 1.2f, -1f) else p(15f, 9f, 7f, -4f, -.5f, -6f)
            val thumb = if (closed) p(15f, 17f, 4f, 11.6f, .8f, 1.8f) else p(15f, 17f, 4f, 13f, -3f, 9f)
            solid(skin,
                4.2f to p(21f, 10f, 18f, 4.5f),
                4.4f to p(18f, 8.5f, 14f, 3f),
                10f to p(16f, 13f, 19f, 18f),
                9f to p(19f, 18f, 34f, 33f),
                4.2f to finger, 4.4f to thumb)
            s.poly(ink, *p(17.4f, 24.4f, 25.4f, 16.4f, 29.6f, 20.6f, 21.6f, 28.6f))
            s.poly(Paint.RED, *p(18.6f, 24.4f, 25.4f, 17.6f, 28.4f, 20.6f, 21.6f, 27.4f))
        }

        /**
         * A flat open hand, palm up with its top at [x], [y], thumb raised at the right: the wood-cut hand of
         * "A Helping Hand", small; or the carved one on its pole.
         */
        fun flat(x: Float, y: Float, carved: Boolean = false) {
            val k = 0.62f
            fun p(vararg d: Float) = FloatArray(d.size) { if (it % 2 == 0) x + (d[it] - 48f) * k else y + (d[it] - 32f) * k }
            val fill = if (carved) Paint.WOOD.hex() else skin
            if (carved) solid(fill, 3.4f to floatArrayOf(x + 5f, y + 6f, x + 5f, H + 6f))
            val outer = if (carved) p(23f, 33.2f, 27f, 30.6f, 40f, 31.4f, 58f, 31.2f, 66f, 29f, 68.6f, 21.4f, 73f, 19.6f, 76.2f, 23f,
                76f, 32f, 72f, 40f, 62f, 45f, 48f, 45f, 38f, 43f, 29f, 39.6f, 23.4f, 37f)
            else p(23f, 33.2f, 27f, 30.6f, 40f, 31.4f, 58f, 31.2f, 66f, 29f, 68.6f, 21.4f, 73f, 19.6f, 76.2f, 23f,
                76f, 32f, 74f, 40f, 67f, 46f, 66f, 54f, 70f, 106f, 47f, 106f, 45.6f, 52f, 40f, 43.6f, 29f, 39.6f, 23.4f, 37f)
            s.smooth(ink, *outer)
            val inner = if (carved) p(24.8f, 33.8f, 28f, 32.2f, 40f, 33f, 58.4f, 32.8f, 67.4f, 30.4f, 70f, 22.6f, 72.8f, 21.4f, 74.4f, 23.8f,
                74.2f, 32f, 70.6f, 38.8f, 61.6f, 43.4f, 48f, 43.4f, 38.4f, 41.4f, 29.6f, 38f, 25f, 36f)
            else p(24.8f, 33.8f, 28f, 32.2f, 40f, 33f, 58.4f, 32.8f, 67.4f, 30.4f, 70f, 22.6f, 72.8f, 21.4f, 74.4f, 23.8f,
                74.2f, 32f, 72.4f, 39.2f, 65.4f, 45.2f, 64f, 54f, 68f, 104f, 48.8f, 104f, 47.4f, 51.6f, 41.4f, 42f, 29.6f, 38f, 25f, 36f)
            s.smooth(fill, *inner)
            val line = if (carved) Paint.SNOW.hex() else ink
            s.line(line, .8f, *p(27f, 35.6f, 37f, 36.4f, 50f, 36.2f))
            s.line(line, .8f, *p(30f, 39f, 39f, 39.8f, 48f, 40f))
            s.line(line, .8f, *p(68f, 30f, 63f, 36.6f, 56f, 39.6f))
            if (!carved) s.poly(Paint.RED, *p(46f, 54f, 66f, 54f, 67f, 62f, 46.4f, 62f))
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
            } else gazeRope(a, b, eyeX = 16f, eyeY = 17f, handX = 68f, handY = 49f)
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
                s.line(ink, 1f, 50f, 38f, 50f, 47f)
                climber(Paint.YELLOW, 50f, 56f)
                for (i in 0..2) s.line(ink, 1.2f, 30f + i * 2f, 37f + i * 5f, 40f + i * 2f, 41.6f + i * 5f)
                if (gaze) { eye(84f, 17f, b.first, b.second); pinch(12f, 48f, closed = false) }
            } else if (gaze) gazeRope(a, b, eyeX = 84f, eyeY = 17f, handX = 12f, handY = 48f)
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
            if (gaze) { eye(17f, 17f, if (f == 2) x + 2f else x - 8f, y - 2f); pinch(70f, 49f, closed = f != 1) }
        }

        // ---- Gust: the wind swings the rope; a pinch holds it still. One cause, one effect; getting somebody back is not told here.
        fun gust() {
            sky(0xFFE2AE7E.toInt())
            fun streak(x: Float, y: Float, l: Float) = s.poly(Paint.SNOW, x, y, x + l * .8f, y - 2f, x + l, y, x + l * .8f, y + 2f)
            val drift = f * 9f
            streak(2f + drift, 15f, 40f); streak(40f + drift, 24f, 34f); streak(6f + drift, 60f, 36f); streak(48f + drift, 68f, 32f)
            arrow(8f, 33f, 34f, 33f)
            ledge(-6f, 36f, 18f); ledge(88f, 38f, 18f)
            if (f == 0) {
                // Swinging: where it was a moment ago, and where it is now, with whoever is on it thrown off their feet.
                rope(8f, 35f, 92f, 37f, 4f)
                rope(8f, 35f, 92f, 37f, 22f)
                s.line(ink, 1f, 52f, 51f, 56f, 55f)
                climber(Paint.YELLOW, 58f, 64f)
            } else {
                rope(8f, 35f, 92f, 37f, 9f)
                climber(Paint.YELLOW, if (f == 1) 42f else 56f, 44f)
                if (gaze) { eye(17f, 62f, 70f, 43f); pinch(66f, 56f) } else pinch(70f, 43f)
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

        // ---- Ice: it cracks under them and falls, so the next rope has to be there.
        fun ice() {
            sky(Paint.CANVAS.hex())
            fun crack(vararg at: Float) = s.line(ink, 1.8f, *at)
            ledge(64f, 34f, 30f)
            val a = 26f to 46f; val b = 70f to 32f
            if (f < 2) {
                ledge(8f, 48f, 34f, Paint.ICE)
                climber(Paint.YELLOW, 18f, 47f)
                if (f == 0) { crack(30f, 47f, 33f, 52f, 29f, 57f) }
                else {
                    crack(30f, 47f, 33f, 52f, 27f, 56f, 30f, 62f); crack(12f, 49f, 17f, 54f, 14f, 59f); crack(40f, 49f, 36f, 53f)
                    rope(a.first, a.second, b.first, b.second, 5f)
                    ring(b.first, b.second)
                    if (gaze) { eye(22f, 17f, b.first, b.second); pinch(66f, 54f) } else pinch(b.first, b.second)
                }
            } else {
                // Gone, in pieces; whoever was on it is across.
                val ice = Paint.ICE.hex(); val rock = Paint.STONE.hex()
                s.poly(rock, 6f, 60f, 18f, 63f, 14f, 71f); s.poly(ice, 5f, 57f, 19f, 60f, 18f, 63f, 6f, 60f)
                s.poly(rock, 27f, 64f, 40f, 60f, 36f, 70f); s.poly(ice, 26f, 61f, 40f, 57f, 40f, 60f, 27f, 64f)
                for (x in floatArrayOf(14f, 24f, 34f)) crack(x, 42f, x, 50f)
                climber(Paint.YELLOW, 74f, 33f)
                if (gaze) { eye(22f, 17f, 74f, 27f); pinch(66f, 54f, closed = false) }
            }
        }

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
