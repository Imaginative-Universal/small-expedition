package com.jamesashley.expedition.play

import android.content.Context
import android.util.Log
import com.jamesashley.expedition.audio.Mix
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.Result
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.ui.FreeClimb
import com.jamesashley.expedition.ui.JournalEntry
import com.jamesashley.expedition.ui.metres
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext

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
    /** The row being climbed, or the one a Free Climb would begin: known early, so that its first mountain can be made ready. */
    private val row get() = if (id == 0) seed else kept.getInt("row", 1)
    /** The mountain that has been seen to rise: a Restart does it quickly. */
    var seen = ""
    /** The most Free Climb mountains climbed in a row. */
    var best = kept.getInt("best", 0)
        private set

    /** The highest Free Climb summit reached, in the small world's metres; and how many of its mountains were ever won. */
    var bestMetres = kept.getInt("bestMetres", 0)
        private set
    private var won = kept.getInt("won", 0)
    /** What the card says of the Free Climb mountain just won; null on an expedition. */
    var free: FreeClimb? = null
        private set

    /** The menu's Restart makes everything anew, but climbs the same expedition. */
    init { left?.let { (i, r, n) -> id = i; seed = r; stage = n } ?: choose(next()) }
    private fun note() { left = Triple(id, seed, stage) }
    /** This mountain could not be made: in Free Climb the next one is tried. */
    fun passOver() { if (id == 0) { stage++; up = false; note() } }

    val level: Level get() = levelOf(id, stage)
    /** Expedition [e]'s level when it is climbed next: for Free Climb the next mountain of the row, if one is being climbed. */
    fun levelOf(e: Int): Level = levelOf(e, stageOf(e))
    private fun levelOf(e: Int, stage: Int): Level = if (e == 0) free(row, stage) else Levels.of(e)
    /** The last few mountains of Free Climb: each takes tens of milliseconds to think up, so none is thought up twice. */
    private val frees = LinkedHashMap<Long, Level>()
    private fun free(seed: Int, stage: Int): Level {
        val k = seed * 1000L + stage; synchronized(frees) { frees[k]?.let { return it } }
        // Decided once a mountain, so that a Restart climbs the same one; never two in a row: the next is made while the choice of this one is still open.
        val fork = synchronized(frees) { forks.getOrPut(k) { untold() && !(stage > 0 && forked[k - 1] == true) } }
        val l = Levels.free(seed, stage + 1, fork); val has = l.legs.any { it.fork != null }
        synchronized(frees) { if (forked.put(k, has) == null) Log.i(Kit.TAG, "free climb: row $seed mountain ${stage + 1}, a choice of two ways ${if (!fork) "not asked for" else if (has) "found" else "not found"}"); while (frees.size > 3) frees.remove(frees.keys.first()); frees[k] = l }
        return l
    }
    /** Whether a small story waits for a mountain with a choice of two ways (design/small-stories.md, A). */
    var untold: () -> Boolean = { false }
    /** Thinks up expedition [e]'s mountain off the main thread; [levelOf] then has it at once. */
    suspend fun think(e: Int = id) { withContext(Dispatchers.Default) { levelOf(e) } }
    /** One mountain's name: no two that differ share it. */
    fun nameOf(e: Int) = if (e == 0) "0/$row/${stageOf(0)}" else "$e"
    /** Set once a Free Climb's summit is reached: what is made ready is then the mountain after it. */
    private var up = false
    fun stageOf(e: Int) = if (e != 0 || id != 0) 0 else if (up) stage + 1 else stage
    /** Which expedition comes after this one: 0 for Free Climb. */
    val after get() = if (id == 0 || id == LAST) 0 else id + 1
    fun done(expedition: Int) = kept.getBoolean("done$expedition", false)
    val begun get() = (1..LAST).any { done(it) }
    /** The first expedition not yet climbed, or 0 when all are. */
    fun next(): Int = (1..LAST).firstOrNull { !done(it) } ?: 0
    /** A Free Climb chosen anew is a new row of mountains. */
    fun choose(expedition: Int) {
        id = expedition; stage = 0; up = false
        if (id == 0) { seed = kept.getInt("row", 1); kept.edit().putInt("row", seed + 1).apply(); Log.i(Kit.TAG, "free climb: row $seed") }
        note()
    }
    /** A new row of Free Climb whose first mountain is sure to have a choice of two ways, for a story told once more. Never the same one twice running. */
    fun retell() {
        val n = kept.getInt("retold", 0); kept.edit().putInt("retold", n + 1).apply(); val of = com.jamesashley.expedition.levels.Free.STORY
        id = 0; stage = 0; up = false; seed = of[Math.floorMod(n, of.size)]; Log.i(Kit.TAG, "free climb: row $seed, for a story once more"); note()
    }

    /** A run has ended: true when it was won. */
    fun over(r: Result): Boolean {
        free = null
        if (r.dusk) return false
        if (id > 0) kept.edit().putBoolean("done$id", true).apply()
        else {
            up = true; val l = levelOf(0, stage); val m = metres(l.ledge(l.legs.last().goal).at.y)
            free = FreeClimb(stage + 1, m, bestMetres, won)
            best = maxOf(best, stage + 1); bestMetres = maxOf(bestMetres, m); won++
            kept.edit().putInt("best", best).putInt("bestMetres", bestMetres).putInt("won", won).apply()
        }
        return true
    }

    /** A climb begins: on the mountain of this stage, also when its summit was just reached and the player wants it once more. */
    fun begin() { up = false }

    /** On to the next expedition, or the next mountain of a Free Climb. */
    fun onward() { if (id == 0) { stage++; up = false; note() } else if (id == LAST) choose(0) else choose(id + 1) }

    fun entries(): List<JournalEntry> = Levels.all.map { JournalEntry(it.id, it.name, done(it.id), diary = it.diary, hob = if (done(LAST)) com.jamesashley.expedition.levels.HOB_SAYS[it.id - 1] else "") }
    /** What expedition [e] is called; 0: Free Climb. */
    fun titleOf(e: Int): String = Levels.all.firstOrNull { it.id == e }?.name ?: com.jamesashley.expedition.ui.FREE

    // ---- The rock, heavy to make: begun as soon as it is known which one is next, and kept for a Restart.

    private val rocks = LinkedHashMap<String, Deferred<Massif>>()
    fun rock(scope: CoroutineScope, e: Int = id): Deferred<Massif> {
        val which = nameOf(e)
        // Somebody waits for it now: what was begun quietly by [ahead] goes on at full speed.
        rocks[which]?.let { if (!it.isCancelled) { maker?.priority = Thread.NORM_PRIORITY; return it } }
        val s = stageOf(e)
        // This one and the one before it: the one being climbed stays for a Restart.
        while (rocks.size > 1) rocks.remove(rocks.keys.first())
        return scope.async(Dispatchers.Default) { Massif(levelOf(e, s)) }.also { rocks[which] = it }
    }

    /**
     * The rock of the mountain after this one, begun quietly while this one is climbed: a thread of the lowest rank, whose
     * helpers take its rank over, so that the running climb keeps the processor. [on]: what the camp stands on.
     */
    fun ahead(scope: CoroutineScope, on: com.jamesashley.expedition.sim.Base) {
        val e = after; val s = if (e == 0 && id == 0) stage + 1 else stageOf(e); val which = if (e == 0) "0/$row/$s" else nameOf(e)
        if (rocks[which]?.isCancelled == false) return
        while (rocks.size > 1) rocks.remove(rocks.keys.first())
        rocks[which] = scope.async(quiet) {
            maker = Thread.currentThread().also { it.priority = Thread.MIN_PRIORITY }
            val t0 = System.nanoTime()
            Massif(levelOf(e, s)).also { it.mesh(on); Log.i(Kit.TAG, "rock: $which made ahead in %.0f ms".format((System.nanoTime() - t0) / 1e6)) }
        }
    }
    @Volatile private var maker: Thread? = null
    private val quiet = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "rock ahead").apply { isDaemon = true; priority = Thread.MIN_PRIORITY } }.asCoroutineDispatcher()

    // ---- The settings, in steps 0..5.

    var sound = kept.getInt("set.sound", 5); private set
    var music = kept.getInt("set.music", 4); private set
    var leftHanded = kept.getBoolean("set.left", false); private set
    fun set(sound: Int, music: Int, left: Boolean) {
        this.sound = sound; this.music = music; leftHanded = left
        kept.edit().putInt("set.sound", sound).putInt("set.music", music).putBoolean("set.left", left).apply()
        mix()
    }
    /** Puts the settings to work. */
    fun mix() { Mix.sound = sound / 5f; Mix.music = music / 5f; Kit.leftHanded = leftHanded }

    companion object {
        const val LAST = 8
        /** What is being climbed: expedition, row, mountain in the row. Lasts as long as the process. */
        var left: Triple<Int, Int, Int>? = null
        /** Free Climb's mountains by row and number: whether one with a choice was asked for, and whether it has one. As long as the process, like [left]. */
        private val forks = HashMap<Long, Boolean>(); private val forked = HashMap<Long, Boolean>()
    }
}
