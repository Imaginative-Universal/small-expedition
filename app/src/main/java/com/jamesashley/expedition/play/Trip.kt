package com.jamesashley.expedition.play

import android.content.Context
import com.jamesashley.expedition.audio.Mix
import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.Result
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.ui.JournalEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async

/**
 * The journey (design/full-game-brief.md): which expedition is climbed, where the mountain stands, what has been done. What
 * is done lasts between launches; where the mountain stands does not, since the room's frame is new each time.
 */
class Trip(context: Context) {
    private val kept = context.getSharedPreferences("trip", Context.MODE_PRIVATE)
    /** 1..[LAST], or 0 for Free Climb. */
    var id = 1
        private set
    /** Where the player put the mountain; null until then. */
    var stand: Stand? = null
    /** Free Climb: how many mountains in, and which row of them. */
    var stage = 0
        private set
    var seed = 1
        private set
    /** The mountain that has been seen to rise: a Restart does it quickly. */
    var seen = ""
    /** The most Free Climb mountains climbed in a row. */
    var best = kept.getInt("best", 0)
        private set

    init { choose(next()) }

    val level: Level get() = if (id == 0) Levels.free(seed, stage) else Levels.of(id)
    /** Expedition [e]'s level when it is climbed next: for Free Climb the next mountain of the row, if one is being climbed. */
    fun levelOf(e: Int): Level = if (e == 0) Levels.free(seed, stageOf(0)) else Levels.of(e)
    /** Set once a Free Climb's summit is reached: what is made ready is then the mountain after it. */
    private var up = false
    fun stageOf(e: Int) = if (e != 0 || id != 0) 0 else if (up) stage + 1 else stage
    /** Which expedition comes after this one: 0 for Free Climb. */
    val after get() = if (id == 0 || id == LAST) 0 else id + 1
    fun done(expedition: Int) = kept.getBoolean("done$expedition", false)
    val begun get() = (1..LAST).any { done(it) }
    /** The first expedition not yet climbed, or 0 when all are. */
    fun next(): Int = (1..LAST).firstOrNull { !done(it) } ?: 0
    fun choose(expedition: Int, seed: Int = kept.getInt("row", 1)) { id = expedition; stage = 0; up = false; this.seed = seed }

    /** A run has ended: true when it was won. */
    fun over(r: Result): Boolean {
        if (r.dusk) { if (id == 0) kept.edit().putInt("row", seed + 1).apply(); return false }
        if (id > 0) kept.edit().putBoolean("done$id", true).apply()
        else { up = true; if (stage + 1 > best) { best = stage + 1; kept.edit().putInt("best", best).apply() } }
        return true
    }

    /** On to the next expedition, or the next mountain of a Free Climb. */
    fun onward() { if (id == 0) { stage++; up = false } else if (id == LAST) choose(0) else choose(id + 1) }

    fun entries(): List<JournalEntry> = Levels.all.map { JournalEntry(it.id, it.name, done(it.id), diary = it.diary) }

    // ---- The rock, heavy to make: begun as soon as it is known which one is next, and kept for a Restart.

    private val rocks = LinkedHashMap<String, Deferred<Massif>>()
    fun rock(scope: CoroutineScope, e: Int = id): Deferred<Massif> {
        val which = "$e/$seed/${stageOf(e)}"
        rocks[which]?.let { if (!it.isCancelled) return it }
        val plan = levelOf(e)
        // This one and the one before it: the one being climbed stays for a Restart.
        while (rocks.size > 1) rocks.remove(rocks.keys.first())
        return scope.async(Dispatchers.Default) { Massif(plan) }.also { rocks[which] = it }
    }

    // ---- The settings, in steps 0..5.

    var sound = kept.getInt("set.sound", 5); private set
    var music = kept.getInt("set.music", 4); private set
    var leftHanded = kept.getBoolean("set.left", false); private set
    fun set(sound: Int, music: Int, left: Boolean) {
        this.sound = sound; this.music = music; leftHanded = left
        kept.edit().putInt("set.sound", sound).putInt("set.music", music).putBoolean("set.left", left).apply()
        mix()
    }
    fun mix() { Mix.sound = sound / 5f; Mix.music = music / 5f }

    companion object { const val LAST = 8 }
}
