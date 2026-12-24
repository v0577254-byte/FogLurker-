"""The big one's GeckoLib body (2.6): bones, boxes and a detailed texture, all from this one file.

Usage: python3 tools/geckolib/big_lurker_geo.py TEXTURE_DIR [BigLurkerRig.java ...]
  - paints big_lurker_geo.png and big_lurker_geo_eyes.png into TEXTURE_DIR (4 texels per model pixel)
  - rewrites the GENERATED skeleton block in each BigLurkerRig.java (the bones the animation code moves)
tools/geckolib/spec.py reads model() for Blender and the GeckoLib export.

Compared with the first big model (tools/big_lurker_model.py, still the built-in fallback): a longer body in three
pieces that bend (pelvis, belly, chest), a two-piece neck, shoulders set wide apart with the arms splayed out (they no
longer hide its face), arms long enough to hang to its ankles when it stands, four jointed fingers with claws on each
hand, three clawed toes on each foot, ribs, vertebrae, shoulder blades, hip bones, a brow, cheekbones and two rows of
teeth.

Minecraft model space: pixels, y down, ground at y = 24, the front is -z. The rest pose is the crawl. Limbs are given as
directions in the model's space and aimed (no twist); every limb box runs along its bone's +y.
"""
import math
import random
import re
import sys

import numpy as np

# ------------------------------------------------------------------ bones and boxes
LAYOUT_W = 128   # box-UV layout size in model pixels (the image is SCALE times bigger)
SCALE = 4


def rx(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])


def ry(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])


def rz(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def euler(r):
    return rz(r[2]) @ ry(r[1]) @ rx(r[0])


class Bone:
    def __init__(self, name, pivot, rot, parent=None, mirror=False):
        self.name, self.pivot, self.rot, self.parent, self.mirror = name, list(pivot), list(rot), parent, mirror
        self.boxes, self.children = [], []
        if parent:
            parent.children.append(self)

    def world_rot(self):
        r = euler(self.rot)
        return self.parent.world_rot() @ r if self.parent else r

    def world_point(self, local):
        """A point in this bone's space, in model space (rest pose)."""
        p = euler(self.rot) @ np.array(local, float) + np.array(self.pivot, float)
        return self.parent.world_point(p) if self.parent else p

    def box(self, x, y, z, w, h, d, kind):
        self.boxes.append((x, y, z, w, h, d, kind))
        return self


def aim(parent, direction):
    """Local (xRot, 0, zRot) that points a bone's +y along a direction given in model space (no twist)."""
    d = np.array(direction, float)
    d /= np.linalg.norm(d)
    local = parent.world_rot().T @ d if parent else d
    return [math.asin(max(-1.0, min(1.0, local[2]))), 0.0, math.atan2(-local[0], local[1])]


def aim_back(parent, direction):
    """Local (xRot, yRot, 0) that points a bone's +z (the tail runs backwards) along a direction in model space."""
    d = np.array(direction, float)
    d /= np.linalg.norm(d)
    l = parent.world_rot().T @ d if parent else d
    return [math.asin(max(-1.0, min(1.0, -l[1]))), math.atan2(l[0], l[2]), 0.0]


# The tail: six segments from the hips, thick and square at the root, thin and flattened toward a bony barb at the tip,
# each with a knob of spine on top. (w, h, length)
TAIL = ((4, 3, 8), (3, 3, 8), (3, 2, 7), (3, 2, 7), (2, 2, 6), (2, 2, 6), (2, 1, 5))


def drape(start, seg_dirs_down, lengths, half_heights, ground):
    """Directions for a chain that falls back and down from start until it lies on the ground, then runs along it."""
    out = []
    p = np.array(start, float)
    for (droop, side), length, hh in zip(seg_dirs_down, lengths, half_heights):
        d = np.array([side, droop, 1.0])
        d /= np.linalg.norm(d)
        end = p + d * length
        floor = ground - hh
        if end[1] > floor:   # would go into the ground: tip down only as far as the ground, then lie on it
            dy = max(0.0, floor - p[1])
            flat = math.sqrt(max(1e-6, length * length - dy * dy))
            horiz = np.array([d[0], 0.0, d[2]])
            horiz /= np.linalg.norm(horiz)
            d = horiz * flat / length + np.array([0, dy / length, 0])
            end = p + d * length
        out.append(d)
        p = end
    return out


def tail(pelvis):
    """The tail at rest (the crawl): falling from the hips and lying along the ground behind."""
    root = pelvis.world_point((0, -0.5, 8))
    dirs = drape(root, [(0.9, 0.0)] * len(TAIL), [t[2] for t in TAIL], [t[1] / 2 for t in TAIL], GROUND)
    parent, pivot = pelvis, (0, -0.5, 8)
    for i, ((w, h, length), d) in enumerate(zip(TAIL, dirs)):
        b = Bone("tail%d" % i, pivot, aim_back(parent, d), parent)
        b.box(-w / 2, -h / 2, 0, w, h, length, "tail%d" % i)
        b.box(-0.5, -h / 2 - 1, 1, 1, 1, 2, "nubbin")
        if i == len(TAIL) - 1:   # the barb: a hooked spike of bone on the end, flattened like a blade
            b.box(-1.5, -0.5, length, 3, 1, 2, "barb")
            b.box(-0.5, -0.5, length + 2, 1, 1, 3, "barbtip")
        parent, pivot = b, (0, 0, length)


def limb(name, parent, pivot, direction, length, width, kind, mirror):
    b = Bone(name, pivot, aim(parent, direction), parent, mirror)
    b.box(-width / 2, 0, -width / 2, width, length, width, kind)
    return b


def reach(name, parent, pivot, target, width, kind, mirror):
    """A limb bone from its pivot to a point in model space: aimed at it, as long as the distance (whole pixels)."""
    start = parent.world_point(pivot)
    d = np.array(target, float) - start
    length = int(round(np.linalg.norm(d)))
    return limb(name, parent, pivot, d, length, width, kind, mirror), length


GROUND = 24.0


def arm(chest, s):
    """s = -1 right (x < 0), +1 left. Shoulders wide apart; in the crawl the elbows stand up and out like a mantis."""
    n = "r" if s < 0 else "l"
    m = s > 0
    up = limb("arm_" + n, chest, (s * 5.5, -0.5, -12), (s * 0.45, -0.32, -0.83), 22, 2, "uarm", m)
    up.box(-1.5, 19, -1.5, 3, 3, 3, "elbow")
    up.box(-1, 2, -1.5, 2, 6, 1, "bicep")
    elbow = up.world_point((0, 22, 0))
    fore, fl = reach("forearm_" + n, up, (0, 22, 0), (elbow[0] + s * 1.5, GROUND - 3.2, elbow[2] - 9), 2, "farm", m)
    fore.box(-1.5, fl - 3, -1.5, 3, 2, 3, "wrist")
    hand = Bone("hand_" + n, (0, fl, 0), aim(fore, (s * 0.05, 0.35, -1.0)), fore, m)
    hand.box(-2, 0, -0.5, 4, 4, 1, "palm")
    # Three long fingers and a thumb, two joints each, a claw on the end.
    for i, (fx, spread, length) in enumerate(((-1.5, -0.35, 5), (-0.5, -0.1, 6), (0.5, 0.12, 6), (1.5, 0.5, 3))):
        fx = fx if s < 0 else -fx
        spread = spread * (1 if s < 0 else -1)
        f = Bone("finger_%s%d" % (n, i), (fx, 4 if i < 3 else 1.5, 0), aim(hand, (spread, 0.45, -1.0)), hand, m)
        f.box(-0.5, 0, -0.5, 1, length, 1, "finger%d" % length)
        tip = Bone("finger_%s%d_end" % (n, i), (0, length, 0), [0.55, 0, 0], f, m)
        tip.box(-0.5, 0, -0.5, 1, 4 if i < 3 else 3, 1, "fingertip%d" % (4 if i < 3 else 3))
        tip.box(-0.5, 4 if i < 3 else 3, -0.5, 1, 2, 1, "claw")
    return up


def leg(pelvis, s):
    n = "r" if s < 0 else "l"
    m = s > 0
    thigh = limb("leg_" + n, pelvis, (s * 3.8, 1, 3), (s * 0.22, -0.5, -0.84), 20, 3, "thigh", m)
    thigh.box(-1.5, 18, -1.5, 3, 3, 3, "knee")
    hip = pelvis.world_point((s * 3.8, 1, 3))
    shin, sl = reach("shin_" + n, thigh, (0, 20, 0), (hip[0] + s * 2, GROUND - 1.6, hip[2] - 1), 2, "shin", m)
    foot = Bone("foot_" + n, (0, sl, 0), aim(shin, (0, 0.12, -1.0)), shin, m)
    foot.box(-1.5, -1, -0.5, 3, 6, 2, "foot")
    for i, spread in enumerate((-0.35, 0.0, 0.35)):
        t = Bone("toe_%s%d" % (n, i), ((i - 1) * 1.0 * (1 if s < 0 else -1), 5, 0.5),
                 aim(foot, (spread * (1 if s < 0 else -1), 0.9, -0.25)), foot, m)
        t.box(-0.5, 0, -0.5, 1, 4, 1, "toe")
        t.box(-0.5, 4, -0.5, 1, 2, 1, "claw")
    return thigh


def build():
    pelvis = Bone("pelvis", (0, 5, 12), [0.05, 0, 0])
    pelvis.box(-3.5, -2.5, -1, 7, 5, 9, "pelvis")
    pelvis.box(-4.5, -1.5, 1, 1, 3, 5, "hipbone").box(3.5, -1.5, 1, 1, 3, 5, "hipbone")
    for z in (0, 4):
        pelvis.box(-0.5, -3.5, z, 1, 1, 2, "vertebra")

    belly = Bone("belly", (0, -0.5, -1), [-0.07, 0, 0], pelvis)
    belly.box(-2.5, -2, -11, 5, 4, 11, "belly")
    for z in (-10, -7, -4):
        belly.box(-3.5, -1.5, z, 1, 3, 1, "lowrib").box(2.5, -1.5, z, 1, 3, 1, "lowrib")
    for z in (-10, -6, -2):
        belly.box(-0.5, -3, z, 1, 1, 2, "vertebra")

    chest = Bone("chest", (0, 0, -11), [-0.08, 0, 0], belly)
    chest.box(-4, -3, -14, 8, 7, 14, "ribcage")
    chest.box(-1, 4, -12, 2, 1, 9, "sternum")
    for z in range(-13, -1, 2):
        chest.box(-5, -2.5, z, 1, 6, 1, "rib").box(4, -2.5, z, 1, 6, 1, "rib")
    chest.box(-4.5, -3.5, -12, 3, 1, 6, "scapula").box(1.5, -3.5, -12, 3, 1, 6, "scapula")
    for z in (-13, -9, -5, -1):
        chest.box(-0.5, -4, z, 1, 1, 2, "vertebra")

    neck = Bone("neck", (0, 0, -14), [-0.34, 0, 0], chest)
    neck.box(-1.5, -1.5, -8, 3, 3, 8, "neck")
    neck.box(-0.5, -2.5, -7, 1, 1, 2, "nubbin").box(-0.5, -2.5, -3, 1, 1, 2, "nubbin")
    neck2 = Bone("neck2", (0, 0, -8), [0.22, 0, 0], neck)
    neck2.box(-1, -1, -7, 2, 2, 7, "neck2")
    neck2.box(-0.5, -2, -5, 1, 1, 2, "nubbin")

    head = Bone("head", (0, 0, -7), [0.02, 0, 0.18], neck2)
    head.box(-3, -4.5, -7, 6, 6, 8, "skull")
    head.box(-3.5, -5, -8, 7, 1, 3, "brow")
    head.box(-3.5, -2, -9, 1, 2, 4, "cheek").box(2.5, -2, -9, 1, 2, 4, "cheek")
    head.box(-4, 0, -6, 1, 2, 2, "hinge").box(3, 0, -6, 1, 2, 2, "hinge")     # the jaw hinges, behind the cheeks
    # The upper jaw (snout and upper teeth) on its own hinge, so the whole mouth can gape, not just the lower jaw.
    upper = Bone("upper_jaw", (0, -0.5, -7), [0, 0, 0], head)
    upper.box(-2.5, -1.5, -13, 5, 3, 13, "snout")
    upper.box(-1.5, -2, -13, 3, 1, 3, "noseridge")
    upper.box(-1.5, 1.5, -13, 1, 3, 1, "fang").box(0.5, 1.5, -13, 1, 3, 1, "fang")
    for i, z in enumerate(range(-11, 0, 2)):       # one even row each side: long and short in turn
        kind, h = ("utooth_long", 3) if i % 2 == 0 else ("utooth", 2)
        upper.box(-2.5, 1.5, z, 1, h, 1, kind).box(1.5, 1.5, z, 1, h, 1, kind)
    jaw = Bone("jaw", (0, 1.5, -5), [0.42, 0, 0], head)
    jaw.box(-2.5, 0, -19, 5, 2, 19, "jaw")
    jaw.box(-1.5, -2, -18, 1, 2, 1, "ltooth").box(0.5, -2, -18, 1, 2, 1, "ltooth")
    for i, z in enumerate(range(-16, -2, 2)):       # between the upper ones when it bites down
        kind, h = ("ltooth_long", 3) if i % 2 == 1 else ("ltooth", 2)
        jaw.box(-2.5, -h, z, 1, h, 1, kind).box(1.5, -h, z, 1, h, 1, kind)

    for s in (-1, 1):
        arm(chest, s)
        leg(pelvis, s)
    tail(pelvis)
    return [pelvis]


# ------------------------------------------------------------------ texture layout (one patch per kind and size)
def materials(bones):
    sizes = {}

    def walk(b):
        out = []
        for (x, y, z, w, h, d, kind) in b.boxes:
            mat = "%s_%dx%dx%d" % (kind, w, h, d)
            sizes[mat] = (int(w), int(h), int(d))
            out.append(mat)
        b.mats = out
        for c in b.children:
            walk(c)
    for b in bones:
        walk(b)
    return sizes


def pack(sizes, width):
    order = sorted(sizes, key=lambda m: (-(sizes[m][2] + sizes[m][1]), -(2 * sizes[m][2] + 2 * sizes[m][0]), m))
    x = y = shelf = 0
    at = {}
    for m in order:
        w, h, d = sizes[m]
        pw, ph = 2 * d + 2 * w, d + h
        if x + pw > width:
            x, y, shelf = 0, y + shelf, 0
        at[m] = (x, y)
        x += pw
        shelf = max(shelf, ph)
    height = y + shelf
    return at, int(math.ceil(height / 32.0) * 32)


BONES = build()
SIZES = materials(BONES)
AT, LAYOUT_H = pack(SIZES, LAYOUT_W)


def model():
    """The spec entry (tools/geckolib/spec.py format)."""
    def conv(b):
        return {"name": b.name, "pivot": b.pivot, "rot": b.rot, "mirror": b.mirror,
                "boxes": [{"from": [x, y, z], "size": [w, h, d], "uv": list(AT[m]), "mat": m}
                          for (x, y, z, w, h, d, _k), m in zip(b.boxes, b.mats)],
                "children": [conv(c) for c in b.children]}
    return {"name": "big_lurker", "texture": "big_lurker_geo.png", "eyes": "big_lurker_geo_eyes.png", "extra_textures": [],
            "texture_size": [LAYOUT_W, LAYOUT_H], "bones": [conv(b) for b in BONES]}


def all_bones():
    out = []

    def walk(b):
        out.append(b)
        for c in b.children:
            walk(c)
    for b in BONES:
        walk(b)
    return out


# ------------------------------------------------------------------ painting (4 texels per model pixel)
random.seed(2606)
S = SCALE
PALE = np.array((228, 223, 214), float)
PALE_SHADE = np.array((196, 190, 182), float)
BONE = np.array((236, 232, 220), float)
GRAY = np.array((138, 134, 130), float)
DARK = np.array((70, 66, 64), float)
BLOOD = np.array((132, 10, 16), float)
BLOOD_BRIGHT = np.array((176, 18, 26), float)
BLOOD_DARK = np.array((70, 4, 8), float)
GUM = np.array((150, 40, 46), float)
TOOTH = np.array((238, 234, 218), float)
CLAW = np.array((44, 36, 34), float)
BRUISE = np.array((150, 140, 156), float)
VEIN = np.array((160, 162, 176), float)


def faces(u, v, w, h, d):
    """Box-UV face rectangles (layout pixels): x, y, w, h."""
    return {"up": (u + d, v, w, d), "down": (u + d + w, v, w, d), "west": (u, v + d, d, h),
            "north": (u + d, v + d, w, h), "east": (u + d + w, v + d, d, h), "south": (u + 2 * d + w, v + d, w, h)}


class Canvas:
    def __init__(self, w, h):
        self.rgb = np.zeros((h, w, 3), float)
        self.a = np.zeros((h, w), float)
        self.glow = np.zeros((h, w, 4), float)

    def region(self, r):
        x, y, w, h = r
        return slice(int(y * S), int((y + h) * S)), slice(int(x * S), int((x + w) * S))

    def fill(self, r, color, noise=6.0, shade_edges=0.10):
        ys, xs = self.region(r)
        hh, ww = ys.stop - ys.start, xs.stop - xs.start
        if hh <= 0 or ww <= 0:
            return
        base = np.tile(color, (hh, ww, 1))
        base += np.random.normal(0, noise, (hh, ww, 1))
        # soft darkening toward the patch edges (the box's corners read as rounded flesh, not flat plastic)
        yy = np.minimum(np.arange(hh), np.arange(hh)[::-1])[:, None] / max(1.0, S * 1.0)
        xx = np.minimum(np.arange(ww), np.arange(ww)[::-1])[None, :] / max(1.0, S * 1.0)
        edge = np.clip(np.minimum(yy, xx), 0, 1)
        base *= (1 - shade_edges * (1 - edge))[..., None]
        self.rgb[ys, xs] = base
        self.a[ys, xs] = 255

    def blend(self, r, color, mask):
        """Mixes a colour into a face, weighted by mask (same shape as the face region, 0..1)."""
        ys, xs = self.region(r)
        cur = self.rgb[ys, xs]
        m = np.clip(mask, 0, 1)[..., None]
        noise = np.random.normal(0, 5, cur.shape[:2] + (1,))
        self.rgb[ys, xs] = cur * (1 - m) + (color + noise) * m

    def shape(self, r):
        ys, xs = self.region(r)
        return ys.stop - ys.start, xs.stop - xs.start

    def line(self, r, p0, p1, color, width=1.0, alpha=1.0):
        h, w = self.shape(r)
        yy, xx = np.mgrid[0:h, 0:w]
        p0, p1 = np.array(p0, float), np.array(p1, float)
        d = p1 - p0
        t = np.clip(((xx - p0[0]) * d[0] + (yy - p0[1]) * d[1]) / max(1e-6, d @ d), 0, 1)
        dist = np.hypot(xx - (p0[0] + t * d[0]), yy - (p0[1] + t * d[1]))
        self.blend(r, color, alpha * np.clip(width - dist + 0.5, 0, 1))

    def save(self, path, glow_path):
        from PIL import Image
        img = np.dstack([np.clip(self.rgb, 0, 255), self.a]).astype(np.uint8)
        Image.fromarray(img, "RGBA").save(path)
        Image.fromarray(np.clip(self.glow, 0, 255).astype(np.uint8), "RGBA").save(glow_path)


def gradient_down(h, w, start, end):
    """0 above start (a fraction of the height), rising to 1 at end, ragged."""
    y = np.arange(h)[:, None] / max(1, h - 1)
    ragged = np.random.normal(0, 0.05, (1, w)) + 0.06 * np.sin(np.arange(w)[None, :] * 1.7)
    return np.clip((y - start + ragged) / max(1e-3, end - start), 0, 1)


def drips(c, r, n, color, top=0.3):
    h, w = c.shape(r)
    for _ in range(n):
        x = random.uniform(1, w - 2)
        y0 = random.uniform(top * h, 0.8 * h)
        y1 = min(h - 1, y0 + random.uniform(0.15, 0.4) * h)
        c.line(r, (x, y0), (x + random.uniform(-0.6, 0.6), y1), color, width=random.uniform(0.6, 1.2))


def cut(c, r):
    h, w = c.shape(r)
    if h < 6 or w < 6:
        return
    L = random.uniform(0.3, 0.7) * min(h, w * 2)
    x0, y0 = random.uniform(0, w), random.uniform(0, h)
    ang = random.uniform(0.4, 1.2) * random.choice((-1, 1))
    x1, y1 = x0 + math.cos(ang) * L, y0 + math.sin(ang) * L
    c.line(r, (x0, y0 - 1), (x1, y1 - 1), np.array((214, 160, 158)), width=1.0)
    c.line(r, (x0, y0), (x1, y1), BLOOD_DARK, width=1.1)
    c.line(r, (x0, y0 + 1), (x1, y1 + 1), BLOOD, width=0.7, alpha=0.7)


def veins(c, r, n=2):
    h, w = c.shape(r)
    for _ in range(n):
        x, y = random.uniform(0, w), random.uniform(0, h * 0.3)
        for _ in range(4):
            nx, ny = x + random.uniform(-2, 2), y + random.uniform(h * 0.1, h * 0.25)
            c.line(r, (x, y), (nx, ny), VEIN, width=0.5, alpha=0.5)
            x, y = nx, ny


def bruise(c, r):
    h, w = c.shape(r)
    cy, cx = random.uniform(0, h), random.uniform(0, w)
    rad = random.uniform(2, 5)
    yy, xx = np.mgrid[0:h, 0:w]
    c.blend(r, BRUISE, 0.45 * np.clip(1 - np.hypot(yy - cy, xx - cx) / rad, 0, 1))


SIDES = ("west", "north", "east", "south")


def paint():
    np.random.seed(2606)
    c = Canvas(LAYOUT_W * S, LAYOUT_H * S)
    for mat, (u, v) in AT.items():
        w, h, d = SIZES[mat]
        kind = mat.rsplit("_", 1)[0]
        kind = {"utooth_long": "utooth", "ltooth_long": "ltooth"}.get(kind, kind)
        f = faces(u, v, w, h, d)
        base = {"vertebra": BONE, "nubbin": BONE, "rib": PALE_SHADE, "lowrib": PALE_SHADE, "scapula": BONE,
                "hipbone": BONE, "barb": BONE, "barbtip": CLAW, "elbow": PALE_SHADE, "knee": PALE_SHADE, "wrist": PALE_SHADE,
                "fang": TOOTH, "utooth": TOOTH, "ltooth": TOOTH, "claw": CLAW, "sternum": BONE, "hinge": PALE_SHADE}.get(kind, PALE)
        for r in f.values():
            c.fill(r, base, noise=5 if kind in ("claw",) else 7)
        if kind in ("pelvis", "belly", "ribcage", "neck", "neck2", "thigh", "uarm"):
            for n in ("west", "east", "up"):
                if random.random() < 0.85:
                    cut(c, f[n])
            for n in ("west", "east"):
                veins(c, f[n], 2)
            if random.random() < 0.6:
                bruise(c, f[random.choice(("west", "east"))])
        if kind == "ribcage":
            for n in ("west", "east"):   # ribs showing through the skin
                h_, w_ = c.shape(f[n])
                for k in range(1, 7):
                    xk = w_ * k / 7
                    c.line(f[n], (xk, 2), (xk - 2, h_ - 3), PALE_SHADE * 0.85, width=1.2, alpha=0.8)
            c.blend(f["down"], np.array((206, 196, 188)), np.ones(c.shape(f["down"])) * 0.6)
        if kind in ("belly", "pelvis"):
            c.blend(f["down"], np.array((206, 196, 188)), np.ones(c.shape(f["down"])) * 0.5)
        if kind.startswith("tail"):   # pale like the body, the underside scraped dirty and bloody from dragging
            DIRT = np.array((92, 70, 58), float)
            c.blend(f["down"], DIRT, np.ones(c.shape(f["down"])) * 0.75)
            h_, w_ = c.shape(f["down"])
            c.blend(f["down"], BLOOD_DARK, (np.random.rand(h_, w_) > 0.75) * 0.8)
            for n in ("west", "east", "north", "south"):
                h_, w_ = c.shape(f[n])
                c.blend(f[n], DIRT, gradient_down(h_, w_, 0.55, 1.15) * 0.8)
            for n in ("west", "east", "up"):
                if random.random() < 0.6:
                    cut(c, f[n])
        if kind in ("vertebra", "nubbin", "rib", "lowrib", "scapula", "hipbone", "barb", "sternum"):
            for r in f.values():
                h_, w_ = c.shape(r)
                c.blend(r, GRAY, gradient_down(h_, w_, 0.55, 1.2) * 0.6)
        if kind in ("elbow", "knee", "wrist"):
            for r in f.values():
                h_, w_ = c.shape(r)
                c.blend(r, GRAY, np.full((h_, w_), 0.25))
        if kind == "farm":     # blood running down the forearm from the hand
            for n in SIDES:
                h_, w_ = c.shape(f[n])
                c.blend(f[n], BLOOD, gradient_down(h_, w_, 0.45, 0.95))
                drips(c, f[n], 2, BLOOD_DARK, 0.3)
            c.fill(f["down"], BLOOD, 8)
            cut(c, f["west"])
        if kind == "shin":     # walked through blood
            for n in SIDES:
                h_, w_ = c.shape(f[n])
                c.blend(f[n], BLOOD, gradient_down(h_, w_, 0.35, 0.85))
                drips(c, f[n], 2, BLOOD_DARK, 0.2)
            c.fill(f["down"], BLOOD_DARK, 8)
        if kind in ("palm", "foot"):
            for r in f.values():
                c.fill(r, BLOOD, 10)
                h_, w_ = c.shape(r)
                c.blend(r, BLOOD_DARK, np.random.rand(h_, w_) > 0.7)
        if kind in ("finger5", "finger6", "finger3", "fingertip4", "fingertip3", "toe"):
            for r in f.values():
                c.fill(r, BLOOD, 10)
                h_, w_ = c.shape(r)
                c.blend(r, BLOOD_DARK, gradient_down(h_, w_, 0.6, 1.0) * 0.7)
                for k in range(1, 3):   # knuckle creases
                    c.line(r, (0, h_ * k / 3), (w_, h_ * k / 3), BLOOD_DARK, width=0.5, alpha=0.6)
        if kind == "claw":
            for r in f.values():
                h_, w_ = c.shape(r)
                c.blend(r, np.array((90, 20, 20)), gradient_down(h_, w_, -0.2, 0.5)[::-1] * 0.5)
        if kind in ("fang", "utooth", "ltooth"):
            for r in f.values():
                h_, w_ = c.shape(r)
                g = gradient_down(h_, w_, 0.0, 1.0)
                c.blend(r, np.array((206, 196, 150)), (g if kind == "ltooth" else g[::-1]) * 0.35)   # yellow at the gum
                if random.random() < 0.5:
                    c.blend(r, BLOOD_BRIGHT, (g[::-1] if kind == "ltooth" else g) > 0.75)
        if kind == "skull":
            for n in ("west", "east", "up"):
                cut(c, f[n])
            # the face: deep sockets at the outer corners with the eyes in them, a dark brow line, the throat red
            r = f["north"]
            h_, w_ = c.shape(r)
            c.blend(r, DARK, np.pad(np.ones((int(S * 1.6), w_)), ((int(S * 0.7), h_ - int(S * 0.7) - int(S * 1.6)), (0, 0))) * 0.8)
            for cx in (S * 0.95, w_ - S * 0.95):          # two eyes, wide apart, with a faint glow round each
                yy, xx = np.mgrid[0:h_, 0:w_]
                dist = np.hypot((yy - S * 1.55) / (S * 0.62), (xx - cx) / (S * 0.8))
                eye = dist < 1
                c.blend(r, np.array((255, 255, 255)), eye.astype(float))
                ys, xs = c.region(r)
                glow = c.glow[ys, xs]
                halo = np.clip(1.9 - dist, 0, 1) * (dist >= 1)
                glow[..., :3] = np.maximum(glow[..., :3], (halo * 70)[..., None])
                glow[..., 3] = np.maximum(glow[..., 3], halo * 255)
                glow[eye] = (255, 255, 255, 255)
            low = np.zeros((h_, w_))
            low[int(S * 3.2):, :] = 1
            c.blend(r, BLOOD_DARK, low)
            c.fill(f["down"], BLOOD_DARK, 8)
        if kind == "brow":
            for r in f.values():
                h_, w_ = c.shape(r)
                c.blend(r, GRAY, np.full((h_, w_), 0.3))
        if kind == "snout":
            c.fill(f["down"], BLOOD, 10)                     # the roof of the mouth, ridged
            h_, w_ = c.shape(f["down"])
            for k in range(2, h_, 6):
                c.line(f["down"], (2, k), (w_ - 2, k), BLOOD_DARK, width=1.2)
            for n in ("west", "east", "north"):
                h_, w_ = c.shape(f[n])
                c.blend(f[n], GUM, gradient_down(h_, w_, 0.7, 1.0))
            h_, w_ = c.shape(f["up"])
            for nx in (w_ * 0.3, w_ * 0.7):                  # nostril slits at the tip
                c.line(f["up"], (nx, h_ - 2), (nx, h_ - S * 2), DARK, width=1.0)
            cut(c, f["west"])
        if kind == "noseridge":
            for r in f.values():
                h_, w_ = c.shape(r)
                c.blend(r, GRAY, np.full((h_, w_), 0.2))
        if kind == "jaw":
            c.fill(f["up"], BLOOD, 10)                       # tongue groove and gums
            h_, w_ = c.shape(f["up"])
            c.line(f["up"], (w_ / 2, 0), (w_ / 2, h_), BLOOD_DARK, width=2)
            for n in ("west", "east", "north"):
                h_, w_ = c.shape(f[n])
                c.blend(f[n], GUM, gradient_down(h_, w_, 0.0, 0.3)[::-1] * 0.9)
            for n in ("west", "east"):                       # the tip soaked in blood
                h_, w_ = c.shape(f[n])
                xx = np.arange(w_)[None, :] / max(1, w_ - 1)
                tip = xx if n == "east" else 1 - xx
                c.blend(f[n], BLOOD, np.clip((tip - 0.7) / 0.3, 0, 1) * np.ones((h_, 1)))
            c.fill(f["south"], BLOOD_DARK, 6)
        if kind == "cheek":
            for r in f.values():
                h_, w_ = c.shape(r)
                c.blend(r, GRAY, np.full((h_, w_), 0.15))
    return c


# ------------------------------------------------------------------ Java: the skeleton the animation code moves
def fnum(v):
    s = ("%.4f" % v).rstrip("0").rstrip(".")
    return ("0" if s in ("-0", "") else s) + "F"


def java():
    bones = all_bones()
    index = {b.name: i for i, b in enumerate(bones)}
    lines = ["    // GENERATED by tools/geckolib/big_lurker_geo.py: do not edit by hand (change the script and run it again).",
             "    // The bones of the GeckoLib body in its rest pose (the crawl), without boxes: the animation moves these and",
             "    // GeoBody moves the GeckoLib bones of the same names by as much.",
             "    static final String[] BONES = {"]
    for k in range(0, len(bones), 8):
        lines.append("            " + ", ".join('"%s"' % b.name for b in bones[k:k + 8]) + ",")
    lines.append("    };")
    lines.append("    static final int[] PARENT = {" + ", ".join(str(index[b.parent.name] if b.parent else -1) for b in bones) + "};")
    lines += ["",
              "    static LayerDefinition createSkeleton() {",
              "        MeshDefinition mesh = new MeshDefinition();",
              "        PartDefinition root = mesh.getRoot();"]
    count = [0]

    def walk(b, parent):
        var = "b%d" % count[0]
        count[0] += 1
        p, r = b.pivot, b.rot
        lines.append('        PartDefinition %s = %s.addOrReplaceChild("%s", CubeListBuilder.create(), '
                     'PartPose.offsetAndRotation(%s, %s, %s, %s, %s, %s));'
                     % (var, parent, b.name, fnum(p[0]), fnum(p[1]), fnum(p[2]), fnum(r[0]), fnum(r[1]), fnum(r[2])))
        for ch in b.children:
            walk(ch, var)
    for b in BONES:
        walk(b, "root")
    lines += ["        return LayerDefinition.create(mesh, %d, %d);" % (LAYOUT_W, LAYOUT_H), "    }", "    // END GENERATED"]
    return "\n".join(lines)


if __name__ == "__main__":
    out = sys.argv[1]
    canvas = paint()
    canvas.save(out + "/big_lurker_geo.png", out + "/big_lurker_geo_eyes.png")
    print("texture %dx%d (layout %dx%d), %d bones, %d boxes, %d patches"
          % (LAYOUT_W * S, LAYOUT_H * S, LAYOUT_W, LAYOUT_H, len(all_bones()), sum(len(b.boxes) for b in all_bones()), len(SIZES)))
    code = java()
    for path in sys.argv[2:]:
        src = open(path).read()
        new, n = re.subn(r"    // GENERATED by tools/geckolib/big_lurker_geo\.py.*?    // END GENERATED", lambda _: code, src, flags=re.S)
        if n != 1:
            raise SystemExit("no GENERATED block in " + path)
        open(path, "w").write(new)
        print("wrote", path)
