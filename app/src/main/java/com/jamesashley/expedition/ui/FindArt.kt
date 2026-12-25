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
            else -> it.hob()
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
            disc(Paint.INK, 82f, 40f, 10.6f); disc(Paint.BRASS, 82f, 40f, 9f)
            poly(Paint.INK, 71f, 45f, 93f, 45f, 91f, 52f, 73f, 52f); poly(Paint.BRASS, 73f, 45f, 91f, 45f, 89.5f, 50.5f, 74.5f, 50.5f)
            line(Paint.INK, 3.6f, 74f, 40f, 66.5f, 32f); line(Paint.BRASS, 1.8f, 74f, 40f, 66.5f, 32f)
            line(Paint.INK, 1.8f, 74f, 33f, 77f, 24f, 87f, 24f, 90f, 33f)
            line(Paint.SNOW, 2.2f, 65f, 27f, 61f, 22f, 65f, 17f, 61f, 11f)
        } else {
            // His tea, never finished, with ice on it.
            mug(82f, 45f, 14f)
            poly(Paint.ICE, 75f, 38f, 89f, 38f, 88.7f, 41f, 75.3f, 41f)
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
        poly(Paint.INK, 35.6f, 21f, 50f, 10.6f, 64.4f, 21f, 64.4f, 24f, 35.6f, 24f); poly(Paint.BRASS, 38f, 20f, 50f, 12.4f, 62f, 20f, 63f, 23f, 37f, 23f)
        poly(Paint.INK, 38f, 23f, 62f, 23f, 62f, 46f, 38f, 46f)
        poly(Paint.YELLOW, 42f, 25f, 58f, 25f, 58f, 44f, 42f, 44f)
        smooth(argb(Paint.SNOW), 46f, 41f, 47f, 36f, 50f, 29f, 53f, 36f, 54f, 41f, 50f, 43f)
        smooth(argb(Paint.ROPE), 48f, 41f, 50f, 35f, 52f, 41f, 50f, 42f)
        line(Paint.INK, 1.2f, 50f, 25f, 50f, 29f)
        poly(Paint.INK, 35f, 44f, 65f, 44f, 67f, 53f, 33f, 53f); poly(Paint.BRASS, 37f, 45.6f, 63f, 45.6f, 64.6f, 51.4f, 35.4f, 51.4f)
        poly(Paint.BRASS, 40f, 23f, 42f, 23f, 42f, 45f, 40f, 45f); poly(Paint.BRASS, 58f, 23f, 60f, 23f, 60f, 45f, 58f, 45f)
    }

    /** The front half of his ski, broken off, standing in the snow. */
    private fun Art.Sheet.skiTip() {
        ground(Paint.ROSE)
        val wood = floatArrayOf(36f, 50f, 60f, 18f, 66f, 9f, 72f, 6f, 78f, 8f)
        line(Paint.INK, 11f, *wood); line(Paint.WOOD, 7.6f, *wood)
        // Its red tip.
        line(Paint.RED, 7.6f, 64f, 12f, 66f, 9f, 72f, 6f, 78f, 8f)
        line(Paint.SNOW, 1.6f, 42f, 42f, 60f, 18f)
        // Splinters at the break.
        poly(Paint.INK, 30f, 49f, 35f, 45f, 34f, 52f, 40f, 48f, 39f, 56f, 43f, 53f, 42f, 58f, 30f, 58f)
        poly(Paint.CANVAS, 33f, 50f, 34f, 49.5f, 33.6f, 53f, 38f, 50.5f, 37.6f, 55f)
        smooth(argb(Paint.SNOW), 18f, 58f, 30f, 52.5f, 42f, 54.5f, 56f, 58f, 40f, 63f)
    }

    /** Hob, found: large, in his felt parka and red cap, one red mitten, his tea in the bare hand; and a mug each for the seven. */
    private fun Art.Sheet.hob() {
        ground(Paint.PINE)
        // Legs and boots, parka, scarf.
        line(Paint.INK, 5f, 44f, 42f, 42f, 52f); line(Paint.INK, 5f, 56f, 42f, 58f, 52f)
        poly(Paint.INK, 37f, 26f, 63f, 26f, 68f, 45f, 32f, 45f); poly(Paint.FELT, 39f, 27.5f, 61f, 27.5f, 65.5f, 43f, 34.5f, 43f)
        // One arm down with his one mitten, one up with the tea in the bare hand.
        line(Paint.INK, 7.6f, 40f, 30f, 29f, 40f); line(Paint.FELT, 5f, 40f, 30f, 29f, 40f); disc(Paint.INK, 28f, 41f, 4.6f); disc(Paint.RED, 28f, 41f, 3.4f)
        line(Paint.INK, 7.6f, 60f, 30f, 72f, 33f); line(Paint.FELT, 5f, 60f, 30f, 72f, 33f); disc(Paint.INK, 73f, 33f, 3.8f); disc(Paint.CANVAS, 73f, 33f, 2.6f)
        mug(77.5f, 27f, 9f)
        poly(Paint.RED, 40f, 25f, 60f, 25f, 59f, 30f, 41f, 30f); poly(Paint.RED, 52f, 29f, 58f, 29f, 59f, 37f, 53f, 37f)
        // A bare face, glad and a little sheepish, under the cap with its slack tip.
        disc(Paint.INK, 50f, 17f, 11.4f); disc(Paint.CANVAS, 50f, 17f, 10f)
        disc(Paint.INK, 46f, 16.5f, 1.2f); disc(Paint.INK, 54f, 16.5f, 1.2f)
        disc(Paint.ROSE, 43.6f, 20f, 1.7f); disc(Paint.ROSE, 56.4f, 20f, 1.7f)
        line(Paint.INK, 1f, 46.5f, 21.5f, 50f, 23f, 53.5f, 21.5f)
        smooth(argb(Paint.INK), 38f, 14f, 40f, 6f, 50f, 2.4f, 60f, 5f, 70f, 8f, 72f, 14f, 66f, 11f, 62f, 14.5f, 50f, 11.5f)
        smooth(argb(Paint.RED), 39.6f, 12.6f, 41.6f, 7f, 50f, 3.8f, 59f, 6f, 69f, 9f, 70f, 12f, 65f, 9.6f, 60f, 12.4f, 50f, 10f)
        for ((i, x) in floatArrayOf(12f, 23f, 34f, 63f, 74f, 85f).withIndex()) mug(x, 52f - (i % 2), 7f)
    }

    /** A red mug of tea, [w] wide, its middle at [x], its foot a little under [y] + half its width. */
    private fun Art.Sheet.mug(x: Float, y: Float, w: Float) {
        val h = w / 2
        line(Paint.INK, 2.4f, x + h, y - h * 0.4f, x + h * 1.6f, y, x + h, y + h * 0.5f)
        poly(Paint.INK, x - h - 1f, y - h - 1f, x + h + 1f, y - h - 1f, x + h, y + h + 1f, x - h, y + h + 1f)
        poly(Paint.RED, x - h, y - h, x + h, y - h, x + h - 0.8f, y + h, x - h + 0.8f, y + h)
        poly(Paint.WOOD, x - h, y - h, x + h, y - h, x + h - 0.2f, y - h + 1.6f, x - h + 0.2f, y - h + 1.6f)
    }
}
