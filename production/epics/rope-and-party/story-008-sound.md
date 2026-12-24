# Story 008: A sound for everything

> **Epic**: rope-and-party
> **Status**: Ready
> **Layer**: Presentation
> **Type**: Visual/Feel
> **Estimate**: S
> **Build step**: core
> **Manifest Version**: N/A (no control manifest at this tier)
> **Last Updated**: 2026-12-24

## Context

**GDD**: `design/gdd/rope-and-party.md`
**Requirement**: `TR-rope-and-party-008`

**ADR Governing Implementation**: ADR-0001: Simulation in plain Kotlin with an event list
**ADR Decision Summary**: The rules live in `sim`, plain Kotlin, stepped by dt; others read `Run` and drain events.
**ADR Version**: 2026-12-24

**Engine**: PicoSpatial 6.2.8 | **Risk**: MEDIUM
**Engine Notes**: Every SDK call from `docs/architecture/sdk-facts.md`; nothing else without a real use in code.

## Acceptance Criteria

*Word for word from the GDD where numbered; AC-S are the story's own.*

- [ ] AC-S8a **[A]** Every event in the event list that has a sound in the GDD plays one: the log names each sound the first time it plays in a run, the scripted runs taken together play them all, and none fails to load.
- [ ] AC-S8b **[A]** The wind bed rises in the warning, from its side, before the blow, and is silent while the menu is open.

## Implementation Notes

- `play` straight after `synth` returns 0: retry loops until their stream is not 0. `setVolume` resets the pan unless passed.
- How it sounds cannot be verified here: nobody can listen on the emulator run.
- Every number comes from `sim/Tuning.kt`, with the GDD's names and values.

## Out of Scope

- music

## Files

- `app/src/main/java/com/jamesashley/expedition/audio/Sounds.kt`
- `kit/src/main/java/com/jamesashley/expedition/kit/audio/Sfx.kt`
- `app/src/main/java/com/jamesashley/expedition/audio/Snd.kt`
- `app/src/main/java/com/jamesashley/expedition/audio/Tape.kt`
- `app/src/main/java/com/jamesashley/expedition/play/Autoplay.kt`

## QA Test Cases

*N/A — no qa-lead specs at this tier; implement against the Acceptance Criteria above*

## Test Evidence

**Story Type**: Visual/Feel
**Required evidence**:
- Emulator run with the autoplay steps named in the log, screenshots looked at and kept in `production/qa/evidence/story-008-sound/`

**Status**: [ ] Not yet created

## Dependencies

- Depends on: `production/epics/rope-and-party/story-001-rope.md`
- Unlocks: None
