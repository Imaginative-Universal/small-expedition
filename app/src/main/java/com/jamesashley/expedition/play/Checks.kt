package com.jamesashley.expedition.play

import android.util.Log
import com.jamesashley.expedition.TheGame
import com.jamesashley.expedition.kit.HANDS_LAPSE
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.Press
import com.jamesashley.expedition.kit.platform.FakePose
import com.jamesashley.expedition.kit.platform.HandPose
import com.jamesashley.expedition.sim.Anchor
import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.sim.Idea
import com.jamesashley.expedition.sim.P3
import com.pico.spatial.core.math.Vector3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * Checks of the room and the hands for the autoplayer (it calls them; steps 40 to 47). Each says pass or STUCK itself, returns
 * whether it came true, and leaves no hand and no held pose behind.
 */

private const val HAND_OVER = 0.06f
private fun v(p: P3) = Vector3(p.x, p.y, p.z)

/** Takes both fake hands out of the view until the kit gives the game to the system's look-and-pinch (Host.HANDS_LAPSE). */
private suspend fun Actor.handsAway(): Boolean {
    for (a in listOf(left, right)) { a.want = 0f; a.grip = 0f; a.shown = false }
    ctx.fakeHold.fill(null)
    val t = clock
    val ok = await(HANDS_LAPSE + 2f) { !ctx.handsLive }
    note("no hand in view for %.1f s, look and pinch plays: $ok".format(clock - t))
    return ok
}

/** Carries the system's pinch on by [by] in [secs], as the runtime tells of a drag: a little each frame. */
private suspend fun Actor.drag(by: P3, secs: Float) {
    val t0 = clock; var done = 0f
    while (done < 1f) {
        frame()
        val t = ((clock - t0) / secs).coerceAtMost(1f); val to = if (t >= 1f) 1f else t * t * (3 - 2 * t)
        ctx.pinch.carry(v(by * (to - done))); done = to
    }
}

/**
 * 40: with no hand in view the tent is looked at, taken by the system's look-and-pinch, carried and let go. The pinch is told
 * to the kit where the runtime's gesture callbacks tell it; those themselves only the headset shows. In the Place chapter.
 */
internal suspend fun Actor.tentBySystemPinch(p: CampPlacer): Boolean {
    val what = "no hand in view: the tent taken, carried and put down by the system's look-and-pinch"
    look = { p.tent }
    if (!handsAway()) { stuck(40, "$what: hands are still live"); return false }
    looked()
    val lit = await(1f) { p.hot }; val key = ctx.targets.nearest(v(p.tent)); val start = p.tent
    if (key != CampPlacer.KEY) { stuck(40, "$what: the target at the tent is $key"); return false }
    ctx.pinch.press(key, "fake")
    if (!await(0.5f) { p.held }) { ctx.pinch.lift(); stuck(40, "$what: not taken"); return false }
    val to = p.campOf(p.suggest()) + P3(0f, HAND_OVER, 0f)
    look = { to }; drag(to - start, 1.2f); pause(0.5f)
    val off = p.tent.to(to)
    ctx.pinch.lift()
    val ok = await(1f) { p.placed != null }
    val said = "$what; lit before=$lit, %.2f m carried, %.3f m off, ${p.placed?.let { CampPlacer.say(it) }}".format(start.to(to), off)
    if (ok && lit && off < 0.01f) pass(40, said) else stuck(40, said)
    return ok
}

/** 41: the same for a rope from [from] to [to], two anchors with rope enough between them. In a climb, best with no gust and nobody dangling. */
internal suspend fun Actor.ropeBySystemPinch(from: Anchor, to: Anchor): Boolean {
    val what = "no hand in view: a rope from ${from.key} to ${to.key} by the system's look-and-pinch"
    look = { from.at }
    if (!handsAway()) { stuck(41, "$what: hands are still live"); return false }
    looked()
    val lit = await(1.5f) { run.hover?.id == from.id }
    val key = Grabber.Mark(Grabber.ANCHOR, from.id); val near = ctx.targets.nearest(v(from.at))
    if (near != key) { stuck(41, "$what: the target at the anchor is $near"); return false }
    ctx.pinch.press(key, "fake")
    if (!await(0.5f) { run.pull?.from?.id == from.id }) { ctx.pinch.lift(); stuck(41, "$what: no rope in the pinch"); return false }
    look = { to.at }; drag(to.at - from.at, 1.4f)
    val met = await(1f) { run.pull?.target?.id == to.id }
    pause(tun.releaseBack + 0.2f)
    ctx.pinch.lift()
    val ok = await(1f) { joined(from, to) != null }
    val said = "$what; lit before=$lit, met the anchor=$met"
    if (ok && lit) pass(41, said) else stuck(41, said)
    return ok
}

/**
 * 42 and 43: with the tent in the hand, the offer shows a real top, then a real wall, 2.5 s each for a picture; then the tent
 * is let go where the game suggests. Which there is depends on where the player is (tools/studio/extra.sh survey goes to places that
 * have them): one that is not in reach is said and is no failure. In the Place chapter; true when the camp was put down.
 */
internal suspend fun Actor.offersOnTopAndWall(p: CampPlacer): Boolean {
    await(20f) { game.surfaces.source.startsWith("scan mesh") }; pause(1f)
    if (!takeTent(p)) { stuck(42, "the offers: the tent was not taken"); return false }
    val eye = eye(); val best = HashMap<Base, Pair<P3, Camps.Pick>>(); val asks = Camps.Asks(game.trip.level)
    for (a in -90..90 step 15) {
        val g = game.surfaces.ground ?: break
        val t = ctx.yaw + a * PI.toFloat() / 180f
        for (d in floatArrayOf(0.45f, 0.6f, 0.75f)) for (y in floatArrayOf(-0.25f, -0.4f, -0.55f, -0.7f)) {
            val at = P3(eye.x - sin(t) * d, eye.y + y, eye.z - cos(t) * d)
            if (!inReach(at)) continue
            val o = Camps.near(g, eye, at, true, null, asks) ?: continue
            if (o.cost < (best[o.stand.on]?.second?.cost ?: 99f)) best[o.stand.on] = at to o
        }
        frame()
    }
    val where = "eye %.2f over the floor, the room from ${game.surfaces.source}".format(eye.y - ctx.floor)
    for ((n, on) in listOf(42 to Base.Top, 43 to Base.Wall)) {
        val (at, o) = best[on] ?: run { note("$n not tried: no $on within an arm's reach here, $where"); null } ?: continue
        look = { o.stand.foot }; right.send(1.4f) { at }; arrive(right); looked()
        val ok = await(2f) { p.offer?.on == on }
        val said = "the offer shows a $on: ${p.offer?.let { CampPlacer.say(it) }}, $where"
        if (ok) { pass(n, said); Log.i(Kit.TAG, "check: offer $on") } else stuck(n, said)
        pause(2.5f)
    }
    return letTentGo(p, p.campOf(p.suggest()) + P3(0f, HAND_OVER, 0f)).also { if (it) pass(1, "the camp put down by hand after the offers ${Place.said(p.placed!!)}") else stuck(1, "the camp put down after the offers") }
}

/**
 * 44: from a climb the mountain is picked up again (as the result card's "Move the mountain" does), carried some 35 degrees to the side
 * and put down; a new climb begins there. [placer]: the placer of the Place chapter now running, or the last one.
 */
internal suspend fun Actor.moveCamp(placer: () -> CampPlacer?): Boolean {
    val what = "the camp picked up and put down elsewhere"
    val old = placer(); val was = now; val from = game.trip.stand
    game.go(TheGame.PLACE)
    if (from == null || !await(8f) { placer().let { it != null && it !== old } }) { stuck(44, "$what: no tent came"); return false }
    val p = placer()!!; pause(1f)
    if (!takeTent(p)) { stuck(44, "$what: the tent was not taken"); return false }
    val e = eye(); val f = p.campOf(from)
    // To the side the arm reaches further on: right, unless it already stands there.
    val turn = if ((f.x - e.x) * cos(ctx.yaw) - (f.z - e.z) * sin(ctx.yaw) > 0.15f) 0.6f else -0.6f
    val x = f.x - e.x; val z = f.z - e.z; val c = cos(turn); val s = sin(turn)
    if (!letTentGo(p, P3(e.x + x * c + z * s, f.y + HAND_OVER, e.z - x * s + z * c))) { stuck(44, "$what: not put down"); return false }
    val to = p.placed!!; val far = p.campOf(to).to(f)
    val ok = await(20f) { now !== was } && far > 0.15f
    val said = "$what, %.2f m away: ${Place.said(to)}".format(far)
    if (ok) pass(44, said) else stuck(44, said)
    return ok
}

private suspend fun Actor.takeTent(p: CampPlacer): Boolean {
    look = { p.tent }
    for (go in 0..2) {
        right.want = 0f; right.send { p.tent }; arrive(right); looked(); pause(0.3f)
        shut(right); if (await(0.6f) { p.held }) return true
        loosen(right)
    }
    return false
}
private suspend fun Actor.letTentGo(p: CampPlacer, to: P3): Boolean {
    // As far as the arm goes: a tent let go over a surface falls to it.
    val s = shoulder(1); val d = to - s; val l = d.len(); val at = if (l <= ARM) to else s + d * (ARM / l)
    look = { to }; right.send(1.6f) { at }; arrive(right); looked(); pause(0.8f)
    loosen(right)
    return await(1f) { p.placed != null }.also { right.park() }
}
private const val ARM = 0.60f

/**
 * 45: the left hand held out flat, palm up, is a palm to walk on; turned over, relaxed or gone it is none. 46, only where the expedition
 * has the palm (3): the simulation sees it too. In a climb.
 */
internal suspend fun Actor.palmOnAndOff(): Boolean {
    val what = "the open palm"; val hand = PalmRead(); val up = PI.toFloat()
    // Beside the ledge nearest to the left arm, but not at it: nobody shall step on.
    val l = run.anchors.minBy { it.at.to(shoulder(0)) }.at; val e = eye(); val off = P3(e.x - l.x, 0f, e.z - l.z).unit()
    val palm = l + off * 0.18f
    val pose = FakePose()
    suspend fun hold(curl: Float, roll: Float, secs: Float): Boolean {
        pose.set(curl, 0f); pose.roll = roll; pose.wrist = Vector3(palm.x, palm.y, palm.z + 0.05f); ctx.fakeHold[0] = pose
        val end = clock + secs; var t = clock
        while (clock < end) { frame(); hand.update(ctx.poses[0], clock - t); t = clock }
        return hand.on
    }
    left.shown = false; look = { palm }
    try {
        val palms = run.level?.ideas?.contains(Idea.Palm) == true
        val open = hold(0.03f, up, 1.2f); val flat = hand.flat; val seen = run.palm
        val over = hold(0.03f, 0f, 1f); val gone = run.palm
        val slack = hold(0.32f, up, 1f)
        val again = hold(0.03f, up, 1f)
        ctx.fakeHold[0] = null
        val none = hand.also { h -> val end = clock + 0.6f; var t = clock; while (clock < end) { frame(); h.update(ctx.poses[0], clock - t); t = clock } }.on
        val ok = open && !over && !slack && again && !none
        val said = "$what: up=$open (flat %.2f), turned over=$over, relaxed=$slack, up again=$again, hand gone=$none".format(flat)
        if (ok) pass(45, said) else stuck(45, said)
        if (!palms) { note("46 not tried: expedition ${game.trip.id} has no palm"); return ok }
        val sim = "the simulation's palm: up ${seen?.let { "hand ${it.hand}, steady %.2f".format(it.steady) }}, turned over ${gone?.let { "hand ${it.hand}" }}"
        val both = seen?.hand == 0 && !seen.wooden && gone?.hand != 0
        if (both) pass(46, sim) else stuck(46, sim)
        return ok && both
    } finally { ctx.fakeHold[0] = null }
}

/** 47: the menu's Settings card opens, Done goes back to the menu, Resume to the same game. [done]: the name of the card's button. In a climb. */
internal suspend fun Actor.settingsAndBack(done: String): Boolean {
    val what = "Settings from the menu and back"; val way = ArrayList<String>(); val day = run.daylight
    val pump = pump()
    try {
        for ((button, shows) in listOf("menu" to "menu", "menu/Settings" to "settings", done to "menu", "menu/Resume" to "")) {
            pause(1.2f)
            val there = Press.button(button); val came = there && await(3f) { Kit.menu == shows }
            way += "$button ${if (came) "ok" else if (there) "NOT" else "MISSING"}"
            if (button == "menu/Settings" && came) { Log.i(Kit.TAG, "check: settings open"); pause(3f) }
            if (!came) break
        }
    } finally { pump.cancel() }
    val ok = way.size == 4 && way.all { it.endsWith("ok") } && run.daylight == day
    val said = "$what: ${way.joinToString()}, daylight unchanged=${run.daylight == day}"
    if (ok) pass(47, said) else stuck(47, said)
    return ok
}
