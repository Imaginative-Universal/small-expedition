package com.jamesashley.expedition.play

import android.util.Log
import com.jamesashley.expedition.figure.Story
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.sim.Anchor
import com.jamesashley.expedition.sim.Fork
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Run
import com.jamesashley.expedition.ui.PanelSize
import com.jamesashley.expedition.ui.Say
import com.pico.spatial.core.math.Vector3

/**
 * What a small story says in words (design/small-stories.md, A "In words"): which line stands under the party, and whether the two ledges of the fork carry their names. No SDK.
 */
internal class StoryWords {
    /** The line that is wanted now, or null; and the names on the two ledges. */
    var line: String? = null; private set
    var names = false; private set
    private var opened = -1f; private var asked = -1f

    /** [lead]: whose story this mountain tells, -1 none; [camp]: the scene in the camp plays now; [open]: the rope can be tied to either ledge and is tied to none; [pulled]: a rope is in the hand; [over]: the climb has ended, or somebody else has something to say. */
    fun step(dt: Float, lead: Int, camp: Boolean, open: Boolean, pulled: Boolean, over: Boolean) {
        if (lead < 0 || over) { line = null; names = false; return }
        if (camp && opened < 0f) opened = 0f else if (opened >= 0f) opened += dt
        names = open
        val title = opened in 0f..OPENS
        // The question goes as soon as somebody answers it, and does not come back.
        if (open && !title && asked < ASKS) asked = if (pulled) ASKS else if (asked < 0f) 0f else asked + dt
        line = if (title) Say.opens(lead) else if (open && asked in 0f..<ASKS) Say.asks(lead) else null
    }

    companion object { /** Seconds the story's name stands, and the question at the fork at most. */ const val OPENS = 7f; const val ASKS = 12f }
}

/** Puts [StoryWords] in the room: the line where the short lines stand, and a name over each of the two ledges, both kept out from behind the mountain. Main thread only. */
internal class Telling(private val ctx: SceneContext, private val clear: Clear, /** Whose names go over the two ledges, before they come up. */ private val ways: (Int, Int) -> Unit, private val say: (String?, P3?, /** The rings it must not cover. */ List<P3>) -> Unit) {
    private val words = StoryWords(); private var said: String? = null; private var named = false

    fun step(dt: Float, run: Run, story: Story?, /** Another line stands. */ other: Boolean) {
        val f = run.fork
        words.step(dt, story?.lead ?: -1, story != null && story.plays && story.part == Story.Part.Camp, f != null && f.taken == 0, run.pull != null, run.result != null || other)
        if (words.line != said) { if (other) said = null else { said = words.line; say(said, f?.from?.at ?: run.anchors.firstOrNull()?.at, run.anchors.map { it.at }) } }
        if (words.names && f != null && story != null) { if (!named) ways(story.lead, story.mate); if (!named) names(f, run.anchors.map { it.at }) } else unname()
    }
    private fun names(f: Fork, rings: List<P3>) { named = true; name(ONE, f.one, rings); name(TWO, f.two, rings); Log.i(Kit.TAG, "story: the two ways have their names") }
    private fun name(id: String, a: Anchor, rings: List<P3>) {
        val k = PanelSize.TAG_SCALE * ctx.mPerDp; val w = PanelSize.WAY_W * k; val h = PanelSize.TAG_H * k
        val eye = P3(ctx.eye.x, ctx.eye.y, ctx.eye.z); val over = a.at + P3(0f, OVER, 0f)
        val p = Boards.sight(eye, emptyList())?.let { CardSpot.name(it(), a.at, w, h, rings) } ?: (over + (eye - over).unit() * BEFORE)
        ctx.show(id, Vector3(p.x, p.y, p.z), PanelSize.TAG_SCALE)
        clear.stands(Clear.Card(id, w, h, PanelSize.TAG_SCALE, p, { named }) { { sight -> CardSpot.name(sight, a.at, w, h, rings) } })
    }
    private fun unname() { if (named) { named = false; ctx.show(ONE, null); ctx.show(TWO, null) } }
    /** The climb is left: nothing of it stays in the room. */
    fun end() { unname(); if (said != null) { said = null; say(null, null, emptyList()) } }

    companion object { const val ONE = "way-one"; const val TWO = "way-two"
        /** Metres: over the ledge, so that who hops there and what was thrown there are seen under it; and before it. */
        private const val OVER = 0.065f; private const val BEFORE = 0.03f }
}
