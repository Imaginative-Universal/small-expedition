package com.jamesashley.expedition.kit

import android.app.ActivityManager
import android.content.Context
import android.os.Process
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jamesashley.expedition.kit.audio.Sfx
import com.jamesashley.expedition.kit.platform.Hands
import com.jamesashley.expedition.kit.platform.Head
import com.jamesashley.expedition.kit.platform.Walls
import com.jamesashley.expedition.kit.scene.PARKED
import com.jamesashley.expedition.kit.scene.move
import com.jamesashley.expedition.kit.scene.place
import com.jamesashley.expedition.kit.scene.readLaunchHead
import com.jamesashley.expedition.kit.scene.yawQuat
import com.jamesashley.expedition.kit.ui.Heading
import com.jamesashley.expedition.kit.ui.Ink
import com.jamesashley.expedition.kit.ui.KitTheme
import com.jamesashley.expedition.kit.ui.Plate
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.dsl.DefaultStage
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialDragGesture
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import com.pico.spatial.ui.platform.LengthUnit
import com.pico.spatial.ui.platform.LocalPhysicalLengthConverter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** A flat SpatialUI panel the scene shows: [id], its size in dp (keep [hDp] at or under 700), and its content. */
class Panel(val id: String, val wDp: Int, val hDp: Int?, val content: @Composable () -> Unit)

/** English or Chinese, by the menu's language setting. */
fun t(en: String, zh: String) = if (Kit.chinese) zh else en

/**
 * One scene. The host builds the Stage, anchors [SceneContext.root] under the player's head at launch (origin on
 * the floor below the eye, -z ahead), and calls [build] once, then [update] every frame. Input arrives through
 * [tap] and the drag calls (gaze-and-pinch or a mouse on the emulator) and [hand] (the direct pinch, headset only).
 */
abstract class FuiScene {
    /** Log tag and the title on the menu. */
    abstract val title: String
    open val titleZh: String get() = title
    open val palette = com.jamesashley.expedition.kit.ui.Palette()
    /** The scene's own panels. The host adds the menu's two. */
    open val panels: List<Panel> = emptyList()
    lateinit var ctx: SceneContext

    /** Makes the scene. Runs on the main thread: put a `delay(30)` between heavy parts so the frame is not held. */
    open suspend fun build() {}
    open fun update(dt: Float) {}
    /** A tap (pinch and release) on [e]. True if taken. */
    open fun tap(e: Entity): Boolean = false
    /** A drag began on [e]. True to receive [dragBy] and [dragEnd]. */
    open fun dragStart(e: Entity): Boolean = false
    /** The drag moved by [d] metres in the root's frame. */
    open fun dragBy(d: Vector3) {}
    open fun dragEnd() {}
    /**
     * A hand's pinch this frame (0 left, 1 right), in the root's frame; null when that hand is not tracked. Called
     * every frame for both hands. [SceneContext.tips] has the index fingertips.
     */
    open fun hand(i: Int, p: Hands.Pinch?) {}
    /** Called each frame instead of waiting for input when the `autoplay` flag file is present. */
    open fun autoplay(t: Float, dt: Float) {}
    /** The menu opened: update, hand and autoplay stop until it closes. Let go of anything held. */
    open fun paused() {}
    /** The scene is about to be thrown away (restart or quit). */
    open fun dispose() {}
}

/** What a scene can reach: the root, the head and hands, sounds, panels, the room scan, flags. */
class SceneContext(val context: Context, val root: Entity, val sfx: Sfx, val walls: Walls, internal val panelOf: (String) -> Entity?) {
    /** The host's coroutine scope (main thread), for work a scene starts after build(), such as a chapter's build. */
    lateinit var scope: kotlinx.coroutines.CoroutineScope
    /** Eye height above the root's origin at launch, metres. */
    var eyeHeight = 1.6f
    /** The eye this frame, root frame. */
    var eye = Vector3(0f, 1.6f, 0f)
    /** Unit gaze (eyes when tracked, else the face) this frame, root frame. */
    var look = Vector3(0f, 0f, -1f)
    /** Unit direction the face points (never the eyes) this frame, root frame. */
    var face = Vector3(0f, 0f, -1f)
    /** Heading of the face, radians, 0 = -z. */
    var yaw = 0f
    /** The floor's height in the root's frame (the scan's floor when found, else 0). */
    var floor = 0f
    /** Seconds since the scene was built. */
    var time = 0f
    /** Metres per panel dp. */
    var mPerDp = 0.0008f
    /** Index fingertips (left, right), root frame; null: not tracked. */
    val tips: Array<Vector3?> = arrayOf(null, null)
    /** Whether hand data has arrived at all (false on the emulator). */
    var handsLive = false
    /** Set true in build() to get every hand joint each frame in [jointPos]/[jointRot] (see Hands.jointPos). */
    var skeleton = false
    /** Hand joints, root frame, Hands.JOINTS a hand (left first), by HandJoint.Index.ordinal; filled when [skeleton]. */
    var jointPos: Array<Vector3?> = arrayOfNulls(52)
    var jointRot: Array<Quat?> = arrayOfNulls(52)
    /**
     * What each hand is doing (0 left, 1 right): curls, pinches, fist, flat, palm normal, twist, velocity. Read from
     * [jointPos] every frame when [skeleton] is on or a hand is faked. See platform/HandRig.kt.
     */
    val poses = arrayOf(com.jamesashley.expedition.kit.platform.HandPose(true), com.jamesashley.expedition.kit.platform.HandPose(false))
    /**
     * Set a hand's [com.jamesashley.expedition.kit.platform.FakePose] to drive that hand synthetically (the emulator has no
     * hands): the kit writes its joints into [jointPos], its index tip into [tips], and calls [FuiScene.hand] with a
     * pinch made from it, so the scene runs one code path. Null: the hand comes from the tracker. Set it in autoplay().
     */
    val fake: Array<com.jamesashley.expedition.kit.platform.FakePose?> = arrayOf(null, null)
    /** True while either hand is faked this frame. */
    var faking = false
        internal set
    /**
     * Set this to a direction (root frame) to drive the gaze synthetically: the host puts it in [look] on the next frame,
     * after the head is read, as if the eyes had looked there. Set it every frame in autoplay(): the emulator reports eyes
     * but its gaze is fixed straight ahead. Null: the real gaze.
     */
    var fakeLook: Vector3? = null
    /** Whether [look] is the real eyes this frame (else the head's forward line). */
    var lookFromEyes = false
        internal set
    var autoplay = false
        internal set
    /** Ends the app, as the menu's Quit does (without asking). */
    var quit: () -> Unit = {}
        internal set

    /** The panel entity [id] (null until the attachments are made). */
    fun panel(id: String): Entity? = panelOf(id)

    /** Shows panel [id] at [at] (root frame) turned to face the player, or hides it when [at] is null. */
    fun show(id: String, at: Vector3?, scale: Float = 1f) {
        if (at == null) placed.remove(id) else placed[id] = at to scale
        put(id)
    }

    private val placed = HashMap<String, Pair<Vector3, Float>>()
    private fun put(id: String) {
        val e = panelOf(id) ?: return
        val p = placed[id]
        if (p == null || (away && !id.startsWith("kit."))) e.move(PARKED) else e.move(p.first, facing(p.first), p.second)
    }
    /** While the menu is open the scene's own panels stand aside, so none covers it. */
    internal var away = false
        set(v) { if (field != v) { field = v; placed.keys.toList().forEach(::put) } }

    /** The rotation that turns a panel or display at [at] to face the eye (yaw only). */
    fun facing(at: Vector3): Quat = yawQuat(atan2(eye.x - at.x, eye.z - at.z))

    /** A point [dist] metres ahead of where the player faced at launch, at height [y]. */
    fun ahead(dist: Float, y: Float = eyeHeight, side: Float = 0f) = Vector3(side, y, -dist)

    /** Whether the flag file [name] is in the app's external files dir (adb shell touch …/files/<name>). */
    fun flag(name: String): Boolean = File(context.getExternalFilesDir(null), name).exists()
}

/** The Stage: one app per scene; [make] builds a fresh scene (again on restart). */
fun fuiApp(scope: SpatialAppScope, make: () -> FuiScene) {
    with(scope) {
        DefaultStage {
            key(Kit.generation) { Host(make) }
        }
    }
}

private const val MENU_BTN = "kit.menubtn"
private const val MENU = "kit.menu"

/** How far ahead of the face the menu opens, m: nearer than anything of the game, or that would stick through it. */
const val MENU_AHEAD = 0.46f
/** The menu's size there: as large to the eye as 0.8 at 0.62 m, where a ledge at 0.56 m came through it. */
const val MENU_SCALE = 0.6f
/**
 * How long after a launch or a Restart the bar takes no press, s. A panel's surface stands at the scene's zero point for a
 * moment before it goes to its place, and hands that are not tracked are fingertips at that point: both poke its middle,
 * and the bar's middle is Restart (10 of 37 starts on the emulator had such a poke, up to 0.9 s after the build, 2 on the bar).
 */
const val BAR_WAKES = 2f
/** After the player comes back the menu goes on following the face for this long, s: the headset may be on another head by then. */
private const val BACK_FOLLOWS = 0.6f

@Composable
private fun Host(make: () -> FuiScene) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density
    val lengths = LocalPhysicalLengthConverter.current
    val metres = { px: Float -> lengths.dpToLength((px / density).dp, LengthUnit.Meters) }
    remember { Save.open(context); Kit.chinese = false; 0 }
    val scene = remember { make() }
    Kit.TAG = scene.title.replace(" ", "")
    Ink.palette = scene.palette
    val sfx = remember { Sfx(context) }
    val walls = remember { Walls(context) }
    val head = remember { Head(context) }
    val hands = remember { Hands(context) }
    val stageYaw = remember { floatArrayOf(0f) }
    val dragging = remember { booleanArrayOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var ask by remember { mutableStateOf("") } // "restart" or "quit": asked before it is done, a pinch can land on the wrong button
    var ready by remember { mutableStateOf(false) }
    val ctxHolder = remember { arrayOfNulls<SceneContext>(1) }
    val fakeJoints = remember { arrayOfNulls<Vector3>(52) }
    val fakeClosed = remember { booleanArrayOf(false, false) }

    fun awake(name: String): Boolean {
        val t = ctxHolder[0]?.time ?: 0f
        if (t < BAR_WAKES) Log.i(Kit.TAG, "bar: '$name' pressed %.2f s after the build, ignored".format(t))
        return t >= BAR_WAKES
    }
    fun quit() {
        Log.i(Kit.TAG, "quit")
        runCatching { scene.dispose() }
        runCatching { context.getSystemService(ActivityManager::class.java)?.appTasks?.forEach { it.finishAndRemoveTask() } }
        scope.launch { delay(400); Process.killProcess(Process.myPid()) }
    }
    // Not in front (ON_PAUSE), the game holds still, and goes on by itself if that was all: the system's own questions do that.
    // Out of sight as well (ON_STOP: home, or the headset taken off), the menu is open when the player comes back.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> { Kit.away = true; Log.i(Kit.TAG, "app: not in front, the game holds") }
                Lifecycle.Event.ON_STOP -> { Log.i(Kit.TAG, "app: left"); if (!menuOpen) { ask = ""; menuOpen = true } }
                Lifecycle.Event.ON_RESUME -> { if (Kit.away) Log.i(Kit.TAG, "app: in front again" + if (menuOpen) ", menu open" else ""); Kit.away = false }
                else -> {}
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    DisposableEffect(Unit) { onDispose { runCatching { scene.dispose() }; walls.stop(); head.stop(); hands.stop(); sfx.release() } }

    fun toRoot(x: Float, y: Float, z: Float): Vector3 {
        val c = cos(stageYaw[0]); val s = sin(stageYaw[0])
        val mx = metres(x); val my = -metres(y); val mz = metres(z)
        return Vector3(c * mx - s * mz, my, s * mx + c * mz)
    }
    fun px(w: Int, h: Int) = IntSize((w * density).toInt(), (h * density).toInt())

    SpatialView(
        modifier = Modifier.fillMaxSize()
            .pointerInput(Unit) {
                detectSpatialTapGesture(context, targetedToEntity = TargetEntity.any()) { tap ->
                    if (menuOpen) return@detectSpatialTapGesture
                    val e = tap.targetEntity ?: return@detectSpatialTapGesture
                    runCatching { scene.tap(e) }.onFailure { Log.e(Kit.TAG, "tap failed", it) }
                }
            }
            .pointerInput(Unit) {
                detectSpatialDragGesture(
                    context, targetedToEntity = TargetEntity.any(),
                    onDragStart = { _, v -> val e = v.targetEntity; if (!menuOpen && e != null) dragging[0] = runCatching { scene.dragStart(e) }.getOrDefault(false) },
                    onDragEnd = { _ -> if (dragging[0]) { dragging[0] = false; scene.dragEnd() } },
                    onDragCancel = { _ -> if (dragging[0]) { dragging[0] = false; scene.dragEnd() } },
                ) { v -> if (dragging[0]) scene.dragBy(toRoot(v.dragAmount.x, v.dragAmount.y, v.dragAmount.z)) }
            },
        attachments = {
            // A scene's panels draw only once its context exists (they may read ctx while composing).
            for (p in scene.panels) AttachmentPanel(p.id, size = p.hDp?.let { px(p.wDp, it) }) { Press.Panel(p.id); KitTheme { if (ready) p.content() } }
            AttachmentPanel(MENU_BTN, size = px(640, 80)) { KitTheme { if (!menuOpen) MenuButton({ if (awake("menu")) menuOpen = true }, { if (awake("restart")) { ask = "restart"; menuOpen = true } }, { if (awake("quit")) { ask = "quit"; menuOpen = true } }) } }
            // Three panels, always composed and parked out of sight: one made or changed as it opened came up a second late.
            AttachmentPanel(MENU, size = px(560, 300)) { KitTheme { MenuPanel(scene, close = { menuOpen = false }, restart = { ask = "restart" }, quit = { ask = "quit" }) } }
            for (what in listOf("restart", "quit")) AttachmentPanel("$MENU.$what", size = px(560, 420)) {
                KitTheme {
                    AskPanel(what, no = { ask = ""; menuOpen = false }, yes = {
                        if (!menuOpen || ask != what) return@AskPanel // parked: not asked, so not answered
                        Log.i(Kit.TAG, "menu: $what")
                        if (what == "quit") quit() else { Save.reset(); Kit.generation++ }
                    })
                }
            }
        },
        initial = { content, attachments ->
            val root = Entity().apply {
                components.set(TransformComponent(Vector3(0f, 0f, 0f), Quat.identity(), Vector3(1f, 1f, 1f)))
                content.addEntity(this)
            }
            val panels = HashMap<String, Entity>()
            val ctx = SceneContext(context, root, sfx, walls) { panels[it] }
            ctxHolder[0] = ctx
            ctx.scope = scope
            ctx.quit = { quit() }
            scene.ctx = ctx
            scope.launch {
                ctx.mPerDp = lengths.dpToLength(1000.dp, LengthUnit.Meters) / 1000f
                Log.i(Kit.TAG, "panels: %.3f mm per dp".format(ctx.mPerDp * 1000f))
                val launchHead = readLaunchHead(root)
                if (launchHead != null) {
                    launchHead.eye.y.takeIf { it in 0.8f..2.2f }?.let { ctx.eyeHeight = it }
                    val at = Vector3(launchHead.eye.x, launchHead.eye.y - ctx.eyeHeight, launchHead.eye.z)
                    root.components[TransformComponent::class.java]?.apply { setPosition(at); quaternion = yawQuat(launchHead.yaw) }
                    stageYaw[0] = launchHead.yaw
                }
                ctx.eye = Vector3(0f, ctx.eyeHeight, 0f)
                for (id in scene.panels.map { it.id } + listOf(MENU_BTN, MENU, "$MENU.restart", "$MENU.quit")) {
                    attachments.entity(id)?.let { e -> root.addChild(e.place(PARKED)); panels[id] = e }
                }
                ctx.autoplay = ctx.flag("autoplay")
                walls.start()
                head.start()
                val t0 = System.nanoTime()
                runCatching { scene.build() }.onFailure { Log.e(Kit.TAG, "build failed", it) }
                ready = true // panels draw only now: they may read anything build() sets up (lateinit fields)
                Log.i(Kit.TAG, "built in %.0f ms (autoplay=${ctx.autoplay})".format((System.nanoTime() - t0) / 1e6))
                var worstGap = 0L; var slowFrames = 0; var logClock = 0f
                var updSum = 0L; var updMax = 0L; var updN = 0 // what the scene's own update costs, in ns
                var last = System.nanoTime()
                var floorFound = false
                var menuAt = Vector3(0f, 0f, 0f)
                var follow = 0f
                while (true) {
                    // Aim at the headset's 90 Hz: wait only for what the last update left of its 11 ms. (Bridge's fix: a flat
                    // delay(16) plus the work gave 48 updates a second on the headset.)
                    delay((11L - (System.nanoTime() - last) / 1_000_000L).coerceAtLeast(1L))
                    val now = System.nanoTime()
                    val dt = ((now - last) / 1e9f).coerceAtMost(0.1f)
                    val gapMs = (now - last) / 1_000_000
                    if (gapMs > worstGap) worstGap = gapMs
                    if (gapMs > 50) slowFrames++
                    last = now
                    Kit.tick++
                    ctx.time += dt
                    if (head.read(root)) {
                        head.eye?.let { ctx.eye = it }
                        head.look?.let { ctx.look = it }
                        head.face?.let { ctx.face = it }
                        ctx.lookFromEyes = head.fromEyes
                        ctx.yaw = head.yaw
                    }
                    ctx.fakeLook?.let { ctx.look = it; ctx.lookFromEyes = true } // outside the block: read can return false
                    if (!floorFound) runCatching { walls.floor(root) }.getOrNull()?.let { ctx.floor = it; floorFound = true; Log.i(Kit.TAG, "floor: %.2f".format(it)) }
                    hands.skeleton = ctx.skeleton
                    val real = hands.read(root, dt)
                    ctx.jointPos = hands.jointPos; ctx.jointRot = hands.jointRot
                    ctx.tips[0] = hands.tips[0]; ctx.tips[1] = hands.tips[1]
                    if (real.any { it != null }) ctx.handsLive = true
                    val pinches = real.toMutableList()
                    ctx.faking = ctx.fake[0] != null || ctx.fake[1] != null
                    if (ctx.faking) {
                        val n = com.jamesashley.expedition.kit.platform.Joint.N
                        for (k in 0..1) {
                            val fp = ctx.fake[k]
                            if (fp != null) com.jamesashley.expedition.kit.platform.FakeHand.write(fp, fakeJoints, k * n, k == 0)
                            else for (j in 0 until n) fakeJoints[k * n + j] = hands.jointPos[k * n + j]
                        }
                        ctx.jointPos = fakeJoints
                    }
                    if (ctx.skeleton || ctx.faking) for (k in 0..1) ctx.poses[k].update(ctx.jointPos, dt)
                    if (ctx.faking) for (k in 0..1) if (ctx.fake[k] != null) {
                        val ps = ctx.poses[k]
                        val tip = ps.indexTip; val th = ps.thumbTip
                        ctx.tips[k] = tip
                        // The real hand's hysteresis (Hands.kt), so autoplay tests the rule that ships.
                        fakeClosed[k] = if (fakeClosed[k]) ps.pinch[0] > Hands.OPENS else ps.pinch[0] > Hands.CLOSES
                        pinches[k] = if (tip == null || th == null) null else
                            Hands.Pinch(Vector3((tip.x + th.x) / 2, (tip.y + th.y) / 2, (tip.z + th.z) / 2), fakeClosed[k], fakeClosed[k] && ps.pinch[0] > 0.75f)
                    }
                    // The menu button stands low on the left, in the room (not head-locked), where the player faced at launch.
                    ctx.show(MENU_BTN, if (menuOpen) null else Vector3(-0.74f, ctx.eyeHeight - 0.55f, -0.58f))
                    // The menu opens ahead of the face, nearer than anything a game shows, and stays where it opened.
                    follow = if (Kit.away) BACK_FOLLOWS else (follow - dt).coerceAtLeast(0f)
                    if (menuOpen && (!ctx.away || follow > 0f)) menuAt = Vector3(ctx.eye.x - sin(ctx.yaw) * MENU_AHEAD, ctx.eyeHeight - 0.06f, ctx.eye.z - cos(ctx.yaw) * MENU_AHEAD)
                    for (what in listOf("", "restart", "quit")) ctx.show(if (what == "") MENU else "$MENU.$what", if (menuOpen && ask == what) menuAt else null, MENU_SCALE)
                    ctx.away = menuOpen
                    val hold = menuOpen || Kit.away
                    if (Kit.paused != hold) { if (hold) sfx.pauseAll() else sfx.resumeAll(); Log.i(Kit.TAG, if (!hold) "menu: closed, sounds go on" else if (menuOpen) "menu: open, all sounds paused" else "held: all sounds paused") } // loops would play on under the menu
                    if (hold && !Kit.paused) runCatching { scene.paused() }.onFailure { Log.e(Kit.TAG, "paused failed", it) }
                    Kit.paused = hold
                    if (!hold) {
                        runCatching {
                            for (i in 0..1) scene.hand(i, pinches[i])
                            if (ctx.autoplay) scene.autoplay(ctx.time, dt)
                            val u0 = System.nanoTime()
                            scene.update(dt)
                            val un = System.nanoTime() - u0; updSum += un; updN++; if (un > updMax) updMax = un
                        }.onFailure { Log.e(Kit.TAG, "frame failed", it) }
                    }
                    logClock += dt
                    if (logClock >= 10f) {
                        logClock = 0f
                        Log.i(Kit.TAG, "frames: worst gap $worstGap ms, $slowFrames over 50 ms in 10 s; update %.1f ms, worst %.1f, $updN times".format(updSum / 1e6 / updN.coerceAtLeast(1), updMax / 1e6))
                        worstGap = 0L; slowFrames = 0; updSum = 0L; updMax = 0L; updN = 0
                    }
                }
            }
        },
    )
}

/** Always in view, low on the left: the menu, Restart (back to first launch) and Quit; the last two ask first. */
@Composable
private fun MenuButton(open: () -> Unit, restart: () -> Unit, quit: () -> Unit) {
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        // Quit is farthest from the middle of the view and Menu nearest: looking ahead, only the bar's right end shows.
        Button(onClick = quit, modifier = Modifier.pressName("quit").width(180.dp).height(68.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Ink.TintLow, contentColor = Ink.Red),
        ) { Text("✕  " + t("Quit", "退出"), fontSize = 18.sp, fontWeight = FontWeight.Bold) }
        Button(onClick = restart, modifier = Modifier.pressName("restart").width(180.dp).height(68.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Ink.TintLow, contentColor = Ink.Text),
        ) { Text("↺  " + t("Restart", "重新开始"), fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
        Button(onClick = open, modifier = Modifier.pressName("menu").width(180.dp).height(68.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Ink.TintLow, contentColor = Ink.Cyan),
        ) { Text("≡  " + t("Menu", "菜单"), fontSize = 18.sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun MenuPanel(scene: FuiScene, close: () -> Unit, restart: () -> Unit, quit: () -> Unit) {
    Plate(Modifier.fillMaxSize(), opens = false) {
        Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically)) {
            Heading(t(scene.title, scene.titleZh).uppercase())
            Choice(t("Resume", "继续"), true, Modifier.width(480.dp)) { close() }
            // English only: this is a contest entry, judged in English (owner, 2026-12-20). No language choice.
            Row(Modifier.width(480.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Choice(t("Restart", "重新开始"), false, Modifier.weight(1f)) { restart() }
                Choice(t("Quit", "退出"), false, Modifier.weight(1f), tone = Ink.Red) { quit() }
            }
        }
    }
}

/** Before Restart or Quit is done. The safe answer is the large one. */
@Composable
private fun AskPanel(what: String, no: () -> Unit, yes: () -> Unit) {
    val quit = what == "quit"
    Plate(Modifier.fillMaxSize(), opens = false) {
        Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterVertically)) {
            Heading(if (quit) "QUIT THE GAME?" else "START AGAIN?")
            Text(if (quit) "This climb will not be kept." else "The party goes back to the camp.", fontSize = 20.sp, color = Ink.Text2)
            Choice("Keep playing", true, Modifier.width(480.dp), "$what/") { no() }
            Choice(if (quit) "Quit" else "Restart", false, Modifier.width(480.dp), "$what/", tone = Ink.Red) { yes() }
        }
    }
}

@Composable
private fun Choice(label: String, on: Boolean, modifier: Modifier = Modifier, press: String = "", tone: androidx.compose.ui.graphics.Color = Ink.Text, act: () -> Unit) {
    Button(
        onClick = act, modifier = modifier.pressName("menu/$press$label").height(68.dp),
        colors = if (on) ButtonDefaults.buttonColors(containerColor = Ink.Cyan, contentColor = Ink.Ground)
        else ButtonDefaults.buttonColors(containerColor = Ink.Raised, contentColor = tone),
    ) { Text(label, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
}
