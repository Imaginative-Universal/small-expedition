# Models: the climbers and the props

Scripted in Blender (free, local, no generated meshes). Twelve poster colours, faceted, no textures, no bones.

    "C:/Program Files/Blender Foundation/Blender 5.1/blender.exe" -b --factory-startup -P art/climbers.py [-- ada hob]
    "C:/Program Files/Blender Foundation/Blender 5.1/blender.exe" -b --factory-startup -P art/props.py    [-- tent_open]
    python art/sxm.py climbers | props | <name>...     # reads every file back, checks it, draws art/preview/*.png

`kit.py` holds the solids, the baked shade and the writer; `sxm.py` is the reader (no Blender) and fails on a face wound the
wrong way, a bad paint, a normal that is not unit length or bytes left over. The previews are drawn from the .sxm files with a
light of the script's own, not the game's.

## The .sxm format (little-endian)

"SXM1"; int32 parts; per part: int32 name length, ascii name; float32 x3 pivot (metres, model frame, y up, +z the front);
int32 vertices, each float32 x3 position from the pivot + float32 x3 normal; int32 faces, each uint16 x4 indices
(counter-clockwise from outside, a triangle repeats its last; split a quad as 0 1 2 and 0 2 3), uint8 paint, uint8 shade
(200 = plain), 2 zero bytes. Paint 0..11 follows `Paint`, 255 is the climber's parka.

## Climbers: ada bram cora dot evan fitz hob

- Feet at the origin, facing +z, arms hanging. All parts in the rest pose: draw each at its pivot and the figure is whole.
- Parts: `torso`, `head`, `upper_arm`, `forearm`, `thigh`, `shin`, `pack`, `scarf1..3`, `face_open|blink|worry|joy`. Limbs are the
  climber's left (+x); the right is the mirror in x, with the winding turned round. **Hob alone has `forearm_r`** (the bare
  hand): use it as it is instead of the mirror.
- **A name with a dot belongs to the part before the dot** and moves with it: `head.bobble`, `head.goggles`, `pack.axe`, `pack.ski`,
  `pack.lantern`, `pack.lantern.glass` (draw it unshaded when lit). Each has its own pivot, so it can also swing or be taken off.
- Parents: torso > head, pack, upper_arm > forearm, scarf1 > scarf2 > scarf3; thigh > shin. Faces go with the head; show one at a time.
- Pivots in mm: torso 0 7.6 0; head 0 16.2 0.2; shoulder 4.3 14.3 0; elbow 6.0 11.1 -0.2; wrist 6.5 8.3 0.8 (not a pivot; the mitten's
  middle is about 6.7 6.2 1.5); hip 2.4 7.6 0; knee 2.5 4.4 0.3; pack 0 12 -3.8.
- **Dot is already 0.85 in her file, pivots too:** do not scale her again. Bram is broad by his shape, not by a scale.
- Hob's coat is paint STONE, not 255.

## Tent

`tent_folded` (`roll`, 60 mm with its poles, lies along x), `tent_half` and `tent_open` (`cloth`, `frame`; open also `flap_l`, `flap_r`).
Cloth 70 mm wide, 58 deep, 47 high; the guy ropes reach 96 x 105 mm on the ground. The door faces +z.
