# Architecture: Small Expedition (slice)

> **Status**: Approved for the slice · **Last Updated**: 2026-12-24 · **Engine**: PicoSpatial 6.2.8 (`gradle/libs.versions.toml`)
> Covers `design/gdd/rope-and-party.md`. SDK facts, each with a real use in code: `docs/architecture/sdk-facts.md`.
> Reviews: `docs/architecture/reviews/`.

## Layer map
| Layer | Package (`com.jamesashley.expedition…`) | Owns | May use |
|---|---|---|---|
| Foundation | `kit` (module `kit/`) | Stage, chapters, hands, head and gaze, room surfaces, dynamic meshes, one-shot sound, menu bar | SDK |
| Core | `sim` | `Api.kt` (frozen contract), `Tuning`, `Mountain` (solver), `Ropes`, `Party`, `Weather`, `Expedition` (run state, meter, daylight, events) | Kotlin only: **no SDK, no Android, no kit import** |
| Feature | `play` | `Climb` (the chapter), `Grabber`, `RoomSurfaces`, `Autoplay` | sim, view, audio, ui, kit |
| Presentation | `view`, `ui`, `audio` | figures, ropes, props, weather, title; panels; sounds | `sim/Api.kt` (read only), kit |

## Frame order
Kit: head and gaze (`ctx.fakeLook` applied after) → hands and fake hands → `Chapter.hand(i, pinch)` → `autoplay` → `update`.
`Climb.hand` only stores the pinch. `Climb.update`: `Grabber` turns stored pinch and gaze into `grab / move / release` →
`Expedition.step(dt)` → events drained once, handed to `view` and `audio` → `view` draws from state. Nothing in `sim` calls
upward. `Autoplay` only sets the kit's fake hands and fake gaze, and reads sim state to choose its next step; it never calls a
sim command. A fake set in `autoplay` reaches the hands on the next frame.

## The contract (`sim/Api.kt`)
Written first, signatures only, then frozen; changes go through the lead. View, sound, panels and autoplay read nothing else.
```kotlin
interface Surfaces {                                        // sim asks, play answers; null is always a legal answer
    val source: String
    fun near(p: P3, r: Float): Spot?                        // nearest real surface point: at, normal (toward the eye), upFacing
    fun along(eye: P3, look: P3, max: Float): Spot?         // first real surface along the look line
}
// As built: sim/Api.kt is the truth (commands are the interface Hands; eye and yaw replace eyeHeight; coilOn is an Anchor).
class Expedition(surfaces: Surfaces, eye: P3, yaw: Float, seed: Int, tuning: Tuning, startAt: Phase = Phase.Camp) : Run, Hands {
    fun grab(hand: Int, at: P3, eye: P3, look: P3): Grab    // what was grabbed, or Nothing
    fun move(hand: Int, at: P3?, eye: P3, look: P3)         // every frame while held; at = null: hand not tracked
    fun release(hand: Int)                                  // the pinch opened: tie, let go or cancel
    fun step(dt: Float)
}
interface Run {                                             // the read model
    val phase: Phase; val time: Float; val daylight: Float  // 1 full .. 0 dusk
    val meter: Float; val coil: Float; val coilAt: P3       // rope left, a full coil, where it stands
    val anchors: List<Anchor>; val ropes: List<Rope>; val climbers: List<Climber>
    val pull: Pull?; val hover: P3?; val cue: Cue?; val gust: Gust; val result: Result?
    fun drain(to: MutableList<Event>)
}
```
`Anchor` kind, place, normal, on a real surface or not · `Rope` ends, length, climbable, fixed, held, sway, `point(t)`,
`slope(t)` · `Climber` state, state clock, place, heading, slope, dangle time left · `Pull` start, end, `point(t)` and `slope(t)`
as on `Rope` (the view never repeats the droop formula), taut, what it would tie to, ghost end · `Gust` stage, clock, side · `Event` sealed, one per thing a player can see or hear.
`startAt` starts a run at a later flag with the route before it already strung, for short emulator runs.

## Room timing
`RoomSource` starts in `TheGame.shared()` (at the title) and is polled in `always()`, because the scan mesh arrives 1.3–5 s after
the start. Each flag is solved when it appears, with the room known then. Placed anchors never move.

## Restart
The result panel's Restart is `game.go(CLIMB)`. The kit bar's Restart rebuilds the whole scene: `first()` returns `CLIMB` once the
title has been passed in this process, so both land at the camp.

## Decisions
| ADR | Decision | Layer | Status |
|---|---|---|---|
| 0001 | Simulation in plain Kotlin with an event list; views only read | Foundation | Accepted |
| 0002 | One grab path for hands and gaze, fakes go in below it | Foundation | Accepted |
| 0003 | Everything solid is opaque, unlit, vertex-coloured, with light baked in | Presentation | Accepted |
| 0004 | Real surfaces through the kit's nearest-sample query, always with a stand-in | Core | Accepted |

## Performance frame, and how each is measured
| Budget | Measured by |
|---|---|
| Our draw calls ≤ 60 | mesh entities counted and logged once when the climb is built |
| Dynamic upload ≤ 200 KB a frame | used vertices x 44 bytes, worst value logged every 10 s |
| Simulation (`Grabber` calls and `step`) ≤ 1 ms and mesh writing ≤ 3 ms on the emulator, mean | our own timers around each, without `Dyn.end()`; the kit's `frames:` line is mostly upload waiting (the bare starter reads 8.9–12.4 ms) |
| 0 gaps over 100 ms after the first 15 s of a full autoplay run | the kit's `frames:` line; the starter itself shows gaps up to 60 ms once settled |
| 72 fps | `tools/emu/headset_perf.sh`, only at the owner's review: **never claimed from the emulator** |

## Build order (each step ends in one emulator run)
0 contract, `Climb` skeleton, kit input changes, `Solids` signatures · 1 a rope between pegs, meter · 2 party, air template, flag 1 · 3 real surfaces ·
4 too steep, taking back, flag 2 · 5 gaze, flag 3 · 6 gusts, rescue · 7 daylight, result, panel, title.
A JVM test that plays the step through `grab / move / release` passes before the emulator is used.
**Lanes with no shared files:** `sim/*` and its tests · `view/*` and `kit/scene/Solids.kt` · `play/Grabber`, `RoomSurfaces`,
`Autoplay` and the rest of the kit · `audio/*`, `ui/*` and `kit/audio/*`. The lead alone runs Gradle and the emulator and alone edits `Climb.kt` and `TheGame.kt`.

## Open risks
Real-hand thresholds, frame rate, how a 3 cm figure and a 4 mm rope read over passthrough, gaze comfort: only a headset session shows them.
