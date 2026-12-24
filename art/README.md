# Models: the climbers and the props

Scripted in Blender (free, local, no generated meshes). The poster's fifteen colours, faceted, no textures, no bones.

    "C:/Program Files/Blender Foundation/Blender 5.1/blender.exe" -b --factory-startup -P art/climbers.py [-- ada hob]
    "C:/Program Files/Blender Foundation/Blender 5.1/blender.exe" -b --factory-startup -P art/props.py    [-- tent_open]
    python art/sxm.py climbers | props | hand | <name>...     # reads every file back, checks it, draws art/preview/*.png

`kit.py` holds the solids, the baked shade and the writer; `sxm.py` is the reader (no Blender) and fails on a face wound the
wrong way, a bad paint, prints LOOK where two neighbouring faces disagree about which side is out, a normal that is not unit length or bytes left over. The previews are drawn from the .sxm files with a
light of the script's own, not the game's.

## The .sxm format (little-endian)

"SXM1"; int32 parts; per part: int32 name length, ascii name; float32 x3 pivot (metres, model frame, y up, +z the front);
int32 vertices, each float32 x3 position from the pivot + float32 x3 normal; int32 faces, each uint16 x4 indices
(counter-clockwise from outside, a triangle repeats its last; split a quad as 0 1 2 and 0 2 3), uint8 paint, uint8 shade
(200 = plain), 2 zero bytes. Paint 0..14 follows `Paint`, 255 is the climber's parka.

## Climbers: ada bram cora dot evan fitz hob (art bible, section 4)

- Feet at the origin, facing +z, elbows a little bent. All parts in the rest pose: draw each at its pivot and the figure is whole.
- Parts: `torso`, `head`, `upper_arm`, `forearm`, `thigh`, `shin`, `pack`, `scarf1..3`, and the faces `face_open` (calm), `face_blink`,
  `face_worry`, `face_joy`, `face_fright`, `face_effort`: show one at a time, turned with the head. **Dot has no `pack`.**
- Limbs are the climber's left (+x); the right is the mirror in x, with the winding turned round. **Hob alone has `forearm_r`**
  (the bare hand): use it as it is instead of the mirror.
- **A name with dots belongs to the part before the first dot** and moves with it, or swings about its own pivot: `head.bobble` (Cora),
  `head.tip` (Dot, Hob), `head.goggles` (Evan), `head.beard` (Bram), `head.moustache` (Fitz), `torso.satchel` (Dot), `pack.axe` (Ada),
  `pack.lantern` and `pack.lantern.glass` (Fitz; the glass is unshaded), `pack.ski` (Hob). Any of them may be left out.
- Parents: torso > head, pack, upper_arm > forearm, scarf1 > scarf2 > scarf3; thigh > shin.
- Pivots in mm (Ada, Cora, Evan, Fitz): torso 0 6.2 0; head 0 14.6 0 (its middle is at 21.2); shoulder 4.2 13.4 0; elbow 7.0 9.6 -0.8; the
  mitten's middle 7.4 6.0 2.6 (no pivot); hip 2.4 6.4 0; knee 2.5 3.9 0.4; pack 0 11 -3.8.
- **Sizes are in the files, pivots too: do not scale again.** Dot is x 0.85, Bram x 1.08 (and broad); Hob's legs are 2.8 mm longer, so all
  his pivots above the knee are higher. Read the pivots from the file.
- Hob's coat is paint FELT, not 255. Beard, hair: WOOD.

## Props (section 5)

Origin on the ground in the middle, +z the front, unless it says otherwise.

| File | Parts | Note |
|---|---|---|
| tent_folded | roll | 80 x 30 mm, lies along x, poles out at +x |
| tent_half, tent_open | cloth, frame, (open) flap_l, flap_r | cloth 68 wide, 50 high, 64 deep; guy ropes reach 94 x 111 mm; the door faces +z |
| pennant | pole, flag1..3 | 80 mm pole; cloth to +x in three links, each hinged at its pole side |
| rope_coil | loop1..6, tag | the meter: draw as many loops as are left; the tag for "two or fewer" |
| tie_ring | plate, ring | stands on a ledge, seen from the front |
| peg | piton, ring | origin on the rock's face, the spike goes in along -z; the ring hangs |
| lantern | frame, handle, glass | 23 mm; unlit |
| lantern_lit, mitten, rope_cut | ..., mound | finds, three times climber scale, on a snow mound that may be left out; the lit glass is unshaded |
| campfire_cold | fire | 30 mm |
| ski_broken | tail, tip | climber scale |
| stove | stove, pot | |
| basket | basket, bridle | 40 x 30 x 22 mm; the ring of the bridle is at y 52 |
| pulley | block, wheel | **hangs from the origin**; the wheel turns about z round (0, -24, 0) |
| hand_wood | hand, pole | **the palm is level at y 0 round the origin**, about 60 x 60 mm flat; 148 mm long, fingers to -z, thumb to +x; the pole goes down 121 mm. For a left hand mirror in x |
| pine_1..3 | pine | 28, 42, 56 mm |
| diary | book, cover | lies on its back; the cover opens about its pivot, round z |
