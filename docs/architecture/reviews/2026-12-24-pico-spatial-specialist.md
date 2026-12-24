# pico-spatial-specialist: SDK claims in the slice architecture, 2026-12-24

From source, sibling repos' notes and saved logs; nothing built or run. The facts are in `docs/architecture/sdk-facts.md`. None of the changes below has been made yet. Kit paths are under `kit/src/main/java/com/jamesashley/expedition/kit/`.

## False or unproven claims
- **ADR-0002, hysteresis 0.85/0.5:** true for real hands only; fakes use one 0.8 threshold (`Host.kt:329`).
- **ADR-0002, 0.5 s grace:** the kit clears `closed` on tracking loss (`platform/Hands.kt:100,102`). A hand that returns at pinch 0.5-0.85 reads open and would tie the rope. The technical-director's "release only on pinch-open" (review item 3) has the same hole: kit change 3 closes it.
- **ADR-0002, "`ctx.poses`/the kit pinch":** different numbers. Take the pinch from `Chapter.hand()`, act in `update()`.
- **ADR-0004, normals:** sign follows triangle winding (`platform/RoomModel.kt:141-145`); flip toward the eye. `nearest` returns a random sample: project onto its plane, or snapped ends hop.
- **ADR-0004, made-up room:** `"wall planes"` also has an invented floor and ceiling (`RoomModel.kt:60-78`).
- **ADR-0004, timing:** the scan mesh arrives 1.3-1.9 s after `start()` on the headset, 3-5 s on the emulator, permission already granted. Start `RoomSource` in `Game.shared()`.
- **architecture.md, 4 ms update budget:** not readable from the `frames:` line; the bare starter logs 8.9-12.4 ms, probably upload waiting. Time the sim and the mesh writing separately. (Corrects the technical-director's item 5.)
- **GDD:** the bar's Restart goes to the title, so the result panel needs `game.go(game.index)`. On the emulator the visible floor is at y = 0.40.

## ADR-0003 recommendation
- One look: opaque `flat()` (`scene/Fx.kt:71`), linear vertex colours, a fixed light baked per vertex. No PBR, no additive.
- Moving things: one new `Dyn` subclass, `Solids` (tube, box, ball, band), in three meshes: climbers + ring + puffs; live ropes; settled ropes, sent only on change.
- Props: `BakeMesh.quadC`.
- Cost (its arithmetic): 3 dynamic draws, 110-190 KB a frame. An entity per limb would be about 66 draws.
- Evidence: Bridge played this material on the headset at 89-91 fps. How a 3 cm figure and a 4 mm rope read over real passthrough is unproven.

## Kit changes the slice needs
1. `ctx.fakeLook`, after and outside the head block (`Host.kt:305`).
2. The same hysteresis for fake pinches.
3. Hold `closed` through a loss of up to 0.5 s.
4. The `Solids` class.
5. Pause `Sfx` with the menu; `pauseAll` has no caller in the repos searched, so it is unproven.
6. an earlier project' menu bar, which asks before Restart and Quit: its first real player hit both by accident.
7. an earlier project' `Press.kt`, so autoplay presses the real Restart button.

## Likely to waste a build or run
- `sfx.play` straight after `synth` returns 0 and is silent; retry loops each second (`arcana-lab/apps/emberring/.../EmberRing.kt:449-456`).
- `Voices` has no noise, so it cannot make wind. `setVolume` resets the pan unless it is passed.
- The starter's `TheGame.lines` is additive: shows on the emulator, draws nothing over a lit room on the headset.
- sRGB vertex colours come out pale; apply `pow(2.2)`.
- A `Dyn` mesh sent only once may never show; one whose culling box is too small vanishes.
- Chapter exceptions log as `frame failed`, not `FATAL EXCEPTION`: search the log for both.
- A pinch on a panel also reaches `hand()`.
- The emulator probably has no real surface within arm's reach: test catches with a unit-test fixture.

## JVM tests
No dependency line is missing; create `app/src/test/java`. Apprentice's identical setup passed 22 tests. JUnit 4 asserts only; keep `Log` out of `sim`.
