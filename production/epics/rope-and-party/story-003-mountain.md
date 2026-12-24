# Story 003: The room is the mountain

> **Epic**: rope-and-party
> **Status**: Complete
> **Layer**: Core
> **Type**: Logic
> **Estimate**: M
> **Build step**: core
> **Manifest Version**: N/A (no control manifest at this tier)
> **Last Updated**: 2026-12-24

## Context

**GDD**: `design/gdd/rope-and-party.md`
**Requirement**: `TR-rope-and-party-003`

**ADR Governing Implementation**: ADR-0001: Simulation in plain Kotlin with an event list; ADR-0004: Real surfaces with stand-ins
**ADR Decision Summary**: The rules live in `sim`, plain Kotlin, stepped by dt; others read `Run` and drain events. Ask `Surfaces` what is near; null is always legal; the untouched template is always a valid climb.
**ADR Version**: 2026-12-24

**Engine**: PicoSpatial 6.2.8 | **Risk**: MEDIUM
**Engine Notes**: Every SDK call from `docs/architecture/sdk-facts.md`; nothing else without a real use in code.

## Acceptance Criteria

*Word for word from the GDD where numbered; AC-S are the story's own.*

- [x] AC-12 **[U]** Empty room (surfaces answer "none"): the solver returns every table position within 0.002 m, a free rope end makes a peg, and a scripted run through `grab/move/release` puts all six at flag 3 before dusk.
- [x] AC-13 **[U]** Real surface: with a fixture shelf 0.06 m from the released end, the rope ties to a catch on the shelf and spends only its length; with the shelf 0.12 m away it makes a peg and spends 0.15 more.
- [x] AC-14 **[U]** Snap: a fixture spot that keeps rule 10.5 within `snap3` moves flag 3 onto it; one that makes the direct rope m < 1.25, or needs more than two stones, is refused. Camp snaps to a fixture table and flag 1 keeps its offset.
- [x] AC-S3a **[A]** The log says, per flag, how many anchors sit on real surfaces of the emulator room, and the run plays whatever the number is.

## Implementation Notes

- `RoomSource` starts in `TheGame.shared()`, polled in `always()`.
- Flip normals toward the eye; project onto the sample plane; `virtual room` and the level surfaces of `wall planes` answer null.
- The never-fails test covers many seeds, random surfaces, and a previous flag that moved.
- Every number comes from `sim/Tuning.kt`, with the GDD's names and values.

## Out of Scope

- rotation search if late (first in the cut order)

## Files

- `app/src/main/java/com/jamesashley/expedition/sim/Mountain.kt`
- `app/src/main/java/com/jamesashley/expedition/play/RoomSurfaces.kt`
- `app/src/test/java/com/jamesashley/expedition/sim/MountainTest.kt`
- `app/src/test/java/com/jamesashley/expedition/sim/WholeRunTest.kt`

## QA Test Cases

*N/A — no qa-lead specs at this tier; implement against the Acceptance Criteria above*

## Test Evidence

**Story Type**: Logic
**Required evidence**:
- Unit: `app/src/test/java/com/jamesashley/expedition/sim/MountainTest.kt`, `app/src/test/java/com/jamesashley/expedition/sim/WholeRunTest.kt`: must exist and pass
- Emulator run with the autoplay steps named in the log, screenshots looked at and kept in `production/qa/evidence/story-003-mountain/`

**Status**: [x] In `production/qa/evidence/story-003-mountain/`, app code 81132bc

## Dependencies

- Depends on: `production/epics/rope-and-party/story-001-rope.md`
- Unlocks: `production/epics/rope-and-party/story-004-steep.md`

## Completion Notes
**Completed**: 2026-12-24
**Criteria**: 4/4 passing as written
**Deviations**: ADVISORY: no anchor has sat on a real surface in a running app: 0 of 2 at every flag in every emulator run, so "whatever the number is" is shown for 0 only (TD-006). ADVISORY: flag 3 snaps only to walls (TD-009)
**Test Evidence**: MountainTest (17) and WholeRunTest (5, 200 random rooms), all passing; `FlagShown` lines in `production/qa/evidence/story-003-mountain/log.txt`; pictures 01 and 02, opened
**Reviewed by**: /code-review (lead-programmer agent, 05:09: CHANGES REQUIRED; its blocking findings fixed before the first run); criteria checked three times by the qa-lead agent

## Calls beyond the design
- The camp waits up to a few seconds for the room scan before it is placed (`play/Climb.kt`) · kept by the lead, pending owner headset review, 2026-12-24
