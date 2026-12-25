# Story: the six, Hob, and what changes

Proposal, 2026-12-25. Nothing here is built. Stands on `design/lore.md` (the world) and `design/story-research.md` (real climbing, with sources).
Checked against the code by reading only; no build or run. Names not yet in the game are working names.
Diary voice: short, dry, understated, at most twelve words a line. Nobody dies.

## 1. Why Hob went

On the last mountain of a journey everybody drinks a cup of tea on top. Without it the journey is not finished (`lore.md` 2).
**Last year the seven turned back one ledge below the last top, because Hob had forgotten the kettle.** Nobody blamed him. Ada wrote it in her diary, and he read it:
*Turned back below the top. Hob forgot the kettle.*

So this year he left before breakfast, with the kettle, to have the tea ready when they came. He left things on the way to help them.
At the fire on 7 he forgot the kettle again. He went on without noticing, broke his ski on 8 and sat down in a nook to wait.
The six bring him the kettle. He has the tea.

The player learns this backwards. The finds first look like bad news. Once Hob is home, each diary stamp gains a second line in his hand.

| # | Find | Whom it is for | Diary line at the find | Hob's line, after 8 |
|---|---|---|---|---|
| 1 | mitten | Cora, who knitted it | "Hob left before breakfast. He dropped a mitten. We follow." (as today) | I hung it there. The thumb points up. |
| 2 | cold fire, one mug | Fitz, whose job tea is | "His campfire is cold. He never even finished his tea." (as today) | I was practicing. It was not good. |
| 3 | other mitten | Bram | **new:** "His other mitten, with half a pancake in it. We hurried." | The pancake was for whoever came last. |
| 4 | cut rope end | Evan | "His rope, cut. Something is wrong. Nobody said it out loud." (as today) | Half for me, half for Evan. He likes a second rope. |
| 5 | lantern, lit | Dot, who dislikes the dark | "His lantern, still lit. He is out there in the dark." (as today) | I left it on for Dot. |
| 6 | half a ski | Ada | "Half of Hob's ski. We did not say much." (as today) | That one I did drop. |
| 7 | warm fire and the kettle | all of them | **new:** "Warm fire. He forgot the kettle again. We are bringing it." | I had a feeling there was something. |
| 8 | Hob | | "Found Hob. Very sorry about the ski. Seven cups of tea." (as today) | Seven cups. I counted them twice. |

**What turns the mood:** at the camp of 7 Ada shows the others last year's page (slice 2; until then the page is only in the diary). After 8 it has a line through it.

**How the player sees it without reading:** at every camp Fitz sets out cups, and there is one too many. On 8 the seventh cup is used.
The kettle rides up in the basket with Hob, so the player's own hand brings up the last thing that was missing.

**Finales that change** (`figure/Finale.kt`): on 3 Bram finds the pancake (`Deed.Pancake` exists); on 4 Evan holds the coil instead of Ada, with a second loop round his own waist;
on 7 Ada turns the kettle over (two scratched figures, `lore.md` W2). The sound of each finale stays as it is.

## 2. The seven

Everything here has to be read from a figure 3 to 4 cm tall. "Exists" means the pose is in `Deeds.kt` or `Tales.kt` today.

| | Wants | Secret or worry | Closest to | Seen |
|---|---|---|---|---|
| **Ada**, red, the diary | all seven on one top | she wrote the line about the kettle | Hob | counts heads, gets to six, looks for the seventh (`Count` exists) |
| **Bram**, blue, the pancakes | to feed everybody and carry everything | his pack is too heavy: it still holds Hob's bedroll | Dot | sits down the moment nobody looks (`Sit`) |
| **Cora**, yellow, the knitting | everybody warm | she knitted Hob two left mittens. He never said so | Fitz | knits; holds a mitten against a hand, turns it over, puts it away (`Knit`, `Show`) |
| **Dot**, plum, the smallest | to go first, once | the dark; so she makes shadow animals | Bram | runs to the front, stops, looks back (`Lookout`, `Shadows`) |
| **Evan**, pine, careful | to cross one rope with open eyes | he was glad when they turned back last year | Hob, who always climbed behind him | hugs the ground, tests a rope twice (`Ground`, `Balk`) |
| **Fitz**, rose, the tea | to be needed | he naps by day because he watches for Hob at night | Cora | looks back every few seconds; asleep sitting up (`Nap`) |
| **Hob**, turquoise | to have the tea ready, for once | that he is the one who spoils things | Ada | pats his pockets, finds nothing (`Mine`) |

Secrets are shown once each, as a scene on a quiet Free Climb mountain, when nobody is hanging and no thread is running. The diary then gains the matching line.

## 3. Learning who is who

1. **A name on looking.** The look rests on one of them for about 1 s, or a fingertip is near, or one stands on the palm: a small tag with the name only, in ink on canvas with a rim in the climber's color, beside the figure.
2. **Rules for it:** one at a time, about 2 s, gone at once when anybody hangs, a rope is pulled or a cue shows. At night only for the hand, because there the look is the lantern.
3. **It wears off.** After a tag has come up by look three times for one climber, only the hand calls it. `Notice.kt` still answers a 2 s look with a wave, so name and greeting come together.
4. **At a finale** the one whose find it is lifts it, and the name shows once.
5. **Order in the first journey:** Ada and Evan on 1, Bram and Dot on 2, Cora on 3, Fitz on 7, Hob on 8. These are the scenes that exist.

**A page for each in Ada's diary.** The journal gains one spread: seven portraits. A page has five places, empty at first.

| Place | Filled when | Bram's page, as an example |
|---|---|---|
| portrait and name | the name has been seen | Bram |
| what Ada thinks | after the first finale with that climber in it | Carries everything. Says it is nothing. |
| about the find | after their find | Ate half the pancake. Saved the other half for Hob. |
| the secret | after its scene | There was a bedroll in his pack. Hob's. |
| what happened to him | the newest real event, rewritten each time | Fell on the arch. Blamed the arch. |

The last line is chosen from a small table by event (fell, was caught, was rescued by hand, planted a flag, rode the basket) and place. It is the most personal text in the game, because the player was there.
Marks are drawn on the portrait. `view/Darkroom.kt` already paints figures into a picture without the SDK; whether it is good enough for a portrait has to be seen.

## 4. Marks that stay

One place on the body per kind, so that they never cover each other. Shape first, color second. Saved as small counters in the pattern of `play/Learned.kt`; fed where `Tally` is fed in `play/Climb.kt`; written when a climb ends.

| Mark | Event the rules report | Looks like | Place | Built from |
|---|---|---|---|---|
| **Belt** | caught or rescued by the player's hand twice (`Caught`, `Rescued`) | three turns of orange rope, about 3 mm high | Torso | `coil` pattern, ROPE |
| **Patch** | fell once (`Fell`) | snow-white patch with dark stitches; a second fall crosses it | back of the head, on the hood | 2 boxes, SNOW and INK |
| **Pennant** | planted five flags (`FlagPlanted`) | small red triangle on a stick, breaks the outline | Pack | 2 sheets, RED |
| **Bandage** | Fitz after 7 | bandaged foot for two climbs, then a boot patch | BootR | exists, plus 1 box |
| **Keepsake** | a thread's end | scarf, cap, half a map | neck, head, pack | existing toys |

- The belt breaks the art bible's rule that ROPE is for ropes only. It is a rope, but it could draw the eye from the one to tie. **Decision for the art director;** fallback: STONE with one orange knot.
- At most two marks and one keepsake show on one climber. The diary keeps all of them.
- Marks must be in the photograph on the result card, or the picture and the figures disagree.
- After a mark is earned, the others look at it for a moment at the next camp (`Marvel`, `Show`). No message appears.

## 5. What is fixed and what is drawn

| Fixed | Drawn |
|---|---|
| expeditions 1 to 8: mountains, finds, finales, lines | from Free Climb on: threads, their cast, their finds |
| who the seven are, what they want | who has which part in a thread |
| the truth about the first pair | which lore piece comes when (`lore.md` 8) |
| marks per event | the wording of the last diary line, from its table |

**Why the eight stay fixed:** they teach the hands, they hold the one story everybody should get, and a jury sees them in 5 to 15 minutes.

**Seeds.** `Trip.choose(0)` draws a new `row` each time Free Climb is chosen, so the story needs a seed of its own. It is drawn once, saved, and moves forward only when a mountain is won.
Quitting, a lost mountain or a new `row` changes nothing in the story.

| Saved field (`story.*`) | Content | Size |
|---|---|---|
| `seed` | drawn once per save | long |
| `journey`, `range` | 1 or 2; index in the range file | 2 ints |
| `count` | threads begun so far | int |
| `thread`, `beat`, `tries` | running thread id or none; 0 begins, 1 turns, 2 ends, 3 quiet; tries of a cut-off scene | string, 2 ints |
| `cast` | up to 4 climber numbers, in the order Lead, Friend, Doubter, Keeper | string of 4 |
| `recent` | the last 6 thread ids | string |
| `bonds` | 21 pairs, 0 to 3 each | string of 21 digits |
| `marks`, `keeps`, `lore` | counters per climber; keepsakes; one bit per lore piece | 3 strings |

## 6. How a thread runs

**Three beats, one per won mountain: begins, turns, ends. Then one quiet mountain.** On quiet mountains a `Lark`, a secret or a lore piece may come. On a beat mountain the `Lark` is off, so there is one story at a time.

**The draw**, once, when a quiet mountain has been won:

```text
r = Random(seed * 1_000_003 + count)
pool = threads where every condition holds, minus recent, minus the ones that need another range
weight = base * (2 if it suits what just happened) * (2 if it belongs to this range)
thread = weighted pick from pool with r
cast = for each role in order: best score, not yet cast; ties by r
save thread, cast, beat 0, count + 1
```

If the pool is empty, `recent` is cut to its last 3 and the draw is repeated. The same seed and the same history always give the same thread.

| Role | Score (highest wins) |
|---|---|
| Lead | the thread's own rule: the one who fell last, the one with fewest flags, a fixed name |
| Friend | bond with the Lead |
| Doubter | lowest bond with the Lead |
| Keeper | Ada if free, else the one with most bonds |

**A thread as data**, one entry in a file, for example `assets/story/threads.json`:

| Column | Example (The Long Scarf) |
|---|---|
| `id`, `base` | scarf, 3 |
| `when` | journey 1 or 2; somebody has fallen or been caught |
| `roles` | Lead = last fallen; Friend = fixed Cora |
| `beats[3]` | per beat: scene id, where (camp, ledge, summit), find or none, diary line |
| `wants` | per beat: idea or sky it prefers, and the scene id for **any** mountain |
| `after` | keepsake scarf on Lead; bond Lead and Cora +1 |
| `real` | what it grew from |

**Fitting the mountain.** The mountain is made first, by its own rules; the story takes what is there. If a beat prefers Wind and there is none, its "any" version plays. Nothing waits for a sky that may not come.

| Idea or sky | What a mission can be about | Find |
|---|---|---|
| Zip | something that slid down to the far side | on the lower ledge of the ride |
| Palm | something on a ledge no rope reaches | picked up from the player's palm |
| Wind, Storm | something blown away | caught on a peg |
| Night | a light somebody left or needs | seen by the lantern only |
| Ice | something frozen in | comes free as the ice is crossed |
| Haul | something heavy | rides up in the basket |
| none | tracks, a cup, a cairn | at the last flag |

Slice 2 uses only the last row's place, the last flag: `Level.find` with `Event.Found` exists there, and Free Climb simply passes null today. The other places need new rules and wait.

**Losing.** A lost mountain repeats the beat on the next one. No scene ever scolds.

## 7. Scenes

- **5 to 15 s**, played by the figures where they stand: at the camp before the first rope, on a ledge while three or more wait, on the summit before the card.
- **They never take the view or the hands,** and never hold anybody up. As in `Tales.kt` and `Larks.kt`, whoever the rules need is let go in that same frame. So a scene is skipped by playing on; there is no button.
- **Key moment:** each scene has one second that carries the meaning. If the scene is cut before it, it is tried at the next resting place, twice at most; then only its result is shown (the scarf is on, the map is in two).
- **On the summit** the parts begin 1.35 s after the last arrival and the card comes at 5.6 s, or at a pinch from 2 s. Thread endings must have their key moment before 2 s, or the card would cut them off.
- **On the raft:** while the player carries a rope between two pieces of furniture, the six slide along it; there is no raft at that time. Raft scenes play during the look round the room and in the wait for the mountain.
- **Limits:** `Toybox` holds 5 props and 5 signs, nothing thinner than 1.2 mm, sound by the seven voices without words.

## 8. Three threads in full

**A. The Long Scarf.** Cora always; Lead is whoever fell or was caught last. *From: friends sharing gloves and one sleeping bag through a night, Annapurna 1950.*
1. *Begins, camp, 10 s.* Lead sits apart and shivers. Cora comes up behind with a strand of wool, measures from hood to boot and tiptoes off. Lead turns round: nobody there. Cora is already knitting. Diary: "Cora is knitting. She will not say for whom."
2. *Turns, ledge, 8 s.* The scarf is finished and far too long. She holds it up; the wind takes it (without wind: Dot, wrapped in it, trips and it slides off the edge). All look down. Cora looks at her empty hands. Lead saw it all and now knows. Diary: "The scarf has left. We are not talking about it."
3. *Ends, summit, find: the scarf round the flagpole.* Lead gets there first, puts it on and turns once: three times round. Then takes the end and lays it round Cora too. Diary: "Found the scarf. It fits two."
   *After:* Lead wears a longer scarf for good; bond +1. Needs: a long version of the `scarf` toy, `Shiver` from `Cold`.

**B. Two Halves of a Map.** The two with the lowest bond, and a Keeper. *From: a wrong account on K2 in 1954, put right fifty years later.*
1. *Begins, camp, 12 s.* Two hold one map and point in two directions. Both pull. It tears. Each looks at a half, folds it and walks to an opposite end of the camp. The Keeper stands in the middle with two cups. Diary: "We have two maps now. Neither is complete."
2. *Turns, ledge, 10 s.* One stands lost, turns the half round and round. The other looks over a shoulder, sees the missing piece, coughs, looks away. The Keeper turns both round by the shoulders so that they stand back to back. Diary: "They share a ledge. That is progress."
3. *Ends, summit, find: a peg that is on neither half.* One admits it first: holds out the half (`Offer`). The other lays theirs beside it. On the back, together, is a drawing of all seven. They shake hands (`Clasp`) and each takes the **other's** half home. Diary: "The way was on the back."
   *After:* half a map on both packs; bond +2. Needs: the `map` toy in two halves. This is the small echo of Osk and Una Tarn (`lore.md` 4); after it, L10 and L11 weigh double.

**C. Somebody in the Tent.** Witness (Lead), Doubter, Friend. *From: old camp stories of an extra companion on the rope; no single source, and we name none.*
1. *Begins, camp, 10 s.* The Lead sees a large paw reach out of the tent, take a pancake and go back in (`guest`, `paw` exist). Runs to the others, shows how big with both arms. They look: an empty tent. The Doubter pats the Lead on the back. Diary: "One pancake missing. Theories differ."
2. *Turns, ledge, 8 s.* The Lead sets out a pancake and hides with the Friend. Both watch the pancake. Behind them something large looks at the pancake too. When they turn round there is a neat stack of three stones. Diary: "No pancake. Three stones. We call that fair."
3. *Ends, camp or summit, find: a mug too large for any of them.* The Doubter, alone, meets it eye to eye. They bow to each other. It goes. The Doubter runs to the others, arms wide; the Lead pats the Doubter on the back. Diary: "Now there are two of them. They sit together."
   *After:* Lead and Doubter bond +2. The diary never says what it was. It overlaps the 1-in-9 `Guest` lark, which is off while this thread runs.

## 9. More threads, one line each

| Thread | What happens | Real event behind it (sources in `story-research.md`) |
|---|---|---|
| D. One Step Below | the first one up stops, waits, and all six take the last step together | K2 in winter, 2021 |
| E. Who Was First | two arrive at once; both tell Ada it was the other | Everest 1953 |
| F. The Way Down | they give up a top to bring a sick friend home, and come back for it one mountain later | a rescue on Everest, 2023; Kangchenjunga 1955 |
| G. Bram Held | Bram stops a whole slide with one foot against a peg; the peg rides in his pack from then on | the belay on K2, 1953 |
| H. The Tin | a note in a tin in a cairn; they answer it, and later there is an answer to the answer | notes under cairns, 1901 and 1925 |
| I. The Mender | somebody has been straightening the pegs before they get up; it is Evan | the Icefall Doctors |
| J. One Pair of Mittens | two share a pair, a hand each, until Cora has knitted two more, both left | Annapurna 1950 |
| K. Candle Tea | the stove is out; Fitz makes one cup over a candle and it takes all night | Everest 1952 |
| L. Tent Weather | three days of cards; Dot wins everybody's buttons and gives them back | base camp life |
| M. The Picture for the Top | someone carries a small picture up to leave it there, and cannot part with it | the photograph of 1924, never found; we use only the idea of a picture |
| N. The Hour | Ada says when they turn round; Dot argues; the light proves Ada right | the turn-round rule |

F needs the player to accept a lost top as a good end. It comes last of all.

## 10. The second journey

**Unlocked** after eight Free Climb wins, chosen in the journal, never forced. About twelve years have passed. The diary has a new owner.

**Three stay at the camp with Hob: Ada, Bram and Cora.** Their hoods have a white rim. Three young ones take their places:

| New | Who | Inherits | Own habit |
|---|---|---|---|
| **Wren** | Ada's daughter | red, Ada's outline at 0.85, counts heads | counts twice, gets a different number |
| **Odo** | Bram's son | blue, the pan, a pack too big for him | eats while he carries |
| **Pim** | Cora's apprentice, no relation | yellow, the needles | drops stitches; every scarf has a hole |

Dot now leads and gets to go first. Evan and Fitz still climb: Evan with open eyes, Fitz asleep at night.
Each young one also wears one thing from the elder's best friend: Wren has a turquoise cord from Hob.

**Why this journey:** it has become the custom that somebody goes up early to have the tea ready. This time it is **one of the three elders: the one the player caught or rescued most often in the first journey** (ties by seed).
The one the player held most is now the one to be found, and the finds on the way are that climber's own things. All eight mountains get new finds from the elder's list; shapes and rules can come from the Free Climb maker.

| Carries over | How it shows |
|---|---|
| marks | on the elders; one of them on the child as well (a belt on Bram: Odo wears a cord) |
| keepsakes | the long scarf goes to whoever is youngest |
| bonds | half of an elder's bonds pass to the child |
| falls and catches | Wren's first page: "Mother says a hand caught her here. Twice." Only if it did |
| photographs | the first journey's summit pictures are pinned up at the camp |
| lore | everything found stays; the later clues become possible |

Real climbing families are the model for this (see `story-research.md` 1 and 4); none of them is portrayed.

## 11. Ranges

**One range per journey, drawn by the story seed; the first journey's eight keep today's look.** Changing range on every mountain would make each one a backdrop. A whole journey in one range gives its food, bird and local climber time to matter.
Free Climb after the first journey is where the first range appears. The ranges are real, every mountain and person is invented, and mountains may never carry a real peak's outline and name together.

**What I would hold back on.** "Tibetan" is only one part of the Himalaya: what most people know from Everest is Sherpa life in Nepal. "German" is one part of the Alps, beside Swiss, Austrian, Italian, French and Slovenian.
Too many ranges at once would each get one hat and one dish, and that is a costume. Two done with care are worth more than ten.

Cheap for every range: rock and snow paints (`view/Looks.kt`), which outlines come up (`Mark`, `Guise`), sky weights, tent and flag trim, one food, one bird. `?` = not confirmed by the research.

| Range | Rock and shape | Sky | Flag and tent | Food | Animal, weather | Sound | Local climber | Threads |
|---|---|---|---|---|---|---|---|---|
| **Himalaya** | tall, warm gray, fluted snow; Saw, Burst, Roof | Dawn, Storm | plain pennant; prayer flags at the tent only | riki kur | chough; afternoon cloud | low yak bell ? | Sherpa woman, rope setter | D, F, I |
| **Alps** | pale limestone, dark in shade; Towers, Hook, Arch | Noon, Dusk | plain pennant; hut shutters on the tent | rösti | chough; evening thunder ? | cowbells, alphorn | Swiss hut keeper's daughter | A, H, K |
| Karakoram | needles, rust; Burst, Towers | Noon, Storm | patterned tent edge ? | apricots ? | dust wind ? | surnai, drum | Hunza climber who was left out of a story | B, G |
| Andes | dark rock, ice crust; Saw, Stairs | Dawn | woven band | potatoes ? | condor ? | flute ? | Quechua guide | I, J |
| Caucasus, Svaneti | green foot, white top; Towers | Dusk | tower shape at camp | filled bread ? | sudden fog ? | three voices | Svan singer | E, L |
| Japanese Alps, Fuji | round, black and red; Stairs, plain | Dawn | stamped walking stick | rice ball ? | ptarmigan ? | small bell ? | hut keeper | N, H |
| Scottish Highlands | low, green and gray; Gorge | Storm | cairn | oat biscuit ? | rain ? | pipes, far off ? | shepherd ? | N, L |
| Norway | rounded, snow; Fall, Gorge | Night | cabin door | orange, chocolate | polar light ? | fiddle ? | ski-touring aunt | K, L |
| Rockies, Alaska | layered, broad; Stairs, Roof | Noon | log camp ? | pancakes ? | bear prints ? | harmonica ? | bush pilot ? | C, G |
| Patagonia | needles; Burst, Hook | Storm | guy lines | mate ? | wind | wind | gaucho's niece ? | A, D |
| Kilimanjaro, Rwenzori | wide cone; plain, Stairs | Dawn | camp in rows | porridge ? | giant plants ? | singing crew, own tune | Chagga guide | D, L |
| New Zealand | steep ice; Fall, Saw | Storm | hut book | fruit cake ? | kea steals things | birds | Māori climber, with advice first | D: they stop below the top |
| Antarctica | white, few rocks; Balance | Noon all night | bamboo poles ? | biscuit ? | halo ? | silence | nobody lives there; a visitor | K, M |

### Himalaya

*From the Khumbu in Nepal, Sherpa, unless noted.*
- **Rock:** warm gray below, fluted snow above. Input for the art director: today Free Climb rock is one silver family on purpose, so that ropes and ledges read; a range must pass the same test.
- **Prayer flags (Tibetan Buddhist, used by Sherpa):** blue, white, red, green, yellow, in that order, from the tent to a pole. Hung once by the local climber at the camp, never touching the ground, never on a ledge. They cannot be grabbed, and nothing happens if they are looked at.
  They also carry red and yellow, which are our signals for flags and tie places, so the game's rules and good manners ask for the same thing: only at the tent, a little faded.
- **Mani stones:** at most one low wall beside the path at the camp. The six walk round it clockwise, once, without comment. No interaction. Leave out if in doubt.
- **No puja scene.** The camp is simply set down with the flags already there.
- **Food:** riki kur, potato pancakes. Bram meets somebody who makes better pancakes than he does. That is a thread of its own.
- **Local climber:** a Sherpa woman who fixes the ropes on the mountain ahead of the others. Working name to be chosen from sources, and checked in more than one. **Wish:** to climb one mountain she has not had to prepare for somebody else. She leads; she is never cook, carrier or comic. She makes a seventh on the rope, by the `Guest` pattern at first (a figure the rules do not know), as a full climber later.
- **From elsewhere, only if named as such:** Bhutanese, Garhwali, Ladakhi and Tibetan things are not mixed into this set.
- **Ask people who know:** the flags' order, hanging and fading; whether the stones should be there at all; her name and clothes; the word for the pancake; whether stopping below some tops should be shown (Kangchenjunga).

### Alps

*Swiss, German-speaking, unless noted.*
- **Rock:** pale limestone with dark shade, towers, an arch, green at the foot.
- **Camp:** the tent has painted shutters. All take their boots off at the door and stand in hut shoes that are too big. Six pairs of boots in a row, one spare.
- **Summit book:** a tin on the last ledge. Each signs; Dot signs for the hand. This is also how a lore piece can be found. The book is common in Austria and Bavaria too. No summit cross: it is a religious sign, and we do not need it.
- **Food:** rösti, which Bram takes for a pancake that has gone wrong. **Bird:** an alpine chough that steals the late cup's biscuit.
- **Sound:** cowbells far below, tuned to G like our far bell; one alphorn call as an answer to Hob's whistle. The Betruf, an evening prayer, is left alone.
- **Local climber:** Vreni, a hut keeper's daughter (invented). **Wish:** to sleep one night somewhere she does not have to make the beds.
- **Leave out:** lederhosen, yodel jokes, "Berg Heil" (its past is argued over).
- **Ask people who know:** the shutters, the pattern of the bells, the book's customs, Vreni's name.

### A range as data

One file per range, `assets/story/ranges/<id>.json`:
`id`, `name`, `rock` and `snow` paints with weights, `marks` with weights, `skies` with weights, `tent`, `camp` props, `food`, `bird`, `sounds`, `local` (paint, height, habit, wish, page lines), `threads` that weigh double, `lore` version, `checkedBy`.
`checkedBy` is a note and keeps nothing out: the owner decided on 2026-12-25 that a range does not wait for an outside check. What is under "Leave out" above stays out, and whatever our own research leaves in doubt is left out as well.

**Art per range:** 1 set of paints, 1 to 3 camp props from boxes and sheets, 1 food, 1 bird, 1 climber model (the largest item, a new rig copy), 1 or 2 sounds, about 25 lines of text.

## 12. What to build first

**Slice 1: You know them** (small; the brief asks for about a day's work for the coding agents)
- *Content:* name tags; the diary spread with seven pages, three places filled (name, Ada's line, what happened); the kettle in diary lines 3 and 7; Hob's second lines after 8; belt and patch; finale changes on 3 and 4; the spare cup.
- *Code:* new `play/Marks.kt` (pattern `Learned.kt`), `ui/NameTag.kt`, `ui/Pages.kt`; touched: `play/Climb.kt`, `figure/Figure.kt`, `figure/Toys.kt`, `figure/Finale.kt`, `figure/Notice.kt`, `levels/Pages.kt`, `ui/CardData.kt`, the journal panel, `TheGame.kt`; `ui/Gallery.kt` and `CardsRenderTest.kt` hold copies of the diary lines.
- *Art:* two marks, seven portraits. *Sound:* none new.
- *Biggest risk:* the marks cannot be read at 3 to 4 cm, or the name tag gets in the way of tying. Look at both on the headset before going on.
- *Leave out:* threads, secrets, pennant mark. If it gets too much, drop the finale changes first.

**Slice 2: Something is going on**
- *Content:* the draw, the saved state, threads A, B and C, finds at the last flag in Free Climb, Hob at the camp there (today Free Climb has only six and does not explain it), the seven secrets, last year's page at the camp of 7, lore pieces L1, L8, W1, W2, L12 and six drawn ones, the range file with the Alps, then the Himalaya.
- *Code:* new `story/` package without SDK imports (draw, cast, save; unit tests for "same seed, same story" and "nothing twice"), scenes beside `figure/Larks.kt`; touched: `levels/Free.kt`, `play/Trip.kt`, `view/Looks.kt`, `terrain/Mark.kt`, `view/PeakView.kt`.
- *Art:* long scarf, map halves, cairn with tin, two camp sets, two climber models. *Sound:* cowbell, alphorn, one more if the sources give it.
- *Biggest risk:* scenes that nobody sees, because the player is quicker than they are. Count in the log how often a key moment is reached. Second risk: a mistake about a culture, since nobody from there has looked: read the sources themselves, not search summaries, before a word goes in.
- *Leave out:* finds that depend on the mountain's idea; local climbers as full climbers under the rules.

**Slice 3: Years later**
- *Content:* the second journey, three young climbers, inherited marks, threads D to N one at a time, the clues about the first pair, more ranges.
- *Code:* second set of pages, cast beyond seven figures; anything that assumes exactly six or seven must be found first. *Art:* three young models, three aged ones. *Sound:* three voices.
- *Biggest risk:* it is a second game in size. *Leave out:* more than one new range at a time.

**My advice:** slice 1 and as much of slice 2 as is finished in time; slice 3 later. Added scope needs the producer's yes.

## 13. Questions for the owner

1. **Is the forgotten kettle the reason Hob went?** I recommend yes. It is small, warm and already half in the game, and it changes only two diary lines.
2. **Do the eight expeditions stay the same for everybody, with the story varying from Free Climb on?** I recommend yes. The other way costs the finales and their music, and few would see it.
3. **Who checks the culture of each range, and may a range stay switched off until somebody has?** I recommend yes to the second part, and asking one person from the Khumbu and one from the Swiss Alps now, because that takes longest. Paid advice is your decision. **Answered 2026-12-25: no, a range does not stay switched off for a check.**
