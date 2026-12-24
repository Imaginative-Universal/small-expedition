# Story 001: A rope between your fingers

> **Epic**: rope-and-party
> **Status**: Complete
> **Layer**: Core
> **Type**: Integration
> **Estimate**: M
> **Build step**: core
> **Manifest Version**: N/A (no control manifest at this tier)
> **Last Updated**: 2026-12-24

## Context

**GDD**: `design/gdd/rope-and-party.md`
**Requirement**: `TR-rope-and-party-001`

**ADR Governing Implementation**: ADR-0001: Simulation in plain Kotlin with an event list; ADR-0002: One grab path for hands and gaze; ADR-0003: Solid, unlit, baked light; ADR-0004: Real surfaces with stand-ins
**ADR Decision Summary**: The rules live in `sim`, plain Kotlin, stepped by dt; others read `Run` and drain events. Grabber passes the kit pinch and the gaze to the simulation; fakes go in below it; the sim owns every timer. Everything of ours in 3D is opaque `flat()`, linear vertex colours, light baked per vertex; moving things in `Solids` meshes. Ask `Surfaces` what is near; null is always legal; the untouched template is always a valid climb.
**ADR Version**: 2026-12-24

**Engine**: PicoSpatial 6.2.8 | **Risk**: MEDIUM
**Engine Notes**: Every SDK call from `docs/architecture/sdk-facts.md`; nothing else without a real use in code.

## Acceptance Criteria

*Word for word from the GDD where numbered; AC-S are the story's own.*

- [x] AC-11 **[U]** Every row of the worked table: m, L and e within 0.01 (d and h from the table positions), red within 1 point. Coils 0.79 and 1.25.
- [x] AC-15 **[U]** Grab order: one case for each step and column of rule 2, plus one with an object at 0.14 m from the hand (hand decides) and at 0.16 m (gaze decides).
- [x] AC-16 **[U]** Hand lost for 0.4 s and back closed: the pull goes on. Back open, or lost for 0.6 s: it recoils and the meter is unchanged.
- [x] AC-S1a **[A]** The fake hand pinches the coil and pulls: the rope hangs drooping from the camp to the fingers on every frame, loops leave the coil, and letting go in the air makes a peg.

## Implementation Notes

- `sim/Api.kt` first, signatures only, then frozen (architecture.md, The contract).
- Grabber takes the pinch only from `Chapter.hand()`; `release` only for a tracked hand seen to open.
- The kit changes of ADR-0002 are compiled here for the first time.
- Every number comes from `sim/Tuning.kt`, with the GDD's names and values.

## Out of Scope

- party (002), real surfaces (003), red paint and taking back (004), ghost and far pull (005)

## Files

- `app/src/main/java/com/jamesashley/expedition/sim/Api.kt`
- `app/src/main/java/com/jamesashley/expedition/sim/Tuning.kt`
- `app/src/main/java/com/jamesashley/expedition/sim/Ropes.kt`
- `app/src/main/java/com/jamesashley/expedition/sim/Expedition.kt`
- `app/src/main/java/com/jamesashley/expedition/play/Climb.kt`
- `app/src/main/java/com/jamesashley/expedition/play/Grabber.kt`
- `app/src/main/java/com/jamesashley/expedition/play/Autoplay.kt`
- `app/src/main/java/com/jamesashley/expedition/view/Live.kt`
- `kit/src/main/java/com/jamesashley/expedition/kit/scene/Solids.kt`
- `kit/src/main/java/com/jamesashley/expedition/kit/Host.kt`
- `kit/src/main/java/com/jamesashley/expedition/kit/platform/Hands.kt`
- `kit/src/main/java/com/jamesashley/expedition/kit/Press.kt`
- `app/src/main/java/com/jamesashley/expedition/TheGame.kt`
- `app/src/test/java/com/jamesashley/expedition/sim/RopeTest.kt`
- `app/src/test/java/com/jamesashley/expedition/sim/GrabTest.kt`

## QA Test Cases

*N/A — no qa-lead specs at this tier; implement against the Acceptance Criteria above*

## Test Evidence

**Story Type**: Integration
**Required evidence**:
- Unit: `app/src/test/java/com/jamesashley/expedition/sim/RopeTest.kt`, `app/src/test/java/com/jamesashley/expedition/sim/GrabTest.kt`: must exist and pass
- Emulator run with the autoplay steps named in the log, screenshots looked at and kept in `production/qa/evidence/story-001-rope/`

**Status**: [x] In `production/qa/evidence/story-001-rope/`, app code 79dc523

## Dependencies

- Depends on: None
- Unlocks: `production/epics/rope-and-party/story-002-party.md`, `production/epics/rope-and-party/story-003-mountain.md`, `production/epics/rope-and-party/story-008-sound.md`

## Completion Notes
**Completed**: 2026-12-24
**Criteria**: 4/4 passing (0 deferred criteria; real hands: pending owner headset review)
**Deviations**: None
**Test Evidence**: RopeTest (12) and GrabTest (24), all passing; autoplay steps 1 and 23 in `production/qa/evidence/story-001-rope/log.txt`; pictures 01 to 03, opened
**Reviewed by**: /code-review (lead-programmer agent, 05:09: CHANGES REQUIRED; its blocking findings fixed before the first run); criteria checked three times by the qa-lead agent

## Calls beyond the design
- Opening the fingers needs a wider gap than closing them, so that a pinch does not flicker (`kit/platform/Hands.kt`) · kept by the lead, pending owner headset review, 2026-12-24
- A hand still closed from pressing a panel button grabs nothing on the mountain (`play/Grabber.kt`) · kept by the lead, pending owner headset review, 2026-12-24
