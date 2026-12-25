# Loudness

Made by `bash tools/studio/audio.sh listen`. In these files a test bot plays the game on the PC. The volume is the same as in the game with
both settings at full, so turn up the PC if a file is quiet. The owner has listened to earlier versions of `hand` and `first` (December 24): "sound good".

| What it is, and the question | File | Peak, dBFS | Average, LUFS |
|---|---|---|---|
| The start of the game: the six climbers, your open hand, the wait for the mountain, and Ada holding up the rope. *Do you want to keep playing?* | `hand.m4a` | -13.5 | -27.2 |
| The title and the whole first expedition, up to the summit and a little after. *Does it still sound as good as the first time?* | `first.m4a` | -10.2 | -26.2 |
| The short tune you hear as each of the eight finds is held up, one after another. *At which find do you know whose tune it is?* | `finds.m4a` | -15.4 | -28.6 |
| Expedition 2, up to the summit. *Which sound would you turn down first?* | `climb.m4a` | -7.8 | -24.6 |
| Expedition 4 in the wind. A climber hangs from a rope and calls. *With your eyes closed, can you tell when they need you, and from which side?* | `help.m4a` | -7.7 | -23.2 |
| One minute of expedition 8, the storm. Hob is found. *Does finding Hob feel like the big moment?* | `storm.m4a` | -7.9 | -24.6 |
| The last summit and the song after it. *Would you stay until the song is over?* | `summit8.m4a` | -10.3 | -26.0 |

**What can be drowned out.** The clearest moment of each call or word, compared with everything else playing then (200 Hz to 4 kHz, dB). Above 0, the call or word is louder.

| File | Compared | Count | Median | Weakest |
|---|---|---|---|---|
| launch | voices over the music | 32 | -1.9 | -15.3 at 53 s |
| launch | voices over the wind and the rest | 32 | +1.2 | -17.1 at 47 s |
| storm | voices over the music | 46 | +9.0 | -14.6 at 49 s |
| storm | voices over the wind and the rest | 46 | -0.6 | -23.2 at 28 s |
| trouble | calls for help over all else | 17 | +11.3 | +4.6 at 32 s |
| trouble | voices over the music | 76 | +4.4 | -12.4 at 94 s |
| trouble | voices over the wind and the rest | 76 | -1.2 | -21.9 at 81 s |
| expedition8 | voices over the music | 37 | +5.7 | -12.7 at 37 s |
| expedition8 | voices over the wind and the rest | 37 | -0.8 | -19.4 at 37 s |
| change | voices over the music | 5 | +9.9 | -8.0 at 18 s |
| change | voices over the wind and the rest | 5 | +8.7 | -21.8 at 18 s |

More than 6 dB from the median of their group: flutter_2 -6.2, here +9.8, miffed +9.8. Peak and average of each sound at half a meter. The last column is the difference from the median of its group.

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
| snap 5 | -22.9 | -35.3 | +0.8 |
| snap 6 | -22.9 | -35.1 | +1.0 |
| step | -21.5 | -38.2 | -2.1 |
| step 2 | -21.5 | -39.7 | -3.6 |
| step 3 | -21.5 | -37.7 | -1.5 |
| step 4 | -21.5 | -38.0 | -1.9 |
| step 5 | -21.5 | -39.6 | -3.5 |
| step 6 | -21.5 | -38.3 | -2.2 |
| step 7 | -21.5 | -37.9 | -1.8 |
| step 8 | -21.5 | -39.8 | -3.7 |
| crunch | -20.9 | -36.1 | +0.0 |
| crunch 2 | -20.9 | -35.0 | +1.1 |
| crunch 3 | -20.9 | -37.7 | -1.6 |
| crunch 4 | -20.9 | -35.0 | +1.1 |
| icestep | -24.4 | -38.4 | -2.3 |
| icestep 2 | -24.4 | -36.7 | -0.6 |
| icestep 3 | -24.4 | -39.1 | -3.0 |
| icestep 4 | -24.4 | -38.6 | -2.4 |
| icestep 5 | -24.4 | -38.7 | -2.6 |
| icestep 6 | -24.4 | -37.8 | -1.6 |
| **Bodies** | | -31.2 | |
| puff | -16.1 | -32.0 | -0.8 |
| pat | -16.1 | -30.4 | +0.8 |
| pat 2 | -16.1 | -29.0 | +2.2 |
| pat 3 | -16.1 | -31.2 | -0.0 |
| pat 4 | -16.1 | -29.7 | +1.5 |
| pat 5 | -16.1 | -29.8 | +1.4 |
| **On the hand** | | -34.0 | |
| oh | -20.9 | -32.4 | +1.6 |
| kiss | -19.8 | -34.0 | +0.0 |
| five | -17.6 | -34.6 | -0.6 |
| applause | -18.4 | -36.0 | -2.1 |
| dream | -22.9 | -32.1 | +1.9 |
| **A rope that is wrong** | | -31.5 | |
| groan | -14.3 | -30.1 | +1.3 |
| tick | -18.4 | -32.8 | -1.3 |
| tick 2 | -18.4 | -31.5 | -0.1 |
| **The haul** | | -31.7 | |
| ratchet | -15.5 | -31.7 | +0.0 |
| slipback | -16.8 | -34.3 | -2.5 |
| count | -18.4 | -26.6 | +5.2 |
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
| hither | -17.2 | -28.4 | +3.2 |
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
| gasp | -16.8 | -30.8 | +2.4 |
| **Somebody** | | -33.0 | |
| shy | -24.4 | -33.6 | -0.6 |
| shy waves | -23.6 | -32.4 | +0.6 |
| **Hob, far and near** | | -26.5 | |
| whistle | -24.4 | -31.5 | -5.1 |
| whistled | -21.9 | -26.5 | +0.0 |
| hail | -13.3 | -21.4 | +5.0 |
| **The wait for the mountain** | | -31.5 | |
| drift | -16.1 | -29.4 | +2.1 |
| bud | -19.8 | -33.7 | -2.1 |
| **The room** | | -29.6 | |
| twang | -14.9 | -29.6 | +0.0 |
| **The room's loops, at full speed** | | -31.1 | |
| contour | -20.0 | -34.2 | -3.2 |
| hum | -18.4 | -27.9 | +3.2 |
| **The sneeze** | | -29.3 | |
| ah | -18.9 | -29.3 | -0.0 |
| ahh | -16.1 | -25.3 | +4.0 |
| nose | -17.6 | -26.8 | +2.6 |
| relief | -19.3 | -29.3 | +0.0 |
| tschi | -21.5 | -33.1 | -3.8 |
| **The hand of light** | | -36.3 | |
| light | -24.4 | -36.8 | -0.5 |
| lighter | -25.4 | -35.8 | +0.5 |
| **Shadow animals** | | -27.9 | |
| hare | -18.9 | -29.8 | -1.9 |
| wolf | -16.5 | -25.8 | +2.0 |
| snap at | -16.8 | -27.0 | +0.8 |
| squeak | -18.0 | -28.7 | -0.8 |
| **Evan and the rock** | | -29.5 | |
| hug | -19.3 | -28.4 | +1.1 |
| hums | -20.9 | -30.5 | -1.1 |
| **From one mountain to the next** | | -27.8 | |
| sink | -13.8 | -26.0 | +1.8 |
| rise | -13.8 | -29.6 | -1.8 |
| **The card** | | -32.9 | |
| paper | -20.4 | -34.0 | -1.1 |
| seal | -15.5 | -31.8 | +1.1 |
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
| hello cora | -16.8 | -27.8 | -1.6 |
| hello cora 2 | -16.8 | -27.7 | -1.5 |
| hello dot | -16.8 | -25.6 | +0.6 |
| hello dot 2 | -16.8 | -26.1 | +0.2 |
| hello evan | -16.8 | -26.2 | +0.0 |
| hello evan 2 | -16.8 | -25.7 | +0.5 |
| hello fitz | -16.8 | -25.3 | +0.9 |
| hello fitz 2 | -16.8 | -25.3 | +1.0 |
| hello hob | -16.8 | -27.3 | -1.0 |
| **Voices: worry** | | -25.4 | |
| worry ada | -16.8 | -25.1 | +0.3 |
| worry bram | -16.8 | -25.5 | -0.1 |
| worry cora | -16.8 | -25.4 | +0.0 |
| worry dot | -16.8 | -26.3 | -0.9 |
| worry evan | -16.8 | -24.2 | +1.2 |
| worry fitz | -16.8 | -23.5 | +1.8 |
| worry hob | -16.8 | -26.4 | -1.0 |
| **Voices: joy** | | -25.7 | |
| joy ada | -18.2 | -24.1 | +1.6 |
| joy ada 2 | -18.2 | -24.0 | +1.6 |
| joy bram | -16.8 | -25.7 | +0.0 |
| joy bram 2 | -16.8 | -25.9 | -0.2 |
| joy cora | -16.8 | -25.5 | +0.2 |
| joy cora 2 | -16.8 | -25.7 | -0.1 |
| joy dot | -16.8 | -25.5 | +0.2 |
| joy dot 2 | -16.8 | -25.6 | +0.0 |
| joy evan | -16.8 | -26.9 | -1.3 |
| joy evan 2 | -16.8 | -26.5 | -0.8 |
| joy fitz | -16.8 | -26.8 | -1.1 |
| joy fitz 2 | -16.8 | -26.8 | -1.1 |
| joy hob | -16.8 | -26.6 | -1.0 |
| **Voices: whoop** | | -23.8 | |
| whoop ada | -15.2 | -22.2 | +1.5 |
| whoop bram | -15.2 | -24.1 | -0.4 |
| whoop cora | -15.2 | -25.2 | -1.5 |
| whoop dot | -15.2 | -23.9 | -0.2 |
| whoop evan | -15.2 | -22.7 | +1.0 |
| whoop fitz | -15.2 | -23.8 | +0.0 |
| whoop hob | -15.2 | -22.8 | +0.9 |
| **Voices: thanks** | | -25.3 | |
| thanks ada | -16.5 | -24.8 | +0.5 |
| thanks bram | -16.5 | -25.3 | +0.0 |
| thanks cora | -16.5 | -25.9 | -0.6 |
| thanks dot | -16.5 | -25.1 | +0.3 |
| thanks evan | -16.5 | -26.3 | -1.0 |
| thanks fitz | -16.5 | -24.6 | +0.8 |
| thanks hob | -16.5 | -26.4 | -1.0 |
| **Voices: ask** | | -25.0 | |
| ask ada | -16.8 | -23.6 | +1.4 |
| ask bram | -16.8 | -26.9 | -1.8 |
| ask cora | -16.8 | -25.4 | -0.4 |
| ask dot | -16.8 | -25.5 | -0.5 |
| ask evan | -16.8 | -24.3 | +0.7 |
| ask fitz | -16.8 | -24.3 | +0.8 |
| ask hob | -16.8 | -25.0 | +0.0 |
| **Voices: no** | | -28.5 | |
| no ada | -19.8 | -28.3 | +0.2 |
| no bram | -19.8 | -28.5 | -0.0 |
| no cora | -19.8 | -28.0 | +0.5 |
| no dot | -19.8 | -28.4 | +0.1 |
| no evan | -19.8 | -28.5 | +0.0 |
| no fitz | -19.8 | -29.0 | -0.5 |
| no hob | -19.8 | -29.5 | -1.0 |
