# Epic: Rope and Party (the slice)

> **Layer**: Feature
> **GDD**: design/gdd/rope-and-party.md
> **Architecture Module**: `sim`, `play`, `view`, `ui`, `audio` (docs/architecture/architecture.md)
> **Status**: Complete
> **Governing ADRs**: ADR-0001, ADR-0002, ADR-0003, ADR-0004 (all Accepted)
> **Engine Risk**: MEDIUM

One epic for the slice: title, 30 s of learning, 2-3 minutes of the loop, one second idea (wind and rescue), sound, a themed panel
with Restart and Quit, and autoplay through every step.

## Stories

| # | Story | Type | Status | ADR |
|---|-------|------|--------|-----|
| 001 | [A rope between your fingers](story-001-rope.md) | Integration | Complete | ADR-0001, ADR-0002, ADR-0003, ADR-0004 |
| 002 | [The party and the first summit](story-002-party.md) | Integration | Complete | ADR-0001, ADR-0003 |
| 003 | [The room is the mountain](story-003-mountain.md) | Logic | Complete | ADR-0001, ADR-0004 |
| 004 | [Too steep, and taking it back](story-004-steep.md) | Integration | Complete | ADR-0001, ADR-0003 |
| 005 | [A rope where you look](story-005-look.md) | Integration | Complete | ADR-0002 |
| 006 | [Wind and rescue](story-006-wind.md) | Integration | Complete | ADR-0001, ADR-0002 |
| 007 | [Dusk, the result and the panels](story-007-result.md) | UI | Complete | ADR-0001, ADR-0002 |
| 008 | [A sound for everything](story-008-sound.md) | Visual/Feel | Complete | ADR-0001 |
| 009 | [Six people, one poster](story-009-figures.md) | Visual/Feel | Complete | ADR-0003 |

## Definition of Done
Every story closed with run evidence in `production/qa/evidence/`; the whole unit suite passes; one unbroken autoplay run from the
title to the result and through Restart, with every step in the log and no `FATAL EXCEPTION` or `frame failed`.
