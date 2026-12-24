# SDK and kit facts for the slice

> 2026-12-24, pico-spatial-specialist. Read from source, sibling notes and saved logs; **nothing was built or run for this file**.
> SDK pin: `spatialBom = "6.2.8"` (`gradle/libs.versions.toml`). Every sibling repo cited here pins 6.2.8 too.

**Seen on**: **HS** = headset · **EMU** = emulator · **CODE** = in code only, or no run on record. "HS ran" = it ran on the headset with fake
hands and the look was not recorded. **(inferred)** = my reading or arithmetic, not observed.

**Paths**: `K/` = `kit/src/main/java/com/jamesashley/expedition/kit/`. Siblings are under `D:/Source/Repos/`:
`BR/` = `bridge-pico/app/src/main/java/com/jamesashley/bridge/` · `AL/` = `arcana-lab/apps/` · `FL/` = `fui-lab/apps/` ·
`NA/` = `an earlier project/` · FIND = `FUI-LAB-FINDINGS.md` · SHADER = `PICO-SHADER-GRAPH.md`.

## 0. Frame order (host loop, `K/Host.kt:287-343`)

| # | Step | Line |
|---|---|---|
| 1 | wait for what is left of 11 ms; `dt` = elapsed, **capped at 0.1 s**; `ctx.time += dt` | 290-298 |
| 2 | `head.read(root)` sets `ctx.eye`, `ctx.look`, `ctx.face`, `ctx.lookFromEyes`, `ctx.yaw` (skipped when there is no head pose) | 299-305 |
| 3 | real hands read; fakes overwrite `ctx.jointPos`; `ctx.poses[k].update` | 307-323 |
| 4 | fake pinch made from the fake pose | 324-330 |
| 5 | menu bar placed; `Kit.paused = menuOpen` | 332-334 |
| 6 | only if the menu is closed: `scene.hand(0)`, `hand(1)`, then `autoplay`, then `update` | 335-343 |

- A fake set in `autoplay()` reaches `hand()` and `ctx.poses` on the **next** frame.
- An exception in step 6 is caught and logged as `frame failed` (342), every frame, without a crash. Grep the log for it: `FATAL EXCEPTION` will not show it.

## 1. Input

| Claim | Exact API | Where | Seen on |
|---|---|---|---|
| Hand poses | `SceneContext.poses: Array<HandPose>` (0 left, 1 right). Filled only when `ctx.skeleton = true` or a hand is faked | `K/Host.kt:141, 323`; `ctx.skeleton = true` in `TheGame.kt:58` | HS (BR) |
| `HandPose.pinch[f]` | 0..1 from fingertip distance: 1 at 1.5 cm, 0 at 6.5 cm. **No hysteresis**; not the value the SDK pinch uses | `K/platform/HandRig.kt:249` | HS |
| Kit pinch | `Chapter.hand(i: Int, p: Hands.Pinch?)`; `Pinch(point: Vector3, closed: Boolean, firm: Boolean)`, root frame | `K/platform/Hands.kt:25, 99-105`; use `NA/app/src/main/java/com/jamesashley/earlier/wall/Wall.kt:259` | HS |
| Hysteresis, real hand | closes above 0.85, opens below 0.5, on `HandPinch.pinchValue` | `Hands.kt:103` | HS |
| Hysteresis, **fake** hand | **none**: `closed = pinch[0] > 0.8`, `firm = > 0.9` | `Host.kt:329` | EMU |
| Tracking loss | `p == null`, `HandPose.tracked = false`. No grace anywhere in the kit | `Hands.kt:100-102`, `HandRig.kt:236-238` | CODE |
| Loss **resets** the pinch | `closed[k] = false` on loss, so a hand that comes back still pinched at 0.5-0.85 reads **open** | `Hands.kt:100, 102` | CODE |
| Gaze | `ctx.look` (unit, root frame): eyes if tracked, else head | `K/platform/Head.kt:88-97` | HS (FIND: 6 degree target held 0.8 s) |
| Gaze on the emulator | says "from the eyes" but is fixed straight ahead, so `ctx.lookFromEyes` is **true** there | `shots/starter/logcat.txt` 03:46:15.366; FIND, Wards | EMU |
| Fake hand | `ctx.fake[k]: FakePose?`; null = tracker. On the emulator null reads as a lost hand, so it tests tracking loss | `Host.kt:147, 313-330` | EMU |
| Pinch at a world point | `FakeHand.aim(p: FakePose, from: Vector3, target: Vector3, gap: Float = 0f, left: Boolean = false): FakePose` puts the **index tip** on `target`. With `touch = 0, touchK = 1` the thumb tip meets it, so `Pinch.point` = target | `HandRig.kt:104-121, 153-157`; use `TheGame.kt:117` | EMU |
| Open and close | `FakePose.touchK` 0..1. Closed once the tips are under 2.5 cm; `Pinch.point` is then up to 1.3 cm off target (inferred). Set the curls **before** `aim`, and call `aim` again every frame the hand moves | `HandRig.kt:58-59`; `FL/fourth/.../Fourth.kt:1409` | EMU |
| Both hands, moving | yes: two slots, `FakePose.mix(a, b, k)` or a new `aim` each frame; pass `left = true` for hand 0 | `HandRig.kt:64`; `FL/lens/.../Lens.kt:1617` | EMU |
| Fake gaze | not in the kit. Proven without a kit change: set `ctx.look` in `autoplay()`; it holds for that frame's `update()` but **not** for `hand()`, which runs first | `wards-pico/app/src/main/java/com/jamesashley/wards/Waves.kt:570`; FIND, Wards | EMU |
| Where `ctx.fakeLook` goes | after the `if (head.read(root)) { }` block, **outside** it (`Host.kt:305`): `head.read` can return false. `lookFromEyes` has an internal setter, so only the kit can set it | `Host.kt:299-305, 152` | to be written |
| Gaze drag gesture | `Chapter.dragStart(e)`, `dragBy(d)` (metres, root frame), `dragEnd()`, on entities made with `pickable(e, size)` | `Host.kt:235-240`, `K/scene/Fx.kt:76` | EMU; taps HS, far drag little tested |

Rules that follow:
- Grabber takes the pinch from `hand()`, stores it, and acts in `update()`.
- **Do not treat the first open reading after a loss as a release**: with the kit as it is, a half-second dropout would tie the rope wherever the hand is. Hold `closed` through the grace in `Hands.kt` (preferred), or have Grabber ignore `closed = false` until the hand has been back for a few frames.
- The kit does not say when a pinch was meant for a panel. A pinch on the menu bar also arrives in `hand()`. Ignore a new grab when `ctx.look` or the pinch point falls on a visible panel. Whether the system aims panel presses by eye or by hand ray: not checked.
- Measured on real hands (FIND): resting hands read pinch up to 0.6; a steady fist wandered 3-10 cm. The GDD's 6-10 cm hand grab radii are at the low end, so near-miss to gaze fallback matters.

## 2. Room

| Claim | Fact | Where | Seen on |
|---|---|---|---|
| Source object | `RoomSource(ctx, samples = 40000)`; `start()`, `poll(dt): Boolean` (true on the frame `room` changes), `stop()`, `room: RoomData`, `version` | `K/platform/RoomModel.kt:237-301`; use `AL/umbra/.../Skin.kt:40` | HS ran, EMU |
| Nearest | `RoomData.nearest(x: Float, y: Float, z: Float, r: Float): Int` = sample id, or -1. Position `pos[id*3..]`, normal `nrm[id*3..]`, distance `lastD` (a field: main thread only) | `RoomModel.kt:202-211`; use `FL/shimmer/.../Shimmer.kt:645` | EMU; HS ran (umbra) |
| **It returns a sample, not the surface** | 40,000 random points over the whole room. For about 100 m2 the nearest sample is some 2-3 cm off to the side (inferred), so a snapped end hops as the hand slides. Project instead: `p - n * dot(p - sample, n)` | `RoomModel.kt:128-146` | inferred |
| **The normal's sign is not reliable** | it follows triangle winding. Real uses flip it toward the eye or the mover, or test `abs(ny)` | `RoomModel.kt:141-145`; flip `Shimmer.kt:432`, `FL/shimmer/.../Growth.kt:282`; `abs` `AL/vigil/.../Leaves.kt:26` | EMU |
| Cost | grid cells of 0.4 m; for r up to 0.2 at most 8 cells, a few hundred distance tests, no allocation: microseconds (inferred, never timed) | `RoomModel.kt:193-211` | CODE |
| Far pull to a surface | no ray query in the kit. Proven stand-in: march along the look line calling `nearest` (step 0.17 m, r 0.19) | `AL/umbra/.../Skin.kt:56-68` | HS ran, EMU |
| Made-up room | `room.source == "virtual room"`; the others are `"wall planes"` and `"scan mesh"` | `RoomModel.kt:84, 255`; use `Shimmer.kt:371` | EMU |
| **`"wall planes"` is partly made up** | `Rooms.fromSpans` adds an invented floor and ceiling and has **no furniture** | `RoomModel.kt:60-78` | CODE |
| First room | always `virtual room` or `wall planes`, built **on the main thread** in `start()`: about 135-145 ms | `RoomModel.kt:251-257`; logs of shimmer, `arcana-lab/shots/perf/umbra_log.txt` | HS, EMU |
| Scan mesh arrives | after `start()`: headset 1.3-1.9 s, emulator 3-5 s, **with the permission already granted**. On a player's first launch, after they answer the permission card | logs `arcana-lab/shots/perf/{umbra,emberring,guardian,siphon}_log.txt`; `fui-lab/shots/{shimmer,fold}/logcat.txt` | HS, EMU |
| Later scans | adopted only if over 300 triangles and 1.3x the last one; at most 4 rebuilds | `RoomModel.kt:273-282` | HS |
| Sizes seen | headset about 15,700 triangles; emulator 96,358 | same logs | HS, EMU |
| Mesh lines up with the drawn room | emulator: lit graphs on the mesh sat on the walls and furniture | SHADER, monsters-pico section | EMU |
| Tables | `ctx.walls.table(frame): Vector3?`, height above the floor, 0.5-1.15 m, within 1.6 m. Often missing on the headset | `K/platform/Walls.kt:130` | HS, unreliable |
| SDK raycast or physics on the room | NOT SOURCEABLE in these repos (documented by PICO, never used here). Use `nearest` | capability sheet section 7 | - |

**Consequence for ADR-0004:** start `RoomSource` in `Game.shared()`, at the title, and `poll` it in `Game.always()`, so the mesh is in before the camp is
placed. One started in the climb chapter's `build()` always sees the made-up room first. Keep one `RoomSource` across restarts.

## 3. Drawing

### What each piece gives
| Piece | Vertex colour | Lighting | Alpha | Draw calls | Upload | Where |
|---|---|---|---|---|---|---|
| `Dyn` (base of the three below) | yes, float4 | **no normals: cannot be lit** | with a TRANSPARENT material | 1 per mesh | used vertices x 44 B at each `end()` | `K/scene/Dyn.kt:28-108` |
| `DynLines.rod(a, b, w)` | per rod | none | same | 1 | 8 vertices, 352 B. **Two crossed flat strips, not a tube** | `Dyn.kt:149-170` |
| `DynQuads.quad(a, b, c, d)` | per quad | none | same | 1 | 4 vertices, 176 B | `Dyn.kt:195-213` |
| `BakeMesh.rod / quad / quadC / build(name)` | per corner with `quadC` | none | fixed at 1 | 1 | once | `K/scene/BakeMesh.kt:45-69, 111` |
| `MeshBuilder` + `meshEntity(name, material)` | **no** | has normals: works with a lit material | by material | 1 per material | once | `K/scene/Mesh.kt:40-168, 178` |

Draw calls are one per entity with one mesh and one material (inferred; no profiler reading of ours).

### Materials
| Material | Shows over a lit room? | Where | Seen on |
|---|---|---|---|
| **`flat()`**: opaque, unlit, vertex-coloured, both sides, no tone mapping | **yes, solid** | `K/scene/Fx.kt:71`; same material as `BR/Look.kt:57`, on `DynLines` at `BR/Weave.kt:38` | **HS** (owner played Bridge, 89-91 fps), EMU picture `bridge-pico/shots/drive2/sheet.png` |
| `light()`: additive | **nothing over a bare lit room** on the headset (kusama-pico); it does show on the emulator | `Fx.kt:34`, note `Fx.kt:24` | the starter uses it: `TheGame.kt:79` |
| `glow()`: transparent, unlit, no depth write | yes, see-through | `Mesh.kt:171` | HS |
| `PhysicallyBasedMaterial.create(BlendingMode.OPAQUE)` + `Lighting.attach(root)` | yes, lit; one colour per material | `BR/Look.kt:52`, `BR/TheGame.kt:57`; `K/scene/Lighting.kt:28` | HS (Bridge) |
| Raw mesh with a NORMAL attribute | possible, not in our kit | `an earlier project/kit/.../scene/Skin.kt:40` | not checked |

- **Vertex colours are linear.** An sRGB colour written straight in draws pale (Bridge's madder came out pink). Convert each channel with `pow(2.2)` once: `BR/Look.kt:39`. Material colours take sRGB as seen. EMU (FIND; SHADER).
- **Fading**: an opaque material does not fade by vertex alpha (inferred). Grow, shrink or drop things at a chapter change; `game.fade` is only a number.
- **Culling box**: a `Dyn` is culled by the `centre` and `half` given at creation (`Dyn.kt:25-26`). Make it cover the whole mountain or things vanish.
- **Size limit**: 65,535 vertices = 16,383 quads per `Dyn` (`Dyn.kt:39`).
- **Upload cost**: 177 KB a frame took 0.7 ms (EMU, FIND); cost jumps above about 1.5 MB a frame over all meshes (EMU, SHADER).
- **Upload on change only** has one precedent (`AL/statik/.../FarSide.kt:41-46, 82`, HS ran). A mesh sent only **once** may never show (`BakeMesh.kt:81`): after the last change keep calling `end()` until it has returned true at least 4 times (inferred from the four-upload history, `Dyn.kt:87-109`).
- **`end()` can return false** (held or eased uploads): never clear a "changed" flag without checking it.
- `Dyn` is open to subclasses: `put(v, x, y, z)`, `buf` and `n` are protected. Limbs drawn this way: `AL/statik/.../FarSide.kt:93-147` (round limbs with light baked per vertex), `an earlier project/app/.../acts/Spiders.kt:226-277` (250 walking spiders with legs, no allocation).
- Statik's limb code allocates vectors for every vertex. Copy its shape and light rule, not its allocations.
- `Entity.move(position, rotation?, scale?)` moves a static mesh each frame (`Mesh.kt:196`). HS.

### Choices (recommendation for ADR-0003)
**One look for everything: opaque `flat()`, vertex colours in linear light, a fixed light baked into each vertex.** No PBR, no `Lighting.attach`, no additive.
Light rule from Statik: `k = 0.08 + 0.85 * max(0, 0.7 * dot(normal, LIGHT) + 0.3)`, `LIGHT` about (0.45, 0.75, 0.5) normalised, colour x k.

| Thing | Choice | Size (inferred) | Turned down |
|---|---|---|---|
| Six climbers | one `Dyn` subclass `Solids` (1 quad a shape) with `tube`, `box`, `ball`, written each frame from the pose maths, floats only | about 100 quads each, six = 106 KB, **1 draw** | an entity per limb: about 11 parts x 6 = 66 draws, over the 60 budget |
| Ropes being pulled, swaying or changing | the same class, second mesh: a 6-sided tube, 2.5 cm segments; braid = two oranges alternating by (segment + side); too steep = red with every third segment white | 0.6 m rope = 144 quads = 25 KB | `DynLines.rod`: flat crossed strips, no round shading, no braid |
| Settled ropes | a third mesh of the same class, sent only on change (rule above) | 0 KB when still | rewriting all of them every frame: about 200 KB for 8 ropes |
| Shrinking ring | a flat band of 32 quads facing the eye, in the climbers' mesh | 6 KB | scaling one entity: the band thins as it shrinks |
| Chalk puffs, wind streaks | small quads in the climbers' mesh, shrinking instead of fading | under 10 KB | `glow()` motes: a separate transparent mesh; add later if wanted |
| Tent, stones, pegs, coil, pennant, sun | `BakeMesh.quadC` with baked light + `flat()`, moved with `Entity.move`; share one mesh per kind | 1 draw per entity | PBR + lights: a second look beside the unlit climbers |

Total: 3 dynamic draws plus one per prop; about 110-190 KB a frame while playing. **Unproven**: how a 3 cm figure and a 4 mm rope read over real passthrough.

## 4. Panels, Restart, pause

| Claim | Fact | Where | Seen on |
|---|---|---|---|
| Declare | `Panel(id: String, wDp: Int, hDp: Int?, content)` in `Game.panels`; height at or under 700 | `Host.kt:68, 244`; `TheGame.kt:51` | HS |
| Show, hide | `ctx.show(id, at: Vector3?, scale = 1f)`; null parks it. Turns to face the eye. The chapter must hide its own in `dispose()` | `Host.kt:161-164`; `TheGame.kt:94, 121` | HS |
| Size | 0.8 mm per dp | `shots/starter/logcat.txt` | HS, EMU |
| Theme | `Game.palette` (`Palette`), then `Plate { }`, `Ink.*`, `Display` font; `KitTheme` wraps every panel | `K/ui/Theme.kt:14, 68`, `K/ui/Plate.kt:47` | HS |
| Redraw with the game | read `Kit.tick` in the composable | `TheGame.kt:150` | HS |
| Order against 3D | panels hide 3D behind them; 3D just in front behaved inconsistently. Keep the result panel clear of the mountain | FIND, Anomaly; SHADER | HS, EMU |
| A panel moved in from parked | draws one frame, then none for about 1 s; `Plate`'s opening can stick. an earlier project added `Plate(opens = false)`; **our `Plate` has no such option** | FIND, an earlier project; `NA/kit/.../ui/Plate.kt` | EMU |
| Menu bar | Menu, Restart, Quit at (-0.55, eye - 0.62, -0.75); **one press acts at once** | `Host.kt:332, 245, 358-369` | HS: the first real player hit Restart, then Quit, by accident (FIND) |
| Bar's Restart | `Save.reset(); Kit.generation++`: the whole Stage content, `SceneContext` and `Game` are rebuilt, the head re-read, then `first()`, the **title** in the starter | `Host.kt:245, 180`; `TheGame.kt:71` | HS |
| Restart a chapter | `game.go(game.index)`: 0.45 s fade out, `dispose()`, a **new** chapter object under a new root, `build()`, 0.45 s fade in | `Chapters.kt:71, 81-123`; use `NA/app/.../CaseChapter.kt:108`, `wards-pico/.../Waves.kt:491` | CODE here |
| Menu pauses the chapter | yes: no `hand`, `autoplay` or `update` while open, and no jump in `dt` after | `Host.kt:335` | CODE |
| What does **not** pause | `ctx.time`, and every `Sfx` sound including loops. `Voices` fades itself. The chapter is not told | `Host.kt:298`, `Kit.kt:20` | CODE |
| During the fade out | the old chapter's `update()` still runs for 0.45 s; `autoplay()` does not | `Chapters.kt:86-91, 130` | CODE |
| Pressing real buttons in autoplay | not in our kit; `Press.button(name)` with `Modifier.pressName` in an earlier project. Calling `game.go()` never tests the button | `NA/kit/.../Press.kt` | EMU |

## 5. Sound

| Claim | Fact | Where | Seen on |
|---|---|---|---|
| Make | `ctx.sfx.synth(name, seconds) { t, rnd -> sample }: Int`; writes a mono WAV to the cache. `ctx.sfx.asset(path): Int` | `K/audio/Sfx.kt:25-30` | HS, EMU |
| Play | `play(id, volume = 0.6f, pan = 0f, rate = 1f, minGapMs = 0, loop = false, priority = 1): Int` = stream, 0 = not played | `Sfx.kt:36` | HS, EMU |
| Live change | `setVolume(stream, volume, pan)`, `setRate(stream, rate)` (0.5-2), `stop(stream)` | `Sfx.kt:46-52`; use `FL/gauntlet/.../Gauntlet.kt:1069` | EMU |
| **`setVolume` resets the pan to 0** unless it is passed each time | | `Sfx.kt:46` | CODE |
| **Loading is not finished when `synth` returns** | `play` straight after it returns 0 and is silent. The kit has no loaded callback. Retry a loop once a second while its stream is 0 | `AL/emberring/.../EmberRing.kt:449-456` | HS ran |
| Wind bed | that same code: one 6 s noise loop played twice, panned -0.5 and +0.5 at rates 0.82 and 1.07, volumes set each frame. Fits the gust warning | `EmberRing.kt:454-459`, `Hush.kt:73` | HS ran; not judged by ear |
| Voices at once | SoundPool of 12 streams; the lowest priority is dropped. Give loops priority 5, footsteps 0 with `minGapMs` | `Sfx.kt:19` | EMU |
| `Voices(count)` | live sines: `voice[i].freq / amp / pan / bright / glide`; `start()`, `release()`. **No noise, so it cannot make wind.** Suits the rope paying out and the creak | `K/audio/Voices.kt:19-48`; use `FL/fourth/.../Fourth.kt:256` | EMU; latency on the headset not measured |
| Menu pause for loops | `Sfx.pauseAll()`, `resumeAll()` exist; **no caller in any repo** | `Sfx.kt:53-54` | CODE, unproven |
| Longest synth used | 11 s | `AL/vigil` | EMU |
| Direction as a clue | no headset verdict. Pair every panned warning with something seen | capability sheet section 11 | - |

## 6. Stage frame

- Metres. Root: x and z under the eye at launch, turned to the head's heading, -z ahead, +y up (`Host.kt:265-271`).
- `ctx.eyeHeight` is the launch eye height if it lies in 0.8-2.2 m, else **1.6** (`Host.kt:267`). `ctx.ahead(dist, y, side)` gives a point ahead (`Host.kt:170`).
- **y = 0 is the Stage floor, not always the real one.** Emulator: `floor: 0.40` with the eye at 1.65 (`shots/starter/logcat.txt`), so its visible floor is at y = 0.40. Unworn headset: eye 0.47, so eyeHeight falls back to 1.6 and the floor sits at 1.12 (arcana perf logs). Worn and seated: eye 1.08-1.11, floor 0.00.
- `ctx.floor` is 0 until a floor plane is found, then set once (`Host.kt:306`). `room.floorY` is the scan's own (`RoomModel.kt:162`).
- Place everything from `ctx.eyeHeight`; use `ctx.floor` only for things that stand on the floor.
- `dt` comes to `update(dt)` in seconds, capped at 0.1. `Chapter.age` counts from the end of `build()` and stops while the menu is open.
- **The emulator's `update` time is not our CPU time.** The bare starter already logs 8.9-12.4 ms. The likely cause (inferred) is `Dyn.end()` waiting for a free buffer, as the loop asks for 90 updates and the emulator draws 60. Time the simulation and the mesh writing separately, without `end()`.

## 7. JVM unit tests

- **No line is missing.** `app/build.gradle.kts` has `testImplementation(libs.junit)`; only the folder `app/src/test/java/` has to be made.
- Proof: `an earlier project` has an identical `app/build.gradle.kts` and version file (package name aside) and passed 22 tests on 2026-12-21 (`an earlier project/app/build/test-results/testDebugUnitTest/`).
- Task `:app:testDebugUnitTest`, or `bash tools/studio/build.sh "<why>" :app:testDebugUnitTest`. It compiles `kit` and all of `app` first, so an error in `view/` stops the `sim` tests.
- JUnit 4 only: `org.junit.Test`, `org.junit.Assert.*`. `kotlin.test` is not on the classpath.
- `app` does not set `unitTests.isReturnDefaultValues` (`kit` does): any `android.util.Log` call reached by a test throws. Keep `Log` out of `sim`.

## 8. Wrong or not possible as written

| Document | Says | Fact |
|---|---|---|
| ADR-0002 Guidelines | pinch state from the kit's hysteresis, 0.85 / 0.5 | true for real hands only; fakes use one threshold, 0.8 (`Host.kt:329`) |
| ADR-0002 Decision | Grabber reads `ctx.poses` / the kit pinch | two different numbers. Use `hand()`; `ctx.poses` is for the `pose:` log |
| ADR-0002 Guidelines; GDD Edge Cases | a lost hand keeps its grab 0.5 s, "pinch back continues" | the kit resets `closed` on loss, so a returning hand can read open and tie the rope (`Hands.kt:100`) |
| ADR-0002 Context | the kit has no fake gaze | true, but `ctx.look` can be set from `autoplay()` (Wards). `fakeLook` is cleaner, not required |
| ADR-0002 Alternatives | the system drag "cannot follow a pull across the room" | not established: `dragBy` gives metres (`Host.kt:240`). That it cannot be faked is right, and is reason enough |
| ADR-0002 Consequences | with no hand tracking, only panels work | right for this design. Drag on `pickable` anchors would be the way in if the owner wants one |
| ADR-0004 Decision | `near` returns the normal and whether it is up-facing | the kit's normal has no reliable sign; flip it toward the eye first |
| ADR-0004 Guidelines | only the made-up room answers `null` | `"wall planes"` also has an invented floor and ceiling; reject its near-level samples too |
| ADR-0004 Context | `nearest` works on all three sources | yes, but at chapter build the scan has not arrived unless it was started at the title |
| architecture.md | `update` under 4 ms on the emulator over the starter's | cannot be read from the `frames:` line: it is mostly waiting |
| architecture.md | dynamic uploads under 300 KB | workable. The measured trouble starts near 1.5 MB (EMU) |
| GDD Core Rules, AC 8 | Restart is instant, at the camp | the bar's Restart goes to the title; the result panel must call `game.go(game.index)`, about 1 s with fades |
| GDD Edge Cases | menu open: simulation paused | yes, but the wind loop plays on |
| GDD Overview | origin on the floor | 0.40 m below the visible floor on the emulator |
| Emulator and catches | - | its bed and shelves look to be beyond arm's reach (`shots/starter/sheet.png`), so a near catch on a real surface probably cannot be shown there. Cover `Surfaces` with a unit-test fixture |

## 9. Kit changes the slice needs

| # | Change | File | Need |
|---|---|---|---|
| 1 | `ctx.fakeLook: Vector3?`, applied after the head block | `Host.kt:305` | for AC 5 |
| 2 | fake pinch with 0.85 / 0.5 hysteresis | `Host.kt:329` | so autoplay tests the shipped rule |
| 3 | hold `closed` through a loss of up to 0.5 s | `Hands.kt:99-105` | rope tied by a dropout |
| 4 | `Solids` mesh class (tube, box, ball, band, linear colour, baked light) | new, `scene/` or `view` | ADR-0003 |
| 5 | pause and resume `Sfx` with the menu | `Host.kt:334` | wind loop under the menu; `pauseAll` is unproven |
| 6 | an earlier project' bar: ask before Restart and Quit, wider gaps, panels step aside, `Plate(opens = false)` | `Host.kt`, `ui/Plate.kt` | a pinch game will hit the bar by accident |
| 7 | an earlier project' `Press.kt` | new, `K/Press.kt` | lets autoplay press the result panel's real Restart (AC 8) |

Record 1, 2, 3 and 5 in `FUI-LAB-FINDINGS.md`.

## 10. Found while running: a panel can be poked as it appears (08:20)

Seen: in 10 of 37 starts and Restarts on the emulator (runs r1 to r10) the system sent a touch with two fingers, 30 to
40 ms long, to the exact middle of one of the app's panels, 0.08 to 0.9 s after the build. The log names the source:
`interaction_event: multi_touch, interactor_device: hand_direct_poke,hand_direct_poke`. Eight met "Keep playing" on the
hidden question panel, which did nothing; two met Restart on the bar and left the game paused behind "START AGAIN?".

Inferred, not measured: a new panel's surface stands at the scene's zero point until its entity's place reaches it, and
hands that are not tracked are fingertips at that point. Whether a headset does the same is not known.

Rule: a button that matters takes no press in the first 2 s after its panel is made (`BAR_WAKES`, `kit/Host.kt`), and a
parked panel's answer does not count. Autoplay step 33 presses the bar early in each run that starts at the title.
