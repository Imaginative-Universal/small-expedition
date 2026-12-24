# ADR-0004: Real surfaces through the nearest-sample query, always with a stand-in

## Status
Proposed

(Set back to Proposed on 2026-12-24: session 1 accepted it without the reviews it names. See docs/architecture/reviews/.)

## Date
2026-12-24

## Last Verified
2026-12-24

## Decision Makers
Lead, pico-spatial-specialist (SDK facts), technical-director (design review)

## Summary
The room should be the mountain, but room data is patchy and physics on it was never tried. The solver asks one question, what surface is near this point, and every answer may be none.

## Engine Compatibility
| Field | Value |
|---|---|
| **Engine** | PicoSpatial 6.2.8 |
| **Domain** | Core |
| **Layer** | Core |
| **Knowledge Risk** | MEDIUM |
| **References Consulted** | `docs/architecture/sdk-facts.md`, `D:/Source/Repos/studio-experiment/capability-sheet.md` |
| **Post-Cutoff APIs Used** | Only those cited in `sdk-facts.md` |
| **Verification Required** | Share of anchors on real surfaces in a real room |

## ADR Dependencies
| Field | Value |
|---|---|
| **Depends On** | ADR-0001 |

## Context
The capability sheet lists table and floor planes, physics and raycasts on the room mesh as not to be relied on. The kit's `RoomData.nearest` works on scan mesh, wall planes or a made-up room.

## Decision
`Surfaces.near(p, r)` wraps `RoomData.nearest` and returns the spot, its normal and whether it is up-facing. `Mountain` lays out camp, flags and stones from a template in the comfortable zone, moves each to a real surface within its allowance when the rules still hold (climbable by the stones, not climbable directly), and otherwise leaves it in the air.

### Implementation Guidelines
- The made-up room must answer `null`: a surface nobody can see is worse than none.
- The solver must never fail: the untouched template must itself be a valid climb, proved by a unit test over many seeds and random surfaces.
- The mountain must not move once the camp is up.
- Must log how many anchors sit on real surfaces.

## Alternatives Considered
- *SDK raycasts and colliders on the mesh*: never tried in any of the owner's projects. Rejected for the slice.
- *Plane anchors only*: tables are often missing. Rejected.

## Consequences
Good: always playable. Bad: in a room with nothing near, most of the first two climbs hang in the air.

## GDD Requirements Addressed
Core Rules: anchors, flags; Edge Cases: room changes.
