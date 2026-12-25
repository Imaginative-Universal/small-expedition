package com.jamesashley.expedition.ui

import com.jamesashley.expedition.view.Paint

/*
 * What Hob left, one object an expedition, large, for a won result card while its photograph is not there. As Art's pictures:
 * a field 100 x 60, flat shapes, no Compose.
 */
object FindArt {
    /** The find of expedition [id], 1..8, in the order of the diary. */
    fun picture(id: Int): List<Cut> = Art.Sheet().also {
        when (id) {
            1 -> it.mitten(1f, Paint.CANVAS)
            2 -> it.campfire(warm = false)
            3 -> it.mitten(-1f, Paint.BLUE)
            4 -> it.cutRope()
            5 -> it.lantern()
            6 -> it.skiTip()
            7 -> it.campfire(warm = true)
            else -> it.skiTail()
        }
    }.cuts

    private fun argb(p: Paint) = 0xFF000000.toInt() or p.srgb

    private fun Art.Sheet.ground(sky: Paint) {
        sky(argb(sky))
        smooth(argb(Paint.SNOW), -8f, 49f, 24f, 46.5f, 52f, 49f, 80f, 45.5f, 108f, 48f, 108f, 66f, -8f, 66f)
    }

    /** Hob's red mitten, lying in the snow; [way] -1 the other hand. */
    private fun Art.Sheet.mitten(way: Float, sky: Paint) {
        ground(sky)
        fun x(v: Float) = 50f + way * (v - 50f)
        fun shape(argb: Int, vararg p: Float) = smooth(argb, *FloatArray(p.size) { if (it % 2 == 0) x(p[it]) else p[it] })
        shape(argb(Paint.INK), 36f, 40f, 35f, 22f, 40f, 9f, 52f, 6.5f, 63f, 10f, 66.5f, 22f, 67f, 30f, 73f, 24f, 80f, 23f, 82f, 29f, 76f, 38f, 67f, 46f, 65f, 54f, 36f, 54f)
        shape(argb(Paint.RED), 38.5f, 39f, 37.5f, 23f, 42f, 11.5f, 52f, 9f, 61f, 12f, 64f, 22.5f, 64.5f, 35f, 74f, 26.5f, 78.5f, 25.5f, 79.5f, 29f, 74.5f, 36.5f, 64.5f, 45f, 62.5f, 52f, 38.5f, 52f)
        // The knitted cuff.
        poly(Paint.INK, x(34f), 42.5f, x(67f), 42.5f, x(67f), 56f, x(34f), 56f)
        poly(Paint.SNOW, x(36f), 44.5f, x(65f), 44.5f, x(65f), 54f, x(36f), 54f)
        for (i in 0..5) line(Paint.RED, 1.4f, x(39.5f + i * 4.4f), 45.5f, x(39.5f + i * 4.4f), 53f)
        for (i in 0..2) line(Paint.SNOW, 1.1f, x(43f + i * 6f), 22f, x(46f + i * 6f), 26f, x(49f + i * 6f), 22f)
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
            // Hob's kettle, still on the boil.
            disc(Paint.INK, 82f, 40f, 10.6f); disc(Paint.BLUE, 82f, 40f, 9f)
            poly(Paint.INK, 71f, 45f, 93f, 45f, 91f, 52f, 73f, 52f); poly(Paint.BLUE, 73f, 45f, 91f, 45f, 89.5f, 50.5f, 74.5f, 50.5f)
            line(Paint.INK, 3.6f, 74f, 40f, 66.5f, 32f); line(Paint.BLUE, 1.8f, 74f, 40f, 66.5f, 32f)
            line(Paint.INK, 1.8f, 74f, 33f, 77f, 24f, 87f, 24f, 90f, 33f)
            line(Paint.SNOW, 2.2f, 65f, 27f, 61f, 22f, 65f, 17f, 61f, 11f)
        } else {
            // His tea, never finished, with ice on it.
            line(Paint.INK, 2.6f, 89f, 40f, 93f, 42f, 93f, 46f, 89f, 48f)
            poly(Paint.INK, 74f, 36f, 90f, 36f, 89f, 53f, 75f, 53f); poly(Paint.CANVAS, 76f, 38f, 88f, 38f, 87f, 51f, 77f, 51f)
            poly(Paint.ICE, 76f, 38f, 88f, 38f, 87.8f, 41f, 76.2f, 41f)
            poly(Paint.RED, 76.5f, 44f, 87.5f, 44f, 87.3f, 47f, 76.7f, 47f)
        }
    }

    /** A coil and the end that was cut: its three strands apart. */
    private fun Art.Sheet.cutRope() {
        ground(Paint.BLUE)
        for (i in 0..3) {
            val coil = ellipse(33f + i * 1.6f, 39f - i * 3.2f, 21f - i * 1.4f, 10f - i * 0.6f)
            val round = FloatArray(coil.size + 2) { coil[it % coil.size] }
            line(Paint.INK, 5.6f, *round); line(Paint.ROPE, 3.6f, *round)
        }
        val tail = floatArrayOf(51f, 34f, 60f, 24f, 68f, 22f, 74f, 27f)
        line(Paint.INK, 6.4f, *tail); line(Paint.ROPE, 4.2f, *tail)
        for ((x, y) in listOf(88f to 24f, 89f to 33f, 83f to 41f)) { line(Paint.INK, 3f, 74f, 27f, x, y); line(Paint.ROPE, 1.5f, 74f, 27f, x, y) }
        line(Paint.INK, 2.4f, 71.5f, 24f, 71f, 31f)
    }

    /** His lantern, lit, in the dark. */
    private fun Art.Sheet.lantern() {
        ground(Paint.INK)
        for (at in listOf(14f to 10f, 85f to 8f, 91f to 30f, 9f to 33f, 72f to 18f)) star(at.first, at.second, 2f, argb(Paint.SNOW))
        disc(Paint.CANVAS, 50f, 33f, 24f)
        disc(Paint.YELLOW, 50f, 33f, 19f)
        line(Paint.BRASS, 2f, 41f, 15f, 44f, 7f, 50f, 4.5f, 56f, 7f, 59f, 15f)
        poly(Paint.INK, 37f, 20f, 50f, 12f, 63f, 20f); poly(Paint.INK, 37f, 18.5f, 63f, 18.5f, 63f, 23f, 37f, 23f)
        poly(Paint.INK, 39f, 23f, 61f, 23f, 61f, 46f, 39f, 46f)
        poly(Paint.YELLOW, 42f, 25f, 58f, 25f, 58f, 44f, 42f, 44f)
        smooth(argb(Paint.SNOW), 46f, 41f, 47f, 36f, 50f, 29f, 53f, 36f, 54f, 41f, 50f, 43f)
        smooth(argb(Paint.ROPE), 48f, 41f, 50f, 35f, 52f, 41f, 50f, 42f)
        line(Paint.INK, 1.2f, 50f, 25f, 50f, 29f)
        poly(Paint.INK, 36f, 45f, 64f, 45f, 66f, 52f, 34f, 52f)
    }

    /** The front half of his ski, broken off, standing in the snow. */
    private fun Art.Sheet.skiTip() {
        ground(Paint.ROSE)
        val wood = floatArrayOf(36f, 50f, 60f, 18f, 66f, 9f, 72f, 6f, 78f, 8f)
        line(Paint.INK, 11f, *wood); line(Paint.RED, 7.6f, *wood)
        line(Paint.SNOW, 1.6f, 42f, 42f, 60f, 18f)
        // Splinters at the break.
        poly(Paint.INK, 30f, 49f, 35f, 45f, 34f, 52f, 40f, 48f, 39f, 56f, 43f, 53f, 42f, 58f, 30f, 58f)
        poly(Paint.WOOD, 33f, 50f, 34f, 49.5f, 33.6f, 53f, 38f, 50.5f, 37.6f, 55f)
        smooth(argb(Paint.SNOW), 18f, 58f, 30f, 52.5f, 42f, 54.5f, 56f, 58f, 40f, 63f)
    }

    /** The other half, with its binding, laid in the snow. */
    private fun Art.Sheet.skiTail() {
        ground(Paint.PINE)
        line(Paint.INK, 12f, 12f, 46f, 74f, 30f); line(Paint.RED, 8.6f, 12f, 46f, 74f, 30f)
        line(Paint.SNOW, 1.6f, 14f, 45.5f, 36f, 39.8f)
        poly(Paint.INK, 74f, 23.5f, 82f, 27f, 77f, 29f, 85f, 31f, 77f, 33.5f, 81f, 37f, 74f, 37f)
        poly(Paint.WOOD, 74f, 27f, 77.5f, 28.5f, 74f, 30f, 79f, 31.5f, 74f, 33.5f)
        poly(Paint.INK, 39f, 31.5f, 58f, 26.5f, 61f, 38f, 42f, 43f)
        poly(Paint.BRASS, 41.5f, 33.5f, 56.5f, 29.5f, 58.5f, 36f, 43.5f, 40f)
        line(Paint.INK, 2.4f, 44f, 33f, 45f, 23f, 54f, 21f, 56f, 30f)
    }
}
