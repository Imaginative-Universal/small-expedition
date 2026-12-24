package com.jamesashley.expedition.kit.platform

import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.scene.len
import com.jamesashley.expedition.kit.scene.times
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import com.jamesashley.expedition.kit.scene.minus
import com.jamesashley.expedition.kit.scene.plus
import com.pico.spatial.tracking.hand.HandJoint
import com.pico.spatial.tracking.hand.HandTrackingProvider

/**
 * The hands, for the direct grab: a pinch closed right at a card, letter, orb or node takes it, the way the
 * gaze-and-pinch does from afar (the screen decides what is under the pinch). Each frame [read] gives, per hand,
 * the pinch point in a frame's space and whether the pinch is closed. It is read from the fingertips ([TipPinch]); the
 * SDK's own pinch (closes above 0.85, opens below 0.5) stands in only once the tips have been missing for [HOLD]: before
 * that the hand reads as lost, for the two do not agree on fingers 22 to 35 mm apart, and one frame without tips read as
 * letting go. In both headset plays of 2026-12-24 a game that went by the SDK's pinch alone, and waited for its `isReady`,
 * saw no hand at all. A hand whose joints do not change at all for [FROZEN] s is an old one told again: lost as well.
 *
 * The provider is made only once the hand-tracking permission is held (a provider made before stays refused for the
 * life of the process, found in Sister-pico), retried every 2 s. Headset only: the emulator has no hands.
 */
class Hands(private val context: Context) {
    /**
     * [firm]: the pinch is fully closed (above 0.75), not on its way open; a carried thing follows only a firm pinch. [gap]: between
     * the tips, metres, smoothed.
     */
    class Pinch(val point: Vector3, val closed: Boolean, val firm: Boolean = closed, val gap: Float = if (closed) 0f else 1f)

    /** The index fingertips this frame (left, right) in the frame [read] was given; null: not tracked. */
    val tips: Array<Vector3?> = arrayOf(null, null)
    /**
     * The whole of each hand this frame, as [WHOLE] points a hand (five fingertips and the palm; left hand first), in
     * the frame [read] was given; null where not tracked. For things a hand sweeps through (Kevin's points).
     */
    val whole: Array<Vector3?> = arrayOfNulls(2 * WHOLE)
    private val wholeJoints = listOf(HandJoint.Index.INDEX_TIP, HandJoint.Index.MIDDLE_TIP, HandJoint.Index.RING_TIP,
        HandJoint.Index.LITTLE_TIP, HandJoint.Index.THUMB_TIP, HandJoint.Index.PALM)

    /**
     * Every joint of each hand when [skeleton] is on: [JOINTS] a hand (left first), indexed by
     * `HandJoint.Index.ordinal` (PALM, WRIST, THUMB_METACARPAL..THUMB_TIP, INDEX_METACARPAL..INDEX_TIP, MIDDLE.., RING..,
     * LITTLE..), position and rotation in the frame [read] was given; null where not tracked. Off by default (52
     * conversions a frame).
     */
    var skeleton = false
    val jointPos: Array<Vector3?> = arrayOfNulls(2 * JOINTS)
    val jointRot: Array<Quat?> = arrayOfNulls(2 * JOINTS)
    private val allJoints = HandJoint.Index.values()

    private var provider: HandTrackingProvider? = null
    private var started = false
    private var retryAt = 0f
    private var clock = 0f
    private var said = ""
    /** What was learned of each hand is a setting: it outlives Restart and the launch. */
    private val pinch = Array(2) { PinchReader(TipLesson(com.jamesashley.expedition.kit.Save.float(LESSON + it))) }
    private val kept = FloatArray(2) { pinch[it].lesson.touch }
    private val still = arrayOf(Still(), Still())
    // What arrived over the last 10 s, for the log: frames, frames with data, then per hand: tips seen, SDK pinch ready, closes, frames frozen.
    private val got = IntArray(10); private var gotClock = 0f; private val least = floatArrayOf(9f, 9f)
    private fun tell(dt: Float) {
        gotClock += dt
        if (gotClock < 10f) return
        fun mm(k: Int) = if (least[k] > 8f) "-" else "%.0f".format(least[k] * 1000)
        Log.i(Kit.TAG, "hands: of ${got[0]} frames ${got[1]} with data; tips L ${got[2]} R ${got[3]}; SDK pinch ready L ${got[4]} R ${got[5]}; closed L ${got[6]} R ${got[7]} times; closest tips L ${mm(0)} R ${mm(1)} mm; frozen L ${got[8]} R ${got[9]} frames")
        for (k in 0..1) pinch[k].lesson.let { l -> if (got[2 + k] > 0) Log.i(Kit.TAG, "hands: ${"LR"[k]} touching reads %.0f mm after ${l.lessons} lessons, at rest %.0f; a pinch from %.0f mm at a thing, %.0f anywhere, open from %.0f".format(l.touch * 1000, l.rest * 1000, l.near * 1000, maxOf(l.closes, TipPinch.CLOSES) * 1000, l.opens * 1000)) }
        got.fill(0); gotClock = 0f; least.fill(9f)
    }

    private fun tryStart() {
        if (started || clock < retryAt) return
        retryAt = clock + 2f
        val r = runCatching {
            if (context.checkSelfPermission(HAND_PERMISSION) != PackageManager.PERMISSION_GRANTED) "waiting for the permission"
            else {
                val h = provider ?: HandTrackingProvider().also { provider = it }
                val s = h.start().toString()
                started = s == "SUCCESS"
                "$s (${h.supportState})"
            }
        }.getOrElse { "unavailable: $it" }
        if (r != said) { said = r; Log.i(Kit.TAG, "hands: $r") }
    }

    fun stop() { runCatching { provider?.stop() }; started = false }

    /**
     * Left and right pinches this frame, in [frame]'s space; null for a hand that is not tracked. [at]: which hands are at a thing that
     * can be pinched, as the game said last frame; [system]: the system's own pinch is down. Both only for [TipLesson].
     */
    fun read(frame: Entity, dt: Float, at: BooleanArray, system: Boolean): List<Pinch?> {
        clock += dt
        tryStart()
        tips[0] = null; tips[1] = null
        whole.fill(null)
        jointPos.fill(null); jointRot.fill(null)
        if (!started) return listOf(null, null)
        got[0]++; tell(dt)
        val data = runCatching { provider?.latestData }.getOrNull() ?: return listOf(null, null)
        got[1]++
        listOf(data.left, data.right).forEachIndexed { k, given ->
            val frozen = given != null && still[k].read(dt, runCatching { given.joint(HandJoint.Index.INDEX_TIP)?.position }.getOrNull(), runCatching { given.joint(HandJoint.Index.WRIST)?.position }.getOrNull())
            if (frozen) got[8 + k]++
            val pose = if (frozen) null else given
            tips[k] = runCatching { pose?.joint(HandJoint.Index.INDEX_TIP)?.position }.getOrNull()
                ?.takeIf { it.x != 0f || it.y != 0f || it.z != 0f }?.let { frame.convertPositionFrom(it, null) }
            if (skeleton && pose != null) for (j in allJoints.indices) {
                val jt = runCatching { pose.joint(allJoints[j]) }.getOrNull() ?: continue
                val p = jt.position
                if (p.x == 0f && p.y == 0f && p.z == 0f) continue
                jointPos[k * JOINTS + j] = frame.convertPositionFrom(p, null)
                jointRot[k * JOINTS + j] = frame.convertRotationFrom(jt.rotation, null)
            }
            wholeJoints.forEachIndexed { j, joint ->
                whole[k * WHOLE + j] = runCatching { pose?.joint(joint)?.position }.getOrNull()
                    ?.takeIf { it.x != 0f || it.y != 0f || it.z != 0f }?.let { frame.convertPositionFrom(it, null) }
            }
        }
        return listOf(data.leftPinch, data.rightPinch).mapIndexed { k, p ->
            val was = pinch[k].closed; val ready = p != null && runCatching { p.isReady }.getOrDefault(false)
            if (ready) got[4 + k]++
            val tip = tips[k]; val thumb = whole[k * WHOLE + 4]
            if (tip != null && thumb != null) got[2 + k]++
            val r = pinch[k].read(dt, tip, thumb, whole[k * WHOLE + 5], still[k].frozen,
                if (ready) p!!.pinchPose.position.takeIf { it.x != 0f || it.y != 0f || it.z != 0f }?.let { frame.convertPositionFrom(it, null) } else null, if (ready) p!!.pinchValue else 0f, at[k], system)
            if (tip != null && thumb != null) least[k] = minOf(least[k], pinch[k].gap)
            if (pinch[k].closed && !was) got[6 + k]++
            pinch[k].lesson.let { l ->
                if (kotlin.math.abs(l.touch - kept[k]) > 0.0015f) {
                    kept[k] = l.touch; com.jamesashley.expedition.kit.Save.put(LESSON + k, l.touch)
                    Log.i(Kit.TAG, "hands: learned that ${"LR"[k]} reads %.0f mm when the tips touch".format(l.touch * 1000))
                }
            }
            r
        }
    }

    companion object {
        const val WHOLE = 6; const val JOINTS = 26
        private const val LESSON = "set.tips."
        /** Pinch value above which an open pinch closes, and below which a closed one opens. */
        const val CLOSES = 0.85f; const val OPENS = 0.5f
        /** Must be at least the game's own grace for a lost hand. */
        const val HOLD = 0.6f
        /** Joints that do not change by a hair for this long are not a hand held still but a hand no longer seen. */
        const val FROZEN = 0.5f
    }
}

/**
 * One hand's pinch from what the tracker gives of it each frame: the rules of [Hands] without the SDK, so that a test on the PC
 * plays them with hands as people have them (app/src/pc, play/FirstRope.kt).
 */
class PinchReader(val lesson: TipLesson = TipLesson()) {
    private val byTips = TipPinch()
    /** Seconds since the tips were last seen, and since the hand was. */
    private var blind = 99f; private var lost = 0f
    /** Seconds the tips have been apart since they were closed. */
    private var opening = 0f
    /** Between the tips, smoothed; how far apart they were lately; how long they have been near. */
    private var even = 9f; private var apart = 0f; private var near = 0f
    /** The same distance, and the fingertip's from the palm, smoothed so much that noise in a hand at rest does not look like opening. */
    private var calm = 9f; private var curl = 9f
    /** The pinch was closed by [TipLesson.near] or [TipLesson.closes]: the nearest the tips came since; else 0. */
    private var soft = 0f
    var closed = false
        private set
    /** Between the tips when they were last seen, metres. */
    val gap get() = byTips.gap

    /**
     * This frame's fingertip, thumb tip and palm (null: not tracked); [frozen]: an old hand told again. [at] and [value]: the SDK's own
     * pinch, null when it is not ready; it stands in once the tips have been missing for [Hands.HOLD]. [thing]: the hand is at something
     * that can be pinched, so tips that came together and stopped short of closing are a pinch too: how near the headset shows them
     * differs, and there nobody means anything else. [system]: the system's own pinch is down.
     */
    fun read(dt: Float, tip: Vector3?, thumb: Vector3?, palm: Vector3?, frozen: Boolean = false, at: Vector3? = null, value: Float = 0f, thing: Boolean = false, system: Boolean = false): Hands.Pinch? {
        if (tip != null && thumb != null) {
            lost = 0f; blind = 0f
            val was = closed; val firm = byTips.read(tip, thumb, palm, was)
            // How far apart they were lately, and how long they have been near.
            even = if (even > 1f) gap else even + (gap - even) * (dt / (dt + EVEN))
            calm = if (calm > 1f) gap else calm + (gap - calm) * (dt / (dt + CALM)); apart = maxOf(calm, apart - dt * 0.01f)
            if (palm != null) (tip - palm).len().let { d -> curl = if (curl > 1f) d else curl + (d - curl) * (dt / (dt + CALM)) }
            near = if (even < lesson.near) near + dt else 0f
            val together = apart >= maxOf(CAME, even + TipLesson.CAME); val fist = palm != null && minOf(curl, (tip - palm).len()) <= TipPinch.FIST + LOOSE
            if (!was) {
                closed = byTips.closed
                if (!closed && together && !fist && (thing && near >= SETTLED || even < lesson.closes)) { closed = true; soft = even } else soft = 0f
                opening = 0f
            } else {
                if (soft > 0f) soft = minOf(soft, even)
                // One frame of noise is not letting go: open for a moment, or wide open.
                val opens = maxOf(lesson.opens, if (soft > 0f) soft + TipLesson.PART else 0f)
                opening = if (gap >= opens) opening + dt else 0f
                closed = opening < OPENING && gap < opens + WIDE
            }
            // A fist in the lap is no pinch: the system's, heard at that moment, is the other hand's.
            if (fist) lesson.forget() else lesson.see(dt, even, apart, thing, closed, system)
            return Hands.Pinch((tip + thumb) * 0.5f, closed, closed && (firm || even < maxOf(lesson.touch, soft) + FIRM), even)
        }
        lesson.forget()
        blind += dt
        if (blind <= Hands.HOLD || frozen || at == null) {
            // Remembered for a while, so that a hand that comes back half closed after a short dropout still reads closed: forgetting at once
            // read as letting go, and tied a rope.
            lost += dt; if (lost > Hands.HOLD) closed = false
            return null
        }
        lost = 0f
        closed = if (closed) value > Hands.OPENS else value > Hands.CLOSES
        return Hands.Pinch(at, closed, closed && value > 0.75f)
    }

    companion object {
        /** A closed pinch opens when the tips have been apart for this long, or this much further apart at once: seconds, metres. */
        const val OPENING = 0.04f; const val WIDE = 0.015f
        /** Almost a pinch, before anything was learned: the tips within [NEAR] for [SETTLED] s after they were [CAME] apart, so not a fist at rest. [EVEN]: smoothing, s. */
        const val NEAR = 0.032f; const val SETTLED = 0.15f; const val CAME = 0.040f; const val EVEN = 0.04f
        /** Smoothing of what tells a hand at rest from one that opened, s; and how much looser than [TipPinch.FIST] a fist may be there, metres. */
        const val CALM = 0.10f; const val LOOSE = 0.004f
        /** Not on its way open: no further apart than this over what a touch reads, metres. */
        const val FIRM = 0.006f
    }
}

/** Tells a hand that is told again and again from one that is seen: a real one is never still to the last digit. */
class Still {
    private var x = Float.NaN; private var y = 0f; private var z = 0f; private var w = 0f; private var clock = 0f
    val frozen get() = clock >= Hands.FROZEN
    /** Takes this frame's forefinger tip and wrist, as the tracker gives them; true when they have not changed for [Hands.FROZEN] s. */
    fun read(dt: Float, tip: Vector3?, wrist: Vector3?): Boolean {
        val v = wrist?.let { it.x + it.y * 3f + it.z * 7f } ?: 0f
        if (tip == null || (tip.x == 0f && tip.y == 0f && tip.z == 0f)) { clock = 0f; x = Float.NaN; return false }
        if (tip.x == x && tip.y == y && tip.z == z && v == w) clock += dt else clock = 0f
        x = tip.x; y = tip.y; z = tip.z; w = v
        return frozen
    }
}

/**
 * A pinch from the distance between thumb tip and forefinger tip: closes under 2.2 cm, opens over 3.5 cm (Eyrie's
 * numbers, tuned on real hands on this headset). A fist also brings the two together, so it does not close with the
 * forefinger's tip within 6 cm of the palm. A pinch already closed that curls on into a fist stays closed until the tips
 * are 3.5 cm apart: whoever clenches a hand round the rope they hold means to keep it.
 */
class TipPinch {
    var closed = false
        private set
    /** Between the tips, metres. */
    var gap = 9f
        private set

    /** Takes this frame's points and whether it [was] closed; true while the pinch is firmly closed, not on its way open. */
    fun read(index: Vector3, thumb: Vector3, palm: Vector3?, was: Boolean = closed): Boolean {
        gap = (index - thumb).len()
        closed = if (was) gap < OPENS else gap < CLOSES && (palm == null || (index - palm).len() > FIST)
        return closed && gap < FIRM
    }

    companion object { const val CLOSES = 0.022f; const val OPENS = 0.035f; const val FIRM = 0.028f; const val FIST = 0.06f }
}
