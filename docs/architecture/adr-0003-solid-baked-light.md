# ADR-0003: Everything solid is opaque, unlit, vertex-coloured, with light baked in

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
The brief asks for solid colour that reads over a lit real room, six jointed figures, and ropes that change shape and colour every frame. One opaque, unlit, vertex-coloured material with a fixed light baked into each vertex does all of it in a handful of draws.

## Engine Compatibility
| Field | Value |
|---|---|
| **Engine** | PicoSpatial 6.2.8 |
| **Domain** | Rendering |
| **Layer** | Presentation |
| **Knowledge Risk** | LOW |
| **References Consulted** | `docs/architecture/sdk-facts.md` section 3, `D:/Source/Repos/studio-experiment/capability-sheet.md` |
| **Post-Cutoff APIs Used** | Only those cited in `sdk-facts.md` |
| **Verification Required** | How a 3 cm figure and a 4 mm rope read over real passthrough (headset) |

## ADR Dependencies
| Field | Value |
|---|---|
| **Depends On** | None |

## Context
Additive light draws nothing over a lit room. The kit's dynamic meshes carry no normals, so no light can fall on them. An entity per limb would be about 66 draws for the party alone. Bridge used this material in front of the owner on the headset at 89-91 fps.

## Decision
Material: the kit's `flat()` (`kit/scene/Fx.kt:71`) for everything of ours in 3D. Colour per vertex, in linear light, multiplied by a fixed light: `k = 0.08 + 0.85 * max(0, 0.7 * dot(normal, LIGHT) + 0.3)`, `LIGHT` = (0.45, 0.75, 0.5) normalised.

- **Moving things** use one new `Dyn` subclass, `Solids` (tube, box, ball, band), in two meshes of 1136 quads: one for all that moves (climbers, ring, puffs, streaks, live ropes), sent each frame, and one for settled ropes, sent only on change. *Amended 2026-12-24 while building: the decision named three. The upload call's time is open on the headset (TD-011, TD-012).*
- **Props** (tent, stones, pegs, coil, flags, sun) are `BakeMesh.quadC` with the same light, one mesh per kind, placed with `Entity.move`.
- Things appear and leave by growing and shrinking, never by fading.

### Implementation Guidelines
- Must not use `light()`, `glow()` or a physically based material for our own 3D things. The starter's additive `TheGame.lines` goes, hands included.
- Every colour must be written as sRGB in one palette object and converted once with `pow(2.2)`.
- Every dynamic mesh's culling box must cover the whole mountain, or shapes vanish.
- After a change, settled ropes must call `end()` until it has returned true 4 times: a mesh sent once may never show, and `end()` may refuse.
- No allocation per vertex or per frame: floats only.

## Alternatives Considered
- *An entity per limb with a lit material*: over the draw budget, and a second look beside the unlit ropes. Rejected.
- *`DynLines` rods*: two crossed flat strips, no round shading, no braid. Rejected for ropes and limbs.
- *Physically based material and lights*: works over the room, but the kit's dynamic meshes have no normals. Rejected for the slice.

## Consequences
Good: about 3 dynamic draws and one per prop, 110-190 KB a frame by arithmetic. Bad: no real shadows and no answer to the room's own light; things may look pasted on. A contact shadow is a dark flat blob if wanted.

## GDD Requirements Addressed
Visual/Audio Requirements; Core Rules: Too steep (red part drawn while pulling).
