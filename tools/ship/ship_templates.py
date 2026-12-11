"""Turns the ship (a Litematica file) into two structure templates: the ship as built, and a wreck run aground.

python3 tools/ship/ship_templates.py tools/ship/ship.litematic src/main/resources/data/foglurker/structures/ship
Writes OUT_DIR/ship_moored.nbt, OUT_DIR/ship_wreck.nbt (vanilla structure templates) and ship_wreck.litematic
(the wreck, to look at in Litematica). The ship itself is HIFI44_2's build (ship.litematic); the wreck is made from it
(seed 1214 by default, so it comes out the same every time).
"""
import sys, random, math, importlib.util, os
T = os.path.dirname(os.path.abspath(__file__)) + "/"
def _load(name):
    spec = importlib.util.spec_from_file_location(name, T + name + ".py")
    m = importlib.util.module_from_spec(spec); spec.loader.exec_module(m); return m
nbt = _load("nbt"); W = nbt.W

DATA_VERSION = 3465  # 1.20.1

def load(path):
    root = nbt.rd(path)
    reg = next(iter(root["Regions"].values()))
    pal = reg["BlockStatePalette"]
    sx, sy, sz = abs(reg["Size"]["x"]), abs(reg["Size"]["y"]), abs(reg["Size"]["z"])
    bits = max(2, (len(pal) - 1).bit_length())
    longs = [x & 0xFFFFFFFFFFFFFFFF for x in reg["BlockStates"]]
    def get(i):
        start = i * bits; li = start >> 6; off = start & 63
        v = longs[li] >> off
        if off + bits > 64: v |= longs[li + 1] << (64 - off)
        return v & ((1 << bits) - 1)
    tiles = {(int(t["x"]), int(t["y"]), int(t["z"])): t for t in reg["TileEntities"]}
    blocks = {}
    for y in range(sy):
        for z in range(sz):
            for x in range(sx):
                st = pal[get((y * sz + z) * sx + x)]
                name = st["Name"]
                if name in ("minecraft:air", "minecraft:bedrock"):
                    continue  # (the bedrock is the selection's corner marker, not part of the ship)
                props = dict(st.get("Properties", {}))
                te = tiles.get((x, y, z))
                if te is not None:
                    te = {k: v for k, v in te.items() if k not in ("x", "y", "z", "ForgeCaps")}
                blocks[(x, y, z)] = [name, props, te]
    return blocks, (sx, sy, sz), root.get("Metadata", {}).get("Author", "")

def solid(b):
    if b is None: return False
    n = b[0].split(":")[1]
    return not any(k in n for k in ("glass_pane", "fence", "sign", "banner", "torch", "lantern", "bed", "door", "trapdoor",
                                    "rod", "chain", "lever", "button", "pressure_plate", "ladder", "bars", "cobweb", "air"))

def interior(blocks, size):
    """Air inside the hull: every air cell the outside can't reach (by flood fill through air)."""
    sx, sy, sz = size
    seen = set(); stack = [(-1, -1, -1)]
    def occupied(p):
        b = blocks.get(p)
        return b is not None and not b[0].endswith("air")
    while stack:
        p = stack.pop()
        if p in seen: continue
        x, y, z = p
        if not (-1 <= x <= sx and -1 <= y <= sy and -1 <= z <= sz): continue
        if occupied(p): continue
        seen.add(p)
        for d in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
            stack.append((x + d[0], y + d[1], z + d[2]))
    return {(x, y, z) for x in range(sx) for y in range(sy) for z in range(sz)
            if (x, y, z) not in seen and (x, y, z) not in blocks}

OPP = {"north": (0, 0, 1), "south": (0, 0, -1), "east": (-1, 0, 0), "west": (1, 0, 0)}  # facing -> where its support is
DIR = {"north": (0, 0, -1), "south": (0, 0, 1), "east": (1, 0, 0), "west": (-1, 0, 0)}

def settle(blocks):
    """Removes everything left hanging: wall things with no wall, half beds and doors, lanterns with nothing to hang on."""
    changed = True
    while changed:
        changed = False
        for p, b in list(blocks.items()):
            if p not in blocks: continue
            name, props = b[0].split(":")[1], b[1]
            x, y, z = p
            drop = False
            if name.endswith("wall_sign") or name.endswith("wall_banner") or name.endswith("wall_torch") or name == "ladder":
                d = OPP[props["facing"]]
                drop = not solid(blocks.get((x + d[0], y + d[1], z + d[2])))
            elif name in ("lever",) or name.endswith("_button"):
                face = props.get("face", "wall")
                if face == "floor": drop = blocks.get((x, y - 1, z)) is None
                elif face == "ceiling": drop = blocks.get((x, y + 1, z)) is None
                else:
                    d = OPP[props["facing"]]; drop = blocks.get((x + d[0], y, z + d[2])) is None
            elif name.endswith("_bed"):
                d = DIR[props["facing"]]
                other = (x + d[0], y, z + d[2]) if props["part"] == "foot" else (x - d[0], y, z - d[2])
                o = blocks.get(other)
                drop = o is None or not o[0].endswith("_bed")
            elif name.endswith("_door"):
                other = (x, y + 1, z) if props["half"] == "lower" else (x, y - 1, z)
                o = blocks.get(other)
                drop = o is None or o[0] != b[0] or (props["half"] == "lower" and blocks.get((x, y - 1, z)) is None)
            elif name == "lantern":
                drop = blocks.get((x, y + 1, z) if props.get("hanging") == "true" else (x, y - 1, z)) is None
            elif name.endswith("pressure_plate") or name in ("sand",):
                drop = blocks.get((x, y - 1, z)) is None
            if drop:
                del blocks[p]; changed = True

KEEP = ("minecraft:chest", "minecraft:hopper")  # (the redstone: one in each, never lost to the damage)

def wreck(blocks, size, seed):
    r = random.Random(seed)
    sx, sy, sz = size
    blocks = {p: [b[0], dict(b[1]), b[2]] for p, b in blocks.items()}
    keep = {p for p, b in blocks.items() if b[0] in KEEP}
    inside = interior(blocks, size)
    zc = (sz - 1) / 2

    # 1. Torn open along the starboard side (high z), where it hit the rocks: ragged holes round the waterline.
    for _ in range(6):
        hx = r.randint(6, sx - 12); hy = r.uniform(3.2, 8.5); rad = r.uniform(1.3, 2.4)
        hz = max((z for (x, y, z) in blocks if x == hx and abs(y - round(hy)) <= 1), default=sz - 1)
        for p in list(blocks):
            dx, dy, dz = p[0] - hx, p[1] - hy, p[2] - hz
            if p not in keep and dx * dx + dy * dy * 1.4 + dz * dz * 2.5 <= rad * rad + r.uniform(-0.6, 0.6):
                del blocks[p]

    # 2. Part of the cabin roof caved in, its planks fallen through onto the deck below.
    cx, cw = r.randint(8, 12), r.uniform(3.0, 4.2)
    fallen = []
    for p, b in list(blocks.items()):
        x, y, z = p
        if y >= 13 and abs(x - cx) / cw + abs(z - zc) / 6.5 < 1.0 + r.uniform(-0.15, 0.15):
            del blocks[p]
            if r.random() < 0.35 and b[0] in ("minecraft:oak_planks", "minecraft:oak_slab", "minecraft:oak_stairs"):
                fallen.append((x, z))
    for x, z in fallen:
        for y in range(12, 3, -1):
            if (x, y, z) not in blocks and blocks.get((x, y - 1, z)) is not None and solid(blocks.get((x, y - 1, z))):
                kind = r.choice(["minecraft:oak_slab", "minecraft:oak_slab", "minecraft:oak_planks", "minecraft:oak_stairs"])
                props = {"type": "bottom", "waterlogged": "false"} if kind.endswith("slab") else {}
                if kind.endswith("stairs"):
                    props = {"facing": r.choice(list(DIR)), "half": "bottom", "shape": "straight", "waterlogged": "false"}
                blocks[(x, y, z)] = [kind, props, None]
                break

    # 3. The windows shattered, the bridge's most of all.
    for p, b in list(blocks.items()):
        if b[0] in ("minecraft:glass", "minecraft:glass_pane") and r.random() < (0.7 if p[0] >= 20 else 0.2):
            del blocks[p]

    # 4. Dark and stripped: its lights out, beds and banners gone.
    lights = [p for p, b in blocks.items() if b[0] == "minecraft:lantern"]
    r.shuffle(lights)
    for p in lights[3:]:
        del blocks[p]
    for p, b in list(blocks.items()):
        n = b[0]
        if n == "minecraft:redstone_wall_torch" or (n.endswith("wall_banner") and r.random() < 0.5):
            del blocks[p]
        elif n.endswith("_bed") and b[1]["part"] == "foot" and r.random() < 0.4:
            d = DIR[b[1]["facing"]]
            del blocks[p]; blocks.pop((p[0] + d[0], p[1], p[2] + d[2]), None)
    settle(blocks)

    # 5. Broken in two behind the bridge: a ragged crack, and the bow half sunk two blocks and slewed one to port.
    crack = r.randint(16, 18)
    split = {}
    for y in range(sy):
        for z in range(sz):
            split[(y, z)] = crack + r.choice((-1, 0, 0, 1))
    moved = {}
    gone = set()
    for p, b in blocks.items():
        x, y, z = p
        c = split[(y, z)]
        if c <= x <= c + 1 + (1 if r.random() < 0.4 else 0) and p not in keep:
            gone.add(p); continue  # (the crack itself)
        if x > c:
            moved[(x, y - 2, z - 1)] = b
        else:
            moved[p] = b
    inside2 = set()
    for (x, y, z) in inside:
        c = split[(y, z)]
        if c <= x <= c + 1:
            continue
        inside2.add((x, y - 2, z - 1) if x > c else (x, y, z))
    blocks = moved
    settle(blocks)

    # 6. Sand blown and washed in over its lowest decks, and cobwebs in the corners.
    for (x, y, z) in sorted(inside2, key=lambda q: q[1]):
        if (x, y, z) in blocks: continue
        below = blocks.get((x, y - 1, z))
        if below is not None and solid(below) and y <= 7 and r.random() < (0.75 if y <= 3 else 0.35):
            blocks[(x, y, z)] = ["minecraft:sand", {}, None]
    for (x, y, z) in inside2:
        if (x, y, z) in blocks: continue
        above = blocks.get((x, y + 1, z))
        walls = sum(1 for d in ((1, 0), (-1, 0), (0, 1), (0, -1)) if solid(blocks.get((x + d[0], y, z + d[1]))))
        if above is not None and solid(above) and walls >= 1 and r.random() < 0.07:
            blocks[(x, y, z)] = ["minecraft:cobweb", {}, None]
    settle(blocks)

    # Normalise: nothing below 0, and its hollow inside kept hollow (air) even where it ends up in the ground.
    miny = min(p[1] for p in list(blocks) + list(inside2)); minz = min(p[2] for p in list(blocks) + list(inside2))
    minx = min(p[0] for p in list(blocks) + list(inside2))
    sh = lambda p: (p[0] - minx, p[1] - miny, p[2] - minz)
    blocks = {sh(p): b for p, b in blocks.items()}
    air = {sh(p) for p in inside2} - set(blocks)
    return blocks, air

def normalise(blocks, air):
    pts = list(blocks) + list(air)
    mx, my, mz = min(p[0] for p in pts), min(p[1] for p in pts), min(p[2] for p in pts)
    sh = lambda p: (p[0] - mx, p[1] - my, p[2] - mz)
    return {sh(p): b for p, b in blocks.items()}, {sh(p) for p in air}, (mx, my, mz)

def bow_sign_y(blocks):
    """The lowest of the signs across the bow (the front, high x): the water comes up to just under them."""
    front = max(p[0] for p in blocks)
    return min(p[1] for p, b in blocks.items() if b[0].endswith("wall_sign") and p[0] >= front - 2)

def to_template(blocks, air, path, chest_loot=None):
    pal, index, out = [], {}, []
    def idx(name, props):
        key = (name, tuple(sorted(props.items())))
        if key not in index:
            index[key] = len(pal)
            e = {"Name": name}
            if props: e["Properties"] = {k: str(v) for k, v in props.items()}
            pal.append(e)
        return index[key]
    xs = [p[0] for p in list(blocks) + list(air)]; ys = [p[1] for p in list(blocks) + list(air)]; zs = [p[2] for p in list(blocks) + list(air)]
    for p, b in sorted(blocks.items()):
        e = {"pos": W.List(3, [W.Int(p[0]), W.Int(p[1]), W.Int(p[2])]), "state": W.Int(idx(b[0], b[1]))}
        if b[2] is not None:
            te = dict(b[2])
            if chest_loot and b[0] == "minecraft:chest":
                te.pop("Items", None); te["LootTable"] = chest_loot
            e["nbt"] = te
        out.append(e)
    for p in sorted(air):
        out.append({"pos": W.List(3, [W.Int(p[0]), W.Int(p[1]), W.Int(p[2])]), "state": W.Int(idx("minecraft:air", {}))})
    root = {"DataVersion": W.Int(DATA_VERSION),
            "size": W.List(3, [W.Int(max(xs) + 1), W.Int(max(ys) + 1), W.Int(max(zs) + 1)]),
            "palette": W.List(10, pal), "blocks": W.List(10, out), "entities": W.List(10, [])}
    W.write(path, root)
    return (max(xs) + 1, max(ys) + 1, max(zs) + 1)

def to_litematic(blocks, path, name, author):
    xs = [p[0] for p in blocks]; ys = [p[1] for p in blocks]; zs = [p[2] for p in blocks]
    sx, sy, sz = max(xs) + 1, max(ys) + 1, max(zs) + 1
    pal = [{"Name": "minecraft:air"}]; index = {("minecraft:air", ()): 0}
    for b in blocks.values():
        key = (b[0], tuple(sorted(b[1].items())))
        if key not in index:
            index[key] = len(pal); e = {"Name": b[0]}
            if b[1]: e["Properties"] = {k: str(v) for k, v in b[1].items()}
            pal.append(e)
    bits = max(2, (len(pal) - 1).bit_length()); vol = sx * sy * sz
    longs = [0] * ((vol * bits + 63) // 64)
    for (x, y, z), b in blocks.items():
        v = index[(b[0], tuple(sorted(b[1].items())))]; i = (y * sz + z) * sx + x
        start = i * bits; li = start >> 6; off = start & 63
        longs[li] |= (v << off) & 0xFFFFFFFFFFFFFFFF
        if off + bits > 64: longs[li + 1] |= v >> (64 - off)
    signed = [l - (1 << 64) if l >= (1 << 63) else l for l in longs]
    tes = []
    for (x, y, z), b in blocks.items():
        if b[2] is not None:
            te = dict(b[2]); te["x"] = W.Int(x); te["y"] = W.Int(y); te["z"] = W.Int(z); tes.append(te)
    region = {"Position": {"x": W.Int(0), "y": W.Int(0), "z": W.Int(0)}, "Size": {"x": W.Int(sx), "y": W.Int(sy), "z": W.Int(sz)},
              "BlockStatePalette": W.List(10, pal), "BlockStates": W.LongArray(signed), "TileEntities": W.List(10, tes),
              "Entities": W.List(10, []), "PendingBlockTicks": W.List(10, []), "PendingFluidTicks": W.List(10, [])}
    root = {"MinecraftDataVersion": W.Int(DATA_VERSION), "Version": W.Int(6), "SubVersion": W.Int(1),
            "Metadata": {"Name": name, "Author": author, "Description": "", "RegionCount": W.Int(1),
                         "TimeCreated": W.Long(0), "TimeModified": W.Long(0), "TotalBlocks": W.Int(len(blocks)),
                         "TotalVolume": W.Int(vol), "EnclosingSize": {"x": W.Int(sx), "y": W.Int(sy), "z": W.Int(sz)}},
            "Regions": {name: region}}
    W.write(path, root)

if __name__ == "__main__":
    src, out = sys.argv[1], sys.argv[2]
    seed = int(sys.argv[3]) if len(sys.argv) > 3 else 1214
    os.makedirs(out, exist_ok=True)
    blocks, size, author = load(src)
    inside = interior(blocks, size)
    air_moored = inside - set(blocks)
    mb, mair, _ = normalise(blocks, air_moored)
    print("moored", to_template(mb, mair, os.path.join(out, "ship_moored.nbt")), len(mb), "blocks; water up to y",
          bow_sign_y(mb) - 1, "(just under the bow signs)")
    wb, wair = wreck(blocks, size, seed)
    wb, wair, _ = normalise(wb, wair)
    print("wreck", to_template(wb, wair, os.path.join(out, "ship_wreck.nbt")), len(wb), "blocks; bow signs from y", bow_sign_y(wb))
    for p, b in sorted(wb.items()):
        if b[0] in KEEP: print("  kept", b[0], p, b[2].get("Items"))
    to_litematic(wb, os.path.join(out, "ship_wreck.litematic"), "ship wreck", author)
    print("litematic written")
