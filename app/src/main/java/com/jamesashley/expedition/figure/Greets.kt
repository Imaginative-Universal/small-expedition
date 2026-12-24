package com.jamesashley.expedition.figure

import kotlin.math.abs
import kotlin.math.sin

/** The poses for being on the player's hand ([Aloft]) and for touching a fingertip ([Notice]). [n] tells apart those who do the same. No allocation. Main thread only. */
internal class Greets(rig: Rig, p: Pose, box: Toybox) : Poser(rig, p, box) {
    /** How far Fitz has his lantern up in his hand, 0..1. */
    var lamp = 0f; private set
    fun begin() { lamp = 0f }

    fun pose(d: Deed, t: Float, n: Int) {
        when (d) {
            // Is it safe? One foot out, twice; it gives a little.
            Deed.Toe -> { val a = hump(t - 0.17f, 0f, 0.13f) + hump(t - 0.43f, 0f, 0.13f)
                hip(-1.7f, -1.8f); trunk(-0.12f + 0.10f * a); p.foot(false, 2.6f, 0f, -1.4f, 0f, 0.3f); p.foot(true, -2.0f, 2.6f * (1f - a), 8.2f, 0.35f * (1f - a), 0.1f); p.hands(10.6f, 11.5f + 1.5f * a, 0.5f); head(-0.42f) }
            // Over the edge with the legs, and they swing.
            Deed.Dangle -> { val w = t * (if (rig.id == Figure.DOT) 6.2f else 4.2f); val s = sin(w); hip(-4.7f, -1.2f, 0.4f * sin(t * 1.3f)); trunk(-0.08f + 0.05f * sin(t * 1.3f + n), 0.07f * sin(w * 0.5f))
                p.foot(false, 2.8f, -2.6f + 0.6f * s, 6.4f + 1.8f * s, 0.35f - 0.35f * s, 0.15f); p.foot(true, -2.8f, -2.6f - 0.6f * s, 6.4f - 1.8f * s, 0.35f + 0.35f * s, 0.15f)
                p.hands(6.8f, 2.0f, -2.4f); val down = span(t % 6f, 1.2f, 3.4f, 0.4f); head(0.10f - 0.55f * down, 0.35f * sin(t * 0.8f), 0.08f * s) }
            // Hands on his knees, a look down, and back from there with both arms going round.
            Deed.Over -> { val low = span(t, 0f, 1.25f, 0.22f); val back = span(t, 1.2f, 2.0f, 0.12f); val phew = ramp(t, 2.0f, 2.3f); val a = t * 21f
                hip(-1.6f * low - 1.2f * back, -1.6f * low, 0f); trunk(0.60f * low - 0.34f * back + 0.10f * phew); feet(3.2f); p.hands(4.4f, 6.2f, 5.6f, low)
                p.hand(false, 9.6f, 14f + 6f * sin(a), 5f * kotlin.math.cos(a), back); p.hand(true, -9.6f, 14f - 6f * sin(a), -5f * kotlin.math.cos(a), back)
                p.hand(true, -1.6f, 11.4f, 8.8f, phew); p.hand(false, 1.8f, 12.6f, 8.6f, phew); head(-0.75f * low + 0.25f * back, 0.45f * sin(t * 13f) * span(t, 2.1f, 2.8f, 0.1f)) }
            // Down, small, and hold on: to the thumb, or to whoever is next.
            Deed.Cling -> { val s = sin(t * 13f + n * 1.9f); hip(-4.7f, -0.6f, 0.3f * s); p.foot(false, 3.9f, 0f, 5.0f, -0.12f, 0.35f); p.foot(true, -3.9f, 0f, 5.0f, -0.12f, 0.35f)
                if (n < 0) { trunk(0.42f, 0.04f * s); p.hand(false, 4.6f, 7.4f, 10.6f); p.hand(true, -4.6f, 8.8f, 10.6f); head(-0.05f, 0.55f, 0.18f) }
                else { val left = n % 2 == 0; val k = if (left) 1f else -1f; trunk(0.26f, 0.13f * k + 0.05f * s); p.hand(left, -k * 8.4f, 1.8f, 0.6f); p.hand(!left, k * 8.8f, 8.6f, 3.2f); head(-0.16f, 0.3f * sin(t * 2.3f + n), 0.12f * k) } }
            // As near as the hand goes: who is that? Mittens round the eyes, then a big wave right under the nose.
            Deed.Peer -> { val c = t % 4.4f; val see = span(c, 0f, 2.3f, 0.25f); val w = sin(t * 12f) * (1f - see)
                hip(0.2f - 0.4f * see, 0.8f, 1.1f * sin(t * 1.7f) * see); trunk(0.26f * see + 0.05f, 0.16f * sin(t * 1.7f) * see); feet(2.8f); p.hands(9f, 9f, 2f); p.hands(7.6f, 20.8f, 6.4f, see)
                p.hand(true, -11.4f + 2.2f * w, 22.5f, 3.4f, 1f - see); p[Pose.HOP] = 2.2f * abs(sin(t * 6f)) * (1f - see) }
            // To the mouth, and off it goes with the whole arm.
            Deed.Kiss -> { val up = ramp(t, 0f, 0.3f); val go = ramp(t, 0.75f, 1.05f); val end = ramp(t, 1.9f, 2.2f); val k = up * (1f - end); val smack = hump(t - 0.6f, 0.05f, 0.12f)
                hip(-0.8f * smack + 0.5f * go * k); trunk(-0.10f * k + 0.30f * go * k, 0f); feet(2.6f); p.hands(8f, 8f, 1.5f); p.hand(true, -0.8f - 9.4f * go, 13.6f + 8.4f * go, 9.4f - 2.4f * go, k); p.hand(false, 8.6f, 7.4f, -1.8f, k); p[Pose.LONG] = 0.28f * go * k; p[Pose.HOP] = 2.6f * hump(t - 1.0f, 0f, 0.2f)
                // And there it goes.
                val u = ((t - 0.85f) / 1.3f); if (u in 0f..1f) box.put(toys.heart, Toybox.NONE, -6f + 13f * u + 2.5f * sin(u * 7f), 21f + 15f * u, 10f + 34f * u, 0f, 0f, 0.35f * sin(u * 9f), 1.5f * soft(u / 0.15f) * soft((1f - u) / 0.25f)) }
            // Heels together, mitten to the hood.
            Deed.Salute -> { val k = span(t, 0f, 1.7f, 0.12f); hip(0.35f * k); trunk(-0.09f * k); p.foot(false, 1.9f, 0f, 0f, 0f, 0.35f); p.foot(true, -1.9f, 0f, 0f, 0f, 0.35f); p.hands(6.6f, 6.4f, 0.8f); p.hand(true, -7.8f, 20.6f, 5.6f, k); head(0.08f * k) }
            // The lantern as high as he can: now who might you be?
            Deed.Lamp -> { val k = ramp(t, 0f, 0.45f); val s = sin(t * 1.5f); lamp = k; hip(0.5f * k, 0f, 0.5f * s); trunk(0.14f * k, 0.10f * s); feet(3f); p.hands(7f, 7f, 1.5f); p.hand(true, -8.8f + 1.2f * s, 25.5f, 6.4f, k); p.hand(false, 5.4f, 19.6f, 7.6f, k * span(t % 5f, 1f, 3.4f, 0.3f)); p[Pose.LONG] = 0.30f * k; head(0f, 0f, 0.12f * s) }
            // From behind Bram: a very small wave.
            Deed.Shy -> { val out = 0.5f + 0.5f * sin(t * 1.4f); hip(-2.0f + 0.8f * out, 0f, 3.2f * out); trunk(0.18f, -0.14f * out); feet(3.0f); p.hand(false, 4.2f, 11.6f, 6.6f); p.hand(true, -6.4f + 1.0f * sin(t * 12f), 13.5f + 2f * out, 6.4f, out); head(0f, 0f, -0.14f * out) }
            // On a hand that does not move one may sleep: leaning on each other.
            Deed.Doze -> { val down = ramp(t, 0.2f, 1.2f); val b = sin(t * 1.6f + n * 0.4f); val k = if (n % 2 == 0) 1f else -1f; hip(-4.7f * ramp(t, 0f, 0.4f), -1f); p.foot(false, 3.0f, 0f, 5.8f, -0.4f, 0.3f); p.foot(true, -3.0f, 0f, 5.4f, -0.4f, 0.3f)
                trunk(0.14f + 0.12f * down + 0.03f * b, 0.20f * k * down); p.hand(false, 2.6f, 5.4f, 6.8f); p.hand(true, -2.6f, 4.8f, 7.0f); head(-0.42f * down + 0.04f * b, 0f, 0.26f * k * down) }
            // Mitten on fingertip ([Figure.touch] has that hand): a jump for joy.
            Deed.Five -> { val h = abs(sin(t * 7f)) * (1f - ramp(t, 0.9f, 1.3f)); hip(-0.4f); trunk(-0.04f, 0.10f * sin(t * 9f)); feet(2.8f); p.hands(9.8f, 14f + 6f * h, 2f); p[Pose.HOP] = 3.2f * h; head(0.12f) }
            else -> {}
        }
    }

    fun face(d: Deed, t: Float): Face = when (d) {
        Deed.Toe -> Face.Worry
        Deed.Over -> if (t < 0.5f) Face.Open else if (t < 2.0f) Face.Fright else Face.Worry
        Deed.Cling -> if ((t + rig.id * 0.7f) % 2.6f < 1.3f) Face.Fright else Face.Effort
        Deed.Peer -> if (t % 4.4f < 2.2f) Face.Open else Face.Joy
        Deed.Lamp -> if (t < 1.6f) Face.Open else Face.Joy
        Deed.Shy -> if (sin(t * 1.4f) > -0.2f) Face.Open else Face.Worry
        Deed.Doze -> if (t > 0.8f) Face.Blink else Face.Open
        else -> Face.Joy
    }
}
