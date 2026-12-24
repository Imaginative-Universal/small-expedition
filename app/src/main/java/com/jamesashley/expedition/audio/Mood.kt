package com.jamesashley.expedition.audio

import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.Run
import com.jamesashley.expedition.sim.Sky

/** What the music follows. */
internal enum class Scene { Title, Camp, Climb, Night, Storm, Home, Summit, Hushed, Seven, Dusk }

/** How loud each [Part] should be for where the game is (design/sound-sheet.md, "Music"). Plain Kotlin; allocates nothing a frame. */
internal class Mood {
    /** By [Part]'s order, each 0..1. */
    val gains = FloatArray(Part.values().size)
    var scene = Scene.Title; private set

    fun title() { scene = Scene.Title; clear(); put(Part.TUNE, 1f); put(Part.WALTZ, 0.85f); put(Part.REEDS, 0.45f) }

    /** Any moment of a climb. [passes]: how often the theme has gone round since the summit; [found]: the summit's scene that was, 0 none. */
    fun climb(run: Run, passes: Int, found: Int = 0) {
        val up = climbing(run)
        val result = run.result
        val sky = sky(run)
        show(when {
            result != null -> if (result.dusk) Scene.Dusk else if (found == 8) Scene.Seven else if (found == 4 || found == 6) Scene.Hushed else Scene.Summit
            sky == Sky.Storm -> Scene.Storm
            sky == Sky.Night -> Scene.Night
            run.level?.legs?.getOrNull(run.leg)?.flag == false -> Scene.Home
            up == 0 -> Scene.Camp
            else -> Scene.Climb
        }, up, passes, run.climbers.size > SIX)
    }

    /** [s] with [up] of them on the mountain; [hob]: he has been found. */
    fun show(s: Scene, up: Int, passes: Int = 0, hob: Boolean = false) {
        scene = s; clear()
        when (s) {
            Scene.Title -> title()
            Scene.Camp -> put(Part.ZITHER, 0.9f)
            Scene.Climb -> together(up, 1f)
            Scene.Home -> { // the way down in the morning: the title's tune, with the whole party in it
                put(Part.TUNE, 0.65f); put(Part.ZITHER, 0.55f); put(Part.WALTZ, 0.8f); put(Part.REEDS, 0.6f); if (hob) put(Part.ANSWER, 0.5f)
            }
            Scene.Night -> {
                put(Part.GLASS, 0.85f); put(Part.THREAD, 0.9f); put(Part.ZITHER, 0.12f)
                put(Part.ANSWER, 0.25f * share(up, 5))
            }
            Scene.Storm -> {
                // Hob is found: seven of them, and the tune comes back over the pulse.
                put(Part.PULSE, if (hob) 0.7f else 1f); put(Part.DRONE, if (hob) 0.2f else 1f); put(Part.SHARDS, if (hob) 0f else 1f)
                if (hob) { put(Part.ZITHER, 0.8f); put(Part.WALTZ, 0.6f); put(Part.REEDS, 0.5f) }
            }
            Scene.Summit -> if (passes < 1) {
                put(Part.HORN, 1f); put(Part.TUNE, 0.75f); put(Part.ZITHER, 0.8f); put(Part.WALTZ, 1f); put(Part.REEDS, 1f); put(Part.ANSWER, 0.9f)
            } else { put(Part.ZITHER, 0.9f); put(Part.REEDS, 0.5f) }
            // His rope, cut; half his ski: nobody blows a horn after that.
            Scene.Hushed -> { put(Part.ZITHER, 0.7f); put(Part.REEDS, 0.45f) }
            // Hob is found, seven for tea: everything there is, and all of them sing.
            Scene.Seven -> if (passes < 1) {
                put(Part.CHOIR, 1f); put(Part.HORN, 0.45f); put(Part.TUNE, 0.6f); put(Part.ZITHER, 0.7f); put(Part.WALTZ, 1f); put(Part.REEDS, 0.9f); put(Part.ANSWER, 0.8f)
            } else { put(Part.TUNE, 0.5f); put(Part.ZITHER, 0.6f); put(Part.WALTZ, 0.7f); put(Part.REEDS, 0.5f) }
            Scene.Dusk -> put(Part.ZITHER, 0.6f)
        }
    }

    /** One voice more with each few who are on the mountain. */
    private fun together(up: Int, k: Float) {
        put(Part.ZITHER, 0.8f * k)
        put(Part.WALTZ, (0.55f + 0.45f * share(up, 4)) * k)
        if (up >= 3) put(Part.REEDS, (0.55f + 0.45f * share(up, 6)) * k)
        if (up >= 5) put(Part.ANSWER, 0.9f * k)
    }

    private fun share(up: Int, full: Int) = (up.toFloat() / full).coerceAtMost(1f)
    private fun clear() = gains.fill(0f)
    private fun put(p: Part, g: Float) { gains[p.ordinal] = g }

    companion object {
        const val SIX = 6
        /** Metres above the camp that count as on the mountain. */
        const val OFF_CAMP = 0.03f

        /** The light now: the last that a stretch so far has brought, else the level's own. */
        fun sky(run: Run): Sky? {
            val l = run.level ?: return null; val legs = l.legs
            for (i in minOf(run.leg, legs.size - 1) downTo 0) legs[i].sky?.let { return it }
            return l.sky
        }

        /** How many are on the mountain: on a rope or a palm, or standing higher than the camp. */
        fun climbing(run: Run): Int {
            val camp = run.anchors.firstOrNull()?.at?.y ?: return 0
            var n = 0; val all = run.climbers
            for (i in all.indices) { val c = all[i]; if (c.state != ClimberState.Tent && c.state != ClimberState.Fall && (c.rope >= 0 || c.at.y > camp + OFF_CAMP)) n++ }
            return n
        }

        /** 0 at the camp .. 1 [FULL] metres above it: the highest of them. The wind goes by it. */
        fun height(run: Run): Float {
            val camp = run.anchors.firstOrNull()?.at?.y ?: return 0f
            var top = 0f; val all = run.climbers
            for (i in all.indices) if (all[i].state != ClimberState.Tent) top = maxOf(top, all[i].at.y - camp)
            return (top / FULL).coerceIn(0f, 1f)
        }
        const val FULL = 0.55f
    }
}

/** How loud the player wants it, 0..1 each, at any moment and from any thread. They last as long as the app; saving them is the settings page's. */
object Mix {
    /** Everything but the music. */
    @Volatile var sound = 1f
        set(v) { field = v.coerceIn(0f, 1f) }
    @Volatile var music = 1f
        set(v) { field = v.coerceIn(0f, 1f) }
}
