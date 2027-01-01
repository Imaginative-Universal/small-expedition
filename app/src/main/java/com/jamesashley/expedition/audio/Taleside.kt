package com.jamesashley.expedition.audio

import com.jamesashley.expedition.sim.P3

/** Seconds into Bram's sneeze: the mitten; they breathe again (NOSE, OUT in figure/Sneeze.kt). */
internal const val NOSED = 1.45f
internal const val RELIEVED = 2.25f

/**
 * One moment that can be heard in the small stories of single expeditions (figure/Tales.kt, poses in Plays.kt): seconds into a climber's [Tale], when it is seen;
 * [snd] of the figure itself, or [word] in their own voice; [one]: a crowd does it together, and one of them is enough; [only]: of all who have a part in it, this climber.
 */
internal enum class Tale(vararg val beats: Beat) {
    /** 2: Dot looks down the zip line, and cannot wait; Bram pushes, Evan digs in his heels; at the edge; round the pole; safe again. */
    Down(Beat(1.75f, word = Word.JOY, gain = 0.7f)),
    Push(Beat(0.10f, Snd.HEAVE)),
    Pushed(Beat(0.15f, Snd.SCUFF)),
    Brink(Beat(0.05f, word = Word.WORRY)),
    Post(Beat(0.45f, Snd.CHATTER)),
    Wild(Beat(0.15f, word = Word.JOY, gain = 0.8f)),
    /** 6: the boot lands; what she hears with an ear on it; up as if stung; the ledge is gone; and all the air out. */
    Stamp(Beat(0.46f, Snd.STAMP)),
    Ear(Beat(0.55f, Snd.ICE_GROAN, 1.25f, 0.30f)),
    Alarm(Beat(0.08f, word = Word.WORRY)),
    Gape(Beat(0.12f, Snd.OH, one = true)),
    Phew(Beat(0.45f, Snd.PHEW, one = true)),
    /** 7: over the lantern, and flat; "oh", to it; the bandage is there; hop, hop, between the two; tea, in the basket and on the way up; and at the top it has never been better. */
    Sprawl(Beat(0.02f, Snd.CLATTER), Beat(0.24f, Snd.PUFF, 1.1f, 0.6f)),
    Ouch(Beat(0.45f, Snd.MIFFED), Beat(0.86f, Snd.FLIT, 1.35f, 0.35f)),
    Limp(Beat(0.36f, Snd.STEP), Beat(0.73f, Snd.STEP), Beat(1.10f, Snd.STEP)),
    Patient(Beat(2.45f, Snd.SLURP), Beat(18.05f, Snd.SLURP, 1.06f, 0.8f)),
    Cured(Beat(0.70f, word = Word.JOY)),
    /** 7: Fitz on the load drinks his tea; Bram tries to lift it, twice, and wipes his brow; it slips, and nobody can look. */
    King(Beat(3.35f, Snd.SLURP)),
    Heft(Beat(0.68f, Snd.HEAVE), Beat(1.48f, Snd.HEAVE, 0.92f), Beat(2.25f, Snd.PHEW, 0.9f)),
    Eek(Beat(0.05f, Snd.OH, 1.1f, one = true)),
    /** 8: the basket goes down under Hob. */
    Slips(Beat(0.05f, word = Word.WHOOP, gain = 0.8f)),
    /** In a gust on a ledge: he holds on for two; she flies like a flag, and after the fright she likes it. */
    Hold(Beat(0.45f, Snd.HEAVE, 0.95f, 0.8f)),
    Stream(Beat(1.20f, word = Word.WHOOP, gain = 0.6f)),
    /** 6: "ah", "ah", "AAAH", and a mitten; nothing, for as long as they hold their breath; out with it; and then Evan's (figure/Sneeze.kt). */
    Achoo(Beat(0.05f, Snd.AH, 1f, 0.6f), Beat(0.45f, Snd.AH, 1.14f, 0.9f), Beat(0.88f, Snd.AHH), Beat(NOSED, Snd.NOSE)),
    Hush(Beat(RELIEVED, Snd.RELIEF, one = true), Beat(3.0f, Snd.TSCHI, only = 4)),
    /** 1: Evan flat on the rock, and he hugs it; he is seen; up; and nothing has happened (figure/Landfall.kt). */
    Ground(Beat(0.46f, Snd.PUFF, 1.15f, 0.7f), Beat(0.62f, Snd.HUG), Beat(1.95f, Snd.OH, 1.15f, 0.6f), Beat(2.42f, Snd.STEP), Beat(2.80f, Snd.HUMS)),
    /** 5: a hare on the tent's cloth, twice; a wolf that bites, twice (figure/Shadows.kt). */
    Puppet(Beat(0.32f, Snd.HARE), Beat(1.10f, Snd.HARE, 1.12f, 0.9f), Beat(2.02f, Snd.WOLF), Beat(2.73f, Snd.SNAP_AT), Beat(3.23f, Snd.SNAP_AT, 1.08f)),
    /** Only a hand leads on ([Pleading] asks for it): no, not a rope; and one tries the air with a boot. */
    Nope(Beat(0.18f, word = Word.NO)),
    Please, Void(Beat(0.40f, Snd.SCUFF, 1.2f, 0.4f), Beat(1.72f, word = Word.WORRY, gain = 0.7f)),
    /** Any mountain: over the edge, and up again by the mitten; that was funny. */
    Rim(Beat(0.05f, Snd.OH, 1.1f, one = true), Beat(0.62f, Snd.HEAVE, 1.05f, one = true), Beat(1.70f, Snd.GIGGLE, one = true)),
    /** Any mountain: two mittens together over a rim; two with one map, and one of them sits down. */
    Clasp(Beat(0.32f, Snd.PAT, 1.2f, 0.7f, one = true)),
    Mine(Beat(0.5f, word = Word.WORRY, gain = 0.6f, one = true), Beat(2.88f, Snd.PUFF, 1.2f, 0.5f, one = true)),
    /** Free Climb: after the cap in vain, laughed at, had back; the tower stands, and does not. */
    Leap(Beat(0.04f, Snd.OH, one = true)),
    Laugh(Beat(0.15f, Snd.GIGGLE, one = true)),
    Hooray(Beat(0.10f, word = Word.JOY)),
    Base(Beat(0.95f, Snd.HEAVE, one = true)),
    Top(Beat(0.70f, word = Word.WHOOP, gain = 0.6f)),
    Heap(Beat(0.02f, Snd.PUFF, 0.85f, 0.9f, one = true), Beat(0.75f, Snd.GIGGLE, one = true)),
    /** Two Left (figure/TwoLeft.kt): thrown over to a ledge; that one, please; not that one; the mitten goes on; what a hand; and the thumb up. */
    Lob(Beat(0.32f, Snd.FLIT, 1.25f, 0.9f)),
    Hop(Beat(0.10f, word = Word.JOY)),
    Sink(Beat(0.25f, Snd.PHEW, 0.9f, 0.6f)),
    Don(Beat(0.28f, Snd.HEAVE, 1.25f, 0.4f), Beat(0.90f, Snd.HEAVE, 1.32f, 0.4f), Beat(1.52f, Snd.HEAVE, 1.4f, 0.5f)),
    Look(Beat(0.35f, Snd.OH, 1.15f, 0.6f)),
    Thumb(Beat(0.22f, word = Word.JOY)),
    /** The Strap (figure/Strap.kt): the strap goes, and the bedroll lands; off the ground, and three shoves; the needle through, again and again; up with it, two boots that look for the ground, and it holds; for me?; and a load off his legs. */
    Snap(Beat(0.10f, Snd.SCUFF, 1.3f, 0.8f), Beat(0.30f, Snd.OH, 0.8f, 0.7f), Beat(0.80f, Snd.PUFF, 0.9f, 0.8f)),
    Stuff(Beat(0.45f, Snd.HEAVE, 0.95f, 0.7f), Beat(1.29f, Snd.PAT, 0.8f, 0.7f), Beat(1.67f, Snd.PAT, 0.85f, 0.7f), Beat(2.05f, Snd.PAT, 0.9f, 0.8f)),
    Sew(Beat(0.20f, Snd.CREAK, 1.7f, 0.35f), Beat(1.15f, Snd.CREAK, 1.8f, 0.35f), Beat(2.10f, Snd.CREAK, 1.7f, 0.35f), Beat(3.05f, Snd.CREAK, 1.9f, 0.35f)),
    Hoist(Beat(0.45f, Snd.HEAVE, 0.85f), Beat(1.35f, Snd.STEP), Beat(1.90f, Snd.STEP), Beat(2.45f, Snd.STEP), Beat(2.95f, word = Word.JOY, gain = 0.8f)),
    Want(Beat(0.30f, Snd.OH, 1.25f, 0.5f)),
    Rest(Beat(0.30f, Snd.PHEW, 0.85f, 0.8f)),
    /** The Page (figure/ThePage.kt): the pencil on the paper; one tap for each head; into the hood with it; somebody drinks it; a tin with nothing in it; and one set down where she writes: oh; both drink; and what is on the page. */
    Write(Beat(0.20f, Snd.CREAK, 1.9f, 0.28f), Beat(0.75f, Snd.CREAK, 1.75f, 0.28f), Beat(1.25f, Snd.CREAK, 1.9f, 0.28f)),
    Tally(Beat(0.12f, Snd.STEP, 1.5f), Beat(0.38f, Snd.STEP, 1.55f), Beat(0.64f, Snd.STEP, 1.6f), Beat(0.90f, Snd.STEP, 1.65f), Beat(1.40f, Snd.STEP, 1.9f)),
    Tuck(Beat(0.45f, Snd.PAT, 1.3f, 0.7f)),
    Sip(Beat(0.65f, Snd.SLURP), Beat(3.05f, Snd.SLURP, 0.95f)),
    Drained(Beat(1.00f, Snd.SNAP, 0.8f), Beat(2.70f, Snd.SNAP, 0.8f)),
    Settle(Beat(0.60f, Snd.SNAP, 0.65f)),
    Halt(Beat(0.15f, Snd.OH, 1.1f, 0.6f)),
    Sup(Beat(1.00f, Snd.SLURP, 1.05f, one = true), Beat(2.05f, Snd.PHEW, 1.1f, 0.6f, one = true)),
    Leaf(Beat(0.35f, word = Word.JOY, gain = 0.7f)),
    /** In Front (figure/InFront.kt): not past her, to neither side; a look back, and a deep breath; all of it below; a row that marches; and light in the eyes. */
    Bar(Beat(1.05f, Snd.SCUFF, 1.35f, 0.7f), Beat(2.25f, Snd.SCUFF, 1.45f, 0.7f)),
    Brave(Beat(2.45f, Snd.PHEW, 1.35f, 0.6f)),
    Wide(Beat(0.30f, word = Word.WHOOP, gain = 0.7f)),
    Bear(Beat(0.10f, word = Word.JOY, gain = 0.8f), Beat(0.60f, Snd.STEP, 1.2f), Beat(1.00f, Snd.STEP, 1.1f), Beat(1.40f, Snd.STEP, 1.2f), Beat(1.80f, Snd.STEP, 1.1f), Beat(2.20f, Snd.STEP, 1.2f), Beat(2.60f, Snd.STEP, 1.1f), Beat(3.00f, Snd.STEP, 1.2f)),
    Dazzle(Beat(0.10f, Snd.OH, 1.2f, 0.4f)),
    /** The Knot (figure/TheKnot.kt): two pulls at a rope; up there, look; round, through, and tight; that one was no knot, and this one is; over the head with it; up with the goggles, oh, and that is high; and still on his feet. */
    Test(Beat(0.66f, Snd.CREAK, 1.3f, 0.6f), Beat(1.49f, Snd.CREAK, 1.45f, 0.6f)),
    Hurry(Beat(0.15f, Snd.OH, 1.1f, 0.5f)),
    Tie(Beat(0.50f, Snd.CREAK, 1.8f, 0.3f, one = true), Beat(1.55f, Snd.CREAK, 1.5f, 0.5f, one = true)),
    Undone(Beat(1.90f, Snd.SNAP, 0.9f, 0.7f), Beat(2.05f, Snd.OH, 0.8f, 0.7f), Beat(5.25f, Snd.CREAK, 1.1f, 0.7f), Beat(5.60f, word = Word.JOY)),
    Knots(Beat(0.20f, word = Word.JOY, gain = 0.7f)),
    Raise(Beat(1.45f, Snd.PHEW, 1.1f, 0.5f), Beat(2.05f, Snd.SNAP, 1.2f, 0.4f), Beat(2.75f, Snd.OH, 1.15f, 0.7f), Beat(4.55f, word = Word.JOY)),
    Stand(Beat(0.35f, Snd.OH, 1.1f, 0.5f), Beat(2.45f, Snd.PHEW, 0.95f, 0.7f), Beat(2.95f, word = Word.WHOOP, gain = 0.7f));

    class Beat(val at: Float, val snd: Snd? = null, val rate: Float = 1f, val gain: Float = 1f, val word: Word? = null, val one: Boolean = false, val only: Int = -1)
}

/**
 * Hears the [Tale]s that [Show.tale] tells, the cap that is in the air, and somebody at the tent. [say]: a sound, of whom, how fast, how loud; [there]: a sound at a place.
 * Allocates nothing. Main thread only.
 */
internal class Taleside(private val there: (Sound, P3) -> Unit, private val say: (Sound, Int, Float, Float) -> Unit) {
    private val was = arrayOfNulls<Tale>(MOST); private val wasT = FloatArray(MOST); private var clock = 0f; private var cap = false
    /** When each moment of a crowd was last heard. */
    private val last = FloatArray(Tale.values().size * BEATS) { -99f }; private var spotted = 99f; private var alone = -1f

    fun reset() { was.fill(null); wasT.fill(0f); clock = 0f; cap = false; last.fill(-99f); spotted = 99f; alone = -1f }

    /** Seconds into Bram's sneeze; below 0 while he need not. */
    var nose = -1f; private set
    /** They cheer a hand on that comes near: [Pleading] has that. */
    var cheers = false

    /** Once a frame. [busy]: trouble, or music that ends: they go on without a sound. */
    fun step(dt: Float, show: Show, busy: Boolean) {
        clock += dt; nose = -1f; if (!busy) for (i in 0 until MOST) if (show.tale(i) == Tale.Achoo) nose = show.taleT(i)
        // While Dot plays the hare and the wolf she is the one to be heard; they laugh when she does.
        var shades = false; for (i in 0 until MOST) if (show.tale(i) == Tale.Puppet) shades = true
        for (i in 0 until MOST) {
            val d = show.tale(i); val t = if (d == null) 0f else show.taleT(i); val from = if (d == was[i] && t >= wasT[i]) wasT[i] else -1f; was[i] = d; wasT[i] = t
            if (d == null || busy || d == Tale.Base && show.offers || cheers && d == Tale.Hooray || shades && (d == Tale.Hooray || d == Tale.Laugh)) continue // under Ada he does not groan: it is she who is to be heard
            for ((k, b) in d.beats.withIndex()) if (from < b.at && t >= b.at && t < b.at + 0.3f) {
                if (b.only >= 0 && b.only != i) continue
                if (b.one) { val n = d.ordinal * BEATS + k; if (clock - last[n] < TOGETHER) continue; last[n] = clock }
                say(if (shades && d == Tale.Alarm) Snd.SQUEAK else b.snd ?: b.word!!.by(i), i, b.rate, b.gain)
            }
        }
        val flies = show.capFlies; val on = show.capOn
        if (flies != cap) { cap = flies; if (!busy && on >= 0) if (flies) say(Snd.FLIT, on, 1f, 1f) else { say(Snd.PAT, on, 1.3f, 0.6f); if (!show.teased) say(Word.THANKS.by(on), on, 1f, 0.6f) } }
        // Seen: one note, and gone. All have left: two, with the mitten that waves.
        val s = show.spotted; val a = show.alone; val p = show.guestAt
        if (p != null && !busy) { if (s < spotted && s < 0.3f) there(Snd.SHY, p); if (a >= WAVES && (a - WAVES) % AGAIN < (alone - WAVES).coerceAtLeast(-1f).let { if (it < 0f) AGAIN else it % AGAIN }) there(Snd.SHY_WAVES, p) }
        spotted = s; alone = a
    }

    companion object {
        const val MOST = 7; const val TOGETHER = 6f; const val BEATS = 5
        /** Seconds after it has come out that it waves, and until it does so again (figure/Guest.kt). */
        const val WAVES = 0.95f; const val AGAIN = 5.2f
    }
}
