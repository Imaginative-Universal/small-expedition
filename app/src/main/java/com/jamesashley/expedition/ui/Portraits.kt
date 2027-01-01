package com.jamesashley.expedition.ui

import com.jamesashley.expedition.figure.Hand
import com.jamesashley.expedition.view.Paint

/*
 * The seven, head and shoulders, for Ada's diary (design/art-bible.md, section 4: told apart by outline first, colour second).
 * Flat shapes as in Art.kt, on a field 60 wide and 72 high, y down. No Compose here: the PC render draws the same list.
 */
object Portraits {
    const val W = 60f
    const val H = 72f

    private fun hex(p: Paint) = p.argb.toInt()
    /** Bare skin, as figure/Rig paints it. */
    private const val SKIN = 0xFFFFEBCD.toInt()
    /** The paper the diary's boxes are printed on (kit Ink.Raised), for the inside of an outline. */
    private const val PAPER = 0xFFF8F1DC.toInt()

    /** Climber [id] (0..6), with the belt of rope round the middle [patches] (0..2) on the hood or cap, and on the right [hand] what a story put there; a [strap] sewn on across the chest; a bed[roll] behind the shoulders; a [pencil] in the hood; the [ring] of tea, on Ada's diary or on the paper beside anybody else; in [front] of two others, nearer; a small [lamp] on the coat; Evan's [knot] on it; Evan himself with his goggles [high], arms out, eyes open. */
    fun of(id: Int, belt: Boolean = false, patches: Int = 0, hand: Hand = Hand.Own, strap: Boolean = false, roll: Boolean = false, pencil: Boolean = false, ring: Boolean = false, front: Boolean = false, lamp: Boolean = false, knot: Boolean = false, high: Boolean = false): List<Cut> {
        val s = Art.Sheet(); if (roll) s.roll(); if (ring && id != 0) s.stain()
        when (id) { 0 -> s.ada(); 1 -> s.bram(); 2 -> s.cora(); 3 -> s.dot(); 4 -> s.evan(high); 5 -> s.fitz(); else -> s.hob() }
        // Dot is smaller than the others, and Bram wider: the middle of the body and where the hood is differ with them.
        val dot = id == 3; val half = if (id == 1) 19f else if (dot) 12.5f else 15f
        if (strap) s.strap(half)
        if (belt) {
            val y = if (dot) 59f else 57f
            s.line(Paint.INK, 6.2f, 30f - half, y, 30f, y + 2.2f, 30f + half, y)
            s.line(Paint.SNOW, 4.2f, 30f - half, y, 30f, y + 2.2f, 30f + half, y); s.line(Paint.STONE, 1.6f, 30f - half, y, 30f, y + 2.2f, 30f + half, y) // the colors of figure/Marks.kt: orange is for the player's ropes, and the knot
            s.disc(Paint.INK, 33f, y + 2f, 3.4f); s.disc(Paint.ROPE, 33f, y + 2f, 2.4f)
            s.line(Paint.ROPE, 2f, 33f, y + 3f, 36f, y + 9f)
        }
        if (ring && id == 0) s.diary()
        if (hand != Hand.Own) {
            // Over the mitten that holds the strap; as on the climber the thumb is up, or down where it should not be.
            val x = if (high) 9.5f else 22f; val y = if (high) 52f else 58f; val paint = when (hand) { Hand.Knitted -> hex(Paint.YELLOW); Hand.Left -> hex(Paint.parkas[id.coerceAtMost(5)]); else -> SKIN }; val t = if (hand == Hand.Left) 1f else -1f
            val thumb = floatArrayOf(x - 2f, y + t * 2f, x - 6.2f, y + t * 7.2f)
            s.line(hex(Paint.INK), 5.6f, *thumb); s.disc(Paint.INK, x, y, 6.6f); s.line(paint, 3.4f, *thumb); s.disc(paint, x, y, 5.5f)
        }
        val top = if (dot) 21f else if (id == 0) 13.5f else 17f
        for (i in 0 until patches.coerceIn(0, 2)) s.patch(if (i == 0) 21.5f else 37.5f, top + if (i == 0) 1.5f else 0f, if (i == 0) -0.25f else 0.3f)
        if (pencil) s.pencil(); if (lamp) s.lamp(); if (knot) s.knot(if (id == 4) 38.5f else 30f - half * 0.42f, if (dot) 53f else 50.5f)
        // Nearer than the others, whose hoods are behind her shoulders.
        if (front) return Art.Sheet().also { it.behind() }.cuts + s.cuts.map { c -> Cut(FloatArray(c.pts.size) { if (it % 2 == 0) 30f + (c.pts[it] - 30f) * 1.12f else 72f + (c.pts[it] - 72f) * 1.12f }, c.argb, c.line * 1.12f) }
        return s.cuts
    }

    /** Somebody not yet met: the outline of the whole shape and nothing inside it. */
    fun unmet(id: Int): List<Cut> {
        val cuts = of(id)
        fun closed(c: Cut) = if (c.line > 0f) c.pts else c.pts + floatArrayOf(c.pts[0], c.pts[1])
        val edge = cuts.map { Cut(closed(it), hex(Paint.INK), it.line + 1.8f) }
        val inside = cuts.flatMap { if (it.line > 0f) listOf(Cut(it.pts, PAPER, it.line)) else listOf(Cut(it.pts, PAPER), Cut(closed(it), PAPER, 0.3f)) }
        return edge + inside
    }

    private fun Art.Sheet.patch(x: Float, y: Float, turn: Float) {
        val c = kotlin.math.cos(turn); val s = kotlin.math.sin(turn)
        fun square(r: Float) = floatArrayOf(x + (-c + s) * r, y + (-s - c) * r, x + (c + s) * r, y + (s - c) * r, x + (c - s) * r, y + (s + c) * r, x + (-c - s) * r, y + (-s + c) * r)
        poly(hex(Paint.INK), *square(4f)); poly(hex(Paint.CANVAS), *square(3f))
        line(Paint.INK, 0.7f, x - 1.4f, y - 1.4f, x + 1.4f, y + 1.4f); line(Paint.INK, 0.7f, x + 1.4f, y - 1.4f, x - 1.4f, y + 1.4f)
    }

    /** From one shoulder to the other hip, pale, with its red stitches. */
    private fun Art.Sheet.strap(half: Float) {
        val a = 30f + half * .62f; val b = 30f - half * .72f
        line(Paint.INK, 8.6f, a, 47f, b, 66f); line(Paint.CANVAS, 6.4f, a, 47f, b, 66f)
        for (i in 0..3) { val u = .2f + i * .2f; val x = a + (b - a) * u; val y = 47f + 19f * u; line(Paint.RED, 1.3f, x - 1.4f, y - 2.4f, x + 1.4f, y + 2.4f) }
    }
    /** Stuck in the hood on the side away from the axe, its red end up. */
    private fun Art.Sheet.pencil() { line(Paint.INK, 5f, 9.5f, 7f, 17f, 27.5f); line(Paint.YELLOW, 3f, 10f, 8.4f, 16.6f, 26.2f); line(Paint.RED, 3f, 10f, 8.4f, 11.3f, 11.6f) }
    private fun Art.Sheet.behind() { hood(Paint.PINE, 9f, 42f, 8f, 8.5f); face(9.5f, 43.5f, 5.2f); hood(Paint.BLUE, 52f, 41f, 8f, 8.5f); face(51.5f, 42.5f, 5.2f); poly(hex(Paint.INK), 0f, 72f, 1.5f, 51f, 16f, 51f, 18f, 72f); poly(hex(Paint.PINE), 1.3f, 72f, 2.7f, 52f, 15f, 52f, 17f, 72f); poly(hex(Paint.INK), 43f, 72f, 45f, 50f, 59f, 50f, 60f, 72f); poly(hex(Paint.BLUE), 44f, 72f, 46f, 51f, 58f, 51f, 58.8f, 72f) }
    /** Lit, on the coat, on the side away from the satchel. */
    private fun Art.Sheet.lamp() {
        for (i in 0..7) { val a = i * 0.7854f; val c = kotlin.math.cos(a); val d = kotlin.math.sin(a); line(Paint.YELLOW, 1.8f, 17f + c * 9.5f, 57f + d * 9.5f, 17f + c * 13f, 57f + d * 13f) }
        line(Paint.INK, 1.6f, 13.5f, 51f, 17f, 46f, 20.5f, 51f); poly(hex(Paint.INK), 11.5f, 50f, 22.5f, 50f, 23.5f, 65f, 10.5f, 65f); poly(hex(Paint.YELLOW), 13.4f, 53f, 20.6f, 53f, 21f, 61.5f, 13f, 61.5f); line(Paint.INK, 1.2f, 17f, 53f, 17f, 61.5f)
    }
    /** An eight with its two ends, its middle at ([x], [y]). */
    private fun Art.Sheet.knot(x: Float, y: Float) {
        for (lay in 0..1) { line(if (lay == 0) Paint.INK else Paint.STONE, if (lay == 0) 3.4f else 1.8f, x - 0.6f, y + 3f, x - 2.6f, y + 8.4f); line(if (lay == 0) Paint.INK else Paint.SNOW, if (lay == 0) 3.4f else 1.8f, x + 0.6f, y + 3f, x + 2.8f, y + 7.4f) }
        for (s in floatArrayOf(-1f, 1f)) { disc(Paint.INK, x, y + s * 2.3f, 3.7f); disc(if (s < 0f) Paint.SNOW else Paint.STONE, x, y + s * 2.3f, 2.7f); disc(Paint.INK, x, y + s * 2.3f, 1f) }
        line(Paint.INK, 2.6f, x - 2f, y + 1f, x + 2f, y - 1f); line(Paint.STONE, 1.4f, x - 1.9f, y + 0.9f, x + 1.9f, y - 0.9f)
    }
    /** Shut, at her side, with the ring on its cover. */
    private fun Art.Sheet.diary() {
        poly(hex(Paint.INK), 37.6f, 49f, 53f, 50.4f, 51.6f, 68.4f, 36.2f, 67f); poly(hex(Paint.CANVAS), 40f, 50.6f, 51.4f, 51.7f, 50.2f, 66.8f, 38.8f, 65.7f)
        val e = ellipse(45.2f, 58.7f, 3.6f, 3.6f); line(Paint.WOOD, 1.7f, *FloatArray(e.size + 2) { e[it % e.size] })
    }
    /** Somebody has set a tin down here. */
    private fun Art.Sheet.stain() { val e = ellipse(12.5f, 13.5f, 8.6f, 8.6f); line(Paint.WOOD, 2f, *FloatArray(e.size + 2) { e[it % e.size] }); disc(Paint.WOOD, 24f, 9f, 0.9f) }
    /** Wider than she is, so that both its ends are seen from the front. */
    private fun Art.Sheet.roll() {
        poly(hex(Paint.INK), 5f, 44f, 55f, 44f, 55f, 63f, 5f, 63f); poly(hex(Paint.HOB), 6.4f, 45.4f, 53.6f, 45.4f, 53.6f, 61.6f, 6.4f, 61.6f)
        for (x in floatArrayOf(13f, 47f)) { poly(hex(Paint.INK), x - 2.4f, 44f, x + 2.4f, 44f, x + 2.4f, 63f, x - 2.4f, 63f); poly(hex(Paint.WOOD), x - 1.4f, 45f, x + 1.4f, 45f, x + 1.4f, 62f, x - 1.4f, 62f) }
        for (x in floatArrayOf(5f, 55f)) { poly(hex(Paint.INK), *ellipse(x, 53.5f, 3.4f, 9.6f)); poly(hex(Paint.SNOW), *ellipse(x, 53.5f, 2.2f, 8f)) }
    }

    /** The parka to the foot of the picture, with its band of ink at the hem and the mittens at its sides. */
    private fun Art.Sheet.body(coat: Paint, neck: Float, half: Float, hands: Boolean = true) {
        val k = half + 3f
        poly(hex(Paint.INK), 30f - half * .62f, neck - 1f, 30f + half * .62f, neck - 1f, 30f + k, 73f, 30f - k, 73f)
        poly(hex(coat), 30f - half * .56f, neck, 30f + half * .56f, neck, 30f + k - 1.4f, 73f, 30f - k + 1.4f, 73f)
        poly(hex(Paint.INK), 30f - k + .8f, 67f, 30f + k - .8f, 67f, 30f + k, 73f, 30f - k, 73f)
        if (hands) { disc(Paint.INK, 30f - half - .5f, 62f, 4.6f); disc(Paint.INK, 30f + half + .5f, 62f, 4.6f) }
    }

    /** The calm face in its ring of fur. */
    private fun Art.Sheet.face(x: Float, y: Float, r: Float) {
        disc(Paint.SNOW, x, y, r * 1.2f)
        disc(Paint.CANVAS, x, y, r)
        eyes(x, y, r)
    }
    private fun Art.Sheet.eyes(x: Float, y: Float, r: Float) {
        for (side in intArrayOf(-1, 1)) {
            poly(hex(Paint.INK), *ellipse(x + side * r * .4f, y - r * .12f, r * .12f, r * .18f))
            disc(Paint.ROSE, x + side * r * .62f, y + r * .28f, r * .13f)
        }
        line(Paint.INK, r * .09f, x - r * .18f, y + r * .45f, x + r * .18f, y + r * .45f)
    }
    private fun Art.Sheet.hood(coat: Paint, x: Float, y: Float, rx: Float, ry: Float) {
        poly(hex(Paint.INK), *ellipse(x, y, rx + 1.3f, ry + 1.3f))
        poly(hex(coat), *ellipse(x, y, rx, ry))
    }

    // Tall straight hood, chin up; the ice axe slantwise behind her, out at both ends.
    private fun Art.Sheet.ada() {
        line(Paint.INK, 3.4f, 6f, 66f, 53f, 14f)
        line(Paint.WOOD, 2f, 6f, 66f, 53f, 14f)
        line(Paint.INK, 3.6f, 46f, 9f, 53f, 14f, 58f, 22f)
        body(Paint.RED, 43f, 15f)
        hood(Paint.RED, 30f, 26f, 14f, 19f)
        face(30f, 30f, 9.5f)
    }

    // Widest: the pack stands higher than his shoulders, a canvas roll across it wider than his head, a brass pan.
    private fun Art.Sheet.bram() {
        poly(hex(Paint.INK), 9f, 14f, 51f, 14f, 55f, 56f, 5f, 56f)
        poly(hex(Paint.WOOD), 10.5f, 15.5f, 49.5f, 15.5f, 53f, 55f, 7f, 55f)
        line(Paint.INK, 11f, 8f, 13f, 52f, 13f); line(Paint.CANVAS, 8.6f, 8f, 13f, 52f, 13f)
        line(Paint.INK, 0.9f, 18f, 9f, 18f, 17f); line(Paint.INK, 0.9f, 42f, 9f, 42f, 17f)
        body(Paint.BLUE, 44f, 19f)
        hood(Paint.BLUE, 30f, 31f, 14.5f, 14f)
        face(30f, 33f, 9.5f)
        line(Paint.INK, 2f, 50f, 34f, 53f, 46f); disc(Paint.INK, 54f, 51f, 6.4f); disc(Paint.BRASS, 54f, 51f, 5.2f)
    }

    // A snow bobble, a scarf end flying out to one side, a small round pack.
    private fun Art.Sheet.cora() {
        disc(Paint.INK, 30f, 46f, 17f); disc(Paint.WOOD, 30f, 46f, 15.6f)
        body(Paint.YELLOW, 43f, 14f)
        hood(Paint.YELLOW, 30f, 28f, 14f, 14.5f)
        disc(Paint.INK, 30f, 9.5f, 7f); disc(Paint.SNOW, 30f, 9.5f, 5.8f)
        face(30f, 30f, 9.5f)
        line(Paint.INK, 8.4f, 18f, 44f, 30f, 46f, 42f, 44f); line(Paint.SNOW, 6.6f, 18f, 44f, 30f, 46f, 42f, 44f)
        line(Paint.INK, 8.4f, 40f, 45f, 48f, 40f, 55f, 41f); line(Paint.SNOW, 6.6f, 40f, 45f, 48f, 40f, 55f, 41f)
        for (x in floatArrayOf(44f, 49f, 54f)) line(Paint.INK, 2f, x - 1f, 37f, x + .5f, 45f)
    }

    // Smallest: a pointed hood whose tip bends over, a satchel on the hip.
    private fun Art.Sheet.dot() {
        body(Paint.PLUM, 50f, 11.5f)
        poly(hex(Paint.INK), 18f, 33f, 24f, 20f, 33f, 9f, 45f, 8f, 50f, 17f, 42f, 15f, 39f, 22f, 43f, 33f)
        poly(hex(Paint.PLUM), 19.5f, 33f, 25f, 21f, 33.5f, 10.5f, 44f, 9.5f, 47.5f, 14.5f, 40.5f, 13.5f, 37.5f, 22f, 41.5f, 33f)
        hood(Paint.PLUM, 30f, 36f, 12f, 12.5f)
        face(30f, 38f, 8.2f)
        line(Paint.INK, 1.6f, 22f, 50f, 45f, 64f)
        poly(hex(Paint.INK), 39f, 59f, 53f, 59f, 52f, 72f, 40f, 72f); poly(hex(Paint.WOOD), 40.3f, 60.3f, 51.7f, 60.3f, 50.8f, 70.7f, 41.2f, 70.7f)
        line(Paint.INK, 1f, 40f, 64f, 52f, 64f)
    }

    // Goggles on the hood as two bumps, shoulders up to his ears, hands on his straps.
    private fun Art.Sheet.evan(high: Boolean) {
        // Out to both sides, as on a rope.
        if (high) for (side in floatArrayOf(-1f, 1f)) { line(Paint.INK, 9.6f, 30f + side * 10f, 49f, 30f + side * 24f, 53f); line(Paint.PINE, 7f, 30f + side * 10f, 49f, 30f + side * 24f, 53f); disc(Paint.INK, 30f + side * 25f, 53.4f, 4.6f) }
        body(Paint.PINE, 40f, 15f, hands = false)
        smooth(hex(Paint.INK), 11f, 48f, 16f, 37f, 30f, 40f, 44f, 37f, 49f, 48f, 30f, 52f)
        smooth(hex(Paint.PINE), 12.6f, 48f, 17f, 38.6f, 30f, 41.6f, 43f, 38.6f, 47.4f, 48f, 30f, 50.6f)
        hood(Paint.PINE, 30f, 28f, 14f, 14f)
        face(30f, 31f, 9f)
        if (high) for (side in floatArrayOf(-1f, 1f)) { val x = 30f + side * 3.7f; disc(Paint.INK, x, 30f, 3.1f); disc(Paint.SNOW, x, 30f, 2.3f); disc(Paint.INK, x, 31f, 1.2f) }
        line(Paint.INK, 3f, 17f, 20f, 43f, 20f)
        for (x in floatArrayOf(23f, 37f)) { disc(Paint.INK, x, 17f, 6.4f); disc(Paint.ICE, x, 17f, 3.8f) }
        for (side in floatArrayOf(-1f, 1f)) {
            line(Paint.CANVAS, 3f, 30f + side * 10f, 44f, 30f + side * 7f, 62f)
            if (!high) disc(Paint.INK, 30f + side * 8f, 58f, 4.4f)
        }
    }

    // A round hood with flaps out to both sides, a brass lantern on a stick above his head.
    private fun Art.Sheet.fitz() {
        line(Paint.INK, 3f, 43f, 56f, 49f, 8f); line(Paint.WOOD, 1.8f, 43f, 56f, 49f, 8f)
        line(Paint.INK, 1f, 49f, 8f, 52f, 9f)
        poly(hex(Paint.INK), 47f, 8f, 57f, 8f, 58f, 20f, 46f, 20f); poly(hex(Paint.BRASS), 48.2f, 9.2f, 55.8f, 9.2f, 56.6f, 18.8f, 47.4f, 18.8f)
        disc(Paint.YELLOW, 52f, 14f, 2.8f)
        body(Paint.ROSE, 43f, 14.5f)
        for (side in floatArrayOf(-1f, 1f)) {
            poly(hex(Paint.INK), 30f + side * 9f, 23f, 30f + side * 22f, 33f, 30f + side * 20f, 40f, 30f + side * 8f, 39f)
            poly(hex(Paint.ROSE), 30f + side * 9f, 24.8f, 30f + side * 20.4f, 33.6f, 30f + side * 19f, 38.4f, 30f + side * 8f, 37.6f)
        }
        hood(Paint.ROSE, 30f, 28f, 14.5f, 14f)
        face(30f, 30f, 9.5f)
    }

    // No hood: a knitted cap with a slack tip, a bare face, crossed skis taller than he is, one snapped. One mitten, one bare hand.
    private fun Art.Sheet.hob() {
        line(Paint.INK, 5.4f, 8f, 72f, 49f, 5f); line(Paint.WOOD, 3.8f, 8f, 72f, 49f, 5f)
        line(Paint.INK, 5.4f, 52f, 72f, 19f, 19f, 12f, 17f); line(Paint.WOOD, 3.8f, 52f, 72f, 19f, 19f, 12f, 17f)
        body(Paint.HOB, 45f, 12.5f, hands = false)
        disc(Paint.INK, 30f, 33f, 11.6f); disc(SKIN, 30f, 33f, 10.4f)
        eyes(30f, 33f, 10.4f)
        // The cap and its tip, which hangs to one side.
        line(Paint.INK, 9f, 32f, 18f, 42f, 16f, 47f, 24f); line(Paint.HOB, 6.6f, 32f, 18f, 42f, 16f, 47f, 24f)
        disc(Paint.INK, 47.5f, 26f, 3.8f); disc(Paint.SNOW, 47.5f, 26f, 2.6f)
        smooth(hex(Paint.INK), 17.5f, 28f, 20f, 18f, 30f, 14f, 40f, 18f, 42.5f, 28f, 30f, 25f)
        smooth(hex(Paint.HOB), 19f, 26.8f, 21.4f, 19.2f, 30f, 15.8f, 38.6f, 19.2f, 41f, 26.8f, 30f, 24f)
        line(Paint.INK, 8f, 21f, 45f, 30f, 47f, 39f, 45f); line(Paint.HOB, 6.4f, 21f, 45f, 30f, 47f, 39f, 45f)
        line(Paint.HOB, 6f, 37f, 46f, 40f, 59f)
        disc(Paint.INK, 16f, 62f, 4.8f); disc(Paint.HOB, 16f, 62f, 3.6f)
        disc(Paint.INK, 44f, 62f, 4f); disc(SKIN, 44f, 62f, 2.9f)
    }
}
