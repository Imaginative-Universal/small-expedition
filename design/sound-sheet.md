# Sound sheet: Small Expedition

The palette: a small wooden and brass world, close to the ear. Soft attacks, little above 4 kHz, nothing that needs a bass
speaker (the headset gives little below 180 Hz). Every sound is made in Kotlin at launch; no audio files. The slice's sounds
("sounds good", owner) stay as they were unless the table says otherwise.

**Level** is the volume at half a metre; everything placed also falls with distance (half at the far flag), pans as the head
turns, and never sits in one ear only. **Varies**: how the same sound is kept from repeating. Pitch stray is on every one-shot.

## Sounds

| Sound | Trigger | Place | Level | Varies |
|---|---|---|---|---|
| bed | always | everywhere | 0.16 | lower toward dusk |
| ridge | wind by height: the highest climber, 0 at camp to full 0.55 m up; more under a storm sky | everywhere | 0.12 | level and pitch rise with height; gives way to a gust |
| wind, gust | GustWarn, GustBlow | the gust's side, as the player faces | 0.45, 0.40 | live level, pitch, side |
| payout | a rope being pulled; the haul's rope while it moves | rope end, haul handle | 0.30 | speed, length |
| grab, dry, knock, clink, recoil, takeback | Grabbed, DryClick, Tied, Recoiled, TakenBack | the hand | 0.20-0.30 | target, tie |
| creak | rope goes taut; gust on a rope; **load: ropes with climbers on them** | the rope's middle | 0.20 | more climbers: lower, louder, sooner (3 s down to 1 s) |
| groan | TooSteep | the rope | 0.32 | |
| snap, step | SteppedOn; walking on rock or rope | the climber | 0.12-0.14 | climber, rock or rope |
| **crunch**, **icestep** | walking on a snow, ice ledge | the climber | 0.15, 0.10 | climber |
| **puff** | a flier lands in snow | the climber | 0.26 | |
| flutter, horn | FlagShown, FlagPlanted | the flag | 0.24 | the horn call is now D-G: the theme's own first step |
| **zipline** | whoever rides a rope down; the nearest one is heard | the rider, live | 0.30 | speed and nearness: it rises, passes the face, falls |
| **ice groan / crack / fall** | Ice 0, 1, 2 | the ledge | 0.32 / 0.34 / 0.36 | |
| **ratchet**, **slipback** | Hauled up, Hauled down | the pulley | 0.28, 0.24 | ratchet climbs in pitch with the basket |
| **pat** | SteppedOnPalm; SteppedOffPalm higher and softer; Caught | the palm | 0.26 | climber |
| **tick** | a wasted rope: two soft wooden notes, the second higher | the rope's middle | 0.20 | every 1.3 s, down to 0.55 s as its time runs out |
| **found** | Found | the find | 0.30 | |
| bell | DuskWarn; far off now and then | the flag; far | 0.34, 0.05 | the far one is tuned to the music (G) |
| tumble, yelp, call | Fell, Slipped, hanging on a rope | the climber | 0.32-0.34 | one shape for all, by pitch: the player must know a cry for help at once |
| warm, gentle | Done, Done at dusk | everywhere | 0.32, 0.28 | |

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

**hello** (Waved; first time on the palm; Hob when he joins) · **worry** (TooSteep, GustWarn, Ice, the lantern leaves them) ·
**joy** (FlagPlanted, Done: all, one after another, Hob late) · **whoop** (Zipped: it travels with them, and drops in pitch
as they pass) · **thanks** (Rescued, Caught, stepping off the palm). Never two worries within 1.5 s.

## Mix

First to last: a cry for help, the weather's warning, the hand's own sounds, the climbers, feet and creaks, music, air.

| While | Music goes to |
|---|---|
| gust warning / blow | 0.75 / 0.40 |
| somebody hangs on a rope | 0.55 |
| a wasted rope ticks | 0.60 |
| horn, find | 0.45 for 1.5 s |
| dusk bell | 0.30 for 3 s |
| warm, gentle | silent, then starts again from its first bar |

Down in 0.15 s, back in about 1 s. Ridge wind falls to 0.3 in a gust. Twelve sounds at once at most (SoundPool): feet and
creaks are dropped first, loops never. The music has its own output and takes none of the twelve. Menu, or away from the app:
everything stops, and the music goes on from the same note.

**Settings:** `Mix.sound` and `Mix.music`, 0..1 each, at any moment.

## Music

One theme, the slice's title waltz grown to 32 bars (A A' B A'), G major, 3/4, 0.42 s a beat, 40 s a pass. It is played live
from its notes by a small band on one clock, so layers cannot drift and there is no loop point to click. The parts change
over three passes (one full, one resting, one with only the end), so nothing repeats exactly for two minutes.

| Where | Who plays | Loudness against the title (-29 LUFS, the slice's tune) |
|---|---|---|
| title | music box has the tune, plucked waltz, a little harmonium: the slice's own sound | 0 dB |
| camp | zither alone, the tune an octave down | -4 dB |
| climbing | first climber on the mountain: the plucked waltz joins; third: harmonium swells; fifth: music box answers | -4 up to -2 dB |
| night | high glass notes and one held reed, far apart; the zither almost gone | -8 dB |
| storm | a pulse, a bare fifth, splinters of the tune; with Hob found the zither and waltz come back over the pulse | -7 dB, -4 with Hob |
| summit | from bar 1: everything, and the horn has the tune. After one pass it settles to zither and harmonium | +1.5 dB |
| dusk result | zither alone, softly | -8 dB |

## Limits

Making it all: under 1.5 s on the PC, on a worker. Music: no more than 40 notes at once, from memory (14 MB). No clipping: the loudest mix stays under -3 dBFS.

Measured and drawn by `bash tools/studio/audio.sh` (about two minutes, no Gradle): `shots/audio/`.
