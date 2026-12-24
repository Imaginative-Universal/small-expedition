# ADR-0002: One grab path for hands and gaze; fakes go in below it

## Status
Accepted

(Accepted by the technical-director, 2026-12-24.)

## Date
2026-12-24

## Last Verified
2026-12-24

## Decision Makers
Lead, pico-spatial-specialist (SDK facts), technical-director (design review)

## Summary
Everything must work by hand and by look-and-pinch, and must be playable by autoplay on an emulator with no hands and a fixed gaze. One class turns pinch, hand point and look line into grab, move and release; fakes replace the tracker data below it.

## Engine Compatibility
| Field | Value |
|---|---|
| **Engine** | PicoSpatial 6.2.8 |
| **Domain** | Input |
| **Layer** | Foundation |
| **Knowledge Risk** | MEDIUM |
| **References Consulted** | `docs/architecture/sdk-facts.md`, `D:/Source/Repos/studio-experiment/capability-sheet.md` |
| **Post-Cutoff APIs Used** | Only those cited in `sdk-facts.md` |
| **Verification Required** | Real hands and real eyes on a headset |

## ADR Dependencies
| Field | Value |
|---|---|
| **Depends On** | None |

## Context
The kit already writes fake hands into the same joints as real ones, but the emulator's gaze is fixed and the kit has no fake gaze. Three separate input paths would mean testing one and shipping another.

## Decision
`Grabber` takes each hand's pinch only from `Chapter.hand()`, stores it, and in `update()` calls the simulation with it and `ctx.look`. It holds no rule and no timer. The simulation decides *what* is grabbed (hand first, then gaze) and owns the 0.5 s loss grace. Autoplay sets only `ctx.fake[k]` and `ctx.fakeLook`.

The kit changes, so that fakes and real hands obey the same rule:
1. `ctx.fakeLook: Vector3?`, applied after and outside the head block (`Host.kt:305`).
2. The fake pinch gets the real one's hysteresis, 0.85 / 0.5; today it is a single 0.8 (`Host.kt:329`).
3. `closed` survives a tracking loss of up to 0.5 s; today it is cleared (`Hands.kt:100,102`), so a hand that returns at pinch 0.5-0.85 reads open and would tie the rope.
   The kit's hold must last at least as long as the simulation's grace.
4. Sound pauses with the menu.

### Implementation Guidelines
- Autoplay must never call a simulation command.
- `Grabber` must call `release` only when a *tracked* hand's pinch is open; while the hand is lost it calls `move` with `at = null`. A lost hand never ties a rope.
- `ctx.poses` is for the log only: its pinch is a different number from the kit pinch.
- A new grab must be ignored while a visible panel is under the pinch point or the gaze: a press on the bar also reaches `hand()`.
- Autoplay must set `ctx.fakeLook` every frame: the emulator's fixed forward gaze would otherwise trigger look rules.
- Must log `pose:` once a second: pinch, hand point, gaze target angle.
- The kit change goes in `D:/Source/Repos/FUI-LAB-FINDINGS.md`.

## Alternatives Considered
- *System gaze-and-pinch gestures on collider entities*: proven for taps, but cannot be faked, so autoplay would not test it. Kept only for panels.
- *Separate autoplay commands*: would not test the input. Rejected.

## Consequences
Good: from the kit's pinch upward, what the emulator proves is the shipped path. The tracker's own pinch value and its noise are not proven there. Bad: a player whose hands are not tracked at all can use only the panels.

## GDD Requirements Addressed
Core Rules: stringing, taking back, rescue; acceptance criteria 1, 3, 5, 6, 7.
