"""The big one (BigLurkerModel): one definition for both the model's cubes and its texture.

Usage: python3 tools/big_lurker_model.py <textures/entity dir> <BigLurkerModel.java ...>
  - paints big_lurker.png and big_lurker_eyes.png (128x128) into the texture folder
  - rewrites the generated createBodyLayer() block (between the GENERATED markers) in each BigLurkerModel.java

The rest pose is the crawl. Coordinates are Minecraft model pixels: y down, ground at y = 24, front is -z.
Every box has whole-pixel sizes so its texture lines up. Boxes that share a material share one patch of texture.
"""
import random
import re
import sys
from PIL import Image

TEX = 128
random.seed(4242)

PALE = (226, 221, 212)
PALE2 = (212, 207, 199)
LIGHT_GRAY = (176, 172, 166)
GRAY = (134, 131, 127)
DARK_GRAY = (88, 87, 85)
BLOOD = (140, 10, 16)
BLOOD_BRIGHT = (178, 16, 24)
BLOOD_DARK = (82, 4, 8)
TOOTH = (240, 238, 228)
EYE = (255, 255, 255)
CUT = (110, 6, 12)
CUT_EDGE = (196, 120, 118)


# ------------------------------------------------------------------ the shape
def part(name, pivot, rot, boxes, children=(), mirror=False):
    return {"name": name, "pivot": pivot, "rot": rot, "boxes": boxes, "children": list(children), "mirror": mirror}


def arm(name, x, side):
    mirror = side > 0
    fingers = []
    for i, sp in enumerate((-0.32, 0.0, 0.32)):
        tip = part("tip", (0, 0, -5), (-0.08, 0, 0), [(-0.5, -0.5, -4, 1, 1, 4, "tip")], mirror=mirror)
        fingers.append(part("finger%d" % i, (-1 + i, 0, -2.5), (0.1, sp, 0), [(-0.5, -0.5, -5, 1, 1, 5, "finger")], [tip], mirror))
    hand = part("hand", (0, 26, 0), (0.18, 0, 0), [(-1.5, -0.5, -2.5, 3, 1, 3, "hand")], fingers, mirror)
    fore = part("forearm", (0, 19.5, 0), (1.67, 0, 0.1 * side), [(-1, 0, -1, 2, 26, 2, "farm")], [hand], mirror)
    return part(name, (x, 2.5, -10), (-1.85, 0, 0.14 * side), [(-1, -0.5, -1, 2, 20, 2, "uarm")], [fore], mirror)


def leg(name, x, side):
    mirror = side > 0
    toes = [part("toe%d" % i, (-0.5 + i, 0, -2.5), (0, -0.25 if i == 0 else 0.25, 0), [(-0.5, -0.5, -4, 1, 1, 4, "toe")], mirror=mirror)
            for i in range(2)]
    foot = part("foot", (0, 13.5, 0), (-0.42, 0, 0), [(-1, -0.5, -2.5, 2, 1, 3, "foot")], toes, mirror)
    shin = part("shin", (0, 14.5, 0), (1.67, 0, -0.05 * side), [(-1, 0, -1, 2, 14, 2, "shin")], [foot], mirror)
    return part(name, (x, 6.5, 9), (-1.25, 0, 0.12 * side), [(-1, -0.5, -1.5, 2, 15, 3, "thigh")], [shin], mirror)


def shape():
    body_boxes = [(-2, -2, -1, 4, 4, 22, "torso"), (-3, -2.5, 0, 6, 5, 14, "chest")]
    for z in range(1, 14, 2):
        body_boxes += [(-3.5, -2, z, 1, 4, 1, "rib"), (2.5, -2, z, 1, 4, 1, "rib")]
    body_boxes += [(-0.5, -3.5, z, 1, 1, 2, "spine") for z in range(0, 22, 3)]
    body = part("body", (0, 2, -11), (-0.15, 0, 0), body_boxes)

    upper_teeth = [(-1.5, 1, -20, 1, 3, 1, "fang"), (0.5, 1, -20, 1, 3, 1, "fang")]
    for i, z in enumerate(range(-19, -6, 2)):
        upper_teeth += [(-2.5, 1, z, 1, 2, 1, "utooth_b" if i % 3 == 1 else "utooth"),
                        (1.5, 1, z, 1, 2, 1, "utooth_b" if i % 3 == 0 else "utooth")]
    lower_teeth = []
    for i, z in enumerate(range(-18, -2, 2)):
        lower_teeth += [(-2.5, -2, z, 1, 2, 1, "ltooth_b" if i % 3 == 2 else "ltooth"),
                        (1.5, -2, z, 1, 2, 1, "ltooth_b" if i % 3 == 0 else "ltooth")]
    jaw = part("jaw", (0, 1.5, -5), (0.7, 0, 0), [(-2.5, 0, -19, 5, 2, 19, "jaw")] + lower_teeth)
    head = part("head", (0, 0, -12), (-0.25, 0, 0.25),
                [(-3, -4.5, -7, 6, 6, 8, "skull"), (-2.5, -2, -20, 5, 3, 13, "snout")] + upper_teeth, [jaw])
    neck = part("neck", (0, 1.5, -11), (0.45, 0, 0),
                [(-1, -1, -12, 2, 2, 12, "neck")] + [(-0.5, -2, z, 1, 1, 1, "spine_small") for z in (-11, -8, -5, -2)], [head])
    return [body, neck, arm("right_arm", -3.5, -1), arm("left_arm", 3.5, 1), leg("right_leg", -2.6, -1), leg("left_leg", 2.6, 1)]


# ------------------------------------------------------------------ texture layout (one patch per material)
def material_sizes(parts, out=None):
    out = {} if out is None else out
    for p in parts:
        for b in p["boxes"]:
            w, h, d, mat = int(b[3]), int(b[4]), int(b[5]), b[6]
            if mat in out and out[mat] != (w, h, d):
                raise SystemExit("material %s used with two sizes: %s and %s" % (mat, out[mat], (w, h, d)))
            out[mat] = (w, h, d)
        material_sizes(p["children"], out)
    return out


def pack(sizes):
    """Shelf packing of box-UV patches (2d+2w wide, d+h tall), biggest first."""
    order = sorted(sizes, key=lambda m: -(sizes[m][2] + sizes[m][1]) * 1000 - (2 * sizes[m][2] + 2 * sizes[m][0]))
    x = y = shelf = 0
    at = {}
    for m in order:
        w, h, d = sizes[m]
        pw, ph = 2 * d + 2 * w, d + h
        if x + pw > TEX:
            x, y, shelf = 0, y + shelf, 0
        at[m] = (x, y)
        x += pw
        shelf = max(shelf, ph)
        if y + ph > TEX:
            raise SystemExit("texture too small for " + m)
    return at


def faces(u, v, w, h, d):
    return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h),
            "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}


# ------------------------------------------------------------------ painting
img = Image.new("RGBA", (TEX, TEX), (0, 0, 0, 0))
eyes = Image.new("RGBA", (TEX, TEX), (0, 0, 0, 0))
px, ex = img.load(), eyes.load()


def jit(c, a=7):
    d = random.randint(-a, a)
    return tuple(max(0, min(255, v + d)) for v in c) + (255,)


def fill(x, y, w, h, c, a=7):
    for yy in range(y, y + h):
        for xx in range(x, x + w):
            px[xx, yy] = jit(c, a)


def mix(a, b, k):
    return tuple(int(x + (y - x) * k) for x, y in zip(a, b))


def box(m, base=PALE, a=7):
    u, v = AT[m]
    w, h, d = SIZES[m]
    f = faces(u, v, w, h, d)
    for r in f.values():
        fill(*r, base, a)
    return f


def sides(f):
    return [f[n] for n in ("right", "front", "left", "back")]


def toward_end(f, frac, color, ragged=True):
    """Colour creeping up the far (+y) end of a limb: grey joints, or blood running down to the hands and feet."""
    for (x, y, w, h) in sides(f):
        n = max(1, int(round(h * frac)))
        for i in range(n):
            row = y + h - 1 - i
            k = 1 - i / n
            for xx in range(x, x + w):
                if not ragged or random.random() < 0.35 + 0.65 * k:
                    px[xx, row] = jit(mix(PALE, color, min(1, 0.35 + k)), 6)
    fill(*f["bottom"], color, 6)


def drips(f, n, color=BLOOD):
    for (x, y, w, h) in sides(f):
        for _ in range(n):
            xx = random.randint(x, x + w - 1)
            start = random.randint(y + h // 3, y + h - 2)
            for yy in range(start, min(y + h, start + random.randint(2, 5))):
                px[xx, yy] = jit(color, 6)


def slash(x, y, w, h, length=None):
    """A cut: a dark red diagonal gash with paler torn edges."""
    if w < 2 or h < 2:
        return
    length = length or min(w, h, random.randint(3, 6))
    sx, sy = random.randint(x, x + w - 1), random.randint(y, y + h - 1)
    dx = random.choice((-1, 1))
    for i in range(length):
        cx, cy = sx + i * dx, sy + i
        if x <= cx < x + w and y <= cy < y + h:
            px[cx, cy] = jit(CUT, 5)
            if y <= cy - 1 < y + h:
                px[cx, cy - 1] = jit(CUT_EDGE, 6)
            if y <= cy + 1 < y + h and random.random() < 0.5:
                px[cx, cy + 1] = jit(BLOOD_DARK, 5)


def cuts(f, count, names=("right", "left", "top", "front", "back")):
    rects = [f[n] for n in names if n in f]
    for _ in range(count):
        slash(*random.choice(rects))


def paint():
    # torso: spine shadow and ribs under the skin, cuts down its flanks
    f = box("torso")
    x, y, w, h = f["top"]
    for yy in range(y, y + h):
        px[x + w // 2, yy] = jit(GRAY)
    cuts(f, 5)
    f = box("chest", PALE2)
    for n in ("right", "left"):
        x, y, w, h = f[n]
        for xx in range(x, x + w, 2):
            for yy in range(y, y + h - 1):
                px[xx, yy] = jit(LIGHT_GRAY, 5)
    x, y, w, h = f["bottom"]
    fill(x, y, w, h, (234, 230, 222), 5)
    cuts(f, 6)
    box("rib", LIGHT_GRAY, 5)
    f = box("spine", GRAY, 6)
    fill(*f["top"], LIGHT_GRAY, 6)
    f = box("spine_small", GRAY, 6)
    fill(*f["top"], LIGHT_GRAY, 6)
    # neck: tendons and one cut
    f = box("neck")
    for n in ("right", "left", "bottom"):
        x, y, w, h = f[n]
        for yy in range(y, y + h):
            px[x + w // 2, yy] = jit(LIGHT_GRAY)
    cuts(f, 2, ("right", "left"))
    # skull: white eyes in grey sockets, a heavy brow, a gash over one eye, the throat dark red underneath
    f = box("skull")
    x, y, w, h = f["front"]
    for xx in range(x, x + w):
        px[xx, y] = jit(GRAY)
    # Two separate eyes, one pixel each, with a dark bridge of bone between them (never touching).
    for cy in (1, 2):
        for cx in range(w):
            px[x + cx, y + cy] = jit(DARK_GRAY, 5)
        for cx in (0, w - 1):  # at the outer corners, wide apart (the snout covers the middle of this face)
            px[x + cx, y + cy] = EYE + (255,)
            ex[x + cx, y + cy] = EYE + (255,)
    for cx in range(2, w - 2):
        px[x + cx, y + 1] = jit(GRAY, 5)  # the bridge between them
    for yy in range(y + 3, y + h):
        for xx in range(x, x + w):
            px[xx, yy] = jit(BLOOD_DARK if yy >= y + 4 else BLOOD, 6)
    fill(*f["bottom"], BLOOD_DARK, 6)
    cuts(f, 2, ("right", "left", "top"))
    # snout: nostril slits, bloody gums, the roof of the mouth
    f = box("snout")
    x, y, w, h = f["top"]
    for yy in (y + 1, y + 2):
        px[x + 1, yy] = jit(DARK_GRAY, 4)
        px[x + w - 2, yy] = jit(DARK_GRAY, 4)
    x, y, w, h = f["bottom"]
    fill(x, y, w, h, BLOOD, 8)
    for yy in range(y, y + h, 2):
        for xx in range(x + 1, x + w - 1):
            px[xx, yy] = jit(BLOOD_DARK, 5)
    for n in ("front", "right", "left"):
        x, y, w, h = f[n]
        for xx in range(x, x + w):
            px[xx, y + h - 1] = jit(BLOOD_BRIGHT, 8)
    cuts(f, 2, ("right", "left"))
    # lower jaw: tongue groove on top, bloody gum line, the tip soaked
    f = box("jaw")
    x, y, w, h = f["top"]
    fill(x, y, w, h, BLOOD, 8)
    for yy in range(y, y + h):
        px[x + w // 2, yy] = jit(BLOOD_DARK, 5)
    for n in ("front", "right", "left"):
        x, y, w, h = f[n]
        for xx in range(x, x + w):
            px[xx, y] = jit(BLOOD_BRIGHT, 8)
    x, y, w, h = f["right"]
    for xx in range(x, x + 5):                     # the front end of the jaw (right face starts at the tip)
        for yy in range(y, y + h):
            px[xx, yy] = jit(BLOOD, 8)
    x, y, w, h = f["left"]
    for xx in range(x + w - 5, x + w):
        for yy in range(y, y + h):
            px[xx, yy] = jit(BLOOD, 8)
    fill(*f["back"], BLOOD_DARK, 5)
    # teeth
    for m, down, bloody in (("fang", True, True), ("utooth", True, False), ("utooth_b", True, True),
                            ("ltooth", False, False), ("ltooth_b", False, True)):
        f = box(m, TOOTH, 4)
        for (x, y, w, h) in sides(f):
            tip = y + h - 1 if down else y
            if bloody:
                px[x, tip] = jit(BLOOD_BRIGHT, 5)
        if bloody:
            fill(*f["bottom" if down else "top"], BLOOD, 4)
    # arms: a cut on each upper arm; blood running down the forearms; red hands and fingers, dark claws
    f = box("uarm")
    toward_end(f, 0.15, GRAY, ragged=False)
    cuts(f, 3, ("right", "left", "front", "back"))
    f = box("farm")
    toward_end(f, 0.4, BLOOD)
    drips(f, 2)
    cuts(f, 2, ("right", "left", "front", "back"))
    box("hand", BLOOD, 8)
    f = box("finger", BLOOD, 8)
    for (x, y, w, h) in sides(f):
        px[x + (0 if w > 1 else 0), y] = jit(PALE2, 6)
    f = box("tip", BLOOD_DARK, 6)
    # legs: a cut on the thigh; shins soaked from the middle down, as if it walked through blood
    f = box("thigh")
    toward_end(f, 0.12, GRAY, ragged=False)
    cuts(f, 3, ("right", "left", "front", "back"))
    f = box("shin")
    toward_end(f, 0.55, BLOOD)
    drips(f, 2, BLOOD_DARK)
    box("foot", BLOOD, 8)
    box("toe", BLOOD_DARK, 6)


# ------------------------------------------------------------------ Java
def fnum(v):
    s = ("%.2f" % v).rstrip("0").rstrip(".")
    if s in ("-0", ""):
        s = "0"
    return s + "F"


def java_part(p, parent, var, lines, depth):
    boxes = p["boxes"]
    b = "CubeListBuilder.create()" + (".mirror()" if p["mirror"] else "")
    for (x, y, z, w, h, d, m) in boxes:
        u, v = AT[m]
        b += "\n                .texOffs(%d, %d).addBox(%s, %s, %s, %d, %d, %d)" % (u, v, fnum(x), fnum(y), fnum(z), w, h, d)
    px_, py_, pz_ = p["pivot"]
    rx, ry, rz = p["rot"]
    pose = "PartPose.offsetAndRotation(%s, %s, %s, %s, %s, %s)" % (fnum(px_), fnum(py_), fnum(pz_), fnum(rx), fnum(ry), fnum(rz))
    lines.append("        PartDefinition %s = %s.addOrReplaceChild(\"%s\", %s,\n                %s);" % (var, parent, p["name"], b, pose))
    for i, c in enumerate(p["children"]):
        java_part(c, var, var + "_" + str(i), lines, depth + 1)


def java():
    lines = ["    // GENERATED by tools/big_lurker_model.py: do not edit by hand (change the script and run it again).",
             "    public static LayerDefinition createBodyLayer() {",
             "        MeshDefinition mesh = new MeshDefinition();",
             "        PartDefinition root = mesh.getRoot();"]
    for i, p in enumerate(PARTS):
        java_part(p, "root", "p" + str(i), lines, 0)
    lines += ["        return LayerDefinition.create(mesh, %d, %d);" % (TEX, TEX), "    }",
              "    // END GENERATED"]
    return "\n".join(lines)


PARTS = shape()
SIZES = material_sizes(PARTS)
AT = pack(SIZES)

if __name__ == "__main__":
    paint()
    out = sys.argv[1]
    img.save(out + "/big_lurker.png")
    eyes.save(out + "/big_lurker_eyes.png")
    code = java()
    for path in sys.argv[2:]:
        src = open(path).read()
        new, n = re.subn(r"    // GENERATED by tools/big_lurker_model\.py.*?    // END GENERATED", lambda _: code, src, flags=re.S)
        if n != 1:
            raise SystemExit("no GENERATED block in " + path)
        open(path, "w").write(new)
        print("wrote", path)
    print("textures:", out)
