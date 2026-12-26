package com.jamesashley.expedition.audio

import android.content.pm.ApplicationInfo
import android.os.SystemClock
import android.util.Log
import com.jamesashley.expedition.figure.Cast
import com.jamesashley.expedition.figure.Crew
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.sim.Event
import com.jamesashley.expedition.sim.Run
import com.jamesashley.expedition.view.Guide

/**
 * Every sound of the game, synthesized in code, and its music, played live by a small band and, while they climb, from recordings ([Record]) (design/sound-sheet.md; [Snd] and [FOLK] say how each sound is made,
 * [Theme] what the [Band] plays, [Director] what is heard when). Reads sim/Api.kt and what the figures do ([Show]). Call it from the main thread. The sounds
 * and the band belong to the process, not to this: a Restart finds them ready. How loud the player wants it: [Mix].
 */
class Sounds(private val ctx: SceneContext) {
    private val ear = object : Ear {
        override val x get() = ctx.eye.x
        override val y get() = ctx.eye.y
        override val z get() = ctx.eye.z
        override val yaw get() = ctx.yaw
    }
    /** In a build made for testing every sound is also written to the log: tools/studio/soundtrack.sh makes the sound to a run's film from that. */
    private val wired = ctx.context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
    private val out: Speaker = if (wired) Wire(Box, SystemClock::uptimeMillis) { Log.i(Kit.TAG, it) } else Box
    private val director = Director(out, ear, if (wired) WiredPlayer(music) { Log.i(Kit.TAG, it) } else music) { Log.i(Kit.TAG, it) }

    /** Gets the sounds and starts the music, at the title; off the main thread. */
    fun load() { Guide.heard = director::light; if (music.shelf == null) music.shelf = Vinyl(ctx.context.applicationContext.assets); music.start(); Box.load(ctx.context.cacheDir) }

    private val watch = Watch()

    /**
     * Once a frame in a climb. [cast]: the figures, after they have moved: their pastimes and the summit's scene are heard too.
     * Without it the summit has only its fanfare and the theme.
     *
     * Example: `the.sounds.climb(run, events, dt, view.cast)`
     */
    fun climb(run: Run, events: List<Event>, dt: Float, cast: Cast? = null) { watch.cast = cast; watch.step(dt); director.climb(run, events, dt, watch) }

    /** The result card is shown, now. */
    fun card() = director.card()

    /** The find lands on the photograph, now: a stamp's thump. For `ResultPanel(stamped = the.sounds::stamped)`; [card] has been called before it. */
    fun stamped() = director.stamped()

    /** The mountain begins to go down for the next one: call it with `between.begin`. The next climb ends it by itself. */
    fun sink() = director.sink()

    /** Once a frame, always (`TheGame.always`): the snow that whirls between two mountains; at any other time it does nothing. */
    fun whirl(dt: Float) = director.whirl(dt)

    /** Once a frame at the title and in front of the folded tent: the air and the theme. */
    fun title(dt: Float) = director.title(dt)

    private val round = Round()

    /** 0..1: how nearly the open hand that carries them has been still for long enough; they hold their breath, and the music waits. Once a frame before the figures are drawn: `the.sounds.settling = placer.settling`. */
    var settling: Float by round::settling

    /**
     * What the six at the folded tent say and do. Once a frame after `Crew.step`, for as long as it is called (also while the mountain rises
     * already and the last run in), with the [held] and [down] given to it.
     *
     * Example, at the end of CampView.six: `heard?.invoke(dt, c, held, down)`, with `view.heard = the.sounds::camp`
     */
    fun camp(dt: Float, crew: Crew, held: Boolean, down: Float) { val fresh = crew !== round.crew; round.crew = crew; round.held = held; round.down = down; director.camp(dt, round, fresh) }

    /**
     * The room: contour lines that run, a flag on each piece of furniture, the long rope, and the six on it ([Wayfare] says what each means). Once a frame beside [title] or [climb], for as
     * long as any of it goes on; when it is not called any more it falls silent. [fresh] in the first frame of a scan and of a crossing.
     *
     * Example: `the.sounds.across(dt, tour, fresh = first)`
     */
    internal fun across(dt: Float, way: Wayfare, fresh: Boolean = false) = director.across(dt, way, fresh)

    /** The climb ends or the scene goes: loops stop. The music goes on into whatever comes next, and stops by itself if nothing does. */
    fun quiet() { director.quiet(); watch.cast = null }

    /**
     * One short sound as loud as [Mix] says now, for the volume card: a rope's clink, or two bars of the theme for [music]. Heard
     * while the menu holds everything else; not while the player is away. A new one cuts the last one off. While the music itself
     * plays, it is its own sample. Set [Mix] first.
     *
     * Example: `trip.set(sound, music, left); the.sounds.sample(music = true)`
     */
    fun sample(music: Boolean) {
        if (Kit.away) return
        out.stop(sampled); sampled = 0
        if (music && !Kit.paused) return
        val s: Sound = if (music) Taste else Snd.CLINK
        val volume = s.level * (if (music) Mix.music else Mix.sound)
        if (volume > 0f) sampled = out.play(s, volume, 0f, 1f, 0, false, Taste.priority)
        Log.i(Kit.TAG, "sound: sample ${s.label} at %.3f".format(volume) + if (volume > 0f && sampled == 0) ", not ready" else "")
    }

    /** The app is done with sound: everything stops, also the music's thread. [load] starts it again. */
    fun release() { Guide.heard = null; quiet(); Box.hush(); music.stop() }

    private companion object {
        val music = MusicOut(Box::hold)
        var sampled = 0
    }
}
