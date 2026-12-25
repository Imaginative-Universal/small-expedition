package com.jamesashley.expedition.play

import android.util.Log
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Run
import com.pico.spatial.core.math.Vector3
import java.util.concurrent.Executors
import kotlin.math.exp

/**
 * No card stands behind the mountain (design/full-game-brief.md: the cards). A place that was clear when a card came up is not clear any more once the player leans or
 * walks round: so every card that stands beside a mountain is looked at again from where the eye is now, a few times a second, on a worker. If anything drawn of the
 * mountain is before it, it glides to a place that is clear from here. A card that can be seen whole never moves. Main thread, but for the looking.
 */
internal class Clear(private val ctx: SceneContext) {
    /**
     * A card in the room: its size in metres and its [scale], both times [size] where it goes to; whether it is still [up]; [anew], called on the main thread, gives what finds another place on the worker; [moved] is told where it goes.
     */
    class Card(val id: String, val w: Float, val h: Float, val scale: Float, var at: P3, val up: () -> Boolean, val moved: (P3) -> Unit = {}, val size: (P3, P3) -> Float = { _, _ -> 1f }, val anew: () -> (Sight) -> P3?) { var to: P3? = null; var rest = 0f; var k = 1f; var from = 1f; var far = 1f }

    private val cards = LinkedHashMap<String, Card>()
    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "clear").apply { isDaemon = true; priority = Thread.MIN_PRIORITY } }
    private data class Ask(val card: Card, val at: P3, val k: Float, val anew: (Sight) -> P3?)
    @Volatile private var busy = false
    /** What the worker found: the card, and its new place, or null where there is none. */
    @Volatile private var found: List<Pair<Card, P3?>>? = null
    private var clock = 0f

    /** [card] has just come up: it is looked at in the next frame. */
    fun stands(card: Card) { cards[card.id] = card; clock = EVERY }

    fun step(dt: Float, run: Run) {
        cards.values.removeAll { !it.up() }
        found?.let { l -> found = null; for ((c, p) in l) if (cards[c.id] === c) {
            if (p == null) { Log.i(Kit.TAG, "clear: ${c.id} is behind the mountain and has no better place"); c.rest = REST } else { Log.i(Kit.TAG, "clear: ${c.id} was behind the mountain, moves %.2f m".format(c.at.to(p))); c.to = p; c.rest = REST; c.from = c.k; c.far = c.at.to(p); c.k = c.size(P3(ctx.eye.x, ctx.eye.y, ctx.eye.z), p); c.moved(p) }
        } }
        for (c in cards.values) { c.rest -= dt; val to = c.to ?: continue
            c.at = c.at + (to - c.at) * (1f - exp(-dt / GLIDE)); if (c.at.to(to) < 0.002f) { c.at = to; c.to = null }
            val left = if (c.far < 0.002f) 0f else (c.at.to(to) / c.far).coerceIn(0f, 1f)
            ctx.show(c.id, Vector3(c.at.x, c.at.y, c.at.z), c.scale * (c.k + (c.from - c.k) * left)) }
        clock += dt; if (busy || clock < EVERY || found != null) return
        val look = cards.values.filter { it.to == null && it.rest <= 0f }; if (look.isEmpty()) return
        clock = 0f
        // The run is read here, on its own thread: the worker gets copies.
        val eye = P3(ctx.eye.x, ctx.eye.y, ctx.eye.z); val sight = Boards.sight(eye, CardSpot.strung(run, eye)) ?: return
        val asks = look.map { Ask(it, it.at, it.k, it.anew()) }; busy = true
        worker.execute {
            try { val s = sight(); found = asks.filter { (c, at, k, _) -> !CardSpot.clear(s, at, c.w * k, c.h * k) }.map { (c, _, _, anew) -> c to anew(s)?.takeIf { val k = c.size(eye, it); CardSpot.clear(s, it, c.w * k, c.h * k) } }.ifEmpty { null } }
            catch (t: Throwable) { Log.w(Kit.TAG, "clear: not looked at ($t)") } finally { busy = false }
        }
    }
    fun close() { cards.clear(); worker.shutdown() }

    private companion object {
        /** Seconds between two looks; after a move; and the glide's time constant. */
        const val EVERY = 0.25f; const val REST = 0.8f; const val GLIDE = 0.12f
    }
}
