# Every word the player can meet

English only. "Longest" is the longest form the string can take. Kept by the cards lane; a new string goes in here.
Voice: short, plain, understated; Ada writes "we" or "I"; metric units; British spelling; no dashes; capitals only for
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
| Heading, Free Climb | MOUNTAIN 3 | MOUNTAIN 999 |
| Heading, lost | THE LIGHT IS GONE; THE STORM WINS TODAY | THE STORM WINS TODAY |
| Lost, under the heading | Everyone is safe at camp. The flag can wait. | |
| | Everyone is safe in the tent. We go again. | |
| Signature | Ada | |
| The climb's one line (`ui/Tally.kt`), only when all are up | You caught Dot {end}.; Two good catches {end}.; Evan fell {end}. Be ready.; Two gusts, nobody slipped {end}.; Cora rode your hand {end}.; You hauled the basket all the way. (7th); You hauled the basket in a storm. (8th); Not one wasted rope {end}.; Not a centimetre spare {end}.; Five ropes tied {end}.; Six at the flag {end}. {end}: at dawn, on the way down, at dusk, on the ridge, in the dark, on the ice, before nightfall, in the storm, on mountain 3 | Three gusts, nobody slipped on the way down. |
| Not all up | Still below: ...; At the top: ...; Nobody reached the top. | At the top: Ada, Bram and Cora. |
| The eighth | Thank you for the ropes. / Hob is coming home. | |
| Free Climb height | 61 metres up. Your first. / Your highest yet. / Level with your highest. / Your highest is 68. | 100 metres up. Level with your highest. |
| Buttons | Next expedition; Next mountain; Free Climb; Climb again; Try again | Next expedition |

## Ada's diary (`ui/Panels.kt`, names and lines from `levels/Pages.kt`)

| Where | Words |
|---|---|
| Heading | ADA'S DIARY |
| Before the first | Nothing in the diary yet. |
| Buttons | Climb again; Close; Free Climb |
| Under Free Climb | Highest 61 m. / Highest 61 m. 5 in a row. / Free Climb · Best 5 (a record kept from before heights) |

| # | Name | Diary line (journal and result card) |
|---|---|---|
| 1 | First Rope | Hob left before breakfast. He dropped a mitten. We follow. |
| 2 | The Long Way Down | His campfire is cold. He never even finished his tea. |
| 3 | A Helping Hand | His other mitten. His hands will be freezing. Best hurry. |
| 4 | The Windy Ridge | His rope, cut. Something has gone wrong. Nobody said so. |
| 5 | The Night Climb | His lantern, still lit. He is out there in the dark. |
| 6 | The Icefall | Half of Hob's ski. We did not say much. |
| 7 | The Heavy Load | Warm fire. Fitz hurt his foot and rode in the basket. |
| 8 | The Seventh Climber | Found Hob. Very sorry about the ski. Seven for tea. |

Names used in cards: Ada, Bram, Cora, Dot, Evan, Fitz, Hob.

## Free Climb, Ada's lines (`ui/CardData.kt`, taken in this order)

1. Bram made pancakes at the top. One got away.
1. Cora knitted the whole way. It is a very long scarf now.
1. Dot threw the first snowball. Nobody has owned up to more.
1. Evan looked over the edge. He would rather not have.
1. Fitz had tea ready. Then Fitz had a nap.
1. I wrote this sitting on Bram. He said it was fine.
1. Good ledges. Fitz slept on two of them.
1. Evan says he saw the sea. We let him have it.
1. Dot did the last bit upside down.
1. Bram carried the pan. We did not ask why.
1. Cora says one of us needs a new hat. She means Evan.
1. Nobody fell off. Dot tried a small one for practice.
1. The flag is up. My axe is somewhere lower down.
1. Fitz poured six cups. Five of us were quick enough.
1. Cold at the top. Cora had spare mittens. Just the one pair.
1. Evan wore his goggles for the view. They were fogged.
1. Bram sat on his pack and would not get off it.
1. Dot built a little climber from snow. It ties better knots.
1. Cora did a turn on the summit. Then another, to be sure.
1. We all agreed it was higher than it looked. Except Fitz.
1. I counted six going up and six at the top. A good day.
1. Fitz asked if we were there yet. We were.
1. Bram tossed a pancake to the next peak. Nearly.
1. Evan held the rope and looked brave for almost a minute.
1. Cora has named the mountain. It is called Dennis.
1. Dot wants to go again. The rest want to sit down.
1. Quiet at the top. Somebody was eating the biscuits.
1. My diary got wet. Today was probably very good.
1. Six mugs, one kettle, no complaints worth writing down.
1. Fitz woke up at the summit and took the credit.

## Hint cards

No words (`ui/HintArt.kt`).

## Checked, and left over

- No Chinese can show: `Kit.chinese` is held false. The kit still carries Chinese strings beside the English ones
  (`kit/Host.kt`), which no player meets.
- `ui/ResultText.kt` (the first slice's card words, with a dash sign and metres with decimals) has no caller. Deleting
  the file and `ResultTextTest.kt` is the owner's decision.
- "Restart" on the bar and in the menu goes back to the camp. "Climb again", on a card and in the diary, climbs the same
  mountain again.
