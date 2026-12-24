# Rope and Party

> **Status**: Needs Revision (design/gdd/reviews/rope-and-party-review-log.md)
> **Author**: lead, with the game-designer, systems-designer, ai-programmer and qa-lead lenses
> **Last Updated**: 2026-12-24
> **Implements Pillar**: 1 Your hands string it · 2 The room is the mountain · 3 Nobody waits · 4 Small people worth saving

## Summary
The player strings drooping ropes between anchors; six climbers follow whatever route exists to the flag. Droop makes a
rope steep at its ends, so height and distance need stepping stones. Three flags in one run: teach, too steep, wind.

> **Quick reference** — Layer: `Feature` · Priority: `MVP` · Key deps: anchors and mountain solver, hands and gaze input

## Overview
One run is one scene of about 3.5 minutes. Units are metres and seconds. Frame: origin on the floor under the eye at
launch, -z ahead; "eye" is launch eye height. All numbers live in one tuning object; the simulation has no SDK import.

## Detailed Design

### Core Rules

**Anchors.** An anchor is a small ledge where ropes tie and climbers stand. Kinds: *camp*, *stone* (stepping stone the
solver placed), *flag*, *catch* (made where a rope end lands on a real surface), *peg* (brass peg in the air). Camp,
stones and flags are there before the player acts. A catch or peg disappears when its last rope goes, unless a climber
stands on it.

**Stringing (one verb).**
1. *Grab.* A pinch closes. First match wins: a dangling climber (hand within 8 cm) · an anchor (10 cm) · a rope (6 cm)
   · then the same three by gaze (within 7° of the look line; the best angle wins). Otherwise a small dry click and
   nothing else. A grab by hand is *near*, by gaze is *far*.
2. *Pull.* A rope hangs from the anchor to the rope end, drooping by the formula. Near: the end is at the pinch. Far:
   the end glides to the anchor or real surface looked at. Mixed: in a near pull, looking for 0.3 s at an anchor more
   than 0.75 m from the eye sends the end there; looking back at the hand brings it back.
3. *Magnet.* Within 10 cm of an anchor (or 7° when far) the end jumps to it and the anchor lights. Otherwise, within
   10 cm of a real surface it shows the ledge it would make. Otherwise it shows a peg.
4. *Let go.* The rope ties there with a clink. Released within 8 cm of the start, or the hand lost for 0.5 s: the rope
   recoils, nothing spent.
5. *Never refused.* There is always somewhere to tie. A rope between two anchors already joined replaces the old one.

**Rope meter.** Rope is spent by length, plus 0.10 m for each new *peg*. Anchors and catches cost nothing extra: the
real room is the cheap way. The rope cannot be pulled longer than what is left: it goes taut and the end stops. Taking
a rope back returns all of it. Each flag planted adds a fresh coil; what was saved carries over. The meter is the coil
itself, standing at the newest camp or flag, one loop per 10 cm, loops running off as you pull.

**Too steep.** A rope is climbable only if no part is steeper than 48°. While it is pulled, every part over the limit
is painted red with white bars, and the leader shakes their head; under the limit it is plain orange and they nod.
A too-steep rope can still be tied: the leader walks up to the red part, stops, shakes their head and waves you over.

**Taking a rope back.** Grab a rope and pull 14 cm: it comes off and winds into the coil. With a climber on it, it
never comes off; it stretches and springs back, so a held rope is always safe to hold.

**The party.** Six climbers, the leader first. Each follows the graph of climbable ropes to the flag, 4.5 cm apart,
faster on the level than uphill. With no whole route, they go as far as gets them nearest the flag and queue on that
ledge; the leader points at the next stone or flag. They start the moment any rope exists. No climber waits for the
whole party. A climber whose rope is gone from ahead re-plans from where they stand.

**Flags.** Placed so that the last flag to the next one is always too steep for one rope.
| Flag | Where (from the last one) | Teaches | Rope added |
|---|---|---|---|
| 1 | an arm's length across, a little up; one rope does it | pinch, pull, let go | 0.75 m |
| 2 | high above, within reach; one stone off to the side, so the way zigzags | too steep, stones, taking back | best route x 1.45 |
| 3 | far and high, beyond reach, on a real wall or shelf if there is one; one or two stones | looking to place an end, wind | best route x 1.35 |

**Gusts** (only toward flag 3). First one 5 s after flag 2 is planted *and* someone is on a rope; then every 14 s.
Warning 2.5 s: wind rises in the ears from one side, white streaks cross, pennants stand out. Blow 3.5 s. Ropes longer
than 0.30 m sway, the longer the more; climbers on them crouch, creep and lose grip. Grip gone: they slip and dangle
under the rope. **A rope held by a pinch does not sway.** At most two dangle at once.

**Rescue.** A dangling climber calls and kicks for 8 s with a shrinking ring around them. Pinch them (by hand or gaze)
and lift 3 cm: back on the rope, and they wave. Not saved: they tumble down in a slow curl, land in a puff of chalk,
dust off, and walk out of the tent again 4 s later. The time lost is the only penalty.

**Daylight.** 180 s from the moment flag 2 appears. A paper sun slides down an arc over the mountain; in the last 30 s
the tent lantern lights and the sun reddens. The run ends when all six stand at flag 3, or at dusk.

**Result.** The highest flag reached and how many stand there, rope left, time. Restart is instant.

### States and Transitions
**Run**: `Camp` (tent up, party files out, 4 s) → `First` (flag 1) → `Second` (flag 2, daylight runs) → `Third` (flag 3,
gusts) → `Done`. The leader planting the flag moves the run on at once; the rest keep walking. Dusk from any daylight
state goes to `Done`.

**Climber**: `Tent` → `Walk` (on a ledge or rope) ⇄ `Wait` (ledge, nothing ahead) · `Walk` → `Stuck` (leader at the red
part) → `Walk` · `Walk` → `Crouch` (gust) → `Walk` or `Dangle` → `Held` → `Walk`, or `Dangle` → `Fall` → `Tent`
· `Cheer` (at a flag, 2 s) → `Walk`/`Wait`.

### Interactions with Other Systems
- **Input** gives: grab, rope end, release, each with near or far. The simulation answers what was grabbed.
- **Solver** gives: camp, flags, stones, and *what real surface is near this point*. The simulation never sees the room.
- **View, sound, panels** read state and drain a list of events (`Tied`, `TooSteep`, `TakenBack`, `Slipped`, …).

## Formulas
For a rope from A to B: `d` horizontal distance, `h` height difference, `t` 0..1 along it.

- **Droop** `S = 0.25 · d²` (min 0.005). Height at t: `yA + h·t − 4S·t(1−t)`.
- **Steepest slope** `m = |h|/d + 4S/d = |h|/d + d` (droop constant 0.25 makes the second term simply `d`; `d` floored
  at 0.02). Climbable when `m ≤ 1.11` (48°). So one rope gains at most **0.31 m**, at d = 0.55 m, and past
  d = 1.11 m even a level rope cannot be climbed.
- **Length** `L = sqrt(d² + h²) + 8S²/(3d)`.
- **Speed** `v = 0.06 · (1 − 0.6 · |slope here| / 1.11)`; crouching x 0.3.
- **Exposure** `e = clamp((L − 0.30) / 0.30, 0, 1)`; sway to the side `0.06 · e` m; grip is lost in `1.8 / e` s, so a
  rope under about 0.42 m never costs a climber in one 3.5 s gust. Grip comes back at 0.5 of itself per second.
- **Budget** for a flag = length of the shortest climbable route through the solver's stones x the table's factor.

| Worked example | d | h | m | L | climbable |
|---|---|---|---|---|---|
| Flag 1, one rope | 0.42 | 0.08 | 0.61 | 0.44 | yes |
| Flag 1 straight to flag 2 | 0.36 | 0.34 | 1.30 | 0.51 | no |
| ... by the side stone, first | 0.18 | 0.13 | 0.90 | 0.22 | yes |
| ... then across | 0.54 | 0.21 | 0.93 | 0.61 | yes, exposed (e = 1) |
| Flag 2 straight to flag 3 | 0.95 | 0.18 | 1.14 | 1.11 | no |
| ... half way by the far stone | 0.48 | 0.09 | 0.67 | 0.51 | yes, e = 0.70 |

## Edge Cases
- **Tracking lost mid-pull**: the end freezes 0.5 s; pinch back continues; else the rope recoils.
- **Both hands**: each hand grabs on its own; two ropes can be pulled at once and share the meter.
- **Meter too short for the magnet**: the end stops taut short of the anchor and the anchor does not light.
- **Rope vertical or both ends the same**: `d` floor makes it too steep; under 8 cm it is a cancel.
- **A rope is taken back while someone waits on a peg**: the peg stays until they leave; they wait there and the leader
  points; a new rope can start from it.
- **Player leaves nothing to climb**: rope is always returned in full, so a run cannot be stuck; dusk ends it.
- **Better route appears**: re-plan only at ledges, never mid-rope, except to back off a red part.
- **Rope replaced under a climber**: refused while occupied (the new one recoils).
- **Dusk while someone dangles**: they are pulled up; nobody is hurt.
- **Room changes after camp is placed**: the mountain stays; only new catches use the newer room.
- **Menu open**: the simulation is paused.

## Dependencies
Kit: hands, head gaze, room surfaces, dynamic meshes, one-shot sound. Real surfaces are optional everywhere. Depended on
by: figures and scenery, panels, sound, autoplay.

## Tuning Knobs
One object, `Tuning`: climb limit 1.11 (0.9–1.3) · droop 0.25 (0.15–0.35) · catch 0.10 (0.06–0.14) · gaze 7° (5–10) ·
peg cost 0.10 (0–0.2) · speed 0.06 (0.04–0.09) · gust gap 14 (10–25) · grip 1.8 (1.2–3) · dangle 8 (6–12) ·
daylight 180 (120–240) · budget factors 1.45 / 1.35 (1.2–1.8).

## Visual/Audio Requirements
- Rope: bright braided orange, 4 mm, visibly drooping; red with white bars where too steep; follows the fingers live.
- Climbers: 3 cm, round head, six bright parkas (leader red), pack, limbs that walk, reach, wave, dangle, cheer.
- Props: canvas tent with lantern, coil, brass peg, grey-blue stones with a snow cap, red pennants, chalk puffs, paper sun.
- Sound for: grab, rope paying out (rises with length), clink, recoil, dry click, too-steep creak, footsteps, flag, cheer,
  wind warning (panned) and blow, slip yelp, rescue, tumble, taking back, dusk bell, result.

## Acceptance Criteria
Each is shown by an autoplay step in the log, by fake hands or fake gaze through the real input path.
1. **Given** the camp, **when** the fake hand pinches the coil, pulls 0.42 m and lets go at flag 1, **then** a rope
   ties, the meter falls by its length, and the leader plants flag 1 within 20 s with no words shown.
2. **Given** flag 1, **when** a rope goes straight to flag 2, **then** its steep part shows red during the pull, it
   ties, and the leader stops on it and does not reach flag 2.
3. **When** that rope is grabbed and pulled 14 cm, **then** it comes off and the meter returns to its value before.
4. **When** ropes go by the stone, **then** the leader reaches flag 2 and a coil is added.
5. **When** the fake gaze rests on the far stone and the hand pinches and lets go, **then** the rope ties at the stone.
6. **Given** a gust and climbers on a rope with e > 0.5 that nobody holds, **then** at least one slips; **when** the
   rope is held by a pinch through the gust, **then** nobody on it slips.
7. **When** a dangling climber is pinched and lifted 3 cm, **then** they are back on the rope; not touched for 8 s, they
   fall and walk out of the tent again.
8. All six at flag 3, or 180 s, **then** the result panel shows; Restart starts a new run at the camp.
9. Unit tests: every row of the worked-example table; the meter never goes below 0; no state leaves a climber unreachable.

## Open Questions
- Do 48° red ropes read as "too steep" to a stranger? (owner's review)
- Is holding a rope steady for 3.5 s comfortable with a bare hand? (headset)
