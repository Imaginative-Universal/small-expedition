# Loudness

Made by `bash tools/studio/audio.sh listen`. The files are the game's own code playing climbs by the test bot, made on the PC;
the volume is as in the game with both settings at full, so turn the PC up rather than expect a loud file. Nobody has listened to them yet.

| File | | Peak, dBFS | Average, LUFS |
|---|---|---|---|
| The very first: the six and the open hand, 19 s, then the mountain, and Ada holds up the rope | `hand.m4a` | -10.8 | -26.8 |
| First expedition, 90 s | `first.m4a` | -8.2 | -25.9 |
| Storm, 60 s | `storm.m4a` | -6.9 | -24.4 |
| Expedition 8: the storm stops, dawn comes down | `dawn.m4a` | -6.9 | -22.8 |
| What they do while they wait, one by one | `pastimes.m4a` | -16.0 | -30.2 |
| Free Climb: a mountain on which somebody else lives | `somebody.m4a` | -7.9 | -25.9 |
| The small stories of 2, 4, 6, 7 and 8, one moment after another | `stories.m4a` | -11.7 | -26.3 |
| The first minute from the start | `launch.m4a` | -9.0 | -25.6 |
| Expedition 8, whole | `expedition8.m4a` | -7.0 | -24.6 |
| Next: one mountain goes, the next comes | `change.m4a` | -10.6 | -25.9 |
| On the open palm, one by one | `palm.m4a` | -15.1 | -30.5 |
| Summit 1: the mitten | `summit1.m4a` | -9.0 | -24.8 |
| Summit 2: the cold campfire | `summit2.m4a` | -9.4 | -25.8 |
| Summit 3: the second mitten | `summit3.m4a` | -8.2 | -24.9 |
| Summit 4: the cut rope | `summit4.m4a` | -8.6 | -28.0 |
| Summit 5: the lantern | `summit5.m4a` | -9.2 | -25.2 |
| Summit 6: half a ski | `summit6.m4a` | -9.7 | -27.9 |
| Summit 7: the warm fire | `summit7.m4a` | -9.8 | -25.2 |
| Summit 8: seven for tea, all of them sing | `summit8.m4a` | -8.0 | -25.8 |

**What is masked.** Best moment of each call or word against what sounds at the same time, 200 Hz to 4 kHz, dB. Above 0 it is the louder one.

| File | | How many | Middle one | Weakest |
|---|---|---|---|---|
| launch | voices over the music | 23 | +5.7 | -14.5 at 44 s |
| launch | voices over the wind and the rest | 23 | +10.3 | -11.2 at 18 s |
| storm | calls for help over all else | 1 | +9.8 | +9.8 at 48 s |
| storm | voices over the music | 30 | +8.9 | -13.8 at 56 s |
| storm | voices over the wind and the rest | 30 | +4.5 | -24.0 at 56 s |
| trouble | calls for help over all else | 17 | +12.3 | +1.6 at 32 s |
| trouble | voices over the music | 68 | +5.2 | -16.6 at 62 s |
| trouble | voices over the wind and the rest | 68 | +0.6 | -20.3 at 55 s |
| expedition8 | voices over the music | 37 | +7.6 | -11.4 at 36 s |
| expedition8 | voices over the wind and the rest | 37 | +4.3 | -23.1 at 55 s |
| change | voices over the music | 5 | +9.7 | +1.9 at 13 s |
| change | voices over the wind and the rest | 5 | +9.3 | +3.5 at 13 s |

More than 6 dB from the middle of their group: flutter_2 -6.2, here +9.8, miffed +9.8. Peak and average of each sound half a metre away; the last column is its distance from the middle one of its group.

| Sound | Peak, dBFS | Average, dB | From its group |
|---|---|---|---|
| **The hand** | | -30.8 | |
| grab | -15.5 | -30.4 | +0.4 |
| grab 2 | -15.5 | -31.6 | -0.8 |
| grab 3 | -15.5 | -31.9 | -1.2 |
| dry | -18.4 | -32.4 | -1.6 |
| clink | -14.9 | -27.1 | +3.7 |
| clink 2 | -14.9 | -26.7 | +4.1 |
| clink 3 | -14.9 | -26.8 | +4.0 |
| knock | -16.1 | -33.0 | -2.2 |
| knock 2 | -16.1 | -33.6 | -2.8 |
| recoil | -16.1 | -28.0 | +2.8 |
| recoil 2 | -16.1 | -29.8 | +1.0 |
| takeback | -16.1 | -31.2 | -0.4 |
| **The climbers' feet and ropes** | | -36.1 | |
| creak | -18.4 | -33.4 | +2.7 |
| creak 2 | -18.4 | -33.9 | +2.2 |
| creak 3 | -18.4 | -34.4 | +1.7 |
| creak 4 | -18.4 | -33.7 | +2.4 |
| snap | -22.9 | -34.5 | +1.6 |
| snap 2 | -22.9 | -35.3 | +0.9 |
| snap 3 | -22.9 | -36.5 | -0.4 |
| snap 4 | -22.9 | -36.3 | -0.1 |
| step | -21.5 | -38.2 | -2.1 |
| step 2 | -21.5 | -39.7 | -3.6 |
| step 3 | -21.5 | -37.7 | -1.5 |
| step 4 | -21.5 | -38.0 | -1.9 |
| step 5 | -21.5 | -39.6 | -3.5 |
| step 6 | -21.5 | -38.3 | -2.2 |
| crunch | -20.9 | -36.1 | +0.0 |
| icestep | -24.4 | -38.4 | -2.3 |
| icestep 2 | -24.4 | -36.7 | -0.6 |
| icestep 3 | -24.4 | -39.1 | -3.0 |
| icestep 4 | -24.4 | -38.6 | -2.4 |
| **Bodies** | | -31.2 | |
| puff | -16.1 | -32.0 | -0.8 |
| pat | -16.1 | -30.4 | +0.8 |
| pat 2 | -16.1 | -29.0 | +2.2 |
| pat 3 | -16.1 | -31.2 | -0.0 |
| **On the hand** | | -34.0 | |
| oh | -20.9 | -32.3 | +1.6 |
| kiss | -19.8 | -34.0 | +0.0 |
| five | -17.6 | -34.6 | -0.6 |
| applause | -18.4 | -36.0 | -2.1 |
| dream | -22.9 | -32.0 | +1.9 |
| **A rope that is wrong** | | -31.5 | |
| groan | -14.3 | -30.1 | +1.3 |
| tick | -18.4 | -32.8 | -1.3 |
| tick 2 | -18.4 | -31.5 | -0.1 |
| **The haul** | | -33.0 | |
| ratchet | -15.5 | -31.7 | +1.3 |
| slipback | -16.8 | -34.3 | -1.3 |
| **Ice** | | -30.2 | |
| ice groan | -14.3 | -29.0 | +1.2 |
| ice crack | -12.8 | -31.2 | -1.0 |
| ice fall | -13.3 | -30.2 | +0.0 |
| **Flags and finds** | | -27.2 | |
| flutter | -16.8 | -32.3 | -5.0 |
| flutter 2 | -16.8 | -33.5 | -6.2 |
| flutter 3 | -16.8 | -32.2 | -5.0 |
| horn | -17.6 | -24.3 | +3.0 |
| found | -14.9 | -27.2 | +0.0 |
| **Trouble** | | -22.0 | |
| yelp | -14.3 | -20.3 | +1.7 |
| call | -14.3 | -22.0 | +0.0 |
| tumble | -10.8 | -27.6 | -5.6 |
| **Weather** | | -28.3 | |
| wind | -10.0 | -23.9 | +4.4 |
| gust | -11.1 | -27.5 | +0.8 |
| rush | -16.1 | -29.1 | -0.8 |
| bell | -13.8 | -29.0 | -0.8 |
| **The held rope** | | -30.9 | |
| strain | -14.9 | -28.4 | +2.5 |
| ease | -16.1 | -33.4 | -2.5 |
| **The open hand, first of all** | | -31.6 | |
| hither | -17.2 | -28.2 | +3.4 |
| skin | -16.8 | -29.0 | +2.6 |
| skin 2 | -16.8 | -28.8 | +2.8 |
| skin 3 | -16.8 | -29.1 | +2.5 |
| skin 4 | -16.8 | -29.0 | +2.6 |
| titter | -22.2 | -36.2 | -4.6 |
| breath | -19.8 | -32.3 | -0.7 |
| poles | -16.8 | -33.2 | -1.6 |
| canvas | -16.1 | -31.6 | +0.0 |
| here | -13.3 | -21.8 | +9.8 |
| **The small stories** | | -33.2 | |
| clatter | -17.6 | -36.2 | -2.9 |
| miffed | -16.8 | -23.4 | +9.8 |
| heave | -19.8 | -28.1 | +5.2 |
| scuff | -19.3 | -33.2 | +0.0 |
| chatter | -22.2 | -35.3 | -2.1 |
| stamp | -16.8 | -33.2 | +0.0 |
| phew | -20.4 | -33.6 | -0.3 |
| flit | -19.3 | -34.0 | -0.7 |
| slurp | -21.5 | -34.6 | -1.3 |
| giggle | -21.5 | -30.5 | +2.7 |
| gasp | -16.8 | -30.8 | +2.5 |
| **Somebody** | | -33.0 | |
| shy | -24.4 | -33.6 | -0.6 |
| shy waves | -23.6 | -32.4 | +0.6 |
| **Hob, far and near** | | -29.0 | |
| whistle | -24.4 | -31.5 | -2.5 |
| whistled | -21.9 | -26.5 | +2.5 |
| **From one mountain to the next** | | -27.8 | |
| sink | -13.8 | -26.0 | +1.8 |
| rise | -13.8 | -29.6 | -1.8 |
| **The card** | | -34.0 | |
| paper | -20.4 | -34.0 | +0.0 |
| **The end** | | -29.0 | |
| warm | -14.3 | -28.7 | +0.3 |
| gentle | -15.5 | -29.3 | -0.3 |
| **Pastimes** | | -35.6 | |
| plop | -19.8 | -35.6 | +0.0 |
| pour | -22.2 | -33.2 | +2.5 |
| snore | -20.9 | -35.6 | +0.0 |
| trip | -21.5 | -30.8 | +4.9 |
| slap | -18.9 | -37.9 | -2.3 |
| needles | -23.6 | -37.7 | -2.0 |
| clack | -18.9 | -37.4 | -1.7 |
| **Air (always there)** | | -36.6 | |
| bed | -21.9 | -37.7 | -1.0 |
| ridge | -22.9 | -35.6 | +1.0 |
| **Moving loops, at full speed** | | -28.0 | |
| payout | -14.9 | -29.2 | -1.2 |
| zipline | -14.9 | -26.8 | +1.2 |
| **Voices: hello** | | -26.2 | |
| hello ada | -16.8 | -23.9 | +2.4 |
| hello ada 2 | -16.8 | -23.9 | +2.4 |
| hello bram | -16.8 | -26.5 | -0.3 |
| hello bram 2 | -16.8 | -26.6 | -0.4 |
| hello cora | -16.8 | -27.5 | -1.2 |
| hello cora 2 | -16.8 | -27.5 | -1.2 |
| hello dot | -16.8 | -25.8 | +0.4 |
| hello dot 2 | -16.8 | -26.4 | -0.2 |
| hello evan | -16.8 | -26.2 | +0.0 |
| hello evan 2 | -16.8 | -25.7 | +0.5 |
| hello fitz | -16.8 | -25.3 | +1.0 |
| hello fitz 2 | -16.8 | -25.2 | +1.0 |
| hello hob | -16.8 | -27.3 | -1.0 |
| **Voices: worry** | | -25.3 | |
| worry ada | -16.8 | -25.1 | +0.1 |
| worry bram | -16.8 | -25.5 | -0.2 |
| worry cora | -16.8 | -25.3 | +0.0 |
| worry dot | -16.8 | -25.8 | -0.6 |
| worry evan | -16.8 | -24.2 | +1.0 |
| worry fitz | -16.8 | -23.5 | +1.7 |
| worry hob | -16.8 | -26.4 | -1.2 |
| **Voices: joy** | | -25.7 | |
| joy ada | -16.8 | -22.7 | +3.0 |
| joy ada 2 | -16.8 | -22.6 | +3.0 |
| joy bram | -16.8 | -25.7 | +0.0 |
| joy bram 2 | -16.8 | -25.9 | -0.2 |
| joy cora | -16.8 | -25.3 | +0.4 |
| joy cora 2 | -16.8 | -25.6 | +0.0 |
| joy dot | -16.8 | -24.7 | +1.0 |
| joy dot 2 | -16.8 | -25.0 | +0.7 |
| joy evan | -16.8 | -26.9 | -1.3 |
| joy evan 2 | -16.8 | -26.5 | -0.8 |
| joy fitz | -16.8 | -26.7 | -1.0 |
| joy fitz 2 | -16.8 | -26.7 | -1.1 |
| joy hob | -16.8 | -26.6 | -1.0 |
| **Voices: whoop** | | -22.0 | |
| whoop ada | -14.3 | -21.4 | +0.6 |
| whoop bram | -14.3 | -23.3 | -1.3 |
| whoop cora | -14.3 | -23.8 | -1.9 |
| whoop dot | -14.3 | -21.0 | +1.0 |
| whoop evan | -14.3 | -21.9 | +0.1 |
| whoop fitz | -14.3 | -22.9 | -0.9 |
| whoop hob | -14.3 | -22.0 | +0.0 |
| **Voices: thanks** | | -25.3 | |
| thanks ada | -16.5 | -24.8 | +0.5 |
| thanks bram | -16.5 | -25.3 | +0.0 |
| thanks cora | -16.5 | -25.6 | -0.3 |
| thanks dot | -16.5 | -25.1 | +0.2 |
| thanks evan | -16.5 | -26.3 | -1.0 |
| thanks fitz | -16.5 | -24.5 | +0.8 |
| thanks hob | -16.5 | -26.4 | -1.0 |
