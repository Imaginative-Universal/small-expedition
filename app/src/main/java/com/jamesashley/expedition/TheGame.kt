package com.jamesashley.expedition

import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.jamesashley.expedition.audio.Sounds
import com.jamesashley.expedition.kit.Chapter
import com.jamesashley.expedition.kit.Game
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.Panel
import com.jamesashley.expedition.play.Autoplay
import com.jamesashley.expedition.play.Boards
import com.jamesashley.expedition.play.Climb
import com.jamesashley.expedition.play.Passage
import com.jamesashley.expedition.play.Place
import com.jamesashley.expedition.play.RoomSurfaces
import com.jamesashley.expedition.play.Camps
import com.jamesashley.expedition.play.Trip
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Result
import com.jamesashley.expedition.sim.Run
import com.jamesashley.expedition.sim.Sky
import com.jamesashley.expedition.ui.Gallery
import com.jamesashley.expedition.ui.GalleryPanel
import com.jamesashley.expedition.ui.Hint
import com.jamesashley.expedition.ui.HintCard
import com.jamesashley.expedition.ui.JournalEntry
import com.jamesashley.expedition.ui.JournalPanel
import com.jamesashley.expedition.ui.Lost
import com.jamesashley.expedition.ui.PanelSize
import com.jamesashley.expedition.ui.ResultCard
import com.jamesashley.expedition.ui.ResultPanel
import com.jamesashley.expedition.ui.SayCard
import com.jamesashley.expedition.ui.Spoken
import com.jamesashley.expedition.ui.SettingsPanel
import com.jamesashley.expedition.ui.TitlePanel
import com.jamesashley.expedition.ui.posterPalette
import com.jamesashley.expedition.view.Looks
import com.jamesashley.expedition.view.Between
import com.jamesashley.expedition.view.Snapshot
import com.jamesashley.expedition.view.TitleView

/** Small Expedition: the title, then the climb. Shared by both: the room, the sounds, the autoplayer. */
class TheGame : Game() {
    override val title = "Small Expedition"
    override val palette = posterPalette()
    override val panels = listOf(
        Panel(TITLE, PanelSize.TITLE_W, PanelSize.TITLE_H) { TitlePanel({ go(PLACE) }, if (reads) ({ openJournal() }) else null, free = trip.id == 0) },
        Panel(JOURNAL, PanelSize.JOURNAL_W, PanelSize.JOURNAL_H) {
            JournalPanel(pages.value, trip.best, choose = { climb(it) }, close = { closeJournal() }, photos = album.pictures.mapValues { it.value.asImageBitmap() }, freeMetres = trip.bestMetres, people = people.value,
                retell = { climb(0, again = it) }, page = page.intValue, turn = { page.intValue = it })
        },
        Panel(RESULT, PanelSize.RESULT_W, PanelSize.RESULT_H) {
            ResultPanel(result.value, next = { leave { onward() } }, again = { leave { ctx.show(RESULT, null); passage.end(); change() } }, photo = { m -> Snapshot(photo.value, result.value?.level ?: 0, m) }, developed = photo.value != null, stamped = { sounds.stamped() }, diary = if (reads) ({ if (!left) openJournal() }) else null)
        },
        Panel(HINT, PanelSize.HINT_W, PanelSize.HINT_H) { hint.value?.let { HintCard(it, !ctx.handsLive) } },
        // Two sizes of one card: a line alone, and a line with Start under it.
        Panel(SAY, PanelSize.SAY_W, PanelSize.SAY_H) { said.value?.let { if (it.start == null) SayCard(it.line) } },
        Panel(SAY_START, PanelSize.SAY_W, PanelSize.SAY_START_H) { said.value?.let { s -> s.start?.let { SayCard(s.line, it, s.button) } } },
        Panel(TAG, PanelSize.TAG_W, PanelSize.TAG_H) { val n = tagged.intValue; com.jamesashley.expedition.ui.NAMES.getOrNull(n)?.let { com.jamesashley.expedition.ui.NameTag(it, n) } },
        // Over the two ledges of a choice, in the colors of the two climbers.
        Panel(com.jamesashley.expedition.play.Telling.ONE, PanelSize.WAY_W, PanelSize.TAG_H) { com.jamesashley.expedition.ui.NameTag(com.jamesashley.expedition.ui.Say.way(lead.intValue), lead.intValue) },
        Panel(com.jamesashley.expedition.play.Telling.TWO, PanelSize.WAY_W, PanelSize.TAG_H) { com.jamesashley.expedition.ui.NameTag(com.jamesashley.expedition.ui.Say.way(mate.intValue), mate.intValue) },
        Panel(CARDS, Gallery.W, Gallery.H) { if (card.intValue >= 0) GalleryPanel(card.intValue) },
    )
    override val chapters: List<() -> Chapter> = listOf({ if (ctx.flag("cards")) Cards(this) else if (ctx.flag("bench")) com.jamesashley.expedition.figure.sdk.Bench() else Title(this) }, { Place(this) }, { Climb(this) })
    /** The gallery's card, with the flag file `cards` ([Cards]); -1: none, or its buttons would answer to the names of the real ones. */
    val card = mutableIntStateOf(-1)

    lateinit var surfaces: RoomSurfaces
        private set
    /** The furniture that carries a mountain, and its flags (design/across-the-room.md). */
    lateinit var places: com.jamesashley.expedition.play.Places
        private set
    /** The guided look round has been made in this frame of the room: not again when the mountain is only moved. */
    internal var toured = false
    lateinit var sounds: Sounds
        private set
    internal lateinit var album: com.jamesashley.expedition.play.Album
        private set
    lateinit var trip: Trip
        private set
    /** Mountains made ready before they are needed. */
    internal val mountains = com.jamesashley.expedition.play.Mountains(this)
    /** What is seen while one mountain has gone and the next is not there yet. */
    internal lateinit var between: Between
        private set
    /** The rope across the room from one mountain to the next. */
    internal val passage by lazy { Passage(object : com.jamesashley.expedition.play.Voyage {
        override val ctx get() = this@TheGame.ctx
        // Not the thread that reads the room: a search that is asked for in the middle of that would wait for all of it, ten seconds on the emulator.
        override val planner = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "ways").apply { isDaemon = true } }.asCoroutineDispatcher()
        override val room get() = places.room; override val flags get() = places.flags.all; override val version get() = places.version
        /** Whoever plays by itself cannot get up, and neither does a player who never has. */
        override val seated get() = places.chair.never || ctx.autoplay
        override val now get() = trip.id; override val after get() = trip.after; override val climbing get() = index == CLIMB; override val plain get() = ctx.flag("nocross")
        override var stand get() = trip.stand; set(s) { trip.stand = s }
        override suspend fun level(e: Int): com.jamesashley.expedition.sim.Level { trip.think(e); return trip.levelOf(e) }
        override fun ahead(e: Int, on: com.jamesashley.expedition.sim.Base) = mountains.ahead(e, on)
        override fun prepare(e: Int, stand: com.jamesashley.expedition.sim.Stand) { mountains.prepare(e, stand) }
        override fun say(line: String?, at: P3?) = this@TheGame.say(line, at)
        override val teaches get() = !learned.knows(com.jamesashley.expedition.play.Skill.Cross)
        override fun crossed() { if (learned.did(com.jamesashley.expedition.play.Skill.Cross)) Log.i(Kit.TAG, "learned: Cross") }
        override fun hear(dt: Float, way: com.jamesashley.expedition.audio.Wayfare, fresh: Boolean) = sounds.across(dt, way, fresh)
    }, com.jamesashley.expedition.play.PassageView(ctx, { crossed?.cast?.figures }, { crossed?.crossed = true }, { stands?.gave ?: 0 }, { crossed?.crossed = false })) }
    /** Where the tent first stood in this frame of the room: there is home. */
    internal var tent: P3? = null
    /** The rope home after the last summit, wherever a room has a home (design/ending-across-the-room.md). Flag file `nohome`: none, the ending is on the mountain. */
    internal val home by lazy { com.jamesashley.expedition.play.Homecoming(object : com.jamesashley.expedition.play.Homely {
        override val ctx get() = this@TheGame.ctx; override val planner get() = kotlinx.coroutines.Dispatchers.Default
        override val room get() = places.room; override val flags get() = places.flags.all; override val version get() = places.version
        /** Whoever plays by itself stands: a flag that is out of reach it ties to by look and pinch. */
        override val seated get() = places.chair.never && !ctx.autoplay
        override val tent get() = this@TheGame.tent
        override val teaches get() = !learned.knows(com.jamesashley.expedition.play.Skill.Cross)
        override fun crossed() { if (learned.did(com.jamesashley.expedition.play.Skill.Cross)) Log.i(Kit.TAG, "learned: Cross") }
        override fun say(line: String?, at: P3?) = this@TheGame.say(line, at)
        override fun hear(dt: Float, way: com.jamesashley.expedition.audio.Wayfare, fresh: Boolean) = sounds.across(dt, way, fresh)
    }, com.jamesashley.expedition.play.HomewardView(ctx, { crossed?.cast?.figures }, { stands?.gave ?: 0 }) { crossed?.homeward = true }, catches = true) }
    /** The mountain whose summit was reached last: the six leave it on the rope. */
    internal var crossed: com.jamesashley.expedition.view.PeakView? = null
    /** The mountain drawn last: the crossing sends its own meshes in the frames in which that one sends little. */
    internal var stands: com.jamesashley.expedition.view.PeakView? = null
    /** Where the mountain before this one stood: there "Bring it here" sets the next one down. */
    private var stood: com.jamesashley.expedition.sim.Stand? = null
    val auto = Autoplay(this)
    val result = mutableStateOf<ResultCard?>(null)
    /** A mountain stands and can be moved. */
    internal val climbing = mutableStateOf(false)
    private val hint = mutableStateOf<Hint?>(null)
    /** The party at the summit; null until it is developed, or when nobody got there. */
    internal val photo = mutableStateOf<android.graphics.Bitmap?>(null)
    private val pages = mutableStateOf<List<JournalEntry>>(emptyList())

    override suspend fun shared() {
        ctx.skeleton = true
        trip = Trip(ctx.context).also { it.mix(); it.untold = { lives.due >= 0 }; if (ctx.flag("lefty")) com.jamesashley.expedition.kit.Kit.leftHanded = true }
        album = com.jamesashley.expedition.play.Album(ctx.context); ctx.scope.launch { album.load() }
        surfaces = RoomSurfaces(ctx).also { it.start() }
        places = com.jamesashley.expedition.play.Places(ctx) { surfaces.data }
        com.jamesashley.expedition.levels.Levels.log = { Log.i(Kit.TAG, it) }
        sounds = Sounds(ctx).also { it.load() }
        between = Between(ctx).also { it.build() }
    }

    override fun always(dt: Float) { surfaces.poll(dt); places.poll(dt, rests = index == CLIMB && climbing.value && !passage.on && !passage.near); between.draw(dt); passage.draw(dt); mountains.draw(dt); home.draw(dt); if (::sounds.isInitialized) sounds.whirl(dt) }

    /** Beside the mountain, where one stands: ahead of the face it would open inside the rock. */
    override fun menuSpot() = Boards.menuSpot(ctx)
    override val settings: (@Composable (done: () -> Unit) -> Unit)? = { done ->
        var s by remember { mutableStateOf(Triple(trip.sound, trip.music, trip.leftHanded)) }
        SettingsPanel(s.first, s.second, s.third, { a, b, c -> val was = s; s = Triple(a, b, c); trip.set(a, b, c); if (a != was.first) sounds.sample(music = false) else if (b != was.second) sounds.sample(music = true) }, done, move = if (climbing.value) ({ moveMountain() }) else null, look = if (toured) ({ lookAgain() }) else null)
    }
    /** The title once a launch; after it the menu's Restart, which begins a new frame for the room, asks for the camp again. */
    override fun first() = if (begun) PLACE else 0
    override fun saves(i: Int) = false

    /** The run has ended: kept at once, the card comes later ([showResult]). */
    fun over(r: Result) { trip.over(r) }
    fun showResult(run: Run, r: Result, tally: com.jamesashley.expedition.ui.Tally) {
        val level = run.level
        val lost = if (!r.dusk) null else if (level?.sky == Sky.Storm) Lost.Storm else Lost.Dusk
        left = false
        result.value = ResultCard(trip.id, r.there.toList(), r.ropeLeft, r.seconds, level?.diary ?: "", lost, trip.free).let { it.copy(line = tally.line(it), story = lives.told, stamp = lives.stamp, took = lives.took) }
        ended = run; placeResult(run); sounds.card()
    }
    /** The run the summit card is about; null while there is none. */
    private var ended: Run? = null
    private fun placeResult(run: Run) {
        val size = Boards.resultSize(ctx.mPerDp)
        // They have come home across the room: the card stands beside them, and there is no mountain left for it to be behind.
        val beside = home.card(size.first, size.second)
        if (beside != null) { Boards.resultAt(beside); ctx.show(RESULT, Boards.result(ctx), Boards.resultScale); return }
        Boards.settle(ctx, run)
        val at = Boards.result(ctx); ctx.show(RESULT, at, Boards.resultScale)
        clear.stands(com.jamesashley.expedition.play.Clear.Card(RESULT, size.first, size.second, Boards.resultScale, P3(at.x, at.y, at.z), { !left && !reading && result.value != null }, { Boards.resultAt(it) }) { Boards.resultAnew(ctx, run) })
    }
    /** One press on the card is enough: a second within the fade would skip an expedition. */
    private var left = false
    private fun leave(how: () -> Unit) { if (left) return; left = true; how() }
    /** On to the next mountain. The old one and its party stay in sight until the new one is ready. */
    private fun onward() {
        val sky = trip.level.sky; val from = Looks.key(trip.level); trip.onward(); ctx.show(RESULT, null)
        ctx.scope.launch {
            // Across the room, if there is another place; the card's result is spent, or "Move the mountain" would skip an expedition.
            val stood = trip.stand; this@TheGame.stood = stood
            if (runCatching { trip.think(); passage.begin { stood?.let { between.begin(it, sky, from); sounds.sink() }; go(CLIMB) } }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it; Log.e(Kit.TAG, "no crossing", it) }.getOrDefault(false)) { result.value = null; return@launch }
            if (index != CLIMB) return@launch
            var to = stood
            val ready = runCatching { trip.think()
                to = com.jamesashley.expedition.play.Walk.next(stood!!, P3(ctx.eye.x, ctx.eye.y, ctx.eye.z), trip.level) { com.jamesashley.expedition.play.CampPlacer(ctx, surfaces, trip.level).suggest().also { Log.i(Kit.TAG, "walk: the player has gone from it, the next one comes to them, ${Place.said(it)}") } }
                mountains.prepare(trip.id, to!!).await() }
            ready.exceptionOrNull()?.let { if (it is kotlinx.coroutines.CancellationException) throw it; Log.e(Kit.TAG, "no next mountain", it); failed(CLIMB) } ?: run { stood?.let { between.begin(it, sky, from); sounds.sink() }; trip.stand = to; go(CLIMB) }
        }
    }
    /** The mountain that stands sinks, in its own snow, and rises anew. */
    private fun change() { trip.stand?.let { between.begin(it, trip.level.sky, Looks.key(trip.level)); sounds.sink() }; go(CLIMB) }
    /**
     * "Bring it here": the same mountain where the last one stood, or, when that is not in reach, at the best place that is. [still]: the player has not begun to
     * climb meanwhile; [failed]: it could not be made there, and stays where it is.
     */
    internal fun bringHere(still: () -> Boolean, failed: () -> Unit) {
        val e = P3(ctx.eye.x, ctx.eye.y, ctx.eye.z); val old = trip.stand
        val to = com.jamesashley.expedition.play.Walk.back(stood, e, trip.level) ?: com.jamesashley.expedition.play.CampPlacer(ctx, surfaces, trip.level).suggest()
        Log.i(Kit.TAG, "walk: brought here, ${Place.said(to)}"); anew(to, old, still, failed)
    }
    /** The player has arrived, and their hands want the same mountain on the same place at another height ([com.jamesashley.expedition.play.Lift.settled]). As [bringHere]. */
    internal fun settle(to: com.jamesashley.expedition.sim.Stand, still: () -> Boolean, failed: () -> Unit) {
        val old = trip.stand; mountains.settles(to)
        Log.i(Kit.TAG, "walk: set to the player's eye at %.2f, %.2f m %s, ${Place.said(to)}".format(ctx.eye.y, kotlin.math.abs(to.foot.y - (old?.foot?.y ?: to.foot.y)), if (to.foot.y > (old?.foot?.y ?: 0f)) "up" else "down")); anew(to, old, still, failed)
    }
    private fun anew(to: com.jamesashley.expedition.sim.Stand, old: com.jamesashley.expedition.sim.Stand?, still: () -> Boolean, failed: () -> Unit) {
        ctx.scope.launch {
            val ready = runCatching { mountains.prepare(trip.id, to).await() }
            ready.exceptionOrNull()?.let { if (it is kotlinx.coroutines.CancellationException) throw it; Log.e(Kit.TAG, "walk: not brought", it); failed(); return@launch }
            // The settings may have sent the player to the tent meanwhile: that wins.
            if (index != CLIMB || !climbing.value || trip.stand !== old || !still()) return@launch
            old?.let { between.begin(it, trip.level.sky, Looks.key(trip.level)); sounds.sink() }; trip.stand = to; go(CLIMB)
        }
    }
    /** From the settings: the tent again, for this mountain, or for the next one if this one is won. */
    private fun moveMountain() {
        if (!climbing.value || Kit.menu != "settings") return
        climbing.value = false; passage.end(); if (result.value?.let { it.lost == null } == true) trip.onward()
        ctx.resume(); go(PLACE)
    }
    /** From the settings, "Look around again": every flag is found once more, and then the six wait for a hand, as at the start. */
    private fun lookAgain() {
        if (!toured || Kit.menu != "settings") return
        climbing.value = false; if (result.value?.let { it.lost == null } == true) trip.onward()
        passage.end(); trip.stand = null; tent = null; toured = false; places.again(); say(null); ctx.resume(); go(PLACE)
    }
    /** A mountain that could not be made: the tent again; in Free Climb for the mountain after it. */
    override fun failed(i: Int) { if (i == CLIMB) { trip.passOver(); go(PLACE) } else super.failed(i) }
    fun hideResult() { shutDiary(); ended = null; ctx.show(RESULT, null); result.value = null }

    /** Keeps the cards beside a mountain where the whole of them can be seen. */
    internal val clear by lazy { com.jamesashley.expedition.play.Clear(ctx) }
    /** What the player can do already: the hand of light and the hint cards leave it alone. Whoever plays by itself has nothing kept. */
    internal val learned by lazy { val auto = ctx.autoplay; val kept = ctx.context.getSharedPreferences("trip", android.content.Context.MODE_PRIVATE)
        com.jamesashley.expedition.play.Learned({ if (auto) (if (ctx.flag("worn")) 9 else 0) else kept.getInt(it, 0) }, { k, n -> if (!auto) kept.edit().putInt(k, n).apply() }, { !auto && trip.done(it) }) }

    /** What the player's climbs have done to the seven: what they wear, and what the diary says of them (design/story.md). Whoever plays by itself has nothing kept. */
    internal val lives by lazy { val auto = ctx.autoplay; val kept = ctx.context.getSharedPreferences("trip", android.content.Context.MODE_PRIVATE); val own = HashMap<String, String>()
        // Flag file `worn`, only for one that plays by itself: everybody has a past, for pictures of the marks.
        if (auto && ctx.flag("worn")) for (i in 0 until com.jamesashley.expedition.play.Lives.N) own["life.$i"] = com.jamesashley.expedition.play.Lives.Life(caught = 2 * (i % 2), falls = i % 3).text()
        // Flag file `diary`: they are known, and Two Left has been told.
        if (auto && ctx.flag("diary")) { for (i in 0 until com.jamesashley.expedition.play.Lives.N) own["life.$i"] = com.jamesashley.expedition.play.Lives.Life(named = i != 3, falls = i % 3).text(); own["ways"] = "0020000" }
        // Flag file `strap`: Two Left has been told, so that The Strap is the next.
        if (auto && ctx.flag("strap")) own["ways"] = "0010000"
        // Flag file `page`: that one too, and The Page is the next.
        if (auto && ctx.flag("page")) own["ways"] = "0110000"
        // Flag file `front`: and that one, and In Front is the next.
        if (auto && ctx.flag("front")) own["ways"] = "1110000"
        // Flag file `knot`: and that one, and The Knot is the next.
        if (auto && ctx.flag("knot")) own["ways"] = "1111000"
        com.jamesashley.expedition.play.Lives({ (if (auto) own[it] else kept.getString(it, "")) ?: "" }, { k, v -> if (auto) own[k] = v else kept.edit().putString(k, v).apply() }) }

    /** Whose ways the two ledges of a choice are ([com.jamesashley.expedition.play.Telling]), by climber id. */
    internal val lead = mutableIntStateOf(com.jamesashley.expedition.figure.Figure.CORA); internal val mate = mutableIntStateOf(com.jamesashley.expedition.figure.Figure.EVAN)
    /** Whose name stands beside them, -1 nobody's. */
    private val tagged = mutableIntStateOf(-1)
    internal val tag by lazy { com.jamesashley.expedition.play.Tag(ctx, lives, TAG) { tagged.intValue = it } }

    /** Beside the mountain: over no ledge, no rope of the way up, and with no rock before it. */
    fun showHint(h: Hint) {
        if (trip.stand == null) return; val at = Boards.hint(ctx); val w = PanelSize.HINT_W * ctx.mPerDp * HINT_SCALE; val high = PanelSize.HINT_H * ctx.mPerDp * HINT_SCALE
        hint.value = h
        ctx.show(HINT, at, HINT_SCALE)
        clear.stands(com.jamesashley.expedition.play.Clear.Card(HINT, w, high, HINT_SCALE, P3(at.x, at.y, at.z), { hint.value != null }) { Boards.hintAnew(w, high) })
        Log.i(Kit.TAG, "hint: $h")
    }
    fun hideHint() { if (hint.value != null) { ctx.show(HINT, null); hint.value = null } }

    private val said = mutableStateOf<Spoken?>(null)
    /**
     * One short line in the room (ui/Say has the words); null takes it away. [at] null: ahead of the player, 1.5 m off and
     * below the view's middle; else just under [at], a little toward the eye. [start] puts the button Start under it.
     * The same words again leave the card where it is. [toward]: with [at] null, the side of the player it stands on. [button]: the words on the button.
     */
    fun say(line: String?, at: P3? = null, start: (() -> Unit)? = null, toward: P3? = null, button: String = com.jamesashley.expedition.ui.Say.START, /** Not empty: the line is about what is played at [at], and covers neither that nor these rings. */ rings: List<P3> = emptyList()) {
        val was = said.value
        if (line == null) { if (was != null) { ctx.show(SAY, null); ctx.show(SAY_START, null); said.value = null }; return }
        if (was != null && was.line == line && (was.start == null) == (start == null)) return
        said.value = Spoken(line, start, button)
        ctx.show(if (start == null) SAY_START else SAY, null)
        val spot = if (at == null) sideOf(toward) else {
            val back = P3(ctx.eye.x - at.x, 0f, ctx.eye.z - at.z).unit() * 0.06f
            val k = ctx.mPerDp * 0.5f; val e = P3(ctx.eye.x, ctx.eye.y, ctx.eye.z)
            val apart = if (rings.isEmpty()) null else com.jamesashley.expedition.play.Boards.sight(e, emptyList())?.let { com.jamesashley.expedition.play.CardSpot.caption(it(), at, PanelSize.SAY_W * k, PanelSize.SAY_H * k, rings) }
            apart?.let { com.pico.spatial.core.math.Vector3(it.x, it.y, it.z) } ?: com.pico.spatial.core.math.Vector3(at.x + back.x, at.y - 0.07f, at.z + back.z)
        }
        ctx.show(if (start == null) SAY else SAY_START, spot, if (at == null) 1.2f else 0.5f)
        saidAt = if (at == null) spot else null; strayed = 0f; keepClear(spot, at, rings)
        Log.i(Kit.TAG, "say: $line")
    }
    /** The line that has just come up at [spot], beside the thing [at] or ahead of the player, is not to be behind the mountain. */
    private fun keepClear(spot: com.pico.spatial.core.math.Vector3, at: P3?, rings: List<P3> = emptyList()) {
        val s = said.value ?: return; val k = if (at == null) 1.2f else 0.5f; val w = PanelSize.SAY_W * ctx.mPerDp * k; val h = (if (s.start == null) PanelSize.SAY_H else PanelSize.SAY_START_H) * ctx.mPerDp * k; val p = P3(spot.x, spot.y, spot.z)
        clear.stands(com.jamesashley.expedition.play.Clear.Card(if (s.start == null) SAY else SAY_START, w, h, k, p, { said.value === s }, { if (at == null) saidAt = com.pico.spatial.core.math.Vector3(it.x, it.y, it.z) }, { e, c -> if (at == null) com.jamesashley.expedition.play.CardSpot.shrink(e, c) else 1f }) {
            { sight -> if (at != null && rings.isNotEmpty()) com.jamesashley.expedition.play.CardSpot.caption(sight, at, w, h, rings) else if (at != null) com.jamesashley.expedition.play.CardSpot.line(sight, at, w, h) else com.jamesashley.expedition.play.CardSpot.nearer(sight, p, w, h) } })
    }
    /** Where the line that stands ahead of the player is; null when it stands at a thing. And how long it has been out of the way. */
    private var saidAt: com.pico.spatial.core.math.Vector3? = null
    private var strayed = 0f
    private fun sideOf(to: P3?): com.pico.spatial.core.math.Vector3 {
        if (to == null) return ctx.ahead(1.5f, ctx.eyeHeight - 0.36f)
        val d = P3(to.x - ctx.eye.x, 0f, to.z - ctx.eye.z); val n = d.len(); if (n < 0.05f) return ctx.ahead(1.5f, ctx.eyeHeight - 0.36f)
        return com.pico.spatial.core.math.Vector3(ctx.eye.x + d.x / n * 1.5f, ctx.eyeHeight - 0.36f, ctx.eye.z + d.z / n * 1.5f)
    }
    /**
     * Each frame while the six look round: the line and its button Start stay on the side of [to]. They are set down anew only when they are
     * [STRAYS] degrees off for [STRAYED] seconds, so that a button somebody aims at never moves.
     */
    fun sayBeside(to: P3?, dt: Float) {
        val at = saidAt; val s = said.value; if (at == null || s == null || to == null) { strayed = 0f; return }
        val ax = at.x - ctx.eye.x; val az = at.z - ctx.eye.z; val bx = to.x - ctx.eye.x; val bz = to.z - ctx.eye.z
        val off = kotlin.math.abs(Math.toDegrees(kotlin.math.atan2((ax * bz - az * bx).toDouble(), (ax * bx + az * bz).toDouble())))
        strayed = if (off > STRAYS) strayed + dt else 0f
        if (strayed >= STRAYED) { strayed = 0f; val spot = sideOf(to); saidAt = spot; ctx.show(if (s.start == null) SAY else SAY_START, spot, 1.2f); keepClear(spot, null); Log.i(Kit.TAG, "say: the line comes along, it was %.0f deg off".format(off)) }
    }

    private val people = mutableStateOf<List<com.jamesashley.expedition.ui.Person>>(emptyList())
    /** There is something in the diary. Flag file `diary`: also for one that plays by itself. */
    internal val reads get() = trip.begun || ctx.autoplay && ctx.flag("diary")
    /** What is open in the diary: a page of ui/Panels.kt or a climber's id. */
    internal val page = mutableIntStateOf(com.jamesashley.expedition.ui.MOUNTAINS)
    /** The diary is open. */
    internal var reading = false; private set
    /** The diary in place of the title card or of the summit card, open at [at]. */
    internal fun openJournal(at: Int = com.jamesashley.expedition.ui.MOUNTAINS) {
        page.intValue = at; if (reading) return
        pages.value = trip.entries(); people.value = com.jamesashley.expedition.play.people(lives) { trip.titleOf(it) }; reading = true
        Log.i(Kit.TAG, "diary: opened at $at, from the ${if (index == CLIMB) "summit" else "title"}")
        val run = ended
        if (index != CLIMB || run == null) { ctx.show(TITLE, null); ctx.show(JOURNAL, Boards.journal(ctx)); return }
        ctx.show(RESULT, null)
        fun stand(p: P3) { val v = com.pico.spatial.core.math.Vector3(p.x, p.y, p.z); Boards.diary = v; ctx.show(JOURNAL, v, Boards.diaryScale) }
        val size = Boards.diarySize(ctx.mPerDp); home.card(size.first, size.second)?.let { stand(P3(it.x, it.y, it.z)); return }
        val card = Boards.result(ctx); val eye = P3(ctx.eye.x, ctx.eye.y, ctx.eye.z); val sight = Boards.sight(eye, com.jamesashley.expedition.play.CardSpot.strung(run, eye)); val anew = Boards.diaryAnew(ctx)
        ctx.scope.launch {
            val t0 = System.nanoTime()
            val p = runCatching { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { sight?.let { anew(it()) } } }.getOrNull() ?: P3(card.x, card.y, card.z)
            if (!reading || ended !== run) return@launch
            Log.i(Kit.TAG, "diary: at %.2f %.2f %.2f, %.2f m from the eye, found in %.0f ms".format(p.x, p.y, p.z, p.to(eye), (System.nanoTime() - t0) / 1e6)); stand(p)
            clear.stands(com.jamesashley.expedition.play.Clear.Card(JOURNAL, size.first, size.second, Boards.diaryScale, p, { reading && ended === run }, { Boards.diary = com.pico.spatial.core.math.Vector3(it.x, it.y, it.z) }) { Boards.diaryAnew(ctx) })
        }
    }
    private fun shutDiary() { reading = false; Boards.diary = null; ctx.show(JOURNAL, null) }
    private fun closeJournal() {
        shutDiary(); val run = ended
        if (index == CLIMB) { if (run != null && !left) placeResult(run) } else ctx.show(TITLE, Boards.title(ctx))
    }
    /** From the diary: expedition [e], 0 for Free Climb, from the tent on. [again]: with the small story of that climber in it, as if it had never been told; -1 none. */
    private fun climb(e: Int, again: Int = -1) = leave {
        if (again >= 0) { lives.forget(again); Log.i(Kit.TAG, "story: ${com.jamesashley.expedition.ui.Say.tale(again)} is played again") }
        climbing.value = false; passage.end(); shutDiary(); if (again >= 0) trip.retell() else trip.choose(e); go(PLACE)
    }
    /** The name of climber [who] on the title, at [at]; null: nobody's. */
    internal fun nameOnTitle(who: Int, at: com.pico.spatial.core.math.Vector3?) { if (at != null) tagged.intValue = who; ctx.show(TAG, at, PanelSize.TAG_SCALE) }

    private val born = Kit.generation
    override fun dispose() {
        super.dispose()
        // Closed, not started again from the menu: should the process live on, the next launch begins with the title.
        if (Kit.generation == born) { begun = false; Trip.left = null }
        if (::between.isInitialized) between.dispose()
        passage.close(); home.close(); clear.close()
        mountains.clear(); surfaces.stop(); sounds.release() }

    companion object {
        const val TITLE = "title"; const val RESULT = "result"; const val CARDS = "cards"; const val JOURNAL = "journal"; const val HINT = "hint"; const val TAG = "tag"; const val SAY = "say"; const val SAY_START = "say-start"; private const val HINT_SCALE = 1.25f; private const val STRAYS = 30.0; private const val STRAYED = 0.4f; const val PLACE = 1; const val CLIMB = 2
        /** The title has been passed in this process. */
        var begun = false
    }
}

/** The title: the name, one line, Begin. */
class Title(private val the: TheGame) : Chapter() {
    override val name get() = "title"
    private lateinit var view: TitleView
    override suspend fun build() {
        // Under the game's root: the party stands on until the camp is there, so that nobody looks at nothing after Begin.
        view = TitleView(ctx, com.pico.spatial.core.ecs.Entity().also { ctx.root.addChild(it) }, the.lives::worn).also { it.outlives = true; it.build() }
        ctx.show(TheGame.TITLE, Boards.title(ctx))
        Log.i(Kit.TAG, "title: ready")
    }
    /** The climbers on the mountain, once the diary has something to say of them. */
    internal val greeting by lazy { com.jamesashley.expedition.play.Greeting(ctx, the::nameOnTitle) { the.openJournal(it) } }
    override fun update(dt: Float) {
        view.draw(dt, game.fade); the.sounds.title(dt)
        if (the.reading) { greeting.hide(); view.greets = -1 } else if (the.reads && game.fade >= 1f) { greeting.step(dt, view.middles) { the.lives[it].named }; view.greets = greeting.who }
    }
    override fun autoplay(t: Float, dt: Float) { the.auto.greeting = greeting; the.auto.title(age, dt) }
    override fun dispose() { ctx.show(TheGame.TAG, null); if (::view.isInitialized) the.between.take(view); ctx.show(TheGame.TITLE, null); ctx.show(TheGame.JOURNAL, null); ctx.fake[0] = null; ctx.fake[1] = null; ctx.fakeLook = null }
}

/** Debug only, with the flag file `cards`: every card in every state, [EACH] seconds each, for pictures. Logs "cards: N name". */
class Cards(private val the: TheGame) : Chapter() {
    override val name get() = "cards"
    private var shown = -1
    override suspend fun build() { ctx.show(TheGame.CARDS, ctx.ahead(0.60f, ctx.eyeHeight)) }
    override fun update(dt: Float) {
        val i = (age / EACH).toInt()
        if (i == shown) return
        shown = i
        if (i < Gallery.cards.size) { the.card.intValue = i; Log.i(Kit.TAG, "cards: $i ${Gallery.cards[i].name}") } else if (i == Gallery.cards.size) Log.i(Kit.TAG, "cards: done")
    }
    override fun dispose() = ctx.show(TheGame.CARDS, null)
    private companion object { const val EACH = 6f }
}
