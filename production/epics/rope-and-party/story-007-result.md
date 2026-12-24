# Story 007: Dusk, the result and the panels

> **Epic**: rope-and-party
> **Status**: Ready
> **Layer**: Presentation
> **Type**: UI
> **Estimate**: M
> **Build step**: core
> **Manifest Version**: N/A (no control manifest at this tier)
> **Last Updated**: 2026-12-24

## Context

**GDD**: `design/gdd/rope-and-party.md`
**Requirement**: `TR-rope-and-party-007`

**ADR Governing Implementation**: ADR-0001: Simulation in plain Kotlin with an event list; ADR-0002: One grab path for hands and gaze
**ADR Decision Summary**: The rules live in `sim`, plain Kotlin, stepped by dt; others read `Run` and drain events. Grabber passes the kit pinch and the gaze to the simulation; fakes go in below it; the sim owns every timer.
**ADR Version**: 2026-12-24

**Engine**: PicoSpatial 6.2.8 | **Risk**: MEDIUM
**Engine Notes**: Every SDK call from `docs/architecture/sdk-facts.md`; nothing else without a real use in code.

## Acceptance Criteria

*Word for word from the GDD where numbered; AC-S are the story's own.*

- [ ] AC-9 **[A]** A full run with all six at flag 3 shows the result panel. Its Restart, pressed by the fake hand, starts a new run in `Camp` without the title.
- [ ] AC-10 **[A]** Opening the menu bar for 5 s changes neither daylight nor any climber's position.
- [ ] AC-19 **[U]** Daylight reaching 0 in `Second` or `Third` gives `Done` with the right flag and count.
- [ ] AC-S7a **[A]** The title shows the name of the game and leads to the camp; title, result and menu panels are in the poster theme, in English.

## Implementation Notes

- Autoplay presses the real buttons through `Press.button`.
- The result panel stands clear of the mountain; panels hide 3D behind them.
- Result Restart is `game.go(CLIMB)`; `first()` returns CLIMB once the title was passed.
- Every number comes from `sim/Tuning.kt`, with the GDD's names and values.

## Out of Scope

- sound (008)

## Files

- `app/src/main/java/com/jamesashley/expedition/ui/Panels.kt`
- `app/src/main/java/com/jamesashley/expedition/ui/Poster.kt`
- `app/src/main/java/com/jamesashley/expedition/view/TitleView.kt`
- `app/src/main/java/com/jamesashley/expedition/TheGame.kt`
- `app/src/test/java/com/jamesashley/expedition/sim/RunTest.kt`
- `app/src/main/java/com/jamesashley/expedition/ui/ResultText.kt`
- `kit/src/main/java/com/jamesashley/expedition/kit/Host.kt`
- `kit/src/main/java/com/jamesashley/expedition/kit/ui/Heading.kt`
- `app/src/test/java/com/jamesashley/expedition/ui/ResultTextTest.kt`

## QA Test Cases

*N/A — no qa-lead specs at this tier; implement against the Acceptance Criteria above*

## Test Evidence

**Story Type**: UI
**Required evidence**:
- Unit: `app/src/test/java/com/jamesashley/expedition/sim/RunTest.kt`: must exist and pass
- Emulator run with the autoplay steps named in the log, screenshots looked at and kept in `production/qa/evidence/story-007-result/`

**Status**: [ ] Not yet created

## Dependencies

- Depends on: `production/epics/rope-and-party/story-006-wind.md`
- Unlocks: None
