package com.jamesashley.expedition.figure

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * The poses for the small stories of single expeditions ([Tales]): the zip line's first and last, the ice, the basket. Every one is a shape of the whole
 * body, for a climber is some thirty pixels high. ([mx], [mz]) is what it is about, in the climber's own frame: a pole, a hole, the player. No allocation. Main thread only.
 */
internal class Plays(rig: Rig, p: Pose, box: Toybox) : Poser(rig, p, box) {
    /** Whose cuff it is. */
    private val me = rig.id.coerceIn(0, 5)
    private val pack = rig.part("pack")
    /** Rounds a sine off at its ends, so that it stays there for a moment. */
    private fun held(s: Float) = soft(s * 1.9f)
    fun pose(d: Deed, t: Float, n: Int, mx: Float, mz: Float) {
        when (d) {
            // Hands on her knees, all the way over; then she cannot wait.
            Deed.Down -> { val low = span(t, 0f, 1.7f, 0.22f); val h = abs(sin((t - 1.7f) * 7f)) * ramp(t, 1.7f, 1.9f); val w = sin(t * 14f)
                hip(-1.4f * low, -2.2f * low); trunk(0.95f * low - 0.05f); feet(3f); p.hands(9f, 10f + 6f * h, 3f); p.hands(4.2f, 5.6f, 6.4f, low)
                p.hand(true, -5f + w, 4.5f, 12.5f, ramp(t, 1.7f, 2f)); p[Pose.HOP] = 6f * h; head(-0.55f * low - 0.1f, 0.3f * sin(t * 5f) * low) }
            // Shoulder to his back, boots digging in.
            Deed.Push -> { val a = t * 8f; val s = sin(a); hip(-1.8f, 0.8f); trunk(0.68f, 0.05f * s); p.foot(false, 2.8f, max(0f, cos(a)) * 1.4f, 3.6f * s - 1.4f, 0.3f, 0.1f); p.foot(true, -2.8f, max(0f, -cos(a)) * 1.4f, -3.6f * s - 1.4f, 0.3f, 0.1f)
                p.hands(3.4f, 11.6f, 13.6f); head(0.05f) }
            // Leans back on it with both heels in the snow.
            Deed.Pushed -> { val s = sin(t * 17f); hip(-2.6f, -3.2f); trunk(-0.52f, 0.06f * s); p.foot(false, 3.2f, 0.4f, 5.4f, -0.6f, 0.1f); p.foot(true, -3.2f, 0.4f, 5.4f, -0.6f, 0.1f)
                p.hand(false, 11.8f, 15f + 5f * s, 3f); p.hand(true, -11.8f, 15f - 5f * s, 3f); head(-0.1f, 0.35f * sin(t * 6f)) }
            // At the very edge: both arms going round.
            Deed.Brink -> { val a = t * 19f; val s = sin(t * 8f); hip(-0.6f, -1f); trunk(0.34f + 0.24f * s); p.foot(false, 2.6f, 0f, 0.6f, 0.35f); p.foot(true, -2.6f, 0f, 0.6f, 0.35f)
                p.hand(false, 11.5f, 17f + 8f * sin(a), 7f * cos(a)); p.hand(true, -11.5f, 17f + 8f * sin(a + 0.6f), 7f * cos(a + 0.6f)); p[Pose.LONG] = 0.2f; head(-0.45f) }
            // Both arms and a leg round the pole, and the eyes shut; now and then one look.
            Deed.Post -> { val s = sin(t * 27f); val peek = span(t % 3.4f, 2.4f, 3.1f, 0.12f); val to = atan2(mx, mz).coerceIn(-1.15f, 1.15f)
                hip(-1.2f + 0.10f * s, 1.6f); trunk(0.12f, 0.03f * s); p.foot(false, 1.6f, 0f, 3.2f, 0f, 0.2f); p.foot(true, -1.5f, 3.2f, 6.6f, 0.2f, -0.5f)
                p.hand(false, -1.8f, 15.6f, 9.0f); p.hand(true, 1.8f, 11.4f, 9.0f); head(-0.12f + 0.10f * peek, to, 0.22f * (1f - peek)) }
            // Both mittens out to the side: what can one do.
            Deed.Shrug -> { val k = span(t, 0f, 1.5f, 0.16f); hip(0.6f * k); trunk(-0.10f * k, 0f); feet(4.0f, 0f, 0.45f); p[Pose.LONG] = 1.1f * k; p.hands(20.5f, 21.5f, 3.0f, k); head(0.10f * k, 0f, 0.50f * k) }
            // One boot up, and down on the ice with all she has.
            Deed.Stamp -> { val up = ramp(t, 0f, 0.24f) * (1f - ramp(t, 0.38f, 0.45f)); val hit = hump(t - 0.50f, 0f, 0.15f); hip(-0.2f + 1.2f * up - 3f * hit, 0f, 1.6f * up); trunk(-0.26f * up + 0.34f * hit, 0.22f * up); p.foot(false, 3.2f, 0f, 0f, 0f, 0.3f); p.foot(true, -3.6f, 12.5f * up, 5.5f * up + 1f, 0.1f)
                p[Pose.LONG] = 0.9f; p.hands(15f, 12f + 12f * up, 1.5f); head(-0.25f); box.strokes.puff(t - 0.46f, -9f, 2f, 1f, 1.1f); box.strokes.puff(t - 0.50f, 9f, 2f, -1f, 1.1f) }
            // Down on all fours, an ear on the ice and everything else in the air.
            Deed.Ear -> { val s = sin(t * 2.4f); hip(0.8f, -5.6f); trunk(1.86f, 0f); p.foot(false, 4.4f, 0f, -5.0f, 0.5f); p.foot(true, -4.4f, 0f, -5.0f, 0.5f); p[Pose.LONG] = 0.8f; p.hand(false, 12.4f, 0.8f, 5.0f); p.hand(true, -13.5f, 11f + 0.8f * s, 6.0f)
                head(-0.55f, atan2(mx, mz).coerceIn(-0.9f, 0.9f), 0.95f); box.strokes.wave(span(t % 1.1f, 0.15f, 0.95f, 0.12f), -16f, 5f, -1f) }
            // Up again as if stung, and there it is: the whole arm at the crack.
            Deed.Alarm -> { val h = hump(t - 0.18f, 0.03f, 0.2f); val wild = span(t, 0.05f, 0.75f, 0.1f); val a = atan2(mx, mz).coerceIn(-1.4f, 1.4f); val r = a < 0f; val jab = 1.8f * abs(sin(t * 9f)); val e = if (abs(a) < 0.6f) (if (r) -0.6f else 0.6f) else a; p[Pose.HOP] = 11f * h; p[Pose.LONG] = 1.1f; hip(-0.8f); trunk(0.10f, if (r) 0.16f else -0.16f, 0.4f * a); feet(3.8f + 2f * h)
                p.hand(r, sin(e) * (18f + jab), 7.0f, cos(e) * (18f + jab)); p.hand(!r, if (r) 11f else -11f, 27f + 2.4f * sin(t * 15f), 1f); p.hand(r, if (r) -11f else 11f, 27f - 2.4f * sin(t * 15f), 1f, wild); head(-0.10f, 0.3f * a) }
            // Over the rim after it, mittens to the cheeks.
            Deed.Gape -> { val k = ramp(t, 0f, 0.25f); val y = rig.headHalf / rig.size + 0.4f; hip(-1.2f * k); trunk(0.36f * k); feet(3f); p.hands(y, 17.4f, 6.8f, k); head(-0.30f * k) }
            // Across the brow, and all the air out.
            Deed.Phew -> { val k = ramp(t, 0.1f, 0.3f); val off = ramp(t, 0.75f, 0.95f); val w = sin(t * 9f) * (1f - off); hip(-2.2f * k); trunk(-0.12f + 0.20f * k * (1f - off), 0.12f * k); feet(4.2f, 0f, 0.4f); p[Pose.LONG] = 0.9f; p.hand(true, -3f + 9f * w - 15f * off, 27.0f - 9f * off, 8.6f - 5f * off, k * (1f - ramp(t, 1.7f, 1.95f))); p.hand(false, 12.4f, 8.2f, 0.6f)
                box.strokes.sweat(t); box.strokes.puff(t - 0.80f, if (n % 2 == 0) 17f else -17f, 20f, if (n % 2 == 0) 1f else -1f, 1.2f); head(-0.14f * k + 0.3f * off, atan2(mx, mz).coerceIn(-0.8f, 0.8f) * ramp(t, 1.7f, 2.0f)) }
            Deed.King -> king(t)
            // Under it with both hands: once, twice; it does not even wobble.
            Deed.Heft -> { val on = span(t, 0.15f, 2.1f, 0.2f); val pull = (hump(t - 0.75f, 0.12f, 0.3f) + hump(t - 1.55f, 0.12f, 0.3f)) * on; val s = sin(t * 38f) * pull; val brow = ramp(t, 2.15f, 2.4f)
                hip(-3.4f * on + 1.5f * pull, -2f * on); trunk(0.82f * on - 0.42f * pull - 0.12f * brow, 0.05f * s); feet(3.8f, 0f, 0.35f); p.hands(6.4f, 4.6f + 2.2f * pull + 0.3f * s, 11f, on); p.hand(true, 4f * sin(t * 7f), 27.6f, 9f, brow); head(-0.05f + 0.3f * pull) }
            // On the knees at the rim, and after it with both arms, hand over hand.
            Deed.Reach -> { val a = t * 6.5f + n * 1.4f; val s = sin(a); hip(-4.0f, -1f); trunk(1.02f, 0.08f * s); p.foot(false, 3f, 0f, -4.8f, 0.7f); p.foot(true, -4f, 8f + 1.6f * s, -11f, 1.2f); p[Pose.LONG] = 0.9f
                p.hand(false, 3.6f, -1.4f + 3.6f * s, 14f); p.hand(true, -3.6f, -1.4f - 3.6f * s, 14f); head(-0.25f) }
            // It goes down again: nobody can look.
            Deed.Eek -> { val s = sin(t * 29f + n); val peek = span((t + 0.4f * n) % 1.7f, 1.1f, 1.6f, 0.1f); hip(-2.6f + 0.2f * s); trunk(0.26f, 0.03f * s); feet(2.6f); p.hand(false, 3.0f, 19.8f, 9.8f); p.hand(true, -3.0f, 19.8f, 9.8f); p.hand(true, -6.8f, 14.4f, 8.6f, peek); head(-0.05f) }
            // From below: on their toes, both mittens under it.
            Deed.Shove -> { val s = sin(t * 11f + n); hip(0.3f, 0.6f); trunk(0.10f, 0.05f * s); p.foot(false, 3.2f, 0f, 1.8f, 0.5f); p.foot(true, -3.2f, 0f, -2.4f, 0.6f); p[Pose.LONG] = 0.3f; p.hands(5.4f, 25.4f + 1.2f * s, 5.4f); head(0.45f) }
            // A mitten over the eyes: how far is it?
            Deed.Shade -> { val s = sin(t * 1.4f + n); hip(-0.3f, -0.6f); trunk(-0.20f, 0.05f * s); feet(3.2f); p.hand(true, -4.6f, 24.0f, 8.4f); p.hand(false, 8.2f, 7.6f, 1.6f); head(0.62f, 0.1f * s) }
            Deed.Await -> { val s = sin(t * 3f); hip(-0.8f, 0f, 0.4f * s); trunk(0.10f); feet(3f); p.hands(8.8f, 9.4f, 2.4f); head(0.05f) }
            // Both mittens, high up, and a hop: made it.
            Deed.Clasp -> { val h = hump(t - 0.36f, 0.12f, 0.24f) + hump(t - 0.86f, 0.05f, 0.18f); p[Pose.HOP] = 8.5f * h; p[Pose.LONG] = 0.9f * h; hip(-0.8f + 0.8f * h); trunk(0.02f); feet(2.8f + 2f * h); p.hands(6.4f, 12f + 18.5f * h, 5f + 1f * h); head(0.22f * h); box.strokes.joy(span(t, 0.26f, 0.66f, 0.10f), 8.5f) }
            Deed.Mine -> mine(t, n)
            // From one to the other, and then he cannot watch.
            Deed.Between -> { val k = ramp(t, 2.6f, 2.9f); val s = if (sin(t * 4.6f) > 0f) 1f else -1f; val go = s * soft(abs(sin(t * 4.6f)) * 2.5f); hip(-0.8f); trunk(0.05f + 0.10f * k); feet(3f); p.hands(8.8f, 8.2f, 2f); p.hand(true, -1.2f, 20.4f, 10.0f, k); head(0.05f - 0.15f * k, 0.95f * go * (1f - k), 0.16f * k) }
            Deed.Warmth -> { val s = sin(t * 8f + n); val shake = 0.35f * sin(t * 37f) * (1f - ramp(t, 0.8f, 1.6f)); hip(-2.8f, -1.2f, shake); trunk(0.10f, 0.04f * sin(t * 1.7f)); feet(3.6f); p[Pose.LONG] = 0.9f; p.hand(false, 4.6f, 15.8f + 0.8f * s, 13.4f); p.hand(true, -4.6f, 15.8f - 0.8f * s, 13.4f); head(0.10f, 0f, 0.14f * sin(t * 1.7f + n)); box.strokes.shiver(1f - ramp(t, 0.7f, 1.2f), t) }
            Deed.Leap -> { val h = abs(sin(t * 6.6f)); p[Pose.HOP] = 8f * h; p[Pose.LONG] = 0.35f; hip(-1f + h); trunk(-0.06f, 0.10f * sin(t * 6.6f)); feet(2.8f + 1.6f * h); p.hand(false, 6.8f + sin(t * 17f), 26.5f, 4f); p.hand(true, -6.8f + sin(t * 15f), 26.5f, 4f); head(0.42f) }
            // Back over the head and away with it.
            Deed.Fling, Deed.Lob -> { val k = ramp(t, 0.05f, 0.25f) * (1f - ramp(t, 0.30f, 0.42f)); val gone = ramp(t, 0.30f, 0.42f); hip(-0.6f); trunk(-0.22f * k + 0.26f * gone, 0f, -0.3f * k + 0.3f * gone); p.foot(false, 3f, 0f, 3.2f, 0f, 0.1f); p.foot(true, -3f, 0f, -2f, 0.2f, 0.2f); p[Pose.LONG] = 0.25f; p.hand(true, -7f + 3f * gone, 25.5f - 4f * gone, -4f * k + 13f * gone); p.hand(false, 9f, 14f, 4f); head(0.2f) }
            Deed.Laugh -> { val s = sin(t * 15f + n); hip(-1.6f + 0.35f * s, -0.6f); trunk(0.34f + 0.05f * s); feet(3.2f); p.hands(4.2f, 9.6f, 7.0f); head(0.05f + 0.10f * s, 0f, 0.10f * sin(t * 3f + n)) }
            Deed.Hooray -> { val h = abs(sin(t * 7f)); p[Pose.HOP] = 7f * h; p[Pose.LONG] = 0.3f; hip(-0.5f + 0.5f * h); trunk(-0.08f); feet(3f + h); p.hands(11.6f, 18f + 8f * h, 1.5f); head(0.25f) }
            // Two Left. Nothing to see here: the arm is behind the back, the other one waves it off.
            Deed.Hide -> { val s = sin(t * 2.1f); hip(-0.4f); trunk(-0.10f, 0.04f * s); feet(3f); p.hand(true, -3.0f, 9.4f, -7.4f); p.hand(false, 8.4f, 9f, 3f); head(0.10f, 0.55f * held(s) - 0.55f * held(-s), 0.08f) }
            Deed.Peek -> { val k = ramp(t, 0f, 0.3f); val s = if (mx < 0f) -1f else 1f; hip(-1.2f * k, 0f, s * 1.8f * k); trunk(0.30f * k, -s * 0.42f * k); feet(3.8f); p.hands(5.0f, 8.4f, 5.4f); head(-0.10f * k, 0f, -s * 0.30f * k) }
            // Holds the yarn before the chest, a small tug every second; over there, and to the player.
            Deed.Tug -> { val c = (t + 0.35f * n) % 1.3f; val g = hump(c - 0.45f, 0.10f, 0.22f); val over = atan2(mx, mz).coerceIn(-1.5f, 1.5f); val look = span(t % 2.6f, 0.1f, 1.5f, 0.2f); hip(-0.7f - 0.9f * g, -0.8f * g); trunk(0.04f - 0.22f * g, 0f, 0.35f * over); p.foot(false, 3.2f, 0f, 2.2f, 0f, 0.2f); p.foot(true, -3.2f, 0f, -1.4f, 0.1f, 0.2f)
                p.hand(true, -1.8f + 4f * sin(over), 13.0f + 2.2f * g, 9.2f - 3.0f * g); p.hand(false, 2.6f + 4f * sin(over), 12.0f + 2.2f * g, 8.0f - 3.0f * g); head(0.06f, 0.9f * over * look, 0.12f * (1f - look)) }
            // Off both feet, again and again, and both arms at that ledge.
            Deed.Hop -> { val h = abs(sin(t * 7.6f)); val r = mx < 0f; val e = if (r) -1f else 1f; val up = ramp(t, 0f, 0.12f); p[Pose.HOP] = 9.5f * h * up; p[Pose.LONG] = 0.5f * up; hip(-0.8f + 0.8f * h); trunk(-0.06f, -e * 0.10f * up); feet(3f + 1.4f * h); p.hand(!r, -e * 11f, 20f + 7f * h, 1.5f); p.hand(r, e * 15f, 22f + 5f * h, 4f, up); head(0.18f, e * 0.35f) }
            // Everything hangs: arms, head, and the knees with them.
            Deed.Sink -> { val k = ramp(t, 0f, 0.35f); hip(-2.2f * k, 0.4f * k); trunk(0.36f * k); feet(2.6f); p[Pose.LONG] = 0.35f * k; p.hands(7.0f, 8f - 4.6f * k, 1.4f + 3.6f * k); head(-0.42f * k, 0f, 0.10f * sin(t * 1.6f) * k) }
            Deed.Fit -> { val s = if (mx < 0f) -1f else 1f; val k = ramp(t, 0f, 0.3f)
                if (n == 0) { val turn = sin(t * 3.4f); hip(-0.9f); trunk(0.16f, -s * 0.10f); feet(3f); p.hand(s < 0f, s * 8.6f, 12.4f, 8.2f, k); p.hand(s > 0f, s * 4.6f, 14.0f + 0.8f * turn, 9.8f, k); box.put(toys.woolBall, if (s > 0f) Toybox.RIGHT else Toybox.LEFT, 0f, 1.8f, 2.8f, 0.25f * turn, 0f, 0.6f * turn, 4.4f * k); head(-0.24f, s * 0.30f, 0.12f * turn) }
                // It is right, he nods: twice, so that it is seen.
                else { val nod = sin((t - 0.95f) * 12.5f) * span(t, 0.95f, 1.95f, 0.15f); hip(-0.5f); trunk(0.06f + 0.05f * nod, -s * 0.05f); feet(3f); p.hand(true, s * 6.4f, 13.4f, 9.6f, k); p.hand(false, 8.0f, 8f, 2f); head(-0.10f - 0.32f * nod, s * 0.35f) } }
            Deed.Stitch -> { val c = sin(t * 17f); val grows = ramp(t, 0.1f, 2.1f); hip(-0.9f, 0f, 0.4f * sin(t * 2f)); trunk(0.10f, 0.05f * sin(t * 2f)); feet(3f); head(-0.36f, 0f, 0.10f * sin(t * 2f)); p.hand(false, 4.2f, 11.6f + 0.9f * c, 9.6f); p.hand(true, -4.2f, 11.6f - 0.9f * c, 9.6f)
                box.put(toys.needle, Toybox.LEFT, -3.6f, -1.2f, 1.6f, 0.15f, 0f, -0.95f); box.put(toys.needle, Toybox.RIGHT, 3.6f, -1.2f, 1.6f, 0.15f, 0f, 0.95f); box.put(toys.knit, Toybox.NONE, 0f, 12.4f, 12.0f, 0f, 0.08f * c, 0.06f * sin(t * 4f), 1f, 0.25f + 0.75f * grows) }
            // On with it: three pulls at the cuff, and every one goes through all of him.
            Deed.Don -> { val g = hump(t % 0.62f - 0.30f, 0.10f, 0.16f); hip(-1.1f - 0.6f * g); trunk(0.16f - 0.20f * g, 0.05f, 0.20f * g); feet(3.6f); p.hand(true, -2.6f, 13.6f + 1.8f * g, 10.0f); p.hand(false, 0.6f - 0.6f * g, 11.8f - 1.6f * g, 9.6f - 3.2f * g); head(-0.26f + 0.12f * g, -0.10f)
                box.put(toys.spare, Toybox.RIGHT, 0f, 3.4f - 2.8f * ramp(t, 0f, 1.7f), 0.4f, 0f, 0f, 0.10f * g, 0.72f) }
            // Up before the face, this side and that side.
            Deed.Look -> { val k = ramp(t, 0f, 0.25f); val s = sin(t * 4.2f); hip(-0.3f); trunk(-0.05f); feet(3f); p.hand(true, -6.6f + 0.8f * s, 19.5f, 9.6f, k); p.hand(false, 8.2f, 8f, 2f); head(0.02f, -0.38f * k, 0.12f * s) }
            Deed.Thumb -> { val k = ramp(t, 0f, 0.22f); val pop = hump(t - 0.26f, 0.08f, 0.2f); val h = n * hump(t - 1.75f, 0.2f, 0.5f); hip(0.3f * k + 0.8f * pop); trunk(-0.12f * k, 0.06f * k, -0.20f * k); feet(3.4f); p[Pose.LONG] = 0.45f * k; p.hand(true, -10.8f - 0.8f * h, 18.2f + 2f * pop, 11.5f, k); p.hand(false, 8.6f, 8.6f, 1.4f); head(0.14f * k, -0.10f - 0.35f * h, 0.12f * k) }
            // Both mittens at the other's wrist, and over with it.
            Deed.Turn -> { val s = if (mx < 0f) -1f else 1f; val on = ramp(t, 0f, 0.25f); val r = ramp(t, 0.35f, 0.95f); hip(-0.6f); trunk(0.14f * on, -s * 0.14f * on); feet(3.2f); p[Pose.LONG] = 0.35f * on; p.hand(s < 0f, s * 11.0f, 17.2f + 3.4f * r, 8.4f, on); p.hand(s > 0f, s * 7.6f, 20.6f - 3.4f * r, 9.4f, on); head(0.06f, s * 0.50f * on, -s * 0.10f) }
            // One shoulder has nothing on it any more: down it goes on that side, an arm up for balance.
            Deed.Snap -> { val k = ramp(t, 0.10f, 0.34f); val j = hump(t - 0.20f, 0.08f, 0.35f); hip(-1.0f * k - 1.6f * j, 0f, 1.0f * k); trunk(-0.12f * k, 0.24f * k + 0.10f * j); feet(4.0f); p[Pose.LONG] = 0.3f * j; p.hand(false, 6.5f, 18.5f, 4.5f, k); p.hand(true, -12.5f, 15f + 10f * j, 2.5f, k); head(-0.06f, 0.45f * k, 0.14f * k)
                box.lend(pack, Toybox.NONE, 9.5f, 9.5f, -5.5f, 0f, -0.75f, k) }
            Deed.Stuff -> { val low = span(t, 0f, 0.62f, 0.26f); val up = ramp(t, 0.55f, 1.10f); val s = if (t > 1.15f) hump((t - 1.15f) % 0.38f - 0.14f, 0.10f, 0.14f) * (1f - ramp(t, 2.25f, 2.4f)) else 0f; val y = 5.5f + 21.5f * up - 2.4f * s; val z = 11.5f - 13.5f * up + 11f * up * (1f - up)
                hip(-1.0f - 3.2f * low - 1.4f * s, -1.8f * low); trunk(0.62f * low - 0.16f * up, 0.10f * s); feet(3.8f); p[Pose.LONG] = 0.45f * up; p.hands(5.2f, y, z, ramp(t, 0f, 0.25f)); head(-0.30f * low - 0.10f * up, 0.12f * s)
                if (t > TAKES) box.put(toys.bedroll, Toybox.NONE, 0f, y + 0.6f, z + 0.8f, 0f, 0f, 0f, 1f - ramp(t, 1.5f, 2.2f)) }
            // On the ground with it, the pack beside him on the side where nobody is; the thread goes up as far as an arm can.
            Deed.Sew -> { val s = if (mx < 0f) -1f else 1f; val c = t % 0.95f; val out = ramp(c, 0.12f, 0.45f) * (1f - ramp(c, 0.62f, 0.90f)); sit(); trunk(0.20f - 0.10f * out); p[Pose.LONG] = 0.35f * out; p.hand(s > 0f, -s * 4.6f, 9.6f, 9.6f); p.hand(s < 0f, s * (1.6f + 7.4f * out), 10.6f + 12.5f * out, 11.2f - 3.2f * out); head(-0.36f + 0.34f * out, s * 0.20f * out)
                box.lend(pack, Toybox.NONE, -s * 13.0f, 7.0f, -5.0f, 0f, 0f, 1f); box.put(toys.band, Toybox.NONE, 0f, 9.2f, 10.8f, -0.35f, 0f, 0.10f * out); box.put(toys.darn, if (s < 0f) Toybox.RIGHT else Toybox.LEFT, 0f, -0.5f, 2.6f, 0f, 0f, s * (0.5f + 0.7f * out), 0.62f) }
            // Under it, up with it, and then it has him: left, right, left. It holds, and so does he.
            Deed.Hoist -> { val s = if (mx < 0f) -1f else 1f; val low = 1f - ramp(t, 0.40f, 0.95f); val up = ramp(t, 0.45f, 1.05f); val w = sin((t - 1.05f) * 5.6f) * span(t, 1.05f, 2.75f, 0.25f) * (1f - 0.45f * ramp(t, 1.6f, 2.7f)); val firm = ramp(t, 2.75f, 3.0f); val l = max(0f, w); val r = max(0f, -w)
                hip(-1.2f - 2.6f * low + 1.4f * firm, 0f, 2.6f * w); trunk(0.10f + 0.34f * low - 0.22f * firm, -0.34f * w); p.foot(false, 4.0f, 3.4f * r, 0f, 0f, 0.25f); p.foot(true, -4.0f, 3.4f * l, 0f, 0f, 0.25f)
                p.hand(true, -5.5f, 18.0f - 6f * low, 6.0f, 1f - firm); p.hand(false, 5.5f, 18.0f - 6f * low, 6.0f, 1f - firm); p.hands(9.4f, 10.5f, 2.4f, firm); head(-0.10f - 0.10f * low + 0.24f * firm, -0.25f * w, 0.18f * w)
                if (up < 1f) box.lend(pack, Toybox.NONE, -s * 13.0f * (1f - up), 7.0f + 9f * up, -5.0f - 2f * up, 0f, 0f, 1f - up) }
            Deed.Give -> { val s = if (mx < 0f) -1f else 1f; val r = s < 0f
                if (n == 0) { val k = ramp(t, 0.10f, 0.45f); val b = 0.6f * sin(t * 5f); hip(-0.6f); trunk(0.12f * k, -s * 0.12f * k); feet(3.4f); p[Pose.LONG] = 0.3f * k; p.hand(r, s * 10.6f, 13.0f + b, 8.6f, k); p.hand(!r, -s * 6.5f, 18.5f, 4.5f, k); head(-0.10f, s * 0.45f * k, s * 0.10f); box.put(toys.spoon, if (r) Toybox.RIGHT else Toybox.LEFT, 0f, 1.6f, 1.2f, 0f, 0f, -s * 0.25f, k * (1f - ramp(t, 1.0f, 1.1f))) }
                // Held tight, then slowly over: the arms go, he stays.
                else { val g = ramp(t, 0.65f, 1.15f); val hug = 1f - g; hip(-0.5f - 0.6f * g); trunk(-0.06f + 0.18f * g, -s * 0.16f * g, 0.14f * sin(t * 7f) * hug); feet(3.6f); p[Pose.LONG] = 0.35f * g; val x = s * 6.0f * g; p.hand(false, x + 5.6f, 13.2f, 9.4f + 1.6f * g); p.hand(true, x - 5.6f, 13.2f, 9.4f + 1.6f * g); head(-0.22f * hug - 0.06f, s * 0.42f * g, 0.16f * hug); box.put(toys.bedroll, Toybox.NONE, x, 13.8f, 11.4f + 1.6f * g, 0f, 0f, 0f, ramp(t, 0f, 0.2f)) } }
            Deed.Want -> { val s = if (mx < 0f) -1f else 1f; val h = abs(sin(t * 5.4f)); val k = ramp(t, 0f, 0.2f); p[Pose.HOP] = 2.4f * h * k; p[Pose.LONG] = 0.55f * k; hip(-0.8f + 0.6f * h); trunk(0.10f * k, -s * 0.08f * k); feet(3f); p.hand(true, s * 4.5f - 5.0f, 17.5f + 1.6f * h, 11.0f, k); p.hand(false, s * 4.5f + 5.0f, 17.5f + 1.6f * h, 11.0f, k); head(0.16f * k, s * 0.35f * k, 0.08f * sin(t * 2.7f))
                if (n == 1) box.put(toys.spoon, if (s < 0f) Toybox.LEFT else Toybox.RIGHT, 0f, 1.8f, 0.8f) }
            Deed.Rest -> { val down = ramp(t, 0f, 0.35f); val b = sin(t * 2.1f); p[Pose.HIP] = -4.4f * down + 0.7f * hump(t - 0.42f, 0.06f, 0.2f); p[Pose.HIP_Z] = -1f * down; p.foot(false, 3.4f, 0f, 6.2f * down, -0.5f * down, 0.4f); p.foot(true, -3.4f, 0f, 6.2f * down, -0.5f * down, 0.4f); trunk(-0.10f - 0.05f * b, 0.03f * b); p.hands(5.2f, 8.4f + 0.5f * b, 7.4f, down); head(0.10f + 0.06f * b, 0.22f * sin(t * 0.9f)) }
            Deed.Perch -> { val k = ramp(t, 0f, 0.3f); val s = sin(t * 5.2f); p[Pose.HOP] = 4.2f * k + 3f * arc(t / 0.3f); hip(-3.0f * k, -0.6f * k); trunk(-0.05f, 0.07f * sin(t * 2.6f)); p.foot(false, 3.0f, 3.0f * k + 1.2f * s * k, 5.8f * k, -0.45f * k, 0.25f); p.foot(true, -3.0f, 3.0f * k - 1.2f * s * k, 5.8f * k, -0.45f * k, 0.25f); p.hands(8.0f, 8.6f, 1.6f); head(0.10f, 0.25f * sin(t * 1.3f), 0.10f * sin(t * 2.6f)); box.put(toys.bedroll, Toybox.NONE, 0f, 4.3f, -0.8f, 0f, 0f, 0f, 1.1f * k) }
            // He looks at them, puts them behind him, brings them back, claps them once, and looks at them.
            Deed.Idle -> { val c = t % 4.4f; val see = span(c, 0f, 1.5f, 0.25f); val back = span(c, 1.55f, 2.6f, 0.22f); val clap = span(c, 2.7f, 3.9f, 0.2f); val o = abs(cos((c - 2.7f) * 5.2f)); hip(-0.4f); trunk(0.10f * see - 0.12f * back, 0.05f * sin(t * 1.4f)); feet(3.6f)
                p.hands(8.6f, 8f, 2f); p.hands(6.0f, 14.0f + 0.8f * sin(c * 5f), 10.2f, see); p.hands(5.0f, 9.0f, -5.5f, back); p.hands(1.8f + 5.5f * o, 13.0f, 10.0f, clap); head(-0.34f * see + 0.16f * back - 0.10f * clap, 0.35f * sin(t * 1.4f) * (1f - see), 0.12f * see) }
            // The Page. The nose in the book; whoever wants something sees a mitten, and she has not looked up.
            Deed.Write -> { val no = n * span(t, 1.7f, 3.2f, 0.16f); val w = sin(t * 19f) * (1f - no); val s = sin(t * 1.3f); hip(-0.8f); trunk(0.15f, 0.03f * s); feet(3f); p[Pose.LONG] = 0.35f * no; p.hand(false, 4.6f, 10.6f, 9.8f); p.hand(true, -2.2f + 1.5f * w + 0.9f * s, 14.6f, 11.2f); p.hand(true, -10.6f, 25.0f + 0.6f * sin(t * 9f), 5.0f, no); head(-0.44f, 0f, 0.07f * s)
                box.put(toys.book, Toybox.NONE, 0.8f, 11.0f, 11.2f, -0.62f, 0f, 0f, 1.1f); box.put(toys.pencil, Toybox.RIGHT, 0f, 3.2f, 0.8f, -0.35f, 0f, 0.35f, 0.72f) }
            Deed.Proffer -> { val s = if (mx < 0f) -1f else 1f; val r = s < 0f; val k = ramp(t, 0f, 0.3f); val up = n * ramp(t, 1.0f, 1.35f); val b = 0.5f * sin(t * 4.6f); hip(-0.6f - 0.4f * up, 0f, s * 1.4f * up); trunk(0.12f * k, -s * (0.10f + 0.14f * up) * k); feet(3.6f); p[Pose.LONG] = (0.3f + 0.35f * up) * k
                p.hand(r, s * (11.0f + 2.8f * up), 13.4f + 5.4f * up + b, 9.0f, k); p.hand(!r, -s * 8.4f, 8f, 2f); head(0.02f, s * 0.42f * k, s * 0.12f * up); box.put(toys.cup, if (r) Toybox.RIGHT else Toybox.LEFT, 0f, 2.6f, 1.0f, 0f, 0f, 0f, 1.45f * k); box.strokes.puff(t % 1.5f, -s * 12f, 21f + 5f * up, 0.2f, 0.45f) }
            // One at a time, a jab of the pencil for each, from one side to the other; and herself.
            Deed.Tally -> { val q = t / TICKS; val i = q.toInt().coerceIn(0, 5); val f = if (i < 5) q - i else 1f; val jab = if (q < 5f) hump(f - 0.45f, 0.12f, 0.35f) else 0f; val a = -1.0f + 0.48f * (i.coerceAtMost(4) - 1 + soft(f * 2.2f)).coerceAtLeast(0f); val me = ramp(t, 5f * TICKS, 5f * TICKS + 0.16f)
                hip(-0.4f + 0.4f * jab); trunk(-0.02f, 0f, 0.25f * a * (1f - me)); feet(3.2f); p[Pose.LONG] = 0.45f * (1f - me); p.hand(false, 6.2f, 9.6f, 8.6f); p.hand(true, sin(a) * (13f + 3f * jab), 19.5f + 1.5f * jab, 5f + cos(a) * (9f + 3f * jab)); p.hand(true, -2.2f, 13.6f, 9.0f, me); head(0.06f - 0.14f * jab - 0.24f * me, 0.75f * a * (1f - me), 0f)
                box.put(toys.book, Toybox.LEFT, 1.0f, 0.6f, 2.0f, -0.5f, 0f, 0.15f, 0.95f); box.put(toys.pencil, Toybox.RIGHT, 0f, 2.6f, 1.2f, 0.9f * (1f - me), 0f, 0f, 0.72f) }
            Deed.Tuck -> { val y = rig.headHalf / rig.size + 1.6f; val k = ramp(t, 0f, 0.32f) * (1f - ramp(t, 0.62f, 0.85f)); hip(-0.4f); trunk(-0.05f, 0f); feet(3.2f); p[Pose.LONG] = 0.35f * k; p.hand(false, 6.2f, 9.6f, 8.6f); p.hand(true, -8.6f, 9.6f, 5.0f); p.hand(true, -y, 22.5f, 4.0f, k); head(0.10f * k, 0.18f * k, 0.12f * k)
                box.put(toys.book, Toybox.LEFT, 1.0f, 0.6f, 2.0f, -0.5f, 0f, 0.15f, 0.95f); if (t < ThePage.TUCKS) box.put(toys.pencil, Toybox.RIGHT, 0f, 2.6f, 1.2f, -0.4f, 0f, 0.4f, 0.72f) }
            // Somebody has to. A look at her over the rim after each.
            Deed.Sip -> { val s = if (mx < 0f) -1f else 1f; val r = s < 0f; val c = t % 2.4f; val up = span(c, 0.35f, 1.55f, 0.25f); hip(-0.4f); trunk(-0.04f - 0.12f * up); feet(3.4f); p.hand(!r, -s * 8.4f, 8f, 2f); p.hand(r, s * (6.4f - 4.8f * up), 12.0f + 6.0f * up, 9.6f + 0.4f * up); head(0.02f + 0.32f * up, s * 0.55f * (1f - up)); box.put(toys.cup, if (r) Toybox.RIGHT else Toybox.LEFT, 0f, 2.2f, 1.0f, -0.75f * up, 0f, 0f, 1.45f) }
            Deed.Drained -> { val k = ramp(t, 0f, 0.3f); val over = ramp(t, 0.45f, 0.8f); val c = t % 1.7f; val shake = sin(t * 23f) * span(c, 0.9f, 1.5f, 0.1f) * over; hip(-0.4f); trunk(-0.04f, -0.08f * k); feet(3.6f, 0f, 0.3f); p[Pose.LONG] = 0.45f * k; p.hand(false, 8.6f + 5f * over, 9f + 6f * over, 3f); p.hand(true, -10.6f, 21.5f + 1.3f * shake, 8.0f, k); head(0.10f * k, -0.45f * k * (1f - 0.7f * span(c, 0f, 0.8f, 0.15f)), 0.14f * over)
                box.put(toys.cup, Toybox.RIGHT, 0f, 2.4f - 5.2f * over, 1.2f, 0f, 0f, 3.1416f * over, 1.7f * k) }
            // Over to her, and down with it in the middle of a word.
            Deed.Settle -> { val s = if (mx < 0f) -1f else 1f; val r = s < 0f; val go = ramp(t, 0f, ThePage.LANDS - 0.08f); val back = ramp(t, ThePage.LANDS + 0.10f, ThePage.LANDS + 0.45f); val k = go * (1f - back); val down = ramp(t, ThePage.LANDS - 0.15f, ThePage.LANDS); hip(-0.6f, 0f, s * 2.4f * k); trunk(0.14f * k, -s * 0.24f * k); feet(3.8f); p[Pose.LONG] = 0.3f + 0.7f * k
                p.hand(!r, -s * 8.4f, 8f, 2f); p.hand(r, s * (11.0f + 6.5f * go), 13.4f + 3.6f * arc(go) - 0.4f * down, 9.0f + 1.6f * go, 1f - back); head(-0.04f + 0.10f * back, s * 0.45f, 0.16f * back); if (t < ThePage.LANDS) box.put(toys.cup, if (r) Toybox.RIGHT else Toybox.LEFT, 0f, 2.6f, 1.0f, 0f, 0f, 0f, 1.45f) }
            // The pencil stops in the air. The tin; him; the tin; and the shoulders come down.
            Deed.Halt -> { val s = if (mx < 0f) -1f else 1f; val see = span(t, 0.75f, 1.55f, 0.15f); val jolt = hump(t - 0.05f, 0f, 0.14f); val sigh = ramp(t, 1.6f, 2.0f); hip(-0.8f - 0.5f * sigh, -0.8f * jolt); trunk(0.10f - 0.12f * jolt + 0.05f * sigh); feet(3.2f); p[Pose.LONG] = 0.3f * (1f - sigh); p.hand(false, 4.6f, 10.6f - 0.4f * jolt, 9.8f); p.hand(true, -8.6f, 21.0f - 9.6f * sigh, 7.6f); head(-0.36f * (1f - see) + 0.04f * see, s * 0.85f * see, s * 0.10f * see)
                box.put(toys.book, Toybox.NONE, 0.8f, 10.6f, 11.2f, -0.18f, 0f, 0f, 1.1f); box.put(toys.cup, Toybox.NONE, 1.4f + s * 2.4f, 14.6f, 11.0f, 0f, 0f, 0f, 1.45f); box.put(toys.pencil, Toybox.RIGHT, 0f, 2.6f, 0.8f, -0.2f, 0f, 0.5f, 0.72f); box.strokes.puff(t % 1.5f, -s * 3f, 20f, 0.2f, 0.45f) }
            Deed.Sup -> { val s = if (mx < 0f) -1f else 1f; val c = (t + 0.5f * n) % 2.7f; val up = span(c, 0.7f, 1.8f, 0.25f); val y = ramp(t, 0f, 0.3f); val b = sin(t * 1.9f + n); hip(-4.4f * y, -1f * y); p.foot(false, 3.0f, 0f, 6.2f * y, -0.5f * y, 0.3f); p.foot(true, -3.0f, 0f, 6.2f * y, -0.5f * y, 0.3f); trunk(-0.04f - 0.10f * up, -s * 0.07f); p.hand(false, 3.4f, 8.8f + 5.2f * up, 9.6f); p.hand(true, -3.4f, 8.8f + 5.2f * up, 9.6f); head(0.04f + 0.24f * up, s * 0.50f * (1f - up), -s * 0.10f + 0.04f * b)
                box.put(toys.cup, Toybox.NONE, 0f, 9.4f + 5.2f * up, 10.6f, -0.65f * up, 0f, 0f, 1.45f * y); if (n == 0) box.put(toys.book, Toybox.NONE, -s * 11.5f, 1.9f, 6.0f, 2.55f, 0f, 0f, 1.1f * y) }
            // High over the head for the player to read.
            Deed.Leaf -> { val up = ramp(t, 0.05f, 0.4f); val w = sin(t * (if (n == 0) 5.2f else 2.2f)); val h = n * span(t % 2.4f, 1.3f, 2.2f, 0.2f); hip(0.3f * up, 0f, 0.5f * w); trunk(-0.08f * up, 0.05f * w); feet(3.4f, 0f, 0.3f); p[Pose.LONG] = 1.0f * up; p.hands(7f, 9f, 5f); p.hand(false, 6.2f + 1.2f * w, 29.0f, 3.4f, up); p.hand(true, -6.2f + 1.2f * w, 29.0f, 3.4f, up); head(0.12f * up + 0.16f * h, 0f, 0.10f * w + 0.16f * h)
                box.put(if (n == 0) toys.full else toys.stain, Toybox.RIGHT, 6.2f, 9.5f, 0.6f, 0f, 0f, 0.06f * w, 1.55f * ramp(t, 0.05f, 0.35f)) }
            Deed.Cheers -> { val up = ramp(t, 0.1f, 0.4f); val h = abs(sin(t * 4.4f)); hip(-0.4f + 0.5f * h); trunk(-0.08f, -0.08f * up); feet(3.4f); p[Pose.LONG] = 0.7f * up; p.hand(false, 8.8f, 9f, 1.6f); p.hand(true, -9.4f, 25.5f + 1.6f * h, 5.0f, up); head(0.20f, -0.25f, 0.08f * sin(t * 2.2f)); box.put(toys.cup, Toybox.RIGHT, 0f, 2.8f, 0.8f, 0f, 0f, 0.10f * sin(t * 4.4f), 1.7f) }
            // In Front. As wide as she can make herself, and up on her toes to be taller.
            Deed.Bar -> { val k = ramp(t, 0f, 0.2f); val s = sin(t * 6.2f); val h = abs(s); p[Pose.LONG] = 0.9f * k; p[Pose.HOP] = 1.8f * h * k; hip(-0.4f + 0.6f * h); trunk(-0.10f, 0.08f * s); feet(5.2f, 0f, 0.5f); p.hand(false, 17.5f, 15.5f + 1.8f * s, 1.5f, k); p.hand(true, -17.5f, 15.5f - 1.8f * s, 1.5f, k); head(0.16f, 0.30f * sin(t * 2.4f), 0.06f * s) }
            Deed.Lend -> { val s = if (n == 2) -1f else if (n == 3) 1f else if (mx < 0f) -1f else 1f; val low = if (n == 1) 1 else 0; val r = s < 0f; val k = ramp(t, 0f, 0.3f); val b = 0.6f * sin(t * 4.2f); hip(-0.4f - 1.0f * low); trunk((0.10f + 0.16f * low) * k, -s * 0.12f * k); feet(3.6f); p[Pose.LONG] = 0.7f * k
                p.hand(r, s * (15.5f - 4.0f * low), 26.0f - 9.5f * low + b, 9.5f, k); p.hand(!r, -s * 8.4f, 9f, 2f); head(0.08f - 0.22f * low, s * 0.30f * k, 0.06f * b); light(if (r) Toybox.RIGHT else Toybox.LEFT, -4.6f, k, t) }
            // One look over the shoulder for whether they are still there. Then not any more.
            Deed.Brave -> { val s = if (mx < 0f) -1f else 1f; val back = span(t, 0.9f, 2.1f, 0.22f); val air = ramp(t, 2.3f, 2.8f); val b = 0.5f * sin(t * 2.2f); hip(-0.3f + 0.5f * air); trunk(-0.05f - 0.12f * air, 0f, s * 0.75f * back); p.foot(false, 3.4f, 0f, 1.8f, 0f, 0.3f); p.foot(true, -3.4f, 0f, -1.0f, 0f, 0.4f)
                p[Pose.LONG] = 0.25f * air; p.hand(false, 9.2f, 9.6f + b, 1.0f); p.hand(true, -9.2f, 9.6f + b, 1.0f); head(0.05f + 0.22f * air, s * 1.25f * back, 0f) }
            Deed.Wide -> { val k = ramp(t, 0f, 0.4f); val s = sin(t * 2.3f); p[Pose.LONG] = 1.1f * k; hip(0.4f * k, 0f, 0.6f * s); trunk(-0.12f * k, 0.13f * s * k); feet(3.2f, 0f, 0.3f); p.hand(false, 18.5f, 21f + 3.0f * s, 0.5f, k); p.hand(true, -18.5f, 21f - 3.0f * s, 0.5f, k); head(0.26f * k, 0f, 0.10f * s); box.strokes.joy(span(t % 2.6f, 0.5f, 2.0f, 0.2f)) }
            Deed.Bear -> { val k = ramp(t, 0f, 0.25f); march(t); p[Pose.LONG] = 0.9f * k; trunk(-0.06f, 0.05f * sin(t * MARCH)); p.hand(true, -13.0f, 28.5f, 4.0f, k); p.hand(false, 9.6f, 13f - 4f * sin(t * MARCH), 5f * sin(t * MARCH)); head(0.16f); light(Toybox.RIGHT, 6.2f, k, t) }
            Deed.File -> { march(t + 0.5f * n); trunk(0.06f, 0.05f * sin((t + 0.5f * n) * MARCH)); p[Pose.LONG] = 0.3f; p.hand(false, 4.6f, 16.0f, 10.5f); p.hand(true, -9.4f, 10f, 2f + 4f * sin((t + 0.5f * n) * MARCH)); head(0.05f, 0.25f * sin(t * 1.7f + n)) }
            // On her toes, for they are all taller.
            Deed.Shine -> { val c = t % 0.75f; val to = if (n == 1) 1f else span(c, 0f, 0.75f, 0.12f); hip(0.5f); trunk(0.10f * to); feet(3f); p[Pose.LONG] = 0.8f; p.hand(true, -3.6f - 9.5f * n, 25.5f + 1.2f * to, 8.0f + 3.6f * to); p.hand(false, 8.8f, 13f, 1.5f); head(0.22f, 0f, 0.08f * sin(t * 2.6f)); light(Toybox.RIGHT, 6.0f, 1f, t) }
            Deed.Dazzle -> { val k = span(t, 0.02f, 0.62f, 0.12f); hip(-0.8f * k, -1.0f * k); trunk(-0.22f * k, 0.06f * k); feet(3.4f, 0f, 0.3f); p.hand(true, -4.0f, 21.5f, 9.4f, k); p.hand(false, 9f, 10f, 2f); head(0.08f * k, 0.25f * k, 0.10f * k) }
            Deed.Clear -> { val up = span(t, 0.05f, 1.5f, 0.2f); val w = sin(t * 11f); hip(-0.4f); trunk(-0.04f); feet(3.2f); p[Pose.LONG] = 0.3f * up; p.hand(true, -10.5f + 2.2f * w, 25.5f, 3.0f, up); p.hand(false, 8.6f, 9f, 2f); head(0.08f) }
            // Everything trembles but the grin.
            Deed.Base -> { val w = ramp(t, 0.5f, 1f); val s = sin(t * 33f + n * 2f) * w; hip(-1.6f + 0.25f * s, 0f, 0.4f * sin(t * 5.2f)); trunk(-0.03f, 0.03f * s); feet(4.2f, 0f, 0.35f); p[Pose.LONG] = 0.3f; p.hand(false, 9.2f, 24.6f + 0.3f * s, 0.8f); p.hand(true, -9.2f, 24.6f - 0.3f * s, 0.8f); head(-0.06f) }
            // As [Deed.Base], but for one mitten, from the moment it falls.
            Deed.Half -> { val q = if (n > 0) 1f else -1f; val r = n <= 0; val bears = ramp(t, 0.5f, 1f) * (1f - ramp(t, 3.9f, 4.1f)); val s = sin(t * 33f) * bears; val free = ramp(t, FALLS - 0.25f, FALLS + 0.05f); val bite = span(t, 3.35f, 3.80f, 0.14f); val up = ramp(t, 4.0f, 4.25f); val got = hump(t - FALLS - DROPS, 0f, 0.16f)
                hip(-1.6f * (1f - up) + 0.25f * s - 0.9f * got, 0f, 0.4f * sin(t * 5.2f)); trunk(-0.03f, 0.03f * s); feet(4.2f, 0f, 0.35f); p[Pose.LONG] = 0.3f + 0.3f * up; p.hands(9.2f, 24.6f, 0.8f); p.hand(!r, -q * 9f, 12f, 4f, up)
                p.hand(r, q * 10.5f, 15.5f - 1.6f * got, 8.5f, free); p.hand(r, q * 2.4f, 13.2f, 10.8f, bite); p.hand(r, q * 10.5f, 26.5f + 1.2f * sin(t * 9f), 3.5f, up)
                val sees = span(t, FALLS, 3.3f, 0.12f); head(0.22f * span(t, FALLS - 0.1f, FALLS + DROPS, 0.12f) - 0.05f * bite, q * 0.40f * sees, q * 0.08f * sees)
                val u = (t - FALLS) / DROPS; val k = 1.1f - 0.2f * ramp(t, 3.5f, 3.6f)
                if (u in 0f..1f) box.put(toys.pancake, Toybox.NONE, q * (11.7f - 1.2f * u), 50f - 30f * u * u, 6f + 4f * u, 0f, 0f, q * 6.2832f * u, k * soft(u / 0.15f)) else if (u > 1f) box.put(toys.pancake, if (r) Toybox.RIGHT else Toybox.LEFT, 0f, 3.6f, 1.8f, 0f, 0f, q * 0.25f * sin(t * 6f) * up, k) }
            Deed.Mid -> { val s = sin(t * 29f + n * 2f); val w = sin(t * 5.2f); hip(-1.0f + 0.2f * s, 0f, 0.5f * w); trunk(-0.03f, 0.06f * w); feet(4.4f, 0f, 0.3f); p[Pose.LONG] = 0.3f; p.hand(false, 7.6f, 24.8f + 0.3f * s, 0.8f); p.hand(true, -7.6f, 24.8f - 0.3f * s, 0.8f); head(0f, 0f, 0.08f * w) }
            // On one leg, of course.
            Deed.Top -> { val w = sin(t * 5.2f); val k = ramp(t, 0.6f, 0.9f); hip(0f, 0f, 0.8f * w); trunk(0.05f, -0.12f * w); p.foot(false, 1.4f, 0f, 0f, 0f, 0.2f); p.foot(true, -3.2f - 1.5f * k, 6.0f * k, -4.4f * k, 0.6f * k, 0.2f); p[Pose.LONG] = 0.3f; p.hand(false, 13.4f, 17f + 4f * w, 0f); p.hand(true, -13.4f, 17f - 4f * w, 0f); head(0.18f, 0f, 0.12f * w) }
            // On their seats, stars before the eyes; then somebody laughs.
            Deed.Heap -> { val s = sin(t * 14f + n); val k = ramp(t, 0.7f, 1f); hip(-4.6f, -1.4f); trunk(-0.10f + 0.24f * k + 0.04f * s * k, 0.12f * sin(t * 4f + n) * (1f - k)); p.foot(false, 4.2f, 1.2f, 6.4f, -0.8f, 0.4f); p.foot(true, -4.2f, 1.2f, 6.4f, -0.8f, 0.4f); p.hand(false, 9.6f, 4.2f, -2.4f, 1f - k); p.hand(true, -9.6f, 4.2f, -2.4f, 1f - k); p.hands(4.4f, 8.4f, 7.4f, k); head(0.1f + 0.10f * s * k, 0f, 0.28f * sin(t * 5f + n) * (1f - k)) }
            // From one boot to the other, arms about themselves.
            Deed.Cold -> { val a = t * 8.4f + n * 1.7f; val s = sin(a); val c = abs(sin(a * 0.5f)); hip(-0.8f + 0.7f * abs(s), 0f, 0.7f * s); trunk(0.10f, 0.05f * s); p.foot(false, 2.8f, 3.8f * max(0f, -s), 0.6f, 0.1f); p.foot(true, -2.8f, 3.8f * max(0f, s), 0.6f, 0.1f); p.hand(false, 9.8f - 12.0f * c, 12.4f, 4.6f + 3.4f * c); p.hand(true, -9.8f + 12.0f * c, 11.0f, 4.0f + 3.2f * c); head(-0.05f, 0.35f * sin(t * 1.3f + n)) }
            // Head right back, a mitten over the eyes: that high?
            Deed.High -> { val s = sin(t * 1.4f + n); hip(-0.3f, -0.8f); trunk(-0.24f, 0.05f * s); feet(3.2f); p.hand(true, -4.6f, 24.0f, 8.4f); p.hand(false, 8.2f, 7.6f, 1.6f); head(0.62f, 0.12f * s) }
            // Far out toward the hand, a held moment, and in over the shoulder with the whole body: here, over here! Dot jumps for it, Bram does it with one arm like a barn door.
            Deed.Come -> { val c = (t + n * 0.13f) % 0.9f; val out = ramp(c, 0f, 0.16f) * (1f - ramp(c, 0.38f, 0.54f)); val back = ramp(c, 0.42f, 0.56f) * (1f - ramp(c, 0.80f, 0.9f)); val one = n == 1 || n == 5
                hip(-1.5f * out, 1.8f * out - 0.8f * back); trunk(0.50f * out - 0.22f * back, 0f, if (one) 0.25f * out else 0f); p.foot(false, 3.2f, 0f, 2.2f, 0f, 0.2f); p.foot(true, -3.2f, 0f, -1.6f, 0.3f * out, 0.2f); p[Pose.LONG] = 0.75f * max(out, back)
                p[Pose.HOP] = (if (n == 3) 9f else 2.6f) * hump(c - 0.55f, 0f, 0.16f)
                val x = 7.6f + 1.6f * out + 6.2f * back; val y = 9f + 4.5f * out + 14.5f * back; val z = 2f + 15f * out - 3.5f * back
                p.hand(true, -x, y, z); if (one) p.hand(false, 9.2f, 8.4f, 0.4f) else p.hand(false, x, y, z); head(-0.05f + 0.22f * back) }
            // Both mittens round it over the hood, from side to side with the whole body, and every other second a stretch: take it!
            Deed.Offer -> { val w = sin(t * 5.2f); val s = held(w) - held(-w); val more = span(t % 2.4f, 1.5f, 2.2f, 0.12f); hip(0.4f * more, 0f, 0.9f * s); trunk(-0.06f, 0.10f * s); p.foot(false, 2.8f, 0f, 0.6f, 0.4f * more, 0.25f); p.foot(true, -2.8f, 0f, -0.4f, 0.4f * more, 0.25f)
                p[Pose.LONG] = 0.8f; if (n == 1) p[Pose.HOP] = 5f * abs(sin(t * 6.5f)); p.hand(true, -2.2f + 4.2f * s, 30.5f + 1.6f * more, 2.4f); p.hand(false, 2.2f + 4.2f * s, 30.5f + 1.6f * more, 2.4f); head(0.16f, 0f, 0.10f * s) }
            // Both arms ahead, off both feet, flat on the face, and the legs come down last.
            Deed.Sprawl -> { val d = ramp(t, 0f, 0.22f); val k = sin(t * 24f) * span(t, 0.3f, 0.78f, 0.1f); p[Pose.SPIN] = 1.42f * d; p[Pose.HOP] = -5.6f * ramp(t, 0.14f, 0.30f) + 4f * hump(t - 0.10f, 0f, 0.12f); hip(-0.6f); trunk(-0.10f * d); p[Pose.LONG] = 0.4f; p.hands(9.4f, 25f, 4.5f, d)
                p.foot(false, 3.2f, 0f, -3.4f * max(0f, k), 0.5f * d); p.foot(true, -3.2f, 0f, -3.4f * max(0f, -k), 0.5f * d); head(0.55f * d); box.strokes.puff(t - 0.26f, -13f, 4f, 1f, 1.9f); box.strokes.puff(t - 0.30f, 13f, 4f, -1f, 1.9f) }
            // On his seat, the foot in both mittens, rocking; a puff, and there is a bandage on it.
            Deed.Ouch -> { val s = sin(t * 6.2f); val y = ramp(t, 0f, 0.22f); hip(-4.6f * y, -1.6f); trunk(-0.20f + 0.16f * s, 0.10f * sin(t * 3.1f)); p.foot(false, 4.4f, 1.0f, 6.6f, -0.7f, 0.45f); p.foot(true, -2.0f, 10.4f * y + 0.8f * s, 11.6f, -1.0f, 0.1f); p[Pose.LONG] = 0.5f
                p.hand(false, 2.4f, 11.6f + 0.8f * s, 9.0f, y); p.hand(true, -6.6f, 11.6f + 0.8f * s, 9.0f, y); head(0.30f + 0.10f * s, 0f, 0.16f * sin(t * 3.1f)); box.strokes.stars(span(t, 0f, 2.6f, 0.15f), t, 27f); box.strokes.puff(t - 0.85f, -9f, 10f, -1f, 1.7f) }
            // An arm over each of them, hop, hop, the bad foot out in front.
            Deed.Limp -> { val h = abs(sin(t * 8.5f)); p[Pose.HOP] = 4.2f * h; hip(-0.8f + 0.8f * h); trunk(0.04f, 0.07f * sin(t * 8.5f)); p.foot(false, 1.2f, 0f, 0f, 0.35f * h); p.foot(true, -2.6f, 6.4f, 9.4f, -0.8f, 0.1f); p[Pose.LONG] = 0.5f; p.hands(14.0f, 17.4f, -0.6f); head(0.10f, 0f, 0.08f * sin(t * 8.5f)) }
            // Short steps, one arm round his back, the other before him; [n] 0 is on the player's right of him.
            Deed.Aid -> { val a = t * 11f; val r = n == 0; val l = max(0f, sin(a)); val q = max(0f, -sin(a)); hip(-0.8f); trunk(0.10f, if (r) -0.06f else 0.06f); p.foot(false, 2.8f, 2.4f * l, 2.4f * cos(a), 0.1f); p.foot(true, -2.8f, 2.4f * q, -2.4f * cos(a), 0.1f); p[Pose.LONG] = 0.3f
                p.hands(6.4f, 12.6f, 9.2f); p.hand(r, if (r) -12.4f else 12.4f, 15.2f, 3.4f); head(0.06f, if (r) -0.4f else 0.4f) }
            Deed.Patient -> patient(t)
            // Down with it, carefully; well, look at that. And up and down on it.
            Deed.Cured -> { val d = ramp(t, 0f, 0.35f); val go = ramp(t, 0.55f, 0.65f); val h = abs(sin((t - 0.55f) * 7.4f)) * go; p[Pose.HOP] = 9f * h; hip(-0.8f + 0.8f * h); trunk(0.30f * (1f - go) - 0.08f * go); p.foot(false, 2.8f + 2f * h, 0f, 0f, 0.3f * h); p.foot(true, -2.8f - 2f * h, 5f * (1f - d), 7f * (1f - d), -0.6f * (1f - d) + 0.3f * h)
                p[Pose.LONG] = 0.8f * go; p.hands(9f + 5.5f * go, 9f + 16f * go, 4f - 2f * go); head(-0.35f * (1f - go) + 0.25f * go); if (go > 0.5f) box.strokes.joy(1f, 9f * h) }
            // Both boots planted, the whole of him against it, and both arms down the wind: he does not let go.
            Deed.Hold -> { val s = if (mx < 0f) -1f else 1f; val k = ramp(t, 0.05f, 0.4f); val j = 0.4f * sin(t * 23f); hip(-3.4f * k, 0f, -2.2f * s * k + 0.4f * j); trunk(0.05f, 0.34f * s * k); p.foot(false, 6.8f, 0f, 1f, 0f, 0.4f); p.foot(true, -6.8f, 0f, -0.6f, 0f, 0.4f); p[Pose.LONG] = 0.9f * k
                p.hand(false, s * 15.5f + (if (s > 0f) 1.2f else -1.2f), 17.6f + j, 4.2f, k); p.hand(true, s * 15.5f, 15.4f + j, 3.0f, k); head(-0.05f, 0.35f * s * k, -0.12f * s * k); box.strokes.sweat(t * 0.8f) }
            // Flat out on the wind, all of her behind her mittens; and she likes it.
            Deed.Stream -> { val s = if (mx < 0f) 1f else -1f; val k = ramp(t, 0f, 0.35f); val a = t * 15f; p[Pose.SWING] = s * (1.46f + 0.10f * sin(t * 11f)) * k; hip(0.8f, 0f, 1.0f * sin(a * 0.7f)); trunk(0f, 0.10f * sin(a * 0.7f + 1f)); p[Pose.LONG] = 1.0f * k; p.hands(2.2f, 29.5f, 2.2f, k)
                p.foot(false, 3.4f, 1.6f + 1.4f * sin(a), 2.6f * sin(a), 0.7f); p.foot(true, -3.4f, 1.6f - 1.4f * sin(a), -2.6f * sin(a), 0.7f); head(0.20f, 0f, 0f) }
            // As high as she can, with everything she has, and a shake: look! [n] 1: in the right mitten, reaching over to her left; 2: the other way round; 3, 4: the same with the mitten they had already.
            Deed.Show -> { val up = ramp(t, 0.15f, 0.55f) * (1f - ramp(t, 3.75f, 4.0f)); val w = sin(t * 6.4f); hip(0.4f * up, 0f, 0.6f * w); feet(3.4f, 0f, 0.3f); p[Pose.LONG] = 1.0f * up; head(0.18f * up, 0f, 0.10f * w)
                // Between both mittens; 5 his rope, 6 his ski, 7 his kettle: the first two slowly and still.
                if (n == 0 || n >= COIL) { val q = if (n == COIL || n == SKI) 0.25f * sin(t * 1.7f) else w; if (n >= COIL) { hip(0.4f * up, 0f, 0.6f * q); head(0.18f * up, 0f, 0.10f * q) }; trunk(-0.10f * up, 0.05f * q); p.hands(7f, 9f, 5f); p.hand(false, 5.4f + 1.6f * q, 30.5f, 3.2f, up); p.hand(true, -5.4f + 1.6f * q, 30.5f, 3.2f, up)
                    val k = ramp(t, 0.1f, 0.45f) * (1f - ramp(t, 3.9f, 4.2f)); when (n) { COIL -> box.put(toys.coil, Toybox.RIGHT, 5.4f, HELD_COIL, 0f, 0f, 0f, 0.06f * q, 1.15f * k); SKI -> box.put(toys.half, Toybox.RIGHT, 7.0f, 4.0f, 0f, -0.9f, 0f, 1.5708f, 1.5f * k, 0.80f * k); KETTLE -> box.put(toys.kettle, Toybox.RIGHT, 5.4f, HELD_KETTLE, 0f, 0f, 0f, 0.10f * q, 2.7f * k) } }
                else { val r = n == 1 || n == 3; val s = if (r) -1f else 1f; val own = n > 2; trunk(-0.06f * up, -s * 0.20f * up); p.hands(12f, 10f, 2f); p.hand(!r, -s * 15.5f, 17f + 2f * w, 1f, up); p.hand(r, s * 2.4f, 30.0f + 0.8f * w, 4.0f, up)
                    if (own) box.put(toys.mitten, if (r) Toybox.RIGHT else Toybox.LEFT, 0f, 3.0f, 0.6f, 0f, 0f, 0f, 2.3f * ramp(t, 0.35f, 0.7f) * (1f - ramp(t, 3.9f, 4.2f))) } }
            // Together, as if to wake it: three leaps that shake the snow, then ears and eyes on the ground; and again.
            Deed.Stamps -> { val c = t % STAMPS; val ear = span(c, 3f * LEAP + 0.05f, STAMPS, 0.18f); val q = if (c < 3f * LEAP) c % LEAP / LEAP else 0f; val a = ((q - 0.30f) / 0.46f).coerceIn(0f, 1f); val air = if (q > 0f) 4f * a * (1f - a) else 0f; val low = if (c >= 3f * LEAP) 0f else if (q < 0.30f) soft(q / 0.30f) else if (q > 0.76f) 1f - soft((q - 0.76f) / 0.24f) else 0f; val s = sin(t * 2.3f + n)
                p[Pose.HOP] = (if (n == Figure.DOT) 17f else 11f) * air; p[Pose.LONG] = 0.6f * (1f - ear); hip(-3.0f * low - 1.8f * ear); trunk(0.34f * low + 0.42f * ear, 0.05f * s * ear); feet(3.4f + 1.8f * air, 0f, 0.3f)
                val up = if (q in 0.30f..0.76f) soft(minOf(a, 1f - a) * 4f) else 0f; p.hands(9.4f, 8.0f, -2.0f); p.hands(11.0f, 27.0f, 1.5f, up); p.hand(true, -8.4f, 19.4f, 4.4f, ear); p.hand(false, 11.6f, 10.4f, 3.4f, ear); head(0.30f * up - 0.42f * ear, 0.35f * s * ear, 0.16f * ear)
                val down = 0.76f * LEAP; if (c > down) { val u = (c - down - LEAP * minOf(2, ((c - down) / LEAP).toInt())) / 0.55f; box.strokes.puff(u, 7f, 1.5f, 1f, 0.8f); box.strokes.puff(u, -7f, 1.5f, -1f, 0.8f) } }
            Deed.Hail -> hail(t)
            // Ada points, with a fist in the air. Bram drops on his knees, both mittens on his hood. Cora crosses her arms over her head. Dot leaps. Evan cannot believe his goggles. Fitz has something in his eye.
            Deed.Sight -> { val a = atan2(mx, mz).coerceIn(-1.4f, 1.4f); val up = ramp(t, 0f, 0.18f); val q = sin(t * 9f); val w = held(q); when (n) {
                Figure.ADA -> { val r = a < 0f; p[Pose.HOP] = 9f * hump(t - 0.16f, 0.05f, 0.2f); p[Pose.LONG] = 1.3f * up; hip(-1.0f * up, 1f); trunk(0.16f * up, 0f, 0.4f * a); feet(4.6f); p.hand(r, sin(a) * 19f, 13f, cos(a) * 19f, up); p.hand(!r, if (r) 9f else -9f, 28f + 2.5f * w, 1f, up); head(0.05f, 0.5f * a) }
                Figure.BRAM -> { val low = ramp(t, 0.15f, 0.45f); hip(-4.6f * low, 0.5f); trunk(-0.10f * low + 0.05f * q); p.foot(false, 3.6f, 0f, 2.4f * low); p.foot(true, -3.6f, 0.6f * low, -7f * low, 0.9f * low); p[Pose.LONG] = 0.6f * up; val y = rig.headHalf / rig.size; p.hands(y + 1f, 23.5f - 4.6f * low, 2f, up); head(0.18f * low) }
                Figure.CORA -> { p[Pose.HOP] = 5f * abs(sin(t * 7f)); p[Pose.LONG] = 1.2f * up; hip(0.4f); trunk(0f, 0.12f * q); feet(4f); p.hands(4f + 13f * w, 28.5f - 4f * w, 3f, up); head(0.15f) }
                Figure.DOT -> { val h = abs(sin(t * 6.2f)); p[Pose.HOP] = 14f * h; p[Pose.LONG] = 1.1f * up; hip(-1.6f * (1f - h)); trunk(0.05f); p.foot(false, 3f + 3f * h, 0f, -2f * h, 0.8f * h); p.foot(true, -3f - 3f * h, 0f, -2f * h, 0.8f * h); p.hands(11f, 18f + 11f * h, 2f, up); head(0.25f * h) }
                Figure.EVAN -> { val joy = ramp(t, 0.85f, 1.0f); hip(-1.2f * (1f - joy), 1.5f * (1f - joy)); trunk(0.42f * up * (1f - joy)); feet(3.4f); p.hands(5.2f, 19f, 9.5f, up * (1f - joy)); p[Pose.LONG] = 1.0f * joy; p.hands(12f, 28f, 1f, joy); p[Pose.HOP] = 6f * abs(sin(t * 8f)) * joy; head(-0.1f * (1f - joy) + 0.2f * joy) }
                else -> { val open = ramp(t, 0.8f, 1.0f); hip(-0.8f); trunk(0.12f * (1f - open)); feet(3f); p.hand(true, -3f + 1.4f * sin(t * 16f), 17.4f, 9.4f, up * (1f - open)); p.hand(false, 3.5f, 9.5f, 7f, up * (1f - open)); p[Pose.LONG] = 0.9f * open; p.hands(18f, 17f, 5f, open); head(-0.2f * (1f - open)) } }
                if (n % 2 == 0) box.strokes.joy(span(t, 0.2f, 1.2f, 0.12f), if (n == Figure.BRAM) 4f else 9f) }
            // Up with every hand's breadth of rope, arms and all; between them ready for the next, clapping.
            Deed.Count -> { val h = hump(t - 0.20f, 0.06f, 0.2f); val c = abs(sin(t * 10f)); p[Pose.HOP] = 12f * h; p[Pose.LONG] = 1.1f * h; hip(-1.4f * (1f - h)); trunk(0.10f * (1f - h)); feet(3.4f + 2f * h); p.hands(2.5f + 5f * c, 13f, 8.5f); p.hands(11f, 28.5f, 1.5f, h); head(0.3f * h); box.strokes.joy(span(t, 0.1f, 0.5f, 0.1f), 11f) }
            // Three breaths, each further back than the last; a mitten in his face; nothing; and oh, that is better.
            Deed.Achoo -> { val a = Sneeze.breath(t); val shut = span(t, Sneeze.NOSE, Sneeze.OUT, 0.08f); val j = sin(t * 41f) * (if (t < Sneeze.NOSE) a else 0.5f * shut); val ease = ramp(t, Sneeze.OUT, Sneeze.OUT + 0.3f); val hop = hump(t - Sneeze.SMALL - 0.17f, 0f, 0.16f)
                hip(-0.6f + 1.2f * a - 1.6f * shut, -1.6f * a); trunk(-0.42f * a + 0.10f * shut - 0.04f * ease, 0.03f * j); feet(4.0f + 1.5f * a, 0f, 0.4f); p[Pose.LONG] = 0.7f * a; p.hands(9f, 8f, 3f); p.hands(16.5f, 15.5f + 4f * a + 0.6f * j, 2.5f, a); p.hands(9.5f, 6.4f + 0.4f * j, 1f, shut)
                p[Pose.HOP] = 6f * hop; p.hands(4.4f, 15f, 9f, ramp(t, Sneeze.SMALL + 0.1f, Sneeze.SMALL + 0.2f)); head(0.62f * a - 0.05f * shut, 0f, 0.05f * j); if (a > 0.35f) box.strokes.wave(a, 13f, 27f, 1f); if (a > 0.35f) box.strokes.wave(a, -13f, 27f, -1f) }
            // No no no no! Not a sound. Gone. And then he, of all people.
            Deed.Hush -> { val no = ramp(t, 0.35f, 0.6f) * (1f - ramp(t, Sneeze.NOSE, Sneeze.NOSE + 0.12f)); val still = span(t, Sneeze.NOSE, Sneeze.OUT, 0.12f); val phew = span(t, Sneeze.OUT, Sneeze.SMALL, 0.15f); val q = sin(t * 19f); val s = if (mx < 0f) -1f else 1f; val small = t - Sneeze.SMALL
                feet(3.4f); if (n == 1) {
                    // On her toes beside him, all of the arm up.
                    val up = span(t, Sneeze.NOSE - 0.12f, Sneeze.OUT + 0.25f, 0.10f); p[Pose.HOP] = 9f * hump(t - Sneeze.NOSE + 0.02f, 0f, 0.16f) + 2.4f * up; p[Pose.LONG] = 1.5f * up; hip(0.4f * up); trunk(0.05f, -s * 0.16f * up); p.hands(9f, 14f + 3f * q, 7f, no); p.hand(s < 0f, mx * 0.92f, 17.5f / rig.size, mz + 9.5f, up); p.hand(s > 0f, -s * 1.0f, 14.6f, 9.4f, up); head(0.20f * up, s * 0.35f * up)
                } else { hip(-0.8f - 1.8f * still); trunk(0.12f * no + 0.26f * still - 0.08f * phew); p.hands(8f, 8f, 3f); p[Pose.LONG] = 0.5f * no; p.hands(10.5f + 2.6f * q, 17f, 10f, no); p.hand(true, -0.6f, 14.8f, 9.8f, still); p.hand(false, 7.5f, 8f, 4f, still); head(-0.12f * still, s * 0.3f * (no + still)) }
                p.hand(true, -2.8f, 20.5f, 8.8f, phew * (if (n == 1) 0f else 1f)); if (phew > 0.4f && n != 1) box.strokes.puff((t - Sneeze.OUT) / 0.8f, s * 6f, 15f, s, 1f)
                if (small > -0.35f) if (n == 2) { val b = ramp(small, -0.35f, -0.02f) * (1f - ramp(small, 0f, 0.06f)); val snap = span(small, 0f, 0.35f, 0.05f); val end = ramp(small, 0.35f, 0.5f); hip(-2.6f * snap); trunk(-0.26f * b + 0.62f * snap); head(0.42f * b - 0.45f * snap); p[Pose.LONG] = 0f; p.hands(7f, 11f + 5f * b, 4f); p.hands(9f, 7f, -6f, snap); p.hands(1.8f, 14.4f, 9.4f, end); box.strokes.puff(small / 0.7f, -8f, 14f, -1f, 1.5f); box.strokes.puff(small / 0.7f, 8f, 14f, 1f, 1.5f) }
                    // Up in the air, and both mittens on her own mouth; eyes on the ice.
                    else { val h = hump(small - 0.22f, 0f, 0.17f); val k = ramp(small, 0.05f, 0.15f); p[Pose.HOP] = 10f * h; hip(-2.2f * k * (1f - h)); trunk(0.18f * k); p[Pose.LONG] = 0f; p.hands(2.4f, 14.4f, 9.4f, k); head(-0.10f * k, 0.3f * sin(t * 6f) * k) } }
            // Flat, palm up, out to the player, and up a little, twice: this is what a hand is for.
            Deed.Please -> { val k = ramp(t, 0f, 0.25f); val u = Plea.lift(t); val s = sin(t * 2.1f + n); p[Pose.LONG] = 0.9f * k; p[Pose.HOP] = 1.6f * u; feet(3.4f, 0f, 0.3f); head(0.30f * k, 0f, 0.10f * s)
                when (n) {
                    Plea.PATS -> { val c = abs(sin(t * 6.5f)); hip(-0.6f); trunk(0.16f * k, 0f, 0.18f * k); p.hands(8f, 8f, 3f); p.hand(true, -8.5f, 14.5f + 1.5f * u, 12.0f, k); p.hand(false, -5.5f, 18.0f + 5.5f * c, 15.5f, k); box.put(toys.palmR[me], Toybox.RIGHT, 0f, 0f, 0f, FLAT, 0f, 0f, 1.10f * k) }
                    // Out to the side, so that both of them are seen; the other mitten shows it to the player.
                    Plea.CARRIES, Plea.CARRIES + 1 -> { val s1 = if (n == Plea.CARRIES) -1f else 1f; hip(-1.2f + 0.8f * u, 0f, -s1 * 1.2f); trunk(-0.05f * k, -s1 * 0.14f * k); p[Pose.HOP] = 0f; p[Pose.LONG] = 1.0f * k; p.hands(9f, 9f, 4f); p.hand(s1 < 0f, s1 * 15.0f, 10.0f + 1.8f * u, 4.0f, k); p.hand(s1 > 0f, -s1 * 9f, 14f, 10f, k)
                        box.put(if (s1 < 0f) toys.palmR[me] else toys.palmL[me], if (s1 < 0f) Toybox.RIGHT else Toybox.LEFT, 0f, 0f, 0f, FLAT, 0f, 0f, 1.27f * k) }
                    else -> { hip(-0.8f + 0.8f * u); trunk(0.14f * k); p.hands(10.5f, 15.5f + 2.5f * u, 11.5f, k); box.put(toys.palmR[me], Toybox.RIGHT, 0f, 0f, 0f, FLAT, 0f, 0f, k); box.put(toys.palmL[me], Toybox.LEFT, 0f, 0f, 0f, FLAT, 0f, 0f, k) } } }
            // Two mittens before the light: the ears wag, the jaws snap.
            Deed.Puppet -> { val k = ramp(t, 0f, 0.2f); val w = sin(t * 9f); hip(-0.3f); trunk(0.10f); feet(3f); p[Pose.LONG] = 0.4f * k; val j = if (n == 1) 2.6f * abs(sin(t * 6.3f)) else 0f
                p.hand(false, 3.0f + (if (n == 0) 0.9f * w else 0f), 20.5f + j, 11.5f, k); p.hand(true, -2.0f - (if (n == 0) 0.9f * w else 0f), 19.0f - j, 11.5f, k); head(0.20f, 0f, 0.12f * sin(t * 3f)) }
            // Does it give? It does! Up, higher, highest, legs drawn up, arms out.
            Deed.Bounce -> { val low = hump(t - 0.15f, 0.05f, 0.15f); val h1 = arc((t - 0.32f) / 0.38f); val h2 = arc((t - 0.78f) / 0.46f); val h3 = arc((t - 1.32f) / 0.54f); val h = max(h1, max(h2, h3)); val dip = max(low, max(hump(t - 0.74f, 0f, 0.07f), hump(t - 1.28f, 0f, 0.07f)))
                p[Pose.HOP] = 7f * h1 + 12.5f * h2 + 18f * h3; hip(-3.4f * dip); trunk(0.12f * dip - 0.06f * h); val tuck = 3.2f * max(h2, h3); p.foot(false, 3.4f + h, tuck, 1.2f * h, 0.3f * h); p.foot(true, -3.4f - h, tuck, 1.2f * h, 0.3f * h); p[Pose.LONG] = 0.35f; p.hands(13.5f + 1.5f * h, 11f + 12f * h, 1.5f); head(0.25f * h - 0.15f * low) }
            // Knees go, down he goes, and holds it tight; hearts; then: is somebody looking? Up, dust off, whistle.
            // Three quick steps up it, boots that find no hold, down on the soles again, and: no. Or an arm after the end that does not reach, and so much is missing.
            Deed.Balk -> { val no = ramp(t, 0.74f, 0.90f); val c = kotlin.math.cos(t * 13f); val s = sin(t * 13f); p[Pose.LONG] = 0.5f + 0.5f * no
                if (n == 0) { val go = 1f - ramp(t, 0.40f, 0.48f); val slip = span(t, 0.44f, 0.70f, 0.07f); val bump = hump(t - 0.68f, 0f, 0.09f); val w = sin(t * 34f)
                    hip(-0.6f - 2.6f * bump); trunk(0.46f * go * (1f - no) - 0.34f * slip, 0.10f * w * slip); p.foot(false, 3f, 2.4f * max(0f, w) * go + 1.5f * slip, 2f * w * go + 4.5f * slip, -0.5f * go - 0.4f * slip); p.foot(true, -3f, 2.4f * max(0f, -w) * go + 1.5f * slip, -2f * w * go + 4.5f * slip, -0.5f * go - 0.4f * slip)
                    p.hands(5f, 16f + 2f * w * go, 9f * go + 2f); p.hands(13.5f, 20f + 3f * w, 1f, slip); head(-0.12f * go + 0.2f * slip); box.strokes.puff((t - 0.62f) * 1.5f, 0f, 2.6f, 1f, 0.8f) }
                else { val r = ramp(t, 0f, 0.22f) * (1f - ramp(t, 0.60f, 0.74f)); val w = sin(t * 27f) * span(t, 0.30f, 0.66f, 0.1f); hip(0.5f * r, 0.8f * r); trunk(0.52f * r, 0.08f * w); p.foot(false, 3f, 0f, 1.5f * r, 0f); p.foot(true, -3f, 5f * r, -7f * r, 0.7f * r); p.hands(8f, 9f, 3f); p.hand(true, -2.5f, 17f + 1.6f * w, 17f, r); p.hand(false, 12f, 14f - 2f * w, -4f, r); head(-0.1f * r) }
                if (no > 0f) { feet(4.0f, 0f, 0.3f); if (n == 0) p.hands(5.5f + 11f * c, 27f - 2f * c, 3.5f, no) else p.hands(15.5f + 1.2f * c, 17f, 5f, no); head(0.05f, 0.75f * s * no, 0f) } }
            Deed.Ground -> { val d = ramp(t, 0.22f, 0.46f) * (1f - ramp(t, Landfall.UP, Landfall.UP + 0.22f)); val up = ramp(t, Landfall.UP, Landfall.UP + 0.3f); val q = sin(t * 5f) * d; val knock = sin(t * 27f) * span(t, 0f, 0.3f, 0.08f); val pat = sin(t * 22f) * span(t, Landfall.UP + 0.3f, Landfall.UP + 0.75f, 0.08f); val stiff = ramp(t, Landfall.UP + 0.75f, Landfall.UP + 0.95f)
                p[Pose.SPIN] = 1.42f * d; p[Pose.HOP] = -5.6f * d + 9f * hump(t - Landfall.UP - 0.10f, 0f, 0.16f); p[Pose.LONG] = 0.5f * d; hip(-1.0f * (1f - up) + 0.4f * stiff); trunk(-0.08f * stiff, 0.05f * q)
                p.foot(false, 3.2f + 0.8f * knock, 0f, 0f, 0.4f * d); p.foot(true, -3.2f + 0.8f * knock, 0f, -4.5f * d * max(0f, q), 0.4f * d); p.hands(9f, 8f, 3f); p.hands(15.5f + 1.2f * q, 21f, 5.5f, d); p.hands(5.5f + 1.5f * pat, 8f + 2f * pat, 6f, up * (1f - stiff)); p.hands(5f, 7.5f, -5f, stiff)
                head(0.22f * stiff - 0.10f * d, (if (n == 0) -1.15f else 1.15f) * d + 0.45f * sin(t * 2.6f) * stiff, 0.15f * q)
                for (i in 0..1) { val u = (t - 0.7f - 0.5f * i) / 1.1f; if (u in 0f..1f) box.put(toys.heart, Toybox.NONE, 4f + 3f * sin(u * 6f + i), 13f + 22f * u, 14f, 0f, kotlin.math.PI.toFloat() / 2f, 0f, 1.5f * soft(u / 0.15f) * soft((1f - u) / 0.25f)) } }
            // Not that! Arms crossed over the head and apart, the head from side to side.
            Deed.Nope -> { val k = ramp(t, 0f, 0.14f); val c = kotlin.math.cos(t * 11f); hip(-0.4f); trunk(-0.04f, 0.05f * c); feet(4.0f, 0f, 0.3f); p[Pose.LONG] = 0.9f * k; p.hands(5.5f + 11f * c, 27f - 2f * c, 3.5f, k); head(0.05f, 0.75f * sin(t * 11f) * k, 0f) }
            // Toes over the edge, down, down, nothing; back with a start; and a look at the player: well?
            Deed.Void -> { val c = t % 2.9f; val out = span(c, 0.1f, 1.65f, 0.25f); val feel = sin(c * 9f) * out; val back = hump(c - 1.75f, 0f, 0.16f); val ask = span(c, 1.95f, 2.85f, 0.15f); hip(-2.2f * out, -1.6f * out - 1.5f * back); trunk(-0.22f * out + 0.20f * ask, 0.05f * feel); p.foot(false, 2.6f, 0f, -1.0f * out, 0f, 0.2f); p.foot(true, -2.6f, -4.5f * out + 1.8f * feel, 11.5f * out, 0.5f * out)
                p[Pose.HOP] = 5f * back; p[Pose.LONG] = 0.8f * max(out, ask); p.hands(9f, 9f, 2f); p.hands(16f, 17f + 2.5f * feel, 0f, out); p.hands(17f, 18f, 5f, ask); head(-0.40f * out + 0.15f * ask, 0f, 0.35f * ask) }
            // On his belly at the edge, an arm over it; back with all he has; and down on his seat. She kicks, hangs, flies, sits.
            Deed.Rim -> { val pull = span(t, Larks.HEAVE, Larks.POP, 0.12f); val sit = ramp(t, Larks.POP, Larks.POP + 0.28f); val s = sin(t * 37f) * pull; val laugh = ramp(t, Larks.POP + 0.45f, Larks.POP + 0.6f); val l = sin(t * 15f + n)
                if (n == 0) {
                    val down = ramp(t, 0.02f, 0.2f) * (1f - sit); hip(-5.6f * down + 1.2f * pull, -4.4f * down - 2.0f * pull); trunk(1.30f * down - 0.95f * pull, 0f); p.foot(false, 4.6f, 0.4f, -4.2f * down + 7.0f * pull, 0.4f * down, 0.4f); p.foot(true, -4.6f, 0.4f, -5.2f * down, 0.6f * down, 0.4f)
                    val a = atan2(mx, mz).coerceIn(-1f, 1f); p[Pose.LONG] = 0.8f * down; p.hands(7f, 8f, 3f); val r = 16.0f - 4.0f * pull; p.hand(false, r * sin(a) + 1.6f, 5.0f + 3.0f * pull + 0.4f * s, r * cos(a), down); p.hand(true, r * sin(a) - 1.6f, 5.0f + 3.0f * pull + 0.4f * s, r * cos(a), down); head(-0.55f * down + 0.45f * pull, 0f, 0.05f * s)
                } else {
                    val air = span(t, Larks.POP, Larks.POP + 0.30f, 0.08f); val hang = 1f - ramp(t, Larks.POP - 0.02f, Larks.POP + 0.18f); val w = sin(t * 13f) * (1f - pull); hip(0f); trunk(0.10f * w * hang, 0.12f * w * hang); p[Pose.LONG] = 1.5f * hang + 0.7f * air
                    p.foot(false, 3.4f, 1.0f + 2.6f * max(0f, w) * hang, 2.8f * w * hang, 0.2f, 0.2f); p.foot(true, -3.4f, 1.0f + 2.6f * max(0f, -w) * hang, -2.8f * w * hang, 0.2f, 0.2f)
                    p.hand(true, -2.0f, 38.5f, 4.0f, hang); p.hand(false, 15.0f, 18f + 5f * w, 3f, hang * (1f - pull)); p.hand(false, 2.0f, 37.0f, 4.0f, hang * pull); p.hands(13f, 25f, 1f, air); head(0.30f * hang, 0f, 0.10f * w * hang)
                }
                if (sit > 0f) { was.set(p); hip(-4.6f, -1.4f); trunk(-0.16f + 0.20f * laugh + 0.06f * l * laugh, 0.06f * l * laugh); p.foot(false, 4.4f, 1.4f, 7.4f, -0.9f, 0.4f); p.foot(true, -4.4f, 1.4f, 7.4f, -0.9f, 0.4f); p[Pose.LONG] = 0f; p.hands(9.8f, 4.0f, -2.4f); p.hands(4.6f, 9.0f, 7.4f, laugh); head(0.24f * laugh + 0.10f * l * laugh, 0f, 0.14f * l * laugh)
                    p.mix(was, ramp(t, Larks.POP + 0.02f, Larks.POP + 0.34f))
                    val u = (t - Larks.POP - 0.22f) / 0.8f; box.strokes.puff(u, 8f, 1.5f, 1f, 1.0f); box.strokes.puff(u, -8f, 1.5f, -1f, 1.0f) }
                if (pull > 0.4f && n == 0) box.strokes.sweat(t); box.strokes.joy(span(t, Larks.POP + 0.5f, 2.3f, 0.12f), -5f) }
            // His mug: up with it; and turned over nothing comes out.
            Deed.Mug -> { val up = ramp(t, 0.15f, 0.55f) * (1f - ramp(t, 3.75f, 4.0f)); val w = sin(t * 4.4f); val over = ramp(t, 2.5f, 2.9f); hip(-0.3f, 0f, 0.4f * w); feet(3.2f, 0f, 0.3f); p[Pose.LONG] = 0.9f * up; trunk(-0.06f * up, 0.04f * w); p.hands(6f, 8f, 6f); p.hand(false, 5.0f + w, 29.5f, 3.2f, up); p.hand(true, -5.0f + w, 29.5f, 3.2f, up); head(0.30f * over + 0.12f * up, 0f, 0.10f * w)
                box.put(toys.mug, Toybox.RIGHT, 5.0f, HELD_MUG, 0f, 0f, 0f, 3.1416f * over + 0.12f * w * up, 3.7f * ramp(t, 0.1f, 0.45f) * (1f - ramp(t, 3.9f, 4.2f))) }
            // On the snow, legs out, soles to the warmth; a cup, and sooner or later on somebody's shoulder.
            Deed.Hearth -> { val y = ramp(t, 0f, 0.35f); val s = sin(t * 1.6f + n); val sip = span((t + 0.7f * n) % 2.6f, 1.2f, 2.0f, 0.2f); hip(-5.2f * y, -2.4f * y); trunk(-0.10f * y + 0.05f * sip, 0.12f * s); p.foot(false, 4.4f, 1.6f, 9.6f * y, -1.1f * y, 0.35f); p.foot(true, -4.4f, 1.6f, 9.6f * y, -1.1f * y, 0.35f)
                p[Pose.LONG] = 0.5f; p.hand(false, 6.4f, 7.6f, 12.0f, y); p.hand(true, -5.4f, 10.0f, 9.6f, y); p.hand(true, -1.4f, 14.6f, 9.6f, sip); box.put(toys.cup, Toybox.RIGHT, 0f, 1.8f, 1.0f, 0f, 0f, 0f, 1.2f * y); head(0.06f + 0.1f * sip, 0f, 0.14f * s) }
            Deed.Boo -> { val h = hump(t - 0.17f, 0f, 0.17f); val k = ramp(t, 0f, 0.08f); p[Pose.HOP] = 11f * h; p[Pose.LONG] = 0.35f * k; hip(-1.4f + 1.4f * h); trunk(-0.20f * k); feet(3f + 2f * h); p.hands(12.6f, 23.5f + 1.5f * sin(t * 30f), 2f, k); head(0.35f * k) }
            // The Knot. Two pulls that go through all of him; he looks at it, and nods. And then again, to be sure.
            Deed.Test -> { val c = t % 2.9f; val g = hump(c - 0.72f, 0.10f, 0.20f) + hump(c - 1.55f, 0.10f, 0.20f); val nod = sin((c - 2.0f) * 12.5f) * span(c, 2.0f, 2.75f, 0.12f); hip(-0.9f - 1.0f * g); trunk(0.10f - 0.18f * g + 0.04f * nod); feet(3.6f + 0.8f * g); p[Pose.LONG] = 0.5f * g
                val w = 6.0f + 6.5f * g; val y = 13.0f + 1.8f * g; p.hands(w, y, 10.4f); cord(0f, w, y, 11.2f, 2.6f * (1f - g), 1f); head(-0.30f + 0.12f * g - 0.28f * nod, 0f, 0.06f * sin(t * 2f)) }
            // The whole arm at the sun, a look at him, a boot that taps.
            Deed.Hurry -> { val s = if (mx < 0f) -1f else 1f; val k = ramp(t, 0f, 0.22f); val jab = abs(sin(t * 5.2f)); val tap = max(0f, sin(t * 10.4f)); hip(-0.2f); trunk(-0.12f * k, s * 0.12f * k); p.foot(false, 3.4f, 0f, 0f, 0f, 0.3f); p.foot(true, -3.4f, 0.5f * tap, 1.2f, -0.35f * tap, 0.3f); p[Pose.LONG] = 0.9f * k
                val r = s > 0f; p.hand(r, -s * 11.0f, 31.0f + 2.2f * jab, 3.0f, k); p.hand(!r, s * 8.4f, 8.6f, 1.4f); head(0.20f * k * (1f - 0.6f * ramp(t, 1.2f, 1.5f)), s * (-0.25f + 0.75f * span(t % 2.6f, 1.2f, 2.2f, 0.2f)), 0f) }
            Deed.Tie -> ties(t, TheKnot.TIGHT - 0.5f + 0.12f * n, 0f)
            // It was a knot. Now it is two ropes: this one, and this one.
            Deed.Undone -> if (t < TheKnot.TIGHT) ties(t, 99f, 0f) else if (t < TheKnot.HELPS) { val u = t - TheKnot.TIGHT; val k = ramp(u, 0f, 0.12f); val j = hump(u - 0.10f, 0.04f, 0.22f); val see = sin((u - 0.35f) * 5.4f) * ramp(u, 0.3f, 0.5f); val w = sin(u * 9f) * (1f - ramp(u, 0.3f, 1.2f))
                hip(-0.9f - 1.0f * j, -1.2f * j); trunk(-0.16f * j + 0.06f, 0.06f * see); feet(4.2f); p[Pose.LONG] = 0.5f * k; p.hands(6f + 7.5f * k, 15.5f + 2.5f * j, 8.0f); head(-0.10f, 0.75f * see, 0.12f * see)
                for (o in -1..1 step 2) piece(o * (6f + 7.5f * k), 15.0f + 2.5f * j, o * (6f + 7.5f * k) + 1.6f * w - o * 0.8f, 5.0f + 2.5f * j, 9.0f) }
                else { val s = if (mx < 0f) -1f else 1f; ties(t - TheKnot.HELPS, TheKnot.HOLDS - TheKnot.HELPS, s * 0.30f) }
            // His own is done long ago. Then over to him: a mitten at each end, slowly, and a nod when it holds.
            Deed.Teach -> { val s = if (mx < 0f) -1f else 1f; if (t < TheKnot.TIGHT + 0.25f) ties(t, TheKnot.TIGHT - 0.7f, 0f) else { val u = t - TheKnot.TIGHT - 0.25f; val k = ramp(u, 0.35f, 0.85f) * (1f - ramp(t, TheKnot.HOLDS, TheKnot.HOLDS + 0.3f)); val q = (t - TheKnot.HELPS) * 5.2f; val on = ramp(t, TheKnot.HELPS - 0.1f, TheKnot.HELPS + 0.3f); val done = t - TheKnot.HOLDS; val nod = sin(done * 11f) * span(done, 0.25f, 1.15f, 0.14f); val joy = ramp(done, 1.1f, 1.3f)
                val first = ramp(u, 0f, 0.38f); hip(-0.3f - 0.2f * first - 0.5f * k, 0f, s * 2.2f * k); trunk(-0.04f + 0.10f * first + 0.10f * k + 0.05f * nod, -s * 0.18f * k); feet(3.4f + 0.4f * first); p[Pose.LONG] = 0.9f * k + 0.5f * joy; p.hands(8.4f, 8.6f, 2.0f); val own = 1f - ramp(u, 0f, 0.38f); p.hands(9.2f, 16.0f, 10.2f, own); if (own > 0.1f) cord(0f, 9.2f * own + 8.4f * (1f - own), 8.6f + 7.4f * own, 2.8f + 8.2f * own, 0f, 1.25f * own, own)
                p.hand(s < 0f, s * (17.0f + 1.5f * sin(q) * on), 13.4f + 1.4f * cos(q) * on, 9.6f, k); p.hand(s > 0f, s * (9.5f - 1.5f * sin(q) * on), 13.4f - 1.4f * cos(q) * on, 11.0f, k); p.hands(11.5f, 25.5f, 2f, joy); head(-0.16f * k - 0.30f * nod + 0.16f * joy, s * (0.10f + 0.10f * joy)) } }
            // Stretched over the head, one after the other, and from side to side all together.
            Deed.Knots -> { val at = 0.13f * n; val up = ramp(t, at, at + 0.35f); val w = sin(t * 4.2f); val pull = hump(t - at - 0.55f, 0.06f, 0.2f); hip(0.3f * up, 0f, 0.7f * w * up); trunk(-0.08f * up, 0.08f * w * up); feet(3.6f, 0f, 0.3f); p[Pose.LONG] = 1.0f * up; val x = 1.6f * w * up; val y = 12.5f + 17.5f * up; val z = 10.4f - 7.0f * up; val wide = 6.5f + 2.5f * pull + 1.0f * up
                p.hand(false, x + wide, y, z); p.hand(true, x - wide, y, z); cord(x, wide, y, z + 0.8f, 2.0f * (1f - up), 1.25f); head(0.16f * up, 0f, 0.10f * w * up); if (n >= 4) box.strokes.joy(span(t % 2.4f, 0.9f, 2.0f, 0.2f)) }
            // He has hardly begun. Away with it; a breath; up with the goggles; and there it all is.
            Deed.Raise -> { val rope = 1f - ramp(t, TheKnot.LATE, TheKnot.LATE + 0.2f); val g = hump(t - 0.75f, 0.06f, 0.2f); val at = ramp(t, TheKnot.LATE + 0.25f, TheKnot.LIFTS - 0.1f) * (1f - ramp(t, TheKnot.LIFTS + 0.35f, TheKnot.LIFTS + 0.6f)); val push = ramp(t, TheKnot.LIFTS, TheKnot.LIFTS + 0.3f); val down = span(t, TheKnot.LOOKS, TheKnot.ENOUGH, 0.35f); val joy = ramp(t, TheKnot.ENOUGH, TheKnot.ENOUGH + 0.35f); val s = sin(t * 26f) * down
                hip(-0.9f - 1.2f * down + 1.2f * joy, -2.6f * down); trunk(0.08f + 0.52f * down - 0.18f * joy, 0.02f * s); feet(3.6f + 0.6f * down); p.hands(8.4f, 8.6f, 2f); val w = 6.0f + 5.0f * g; p.hands(w, 13.0f + 1.5f * g, 10.4f, rope); if (rope > 0.1f) cord(0f, w, 13.0f + 1.5f * g, 11.2f, 2.6f * (1f - g), 1f, rope)
                p.hands(rig.headHalf / rig.size + 0.6f, 20.5f + 5.0f * push, 6.4f, at); p[Pose.LONG] = 0.5f * down + 0.9f * joy; p.hands(13.5f, 13.0f + 0.5f * s, -2.5f, down); p.hands(13.5f, 20.0f + 1.5f * sin(t * 3f), 2.0f, joy); head(-0.10f - 0.38f * down + 0.30f * joy, 0.35f * sin((t - TheKnot.LOOKS) * 3.2f) * down) }
            // The map in one mitten, the other goes round like a mill: on, on.
            Deed.Onward -> { val s = if (mx < 0f) -1f else 1f; val r = s > 0f; val q = t * 8.5f; val on = 1f - ramp(t, TheKnot.LATE + 0.4f, TheKnot.LATE + 0.7f); val joy = ramp(t, TheKnot.ENOUGH + 0.1f, TheKnot.ENOUGH + 0.35f); hip(-0.3f); trunk(0.04f, -s * 0.08f); feet(3.5f); p[Pose.LONG] = 0.6f * on + 0.6f * joy
                p.hand(r, -s * 8.2f, 13.0f + 0.6f * sin(t * 3f), 8.6f); p.hand(!r, s * 7.4f, 9.0f, 2.4f); p.hand(!r, s * 11.5f, 19.0f + 3.2f * sin(q), 6.0f + 3.2f * cos(q), on); p.hand(!r, s * 11.5f, 27.0f, 2f, joy); head(0.06f, s * 0.55f * (1f - 0.5f * joy)); box.put(toys.map, if (r) Toybox.RIGHT else Toybox.LEFT, 0f, 3.6f, 1.6f, -0.2f, 0f, s * 0.10f, 0.78f) }
            // Toes over the edge. Everything in him wants back; he stays; and then he is as tall as he is.
            Deed.Stand -> { val low = span(t, 0.1f, 2.5f, 0.35f); val s = sin(t * 15f) * low * (1f - 0.6f * ramp(t, 1.2f, 2.2f)); val k = ramp(t, 2.5f, 2.9f); val b = sin(t * 2.1f); hip(-1.6f * low + 0.6f * k, -2.8f * low); trunk(0.62f * low - 0.14f * k, 0.07f * s); feet(3.8f, 0.8f * low, 0.3f); p[Pose.LONG] = 0.7f * low + 0.25f * k
                p.hand(false, 15.0f, 15.5f + 3.5f * s, -1.5f, low); p.hand(true, -15.0f, 15.5f - 3.5f * s, -1.5f, low); p.hands(9.6f, 9.4f + 0.4f * b, 1.0f, k); head(-0.42f * low + 0.20f * k, 0.30f * sin(t * 2.4f) * low); box.strokes.joy(span(t % 2.6f, 0.7f, 2.0f, 0.2f) * k) }
            else -> {}
        }
    }

    /** A piece of the pale rope from ([x], [y]) to ([x2], [y2]), all of it [z] before the feet. */
    private fun piece(x: Float, y: Float, x2: Float, y2: Float, z: Float, k: Float = 1f) { val dx = x2 - x; val dy = y2 - y; box.put(toys.lace, Toybox.NONE, x, y, z, 0f, 0f, atan2(-dx, dy), 0.95f * k, kotlin.math.sqrt(dx * dx + dy * dy) * k) }
    /** The short rope between two mittens [w] to either side of [x], its middle [sag] lower, an end out of each mitten, and the knot, [knot] times as big as on a coat. */
    private fun cord(x: Float, w: Float, y: Float, z: Float, sag: Float, knot: Float, k: Float = 1f) { for (s in -1..1 step 2) { piece(x + s * w, y, x, y - sag, z, k); piece(x + s * (w + 0.4f), y, x + s * (w + 1.8f), y - 5.5f, z - 0.4f, k) }; box.put(toys.eight, Toybox.NONE, x, y - sag, z + 0.9f, 0f, 0f, 1.5708f, knot * k) }
    /** Round and through, the nose in it; at [tight] one pull, and there it is, held out for all. [turn]: the head to somebody who shows how. */
    private fun ties(t: Float, tight: Float, turn: Float) { val q = t * 7.5f; val g = ramp(t, tight, tight + 0.10f); val pull = hump(t - tight - 0.12f, 0.05f, 0.22f); val grows = ramp(t, 0.35f, min(tight, 1.7f)); val a = 1f - g
        hip(-0.8f - 0.9f * pull + 0.5f * g); trunk(0.14f - 0.18f * g, 0.03f * sin(q) * a); feet(3.4f); p[Pose.LONG] = 0.35f * g; val w = 4.6f + 4.6f * g + 2.0f * pull; val y = 12.6f + 3.4f * g
        p.hand(false, w + 1.3f * sin(q) * a, y + 1.5f * cos(q) * a, 10.2f); p.hand(true, -w - 1.3f * sin(q + 1.4f) * a, y - 1.5f * cos(q) * a, 10.2f); cord(0f, w, y, 11.0f, 3.0f * a, 0.35f * grows + 0.90f * g); head(-0.36f * a + 0.14f * g, turn, 0.07f * sin(q * 0.5f) * a) }

    /** One end of the map each, back and forth; then the second of them ([n] 1) sits down, and the first has it. */
    private fun mine(t: Float, n: Int) {
        val lost = ramp(t, 2.75f, 2.95f); val s = sin(t * 6.4f) * (1f - lost) * ramp(t, 0.2f, 0.5f); val own = if (n == 0) s else -s
        if (n == 0) {
            val up = ramp(t, 3.2f, 3.5f); hip(-1.8f * (1f - up), -2.2f * max(0f, own) - 2.6f * hump(t - 3.0f, 0.02f, 0.2f)); trunk(0.10f - 0.34f * own - 0.1f * lost); p.foot(false, 3.2f, 0f, 3.6f * (1f - up), -0.2f); p.foot(true, -3.2f, 0f, -1.4f, 0.2f, 0.2f)
            p.hand(false, 3.4f + 3.6f * up, 12.4f + 13f * up, 8.6f - 2.4f * s - 4f * up); p.hand(true, -3.4f - 3.6f * up, 12.4f + 13f * up, 8.6f - 2.4f * s - 4f * up); p[Pose.LONG] = 0.3f * up; head(0.05f + 0.15f * up, 0.25f * sin(t * 11f) * (1f - lost))
            box.put(toys.map, Toybox.NONE, 0f, 13.0f + 15f * up, (18f - 2.4f * s) * (1f - up) + 5f * up, 0f, 1.5708f * (1f - up), 0f, 1.1f)
        } else {
            hip(-1.8f - 3.0f * lost, -2.2f * max(0f, own) - 3.4f * lost); trunk(0.10f - 0.34f * own - 0.30f * lost * (1f - ramp(t, 3.1f, 3.5f))); p.foot(false, 3.2f + lost, 1.4f * lost, 3.6f + 2.8f * lost, -0.2f - 0.6f * lost); p.foot(true, -3.2f - lost, 1.4f * lost, -1.4f + 7.8f * lost, 0.2f - 1.0f * lost, 0.2f)
            p.hands(3.4f, 12.4f, 8.6f + 2.4f * s, 1f - lost); p.hands(9.4f, 4.6f, -3.4f, lost); head(0.05f - 0.1f * lost, 0.25f * sin(t * 11f) * (1f - lost), 0.2f * lost)
        }
    }

    /** On the load, boots up on the rim: a sip, and a wave to his people; [slip]: it goes down under him, and there go the arms. Also for whoever really rides ([Figure.boxed]). */
    fun king(t: Float, slip: Boolean = false) {
        if (slip) { val s = sin(t * 23f); hip(2.4f, -2f); trunk(-0.30f, 0.10f * s); p.foot(false, 4.2f, 13f + s, 10.5f, -0.9f, 0.3f); p.foot(true, -4.2f, 13f - s, 10.5f, -0.9f, 0.3f); p[Pose.LONG] = 0.3f; p.hands(11.6f, 25.5f + 1.2f * s, 1f); head(0.10f); return }
        val c = t % 4.8f; val sip = span(c, 3.0f, 4.3f, 0.25f); val w = sin(t * 4.2f); val s = sin(t * 1.1f)
        hip(2.4f, -2f); trunk(-0.24f - 0.10f * sip, 0.06f * s); p.foot(false, 2.2f, 11.4f, 10.2f, -0.9f, 0.25f); p.foot(true, -1.6f, 13.2f, 10.8f, -0.9f, -0.15f)
        p.hand(false, 6.8f, 13.8f, 7.8f); p.hand(false, 1.8f, 18.4f, 10.2f, sip); p.hand(true, -10.8f + 0.8f * w, 23.6f, 2.6f); p[Pose.LONG] = 0.12f
        box.put(toys.cup, Toybox.LEFT, 0f, 1.6f, 1.2f, -0.7f * sip, 0f, 0f, 1.25f)
        head(0.16f + 0.10f * sip, 0.5f * s * (1f - sip), 0.10f * w * (1f - sip))
    }

    /** In the basket, the bad foot up on the rim for everybody to see, a cup in his hand; a sip, a sigh, a wave to the players. When it slips he holds on with everything he has, but for the tea. */
    fun patient(t: Float, slip: Boolean = false) {
        val c = t % 5.2f; val sip = span(c, 2.2f, 3.6f, 0.25f); val w = sin(t * 7f); val hi = span(c, 3.9f, 5.1f, 0.2f); val s = sin(t * 23f)
        hip(2.0f, -2.6f); trunk(-0.26f - 0.08f * sip, if (slip) 0.10f * s else 0.05f * sin(t * 1.1f)); p.foot(false, 3.4f, 6.6f, 6.0f, -0.3f, 0.2f); p.foot(true, -2.6f, 14.6f + (if (slip) s else 0.5f * sin(t * 2.3f)), 12.4f, -1.05f, 0.1f); p[Pose.LONG] = 0.6f
        p.hand(false, 9.4f, 14.6f, 7.0f); p.hand(false, 2.6f, 18.6f, 10.0f, sip); p.hand(true, -9.8f, 12.6f, 2.4f); if (slip) p.hand(true, -10.8f, 25f + 1.2f * s, 1f) else p.hand(true, -13.6f + 2.8f * w, 25f, 2f, hi)
        box.put(toys.cup, Toybox.LEFT, 0f, 1.6f, 1.2f, -0.7f * sip, 0f, 0f, 1.35f); head(0.12f + 0.10f * sip, 0f, 0.14f * w * hi)
    }

    fun face(d: Deed, t: Float, n: Int): Face = when (d) {
        Deed.Stamps -> if (t % STAMPS > 3f * LEAP) Face.Open else Face.Joy
        Deed.Rim -> if (t > Larks.POP + 0.05f) Face.Joy else if (t < Larks.HEAVE) Face.Fright else Face.Effort
        Deed.Hail, Deed.Count -> Face.Joy
        Deed.Please -> if (n >= Plea.CARRIES) Face.Effort else if (t % 3.8f < 2.6f) Face.Open else Face.Worry
        Deed.Puppet -> Face.Joy
        Deed.Bounce -> if (t < 0.3f) Face.Open else Face.Joy
        Deed.Ground -> if (t < 0.4f) Face.Fright else if (t < Landfall.UP - 0.25f) Face.Joy else if (t < Landfall.UP + 0.75f) Face.Fright else Face.Open
        Deed.Nope -> Face.Worry
        Deed.Balk -> if (t < 0.42f) Face.Effort else if (t < 0.8f) Face.Fright else Face.Worry
        Deed.Void -> if (t % 2.9f in 1.65f..1.95f) Face.Fright else Face.Worry
        Deed.Achoo -> if (t < Sneeze.NOSE) (if (Sneeze.breath(t) > 0.5f) Face.Open else Face.Effort) else if (t < Sneeze.OUT) Face.Fright else if (t < Sneeze.SMALL) Face.Joy else Face.Fright
        Deed.Hush -> if (t < 0.4f) Face.Worry else if (t < Sneeze.OUT) Face.Fright else if (t < Sneeze.SMALL - (if (n == 2) 0.35f else 0f)) Face.Joy else if (n == 2 && t < Sneeze.SMALL + 0.35f) Face.Effort else Face.Fright
        Deed.Sight -> if (n == Figure.FITZ && t < 0.85f) Face.Worry else if (t < (if (n == Figure.EVAN) 0.85f else 0.3f)) Face.Open else Face.Joy
        Deed.Down -> if (t < 1.5f) Face.Open else Face.Joy
        Deed.Push, Deed.Reach, Deed.Shove -> Face.Effort
        Deed.Pushed, Deed.Brink, Deed.Alarm, Deed.Gape, Deed.Eek -> Face.Fright
        Deed.Post -> if (t % 3.4f in 2.4f..3.1f) Face.Fright else Face.Effort
        Deed.Ear -> Face.Blink
        Deed.Stamp, Deed.Shade -> Face.Open
        Deed.Mine -> if (t < 2.75f) Face.Effort else if (t < 3.2f) Face.Fright else Face.Joy
        Deed.Base, Deed.Mid -> Face.Effort
        Deed.Half -> if (t < FALLS) Face.Effort else if (t < FALLS + DROPS + 0.1f) Face.Open else if (t in 3.45f..3.95f) Face.Blink else Face.Joy
        Deed.Leap, Deed.Between, Deed.Cold -> Face.Worry
        Deed.Boo -> Face.Fright
        Deed.Sprawl -> Face.Fright
        Deed.Show -> if (n == COIL || n == SKI) (if (t < 1.4f) Face.Worry else if ((t * 0.9f).toInt() % 2 == 0) Face.Blink else Face.Worry) else Face.Joy
        Deed.Mug -> if (t < 2.6f) Face.Open else Face.Worry
        Deed.Hearth -> Face.Joy
        Deed.Hold -> Face.Effort
        Deed.Stream -> if (t < 1.1f) Face.Fright else Face.Joy
        Deed.Ouch -> if (t < 0.9f) Face.Fright else Face.Worry
        Deed.Limp, Deed.Aid -> Face.Effort
        Deed.Cured -> if (t < 0.55f) Face.Open else Face.Joy
        Deed.High, Deed.Await, Deed.Peek -> Face.Open
        Deed.Hide -> if (t % 3f > 2.3f) Face.Worry else Face.Joy
        Deed.Tug -> if (t % 2.6f < 1.5f) Face.Open else Face.Joy
        Deed.Sink -> Face.Worry
        Deed.Fit -> if (n == 0 || t < 0.9f) Face.Open else Face.Joy
        Deed.Stitch -> if (t % 1.7f > 1.55f) Face.Blink else Face.Open
        Deed.Don -> Face.Effort
        Deed.Look -> if (t < 0.7f) Face.Open else Face.Joy
        Deed.Snap -> if (t < 0.7f) Face.Fright else Face.Worry
        Deed.Stuff -> if (t < 2.3f) Face.Effort else Face.Joy
        Deed.Sew -> if (t % 0.95f < 0.12f) Face.Blink else Face.Effort
        Deed.Hoist -> if (t < 1.05f) Face.Effort else if (t < 2.75f) Face.Fright else Face.Joy
        Deed.Give -> if (n == 0) Face.Joy else Face.Worry
        Deed.Want -> if (n == 1 && t < 0.7f) Face.Worry else Face.Open
        Deed.Rest -> if (t % 3.4f > 2.9f) Face.Blink else Face.Joy
        Deed.Idle -> if (t % 4.4f < 2.6f) Face.Worry else Face.Open
        Deed.Write -> if (t % 2.9f > 2.75f) Face.Blink else Face.Open
        Deed.Proffer -> if (n == 1 && t > 2.1f) Face.Worry else Face.Joy
        Deed.Tally -> Face.Open
        Deed.Sip -> if (t % 2.4f in 0.45f..1.5f) Face.Blink else Face.Joy
        Deed.Drained -> if (t % 1.7f > 0.9f) Face.Open else Face.Worry
        Deed.Halt -> if (t < 0.7f) Face.Fright else Face.Worry
        Deed.Sup -> if ((t + 0.5f * n) % 2.7f in 0.8f..1.7f) Face.Blink else Face.Joy
        Deed.Bar -> if (t < 2.0f) Face.Effort else Face.Joy
        Deed.Lend -> if (n == 1) Face.Joy else Face.Worry
        Deed.Brave -> if (t in 0.9f..2.1f) Face.Worry else if (t in 2.4f..2.9f) Face.Blink else Face.Joy
        Deed.Wide, Deed.Bear, Deed.File, Deed.Shine, Deed.Clear -> if (t % 3.1f > 2.95f) Face.Blink else Face.Joy
        Deed.Dazzle -> if (t < 0.55f) Face.Blink else Face.Joy
        Deed.Test -> if (t % 2.9f < 1.9f) Face.Effort else Face.Open
        Deed.Hurry -> if (t % 2.6f > 2.45f) Face.Blink else Face.Open
        Deed.Tie -> if (t < TheKnot.TIGHT - 0.3f + 0.12f * n) Face.Open else Face.Joy
        Deed.Undone -> if (t < TheKnot.TIGHT) Face.Effort else if (t < TheKnot.TIGHT + 0.45f) Face.Fright else if (t < TheKnot.HELPS) Face.Worry else if (t < TheKnot.HOLDS + 0.1f) Face.Effort else Face.Joy
        Deed.Teach -> if (t in TheKnot.TIGHT..TheKnot.TIGHT + 0.5f) Face.Worry else if (t < TheKnot.HOLDS) Face.Open else Face.Joy
        Deed.Raise -> if (t < TheKnot.LATE) Face.Effort else if (t < TheKnot.LIFTS) Face.Worry else if (t < TheKnot.LOOKS + 0.9f) Face.Fright else if (t < TheKnot.ENOUGH) Face.Open else Face.Joy
        Deed.Onward -> if (t < TheKnot.LIFTS) Face.Open else Face.Joy
        Deed.Stand -> if (t < 1.1f) Face.Fright else if (t < 2.5f) Face.Open else Face.Joy
        Deed.Heap -> if (t < 0.7f) Face.Blink else Face.Joy
        Deed.Phew -> if (t < 1.1f) Face.Worry else Face.Joy
        Deed.Heft -> if (t < 2.1f) Face.Effort else Face.Worry
        else -> Face.Joy
    }

    /** On the spot, a boot up at every beat. */
    private fun march(t: Float) { val s = sin(t * MARCH); hip(-0.5f + 0.7f * abs(s)); p.foot(false, 3.0f, 4.2f * max(0f, s), 1.6f * max(0f, s), 0f, 0.1f); p.foot(true, -3.0f, 4.2f * max(0f, -s), 1.6f * max(0f, -s), 0f, 0.1f) }
    /** The lamp in [hand], its middle [up] over the mitten, and its rays, which come and go. */
    private fun light(hand: Int, up: Float, k: Float, t: Float) { box.put(toys.light, hand, 0f, up, 1.0f, 0f, 0f, 0f, 1.15f * k); box.put(toys.gleam, hand, 0f, up, 1.2f, 0f, 0f, 0.35f * sin(t * 2f), (0.80f + 0.08f * sin(t * 7f)) * k) }

    companion object {
        /** [Deed.Bear], [Deed.File]: half a circle a step, radians a second. */ private const val MARCH = 8f
        /** [Deed.Tally]: for each of them, s. */ private const val TICKS = 0.26f
        /** [Deed.Half]: when the pancake leaves the mitten, and how long it falls, s. */
        const val FALLS = 2.40f; const val DROPS = 0.5f
        /** [Deed.Show] with one of Hob's things between the mittens, by number, and how far over them its middle is, mm. */
        const val COIL = 5; const val SKI = 6; const val KETTLE = 7; const val HELD_COIL = 16f; const val HELD_SKI = 11f; const val HELD_KETTLE = 7.5f; const val HELD_MUG = 9.5f
        /** [Deed.Stuff]: the bedroll is off the ground, s. */ const val TAKES = 0.34f
        /** An open mitten lies nearly level, tipped to somebody who looks down on it, radians. */
        private const val FLAT = -1.0f
        /** One leap of [Deed.Stamps], seconds; three of them and the listening after. */
        const val LEAP = 0.62f; const val STAMPS = 3.1f
    }
}
