# ADR-0004: Real surfaces through the nearest-sample query, always with a stand-in

## Status
Accepted

(Accepted by the technical-director, 2026-12-24.)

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
`Surfaces.near(p, r)` wraps `RoomData.nearest`; `Surfaces.along(eye, look, max)` marches along the look line with the same query. Both return a spot, its normal and whether it is up-facing, or null.

`Mountain` works from a template laid out relative to the camp. Each flag is solved when it appears. The template place is tried on a real surface within its allowance; stones are then generated for that pair of anchors, `stonesFor(a, b)`, zigzagged so that every rope climbs. A move to a real surface is kept only if the result still obeys the rules (one rope too steep, the way by at most two stones climbable, inside the comfort limits); otherwise the untouched template is used.

### Implementation Guidelines
- `RoomSource` must start in `TheGame.shared()` and be polled in `always()`: the scan mesh comes 1.3-5 s after the start.
- `RoomSurfaces` must flip the normal toward the eye: the kit's sign follows triangle winding (`RoomModel.kt:141-145`).
- `RoomSurfaces` must project the asked point onto the sample's plane: `nearest` returns a random sample some 2-3 cm aside, and a raw one makes the rope end hop.
- `"virtual room"` must answer null, and so must the level surfaces of `"wall planes"`: its floor and ceiling are invented too. A surface nobody can see is worse than none.
- The solver must never fail: the untouched template must itself be a valid climb, proved by a unit test over many seeds and random surfaces, including a previous flag that moved to a real surface while the next one falls back to the template.
- Placed anchors must never move.
- Must log, per flag, how many anchors sit on real surfaces.
- Catches must be proved by a unit test with made-up `Surfaces`: the emulator's furniture is probably out of reach.

## Alternatives Considered
- *SDK raycasts and colliders on the mesh*: never tried in any of the owner's projects. Rejected for the slice.
- *Plane anchors only*: tables are often missing. Rejected.

## Consequences
Good: always playable. Bad: in a room with nothing near, most of the first two climbs hang in the air.

## GDD Requirements Addressed
Core Rules: anchors, flags; Edge Cases: room changes.
