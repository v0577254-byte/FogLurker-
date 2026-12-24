"""The two churches (Christmas update): an abandoned church, and its extremely rare corrupted variant. Original builds,
made block by block from one shared layout (the corrupted one is the same church after something got in).

usage: python churches.py <resources dir> <1.20.1|1.21.1> [--report]

Writes only the churches' files (templates, worldgen, loot, tags); it never touches the other structures.
Coordinates: x east, y up, z toward the altar. The floor is y 0, so the first air above the ground is y 1.
"""
import json
import os
import sys

from builder import Template
import gen

LOOT = "foglurker:chests/"
W, L, H = 11, 22, 19          # width (x), length (z), height (y)
STAIR = {"half": "bottom", "shape": "straight", "waterlogged": "false"}


def pick(t, *weighted):
    total = sum(w for _, w in weighted)
    r = t.rng.uniform(0, total)
    for name, w in weighted:
        r -= w
        if r <= 0:
            return name
    return weighted[-1][0]


def church(corrupted):
    t = Template(W, H, L, seed=1225 if not corrupted else 1313)
    wall = (("stone_bricks", 5), ("cracked_stone_bricks", 3), ("mossy_stone_bricks", 3), ("cobblestone", 1))
    if corrupted:
        wall = (("stone_bricks", 3), ("cracked_stone_bricks", 4), ("mossy_stone_bricks", 2), ("blackstone", 1),
                ("cracked_polished_blackstone_bricks", 1))

    # ---- the floor (a path of polished stone down the aisle)
    for x in range(W):
        for z in range(L):
            if x == 5 and 1 <= z <= 16:
                t.set(x, 0, z, "polished_andesite")
            else:
                t.set(x, 0, z, pick(t, ("stone_bricks", 4), ("cracked_stone_bricks", 2), ("mossy_stone_bricks", 2),
                                    ("cobblestone", 1)))
    # ---- the walls (with a few stones fallen out), the tall windows, the doorway
    for y in range(1, 8):
        for z in range(L):
            for x in (0, W - 1):
                if t.rng.random() < (0.04 if y > 2 else 0.0):
                    continue
                t.set(x, y, z, pick(t, *wall))
        for x in range(1, W - 1):
            for z in (0, L - 1):
                t.set(x, y, z, pick(t, *wall))
    for z in (4, 8, 12, 16):
        for x in (0, W - 1):
            for y in (3, 4, 5):
                broken = t.rng.random() < (0.35 if not corrupted else 0.7)
                t.set(x, y, z, "air" if broken else "glass_pane")
    # the round window over the altar
    for (x, y) in ((4, 5), (5, 5), (6, 5), (5, 4), (5, 6)):
        t.set(x, y, L - 1, "air" if corrupted and (x + y) % 2 else "glass_pane")
    t.air(4, 1, 0, 6, 3, 0)  # the doorway
    t.set(5, 4, 0, "air")
    # ---- the gable roof: stairs rising from both long walls to the ridge, the ends walled up
    roof = "spruce_stairs" if not corrupted else "dark_oak_stairs"
    for k in range(6):
        y = 8 + k
        for z in range(-0, L):
            hole = t.rng.random() < (0.05 if not corrupted else 0.16)
            if k < 5:
                if not hole:
                    t.set(k, y, z, roof, dict(STAIR, facing="east"))
                if t.rng.random() >= (0.05 if not corrupted else 0.16):
                    t.set(W - 1 - k, y, z, roof, dict(STAIR, facing="west"))
            else:
                if not hole:
                    t.set(5, y, z, "spruce_slab" if not corrupted else "dark_oak_slab", {"type": "bottom", "waterlogged": "false"})
        for z in (0, L - 1):  # the gable ends
            for x in range(k + 1, W - 1 - k):
                t.set(x, y, z, pick(t, *wall))
    # ---- the bell tower over the door
    for y in range(8, 16):
        for (x, z) in ((3, 0), (7, 0), (3, 3), (7, 3)):
            t.set(x, y, z, pick(t, *wall))
    for x in range(3, 8):
        for z in range(0, 4):
            t.set(x, 8, z, "stone_brick_slab" if (x, z) not in ((3, 0), (7, 0), (3, 3), (7, 3)) else pick(t, *wall),
                  {"type": "top", "waterlogged": "false"} if (x, z) not in ((3, 0), (7, 0), (3, 3), (7, 3)) else None)
            t.set(x, 15, z, "stone_bricks")
    for x in range(4, 7):
        for z in range(1, 3):
            t.set(x, 9, z, "air")
    # the spire
    for k, (a, b) in enumerate(((3, 7), (4, 6), (5, 5))):
        for x in range(a, b + 1):
            for z in range(max(0, a - 3), min(3, b - 3) + 1):
                t.set(x, 16 + k, z, "spruce_planks" if not corrupted else "dark_oak_planks")
    if not corrupted:
        t.set(5, 14, 1, "bell", {"attachment": "ceiling", "facing": "north", "powered": "false"})
    else:
        t.set(5, 1, 3, "bell", {"attachment": "floor", "facing": "east", "powered": "false"})  # it fell
        for (x, y, z) in ((4, 8, 1), (5, 8, 2), (6, 8, 1)):
            t.set(x, y, z, "air")  # and broke through the belfry floor
    # ---- inside: pews in two rows, facing the altar
    seat = "spruce_stairs" if not corrupted else "dark_oak_stairs"
    for z in range(4, 15, 2):
        for x in (1, 2, 3, 7, 8, 9):
            if corrupted:
                r = t.rng.random()
                if r < 0.35:
                    continue  # dragged away
                if r < 0.65:
                    t.set(x, 1, z + t.rng.choice((-1, 0, 1)), seat,
                          dict(STAIR, facing=t.rng.choice(("east", "west", "south")), half="top"))  # knocked over
                    continue
            elif t.rng.random() < 0.12:
                t.set(x, 1, z, "spruce_slab", {"type": "bottom", "waterlogged": "false"})  # rotted to a plank
                continue
            t.set(x, 1, z, seat, dict(STAIR, facing="north"))
    # ---- the altar at the far end, on a raised step
    for x in range(1, W - 1):
        for z in (17, 18, 19, 20):
            t.set(x, 1, z, "stone_brick_slab", {"type": "bottom", "waterlogged": "false"})
    for x in (3, 4, 5, 6, 7):
        t.set(x, 2, 19, "chiseled_stone_bricks" if not corrupted or x in (3, 6) else "cracked_stone_bricks")
        t.set(x, 3, 19, "smooth_stone_slab", {"type": "bottom", "waterlogged": "false"})
    if corrupted:
        t.set(4, 3, 19, "air")  # split in two
        t.set(5, 3, 19, "air")
    for x, n in ((3, 3), (5, 2), (7, 4)):
        t.set(x, 4, 19, "candle" if not corrupted else "black_candle",
              {"candles": str(n), "lit": "false" if corrupted else "true", "waterlogged": "false"})
    t.set(5, 2, 17, "lectern", {"facing": "north", "has_book": "false", "powered": "false"})
    t.chest(5, 2, 20, LOOT + ("corrupted_church" if corrupted else "abandoned_church"), facing="north")
    # candles along the walls, on the sills of the windows
    for z in (5, 9, 13):  # (between the pews)
        for x in (1, W - 2):
            t.set(x, 1, z, "candle" if not corrupted else "black_candle",
                  {"candles": str(1 + (z % 3)), "lit": "false" if corrupted else "true", "waterlogged": "false"})
    # webs in the corners of the roof
    for (x, y, z) in ((1, 7, 1), (9, 7, 1), (1, 7, 20), (9, 7, 20), (2, 8, 10), (8, 8, 6)):
        t.set(x, y, z, "cobweb")
    if corrupted:
        # What is left of it: soul lanterns hung where the candles failed, ash on the floor, tracks to the altar,
        # deep scratches in the walls, and the last thing anyone wrote.
        for (x, z) in ((2, 6), (8, 12), (5, 15)):
            t.set(x, 7, z, "chain", {"axis": "y", "waterlogged": "false"})
            t.set(x, 6, z, "soul_lantern", {"hanging": "true", "waterlogged": "false"})
        for z in range(1, 17, 2):
            t.set(5, 1, z, "gray_carpet" if z % 4 == 1 else "black_carpet")  # dragged-in ash, all the way to the altar
        for (x, z) in ((2, 9), (8, 5), (3, 15), (7, 13)):
            t.set(x, 0, z, "soul_soil")
        for y in (2, 3, 4):
            t.set(0, y, 11, "cracked_polished_blackstone_bricks")  # claw marks
            t.set(W - 1, y + 1, 7, "cracked_polished_blackstone_bricks")
        sign(t, 4, 1, 18, "north", ["THE CANDLES", "WENT OUT", "ONE BY ONE", ""])
        sign(t, 6, 1, 18, "north", ["WE RANG THE", "BELL FOR HELP", "", "IT CAME INSTEAD"])
        sign(t, 1, 1, 2, "north", ["DO NOT", "PRAY ALOUD", "", "IT LISTENS"])
    else:
        sign(t, 1, 1, 2, "north", ["", "Keep the", "candles lit", ""])
    return t


def sign(t, x, y, z, facing, lines):
    rot = {"south": "0", "west": "4", "north": "8", "east": "12"}[facing]
    msgs = [json.dumps({"text": s}) for s in lines]
    t.set(x, y, z, "spruce_sign", {"rotation": rot, "waterlogged": "false"},
          {"id": "minecraft:sign", "is_waxed": True,
           "front_text": {"messages": msgs, "color": "black", "has_glowing_text": False},
           "back_text": {"messages": [json.dumps({"text": ""})] * 4, "color": "black", "has_glowing_text": False}})


# ------------------------------------------------------------------ worldgen and loot

CHURCHES = {
    # name: (biomes, weight in the set)
    "abandoned_church": (["minecraft:plains", "minecraft:sunflower_plains", "minecraft:meadow", "minecraft:snowy_plains",
                          "#minecraft:is_forest", "#minecraft:is_taiga"], 12),
    "corrupted_church": (["minecraft:plains", "minecraft:meadow", "minecraft:dark_forest", "#minecraft:is_taiga",
                          "minecraft:snowy_plains"], 1),
}
# (the first air above its floor, the most the ground under it may rise and fall)
GROUND = (1, 6)
# Rare: one set for both, so they never crowd each other; far from villages.
SET = ("churches", 64, 24, 1225202614, ("minecraft:villages", 5))

REGISTER = ["Parish register, the last pages.\n\nThe fog came up the valley the week the bell cracked.",
            "We keep the candles lit through the night now. It will not cross the light.",
            "Brother Aldous carved a cross from the old pew. He says what lives in the fog fears only one thing: "
            "what reaches down from above.",
            "He would not let it out of his hand. When it came for him, the sky opened.\n\nWe did not see him again "
            "either. Neither did it come back."]
SERMON = ["The last sermon.\n\nThere were eleven of us. Then there were ten, and it sat in the eleventh seat and "
          "sang with us.",
          "It knows our hymns.\nIt knows our names.\nIt rang the bell itself.",
          "If you find this: the cross works once. Hold it close. Do not waste it on anything but its teeth.",
          "The candles are going out."]


def loot(res, version, loot_dir):
    d = os.path.join(res, "data", "foglurker", loot_dir, "chests")
    F = "foglurker:"
    item, book = gen.item, gen.book

    def pool(rolls, *entries):
        return {"rolls": {"type": "minecraft:uniform", "min": rolls[0], "max": rolls[1]} if isinstance(rolls, tuple) else rolls,
                "entries": list(entries)}

    tables = {
        "abandoned_church": {"type": "minecraft:chest", "pools": [
            pool(1, item("minecraft:written_book", extra=book(version, "Parish Register", "Brother Elias", REGISTER))),
            pool((2, 4), item("minecraft:candle", 4, (1, 3)), item("minecraft:white_candle", 3, (1, 3)),
                 item("minecraft:book", 3, (1, 2)), item("minecraft:paper", 3, (2, 5)), item("minecraft:bread", 3, (1, 3)),
                 item("minecraft:gold_nugget", 3, (2, 7)), item("minecraft:bell", 1), item(F + "foggy_stick", 2)),
            # The crucifix: 8% of chests, never two in one.
            pool(1, item(F + "crucifix", 8), {"type": "minecraft:empty", "weight": 92})]},
        "corrupted_church": {"type": "minecraft:chest", "pools": [
            pool(1, item("minecraft:written_book", extra=book(version, "The Last Sermon", "?", SERMON))),
            pool((2, 4), item("minecraft:black_candle", 4, (1, 3)), item("minecraft:soul_lantern", 2),
                 item("minecraft:bone", 4, (2, 6)), item("minecraft:gold_nugget", 3, (3, 9)),
                 item(F + "fog_of_the_night", 2), item(F + "teeth_of_the_lurker", 2, (1, 2))),
            # Rarer church, better odds: 15% of chests.
            pool(1, item(F + "crucifix", 15), {"type": "minecraft:empty", "weight": 85})]},
    }
    for name, data in tables.items():
        gen.write_json(os.path.join(d, name + ".json"), data)


def worldgen(res):
    d = os.path.join(res, "data", "foglurker")
    for name, (biomes, _) in CHURCHES.items():
        s = {"type": "minecraft:jigsaw", "biomes": f"#foglurker:has_structure/{name}", "step": "surface_structures",
             "spawn_overrides": {}, "terrain_adaptation": "beard_thin", "start_pool": f"foglurker:{name}/start", "size": 1,
             "start_height": {"absolute": 0}, "project_start_to_heightmap": "WORLD_SURFACE_WG",
             "max_distance_from_center": 80, "use_expansion_hack": False}
        outer = {"type": "foglurker:dry_land", "structure": s, "ground": GROUND[0], "max_slope": GROUND[1]}
        gen.write_json(os.path.join(d, "worldgen", "structure", name + ".json"), outer)
        gen.write_json(os.path.join(d, "tags", "worldgen", "biome", "has_structure", name + ".json"),
                       {"replace": False, "values": biomes})
        gen.write_json(os.path.join(d, "worldgen", "template_pool", name, "start.json"), gen.pool([("foglurker:" + name, 1)]))
    set_name, spacing, sep, salt, excl = SET
    gen.write_json(os.path.join(d, "worldgen", "structure_set", set_name + ".json"), {
        "structures": [{"structure": "foglurker:" + n, "weight": w} for n, (_, w) in CHURCHES.items()],
        "placement": {"type": "minecraft:random_spread", "spacing": spacing, "separation": sep, "salt": salt,
                      "exclusion_zone": {"other_set": excl[0], "chunk_count": excl[1]}}})


def main():
    res, version = sys.argv[1], sys.argv[2]
    data_version, struct_dir, loot_dir = gen.VERSIONS[version]
    built = {"abandoned_church": church(False), "corrupted_church": church(True)}
    for name, t in built.items():
        print(f"{name:18s} {t.solid_total():5d} blocks; " + ", ".join(
            f"{k.split(':')[1]} {v}" for k, v in sorted(t.counts().items(), key=lambda kv: -kv[1])[:8]))
    if "--report" in sys.argv:
        return
    for name, t in built.items():
        path = os.path.join(res, "data", "foglurker", struct_dir, name + ".nbt")
        os.makedirs(os.path.dirname(path), exist_ok=True)
        t.save(path, data_version)
    worldgen(res)
    loot(res, version, loot_dir)
    print("wrote the churches for", version, "to", res)


if __name__ == "__main__":
    main()
