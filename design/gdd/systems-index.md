# Systems Index: Small Expedition

> **Status**: Approved for the slice
> **Created**: 2026-12-24
> **Last Updated**: 2026-12-24
> **Source Concept**: design/gdd/game-concept.md

## Overview
One verb (string a rope), one rule (droop makes ropes steep), one resource (rope), one clock (daylight). By owner
instruction only the core system gets a design document: `rope-and-party.md` holds ropes, the party, gusts, rescue, the
run's phases and daylight, because none of them can be tuned alone. The others are thin and are specified in one line
each below; a story for one of them carries its own acceptance criteria.

- **Hands and gaze input**: turns pinches (near) and look-and-pinch (far) into grab, pull, release on a target.
- **Anchors and mountain solver**: places camp, stones and flags on real surfaces where it can, in the air where it cannot, and proves the climb possible.
- **Figures and scenery**: six climbers, tent, coil, stones, pegs, flags, rope, chalk, wind streaks; code-made shapes.
- **Panels**: title, result, the kit's Menu / Restart / Quit bar, all in the poster theme.
- **Sound**: one synthesised sound per action, wind bed, footsteps.
- **Autoplay** (inferred): fake hands and fake gaze play the whole run through the real input path.

## Systems Enumeration
| # | System Name | Category | Priority | Status | Design Doc | Depends On |
|---|-------------|----------|----------|--------|------------|------------|
| 1 | Rope and party | Gameplay | MVP | Needs Revision | design/gdd/rope-and-party.md | Anchors and mountain solver |
| 2 | Anchors and mountain solver | Core | MVP | Not Started | — (contract in 1) | Kit RoomModel |
| 3 | Hands and gaze input (inferred) | Core | MVP | Not Started | — (contract in 1) | Kit HandRig, Head |
| 4 | Figures and scenery | UI | MVP | Not Started | — | Rope and party |
| 5 | Panels | UI | MVP | Not Started | — | Rope and party |
| 6 | Sound | Audio | MVP | Not Started | — | Rope and party |
| 7 | Autoplay (inferred) | Meta | MVP | Not Started | — | Hands and gaze input |
| 8 | Zip lines, rope reuse, night camps, daily seeds | Gameplay | Full Vision | Not Started | — | Rope and party |

## Priority Tiers
| Tier | Definition |
|------|------------|
| **MVP** | The slice due 2026-12-24 20:00 |
| **Full Vision** | After the slice; out of scope in the brief |

## Dependency Map
- **Foundation**: kit (hands, head, room, chapters, dynamic meshes, sound), tuning numbers.
- **Core**: anchors and mountain solver · hands and gaze input.
- **Feature**: rope and party.
- **Presentation**: figures and scenery · panels · sound.
- **Polish**: autoplay.

No cycles: the simulation never calls the view, sound or input; they read its state and its event list.
Bottleneck: rope and party (everything after it reads its state).

## Recommended Design Order
| Order | System | Priority | Layer | Agent(s) | Est. Effort |
|---|---|---|---|---|---|
| 1 | Rope and party | MVP | Feature | game-designer, systems-designer | S |

## High-Risk Systems
| System | Risk Type | Risk | Mitigation |
|---|---|---|---|
| Hands and gaze input | Technical | No threshold tried on real hands | wide catch, magnet preview, `pose:` log |
| Anchors and mountain solver | Technical | Real rooms give few surfaces | in-air stand-in for every anchor |
