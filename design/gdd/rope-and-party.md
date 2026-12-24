# Rope and Party

> **Status**: Approved
> **Author**: lead, with the game-designer, systems-designer, ai-programmer and qa-lead lenses
> **Last Updated**: 2026-12-24 (third version: all reviews in reviews/rope-and-party-review-log.md applied)
> **Implements Pillar**: 1 Your hands string it · 2 The room is the mountain · 3 Nobody waits · 4 Small people worth saving

## Overview
The player strings drooping ropes between small ledges, and six climbers follow whatever route exists to a flag. Droop makes a rope steep at its ends, so height and distance need stepping stones. One run has three flags (teach, too steep, wind) and lasts about two to three minutes.

Units are metres, seconds and degrees. Frame: origin at the eye when camp is placed, yaw only, +x right, +y up, -z ahead. Names in `code` are knobs: their values are in Tuning Knobs and nowhere else. The simulation (`sim`) has no SDK import and never sees the room, only the solver's answers.

## Player Fantasy
You are the big, careful hands above a brave little party. You read your own room as a mountain, draw a line across the drop with your fingers, and six tiny people trust it. When the wind comes, your hand on the rope is what keeps them there. (MDA: fantasy, sensation, challenge.)

## Detailed Design

### Core Rules

**1. Anchors.** An anchor is a point with a ledge (`ledgeW` x `ledgeD`) that holds all six climbers in two rows of three. Kinds: *camp*, *flag*, *stone* (made by the solver), *catch* (a rope end on a real surface), *peg* (brass, in the air). A placed anchor never moves. A catch stays for the run. A peg goes when its last rope goes, or, if a climber stands on it then, when they leave; its `pegCost` returns to the coil it was paid from, if that coil still stands.

**2. What a pinch grabs.** If anything grabbable is within `handZone` of the pinch, the hand decides (a *near* grab), otherwise gaze does (a *far* grab). First match wins; inside one step the nearest (or smallest angle) wins.

| Step | By hand | By gaze (angle from the look line) |
|---|---|---|
| 1 | dangling climber within `grabClimber` | dangling climber within `gazeWide` |
| 2 | anchor within `grabAnchorTight`, or a quarter of its shortest rope if that is less | anchor within `gazeTight` |
| 3 | rope within `grabRope` | rope within `gazeTight` |
| 4 | anchor, or the coil standing on it, within `grabAnchor` | anchor or its coil within `gazeWide` |
| 5 | nearest anchor within `handZone`; if none, nearest dangling climber or rope within `handZone` | - |

- No match: a dry click, nothing else. Grabbing the coil grabs its anchor.
- What a pinch would grab now swells before the pinch, by the same table.
- One pull at a time: during a pull, the other hand can hold a rope or lift a climber; an anchor gives a dry click.

**3. Pulling.** A rope hangs from the start anchor to the *end*, drooping by the formula, redrawn every frame.
- *Near pull.* The end is always at the fingers. Within `catchR` of another anchor (`catchFirst` until the run's first rope is tied) it jumps there and the anchor lights: the hand is *magnetised*. Otherwise, within `catchR` of a real surface, it shows the ledge it would make. Otherwise it shows a peg.
- *Ghost rope (near pull).* Look for `ghostDwell` at an anchor (within `gazeWide`) or a real surface, more than `ghostMin` from the eye: it lights, and a ghost rope is drawn to it, painted by the steep rule. The real end stays in the fingers. It clears after `ghostDwell` of looking elsewhere. A real surface makes no ghost while the look line is within `gazeWide` of the fingers, so watching your own hand never selects the wall behind it.
- *Far pull.* The end glides, in `farGlide`, to what is looked at, at any distance: the best anchor within `gazeWide`; else the real surface on the look line within `lookMax`; else a peg on the look line, as far from the eye as the start anchor is.
- *Which surfaces.* Up-facing (normal y >= `upFacing`): the ledge lies on it. Steeper, down to normal y = `underLimit`: the ledge stands out and its anchor point is half `ledgeD` off the surface. Below that: not used. Normals are first turned toward the eye.

**4. Letting go.** Uses the state from `releaseBack` earlier (tracked samples only). First match:
1. the end is within `cancelR` of the start, or the two anchors are already joined: the rope recoils, free;
2. the hand is magnetised: ties at that anchor;
3. a ghost is lit: ties at the ghost's target;
4. otherwise ties at the end: a catch or a peg as shown.

There is always somewhere to tie. Tying clinks and spends the rope's length, plus `pegCost` if it makes a new peg.

**5. The coil is the meter.** Each flag has its own coil, standing at the anchor the route starts from (camp, flag 1, flag 2), one loop per `coilLoop`; loops run off while pulling.
- A pull stops taut where its length reaches the meter (meter less `pegCost` if it would end in a peg): the end is the furthest point toward the fingers that fits. An anchor or surface the meter cannot reach does not light and makes no ghost.
- Nothing carries over: a new flag's coil replaces the old one and what was left is gone.
- *Fixed ropes.* When a climbable route to flag 1 or flag 2 first exists, its ropes become fixed; when a new coil appears, every rope then standing becomes fixed. A fixed rope can be held, never taken back. Flag 3's ropes are never fixed: between gusts an empty one can be taken back and re-strung shorter by way of a peg.

**6. Too steep.** A rope is climbable when its steepest slope `m <= climbLimit`. While pulling, every part steeper than that is red with white bars. A too-steep rope can be tied; nobody crosses it.

**7. Taking a rope back.** Pinch a rope that is not fixed. Once the hand has moved `takeBack` from where it pinched, the rope hangs loose; let go and it comes off, its full length returning to the coil. Moving back inside `takeBack` first cancels. A pinch never removes a rope if it began during a warning or blow, or while the rope was occupied: that pinch is a *hold*. Occupied means a climber walks, crouches, dangles or is held on it; the climber tugging a red part (rule 8) does not count. If they are out on it, they scurry back to their ledge in `scurry` and then it comes off.

**8. The party.** Six climbers leave camp in single file, the leader first, `spacing` apart. The *front climber* is the one with the least distance left (ties: lowest number); up to flag 1 that is always the leader.
- *Goal*: the lowest flag not yet planted; when all are planted, flag 3. The first climber to stand at a flag plants it. When a flag is planted every climber cheers: on a ledge for `cheer`, on a rope with arms up while walking.
- *With a route*: the shortest climbable one, walked at `v` (Formulas). They pass each other freely and cross a ledge in no time.
- *Without*: they go, by climbable ropes, to the ledge with the least *distance left* and wait there, never on a rope. Distance left from ledge p = the smallest, over the points of the solver's chain (last flag, stones, next flag), of the straight distance from p to that point plus the chain's length from there to the flag. Within 0.01 m, the newest rope wins. Never a ledge before the last planted flag: nobody climbs back down to wait.
- *Steep rope*: if there is no route and a too-steep rope leaves the front climber's ledge, they walk to where the red starts, tug it for `tugTime` and come back. Once per rope. A front climber waiting with no route points: at the next stone after a tug, otherwise at the goal flag (in `First`, the leader at flag 1 from the moment the party stops).
- *Roped up*: consecutive climbers on one rope within 2 x `spacing` are joined by a 1.5 mm rope-orange line; stepping on clicks. View only.
- They re-plan only on a ledge, whenever a rope is tied or removed.
- *Stranded*: on a ledge with no climbable route to the goal or back to camp. The anchor pulses after `strayPulse`; after `strandTime` they climb down and walk out of the tent.

**9. Flags and what each teaches.** Positions come from rule 10.

| Flag | Appears when | Way | Teaches | Coil |
|---|---|---|---|---|
| 1 | the party has filed out | one rope, by hand | pinch, pull, let go | `coil1` |
| 2 | flag 1 is planted | too steep directly; one stone to the side, zigzag | too steep, taking back, stones, looking | route x `coilF2` |
| 3 | a climbable route to flag 2 exists | far and high; one or two stones | far ends, wind, holding | route x `coilF3` |

Flag 1 is the wordless lesson: one rope by hand, inside 30 s for a newcomer. It never moves from its place beside camp.

**10. The solver.** Real surfaces decide where anchors go only while the rules below hold; the table is the answer in an empty room.
1. *Camp*: the up-facing real spot nearest the table position with -z in `campNear`..`campFar`, y in `campLow`..`campHigh`, x within `campSide` of the table, and flag 1 then no further than `flag1Reach` from the eye. None: the table position, in the air.
2. *Flag N* target: the last flag as placed (camp for flag 1) plus the table offset. For flags 2 and 3, try the `snapTries` nearest real spots within `snap2` / `snap3` of the target, nearest first, then the target itself in the air. Each flag is solved when it appears, with the surfaces known by then.
3. *Stones* for last flag A to flag B (horizontal distance d, height h): `n = max(2, ceil(h / hopRise), ceil(d / hopRun))` hops; n > 3 rejects the spot. Stone i stands at fraction i/n along A-B, moved sideways (horizontally, at right angles to A-B) by `w = sqrt(max(0, D² - (d/n)²)) / (n - 1)`, where D = `leg2` or `leg3`. The first goes to the side further from the eye, the next to the other. If a hop is not climbable, swap sides once.
4. Then each stone tries the nearest real spot within the same `snap2` / `snap3`, kept only if both its hops stay climbable.
5. *A spot is valid when* every hop is climbable; a direct rope to the flag from camp and from every earlier flag and stone has `m >= directMin`; and, for flag 2, h/d from flag 1 is at least `chainMin` (a straight chain of pegs stays too steep).
6. *Rotation* (cut early): before placing camp, solve the whole layout turned about the eye by 0, ±10, ±20 and ±30 (`turnMax`); keep the turn with most anchors on real surfaces, ties to the smallest. It then holds for the run.

| Table (empty room) | Offset from the last flag | From camp | From the eye (x, y, z) | Distance from eye |
|---|---|---|---|---|
| Camp | - | - | (-0.30, -0.40, -0.45) | 0.67 |
| Flag 1 | (0.42, 0.08, 0) | (0.42, 0.08, 0) | (0.12, -0.32, -0.45) | 0.57 |
| Stone | generated | (0.468, 0.25, -0.246) | (0.168, -0.15, -0.696) | 0.73 |
| Flag 2 | (-0.20, 0.34, -0.21) | (0.22, 0.42, -0.21) | (-0.08, 0.02, -0.66) | 0.67 |
| Far stone | generated | (0.32, 0.58, -0.70) | (0.02, 0.18, -1.15) | 1.16 |
| Flag 3 | (0.46, 0.32, -0.837) | (0.68, 0.74, -1.047) | (0.38, 0.34, -1.497) | 1.58 |

**11. Gusts** (only once flag 2 is planted). The first starts when `gustFirst` has passed since then and a climber is on a rope with `e >= firstE`. If none has started `gustForce` after flag 2 is planted, the longest occupied rope counts as having e = `firstE` for that first gust (a furnished room can make every rope short). Later ones start `gustGap` after the last one started, or as soon after that as anyone is on a rope. A gust is a warning (`gustWarn`), then a blow (`gustBlow`); sides alternate, left first.
- In a blow, ropes with `e >= swayMin` sway. Climbers on them crouch, creep at `crouch` speed and lose grip. At grip 0 they slip and dangle under the rope.
- At most `maxDangle` dangle or are held at once; while that many do, everyone else's grip stops at `gripFloor`. If several reach 0 together, the rearmost slips first. Whoever would hang out of the player's sight behind a stone skids along the rope to the nearest place in the open as seen from where the head is then (head and waist in sight once the wind drops, boots where the rope allows; if a stone, or the table it stands on, covers all but 5 cm of the rope: as much of them as can be found) and clear of anyone else who hangs; the rescue puts them back where they slipped, so a slip gains no ground.
- *Holding*: a rope held by a pinch does not sway; climbers on it walk normally and regain grip. The hold lasts until the pinch opens, however far the hand drifts. One pinch steadies one gust: when a blow ends, that pinch is spent, and the next gust needs a new one.
- *First gust lesson*: the middle of the exposed rope pulses from the warning on. If it is not held, exactly one slips: the rearmost climber on it when the blow starts, who crouches on the spot. Everyone else's grip stops at `gripFloor`. That dangle lasts `dangleFirst`.

**12. Rescue.** A dangling climber calls and kicks inside a shrinking ring for `dangleTime`. Pinch them and raise the hand `lift` above where it pinched (near or far alike): back on the rope with full grip, and they wave. Their timer stops while held; let go too early and they dangle on with the time left. Time out: they tumble in a slow curl, puff, dust off, and walk out of the tent `respawn` after the fall began. Lost time is the only cost.

**13. Hints without words.** One "hand here" pulse everywhere: the coil at camp, a stray anchor, the first gust's rope. If no rope has been tied and `idleHint` passes with no pinch, or two dry clicks happen, a ghost hand plays pinch-pull-release from the coil to flag 1 until the next pinch. Before flag 1 has a route, if the meter no longer covers any climbable rope to flag 1 from a ledge the party can reach, the last rope tied recoils by itself after `autoRecoil`, refunded.

**14. Daylight.** `daylight` runs from the moment flag 2 appears. A paper sun slides down an arc; in the last `duskWarn` the lantern lights and the sun reddens.

**15. Result, menu.** The result panel shows the highest flag planted and how many climbers reached it, rope left on the coil, and run time, with Restart and Quit. Its Restart starts a new run at the camp, not the title. The menu is the kit's button bar (its Restart also starts at the camp once the title has been passed; Restart and Quit ask first). Opening it recoils any pull and pauses everything: party, daylight, wind, timers, sound. A pinch on a panel or the bar grabs nothing in the scene.

**16. The six.** View and sound only, except the pinch below. File order out of the tent.

| # | Name | Parka | Habit |
|---|---|---|---|
| 1 | Ada | signal red | the leader; points at the goal when waiting |
| 2 | Bram | glacier blue | pack 1.5x; slow heavy bob (half rate, 1.5x height) |
| 3 | Cora | sun yellow | waves when the look line rests within `gazeWide` of her for 1 s on a ledge |
| 4 | Dot | plum | 0.85 scale; double-time bob; jumps twice as high in a cheer |
| 5 | Evan | pine green | crouches from the gust warning on; head tilts down at each rope's start |
| 6 | Fitz | rose | brass lantern on the pack; sits (squash to 0.7) while waiting; looks back every 4 s |

- All: two ink dots for eyes. On a ledge, a hand within `noticeR` turns the head up to it. A pinch that closes within `grabClimber` of a climber who stands or walks makes them wave, whatever else it grabs; if it grabs nothing by rule 2 there is no dry click.
- One synthesised voice for cheer, call and yelp, pitched per climber from Bram (low) to Dot (high).
- Names appear only on the result panel, as a roll-call of six parka-coloured dots, filled for those at the highest flag.

### States and Transitions

| Run state | Leaves when | To |
|---|---|---|
| `Camp` (tent up, party files out) | `campTime` passed | `First` |
| `First` | flag 1 planted; flag 2 and its coil appear, daylight starts | `Second` |
| `Second` (flag 3 appears inside it, rule 9) | flag 2 planted | `Third` |
| `Third` (gusts) | all six at flag 3 | `Done` |
| `Second`, `Third` | daylight is 0 | `Done` |
| `Done` | Restart pressed | `Camp` of a new run |

| Climber state | Leaves when | To |
|---|---|---|
| `Tent` | their turn to file out, or `respawn` passed | `Wait` at camp |
| `Wait` (on a ledge) | a rope leads on (rule 8) / front climber and a new steep rope | `Walk` / `Tug` |
| `Walk` (on a rope) | reaches a ledge with nothing ahead / reaches an unplanted flag or flag 3 / blow on a swaying, unheld rope | `Wait` / `Cheer` / `Crouch` |
| `Tug` (out, tug, back) | back on the ledge, or scurried back | `Wait`, pointing |
| `Crouch` | blow ends or rope is held / grip 0 | `Walk` / `Dangle` |
| `Dangle` | pinched / timer out | `Held` / `Fall` |
| `Held` | lifted `lift` / let go or hand lost for `lossGrace` | `Walk` / `Dangle` |
| `Fall` | landed and dusted off | `Tent` |
| `Cheer` | `cheer` passed | `Walk` or `Wait` |
| `Wait`, stranded | `strandTime` passed | `Tent` |

| Hand state | Leaves when | To |
|---|---|---|
| `Open` | pinch closes on anchor / rope / climber | `Pull` / `Hold` / `Lift` |
| `Pull` | pinch opens (rule 4) / hand lost for `lossGrace` | `Open`, tied or recoiled / recoiled |
| `Hold` | moved `takeBack` and removal is allowed / pinch opens or hand lost | `Loose` / `Open` |
| `Loose` | pinch opens / moved back inside `takeBack` / hand lost for `lossGrace` | `Open`, rope off / `Hold` / `Open`, rope stays |
| `Lift` | lifted, pinch opens, or hand lost for `lossGrace` | `Open` |

### Interactions with Other Systems
- **Input to sim**: `grab`, `move`, `release` per hand, and the look line each frame. A lost hand is sent as a position of `null`; `release` is sent only for a pinch seen to open. The sim owns `lossGrace`.
- **Solver to sim**: camp, flags, stones; nearest real spot to a point; first real spot along a look line.
- **Sim to view, sound, panels**: read-only state plus a drained event list: `Grabbed, DryClick, Tied, Recoiled, TooSteep, TakenBack, FlagShown, FlagPlanted, GustWarn, GustBlow, GustEnd, Slipped, Rescued, Fell, DuskWarn, Done`.

## Formulas
For a rope from A to B: d horizontal distance (floored at `minRun`), h height of B above A, t 0..1 along d, k = `droop`.

- **Droop** `S = k·d²`; height at t: `yA + h·t - 4S·t(1-t)`. For drawing only, S is at least 0.005.
- **Slope** at t: `s(t) = h/d + 4k·d·(2t - 1)`. **Steepest** `m = |h|/d + 4k·d`. At k = 0.25 this is `|h|/d + d`: one rope gains at most 0.31 m (at d = 0.555), and a level rope stops being climbable past d = 1.11.
- **Length** (exact arc) `L = d · (F(b) - F(a)) / (8k·d)`, with `a = h/d - 4k·d`, `b = h/d + 4k·d`, `F(s) = (s·sqrt(1 + s²) + asinh(s)) / 2`. The table below uses this; the first version's approximation reads 1-3% long.
- **Red share** = part of the length where `|s| > climbLimit`.
- **Speed along the rope** `v = speed · (1 - slopeSlow · |s| / climbLimit)`; times `firstBoost` until flag 1 is planted; times `crouch` when crouching.
- **Exposure** `e = clamp((L - swayFree) / swaySpan, 0, 1)`; sideways sway up to `swayMax · e` at mid-rope, for looks only (it never changes m or L).
- **Grip** starts at 1, falls at `e / gripTime` per second in a blow on an unheld rope, otherwise rises at `gripBack` per second up to 1. Falling from 1 to 0 within one 3.5 s blow needs e > 1.8 / 3.5 = 0.514, so L > 0.454.
- **Coil** for flags 2 and 3 = sum of L over the solver's hops x `coilF2` or `coilF3`.

| Worked example (default knobs) | d | h | m | L | red | e |
|---|---|---|---|---|---|---|
| Camp to flag 1 | 0.42 | 0.08 | 0.61 yes | 0.44 | 0% | 0.46 |
| Flag 1 to flag 2 direct | 0.29 | 0.34 | 1.46 no | 0.45 | 64% | - |
| By the stone, each of two | 0.25 | 0.17 | 0.93 yes | 0.30 | 0% | 0.01 |
| Flag 2 to flag 3 direct | 0.96 | 0.32 | 1.29 no | 1.12 | 13% | - |
| By the far stone, each of two | 0.50 | 0.16 | 0.82 yes | 0.54 | 0% | 0.81 |

- **Sideways check**: flag 2: d/n = 0.145, D = 0.25, w = 0.204. Flag 3: d/n = 0.478, D = 0.50, w = 0.148. Both give the table's stones.
- **Coils**: flag 2 = 0.609 x 1.30 = 0.79. The direct red rope (0.45) leaves 0.34, enough for one hop (0.30) but not two, so it must come back. A peg in place of the stone costs 0.76 and fits. Flag 3 = 1.085 x 1.15 = 1.25: halving one long rope with a peg costs 1.22 and fits; halving both costs 1.36 and does not, so in an empty room one rope must be held in the wind.
- **Camp to stone** is climbable (m 1.00, L 0.60) but leaves 0.19 of flag 2's coil, too little to finish: no shortcut.
- **Climb times**: camp to flag 1 8.7 s boosted, 13.0 s later; each flag 2 hop 12.3 s; each flag 3 hop 17.5 s.
- **Pacing estimate** (calculated, not played; assumes 10 s to string flag 2): on the daylight clock, flag 2 planted at about 30 s, first gust warning at 33 s, all six up at about 80 s. A fallen climber needs about 73 s of climbing from the tent, so an unsaved slip after about 62 s misses dusk.

## Edge Cases
- **Tracking lost in a pull**: the end freezes. Hand back within `lossGrace` with the pinch closed: the pull goes on. Back with it open, or later: the rope recoils, free. A lost hand never ties a rope.
- **One end straight above the other**: `minRun` makes it too steep; it can be tied and taken back.
- **Meter 0, or too short for a peg**: a pull stretches as far as it fits; let go within `cancelR` and it recoils. Unfixed ropes always return in full, so a flag can always be reached again.
- **Rope removed ahead of a climber**: they finish the rope they are on, then re-plan.
- **A better route appears**: climbers on a rope finish it first.
- **A climber on a held, loose or pulled rope**: the rope springs back; it cannot come off (rule 7).
- **A climber steps on while a rope hangs loose**: they may not; a loose rope is closed to the party.
- **Dusk while someone dangles, falls or is held**: they are set down at the last ledge they left; nobody is hurt. They count only for flags they had reached.
- **All six reach flag 3 on the frame daylight ends**: counts as all six up.
- **Two hands on one rope in a gust**: it is steady while either unspent pinch lasts.
- **Better surfaces arrive late (room scan)**: placed anchors stay; catches and flags not yet shown use the new surfaces.
- **No surface at all, ever**: every anchor is at its table position and every free end is a peg; the run is complete.
- **A rope passes through real furniture**: allowed and not checked.
- **A real spot lies within `catchR` of an anchor**: the anchor wins.

## Dependencies
| System | Direction | Contract |
|---|---|---|
| Kit hands and head gaze | needs | pinch from `Chapter.hand()`, same open/close thresholds for real and fake hands; a settable fake look |
| Room surfaces | needs, optional | nearest spot and look-line spot with a normal; may answer "none" to everything |
| Mountain solver (rule 10) | needs | always returns a valid layout |
| View, sound, panels, autoplay | depend on this | read state and events; never write state |

## Tuning Knobs
All live in one Kotlin object, `Tuning`. Lengths in metres, times in seconds, angles in degrees.

| Name | Value | Safe range | Affects |
|---|---|---|---|
| `climbLimit` | 1.11 | 0.9-1.3 | slope (48 degrees) a climber can manage; everything in the solver |
| `droop` | 0.25 | 0.15-0.35 | sag, and how soon distance gets too steep |
| `minRun` | 0.02 | 0.01-0.05 | guards division by zero |
| `ledgeW`, `ledgeD` | 0.12, 0.08 | 0.10-0.16, 0.06-0.10 | room for six to stand |
| `handZone` | 0.15 | 0.12-0.20 | hand decides instead of gaze |
| `grabClimber` | 0.08 | 0.06-0.10 | ease of rescue by hand |
| `grabAnchorTight` | 0.05 | 0.03-0.06 | anchors against ropes when crowded |
| `grabRope` | 0.06 | 0.04-0.08 | ease of holding and taking back |
| `grabAnchor` | 0.10 | 0.08-0.12 | ease of starting a rope |
| `gazeTight`, `gazeWide` | 4, 7 | 3-5, 5-10 | gaze picking (targets are at least 11 apart) |
| `catchR` | 0.10 | 0.06-0.14 | forgiveness of a rope end |
| `catchFirst` | 0.15 | 0.10-0.18 | same, first rope only |
| `cancelR` | 0.08 | 0.05-0.10 | letting go near the start |
| `ghostDwell` | 0.3 | 0.2-0.5 | speed against accidents of the ghost rope |
| `ghostMin` | 0.60 | 0.50-0.70 | what counts as out of reach |
| `farGlide` | 0.15 | 0.05-0.30 | feel of a far end |
| `lookMax` | 2.5 | 1.5-4 | furthest real surface by gaze |
| `upFacing` | 0.7 | 0.6-0.9 | which surfaces count as tops |
| `underLimit` | -0.3 | -0.5 to 0 | which overhangs are refused |
| `releaseBack` | 0.15 | 0.05-0.20 | cancels the jerk of opening the pinch |
| `lossGrace` | 0.5 | 0.3-0.8 | forgiveness of lost tracking |
| `takeBack` | 0.14 | 0.10-0.20 | effort to remove a rope |
| `scurry` | 1.0 | 0.5-1.5 | delay when a tugged rope is removed |
| `pegCost` | 0.15 | 0.05-0.20 | value of real surfaces and stones |
| `coilLoop` | 0.10 | 0.05-0.15 | how the meter reads |
| `coil1` | 0.75 | 0.60-0.90 | slack in the lesson |
| `coilF2`, `coilF3` | 1.30, 1.15 | 1.1-1.8 | cost of waste; `coilF3` over 1.25 lets both long ropes be halved |
| `speed` | 0.04 | 0.03-0.06 | pace of the whole run |
| `firstBoost` | 1.5 | 1-2 | pace before flag 1 |
| `slopeSlow` | 0.6 | 0.3-0.8 | how much steepness slows |
| `spacing` | 0.045 | 0.035-0.06 | look of the roped party; when the last arrives |
| `tugTime` | 1.0 | 0.5-2 | reading "too steep" |
| `campTime` | 4 | 2-6 | opening |
| `cheer` | 2 | 1-3 | pause at a flag |
| `strayPulse`, `strandTime` | 3, 15 | 2-5, 10-25 | help for a stranded climber |
| `campNear`, `campFar` | 0.40, 0.70 | 0.35-0.80 | camp distance ahead |
| `campLow`, `campHigh` | -0.70, -0.35 | -0.80 to -0.30 | camp height from the eye |
| `campSide` | 0.15 | 0.05-0.25 | sideways search for camp |
| `flag1Reach` | 0.70 | 0.60-0.75 | keeps flag 1 in reach of the hand |
| `snap2`, `snap3` | 0.12, 0.30 | 0.05-0.15, 0.15-0.40 | how far anchors move to real surfaces |
| `snapTries` | 8 | 1-20 | solver effort |
| `hopRise`, `hopRun` | 0.25, 0.50 | 0.20-0.30, 0.40-0.60 | number of stones |
| `leg2`, `leg3` | 0.25, 0.50 | 0.20-0.35, 0.48-0.60 | zigzag width; rope length in the wind |
| `directMin` | 1.25 | 1.15-1.29 | how clearly one rope fails |
| `chainMin` | 1.15 | 1.11-1.17 | stops straight peg chains to flag 2 |
| `turnMax` | 30 | 0-30 | rotation search |
| `gustFirst` | 3 | 2-10 | calm after flag 2 |
| `gustForce` | 20 | 10-40 | latest first gust when every rope is short |
| `noticeR` | 0.20 | 0.12-0.30 | when climbers look up at a hand |
| `firstE` | 0.6 | 0.52-0.8 | first gust falls on a rope that can teach |
| `gustGap` | 14 | 10-25 | wind pressure, start to start |
| `gustWarn`, `gustBlow` | 2.5, 3.5 | 2-4, 2.5-5 | time to react; length of a hold |
| `swayFree`, `swaySpan` | 0.30, 0.30 | 0.2-0.4 | which ropes the wind takes |
| `swayMin` | 0.05 | 0.02-0.1 | ignores a trace of sway |
| `swayMax` | 0.06 | 0.03-0.08 | look of the sway |
| `crouch` | 0.3 | 0.1-0.5 | speed in a blow |
| `gripTime` | 1.8 | 1.2-3 | how soon they slip |
| `gripBack` | 0.5 | 0.2-1 | recovery between gusts |
| `gripFloor` | 0.1 | 0.05-0.3 | grip of those spared |
| `maxDangle` | 2 | 1-3 | rescues at once |
| `hangApart` | 0.055 | 0.045-0.08 | two who hang never cover each other, seen from the player |
| `dangleTime`, `dangleFirst` | 8, 15 | 6-12, 10-20 | time to rescue |
| `lift` | 0.03 | 0.02-0.06 | effort of a rescue |
| `respawn` | 4 | 2-6 | cost of a fall |
| `idleHint` | 6 | 4-10 | when the ghost hand helps |
| `autoRecoil` | 3 | 2-5 | recovery in the lesson |
| `daylight` | 150 | 120-240 | threat of dusk |
| `duskWarn` | 30 | 15-45 | warning of dusk |

## Visual/Audio Requirements
- Rope: bright braided orange, 4 mm, visibly drooping, live under the fingers; red with white bars where too steep. Ghost rope: thinner, paler (half way to snow) and dashed. Everything of ours is opaque (ADR-0003); no glow.
- Climbers: 3 cm, round head, parkas and habits of rule 16, ink pack and boots so that yellow and rose hold against a pale wall; they walk, tug, point, crouch, dangle, wave, tumble, cheer.
- Props: canvas tent with lantern, coil, brass peg, grey-blue stones with a snow cap, red pennants, chalk puffs, paper sun, "hand here" ring, ghost hand. Wind: white streaks, pennants stand out to one side.
- Palette (sRGB, all of it): signal red `#D62B1F` (Ada, pennants, too-steep paint) · glacier blue `#1F6FC0` · sun yellow `#FFC914` · plum `#8A4FB0` · pine green `#1E9E5A` · rose `#F0629A` · rope orange `#FF7A00` · stone `#5E7487` · snow `#F8FAFB` (caps, bars, chalk, wind) · canvas `#F0E2BF` (tent, panel paper) · brass `#B58A2C` · ink `#152F4A` (lettering, packs, boots, eyes).
- Panels: canvas paper, bold wide-spaced capitals in ink, one signal-red rule under the heading. Title: "SMALL EXPEDITION", then "Six climbers. Your room. One coil of rope." Result: "ALL SIX ON THE SUMMIT", then for example "Rope left 0.16 m · 1:54". Dusk: "DUSK · FOUR REACHED FLAG 2".
- Sound for: grab, rope paying out (rises with length), clink, recoil, dry click, too-steep creak, footsteps, flag, cheer, wind warning (from its side) and blow, slip yelp, rescue, tumble, taking back, dusk bell, result.

## Acceptance Criteria
**[A]** = autoplay with fake hands and fake gaze through the real input path, read from the log, with a screenshot kept. **[U]** = JVM unit test. All use default knobs and, unless a fixture is named, the empty-room layout.

1. **[A]** Given `First`, when the fake hand pinches the coil, moves 0.42 m and opens at flag 1, then a rope ties, the meter goes from 0.75 to 0.31 (±0.01), the leader plants flag 1 within 12 s of the tie, and no words are on screen but the menu bar's (rule 15).
2. **[A]** Given flag 2, when a rope is tied straight from flag 1 to flag 2, then its upper part is red during the pull, the front climber tugs it and returns to flag 1, and nobody reaches flag 2 by it.
3. **[A]** When that rope is pinched outside a gust, moved 0.15 m and released, then it is off within 1.2 s and the meter is back to its earlier value (±0.001).
4. **[A]** When both hops by the stone are tied, then flag 3 and its coil (1.25 ±0.01) appear on the next frame, the two ropes cannot be taken back, and flag 2 is planted within 35 s.
5. **[A]** Ghost: in a hand pull from flag 2, when the fake gaze rests on the far stone for 0.4 s, then a ghost rope shows while the rope's end stays at the fingers, and opening the pinch ties at the far stone.
6. **[A]** Gaze only: with the hand over 0.15 m from everything, look at the far stone, pinch, look at flag 3, open: a rope ties between them.
7. **[A]** First gust, rope not held: exactly one climber slips. In a second run, with that rope pinched from the warning to the end of the blow, nobody slips.
8. **[A]** When a dangling climber is pinched and raised 0.04 m, they are back on the rope. In another run, untouched, they fall when their timer ends and walk out of the tent 4 s later.
9. **[A]** A full run with all six at flag 3 shows the result panel. Its Restart, pressed by the fake hand, starts a new run in `Camp` without the title.
10. **[A]** Opening the menu bar for 5 s changes neither daylight nor any climber's position.
11. **[U]** Every row of the worked table: m, L and e within 0.01 (d and h from the table positions), red within 1 point. Coils 0.79 and 1.25.
12. **[U]** Empty room (surfaces answer "none"): the solver returns every table position within 0.002 m, a free rope end makes a peg, and a scripted run through `grab/move/release` puts all six at flag 3 before dusk.
13. **[U]** Real surface: with a fixture shelf 0.06 m from the released end, the rope ties to a catch on the shelf and spends only its length; with the shelf 0.12 m away it makes a peg and spends 0.15 more.
14. **[U]** Snap: a fixture spot that keeps rule 10.5 within `snap3` moves flag 3 onto it; one that makes the direct rope m < 1.25, or needs more than two stones, is refused. Camp snaps to a fixture table and flag 1 keeps its offset.
15. **[U]** Grab order: one case for each step and column of rule 2, plus one with an object at 0.14 m from the hand (hand decides) and at 0.16 m (gaze decides).
16. **[U]** Hand lost for 0.4 s and back closed: the pull goes on. Back open, or lost for 0.6 s: it recoils and the meter is unchanged.
17. **[U]** Wind: on an unheld rope with e >= 0.6 for a whole blow after the first gust, a climber slips; at e = 0.5 none does; never more than two dangle; one pinch held through two gusts steadies only the first.
18. **[U]** Over 1,000 scripted runs with fixed seeds, the meter never goes below 0 and every climber is on a route, waiting with a ledge to start a rope from, or back at the tent within `strandTime`.
19. **[U]** Daylight reaching 0 in `Second` or `Third` gives `Done` with the right flag and count.

20. **[U]** Shortening: in `Third`, with no gust, an empty rope to flag 3 can be taken back and re-strung in two shorter ropes by a peg within the coil; a flag 2 rope cannot be taken back.

Not provable here, for the owner's headset session: a newcomer ties the first rope within 30 s.

## Cut Order
If late, cut from the top:
1. Rotation search (rule 10.6).
2. Snapping flags 2 and 3 and stones to real surfaces (rules 10.2, 10.4); camp still snaps, rope ends still catch.
3. Shrinking ring, sun reddening, lantern lighting.
4. The other hand acting during a pull.
5. The ghost rope in a hand pull (far ends then only by a far pull).
6. Flag 3 moves to the far stone's table position, solver bypassed: one rope, e = 0.81.

Never cut: live droop and red paint, taking back, gaze placement, real-surface catches with pegs, `pegCost` (without it no rope is ever exposed), one gust with rescue, daylight and result, sound, autoplay, six parkas, look-up, cheer.

## Open Questions
- Do 48-degree red parts read as "too steep" to a stranger? (owner's review)
- Is holding a rope for a 3.5 s blow comfortable with a bare hand? (headset)
- Do people find look-and-release for flag 2 without words? (headset)
- How many real spots does a room give within the snap distances? (emulator room first, then headset)
