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
import com.jamesashley.expedition.kit.platform.TipPinch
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
import com.pico.spatial.ui.foundation.gesture.data.InteractionKind
import com.pico.spatial.ui.foundation.gesture.detectSpatialPointerEvent
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import com.pico.spatial.ui.platform.LengthUnit
import com.pico.spatial.ui.platform.LocalSpatialContainerStateManager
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
    /** The game's own settings card, 560 x 480 dp: with it the menu gets a Settings button. Its `done` goes back to the menu. */
    open val settings: (@Composable (done: () -> Unit) -> Unit)? = null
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
    /**
     * Where the menu, its questions and [settings] stand (root frame), turned to the eye: asked when the menu opens, and for a moment after
     * the player comes back, while it follows the head. Null: [MENU_AHEAD] ahead of the face.
     */
    open fun menuSpot(): Vector3? = null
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
    /** Whether a hand is seen, or was in the last [HANDS_LAPSE] s: when not, the system's look-and-pinch plays ([pinch]). */
    var handsLive = false
        internal set
    /** Each hand's pinch this frame (0 left, 1 right), real or faked, as [FuiScene.hand] gets it; null: not tracked. */
    val pinches: Array<Hands.Pinch?> = arrayOf(null, null)
    /** The system's own look-and-pinch on one of [targets]. Works without hand data; autoplay drives it by its `press`, `carry` and `lift`. */
    val pinch = com.jamesashley.expedition.kit.platform.SystemPinch()
    /** Say it each frame: this hand (0 left, 1 right) is at something that can be pinched. Its pinch is then heard more readily, and learned from. */
    val atThing = BooleanArray(2)
    /** What the system's look-and-pinch can take: say them anew each frame. */
    val targets = PickTargets(root)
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
    /** A whole pose that wins over [fake], for a check that needs more than a pinching hand. Whoever sets it clears it. */
    val fakeHold: Array<com.jamesashley.expedition.kit.platform.FakePose?> = arrayOf(null, null)
    internal fun faked(k: Int) = fakeHold[k] ?: fake[k]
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
    /** Closes the menu and lets the game go on. */
    var resume: () -> Unit = {}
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

    /** Where the bar with Menu, Restart and Quit stands: low at the left, or at the right for the left-handed. */
    fun barSpot() = Vector3(if (Kit.leftHanded) 0.74f else -0.74f, eyeHeight - 0.55f, -0.58f)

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

/** Seconds without a hand after which the system's look-and-pinch takes over. */
const val HANDS_LAPSE = 3f
private const val MENU_BTN = "kit.menubtn"
private const val MENU = "kit.menu"

/** How far ahead of the face the menu opens, m: nearer than anything of the game, or that would stick through it. */
const val MENU_AHEAD = 0.46f
/** The menu's size there: as large to the eye as 0.8 at 0.62 m, where a ledge at 0.56 m came through it. */
const val MENU_SCALE = 0.6f
/** The settings card's scale and size, dp: [FuiScene.settings]. */
const val SETTINGS_SCALE = 0.75f
private const val SETTINGS_W = 560; private const val SETTINGS_H = 480
/**
 * How long after a launch or a Restart the bar takes no press, s. A panel's surface stands at the scene's zero point for a
 * moment before it goes to its place, and hands that are not tracked are fingertips at that point: both poke its middle,
 * and the bar's middle is Restart (10 of 37 starts on the emulator had such a poke, up to 0.9 s after the build, 2 on the bar).
 */
const val BAR_WAKES = 2f
/** How long after coming back the open menu takes no press, s: its surface is made anew then too, and Resume lies in its middle. */
const val MENU_WAKES = 1f
/** How long the Stage must be without the system's focus before the game holds, s. */
private const val FOCUS_GONE = 0.25f
/** Seconds without the focus after which the game comes back paused. */
private const val FOCUS_LONG = 5f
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
    /** The system's drag is on one of the scene's pick targets. */
    val pulling = remember { booleanArrayOf(false) }
    /** The system sent a pinch to the Stage since the last frame: it is in front, whatever the focus says. */
    val touched = remember { booleanArrayOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var ask by remember { mutableStateOf("") } // "restart" or "quit" (or "settings"): asked before it is done, a pinch can land on the wrong button
    var ready by remember { mutableStateOf(false) }
    val ctxHolder = remember { arrayOfNulls<SceneContext>(1) }
    val fakeJoints = remember { arrayOfNulls<Vector3>(52) }
    val fakePinch = remember { arrayOf(TipPinch(), TipPinch()) }
    /** `ctx.time` when the player last came back. */
    val backAt = remember { floatArrayOf(-9f) }
    val container = LocalSpatialContainerStateManager.current

    fun awake(name: String): Boolean {
        val t = ctxHolder[0]?.time ?: 0f
        if (t < BAR_WAKES) Log.i(Kit.TAG, "bar: '$name' pressed %.2f s after the build, ignored".format(t))
        return t >= BAR_WAKES
    }
    /** The same for the menu, just after the player came back. */
    fun menuAwake(name: String): Boolean {
        val t = (ctxHolder[0]?.time ?: 0f) - backAt[0]
        if (t < MENU_WAKES) Log.i(Kit.TAG, "menu: '$name' pressed %.2f s after coming back, ignored".format(t))
        return t >= MENU_WAKES
    }
    fun quit() {
        Log.i(Kit.TAG, "quit")
        runCatching { scene.dispose() }
        runCatching { context.getSystemService(ActivityManager::class.java)?.appTasks?.forEach { it.finishAndRemoveTask() } }
        scope.launch { delay(400); Process.killProcess(Process.myPid()) }
    }
    // Not in front (ON_PAUSE), the game holds still, and goes on by itself if that was all: the system's own questions do that.
    // Out of sight as well (ON_STOP: home, or the headset taken off), the menu is open when the player comes back.
    // With another app or one of the system's questions in front the Stage may only lose the focus, without ON_PAUSE: the
    // loop below watches for that ([SpatialContainerStateManager.isFocused], public, documented by PICO).
    val left = remember { booleanArrayOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> { left[0] = true; Kit.away = true; Log.i(Kit.TAG, "app: not in front, the game holds") }
                Lifecycle.Event.ON_STOP -> { Log.i(Kit.TAG, "app: left"); if (!menuOpen) { ask = ""; menuOpen = true } }
                Lifecycle.Event.ON_RESUME -> { if (Kit.away) Log.i(Kit.TAG, "app: in front again" + if (menuOpen) ", menu open" else ""); left[0] = false; Kit.away = false; backAt[0] = ctxHolder[0]?.time ?: 0f }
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
                    ctxHolder[0]?.let { c -> c.targets.keyOf(e)?.let { c.pinch.tap(it) } }
                    runCatching { scene.tap(e) }.onFailure { Log.e(Kit.TAG, "tap failed", it) }
                }
            }
            .pointerInput(Unit) {
                // The pinch going down and up. The drag below starts only once the hand has moved a little, so a rope could not
                // be held still by it. Never consumed: the tap and the drag see it too.
                var id = 0L; var tip = 0L
                detectSpatialPointerEvent(context, targetedToEntity = TargetEntity.any()) { events ->
                    val c = ctxHolder[0]
                    if (c != null) for (e in events) {
                        touched[0] = true
                        if (e.isDownEvent()) { if (!menuOpen) c.targets.keyOf(e.targetedEntity)?.let { k -> val finger = e.kind == InteractionKind.Poke && c.handsLive; val took = c.pinch.pointer(k, finger, c.handsLive); if (took) id = e.pointerId.value; if (finger) tip = e.pointerId.value; Log.i(Kit.TAG, "system pinch: down on $k (${e.kind})${if (took) "" else if (finger) ", only a fingertip: not heard" else ", another is down already"}") } }
                        else if (e.isUpEvent()) { if (e.pointerId.value == id) c.pinch.lift(); if (e.pointerId.value == tip) c.pinch.out() }
                    }
                    false
                }
            }
            .pointerInput(Unit) {
                detectSpatialDragGesture(
                    context, targetedToEntity = TargetEntity.any(),
                    onDragStart = { _, v -> val e = v.targetEntity; pulling[0] = false; if (!menuOpen) ctxHolder[0]?.let { c -> c.targets.keyOf(e)?.let { pulling[0] = c.pinch.press(it, "drag") || c.pinch.holds(it) } }; if (!menuOpen && e != null) dragging[0] = runCatching { scene.dragStart(e) }.getOrDefault(false) },
                    onDragEnd = { _ -> if (pulling[0]) { pulling[0] = false; ctxHolder[0]?.pinch?.lift() }; if (dragging[0]) { dragging[0] = false; scene.dragEnd() } },
                    onDragCancel = { _ -> if (pulling[0]) { pulling[0] = false; ctxHolder[0]?.pinch?.lift() }; if (dragging[0]) { dragging[0] = false; scene.dragEnd() } },
                ) { v ->
                    if (dragging[0] || pulling[0]) {
                        val d = toRoot(v.dragAmount.x, v.dragAmount.y, v.dragAmount.z)
                        if (pulling[0]) ctxHolder[0]?.pinch?.carry(d)
                        if (dragging[0]) scene.dragBy(d)
                    }
                }
            },
        attachments = {
            // A scene's panels draw only once its context exists (they may read ctx while composing).
            for (p in scene.panels) AttachmentPanel(p.id, size = p.hDp?.let { px(p.wDp, it) }) { Press.Panel(p.id); KitTheme { if (ready) p.content() } }
            AttachmentPanel(MENU_BTN, size = px(640, 80)) { KitTheme { if (!menuOpen) MenuButton({ if (awake("menu")) { ask = ""; menuOpen = true } }, { if (awake("restart")) { ask = "restart"; menuOpen = true } }, { if (awake("quit")) { ask = "quit"; menuOpen = true } }) } }
            // Three panels, always composed and parked out of sight: one made or changed as it opened came up a second late.
            AttachmentPanel(MENU, size = px(560, if (scene.settings == null) 300 else 382)) {
                fun ask(what: String) { if (menuOpen && menuAwake(what)) ask = what }
                KitTheme { MenuPanel(scene, close = { if (menuAwake("resume")) menuOpen = false }, settings = if (scene.settings == null) null else ({ ask("settings") }), restart = { ask("restart") }, quit = { ask("quit") }) }
            }
            scene.settings?.let { card ->
                AttachmentPanel("$MENU.settings", size = px(SETTINGS_W, SETTINGS_H)) {
                    // Back to the menu, not to the game: the player says there when to go on.
                    KitTheme { if (ready) card { if (menuOpen && ask == "settings" && menuAwake("done")) ask = "" } }
                }
            }
            for (what in listOf("restart", "quit")) AttachmentPanel("$MENU.$what", size = px(560, 420)) {
                KitTheme {
                    AskPanel(what, no = { if (menuAwake("keep playing")) { ask = ""; menuOpen = false } }, yes = {
                        if (!menuOpen || ask != what || !menuAwake(what)) return@AskPanel // parked: not asked, so not answered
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
            // Work of its own that fails must not take the frame loop with it, or menu and Quit would be dead too.
            ctx.scope = kotlinx.coroutines.CoroutineScope(scope.coroutineContext + kotlinx.coroutines.SupervisorJob(scope.coroutineContext[kotlinx.coroutines.Job]) +
                kotlinx.coroutines.CoroutineExceptionHandler { _, e -> Log.e(Kit.TAG, "work beside the frame loop failed", e) })
            ctx.quit = { quit() }
            ctx.resume = { ask = ""; menuOpen = false }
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
                for (id in scene.panels.map { it.id } + listOf(MENU_BTN, MENU, "$MENU.settings", "$MENU.restart", "$MENU.quit")) {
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
                var updRan = 0L; var late = 0; var loops = 0 // of it on the processor, in ns: the rest waited; updates over 11 ms; turns of this loop
                var last = System.nanoTime()
                var floorFound = false
                var menuAt = Vector3(0f, 0f, 0f)
                var follow = 0f
                var handsAt = -9f
                var hadFocus = false; var unfocused = 0f; var focusSaid = true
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
                    if (!floorFound && (ctx.time % 1f) < dt) runCatching { walls.floor(root) }.getOrNull()?.let { ctx.floor = it; floorFound = true; Log.i(Kit.TAG, "floor: %.2f".format(it)) }
                    hands.skeleton = ctx.skeleton
                    val real = hands.read(root, dt, ctx.atThing, ctx.pinch.down); ctx.atThing.fill(false)
                    ctx.jointPos = hands.jointPos; ctx.jointRot = hands.jointRot
                    ctx.tips[0] = hands.tips[0]; ctx.tips[1] = hands.tips[1]
                    val pinches = ctx.pinches
                    pinches[0] = real[0]; pinches[1] = real[1]
                    ctx.faking = ctx.faked(0) != null || ctx.faked(1) != null
                    if (ctx.faking || real[0] != null || real[1] != null) { handsAt = ctx.time; if (!ctx.handsLive) { ctx.handsLive = true; Log.i(Kit.TAG, "hands: seen") } }
                    else if (ctx.handsLive && ctx.time - handsAt > HANDS_LAPSE) { ctx.handsLive = false; Log.i(Kit.TAG, "hands: none for %.0f s, look and pinch plays".format(HANDS_LAPSE)) }
                    if (ctx.faking) {
                        val n = com.jamesashley.expedition.kit.platform.Joint.N
                        for (k in 0..1) {
                            val fp = ctx.faked(k)
                            if (fp != null) com.jamesashley.expedition.kit.platform.FakeHand.write(fp, fakeJoints, k * n, k == 0)
                            else for (j in 0 until n) fakeJoints[k * n + j] = hands.jointPos[k * n + j]
                        }
                        ctx.jointPos = fakeJoints
                    }
                    if (ctx.skeleton || ctx.faking) for (k in 0..1) ctx.poses[k].update(ctx.jointPos, dt)
                    if (ctx.faking) for (k in 0..1) if (ctx.faked(k) != null) {
                        val ps = ctx.poses[k]
                        val tip = ps.indexTip; val th = ps.thumbTip
                        ctx.tips[k] = tip
                        // Read as a real hand's is (Hands.kt), so autoplay tests the rule that ships.
                        pinches[k] = if (tip == null || th == null) null else {
                            val firm = fakePinch[k].read(tip, th, ps.palm)
                            Hands.Pinch(Vector3((tip.x + th.x) / 2, (tip.y + th.y) / 2, (tip.z + th.z) / 2), fakePinch[k].closed, firm)
                        }
                    }
                    // The menu button stands low beside the hand that plays less (the left, for most), in the room (not head-locked), where the player faced at launch.
                    ctx.show(MENU_BTN, if (menuOpen) null else ctx.barSpot())
                    // The menu opens ahead of the face, nearer than anything a game shows, and stays where it opened.
                    follow = if (Kit.away) BACK_FOLLOWS else (follow - dt).coerceAtLeast(0f)
                    if (menuOpen && (!ctx.away || follow > 0f)) menuAt = runCatching { scene.menuSpot() }.getOrNull() ?: Vector3(ctx.eye.x - sin(ctx.yaw) * MENU_AHEAD, ctx.eyeHeight - 0.06f, ctx.eye.z - cos(ctx.yaw) * MENU_AHEAD)
                    for (i in MENU_ASKS.indices) { val what = MENU_ASKS[i]; ctx.show(MENU_CARDS[i], if (menuOpen && ask == what) menuAt else null, if (what == "settings") SETTINGS_SCALE else MENU_SCALE) }
                    val shows = if (!menuOpen) "" else ask.ifEmpty { "menu" }
                    if (Kit.menu != shows) { Kit.menu = shows; Log.i(Kit.TAG, "menu: shows ${shows.ifEmpty { "nothing" }}") }
                    ctx.away = menuOpen
                    val focused = container.isFocused.value
                    if (focused != focusSaid) { focusSaid = focused; Log.i(Kit.TAG, "app: focus $focused (on stage ${container.isOnstage.value}, sighted ${container.isSighted.value})") }
                    // Only a focus that was there can be lost, and a pinch that reaches the Stage proves the player is here.
                    if (focused) hadFocus = true
                    if (touched[0]) { touched[0] = false; if (!focused) hadFocus = false }
                    unfocused = if (focused || !hadFocus) 0f else unfocused + dt
                    val away = left[0] || unfocused > FOCUS_GONE
                    // A glance at a system panel goes on by itself; after a longer absence the player finds the menu, not a running game.
                    if (unfocused > FOCUS_LONG && !menuOpen) { ask = ""; menuOpen = true }
                    if (Kit.away && !away) { backAt[0] = ctx.time }
                    if (Kit.away != away) { Kit.away = away; if (!left[0]) Log.i(Kit.TAG, if (away) "app: something else has the focus, the game holds" else "app: has the focus again") }
                    val hold = menuOpen || Kit.away
                    if (Kit.paused != hold) { if (hold) sfx.pauseAll() else sfx.resumeAll(); Log.i(Kit.TAG, if (!hold) "menu: closed, sounds go on" else if (menuOpen) "menu: open, all sounds paused" else "held: all sounds paused") } // loops would play on under the menu
                    if (hold && !Kit.paused) runCatching { scene.paused() }.onFailure { Log.e(Kit.TAG, "paused failed", it) }
                    Kit.paused = hold
                    if (hold) ctx.pinch.drop() else ctx.pinch.frame(dt)
                    if (!hold) {
                        runCatching {
                            for (i in 0..1) scene.hand(i, pinches[i])
                            if (ctx.autoplay) scene.autoplay(ctx.time, dt)
                            val c0 = android.os.Debug.threadCpuTimeNanos(); val u0 = System.nanoTime()
                            scene.update(dt)
                            val un = System.nanoTime() - u0; updSum += un; updN++; if (un > updMax) updMax = un
                            updRan += android.os.Debug.threadCpuTimeNanos() - c0; if (un > 11_000_000L) late++
                        }.onFailure { Log.e(Kit.TAG, "frame failed", it) }
                    }
                    ctx.targets.sweep(if (ctx.pinch.down) ctx.pinch.key else null)
                    logClock += dt; loops++
                    if (logClock >= 10f) {
                        Log.i(Kit.TAG, "frames: worst gap $worstGap ms, $slowFrames over 50 ms in 10 s; update %.1f ms, worst %.1f, $updN times; %.1f ms of it running, $late over 11 ms; %.0f loops a second".format(updSum / 1e6 / updN.coerceAtLeast(1), updMax / 1e6, updRan / 1e6 / updN.coerceAtLeast(1), loops / logClock.coerceAtLeast(1f)))
                        worstGap = 0L; slowFrames = 0; updSum = 0L; updMax = 0L; updN = 0; updRan = 0L; late = 0; loops = 0; logClock = 0f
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
        // Quit is farthest from the middle of the view and Menu nearest: looking ahead, only the bar's inner end shows.
        if (Kit.leftHanded) { MenuKey(open); RestartKey(restart); QuitKey(quit) } else { QuitKey(quit); RestartKey(restart); MenuKey(open) }
    }
}

@Composable
private fun QuitKey(quit: () -> Unit) =
        Button(onClick = quit, modifier = Modifier.pressName("quit").width(180.dp).height(68.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Ink.TintLow, contentColor = Ink.Red),
        ) { Text("✕  " + t("Quit", "退出"), fontSize = 18.sp, fontWeight = FontWeight.Bold) }

@Composable
private fun RestartKey(restart: () -> Unit) =
        Button(onClick = restart, modifier = Modifier.pressName("restart").width(180.dp).height(68.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Ink.TintLow, contentColor = Ink.Text),
        ) { Text("↺  " + t("Restart", "重新开始"), fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1) }

@Composable
private fun MenuKey(open: () -> Unit) =
        Button(onClick = open, modifier = Modifier.pressName("menu").width(180.dp).height(68.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Ink.TintLow, contentColor = Ink.Cyan),
        ) { Text("≡  " + t("Menu", "菜单"), fontSize = 18.sp, fontWeight = FontWeight.Bold) }

@Composable
private fun MenuPanel(scene: FuiScene, close: () -> Unit, settings: (() -> Unit)?, restart: () -> Unit, quit: () -> Unit) {
    Plate(Modifier.fillMaxSize(), opens = false) {
        Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically)) {
            Heading(t(scene.title, scene.titleZh).uppercase())
            Choice(t("Resume", "继续"), true, Modifier.width(480.dp)) { close() }
            settings?.let { Choice("Settings", false, Modifier.width(480.dp), act = it) }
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

/** The menu and the cards that ask, named once: they are shown or hidden every frame. */
private val MENU_ASKS = arrayOf("", "settings", "restart", "quit")
private val MENU_CARDS = arrayOf(MENU, "$MENU.settings", "$MENU.restart", "$MENU.quit")
