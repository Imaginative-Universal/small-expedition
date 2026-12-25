package com.jamesashley.expedition.figure

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * The poses of the summit's little scenes ([Finale] says who plays what, where and when). Bodies only: the thing they found
 * is drawn by view/ and goes where [Finale] puts it. [n] tells apart those who play the same part. No allocation. Main thread only.
 */
internal class Rites(rig: Rig, p: Pose, box: Toybox) : Poser(rig, p, box) {
    private val id = rig.id
    private val goggles = rig.part("head.goggles")

    /** At [t] seconds into [d]; what it is about lies at ([mx], [mz]) in this one's own frame. */
    fun pose(d: Deed, t: Float, n: Int, mx: Float, mz: Float) {
        when (d) {
            // Down to it, up again, and there it is: for all to see.
            Deed.Fetch -> {
                val low = span(t, -0.3f, 0.8f, 0.3f); val put = span(t, 3.35f, 4.1f, 0.28f); val down = max(low, put); val up = ramp(t, 0.85f, 1.25f) * (1f - ramp(t, 3.2f, 3.5f)); val h = abs(sin((t - 1.3f) * 6.4f)) * span(t, 1.3f, 2.75f, 0.15f)
                hip(-3.4f * down, 0.8f * down); trunk(0.95f * down - 0.10f * up, 0.10f * up); p.foot(false, 3.2f, 0f, 1.8f * down, 0f, 0.2f); p.foot(true, -3.0f, 0f, -1.4f * down, 0.3f * down, 0.2f); p[Pose.HOP] = 3.4f * h; p[Pose.LONG] = 0.3f * up
                p.hands(4.4f, 9.6f, 9f); p.hands(3.6f, 2.6f, 11.5f, down); p.hand(true, -9.6f, 27.5f + 1.2f * sin(t * 9f) * (1f - h), 2.5f, up); p.hand(false, 8.4f, 7.8f, 1.6f, up); head(-0.2f * down + 0.34f * up, 0f, 0.1f * up)
            }
            // What have they got there? Leans in, then as glad as the finder.
            Deed.Marvel -> {
                val lean = span(t, 0f, 1.5f, 0.3f); val glad = ramp(t, 1.5f, 1.8f); val h = abs(sin((t + n * 0.13f) * 5.4f)) * glad * span(t, 1.5f, 3.4f, 0.2f)
                hip(-0.9f * lean, 0f, 0.4f * sin(t * 2f + n)); trunk(0.34f * lean); feet(3.1f); head(0.05f); p.hands(7.6f, 7.4f, 2.4f)
                when (id) {
                    Figure.EVAN -> { p.hands(6.4f, 17.0f, 7.8f, max(lean, 0.9f * glad)); trunk(0.2f * lean, 0.07f * sin(t * 7f) * glad) } // both mittens to his cheeks
                    Figure.DOT -> { p[Pose.HOP] = 5f * abs(sin(t * 6.5f)); p.hands(9.4f, 16f + 8f * glad, 3f) }
                    Figure.BRAM -> { p.hand(true, -1.2f, 14.6f + 0.8f * sin(t * 6f), 10.4f, 1f - glad); p.hands(11.8f, 23.5f, 2f, glad); p[Pose.HOP] = 1.0f * h; p[Pose.ROLL] = 0.12f * sin(t * 4.4f) * glad }
                    Figure.FITZ -> { p.hand(true, -5.8f, 22.5f, 8.6f, lean); p.hand(true, -11f, 25f, 2f, glad); p[Pose.LONG] = 0.25f * glad; p[Pose.HOP] = 1.6f * h }
                    else -> { p.hands(4.2f, 12.6f, 9.4f, lean); p.hand(true, -10.4f, 20f + 6f * h, 2f, glad); p[Pose.LONG] = 0.25f * glad; p[Pose.HOP] = 3.4f * h }
                }
            }

            // A finger into the ashes: cold right through.
            Deed.Touch -> {
                val low = ramp(t, 0f, 0.4f) * (1f - ramp(t, 1.15f, 1.3f)); val start = hump(t - 1.22f, 0f, 0.2f); val cold = span(t, 1.35f, 2.9f, 0.15f); val blow = ramp(t, 2.8f, 3.0f); val s = sin(t * 43f) * cold
                hip(-3.4f * low - 1.9f * cold - 0.5f, 0.6f * low, 0.35f * s); trunk(0.95f * low + 0.32f * cold, 0.05f * s); p.foot(false, 2.6f, 0f, 1.6f * low, 0f, -0.1f); p.foot(true, -2.6f, 0f, -1.2f * low, 0.3f * low, -0.1f); p[Pose.HOP] = 5.5f * start
                p.hands(7f, 8f, 3f); p.hand(true, -1.8f, 3.0f + 0.9f * sin(t * 13f) * ramp(t, 0.5f, 0.6f), 12.4f, low); p.hand(true, -11.5f, 22f, 3f, start); p.hand(false, -3.0f + 0.4f * s, 9.4f, 8.8f, cold); p.hand(true, 3.0f + 0.4f * s, 7.8f, 9.4f, cold)
                p.hand(true, -1.6f, 15.6f, 9.8f, blow); p.hand(false, 1.6f, 14.8f, 9.8f, blow); head(-0.25f * low - 0.10f * cold, 0.7f * sin(t * 30f) * span(t, 1.35f, 1.9f, 0.1f), 0.06f * s)
            }
            // Round the ashes, and the shiver goes from one to the next.
            Deed.Round -> {
                val lean = ramp(t, 0f, 0.4f) * (1f - ramp(t, 1.2f, 1.4f)); val at = 1.55f + 0.22f * n; val cold = span(t, at, at + 1.3f, 0.12f); val s = sin(t * 41f + n) * cold; val after = ramp(t, at + 1.3f, at + 1.6f)
                hip(-1.6f * lean - 2.8f * cold - 0.3f, 0f, 1.1f * s); trunk(0.44f * lean + 0.44f * cold + 0.08f, 0.10f * s); box.strokes.shiver(cold, t); feet(3.0f - 1.2f * cold); head(-0.16f * lean - 0.12f * cold, 0.12f * sin(t * 1.4f + n), 0.05f * s)
                p.hands(5.6f, 6.4f, 7.2f); p.hands(7.4f, 7.6f, 2f, after); p.hand(false, -3.2f + 0.3f * s, 9.6f, 8.6f, cold); p.hand(true, 3.2f + 0.3f * s, 8.0f, 9.2f, cold)
                if (id == Figure.FITZ) {
                    // His tea, never finished: upside down, and nothing comes out.
                    val k = span(t, 0.2f, 4.05f, 0.25f); val tip = ramp(t, 1.0f, 1.4f) * (1f - ramp(t, 2.3f, 2.6f)); trunk(0.10f + 0.05f * s); hip(-0.3f, 0f, 0.2f * s); p.hand(true, -3.6f, 11.6f + 7f * tip, 10.6f); p.hand(false, 6.8f, 7f, 2f); box.put(toys.cup, Toybox.RIGHT, 0f, 1.4f, 1.6f, 0f, 0f, 2.7f * tip, k); head(-0.2f + 0.5f * tip, 0f, 0.2f * tip)
                }
            }

            // The first mitten comes out of the pack, and the two are a pair again. [n] 0 has the old one in the left hand, 1 the new one in the right.
            Deed.Pair -> {
                val old = n == 0; val s = if (old) 1f else -1f
                val low = if (old) 0f else span(t, -0.3f, 0.7f, 0.3f); val dig = if (old) span(t, 0.05f, 0.95f, 0.2f) else 0f; val meet = ramp(t, 1.15f, 1.5f); val clap = abs(sin((t - 1.5f) * 9f)) * span(t, 1.5f, 2.2f, 0.1f); val up = ramp(t, 2.2f, 2.5f) * (1f - ramp(t, 3.5f, 3.8f)); val h = abs(sin((t - 2.5f) * 5.6f)) * span(t, 2.5f, 3.5f, 0.15f)
                hip(-3.4f * low); trunk(0.95f * low + 0.05f, 0f, -s * 0.45f * dig); feet(3f); p[Pose.HOP] = 2.6f * h; p[Pose.LONG] = 0.3f * up
                p.hands(7.4f, 7.4f, 2.4f); p.hand(!old, 3.4f * s, 2.6f, 11.6f, low); p.hand(!old, s * 7.8f, 10.5f, -5.6f, dig)
                p.hand(!old, s * (7.6f + 1.6f * clap), 15.4f, 9.2f, meet); p.hand(!old, s * 8.6f, 28f, 3f, up); p.hand(old, -s * 10.4f, 20f + 5f * h, 2f, up); head(-0.2f * low + 0.32f * up, s * 0.45f * meet * (1f - up), s * 0.12f * up)
                if (old) box.put(toys.mitten, Toybox.LEFT, 0f, 1.6f, 0.4f, 0f, 0f, 0f, ramp(t, 0.55f, 0.85f) * (1f - ramp(t, 4.0f, 4.25f)))
            }
            Deed.Clap -> {
                val on = ramp(t, 1.4f, 1.6f); val c = abs(sin(t * 10.5f + n)); hip(-0.4f - 0.5f * c * on); trunk(0.10f, 0.08f * sin(t * 5f + n) * on); feet(3f); head(0.12f, 0f, 0.08f * sin(t * 5f + n) * on); p[Pose.HOP] = (if (id == Figure.DOT) 5f else 1.4f) * c * on
                p.hands(7.4f, 7.4f, 2.6f); p.hands(1.4f + 4.6f * c, 15.0f, 9.6f, on)
            }

            // From hand to hand, and nobody says it. [n]: which in the row, the first takes it up, the last keeps it.
            Deed.Pass -> {
                val a = if (n == 0) 0f else Finale.HAND0 + Finale.HANDS * (n - 1); val b = Finale.HAND0 + Finale.HANDS * n; val last = n == Finale.ROW - 1
                val low = if (n == 0) span(t, -0.3f, 0.75f, 0.3f) else 0f; val take = if (n == 0) 0f else span(t, a - 0.35f, a + 0.3f, 0.25f); val give = if (last) 0f else span(t, b - 0.3f, b + 0.35f, 0.25f); val have = if (last) ramp(t, a, a + 0.3f) else span(t, if (n == 0) 0.5f else a, b + 0.1f, 0.25f)
                hip(-3.2f * low - 0.4f); trunk(0.9f * low + 0.14f * have, 0f, 0.45f * take - 0.45f * give); feet(3.1f)
                p.hands(7f, 7.2f, 2.2f); p.hands(3.8f, 2.8f, 11.4f, low); p.hands(4.0f, 11.0f, 10.2f, have); p.hand(false, 9.6f, 11.4f, 8.2f, take); p.hand(true, 1.0f, 10.6f, 10.4f, take); p.hand(true, -9.6f, 11.4f, 8.2f, give); p.hand(false, -1.0f, 10.6f, 10.4f, give)
                // Looks at the cut, then away; the last one looks up at the mountain for a long time.
                val gone = if (last) 0f else ramp(t, b + 0.5f, b + 0.9f); val far = if (last) ramp(t, a + 0.9f, a + 1.4f) else 0f
                head(-0.36f * have - 0.14f + 0.62f * far - 0.18f * gone, 0.5f * take - 0.5f * give + 0.35f * far + (if (n == 1) 0.4f * sin(t * 11f) * span(t, b + 0.2f, b + 1.0f, 0.15f) else 0f), 0.10f * gone)
                if (gone > 0f && id != Figure.EVAN) p.hand(true, -1.0f, 12.4f, 8.8f, gone)
            }

            // As tall as he is, and up it goes: a light for whoever is out there.
            Deed.Heave -> {
                val low = ramp(t, -0.2f, 0.25f) * (1f - ramp(t, 0.7f, 1.05f)); val chest = ramp(t, 0.7f, 1.05f); val dip = span(t, 1.2f, 1.55f, 0.15f); val up = ramp(t, 1.5f, 1.85f) * (1f - ramp(t, 3.5f, 3.85f)); val down = ramp(t, 3.8f, 4.15f); val hold = span(t, 1.9f, 3.5f, 0.2f); val shake = sin(t * 27f) * (up * (1f - hold) + 0.3f * hold); val s = sin((t - 1.9f) * 3.1f) * hold
                hip(-3.8f * max(low, down) - 2.2f * dip - 0.5f * hold, -0.6f * low, 1.5f * s); trunk(0.62f * max(low, down) - 0.12f * chest * (1f - down), 0.10f * s, 0.30f * s); p.foot(false, 4.4f, 1.4f * max(0f, -s), 0f, 0f, 0.35f); p.foot(true, -4.4f, 1.4f * max(0f, s), 0f, 0f, 0.35f); p[Pose.LONG] = 0.3f * up
                p.hands(5.2f, 3.6f, 11.8f); p.hands(5.4f, 12.6f + 0.2f * shake, 9.8f, chest); p.hand(false, 6.4f + 1.5f * s, 29.0f + 0.3f * shake, 2.4f, up); p.hand(true, -6.4f + 1.5f * s, 29.0f - 0.3f * shake, 2.4f, up); p.hands(5.2f, 3.6f, 11.8f, down); head(0.10f + 0.30f * up - 0.2f * low, -0.25f * s)
            }
            // Out into the dark: is he there?
            Deed.Lookout -> {
                val on = ramp(t, 0.2f + 0.12f * n, 0.6f + 0.12f * n); val call = span(t, 1.9f + 0.2f * n, 3.6f, 0.25f); val turn = 0.5f * sin(t * 1.7f + n * 1.9f)
                hip(-0.4f); trunk(0.12f * on, 0f, 0.35f * turn * on); feet(3f); head(0.12f * on, turn * on); p.hands(7.4f, 7.4f, 2.2f); p.hand(true, -5.6f, 22.4f, 8.8f, on)
                when (id) {
                    Figure.EVAN -> { p.hands(4.4f, 11.4f, 5.6f); trunk(0.24f, 0.03f * sin(t * 33f)); hip(-1.8f); head(-0.05f, 1.1f * sin(t * 2.6f)) }
                    Figure.DOT -> { p[Pose.HOP] = 6f * abs(sin(t * 7f)) * call; p.hand(false, 11f + 2f * sin(t * 13f), 25f, 2f, call); p.hand(true, -11f + 2f * sin(t * 13f), 25f, 2f, call); p[Pose.LONG] = 0.25f * call }
                    Figure.ADA -> p.hands(3.4f, 18.4f, 9.4f, call) // through her mittens: Hooob!
                    else -> {}
                }
            }

            // Hats would come off if they could: heads down, and something held before the chest.
            Deed.Bow -> {
                val on = ramp(t, 0.1f + 0.14f * n, 0.8f + 0.14f * n); val up = if (id == Figure.ADA) ramp(t, 3.0f, 3.5f) else 0f; val breath = sin(t * 1.9f + n)
                hip(-0.5f + 0.15f * breath); p[Pose.HIP_Z] = -2.2f * (on - up); trunk(0.52f * on - 0.48f * up); feet(2.4f, 0f, 0.1f); head(-0.48f * on + 0.94f * up, 0f, 0.05f * breath); p.hands(7.2f, 7.2f, 2.0f); p.hand(true, -1.2f, 8.8f, 8.6f, on); p.hand(false, 1.4f, 7.6f, 8.6f, on)
                // Up with it in both hands, slowly, a little aslant; and she does not look at anybody.
                if (n == 0) { val s = sin(t * 1.7f); val top = ramp(t, 0.25f, 0.8f) * (1f - ramp(t, 3.75f, 4.05f)); p[Pose.HIP_Z] = 0f; p[Pose.LONG] = 0.9f * top; trunk(0.30f * (on - top) * (1f - up), 0.03f * s); p.hands(5.6f, 6.4f, 10.0f); p.hand(false, 5.2f, 29.5f, 3.2f, top); p.hand(true, -5.2f, 29.5f, 3.2f, top); head(-0.34f * on + 0.60f * up); box.put(toys.half, Toybox.RIGHT, 5.2f, 5.0f, 0f, 0f, 0f, 0.13f + 0.03f * s, 1.9f * ramp(t, 0.2f, 0.55f) * (1f - ramp(t, 3.95f, 4.25f))) } else when (id) {
                    Figure.EVAN -> { p.hands(3.4f, 9.6f, 9.2f, on); box.lend(goggles, Toybox.RIGHT, 3.4f, 0.6f, 1.8f, 0f, 0f, on) }
                    Figure.CORA -> { val eye = span(t, 1.8f, 3.6f, 0.25f); p.hand(true, -3.6f + 0.5f * sin(t * 11f), 18.4f, 9.4f, eye); p[Pose.HIP] += 0.25f * sin(t * 17f) * eye }
                    Figure.BRAM -> { p.hand(true, -1.4f, 12.6f, 9.4f, on); p.hand(false, 9.8f, 13.4f, 3.4f, ramp(t, 1.5f, 2.0f)) } // an arm for whoever stands beside him
                    Figure.DOT -> p[Pose.SWING] = 0.13f * ramp(t, 1.6f, 2.2f)
                    Figure.FITZ, Figure.ADA -> p.hand(true, 1.6f, 13.0f, 8.8f, on)
                    else -> {}
                }
            }

            // It is still warm.
            Deed.Warm -> {
                val on = ramp(t, 0f, 0.4f); val rub = span((t + n * 0.7f) % 2.6f, 1.5f, 2.5f, 0.15f); val s = sin(t * 2.2f + n * 1.7f)
                hip(-1.4f * on, 0f, 0.9f * s); trunk(0.26f * on, 0.05f * s); feet(3.2f); head(-0.05f, 0.15f * s, 0.08f * s); p.hands(4.6f, 10.2f + 0.8f * sin(t * 3f + n), 11.6f, on); p.hand(false, 1.3f + 1.0f * sin(t * 18f), 11.6f, 10.4f, rub); p.hand(true, -1.3f + 1.0f * sin(t * 18f), 10.6f, 10.4f, rub)
                when (id) {
                    // Turned round, for the other side is cold too.
                    Figure.DOT -> { val w = sin(t * 9f); hip(-0.5f, -1.6f, 1.5f * w); trunk(0.34f, 0f, 0.1f * w); p.hands(5.0f, 5.8f, 5.4f); head(0.24f, 0f, 0.16f * w); p[Pose.HIP_TURN] = 0.35f * w }
                    Figure.FITZ -> { sit(); trunk(-0.05f, 0.05f * s); p.hands(5.2f, 8.6f, 11f); val k = sin(t * 5f); p.foot(false, 3f, 0.8f, 6.4f, -0.7f + 0.25f * k, 0.3f); p.foot(true, -3f, 0.8f, 6.4f, -0.7f - 0.25f * k, 0.3f) }
                    else -> {}
                }
            }
            // The kettle over it, a look under the lid of steam, and round it goes.
            // Off the fire, up with it, and it boils. Tea!
            Deed.Kettle -> {
                val low = ramp(t, -0.2f, 0.15f) * (1f - ramp(t, 0.35f, 0.7f)); val up = ramp(t, 0.35f, 0.75f) * (1f - ramp(t, 3.7f, 4.0f)); val s = sin(t * 4.2f) * up; hip(-3.6f * low + 0.3f * up, 0f, 0.6f * s); trunk(0.6f * low - 0.06f * up, 0.05f * s); feet(3.4f, 0f, 0.3f); p[Pose.LONG] = 0.8f * up
                p.hands(5.4f, 7.0f, 9.0f); p.hands(4.4f, 4.6f, 12.4f, low); p.hand(false, 6.2f + 1.0f * s, 29.5f, 3.0f, up); p.hand(true, -6.2f + 1.0f * s, 29.5f, 3.0f, up); head(0.22f * up - 0.2f * low, 0f, 0.10f * s)
                val k = 2.3f * ramp(t, 0.1f, 0.4f) * (1f - ramp(t, 3.95f, 4.25f)); box.put(toys.kettle, Toybox.RIGHT, 6.2f, 5.6f, 0f, 0f, 0f, 0.10f * s, k)
                for (i in 0..2) { val u = (t * 0.7f + i / 3f) % 1f; if (up > 0.9f) box.put(toys.puff, Toybox.RIGHT, 23f + 9f * u + 2.4f * sin(u * 5f + i * 2f), 10f + 24f * u, 1f - i, 0f, 0f, 0f, (0.5f + 0.75f * u) * soft((1f - u) / 0.35f) * soft(u / 0.15f)) }
            }

            // Seven. [n]: 0 is the one who was found, 1 at his left and 2 at his right hold him, the others jump; then they all sit down to tea.
            Deed.Seven -> {
                val down = ramp(t, 2.3f, 2.7f); val hug = span(t, 0.15f, 2.4f, 0.3f); val b = abs(sin(t * 6f)) * hug; val toast = max(span(t, 3.2f, 4.6f, 0.25f), if (t < 6f) 0f else span((t - 6f) % 7f, 0f, 1.6f, 0.25f)); val sip = if (t < 4.6f) 0f else span((t + n * 0.9f) % 3.5f, 0f, 1.1f, 0.25f) * (1f - toast)
                when (n) {
                    0 -> { hip(-0.4f + 0.5f * b); trunk(-0.08f, 0.10f * sin(t * 6f) * hug); feet(2.8f); p[Pose.HOP] = 2.4f * b; p.hands(11.6f, 19f, 3f); p.hands(10.4f, 12.6f, 4.6f, ramp(t, 0.5f, 0.8f)); head(0.28f, 0f, 0.12f * sin(t * 6f)) }
                    1, 2 -> { val s = if (mx < 0f) -1f else 1f; val r = s < 0f; hip(-0.4f + 0.5f * b, 0f, 0f); feet(2.6f); p[Pose.SWING] = -s * 0.20f * hug; trunk(0.10f, 0f, s * 0.4f * hug); p[Pose.HOP] = 2.4f * b; p.hands(7.4f, 9f, 3f); p.hand(!r, s * 6.4f, 12.8f, 8.8f, hug); p.hand(r, s * 11.6f, 14.4f, -0.6f, hug); head(0.06f, s * 0.5f * hug, -s * 0.24f * hug) }
                    else -> { val h = abs(sin(t * 5.6f + n)) * hug; hip(-0.5f + 0.5f * h); trunk(-0.06f); feet(3f); p[Pose.HOP] = 4.2f * h; p[Pose.LONG] = 0.25f * hug; p.hands(8.4f, 9f, 2f); p.hands(10.8f, 20f + 6f * h, 2f, hug); head(0.22f) }
                }
                if (down > 0f) {
                    // Side by side, feet in the air, and up with the cups.
                    val k = sin(t * 2.7f + n); val away = 1f - down
                    hip(-4.4f * down + p[Pose.HIP] * away, -1f * down, 0f); trunk(p[Pose.LEAN] * away - 0.08f * down - 0.10f * sip, 0.05f * sin(t * 1.5f + n * 0.8f) * down, 0f); p.foot(false, 2.8f, 0f, 6.2f * down, (-0.5f + 0.25f * k) * down, 0.25f); p.foot(true, -2.8f, 0f, 6.2f * down, (-0.5f - 0.25f * k) * down, 0.25f); p[Pose.LONG] = max(p[Pose.LONG] * away, 0.25f * toast)
                    p.hand(false, 5.6f, 2.6f, 3.4f, down); p.hand(true, -4.6f, 7.4f, 9.2f, down); p.hand(true, -1.6f, 13.6f, 9.8f, sip); p.hand(true, -8.6f, 22.5f, 4f, toast); head(0.08f + 0.18f * toast + 0.2f * sip, 0.12f * sin(t * 0.9f + n * 2f), 0.05f * k)
                    box.put(toys.cup, Toybox.RIGHT, 0f, 1.6f, 1.6f, -0.7f * sip, 0f, 0f, 0.86f * down)
                }
            }

            // ---- a free climb

            // Hand in hand round the flag, a kick at every other step, and all in to the middle.
            Deed.Ring -> {
                val on = 1f - ramp(t, 3.1f, 3.35f); val a = t * 7.6f + (n and 1) * PI.toFloat(); val s = sin(a); val l = max(0f, s); val r = max(0f, -s)
                hip(-0.7f + 0.5f * abs(s), 0f, 0.8f * s * on); trunk(-0.08f, 0.10f * s * on); p[Pose.HOP] = 2.6f * abs(s); p[Pose.LONG] = 0.2f + 0.1f * (1f - on)
                p.foot(false, 2.6f, 3.6f * l * on, 5.2f * l * on, -0.6f * l * on); p.foot(true, -2.6f, 3.6f * r * on, 5.2f * r * on, -0.6f * r * on); p.hands(14.2f, 13.6f + 1.2f * abs(s), 1.8f, 1f); p.hands(10.4f, 27f, 3f, 1f - on); head(0.22f, 0f, 0.10f * s * on)
            }
            // One, two, and up with her. [n]: 1 and 2 before her, 3 and 4 behind.
            Deed.Toss -> {
                val c = (t - 0.6f) / 0.95f; val f = c - kotlin.math.floor(c); val on = c in 0f..3f; val throwUp = if (on) hump(f - 0.13f, 0f, 0.15f) else 0f; val dip = if (on) max(hump(f, 0f, 0.13f), hump(f - 0.95f, 0.08f, 0.1f)) else if (c < 0f) ramp(t, 0f, 0.4f) * 0.5f else 0f; val end = ramp(t, 3.7f, 3.95f)
                hip(-2.6f * dip + 0.5f * throwUp); trunk(0.20f * dip - 0.06f); feet(3.4f, 0f, 0.3f); p[Pose.LONG] = 0.3f * max(throwUp, end); p[Pose.HOP] = 1.6f * throwUp + 3f * abs(sin((t - 3.7f) * 7f)) * end
                p.hands(4.8f, 13.0f, 10.2f); p.hands(4.8f, 9.6f, 10.6f, dip); p.hands(5.8f, 27.5f, 7f, throwUp); if (on) p.hands(5.4f, 20f, 9.4f, span(f, 0.2f, 0.9f, 0.12f)); p.hands(11f, 26f, 2f, end); head(0.10f + 0.36f * span(f, 0.12f, 0.95f, 0.15f) + 0.2f * end)
            }
            Deed.Tossed -> {
                val c = (t - 0.6f) / 0.95f; val f = c - kotlin.math.floor(c); val on = c in 0f..3f; val k = if (on) c.toInt() else 0; val lie = ramp(t, 0.05f, 0.5f) * (1f - if (k == 2 && on) ramp(f, 0.55f, 0.9f) else if (c >= 3f) 1f else 0f); val fly = if (on) ((f - 0.16f) / 0.80f).coerceIn(0f, 1f) else 0f; val h = 4f * fly * (1f - fly); val high = if (k == 0) 15f else if (k == 1) 24f else 44f
                val over = if (k == 2 && on) ramp(f, 0.22f, 0.88f) else 0f; val star = if (k == 2) h else 0.35f * h; val end = ramp(t, 3.55f, 3.75f)
                p[Pose.SPIN] = -1.42f * lie - (2f * PI.toFloat()) * over; p[Pose.HOP] = 12.5f * lie + high * h - (if (on && f < 0.13f) 2.6f * hump(f, 0f, 0.13f) else 0f) + 4f * abs(sin((t - 3.55f) * 7f)) * end; hip(-0.4f); trunk(-0.05f); p[Pose.LONG] = 0.25f * max(star, end)
                p.hands(10.5f + 2.5f * star, 15f + 7f * star, 1.4f); p.hands(10.8f, 26f, 1.6f, end); p.foot(false, 2.6f + 3.4f * star, 0.4f, 1.2f * lie, 0.4f * star, 0.2f); p.foot(true, -2.6f - 3.4f * star, 0.4f, 1.2f * lie, 0.4f * star, 0.2f); head(0.24f)
            }
            // Cannot look. Looks.
            Deed.Cover -> {
                val peek = if (t > 3.55f) 1f else span((t + 0.55f * n) % 1.9f, 1.2f, 1.85f, 0.1f); val end = ramp(t, 3.6f, 3.9f); val s = sin(t * 29f) * (1f - end)
                hip(-1.7f * (1f - end) + 0.15f * s); trunk(0.20f * (1f - end)); feet(2.8f); p.hand(false, 3.0f, 21.4f, 9.8f); p.hand(true, -3.0f, 21.4f, 9.8f); p.hand(true, -6.6f, 15.6f, 8.6f, peek); head(-0.05f + 0.3f * end); p.hands(11f, 24.5f, 2f, end); p[Pose.LONG] = 0.2f * end; p[Pose.HOP] = 3f * abs(sin((t - 3.6f) * 6.5f)) * end
            }
            // Heads together, three times down, and out with it.
            Deed.Huddle -> {
                val c = (t - 0.55f) / 0.62f; val f = c - kotlin.math.floor(c); val d3 = if (c in 0f..3f) hump(f - 0.1f, 0.12f, 0.24f) else 0f; val out = ramp(t, 2.45f, 2.65f); val near = 1f - out; val h = abs(sin((t - 2.45f) * 5.8f + 0.12f * n)) * out
                hip((-1.4f - 2.4f * d3) * near - 0.6f * out + 0.6f * h); trunk(0.40f * near - 0.10f * out); feet(3f + 0.6f * h); p[Pose.HOP] = 9f * h; p[Pose.SQUASH] = 1f + out * (0.12f * h - 0.06f); p[Pose.LONG] = 0.3f * out
                p.hand(true, -0.8f, 10.8f - 3.4f * d3, 12.6f, near); p.hand(false, 9.6f, 13.6f, 5.2f, near); p.hands(11.2f + 1.4f * sin(t * 12f), 19f + 8.5f * h, 1.6f, out); head(-0.22f * near + 0.30f * out)
            }

            // ---- Hob is found

            // All alone in the snow, knees drawn up, whistling; then he looks up, and cannot believe it.
            Deed.Lost -> {
                val see = ramp(t, Meeting.LOOKS, Meeting.LOOKS + 0.3f); val up = ramp(t, Meeting.HUGS - 0.25f, Meeting.HUGS + 0.1f); val fly = ramp(t, Meeting.LIFT, Meeting.LIFT + 0.25f); val s = sin(t * 4.2f) * see * (1f - up)
                sit(); p[Pose.HIP] = -4.4f * (1f - up); p[Pose.HIP_Z] = -1f * (1f - up); p.foot(false, 2.8f, 0f, 4.6f * (1f - up), -0.2f * (1f - up), 0.2f); p.foot(true, -2.8f, 0f, 4.6f * (1f - up), -0.2f * (1f - up), 0.2f)
                trunk(0.30f * (1f - see) + 0.04f, 0.12f * s + 0.04f * sin(t * 23f) * (1f - see)); p.hands(3.2f, 5.4f, 8.6f); p.hands(6.8f, 6.0f, 5.0f, see); p.hands(10.8f, 15.5f, 4.2f, up); p.hands(9.8f, 27f, 2f, fly); p[Pose.LONG] = 0.2f * fly; head(-0.55f * (1f - see) + 0.34f * see, 0f, 0.14f * s)
            }
            // Stops dead; both mittens to the mouth; then as near as can be, and up with him.
            Deed.Gather -> {
                val oh = 1f - ramp(t, 1.5f, 1.8f); val lift = ramp(t, Meeting.LIFT - 0.1f, Meeting.LIFT + 0.15f); val h = abs(sin((t - Meeting.LIFT) * 9f + n)) * lift
                hip(-1.0f * oh); trunk(0.26f * (1f - lift)); feet(3f); head(-0.14f * (1f - lift) + 0.25f * lift, 0f, 0.10f * sin(t * 2.4f + n)); p.hands(5.2f, 9.4f, 8.6f); p.hands(3.0f, 15.6f, 9.8f, oh); p.hands(8.6f, 25f, 4f, lift); p[Pose.HOP] = 3.0f * h
            }
            // Arms wide, then round him, cheek to cheek, and she does not let go before he flies.
            Deed.Hug -> {
                val wide = ramp(t, 0.15f, 0.4f); val hold = ramp(t, Meeting.HUGS - 0.05f, Meeting.HUGS + 0.2f) * (1f - ramp(t, Meeting.LIFT, Meeting.LIFT + 0.2f)); val lift = ramp(t, Meeting.LIFT, Meeting.LIFT + 0.2f); val s = if (mx < 0f) -1f else 1f; val b = sin(t * 9f)
                hip(-0.4f); trunk(0.05f + 0.16f * hold, 0.10f * b * hold); feet(2.8f); p[Pose.HOP] = 2.4f * abs(b) * wide * (1f - hold); p.hands(3.0f, 15f, 9.6f); p.hands(11.4f, 19f, 3f, wide); p.hands(4.4f, 12.6f, 10.6f, hold); p.hands(6f, 26f, 6f, lift); p[Pose.LONG] = 0.2f * max(hold, lift); head(0.12f * wide + 0.10f * lift, 0f, -s * 0.30f * hold)
            }

            // ---- before the mountain

            // Down to its end, up with it, all of him shaking; it slips; he looks at his mittens, wipes his brow.
            Deed.Lift -> {
                val low = ramp(t, 0f, 0.4f) * (1f - ramp(t, 2.05f, 2.25f)); val u = Crew.up(t); val s = sin(t * 37f) * span(t, 0.6f, 2.0f, 0.1f); val oops = hump(t - 2.05f, 0f, 0.3f); val brow = span(t, 2.6f, 3.5f, 0.2f)
                hip(-3.2f * low + 2.4f * u * low, -1.4f * low, 0.3f * s); trunk(0.70f * low - 0.55f * u * low - 0.35f * oops, 0.05f * s); p.foot(false, 4.0f, 0f, 1.8f * low - 1.5f * oops, 0f, 0.4f); p.foot(true, -4.0f, 0f, -1.6f * low, 0f, 0.4f)
                p.hands(7.6f, 7.6f, 3f); p.hands(3.4f, 2.6f + 7.4f * u + 0.3f * s, 11.4f, low); p.hands(11.6f, 19f, 2f, oops); p.hand(true, -3f + 4f * sin(t * 7f), 24.5f, 8.6f, brow); head(-0.10f * low + 0.35f * u - 0.1f * brow, 0.05f * s, 0f)
            }
            // Heels in, hand over hand.
            Deed.Pitch -> {
                val a = sin(t * 13f + n); hip(-1.6f, -2.2f); trunk(-0.34f + 0.10f * a, 0.05f * a); p.foot(false, 3.2f, 0f, 3.6f, -0.25f, 0.2f); p.foot(true, -3.0f, 0f, 0.6f, 0f, 0.2f)
                p.hand(false, 2.0f, 13.0f, 9.6f - 2.6f * a); p.hand(true, -2.0f, 11.0f, 9.6f + 2.6f * a); head(0.10f)
            }
            else -> {}
        }
    }

    fun face(d: Deed, t: Float, n: Int): Face = when (d) {
        Deed.Fetch -> if (t < 0.8f) Face.Effort else Face.Joy
        Deed.Marvel -> if (id == Figure.EVAN && t < 1.5f) Face.Worry else if (t < 1.4f) Face.Open else Face.Joy
        Deed.Touch -> if (t < 1.15f) Face.Open else if (t < 1.8f) Face.Fright else if (t < 2.9f) Face.Effort else Face.Worry
        Deed.Round -> if (t > 1.55f + 0.22f * n && t < 2.85f + 0.22f * n) Face.Effort else if (t < 1.2f) Face.Open else Face.Worry
        Deed.Pair -> if (n == 1 && t < 0.7f) Face.Effort else if (t < 1.2f) Face.Open else Face.Joy
        Deed.Clap -> if (t < 1.4f) Face.Open else Face.Joy
        Deed.Pass, Deed.Bow -> if (d == Deed.Bow && t % 2.7f > 1.4f || id == Figure.ADA && d == Deed.Pass && t > 3.4f) (if (id == Figure.ADA && t > 3.0f) Face.Open else Face.Blink) else Face.Worry
        Deed.Heave -> if (t in 1.95f..3.5f) Face.Joy else Face.Effort
        Deed.Lookout -> if (id == Figure.EVAN) Face.Worry else if (id == Figure.DOT && t > 1.9f) Face.Joy else Face.Open
        Deed.Cover -> if (t > 3.55f) Face.Joy else Face.Fright
        Deed.Toss -> if (t > 3.6f) Face.Joy else Face.Effort
        Deed.Huddle -> if (t < 2.4f) Face.Effort else Face.Joy
        Deed.Lost -> if (t < Meeting.LOOKS) Face.Worry else if (t < Meeting.HUGS - 0.2f) Face.Open else Face.Joy
        Deed.Lift -> if (t < 2.05f) Face.Effort else if (t < 2.6f) Face.Fright else Face.Open
        Deed.Pitch -> Face.Effort
        Deed.Gather -> if (t < 0.9f) Face.Fright else Face.Joy
        else -> Face.Joy
    }
}
