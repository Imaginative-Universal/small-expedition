# ADR-0002: One grab path for hands and gaze; fakes go in below it

## Status
Proposed

(Set back to Proposed on 2026-12-24: session 1 accepted it without the reviews it names. See docs/architecture/reviews/.)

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
`Grabber` (one per hand) reads `ctx.poses`/the kit pinch and `ctx.look`, applies hysteresis and the loss grace, and calls the simulation. The simulation decides *what* is grabbed (near first, then gaze). The kit gains `ctx.fakeLook`: when set, the host puts it in `ctx.look` after the head is read. Autoplay sets only `ctx.fake[k]` and `ctx.fakeLook`.

### Implementation Guidelines
- Autoplay must never call a simulation command.
- Pinch state must come from the kit's own hysteresis (closes 0.85, opens 0.5).
- A lost hand must keep its grab for 0.5 s.
- Must log `pose:` once a second: pinch, hand point, gaze target angle.
- The kit change goes in `D:/Source/Repos/FUI-LAB-FINDINGS.md`.

## Alternatives Considered
- *System gaze-and-pinch gestures on collider entities*: proven for taps, but cannot follow a pull across the room and cannot be faked. Kept only for panels.
- *Separate autoplay commands*: would not test the input. Rejected.

## Consequences
Good: what the emulator proves is the shipped path. Bad: a player whose hands are not tracked at all can use only the panels.

## GDD Requirements Addressed
Core Rules: stringing, taking back, rescue; acceptance criteria 1, 3, 5, 6, 7.
