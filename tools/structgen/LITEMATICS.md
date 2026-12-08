# Hand-built structures from Litematica

`litematic.py` turns a `.litematic` into a structure template; `gen.py` picks up every file listed in its
`LITEMATICS` table from `litematics/<name>.litematic` and adds the structure to the mod (template, worldgen, biome tag,
place in the wilderness set, chest loot). Without the file nothing changes.

## Saving it in the game

- Select the **whole build, from one layer of ground under it up to the top of the highest block** (a selection only
  one block high saves just the ground). Include the ground layer: the converter finds it and stands the structure on
  the world's ground at that level.
- Fill the chest that should have loot (any items): it gets the structure's loot table instead of them. Chests left
  empty stay empty.
- Check it before using it: `python tools/structgen/litematic.py <file> --info` (size, blocks per layer, chests;
  it warns when only one layer has blocks in it).

## tower_destroyed (the destroyed lookout tower), added in 2.1.0

`litematics/tower_destroyed.litematic` (31 x 11 x 21, ground layer at the bottom). Wired in all four builds:
`FogStructures.ALL`, `/foglurker locate tower-destroyed`, the structure game tests (registered, off water, level on the
ground, template loads, chest loot) and the README. To change it, replace the file and run `gen.py` for each build's
resources (`1.20.1` for Forge and the private build, `1.21.1`, `1.21.11`).

- Same biomes as the lookout tower, in the wilderness set with weight 2 (campfire 5, tower 3, bunker 3).
- The filled chest always holds, in the middle three slots of its middle row (slots 12, 13, 14) and in this order: a
  spyglass, the written book "Its weakness..." by UNKNOWN with the note, and the Ascension From The Fog smithing
  template. They are written into the template's chest by `gen.py` (`FIXED_CHESTS`), not rolled from the loot table
  (a loot table puts things in random slots); the loot table `chests/tower_destroyed` still holds the same three. The
  other two chests are empty.
