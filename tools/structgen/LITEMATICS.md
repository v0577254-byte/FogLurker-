# Hand-built structures from Litematica

`litematic.py` turns a `.litematic` into a structure template; `gen.py` picks up every file listed in its
`LITEMATICS` table from `litematics/<name>.litematic` and adds the structure to the mod (template, worldgen, biome tag,
place in the wilderness set, chest loot). Without the file nothing changes.

## Saving it in the game

- Select the **whole build, from one layer of ground under it up to the top of the highest block** (a selection only
  one block high saves just the ground). Include the ground layer: the converter finds it and stands the structure on
  the world's ground at that level.
- Leave the chest empty or fill it, either way: the chest gets the structure's loot table instead.
- Check it before using it: `python tools/structgen/litematic.py <file> --info` (size, blocks per layer, chests;
  it warns when only one layer has blocks in it).

## tower_destroyed (the destroyed lookout tower)

Drop the file in as `tools/structgen/litematics/tower_destroyed.litematic`, then:

1. `gen.py` for each build's resources: Forge 1.20.1 and the private build (`1.20.1`), Fabric `1.21.1`, Fabric `1.21.11`.
2. Java, in all four builds:
   - `FogStructures.ALL` gets `tower_destroyed`
   - `/foglurker locate tower-destroyed`
   - the game test that loads every template gets it, plus a test that its chest rolls the three items
3. README: a row in the structures table.
4. Build, test, then deliver the jars.

What it is:

- Same biomes as the lookout tower, in the wilderness set with weight 2 (campfire 5, tower 3, bunker 3).
- Its chest always holds:
  - a spyglass
  - the written book "Its Weakness." by UNKNOWN, with the note
  - the Ascension From The Fog smithing template
