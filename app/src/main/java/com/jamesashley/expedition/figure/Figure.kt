package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.Climber
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.P3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * One of the seven, alive (rope-and-party.md, rule 16; art bible, section 4). Tell it what it does with [follow], or by
 * hand (the title, the photograph), then call [step] once a frame: it moves on, works out its pose and its bones, and
 * [write] puts them into a [Batch]. A change of state runs over from the pose shown to the new one, so nobody jumps.
 * Knows nothing of the SDK. No allocation after it is made. Main thread only.
 * Example: `f.follow(climber); f.step(dt, eye.x, eye.y, eye.z); batch.eye(eye.x, eye.y, eye.z); f.write(batch)`.
 */
class Figure(val rig: Rig) {
    val id = rig.id
    private val man = Manner.of[id]
    private val skeleton = Skeleton(rig)
    /** One matrix a bone, from its own millimetres into metres, for whoever draws. Good after [step]. */
    val bones get() = skeleton.bones

    // ---- what it is told

    var state = ClimberState.Tent
    var x = 0f; private set
    var y = 0f; private set
    var z = 0f; private set
    private var tx = 0f; private var ty = 0f; private var tz = 0f
    /** The way they should face, level. */
    var faceX = 0f; var faceZ = 1f
    var slope = 0f; var walked = 0f; var clock = 0f; var grip = 1f; var left = 1f; var cheer = 0f; var wave = 0f
    var onRope = false; var ropeT = 0.5f
    /** It is exactly where [place] says, for whoever works out the leaps too ([Crew]). */
    var tight = false
    var pointing: P3? = null; var gazing: P3? = null
    /** Someone near worth a look now and then. */
    var friend: P3? = null
    /** A friend's hand to take: who comes over a rim and who helps them up both get one ([Cast]). */
    var help: P3? = null
    /** The player's fingertip, close enough to be touched ([Notice]). */
    var touch: P3? = null
    /** That arm is a thumb up, for as far as the hand may be ([Tales]). */
    var thumb = false
    /** Afraid of the zip line: mittens over the eyes on the way to it, eyes shut on it. */
    var dread = false
    /** It is over and they live: cheers as nobody has seen them cheer. */
    var wild = false
    /** On ice that has groaned: every step on tiptoe. */
    var softly = false; /** The ice under them breaks: runs. */ var flees = false
    /** Ride, boxed: the basket goes down again. */
    var slips = false
    /** A cap: 0 none, 1 on the head, 2 in the air at ([capX], [capY], [capZ]), metres, turned by [capSpin]. */
    var cap = 0; var capX = 0f; var capY = 0f; var capZ = 0f; var capSpin = 0f
    /** Drawn with this one, wherever it is: see [Guest]. */
    internal var guest: Guest? = null
    /** What it wears for good because of what happened to it: [Cast.worn] sets it. */
    var worn = Worn.NONE
    /** On the right hand for now, whatever it wears for good; [handBig] times as big; turned by [handRoll] about the arm, radians: a story of its own ([TwoLeft]). */
    internal var hand: Hand? = null; internal var handBig = 1f; internal var handRoll = 0f; private val handAt = FloatArray(12)
    /** The cups at the camp, drawn with this one, wherever it is. */
    internal var cups: Cups? = null
    /** The bandage round the right boot, 0..1 of its size. */
    internal var bandage = 0f; private val wrap = FloatArray(12)
    /** The rope she holds up to the player, drawn with her. */
    internal var offer: Offer? = null
    /** The wool and the mitten that were thrown, and their yarn, drawn with whoever it is. */
    internal var story: Story? = null
    /** While the story The Strap is told, instead of what is [worn]; null: as worn. */
    var strap: Boolean? = null; var roll: Boolean? = null
    /** And while The Page is. */
    var pencil: Boolean? = null; var ring: Boolean? = null
    /** And while In Front is; and how much of that lamp's light is on them, 0..1. */
    var front: Boolean? = null; var light: Boolean? = null; var lit = 0f
    /** And while The Knot is; and Evan's goggles are before his eyes, rope or not. */
    var knot: Boolean? = null; var high: Boolean? = null; var shut = false
    /** 0 the goggles are over the brow .. 1 before the eyes. */
    private var specs = 0f; private val goggles = rig.part("head.goggles")
    /** The snow behind it on the long rope, drawn with it. */
    internal var wake: Wake? = null
    /** What her mittens throw on the tent, drawn with her. */
    internal var shadow: Shadows? = null
    /** Swells while a pinch would grab them. */
    var hover = false
    /** A gust has been announced or blows; [windX], [windZ] its way and strength, m/s. */
    var windy = false
    var windX = 0f; var windZ = 0f
    /** The summit is won and the card is up: they beam and keep looking at the player, whatever else they do ([Cast] sends the cheers round). */
    var glad = false
    /** The ice under them: 0 whole .. 1 falls. */
    var crack = 0f
    /** The player hauls the basket and they pull along from the ledge; [hauled] is its way up, 0..1: hands go with it. */
    var hauling = false; var hauled = 0f
    /** What they do to pass the time, in [ClimberState.Wait] only, how long already, s, and the other one's feet, metres. Null breaks it off at once. */
    var deed: Deed? = null; var deedT = 0f; var mateX = 0f; var mateZ = 0f
    /** Which of several who play the same part of a summit scene ([Finale]). */
    var deedN = 0
    /** Where they all look: a place someone points at. */
    var watch: P3? = null
    /** Ride: in the basket, not on a palm. */
    var boxed = false
    /** Ride: 1 the palm is still .. 0 they sit and hold on. */
    var steady = 1f
    /** 0..1 grows and shrinks all of it (a chapter coming in); [big] is for the title and the photograph. */
    var fade = 1f
    var big = 1f
    /** A tint on all its colours (art bible, section 3: the skies, and the dark outside the lantern's light). */
    var tintR = 1f; var tintG = 1f; var tintB = 1f

    // ---- what it says

    /** 0 not there .. 1 full size. */
    var size = 0f; private set
    /** True for the one frame in which a fall or a flight comes down on something. */
    var landed = false; private set
    /** Now and then a step puts a foot down: true for that frame, for sounds and snow. */
    var stepped = false; private set
    /** The face it wears. */
    var face = Face.Open; private set
    /** Which way it faces now, radians about y, 0 along +z. */
    val heading get() = yaw
    /** False: too small to draw. */
    var visible = false; private set

    /** Fall and Fly: seconds since they came down, 0 in the air ([Climber.landed]): from then on they sit where [place] says, on the ground. */
    var rest = 0f
    /** Sitting: which way the furrow in the snow runs from the seat, radians about +y (0: +z); NaN where there is no snow to plough or no room for it. */
    var trail = Float.NaN
    /** Sitting: the way up out of the ground under them, a unit vector. Level until somebody knows better ([Cast.ground]). */
    var groundX = 0f; var groundY = 1f; var groundZ = 0f
    private val down get() = rest > 0f && (state == ClimberState.Fall || state == ClimberState.Fly)
    private var wasDown = false
    /** How far the body is lifted off the place under it, metres, so that nothing of it goes through the ground; how much of that counts yet. */
    private var lift = 0f; private var clear = 0f; private var falls = false; private var sits = false; private var laid = 0f
    /** The pose without what the head and one arm do on top of it; the one it runs over from; and the one shown. */
    private val base = Pose(); private val from = Pose(); private val shown = Pose()
    private var blend = 1f; private var blendTime = BLEND; private var act = -1
    private var yaw = 0f; private var moving = 0f; private var lastWalked = 0f; private var phase = 0f; private var fast = 0f
    private var own = id * 1.37f
    private var swell = 1f; private var pop = 0f; private var fresh = true
    private var spin = 0f; private var side = 1f
    // A jump from place to place: how far through it, and from where.
    private var leap = 1f; private var fromX = 0f; private var fromY = 0f; private var fromZ = 0f
    private var waveK = 0f; private var pointK = 0f; private var gazeK = 0f; private var helpK = 0f; private var touchK = 0f; private val finger = FloatArray(3); private var reach = 0f
    private var pointFor = 0f
    private var gazeYaw = 0f; private var gazeNod = 0f
    private var faceFor = 0f
    private val v = FloatArray(3); private val aim = FloatArray(3)
    /** 0 the scarf hangs in front .. 1 it streams out behind, from the back of the neck; and where the neck was. */
    private var stream = 0f; private val neck = FloatArray(3); private var known = false
    private var ex = 0f; private var ey = 0f; private var ez = 0f

    // What lags behind. Cora's scarf stands out to one side by itself.
    private val scarf = if (id == CORA) arrayOf(Swing(0.80f, 16f, 5f, 0.25f), Swing(0.72f, 13f, 6f, 0.25f), Swing(0.62f, 11f, 7f, 0.25f)) else arrayOf(Swing(0.45f, 17f, 6f, 0.8f), Swing(0.25f, 13f, 7f, 0.8f), Swing(0.12f, 10f, 8f, 0.8f))
    private val tip = if (rig.hasTip) if (id == CORA) Swing(0.9f, 26f, 2.0f, 0.05f) else Swing(0.8f, 15f, 3.0f, 0.12f) else null
    private val lamp = if (rig.hasLamp) Swing(0.95f, 20f, 1.4f, 0.0f) else null
    private val mat = Mat(); private val beam = FloatArray(12); private val hatAt = FloatArray(12)
    private val box = Toybox(rig); private val deeds = Deeds(rig, base, box); private val mits = FloatArray(6)
    /** Things in hand or lent out now. */
    val toys get() = box.count + (if (box.lentName != null) 1 else 0)

    /** Nothing but breath and sway: a frame of it left out is not seen. */
    val resting get() = state == ClimberState.Wait && act == ClimberState.Wait.ordinal * ACTS && blend >= 1f && size >= 1f && visible && !hover && swell < 1.01f && pop > 0.4f && leap >= 1f && moving < 0.02f && waveK < 0.02f && helpK < 0.02f && gazing == null && pointing == null && watch == null

    /** A gust has them on a rope that no hand holds: out flat on the wind, by both mittens. */
    val flags get() = state == ClimberState.Crouch && onRope
    val hanging get() = state == ClimberState.Dangle || state == ClimberState.Held

    /** Takes over all that the simulation says of [c]. */
    fun follow(c: Climber) {
        state = c.state; clock = c.clock; rest = c.landed; place(c.at.x, c.at.y, c.at.z)
        faceX = c.facing.x; faceZ = c.facing.z; slope = c.slope; walked = c.walked; grip = c.grip; left = c.left
        cheer = c.cheer; wave = c.wave; onRope = c.rope >= 0; ropeT = c.ropeT; pointing = c.pointing; gazing = c.gazing
    }

    /** Where it should be, metres: the feet, or for those who hang the point of the rope. */
    fun place(ax: Float, ay: Float, az: Float) { tx = ax; ty = ay; tz = az }
    /** So far from there. */
    fun shift(dx: Float, dy: Float, dz: Float) { tx += dx; ty += dy; tz += dz }

    /** Moves it on by [dt] and works out pose and bones; the player's eye is at (eyeX, eyeY, eyeZ). */
    fun step(dt: Float, eyeX: Float, eyeY: Float, eyeZ: Float) {
        own += dt; ex = eyeX; ey = eyeY; ez = eyeZ
        val here = state != ClimberState.Tent
        if (here && size < 0.02f) { fresh = true; pop = 0f }
        size = if (here) (size + dt / APPEAR).coerceAtMost(1f) else (size - dt / APPEAR).coerceAtLeast(0f)
        pop += dt; val fresh0 = fresh
        swell += ((if (hover) 1.22f else 1f) - swell) * (dt / 0.07f).coerceAtMost(1f)
        landed = false; stepped = false
        if (here) {
            move(dt)
            choose()
            base.rest(); box.clear(); local(ex, ey, ez); box.strokes.you = atan2(v[0], v[2]); deeds.begin(); act(dt); specs(dt)
            if (blend < 1f) { blend = (blend + dt / blendTime).coerceAtMost(1f); base.mix(from, soft(blend)) }
            shown.set(base)
            onTop(dt)
            faces(dt)
        }
        val grown = size * (1f + 0.25f * sin(PI.toFloat() * (pop / 0.35f).coerceAtMost(1f)) * (if (here) 1f else 0f))
        val scale = MM * big * swell * grown * fade
        visible = scale > 2e-5f
        if (!visible) { known = false; for (s in scarf) s.forget(); tip?.forget(); lamp?.forget(); return }
        // On a rope the boots stand on its top, not in its middle.
        val up = if (onRope && !hanging && state != ClimberState.Fall && state != ClimberState.Zip && state != ClimberState.Fly) ROPE_R else 0f
        val turn = deeds.whirl
        skeleton.solve(shown, x, y + up, z, yaw + turn, scale)
        ground(dt, here, fresh0)
        if (toys > 0 || box.signs > 0) { mitten(false, mits, 0); mitten(true, mits, 3); box.solve(bones, mits, x, y + up, z, yaw + turn, scale) }
        lag(dt, scale / MM)
        // The lantern, stick and all, in the mitten instead of on the pack.
        if (cap > 0) crowned(scale)
        if (rig.hasLamp && deeds.lamp > 0f) { mitten(true, mits, 3); val o = Bone.Lamp.ordinal * 12; for (q in 0..2) bones[o + 3 + q * 4] += (mits[3 + q] - bones[o + 3 + q * 4]) * deeds.lamp }
    }

    /** Writes the figure as it stands after [step], with the face it wears; [far] the plainer one. */
    fun write(b: Batch, far: Boolean = false) {
        if (!visible) return
        val m = bones; val all = if (far) rig.far else rig.flesh
        val lent = box.lentName
        // At night, out of the player's light, the lamp on the hood lights the head: small, but nobody is lost on dark rock.
        val own = ((NIGHT - tintR) / 0.2f).coerceIn(0f, 1f); val l1 = 1f + 0.42f * lit; val l2 = 1f + 0.28f * lit; val hr = (tintR + (LAMP_R - tintR) * own) * l1; val hg = (tintG + (LAMP_G - tintG) * own) * l2; val hb = tintB + (LAMP_B - tintB) * own; val k = 1f + 0.7f * own; val br = max(tintR * k, LEAST_R * own) * l1; val bg = max(tintG * k, LEAST_G * own) * l2; val bb = max(tintB * k, LEAST_B * own)
        // A grey sky takes the life out of a face before anything else.
        val sr = hr + (1f - hr) * PALE; val sg = hg + (0.97f - hg) * PALE; val sb = hb + (0.90f - hb) * PALE
        val right = rig.marks.of(hand ?: worn.hand)
        for (i in all.indices) { val f = all[i]; if (right != null && f.bone == Bone.ForeR.ordinal) b.add(rig.marks.sleeve, m, f.bone * 12, br, bg, bb) else if (lent == null || f.name != lent) if (f.skin) b.add(f, m, f.bone * 12, sr, sg, sb) else if (f.bone == Bone.Head.ordinal || f.bone == Bone.Tip.ordinal) b.add(f, m, f.bone * 12, hr, hg, hb) else b.add(f, m, f.bone * 12, br, bg, bb) }
        if (right != null) { val o = Bone.ForeR.ordinal; m.copyInto(handAt, 0, o * 12, o * 12 + 12); mat.shift(handAt, 0, rig.palm[3] - rig.pivot[o * 3], rig.palm[4] - rig.pivot[o * 3 + 1], rig.palm[5] - rig.pivot[o * 3 + 2])
            if (handRoll != 0f) mat.turnY(handAt, 0, handRoll); if (handBig != 1f) mat.scale(handAt, 0, handBig, handBig, handBig); b.add(right, handAt, 0, br, bg, bb) }
        val w = worn; if (w.belt) b.add(rig.marks.belt, m, Bone.Torso.ordinal * 12, br, bg, bb)
        if (strap ?: w.strap) b.add(rig.marks.strap, m, Bone.Torso.ordinal * 12, br, bg, bb); if (roll ?: w.roll) b.add(rig.marks.roll, m, Bone.Torso.ordinal * 12, br, bg, bb)
        // What she has in her hands is not on her as well.
        val inked = ring ?: w.ring; box.ringed = inked; val reads = box.reads; if (inked && !reads) b.add(rig.marks.diary, m, Bone.Torso.ordinal * 12, br, bg, bb); if ((pencil ?: w.pencil) && !reads) b.add(rig.marks.pencil, m, Bone.Head.ordinal * 12, hr, hg, hb)
        if ((light ?: w.lamp) && !box.lights) b.add(rig.marks.light, m, Bone.Torso.ordinal * 12, br, bg, bb)
        if (knot ?: w.knot) b.add(rig.marks.knot, m, Bone.Torso.ordinal * 12, br, bg, bb)
        if (w.patches > 0) { b.add(rig.marks.patch, m, Bone.Head.ordinal * 12, hr, hg, hb); if (w.patches > 1) b.add(rig.marks.cross, m, Bone.Head.ordinal * 12, hr, hg, hb) }
        if (toys > 0 || box.signs > 0) box.write(b, tintR, tintG, tintB)
        if (cap > 0) b.add(rig.toys.cap, hatAt, 0, hr, hg, hb)
        if (bandage > 0f) { val o = Bone.BootR.ordinal * 12; m.copyInto(wrap, 0, o, o + 12); val s = 1.3f * bandage * rig.size; mat.scale(wrap, 0, s, s, s); b.add(rig.toys.bandage, wrap, 0, tintR, tintG, tintB) }
        guest?.write(b, tintR, tintG, tintB); cups?.write(b, tintR, tintG, tintB); offer?.write(b, tintR, tintG, tintB); story?.write(b, tintR, tintG, tintB); shadow?.write(b, tintR, tintG, tintB); wake?.write(b, tintR, tintG, tintB)
        b.add(rig.faces[face.ordinal], m, Bone.Head.ordinal * 12, sr, sg, sb)
        if (own > 0.02f) { m.copyInto(beam, 0, Bone.Head.ordinal * 12, Bone.Head.ordinal * 12 + 12); mat.shift(beam, 0, 0f, rig.crown + 0.8f, 2.4f * rig.size); val r = LAMP_BIG * own; mat.scale(beam, 0, r, r, r); b.add(rig.toys.lamp, beam, 0, 1f, 1f, 1f) }
    }

    /** Where a cap sits, metres. */
    fun crown(to: FloatArray) { mat.at(bones, Bone.Head.ordinal * 12, 0f, rig.crown - CAP_LOW * rig.size, -0.6f * rig.size, to, 0) }
    /** The cap on its head, a little askew, or in the air. */
    private fun crowned(scale: Float) {
        val s = rig.headHalf / 8f
        if (cap == 1) { bones.copyInto(hatAt, 0, Bone.Head.ordinal * 12, Bone.Head.ordinal * 12 + 12); mat.shift(hatAt, 0, 0f, rig.crown - CAP_LOW * rig.size, -0.6f * rig.size); mat.turnZ(hatAt, 0, 0.12f); mat.scale(hatAt, 0, s, s, s) }
        else { mat.one(hatAt, 0); hatAt[3] = capX; hatAt[7] = capY; hatAt[11] = capZ; mat.turnY(hatAt, 0, capSpin); mat.turnX(hatAt, 0, capSpin * 0.8f); mat.scale(hatAt, 0, scale * s * 1.15f, scale * s * 1.15f, scale * s * 1.15f) }
    }

    /** The waist, for the line that joins them: three floats, metres. */
    fun waist(to: FloatArray, o: Int) { val t = Bone.Torso.ordinal * 12; mat.at(bones, t, 0f, 2f, 0f, to, o) }
    /** The middle of a mitten, metres. */
    fun mitten(right: Boolean, to: FloatArray, o: Int) {
        val b = if (right) Bone.ForeR else Bone.ForeL; val p = b.ordinal * 3; val h = if (right) 3 else 0
        mat.at(bones, b.ordinal * 12, rig.palm[h] - rig.pivot[p], rig.palm[h + 1] - rig.pivot[p + 1], rig.palm[h + 2] - rig.pivot[p + 2], to, o)
    }

    // ---- where

    /**
     * Whoever tumbles through the air turns about the middle of the body, and whoever has come down has the lowest point of it, seat or boots, on the ground: the bones are laid along the ground
     * ([groundX]) and moved off it by as much as is missing. Back to nothing once they do something else.
     */
    private fun ground(dt: Float, here: Boolean, first: Boolean) {
        // Whoever goes back to the tent shrinks away as he sat.
        if (here) { falls = state == ClimberState.Fall || state == ClimberState.Fly; sits = down; laid = if (down) rest else 0f }
        clear = if (first) (if (sits) 1f else 0f) else if (falls) (if (sits) 1f else (clear + dt / CLEARS).coerceAtMost(1f)) else (clear - dt / LETS_GO).coerceAtLeast(0f)
        // [lift] stays what it was at the last moment of the fall, and less and less of it counts.
        if (!falls) { val l = lift * soft(clear); if (l > 0f) for (i in 0 until Bone.N) bones[i * 12 + 7] += l; return }
        var nx = 0f; var ny = 1f; var nz = 0f
        if (sits) { val k = soft(laid / LAID); nx = groundX * k; nz = groundZ * k; ny = 1f + (groundY - 1f) * k; val l = sqrt(nx * nx + ny * ny + nz * nz); nx /= l; ny /= l; nz /= l; if (ny < 0.9999f) lay(nx, ny, nz) }
        var low = Float.MAX_VALUE; var pack = Float.MAX_VALUE; val all = rig.flesh
        for (i in all.indices) { val f = all[i]; if (f.bone == Bone.Scarf1.ordinal || f.bone == Bone.Scarf2.ordinal || f.bone == Bone.Scarf3.ordinal || f.bone == Bone.Tip.ordinal) continue // cloth: it swings where it likes ([lag])
            val o = f.bone * 12; val m = bones; val p = f.pts
            val a = nx * m[o] + ny * m[o + 4] + nz * m[o + 8]; val b = nx * m[o + 1] + ny * m[o + 5] + nz * m[o + 9]; val c = nx * m[o + 2] + ny * m[o + 6] + nz * m[o + 10]
            val d = nx * (m[o + 3] - x) + ny * (m[o + 7] - y) + nz * (m[o + 11] - z); var k = 0; var least = Float.MAX_VALUE
            while (k < p.size) { val h = a * p[k] + b * p[k + 1] + c * p[k + 2]; if (h < least) least = h; k += 3 }
            if (f.bone == Bone.Pack.ordinal || f.bone == Bone.Lamp.ordinal) pack = min(pack, least + d) else low = min(low, least + d) }
        // In the air the pack is a part of the body; who sits, sits on the seat, and not on the handle of an axe.
        if (pack < low) low += (pack - low) * (if (sits) 1f - soft((laid - 0.12f) / 0.22f) else 1f)
        lift = if (sits) -low else max(0f, -low); val l = lift * soft(clear)
        for (i in 0 until Bone.N) { val o = i * 12; bones[o + 3] += nx * l; bones[o + 7] += ny * l; bones[o + 11] += nz * l }
    }
    /** Turns all bones about the place under them, so that what was up is (nx, ny, nz). */
    private fun lay(nx: Float, ny: Float, nz: Float) {
        // About the level axis (nz, 0, -nx), written out.
        val q = 1f / (1f + ny); val xx = ny + nz * nz * q; val xz = -nx * nz * q; val zz = ny + nx * nx * q; val m = bones
        for (i in 0 until Bone.N) for (c in 0..3) { val o = i * 12 + c; val e = c == 3; val vx = m[o] - if (e) x else 0f; val vy = m[o + 4] - if (e) y else 0f; val vz = m[o + 8] - if (e) z else 0f
            m[o] = xx * vx + nx * vy + xz * vz + if (e) x else 0f; m[o + 4] = -nx * vx + ny * vy - nz * vz + if (e) y else 0f; m[o + 8] = xz * vx + nz * vy + zz * vz + if (e) z else 0f }
    }

    private fun move(dt: Float) {
        val gx = tx - x; val gy = ty - y; val gz = tz - z; val gap = sqrt(gx * gx + gy * gy + gz * gz)
        if (fresh || tight) { x = tx; y = ty; z = tz; leap = 1f }
        else if (leap < 1f || gap > JUMP) {
            // Too far to slide: over in one leap, with an arc, to wherever the place is by then.
            if (leap >= 1f) { leap = 0f; fromX = x; fromY = y; fromZ = z }
            leap = (leap + dt / LEAP_TIME).coerceAtMost(1f)
            val k = soft(leap)
            x = fromX + (tx - fromX) * k; y = fromY + (ty - fromY) * k + LEAP_HIGH * 4f * leap * (1f - leap); z = fromZ + (tz - fromZ) * k
        } else { val k = 1f - exp(-dt / if (state == ClimberState.Fall || state == ClimberState.Zip || state == ClimberState.Fly) 0.015f else 0.05f); x += gx * k; y += gy * k; z += gz * k }

        // Hanging, they turn to the player: a call for help should show a face.
        val want = if (hanging || flags || down) atan2(ex - x, ez - z) else atan2(faceX, faceZ)
        if (fresh) yaw = want else yaw += round(want - yaw) * (1f - exp(-dt / 0.11f))
        val gone = abs(walked - lastWalked); lastWalked = walked
        val pace = if (fresh) 0f else gone / dt.coerceAtLeast(1e-3f)
        moving += ((if (pace > 0.002f) 1f else 0f) - moving) * (1f - exp(-dt / 0.08f))
        fast += (soft((pace - 0.05f) / 0.05f) - fast) * (1f - exp(-dt / 0.15f))
        if (!fresh) { val was = phase; phase += min(gone, 0.05f) / (man.stride * big.coerceAtLeast(0.2f) * (1f + 0.25f * fast)); if ((was * 2f).toInt() != (phase * 2f).toInt()) stepped = true; if (phase > 1000f) phase -= 1000f }

        val sat = down; if (sat && !wasDown && !fresh) landed = true; wasDown = sat
    }
    /** The short way round, -pi..pi. */
    /** How far a mitten is from where it hangs, and from the ground's height, mm. */
    private fun out(p: Pose, o: Int, side: Float): Float { val x = p[o] - 8.4f * side; val y = p[o + 1] - 7.8f + p[Pose.HOP]; val z = p[o + 2] - 0.6f; return sqrt(x * x + y * y + z * z) }
    private fun round(a: Float): Float { var d = a % TAU; if (d > PI) d -= TAU; if (d < -PI) d += TAU; return d }

    // ---- what they do

    /** Which act is played; a new one starts from the pose shown. */
    private fun choose() {
        val now = if (down) SITS else state.ordinal * ACTS + when (state) {
            ClimberState.Wait -> if (moving > 0.5f && deed != Deed.Rim) 1 else if (cheer > 0f) 2 else if (crack > 0f) 5 else if (windy) 3 else if (hauling) 4 else deed.let { if (it != null) DEEDS + it.ordinal else 0 }
            ClimberState.Tug -> if (moving > 0.5f) 1 else 0
            ClimberState.Ride -> if (boxed) 2 else if (steady < 0.5f || act == ClimberState.Ride.ordinal * ACTS + 1 && steady < 0.7f) 1 else 0
            else -> 0
        }
        if (now == act && !fresh) return
        if (fresh) blend = 1f else {
            // Turned over more than once: the same pose with the fewest turns.
            from.set(base); from[Pose.SPIN] = round(from[Pose.SPIN]); from[Pose.SWING] = round(from[Pose.SWING]); blend = 0f
            blendTime = if (down) 0.16f else when (state) { ClimberState.Fall -> if (act / ACTS == ClimberState.Crouch.ordinal) 0.13f else 0.08f; ClimberState.Zip, ClimberState.Fly -> 0.14f; ClimberState.Ride, ClimberState.Freeze -> 0.26f; ClimberState.Crouch -> if (onRope) 0.24f else BLEND; else -> BLEND }
            // Down from the wind, for all to see: a hand has done that.
            if (from[Pose.LONG] > 1.6f && state != ClimberState.Fall) blendTime = max(blendTime, 0.34f)
            // Broken off head over heels or with the arms thrown far out: the way back takes its time.
            if (state != ClimberState.Fall && !down) blendTime *= 1f + 0.35f * abs(from[Pose.SPIN]) / PI.toFloat() + (max(out(from, Pose.HAND_L, 1f), out(from, Pose.HAND_R, -1f)) / 60f - 0.2f).coerceIn(0f, 0.6f)
        }
        if (now / ACTS != act / ACTS) spin = 0f
        yaw = round(yaw + deeds.unwind())
        if (state == ClimberState.Zip) { local(ex, ey, ez); side = if (v[0] < 0f) -1f else 1f }
        act = now; fresh = false
    }

    /** Evan would rather not see it: on every rope his goggles are down, unless he has learned to look. */
    private fun specs(dt: Float) {
        val g = goggles ?: return; val down = shut || (onRope || state == ClimberState.Zip) && !open
        specs = if (down) (specs + dt / SLIDES).coerceAtMost(1f) else (specs - dt / SLIDES).coerceAtLeast(0f); val k = soft(specs); if (k > 0.01f && box.lentName == null) box.slip(g, -5.6f * k, 1.7f * k, 0.10f * k)
    }
    /** Evan after The Knot, by Ada's way: he looks where he goes. */
    private val open get() = high ?: worn.high

    private fun act(dt: Float) {
        val kind = act % ACTS
        when (state) {
            ClimberState.Tent -> {}
            ClimberState.Wait -> when (kind) { 1 -> walk(false); 2 -> cheers(); 3 -> brace(dt); 4 -> haul(); 5 -> teeter(); 0 -> idle(); else -> { local(mateX, y, mateZ); deeds.pose(Deed.all[kind - DEEDS], deedT, v[0], v[2], deedN) } }
            ClimberState.Walk -> { walk(true); if (cheer > 0f) armsUp(); if (wild) base[Pose.HOP] += 5f * abs(sin(own * 8f)) }
            ClimberState.Tug -> if (moving > 0.5f) walk(true) else tug()
            ClimberState.Crouch -> if (onRope) flag() else crouch()
            ClimberState.Dangle, ClimberState.Held -> dangle()
            ClimberState.Fall -> if (down) sitUp() else tumble(dt)
            ClimberState.Cheer -> cheers()
            ClimberState.Zip -> zip()
            ClimberState.Fly -> if (down) sitUp() else fly(dt)
            ClimberState.Ride -> when (kind) { 1 -> holdOn(); 2 -> inBasket(); else -> ride() }
            ClimberState.Freeze -> freeze()
        }
    }

    /** Lowers or raises the hip; the feet stay. */
    private fun hip(h: Float, z: Float = 0f, x: Float = 0f) { base[Pose.HIP] = h; base[Pose.HIP_Z] = z; base[Pose.HIP_X] = x }
    private fun trunk(lean: Float, roll: Float = 0f, twist: Float = 0f) { base[Pose.LEAN] = lean; base[Pose.ROLL] = roll; base[Pose.TWIST] = twist }
    private fun head(nod: Float, turn: Float = 0f, tilt: Float = 0f) { base[Pose.NOD] = nod; base[Pose.TURN] = turn; base[Pose.TILT] = tilt }
    /** A mitten against the side of the head, holding the hat; [up] over the middle of it. */
    private fun hat(right: Boolean, up: Float, k: Float = 1f) {
        val l = base[Pose.LEAN]; val s = if (right) -1f else 1f
        base.hand(right, base[Pose.HIP_X] - 8.4f * sin(base[Pose.ROLL]) + s * (rig.headHalf / rig.size + 0.9f), HIPS + base[Pose.HIP] + 8.4f * cos(l) + 6.6f + up, base[Pose.HIP_Z] + 8.4f * sin(l) + 1.2f, k)
    }
    /** 0..1..0 once every [every] seconds for [long] seconds, at the climber's own time. */
    private fun once(every: Float, long: Float, at: Float = 0f): Float { val p = (own + at) % every; return if (p > long) 0f else soft(min(p, long - p) / 0.28f) }

    private fun idle() {
        val t = own * man.pace; val breath = sin(t * 2.1f); val sway = sin(t * 0.9f)
        hip(-0.35f + 0.25f * breath, 0f, 0.6f * sway); trunk(man.lean * 0.4f, 0.05f * sway); head(man.nod, 0.25f * sin(t * 0.37f + id), 0.05f * sin(t * 0.7f))
        when (id) {
            // The leader: a fist on the hip, chin up; the other hand shades her eyes now and then.
            ADA -> {
                base.hand(false, 8.2f, 7.6f, 1.6f); base.foot(false, 3.4f, 0f, 0.6f, 0f, 0.35f)
                val look = once(7f, 2.6f); base.hand(true, -6.6f, 22.8f, 6.8f, look); base[Pose.TURN] += 0.5f * look * sin(own * 1.6f); base[Pose.LEAN] += 0.10f * look
            }
            // Leans under his pack, thumbs in the straps, and strokes his beard.
            BRAM -> {
                trunk(0.16f + 0.03f * breath, 0.10f * sway); base.hands(4.6f, 11.2f, 6.2f); base.foot(false, 3.4f, 0f, 0.4f, 0f, 0.3f); base.foot(true, -3.4f, 0f, 0.4f, 0f, 0.3f)
                val think = once(8f, 3f, 2f); base.hand(true, -1.5f, 13.2f + 0.9f * sin(own * 5f), 10.2f, think); base[Pose.NOD] += 0.18f * think
            }
            // Never quite still, arms wide, from foot to foot.
            CORA -> {
                trunk(0f, 0.16f * sin(t * 2.6f)); hip(-0.6f + 0.6f * abs(cos(t * 2.6f)), 0f, 1.1f * sin(t * 2.6f)); head(0.12f, 0.2f * sin(t * 0.5f), -0.10f * sin(t * 2.6f))
                base.hands(10.6f, 9.6f + 0.9f * breath, 1.6f)
                base.foot(false, 2.8f, max(0f, sin(t * 2.6f)) * 0.0f, 0f, 0f, 0.2f); base.foot(true, -2.8f, 0f, 0f, 0f, 0.2f)
            }
            // On her toes, hopping, hands out like a small bird.
            DOT -> {
                val h = max(0f, sin(own * 7.5f)); val go = 1f - once(5f, 1.6f)
                base[Pose.HOP] = 2.6f * h * go; base[Pose.SQUASH] = 1f + go * (0.07f * h - 0.06f * max(0f, -sin(own * 7.5f)))
                base.hands(9f, 8f + 3f * h * go, 1f); base.foot(false, 2.4f, 0f, 0f, 0.45f * h * go); base.foot(true, -2.4f, 0f, 0f, 0.45f * h * go)
            }
            // Holds his straps, knees bent, looks about for trouble.
            EVAN -> {
                hip(-1.2f + 0.2f * breath); trunk(0.22f, 0.03f * sway); base.hands(4.4f, 11.4f, 5.6f)
                val dart = sin(t * 0.8f); head(-0.04f, 0.75f * (soft(dart * 3f + 0.5f) - 0.5f) * 2f, 0f)
            }
            // Sits whenever he can, feet swinging; looks back every four seconds.
            FITZ -> {
                hip(-4.4f, -1f); trunk(-0.16f, 0.04f * sway); head(0.16f, 0.2f * sway)
                base.foot(false, 2.7f, 0f, 6.2f, -0.55f + 0.30f * sin(own * 2.6f), 0.25f); base.foot(true, -2.7f, 0f, 6.2f, -0.55f - 0.30f * sin(own * 2.6f), 0.25f)
                base.hands(6.6f, 2.0f, -3.4f)
            }
            // Blows on the hand that has no mitten.
            HOB -> {
                val cold = once(6f, 3.4f, 1f); base.hand(false, 7.6f, 7f, 1.6f); base.foot(true, -3.2f, 0f, 1.6f, -0.25f * max(0f, sin(own * 6f)), 0.4f)
                val rub = 0.7f * sin(own * 16f)
                base.hand(true, -1.5f + rub, 15.6f, 9.6f, cold); base.hand(false, 1.9f - rub, 14.4f, 9.4f, cold); base[Pose.NOD] += -0.20f * cold; base[Pose.LEAN] += 0.12f * cold
            }
        }
    }

    /** A gust on a ledge: down, a hand on the hat. Evan is lowest and holds on with both. */
    /** The right arm is the one thrown out in the wind: 0..1, and where that goes; below 0 not said yet. */
    private var outK = -1f; private var outTo = 0f
    private fun brace(dt: Float) {
        val shake = sin(own * 19f)
        // All of them against it like one row of bent trees; now and then it pushes them upright, and they lie on it again.
        val w = sqrt(windX * windX + windZ * windZ); val c = cos(yaw); val s = sin(yaw); val side = if (w < 0.01f) 0f else (windX * c - windZ * s) / w; val on = if (w < 0.01f) 1f else (windX * s + windZ * c) / w
        val give = 1f - 0.55f * hump(own % 2.3f - 1.7f, 0.12f, 0.3f); val k = soft(w / 0.2f) * give
        base[Pose.SWING] = 0.40f * side * k; base[Pose.HIP_X] = 0f
        if (id == EVAN) { hip(-3.6f + 0.12f * shake); trunk(0.62f); head(-0.34f, 0.3f * sin(own * 2f)); hat(false, 2.5f); hat(true, 2.5f) }
        else {
            hip(-1.6f + 0.15f * shake); trunk(0.22f - 0.34f * on * k, 0.05f * shake); head(-0.05f, 0.2f * sin(own * 1.7f)); 
            // Which arm is out goes by the wind; when they turn in it, the hands change places over a moment.
            if (abs(side) > 0.3f) outTo = if (side > 0f) 1f else 0f else if (outK < 0f) outTo = if (id == FITZ) 1f else 0f
            outK = if (outK < 0f || blend <= 0f) outTo else outK + (outTo - outK) * min(1f, dt / 0.10f)
            // One mitten on the hat; the other arm thrown out behind them.
            base[Pose.LONG] = 0.5f; hat(false, 3.6f); hat(true, 3.6f); base.hand(true, -15.5f, 14.5f + 1.6f * shake, 1f, outK); base.hand(false, 15.5f, 14.5f + 1.6f * shake, 1f, 1f - outK)
        }
        base.foot(false, 4.6f, 0f, 1.6f, 0f, 0.2f); base.foot(true, -4.6f, 0f, -1.4f, 0.2f, 0.2f)
    }

    /** Pulls along with the player, hand under hand down a rope that is only in their heads; strains when the basket stands still. */
    private fun haul() {
        val u = hauled * HEAVES; val strain = sin(own * 27f); val a = tri(u); val b = tri(u + 0.5f); val k = 0.5f - 0.5f * a
        hip(-1.4f - 1.8f * k, 1.2f - 4.6f * k); trunk(0.46f - 1.02f * k, 0.05f * strain); if (hauled > 0.02f && id % 3 == 1) box.strokes.sweat(own); head(0.16f + 0.16f * k, 0.1f * sin(own * 1.3f))
        base.foot(false, 3.4f, 0f, 3.0f, -0.25f * k, 0.15f); base.foot(true, -3.2f, 0f, -2.4f, 0f, 0.25f)
        base.hand(false, 1.6f, 10.8f + 4.8f * a + 0.25f * strain, 10.4f); base.hand(true, -1.6f, 10.8f + 4.8f * b - 0.25f * strain, 10.4f)
        base[Pose.PACK] = -0.06f * k
    }

    /** The ice groans: feet wide, arms out, not a step more than needed, and all eyes on what is under them. */
    private fun teeter() {
        val k = crack.coerceIn(0f, 1f); val rate = 3.2f + 5f * k; val s = sin(own * rate); val c = cos(own * rate * 0.8f); val shake = sin(own * 29f) * k
        // Groaning only: on tiptoe, one boot at a time off it and gently down again. Cracked: down and wide.
        val soft = 1f - soft((k - 0.2f) / 0.2f); val step = sin(own * 3.4f)
        hip((-2.6f - 0.8f * k) * (1f - soft) + 0.4f * soft + 0.2f * shake, -0.3f, 0.9f * s); trunk(0.24f - 0.14f * soft, (0.10f + 0.12f * k) * s, 0.10f * c); base[Pose.HOP] = 1.7f * soft
        base.foot(false, 4.6f - 2.2f * soft, 7.4f * held(step) * soft, 0.8f + 4.2f * held(step) * soft, 0.75f * soft, 0.3f); base.foot(true, -4.6f + 2.2f * soft, 7.4f * held(-step) * soft, -0.4f + 4.2f * held(-step) * soft, 0.75f * soft, 0.3f)
        // Both arms right out, as on a wire: tipping to the side of the boot that stands, and held there.
        val tip = held(step) - held(-step); base[Pose.LONG] = 0.75f; base[Pose.SWING] = 0.10f * tip * soft
        base.hand(false, 17.5f, 15.5f + (2.6f * k) * s - 5.5f * tip * soft, 1.4f + 2f * c); base.hand(true, -17.5f, 15.5f - (2.6f * k) * s + 5.5f * tip * soft, 1.4f - 2f * c)
        if (id % 2 == 0) box.strokes.sweat(own * 0.8f)
        head(-0.42f, 0.55f * sin(own * 1.9f), 0.05f * shake)
    }

    /** Up in the basket, on the load, and not in the least ill any more. */
    private fun inBasket() {
        if (id == FITZ && bandage > 0f) deeds.plays.patient(own, slips) else deeds.plays.king(own, slips)
    }

    /** Where a foot is at [u] 0..1 of its two steps: half on the ground going back, half in the air coming forward. */
    private fun pace(right: Boolean, u0: Float, amp: Float, wide: Float, hill: Float) {
        val u = u0 - kotlin.math.floor(u0); val fz: Float; var fy = 0f; val tip: Float
        if (u < 0.5f) { fz = amp * (1f - 4f * u); tip = -0.38f * (1f - soft(u / 0.09f)) + 0.62f * soft((u - 0.34f) / 0.16f) }
        else { val s = (u - 0.5f) * 2f; fz = -amp + 2f * amp * soft(s); fy = man.lift * sin(PI.toFloat() * s) * (1f + 0.3f * fast); tip = 0.62f - 1.0f * soft(s) + 0.45f * sin(PI.toFloat() * s) }
        base.foot(right, if (right) -wide else wide, fy + hill * fz, fz, tip - 0.6f * hill, if (wide > 1.5f) 0.12f else 0f)
    }

    private fun walk(rope: Boolean) {
        val u = phase; val a = u * TAU; val hill = if (rope && onRope) slope.coerceIn(-1.3f, 1.3f) else 0f; val thin = rope && onRope
        val amp = min(4.2f, man.stride * 250f * 0.85f)
        pace(false, u, amp, if (thin) 1.0f else 2.4f, hill); pace(true, u + 0.5f, amp, if (thin) 1.0f else 2.4f, hill)
        val s = sin(a); val high = 0.5f - 0.5f * cos(2f * a)
        hip(-1.3f + man.bob * high - 0.6f * abs(hill) - (if (id == EVAN) 0.7f else 0f), 0.3f, -man.rock * 4f * s)
        base[Pose.HOP] = (man.spring + fast * 0.8f) * (1f - high) // off the ground between one foot and the other
        base[Pose.HIP_TURN] = 0.22f * cos(a)
        trunk((man.lean + 0.12f * fast + 0.42f * hill).coerceIn(-0.25f, 0.62f), man.rock * s, -0.24f * cos(a))
        head(man.nod + 0.25f * hill, 0f, -man.rock * 0.7f * s); base[Pose.PACK] = 0.05f * cos(2f * a + 0.6f)
        base[Pose.SQUASH] = 1f + 0.035f * (high - 0.5f)
        if (thin) {
            // Arms out like a tightrope walker; hand over hand where it is steep.
            val see = sin(a * 0.5f + id)
            if (id == EVAN && !open) base.hands(8.8f, 9.5f + 1.2f * see, 3.4f) else { base.hand(false, 12.2f, 12.6f + 3.4f * see, 1f); base.hand(true, -12.2f, 12.6f - 3.4f * see, 1f) }
            base[Pose.ROLL] += 0.07f * see
            // The chest a little toward the player: a face and a coat, not a pack.
            local(ex, ey, ez); val to = atan2(v[0], v[2]); val k = (1f - soft((abs(to) - 2.1f) / 0.7f)) * to.coerceIn(-1f, 1f); base[Pose.TWIST] += 0.42f * k; base[Pose.TURN] += 0.30f * k
            val climb = soft((hill - 0.35f) / 0.3f)
            if (climb > 0f) {
                // A mitten holds still on the rope while the body goes by it, then reaches on.
                val r1 = 8.6f + 2.2f * tri(u + 0.5f); val r2 = 8.6f + 2.2f * tri(u)
                base.hand(false, 1.2f, hill * r1 + 1.4f, r1, climb); base.hand(true, -1.2f, hill * r2 + 1.4f, r2, climb)
            } else if (hill < -0.35f) { val sit = soft((-hill - 0.35f) / 0.4f); base[Pose.HIP] -= 1.2f * sit; base[Pose.LEAN] -= 0.12f * sit }
        } else when (id) {
            EVAN, BRAM -> base.hands(4.6f, 11.2f, 5.8f)
            CORA -> { base.hand(false, man.wide, 9.4f + 1.2f * s, -man.swing * cos(a)); base.hand(true, -man.wide, 9.4f - 1.2f * s, man.swing * cos(a)) }
            else -> { val f = cos(a); base.hand(false, man.wide - 0.8f * abs(f), 6.8f + 1.9f * abs(f), 1.4f - man.swing * f); base.hand(true, -man.wide + 0.8f * abs(f), 6.8f + 1.9f * abs(f), 1.4f + man.swing * f) }
        }
        // They have seen the gust before it is there: small, a mitten on the hat, the shoulder into it.
        breeze(); if (windy && !dread) { base[Pose.HIP] -= 1.1f; base[Pose.LEAN] += 0.10f; if (!thumb) hat(id != FITZ && id != CORA, 3.4f) }
        // It breaks: off it, both arms in the air.
        if (flees) { val q = sin(own * 21f); base[Pose.HOP] += 3.2f; base[Pose.LEAN] += 0.22f; base[Pose.LONG] = 0.9f; base.hand(false, 9.5f + 2f * q, 27f, 2f); base.hand(true, -9.5f + 2f * q, 27f, 2f); base[Pose.NOD] -= 0.45f }
        // Over the ice as over a sleeping dog.
        if (softly) { base[Pose.HOP] += 1.6f; base[Pose.LEAN] += 0.14f; base.hands(9.6f, 15.5f + 1.5f * s, 5.5f); base[Pose.NOD] -= 0.35f }
        // Whoever cannot look need not see where they go.
        if (dread) { val q = sin(own * 31f); base[Pose.HIP] -= 1.0f; base[Pose.HIP_X] += 0.3f * q; base.hands(3.0f, 20.0f + base[Pose.HIP], 9.8f); base[Pose.NOD] = -0.10f; return }
        // Evan looks down at where each rope begins.
        if (id == EVAN && thin && ropeT < 0.18f) { base[Pose.NOD] = -0.62f; base[Pose.TURN] = 0f }
    }
    /** Any wind at all, also between two gusts: they lie against it. */
    private fun breeze() {
        val w = sqrt(windX * windX + windZ * windZ); val k = soft((w - 0.04f) / 0.12f) * (0.6f + 1.2f * w); if (k <= 0f) return
        val c = cos(yaw); val s = sin(yaw); base[Pose.SWING] += 0.30f * k * (windX * c - windZ * s) / w; base[Pose.LEAN] -= 0.34f * k * (windX * s + windZ * c) / w
    }
    /** A swing that stays at its peak for a good part of it, 0..1. */
    private fun held(s: Float) = soft(s * 1.9f)
    /** From 1 down to -1 on the first half, quickly back on the second. */
    private fun tri(u: Float): Float { val f = u - kotlin.math.floor(u); return if (f < 0.5f) 1f - 4f * f else -1f + 2f * soft((f - 0.5f) * 2f) }

    private fun armsUp() { val w = sin(own * 13f); base[Pose.LONG] = REACH; base.hand(false, 11f + w, 26f, 1.5f); base.hand(true, -11f + w, 26f, 1.5f); base[Pose.NOD] = 0.3f }

    /** The rope is too steep: heels in, all their weight on it, and a look round at who hung it. */
    private fun tug() {
        val k = 0.5f + 0.5f * sin(own * 10.5f); val hill = slope.coerceIn(-1.6f, 1.6f)
        hip(-2.0f - 0.7f * k, -3.2f * k); trunk(0.18f - 0.75f * k, 0f, 0.12f * sin(own * 5.2f))
        base.foot(false, 2.0f, 1.0f + 0.5f * hill, 3.6f, -0.75f); base.foot(true, -2.0f, 0f, -1.6f + 0.6f * k, 0.15f)
        val r = 7.4f - 3.0f * k; val h = (hill * r + 1.6f).coerceAtMost(12f)
        base.hand(false, 1.0f, h + 1.0f, r + 1.6f); base.hand(true, -1.0f, h, r)
        head(0.10f + 0.22f * k, 0.55f * sin(own * 2.1f), 0.12f * sin(own * 10.5f)); base[Pose.PACK] = -0.08f * k
    }

    /**
     * The wind on a rope: off their feet and out on it like flags, a row of them, both mittens on the rope and the boots highest, clear of the rope whichever way it climbs.
     * As the grip goes ([grip]) they flap harder, and one mitten comes off. A hand that stills the rope ends the state: they come down on their boots again.
     */
    private fun flag() {
        val fear = 1f - grip.coerceIn(0f, 1f); val c = cos(yaw); val s = sin(yaw); val across = windX * c - windZ * s; if (abs(across) > 0.02f) lee = if (across > 0f) 1f else -1f
        // The rope's own way up, toward where the wind goes.
        val along = faceX * windX + faceZ * windZ; val hill = atan(slope.coerceIn(-1.3f, 1.3f)) * (if (along < 0f) -1f else 1f)
        val a = own * (13f + 5f * fear) + id * 1.7f; val flap = (0.09f + 0.13f * fear) * sin(a * 0.8f)
        base[Pose.SWING] = lee * ((if (hill > STEEP) LEVEL else (LEVEL + hill + FLIES).coerceIn(1.5f, 2.9f)) + flap); base[Pose.LONG] = 2.2f
        hip(HANG - 11.5f, 2.5f, 0.9f * sin(a)); trunk(-0.05f, 0.12f * sin(a + 1f), 0f); base.hand(false, 2.4f, 0.4f, 0f); base.hand(true, -2.4f, 0.4f, 0f)
        for (l in 0..1) { val k = if (l == 0) 1f else -1f; base.foot(l == 1, k * 2.7f + 1.6f * sin(a - 1.1f), HANG - 11.0f, 2.5f + k * 2.4f * sin(a * 1.3f), 1.1f) }
        head(0.12f, 0f, 0.10f * sin(a + 0.6f))
        val off = soft((fear - 0.6f) / 0.15f); if (off > 0f) base.hand(lee > 0f, (if (lee > 0f) -1f else 1f) * 13.5f, HANG + 3f + 3f * sin(own * 21f), 7f, off)
    }
    /** Which way the wind goes, in their own frame. */
    private var lee = 1f

    /** The wind on a rope: as low as they go, one mitten on the rope, one on the hat. */
    private fun crouch() {
        val fear = 1f - grip.coerceIn(0f, 1f); val creep = sin(phase * TAU); val hill = if (onRope) slope.coerceIn(-1.3f, 1.3f) else 0f; val wide = if (onRope) 1f else 2.4f
        base.foot(false, wide, hill * (2.6f + creep), 2.6f + creep, -0.5f * hill, 0.1f); base.foot(true, -wide, hill * (-2.6f - creep), -2.6f - creep, 0.35f - 0.5f * hill, 0.1f)
        hip(-3.7f + 0.25f * sin(own * 23f) * fear, -0.6f, 0.5f * sin(own * 3.1f)); trunk(0.60f + 0.2f * hill, 0.10f * sin(own * 3.9f) + 0.40f * fear * sin(own * 8.3f))
        head(-0.10f + 0.12f * sin(own * 1.3f), 0.45f * sin(own * 1.7f), 0.06f * sin(own * 11f))
        val right = id != FITZ && id != CORA
        base.hand(!right, if (right) 1f else -1f, hill * 7.6f + 1.4f, 7.6f); hat(right, 3.2f + 0.5f * sin(own * 17f))
        if (id == EVAN || fear > 0.55f) base.hand(right, if (right) -1f else 1f, hill * 5.2f + 1.4f, 5.4f, if (id == EVAN) 1f else soft((fear - 0.55f) / 0.2f))
    }

    /** Hangs by both mittens, in front of the rope as the player sees it, so that rope never crosses the face. */
    private fun dangle() {
        val safe = state == ClimberState.Held; val panic = if (safe) 0f else 1f - left.coerceIn(0f, 1f); val kick = if (safe) 0.3f else 0.8f + 0.4f * panic
        val along = atan2(faceX, faceZ) - yaw; var hx = sin(along); var hz = cos(along)
        if (hx < 0f || hx < 0.05f && hz < 0f) { hx = -hx; hz = -hz } // from the right mitten to the left
        var px = -hz; var pz = hx; if (pz < 0f) { px = -px; pz = -pz }
        base[Pose.SWING] = (0.16f + 0.16f * panic + (if (windy) 0.10f else 0f)) * kick * sin(own * (2.7f + 1.6f * panic))
        hip(HANG, pz * 6.0f, px * 6.0f); trunk(-0.06f, 0.08f * kick * sin(own * 5f), 0.10f * kick * sin(own * 4f))
        base.hand(false, hx * 9.6f, 0.4f, hz * 9.6f); base.hand(true, -hx * 9.6f, 0.4f, -hz * 9.6f)
        val a = own * (8.5f + 5f * panic); val far = if (safe) 4.4f else 6.4f // as if there were a floor to be found
        for (l in 0..1) { val b = a + l * PI.toFloat(); val s = if (l == 0) 1f else -1f
            base.foot(l == 1, px * 6f + s * (2.8f + 0.8f * kick), HANG + 0.7f + 1.2f * kick * (0.5f + 0.5f * sin(b + 1.2f)), pz * 6f + far * kick * sin(b), 0.5f + 0.4f * cos(b) * kick) }
        head(0.22f, 0f, 0.10f * sin(own * 3f) * kick)
        // Lets go with one mitten to call for help.
        val call = if (safe) 0f else soft((sin(own * 2.2f) - 0.15f) * 3f)
        if (call > 0f) base.hand(true, px * 6f - 12.6f - 1.4f * sin(own * 15f), HANG + 17.5f + 3f * cos(own * 15f), pz * 6f + 5f, call)
    }

    /** Head over heels, all tucked in. */
    private fun tumble(dt: Float) {
        spin += dt * 9.5f; base[Pose.SPIN] = spin % TAU
        hip(-0.5f); trunk(0.65f); head(0.05f, 0f, 0.1f * sin(own * 9f))
        val f = sin(own * 21f)
        base.foot(false, 3.4f, 4.4f + f, 6.6f, -0.7f); base.foot(true, -3.4f, 4.4f - f, 6.6f, -0.7f)
        base.hand(false, 10.6f, 13f + 2f * f, 6f); base.hand(true, -10.6f, 13f - 2f * f, 6f)
    }

    /** Slid to a stop on the seat: the snow it ploughed lies behind, a cloud of it on both sides; sits, legs out, sees stars and rubs its head. */
    private fun sitUp() {
        val k = rest; val jolt = 1f - soft(k / 0.35f); val rub = soft((k - 0.30f) / 0.25f); val r = sin(own * 15f); val sway = sin(own * 4f)
        // Longer legs have farther to go down; and an axe or a ski on the back is swung aside, not stuck into the ground.
        base[Pose.PACK] = (when (id) { ADA -> 0.5f; HOB -> 0.75f; FITZ -> 0.15f; else -> 0f }) * soft(k / 0.2f); hip(-4.6f - (rig.pivot[1] / rig.size - HIPS) - 1.2f * jolt, -0.6f); trunk(-0.16f * jolt + 0.10f * rub, 0.05f * sway + 0.10f * rub)
        base.foot(false, 4.2f, 5f * jolt, 6.6f, -0.8f - 0.5f * jolt, 0.4f); base.foot(true, -4.2f, 5f * jolt, 6.6f, -0.8f - 0.5f * jolt, 0.4f)
        base.hand(false, 8.6f + 4f * jolt, 1.8f + 14f * jolt, -1.6f); base.hand(true, -8.6f - 4f * jolt, 1.8f + 14f * jolt, -1.6f)
        base[Pose.LONG] = 0.5f; hat(true, 4.4f + 1.3f * r, rub); base.hand(true, base[Pose.HAND_R] + 1.6f * r * rub, base[Pose.HAND_R + 1], base[Pose.HAND_R + 2] + 1.2f, rub)
        head(0.16f - 0.3f * jolt, 0.10f * sway, -0.20f * rub + 0.05f * r * rub)
        box.strokes.stars(soft((k - 0.10f) / 0.2f) * (1f - soft((k - 2.2f) / 0.4f)), k, 19f); box.strokes.puff(k * 1.25f + 0.05f, -7f, 3.4f, -1f, 1.5f); box.strokes.puff(k * 1.05f + 0.02f, 8f, 3.0f, 1f, 1.25f)
        // It stays where it was ploughed, however he turns.
        if (!trail.isNaN()) { val s = soft(k / 0.16f); val a = trail - yaw; box.put(rig.toys.skid, Toybox.NONE, 2f * sin(a), 0.5f, 2f * cos(a), -PI.toFloat() / 2f, a, 0f, 1.15f, 1.25f * s) }
    }

    /** Each in their own way. */
    private fun cheers() {
        // A mitten that stays beside the hood is lost against it at 0.7 m: thrown right up, over the fur, it is the shape that says hooray.
        val t = own; val pi = PI.toFloat(); base[Pose.LONG] = BIG
        /** Down, up, and there it stays for a third of a second and more: 0..1. */
        fun peak(every: Float, high: Float, spread: Float): Float {
            val q = t % every; val h = soft((q - 0.21f) / 0.17f) * (1f - soft((q - 0.82f) / 0.16f)); val dip = hump(q - 0.13f, 0f, 0.12f) + 0.6f * hump(q - 1.02f, 0f, 0.1f)
            base[Pose.HOP] = high * h * (1f - 0.10f * sin(own * 9f)); base[Pose.SQUASH] = 1f + 0.06f * h - 0.10f * dip; hip(-2.2f * dip - 0.5f * (1f - h))
            base.foot(false, 2.6f + spread * h, 0f, -1.2f * h, 0.55f * h, 0.1f); base.foot(true, -2.6f - spread * h, 0f, -1.2f * h, 0.55f * h, 0.1f); if (state == ClimberState.Cheer) box.strokes.joy(h, base[Pose.HOP]); return h
        }
        fun jump(rate: Float, high: Float, spread: Float): Float {
            val h = abs(sin(t * rate)); base[Pose.HOP] = high * h; base[Pose.SQUASH] = 0.90f + 0.15f * soft(h * 1.6f); hip(-0.9f + 0.9f * h)
            base.foot(false, 2.6f + spread * h, 0f, -1.2f * h, 0.55f * h, 0.1f); base.foot(true, -2.6f - spread * h, 0f, -1.2f * h, 0.55f * h, 0.1f); return h
        }
        if (wild) { val h = jump(8f, 11f, 3f); val w = sin(t * 16f); trunk(-0.12f); base.hand(false, 15.5f + w, 20f + 8f * h, 1.5f); base.hand(true, -15.5f + w, 20f + 8f * h, 1.5f); head(0.28f, 0f, 0.14f * w); box.strokes.joy(1f, base[Pose.HOP]); return }
        when (id) {
            // One fist, straight up, again and again.
            ADA -> { val h = peak(1.25f, 6f, 1.6f); trunk(-0.10f, 0.12f * h); base.hand(true, -10.5f - 2.5f * h, 14f + 20f * h, 1.5f); base.hand(false, 9.4f, 8.2f, 0.6f); head(0.30f, 0.1f * sin(t * 2.6f)) }
            // Hardly leaves the ground: rocks from boot to boot with both arms up.
            BRAM -> { val q = sin(t * 3.4f); val s = held(q) - held(-q); hip(-0.6f, 0f, 1.6f * s); trunk(-0.10f, 0.22f * s); base.foot(false, 3.4f, 2.0f * max(0f, -s), 0f, 0f, 0.35f); base.foot(true, -3.4f, 2.0f * max(0f, s), 0f, 0f, 0.35f)
                base[Pose.SWING] = -0.14f * s; base.hand(false, 17.5f, 26.5f, 2f); base.hand(true, -17.5f, 26.5f, 2f); head(0.26f, 0f, 0.12f * s) }
            // Both arms from side to side.
            CORA -> { val h = peak(1.15f, 5f, 2.2f); val q = sin(t * 2.73f); val w = held(q) - held(-q); trunk(-0.05f, 0.20f * w); base.hand(false, 11f + 5.5f * h - 2f * w, 15f + 13f * h, 1.5f); base.hand(true, -11f - 5.5f * h - 2f * w, 15f + 13f * h, 1.5f); head(0.28f, 0f, 0.16f * w) }
            // Twice as high as anyone, like a star; every third one is a somersault.
            DOT -> { val h = peak(1.1f, 15f, 5.4f); base.hands(9.6f + 8f * h, 11f + 12f * h, 1.5f); head(0.25f); val n = t / 1.1f; if (n.toInt() % 3 == 2) base[Pose.SPIN] = -TAU * soft((n - n.toInt() - 0.22f) / 0.60f) }
            // Two fists shaken before his chest, then up they go: it held!
            EVAN -> { val s = sin(t * 20f); val up = peak(1.45f, 3.4f, 1.2f); base[Pose.HIP] -= 1.0f * (1f - up); trunk(0.20f - 0.26f * up)
                base.hands(5.6f + 11.0f * up, 11.6f + 0.9f * s * (1f - up) + 15f * up, 6.8f - 5f * up); head(0.05f + 0.25f * up) }
            // A deep bow, one arm swept out behind, and up again.
            FITZ -> { val k = soft((sin(t * 2.7f) + 0.35f) * 1.5f); hip(-0.6f * k, -1.6f * k); trunk(-0.12f + 1.05f * k); base.foot(false, 2.6f, 0f, 3.4f, -0.3f * k); base.foot(true, -2.6f, 0f, -1.4f, 0f, 0.3f)
                base.hand(true, -1f - 14.5f * (1f - k), 7.5f + 20.5f * (1f - k), 6f - 4f * (1f - k)); base.hand(false, 15.5f, 15f + 3f * (1f - k), -7f * k); head(0.24f - 0.62f * k) }
            // A jig: heel and toe, the bare hand high.
            else -> { val s = sin(t * 6.2f); val l = max(0f, s); val r = max(0f, -s); base[Pose.HOP] = 2.6f * abs(s); hip(-0.6f, 0f, 1.0f * s); trunk(-0.10f, 0.12f * s)
                base.foot(false, 2.6f + 1.5f * l, 3.6f * l, 5.4f * l, -0.6f * l); base.foot(true, -2.6f - 1.5f * r, 3.6f * r, 5.4f * r, -0.6f * r)
                base.hand(true, -10.8f + 1.6f * sin(t * 12.4f), 26.5f, 1.5f); base.hand(false, 8.4f, 7.8f, 1.4f); head(0.22f, 0f, 0.14f * s) }
        }
    }

    /**
     * Down the rope: hung from one mitten held ahead, on the player's side of the rope, the body trailing after it with
     * the boots up in front and the other arm thrown back in the air. Bram and Evan would rather use both.
     */
    private fun zip() {
        val g = side; val both = id == BRAM || id == EVAN; val near = g < 0f // the arm on the player's side is the free one
        val buzz = sin(own * 31f); val pump = sin(own * 7f); val out = 7.4f
        base[Pose.SWING] = g * (0.04f + (if (both) 0.05f else 0.11f) * sin(own * 3.3f))
        val y0 = -18.6f + 0.25f * buzz; val z0 = -6.0f
        hip(y0, z0, g * out); trunk(-0.46f, g * -0.10f, 0.10f * pump); head(-0.02f, 0.22f * g)
        base.hand(!near, 0f, 0.6f, 0.6f)
        if (both) base.hand(near, 0f, 0.6f, 4.2f) else when (id) {
            else -> { base[Pose.LONG] = 0.25f; val ahead = if (id == ADA) 1f - soft((clock - 0.35f) / 0.25f) else 0f // onward! and then: whooo
                base.hand(near, g * (out + 6.5f), y0 + 23.5f + 4.0f * sin(own * 13f), z0 - 7.5f + 3f * cos(own * 13f)); base.hand(near, g * (out + 6.0f), y0 + 13.5f + 0.8f * pump, z0 + 9.5f, ahead) }
        }
        // Legs out in front, soles first; those who like it kick.
        for (l in 0..1) { val s = if (l == 0) 1f else -1f; val kick = if (both) 0f else sin(own * 9f + l * PI.toFloat()); base.foot(l == 1, g * out + s * 2.8f, y0 + 6.6f + 1.5f * kick, z0 + 13.0f, 1.0f + 0.15f * kick, 0.25f) }
    }

    /** Past the end of the rope, and the air is thick: arms out, rowing, over once, slowly. */
    private fun fly(dt: Float) {
        if (clock > 0.6f) spin -= dt * (if (id == DOT) 4.6f else 1.7f); base[Pose.SPIN] = -0.15f + 0.35f * sin(own * 1.3f) + spin
        val a = own * 6.5f; val r = sin(a); val c = cos(a)
        hip(-0.2f); trunk(0.05f, 0.10f * r, 0.12f * c); head(0.18f, 0.35f * sin(own * 2f), 0.08f * r)
        base.hand(false, 12.4f, 14.5f + 5f * r, 2.6f * c); base.hand(true, -12.4f, 14.5f - 5f * r, -2.6f * c)
        base.foot(false, 5.6f, 0.8f + 1.2f * c, 3.4f * r, 0.45f); base.foot(true, -5.6f, 0.8f - 1.2f * c, -3.4f * r, 0.45f)
    }

    /** On a giant's palm that is still: knees soft, arms a little out, all eyes. */
    private fun ride() {
        val s = sin(own * 2.4f); val loose = 1f - soft((steady - 0.5f) / 0.5f)
        base[Pose.HOP] = 3.2f * hump(clock - 0.16f, 0f, 0.16f) // one hop from the rock onto the skin
        hip(-1.0f - 1.4f * loose + 0.3f * s, 0f, 0.7f * s); trunk(0.06f, 0.10f * s + 0.10f * loose * sin(own * 6f))
        base.foot(false, 3.2f, 0f, 0.9f, 0f, 0.2f); base.foot(true, -3.2f, 0f, -0.7f, 0f, 0.2f)
        base.hand(false, 10.4f, 9.4f + 1.6f * s, 1.6f); base.hand(true, -10.4f, 9.4f - 1.6f * s, 1.6f); head(0.25f, 0.3f * sin(own * 0.9f))
    }

    /** It tilts: sits, both mittens flat on the skin, leaning against the slope. */
    private fun holdOn() {
        val s = sin(own * 9f); val w = 1f - steady.coerceIn(0f, 1f)
        hip(-4.6f, -0.8f); trunk(-0.10f + 0.05f * s, 0.12f * sin(own * 3.7f) * w)
        base.foot(false, 3.8f, 0f, 5.4f, -0.15f, 0.35f); base.foot(true, -3.8f, 0f, 5.4f, -0.15f, 0.35f)
        base.hand(false, 8.8f, 1.7f, 0.4f); base.hand(true, -8.8f, 1.7f, 0.4f); head(0.12f, 0.4f * sin(own * 2.3f), 0.06f * s)
    }

    /** Out of the light: arms round themselves, knees together, only the head dares to move. */
    private fun freeze() {
        // Where is the light? A mitten over the brow, the other arm feels about in the dark; then both round himself, for it is cold there.
        val c = (own + 0.7f * id) % 4.2f; val brr = soft((c - 2.7f) / 0.2f) * soft((4.1f - c) / 0.2f); val cold = 0.35f * sin(own * 41f) * (0.3f + 0.7f * brr); val feel = sin(own * 3.1f)
        hip(-1.4f - 1.8f * brr, -0.4f, cold); trunk(0.02f + 0.24f * brr, 0.08f * feel * (1f - brr)); base.foot(false, 2.6f, 0f, 0.6f, 0f, 0.2f); base.foot(true, -2.6f, 0f, 0f, 0f, 0.2f); base[Pose.LONG] = 0.9f * (1f - brr)
        base.hand(true, -5.2f, 24.6f, 8.4f); base.hand(false, 17.0f, 15.5f + 3f * feel, 5.0f); base.hand(false, -4.4f + cold, 10.0f, 8.4f, brr); base.hand(true, 4.4f + cold, 8.2f, 9.0f, brr)
        head(0.05f, 0.35f * feel * (1f - brr), 0.05f * sin(own * 43f)); box.strokes.shiver(brr, own)
    }

    // ---- on top of it: the head, and an arm that waves, points or helps

    /** [k] goes to 1 or 0 within about [time]. */
    private fun ease(k: Float, on: Boolean, dt: Float, time: Float) = k + ((if (on) 1f else 0f) - k) * (1f - exp(-dt / time))

    private fun onTop(dt: Float) {
        val p = shown; val bound = hanging || state == ClimberState.Fall || state == ClimberState.Zip || state == ClimberState.Fly
        val calm = state == ClimberState.Wait || state == ClimberState.Cheer || state == ClimberState.Ride || state == ClimberState.Freeze
        waveK = ease(waveK, wave > 0f && !bound, dt, 0.08f)
        val to = if (calm && state != ClimberState.Freeze) pointing else null
        val points = to != null && wave <= 0f && moving < 0.5f && cheer <= 0f
        pointK = ease(pointK, points, dt, 0.11f)
        val h = help; helpK = ease(helpK, h != null && !bound && wave <= 0f, dt, 0.10f)

        // What catches their eye: a hand first, then whom they wave to or point at, then a friend, or the giant above.
        val at = deed != null && act >= ClimberState.Wait.ordinal * ACTS + DEEDS; val idle = calm && cheer <= 0f && !at; val turnTaken = (own * (0.23f + id * 0.021f)) % 1f
        val look = gazing; val pal = friend
        val on = when {
            state == ClimberState.Fall || down -> false
            look != null -> { sight(look.x, look.y, look.z, dt, 0.09f); true }
            state == ClimberState.Held || state == ClimberState.Dangle || waveK > 0.3f && wave > 0f -> { sight(ex, ey, ez, dt, 0.12f); true }
            h != null -> { sight(h.x, h.y, h.z, dt, 0.12f); true }
            calm && watch != null && deed != Deed.Handstand && deed != Deed.Trip -> { val w = watch!!; sight(w.x, w.y, w.z, dt, 0.14f, deed?.rite == true); true }
            // At the place, and now and then at the giant: do you see it too?
            points && to != null && turnTaken > 0.28f -> { sight(to.x, to.y, to.z, dt, 0.12f); true }
            idle && turnTaken < (if (glad) 0.5f else 0.34f) -> { sight(ex, ey, ez, dt, 0.16f); true }
            idle && pal != null && turnTaken in 0.5f..0.72f -> { sight(pal.x, pal.y + EYES, pal.z, dt, 0.16f, true); true }
            else -> false
        }
        gazeK = ease(gazeK, on, dt, if (look != null) 0.10f else 0.18f)
        p[Pose.TURN] += (gazeYaw.coerceIn(-1.25f, 1.25f) - p[Pose.TURN]) * gazeK; p[Pose.NOD] += (gazeNod - p[Pose.NOD]) * gazeK
        // Too far round for a neck: the trunk goes along.
        p[Pose.TWIST] += (gazeYaw - gazeYaw.coerceIn(-0.9f, 0.9f)) * 0.8f * gazeK * (if (bound) 0f else 1f)
        if (look != null && idle) { p[Pose.HIP] += 0.5f * gazeK; p[Pose.LEAN] -= 0.06f * gazeK }

        // Fitz looks back every four seconds.
        if (id == FITZ && !glad && !at && crack <= 0f && look == null && h == null && !points && waveK < 0.3f && cheer <= 0f && (state == ClimberState.Wait || state == ClimberState.Walk)) {
            val back = hump(own % 4f - 0.7f, 0.42f, 0.24f); p[Pose.TURN] += (1.9f - p[Pose.TURN]) * back; p[Pose.TWIST] += 0.75f * back; p[Pose.NOD] += (0.1f - p[Pose.NOD]) * back
        }

        if (pointK > 0.01f && to != null) { local(to.x, to.y, to.z); val l = sqrt(v[0] * v[0] + (v[1] - 13f) * (v[1] - 13f) + v[2] * v[2]).coerceAtLeast(1f); aim[0] = v[0] / l; aim[1] = (v[1] - 13f) / l; aim[2] = v[2] / l }
        if (pointK > 0.01f) {
            // The whole arm, half as long again, as on a poster; on the side the place is. Two hops to begin with: there!
            p[Pose.LONG] = max(p[Pose.LONG], BIG * pointK); pointFor += dt; if (pointFor < 0.9f && base[Pose.HOP] < 0.5f) p[Pose.HOP] += 3.2f * abs(sin(pointFor * TAU / 0.9f)) * pointK
            if (pointK < 0.2f) reach = if (aim[0] < 0.1f) 1f else 0f
            val right = reach > 0.5f; val s = if (right) -1f else 1f
            p[Pose.TWIST] += atan2(aim[0], max(aim[2], 0.2f)).coerceIn(-0.8f, 0.8f) * 0.45f * pointK; p[Pose.LEAN] += 0.10f * pointK
            // Beside the big hood, not through it.
            var hx = s * 4.2f + aim[0] * POINT; val hy = 13.4f + p[Pose.HIP] + aim[1] * POINT; if (hy > 15f && abs(hx) < 9.4f && aim[2] < 0.75f) hx = s * 9.4f
            p.hand(right, hx, hy, aim[2] * POINT + 1f, pointK)
            // Weight on the foot that side, the other mitten on the hip: one long line, and nothing else moves.
            p.hand(!right, -s * 9.2f, 8.4f + p[Pose.HIP], 0.4f, pointK); p[Pose.SWING] += (if (right) 0.10f else -0.10f) * pointK
        } else pointFor = 0f
        if (waveK > 0.01f) {
            // Right out and up, from one side to the other, and a moment at each: a mitten beside the hood is lost.
            val q = sin(own * (if (id == BRAM) 6.5f else 8.5f)); val w = held(q) - held(-q); val y0 = p[Pose.HIP]; p[Pose.LONG] = max(p[Pose.LONG], BIG * waveK)
            when (id) {
                EVAN -> { p.hand(true, -13.6f + 1.8f * w, 20.5f + y0 - 0.8f * w, 3.4f, waveK) } // a small one, for him
                CORA -> { p.hand(true, -15.0f + 3.4f * w, 26f + y0 + 1.6f * w, 2f, waveK); p.hand(false, 15.0f + 3.4f * w, 26f + y0 - 1.6f * w, 2f, waveK); p[Pose.ROLL] += 0.14f * w * waveK }
                DOT -> { p.hand(true, -14.5f + 3.6f * w, 26f + y0 + 2f * w, 2f, waveK); p[Pose.HOP] += 3.4f * abs(sin(own * 7f)) * waveK }
                else -> p.hand(true, -14.8f + 3.8f * w, 25.5f + y0 + 2f * w, 2.4f, waveK)
            }
            val o = Pose.HAND_R; val yo = box.strokes.you; if (waveK > 0.5f && id != EVAN) box.strokes.wave(waveK, p[o] * cos(yo) - p[o + 2] * sin(yo), p[o + 1] + p[Pose.HOP] + 1f, if (cos(yo) > 0f) -1f else 1f)
            p[Pose.ROLL] += 0.09f * waveK; p[Pose.TWIST] += (gazeYaw * 0.5f).coerceIn(-0.6f, 0.6f) * waveK; p[Pose.TILT] += 0.12f * waveK
        }
        // A mitten to the player's fingertip, as far as it goes, on tiptoe if need be; it stays where the finger was while the arm comes down.
        val tip = touch; touchK = ease(touchK, tip != null && !bound, dt, 0.07f)
        if (tip != null) { local(tip.x, tip.y, tip.z); for (q in 0..2) finger[q] = v[q]; if (touchK < 0.15f) reach = if (v[0] < 0f) 1f else 0f }
        if (touchK > 0.01f) {
            val right = reach > 0.5f; val s = if (right) -1f else 1f; val rise = (finger[1] - 22f).coerceIn(0f, 5f) * 0.6f * touchK; if (base[Pose.HOP] < 0.5f && state != ClimberState.Walk) p[Pose.HOP] += rise
            val up = 13.6f + p[Pose.HIP]; val x = finger[0] - s * 4.6f; val y = finger[1] - rise - up; val z = finger[2] - 0.6f; val m = min(1f, ARM * 1.35f / sqrt(x * x + y * y + z * z).coerceAtLeast(0.1f))
            if (thumb && touchK > 0.4f) box.put(rig.toys.thumb, if (right) Toybox.RIGHT else Toybox.LEFT, 0f, 0.6f, 0f)
            p[Pose.LONG] = max(p[Pose.LONG], REACH * touchK); p.hand(right, s * 4.6f + x * m, up + y * m, z * m + 0.6f, touchK)
        }
        if (h != null) { local(h.x, h.y, h.z); aim[0] = v[0]; aim[1] = v[1]; aim[2] = v[2]; if (helpK < 0.2f) reach = if (v[0] < 0f) 1f else 0f }
        if (helpK > 0.01f) {
            val right = reach > 0.5f
            if (state == ClimberState.Walk || state == ClimberState.Crouch) p.hand(right, aim[0], aim[1], aim[2], helpK) // the one who comes up
            else {
                // Down on the rim, leaning out, the other arm back for balance.
                val r = sqrt(aim[0] * aim[0] + aim[2] * aim[2]).coerceAtLeast(0.1f); val dx = aim[0] / r; val s = if (right) 1f else -1f
                p[Pose.HIP] += (-3.0f - p[Pose.HIP]) * helpK; p[Pose.LEAN] += (0.68f - p[Pose.LEAN]) * helpK; p[Pose.TWIST] += (dx * 0.8f - p[Pose.TWIST]) * helpK
                p.hand(right, aim[0], aim[1], aim[2], helpK); p.hand(!right, s * 9.4f, 11.5f, -5f, helpK)
            }
        }
    }

    /** A place in the mesh's frame, in the pose's: millimetres, x to their left, y over the feet, z ahead. Into [v]. */
    private fun local(ax: Float, ay: Float, az: Float) {
        val dx = ax - x; val dy = ay - y; val dz = az - z; val s = sin(yaw); val c = cos(yaw); val k = 1f / (MM * big * rig.size)
        v[0] = (dx * c - dz * s) * k; v[1] = dy * k; v[2] = (dx * s + dz * c) * k
    }
    /** Turns the eyes toward a place, softly, within about [time]; with [open] no farther than keeps the face to the player, who else sees a row of hoods. */
    private fun sight(ax: Float, ay: Float, az: Float, dt: Float, time: Float, open: Boolean = false) {
        local(ex, ey, ez); val you = atan2(v[0], v[2])
        local(ax, ay, az); val dy = v[1] - 21f - shown[Pose.HIP]
        var wantYaw = atan2(v[0], v[2]).coerceIn(-1.7f, 1.7f); if (open && abs(you) < 1.2f) wantYaw = wantYaw.coerceIn(you - ASIDE, you + ASIDE)
        val wantNod = atan2(dy, sqrt(v[0] * v[0] + v[2] * v[2])).coerceIn(-0.6f, 0.8f)
        val k = if (gazeK < 0.05f) 1f else 1f - exp(-dt / time)
        gazeYaw += (wantYaw - gazeYaw) * k; gazeNod += (wantNod - gazeNod) * k
    }

    private fun faces(dt: Float) {
        val brave = id == ADA || id == CORA || id == DOT || id == HOB
        val want = if (down) (if (rest < 0.25f) Face.Fright else if (rest % 1.6f < 0.8f) Face.Effort else Face.Worry) else when (state) {
            ClimberState.Dangle -> if (left < 0.4f || clock < 0.5f) Face.Fright else Face.Worry
            ClimberState.Held -> if (clock < 0.35f) Face.Worry else Face.Joy
            ClimberState.Fall -> Face.Fright
            ClimberState.Tug -> if (moving > 0.5f || own % 3f > 2.2f) Face.Worry else Face.Effort
            ClimberState.Crouch -> if (grip < 0.5f || onRope) Face.Fright else Face.Worry
            ClimberState.Zip -> if (dread) Face.Effort else if (id == EVAN) (if (open) Face.Open else Face.Fright) else if (id == BRAM) Face.Effort else Face.Joy
            ClimberState.Fly -> if (brave) Face.Joy else Face.Fright
            ClimberState.Ride -> if (boxed && slips) Face.Fright else if (act % ACTS == 1) Face.Worry else if (brave || boxed || clock > 2f) Face.Joy else Face.Open
            ClimberState.Freeze -> if (own % 3.2f < 1.1f) Face.Fright else Face.Worry
            ClimberState.Cheer -> Face.Joy
            ClimberState.Walk -> if (dread) Face.Effort else if (cheer > 0f || wave > 0f || thumb) Face.Joy else if (windy || softly) Face.Worry else if (help != null || slope > 0.6f) Face.Effort else if (id == EVAN && ropeT < 0.18f && !open) Face.Worry else Face.Open
            else -> if (deed != null && (deed!!.greet || deed!!.tale) && act % ACTS >= DEEDS) deeds.face(deed!!, deedT, deedN) else if (crack > 0f && cheer <= 0f) (if (crack > 0.55f) Face.Fright else Face.Worry) else if (cheer > 0f || wave > 0f || gazing != null) Face.Joy else if (deed != null && act % ACTS >= DEEDS) deeds.face(deed!!, deedT, deedN) else if (crack > 0f) if (crack > 0.55f) Face.Fright else Face.Worry else if (hauling && !windy) Face.Effort else if (glad && !windy) Face.Joy else if (windy) Face.Worry else if (help != null) Face.Effort else Face.Open
        }
        faceFor += dt
        val every = 3.1f + (id * 0.77f) % 1.8f; val shut = own % every < 0.12f
        // No face for less than a fifth of a second, except a blink.
        if (face == Face.Blink && !shut && want != Face.Blink) { face = want; faceFor = 0f }
        else if (want == Face.Blink) { face = want; faceFor = 0f }
        else if (shut && want == Face.Open) face = Face.Blink
        else if (want != face && faceFor > 0.2f) { face = want; faceFor = 0f }
    }

    /** What hangs loose follows, each link after the one above. */
    private fun lag(dt: Float, scale: Float) {
        val m = bones; val p = rig.pivot; val torso = Bone.Torso.ordinal * 12
        // The wind from ahead, their own speed's included: strong, it takes the scarf round the neck and out behind.
        val nx = m[torso + 3]; val nz = m[torso + 11]; var ahead = -(windX * sin(yaw) + windZ * cos(yaw))
        if (known && dt > 1e-4f) ahead += ((nx - neck[0]) * sin(yaw) + (nz - neck[2]) * cos(yaw)) / (dt * scale)
        neck[0] = nx; neck[2] = nz; known = true
        stream += (soft((ahead - 0.13f) / 0.15f) - stream) * (1f - exp(-dt / 0.14f))
        val long = 1f + (if (state == ClimberState.Zip) 1.1f else 0.8f) * stream; val wide = if (state == ClimberState.Zip) 1f + 0.7f * stream else 1f; val wy = 0.25f * stream // on the slide it is a flag
        for (i in 0..2) {
            val b = Bone.Scarf1.ordinal + i; val o = b * 12
            if (i > 0) { val u = o - 12; mat.at(m, u, p[b * 3] - p[b * 3 - 3], p[b * 3 + 1] - p[b * 3 - 2], p[b * 3 + 2] - p[b * 3 - 1], v, 0); m.copyInto(m, o, torso, torso + 12); m[o + 3] = v[0]; m[o + 7] = v[1]; m[o + 11] = v[2] }
            else if (stream > 0.001f) { val k = stream; val u = rig.size
                mat.at(m, torso, p[b * 3] + (3.0f * u - p[b * 3]) * k - p[3], p[b * 3 + 1] + ((rig.neck + 1.6f * u) - p[b * 3 + 1]) * k - p[4], p[b * 3 + 2] + (-4.4f * u - p[b * 3 + 2]) * k - p[5], v, 0); m[o + 3] = v[0]; m[o + 7] = v[1]; m[o + 11] = v[2] }
            val x = if (i < 2) p[b * 3 + 3] - p[b * 3] else rig.scarfEnd[0]; val y = if (i < 2) p[b * 3 + 4] - p[b * 3 + 1] else rig.scarfEnd[1]; val z = if (i < 2) p[b * 3 + 5] - p[b * 3 + 2] else rig.scarfEnd[2]
            scarf[i].step(mat, m, o, x, y, z, if (i > 0) scarf[i - 1] else null, windX, wy, windZ, own, dt, scale)
            if (stream > 0.001f) mat.pull(m, o, scarf[i].d, long); if (wide > 1.01f) mat.scale(m, o, wide, wide, wide)
        }
        tip?.step(mat, m, Bone.Tip.ordinal * 12, 0f, 1f, if (id == CORA) 0f else -0.25f, null, windX, 0f, windZ, own, dt, scale)
        lamp?.step(mat, m, Bone.Lamp.ordinal * 12, 0.2f, 1f, 0f, null, windX, 0f, windZ, own, dt, scale)
    }

    companion object {
        const val ADA = 0; const val BRAM = 1; const val CORA = 2; const val DOT = 3; const val EVAN = 4; const val FITZ = 5; const val HOB = 6
        /** Half a rope's thickness, m. */
        const val ROPE_R = 0.002f
        private const val MM = 0.001f
        /** Seconds: until a body that falls turns about its middle and not about its place on the rope; until one that is caught hangs where the rules have it; until one who has come down is laid along the ground. */
        private const val CLEARS = 0.25f; private const val LETS_GO = 0.20f; private const val LAID = 0.16f
        /** The height the trunk turns about, and how far under a rope it is for one who hangs, mm. */
        /** How many times the size of their models they are on ledges and ropes ([Cast]): what two bodies keep between them grows with it, a place on a ledge does not. */
        const val MAN = 1.35f
        /** How far over the rope's own line they fly in a gust, radians. */ private const val FLIES = 0.72f; /** Level; and from which way up on they fly level under the rope, not over it. */ private const val LEVEL = 1.6f; private const val STEEP = 0.5f; private const val HIPS = 6.2f; private const val HANG = -21f
        /** The act of all who have come down, from a fall or a flight. */ private val SITS = ClimberState.Fall.ordinal * ACTS + 1
        /** Acts a state may have; how much longer than usual an arm gets in a cheer; how far from the player's eye a face turns to a friend, radians; pulls a haul. */
        /** So long the goggles take, s. */ private const val SLIDES = 0.3f; internal const val ACTS = 256; internal const val DEEDS = 6; private const val REACH = 0.3f; private const val ASIDE = 0.8f; private const val HEAVES = 14f
        /** How far a mitten that points is from the shoulder, mm. */
        private const val ARM = 15f; private const val POINT = 21f
        /** The same for an arm that is to be seen across the room. */
        internal const val BIG = 0.8f
        /** A friend's eyes over their feet, m. */
        private const val EYES = 0.021f
        private const val APPEAR = 0.25f; private const val BLEND = 0.2f
        /** Under this much red in the tint it is night and nobody shines on them; the light of their own lamp on the head; its radius, mm. */
        private const val NIGHT = 0.78f; private const val LAMP_R = 1.45f; private const val LAMP_G = 1.28f; private const val LAMP_B = 0.90f; private const val LAMP_BIG = 3.3f
        /** And the least light the rest of them gets there: moonlight. */
        /** How little of the sky's tint a face takes: 0 all of it. */
        private const val PALE = 0.6f
        private const val LEAST_R = 0.74f; private const val LEAST_G = 0.80f; private const val LEAST_B = 0.95f
        /** A gap over this is leapt, m; in this time; this high. */
        private const val JUMP = 0.12f; /** How far under the top of the hood a cap's rim is, mm. */ private const val CAP_LOW = 4.2f; private const val LEAP_TIME = 0.45f; private const val LEAP_HIGH = 0.05f
    }
}
