package com.jamesashley.expedition.sim

import kotlin.math.max
import kotlin.math.min

/** Gusts (rule 11) and daylight (rule 14). [blowOver] is called as a blow ends: the pinches that held are then spent. */
internal class Weather(private val w: World, private val party: Party, private val blowOver: () -> Unit) {
    private val tu = w.tu
    var stage = GustStage.None; private set
    private var clock = 0f; private var side = 1; private var count = 0
    /** Seconds since flag 2 was planted, and since the last gust started. */
    private var calm = 0f; private var since = 0f
    /** The first gust: the rope it teaches on, and the one who slips if nobody holds it. */
    var lesson: Cord? = null; private set
    var victim: Walker? = null
    val first get() = count == 1 && stage != GustStage.None
    /** Seconds since flag 2 appeared; daylight runs from there. */
    var day = -1f
    private var warned = false
    /** Seconds of day; and whether the wind blows in this part of the run. */
    var dayLong = tu.daylight
    var blows: () -> Boolean = { w.flags[2]?.planted == true }
    val daylight get() = if (day < 0f) 1f else (1 - day / dayLong).coerceIn(0f, 1f)
    private var shown = CALM
    /** Seconds a gust is certain before it warns: the full game's sound begins there. 0: it warns at once. */
    var ahead = 0f
    private var coming = -1f; private var chosen: Cord? = null
    val soon get() = if (coming >= 0f) coming else 99f
    /** Whether each gust comes from the other side than the one before; else all come from one side. */
    var turns = true
    private val next get() = if (turns) -side else -1
    val soonSide get() = if (coming >= 0f) next else 0
    /** The first gust is certain, warns or blows. */
    val teaches get() = first || count == 0 && (coming >= 0f || prompt && ready())
    /** A rope is up that the first gust can teach on. */
    private fun ready(): Boolean { for (r in w.cords) if (r.climbable && !r.zip && !r.leaving && r.exposure >= tu.firstE && r.length > tu.speed * tu.trekPace * (tu.gustWarn + ahead) + tu.spacing) return true; return false }
    /** The first gust does not wait for `gustFirst`: it is certain as soon as the first climber is on a rope that can teach. */
    var prompt = false
    /** Holds its breath: what blows ends, what was coming does not come. */
    fun hush() { end(); coming = -1f; chosen = null; since = 0f }
    private fun decide(r: Cord?) { if (ahead <= 0f) begin(r) else { coming = ahead; chosen = r } }
    private fun begin(r: Cord?) { if (r != null && r.exposure < tu.firstE) r.lent = tu.firstE; start(r) }

    /** Just back from a pause: it blows, but does nothing yet. */
    var holds = false
    /** A blow is on and this rope takes it. */
    fun shakes(r: Cord) = stage == GustStage.Blow && !holds && r.exposure >= tu.swayMin && !r.steady
    /** Sideways push on [r] now, signed metres toward the player's right. */
    fun push(r: Cord) = if (shakes(r)) -side * tu.swayMax * r.exposure * flutter(clock + r.id) else 0f

    fun gust(): Gust {
        if (stage == GustStage.None) return CALM
        if (shown.stage != stage || shown.clock != clock) shown = Gust(stage, clock, side, if (stage == GustStage.Warn) WARN * clock / tu.gustWarn
            else min(1f, min(WARN + clock * RISE, max(0f, tu.gustBlow - clock) * RISE)))
        return shown
    }

    /** [rest]: only the day goes on. */
    fun step(dt: Float, rest: Boolean = false) {
        if (day >= 0f) {
            day += dt
            if (!warned && day >= dayLong - tu.duskWarn) { warned = true; w.events.add(Event.DuskWarn(w.coilOn.at)) }
        }
        if (rest || !blows()) return
        calm += dt; since += dt
        when (stage) {
            GustStage.None -> if (coming >= 0f) { coming -= dt; if (coming <= 0f) { val r = chosen; coming = -1f; chosen = null; if (r == null || r in w.ropes) begin(r) } }
                else if (count == 0) { if (prompt || calm >= tu.gustFirst - ahead) teach() } else if (since >= tu.gustGap - ahead && party.anyOut) decide(null)
            GustStage.Warn -> { clock += dt; if (clock >= tu.gustWarn) blow() }
            GustStage.Blow -> { clock += dt; if (clock >= tu.gustBlow) end() }
        }
    }

    /** The first gust waits for a rope that can teach: long enough, and with somebody who will still be on it in the blow. */
    private fun teach() {
        val force = calm >= tu.gustForce; var best: Cord? = null
        for (c in party.all) {
            val r = c.on ?: continue; if (!c.occupies || c.state == ClimberState.Zip || (r.exposure < tu.firstE && !force)) continue
            if (r.length - c.gone > tu.speed * party.pace * (tu.gustWarn + ahead) && (best == null || r.length > best.length)) best = r
        }
        best?.let { decide(it) }
    }
    private fun start(r: Cord?) {
        side = next; count++; since = 0f; lesson = r; stage = GustStage.Warn; clock = 0f; w.events.add(Event.GustWarn(from(), side))
    }
    private fun blow() {
        stage = GustStage.Blow; clock = 0f; w.events.add(Event.GustBlow(from(), side))
        val r = lesson ?: return; var far = -1f
        for (c in party.all) if (c.on === r && c.state == ClimberState.Walk) { val l = party.left(c); if (l > far) { far = l; victim = c } }
    }
    /** Also at the end of the run, whatever the stage. */
    fun end() {
        coming = -1f; chosen = null
        if (stage == GustStage.None) return
        val blew = stage == GustStage.Blow; w.events.add(Event.GustEnd(from())); stage = GustStage.None; clock = 0f; victim = null
        lesson?.lent = 0f; lesson = null; if (blew) blowOver()
    }
    /** Where it is heard from: beside the rope in the wind, on the side it comes from. */
    private fun from(): P3 {
        val r = lesson ?: party.all.firstOrNull { it.occupies }?.on
        return (r?.at(0.5f) ?: w.coilOn.at) + w.right * (side * AWAY)
    }
    private companion object { val CALM = Gust(GustStage.None, 0f, 0, 0f); const val WARN = 0.3f; const val RISE = 2.5f; const val AWAY = 0.8f }
}
