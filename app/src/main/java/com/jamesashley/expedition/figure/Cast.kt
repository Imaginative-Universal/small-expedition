package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.Basket
import com.jamesashley.expedition.sim.Climber
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.CueKind
import com.jamesashley.expedition.sim.GustStage
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Phase
import com.jamesashley.expedition.sim.Run
import com.jamesashley.expedition.sim.Target
import kotlin.math.abs

/**
 * The whole party as figures, following a [Run], with what they do for each other: look at a friend, give a hand over a
 * rim, pull along at the basket, send a cheer round the summit, pass the time ([Pastime]), point at where a rope is wanted ([Hint]); and hold their hats when the player leans in ([Lean]). Draws nothing. Main thread only. Example: `cast.step(run, dt, eye.x, eye.y, eye.z)`, then for each of
 * [figures] `draw.add(it)`.
 */
class Cast(rigs: List<Rig>) {
    val figures = List(rigs.size) { Figure(rigs[it]) }
    /** Who helps whom, and where their hands meet. */
    private val meeting = Meeting()
    /** What is known of the player's hands and look: fill it in before [step]. */
    val player = Player()
    private val aloft = Aloft(); private val notice = Notice(); private val baseX = FloatArray(Aloft.N); private val baseZ = FloatArray(Aloft.N); private val idle = BooleanArray(Notice.N)
    /** What those on the player's hand are at, and for how long; how often a mitten touched the player's fingertip, and a look was answered with a wave, and who it was last. For logs, pictures and sound. */
    val aboard: Aboard get() = aloft.mode
    val aboardT: Float get() = aloft.modeT
    val touches: Int get() = notice.touches
    val answers: Int get() = notice.answers
    val touched: Int get() = if (notice.met >= 0f) notice.who else -1
    val answering: Int get() = notice.waver
    /** Seconds since Hob was found, while all stands still for him; else -1. For logs, pictures and sound. */
    val meetT: Float get() = meeting.t
    /** Seconds since Hob jumped up on his ledge, for the player's rope has reached it, else -1; he is [figures]' last. For a light on him, and for sound. */
    val hailT: Float get() = meeting.hail
    private val tales = Tales(); private val offer = Offer(tales, rigs[0].toys).also { tales.offer = it }
    /** The stories of mountains whose way forks, and the one that this mountain tells, else null. For words, logs, pictures and tests. */
    internal val two = TwoLeft(tales, rigs[0].toys); internal val strap = Strap(tales, rigs[0].toys); internal val page = ThePage(tales, rigs[0].toys); internal val first = InFront(tales, rigs[0].toys); internal val knot = TheKnot(tales, rigs[0].toys)
    internal val stories = arrayOf<Story>(two, strap, page, first, knot).also { tales.stories = it }
    internal val story: Story? get() = tales.story
    /** Whose story is to be told on a mountain with a choice, by its lead, -1 none: asked when a climb begins. Example: `cast.due = { lives.due }`. */
    var due: () -> Int by tales::due
    private val shadows = Shadows(tales, rigs[0].toys).also { tales.shadows = it }
    /** The shadow show of 5 is about to begin or on: the mark at the coil waits so long. */
    val showing: Boolean get() = shadows.playing
    /** Ada holds the first rope's end up where it can be taken (play/Grabber.raised). For logs, pictures and sound. */
    val offers: Boolean get() = offer.raised
    /**
     * What each of the seven wears for good, by climber id. Read when it is set, when a climb begins and at [dress]; not each frame. Example: `cast.worn = { lives.worn(it) }`, and
     * `cast.dress()` once something has changed.
     */
    var worn: (Int) -> Worn = { Worn.NONE }; set(v) { field = v; dress() }
    fun dress() { for (f in figures) f.worn = worn(f.id) }
    /**
     * On whom the player's look, and near whom a fingertip, has rested for a second or more, -1 nobody: whoever is meant, busy or not. No look at night: there it is the lantern.
     * For the names beside them (play/Tag.kt, which knows when none is wanted).
     */
    val looked: Int get() = if (dark) -1 else notice.looked
    val fingered: Int get() = notice.fingered
    private var dark = false; private val cups = Cups(rigs[0].toys)
    /**
     * How far a place is off the rock, metres, below 0 inside it (sim/Api.kt, Surfaces.depth); null: not known. With it whoever comes down on a slope sits along the slope, without it level. Asked
     * seven times a landing, not each frame. Example: `cast.ground = { solid.depth(it) }`.
     */
    var ground: ((P3) -> Float)? = null
    private val sat = BooleanArray(Notice.N)
    private val arriving: (Int) -> Boolean = { pastime.arriving(it) }; private var side = 0f
    /** The part [id] plays in a small story of this expedition, or null, and for how long, s; who wears the cap, -1 nobody, and whether it is in the air. For logs, pictures and sound. */
    fun tale(id: Int): Deed? = if (id < Tales.N && tales.on[id]) tales.deed[id] else null
    fun taleT(id: Int): Float = if (id < Tales.N && tales.on[id]) tales.since[id] else 0f
    /** Who tries a rope that is no good just now, -1 nobody, and why. For logs, pictures and sound. */
    val tries: Int get() = tales.balk.who
    val refusal: Refusal get() = tales.balk.why
    val capOn: Int get() = tales.wearer
    val capFlies: Boolean get() = tales.air >= 0f
    private var wind = 0f; private var clock = 0f; private var helper = -1; private var helped = -1; private var meet: P3? = null
    private val lean = Lean()
    /** Seconds since the summit was won. */
    private var party = 0f
    private val pastime = Pastime(); private val hint = Hint(); private var place: P3? = null
    /** The scene on this summit, once it has begun. */
    private var finale: Finale? = null
    /** Where the find comes up on its ledge, metres: to the right of its middle and out from the rock, as view/PeakView.on takes them. Settled by where the player sits when the mountain is first drawn: see [Finale.FIND_U]. */
    var findU = Finale.FIND_U * 0.001f; private set
    var findV = Finale.FIND_V * 0.001f; private set
    private var spotted = false
    /** The find, when the summit's scene has moved it: draw it there. See [Held]. */
    /** The middle of what they show the player on the summit, for a light behind it: the find in their hands, or the mug (2) or the kettle (7) that belongs to the fire. Null when there is no scene. */
    val shown: P3? get() = finale?.takeIf { it.over == 0f && it.t > 0f }?.sight
    val held: Held get() = finale?.held ?: LIES
    /** Which scene is on, 0 none; for logs and pictures. */
    val scene: Int get() = finale?.takeIf { it.over == 0f }?.scene ?: 0
    /** The clock of the [scene] that is on, s: below 0 while they grow, run to their places and cheer ([Finale.LEAD] s), 0 when the parts begin; 0 when none is on. For sound. */
    val sceneT: Float get() = finale?.takeIf { it.over == 0f }?.t ?: 0f
    private val strides = FloatArray(Pastime.N); private var eyeX = 0f; private var eyeZ = 0f

    /** Takes over the run's climbers and moves all of them on; [fade] 0..1 is the chapter coming in. */
    fun step(run: Run, dt: Float, eyeX: Float, eyeY: Float, eyeZ: Float, fade: Float = 1f) {
        clock += dt; eyeH = eyeY
        val gust = run.gust; val hover = run.hover; val steady = run.palm?.steady ?: 1f; val all = run.climbers
        val force = when (gust.stage) { GustStage.Blow -> 0.35f + 0.35f * gust.strength; GustStage.Warn -> 0.12f + 0.26f * soft(gust.clock / 0.7f); else -> if (blows(run)) BREEZE else 0f }
        // Side -1 blows from the left, so toward the right as the player looks.
        wind += (-gust.side * force - wind) * (dt / 0.35f).coerceAtMost(1f)
        ledges = run.anchors; if (rowOf !== run.level) { middle(run); dress() }; dark = run.lantern != null
        hand(all)
        lean.begin(P3(eyeX, eyeY, eyeZ)); for (i in all.indices) if (all[i].state != ClimberState.Tent) lean.near(all[i].at); lean.end(dt)
        val won = run.result?.takeIf { !it.dusk }; party = if (won != null) party + dt else 0f; val load = run.basket
        tales.step(run, dt, eyeX, eyeZ, figures, player, meeting.away, helper, helped, arriving); visit(run, dt, eyeX, eyeZ); idle(run, dt, eyeX, eyeZ); if (!spotted) spot(run, eyeX, eyeZ); meeting.step(run, dt, eyeX, eyeZ, figures); if (won != null) end(run, won, dt, eyeX, eyeZ) else finale = null
        ride(run, dt, eyeX, eyeY, eyeZ); greet(run, dt, eyeX, eyeY, eyeZ)
        for (i in all.indices) {
            val c = all[i]; val f = figures.getOrNull(c.id) ?: continue
            f.follow(c); spend(f, c.id); meet(f, c, eyeX, eyeZ); val aboard = won != null && run.palm != null && c.state == ClimberState.Ride
            if (aboard && (steady > 0.6f || f.state == ClimberState.Wait && steady > 0.4f)) sits(f, c); f.fade = fade; f.steady = steady; f.windy = gust.stage == GustStage.Blow || gust.stage == GustStage.Warn && gust.clock > feels(c, gust.side, eyeX, eyeZ)
            // Across the player's view, whichever way they stand to the mountain.
            val dx = c.at.x - eyeX; val dz = c.at.z - eyeZ; val l = kotlin.math.sqrt(dx * dx + dz * dz).coerceAtLeast(0.05f)
            f.windX = -dz / l * wind; f.windZ = dx / l * wind
            val b = if (c.state == ClimberState.Ride) 0f else lean.on(c.at); if (b > 0.2f) { f.windy = true; f.windX += dx / l * 0.45f * b; f.windZ += dz / l * 0.45f * b }
            f.crack = crack(run, c); f.boxed = load != null && f.state == ClimberState.Ride && c.at.to(load.at) < 0.05f
            f.hauling = load != null && pulls(load, c); if (load != null) f.hauled = load.up
            f.glad = won != null && won.there.getOrElse(c.id) { false }
            val fin = finale; if (fin != null) { if (fin.sad) f.glad = false; play(fin, f, c) }
            // At the first sign of a gust, not only once they feel it.
            if (f.windy || gust.stage != GustStage.None && finale == null || f.crack > 0f || f.hauling || f.glad) stop(f, c)
            if (f.glad && (fin == null || !fin.quiet && fin.over > 0f) && turn(all, c, dx / l, dz / l, eyeX, eyeZ)) f.cheer = 1f
            tell(f, c, won != null); carried(f, c); if (meeting.hail in 0.1f..1.6f && f.state == ClimberState.Walk && !f.windy) { f.cheer = 1f; f.wild = true }; f.touch = null; if (c.id < Notice.N) answer(f, c.id); if (f.thumb) { f.touch = tales.thanks; f.gazing = tales.thanks }
            // After the cap: who had it, and who will.
            val fly = tales.flies; if (fly != null && (c.id == tales.wearer || c.id == tales.catcher)) { f.gazing = fly; if (c.id == tales.catcher && tales.near) f.touch = fly }
            f.hover = hover != null && hover.target == Target.Climber && hover.id == c.id
            f.friend = friend(all, c)
            f.help = if (c.id == helper || c.id == helped) meet else null
            // They keep the size of the summit for as long as this mountain is there.
            if (fin != null && f.state == ClimberState.Wait && c.id < Finale.N) f.big = fin.size(c.id) else if (c.id < Meeting.N && meeting.inIt[c.id]) f.big = if (c.id == Figure.HOB) meeting.sizeHob else meeting.size else { val own = if (c.state == ClimberState.Ride && run.palm != null) Finale.ON_PALM else Figure.MAN; if (f.size <= 0f) f.big = own else if (f.big != own) f.big += (own - f.big) * (dt / 0.15f).coerceAtMost(1f) }
            comesDown(run, f, c); showFace(f, c.id == helper || c.id == helped); f.step(dt, eyeX, eyeY, eyeZ)
        }
        finale?.carry(figures)
        cups.step(run, dt, fade); val tale = story; tale?.strand(figures.getOrNull(tale.lead), figures.getOrNull(tale.mate), fade); var one = true; for (f in figures) { f.cups = if (one && f.visible) cups else null; f.story = if (one && f.visible) tale else null; if (f.visible) one = false }
        val ada = figures.getOrNull(Figure.ADA); if (ada != null) { ada.offer = offer; offer.strand(ada) }
        figures.getOrNull(Figure.DOT)?.shadow = shadows
        for (f in figures) { var there = false; for (i in all.indices) if (all[i].id == f.id) there = true; if (!there) {
            if (f.id == Figure.HOB && meeting.hail >= 0f) hails(f, fade, eyeX, eyeZ) else f.state = ClimberState.Tent; f.step(dt, eyeX, eyeY, eyeZ) } }
    }

    private val guest = Guest(rigs[0].toys)
    /** What this mountain of Free Climb has to tell, null on an expedition; and whether the rare one lets itself be seen just now. For logs, pictures and sound. */
    val lark: Lark? get() = tales.larks.kind
    val guestSeen: Boolean get() = guest.visible
    private fun visit(run: Run, dt: Float, ex: Float, ez: Float) {
        val on = tales.larks.kind == Lark.Guest; if (!on && !guest.visible) { for (f in figures) f.guest = null; return }
        val o = run.level?.ledges?.firstOrNull()?.out; val r = if (o == null) 1f else kotlin.math.sqrt(o.x * o.x + o.z * o.z).coerceAtLeast(0.01f)
        guest.step(run, dt, on, run.anchors.firstOrNull(), (o?.x ?: 0f) / r, (o?.z ?: 1f) / r, ex, ez); var first = true; for (f in figures) { f.guest = if (first && f.visible) guest else null; if (f.visible) first = false }
        // Whoever stands nearest turns round, too late; and nobody believes it.
        if (guest.seen < 1.7f) tales.spot(run.climbers, guest.x, guest.z, dt)
    }
    /** Seconds into the warning at which the wind is seen on [c]: it comes across the mountain, one after the other, and the scarves are out before anybody ducks. */
    private fun feels(c: Climber, from: Int, ex: Float, ez: Float): Float {
        val x = midRow(c, ex, ez); return 0.75f + (0.25f - x * from).coerceIn(0f, 0.5f) * 1.8f
    }
    /** How far to the player's right of the mountain's middle, metres. */
    private fun midRow(c: Climber, ex: Float, ez: Float): Float { val a = rowX; val b = rowZ; val vx = a - ex; val vz = b - ez; val l = kotlin.math.sqrt(vx * vx + vz * vz).coerceAtLeast(0.05f); return -(vz / l) * (c.at.x - a) + (vx / l) * (c.at.z - b) }
    /** Between two gusts too there is some wind: on the windy ridge, and in the storm. */
    private fun blows(run: Run): Boolean { val l = run.level ?: return false; return run.phase == com.jamesashley.expedition.sim.Phase.Climb && run.result == null && run.still <= 0f && com.jamesashley.expedition.sim.Idea.Wind in l.ideas && (l.id == 4 || l.id != 8 || run.leg != 1 && run.leg < 3) }
    private var rowX = 0f; private var rowZ = 0f; private var rowOf: com.jamesashley.expedition.sim.Level? = null
    private fun middle(run: Run) { val l = run.level ?: return; rowOf = l; rowX = 0f; rowZ = 0f; for (i in l.ledges.indices) { rowX += l.ledges[i].at.x / l.ledges.size; rowZ += l.ledges[i].at.z / l.ledges.size } }
    /** Hands [f] its part in a story of [Tales], and what stays on it whatever it does: the cap, the fear, the thumb. */
    private fun tell(f: Figure, c: Climber, won: Boolean) {
        val n = c.id; f.bandage = if (n == Figure.FITZ) tales.patient.bandage else 0f; f.hand = null; f.handBig = 1f; f.handRoll = 0f; if (n == Figure.EVAN && two.hand != null) { f.hand = two.hand; f.handBig = two.big; f.handRoll = two.roll }; f.strap = if (n == Figure.BRAM) strap.strapped else null; f.roll = if (n == Figure.DOT) strap.rolled else null; f.pencil = if (n == Figure.ADA) page.pencil else null; f.ring = if (n == Figure.ADA) page.ring else null; f.front = if (n == Figure.DOT) first.front else null; f.light = if (n == Figure.DOT) first.lamp else null; f.lit = if (n < Tales.N) first.lit[n] else 0f; f.knot = if (n < Tales.N) knot.knot else null; f.high = if (n == Figure.EVAN) knot.high else null; f.shut = n == Figure.EVAN && knot.shut; f.thumb = false; f.dread = false; f.wild = false; f.slips = tales.slips; f.softly = false; f.flees = false; f.cap = 0; if (n >= Tales.N) return; val t = tales
        if (t.wearer == n) if (t.air < 0f) f.cap = 1 else { f.cap = 2; f.capX = t.cap[0]; f.capY = t.cap[1]; f.capZ = t.cap[2]; f.capSpin = t.spin }
        if (t.offX[n] != 0f || t.offZ[n] != 0f || t.offY[n] != 0f) { f.shift(t.offX[n], t.offY[n], t.offZ[n]); f.walked += t.walked[n] }
        if (won) return
        f.dread = t.dread[n] && !(f.high ?: f.worn.high); f.thumb = t.thumb[n]; val ice = under(c); f.softly = c.state == ClimberState.Walk && ice in 0.01f..0.30f; f.flees = c.state == ClimberState.Walk && ice > 0.30f && ice <= 1f; if (c.state == ClimberState.Freeze) { f.faceX = eyeX - c.at.x; f.faceZ = eyeZ - c.at.z }
        if (t.relief[n] > 0f && !f.windy && f.crack <= 0f && (c.state == ClimberState.Wait || c.state == ClimberState.Walk || c.state == ClimberState.Cheer)) { f.cheer = 1f; f.wave = 0f; f.wild = true; f.faceX = eyeX - c.at.x; f.faceZ = eyeZ - c.at.z } // to the player, and no small thank-you wave before his face now
        if (t.turned[n]) { f.faceX = t.faceX[n]; f.faceZ = t.faceZ[n] }
        if (t.wearer == n && t.caught < 0.9f && (c.state == ClimberState.Wait || c.state == ClimberState.Walk)) f.cheer = 1f
        if (!t.on[n]) return
        f.state = ClimberState.Wait; f.cheer = 0f; f.wave = if (t.hail[n]) 1f else 0f; f.pointing = null; f.gazing = null; f.watch = null; f.windy = t.pushed[n]; f.crack = 0f; f.hauling = t.hauls[n]; f.boxed = false; f.onRope = false
        f.deed = t.deed[n]; f.deedT = t.since[n]; f.deedN = t.role[n]; f.mateX = t.aimX[n]; f.mateZ = t.aimZ[n]
    }
    /** Those on the player's hand: from where the rules, or the summit's scene, have them. */
    private fun ride(run: Run, dt: Float, ex: Float, ey: Float, ez: Float) {
        val fin = finale; val scene = fin != null && onPalm; val all = run.climbers
        for (i in all.indices) { val c = all[i]; val n = c.id; if (n >= Aloft.N) continue; val s = scene && !fin!!.broken; baseX[n] = if (s) fin!!.x[n] else c.at.x; baseZ[n] = if (s) fin!!.z[n] else c.at.z }
        // The scene of the last expedition stays for as long as the player likes: after its first seconds a face near by is greeted, then they go on with their tea.
        aloft.step(run, dt, ex, ey, ez, player, baseX, baseZ, run.result != null, scene && (fin!!.over > 0f || fin.scene == 8 && fin.t > 4f), if (scene) Finale.ON_PALM else 1f)
    }
    /**
     * Down from a fall or a flight ([Climber.landed]): exactly where the rules say, whatever story had them elsewhere, along the slope there. The furrow in the snow is there only on what the
     * mountain itself stands on, and runs back toward its foot, for between the two there is ground: not on a ledge, not on the room's floor, not on a cloud.
     */
    private fun comesDown(run: Run, f: Figure, c: Climber) {
        if (c.id >= sat.size) return; val falls = f.state == ClimberState.Fall || f.state == ClimberState.Fly
        if (c.landed <= 0f || !falls) { if (c.state != ClimberState.Tent) sat[c.id] = false; return }
        f.place(c.at.x, c.at.y, c.at.z); if (sat[c.id]) return; sat[c.id] = true
        f.groundX = 0f; f.groundY = 1f; f.groundZ = 0f; f.trail = Float.NaN; val p = c.at; val d = ground; var rock = false
        if (d != null && abs(d(p)) < TOUCHES) {
            val x = d(P3(p.x + FEEL, p.y, p.z)) - d(P3(p.x - FEEL, p.y, p.z)); val y = d(P3(p.x, p.y + FEEL, p.z)) - d(P3(p.x, p.y - FEEL, p.z)); val z = d(P3(p.x, p.y, p.z + FEEL)) - d(P3(p.x, p.y, p.z - FEEL)); val l = kotlin.math.sqrt(x * x + y * y + z * z)
            if (l > 1e-6f && y > UPRIGHT * l) { f.groundX = x / l; f.groundY = y / l; f.groundZ = z / l; rock = f.groundY < FLAT }
        }
        val foot = run.level?.foot ?: return; val x = foot.x - p.x; val z = foot.z - p.z
        if (!rock && abs(p.y - foot.y) < TOUCHES && x * x + z * z > FURROW * FURROW) f.trail = kotlin.math.atan2(x, z)
    }
    private fun carried(f: Figure, c: Climber) {
        val n = c.id; if (n >= Aloft.N) return; f.tight = false; if (!aloft.on[n]) return
        // Exactly on the hand, however fast it goes: a glide of their own would have them trail behind it.
        f.tight = c.clock > 0.45f || aloft.busy[n]; f.walked += aloft.walked[n]; if (!aloft.busy[n]) return
        f.state = ClimberState.Wait; f.cheer = 0f; f.wave = if (aloft.wave[n]) 1f else 0f; f.place(baseX[n] + aloft.offX[n], c.at.y + aloft.offY[n], baseZ[n] + aloft.offZ[n]); f.faceX = aloft.faceX[n]; f.faceZ = aloft.faceZ[n]
        f.deed = aloft.deed[n]; f.deedT = aloft.since[n]; f.deedN = aloft.role[n]; f.pointing = null; f.watch = null; f.windy = false; if (aloft.look[n]) f.gazing = aloft.eye
    }
    /** A fingertip near one of them, a look that rests on one: only while nobody is in need and nothing goes on. */
    private fun greet(run: Run, dt: Float, ex: Float, ey: Float, ez: Float) {
        val all = run.climbers; val fin = finale; val b = run.basket; val palm = run.palm
        notice.names(dt, player, figures, if (palm != null && !palm.wooden && palm.aboard > 0) palm.hand else -1, ex, ey, ez)
        var calm = run.phase != Phase.Camp && run.gust.stage == GustStage.None && run.gustIn > 1f && run.still <= 0f && run.pull == null && !(b != null && b.held) && lean.force < 0.1f && (run.result == null || fin != null && (fin.over > 0f || fin.scene == 8 && fin.t > 4f))
        for (i in all.indices) when (all[i].state) { ClimberState.Crouch, ClimberState.Dangle, ClimberState.Held, ClimberState.Fall, ClimberState.Fly, ClimberState.Freeze -> calm = false; else -> {} }
        for (i in run.anchors.indices) if (run.anchors[i].crack > 0f) calm = false
        if (!calm) { notice.drop(); return }
        idle.fill(false); val rides = aloft.mode == Aboard.None || aloft.mode == Aboard.Ride || aloft.mode == Aboard.Greet
        for (i in all.indices) { val c = all[i]; val n = c.id; if (n >= Notice.N) continue
            idle[n] = !(n < Tales.N && (tales.on[n] || tales.relief[n] > 0f)) && c.rope < 0 && n != helper && n != helped && c.cheer <= 0f && c.wave <= 0f && (c.state == ClimberState.Wait && hint.who != n || c.state == ClimberState.Ride && rides && aloft.on[n] && aloft.deed[n] != Deed.Over) }
        notice.step(dt, player, idle, figures, if (palm != null && !palm.wooden && palm.aboard > 0) palm.hand else -1, ex, ey, ez)
    }
    /** Hands [f] its part in that. */
    private fun answer(f: Figure, n: Int) {
        val m = notice; val t = m.tip
        if (m.who == n && t != null) {
            f.gazing = t; f.pointing = null; f.wave = 0f; f.faceX = t.x - f.x; f.faceZ = t.z - f.z; if (m.reach) f.touch = t
            if (f.state == ClimberState.Ride) f.state = ClimberState.Wait
            f.deed = if (m.met >= 0f) Deed.Five else null; f.deedT = m.met
        } else if (m.waver == n) { f.deed = null; f.pointing = null; f.wave = 1f; f.gazing = aloftEye(); f.faceX = eyeX - f.x; f.faceZ = eyeZ - f.z }
    }
    private fun aloftEye(): P3 { val e = seen; return if (e == null || abs(e.x - eyeX) + abs(e.z - eyeZ) + abs(e.y - eyeH) > 0.005f) P3(eyeX, eyeH, eyeZ).also { seen = it } else e }
    private var seen: P3? = null; private var eyeH = 0f
    /** Who has nothing to do, what they do about it, and whether somebody points. */
    private fun idle(run: Run, dt: Float, eyeX: Float, eyeZ: Float) {
        this.eyeX = eyeX; this.eyeZ = eyeZ; val p = pastime; val all = run.climbers; val hover = run.hover; p.free.fill(false); var to: P3? = null
        for (i in all.indices) {
            val c = all[i]; val n = c.id; if (n >= Pastime.N) continue
            val moved = n < Tales.N; p.x[n] = c.at.x + (if (moved) tales.offX[n] else 0f); p.y[n] = c.at.y; p.z[n] = c.at.z + (if (moved) tales.offZ[n] else 0f)
            val f = figures.getOrNull(n) ?: continue
            p.free[n] = !(n < Tales.N && tales.on[n]) && c.state == ClimberState.Wait && c.rope < 0 && c.walked == strides[n] && c.cheer <= 0f && c.wave <= 0f && c.gazing == null && n != helper && n != helped &&
                !f.windy && !f.hauling && f.crack <= 0f && !(hover != null && hover.target == Target.Climber && hover.id == n)
            strides[n] = c.walked; if (to == null) to = c.pointing
            // The camp's first seconds: out of the tent's door, one after the other.
            if (run.phase == Phase.Camp && !(c.id == Figure.FITZ && run.level?.id == 7) && c.state == ClimberState.Wait && f.state == ClimberState.Tent) door(run, c)
        }
        // By the ghost hand's end if it plays: that is where the rope has to go. Else what the rules have them point at.
        val cue = run.cue; if (cue != null && cue.kind == CueKind.GhostHand && cue.to != null) to = cue.to else if (cue != null && cue.kind == CueKind.Rope) to = cue.at
        // Only an open palm helps: whoever pointed at the ledge now would ask for a rope. They ask for the hand instead ([Plea]).
        if (cue != null && cue.flat || tales.plea.on) to = null
        val quiet = run.pull == null && run.result == null && run.phase != Phase.Camp && run.phase != Phase.Done && run.still <= 0f
        if (hint.step(dt, quiet && to != null, p) && to != null) place = to
        p.step(dt, eyeX, eyeZ, quiet && hint.who < 0)
    }
    private fun door(run: Run, c: Climber) {
        val a = run.anchors.firstOrNull() ?: return; val o = run.level?.ledges?.firstOrNull { it.key == a.key }?.out ?: return
        val l = kotlin.math.sqrt(o.x * o.x + o.z * o.z); if (l < 0.01f) return
        val s = o.x / l; val k = o.z / l; pastime.enter(c.id, a.at.x + k * DOOR_U + s * DOOR_V - c.at.x, a.at.z - s * DOOR_U + k * DOOR_V - c.at.z, run.level?.id == 1 && (c.id == Figure.ADA || c.id == Figure.BRAM) || run.level?.id == 7 && c.id == Figure.ADA)
    }
    /** Hands [f] its part while Hob is found, and the way back after it. */
    private fun meet(f: Figure, c: Climber, eyeX: Float, eyeZ: Float) {
        val n = c.id; if (n >= Meeting.N) return; val m = meeting; f.walked += m.walked[n]
        if (!m.inIt[n]) { if (m.offX[n] != 0f || m.offZ[n] != 0f) f.place(c.at.x + m.offX[n], c.at.y, c.at.z + m.offZ[n]); return }
        // The rules' own cheer for a goal reached would hide it.
        f.state = ClimberState.Wait; f.cheer = 0f; f.wave = 0f; f.pointing = null; f.watch = null; f.gazing = null; f.deed = m.deed[n]; f.deedT = if (f.deed == Deed.Sight) m.since[n] else m.clock; f.deedN = m.role[n]; f.mateX = m.x; f.mateZ = m.z
        if (f.deed == Deed.Lost) { f.place(m.x, m.y, m.z); f.faceX = eyeX - m.x; f.faceZ = eyeZ - m.z; return }
        // At him, and so far round that the player sees the face.
        val x = c.at.x + m.offX[n]; val z = c.at.z + m.offZ[n]; f.place(x, c.at.y, z); val ex = eyeX - x; val ez = eyeZ - z; val e = kotlin.math.sqrt(ex * ex + ez * ez).coerceAtLeast(0.01f); val hx = m.x - x; val hz = m.z - z; val h = kotlin.math.sqrt(hx * hx + hz * hz).coerceAtLeast(0.001f)
        f.faceX = ex / e + 0.8f * hx / h; f.faceZ = ez / e + 0.8f * hz / h
    }
    /** Before the rules have him: Hob, on his feet by the basket, and nobody can miss him. */
    private fun hails(f: Figure, fade: Float, eyeX: Float, eyeZ: Float) {
        val m = meeting; f.state = ClimberState.Wait; f.cheer = 0f; f.wave = 0f; f.windy = false; f.fade = fade; f.steady = 1f; f.big = m.sizeHob; f.place(m.x, m.y, m.z); f.faceX = eyeX - m.x; f.faceZ = eyeZ - m.z; f.deed = Deed.Hail; f.deedT = m.hail; f.deedN = 0
    }
    /** Hands [f] what [Pastime] and [Hint] say of climber [n]. */
    private fun spend(f: Figure, n: Int) {
        f.pointing = null; f.watch = null; f.deed = null; if (n >= Pastime.N) return
        val p = pastime; f.walked += p.walked[n]
        if (hint.who == n) { f.pointing = place; open(f, n) } else if (f.state == ClimberState.Wait && hint.follows(n)) f.watch = place
        if (f.state != ClimberState.Wait) return
        if (p.offX[n] != 0f || p.offZ[n] != 0f) f.place(p.x[n] + p.offX[n], p.y[n], p.z[n] + p.offZ[n])
        if (p.turned[n]) { f.faceX = p.faceX[n]; f.faceZ = p.faceZ[n] }
        if (p.hello[n]) f.wave = 1f
        val d = p.deed[n] ?: return; val t = p.since[n]; if (t < 0f || t > d.long) return
        f.deed = d; f.deedT = t; if (d == Deed.Goggles && f.watch == null && t in 1f..2.9f) f.watch = place
        val m = p.mate[n]; if (m >= 0) { f.mateX = p.x[m] + p.offX[m]; f.mateZ = p.z[m] + p.offZ[m] }
    }
    private val trod = FloatArray(Finale.N)
    /** Nobody who only stands there shows the player the back, whatever the rules have them face: turned round as far as it takes to see the face. Not whoever walks, plays something or gives a hand. */
    private fun showFace(f: Figure, busy: Boolean) {
        if (f.id >= trod.size) return; val walks = f.walked != trod[f.id]; trod[f.id] = f.walked
        if (walks || busy || f.deed != null || f.hauling || f.pointing != null || f.state != ClimberState.Wait && f.state != ClimberState.Cheer) return
        val ex = eyeX - f.x; val ez = eyeZ - f.z; val e = kotlin.math.sqrt(ex * ex + ez * ez); val l = kotlin.math.sqrt(f.faceX * f.faceX + f.faceZ * f.faceZ); if (e < 0.02f || l < 1e-4f) return
        val x = ex / e; val z = ez / e; if ((f.faceX * x + f.faceZ * z) / l > ASIDE_COS) return; val s = if (f.faceX * z - f.faceZ * x > 0f) ASIDE_SIN else -ASIDE_SIN; f.faceX = x * ASIDE_COS + z * s; f.faceZ = z * ASIDE_COS - x * s
    }
    /** Whoever points stands half turned to the player: the arm is seen from the side, and the face now and then. */
    private fun open(f: Figure, n: Int) {
        val to = place ?: return; val p = pastime
        val ax = to.x - p.x[n]; val az = to.z - p.z[n]; val bx = eyeX - p.x[n]; val bz = eyeZ - p.z[n]; val a = kotlin.math.sqrt(ax * ax + az * az).coerceAtLeast(0.01f); val b = kotlin.math.sqrt(bx * bx + bz * bz).coerceAtLeast(0.01f)
        val x = ax / a + 1.2f * bx / b; val z = az / a + 1.2f * bz / b; if (x * x + z * z > 0.02f) { f.faceX = x; f.faceZ = z }
    }
    /** Something of the mountain's wants them in this very frame. */
    private fun stop(f: Figure, c: Climber) { if (finale != null) { if (f.windy || f.crack > 0f) f.deed = null; return }; if (f.deed == null && !pastime.busy(c.id)) return; pastime.drop(c.id); f.deed = null; f.faceX = c.facing.x; f.faceZ = c.facing.z; f.place(c.at.x, c.at.y, c.at.z) }

    /** The summit's cheer after the first one: it runs along the row from the player's left to the right, each starting a little after the one beside them. */
    private fun turn(all: List<Climber>, c: Climber, wx: Float, wz: Float, eyeX: Float, eyeZ: Float): Boolean {
        var before = 0; for (i in all.indices) { val o = all[i]; if (o !== c && -wz * (o.at.x - eyeX) + wx * (o.at.z - eyeZ) < 0f) before++ }
        val fin = finale; val t = (if (fin != null) fin.over - 0.3f else if (waits) -1f else party - FIRST) - before * AFTER; if (t < 0f) return false
        return (if (t < LONG) t % ROUND else (t - LONG) % (ROUND * 2f)) < CHEER
    }

    // ---- the summit's scene

    /** Settles where the find will be: where nobody waits, and as near to the player as its ledge allows. */
    private fun spot(run: Run, eyeX: Float, eyeZ: Float) {
        val find = run.level?.find ?: return; for (i in run.anchors.indices) { val a = run.anchors[i]; if (a.key != find.ledge) continue
            spotted = true
            // Beside a basket, which stands before the middle, it is an end anyhow.
            val basket = run.level?.haul?.bottom == find.ledge; val w = out(run, a); val x = eyeX - a.at.x; val z = eyeZ - a.at.z; val aside = (x * kotlin.math.cos(w) - z * kotlin.math.sin(w)) / kotlin.math.sqrt(x * x + z * z).coerceAtLeast(1e-3f)
            if (abs(aside) > Finale.ASIDE || basket) { findU = (if (aside > 0f) Finale.END_U else -Finale.END_U) * 0.001f; findV = Finale.END_V * 0.001f }; return }
    }
    /** The way a ledge looks out, as view/PeakLive.yawOf has it. */
    private fun out(run: Run, a: com.jamesashley.expedition.sim.Anchor): Float {
        val l = run.level?.ledges; if (l != null) for (i in l.indices) if (l[i].key == a.key) return kotlin.math.atan2(l[i].out.x, l[i].out.z)
        return kotlin.math.atan2(a.normal.x, a.normal.z)
    }
    /** The result is there and a scene will come, but has not begun. */
    private var waits = false
    /** The summit is won: as soon as all of them stand there the arrival begins, and then the scene; what goes on then, frame by frame, and what ends it. */
    private fun end(run: Run, won: com.jamesashley.expedition.sim.Result, dt: Float, eyeX: Float, eyeZ: Float) {
        val level = run.level; val all = run.climbers; val palm = run.palm; val f = finale
        if (f == null) {
            waits = level != null && party < GIVE_UP; if (!waits || party < SCENE) return
            var n = 0; var x = 0f; var y = 0f; var z = 0f; var ride = false
            for (i in all.indices) { val c = all[i]; if (!won.there.getOrElse(c.id) { false }) continue
                if (!((c.state == ClimberState.Wait || c.state == ClimberState.Cheer) && c.rope < 0 || c.state == ClimberState.Ride && palm != null)) return
                n++; x += c.at.x; y += c.at.y; z += c.at.z; if (c.state == ClimberState.Ride) ride = true }
            if (n == 0) return
            x /= n; y /= n; z /= n; var w = kotlin.math.atan2(eyeX - x, eyeZ - z)
            if (ride && palm != null) { x = palm.at.x; y = palm.at.y; z = palm.at.z }
            else { var best: com.jamesashley.expedition.sim.Anchor? = null; var least = ON_IT; for (i in run.anchors.indices) { val a = run.anchors[i]; val d = a.at.to(P3(x, y, z)); if (d < least) { least = d; best = a } }; if (best == null) return; x = best.at.x; y = best.at.y; z = best.at.z; w = out(run, best) }
            val there = BooleanArray(Finale.N); val ax = FloatArray(Finale.N); val az = FloatArray(Finale.N); for (c in all) if (c.id < Finale.N && won.there.getOrElse(c.id) { false }) { there[c.id] = true; val f0 = figures.getOrNull(c.id); ax[c.id] = f0?.x ?: c.at.x; az[c.id] = f0?.z ?: c.at.z }
            onPalm = ride; midX = x; midY = y; midZ = z; finale = Finale(Finale.sceneOf(level!!.id, level.seed, won.seconds, n), there, x, y, z, w, ax, az, eyeX, eyeZ, if (ride) Finale.ON_PALM else Finale.BIG, findU * 1000f, findV * 1000f, ride); return
        }
        // Set down again, or called away: over. Whoever leads holds their hat: over too, for the find would hang in the air.
        for (i in all.indices) { val c = all[i]; if (won.there.getOrElse(c.id) { false } && (if (onPalm) c.state != ClimberState.Ride else c.state != ClimberState.Wait && c.state != ClimberState.Cheer) || c.id == f.lead && !onPalm && lean.on(c.at) > 0.2f) f.stop() }
        if (onPalm && palm != null) { midX = palm.at.x; midY = palm.at.y; midZ = palm.at.z }
        f.step(dt, eyeX, eyeZ, midX, midY, midZ)
    }
    private var onPalm = false; private var midX = 0f; private var midY = 0f; private var midZ = 0f
    /** On a palm that is still at the end of it all they stand and cheer as on a ledge. */
    private fun sits(f: Figure, c: Climber) { f.state = ClimberState.Wait; if (party < SCENE + Finale.LEAD && c.cheer <= 0f) f.cheer = 1f }
    /** Hands [f] its part in the scene. */
    private fun play(s: Finale, f: Figure, c: Climber) {
        val n = c.id; if (n >= Finale.N || onPalm && c.state != ClimberState.Ride) return
        if (f.state == ClimberState.Cheer) f.state = ClimberState.Wait
        if (f.state != ClimberState.Wait) return
        // The rules' own cheer goes on into the scene: here it ends when the parts begin.
        if (!s.broken && s.over == 0f) f.cheer = if (s.cheers(n)) 1f else 0f
        f.place(s.x[n], c.at.y + s.y[n], s.z[n]); if (s.y[n] > 0f || s.stacked(n)) f.tight = true; f.walked = c.walked + pastime.walked[n] + s.walked[n]
        f.faceX = s.faceX[n]; f.faceZ = s.faceZ[n]; f.deed = if (s.t > 0f) s.deed[n] else null; f.deedT = s.t; f.deedN = s.role[n]; f.mateX = s.aimX[n]; f.mateZ = s.aimZ[n]
        val d = f.deed; if (n != s.lead && s.held.on && s.over == 0f && (d == Deed.Marvel || d == Deed.Clap || d == Deed.Bow && s.scene == 4)) f.watch = s.sight
    }

    /** How far the ice under them has gone, 0 on anything else. */
    private fun crack(run: Run, c: Climber): Float = if (c.state != ClimberState.Wait) 0f else under(c)
    private var ledges: List<com.jamesashley.expedition.sim.Anchor> = emptyList()
    private fun under(c: Climber): Float {
        val l = ledges; for (i in l.indices) { val a = l[i]; if (a.crack <= 0f || kotlin.math.abs(a.at.y - c.at.y) > 0.02f) continue
            val x = a.at.x - c.at.x; val z = a.at.z - c.at.z; if (x * x + z * z < ON_IT * ON_IT) return a.crack }
        return 0f
    }

    /** The player pulls, and they stand on the ledge the basket goes to, right under its pulley. */
    private fun pulls(b: Basket, c: Climber): Boolean {
        if (!b.held || b.up >= 1f || c.state != ClimberState.Wait) return false
        val x = b.pulley.x - c.at.x; val y = b.pulley.y - c.at.y; val z = b.pulley.z - c.at.z
        return y in 0.05f..0.20f && x * x + z * z < BY_IT * BY_IT
    }

    /** Whom they look at when nothing else goes on: who hangs or tugs, else the one next to them, a head's height up. */
    private fun friend(all: List<Climber>, c: Climber): P3? {
        var best: Climber? = null; var least = 0.35f
        for (i in all.indices) { val o = all[i]; if (o === c || o.state == ClimberState.Tent) continue
            val d = c.at.to(o.at) * (if (o.state == ClimberState.Dangle || o.state == ClimberState.Tug || o.state == ClimberState.Zip) 0.3f else 1f); if (d < least) { least = d; best = o } }
        return best?.at
    }

    /** A climber close to the end of a rope that goes up is given a hand by whoever stands nearest up there. */
    private fun hand(all: List<Climber>) {
        var up: Climber? = null; var on: Climber? = null; var least = REACH
        for (i in all.indices) { val c = all[i]; if (c.state != ClimberState.Walk || c.rope < 0 || c.slope < STEEP) continue
            for (j in all.indices) { val o = all[j]; if (o.state != ClimberState.Wait || o.rope >= 0) continue
                val d = c.at.to(o.at); val rise = o.at.y - c.at.y; val dx = o.at.x - c.at.x; val dz = o.at.z - c.at.z
                // Up there, ahead of them, and near.
                if (d < least && rise > 0.002f && dx * c.facing.x + dz * c.facing.z > 0f) { least = d; up = c; on = o } } }
        if (up == null || on == null) { helper = -1; helped = -1; meet = null; return }
        helper = on.id; helped = up.id
        val a = up.at; val b = on.at; val o = meet; val x = (a.x + b.x) / 2f; val y = (a.y + b.y) / 2f + 0.010f; val z = (a.z + b.z) / 2f
        if (o == null || abs(o.x - x) + abs(o.y - y) + abs(o.z - z) > 0.0008f) meet = P3(x, y, z)
    }

    private companion object {
        /** A landing: as good as on the ground, metres; how far to each side the slope is felt; less upright than this is no ground to lie along; nearly level; no furrow so near the foot. */
        private const val TOUCHES = 0.004f; private const val FEEL = 0.004f; private const val UPRIGHT = 0.6f; private const val FLAT = 0.97f; private const val FURROW = 0.012f
        /** As far aside as somebody who waits looks past the player: 50 degrees. */
        private const val ASIDE_COS = 0.643f; private const val ASIDE_SIN = 0.766f
        /** How near a hand is given, m, and from which slope on. */
        const val BREEZE = 0.15f
        const val REACH = 0.036f * Figure.MAN; const val STEEP = 0.3f
        /** The tent's door on the camp's ledge, to the right of its middle and out from the face, m: PeakView.TENT_U, TENT_V and half the tent. */
        const val DOOR_U = -0.040f; const val DOOR_V = 0.004f
        /** The summit, seconds: the first round, how much later the next in the row starts, a round, how long each cheers; after LONG of it half as often, for whoever reads the card. */
        const val FIRST = 2.8f; const val AFTER = 0.24f; const val ROUND = 5f; const val CHEER = 1.9f; const val LONG = 30f
        /** As far from the middle of a ledge as anyone stands; as far from under the pulley as they help, m. */
        const val ON_IT = 0.075f
        /** Seconds after the result: the scene begins; if they are not all there by then it is left out. */
        const val SCENE = 0.05f; const val GIVE_UP = 8f
        private val LIES = Held()
         const val BY_IT = 0.17f
    }
}
