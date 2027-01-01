package com.jamesashley.expedition.figure

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.cos

/**
 * What they do while they wait: two pieces for each, in character; pieces for two, whose halves follow each other here; and two for
 * the camp's first seconds. [who]: the climber it belongs to, -1 for anyone. [long]: seconds.
 */
enum class Deed(val who: Int, val long: Float) {
    /** Ada cuts a step with her axe and leans on it; writes a line in the diary. */
    Axe(0, 3.4f), Diary(0, 3.8f),
    /** Bram takes his pack off and sits on it; tosses a pancake. */
    Sit(1, 4.0f), Pancake(1, 3.6f),
    /** Cora knits a row; turns on her toes, twice. */
    Knit(2, 3.8f), Twirl(2, 2.6f),
    /** Dot makes a snowball and plays with it; does a cartwheel with a stop upside down. */
    Snowball(3, 3.6f), Handstand(3, 2.9f),
    /** Evan pulls his goggles down and looks out; peeps over the edge, and wishes he had not. */
    Goggles(4, 3.6f), Peep(4, 3.2f),
    /** Fitz pours tea and drinks it; drops off, and wakes with a start. */
    Tea(5, 4.0f), Nap(5, 4.0f),
    /** Hob waxes a ski; balances one on his palm. */
    Wax(6, 3.8f), Balance(6, 3.8f),

    /** One throws a snowball, the other is quicker. */
    Throw(-1, 3.4f), Duck(-1, 3.4f),
    /** One leans on the other, who steps away. */
    Lean(-1, 3.4f), Aside(-1, 3.4f),
    /** One holds the map, upside down as it turns out; the other knows better. */
    Map(-1, 4.0f), Advise(-1, 4.0f),

    /** Out of the tent: arms up and a long stretch; over the guy rope and flat on the face. */
    Stretch(-1, 2.3f), Trip(-1, 1.9f),

    // On the summit, after the cheer: parts in the scenes of [Finale]; the poses are in [Rites].
    /** 1: takes the mitten up and shows it; the others see it. */
    Fetch(-1, 4.1f), Marvel(-1, 3.9f),
    /** 2: a hand into the cold ashes; the shiver goes round. */
    Touch(-1, 4.1f), Round(-1, 4.1f),
    /** 3: the two mittens put together; applause. */
    Pair(-1, 4.3f), Clap(-1, 4.1f),
    /** 4: the cut rope from hand to hand. 5: the lantern lifted; the others look for him. 6: heads down. */
    Pass(-1, 4.0f), Heave(-1, 4.3f), Lookout(-1, 4.2f), Bow(-1, 4.3f),
    /** 7: round the warm fire, and Bram with the kettle. */
    Warm(-1, 4.3f),
    /** 8: he is held, and they sit down to tea, for as long as the player looks. */
    Seven(-1, 3600f),
    /** A free climb: round the flag hand in hand; one is thrown up in the air, and one cannot look; three times down and hooray. */
    Ring(-1, 4.2f), Toss(-1, 4.6f), Tossed(-1, 4.6f), Cover(-1, 4.6f), Huddle(-1, 4.2f),
    /** Hob is found ([Meeting]): he sits and whistles, looks up, is lifted; those who come to him; the one who holds him. */
    Lost(-1, 60f), Gather(-1, 60f), Hug(-1, 60f),
    /** Before the mountain ([Crew]): one end of the folded tent up, nearly; the standing one pulled up by its ropes. */
    Lift(-1, 3.6f), Pitch(-1, 60f),
    /** On the player's hand ([Aloft], [Greets]): a foot tries it; legs over the edge; a look down and back; holding on; a look into the face; a kiss, a salute, the lantern up, a shy one; asleep. */
    Toe(-1, 3600f), Dangle(-1, 3600f), Over(-1, 3600f), Cling(-1, 3600f), Peer(-1, 3600f), Kiss(-1, 3600f), Salute(-1, 3600f), Lamp(-1, 3600f), Shy(-1, 3600f), Doze(-1, 3600f),
    /** A mitten on the player's fingertip ([Notice]). */
    Five(-1, 3600f),
    /** The small stories of single expeditions ([Tales], [Plays]): down the zip line; pushed to the edge, and round the pole; the ice stamped on, listened to, pointed at, looked back at; the basket's king, and all who help it up. */
    Down(-1, 3600f), Push(-1, 3600f), Pushed(-1, 3600f), Brink(-1, 3600f), Post(-1, 3600f), Shrug(-1, 3600f), Stamp(-1, 3600f), Ear(-1, 3600f), Alarm(-1, 3600f), Gape(-1, 3600f), Phew(-1, 3600f),
    King(-1, 3600f), Heft(-1, 3600f), Reach(-1, 3600f), Eek(-1, 3600f), Shove(-1, 3600f), Shade(-1, 3600f),
    /** On any mountain ([Larks]): waits for the helper, and mittens together; an end of the map each, and the one between them; round the lantern. */
    Await(-1, 3600f), Clasp(-1, 3600f), Mine(-1, 3600f), Between(-1, 3600f), Warmth(-1, 3600f),
    /** Free Climb's own: after the cap, thrown on, laughed at, had back; the tower's three storeys, and what is left of it. */
    Leap(-1, 3600f), Fling(-1, 3600f), Laugh(-1, 3600f), Hooray(-1, 3600f), Base(-1, 3600f), Mid(-1, 3600f), Top(-1, 3600f), Heap(-1, 3600f),
    /** Waiting for the mountain ([Crew]): cold feet; how high it will be; and there it is. */
    Cold(-1, 3600f), High(-1, 3600f), Boo(-1, 3600f),
    /** Calls the player's hand ([Crew]): over here! */
    Come(-1, 3600f),
    /** The rope's end up to the player, and waves it ([Offer]). */
    Offer(-1, 3600f),
    /** Expedition 7 ([Patient]): over the lantern; the foot; on one leg between two; an arm for him; in the basket with his tea; nothing wrong with it. */
    Sprawl(-1, 3600f), Ouch(-1, 3600f), Limp(-1, 3600f), Aid(-1, 3600f), Patient(-1, 3600f), Cured(-1, 3600f),
    /** In a gust on a ledge ([Squall]): holds on for two; flies like a flag. */
    Hold(-1, 3600f), Stream(-1, 3600f),
    /** On the summits ([Finale]): holds up what was found, on somebody's shoulders; holds the rope with the others; sits by the fire. */
    Show(-1, 4.6f), Hearth(-1, 4.3f), Mug(-1, 4.6f),
    /** All of them on one clock, by the tent, until the mountain comes ([Crew]): one, two, three leaps on the snow, and listen. */
    Stamps(-1, 3600f),
    /** Over the rim ([Larks]): [n] 0 lies at the edge and hauls, 1 hangs by a mitten; then both sit and laugh. */
    Rim(-1, 2.5f),
    /** Hob has seen the player's rope ([Meeting]): up, and both arms over his head, for as long as it takes; and each of the six in their own way ([n]: who) when they see him. */
    Hail(-1, 3600f), Sight(-1, 1.7f),
    /** While the basket is on its way up and they stand elsewhere ([Tales]): a leap and a cheer for every hand's breadth. */
    Count(-1, 3600f),
    /** On ice, where nobody dares to make a sound ([Sneeze]): it comes, and is held back; and what the others do about it ([n] 1: has the mitten on his nose, 2: has one too, a small one). */
    Achoo(-1, 3600f), Hush(-1, 3600f),
    /** Only the player's open palm helps ([Plea], [Crew]): mittens out flat, palm up ([n] 0 both, 1 one that the other pats, 2 with somebody on them); heads shaken at a rope; a boot in the empty air. */
    Please(-1, 3600f), Nope(-1, 3600f), Void(-1, 3600f),
    /** Mittens before the lantern ([Shadows]): [n] 0 a hare, 1 a wolf that snaps. */
    Puppet(-1, 3600f),
    /** Solid ground ([Landfall]): flat on his face, arms round the mountain; and up, as if nothing had been. */
    Ground(-1, 3600f),
    /** The new ground gives ([Slide]): a careful push with the knees, then three leaps, each higher. */
    Bounce(-1, 3600f),
    /** A rope that is no good ([Balk]): tried, slid back from, and a shaken head; or not long enough by so much. */
    Balk(-1, 3600f),
    /** The summit of 3 ([Finale]): one of the two towers' ground, until half a pancake falls out of the mitten; caught, looked at, bitten into, held up. [n]: 1 it comes from his left, 0 from his right. */
    Half(-1, 4.6f),
    /**
     * Two Left ([TwoLeft]): the right hand behind the back; a throw, as [Fling]; a look round somebody, to see what is there; the yarn in both mittens, small tugs, a look over there and one to the player; that one, please; not that one;
     * wool against a bare hand ([n] 0 who holds it, 1 whose hand it is); knits in yellow; a mitten pulled on; a look at the hand; the thumb up for the player ([n] 1: it is turned over by the other); who turns it.
     */
    Hide(-1, 3600f), Lob(-1, 3600f), Peek(-1, 3600f), Tug(-1, 3600f), Hop(-1, 3600f), Sink(-1, 3600f), Fit(-1, 3600f), Stitch(-1, 3600f), Don(-1, 3600f), Look(-1, 3600f), Thumb(-1, 3600f), Turn(-1, 3600f),
    /**
     * The Strap ([Strap]): the pack slips off one shoulder; the bedroll off the ground, over the head and into it, and three shoves; a needle through the strap in his lap; the pack up on the back, and
     * the sway until it sits; something held out to the other, [n] 0 a tiny thing, 1 the bedroll, which he would rather keep; both arms out for it, 1 with the tiny thing in one; down on the seat with all of it on the back;
     * on the bedroll, feet swinging; and two hands with nothing to do.
     */
    Snap(-1, 3600f), Stuff(-1, 3600f), Sew(-1, 3600f), Hoist(-1, 3600f), Give(-1, 3600f), Want(-1, 3600f), Rest(-1, 3600f), Perch(-1, 3600f), Idle(-1, 3600f),
    /**
     * The Page ([ThePage]): writes in the diary, [n] 1 with a mitten up in between: not now; a tin of tea held out, 1 and then under her nose; six heads counted, her own last; the pencil into the hood;
     * drinks it himself; the tin upside down, and nothing comes out; the tin set down on what she writes; the pencil in the air and a tin on the book; on the ground with a tin each, [n] 0 with the book beside her;
     * a page held up, 0 full, 1 with nothing on it but a ring; and a tin held up to that.
     */
    Write(-1, 3600f), Proffer(-1, 3600f), Tally(-1, 3600f), Tuck(-1, 3600f), Sip(-1, 3600f), Drained(-1, 3600f), Settle(-1, 3600f), Halt(-1, 3600f), Sup(-1, 3600f), Leaf(-1, 3600f), Cheers(-1, 3600f),
    /**
     * In Front ([InFront]): arms out, nobody gets past; a lamp held out over somebody, [n] 1 down to her, 2 in the right mitten, 3 in the left; alone at the rim: fists on the hips, one look back, and a deep breath; arms out over all that is below;
     * the lamp up high at the head of a row, and marches; marches behind somebody, a mitten on their shoulder, [n] the how manieth; the lamp to a face, 1 to the player's; dazzled; and has seen who it is.
     */
    Bar(-1, 3600f), Lend(-1, 3600f), Brave(-1, 3600f), Wide(-1, 3600f), Bear(-1, 3600f), File(-1, 3600f), Shine(-1, 3600f), Dazzle(-1, 3600f), Clear(-1, 3600f),
    /**
     * The Knot ([TheKnot]): a short rope with a knot in both mittens, two hard pulls and a nod; up there, the sun; ties one, [n] the how manieth; ties one that comes apart, and once more with help; ties his and then the other's with him;
     * it is held up, tight; would test it, no time, pushes the goggles up, and looks down; the map, and on; over the edge, and he stays on his feet.
     */
    Test(-1, 3600f), Hurry(-1, 3600f), Tie(-1, 3600f), Undone(-1, 3600f), Teach(-1, 3600f), Knots(-1, 3600f), Raise(-1, 3600f), Onward(-1, 3600f), Stand(-1, 3600f);

    /** Belongs to the summit, not to the waiting. */
    val rite get() = this >= Fetch
    /** For the player: see [Greets]. */
    val greet get() = this in Toe..Five
    /** Of a [Tales]: see [Plays]. */
    val tale get() = this >= Down
    companion object { val all = entries.toTypedArray() }
}

/**
 * The poses of the [Deed]s, over a [Pose] at rest, and what is in their hands. Millimetres for Ada's size, as everywhere. Every one
 * works with the whole body: at 0.7 m a mitten is seven pixels, an arm thrown up is a shape. No allocation. Main thread only.
 */
internal class Deeds(rig: Rig, p: Pose, box: Toybox) : Poser(rig, p, box) {
    /** A turn of the whole figure, radians, on top of where it faces. */
    var whirl = 0f; private set
    /** Broken off in the middle of a turn: how far round they are, once. */
    fun unwind(): Float { val w = whirl; whirl = 0f; return w }
    private val rites = Rites(rig, p, box); private val greets = Greets(rig, p, box); val plays = Plays(rig, p, box)
    /** How far the lantern is up in the right mitten, 0..1. */
    val lamp get() = greets.lamp
    fun begin() = greets.begin()
    private val pack = rig.part("pack"); private val axe = rig.part("pack.axe"); private val goggles = rig.part("head.goggles"); private val skis = rig.part("pack.ski")

    /** At [t] seconds into [d]. The other one's feet, in this one's own frame, are at ([mx], [mz]); [n]: which of several in the same part of a scene. */
    fun pose(d: Deed, t: Float, mx: Float, mz: Float, n: Int = 0) {
        whirl = 0f; if (d.tale) { plays.pose(d, t, n, mx, mz); return }; if (d.greet) { greets.pose(d, t, n); return }; if (d.rite) { rites.pose(d, t, n, mx, mz); return }; val k = span(t, 0f, d.long, 0.22f)
        when (d) {
            Deed.Axe -> {
                // Two blows, then she leans on it.
                val c = (t - 0.35f) / 0.85f; val f = c - kotlin.math.floor(c); val on = c in 0f..2f
                val up = if (!on) 0f else if (f < 0.62f) soft(f / 0.62f) else 1f - soft((f - 0.62f) / 0.13f); val lean = ramp(t, 2.1f, 2.4f)
                hip(-1.6f + 1.8f * up + 0.8f * lean, -0.6f); trunk(0.52f - 0.72f * up - 0.42f * lean, 0f, -0.12f); p.foot(false, 3.4f, 0f, 2.6f, 0f, 0.2f); p.foot(true, -3.2f, 0f, -1.8f, 0f, 0.3f)
                val x = -3.0f - 5.0f * lean; val y = 9.6f + 14.5f * up + 1.4f * lean; val z = 10.4f - 6.0f * up - 3.4f * lean
                p[Pose.LONG] = 0.3f * up; p.hand(true, x, y, z); p.hand(false, x + 3.4f + 7.8f * lean, y - 1.0f - 1.2f * lean, z + 0.4f - 4.4f * lean); head(-0.22f + 0.5f * up + 0.42f * lean)
                box.lend(axe, Toybox.RIGHT, 0f, 5.5f * (1f - lean) + 5f * lean, 5.0f * (1f - up) * (1f - lean), 1.25f - 1.75f * up - 1.2f * lean, AXE_UPRIGHT, k)
            }
            Deed.Diary -> {
                val think = span(t, 1.7f, 2.6f, 0.2f); val w = sin(t * 19f) * (1f - think)
                hip(-0.8f); trunk(0.14f); feet(3f); head(-0.42f + 0.72f * think, 0.35f * think, 0.12f * think)
                p.hand(false, 4.6f, 10.6f, 9.8f); p.hand(true, -2.2f + 1.5f * w - 3.6f * think, 14.6f + 5.4f * think, 11.2f - 2.6f * think)
                box.put(toys.book, Toybox.NONE, 0.8f, 11.0f, 11.2f, -0.62f, 0f, 0f, k); box.put(toys.needle, Toybox.RIGHT, 0f, -2.4f, 0.8f, -0.35f, 0f, 0.35f, k)
            }
            Deed.Sit -> {
                val s = sin(t * 5f); val down = ramp(t, 0.25f, 0.6f) * (1f - ramp(t, 3.6f, 3.9f)); val puff = span(t, 0.7f, 1.7f, 0.3f)
                hip(1.9f * down + 0.4f * puff, -1.4f * down); trunk(0.10f - 0.22f * puff, 0.05f * sin(t * 1.7f))
                p.foot(false, 4.4f, 2.4f * down + 1.1f * s * down, 5.0f * down, -0.5f * down, 0.35f); p.foot(true, -4.4f, 2.4f * down - 1.1f * s * down, 5.0f * down, -0.5f * down, 0.35f)
                // One hand on the knee, the other wipes his brow, then strokes the beard.
                val brow = span(t, 0.8f, 1.8f, 0.25f); val beard = span(t, 2.0f, 3.5f, 0.25f)
                p.hand(false, 6.2f, 8.6f, 4.0f); p.hand(true, -6.2f, 8.6f, 4.0f); p.hand(true, -3f + 4f * sin(t * 6f), 27.5f, 9f, brow); p.hand(true, -1f, 16f + 1.2f * sin(t * 6f), 10.6f, beard); head(0.05f + 0.2f * puff - 0.1f * beard, 0.15f * sin(t * 1.3f))
                // Laid down, its roll to the front: pale, and wider than he is.
                box.lend(pack, Toybox.NONE, 0f, 3.4f, -7.6f, PI.toFloat() / 2, 0f, span(t, 0f, 4f, 0.45f))
            }
            Deed.Pancake -> {
                val c = (t - 0.5f) / 1.25f; val f = c - kotlin.math.floor(c); val on = c in 0f..2f; val h = if (on) 4f * f * (1f - f) else 0f
                val dip = if (on) hump(f, 0.02f, 0.16f) + hump(f - 1f, 0.02f, 0.16f) else 0f
                hip(-1.0f - 1.4f * dip); trunk(0.10f - 0.16f * h); feet(3.8f, 0f, 0.35f); head(-0.12f + 0.85f * h)
                val y = 12.2f - 3.0f * dip + 1.4f * h; p.hand(true, -9.0f, y, 7.6f); p.hand(false, 11.5f, 11f + 6f * h, 2f)
                box.put(toys.pan, Toybox.RIGHT, -2.6f, 0.2f, 9.4f, 0f, -0.27f, 0f, k)
                box.put(toys.cake, Toybox.NONE, -11.6f, y + 1.6f + 20f * h, 17.0f, if (on) f * TAU * 0.5f * 3f else 0f, 0f, 0f, k)
            }
            Deed.Knit -> {
                val c = sin(t * 17f); hip(-0.9f, 0f, 0.4f * sin(t * 2f)); trunk(0.10f, 0.05f * sin(t * 2f)); feet(3f); head(-0.36f + 0.5f * span(t, 2.2f, 2.9f, 0.2f), 0f, 0.10f * sin(t * 2f))
                p.hand(false, 4.2f, 11.2f + 0.9f * c, 9.6f); p.hand(true, -4.2f, 11.2f - 0.9f * c, 9.6f)
                box.put(toys.needle, Toybox.LEFT, -3.6f, -1.2f, 1.6f, 0.15f, 0f, -0.95f, k); box.put(toys.needle, Toybox.RIGHT, 3.6f, -1.2f, 1.6f, 0.15f, 0f, 0.95f, k)
                box.put(toys.scarf, Toybox.NONE, 0f, 11.4f, 12.0f, 0f, 0.08f * c, 0.06f * sin(t * 4f), k, k * (0.55f + 0.6f * t / d.long))
            }
            Deed.Twirl -> {
                val u = ramp(t, 0.35f, 1.95f); val fast = span(t, 0.35f, 1.95f, 0.4f); whirl = 2f * TAU * u; val wob = ramp(t, 1.9f, 2.0f) * (1f - ramp(t, 2.2f, 2.6f))
                hip(-1.6f * span(t, 0f, 0.5f, 0.2f) + 0.4f * fast); trunk(-0.06f, 0.26f * wob * sin(t * 15f)); p[Pose.HOP] = 1.8f * fast; p[Pose.LONG] = 0.2f * fast
                p.foot(false, 1.6f + 1.8f * wob, 0f, 0f, 0.6f * fast, 0.2f); p.foot(true, -1.6f - 1.8f * wob, 5f * fast, -1.6f * fast, 0.9f * fast, 0.2f)
                p.hands(13.6f, 12f + 4.5f * fast + 2.5f * wob * sin(t * 13f), 0.6f); head(0.26f, 0f, 0.2f * wob * sin(t * 9f))
            }
            Deed.Snowball -> {
                val low = 1f - ramp(t, 0.7f, 1.0f); val pat = span(t, 0.95f, 1.75f, 0.15f); val c = abs(sin(t * 11f)) * pat; val toss = ((t - 1.85f) / 0.75f).let { if (it in 0f..2f) it - kotlin.math.floor(it) else 0f }; val h = 4f * toss * (1f - toss)
                hip(-3.4f * low - 0.3f, -1f * low); trunk(0.85f * low + 0.06f); feet(3.2f); head(-0.1f - 0.2f * low + 0.7f * h); val r = 1.8f + 1.9f * ramp(t, 0.2f, 1.6f)
                val y = 12.4f - 10.2f * low + 1.5f * h; p.hands(r + 1.2f + 1.8f * c, y, 9.4f); p[Pose.HOP] = 1.6f * h
                box.put(toys.ball, Toybox.NONE, 0f, y + 0.6f + 16f * h, 10.2f, t * 3f, 0f, 0f, r * k)
            }
            Deed.Handstand -> {
                // Over sideways onto her hands, so that the face stays in front; legs in the air; and over again.
                val a = ramp(t, 0.3f, 0.85f); val b = ramp(t, 2.05f, 2.6f); val turn = PI.toFloat() * (a + b); val up = (1f - cos(turn)) / 2f; val s = sin(t * 9f) * up
                p[Pose.SWING] = turn; p[Pose.HOP] = 28.5f * up; hip(-1.2f * span(t, 0f, 0.4f, 0.2f)); trunk(0f, 0.05f * s); p[Pose.LONG] = 0.35f * up
                p.hands(9.6f, 14f + 14f * up, 1.6f); p.foot(false, 2.6f + 3.4f * up, 0.5f * up, 3.4f * s, 0.5f, 0.1f); p.foot(true, -2.6f - 3.4f * up, 0.5f * up, -3.4f * s, 0.5f, 0.1f); head(0.18f * up)
            }
            Deed.Goggles -> {
                val on = span(t, 0.35f, 3.3f, 0.2f); val fit = span(t, 0.05f, 1.0f, 0.2f) + span(t, 2.95f, 3.6f, 0.2f); val far = span(t, 1.0f, 2.95f, 0.3f)
                hip(-0.8f + 0.9f * far); trunk(0.10f + 0.20f * far); feet(3f); p.foot(true, -3f, 0f, -1.6f * far, 0.3f * far, 0.2f); head(0.14f * far, 0.30f * sin(t * 1.6f) * far)
                p.hands(4.8f, 11.6f, 5.6f); p.hands(rig.headHalf / rig.size + 0.6f, 21.5f, 6.4f, max(fit.coerceAtMost(1f), 0f)); p.hand(true, -5.6f, 26.4f, 9.0f, far)
                box.slip(goggles, -5.6f * on, 1.7f * on, 0.10f * on)
            }
            Deed.Peep -> {
                val low = ramp(t, 0.1f, 0.6f) * (1f - ramp(t, 1.75f, 1.9f)); val scare = span(t, 1.75f, 2.75f, 0.12f); val hopUp = hump(t - 1.95f, 0f, 0.2f)
                hip(-3.4f * low - 0.8f, -2.2f * low - 3.4f * scare); trunk(1.05f * low - 0.30f * scare); p.foot(false, 3f, 0f, -1.4f * low - 3.4f * scare, 0.3f * low); p.foot(true, -3f, 0f, -2.4f * low - 3.4f * scare, 0.3f * low)
                val s = sin(t * 30f) * scare; p.hands(4.4f, 11.4f, 5.6f); p.hands(5.2f, 1.2f, 9.6f, low); p.hands(11.8f + 0.5f * s, 22.5f, 2.5f, scare); p[Pose.LONG] = 0.15f * scare; p[Pose.HOP] = 5f * hopUp; head(-0.55f * low + 0.1f * scare, 0.35f * sin(t * 5f) * low)
            }
            Deed.Tea -> {
                sit(); val pour = span(t, 0.35f, 1.75f, 0.25f); val drink = span(t, 2.0f, 3.7f, 0.3f); trunk(-0.10f - 0.14f * drink); head(-0.20f * pour + 0.42f * drink)
                p.hand(false, 4.6f - 3.8f * drink, 7.0f + 6.4f * drink, 9.4f - 0.2f * drink); p.hand(true, -6.6f + 1.6f * pour, 4.6f + 10.2f * pour, 6.4f + 3.0f * pour)
                box.put(toys.kettle, Toybox.RIGHT, 0f, -4.6f, 1.0f, 0f, 0f, -0.75f * pour, k); box.put(toys.cup, Toybox.LEFT, 0f, 1.6f, 1.8f, -0.7f * drink, 0f, 0f, k)
                if (pour > 0.9f) box.put(toys.tea, Toybox.LEFT, -0.6f, 9.2f, 1.6f, 0f, 0f, 0f, k, 6.4f)
            }
            Deed.Nap -> {
                sit(); val off = ramp(t, 0.3f, 1.3f) * (1f - ramp(t, 2.7f, 2.8f)); val woke = span(t, 2.72f, 3.8f, 0.1f); val breath = sin(t * 3f)
                hip(-4.4f + 2.0f * hump(t - 2.85f, 0f, 0.16f), -1f); trunk(-0.05f + (0.34f + 0.06f * breath) * off - 0.2f * woke, 0.16f * off); head(0.1f - 0.55f * off + 0.15f * woke, 0.9f * sin((t - 2.9f) * 7f) * span(t, 2.95f, 3.8f, 0.1f), 0.24f * off)
                p.hands(6.6f, 2.0f, -2.4f); p.hands(3.0f, 6.0f, 6.6f, off); p.hands(11f, 16f, 3f, span(t, 2.72f, 3.2f, 0.12f))
            }
            Deed.Wax -> {
                val s = sin(t * 8.5f); hip(-1.6f - 0.8f * s, -0.6f); trunk(0.16f - 0.12f * s, 0.05f); p.foot(false, 3.6f, 0f, 1.8f, 0f, 0.2f); p.foot(true, -3.4f, 0f, -1.4f, 0f, 0.3f); head(-0.12f + 0.24f * s, 0.12f)
                p.hand(false, 7.0f, 18.0f, 8.4f); p.hand(true, 2.0f, 15.0f + 7.4f * s, 10.8f)
                box.put(toys.ski, Toybox.NONE, 6.8f, 17.4f * (0.3f + 0.7f * k), 10.2f, -0.06f, -0.5f, -0.10f, k); box.put(toys.wax, Toybox.RIGHT, 1.8f, 0f, 0.6f, 0f, -0.5f, 0f, k); box.put(toys.stump, Toybox.NONE, -10.5f, 0f, -3f, 0f, 0.3f, 0.12f, k); box.hide(skis)
            }
            Deed.Balance -> {
                val fall = ramp(t, 2.75f, 3.1f); val s = sin(t * 4.2f) * (1f - fall); val w = sin(t * 7f) * (1f - fall); val x = -4.5f + 2.6f * s
                hip(-1.6f, 0f, 1.6f * s); trunk(-0.08f, -0.12f * s); p.foot(false, 3.4f + 1.4f * s, 1.6f * max(0f, w), 0f, 0f, 0.2f); p.foot(true, -3.4f + 1.4f * s, 1.6f * max(0f, -w), 0f, 0f, 0.2f); head(0.55f - 0.4f * fall, 0f, 0.1f * s)
                p[Pose.LONG] = 0.2f; p.hand(true, x, 16.5f + 0.8f * w, 9.5f); p.hand(false, 12.4f - 7.6f * fall, 14f - 3f * s + 3f * fall, 1f + 8f * fall)
                // It tips, and he has it.
                box.put(toys.ski, Toybox.RIGHT, 8.5f * fall, 18.6f * (1f - fall) + 0.5f, 0.5f + 1.5f * fall, 0.05f * w, 0f, 0.13f * cos(t * 4.2f) * (1f - fall) - 1.5f * fall, k); box.hide(skis)
            }

            Deed.Throw -> {
                val low = 1f - ramp(t, 0.45f, 0.7f); val back = ramp(t, 0.7f, 1.05f) * (1f - ramp(t, 1.1f, 1.22f)); val out = ramp(t, 1.1f, 1.22f) * (1f - ramp(t, 1.6f, 1.9f)); val shrug = span(t, 2.0f, 3.3f, 0.2f)
                hip(-3.2f * low - 0.6f, -1.4f * back + 1.2f * out); trunk(0.8f * low - 0.20f * back + 0.34f * out, 0f, -0.75f * back + 0.55f * out); p.foot(false, 2.8f, 0f, 2.8f, -0.3f * back); p.foot(true, -2.8f, 0f, -2.2f, 0.4f * out)
                p.hands(3.4f, 2.4f + 9f * (1f - low), 8.6f); p.hand(true, -10.8f, 23.5f, -4.0f, back); p.hand(false, 6.0f, 15f, 9f, back); p.hand(true, -3.0f, 14.5f, 12f, out); p[Pose.LONG] = 0.2f * back
                // Missed: arms out, palms up.
                p.hands(12.6f, 12.4f, 4.6f, shrug); head(-0.12f * low + 0.08f, 0.35f * sin(t * 9f) * shrug, 0.18f * shrug)
                val far = max(12f, mz); val f = (t - 1.16f) / 0.42f
                if (f < 0f) box.put(toys.ball, Toybox.RIGHT, 1.8f * (1f - back), 1.6f, 1.6f, 0f, 0f, 0f, 3.2f * ramp(t, 0.1f, 0.6f))
                else if (f < 1.5f) box.put(toys.ball, Toybox.NONE, mx * f - 3f * (1f - f), 19f + 5f * f * (1.35f - f) * 4f * 0.5f - 6f * max(0f, f - 1f), 9f + (far - 9f) * f, f * 9f, 0f, 0f, 3.2f * (1f - ramp(f, 1.2f, 1.5f)))
            }
            Deed.Duck -> {
                val sees = ramp(t, 0.6f, 0.9f); val low = ramp(t, 1.12f, 1.28f) * (1f - ramp(t, 1.85f, 2.05f)); val ha = span(t, 2.05f, 3.4f, 0.15f); val h = abs(sin((t - 2.05f) * 7f)) * ha
                hip(-1.0f * sees - 3.2f * low); trunk(0.10f * sees + 0.85f * low - 0.08f * ha); feet(3.4f); p[Pose.HOP] = 5f * h; p[Pose.LONG] = 0.3f * ha
                p.hands(8.4f, 8f, 2f); p.hands(8.8f, 12.5f, 6f, sees * (1f - low)); p.hands(6.8f, 17.5f - 2.4f, 8.2f, low); p.hands(11.4f, 21f + 5f * h, 1.5f, ha); head(-0.35f * low + 0.2f * ha, 0f, 0.14f * sin(t * 14f) * ha)
            }
            Deed.Lean -> {
                val s = if (mx < 0f) -1f else 1f; val on = ramp(t, 0.1f, 0.5f) * (1f - ramp(t, 1.35f, 1.5f)); val tip = ramp(t, 1.38f, 1.8f) * (1f - ramp(t, 2.2f, 2.6f)); val wind = span(t, 1.45f, 2.55f, 0.12f)
                p[Pose.SWING] = -s * (0.24f * on + 0.62f * tip); hip(-0.4f - 1.0f * tip); trunk(0.02f, -s * 0.10f * on); val r = s < 0f
                // Legs crossed, elbow on a friend; then nobody there, arms like a mill, one leg out behind.
                p.foot(false, 2.6f - (if (!r) 3.4f * on else -0f), 0f, if (!r) -1.4f * on else 0f, 0.4f * on * (if (!r) 1f else 0f)); p.foot(true, -2.6f + (if (r) 3.4f * on else 0f), 0f, if (r) -1.4f * on else 0f, 0.4f * on * (if (r) 1f else 0f))
                if (tip > 0f) { p.foot(r, -s * -2.4f, 0f, 0f); p.foot(!r, -s * (2.6f + 4.4f * tip), 5.5f * tip, 0f, 0.3f) }
                p.hand(r, s * 11.4f, 15.6f, 1.0f, on); p.hand(!r, -s * 8.2f, 7.6f, 1.6f, on); val a = t * 17f; p.hand(false, 11f, 15f + 6f * sin(a), 5f * cos(a), wind); p.hand(true, -11f, 15f - 6f * sin(a), -5f * cos(a), wind)
                val look = ramp(t, 2.6f, 2.8f); head(0.1f, s * 0.9f * look, 0.1f * on * s)
            }
            Deed.Aside -> {
                val s = if (mx < 0f) -1f else 1f; val go = ramp(t, 1.25f, 1.6f); val back = go * (1f - ramp(t, 3.0f, 3.4f)); val x = -s * 9f * back; val step = hump(t - 1.42f, 0f, 0.18f); val glee = span(t, 1.8f, 3.0f, 0.2f)
                hip(-0.4f, 0f, x); trunk(0.02f, s * 0.05f * ramp(t, 0.2f, 0.5f) * (1f - go)); p.foot(false, 2.6f + x, 1.8f * step, 0f, 0f, 0.2f); p.foot(true, -2.6f + x, 1.8f * step, 0f, 0f, 0.2f); p[Pose.HOP] = 1.6f * step
                // Looks the other way as if nothing had been, then a mitten before the mouth.
                p.hand(false, 7.4f + x, 7f, 1.4f); p.hand(true, -7.4f + x, 7f, 1.4f); p.hand(s < 0f, x + s * 2.0f, 15.4f + 0.7f * sin(t * 21f), 9.4f, glee); head(0.12f - 0.1f * glee, -s * 0.8f * ramp(t, 0.3f, 0.6f) * (1f - glee) + s * 0.7f * glee, 0.1f * glee * sin(t * 21f))
            }
            Deed.Map -> {
                // Turned round at 1.9 s.
                val turn = ramp(t, 1.75f, 2.15f); val up = ramp(t, 2.7f, 3.0f); hip(-0.6f); trunk(0.10f); feet(3.2f); head(-0.34f + 0.6f * up, 0f, 0.22f * span(t, 0.7f, 1.8f, 0.25f) - 0.1f * turn)
                val a = PI.toFloat() * (1f - turn); val c = cos(a); val s = sin(a); p.hands(7.6f, 11.4f, 10.4f, 1f); if (turn in 0.01f..0.99f) { p.hand(false, 7.6f * abs(c) + 1.5f, 11.4f + 3.4f * s, 10.4f); p.hand(true, -7.6f * abs(c) - 1.5f, 11.4f - 3.4f * s, 10.4f) }
                box.put(toys.map, Toybox.NONE, 0f, 11.2f, 12.2f, 0.30f, 0f, a, k)
            }
            Deed.Advise -> {
                val s = if (mx < 0f) -1f else 1f; val point = span(t, 0.5f, 1.75f, 0.2f); val oh = span(t, 1.85f, 2.7f, 0.15f); val yes = ramp(t, 2.8f, 3.05f)
                hip(-0.6f, 0f, s * 0.8f); trunk(0.22f - 0.16f * yes, -s * 0.16f, s * 0.35f); feet(3f); head(-0.30f + 0.5f * yes, s * 0.75f * (1f - yes), -s * 0.12f)
                val r = s < 0f; p.hand(r, s * 9.6f, 14.6f + 1.3f * sin(t * 13f), 9.6f, point); p.hand(!r, -s * 8.2f, 7.8f, 1.6f); p.hand(!r, -s * 4.6f, 25.5f, 8.2f, oh)
            }

            Deed.Stretch -> {
                val up = span(t, 0.15f, 1.9f, 0.4f); val side = sin((t - 0.6f) * 4.2f) * span(t, 0.6f, 1.9f, 0.2f)
                hip(-0.8f + 1.2f * up); trunk(-0.24f * up, 0.26f * side); feet(3.4f); p[Pose.HOP] = 1.2f * up; p.foot(false, 3.4f, 0f, 0f, 0.35f * up, 0.2f); p.foot(true, -3.4f, 0f, 0f, 0.35f * up, 0.2f)
                p[Pose.LONG] = 0.35f * up; p.hands(9.8f, 8f, 2f); p.hand(false, 10.4f - 4f * side, 28f, -1f, up); p.hand(true, -10.4f - 4f * side, 28f, -1f, up); head(0.42f * up, 0f, 0.1f * side)
            }
            Deed.Trip -> {
                val down = ramp(t, 0.02f, 0.26f) * (1f - ramp(t, 0.95f, 1.25f)); val kick = sin(t * 22f) * span(t, 0.3f, 0.9f, 0.1f); val shake = span(t, 1.25f, 1.9f, 0.1f)
                p[Pose.SPIN] = 1.42f * down; p[Pose.HOP] = -5.6f * down + 3.4f * hump(t - 1.18f, 0f, 0.2f); hip(-0.6f); trunk(-0.10f * down, 0.10f * sin(t * 26f) * shake)
                p.hands(8.4f, 8f, 2f); p.hands(9.0f, 24f, 4.5f, down); p.foot(false, 2.8f, 0f, -2.6f * max(0f, kick), 0.5f * down); p.foot(true, -2.8f, 0f, -2.6f * max(0f, -kick), 0.5f * down)
                head(0.55f * down, 0.6f * sin(t * 26f) * shake)
            }
            else -> {}
        }
    }

    fun face(d: Deed, t: Float, n: Int = 0): Face = if (d.tale) plays.face(d, t, n) else if (d.greet) greets.face(d, t) else if (d.rite) rites.face(d, t, n) else when (d) {
        Deed.Axe -> if (t < 2.2f) Face.Effort else Face.Open
        Deed.Sit -> if (t < 1.8f) Face.Effort else Face.Open
        Deed.Pancake, Deed.Twirl, Deed.Snowball, Deed.Handstand, Deed.Stretch -> if (d == Deed.Stretch && t < 1.6f) Face.Effort else Face.Joy
        Deed.Peep -> if (t in 1.7f..2.8f) Face.Fright else Face.Worry
        Deed.Tea -> if (t > 2.0f) Face.Joy else Face.Open
        Deed.Nap -> if (t in 0.7f..2.72f) Face.Blink else if (t > 2.72f) Face.Fright else Face.Open
        Deed.Wax -> Face.Joy
        Deed.Balance -> if (t > 2.7f) Face.Joy else Face.Effort
        Deed.Throw -> if (t < 1.3f) Face.Joy else Face.Worry
        Deed.Duck -> if (t < 0.7f) Face.Open else if (t < 1.9f) Face.Fright else Face.Joy
        Deed.Lean -> if (t in 1.4f..2.6f) Face.Fright else if (t > 2.6f) Face.Worry else Face.Joy
        Deed.Aside -> if (t > 1.7f) Face.Joy else Face.Open
        Deed.Map -> if (t in 0.7f..1.9f) Face.Worry else Face.Open
        Deed.Advise -> if (t in 1.8f..2.8f) Face.Joy else Face.Open
        Deed.Trip -> if (t < 0.9f) Face.Fright else Face.Effort
        else -> Face.Open
    }

    private companion object { /** Turns the axe as it was made, slantwise on the back, upright. */ const val AXE_UPRIGHT = 0.89f }
}
