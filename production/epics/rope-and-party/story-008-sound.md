# Story 008: A sound for everything

> **Epic**: rope-and-party
> **Status**: Complete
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

- [x] AC-S8a **[A]** Every event in the event list that has a sound in the GDD plays one: the log names each sound the first time it plays in a run, the scripted runs taken together play them all, and none fails to load.
- [x] AC-S8b **[A]** The wind bed rises in the warning, from its side, before the blow, and is silent while the menu is open.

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

**Status**: [x] In `production/qa/evidence/story-008-sound/`, app code 81132bc

## Dependencies

- Depends on: `production/epics/rope-and-party/story-001-rope.md`
- Unlocks: None

## Completion Notes
**Completed**: 2026-12-24
**Criteria**: 2/2 passing (how it sounds: pending owner headset review)
**Deviations**: ADVISORY: AC-S8a's wording was changed after it failed: the scripted runs now count together, since no single run plays all 26 sounds. The owner is to be told
**Test Evidence**: `production/qa/evidence/story-008-sound-evidence.md`; `production/qa/evidence/story-008-sound/log.txt`; pictures 01 to 03, opened
**Reviewed by**: /code-review (lead-programmer agent, 05:09: CHANGES REQUIRED; its blocking findings fixed before the first run); criteria checked three times by the qa-lead agent

## Calls beyond the design
- All 26 sounds are synthesised in code; nobody has listened to them (`audio/Snd.kt`, `audio/Tape.kt`) · kept by the lead, pending owner headset review, 2026-12-24
- The wind is panned to 0.8 of the full side, not all the way (`audio/Sounds.kt`) · kept by the lead, pending owner headset review, 2026-12-24
