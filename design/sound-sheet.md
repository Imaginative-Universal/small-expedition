# Sound sheet: Small Expedition

The palette: a small wooden and brass world, close to the ear. Soft attacks, little above 4 kHz, nothing that needs a bass
speaker (the headset gives little below 180 Hz). Every sound is made in Kotlin, at the first launch; no audio files. The slice's sounds
("sounds good", owner) stay as they were unless the table says otherwise.

**Level** is the volume at half a metre; everything placed also falls with distance (half at the far flag), pans as the head
turns, and never sits in one ear only. **Varies**: how the same sound is kept from repeating. Pitch stray is on every one-shot.

## Sounds

| Sound | Trigger | Place | Level | Varies |
|---|---|---|---|---|
| bed | always | everywhere | 0.16 | lower toward dusk |
| ridge | wind by height: the highest climber, 0 at camp to full 0.55 m up; more under a storm sky | everywhere | 0.12 | level and pitch rise with height; gives way to a gust |
| **rush** | a gust is certain (`Run.gustIn`), a second before anything moves; at GustWarn if nothing said so | the gust's side | 0.26 | |
| wind, gust | GustWarn, GustBlow | the gust's side, as the player faces | 0.45, 0.40 | live level, pitch, side |
| **strain** | a hand holds a rope in the blow: it groans about once a second | the rope's middle | 0.30 | strength of the wind |
| **ease** | the gust ends and a rope was held: it lets go, settles, hangs still; whoever is on it says thanks | the rope's middle | 0.26 | |
| payout | a rope being pulled; the haul's rope while it moves | rope end, haul handle | 0.30 | speed, length |
| grab, dry, knock, clink, recoil, takeback | Grabbed, DryClick, Tied, Recoiled, TakenBack | the hand | 0.20-0.30 | target, tie |
| creak | rope goes taut; gust on a rope; **load: ropes with climbers on them** | the rope's middle | 0.20 | more climbers: lower, louder, sooner (3 s down to 1 s) |
| groan | TooSteep | the rope | 0.32 | |
| snap, step | SteppedOn; walking on rock or rope | the climber | 0.12-0.14 | climber, rock or rope |
| **crunch**, **icestep** | coming onto a snow, ice ledge and walking about there | the climber | 0.15, 0.10 | climber |
| **puff** | a flier nobody caught vanishes into the snow | where they vanish | 0.26 | |
| flutter, horn | FlagShown, FlagPlanted | the flag | 0.24 | the horn call is now D-G: the theme's own first step |
| **zipline** | whoever rides a rope down; the nearest one is heard | the rider, live | 0.30 | speed and nearness: it rises, passes the face, falls |
| **ice groan / crack / fall** | Ice 0; 1, twice; 2: it groans; a crack; two cracks, higher; gone. Four steps, told apart with the eyes shut | the ledge | 0.32 / 0.38 / 0.36 | |
| **ratchet**, **slipback** | Hauled up, Hauled down | the pulley | 0.28, 0.24 | ratchet climbs in pitch with the basket |
| **pat** | SteppedOnPalm; SteppedOffPalm higher and softer; Caught | the palm | 0.26 | climber; on the carved hand a wooden step under it |
| creak, knock | the carved hand sets out, arrives | the hand | 0.18, 0.16 | lower than a rope's |
| **tick** | a wasted rope: two soft wooden notes, the second higher | the rope's middle | 0.20 | three to say it, then none until four fifths of its time are gone: from there to the end, faster and faster |
| **found** | Found | the find | 0.30 | |
| bell | DuskWarn; far off now and then | the flag; far | 0.34, 0.05 | the far one is tuned to the music (G) |
| tumble, yelp, call | Fell, Slipped, hanging on a rope | the climber | 0.48, 0.32, 0.32 | one shape for all, by pitch: the player must know a cry for help at once. Tumble 0.48: it is low and short |
| warm, gentle | Done with the music turned off (else the band plays its fanfare), Done at dusk | everywhere | 0.32, 0.28 | |
| **whistle** | Hob, far off, about every 40 s: the theme's first three notes, never the fourth | toward the summit's find | 0.04 in the first expedition, up to 0.12 in the eighth | nearer with each |
| **sink**, **rise** | one mountain goes, the next comes | everywhere | 0.34 | after a Restart the rise is cut short |
| **paper** | the result card, 5.6 s after the last flag or at a pinch | everywhere | 0.16 | |

### Hob is found (expedition 8)

He has whistled D, G, B since the first morning, never the fourth note. When the player's rope reaches his ledge he jumps up (`Cast.hailT`, second 0) and calls, **hail**:
the same three notes with all the voice he has, 1.1 s, from his place. It is the first time anybody hears him speak. Nobody talks into it, steps and ropes are half as loud, the music
goes down to 45% and the wind to half, but the storm goes on; only a call for help is heard besides. From 1.2 s on the six answer, 0.11 s apart: Ada, Dot, Cora, Bram, Fitz, Evan. If nobody
reaches him he calls again every 4.8 s, softer. When the first climber reaches him (after about 2 s) all stands still:
no wind, no storm, no horn, no cheer. While the others come up (4 s at most) he whistles the three notes close by, about every 2 s. When they are with him
(`HobFound`; the seconds count from here) he breaks off as he looks up (0.55 s). The music box says them again,
and at 1.75 s, as he is held, it finds the fourth, A. At 1.85 s he speaks for the first time, a mumble. At 2.4 s he flies into the basket, a bell, and
Ada and Dot are glad. At 3 s the storm comes back, softer: from then on the zither and the waltz play over its pulse.

**He is hauled up.** With each notch of the basket Dot counts (**count**, one syllable), up the scale G A B D E G; at every other notch Bram, Cora or Fitz pulls (**heave**);
past 0.7 of the way Ada, leaning over the edge, says hello to him.

### The player's open hand: the first quarter of a minute
What is heard first of all. A hand comes near: **hither**, Dot, Cora and Fitz across each other, "over here!", and Bram a little later, every 9 s at most. The
hand under them: six **skin** landings 0.05 s apart, each at the frame in which the boots come down (0.34 s and on), the light ones higher; a low, short thud that gives, without
wood and without ring; the rolled tent among them, soft. Then a cheer from Dot, a hello from Fitz. Carried: Dot and Cora **giggle**, Fitz and Evan **titter**, Ada
is glad, Bram is not, one small voice every 5 s. Too fast: "oh!", a squeal from Dot, and when it is over, laughter. The hand keeps still over its place: six
breaths drawn in (**breath**, 0.5 s), not a word, and the music stands back to a third with them; moved on, the air goes out again. Set down: six
light pushes off the skin, six steps, the tent's flop, two pegs, the **poles** into one another and a knock, the **canvas** is taut, the music is back, and all cheer.
`production/listen/hand.m4a`.

### The rope's end is held up
Expedition 1, 2.5 s after the mountain stands, elsewhere after 7 s of nothing: Ada on Bram's shoulders. The moment the end is up (`Cast.offers`) she calls, **here**: two short
notes and a long one that goes higher than anybody has spoken so far, the loudest voice of the first minute; the band goes down to a third for 1.3 s, no pastime and
no worry beside it, and Bram does not groan. Not taken: again after 8 s, 11, 14. Taken: never.

### The six at the folded tent

The first voices of the game (audio/Tentside.kt, the moments of figure/Crew.kt). Cora, Dot and Ada greet. Bram strains, up it goes and Dot whoops,
it flops, Evan laughs; every second try has no voices, only the flop, and later a greeting from another one. Taken: a click, Dot whoops, Evan worries, Cora is
glad; carried on, one small voice every 5 s. Put down: a flop, two pegs, the poles, the cloth, a cheer from each, small steps into the tent.

### On the open palm

Tiny and near (audio/Palmside.kt; what they do there is figure/Aloft.kt and Notice.kt). One at a time, 2 s apart, none twice in a row, none while the wind
blows, somebody hangs or a scene's bars play. Only the clap is always heard: the player has done it.

| Sound | When | Level |
|---|---|---|
| pat | the first foot on the skin, very soft; the hop onto the hand; then the others, and one word | 0.26 |
| **oh** | the hand is too fast or too steep: three of them, once | 0.15 |
| **kiss** | Dot's, 0.85 s into it, as it leaves | 0.17 |
| **applause** | Dot stands on her hands: five pairs of mittens | 0.20 |
| snore, **dream** | they doze: Bram snores, the next time Cora hums in her sleep, every 5 s in turn | 0.09, 0.12 |
| **five** | a mitten on the player's fingertip; whoever it was is glad | 0.22 |
| hello | a long look is answered | 0.14 |

### The small stories of 2, 4, 6, 7 and 8 (`Taleside.kt`, moments in `Tale`)

Each moment once, when it is seen, from whoever does it; nothing while somebody hangs, all stands still or the last bars sound. **2** Dot at the edge:
glad; Bram pushes (**heave**), Evan's heels slide (**scuff**), he is afraid at the brink, round the pole his teeth **chatter**; down there, joy. **4** the
wind takes the cap (**flit**), it is caught (a pat, a thank-you); a gust: who holds on for two strains (**heave**), and she who flies like a flag whoops, once the fright is over. **6** the boot (**stamp**), what the ear on the ice hears (its groan, small and
high), up in alarm; the ledge gone: one "oh" for all, one **phew** for all. **7** Fitz, waving, goes over the lantern: a
**clatter** that takes its time to lie still, flat into the snow, and then his "oh" (**miffed**), to the lantern; the bandage; three hops between the two; in the
basket a sip of tea (**slurp**), and one more far up; lifted out at the top he is glad.
**8** the basket goes down under Hob: his whoop.

**Bram has to sneeze** (6, figure/Sneeze.kt). "Ah" at 0.05 s, a higher one at 0.45, and at 0.88 the big one that goes up and up (**ahh**), while the music sinks to 40%. At 1.45 the mitten:
a muffled **nose**, and then nothing: the music is at 6% and nobody else speaks until 2.25, when six let their breath go (**relief**). At 3.0 Evan's, very small (**tschi**).

Any mountain: two mittens over a rim (a pat); two with one map (one frets, one sits down). Free Climb: the cap in the air (flit, a pat for each
catch; no thanks for a stolen one), "oh" for the leap in vain, a **giggle** of two, joy when it is back; the tower: Bram heaves, Dot whoops from the top, a
flop, a giggle. **Somebody** (**shy**, **shy waves**): one note when seen; B and G when it waves, every 20 s at most. Not in the log's words, not in any text.
**The mountain comes** (`Tentside.kt`): put down, they cheer and wait; after 1.6 s Evan's teeth; then one **gasp** of six voices as they leap, small steps
into the tent, and the rumble swells up under it. Where they do not wait they go in at 1.55 s as before, without a gasp. Cheers not yet given are dropped for the gasp.

**The wait** (`Tentside.waits`): from the tent's landing snow swells behind it as it is seen to (`view/Swell.kt`): **drift**, a loop whose level and pitch rise
over some 5 s and breathe with it, 1.9 s a breath. Is the mountain not there after 1.2 s, the music stands back and a small bell goes up the chord that wants to
go home, D E F# A C, a step every quarter of a breath (**bud**), then to and fro on A and C, twice a breath, for as long as it takes. The rise ends both, and its
wooden notes are the G they waited for.

### What must not tire

Counted over a whole game, all eight, by `tools/studio/audio.sh game`. **Takes**: what is heard more than 25 times in 12 minutes has two to eight
(`Again`, `OFTEN` in `Folk.kt`): every layer struck a little differently, always one of the third heard longest ago; for a voice another turn of the tune.
**A crowd** (`Director.emit`): three voices at once and no fourth, unless it must be (a summit's cheer, Hob); while four things sound (the wheel, the rope off the coil and the wind count), no step, clip or
creak is added. Steps come in strolls of about seven with a pause; the first onto a rope clips in aloud, those behind at 0.6 and not all of them. A flag with
a find beside it has no horn: the find is heard, and the horn a moment later, when all are up. **Edge** (`Person.edge`): above 1.9 kHz the small voices are softened, Dot's to 0.43, Cora's to 0.71.
Measured by `tools/studio/audio.sh ear` (below).
**Rest** (`Sound.rest`): what asks to be noticed (every word of every voice, horn, oh, stamp, phew, teeth, cap) is not heard again for 20 s, over the
change of mountains too. Exempt: calls for help, warnings (wind, ice, a rope that ticks), what the player's hand does, a flag's cloth, the summit, its scene, Hob.
A flag has two cheerers, who were not heard lately; only a summit has all of them.

### From one mountain to the next

`Sounds.sink()` when the old one begins to go: a whoosh of snow, and the theme ends. `Sounds.whirl(dt)` in every frame: snow wind that turns about
the place, until the next climb begins. That begins with the rise: a rumble, a thud for each shoulder and the summit, a wooden note
for each ledge. The theme starts when the mountain stands (2.6 s), not before.

### While they wait

Seven pastimes have a tiny sound, from where that climber stands. It comes at the moment it is seen to happen.

| Sound | What is seen | Level |
|---|---|---|
| plop | the snowball lands behind whoever ducked | 0.17 |
| pour | tea into a tin cup, the drops ring higher as it fills | 0.13 |
| snore | one, and the breath let go; it stops if they are called away | 0.15 |
| trip | Ada out of the tent over the guy rope: it twangs, "oh!", flat in the snow | 0.14 |
| slap | the pancake back in the pan | 0.19 |
| needles | knitting | 0.11 |
| clack | the balanced ski falls off the nose | 0.19 |

Never two within 4 s. None while somebody hangs, a rope ticks, wind blows, a hint shows where to pull, the player pulls, or the
summit is won, nor for 1.5 s after. They are the first to be dropped when SoundPool is full.

## The seven voices

No words, no language. Each has a pitch, a mouth and a habit, and five things to say, each made for that climber.

| Who | Voice | Habit |
|---|---|---|
| Ada | clear, middle | short, ends upward |
| Bram | low, round | one long vowel |
| Cora | bright | skips, two notes |
| Dot | smallest | chatters, three or four quick notes |
| Evan | breathy, wavers | hesitates, then says it |
| Fitz | showy | yodels: jumps of a fourth and more |
| Hob | lowest, mouth half shut | mumbles downward, embarrassed |

**hello** (Waved; first time on the palm; Hob when he joins) · **worry** (TooSteep, GustWarn, Ice, the lantern leaves them, the palm shakes) ·
**joy** (FlagPlanted, Done: all, one after another, Hob late) · **whoop** (Zipped: it travels with them, and drops in pitch
as they pass) · **thanks** (Rescued, Caught, stepping off the palm; Hob when the basket is
up; everyone as they step onto the hand at the end of the way home, where Hob is glad instead). Never two worries within 6 s; nobody says the same word twice within 20 s.

## Mix

First to last: a cry for help, the weather's warning, the hand's own sounds, the climbers, feet and creaks, music, air.

| While | Music goes to |
|---|---|
| gust warning / blow | 0.75 / 0.40 |
| somebody hangs on a rope | 0.55 |
| a wasted rope ticks | 0.60 |
| a cry (Slipped, a call for help) | the wind and the gust to 0.5 for 0.45 s |
| horn, find | 0.45 for 1.5 s |
| dusk bell | 0.30 for 3 s |
| fanfare, a summit's own bars, dawn, gentle | the theme is silent, then starts again from its first bar |

Down in 0.15 s, back in about 1 s. Ridge wind falls to 0.3 in a gust. Twelve sounds at once at most (SoundPool): feet and
creaks are dropped first, loops never. The music has its own output and takes none of the twelve. Menu, or away from the app:
everything stands still, waiting sounds wait too, and all of it goes on from the same place.

**Settings:** `Mix.sound` and `Mix.music`, 0..1 each, at any moment. `Sounds.sample(music)` plays one short sound at the new
volume, also under the menu: a clink, or two bars of the theme.

## Music

One theme, the slice's title waltz grown to 32 bars (A A' B A'), G major, 3/4, 0.42 s a beat, 40 s a pass. It is played live
from its notes by a small band on one clock, so layers cannot drift and there is no loop point to click. The parts change
over three passes (one full, one resting, one with only the end), so nothing repeats exactly for two minutes.

The light decides between climbing, night and storm, and a stretch can change it (expedition 8).

| Where | Who plays | Loudness against the title (-29 LUFS, the slice's tune) |
|---|---|---|
| title | music box has the tune, plucked waltz, a little harmonium: the slice's own sound | 0 dB |
| camp | zither alone, the tune an octave down | -4 dB |
| climbing | first climber on the mountain: the plucked waltz joins; third: harmonium swells; fifth: music box answers | -4 up to -2 dB |
| night | high glass notes and one held reed, far apart; the zither almost gone | -8 dB |
| storm | a pulse, a bare fifth, splinters of the tune; with Hob found the zither and waltz come back over the pulse | -7 dB, -4 with Hob |
| way home | the title's tune again, zither, waltz and harmonium under it, Hob's answer | -2 dB |
| summit | from bar 1: everything, and the horn has the tune. After one pass it settles to zither and harmonium | +1.5 dB |
| summits 4 and 6 | nobody, after their own bars: the mountain's air is left | silent |
| summit 8 | everything, and all seven sing the tune for one pass; Hob comes in at the fifth bar, a little late | the loudest |
| dusk result | zither alone, softly | -8 dB |

### Recordings

At the title, while they climb and after a summit's own bars, recorded music plays in the live band's place (`audio/Record.kt`; made with
Gemini Lyria from `design/music-prompts.md`). The band keeps each summit's own bars, Hob's four notes, the storm after Hob is found, the song
of the seven and the dawn. If a recording cannot be played, the band plays there as in the table above.

| Where | Recording | Loudness at its full gain |
|---|---|---|
| title and the wait for the mountain | way-home | -26 LUFS |
| camp and climbing, expeditions 1 to 8 | climb-day | -25; 0.7 of it at the camp, all of it with six on the mountain |
| camp and climbing in Free Climb by day | alps, himalaya, climb-day in turn, one a mountain, until each range has its own | the same |
| night | night | -27 |
| storm, until Hob is found | storm | -28 |
| after a summit's own bars, and the way home | way-home | -26, played at 0.9; summits 4 and 6 stay silent |

- **Loudness.** In build 36 they were 5 to 8 dB lower, and on the headset (December 25) they were hardly noticed: the wind and the voices are
  at about -27, and the setting for music starts at 4 of 5, another 2 dB down. Calls for help still stand 10 dB over everything else, at worst 4.6
  (`production/listen/loudness.md`).
- **Cross-fades.** One recording comes in while the last one goes, over 2.4 s, as loud together as each alone. The title's tune goes under the
  climb's recording in the same way. Only the moment when all stands still (Hob is heard in the storm) cuts the music off.
- **Rounds.** Each file goes round from a note to the same note of a later repeat. `tools/music/cut_loops.py` finds the place, cross-fades the join
  and prints how sudden it is beside the track's own notes. The night has no bars; its join is a fade of 2.4 s.
- The files are 44.1 kHz Ogg at -20 LUFS, 7 MB together, decoded 8 s ahead.

### The summit

All up: the horn call and the cheers. When the figures stand in their places, 1.35 s later, the scene's own bars begin (without a scene:
a fanfare of two bars),
made of the theme's first notes (D G B A) and laid on what is seen; then the theme, except on 4 and 6.

**Hob's four notes.** That first bar is what he whistles. At 0.3 s of every scene (5: 0.4), as the find goes up, the music box says as much of it
as they have found of him: always the same octave, the same time (0.28 s apart), the same loudness, and until then nobody else plays the music box.

| Summit | Ada's line | Of his tune | Its bars |
|---|---|---|---|
| 1 mitten | "We follow." | D G | the zither skips off, left open; 4.1 s |
| 2 cold campfire | "His campfire is cold." | D G and a wrong third, B flat | the third shivers between wrong and right, with whoever touched the ashes; at 2.5 s his mug is turned over: four notes fall, and nothing; 4.6 s |
| 3 second mitten | "Best hurry." | D G on the left; B late, on the right | one side for each mitten; they sway in turn as the two are shaken, and hurry off; 4.9 s |
| 4 cut rope | "Something has gone wrong." | D G B | the same once more, a note for each hand the rope goes through; no fourth; 5.0 s |
| 5 lantern | "He is out there in the dark." | D G B; the A is a horn, far out | glass climbs with the lantern; they listen; 4.7 s |
| 6 half a ski | "We did not say much." | D G B; the A late, an octave down | two chords, one note up as Ada lifts her head; 4.9 s |
| 7 warm fire | "He is close." | D G B A, the A only touched | harmonium glows, the kettle bubbles, it all looks up; 4.8 s |
| 8 Hob | "Seven for tea." | whole and held, with a bell, as he is hugged (`Piece.HOB`) | on the summit none of its own: the whole theme from bar 1, sung by all seven |
| Free Climb | | | the theme from bar 1; two or six voices with each of three hurrahs, Dot's with each toss |

The card comes 5.6 s after the last flag, on the last bars; they end under it and the theme follows. If a pinch calls it more than 3 s before they
end, they are cut short and the theme comes after 1.2 s. On 8 the song goes on. When the find lands on the photograph, 0.9 s after the photograph is there,
a stamp comes down (**seal**, `Sounds.stamped()`): rubber, paper, the table under it, and off again.

### Dawn on 8

The flag on the summit ends the storm: no horn call then, and the drone and the pulse die in a second or two, the ridge wind with
them. A breath, and bells come down with the light, one for each tenth of its way, over a harmonium that opens. They cheer
softly. When the light is at the camp (4.5 s, `DAWN` in `Pieces.kt`, the same as in `view/PeakView.kt`) the theme begins from bar 1.

## Kept, not made again

The finished sounds belong to the process: a Restart finds them ready. They are also kept as files in the app's cache, in a
folder named after `RECIPE`, a checksum of every sample, so a second launch only reads them; a test fails when a sound changes
and the number does not. The first launch makes the first minute's sounds first (air, the hand, the rope, steps, hello, flag, cheer).

## The music's buffer

A block is 11.6 ms of music. The worst seen on the emulator, on an overloaded PC, took 323 ms to make, so the music is made 464 ms
ahead. That would delay every duck by as much, so loudness is not in the buffer: it is set on
the track itself and is heard at once. Layers coming in, and the theme's restart, do come up to 0.46 s late.
What is known ahead (the bars of a summit, the theme after them, the theme at dawn) allows for it and is on time. Heard of it: the old
music goes on for half a second under the last flag's cheers, and the fanfare begins 0.5 s after the flag.

A track that fails (the headset slept, the sound went elsewhere) is closed and made again after 0.4 s, then 0.8 s and so on, and
the theme goes on. After eight failures in a row it stays quiet until the game has stood still once (`Reel.kt`).

Every half minute the log says `music: a block of ... at least N ms were left to play; N gaps so far`. Only the headset can show
the true N under hand tracking at full frame rate, whether the ducks are smooth, and how late a clink comes after the pinch.

## What an ear would complain about

Measured, not heard: `audio.sh ear`, the whole game by the bot, 582 s, before and after the mending of 24 December.

| | Before | After |
|---|---|---|
| steps a minute (the fullest minute) | 119 (216) | 65 (118) |
| all sounds a minute (the fullest) | 227 (373) | 166 (266) |
| the clip onto the rope (**snap**) a minute | 20 | 12 |
| the same recording again within 2 s | 1033 times | 145 times |
| more than five at once | 41.7 s, at most 10 | 32.6 s, at most 8 |
| 2 to 5 kHz over 3 s, the worst stretch | -31.8 dBFS | -34.6 dBFS |

Mended: a walk is heard and then a pause; a clip at most every 0.9 s; three voices and four things at once are enough (a cry for help always comes); Dot's voice is
softened above 1.9 kHz; a flag with a find has no horn. Left: the clink, 15% of what there is between 2 and 5 kHz, and the grab: "sounds good".

The owner has heard `hand` and `first` as they were before this: "sound good". They are the measure. The steps were thinned further at first (56) and given
back in part: in the climb of `first` 63 steps for 99, and 2.1 s without any sound for longer than 0.8 s, where it was 1.9.

**The wait for the mountain**: the six leap on the snow, three times as one, and listen (figure/Plays.kt, `Stamps`). Each landing is a low **crunch** with a small bell
under it, a step higher each time, and one bell answers while they listen; no teeth then. **Over the edge** (`Rim`): "oh", a **heave** at 0.62 s, two laugh at 1.7 s.

**Evan hugs the rock** (1, figure/Landfall.kt). A flop into the snow at 0.46 s, a long "mmm" (**hug**) at 0.62 while the others giggle, a small "oh" when he sees he is being watched, a step as he
jumps up, and at 2.80 a little tune, as if nothing had happened (**hums**).

**Shadow animals** (5, figure/Shadows.kt). Dot speaks for them. The hare hops twice (**hare**, 0.32 and 1.10 s). The wolf growls at 2.02 (**wolf**, Dot as deep as she can) and bites at 2.73 and
3.23 (**snap at**). Evan squeaks (**squeak**), the others gasp. Nobody else laughs or cheers until Dot does, at 3.6 s.

### "Hold out your open hand."

The six ask for it with their voices (**ask**, a rising question, one for each). In front of the tent they ask each time they hold out their mittens: Dot first, then two of them, then three.
On a mountain (`Pleading.kt`, figure/Plea.kt) one asks 0.45 s after it begins; the higher `Cue.strength`, the more of them, up to four, one after another. Below half strength they ask every 5.7 s,
above it every 3.8 s, and after five calls half as often. A rope that springs back gets "mm-mm" (**no**). Evan's boot scuffs in the air, and he does not like it. When a hand comes near three cheer,
at most once in 6 s. While somebody hangs on a rope or the wind blows, nobody asks.

### The hand of light (view/Guide.kt)

**light**: G and D, low and soft, when it appears. **lighter**: the B that was missing, when the climber of light first steps on its palm. Both are about as quiet as a footstep. Later rounds are silent,
and the same hand in the same place stays silent for 20 s. It is heard once shots/patches/guide-sound.patch is applied.

## The room: the scan and the rope across it

`the.sounds.across(dt, way, fresh)` once a frame, beside `title` or `climb`; `way` is a `Wayfare` (audio/Roomside.kt). When it is no longer called, everything in it falls silent.

| Seen | Field of `Wayfare` | Heard |
|---|---|---|
| contour lines run over the floor and furniture | `lines` 0..1 (how fast), `linesAt` | **contour**: a soft pencil on paper, louder and higher the faster they run |
| a flag goes up on a place | `places` (how many so far), `placeAt` | a knock, the cloth, a bell, two small cheers. The bells go up D G B D G B. Two flags in one frame sound 0.45 s apart |
| the scan is over | `looked` | the bells of all the places found, once more, quickly |
| the rope's end is carried | `ropeAt`, `ropeLong` (m) | the rope running out, louder the faster it goes |
| it draws tight | `tight` 0..1 | **hum**: from a G up to the D of the music |
| tied; or let go over nothing | `tied`; `ropeAt` null | a clink and a **twang**, two cheers; the rope springs back |
| the six slide over | `slides(who)`: where, null when not on it | a clip, a bell one step higher for each, a whoop or a cheer by turns, the wheel on the rope; a flop and a step where they land |

The bells never play A, the fourth note: that is Hob's to find.

## Limits

No clipping: the loudest mix stays under -3 dBFS. Music: no more than 40 notes at once, from memory (14 MB). Within a group of
sounds none is more than 6 dB from the middle one (`production/listen/loudness.md`).

| Command (no Gradle) | What it does |
|---|---|
| `bash tools/studio/audio.sh` | tests, measures and draws every sound and scene: `shots/audio/` |
| `bash tools/studio/audio.sh check` | the film's bot plays all eight expeditions; fails if an event was not heard, two pastimes came within 4 s, or a summit lacked its bars |
| `bash tools/studio/audio.sh listen` | `production/listen/`: seven files, one question each (README.md there), and the table of loudness |
| `bash tools/studio/audio.sh ear [run]` | the whole game by the bot, or an emulator run with its `mix:` lines: how often each sound comes, the same recording again within 2 s, more than five at once, what stands out of the music, long stretches between 2 and 5 kHz |
