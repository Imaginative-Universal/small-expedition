# Technical-director review of the slice architecture, 2026-12-24

Verdict: CONCERNS (seven changes before any code; none restructures anything). From reading source; nothing built or run. None of these changes has been made yet, except the ADR status lines (6).
The sim/play/view split, the injected `Surfaces` and fakes below the input path are right and stay.

1. **architecture.md, Key boundaries: no read model.** First commit is `sim/Api.kt`, signatures only: `Tuning`, `P3`, `Phase`, read-only `Anchor`, `Rope` (with steep spans), `Climber`, `Pull` (end, preview kind, taut), meter, daylight, gust, the sealed `Event` list, `Expedition(..., startAt: Phase)` for short emulator runs. Frozen; changes go through the lead.
2. **ADR-0004: "never fails" is sound, but the real-surface part comes out empty.** Stones are fixed template points, so a flag moved more than a few cm fails validation and reverts; flag 3 never reaches a wall. A solve at chapter build sees only wall planes or the made-up room; the scan mesh arrives later through `RoomSource.poll` (RoomModel.kt:250-288). Change: stones per pair, `stonesFor(a, b)`, hops = max(ceil(h/0.25), ceil(d/0.5)), zigzagged; reject a snap needing more than two stones. Start `RoomSource` in `TheGame.shared()`. Solve each flag when it appears; placed anchors never move (reword the GDD edge case). Allowances go in `Tuning` and in the GDD's Tuning Knobs.
3. **Rules the interface cannot express:**
   - Far pull to a looked-at real surface: `near(p, r)` has no ray. Add `Surfaces.along(eye, look, max): Spot?`. The GDD must say how far away a far peg sits.
   - Release and tracking loss: `release(hand)` can only tie, and both Grabber (ADR-0002) and sim (ADR-0001) claim the 0.5 s. The sim owns it: Grabber passes `at = null` and calls `release` only on pinch-open; strike "the loss grace" from ADR-0002.
   - Up-facing catch ledges: kit normals follow triangle winding (RoomModel.kt:142), sign unchecked. `RoomSurfaces` flips the normal toward the eye.
   - AC8 Restart at the camp: the kit's Restart rebuilds the scene (Host.kt:245) and `TheGame.first()` returns the title. The result panel's Restart is `game.go(CLIMB)`; `first()` returns CLIMB once the title has been passed in this process.
4. **ADR-0002: "the emulator proves the shipped path" is false at the pinch.** Real hands: hysteresis 0.85/0.5 (Hands.kt:103). Fake hands: `pinch[0] > 0.8`, none (Host.kt:329). Grabber takes the pinch only from `Chapter.hand()` and acts in `update()`; the fake path gets the same hysteresis. `fakeLook` goes in after Host.kt:305, and autoplay sets it every frame (the emulator's fixed forward gaze can trigger the look dwell).
5. **Performance frame: no measurement stated.** Upload budget 180 KB a frame. Update: the kit's `frames:` line (Host.kt:347), which excludes `hand()` and `autoplay()`; baseline from the starter run. Draw calls and upload bytes (vertices x 44) logged once at build. "0 gaps over 50 ms in a full autoplay run" replaces "no allocation-heavy work". 72 fps: `headset_perf.sh`, at the owner's review only.
6. **ADR status lines** named the technical-director and specialist as decision makers; neither was consulted. Set to Proposed; the technical-director accepts once 1-4 are in the text.
7. **GDD table row 2:** L is 0.50, not 0.51.

No decision is unnecessary. First cut if late: the mixed near/far switch.

## Build order (one emulator run each; the lead alone runs Gradle and alone edits `Climb.kt` and `TheGame.kt`)
0 `Api.kt`, `Climb` skeleton, kit `fakeLook` · 1 rope between pegs, meter · 2 party, air template, flag 1 · 3 surfaces · 4 steep, take back, flag 2 · 5 gaze, flag 3 · 6 gusts, rescue · 7 daylight, result, panel.

## Parallel lanes with no shared files
`sim/*` and its tests · `view/*` · `play/Grabber`, `RoomSurfaces`, `Autoplay` and the kit · `audio/*`, `ui/*`.
A JVM test that plays a whole run through `grab/move/release` gates each step before the emulator.
