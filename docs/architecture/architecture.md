# Architecture: Small Expedition (slice)

> **Status**: In Review · **Last Updated**: 2026-12-24 · **Engine**: PicoSpatial 6.2.8 (`gradle/libs.versions.toml`)
> Covers `design/gdd/rope-and-party.md`. SDK facts, each with a real use in code: `docs/architecture/sdk-facts.md`.

## Layer map
| Layer | Package (`com.jamesashley.expedition…`) | Owns | May use |
|---|---|---|---|
| Foundation | `kit` (module `kit/`) | Stage, chapters, hands, head and gaze, room surfaces, dynamic meshes, one-shot sound, menu bar | SDK |
| Core | `sim` | `Tuning`, `P3`, `Rope`, `Mountain` (solver), `Party`, `Weather`, `Expedition` (run state, meter, daylight, events) | Kotlin only: **no SDK, no Android, no kit import** |
| Feature | `play` | `Climb` (the chapter), `Grabber` (hands and gaze to sim calls), `RoomSurfaces` (kit room as the sim's `Surfaces`), `Autoplay` | sim, view, audio, ui, kit |
| Presentation | `view`, `ui`, `audio` | figures, ropes, props, weather, title; panels; sounds | sim (read only), kit |

## Data flow, once a frame
`Grabber` reads hands and gaze → calls `Expedition.grab / move / release` → `Expedition.step(dt)` → events drained once by
`Climb` → handed to `view` and `audio` → `view` draws from sim state. Nothing in `sim` calls upward. `Autoplay` only sets
the kit's fake hands and fake gaze, and reads sim state to decide the next step; it never calls a sim command.

## Key boundaries
```kotlin
interface Surfaces { fun near(p: P3, r: Float): Spot? ; val source: String }        // sim asks, play answers
class Expedition(surfaces: Surfaces, eyeHeight: Float, seed: Int) {
    fun grab(hand: Int, at: P3?, eye: P3, look: P3): Grab                            // what was grabbed, or Nothing
    fun move(hand: Int, at: P3?, eye: P3, look: P3)                                  // every frame while held
    fun release(hand: Int)                                                           // tie, let go, or cancel
    fun step(dt: Float); val events: MutableList<Event>                              // drained by the chapter
}
```

## Decisions
| ADR | Decision | Layer | Status |
|---|---|---|---|
| 0001 | Simulation in plain Kotlin with an event list; views only read | Foundation | Proposed |
| 0002 | One grab path for hands and gaze, fakes go in below it | Foundation | Proposed |
| 0003 | How solid coloured things are drawn (file not written yet) | Presentation | Proposed |
| 0004 | Real surfaces through the kit's nearest-sample query, always with a stand-in | Core | Proposed |

## Performance frame
Headset target 72 fps (never measurable on the emulator). Budgets: under 60 draw calls of ours, dynamic uploads under
300 KB a frame, `update` under 4 ms on the emulator on top of the starter's, no allocation-heavy work per frame.

## Open risks
Real-hand thresholds, frame rate, passthrough look and gaze comfort: only a headset session shows them.
