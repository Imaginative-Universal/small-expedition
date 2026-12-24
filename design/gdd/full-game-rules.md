# Full Game Rules

> **Status**: written as it is built; the run over a level, Zip, Wind and Palm are in code; Night, Ice, Haul and Hob are not yet
> **Code**: `sim/Trek.kt`, `sim/Troop.kt`, `sim/Outlook.kt`, `sim/Carry.kt`, shared parts in `sim/Roping.kt`; numbers in `sim/Tuning.kt`
> **Implements**: `docs/architecture/full-game.md`, decisions 1, 3 and 4

## Overview
The full game's rules where they differ from `rope-and-party.md`; everything not named here holds as written there. Metres, seconds, degrees. Names in `code` are knobs.

## Detailed Rules

### The run over a level
1. Every ledge of the level is an anchor from the start: *camp* first, the others *stone*. A goal becomes a *flag* when its leg begins. The solver, the snapping and the three phases of the slice are gone: the phases are `Camp` (`campTime`), `Climb`, `Done`.
2. A leg starts at the last goal (first: the camp) with its own coil there. The first climber at the goal plants the flag; in that moment the next leg begins, its flag shows and its coil replaces the old one. What was left on the old coil is gone, and every rope that hangs is fixed.
3. A leg with `flag = false` plants and shows nothing, and is done in the same way.
4. When the last goal is reached the party gathers there; when all stand on it the run is `Done`. A level with a `day` ends at dusk as well.
5. A run may start at any leg: the ways before are strung as far as ropes go, fixed, and their flags planted.
6. Pace: `speed` x `trekPace` (0.06 m/s) while there is something left to string. Once the way to the goal is whole they go as quickly as it takes for the last of them to be there in about `trekSoon`, never slower than that and never quicker than `speed` x `trekHurry`. Slopes slow them by `trekSlow`, less than in the slice.

### Rope ends (decision 3)
1. By hand, first match: a ledge or peg within `catchR` (`catchFirst` for the run's first rope); a surface within `catchR`, rock or room, whichever is nearer; else the rope recoils, free. By gaze: a ledge within `gazeWide`; else the surface looked at; else it recoils.
2. A new hold in bare rock is a *peg* and costs `pegCost`; on the real room it is a *catch* and costs nothing. Rock too far under (`underLimit`) takes neither.
3. A ledge within `catchR` that cannot be tied to (out of rope, already joined, rock between, snow) gives a recoil, never a peg beside it.
4. A rope may dip into rock by `rockDip`. Deeper anywhere further than `rockEnds` from both its ends, it is not possible: it shows as `Recoil` while pulling. The ends are left out because every rope dips past the rim of its own ledge (its corner is 0.07 out).
5. A ledge of snow takes no rope at either end.
6. The ghost rope of a hand pull lights only on ledges and the real room, never on bare rock: eyes rest on rock all the time.

### No dead ends (decision 4)
1. After every change of ropes or coil, and whenever somebody arrives at a ledge, the run looks for the way from the party to the goal that needs the least new rope. Ropes that hang are free; new ones count at their real length, only where they can be climbed and are clear of rock. New pegs are not counted.
2. If that is more than the coil has, the fewest ropes that would put it right are marked, steep ones first, then the newest. A marked rope pulses at once (`wasted` 0 to 1, `Event.Wasted`, a "hand here" pulse) and comes off by itself after `wasteTime`; not out of a hand, not during a pull, not before those on it or beyond it have walked back. A climber tugging it adds the `scurry` home.
3. A rope that is too steep comes off by itself once a climber has tugged it (one tug), whether it spoils anything or not. Whoever has the lowest number on the ledge goes; the party comes to a steep rope's near end to try it.
4. Without a way to the goal the party goes to the far end of the newest rope from which the coil can still reach the goal, along any further ropes that lead on from there, and waits. So two ropes in a row draw them to the end of the second, in whatever order they were tied.
5. The climb goes on from the leg's start; if ropes behind the party were taken away, from the ledge where most of them stand, if the coil gets them on from there.
6. Whoever is cut off from that ledge for `trekStrand` tumbles off, and after `respawn` comes out there, not at the camp: they lose seconds, not the mountain. The same after a fall.
7. No pinch for `trekIdle` (`idleHint` before the first rope) with a rope to tie: the ghost hand shows the next one.

### Zip (levels with `Idea.Zip`)
1. A rope whose one end lies lower than the other by `zipFall` of its run is a zip line down to that end, however steep. Upward it is an ordinary rope: walked if it can be climbed, otherwise no way up.
2. They let go one after another, `zipGap` apart. Speed gains `zipPull` x sin(slope) a second and loses `zipDrag` x speed, between `zipLeast` and `zipMost`. Wind does not touch riders.
3. Evan goes last. The last rider of a ledge does not brake: past the end he flies `flyTime` in a slow arc, `flyFar` out and toward the player, clear of the rock.
4. A pinch (near, or by gaze within `gazeWide`) catches him: he goes with the hand and stands on the end's ledge when it opens. An open palm within 0.10 m catches him too, where the palm is in play. Else he lands in snow and is back on that ledge after `flyBack`.

### Wind (levels with `Idea.Wind`)
Rule 11 of rope-and-party.md, from the first leg on: the first gust `gustFirst` after the climb begins, on a rope that can teach. Whoever falls comes out at the last flag.

### Palm (levels with `Idea.Palm`)
1. An open palm whose middle is within `palmTouch` of a ledge for `palmDwell`, steady and slower than half `palmCalm`, is beside it. Those who wait there step on, one every `palmOn`, seven at most; not from the goal, nor where a rope leads on already.
2. Beside another ledge, or the same one after the hand has left it, they step off, one every `palmOff`. Snow is no ledge. The first one off at the goal plants the flag.
3. *Steady* is how flat the hand is (0 at `palmTilt`, 1 from `palmFlat`) times how slow (1 up to `palmCalm`, 0 from `palmFast`). Under 0.5 they sit and hold on: nobody steps on or off, nobody falls.
4. A hand lost for longer than `lossGrace` sets them back on the ledge they came from.
5. Whoever has just stepped off does not step on again until the hand has left the ledge, or, when a new stretch that needs the palm has begun, after `palmPause`. If somebody else waits there, all step on.
6. By gaze: a ledge looked at, pinched and let go without looking away calls the carved hand there at `woodSpeed`; the next such pinch sends it on. It waits up to 4 s for those still stepping on, and leaves after `woodRest` unused. Only in stretches that ropes alone cannot do, so it never comes in the way of a rope.
7. The look for dead ends asks at the start of a stretch whether ropes alone can do it. If not, the palm counts as a way between any two ledges within `palmFar`, no rope is ever marked, and the ghost hand shows an open palm (`Cue.flat`) until somebody has stood on one.
8. Those left behind by the hand wait `palmStrand` for a second trip (their ledge pulses after `strayPulse`; the clock rests while the palm is in use), then come alone.

## Edge Cases
- **Several ropes must go before any way opens**: all are marked together and go together.
- **A player on the way to a good idea with pegs**: a peg halfway may be marked although a second peg would save it. The next rope tied clears the mark; a pull that is running holds the clock's end off.
- **The same ledge is the goal of two legs**: it takes the later leg's number and is planted again.

## Dependencies
`sim/Level.kt` and `sim/Api.kt` (the contract); `Surfaces` from `terrain/` (rock) and the room; `levels/` proves its levels against the same rope lengths and slopes.

## Tuning Knobs
| Name | Value | Safe range | Affects |
|---|---|---|---|
| `trekPace`, `trekHurry` | 1.5, 3.4 | 1-2, 2.5-4 | pace of the climb; the quickest they hurry |
| `trekSoon`, `trekSlow` | 7.5, 0.3 | 6-9, 0.2-0.6 | how long the last walk of a leg takes; how much slopes slow them |
| `zipPull`, `zipDrag` | 1.7, 1.4 | 0.8-2, 1-2.5 | how a zip line gathers speed |
| `zipLeast`, `zipMost`, `zipGap` | 0.20, 0.55, 0.12 | 0.1-0.25, 0.4-0.8, 0.10-0.25 | slowest and fastest ride, distance between riders |
| `flyTime`, `flyFar`, `flyUp`, `flyBack` | 4.5, 0.16, 0.05, 2 | 3.5-6, 0.10-0.25, 0.03-0.08, 1-3 | time and room to catch the last rider; what missing him costs |
| `palmTouch`, `palmDwell` | 0.12, 0.35 | 0.10-0.14, 0.2-0.6 | when a hand counts as beside a ledge |
| `palmOn`, `palmOff`, `palmPause` | 0.45, 0.30, 2.5 | 0.3-0.7, 0.2-0.5, 1.5-4 | rhythm of stepping on and off |
| `palmCalm`, `palmFast` | 0.32, 0.60 | 0.25-0.4, 0.45-0.8 | speed at which they stand, and all sit |
| `palmFlat`, `palmTilt` | 0.45, 0.10 | 0.3-0.6, 0.05-0.2 | how flat a hand must be |
| `palmFar`, `palmStrand` | 0.75, 15 | 0.6-1, 10-20 | what the solver trusts the palm with; when stragglers come alone |
| `woodSpeed`, `woodOff`, `woodRest` | 0.24, 0.085, 6 | 0.15-0.3, 0.07-0.1, 4-10 | the carved hand |
| `zipFall` | 0.2 | 0.15-0.3 | which ropes are zip lines |
| `rockDip`, `rockEnds` | 0.015, 0.10 | 0.01-0.03, 0.08-0.12 | which ropes count as going through rock |
| `wasteTime` | 8 | 5-9 | how long a spoiling rope pulses |
| `trekStrand` | 6 | 4-8 | help for whoever is cut off |
| `trekIdle` | 8 | 5-9 | when the ghost hand helps |

## Acceptance Criteria
`TrekTest.kt` and `IdeasTest.kt` in `app/src/test/java/com/jamesashley/expedition/sim/`, one test per rule; every expedition played on its real rock: `production/qa/levels-report.md`, written by `LevelsReport.kt` there. Among them: one steep rope of 0.79 of 1.21 m, 0.42 left, pulses at once and is off within 10 s with the coil whole; in 600 wild runs no moment without a way on lasts over 10 s.
