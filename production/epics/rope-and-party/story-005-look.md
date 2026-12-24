# Story 005: A rope where you look

> **Epic**: rope-and-party
> **Status**: Complete
> **Layer**: Feature
> **Type**: Integration
> **Estimate**: S
> **Build step**: core
> **Manifest Version**: N/A (no control manifest at this tier)
> **Last Updated**: 2026-12-24

## Context

**GDD**: `design/gdd/rope-and-party.md`
**Requirement**: `TR-rope-and-party-005`

**ADR Governing Implementation**: ADR-0002: One grab path for hands and gaze
**ADR Decision Summary**: Grabber passes the kit pinch and the gaze to the simulation; fakes go in below it; the sim owns every timer.
**ADR Version**: 2026-12-24

**Engine**: PicoSpatial 6.2.8 | **Risk**: MEDIUM
**Engine Notes**: Every SDK call from `docs/architecture/sdk-facts.md`; nothing else without a real use in code.

## Acceptance Criteria

*Word for word from the GDD where numbered; AC-S are the story's own.*

- [x] AC-5 **[A]** Ghost: in a hand pull from flag 2, when the fake gaze rests on the far stone for 0.4 s, then a ghost rope shows while the rope's end stays at the fingers, and opening the pinch ties at the far stone.
- [x] AC-6 **[A]** Gaze only: with the hand over 0.15 m from everything, look at the far stone, pinch, look at flag 3, open: a rope ties between them.

## Implementation Notes

- GDD rules 2, 3, 4, and 9 (flag 3).
- Autoplay sets `ctx.fakeLook` every frame.
- Every number comes from `sim/Tuning.kt`, with the GDD's names and values.

## Out of Scope

- gusts (006)

## Files

- `app/src/main/java/com/jamesashley/expedition/sim/Expedition.kt`
- `app/src/main/java/com/jamesashley/expedition/play/Autoplay.kt`
- `app/src/main/java/com/jamesashley/expedition/view/Live.kt`
- `app/src/test/java/com/jamesashley/expedition/sim/LookTest.kt`

## QA Test Cases

*N/A — no qa-lead specs at this tier; implement against the Acceptance Criteria above*

## Test Evidence

**Story Type**: Integration
**Required evidence**:
- Unit: `app/src/test/java/com/jamesashley/expedition/sim/LookTest.kt`: must exist and pass
- Emulator run with the autoplay steps named in the log, screenshots looked at and kept in `production/qa/evidence/story-005-look/`

**Status**: [x] In `production/qa/evidence/story-005-look/`, app code 79dc523

## Dependencies

- Depends on: `production/epics/rope-and-party/story-004-steep.md`
- Unlocks: `production/epics/rope-and-party/story-006-wind.md`

## Completion Notes
**Completed**: 2026-12-24
**Criteria**: 2/2 passing (how the gaze feels with real eyes: pending owner headset review)
**Deviations**: None
**Test Evidence**: LookTest (8), all passing; autoplay steps 7 and 8 in `production/qa/evidence/story-005-look/log.txt`; pictures 01 to 03, opened
**Reviewed by**: /code-review (lead-programmer agent, 05:09: CHANGES REQUIRED; its blocking findings fixed before the first run); criteria checked three times by the qa-lead agent

## Calls beyond the design
- none beyond the design (read: the GDD's rules and the files above)
