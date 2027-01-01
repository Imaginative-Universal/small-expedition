# Every word the player can meet

English only. "Longest" is the longest form the string can take. Kept by the cards lane; a new string goes in here.
Voice: short, plain, understated; Ada writes "we" or "I"; metric units; American spelling; no dashes; capitals only for
card headings and BEGIN.

## The system

| Where | Words |
|---|---|
| App name, launcher (`res/values/strings.xml`) | Small Expedition |
| Read aloud for the photograph (`view/Snapshot.kt`) | The party at the summit |

## Title card (`ui/Panels.kt`)

| Where | Words |
|---|---|
| Heading | SMALL EXPEDITION |
| Line | Hob went up early. He has not come back. |
| Buttons | BEGIN; Ada's diary (after the first expedition) |
| Over a climber who is looked at (after the first expedition) | the name, once it is known |

## The bar, always in view (`kit/Host.kt`)

| Words |
|---|
| ✕  Quit; ↺  Restart; ≡  Menu |

## Menu and the two questions (`kit/Host.kt`)

| Where | Words |
|---|---|
| Menu heading | SMALL EXPEDITION |
| Menu buttons | Resume; Settings; Restart; Quit |
| Restart, asked | START AGAIN? / The party goes back to the camp. / Keep playing; Restart |
| Quit, asked | QUIT THE GAME? / This climb will not be kept. / Keep playing; Quit |

## Settings (`ui/Panels.kt`)

SETTINGS; Sound; Music; Hand; Off; Left; Right; Done; Move the mountain (while a mountain stands).

## Result card (`ui/CardData.kt`, `ui/Panels.kt`)

| Where | Words | Longest |
|---|---|---|
| Heading, won | ALL SIX ARE UP; ONE IS UP; NO ONE IS UP; TWO to FIVE ARE UP | ALL SIX ARE UP |
| Heading, the eighth | SEVEN COME HOME | |
| Heading, Free Climb | FREE CLIMB: MOUNTAIN 3 | FREE CLIMB: MOUNTAIN 999 |
| Heading, lost | IT GOT DARK; STOPPED BY THE STORM | STOPPED BY THE STORM |
| Lost, under the heading | Everyone is safe at camp. | |
| | Everyone is safe in the tent. | |
| Signature | Ada | |
| The climb's one line (`ui/Tally.kt`), only when all are up | You caught Dot {end}.; Two good catches {end}.; Evan fell {end}.; Two gusts, nobody slipped {end}.; Cora rode your hand {end}.; You hauled the basket all the way. (7th); You hauled the basket in a storm. (8th); Not one wasted rope {end}.; Not a centimeter to spare {end}.; Five ropes tied {end}.; Six at the flag {end}. {end}: at dawn, going down, at dusk, on the ridge, in the dark, on the ice, before nightfall, in the storm, on mountain 3 | Three gusts, nobody slipped going down. |
| Not all up | Still below: ...; At the top: ...; Nobody reached the top. | At the top: Ada, Bram and Cora. |
| The eighth | Thank you for the ropes. / Hob is coming home. | |
| Whose way, on a mountain with a small story | You took Cora's way. / You took Evan's way. / You took Bram's way. / You took Dot's way. | You took Evan's way. |
| Free Climb height | 61 meters up. Your first. / Your highest yet. / That ties your highest. / Your highest is 68. | 100 meters up. That ties your highest. |
| Buttons | Next expedition; Next mountain; Free Climb; Climb again; Try again; Ada's diary (after the first expedition) | Next expedition |

## Ada's diary (`ui/Panels.kt`, names and lines from `levels/Pages.kt`)

| Where | Words |
|---|---|
| Heading | ADA'S DIARY |
| Before the first | Nothing in the diary yet. |
| Buttons | Climb again; The climbers; Play Two Left again, Play The Strap again, Play The Page again, Play In Front again or Play The Knot again (the latest one told); Free Climb; Close |
| Under Free Climb | Highest 61 m. / Highest 61 m. 5 in a row. / Free Climb · Best 5 (a record kept from before heights) |

| # | Name | Diary line (journal and result card) |
|---|---|---|
| 1 | First Rope | Hob left before breakfast. He dropped a mitten. We follow. |
| 2 | The Long Way Down | His campfire is cold. He never even finished his tea. |
| 3 | A Helping Hand | His other mitten, with half a pancake in it. We hurried. |
| 4 | The Windy Ridge | His rope, cut. Something is wrong. Nobody said it out loud. |
| 5 | The Night Climb | His lantern, still lit. He is out there in the dark. |
| 6 | The Icefall | Half of Hob's ski. We did not say much. |
| 7 | The Heavy Load | Warm fire. He forgot the kettle again. We are bringing it. |
| 8 | The Seventh Climber | Found Hob. Very sorry about the ski. Seven cups of tea. |

Names used in cards: Ada, Bram, Cora, Dot, Evan, Fitz, Hob.

### Hob's line, in his hand under Ada's (after expedition 8; from `design/story.md` 1, set by `levels/Pages.kt`)

| # | Words |
|---|---|
| 1 | I hung it there. The thumb points up. |
| 2 | I was practicing. It was not good. |
| 3 | The pancake was for whoever came last. |
| 4 | Half for Evan. He likes a second rope. |
| 5 | I left it on for Dot. |
| 6 | That one I did drop. |
| 7 | I had a feeling there was something. |
| 8 | Seven cups. I counted them twice. |

## The climbers (`ui/CardData.kt`, `ui/Panels.kt`, `ui/NameTag.kt`)

Buttons: The climbers; Play Two Left again (Cora and Evan), Play The Strap again (Bram and Dot), Play The Page again (Ada and Fitz), Play In Front again (Dot and Evan) or Play The Knot again (Evan), once it has been told; a climber who leads one has that one, and else the latest they are in; The mountains; Close. The name tag beside a figure shows the name alone. A climber not yet met
has an outline and no words.

| Name | Ada's line (`ADA_SAYS`) |
|---|---|
| Ada | I count us at every camp. I keep getting six. |
| Bram | Bram carries everything and says it weighs nothing. |
| Cora | Cora wants everybody warm. Cora has a lot of wool. |
| Dot | Dot is the smallest and would like to go first. |
| Evan | Evan tests every rope twice. I am glad somebody does. |
| Fitz | Fitz likes to be asked. Ask Fitz about tea. |
| Hob | Hob means well. Hob checks every pocket, then checks again. |

What happened last (`dealLine`), shown with the mountain's name under it. Four for each, so the next one reads differently.

| Deal | Words |
|---|---|
| Fell | Fell off. Blamed the rock. The rock said nothing. |
| Fell | Landed in the snow and stayed there a while, thinking. |
| Fell | Slipped. Calls it a shortcut. |
| Fell | Fell, swung about, and asked what was for lunch. |
| Caught | Slipped and was caught. Very quiet afterward. |
| Caught | A hand was there just in time. Thank you. |
| Caught | Nearly went. Is still holding on a little. |
| Caught | Got caught in midair. Asked if anybody saw. |
| Flag | Planted the flag and stood beside it longer than needed. |
| Flag | Got the flag in on the third push. |
| Flag | Carried the flag up and would not hand it over. |
| Flag | Put up the flag, then checked it was straight. |
| Rode | Rode on the big hand. Would like to go again. |
| Rode | Stood on a palm all the way and did not look. |
| Rode | Got a lift. Still calls it climbing. |
| Rode | Rode across on a hand, waving at everybody. |

## Free Climb, Ada's lines (`ui/CardData.kt`, taken in this order)

1. Bram made pancakes at the top. One got away.
1. Cora knitted the whole way. It is a very long scarf now.
1. Dot threw the first snowball. Nobody will admit to the rest.
1. Evan looked over the edge. He wishes he had not.
1. Fitz had tea ready. Then Fitz took a nap.
1. I wrote this sitting on Bram. He said it was fine.
1. The ledges were good enough for Fitz to sleep on.
1. Evan says he could see the ocean from the top.
1. Dot climbed the last part upside down.
1. Bram carried a frying pan all the way up.
1. Cora says one of us needs a new hat. She means Evan.
1. Dot practiced falling, but only a very short way.
1. I left my axe somewhere lower down.
1. Fitz poured six cups and Bram drank two of them.
1. Cold at the top. Cora had spare mittens. Just one pair.
1. Evan's goggles fogged up, so he missed the view.
1. Bram sat on his pack and would not get off it.
1. Dot built a little climber from snow. It ties better knots.
1. Cora did a twirl on the summit. Then another, to be sure.
1. Everyone except Fitz thought it was higher than it looked.
1. I counted six people at the top, so everybody made it.
1. Fitz asked if we were there yet just as we arrived.
1. Bram tried to toss a pancake to the next mountain.
1. Evan held the rope and looked brave for almost a minute.
1. Cora named the mountain. It is called Dennis.
1. Dot wants to climb it again today.
1. Quiet at the top. Somebody was eating the cookies.
1. My diary got wet, so I am writing this from memory.
1. We all had tea and nobody complained.
1. Fitz woke up at the summit and took the credit.

## The rope home (`play/Homecoming.kt`, after the last summit of expedition 8, in a room with a home)

| Where | Words |
|---|---|
| Under the rope's end at the summit | Carry the rope home. |

## Hint cards

No words (`ui/HintArt.kt`).

## Checked, and left over

- No Chinese can show: `Kit.chinese` is held false. The kit still carries Chinese strings beside the English ones
  (`kit/Host.kt`), which no player meets.
- `ui/ResultText.kt` (the first slice's card words, with a dash sign and meters with decimals) has no caller. Deleting
  the file and `ResultTextTest.kt` is the owner's decision.
- "Restart" on the bar and in the menu goes back to the camp. "Climb again", on a card and in the diary, climbs the same
  mountain again.
