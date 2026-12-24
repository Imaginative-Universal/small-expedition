# Story 007: Dusk, the result and the panels

> **Epic**: rope-and-party
> **Status**: Complete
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

- [x] AC-9 **[A]** A full run with all six at flag 3 shows the result panel. Its Restart, pressed by the fake hand, starts a new run in `Camp` without the title.
- [x] AC-10 **[A]** Opening the menu bar for 5 s changes neither daylight nor any climber's position.
- [x] AC-19 **[U]** Daylight reaching 0 in `Second` or `Third` gives `Done` with the right flag and count.
- [x] AC-S7a **[A]** The title shows the name of the game and leads to the camp; title, result and menu panels are in the poster theme, in English.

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

**Status**: [x] In `production/qa/evidence/story-007-result/`, app code 81132bc

## Dependencies

- Depends on: `production/epics/rope-and-party/story-006-wind.md`
- Unlocks: None

## Completion Notes
**Completed**: 2026-12-24 (closed about 07:13; two runs after that, 08:07 and 08:15, showed a fault in it, fixed and shown again by 08:46)
**Criteria**: 4/4 passing (a real pinch on a panel button: pending owner headset review)
**Deviations**: ADVISORY: the result panel is near the left edge of the view, and button lettering is mixed (TD-010). ADVISORY: leaving the app does not pause the game (TD-001). FIXED after the close: a stray poke by the system just after a start could open "START AGAIN?" and leave the game paused; the bar now takes no press in its first 2 s (81132bc, `docs/architecture/sdk-facts.md` section 10)
**Test Evidence**: RunTest (7) and ResultTextTest (9), all passing; autoplay steps 0, 12 to 14, 27 and 29 to 33 in `production/qa/evidence/story-007-result/log.txt`; pictures 01 to 08, opened; AC-S7a PASS by the art-director agent
**Reviewed by**: the stray-poke fix by the lead-programmer agent, 08:50: APPROVED (guard tested by a made-up press; no real stray poke met the bar in the r11 runs); before that /code-review (lead-programmer agent, 05:09: CHANGES REQUIRED; its blocking findings fixed before the first run); criteria checked three times by the qa-lead agent

## Calls beyond the design
- The menu opens 0.46 m away, in front of the mountain (`kit/Host.kt`) · kept by the lead, pending owner headset review, 2026-12-24
- Restart and Quit ask first, the safe answer on top; Quit says "This climb will not be kept." (`kit/Host.kt`) · kept by the lead, pending owner headset review, 2026-12-24
- Words of the result panel, such as "DUSK · FOUR REACHED FLAG 2" (`ui/ResultText.kt`) · kept by the lead, pending owner headset review, 2026-12-24
