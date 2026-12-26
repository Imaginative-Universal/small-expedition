package com.jamesashley.expedition.play

import android.util.Log
import com.jamesashley.expedition.TheGame
import com.jamesashley.expedition.kit.Chapter
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.view.CampView
import com.pico.spatial.core.ecs.Entity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** The six and their folded tent in front of the player: carried to a real surface, on the open hand or by a pinch, they say where the mountain stands. */
class Place(private val the: TheGame) : Chapter() {
    override val name get() = "place"
    private lateinit var placer: CampPlacer
    private lateinit var view: CampView
    private var went = false
    private var walled = false
    /** The mountain comes next: tent, cloud and outline stay until it is drawn. */
    private var rising = false
    /** The guided look round: once a launch, after each Restart and when it is asked for in the settings; null when it has been made. */
    private var look: LookRound? = null

    override suspend fun build() {
        TheGame.begun = true; the.passage.end()
        Boards.mountain = null
        the.trip.think()
        placer = CampPlacer(ctx, the.surfaces, the.trip.level)
        the.trip.stand?.let { placer.lift(it) }
        the.trip.rock(ctx.scope)
        // Under the game's root, not the chapter's: it outlives the chapter by a second.
        view = CampView(ctx, Entity().also { ctx.root.addChild(it) }).also { it.worn = the.lives::worn; it.build(the.trip.level.sky, the.trip.level); it.heard = the.sounds::camp }
        the.between.end(); the.mountains.ahead(the.trip.id)
        // Flag file `notour`: for films of the hand and of the first rope.
        if (ctx.flag("notour")) the.toured = true
        if (!the.toured && the.trip.stand == null) look = LookRound(ctx, root, the.places, { the.surfaces.data }, { line, start -> the.say(line, start = start, toward = view.raftAt, button = com.jamesashley.expedition.ui.Say.run { if (line == LOOK || line == places(1)) SKIP else START }) }, the.sounds::across,
            { view.raftAt }, { view.raftAt?.let { r -> near()?.let { it.to(r) < Across.LEAD_HAND } } == true }) { dt, to, risen, over, lead -> view.scout(dt, to, risen, over, game.fade, lead.to, lead.point) }.also { it.begin() }
        Log.i(Kit.TAG, "place: the tent waits, expedition ${the.trip.id}, the room from ${the.surfaces.source}")
    }

    override fun autoplay(t: Float, dt: Float) { if (look?.done != false) the.auto.place(placer, dt) }

    /** Seconds in which nobody has held the six. */
    private var waits = 0f
    override fun update(dt: Float) {
        look?.let {
            if (it.done) { it.after(dt); return@let }
            // While they look round there is no tent to be seen, but a hand under the six or a pinch on them takes it already, and that ends the looking.
            placer.rests(view.raftAt); placer.update(dt); it.update(dt, placer.held); the.sayBeside(P3(ctx.eye.x + ctx.look.x, ctx.eye.y, ctx.eye.z + ctx.look.z), dt); the.sounds.title(dt)
            if (it.done) { the.toured = true; placer.rests(null) }
            return
        }
        placer.update(dt); waits = if (placer.held) 0f else waits + dt
        the.sounds.settling = placer.settling
        view.draw(placer.tent, placer.held, placer.hot, placer.offer, dt, game.fade, placed = placer.placed, camp = the.trip.level.camp,
            palm = placer.palm?.at, showPalm = placer.showPalm.takeIf { the.learned.shows(Skill.Place, waits, the.trip.id == 1) }, settling = placer.settling,
            normal = placer.palm?.normal ?: P3.UP, ahead = placer.palm?.ahead, right = placer.palm?.hand != 0, near = near(),
            mark = placer.offer?.let(placer::campOf), nowhere = placer.nowhere)
        the.sounds.title(dt)
        if (!walled && placer.offer?.on == Base.Wall) {
            // A wall wants a rock of its own, up to a second's work: begun as soon as one is aimed at.
            walled = true; val rock = the.trip.rock(ctx.scope); ctx.scope.launch(Dispatchers.Default) { rock.await().mesh(Base.Wall) }
        }
        val s = placer.placed ?: return
        if (!went) {
            went = true; if (the.learned.did(Skill.Place)) Log.i(Kit.TAG, "learned: Place"); the.trip.stand = s; Log.i(Kit.TAG, "place: put down, ${said(s)}")
            // The tent stands and waits until its mountain can rise.
            the.mountains.prepare(the.trip.id, s).invokeOnCompletion {
                if (it == null) ctx.scope.launch { rising = true; game.go(TheGame.CLIMB) }
                else if (it !is kotlinx.coroutines.CancellationException) {
                    // The tent folds again, to be put down once more: never a camp that waits for ever.
                    Log.e(Kit.TAG, "place: no mountain", it)
                    ctx.scope.launch { the.trip.passOver(); the.trip.think(); placer.lift(s); went = false; the.mountains.ahead(the.trip.id) }
                }
            }
        }
    }

    /** The hand nearest the waiting tent: they call it over. */
    private fun near(): P3? { var best: P3? = null; for (p in ctx.poses) if (p.tracked) { val at = P3(p.palm.x, p.palm.y, p.palm.z); if (best == null || at.to(placer.tent) < best.to(placer.tent)) best = at }; return best }

    override fun dispose() { look?.close(); if (::view.isInitialized) { if (rising) the.between.take(view) else view.dispose() }; ctx.fake[0] = null; ctx.fake[1] = null; ctx.fakeLook = null }

    companion object {
        fun said(s: Stand) = "on ${s.on} at %.2f %.2f %.2f, turned %.0f deg".format(s.foot.x, s.foot.y, s.foot.z, Math.toDegrees(s.yaw.toDouble())) + if (s.drop > 0f) ", %.2f m of rock down to the furniture".format(s.drop) else ""
    }
}
