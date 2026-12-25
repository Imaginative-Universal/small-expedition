# Small Expedition: the full game

Written 2026-12-24, after both slices were built and one was played on the headset. This brief extends
`design/game-brief.md`; where they differ, this one wins. Lines marked *(design)* are proposals the studio may change
if a test or a review shows a better way, with the reason logged. Everything else is fixed.

**Pitch:** Six thumb-sized mountaineers climb your real room on the ropes you string for them by hand, to find the
seventh, who went up ahead of them and did not come back.

**What it is for:** an entry in the PICO Space Program contest.
First build for the owner to play: Dec 25. Content complete: Jan 17. Freeze: Jan 24.

## What we know so far

| Finding | Where from | What it means here |
|---|---|---|
| Pulling a rope feels good, and the game was understood quickly | Owner, headset, 2 min 13 s, the other build | The core verb stays as it is |
| "Everything in the air", nothing on the real room | Owner, same session | **The first thing to fix.** See The mountain, below |
| Direct pinches were never seen: `HandPinch.isReady` did not become true | Same session's log | Read the pinch from thumb and forefinger tips; log what the hands report |
| Stuck at flag 2: one long rope spent the coil, no way on, no hint | Same session | No dead ends, ever: a test must prove it for every level |
| Sounds good, no stutter seen | Same session | Keep the synthesised sounds; a real frame-rate reading is still owed |
| Six at the summit are a 50-pixel cluster | Art director, emulator | Bring the payoff close, and give it room |
| The climbers are charming close up | Evidence 009/02 | Let the player get close to them often |
| 10 to 19 ms a frame inside the SDK's mesh upload, on the emulator | TD-011, TD-012 | Settle how moving things are drawn before adding more of them |

## The mountain: the biggest change

> Changed by the owner on 2026-12-24: a guided scan of the room comes first, and the climb goes from furniture to furniture.
> See `design/across-the-room.md`.

Stones hanging in the air are not a mountain. In the full game **the player puts the mountain somewhere real**, and it
grows from there.

1. **You place the camp.** At the start the tent sits folded in front of you. Pinch it, carry it to a table, shelf, bed
   or the foot of a wall, and let go. It snaps to the nearest real surface, unfolds, and the mountain rises out of that
   surface around it: rock, snow, ledges, small pines. Look and pinch does the same from a chair.
2. **It is made of terrain.** Modelled crags with cracks, overhangs, cornices and icicles, in one poster palette, so
   the way up can be read as a climb. Ledges are part of a rock face. Stones do not float.
3. **It joins what is there.** Where a wall, shelf or table top is known and in reach, rock and snow grow on it and it
   is a cheap place to tie. Wall planes are the one thing the headset finds reliably; build on those first.
4. **With no usable surface, it stands on a bank of cloud**, drawn on purpose, at a comfortable height. Same game.
5. **Size and reach:** a mountain about 0.9 m wide and 0.7 m high, within eye height -0.4 to +0.15 m and 0.4 to 1.2 m
   from the player. It can be picked up and set down again between expeditions, keeping its shape.

Finding real surfaces has never been seen working in a running build of this repo. Prove it on the emulator from more
than one standing place before anything is built on it (the other arm found the emulator bed's headboard usable).

## The eight expeditions

About 12 to 15 minutes in all. Each adds **one** idea, taught by doing, in its first 20 seconds, without text. Each ends
with the party planting a flag and one thing found. *(design: order, names and details)*

| # | Name | The new idea | What the player's hands or eyes do | Time |
|---|---|---|---|---|
| 1 | **First Rope** | Droop: a long rope is too steep, so use a stepping stone | Place the camp; pinch, pull, release | 90 s |
| 2 | **The Long Way Down** | A rope that runs downhill is a zip line; they whoop past your face | String high to low; catch the last one, who is too scared to stop | 75 s |
| 3 | **A Helping Hand** | **Your open palm is a ledge.** They walk out onto your hand and you carry them over | Hold out a flat hand; move it slowly; let them step off | 90 s |
| 4 | **The Windy Ridge** | Gusts: hold a rope steady, pluck back whoever slips | Pinch and hold; pinch and lift | 100 s |
| 5 | **The Night Climb** | They only walk where there is light, and **the lantern follows your eyes** | Look to light the way while the hands string ropes in the dark | 100 s |
| 6 | **The Icefall** | Ice ledges crack after a while; the coil is short, so take ropes back and use them again behind the party | String, take back, string: keep ahead of the ice | 100 s |
| 7 | **The Heavy Load** | Haul the stove and the injured up in a basket, hand over hand | Pull a rope down through a pulley, one hand then the other; let go and it slips back | 90 s |
| 8 | **The Seventh Climber** | Everything, in a storm: find Hob, and bring all seven home | All of it. Then one long zip line down to the tent, and seven climbers on your palm | 150 s |

Then **Free Climb**: endless seeded mountains that mix the ideas, harder each time, with a best height kept. Expeditions 3 and 5 carry the two newest things: the hand they walk on, and the lantern
that follows your eyes. Every expedition can also be started from the journal.

**Everything works by hand, and everything works by gaze and pinch alone.** For the palm: look at a place and pinch,
and a carved wooden hand from the camp stands in. For the lantern without eye tracking: it follows the head. For
hauling: pinch and drag, in strokes.

## Story

Told by what is found and how they act. No narrator. After each summit one line in Ada's diary, twelve words at most,
plain and concrete ("Found Hob's mitten on the ridge. Still warm. We go on."). Hob is the seventh: grey parka, too
confident, left before dawn. The party finds the mitten, a cold campfire, a rope cut in a hurry, a lantern still lit.
In the eighth expedition he is on a ledge with a broken ski, embarrassed. Nobody dies. No extended metaphor.

## The climbers

The six keep their names, colours and habits (`rope-and-party.md`, rule 16). They grow from there:

- They notice the player: look up at a near hand, wave, hold their hats when you lean in and breathe on them (nearness,
  not the microphone). Each reacts differently to standing on your palm.
- They notice each other: help a slower one over a rim, argue at a junction, share the lantern.
- Better figures: modelled, still simple, readable at 3 cm; mittens, scarves that move, faces that change (blink, worry,
  joy). Moved by code or a few short clips, whichever the frame budget allows; many skinned figures are unproven on
  this headset, so test seven before choosing.

## Look and sound

- **A 1930s alpine poster as a diorama** stays the direction. An art bible first, short and with pictures: palette, rock
  and snow shapes, the light of each expedition (dawn, noon, dusk, night, storm), type, the paper of the panels.
- Solid, alpha-blended colour only; glow draws nothing over a lit room. Night must not depend on darkening the real room
  (seen only on the emulator): the mountain carries its own night.
- **Music:** one theme that grows with the party and thins out in the storm. Local generation only.
- **Sound:** every action, plus the mountain itself: wind by height, creaking rope by load, small voices with no words.
- Icon, title, journal, result card, settings (sound, music, left or right hand), Restart and Quit, all in the poster
  theme. English only.

## Rules the game must keep

- **No dead ends.** A solver plays every level from every state the bots can reach, and finds a way or the game offers
  one within 10 seconds.
- **Nobody waits:** no stretch over 10 s with nothing for the hands to do.
- **First striking thing within 30 s, first summit within 90 s**, from launch, on a first play.
- Nobody dies. Restart is instant. Leaving the app pauses it.
- Raised arms are alright (owner, 2026-12-24; before: hands below shoulder height). Targets 8 cm or more, a rope end shifts to the best spot within 10 cm.
- 72 frames a second on the headset is the floor. The emulator cannot show it, so budget and measure the work instead.
- Public SDK APIs only; every one shown by a use in code or a build. No new permission without asking.

## Out of scope

Multiplayer, controllers beyond what the kit gives, spoken voices, languages other than English, anchors that survive
a restart of the app, purchased assets, and anything that costs money.

## Done means

1. All eight expeditions and Free Climb play from start to end by fake hands, and again by fake gaze and pinch only.
2. Bots of three skills (careful, average, clumsy) have played every level on at least 200 made-up rooms: no dead end,
   no crash; careful wins nearly always; clumsy still finishes the first three.
3. Twenty Restarts leave memory where it was; leaving and returning resumes in a pause.
4. Fresh reviewers, shown only captures and this brief, score each expedition 4 of 5 or better for clarity, look and
   charm, and can say what the player is doing from the pictures alone.
5. `production/owner-session.md` holds a ten-minute headset script: what to play, what to look at, what to answer.
6. Everything still unproven on the headset is listed by name.
