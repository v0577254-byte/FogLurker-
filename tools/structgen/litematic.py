"""Turns a Litematica schematic (.litematic) into a structure template (.nbt) the mod's worldgen can place.

usage: python litematic.py <in.litematic> <out.nbt> [--loot TABLE] [--keep-air] [--info]
       (from Python, convert(..., fixed=[...]) puts exactly these items in a hand-filled chest instead: see gen.py)

  --loot TABLE  every chest and barrel that was filled by hand gets this loot table instead of its items (so a written
                book's author, title and pages come from the loot table, not from whoever built it); empty ones stay empty
  --keep-air    keep the air blocks (they then clear the terrain inside the box when it is placed);
                by default air is left out, so grass, flowers and trees round the ruin stay where they are
  --info        only print what is in it: size, block counts, block entities, and the ground layer

All regions are merged into one box (a region with a negative size grows the other way, as in Litematica).
The template keeps the schematic's own DataVersion: Minecraft upgrades an older template when it loads it, so one
file built in 1.20.1 works in 1.21.1 and 1.21.11 too (as the hand-built lookout tower and bunker do).
"""
import collections
import sys

import nbtlib
from nbtlib import Compound, Double, Int, List, String

CONTAINERS = ("minecraft:chest", "minecraft:trapped_chest", "minecraft:barrel")


def _unpack(states, bits, count):
    """Litematica packs the palette indices tightly, an index may run over from one long into the next."""
    longs = [int(v) & 0xFFFFFFFFFFFFFFFF for v in states]
    mask = (1 << bits) - 1
    out = []
    for i in range(count):
        b = i * bits
        li, off = b >> 6, b & 63
        v = longs[li] >> off
        if off + bits > 64:
            v |= longs[li + 1] << (64 - off)
        out.append(v & mask)
    return out


def _span(pos, size):
    """(lowest corner, absolute size) of a region on one axis: a negative size goes back from the position."""
    return (pos + size + 1, -size) if size < 0 else (pos, size)


def read(path):
    """Merged blocks of every region: {(x,y,z): (state compound, block-entity nbt or None)}, entities, size, version."""
    root = nbtlib.load(path)
    blocks, entities = {}, []
    corners = []
    regions = list(root["Regions"].items())
    for _, r in regions:
        p, s = r["Position"], r["Size"]
        corners.append([_span(int(p[a]), int(s[a])) for a in "xyz"])
    lo = [min(c[a][0] for c in corners) for a in range(3)]
    hi = [max(c[a][0] + c[a][1] for c in corners) for a in range(3)]
    for (_, r), c in zip(regions, corners):
        (ox, sx), (oy, sy), (oz, sz) = c
        palette = r["BlockStatePalette"]
        bits = max(2, (len(palette) - 1).bit_length())
        idx = _unpack(r["BlockStates"], bits, sx * sy * sz)
        tiles = {(int(t["x"]), int(t["y"]), int(t["z"])): t for t in r.get("TileEntities", [])}
        for y in range(sy):
            for z in range(sz):
                for x in range(sx):
                    state = palette[idx[(y * sz + z) * sx + x]]
                    nbt = tiles.get((x, y, z))
                    blocks[(ox + x - lo[0], oy + y - lo[1], oz + z - lo[2])] = (state, nbt)
        for e in r.get("Entities", []):
            e = Compound(e)
            pos = [float(e["Pos"][i]) + (ox, oy, oz)[i] - lo[i] for i in range(3)]
            entities.append((pos, e))
    size = tuple(hi[a] - lo[a] for a in range(3))
    return blocks, entities, size, int(root.get("MinecraftDataVersion", 3465)), root.get("Metadata", {})


def convert(path, out, loot=None, keep_air=False, fixed=None):
    """@param fixed: item compounds (with their Slot) that a hand-filled chest holds instead of a loot table"""
    blocks, entities, size, data_version, _ = read(path)
    palette, index, out_blocks = [], {}, List[Compound]()
    for (x, y, z) in sorted(blocks, key=lambda p: (p[1], p[2], p[0])):
        state, nbt = blocks[(x, y, z)]
        name = str(state["Name"])
        if name == "minecraft:air" and not keep_air:
            continue
        key = (name, tuple(sorted((k, str(v)) for k, v in state.get("Properties", {}).items())))
        if key not in index:
            index[key] = len(palette)
            palette.append(Compound(state))
        b = Compound({"pos": List[Int]([Int(x), Int(y), Int(z)]), "state": Int(index[key])})
        if nbt is not None:
            n = Compound({k: v for k, v in nbt.items() if k not in ("x", "y", "z", "ForgeCaps")})
            if fixed and name in CONTAINERS and n.get("Items"):
                n["Items"] = List[Compound]([Compound(i) for i in fixed])  # the same things in the same slots, always
            elif loot and name in CONTAINERS and n.get("Items"):
                n.pop("Items", None)
                n["LootTable"] = String(loot)
            b["nbt"] = n
        out_blocks.append(b)
    out_entities = List[Compound]()
    for pos, e in entities:
        n = Compound({k: v for k, v in e.items() if k not in ("Pos", "UUID")})
        out_entities.append(Compound({
            "pos": List[Double]([Double(v) for v in pos]),
            "blockPos": List[Int]([Int(int(v // 1)) for v in pos]),
            "nbt": n}))
    nbtlib.File(Compound({
        "DataVersion": Int(data_version),
        "size": List[Int]([Int(v) for v in size]),
        "palette": List[Compound](palette),
        "blocks": out_blocks,
        "entities": out_entities,
    })).save(out, gzipped=True)
    return size, len(out_blocks), len(out_entities)


GROUND_BLOCKS = ("grass_block", "dirt", "coarse_dirt", "podzol", "rooted_dirt", "mud", "dirt_path", "stone", "gravel")


def ground_level(path):
    """The first layer of air above the ground the builder saved with it (0 if it was saved without any ground):
    the layer just over the highest one that is at least 60% grass, dirt or stone across the whole box."""
    blocks, _, (sx, _, sz), _, _ = read(path)
    per_layer = collections.Counter(p[1] for p, (s, _) in blocks.items()
                                    if str(s["Name"]).split(":")[1] in GROUND_BLOCKS)
    layers = [y for y, n in per_layer.items() if n >= 0.6 * sx * sz]
    return max(layers) + 1 if layers else 0


def info(path):
    blocks, entities, size, data_version, meta = read(path)
    print(f"size {size}, DataVersion {data_version}, author {meta.get('Author', '?')}, {len(entities)} entities")
    counts = collections.Counter(str(s["Name"]) for s, _ in blocks.values())
    print("blocks:", ", ".join(f"{k.split(':')[1]} {v}" for k, v in counts.most_common()))
    for pos, (s, nbt) in sorted(blocks.items()):
        if nbt is not None:
            items = [f"{i.get('id')} x{i.get('Count', i.get('count', 1))}" for i in nbt.get("Items", [])]
            print("block entity", pos, s["Name"], items)
    filled = collections.Counter(p[1] for p, (s, _) in blocks.items() if str(s["Name"]) != "minecraft:air")
    print("non-air blocks per layer (y: count):", dict(sorted(filled.items())))
    print("ground: first air at y", ground_level(path))
    if len(filled) <= 1:
        print("WARNING: only one layer has blocks in it - the selection probably missed everything above the ground")


if __name__ == "__main__":
    args = sys.argv[1:]
    if "--info" in args:
        info(args[0])
        sys.exit(0)
    loot = args[args.index("--loot") + 1] if "--loot" in args else None
    size, n, e = convert(args[0], args[1], loot=loot, keep_air="--keep-air" in args)
    print(f"wrote {args[1]}: size {size}, {n} blocks, {e} entities")
