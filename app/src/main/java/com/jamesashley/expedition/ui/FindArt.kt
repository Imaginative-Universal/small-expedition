package com.jamesashley.expedition.ui

import com.jamesashley.expedition.view.Paint
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * What Hob left, one object an expedition, large, for a won result card while its photograph is not there. As Art's pictures:
 * a field 100 x 60, flat shapes, no Compose.
 */
object FindArt {
    /** The find of expedition [id], 1..8, in the order of the diary; 9 and 10 the two ends of the story Two Left, 11 and 12 of The Strap, 13 and 14 of The Page, 15 and 16 of In Front, 17 and 18 of The Knot ([storyStamp]). */
    fun picture(id: Int): List<Cut> = Art.Sheet().also {
        when (id) {
            1 -> it.mitten(1f, Paint.CANVAS)
            2 -> it.campfire(warm = false)
            3 -> it.mitten(-1f, Paint.ROSE)
            4 -> it.cutRope()
            5 -> it.lantern()
            6 -> it.skiTip()
            7 -> it.campfire(warm = true)
            9 -> it.mitten(1f, Paint.PINE, Paint.YELLOW)
            10 -> { it.ground(Paint.ICE); it.mitten(1f, null, Paint.PINE, 27f, 0.8f); it.mitten(1f, null, Paint.PINE, 71f, 0.8f) }
            11 -> it.strap()
            12 -> it.bedroll()
            13 -> it.page(full = true)
            14 -> it.page(full = false)
            15 -> it.rim()
            16 -> it.light()
            17 -> it.knot()
            18 -> it.eyes()
            else -> it.hob()
        }
    }.cuts

    /** Hob's mug alone, on nothing: beside the note he left, on the title. */
    fun tea(): List<Cut> = Art.Sheet().also { it.mug(46f, 30f, 44f, Paint.HOB) }.cuts

    private fun argb(p: Paint) = 0xFF000000.toInt() or p.srgb

    private fun Art.Sheet.ground(sky: Paint) {
        sky(argb(sky))
        smooth(argb(Paint.SNOW), -8f, 49f, 24f, 46.5f, 52f, 49f, 80f, 45.5f, 108f, 48f, 108f, 66f, -8f, 66f)
    }

    /** A mitten lying in the snow, Hob's turquoise one unless told; [way] -1 the other hand. [sky] null: the ground is there already. [at]: its middle, [k] its size. */
    private fun Art.Sheet.mitten(way: Float, sky: Paint?, wool: Paint = Paint.HOB, at: Float = 50f, k: Float = 1f) {
        if (sky != null) ground(sky)
        fun x(v: Float) = at + way * k * (v - 50f)
        fun y(v: Float) = 56f + k * (v - 56f)
        fun shape(argb: Int, vararg p: Float) = smooth(argb, *FloatArray(p.size) { if (it % 2 == 0) x(p[it]) else y(p[it]) })
        shape(argb(Paint.INK), 36f, 40f, 35f, 22f, 40f, 9f, 52f, 6.5f, 63f, 10f, 66.5f, 22f, 67f, 30f, 73f, 24f, 80f, 23f, 82f, 29f, 76f, 38f, 67f, 46f, 65f, 54f, 36f, 54f)
        shape(argb(wool), 38.5f, 39f, 37.5f, 23f, 42f, 11.5f, 52f, 9f, 61f, 12f, 64f, 22.5f, 64.5f, 35f, 74f, 26.5f, 78.5f, 25.5f, 79.5f, 29f, 74.5f, 36.5f, 64.5f, 45f, 62.5f, 52f, 38.5f, 52f)
        // The knitted cuff.
        poly(Paint.INK, x(34f), y(42.5f), x(67f), y(42.5f), x(67f), y(56f), x(34f), y(56f))
        poly(Paint.SNOW, x(36f), y(44.5f), x(65f), y(44.5f), x(65f), y(54f), x(36f), y(54f))
        for (i in 0..5) line(wool, 1.4f * k, x(39.5f + i * 4.4f), y(45.5f), x(39.5f + i * 4.4f), y(53f))
        for (i in 0..2) line(Paint.SNOW, 1.1f * k, x(43f + i * 6f), y(22f), x(46f + i * 6f), y(26f), x(49f + i * 6f), y(22f))
    }

    /** The strap, sewn on again, slantwise across his blue coat; the needle still hangs from the last stitch. */
    private fun Art.Sheet.strap() {
        sky(argb(Paint.BLUE))
        for (y in floatArrayOf(16f, 40f)) { disc(Paint.INK, 20f, y, 4.4f); disc(Paint.BRASS, 20f, y, 3f) }
        line(Paint.INK, 25f, -8f, 62f, 108f, 2f); line(Paint.CANVAS, 21.4f, -8f, 62f, 108f, 2f)
        // Where it broke: a jagged line, and seven stitches over it that are not all the same.
        line(Paint.INK, 1.6f, 45f, 23.5f, 49f, 27.5f, 46.5f, 31.5f, 52f, 34.5f, 50f, 39.5f)
        for ((i, x) in floatArrayOf(39f, 43.2f, 46f, 50.6f, 54f, 58f).withIndex()) { val y = 38f - (x - 39f) * 0.6f - 6f + i * 2.6f; line(Paint.INK, 3.6f, x - 6f, y + 3.4f, x + 6f, y - 3f + (i % 2)); line(Paint.RED, 2.2f, x - 6f, y + 3.4f, x + 6f, y - 3f + (i % 2)) }
        line(Paint.RED, 1.5f, 64f, 31f, 71f, 38f, 74f, 33f, 80f, 41f)
        line(Paint.INK, 4.4f, 78f, 38f, 91f, 55f); line(Paint.SNOW, 2.2f, 78.6f, 38.8f, 90f, 53.7f); line(Paint.INK, 1.1f, 79.4f, 39.8f, 81.4f, 42.4f)
    }

    /** Dot from behind: the bedroll, two boots, and the tip of a hood. */
    private fun Art.Sheet.bedroll() {
        ground(Paint.YELLOW)
        for (side in floatArrayOf(-1f, 1f)) { poly(Paint.INK, 50f + side * 2f, 44f, 50f + side * 12f, 44f, 50f + side * 13.5f, 55f, 50f + side * 1.5f, 55f) }
        smooth(argb(Paint.INK), 34f, 26f, 38f, 12f, 47f, 3f, 60f, 1.5f, 67f, 8f, 59f, 8.5f, 57f, 13f, 65f, 26f)
        smooth(argb(Paint.PLUM), 36.5f, 26f, 40f, 13.5f, 48f, 5.4f, 59f, 3.8f, 63f, 6.4f, 57f, 7f, 54.6f, 13f, 62f, 26f)
        poly(Paint.INK, 16f, 17.6f, 84f, 17.6f, 84f, 47.4f, 16f, 47.4f)
        poly(argb(Paint.INK), *ellipse(16f, 32.5f, 8f, 14.9f)); poly(argb(Paint.INK), *ellipse(84f, 32.5f, 8f, 14.9f))
        poly(argb(Paint.HOB), *ellipse(84f, 32.5f, 6.2f, 13f)); poly(Paint.HOB, 16f, 19.5f, 84f, 19.5f, 84f, 45.5f, 16f, 45.5f)
        // Its end is a coil.
        poly(argb(Paint.SNOW), *ellipse(16f, 32.5f, 6.2f, 13f)); poly(argb(Paint.HOB), *ellipse(16.2f, 32.5f, 4.4f, 9.4f)); poly(argb(Paint.SNOW), *ellipse(16.4f, 32.5f, 2.6f, 5.6f))
        for (x in floatArrayOf(34f, 66f)) { line(Paint.INK, 7f, x, 18f, x + 1.2f, 32f, x, 47f); line(Paint.WOOD, 4.4f, x, 19.2f, x + 1.2f, 32f, x, 45.8f); poly(Paint.INK, x - 4f, 29f, x + 6f, 29f, x + 6f, 36.5f, x - 4f, 36.5f); poly(Paint.BRASS, x - 2.6f, 30.4f, x + 4.6f, 30.4f, x + 4.6f, 35.1f, x - 2.6f, 35.1f) }
    }

    /** A page out of the diary: written [full], and the pencil; or empty but for the ring, and the tin that made it. */
    private fun Art.Sheet.page(full: Boolean) {
        ground(if (full) Paint.RED else Paint.ROSE)
        poly(Paint.INK, 24f, 4f, 65f, 2f, 68f, 54f, 27f, 56f); poly(Paint.SNOW, 26f, 6f, 63.2f, 4.2f, 65.9f, 52f, 28.8f, 53.8f)
        if (full) {
            for (i in 0..6) { val y = 12f + i * 6f; val x = 31f + i * 0.3f; val end = if (i == 6) 43f else 58.5f - 4f * (i % 2) + i * 0.3f; line(Paint.INK, 1.9f, x, y, (x + end) / 2, y - 1.4f, end, y - 1.1f) }
            line(Paint.INK, 8f, 88f, 12f, 71.5f, 40f); poly(Paint.INK, 67.6f, 38.5f, 75.8f, 42.6f, 65.4f, 51.5f); line(Paint.YELLOW, 5.4f, 86.4f, 14.6f, 72.6f, 38.2f); line(Paint.RED, 5.4f, 88f, 12f, 85.6f, 16f); poly(Paint.CANVAS, 69.8f, 39.6f, 74f, 41.8f, 67.7f, 47.4f)
        } else {
            val ring = ellipse(44f, 27f, 12f, 12f); line(Paint.WOOD, 3.4f, *FloatArray(ring.size + 2) { ring[it % ring.size] })
            disc(Paint.WOOD, 58f, 41f, 1.6f); disc(Paint.WOOD, 54.5f, 45f, 1f)
            mug(80f, 40f, 23f); line(Paint.SNOW, 2.2f, 78f, 23f, 74.5f, 18f, 78.5f, 13f, 75f, 7f)
        }
    }

    /** Dot at the edge, from behind, small, with arms out; far hills, and one line of prints that leads there. */
    private fun Art.Sheet.rim() {
        sky(argb(Paint.ICE)); disc(Paint.YELLOW, 79f, 14f, 7f)
        poly(Paint.STONE, -4f, 44f, 12f, 28f, 24f, 37f, 38f, 24f, 56f, 40f, 74f, 27f, 104f, 46f, 104f, 60f, -4f, 60f)
        poly(Paint.INK, -4f, 43.5f, 62f, 43.5f, 68f, 49f, 64f, 64f, -4f, 64f); poly(Paint.SNOW, -4f, 46f, 61f, 46f, 65f, 49.6f, 61.6f, 64f, -4f, 64f)
        for (i in 0..4) disc(Paint.STONE, 6f + i * 9.4f, 54f - (i % 2) * 3.4f, 1.5f)
        line(Paint.INK, 6.4f, 36f, 25f, 54f, 30f, 72f, 25f); line(Paint.PLUM, 3.8f, 37f, 25.2f, 54f, 30f, 71f, 25.2f); disc(Paint.INK, 35.5f, 24.8f, 3.4f); disc(Paint.INK, 72.5f, 24.8f, 3.4f)
        poly(Paint.INK, 48f, 45f, 53f, 45f, 53f, 50f, 47f, 50f); poly(Paint.INK, 55f, 45f, 60f, 45f, 61f, 50f, 55f, 50f)
        poly(Paint.INK, 47f, 26f, 61f, 26f, 63.5f, 46.5f, 44.5f, 46.5f); poly(Paint.PLUM, 48.6f, 27f, 59.4f, 27f, 61.5f, 44f, 46.5f, 44f)
        smooth(argb(Paint.INK), 44f, 27f, 46f, 15f, 53f, 5f, 63f, 3f, 68f, 9f, 61.5f, 9.6f, 60.5f, 15f, 64f, 27f, 54f, 30f); smooth(argb(Paint.PLUM), 46.2f, 26f, 48f, 16f, 54f, 7f, 62.4f, 5.2f, 64.6f, 7.6f, 59.6f, 8.2f, 58.4f, 15f, 61.8f, 26f, 54f, 27.6f)
    }

    /** The lamp, and all it lights. */
    private fun Art.Sheet.light() {
        sky(argb(Paint.PLUM)); poly(Paint.YELLOW, 50f, 30f, 108f, 4f, 108f, 60f); poly(Paint.YELLOW, 50f, 30f, -8f, 4f, -8f, 60f)
        smooth(argb(Paint.SNOW), -8f, 51f, 24f, 48.5f, 52f, 51f, 80f, 47.5f, 108f, 50f, 108f, 66f, -8f, 66f)
        line(Paint.INK, 2.8f, 42f, 12f, 44f, 4f, 56f, 4f, 58f, 12f); poly(Paint.INK, 38f, 11f, 62f, 11f, 65f, 18f, 35f, 18f); poly(Paint.INK, 37f, 18f, 63f, 18f, 63f, 46f, 37f, 46f); poly(Paint.INK, 34f, 45f, 66f, 45f, 66f, 54f, 34f, 54f)
        poly(Paint.CANVAS, 40f, 20f, 60f, 20f, 60f, 44f, 40f, 44f); smooth(argb(Paint.ROPE), 50f, 23f, 55.5f, 33f, 54f, 41f, 46f, 41f, 44.5f, 33f); smooth(argb(Paint.YELLOW), 50f, 30f, 53f, 36f, 52f, 41f, 48f, 41f, 47f, 36f)
        line(Paint.INK, 1.8f, 45f, 19f, 45f, 45f); line(Paint.INK, 1.8f, 55f, 19f, 55f, 45f); line(Paint.BRASS, 2.4f, 38f, 49.5f, 62f, 49.5f)
    }

    /** Evan's knot, large: a rope from side to side, and an eight in the middle of it. */
    private fun Art.Sheet.knot() {
        sky(argb(Paint.PINE))
        fun ring(x: Float): FloatArray { val e = ellipse(x, 30f, 13f, 14f); return FloatArray(e.size + 2) { e[it % e.size] } }
        fun rope(paint: Paint, w: Float) { line(paint, w, -6f, 34f, 20f, 33f, 30f, 37f); line(paint, w, 106f, 26f, 80f, 27f, 70f, 23f) }
        rope(Paint.INK, 13f); rope(Paint.SNOW, 9f)
        for (x in floatArrayOf(36.5f, 63.5f)) { line(Paint.INK, 13f, *ring(x)); line(if (x < 50f) Paint.SNOW else Paint.STONE, 9f, *ring(x)) }
        // Over and under: the one that lies on top runs from below on the left to above on the right.
        line(Paint.INK, 13.6f, 42f, 42f, 50f, 30f, 58f, 18f); line(Paint.SNOW, 9f, 40.5f, 43.4f, 50f, 30f, 59.5f, 16.6f)
        for (x in floatArrayOf(3f, 13f)) line(Paint.STONE, 2.4f, x, 29.6f, x + 4f, 37.6f); for (x in floatArrayOf(85f, 95f)) line(Paint.STONE, 2.4f, x, 22.4f, x + 4f, 30.4f)
        for (i in -1..1) line(Paint.STONE, 2.2f, 47.2f - i * 5.2f, 27.6f + i * 7.8f, 52.8f - i * 5.2f, 32.4f + i * 7.8f)
    }

    /** Evan from the front, very near: the goggles up on his hood, and two eyes that see how far down it goes. */
    private fun Art.Sheet.eyes() {
        sky(argb(Paint.ICE)); poly(argb(Paint.INK), *ellipse(50f, 44f, 42f, 43f)); poly(argb(Paint.PINE), *ellipse(50f, 44f, 39.6f, 40.6f))
        poly(argb(Paint.SNOW), *ellipse(50f, 50f, 31f, 26f)); poly(argb(Paint.CANVAS), *ellipse(50f, 51f, 27f, 22.5f))
        for (s in floatArrayOf(-1f, 1f)) { val x = 50f + s * 11f; poly(argb(Paint.INK), *ellipse(x, 44f, 8.6f, 9.6f)); poly(argb(Paint.SNOW), *ellipse(x, 44f, 6.8f, 7.8f)); poly(argb(Paint.INK), *ellipse(x, 47.6f, 3.6f, 4f)); disc(Paint.SNOW, x + 1.2f, 46f, 1.1f); disc(Paint.ROSE, 50f + s * 21f, 55f, 2.8f) }
        // Pushed up as far as they go, a mountain in each glass.
        line(Paint.INK, 6f, 12f, 24f, 30f, 15f, 50f, 13f, 70f, 15f, 88f, 24f)
        for (s in floatArrayOf(-1f, 1f)) { val x = 50f + s * 13f; poly(argb(Paint.INK), *ellipse(x, 14f, 12.4f, 10f)); poly(argb(Paint.ICE), *ellipse(x, 14f, 9.4f, 7.2f)); poly(Paint.SNOW, x - 6f, 18.6f, x, 9.6f, x + 6f, 18.6f) }
        poly(argb(Paint.INK), *ellipse(50f, 57.4f, 3f, 2.4f))
    }

    /** The ring of stones; [warm] with embers, a flame and the kettle's steam, else ash and a mug gone cold. */
    private fun Art.Sheet.campfire(warm: Boolean) {
        ground(if (warm) Paint.YELLOW else Paint.STONE)
        fun stone(x: Float, y: Float, r: Float) { disc(Paint.INK, x, y, r + 1.2f); disc(Paint.FELT, x, y, r) }
        for ((i, x) in floatArrayOf(29f, 40f, 52f, 64f).withIndex()) stone(x, 41f - (i % 2), 5f)
        if (warm) {
            smooth(argb(Paint.RED), 35f, 45f, 37f, 32f, 42f, 36f, 46f, 14f, 53f, 28f, 57f, 22f, 61f, 36f, 58f, 46f, 46f, 49f)
            smooth(argb(Paint.ROPE), 40f, 45f, 42f, 36f, 46f, 39f, 49f, 27f, 54f, 37f, 56f, 45f, 47f, 48f)
        } else smooth(argb(Paint.INK), 33f, 46f, 40f, 40f, 49f, 37.5f, 57f, 41f, 62f, 47f, 47f, 49f)
        for ((a, b) in listOf(floatArrayOf(27f, 50f, 61f, 39f) to Paint.WOOD, floatArrayOf(67f, 50f, 33f, 39f) to Paint.WOOD)) {
            line(Paint.INK, 7.4f, a[0], a[1], a[2], a[3]); line(b, 5f, a[0], a[1], a[2], a[3])
        }
        // Burnt ends.
        line(Paint.INK, 5f, 61f, 39f, 54f, 41.3f); line(Paint.INK, 5f, 33f, 39f, 40f, 41.3f)
        for ((i, x) in floatArrayOf(24f, 36f, 49f, 61f, 70f).withIndex()) stone(x, 52f + (i % 2) * 1.5f, 5.6f)
        if (warm) {
            // Hob's kettle, still on the boil, large in front: turquoise, with a brass lid.
            line(Paint.INK, 3.4f, 71f, 29f, 74f, 12f, 90f, 12f, 93f, 29f)
            line(Paint.INK, 5.4f, 70f, 40f, 59f, 27f); line(Paint.HOB, 3f, 70f, 40f, 59f, 27f)
            poly(Paint.INK, 70f, 25f, 94f, 25f, 99f, 52f, 65f, 52f); poly(Paint.HOB, 71.8f, 27f, 92.2f, 27f, 96.6f, 50f, 67.4f, 50f)
            smooth(argb(Paint.INK), 71f, 27f, 74f, 20f, 82f, 17.5f, 90f, 20f, 93f, 27f, 82f, 28.6f)
            smooth(argb(Paint.BRASS), 73.2f, 25.8f, 75.6f, 21.4f, 82f, 19.4f, 88.4f, 21.4f, 90.8f, 25.8f, 82f, 26.8f)
            disc(Paint.INK, 82f, 17f, 3f); disc(Paint.BRASS, 82f, 17f, 1.8f)
            line(Paint.SNOW, 2.2f, 58f, 23f, 54f, 18f, 58f, 13f, 54f, 7f)
        } else {
            // His mug, large in front: the tea never finished, with ice on it.
            mug(77f, 38f, 24f, Paint.HOB)
            poly(argb(Paint.ICE), *ellipse(74f, 26.4f, 4f, 1.6f))
        }
    }

    /** A coil and the end that was cut: its three strands apart. */
    private fun Art.Sheet.cutRope() {
        ground(Paint.STONE)
        for (i in 0..3) {
            val coil = ellipse(33f + i * 1.6f, 39f - i * 3.2f, 21f - i * 1.4f, 10f - i * 0.6f)
            val round = FloatArray(coil.size + 2) { coil[it % coil.size] }
            line(Paint.INK, 5.6f, *round); line(Paint.HOB, 3.6f, *round)
        }
        val tail = floatArrayOf(51f, 34f, 60f, 24f, 68f, 22f, 74f, 27f)
        line(Paint.INK, 6.4f, *tail); line(Paint.HOB, 4.2f, *tail)
        for ((x, y) in listOf(88f to 24f, 89f to 33f, 83f to 41f)) { line(Paint.INK, 3f, 74f, 27f, x, y); line(Paint.SNOW, 1.6f, 74f, 27f, x, y) }
        line(Paint.INK, 2.4f, 71.5f, 24f, 71f, 31f)
    }

    /** His lantern, lit, in the dark. */
    private fun Art.Sheet.lantern() {
        ground(Paint.INK)
        for (at in listOf(14f to 10f, 85f to 8f, 91f to 30f, 9f to 33f, 72f to 18f)) star(at.first, at.second, 2f, argb(Paint.SNOW))
        disc(Paint.CANVAS, 50f, 33f, 24f)
        disc(Paint.YELLOW, 50f, 33f, 19f)
        line(Paint.INK, 2f, 41f, 15f, 44f, 7f, 50f, 4.5f, 56f, 7f, 59f, 15f)
        poly(Paint.INK, 35.6f, 21f, 50f, 10.6f, 64.4f, 21f, 64.4f, 24f, 35.6f, 24f); poly(Paint.HOB, 38f, 20f, 50f, 12.4f, 62f, 20f, 63f, 23f, 37f, 23f)
        poly(Paint.INK, 38f, 23f, 62f, 23f, 62f, 46f, 38f, 46f)
        poly(Paint.YELLOW, 42f, 25f, 58f, 25f, 58f, 44f, 42f, 44f)
        smooth(argb(Paint.SNOW), 46f, 41f, 47f, 36f, 50f, 29f, 53f, 36f, 54f, 41f, 50f, 43f)
        smooth(argb(Paint.ROPE), 48f, 41f, 50f, 35f, 52f, 41f, 50f, 42f)
        line(Paint.INK, 1.2f, 50f, 25f, 50f, 29f)
        poly(Paint.INK, 35f, 44f, 65f, 44f, 67f, 53f, 33f, 53f); poly(Paint.HOB, 37f, 45.6f, 63f, 45.6f, 64.6f, 51.4f, 35.4f, 51.4f)
        poly(Paint.HOB, 40f, 23f, 42f, 23f, 42f, 45f, 40f, 45f); poly(Paint.HOB, 58f, 23f, 60f, 23f, 60f, 45f, 58f, 45f)
    }

    /** The front half of his ski, held level as it is at the top: curled turquoise tip, the binding, and the snapped end. */
    private fun Art.Sheet.skiTip() {
        ground(Paint.ROSE)
        // The curl, then the board, broken off in splinters on the left.
        val curl = floatArrayOf(70f, 33f, 80f, 31.5f, 86f, 26f, 87f, 18f)
        line(Paint.INK, 12f, *curl)
        poly(Paint.INK, 10f, 27f, 22f, 29f, 17f, 31.5f, 74f, 27f, 74f, 39f, 13f, 39f, 20f, 35f, 9f, 33f)
        poly(Paint.HOB, 15f, 29.6f, 23.5f, 30.4f, 21f, 31.2f, 66f, 29.4f, 66f, 36.6f, 19f, 36.6f, 23f, 34.4f, 15f, 32.8f)
        line(Paint.HOB, 8f, 65f, 33f, *curl)
        line(Paint.SNOW, 1.4f, 26f, 31.6f, 62f, 31.6f)
        // The binding: a plate, its toe piece and the strap.
        poly(Paint.INK, 34f, 21f, 40f, 21f, 40f, 24f, 52f, 24f, 52f, 29f, 34f, 29f)
        poly(Paint.FELT, 35.5f, 22.5f, 38.5f, 22.5f, 38.5f, 25.5f, 50.5f, 25.5f, 50.5f, 28f, 35.5f, 28f)
        line(Paint.INK, 2.6f, 42f, 24f, 45f, 18f, 49f, 24f)
        smooth(argb(Paint.SNOW), 6f, 54f, 24f, 50f, 46f, 52.5f, 70f, 49.5f, 94f, 53f, 50f, 60f)
    }

    /** Hob, found: large, in his turquoise parka, cap and scarf, one mitten, his tea in the bare hand; and a mug each for the seven. */
    private fun Art.Sheet.hob() {
        ground(Paint.PINE)
        // Legs and boots, parka, scarf.
        line(Paint.INK, 5f, 44f, 42f, 42f, 52f); line(Paint.INK, 5f, 56f, 42f, 58f, 52f)
        poly(Paint.INK, 37f, 26f, 63f, 26f, 68f, 45f, 32f, 45f); poly(Paint.HOB, 39f, 27.5f, 61f, 27.5f, 65.5f, 43f, 34.5f, 43f)
        // One arm down with his one mitten, one up with the tea in the bare hand.
        line(Paint.INK, 7.6f, 40f, 30f, 29f, 40f); line(Paint.HOB, 5f, 40f, 30f, 29f, 40f); disc(Paint.INK, 28f, 41f, 4.6f); disc(Paint.HOB, 28f, 41f, 3.4f)
        line(Paint.INK, 7.6f, 60f, 30f, 72f, 33f); line(Paint.HOB, 5f, 60f, 30f, 72f, 33f); disc(Paint.INK, 73f, 33f, 3.8f); disc(Paint.CANVAS, 73f, 33f, 2.6f)
        mug(77.5f, 27f, 9f, Paint.HOB)
        poly(Paint.HOB, 40f, 25f, 60f, 25f, 59f, 30f, 41f, 30f); poly(Paint.HOB, 52f, 29f, 58f, 29f, 59f, 37f, 53f, 37f)
        // A bare face, glad and a little sheepish, under the cap with its slack tip.
        disc(Paint.INK, 50f, 17f, 11.4f); disc(Paint.CANVAS, 50f, 17f, 10f)
        disc(Paint.INK, 46f, 16.5f, 1.2f); disc(Paint.INK, 54f, 16.5f, 1.2f)
        disc(Paint.ROSE, 43.6f, 20f, 1.7f); disc(Paint.ROSE, 56.4f, 20f, 1.7f)
        line(Paint.INK, 1f, 46.5f, 21.5f, 50f, 23f, 53.5f, 21.5f)
        smooth(argb(Paint.INK), 38f, 14f, 40f, 6f, 50f, 2.4f, 60f, 5f, 70f, 8f, 72f, 14f, 66f, 11f, 62f, 14.5f, 50f, 11.5f)
        smooth(argb(Paint.HOB), 39.6f, 12.6f, 41.6f, 7f, 50f, 3.8f, 59f, 6f, 69f, 9f, 70f, 12f, 65f, 9.6f, 60f, 12.4f, 50f, 10f)
        for ((i, x) in floatArrayOf(12f, 23f, 34f, 63f, 74f, 85f).withIndex()) mug(x, 52f - (i % 2), 7f)
    }

    /**
     * A mug of tea, [w] wide, its middle at [x], half its width above and below [y]: rounded foot, the open top with the tea
     * in it, a ring of a handle, an ink edge. Red is the six's; Hob's is his own colour. No steam: the caller draws it.
     */
    private fun Art.Sheet.mug(x: Float, y: Float, w: Float, paint: Paint = Paint.RED) {
        val h = w / 2; val top = y - h; val foot = y + h
        val edge = maxOf(0.7f, w * 0.055f); val lip = w * 0.14f; val round = w * 0.24f
        // The handle first: the body covers where it joins.
        val ring = ellipse(x + h + w * 0.05f, y + w * 0.04f, w * 0.25f, w * 0.28f)
        val closed = FloatArray(ring.size + 2) { ring[it % ring.size] }
        line(Paint.INK, w * 0.13f + edge * 2, *closed); line(paint, w * 0.13f, *closed)
        fun body(e: Float): FloatArray {
            val r = round + e
            val out = ArrayList<Float>()
            fun corner(cx: Float, cy: Float, from: Int) {
                for (i in 0..6) {
                    val a = (from + i * 15) * PI / 180
                    out.add(cx + r * cos(a).toFloat()); out.add(cy + r * sin(a).toFloat())
                }
            }
            out.add(x - h - e); out.add(top); out.add(x + h + e); out.add(top)
            corner(x + h - round, foot - round, 0); corner(x - h + round, foot - round, 90)
            return out.toFloatArray()
        }
        poly(argb(Paint.INK), *body(edge)); poly(argb(paint), *body(0f))
        fun oval(p: Paint, cy: Float, rx: Float, ry: Float) = poly(argb(p), *ellipse(x, cy, rx, ry))
        oval(Paint.INK, top, h + edge, lip + edge); oval(paint, top, h, lip)
        oval(Paint.INK, top, h * 0.84f, lip * 0.74f); oval(Paint.WOOD, top + lip * 0.12f, h * 0.76f, lip * 0.6f)
    }
}
