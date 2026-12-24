# Story 004: Too steep, and taking it back

> **Epic**: rope-and-party
> **Status**: Complete
> **Layer**: Feature
> **Type**: Integration
> **Estimate**: M
> **Build step**: core
> **Manifest Version**: N/A (no control manifest at this tier)
> **Last Updated**: 2026-12-24

## Context

**GDD**: `design/gdd/rope-and-party.md`
**Requirement**: `TR-rope-and-party-004`

**ADR Governing Implementation**: ADR-0001: Simulation in plain Kotlin with an event list; ADR-0003: Solid, unlit, baked light
**ADR Decision Summary**: The rules live in `sim`, plain Kotlin, stepped by dt; others read `Run` and drain events. Everything of ours in 3D is opaque `flat()`, linear vertex colours, light baked per vertex; moving things in `Solids` meshes.
**ADR Version**: 2026-12-24

**Engine**: PicoSpatial 6.2.8 | **Risk**: MEDIUM
**Engine Notes**: Every SDK call from `docs/architecture/sdk-facts.md`; nothing else without a real use in code.

## Acceptance Criteria

*Word for word from the GDD where numbered; AC-S are the story's own.*

- [x] AC-2 **[A]** Given flag 2, when a rope is tied straight from flag 1 to flag 2, then its upper part is red during the pull, the front climber tugs it and returns to flag 1, and nobody reaches flag 2 by it.
- [x] AC-3 **[A]** When that rope is pinched outside a gust, moved 0.15 m and released, then it is off within 1.2 s and the meter is back to its earlier value (±0.001).
- [x] AC-4 **[A]** When both hops by the stone are tied, then flag 3 and its coil (1.25 ±0.01) appear on the next frame, the two ropes cannot be taken back, and flag 2 is planted within 35 s.

## Implementation Notes

- GDD rules 5, 6, 7 and 9 (flag 2).
- The view draws red from `slope(t)`; it never repeats the droop formula.
- Every number comes from `sim/Tuning.kt`, with the GDD's names and values.

## Out of Scope

- gusts (006)

## Files

- `app/src/main/java/com/jamesashley/expedition/sim/Ropes.kt`
- `app/src/main/java/com/jamesashley/expedition/sim/Party.kt`
- `app/src/main/java/com/jamesashley/expedition/view/Live.kt`
- `app/src/test/java/com/jamesashley/expedition/sim/SteepTest.kt`

## QA Test Cases

*N/A — no qa-lead specs at this tier; implement against the Acceptance Criteria above*

## Test Evidence

**Story Type**: Integration
**Required evidence**:
- Unit: `app/src/test/java/com/jamesashley/expedition/sim/SteepTest.kt`: must exist and pass
- Emulator run with the autoplay steps named in the log, screenshots looked at and kept in `production/qa/evidence/story-004-steep/`

**Status**: [x] In `production/qa/evidence/story-004-steep/`, app code 81132bc

## Dependencies

- Depends on: `production/epics/rope-and-party/story-002-party.md`, `production/epics/rope-and-party/story-003-mountain.md`
- Unlocks: `production/epics/rope-and-party/story-005-look.md`

## Completion Notes
**Completed**: 2026-12-24
**Criteria**: 3/3 passing
**Deviations**: None
**Test Evidence**: SteepTest (9), all passing; autoplay steps 3 to 6 and "walked back to flag 1" in `production/qa/evidence/story-004-steep/log.txt`; pictures 01 to 03, opened
**Reviewed by**: /code-review (lead-programmer agent, 05:09: CHANGES REQUIRED; its blocking findings fixed before the first run); criteria checked three times by the qa-lead agent

## Calls beyond the design
- none beyond the design (read: the GDD's rules and the files above)
