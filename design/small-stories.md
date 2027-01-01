# Small stories: choosing with the rope

Proposal, 2026-12-25. Nothing here is built or run. Rests on `wildermyth-depth.md` 5 and 7, `story.md`, `lore.md`. Expeditions 1 to 8 stay fixed.

## A. How a rope chooses

All six stand on a ledge with two ledges above it, one to each side. Two climbers step to the rim and each **throws something of their own** across. It lands on the ledge they want. Each leans that way and looks from the ledge to the player. The throw says who, where and what.

- While a rope is pulled toward a ledge, its thrower hops and the other's arms sink.
- Once it is tied, all six go there and the scene plays around the thing thrown.
- The other thrower pulls their thing back on a thread.
- From either ledge one more rope reaches the flag.

**It counts** when that flag is planted, by the ledge they came through, and only if the mountain is won. The climbers set out as soon as a rope hangs, and a rope that somebody has stepped on stays, so in practice the choice is final at once (seen in the tests, 2026-12-25).

| The player | What happens |
|---|---|
| ties both | the ledge from which they reach the flag counts. If the coil cannot pay for both and the way on, today's rule lets a rope glow and come off |
| ties neither (a peg, the palm) | both shrug and pull their things back; the story may come again |
| loses the mountain | nothing counts; the story may come again |
| waits | after about 20 s both throw once more; no ghost hand |

### In words

Somebody can play a whole story without noticing that it is one. So a story now says what it is:

- Its name and what is wrong, under the camp, for 7 s as the first scene begins: "Two Left: Evan lost a mitten."
- At the fork each ledge has a name over it, rimmed in that climber's color, until a rope is tied: "Cora's way", "Evan's way".
- One question under the ledge before the fork: "Knit one, or take the spare?" It goes when a rope is taken in the hand, or after 12 s.
- The summit card says whose way it was: "You took Evan's way."
- The stories come one after the other: Two Left, The Strap, The Page, In Front, The Knot. The next mountain with two ways tells the first one that is still untold (`Lives.due`).
- Once one has been told, the diary has a button such as "Play Two Left again": on the pages of the two it is about, and on the first page for the latest one told. It begins a new Free Climb on one of six mountains that are sure to have the two ways (`Free.STORY`), and the new ending replaces the old one.

What all stories share is in `figure/Story.kt`; a new one adds its scenes, its two things to throw, and what stays. Code for the words: `play/Telling.kt`. No line or name stands behind the mountain (`play/Clear.kt`). The lines stand under or beside the ledge and cover neither the climbers there nor a ring (`CardSpot.caption`).

### Today's code

- **No mountain offers a choice on purpose.** `Free.kt` builds one chain, and each `Leg` has one `way`. Decoys are snow, which takes no rope, or rock from which the last flag is too steep.
- **A second way can arise by chance.** `Check` refuses unlisted ways with *fewer* ropes. Ways with as many are neither refused nor counted. How often they occur is unknown.
- **The rules can follow either way:** `Trek` searches all ledges and gathers the party at the end of the newest useful rope.
- **The hint takes sides.** After 8 s (5 s at night, sooner after failed tries) the ghost hand shows the next hop of `way`; after a refused rope `mark` lights that ledge. Both must stay off at a fork.

### What the maker must guarantee

One **fork leg**, when a story asks for it:

1. Start S, side ledges L and R, goal G. S-L-G and S-R-G are two ropes each, within 0.9 of the climbing limit. S-G is too steep.
2. The ways differ by at most 10% in rope and steepness. The coil is the **longer** way times the stage's slack.
3. L and R are rock, 20 cm and 11 degrees apart, in view. None of the four ropes cross in the picture.
4. The second way goes into `Page.pays`, so `Check` tests its slope, rope and clearance. Crossings, buried ropes and hidden ledges are tested for the main way only: extend them.
5. It is never the first leg, since the camp stands far to one side. Every stage has an ordinary leg to spare.
6. No Palm, Ice or Night at first: the palm can pass the fork, ice gives ropes back, the dark hides the throw.

Point 6 cannot be left to luck. By the draw of ideas, by day, a mountain has neither Palm nor Ice in 6 of 10 cases at stages 1 and 2, 3 of 10 at 3 and 4, 1 of 10 at 5 to 7, and never from 8 on.
If no fork is found in time, the story waits. The proven mountains need some with forks.

**Not confirmed:** whether such a diamond fits often enough; which of two ropes glows first; how the simulated players act at a fork; who sets out first. No story depends on the last.

## B. Six small stories

Each has a hint at the camp (3 s), the throw, a scene with its key moment within 2 s, and a picture on top. In the tables the lead's ledge comes first.

**1. Ada: The Page.** With Fitz. She wants to finish her page; he wants her to drink her tea hot.
Camp: Ada writes. Fitz holds out a tin. She does not look up. Throw: pencil, tin.

| | Ada's ledge | Fitz's ledge |
|---|---|---|
| Scene | She writes, counts heads, writes. Fitz drinks her tea | He sets the tin on the open book. She sits down with him |
| Top | A full page held up, an empty tin beside it | An empty page with a round stain |
| Diary | Wrote it all down. The tea was cold, I hear. | Nothing written. There is a ring on the page. |
| Stays | a pencil in her hood | a tea ring on the diary's cover |

In the Alps all six also sign the summit book in its tin, on both ways. (Not built.)

Built 2026-12-30 (`figure/ThePage.kt`). In words: "The Page: Ada isn't done." and "Finish it, or have tea?" The diary with the ring hangs at her side, and its cover shows it when she writes. On her portrait it is under her arm; on Fitz's page the ring is on the paper.
Where a load is hauled up, its basket stands in the camp and hid Ada while she wrote. The two now take the nearest places where the player sees both, and the others stay out of the way (`Story.spots`). The Strap and Two Left do not use it yet.

**2. Bram: The Strap.** With Dot. He wants to mend it and carry on; she wants to carry some.
Camp: The strap breaks. A turquoise bedroll falls out. He stuffs it back. Dot saw it. Throw: needle, empty sack.

| | Bram's ledge | Dot's ledge |
|---|---|---|
| Scene | He sews, lifts the pack, sways, stands | He hands her something tiny. She holds out her arms until she gets the bedroll |
| Top | He sits down in front of everybody | She sits on the bedroll. His hands have nothing to do |
| Diary | Bram mended the strap. It holds. So does he. | Dot has the bedroll. From behind she is a bedroll. |
| Stays | a wide strap across his chest | the turquoise roll on Dot's back |

Built 2026-12-29 (`figure/Strap.kt`). The tiny thing he hands her is a spoon. In words: "The Strap: Bram's snapped." and "Mend it, or let Dot help?"

**3. Cora: Two Left.** With Evan, who has lost his right mitten. She wants to knit one; he wants to take the spare.
Camp: Evan hides his hand. Cora walks round him to see it. It goes on while a rope is in the hand; a player who is too quick for it sees it on the ledge before the fork, until a rope is pulled there. Throw: yellow wool, a spare left mitten.

| | Cora's ledge | Evan's ledge |
|---|---|---|
| Scene | She holds his hand against the wool. He nods. She knits | He puts the left mitten on his right hand |
| Top | Thumb up, where a thumb should be | Thumb up. It points down. Cora turns his arm over |
| Diary | Cora asked first, then knitted. It fits. | Two left mittens. Evan says it is warmer. |
| Stays | one yellow mitten | a thumb on the wrong side |

**4. Dot: In Front.** With Evan. She wants nobody before her; he wants her to have a light.
Camp: Dot stands in front of the row. The row walks round her. Throw: snowball, lamp.

| | Dot's ledge | Evan's ledge |
|---|---|---|
| Scene | She stands alone at the rim, looks back once, then does not | She holds the lamp up. The others line up behind it |
| Top | Arms out, her back to everybody | She lights each face in turn |
| Diary | Dot went to the edge alone. She liked it there. | Dot has the lamp. We go where she points it. |
| Stays | she waits at the front rim of ledges | a small lamp on her coat |

Built 2026-12-31 (`figure/InFront.kt`). In the camp the row does not walk round her: Evan alone stands behind her, holds the lamp out on one side and then on the other, and she bars his way each time. She has no pack, so the lamp is on her coat. In words: "In Front: Dot goes first." and "Alone, or with a light?" On her portrait she is nearer than two others, or has the lamp. Dot and Evan are each in two stories now; a page tells and plays the latest one, and Two Left is still played again from Cora's page.

**5. Evan: The Knot.** With Ada. He wants everybody to know his knot; she wants to go on while there is light.
Camp: Evan pulls at one rope twice. Ada points at the sky. Throw: a short rope, the map.

| | Evan's ledge | Ada's ledge |
|---|---|---|
| Scene | All tie. Bram's falls apart; Evan ties it with him | No time to test. He pushes his goggles up and looks down |
| Top | Six short ropes, six knots | He looks over the edge and stays standing |
| Diary | We can all tie Evan's knot now. Even Bram. | Evan crossed with his eyes open. He says it is high. |
| Stays | a small gray knot on every pack | he crosses with his goggles up |

Built 2027-01-01 (`figure/TheKnot.kt`). The ropes they practice with are gray and white, because orange ropes are the ones the player uses. The knot that stays is on the front of the coat and not on the pack: whoever waits faces the player, and Dot has no pack. Evan pulls his goggles down over his eyes on every rope now, so that it shows when he no longer does; after Ada's way he walks with his arms out and is not afraid on a zip line. In words: "The Knot: Evan pulls it twice." and "Learn his knot, or go on?" Evan's page tells this story whichever way was taken, and plays it; In Front is played again from Dot's page.

**6. Fitz: The Watch.** With Cora. He wants to keep watch as always; she wants him to sleep.
Camp: Fitz pours tea beside the tin. Cora moves the tin. Throw: lantern, rolled blanket.

| | Fitz's ledge | Cora's ledge |
|---|---|---|
| Scene | He holds up the light. His head sinks and comes up | She takes the lantern. He is asleep before he sits |
| Top | He pours for everybody and falls asleep standing | He wakes and has to be told it is the top |
| Diary | Fitz kept watch. Nobody took anything. He was thorough. | Fitz slept. Cora kept the light. Nothing happened, she says. |
| Stays | the lantern on his pack | the lantern on Cora's pack; their bond +1 |

**Exists:** `Diary`, `Count`, `Tea`, `Sit`, `Knit`, `Show`, `Goggles`, `Peep`, `Nap`, `Lamp`, `Shrug`, `Fling`, `Reach`; pencil, book, tin, map, strand, snowball, mitten. Whether they read as meant has to be seen.
**New:** sack, wool, bedroll (in plain cloth the blanket), yellow right mitten, pack lantern, strap; poses for sewing and for a head sinking over a lantern; one throw from ledge to ledge with a thread, shared by all (`Tales.toss` throws only the cap, from head to head).

## C. Seven arcs, four steps

**1** is how they are after expedition 8. **2** comes with a real event. **3** is the choice in their small story; its page line is that story's diary line, and what stays is what is seen. **4** comes two won mountains later, with its event. Step 3 decides which end: **a** the lead's ledge, **b** the other.
All behavior shows on any Free Climb mountain while they wait.

| | Step and event | Seen | Page line |
|---|---|---|---|
| **Ada** | 1 | counts six, looks for a seventh | Counts us. Gets six. Counts again. |
| | 2 somebody falls | writes at once | Writes down who fell. We all saw who fell. |
| | 4a nobody falls | shows the page to the one it is about | Reads it to us first. Takes some out. |
| | 4b the same | counts once, sits down with them | Tore out a page. Would not say which. |
| **Bram** | 1 | sits when nobody looks | Carries everything. Says it is nothing. |
| | 2 a basket is hauled | pack hangs to one side | The pack leans. So does Bram. |
| | 4a he plants a flag | sits openly; others lean on his pack | Bigger pack. We sit on it at lunch. |
| | 4b Dot plants one | hands things round | Everybody carries something. He checks it twice. |
| **Cora** | 1 | knits with her back turned | Knits. Will not say for whom. |
| | 2 Hob shows two left mittens at camp | compares hands | Hob told her about the mittens. After a year. |
| | 4a somebody is caught | measures a hand before knitting | Knitted Hob a right one. He wears three. |
| | 4b the same | every climber has one odd thumb | We all have two left ones now. |
| **Dot** | 1 | runs ahead, stops, looks back | Wants to go first. Has said so. |
| | 2 a night mountain | stands beside Bram | It was dark. She counted Bram several times. |
| | 4a she plants a flag | by day, no look back | First by day. At night we take turns. |
| | 4b a night mountain | lights the way for the others | First at night. By day she lets us win. |
| **Evan** | 1 | tests ropes twice, goggles down | Tests the rope. Tests it again. |
| | 2 he slips | tests three times | Three times now. The rope has done nothing. |
| | 4a nobody slips | watches others tie, nods | Lets us tie. Looks away while we do. |
| | 4b he crosses in wind | stops in mid-rope to look | Stops halfway to look. We wait. |
| **Fitz** | 1 | looks back often, naps by day | Sleeps by day. Says he does not. |
| | 2 he falls or is caught | starts up out of naps | Woke up in midair. Asked who was on watch. |
| | 4a a night mountain | sits back to back with a friend | Keeps watch with somebody now. They talk. |
| | 4b the same | awake by day, looks ahead | Sleeps at night. The tea is better. |
| **Hob** | 1 | at camp, pats his pockets | Has the tea ready. Looks for the kettle. |
| | 2 three won mountains | waves after them, too late | The kettle came with us. He did not. |
| | 4a a won mountain | hands over the kettle at camp | Bram carries the kettle. Hob reminds him. |
| | 4b the same | pours tea from a tin | Makes tea without it. It drips less. |

**Hob's step 3** needs a seventh story, not written yet. He stays at the camp, so two others speak for him: one throws the kettle's lid (carry it for him), one his mug (let him manage).

## D. Changes to `story.md` 5, 6 and 8

| Where | Change |
|---|---|
| Rhythm | two small stories before the first thread; later one on the quiet mountain after each thread. A `Lark` plays if there is no fork |
| Pool | a lead at step 2, each story told once. The first two stories need only step 1 and skip 2. Any other step moves on after four wins without its event |
| Fork | asked for when the next mountain is ordered, during the climb before. The seed alone no longer names a mountain; `fork` belongs to the order |
| Saved | `arcs` (step), `ways` (0 open, 1 lead, 2 other), `since` (wins since step 3): 7 digits each. `keeps` takes the things from B |
| Thread A, beat 2 | Cora throws wool, the Lead points to where the scarf hangs. Wool: a second, shorter scarf as well. Scarf: as written |
| Thread B, beat 2 | each throws a half of the map. The one not followed offers a hand first in beat 3 |
| Thread C, beat 2 | the Lead throws a pancake: as written. The Doubter throws a snowball: they turn their backs, and the pancake is gone |
| No fork found | threads play as in `story.md` 8, without a choice |
| Second journey | `ways` decides what an elder is known for and what a child inherits |

## E. What to build first

**Built on 2026-12-25:** all four steps. Code: `figure/TwoLeft.kt`, `play/Lives.kt` (`ways`), `ui/CardData.kt` (`storyLine`, `storyStamp`). Pictures of both ways: `production/qa/evidence/two-left/`. Whether a player notices the choice is still to be asked on the headset.

About one day of agent work, as the brief sets it:

1. **On the PC:** a fork leg behind a switch, the checks for the second way, and a count of forks over 500 seeds per stage. **Under half: stop,** and place forks by hand on a few proven mountains.
2. No ghost hand and no lit ledge while a fork is open.
3. The throw, the hop, the sinking arms.
4. **Two Left**, both ways, with its lines, its mitten and `ways` saved. It has the clearest picture.

Leave out arcs, the other stories, threads, the Alps.

**Biggest risk:** the player never notices that they chose. On the headset, ask afterwards whose way it was. If two of three cannot say, make the throw larger and slower before writing more. A quick player may miss the throw; then the scene on the ledge has to be enough.

## Alps

Only the summit book is used: [Bergwelten](https://www.bergwelten.com/a/vom-sinn-und-unsinn-des-gipfelbuchs), [German Alpine Club](https://www.alpenverein.de/artikel/tradition-und-rituale-1_27a3a587-1feb-474b-bfff-ad30eb7e6e58). I read search summaries, not the pages, and found nothing on Switzerland in particular. Hut shoes are left out: `story.md` 11 lists them with the Swiss things, and I found them only for German Alpine Club huts.
