# Game Brief: Small Expedition

<!-- Fixed for the experiment (2026-12-23). Both arms build from this file, byte for byte. Do not rewrite it. -->

## In your words

"I like small expedition" (owner, 2026-12-23, choosing from four pitches after playing a browser toy of each). The
pitch chosen: *Thumb-sized mountaineers climb your real furniture on the ropes you string for them.*

**Pitch:** Thumb-sized mountaineers climb your real room on the ropes you string for them by hand.

**Genre:** mixed-reality route puzzle; the room is the level.

**Controls:** bare hands. Pinch a place, pull, let go on another place: a rope. Pinch a rope and pull it off to take
it back. Pinch a dangling climber and lift to save them. For a place out of reach, look at it and pinch: the rope end
goes where your eyes are. Everything also works by gaze and pinch alone.

**Question:** does stringing ropes across your own room for a tiny climbing party feel good by hand, and can the
headset find enough of the real room to make it the mountain?

**Hooks:** your room is the mountain, so every room is a different climb · a rope droops, and a long rope hangs too
steep at its top to climb, so you need stepping stones · a roped party of six small people with some character.

**Intent:** soft failure: nobody dies; a climber who falls dusts off and walks back to camp *(you said, from the toy)*.

## Look and references
- Look: a storybook alpine expedition at the scale of model-railway figures. Climbers about 3 cm tall, round-headed,
  each in a different bright parka with a pack, readable from a metre away. Rope is a bright braided orange line
  that visibly sags. Brass pegs, a canvas tent with a lantern, a red pennant for the summit, a puff of chalk at each
  footstep. Solid, alpha-blended colour: glow effects draw nothing over a lit real room. Every figure built from
  shapes, moved by code (bob, lean, wave, dangle).
- References: 1930s alpine expedition posters (colour, lettering); a model railway's figure sets (scale, charm).
- View: 3D in the player's real room through passthrough · Camera: the player's head.

## First minute
A tent pops up on the nearest surface in front of you (a camp ledge in the air, just below eye level, if no surface
is found). Six climbers file out, walk to the edge and stop. The leader points across a gap at a red flag about an
arm's length away. A coil of rope at the edge pulses. You pinch it, pull, and a rope follows your fingers, sagging;
you let go by the flag and it catches with a clink. The party ropes up and crosses. The leader plants the flag and
they cheer. That is the first summit, inside 90 seconds, with no words. Then the real flag appears, higher and
further, and the rope meter shows what you have left.

## Challenge
From about minute two the summit cannot be reached with one rope: a long rope hangs too steep at its top, so the
route needs two or three shorter ropes by way of stepping stones, and the rope budget is tight enough that a
wasteful route runs out. From about minute three gusts come (heard and seen first): long ropes sway, a climber on
one may slip and dangle, and you have a few seconds to pluck them back. A fallen climber walks back to camp, which
costs daylight. Dusk ends the expedition; the result is how many reached the summit.

## Core loop
- Read the room for a route to the flag: where can a rope start and end, what is too steep, what is too far.
- String it while the party climbs: they set off along whatever exists, so you build ahead of them.
- Keep them on it: steady or shorten ropes in gusts, rescue slips. Hands stay busy; nobody waits for a finished route.
- Summit, see the result, and get a higher flag or a new room.

## Goal & fail state
- Get the whole party to the summit flag before dusk. A run ends at dusk or when all six are up. Result: climbers at
  the summit, rope left, time. Restart is instant.

## Features
- [ ] Rope stringing by pinch, pull and release, with the rope drawn sagging while you pull, and a rope meter.
- [ ] Rope ends that catch on the real room where it is known and on a brass peg in the air where it is not, so a
      rope is never refused for want of a surface.
- [ ] A roped party that follows any route: walks ledges, crosses and climbs ropes, speed by slope, stops and shows
      where it is stuck.
- [ ] The too-steep rule from rope droop, shown while pulling, and taking a rope back.
- [ ] Camp and flag placed by a small solver from what the room offers, with a made-up room when nothing is found.
- [ ] Gusts, slips and rescue by pinch-and-lift.
- [ ] Daylight, the summit result, Restart and Quit on a themed panel; sound for every action; autoplay by fake hands.

## Your systems
- rope stringing and droop · in the slice
- route following for the party · in the slice
- anchors on the real room, with pegs as the fallback · in the slice
- flag and camp solver · thin stand-in *(guessed)*
- gusts and rescue · in the slice
- looking to place a far rope end · thin stand-in *(guessed)*
- zip lines, taking rope up to reuse it on a second summit, night camps and a lantern · later

## Keep
-

## Avoid
- No dependence on walking the room mesh or on physics against it: neither has been tried on this headset. The route
  is ropes and the small ledges at their ends; real surfaces only decide where ends catch and where camp and flag go.
- No waiting: the toy showed the player mostly watches once the route is up. The party moves as soon as any rope exists.
- No arms held up: anything above shoulder height is placed by looking and pinching.
- No fine aiming: a rope end shifts to the nearest good spot within about 10 cm.
- No text tutorial, no dying climbers, no Chinese text, no third-party names or looks.

## Out of scope
- Zip lines, rope reuse across summits, night, weather beyond gusts, daily seeds, more than one room: after the slice.

## Build order
1. The starter app builds and runs on the emulator.
2. A rope by pinch-pull-release between two pegs in the air, sagging, with the meter. Fake hands string one in autoplay.
3. The party: six figures that walk a ledge, cross a rope, climb by slope, stop when stuck. First summit plays through.
4. Rope ends catching on the real room (wall planes and the kit's nearest-surface query), pegs elsewhere; camp and
   flag placed from what is found. Measure what the emulator's room gives; the headset comes at the owner's review.
5. The too-steep rule, taking a rope back, the second, harder flag.
6. Gusts, slips, rescue. Daylight and the result. Sound throughout. The themed panel.
