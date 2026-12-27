# Full Game Rules

> **Status**: all in code: the run over a level, Zip, Wind, Palm, Night, Ice, Haul, the seventh climber and the way home
> **Code**: `sim/Trek.kt`, `sim/Troop.kt`, `sim/Outlook.kt`, `sim/Carry.kt` (palm), `sim/Lamp.kt` (night), `sim/Frost.kt` (ice), `sim/Hoist.kt` (haul), shared parts in `sim/Roping.kt`; numbers in `sim/Tuning.kt`
> **Implements**: `docs/architecture/full-game.md`, decisions 1, 3 and 4

## Overview
The full game's rules where they differ from `rope-and-party.md`; everything not named here holds as written there. Metres, seconds, degrees. Names in `code` are knobs.

## Detailed Rules

### The run over a level
1. Every ledge of the level is an anchor from the start: *camp* first, the others *stone*. A goal becomes a *flag* when its leg begins. The solver, the snapping and the three phases of the slice are gone: the phases are `Camp` (`campTime`), `Climb`, `Done`.
2. A leg starts at the last goal (first: the camp) with its own coil there. The first climber at the goal plants the flag; in that moment the next leg begins, its flag shows and its coil replaces the old one. What was left on the old coil is gone, and every rope that hangs is fixed.
3. A leg with `flag = false` plants and shows nothing, and is done in the same way. If it is the last, everybody counts as there who stands at its goal, also who turned back before the last flag. Whoever stands on a ledge when its flag is planted has reached that flag, also who came there before it was the goal.
4. When the last goal is reached the party gathers there; when all stand on it the run is `Done`. A level with a `day` ends at dusk as well: then everybody is brought back to a ledge first, whatever they were doing, so nobody ends in the air, on a rope or in the basket.
5. A run may start at any leg: the ways before are strung as far as ropes go, fixed, and their flags planted.
6. Pace: `speed` x `trekPace` (0.06 m/s) while there is something left to string. Once the way to the goal is whole they go as quickly as it takes for the last of them to be there in about `trekSoon`, never slower than that and never quicker than `speed` x `trekHurry`. Where the ropes to the next flag hang already when one is won, both walks share one `trekSoon` (the second has at least a third of it): the player can do nothing in either. Slopes slow them by `trekSlow`, less than in the slice. While the player can tie nothing until they are across, they hurry over the ropes by the same formula, never slower than `speed` x `trekBehind`, and those behind the others go at `speed` x `trekBehind`, but on a rope never nearer than 1.3 `spacing` to the one before them.
7. When a flag is planted, only those cheer on the spot who have nowhere to go; whoever still has a way to it walks on at once, cheering.
8. In the camp everybody has a place of their own, in front of the tent or beside it: clear of tent, lamp, coil and basket, and seen from the seat nobody hides another or the ring to pinch.
9. A run begins with `campTime`, in which they come out of the tent. On a level with `Idea.Palm` an open palm that has lain still beside the camp for `palmDwell` ends it: the rest come out one every `palmOn` and step on.

### Rope ends (decision 3)
1. By hand, first match: a ledge or peg within `catchR` (`catchFirst` for the run's first rope); a surface within `catchR`, rock or room, whichever is nearer; else the rope recoils, free. By gaze: a ledge within `gazeWide`; else the surface looked at; else it recoils.
2. A new hold in bare rock is a *peg* and costs `pegCost`; on the real room it is a *catch* and costs nothing. Rock too far under (`underLimit`) takes neither.
3. A ledge within `catchR` that cannot be tied to (out of rope, already joined, rock between, snow) gives a recoil, never a peg beside it.
4. A rope is measured from ring to ring (length, slope, cost), and drawn and walked from rim to rim: it leaves each ledge at the rim that faces the other end, `rimUp` above the lip (half sizes `rimW` x `rimD`; the camp `campW` x `campD`; a peg `pegW` x `pegD`). They step over the ledge to the rope and from it to their places.
5. A rope may dip into rock by `rockDip`, measured on the drawn curve. Deeper anywhere further than `rimRock` from its rims, it is not possible: it shows as `Recoil` while pulling.
6. A far pull makes a peg only when the look has rested on that spot for `pegDwell`; a near one only with rock within `pegNear` of the fingers. Else the rope recoils.
7. A peg holds `pegRoom` climbers, whatever brings them there. The others queue on the rope before it, `spacing` apart, and turn round if the climb goes on elsewhere. Riders of a zip line brake and hang from it in the same row, moving up as places come free; cut off together with the peg, they come back together. The carved or open hand sets down no more than fit. Whoever would be put on a full peg is put on the ledge they came from.
8. A ledge of snow takes no rope at either end.
9. The ghost rope of a hand pull lights only on ledges and the real room, never on bare rock: eyes rest on rock all the time. The rope's end in free air does not keep it out, although the air takes no pegs here. What does: the end or the hand within `cancelR` of its start, the fingers at an anchor or at rock they may not tie to, a ledge the coil cannot reach, or one nearer to the eye than `ghostMin` (the hand reaches that itself).
10. By gaze, what is nearer to the look is taken: a rope only when it is more than `gazeRing` nearer than a ledge, both within `gazeTight`. What lights is what a pinch takes; the basket's handle lights too (`Target.Basket`).
11. Before the first rope of a climb is tied, a hand that tracking lost in a pull and that comes back open within `lossGrace`, `catchFirst` from a ledge a rope may go to, has let go there: the rope is tied. Not by gaze, not back at the start of the pull, and never after the first rope, even if that one is gone: from then on, as in the slice, a lost hand ties nothing. (Room lane, `production/qa/first-rope.md`; provisional.)

### Without eye tracking (`Run.byEyes` false)
The look is then the face's, which points 5 to 10 degrees beside what the eyes are on, always about the same way.
1. What is nearest to the look is taken within `gazeFace`, a rope within half of that, instead of `gazeWide` and `gazeTight`. Each pinch at nothing, and each pull that ties nothing, adds 3 degrees, 12 at most, until a rope is tied: nobody is shut out for good.
2. Whoever pinches a thing means it. The angle between the face and what was taken corrects the look for the rest of the pull; and once a rope hangs on ledges of the mountain, and both its ends show the same to within 4 degrees, for the pulls after it. A peg or a hold in the room teaches nothing: it may have been a mistake.
3. The ledge most likely meant counts as 7 degrees nearer until a rope has shown the offset, 3.5 after that and one more for each pinch or pull that came to nothing: where the next rope begins, or, with them on the carved hand, where it is to bring them. Not in a gust with somebody on a rope, nor while a rope pulses: then a rope is meant.
4. While somebody has stood in the dark for `lampHint` the light grows by 4 degrees a second, 14 at most, and shrinks again once they are found. While no rope can be tied until they have walked, it begins after `lampWiden`, with eye tracking too, there up to `lampFace`.
5. Eye tracking may come and go at any time: with it nothing of this applies, and what a rope has shown is kept.

### A pause (`Run.pause`)
1. The menu, or Home. A pull recoils, a hold, a lift and the basket's handle are let go. No time passes for the simulation, however long it is.
2. When the run goes on, wind, daylight, ice, the basket and the strength of whoever hangs wait for `breath`, or until a hand has taken something. Climbers walk on meanwhile.
3. Whoever stands on the palm waits there for the hand, `breath` and `lossGrace` long, and glides to where it is seen again (0.8 m/s). Without a hand they sink back to their ledge (0.6 m/s): nobody jumps. The gliding holds for every loss of the hand, not only for a pause.

### No dead ends (decision 4)
1. After every change of ropes or coil, and whenever somebody arrives at a ledge, the run looks for the way from the party to the goal that needs the least new rope. Ropes that hang are free; new ones count at their real length, only where they can be climbed and are clear of rock. New pegs are not counted.
2. If that is more than the coil has, the fewest ropes that would put it right are marked: a rope to a peg first, then the one that leaves the most to spare; never one because it is the newest. A marked rope pulses at once (`wasted` 0 to 1, `Event.Wasted`, a "hand here" pulse) and comes off by itself after `wasteTime`; not out of a hand, not during a pull, not before those on it or beyond it have walked back. A climber tugging it has to come home first. A short pinch on a pulsing rope takes it back too, with no pull and `Event.TakenBack`: at once, or with somebody out on it or beyond it as soon as they are back. Only on one that pulses: any other rope still has to be pulled away.
3. A rope that is too steep is tried by one climber at its foot for `tryTime` (`Tug`, `Event.TooSteep`) and then comes off by itself, whether it spoils anything or not. No hand asks for it; the ledge the next rope goes to is lit from the moment it is tied (`Run.mark`), and the coil counts it as back as soon as it comes off. Not one they came down on: a zip line that has been ridden, or whose top hangs together with the party, is left alone by those below. Whoever has the lowest number on the ledge goes; the party comes to a steep rope's near end to try it.
4. Without a way to the goal the party goes to the far end of the newest rope from which the coil can still reach the goal, along any further ropes that lead on from there, and waits. So two ropes in a row draw them to the end of the second, in whatever order they were tied. A rope leads away from where most of the climbers stand when it is tied, not from where the stretch began: tied back to its start, it leads there.
5. The climb goes on from the leg's start; if ropes behind the party were taken away, from the ledge where most of them stand, if the coil gets them on from there.
6. Whoever is cut off from that ledge for `trekStrand` (`strandLast` once the way to the flag is whole and no palm could fetch them) tumbles off, and after `respawn` comes out there, not at the camp: they lose seconds, not the mountain. The same after a fall.
7. No pinch for `trekIdle` (before the first rope `idleHint`, on expedition 1 `firstHint`: at once) with a rope to tie: the ghost hand shows the next one. It starts where the party gathers, and it shows only what can be done now: both ledges are there, the coil has the rope, nothing is in the way. It shows the level's own way as long as the rope for the rest of it is there, else the way that takes the least new rope. A rope that has to come back first pulses instead. Whoever hangs for `hangHint` pulses too. So nobody waits 10 s without an offer, whatever is left to do. A pull does not begin that wait anew and counts towards it, only a rope tied begins it anew, and it rests while all stand still for Hob; and what came to nothing in this stretch makes it shorter: `trekFail` for each pull that tied nothing, twice that for a rope that had to come back, down to `trekLeast`. Whatever the hands do in between, the hint is there `trekTry` after the first pinch since the last rope, even while a rope is still held out; that long a try counts as one that failed, so the hint stays. The time in which nothing can be done, and in which a hand steadies a rope in the wind, does not count.
8. If the next rope can only be tied from a ledge they have left, they walk back there; before that a too steep rope beside them is tugged at and comes off.
9. Last resort: with all of the stretch's rope back on the coil and still too little for any way, the coil grows by what is missing.

### Hints that stay (2026-12-24)
1. Once a try has failed in a leg, or where only the palm leads on, a hint that is there stays through every pinch and pull. A failed try is a pull that ties nothing, a pinch at nothing or at a ledge that gives no rope, a basket that slips back, and a call of the carved hand to where they stand on it already. None of them begins the wait anew; only a rope tied, a rope held that needs it, a rescue or a new leg does.
2. `Cue.strength` 0..1 says how strongly to draw it: `hintFrom`, plus `hintTry` for each failed try, and by time alone 1 after `hintGrow` seconds in view. It never falls while the leg is unsolved. It is 0 for as long as the player does the right thing: an open palm within `palmNear` of the ghost palm's start, the right ring lit by a pull from the right ledge, the pulsing rope held, the eyes on whoever stands in the dark. If they give that up it is back as strong as it was.
3. Where only the palm leads on (`palmHint` seconds, at once until somebody has stood on one), a ledge from which the coil reaches no other ledge does not light. It gives one rope, which springs back; after that a pinch there gives none, clicks, and makes the hint stronger.
4. A look-and-pinch of the system (`Hands.point`) counts as a look, not as fingers at the ledge: a short one calls the carved hand (Palm 6), and so does any at a ledge that gives no rope.
5. Every hint carries the gesture that works, whichever way they pinch. Somebody who hangs: `CueKind.Anchor` with `Cue.to` straight above, pinch and lift; at once instead of after `hangHint` when somebody has fallen before. Those cut off: `CueKind.Anchor` with `flat`, the palm from their ledge to where the others wait, if the level has the palm and it is within `palmFar`; else only the mark, for they come by themselves. The wind: once it has taken somebody, the next gust shows the rope to hold (`CueKind.Rope`), as the first one does. Somebody in the dark comes before the next rope.
6. Bare rock takes no peg nearer than `pegLeast` to where the rope begins: a short pull springs back and leaves the coil whole.
7. An open palm held within `palmTouch` of the carved hand, or of its ledge, for `palmDwell` takes them over from it; they glide across.

### What the run shows (after the fourth review, 2026-12-25)
1. **The ring** (`Run.mark`) stands on the ledge the hint means: with every cue that leads to a ledge, the pulsing coil included, and without a cue from the moment a rope is refused or has come back until the next one is tied. While a rope is to be taken back nothing else is lit.
2. **The flag that is too far** (`Anchor.distant`): this leg's flag is dimmer while neither a rope of the length there is nor the palm gets there from where they gather.
3. **A refused rope says why**: `Event.Recoiled.why` is `TooLong` (the coil does not reach, or the rope was held out taut) or `Rock` (something in the way), with the ledge it was meant for and a climber who may try it. Null where the player thought better of it, a hand was lost, or it came off by itself. Too steep: No dead ends, 3. The rules wait for none of these pictures.
4. **To be taken back**: the cue at such a rope (`CueKind.Rope` with `to`) runs from its middle toward the party, `takeBack` x 1.3 long. Copied as it looks, it works. Without `to` the rope is only to be held, in a gust.
5. **Calm** (`Run.calm`): while Hob is found (`Run.still`) and while the basket is hauled there is no gust and no ice cracks; what blows ends, what was coming does not come. Hauled is: a hand on it, up to `haulCalm` after a hand has let go of a basket that has left its ledge, or all there and only the basket missing. The day goes on during a haul. Ropes the climbers still walk on do not make it calm.

### Zip (levels with `Idea.Zip`)
1. A rope whose one end lies lower than the other by `zipFall` of its run is a zip line down to that end, however steep. Upward it is an ordinary rope: walked if it can be climbed, otherwise no way up.
2. They let go one after another, `zipGap` apart. Speed gains `zipPull` x sin(slope) a second and loses `zipDrag` x speed, between `zipLeast` and `zipMost`. Wind does not touch riders.
3. Evan goes last. The last rider of a ledge does not brake, unless the rope ends at a peg: past the end he flies `flyTime` in a slow arc, `flyFar` out and toward the player, clear of the rock.
4. A pinch (near, or by gaze within `gazeWide`) catches him: he goes with the hand and stands on the end's ledge when it opens. An open palm within 0.10 m catches him too, where the palm is in play. Else he comes down (Falling, below), can still be picked up while he sits there, and is back on that ledge `flyBack` after he has gotten up.

### Falling (since 2026-12-25)
1. Whoever falls off a rope or a ledge, or flies past the end of a zip line uncaught, comes down on the first real thing under them: the rock, the thing or the table the mountain stands on, past the table's edge the room's floor, on `Base.Cloud` the top of the bank. Where the rock is too steep to sit on (over 37 degrees) they slide on down. Nobody ends a fall on a ledge of ice: it can go.
2. A flight keeps its arc for `flyTime`, or until the arc meets something; from there they drop with `flyDrop`. They sit for `sits`, then they are gone and come out again.
3. A fall into the depth takes 1.4 s, a short one less; they sit until 2.6 s after it began, 1.2 s at least. When they are back does not depend on it: `respawn` after it began.
4. `Climber.landed` counts the seconds since they came down, in `Fall` and in `Fly`; 0 in the air.
5. Where nothing is known of the room below, the surface the mountain stands on counts as going on for ever.
6. There must be room to sit: 11 mm of air round the middle of the body, 28 mm to whoever else sits there or is on the way there, and nothing standing in it: no flagpole, no peg, no rope lower than 35 mm. Else they come down on the nearest such place of the same surface, at most 60 mm aside; without one, out of the rock as far as that surface goes, and beside people and things where they would have come down anyway. This is settled when the fall begins, and the whole way down bends toward it. The times do not change.
7. A rope may graze the rock: who falls from inside a face comes out of it first.

### Wind (levels with `Idea.Wind`)
Rule 11 of rope-and-party.md, from the first leg on: the first gust `gustFirst` after the climb begins, on a rope that can teach. Whoever falls comes out at the last flag. A gust is certain `gustAhead` before it warns, and says so with its side (`Run.gustIn`, `Run.gustSide`), so that it can be heard before it is seen. On a last stretch without a flag, the way home, the wind is over once somebody is there: what blows or was coming dies away, and nothing comes after it. With a flag it blows on for those still on the rope. All gusts of a mountain come from one side. On expedition 4, which teaches the wind, the first gust is certain as soon as somebody is on a rope that can teach, and meets that one climber: the others wait on their ledges until it is over.

### Palm (levels with `Idea.Palm`)
1. An open palm whose middle is within `palmTouch` of a ledge for `palmDwell`, steady and slower than half `palmCalm`, is beside it. Those who wait there step on, one every `palmOn`, seven at most; not from the goal, nor where a rope leads on already.
2. Beside another ledge, or the same one after the hand has left it, they step off, one every `palmOff`. Snow is no ledge. The first one off at the goal plants the flag.
3. *Steady* is how flat the hand is (0 at `palmTilt`, 1 from `palmFlat`) times how slow (1 up to `palmCalm`, 0 from `palmFast`). Under 0.5 they sit and hold on: nobody steps on or off, nobody falls.
4. A hand lost for longer than `lossGrace` sets them back on the ledge they came from, at an even pace.
5. Whoever has just stepped off does not step on again until the hand has left the ledge, or, when a new stretch that needs the palm has begun, after `palmPause`. If somebody else waits there, all step on.
6. By gaze: a ledge looked at, pinched and let go without looking away calls the carved hand there at `woodSpeed`; the next such pinch sends it on. It waits up to 4 s for those still stepping on, and leaves after `woodRest` unused. Only in stretches that ropes alone cannot do, so it never comes in the way of a rope.
7. The look for dead ends asks at the start of a stretch whether ropes alone can do it. If not, the palm counts as a way between any two ledges within `palmFar`, no rope is ever marked, and the ghost hand shows an open palm (`Cue.flat`) until somebody has stood on one.
8. Once the carved hand has set everybody down it goes after `woodDone`, and nobody steps on it again until it is called to that ledge.
9. They step off, and do not step on, where a rope of this stretch leads on.
10. A rope pulled away from its ledge and brought back to it by the eyes is a rope thought better of: it never calls the carved hand. Drawn on to another ledge from where the hand lies, it still sends it there.
11. A hand somebody stands on that has not moved, with nobody stepping on or off, for `palmHint` shows the ghost palm from where it is to the goal, or to the next ledge if the goal is further than `palmFar`.
12. Those left behind by the hand wait `palmStrand` for a second trip (their ledge pulses after `strayPulse`; the clock rests while the palm is in use), then come alone.

### Night (levels with `Idea.Night`, while the sky is Night)
1. The sky is the level's, then that of the last leg begun that names one. Under any other sky nothing here applies and `Run.lantern` is null.
2. Light is a cone of `lampWide` round the look, fading to none at 1.6 times that; and a pool of `lampPool` round the camp and every planted flag. Without eye tracking it goes with the head and is `lampFace` wide, for a face points higher than its eyes (`Run.byEyes`).
3. Whoever is in the dark for `lampGrace` stands still (`Freeze`), on a rope or before setting out, and goes on when the light is back. Nobody slips or falls for being in the dark. Riders of zip line, palm and basket do not stop.
4. Ropes can be tied to and from dark ledges. After `lampHint`, the first time in a run after `lampFirst`, a mark shows where somebody stands in the dark. It says "look here" (`CueKind.Look`), not "hand here": the light goes with the eyes, in the same frame, whatever the hands do.
5. The first beat, on a level that begins at night: in `nightRun` the light runs from the camp to where the player looks, and where the look then rests for `nightRest`, on a ledge or on the rock, something small answers for `nightAnswer` (`Lantern.answer`, `since`), and one of them points there. Another place, another answer, until `nightBeat` seconds of looking at the mountain are over; before the first look at it that clock stands. The light the rules go by is where the eyes are from the start, and nothing waits for the beat.

### Ice (levels with `Idea.Ice`)
1. A ledge of ice groans at the first boot, cracks after `iceCrack` and falls after `iceFall`; it is back after `iceBack` (`Anchor.crack`, `Event.Ice` 0, 1, 2). It goes in steps to be seen and heard: a groan, a crack at `iceCrack`, another half way to `iceFall`, gone; `crack` is 0.1, 0.4, 0.75 and 1. The first ice of a run cracks only while somebody stands on it and rests meanwhile. A ledge where a flag stands or is to stand does not start.
2. While a rope leads on and somebody is still coming off it, it holds; it goes behind the last of them. So the time is for the player's rope, not for their walk.
3. When it falls, its ropes spring back to the coil (`Event.Recoiled`). Who stands on it tumbles and comes out at the last flag; who is within 0.10 m of a rope's other end makes it there. Nothing can be tied to it, nor from it, until it is back.
4. Ropes are used again: those of earlier legs come off by themselves once nobody needs them. When the next rope is longer than what is left, the oldest rope that nobody has still to step on glows and is shown to be taken back, while the last of them are still on it: before the player is stuck, not after. A hand may pull it at once; it comes in as soon as the last is off it. By itself it comes off after `iceWaste`, and after `iceFirst` until a hand has taken one back in this run, counted from when they are off it. The coil goes with them from ledge to ledge (`Run.coilOn`); the rope runs onto it in `reelTime` (`Run.reel`), then the next ledge is lit. Also in a gust: a rope that pulses, or that is too steep for anybody, comes back then too; any other is only held (rope-and-party.md, rule 20). The look for dead ends therefore counts a way's longest rope, not the sum.
5. A peg has no room for all, so the rope to it does not come free: they go there only if the coil has the next rope already.
6. On ice that has groaned they go at `iceRun`, and the ghost hand comes after `iceIdle`.

### Haul (levels with a `haul`)
1. A basket hangs from a pulley over `top`, its load at `bottom`. On expedition 7 the load is hurt Fitz: he is the first out of the tent (0.3 s; the others 0.35 s later than elsewhere) and sits in the basket until it is up. Pulled up alone he wins no flag: that takes somebody who came by rope. The handle hangs 22 cm under the pulley and to its right, so that the hand does not pass over the basket, or to its left where that stands clearer of the ring from the seat. The handle, or the rope above it, is taken within `haulGrab`, or by gaze within `gazeWide`, when no ledge, rope or hanging climber is nearer to the fingers or the look. When only the basket is missing it is favoured: by hand over ledges and ropes, by gaze by 2 degrees.
2. Pulling down raises it: `haulPull` times the haul's `weight` metres of rope for the whole way (weight 1 unless the level says less), `haulNotches` notches. Let go, it slips back by `haulSlip` a second to the last notch, never further. The other hand can take hold before the first lets go.
3. It can be pulled from the start where it stands in the camp, else in the leg with `basket`. That leg is done when somebody is at the goal and the basket is up; when only the basket is missing the ghost hand pulls down from the handle, 1.2 notches far, so that a pull copied from it holds.
4. Fingers between the red ball and the rope's raised end take whichever is nearer (`Grabber.endFor`).

### The seventh climber, and the way home
1. Where the haul's `bottom` is not the camp, Hob (6) sits in the basket from the leg with `basket` on. From when the first of them reaches him all stands still (`Run.still`); it begins (`Event.HobFound`) when all six are there, or after `hobWait`, and lasts `hobStill`. Nobody leaves that ledge meanwhile, and nobody ever shoots past it off a zip line. While it lasts: no wind, no ice, no daylight lost, nobody hanging loses time, no haul and no ghost hand. Those still on their way come up. When it is up he climbs out at `top` and goes with the others; he is then the last on every zip line.
2. On a last leg with `flag = false` in a level with the palm, the run is `Done` when all of them stand on a palm at the goal: the player's, or the carved hand. For whoever plays by gaze, or while no hand is tracked, that comes by itself `woodComes` after the first of them is home. For whoever took the last thing with the fingers it stays away, and the ghost palm shows what is wanted; only if no open hand is held out for `woodLate` does it come, so that nobody is stuck. They stay on the palm, wherever the player takes it; if it is lost after the end, the carved one is there in its place.
3. A stretch without a flag names its goal from its first moment (`Run.home`): that ledge is marked at once, with a mark of its own and not with the "hand here" pulse, which asks for a pinch; and after `homeIdle` the ghost hand shows the level's own way there, on level 8 the one slide from the summit to the camp.
4. With the rope home in the room (`Trek.homeward`, set before the last flag is won) that last stretch is not begun: the run is `Done` once all of them stand at the last flag, all seven counted, and play/Homeward.kt takes over. Off, which it is unless somebody sets it, the run is the same as without it, frame for frame. It does nothing on a level whose last leg has a flag.

## Edge Cases
- **Several ropes must go before any way opens**: all are marked together and go together.
- **A player on the way to a good idea with pegs**: a peg halfway may be marked although a second peg would save it. The next rope tied clears the mark; a pull that is running holds the clock's end off.
- **The same ledge is the goal of two legs**: it takes the later leg's number and is planted again.

## Dependencies
`sim/Level.kt` and `sim/Api.kt` (the contract); `Surfaces` from `terrain/` (rock) and the room; `levels/` proves its levels against the same rope lengths and slopes.

## Tuning Knobs
| Name | Value | Safe range | Affects |
|---|---|---|---|
| `trekPace`, `trekHurry` | 1.5, 5 | 1-2, 2.5-6 | pace of the climb; the quickest they hurry |
| `trekBehind` | 2.6 | 1.5-3 | pace of those behind while others wait |
| `trekSoon`, `trekSlow` | 6, 0.3 | 5-9, 0.2-0.6 | how long the last walk of a leg takes; how much slopes slow them |
| `zipPull`, `zipDrag` | 1.7, 1.4 | 0.8-2, 1-2.5 | how a zip line gathers speed |
| `zipLeast`, `zipMost`, `zipGap` | 0.20, 0.55, 0.12 | 0.1-0.25, 0.4-0.8, 0.10-0.25 | slowest and fastest ride, distance between riders |
| `flyTime`, `flyFar`, `flyUp`, `flyBack` | 3.8, 0.16, 0.05, 0.5 | 3.5-6, 0.10-0.25, 0.03-0.08, 0.3-3 | time and room to catch the last rider; what missing him costs |
| `flyDrop`, `sits` | 1, 1.2 | 0.6-3, 0.8-2 | how fast an uncaught flier drops after the arc; how long he sits where he came down |
| `palmTouch`, `palmDwell` | 0.12, 0.35 | 0.10-0.14, 0.2-0.6 | when a hand counts as beside a ledge |
| `palmOn`, `palmOff`, `palmPause` | 0.45, 0.30, 2.5 | 0.3-0.7, 0.2-0.5, 1.5-4 | rhythm of stepping on and off |
| `palmCalm`, `palmFast` | 0.32, 0.60 | 0.25-0.4, 0.45-0.8 | speed at which they stand, and all sit |
| `palmFlat`, `palmTilt` | 0.45, 0.10 | 0.3-0.6, 0.05-0.2 | how flat a hand must be |
| `palmFar`, `palmStrand` | 0.75, 10 | 0.6-1, 10-20 | what the solver trusts the palm with; when stragglers come alone |
| `woodSpeed`, `woodOff`, `woodRest` | 0.24, 0.085, 6 | 0.15-0.3, 0.07-0.1, 4-10 | the carved hand |
| `woodDone`, `woodComes`, `woodLate` | 0.8, 5, 20 | 0.5-1.5, 4-12, 15-40 | when it goes once empty; when it comes by itself at the end, by gaze and by hand |
| `hobStill`, `hobWait` | 3, 4 | 2-4, 3-5 | how long all stands still for Hob; how long the first waits for the others |
| `gustAhead` | 1 | 0.5-2 | how long a gust is heard before it shows |
| `rimW`, `rimD`, `campW`, `campD`, `rimUp` | 0.072, 0.050, 0.086, 0.055, 0.0045 | as the rock is drawn | where ropes leave a ledge |
| `pegW`, `pegD`, `pegRoom`, `pegDwell`, `pegNear` | 0.037, 0.027, 3, 0.4, 0.06 | as drawn, 2-4, 0.3-0.6, 0.04-0.08 | a peg's little ledge; how sure a peg has to be |
| `lampWide`, `lampFace`, `lampPool`, `lampGrace`, `lampHint`, `lampFirst`, `lampWiden` | 6, 12, 0.11, 0.3, 3, 1, 1 | 5-8, 9-14, 0.08-0.15, 0.2-0.6, 2-6, 0.5-2, 0.5-3 | the lantern |
| `iceCrack`, `iceFall`, `iceBack` | 4, 20, 8 | 3-8, 12-22, 5-10 | how long ice holds. The crack is early so that a quick player sees it too; it falls no earlier. The page's 6 and 10 left no time: six climbers need 5 s to cross and 5 s to leave |
| `iceIdle`, `iceWaste`, `iceRun` | 3, 5, 2.4 | 1.5-5, 3-7, 1.5-3 | help and pace on ice |
| `iceFirst`, `reelTime` | 8, 0.8 | 6-10, 0.4-1.2 | time to see what the sign at a used rope means; how long the coil grows |
| `tryTime` | 2 | 1.5-3 | how long one of them tries a rope that is too steep |
| `nightBeat`, `nightRun`, `nightRest`, `nightAnswer` | 3, 0.8, 0.25, 1.2 | 2-5, 0.5-1.2, 0.15-0.4, 0.8-2 | the first light |
| `haulCalm` | 4 | 2-6 | how long the storm rests between two pulls at the basket |
| `haulPull`, `haulNotches`, `haulSlip`, `haulGrab` | 1.3, 6, 0.10, 0.08 | 1-1.8, 4-8, 0.05-0.2, 0.06-0.10 | five to seven strokes; what letting go costs |
| `zipFall` | 0.2 | 0.15-0.3 | which ropes are zip lines |
| `rockDip`, `rimRock` | 0.015, 0.02 | 0.01-0.03, 0.01-0.03 | which ropes count as going through rock (`rockEnds` only serves the old level check) |
| `wasteTime` | 8 | 5-9 | how long a spoiling rope pulses |
| `trekStrand`, `strandLast` | 6, 3 | 4-8, 2-5 | help for whoever is cut off; once all others only wait for them |
| `trekIdle`, `nightIdle` | 8, 5 | 5-9, 4-8 | when the ghost hand helps; at night |
| `trekTry` | 6 | 4-8 | seconds of trying until the ghost hand is there, whatever the hands do |
| `trekFail`, `trekLeast` | 2.5, 2 | 1.5-4, 1.5-3 | how much sooner the ghost hand helps after tries that failed; the soonest |
| `hintFrom`, `hintTry`, `hintGrow` | 0.35, 0.13, 20 | 0.2-0.5, 0.1-0.25, 10-30 | how strongly a hint begins, what each failed try adds, seconds until it is at its strongest by itself |
| `palmNear` | 0.30 | 0.2-0.4 | how near an open hand puts the ghost palm out |
| `firstHint` | 0 | 0-2 | the ghost hand before the first rope of expedition 1 |
| `homeIdle` | 2.5 | 1.5-4 | the ghost hand on the way home |
| `palmHint` | 4 | 3-6 | when a loaded hand is shown where to go |
| `hangHint` | 4 | 3-8 | when somebody who hangs pulses |
| `gazeRing` | 1 | 0.5-2 | degrees by which a rope must be nearer to the look than a ledge |
| `gazeFace` | 12 | 10-14 | how far beside a thing a face may point, without eye tracking |
| `breath` | 2.5 | 1.5-4 | the calm after a pause |
| `pegLeast` | 0.25 | 0.15-0.3 | how far from its start a rope needs to be before bare rock takes a peg |
| `ghostMin` | 0.50 | 0.50-0.70 | what the ghost rope leaves to the hand |

## Acceptance Criteria
`TrekTest.kt`, `EndsTest.kt`, `IdeasTest.kt`, `HardTest.kt`, `StrangerTest.kt`, `FirstTimerTest.kt`, `CampTest.kt`, `FaceTest.kt`, `PauseTest.kt`, `TryTest.kt`, `HintTest.kt`, `FallTest.kt`, `LastFlagTest.kt` and `WildPagesTest.kt` in `app/src/test/java/com/jamesashley/expedition/sim/`, one test per rule; every expedition played on its real rock in made-up rooms: `production/qa/levels-report.md`, by `app/src/pc/java/com/jamesashley/expedition/bots/BotsTest.kt`. Among them: one steep rope of 0.79 of 1.21 m, 0.42 left, pulses at once and is off within 10 s with the coil whole; in 600 wild runs no moment without a way on lasts over 10 s.

## The guide hand (2026-12-25)

The hand of light teaches what the player has not done yet. Once they have done it, it stays away, also on later launches (`play/Learned.kt`, `LearnedTest`).

| Learned | When |
|---|---|
| Tie a rope | two ropes tied |
| Carry on the palm | all got off somewhere else than where they got on |
| Hold a rope in the wind | a rope was held through a gust and nobody slipped |
| Lift somebody who hangs | taken by the player and back on the rope |
| Take a rope back, haul the basket, tie the rope across the room, put the camp down | done once (the basket: three notches) |

- It comes back only after 60 s in which nothing got on at all; on expedition 1 after 15 s, since somebody else may be wearing the headset (`Teach`).
- The hint cards, the first-gust card and the line about the open hand follow the same record.
- Whoever climbed expeditions before this was counted knows what those teach.
- At the very end the six ask for the hand: that hand is always shown.
- The rules' cues stay as they are: the climbers still look, point and ask.

## Cards and the mountain (2026-12-25)

No card may stand behind the mountain. Every card and line in the climb is looked at from the player's eye four times a second (`play/Clear.kt`); if rock, a rope or a climber is before it, it glides to a clear place. A card that can be seen whole never moves. `ClearTest`: all eight expeditions, 1,008 head positions a card, none left hidden.

## Knowing the seven (2026-12-25, design/story.md, slice 1)

1. **Names.** A name stands over a climber's head when the player's look rests on them for a second, when a fingertip rests near them for a second (a hand on its way to a rope does not count), or when they stand alone on the palm. It is the name of whoever is meant, busy or not, and it stands over the figure as drawn and over anybody on their shoulders. One name at a time, 2.2 s. It goes at once when anybody hangs, a rope is pulled, the wind blows, the guide hand is out or the result is in. At night a look is the lantern, so only the hand asks.
2. After three times by look the player knows them, and only the hand brings the name up.
3. **What happened to them** is written down when a climb ends. A climb that is broken off leaves nothing. The newest thing counts, the rarest first within one climb: a fall, a catch by the player's hand, a flag; a ride on the palm only for somebody who has no story yet.
4. **Marks stay.** Two catches by the player's hand: a belt of rope. A fall: a patch on the hood. A second fall: a second patch, and no more than that. They show on the mountain, on the title, in the photograph and in the diary.
5. **The diary** has a second spread with the seven. Whoever's name has not been seen is an outline. After expedition 8 Hob writes a line of his own under each of Ada's.
6. **Ways to the diary,** from the first expedition on: the button on the title card, the button on the summit card (won or lost), and the climbers on the title. Whoever is looked at there waves, with their name over them once it is known; a pinch, by hand or by look, opens their page. "The climbers", "Play Two Left again", "Free Climb" or "The mountains", and "Close" stand in the two bottom rows of the diary.
7. **The diary at the summit** takes the place of the summit card and stands where no rock is before it; it may cover the party while it is read. Close brings the summit card back. An expedition, Free Climb or Two Left chosen there ends the climb and starts at the tent.

Values: `play/Lives.kt` (BELT, SHOWN, KNOWN), `play/Tag.kt`, `figure/Notice.kt` (RESTS), `play/Greeting.kt` (LOOK, TOUCH, BALL). Tests: LivesTest, PeopleTest, GreetingTest, CardSpotTest (the diary's place).
