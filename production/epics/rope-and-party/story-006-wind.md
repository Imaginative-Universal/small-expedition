# Story 006: Wind and rescue

> **Epic**: rope-and-party
> **Status**: Ready
> **Layer**: Feature
> **Type**: Integration
> **Estimate**: M
> **Build step**: core
> **Manifest Version**: N/A (no control manifest at this tier)
> **Last Updated**: 2026-12-24

## Context

**GDD**: `design/gdd/rope-and-party.md`
**Requirement**: `TR-rope-and-party-006`

**ADR Governing Implementation**: ADR-0001: Simulation in plain Kotlin with an event list; ADR-0002: One grab path for hands and gaze
**ADR Decision Summary**: The rules live in `sim`, plain Kotlin, stepped by dt; others read `Run` and drain events. Grabber passes the kit pinch and the gaze to the simulation; fakes go in below it; the sim owns every timer.
**ADR Version**: 2026-12-24

**Engine**: PicoSpatial 6.2.8 | **Risk**: MEDIUM
**Engine Notes**: Every SDK call from `docs/architecture/sdk-facts.md`; nothing else without a real use in code.

## Acceptance Criteria

*Word for word from the GDD where numbered; AC-S are the story's own.*

- [ ] AC-7 **[A]** First gust, rope not held: exactly one climber slips. In a second run, with that rope pinched from the warning to the end of the blow, nobody slips.
- [ ] AC-8 **[A]** When a dangling climber is pinched and raised 0.04 m, they are back on the rope. In another run, untouched, they fall when their timer ends and walk out of the tent 4 s later.
- [ ] AC-17 **[U]** Wind: on an unheld rope with e >= 0.6 for a whole blow after the first gust, a climber slips; at e = 0.5 none does; never more than two dangle; one pinch held through two gusts steadies only the first.
- [ ] AC-20 **[U]** Shortening: in `Third`, with no gust, an empty rope to flag 3 can be taken back and re-strung in two shorter ropes by a peg within the coil; a flag 2 rope cannot be taken back.

## Implementation Notes

- GDD rules 11 and 12.
- Autoplay needs both outcomes: use `startAt` or two runs in one session.
- Every number comes from `sim/Tuning.kt`, with the GDD's names and values.

## Out of Scope

- result (007)

## Files

- `app/src/main/java/com/jamesashley/expedition/sim/Weather.kt`
- `app/src/main/java/com/jamesashley/expedition/sim/Party.kt`
- `app/src/main/java/com/jamesashley/expedition/view/Puppet.kt`
- `app/src/main/java/com/jamesashley/expedition/play/Autoplay.kt`
- `app/src/test/java/com/jamesashley/expedition/sim/WindTest.kt`
- `app/src/main/java/com/jamesashley/expedition/view/Live.kt`
- `app/src/test/java/com/jamesashley/expedition/view/SightTest.kt`

## QA Test Cases

*N/A — no qa-lead specs at this tier; implement against the Acceptance Criteria above*

## Test Evidence

**Story Type**: Integration
**Required evidence**:
- Unit: `app/src/test/java/com/jamesashley/expedition/sim/WindTest.kt`: must exist and pass
- Emulator run with the autoplay steps named in the log, screenshots looked at and kept in `production/qa/evidence/story-006-wind/`

**Status**: [ ] Not yet created

## Dependencies

- Depends on: `production/epics/rope-and-party/story-005-look.md`
- Unlocks: `production/epics/rope-and-party/story-007-result.md`, `production/epics/rope-and-party/story-009-figures.md`
