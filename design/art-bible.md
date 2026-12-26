# Small Expedition: art bible

Art director, 2026-12-24. Direction: **a 1930s alpine poster, cut from card and stood on your table.** Flat colour in few steps,
big clear shapes, one warm accent on cool rock. The brief and `docs/architecture/full-game.md` win over this file on rules and size.
Numbers are proposals to build from; none has been seen on the headset. Tones are **linear** multipliers of a paint's linear colour
(`Paint.r/g/b`); hex values are sRGB, rounded. Frame: +y up, +z to the player, +x to the player's right.

**The order of looking, in every picture:** 1 the rope in the hand and where it may go, 2 the climbers, 3 the flag, 4 the way up
(ledges), 5 rock, 6 everything else. If a lower thing is seen before a higher one, tone the lower one down.

## 1. Rock and snow

*For: `terrain/` (shape, paint index, band), `view/` (upload, tint).*

### Shapes, large to small

| Shape | Size | Rule |
|---|---|---|
| Mass | 1 main peak, 1 or 2 lower shoulders | The main peak stands off the middle, 0.10 to 0.18 m left or right. Outline steep one side (65 to 80 degrees), longer on the other (45 to 60). Never a cone |
| Buttress | 8 to 16 cm wide, 15 to 35 cm high, 3 to 6 cm proud | 3 to 5 on the front. Upright ribs whose edge splits light from shade: this makes the poster look |
| Plane | 6 to 14 cm | Each buttress has 2 to 4 planes a side. Neighbours turn by 25 degrees or more, or are made one plane |
| Facet | 2.5 to 5 cm; never under 1 cm on bare rock | Jitter corners by at most 6 mm, so a plane still reads as one. Flat normals, no smoothing |
| Crack | 4 to 9 mm wide, 6 to 10 mm deep, 8 to 25 cm long | 4 to 7 on the front, near upright, one or two bends. Inside: always the `deep` band. They lead the eye from ledge to ledge |
| Overhang | juts 2 to 5 cm | 1 or 2 per mountain, never above a ledge that a hand must reach. Underside `deep` |
| Cornice | 10 to 20 cm long, hangs 1.5 to 3 cm, 1.2 cm thick | Main ridge only, all to one side: the lee side, +x |
| Icicle | 1 to 4 cm long, 3 to 6 mm at the root, 4 sides | Groups of 3 to 5, unequal, under cornices and overhangs. None within 5 cm of a ledge's front rim: they would look like ropes |

Budget to try: 6,000 quads for the whole massif, uploaded once. Detail belongs on the front half; the back is planes only.

### Which paint goes where

By the facet's normal (`n.y`) and its height `h` (0 foot, 1 top of the mountain):

| Facing | Paint |
|---|---|
| `n.y` 0.72 or more | SNOW |
| `n.y` 0.45 to 0.72 | SNOW where `h` > 0.55, else STONE |
| `n.y` -0.30 to 0.45 | STONE |
| `n.y` under -0.30 | STONE, always the `deep` band |
| Inside a crack | STONE, `deep` |
| Ice ledge and icicles | ICE |

Above `h` 0.8 snow should cover about half of what is seen from the front; below `h` 0.3 at most a fifth, ledges not counted.
Snow is a slab, not a colour on rock: 4 mm thick at its edge, 8 to 12 mm in hollows, and it overhangs the rock by 2 to 3 mm.

### A ledge, told from a wall at a glance

It must read from above (you see its top) and from below (you see only its front). Five parts:

1. **Top:** SNOW, flat, 12 x 8 cm. Always the `light` band whatever its facing or the sky: the brightest flat thing near it.
2. **Lip:** the snow's front edge, 7 mm high, SNOW `mid`, in 5 to 7 straight pieces. This is what is seen from below.
3. **Shadow line:** right under the lip the rock is cut back 5 mm for a height of 6 mm, in `deep`. Bright over dark is the sign for
   "you can stand here". **No other shape on the mountain has it.**
4. **Bracket:** under that, the rock swells out 2 to 4 cm and runs down into the face over 5 to 9 cm. No plate, no saucer.
5. **Back wall:** the rock behind stands up at least 5 cm, STONE `mid` or darker, so that climbers show against rock, not sky or room.

A trodden patch, 6 x 3.5 cm, SNOW `mid`, lies round the tie ring. Snow that is not a ledge must slope 25 degrees or more, or be
narrower than 3 cm, so that no false ledge is offered. An ice ledge has no snow and no trodden patch: ICE top, 10 mm ICE lip, the
same shadow line. A peg ledge is a small version, 7 x 5 cm, with a plain brass bracket instead of the rock one.

### The foot

- **On a table (`Base.Top`):** no plinth and no straight edge. Rock comes down in 5 to 9 uneven toes; between them snow tongues run
  out 3 to 8 cm and thin to 1 mm. Then 8 to 14 loose stones, 5 to 14 mm, and 3 or 4 snow scraps up to 6 cm beyond. Everything stays
  above y = 0. No drawn shadow.
- **At a wall (`Base.Wall`):** the back is cut flat 2 mm in front of the wall. At both sides 4 to 6 flat slabs, 6 to 12 mm thick and
  4 to 10 cm long, climb the wall away from the massif, each smaller than the last, each with a snow edge on top. They tell that the
  wall itself turned to rock. The foot on the floor or table is as above.
- **On cloud (`Base.Cloud`):** 9 to 13 fat lobes, 10 to 22 cm wide and 6 to 9 cm high, in two rows, reaching 8 to 12 cm past the rock.
  8-sided and rounded where rock is angular. SNOW: tops `light`, sides `mid`, a flat underside `shade`. The rock sinks 3 cm into it.
  Two loose cloudlets, 6 to 9 cm, stand off to one side. It must look chosen, like a cloud on a poster, not like a missing table.

### Pines

Three stacked 6-sided cones on a WOOD trunk, 25 to 55 mm high, 14 to 24 mm wide; PINE x 0.30 (about `#115B34`), a SNOW cap on the top
cone and on one side of the others. 10 to 18, in groups of 3 and 5 and one alone, all below `h` 0.25. The dark tone keeps them clear of
Evan's bright green. None within 4 cm of a ledge's front or on the line between two ledges of the way.

## 2. Palette

*For: `view/Paint.kt`; `ui/Poster.kt` follows it.* Twelve stay as they are, three are added, one place is left free.

| Paint | Hex | Use, and nothing else |
|---|---|---|
| RED | `#D62B1F` | **"There":** pennants, Ada, Hob's knitting, the paper's one rule. With SNOW bars: too steep |
| BLUE | `#1F6FC0` | Bram; far peaks on paper |
| YELLOW | `#FFC914` | **"Yes, here":** what may be tied to; lamp light; Cora; the sun |
| PLUM | `#8A4FB0` | Dot |
| PINE | `#1E9E5A` | Evan; x 0.30 for trees |
| ROSE | `#F0629A` | Fitz; cheeks |
| ROPE | `#FF7A00` | **Rope only.** No other orange thing on the mountain |
| STONE | `#5E7487` | Rock, trousers |
| SNOW | `#F8FAFB` | Snow, cloud, fur, chalk, wind, bars |
| CANVAS | `#F0E2BF` | Tent, paper, faces, bedrolls |
| BRASS | `#B58A2C` | Tie rings, pegs, pulley, lantern frame, pole tops |
| INK | `#152F4A` | Boots, packs, eyes, mittens, lettering, edges |
| **ICE** (new) | `#9ED9E8` | Ice ledges, icicles. Snow and ice behave differently, so they may not share a colour |
| **FELT** (new) | `#8C9296` | Hob's parka, ash of the campfire. A neutral grey, so that he is not rock |
| **WOOD** (new) | `#9A5B34` | The carved hand, skis, pine trunks, basket, axe shafts |

Add the three at the end of the enum. `parkas` gains FELT as number 6. Do not fill the sixteenth place without a reason from a picture.

### Contrast that must hold in any room

The room may be white, black, wood or green, so nothing may lean on it: **each important thing carries its own light and dark.** Ratios
are of luminance between neighbours, computed from the paints at full light; check them on a capture, since drawn shading lowers them.

| Thing | Its own pair | Against rock | Against snow |
|---|---|---|---|
| Rope | ROPE beside ROPE x **0.01** in every second piece, unshaded (`Cords.DARK`; x 0.35 measured only 1.5:1 on sunlit rock) | the better strand 3:1 on every band | dark strand 3:1 or more |
| Pennant | RED with a 3 mm SNOW band along the pole edge, INK pole | the band 5:1 | RED 4.5:1 |
| Climber | parka, SNOW fur, INK pack, mittens and boots | fur 5:1 | INK 10:1; yellow alone is only 1.5:1 |
| Place to tie | YELLOW with an INK edge | YELLOW 5:1 | INK 10:1 |
| Too steep | RED and SNOW bars, a pattern as well as a colour | bars 5:1 | RED 4.5:1 |
| Mountain | SNOW ridge over dark STONE | | in a white room the rock makes the outline, in a dark one the snow |

Red against green and rose against grey can fail for colour-blind players, so no message is given by hue alone: steep has bars, a tie
place has a ring, climbers have silhouettes (section 4).

**First check for whoever uses these:** draw all fifteen as 2 cm squares, unshaded, and capture them. In the pictures so far red looks
deeper than its hex. If one is more than about 10 % off, correct the conversion in `Paint.kt`, not the single colour.

## 3. The light of each expedition

*For: `view/` (tint tables, sun, night card), `terrain/` (bands).* The light is painted on the mountain. **The real room is never
darkened, dimmed or tinted.** Colours are opaque; nothing glows, since added light draws nothing over a lit room.

**Four flat bands, no smooth shading.** For each facet, with `d = n · L` (L below, in the mountain's frame):
`light` d >= 0.60 · `mid` 0.20 to 0.60 · `shade` -0.50 to 0.20 · `deep` under -0.50, cracks, shadow lines, undersides.
Ledge tops are always `light`. Colour of a facet = paint x tone below. The neighbours of a buttress edge should differ by one band or more:
if they do not, turn the plane a little. Best stored per vertex as paint + band, so that one massif takes any sky.

| Sky | L (x, y, z) | Expeditions, proposed (the `Level` decides) |
|---|---|---|
| Dawn | 0.80, 0.35, 0.49 (low, from the right) | 1, 7 |
| Noon | 0.45, 0.74, 0.50 | 2, 3 |
| Dusk | -0.80, 0.35, 0.49 (low, from the left) | 4, 6 |
| Night | -0.35, 0.85, 0.40 (moon) | 5 |
| Storm | 0.00, 0.95, 0.31 (flat, from above) | 8 |

**Rock, pines, wood, brass and all else baked** (red, green, blue; in brackets what STONE becomes):

| Sky | light | mid | shade | deep |
|---|---|---|---|---|
| Dawn | 1.60 0.70 0.55 (`#746367`) | 0.66 0.46 0.50 (`#4E5263`) | 0.30 0.26 0.36 (`#363F55`) | 0.15 0.13 0.20 (`#282E41`) |
| Noon | 0.84 0.80 0.78 (`#576979`) | 0.50 0.50 0.52 (`#455564`) | 0.25 0.28 0.33 (`#324152`) | 0.12 0.14 0.18 (`#242F3E`) |
| Dusk | 1.75 0.62 0.42 (`#795D5B`) | 0.62 0.40 0.50 (`#4C4C63`) | 0.26 0.21 0.36 (`#333955`) | 0.12 0.10 0.20 (`#242941`) |
| Night | 0.22 0.30 0.50 (`#2F4363`) | 0.11 0.15 0.28 (`#22314C`) | 0.06 0.08 0.17 (`#1A253C`) | 0.035 0.045 0.10 (`#141C2F`) |
| Storm | 0.56 0.58 0.58 (`#485B69`) | 0.38 0.41 0.43 (`#3D4D5C`) | 0.24 0.27 0.30 (`#31404E`) | 0.14 0.16 0.19 (`#26323F`) |

**SNOW, ICE and cloud** (in brackets what SNOW becomes; `deep` = shade x 0.6):

| Sky | light | mid | shade |
|---|---|---|---|
| Dawn | 1.00 0.86 0.82 (`#F8E9E5`) | 0.86 0.62 0.70 (`#E8C9D5`) | 0.42 0.42 0.66 (`#A7A9D0`) |
| Noon | 1.00 1.00 1.00 (`#F8FAFB`) | 0.62 0.72 0.86 (`#C8D7EA`) | 0.32 0.43 0.62 (`#94AACA`) |
| Dusk | 1.00 0.74 0.55 (`#F8DABF`) | 0.92 0.46 0.40 (`#EFB0A5`) | 0.34 0.28 0.54 (`#988CBE`) |
| Night | 0.30 0.42 0.66 (`#8FA9D0`) | 0.16 0.24 0.44 (`#6C83AD`) | 0.07 0.11 0.24 (`#4A5C83`) |
| Storm | 0.80 0.84 0.87 (`#E0E7EC`) | 0.56 0.62 0.67 (`#BEC9D1`) | 0.36 0.42 0.48 (`#9CA9B4`) |

**Figures, tent and props that move** keep the pen's own shading and take one tint: dawn 1 .94 .92 · noon 1 1 1 · dusk 1 .90 .84 ·
storm .88 .92 .95 · night .50 .58 .80 outside the lantern's light, 1 1 1 inside. **Rope, pennants, tie rings and cues are never
tinted**, in any sky. The pen lets a face turned from the light fall to 0.08, almost black: ask the `kit/` owner for a floor that can be
set, and use 0.35 for figures, rope and pennants.

**Clock of day:** the paper sun stays (YELLOW, then ROPE, then RED: the one other use of ROPE), 14 cm across, 10 to 20 cm above and
behind the ridge, on the side L comes from. The mountain does not change sky during an expedition.

### Night carries its own dark

1. **The night card.** A flat cut-out in INK x 0.45, unshaded and opaque, stands upright behind the massif (z = -0.27 m; at a wall 1 cm in
   front of it). Its edge follows the mountain's outline, 9 cm outside it, in 9 to 12 soft scallops; it is open at the foot. So the
   mountain has a piece of night behind it in the brightest room, and the room keeps its own light. A stage flat, honest from the side.
2. **On the card:** 14 four-pointed SNOW stars, 5 to 11 mm, and a CANVAS crescent moon, 6 cm, upper left. No twinkling: two or three
   stars turn 10 degrees now and then.
3. **The mountain in night tones** (above). Against the card its snow still draws the ridge.
4. **The lantern's pool is a change of colour, not of light.** Within 7 cm of the lit point (3D distance) rock and snow take the *lamp
   tones*: noon tones x (1.10, 0.92, 0.62). From 7 to 10 cm they mix back to night, per vertex. Draw only those facets again in the
   moving mesh, 0.6 mm out along their normals; the massif stays as uploaded. Split facets over 3 cm there, or the pool gets corners.
5. **The lamp itself:** YELLOW glass, unshaded, with eight paper rays (as `Props.lantern` has), rays 1.5 times longer than now.
   Where the look falls on nothing, the pool stays on the nearest rock; it never vanishes.

**Storm:** five flat clouds, 12 to 20 cm, STONE x 0.5 with a SNOW `shade` lower edge, hang round the top third, two in front of it and
never over a ledge of the current stretch. Snow scraps blow in one direction; one flat paper lightning in YELLOW, at most every 20 s and
for 0.25 s, never over the whole view.

## 4. The seven climbers

*For: `view/Puppet.kt`, models lane.* At 0.7 m a 3 cm climber is about 2.5 degrees, 50 to 60 pixels: head 26, a mitten 7, an eye 4.
**Tell them apart by outline first, colour second, face third.** Most of the time they climb away from the player, so each has its own back.

Shared build (mm, for a height of 30): head with hood 15 wide and 15 high, half the figure; body 11 wide at the hem, 9 high; legs 5;
boots 4.4 wide, 6.6 long; mittens 4.1; arm reach 12. No neck, no fingers, no nose. SNOW fur ring 1.4 mm round the face. A 1.5 mm INK band at
the parka's hem, INK mittens and boots: these hold Cora and Fitz on snow. Nothing thinner than 1.2 mm.

| # | Name | Outline | Back | Colour and stance |
|---|---|---|---|---|
| 0 | **Ada** | tall straight hood, chin up | ice axe slantwise, sticking out 5 mm at both ends | RED; one fist on the hip, points with the whole arm |
| 1 | **Bram** | widest: x 1.08 high, x 1.25 wide | pack higher than his shoulders, CANVAS roll across the top wider than his head, BRASS pan | BLUE; leans forward, slow |
| 2 | **Cora** | SNOW bobble 5 mm, scarf end 12 mm flying out to one side | small round pack, scarf over it | YELLOW, scarf INK and SNOW stripes; arms wide, waves |
| 3 | **Dot** | smallest: x 0.85; **pointed hood**, tip 6 mm, bends as she hops | no pack, a satchel on the hip | PLUM; on her toes, never still |
| 4 | **Evan** | INK goggles on the hood as two bumps, shoulders up | flat pack with a coil of CANVAS cord | PINE; knees bent, holds his straps |
| 5 | **Fitz** | round hood with flaps, 4 mm, out to both sides | BRASS lantern on a WOOD stick, 6 mm above his head | ROSE; sits whenever he can, looks back |
| 6 | **Hob** | **no hood:** RED knitted cap with a slack tip, bare face, long legs (x 1.10 high) | crossed WOOD skis taller than he is, one snapped | FELT; RED scarf, **one RED mitten, the other hand bare**: the lost one is what they find |

**Test:** fill each in black at 60 pixels, seen from behind; a stranger must be able to sort all seven.

**Faces** (CANVAS disc 10 mm, drawn only when turned to the player): eyes INK ovals 1.9 x 2.6 mm, 4.3 mm apart, just above the middle;
cheeks ROSE 1.8 mm. Five faces are enough, changed by size and place only:

| Face | Eyes | Mouth | Lids or brows |
|---|---|---|---|
| calm | as above; blink 0.12 s, every 3 to 5 s, not together | line 1.7 mm | |
| worry | x 1.15, 0.5 mm closer | small oval, 0.5 mm lower | INK strokes 2.2 x 0.6 mm, inner ends up |
| joy | arcs, open below | half disc 3 mm, INK | cheeks x 1.3 |
| fright | x 1.3, round | oval 2.4 x 3 mm | strokes 1 mm higher |
| effort | short flat lines | short wavy line | strokes with inner ends down |

Beyond 0.9 m leave out cheeks and brows. On the palm and in the photograph (section 7) use every part: that is where charm is judged.

## 5. Props, rope, hands

*For: `view/Props.kt`, `view/Live.kt`, `view/Mitts.kt`, models lane; `play/Palms.kt` for the hand's states.*

| Prop | Look |
|---|---|
| Tent | as now, scaled to 0.75 (about 53 mm high), CANVAS with a RED hem. **Folded:** a CANVAS roll, 80 x 30 mm, two ROPE bands, poles showing at one end |
| Pennant | pole 80 mm in INK with a BRASS top, cloth 48 x 26 mm (now 112 and 66 x 38: too big for this mountain). Unplanted: limp, at half height |
| Tie ring | BRASS ring standing up, 12 mm across and 2.5 mm thick, on a plate. Replaces the flat bolt, which cannot be seen at arm's length |
| Coil | as now, 30 mm wide; loops are the meter. Two loops or fewer: the coil bobs once and shows a RED tag |
| Pulley and basket | BRASS wheel 24 mm with an INK hub and one SNOW spoke, so that turning shows; WOOD basket 40 x 30 x 22 mm, INK bands |
| Finds | drawn at **3 times** climber scale on a snow mound: RED mitten 18 mm; campfire of FELT ash and three WOOD sticks, 30 mm; cut ROPE end 35 mm with a frayed SNOW tip; lantern 28 mm, lit |

**Rope:** 4 mm thick, two strands (section 2). Knots 8 mm. Ghost rope 2.6 mm, dashed 2 on, 1 off, half way to SNOW. The line between climbers
1.5 mm. In front of snow and rock alike the rope is the one thing drawn whole: nothing decorative may cross it.

**The player's own hand is outlined, never covered.** A SNOW line 2 mm wide with a 1 mm INK line outside it follows the edge of the fingers
and the palm, facing the eye, only while a hand is within 15 cm of something to grab, or serves as a ledge. On a pinch the thumb and forefinger
part swells to 3 mm and turns YELLOW when it holds a rope. If the outline trembles or lies off the real hand by more than 5 mm, keep just two arcs
at the fingertips. **Palm as a ledge:** the outline closes round the palm and gets a 7 mm SNOW `mid` lip on the side to the mountain: the same
sign as a ledge. Too tilted or too fast: the lip shakes and breaks into dashes, and they sit down.

**The carved wooden hand** (gaze play): a left or right palm, 15 cm long, WOOD in flat gouged planes of 1.5 to 3 cm, bands from the mountain's table;
fingers together and slightly curved, thumb out as a rail; 5 SNOW gouge lines across the palm; a CANVAS cuff with one RED line. It stands on a
WOOD pole, 10 mm. It is a camp tool, friendly and a bit clumsy: not a skeleton, not a glove. The ghost hand that teaches a pinch
stays a SNOW mitten with a RED cuff: it means "do this", the carved hand means "stand here".

## 6. Paper

*For: `ui/Poster.kt`, `ui/Panels.kt`, `kit/ui` theme.* CANVAS with the existing paper gradient; INK lettering; one RED rule. No glass.
1 dp is 0.8 mm (logged on the emulator).

**Type**, at 0.7 m and scale 1. Capitals and headings: `Display`, bold. All else: the kit's text face.

| Use | sp | In the world | Spacing |
|---|---|---|---|
| Title | 44 | 35 mm | 4 |
| Heading | 32 | 26 mm | 3 |
| Diary line | 26 | 21 mm | 0 |
| Button | 26 | 21 mm | 1 (BEGIN: 6) |
| Body | 22 | 18 mm | 0 |
| Label, **the smallest allowed** | 18 | 14.4 mm, 1.2 degrees | 0.5 |

**What counts is size after scale and distance.** `effective = sp x scale x 0.7 / distance`, never under 18. The result card is now shown at
scale 0.8, about 0.88 m away, so its 18 sp names come out near 11: show it at scale 1 within 0.75 m.

**Grid:** 8 dp. Outer margin 32, gap between groups 24, within a group 8. Corners 12 dp, not 26: a printed card. Buttons at least 72 dp high (58 mm),
16 apart, and never narrower than 200; the main one TEXT_RED with CANVAS letters, others PAPER_LIGHT with INK letters and a 2 dp INK line. One main
button per card. RED rule 4 dp high, 360 wide, or 60 % of the card if that is less. Print frame: a 2 dp INK line, 12 dp inside the edge, on every card.

| Card | dp | From top to bottom |
|---|---|---|
| Title | 560 x 432 | SMALL EXPEDITION, rule, "Six climbers. Your room. One coil of rope.", picture 496 x 176, BEGIN 360 x 72 |
| Journal | 720 x 592 | heading, rule, 4 x 2 stamps of 152 x 140 (picture 138 x 84, name at 18 sp, what Hob left on the picture's corner and clear of the name), Ada's line, Free Climb 440 x 72. The corner button stands inside the frame. Not yet climbed: picture in INK and CANVAS only |
| Result | 620 x 540 | heading, rule, the photograph 260 x 156 with a stamp on its corner, Ada's line in two rows, her name under it, one or two lines, Climb again / next. At least 12 dp above and below the words. A small story takes Ada's line, has its own stamp, and leaves only the height under it. Lost: the picture (at night when it got dark), one line, who is where |
| Settings | 560 x 480 | heading, rule, three rows of 72: Sound, Music, Hand (left, right); wide stepped bars, not thin sliders; Done |
| Menu bar | as the kit's | CANVAS pills, 72 high, INK letters; Quit in TEXT_RED |

Size changes move the buttons that autoplay presses by offset (`play/Autoplay.kt`): the lead changes both together.

### Pictures

Drawn as `PosterPicture` is, in a field **100 wide, 60 high, y down, origin top left**. Flat shapes, no outline, no gradient. `peak(x, top, half)` is a
triangle to the foot (y 60) with a SNOW cap on the top 28 % in a three-toothed zigzag. **The wood-cut look** comes from one thing: on the lit side of
each big peak 4 to 6 *gouges*, slim wedges 1 x 9 fading to a point, parallel to its edge, in the sky's colour. Every picture: a flat sky, at most four
paints more, one rope or line that leads the eye, one RED spot.

| # | Sky | Shapes, back to front |
|---|---|---|
| 1 First Rope | CANVAS; YELLOW half disc r 12 at (74, 60) | peak(70, 26, 26) ROSE; peak(28, 10, 30) INK; rope drooping (28, 12) to (70, 28), lowest y 38; RED pennant at (70, 26) |
| 2 The Long Way Down | CANVAS; YELLOW disc r 7 at (82, 12) | peak(16, 4, 34) BLUE; peak(88, 40, 22) STONE; straight rope (16, 8) to (88, 42); four parka dots r 2.4 along it, the last one RED and 5 above the rope |
| 3 A Helping Hand | BLUE | two SNOW cliffs, x 0 to 22 and 78 to 100, tops at y 30; CANVAS open hand from below, palm 24 to 76 at y 32, thumb up at 70; six dots on it |
| 4 The Windy Ridge | ROPE x 0.8 to SNOW half way | INK ridge (0, 50) (30, 30) (62, 36) (100, 18) down to the foot; six SNOW streaks, 14 to 30 long, all level; RED pennant at (100, 18) turned inward, standing out flat |
| 5 The Night Climb | INK | peak(50, 8, 40) STONE x 0.4; YELLOW circle r 13 at (40, 36), and what lies in it drawn again in noon tones; CANVAS crescent at (14, 12); 9 stars; RED dot in the circle |
| 6 The Icefall | CANVAS | five ICE steps falling from (10, 8) to (90, 56), each front SNOW; INK zigzag cracks on two; one step tilted 14 degrees with a gap; RED dot leaping over it |
| 7 The Heavy Load | ROSE half way to SNOW | INK cliff, right of x 58, top at y 10; BRASS wheel r 5 at (52, 12); rope straight down on both sides; WOOD basket at (46, 44); two hands in CANVAS at the left strand |
| 8 The Seventh Climber | STONE x 0.6 | peak(56, 2, 40) INK; three flat clouds STONE; slanting SNOW flecks; on a ledge at (56, 30) one FELT dot with a RED cap, six dots below on one rope |
| Free Climb | YELLOW | five peaks in a row, each higher, STONE, BLUE, PLUM, INK, RED, the last cut off by the top edge; a rope over all of them |

## 7. Motion

*For: `view/`, `play/Climb.kt`.* Things **grow from where they stand**, pass their size by 6 to 10 %, and settle. Nothing fades in and nothing drops from
the sky. The player's view is never moved.

### The mountain rises (3.0 s, once per placing; 1.2 s after Restart)

| Time | What is seen |
|---|---|
| 0.00 to 0.25 | The tent touches the surface; 8 snow scraps fly out; the footprint, a dashed SNOW and INK line, turns solid |
| 0.15 to 0.70 | Foot, toes and snow tongues spread out from the tent, flat first |
| 0.40 to 1.60 | Shoulders and buttresses push up, one after another, 0.15 s apart, those nearest the player first |
| 1.00 to 2.10 | The main peak goes up last and highest, passes its height by 6 %, settles by 2.10 |
| 1.60 to 2.40 | Snow lips snap out on the ledges, from the bottom up, 0.08 s apart, each with 2 scraps. **They draw the way before a word is said** |
| 2.00 to 2.70 | Pines pop up in groups; the tent unfolds: roll, flat, ridge up |
| 2.60 to 3.00 | The first pennant shoots up and unrolls; the first climber's head comes out of the tent |

Build it from 4 pieces with their pivots at y = 0 (foot, left, right, main), scaled from 0.02 to 1. Do **not** slide it up from below: the real
table hides nothing, so it would be seen hanging under the table. If scaling by axis is not proven, scale evenly.

### A rope tells its state by shape, then movement, then colour

| State | Shape | Movement | Colour |
|---|---|---|---|
| Loose, fine | clear droop | slow sway, 3 mm, 0.5 Hz | ROPE |
| Tight, no coil left | straight | fine shiver, 1.2 mm; the coil jumps | ROPE; knot in the hand swells x 1.25 |
| Wrong, too steep | droop, steep part marked | still while pulled; a climber tugs and it jerks 5 mm | RED and SNOW bars, 1 cm each, on the steep part only |
| Will not hold, in the air | end curls up 2 cm | end wags | end piece half way to SNOW |
| Zip line | nearly straight | a bead of SNOW runs down it every 1.2 s | ROPE |
| Take this one back | as it hangs | swells x 1.6 and back, 1.5 Hz | ROPE with a YELLOW knot |
| Tied | twang, 6 mm, gone in 0.6 s | 6 snow scraps at the knot | |

**Where it may go:** while a rope is in the hand, every ledge within reach shows its lip in YELLOW (seen from above and below). The one it would tie to
gets a ring as well: 38 mm radius, YELLOW 6 mm, INK 3 mm outside, breathing by 4 mm. One ring at a time. A wrong rope shows no ring.

**An ice ledge fails in three steps:** groan, 3 INK cracks 1 mm wide run out from the boots; crack, they reach the rim, the ledge tips 4 degrees and
drops ICE chips; fall, it breaks into 4 or 5 pieces that shrink to nothing within 25 cm. The rock behind stays, `mid`, with no shadow line.

### The summit, brought close

Six at the summit are a 50-pixel cluster, and the view may not be moved. So **the party has its photograph taken:**

1. Flag planted: pennant runs up in 0.35 s, scraps in RED and YELLOW, the six cheer where they are (0.8 s).
2. Fitz sets up a box camera on three WOOD legs. A CANVAS frame, 24 x 16 cm, grows out of it and glides in 0.6 s to 0.50 m before the player, 10 cm below
   the eye and 15 degrees to the side of the summit, so that it does not cover it.
3. In the frame, as a small stage 5 cm deep, the six stand at **twice their size (6 cm, about 7 degrees each)** round the flag, on snow, before the
   expedition's sky. They shuffle, Dot jumps in front, one wears or holds what was found (2.0 s). They look at the player; a wave is answered.
4. One white blink of the *frame only*, 0.08 s. The pose freezes, the stage goes flat, and the photograph drops into the result card, where the
   diary line writes itself beside it. A pinch skips from 2 on.

In all 3.5 s. It reuses the figures' `big` scale and the title's row; the real six keep cheering. Expedition 8 takes it on the player's palm, with seven.

## 8. Ten things not to do

*For everyone.*

1. No glow, bloom, light beams or see-through fades. Lamp light is a change of paint.
2. No darkening or tinting of the real room, not even a little, not even at night.
3. No stone, ledge, peg or flag that hangs in the air. Everything grows from rock, cloud or a real surface.
4. No orange but the rope (and the late sun); no yellow for decoration on the mountain.
5. No snow shelf that looks like a ledge and is not one; no ledge without its lip and shadow line.
6. No smooth shading, textures, noise or gradients on the mountain. If it looks plain, improve the shape.
7. No detail under 1.2 mm on anything that moves, and no lettering under 18 effective sp.
8. No message in colour alone. Shape or movement says it first.
9. No thing in front of the current stretch: clouds, pines, icicles, cards and the sun keep clear of ropes and climbers.
10. No real maker's marks, flags of countries, names of real mountains or copied posters. Every shape here is our own.
