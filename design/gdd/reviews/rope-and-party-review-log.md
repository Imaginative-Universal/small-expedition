# Review log: rope-and-party.md

## Review — 2026-12-24 — Verdict: NEEDS REVISION
Review mode: lean, plus two specialists at the owner's request · Workflow: standard
Scope signal: L
Specialists: systems-designer (named agent); game-designer (general-purpose agent reading the role file: the named one cannot start, see experiment-log 03:56). The creative-director has NOT reviewed yet.
Blocking items: 12 | Recommended: 17
Summary: The rope formula, stepping stones, soft failure and stand-ins hold up. The flag 2 layout, the rope economy, the pacing, the grab rules, taking back versus holding, and the wordless teaching do not. Nothing below has been written into the GDD yet.
Prior verdict resolved: First review

### systems-designer (worked by hand; its reaction times are assumptions)
- [BLOCKING] S1 Taking back / Stuck / AC2-3: the leader stops on the red rope, but an occupied rope never comes off, so AC3 is impossible and the run can lock. Stuck climbers must not hold a rope: at 14 cm they scurry back to the last ledge in 1 s, then it comes off. Nobody queues on a rope: ledges 12 x 8 cm hold six in two rows.
- [BLOCKING] S2 Flags: the table puts the flag 2 stone in line behind flag 1, further from flag 2 than flag 1 is; a chain of three short ropes also climbs. Solver rule: flag 2 needs h/d >= 1.15 and every direct rope m >= 1.25. The old flag 2 to 3 rope shows only 2% red.
- [BLOCKING] S3 Budget never binds (1.8x, 2.0x, 3.3x after reclaiming). Fix the ropes of a finished route; carry over at most 0.10 m; factors 1.30 / 1.15; peg cost 0.15; factor range 1.1-1.8.
- [BLOCKING] S4 Run too short (about 1:40), dusk no threat, about 2 gusts. Speed 0.04 (x1.5 before flag 1), daylight 150; update AC8. Expected: 2:05 clean, 2:55 with one early fall, 3 gusts.
- [BLOCKING] S5 About 13-18 s of idle hands. Flag 3 and its coil appear as soon as a climbable route to flag 2 exists; gusts still wait for flag 2 to be planted.
- [RECOMMENDED] AC6: a slip in 3.5 s needs e > 0.514 (L > 0.454); write "e >= 0.6 and on the rope for the whole blow"; in Formulas change 0.42 to 0.45.
- [RECOMMENDED] Holding: two parked hands cancel all wind; limit how long one pinch steadies.
- [RECOMMENDED] Two-dangle cap: while two dangle, others' grip stops at 0.1; rearmost slips first.
- [RECOMMENDED] The coil counts as its anchor. A pull ending in a peg stops at meter minus peg cost.
- [RECOMMENDED] Partial route: nearest by remaining distance through the stones; ties go to the newest rope.
- [RECOMMENDED] The 0.005 minimum droop is visual only; write m = |h|/d + 4*k*d.
- [RECOMMENDED] Table: row 2 L = 0.50 (not 0.51), last row e = 0.69.
- [RECOMMENDED] Unspecified: speed along the rope; grip returns 0.5/s; gust gap start to start; no gusts while nobody is on a rope; Held released under 3 cm returns to Dangle, timer paused while held.
- [HOLDS] All m values, max gain 0.31 at d 0.555, max level span 1.11; the length formula overestimates by 1-3%, harmless.

### game-designer role
- [BLOCKING] G1 The coil cannot be grabbed. It is a 10 cm handle for the anchor it stands on; what would be grabbed swells before the pinch.
- [BLOCKING] G2 Anchors swallow ropes. By hand: climber 8 cm, anchor 5 cm (or the end quarter of a shorter rope), rope 6 cm, anchor 10 cm. By gaze: same order, best angle only inside a kind. If anything is within 15 cm of the hand, the hand decides.
- [BLOCKING] G3 The mixed pull takes the rope out of the fingers. The end always stays in the fingers; looking 0.3 s at an anchor out of arm's reach lights it and draws a ghost rope painted by the steep rule; letting go ties there unless the hand is magnetised.
- [BLOCKING] G4 Holding and removing are the same gesture. A pinch that began in a warning or blow, or while the rope was occupied, never removes it; otherwise loose at 14 cm, removed on release, moving back cancels.
- [BLOCKING] G5 Carry-over plus refunds is the rope reuse the brief excludes and strands fallen climbers. A finished route is fixed; each flag has its own coil; nothing carries over.
- [BLOCKING] G6 Nothing teaches recovery, removal, steadying or rescue. One "hand here" size pulse everywhere: coil at camp (ghost hand after 6 s idle or two dry clicks); first flag's last rope recoils after 3 s if the rest cannot finish; stray peg pulses; front climber tugs the steep rope, then points at the stone; first gust pulses the rope's middle, and if unheld exactly one slips, with a 15 s dangle.
- [BLOCKING] G7 Placement rules missing. Camp at eye -0.45 m and 0.45-0.6 m ahead, nothing above eye +0.15 m, anchors above eye -0.25 m placed by look-and-release; put the snap allowances in the GDD.
- [RECOMMENDED] R1 same as S5. R2 try rotations about camp and keep the valid one with most anchors on real surfaces; add ACs for a real-surface catch and an empty room. R3 the front climber (not the leader) plants, points, gets stuck. R4 joining already-joined anchors recoils, free.
- [RECOMMENDED] R5 Guesses: far end over empty air = peg at the start anchor's distance from the eye; release uses the end from 0.15 s earlier; far lift or pull = hand travel since the pinch; far hold lasts until the pinch opens; climbers walk normally on a held rope; how the menu opens.
- Not in the brief: third flag, two simultaneous pulls, rope replacement, peg surcharge, vanishing catches, leader nod, shrinking ring.
- Cut order if late: (1) nod, ring, sun reddening, lantern (2) simultaneous pulls, replacement, vanishing catches (3) peg surcharge (4) rotation search (5) flag 3, with gusts on flag 2's long rope.
- Never cut: live droop and red paint, removal, gaze placement, real-surface catches with pegs, one gust with rescue, daylight and result, sound, autoplay.

### Lead's draft decisions for the revision (NOT yet in the GDD, not reviewed)
- Adopt S1-S5 and G1-G7. Where they differ: no carry-over at all (G5). A route's ropes are fixed the moment it is climbable. Flag 2 appears when flag 1 is planted; flag 3 and its coil when a route to flag 2 exists.
- One pinch steadies one gust, then needs a new pinch. Last step of the hand's grab order: anchor within 15 cm, so there is no dead zone. Catch 0.15 m for the first rope only, 0.10 after.
- One pull at a time; the other hand can still hold or rescue. Drop: nod, rope replacement, vanishing catches. Keep the third flag, subject to the cut order.
- Layout checked by script (metres; x, y from the eye, z; -z ahead). Nearer than S2's, and with the far targets spread for gaze:

| Anchor | Position | From the eye |
|---|---|---|
| Camp | (-0.30, -0.40, -0.45) | 0.67 |
| Flag 1 | (0.12, -0.32, -0.45) | 0.57 |
| Stone | (0.168, -0.15, -0.696) | 0.73 |
| Flag 2 | (-0.08, +0.02, -0.66) | 0.67 |
| Far stone | (0.02, +0.18, -1.15) | 1.16 |
| Flag 3 | (0.38, +0.34, -1.497) | 1.58 |

| Rope | d | h | m | L | red | e |
|---|---|---|---|---|---|---|
| Camp to flag 1 | 0.42 | 0.08 | 0.61 ok | 0.44 | 0% | 0.46 |
| Flag 1 to 2 direct | 0.29 | 0.34 | 1.46 no | 0.45 | 64% | - |
| By the stone, each | 0.25 | 0.17 | 0.93 ok | 0.30 | 0% | 0.01 |
| Flag 2 to 3 direct | 0.96 | 0.32 | 1.29 no | 1.12 | 13% | - |
| By the far stone, each | 0.50 | 0.16 | 0.82 ok | 0.54 | 0% | 0.81 |

- Also: camp to stone climbs in one rope (m 1.00, L 0.60): a legal shortcut past flag 1. Stone to far stone does not (m 1.17). Straight peg chains from flag 1 to 2 stay too steep up to four ropes (m 1.24).
- Coils: flag 2 = 0.61 x 1.30 = 0.79. Flag 3 = 1.09 x 1.15 = 1.25: halving one long rope with a peg costs 1.22 and fits, halving both costs 1.36 and does not, so one rope must be held in the wind.
- Climb time per rope at 0.04 m/s: flag 2 legs 12.3 s each, flag 3 legs 17.5 s each. Gaze separation: far stone to flag 3 is 13 degrees, flag 2 to far stone 11.
Reviewed-Content-Hash: design/gdd/rope-and-party.md 376c938daa87ff3c104300aa30800235f46af83e
Reviewed-Content-Hash: design/registry/entities.yaml 674a459fb146b6a8669b2b59378c17fce251d3ee
Reviewed-Content-Hash: .claude/skills/design-review/SKILL.md 16e14dbd1b4698384a923cf30a6d5cf450de86c3
Reviewed-Content-Hash: design/gdd/game-concept.md d277519884c57d37ff36dfc272514be6864b483e
Reviewed-Content-Hash: design/game-brief.md 6770e445c0e18aa5911e4d63111ceb8616785cbc

## Review — 2026-12-24 — Verdict: APPROVED (creative-director: NEEDS REVISION, six text edits, "no second review needed once they are in"; all are in)
Review mode: lean, plus the creative-director · Workflow: standard
Scope signal: L
Specialists: creative-director (named agent), on the game-designer's second version
Blocking items: 6 | Recommended: 5 (all applied)
Summary: The four pillars are right; pillar 4 had no rule behind it, so the climbers were tokens. Added: the six with names and habits, everyone cheers, roped up, the pointing leader, ropes to flag 3 can be shortened, the peg cost is never cut.
Prior verdict resolved: Yes
Findings:
- [BLOCKING] R1 rule 5: flag 3's ropes stay unfixed, so they can be shortened between gusts.
- [BLOCKING] R2, R3, R4 rule 8: pointing, roped up, everyone cheers.
- [BLOCKING] R5: rule 16 (the six) and a 12-colour palette with panel text.
- [BLOCKING] R6: the peg surcharge leaves the cut order.
- [RECOMMENDED] gustFirst 3; a pinch on a walking climber defined; snapping of flags 2-3 joins the cut order; a last cut that needs no new layout; a forced first gust in a furnished room.
- Lead's change: "ghost rope at 50% alpha" became thinner, paler and dashed, because ADR-0003's material is opaque.
- Accepted as they are: gusts about 33 s after flag 2 appears, the front climber plants flags 2 and 3, a clean run of 1:50-2:00, about 10 s of possible idling.
Reviewed-Content-Hash: design/gdd/rope-and-party.md 1144a8e1a09709d14cc04569243827ebd0a87178
Reviewed-Content-Hash: design/registry/entities.yaml 674a459fb146b6a8669b2b59378c17fce251d3ee
Reviewed-Content-Hash: .claude/skills/design-review/SKILL.md 16e14dbd1b4698384a923cf30a6d5cf450de86c3
Reviewed-Content-Hash: design/gdd/game-concept.md d277519884c57d37ff36dfc272514be6864b483e
Reviewed-Content-Hash: design/game-brief.md 6770e445c0e18aa5911e4d63111ceb8616785cbc
