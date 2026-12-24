# Story 009: Six people, one poster

> **Epic**: rope-and-party
> **Status**: Complete
> **Layer**: Presentation
> **Type**: Visual/Feel
> **Estimate**: M
> **Build step**: core
> **Manifest Version**: N/A (no control manifest at this tier)
> **Last Updated**: 2026-12-24

## Context

**GDD**: `design/gdd/rope-and-party.md`
**Requirement**: `TR-rope-and-party-009`

**ADR Governing Implementation**: ADR-0003: Solid, unlit, baked light
**ADR Decision Summary**: Everything of ours in 3D is opaque `flat()`, linear vertex colours, light baked per vertex; moving things in `Solids` meshes.
**ADR Version**: 2026-12-24

**Engine**: PicoSpatial 6.2.8 | **Risk**: MEDIUM
**Engine Notes**: Every SDK call from `docs/architecture/sdk-facts.md`; nothing else without a real use in code.

## Acceptance Criteria

*Word for word from the GDD where numbered; AC-S are the story's own.*

- [x] AC-S9a **[A]** In a screenshot from the player's eye each of the six climbers can be told apart by colour, and the rope, the flag and the camp can be found at a glance.
- [x] AC-S9b **[A]** Logged once: our draw calls <= 60, dynamic upload <= 200 KB a frame, simulation <= 1 ms and mesh writing <= 3 ms on average on the emulator.

## Implementation Notes

- The six and their habits: GDD rule 16. Palette: Visual/Audio Requirements.
- Judge from screenshots over the emulator room: solid, not pale (linear colours), nothing additive.
- Every number comes from `sim/Tuning.kt`, with the GDD's names and values.

## Out of Scope

- headset look: the owner's review

## Files

- `app/src/main/java/com/jamesashley/expedition/view/Puppet.kt`
- `app/src/main/java/com/jamesashley/expedition/view/Props.kt`
- `app/src/main/java/com/jamesashley/expedition/view/Paint.kt`
- `app/src/main/java/com/jamesashley/expedition/view/ClimbView.kt`
- `app/src/main/java/com/jamesashley/expedition/view/TitleView.kt`
- `app/src/main/java/com/jamesashley/expedition/view/Live.kt`

## QA Test Cases

*N/A — no qa-lead specs at this tier; implement against the Acceptance Criteria above*

## Test Evidence

**Story Type**: Visual/Feel
**Required evidence**:
- Emulator run with the autoplay steps named in the log, screenshots looked at and kept in `production/qa/evidence/story-009-figures/`

**Status**: [x] In `production/qa/evidence/story-009-figures/`, app code 81132bc

## Dependencies

- Depends on: `production/epics/rope-and-party/story-006-wind.md`
- Unlocks: None

## Completion Notes
**Completed**: 2026-12-24
**Criteria**: 2/2 passing (scale, colour and frame rate on a headset: pending owner headset review)
**Deviations**: ADVISORY: open polish from the art-director, the six at flag 3 being too small first (TD-010). ADVISORY: the SDK's upload call takes 10 to 19 ms a frame on the emulator, which AC-S9b has no limit for (TD-012), and blocks for over 100 ms once or more in every run (TD-011)
**Test Evidence**: `production/qa/evidence/story-009-figures-evidence.md`; `production/qa/evidence/story-009-figures/log.txt`; pictures 01 to 04, opened; AC-S9a PASS by the art-director agent
**Reviewed by**: /code-review (lead-programmer agent, 05:09: CHANGES REQUIRED; its blocking findings fixed before the first run); criteria checked three times by the qa-lead agent

## Calls beyond the design
- Two moving meshes instead of the three ADR-0003 names, 1136 quads each (`view/ClimbView.kt`) · kept by the lead, pending owner headset review, 2026-12-24
- Faces turned away from the eye are not sent (`kit/scene/Solids.kt`) · kept by the lead, pending owner headset review, 2026-12-24
- The last sun is the poster's red, one of the twelve colours (`view/ClimbView.kt`) · kept by the lead, pending owner headset review, 2026-12-24
