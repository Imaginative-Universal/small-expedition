# Story 009: Six people, one poster

> **Epic**: rope-and-party
> **Status**: Ready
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

- [ ] AC-S9a **[A]** In a screenshot from the player's eye each of the six climbers can be told apart by colour, and the rope, the flag and the camp can be found at a glance.
- [ ] AC-S9b **[A]** Logged once: our draw calls <= 60, dynamic upload <= 200 KB a frame, simulation <= 1 ms and mesh writing <= 3 ms on average on the emulator.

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

**Status**: [ ] Not yet created

## Dependencies

- Depends on: `production/epics/rope-and-party/story-006-wind.md`
- Unlocks: None
