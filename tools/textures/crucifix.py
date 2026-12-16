"""Draws the Crucifix item texture (64x64, original): an old cast-metal cross with a silver (iron) upright and side
arms of copper gone slightly green with age, as it is crafted (iron down the middle, copper across); budded (three-lobed)
ends, a recessed silver disc behind the crossing with a copper rim, a copper rivet at its heart, and a raised border
along every beam. Every pixel is computed here from simple shapes, an emboss (light from the upper left) and a
fixed-seed wear pattern; no image is copied.

Two of them, the same shapes: the Crucifix as crafted (new: clean iron and bright copper, no rust, no patina) and the
Abandoned Crucifix found in churches (old: rusted iron, copper gone green, pitted and worn).

Run from the repository root: python3 tools/textures/crucifix.py [OUT_DIR]   (writes crucifix.png and
abandoned_crucifix.png; by default into the mod's item textures)"""
import math
import os
import random
import sys

from PIL import Image

OUT_DIR = sys.argv[1] if len(sys.argv) > 1 else os.path.join(
    os.path.dirname(__file__), "..", "..", "src", "main", "resources", "assets", "foglurker", "textures", "item")

S = 64
CX, CY = 32.0, 22.5  # where the beams cross: short arms above and to the sides, a long foot (a Latin cross)
HALF = 3.0  # half the width of a beam (6 pixels)
DISC = 8.5  # the disc behind the crossing
LOBE, SIDE_LOBE = 3.7, 2.9
TOP_END, FOOT_END, ARM_REACH = 4.4, 59.4, 17.5  # where the lobes sit: top, foot, and how far out each side arm goes

# Two metals, each from deep shadow to where hands have worn it bright: silver (iron) and copper.
SILVER = dict(outline=(24, 26, 31), deep=(66, 70, 79), face=(112, 117, 127), base=(152, 158, 168),
              edge=(198, 204, 213), worn=(232, 236, 242), glint=(255, 255, 255))
COPPER = dict(outline=(38, 20, 13), deep=(96, 50, 32), face=(132, 74, 48), base=(176, 102, 66),
              edge=(214, 138, 94), worn=(240, 176, 128), glint=(255, 226, 196))
PATINA = (92, 156, 128)  # the green of old copper, where it gathers
VERDIGRIS = (128, 186, 156)  # its lighter crust, on the oldest
RUST = (146, 78, 38)  # iron's rust...
RUST_DARK = (98, 50, 26)  # ...and where it has eaten in


def dist(x, y, cx, cy):
    return math.hypot(x + 0.5 - cx, y + 0.5 - cy)


ENDS = [  # (end x, end y, direction out)
    (CX, TOP_END, 0, -1),
    (CX, FOOT_END, 0, 1),
    (CX - ARM_REACH, CY, -1, 0),
    (CX + ARM_REACH, CY, 1, 0),
]


def in_lobes(x, y):
    for ex, ey, dx, dy in ENDS:
        px, py = -dy, dx
        if dist(x, y, ex, ey) <= LOBE:
            return True
        for side in (1, -1):
            if dist(x, y, ex - dx * 3.0 + px * side * 4.8, ey - dy * 3.0 + py * side * 4.8) <= SIDE_LOBE:
                return True
    return False


def in_beam(x, y):
    fx, fy = x + 0.5, y + 0.5
    return (abs(fx - CX) <= HALF and TOP_END <= fy <= FOOT_END) or (abs(fy - CY) <= HALF and CX - ARM_REACH <= fx <= CX + ARM_REACH)


def in_disc(x, y):
    return dist(x, y, CX, CY) <= DISC


def copper(x, y):
    """The side arms and their lobes (not where the upright crosses over them)."""
    fx = x + 0.5
    if abs(fx - CX) <= HALF + 0.01:
        return False  # the upright runs over the crossing
    for ex, ey, dx, dy in ENDS[2:]:
        if dist(x, y, ex, ey) <= LOBE + 0.01:
            return True
        for side in (1, -1):
            if dist(x, y, ex - dx * 3.0 + -dy * side * 4.8, ey - dy * 3.0 + dx * side * 4.8) <= SIDE_LOBE + 0.01:
                return True
    fy = y + 0.5
    return abs(fy - CY) <= HALF and CX - ARM_REACH <= fx <= CX + ARM_REACH and not in_disc_only(x, y)


def in_disc_only(x, y):
    return False


def part(x, y):
    """What is at this pixel: 'cross' (beams and lobes, in front), 'disc' (behind), or None."""
    if not (0 <= x < S and 0 <= y < S):
        return None
    if in_beam(x, y) or in_lobes(x, y):
        return "cross"
    if in_disc(x, y):
        return "disc"
    return None


def edge_distance(which):
    """Steps (4-neighbour) from each pixel of a part to that part's edge: for the bevels and the raised border."""
    inf = 99
    d = [[inf] * S for _ in range(S)]
    frontier = []
    for y in range(S):
        for x in range(S):
            if part(x, y) == which and any(part(x + dx, y + dy) != which for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                d[y][x] = 1
                frontier.append((x, y))
    while frontier:
        nxt = []
        for x, y in frontier:
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nx, ny = x + dx, y + dy
                if 0 <= nx < S and 0 <= ny < S and part(nx, ny) == which and d[ny][nx] > d[y][x] + 1:
                    d[ny][nx] = d[y][x] + 1
                    nxt.append((nx, ny))
        frontier = nxt
    return d


CROSS_D = edge_distance("cross")


def height(x, y):
    """A height map for the emboss: the cross stands proud with a raised border; the disc is set back, its rim raised."""
    p = part(x, y)
    if p == "cross":
        d = CROSS_D[y][x]
        h = 6.0 + min(d, 3)
        if d in (3, 4):
            h += 1.5
        return h
    if p == "disc":
        return 4.5 if dist(x, y, CX, CY) > DISC - 1.8 else 2.0
    return 0.0


def shade(c, k):
    return tuple(max(0, min(255, int(round(v * k)))) for v in c)


def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


def draw(old):
    """The Crucifix: {@code old} False as crafted (clean), True as found in a church (rusted, green, pitted)."""
    rnd = random.Random(1225)
    im = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    for y in range(S):
        for x in range(S):
            p = part(x, y)
            if p is None:
                continue
            cu = p == "cross" and copper(x, y)
            rim = p == "disc" and dist(x, y, CX, CY) > DISC - 1.8
            pal = COPPER if (cu or rim) else SILVER
            # The edge of the whole piece: a dark outline, as items have.
            if any(part(x + dx, y + dy) is None for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                im.putpixel((x, y), pal["outline"] + (255,))
                continue
            if p == "disc" and any(part(x + dx, y + dy) == "cross" for dx, dy in ((-1, 0), (0, -1), (-1, -1))):
                im.putpixel((x, y), pal["deep"] + (255,))  # the cross's shadow falling on the disc
                continue
            base = pal["base"] if (p == "cross" or rim) else pal["face"]
            # Emboss: a slope towards the light (upper left) brightens, away from it darkens.
            slope = height(x - 1, y - 1) - height(x + 1, y + 1)
            if slope > 0:
                c = mix(base, pal["worn"] if slope >= 3 else pal["edge"], 0.35 + 0.15 * slope)
            elif slope < 0:
                c = mix(base, pal["deep"], 0.25 - 0.12 * slope)
            else:
                c = base
            # A sunken line down the middle of each beam (the cast groove), not through the crossing or the lobes.
            fx, fy = x + 0.5, y + 0.5
            groove = p == "cross" and not in_disc(x, y) and not in_lobes(x, y) and in_beam(x, y) and (
                    (abs(fx - CX) < 0.8 and abs(fy - CY) > HALF) or (abs(fy - CY) < 0.8 and abs(fx - CX) > HALF))
            if groove:
                c = mix(c, pal["deep"], 0.6)
            n = rnd.random()
            m = rnd.random()
            if old:
                # Years in a ruined church: copper gone green (thickest in the hollows), iron rusted in blotches...
                blotch = (math.sin(x * 0.9 + y * 0.35) + math.sin(y * 0.7 - x * 0.45) + 2 * m) > 2.2
                if cu or rim:
                    if groove or slope < 0:
                        c = mix(c, PATINA, 0.7)
                    elif blotch:
                        c = mix(c, VERDIGRIS if n < 0.4 else PATINA, 0.6)
                    elif n < 0.25:
                        c = mix(c, PATINA, 0.4)
                else:
                    if groove or slope < -1:
                        c = mix(c, RUST_DARK, 0.6)
                    elif blotch:
                        c = mix(c, RUST if n < 0.6 else RUST_DARK, 0.55)
                    elif n < 0.2:
                        c = mix(c, RUST, 0.35)
                # ...dulled, and pitted all over.
                c = shade(c, 0.86 - 0.14 * y / (S - 1))
                if m < 0.16:
                    c = shade(c, 0.75)
            else:
                # As crafted: clean metal with a polished sheen, top to bottom.
                c = shade(c, 1.08 - 0.12 * y / (S - 1))
                if p == "cross" and n > 0.985:
                    c = mix(c, pal["worn"], 0.4)  # (a catch of light here and there)
            im.putpixel((x, y), c + (255,))

    # The copper rivet where the beams cross: a round head with a bright highlight and a dark underside.
    for y in range(S):
        for x in range(S):
            r = dist(x, y, CX, CY)
            if r <= 2.6:
                c = COPPER["base"] if r > 1.8 else COPPER["edge"]
                if (x + 0.5 - CX) + (y + 0.5 - CY) > 1.2:
                    c = COPPER["deep"]
                if old:
                    c = shade(mix(c, PATINA, 0.55), 0.85)
                im.putpixel((x, y), c + (255,))
    if old:
        return im  # (no glints on the old one: rust does not shine)
    im.putpixel((int(CX) - 1, int(CY) - 1), COPPER["glint"] + (255,))
    # Glints where the light catches the silver top lobe and the copper left arm.
    for (gx, gy), pal in (((30, 1), SILVER), ((31, 1), SILVER), ((12, 20), COPPER), ((29, 14), SILVER)):
        px = im.getpixel((gx, gy))
        if px[3] and px[:3] not in (SILVER["outline"], COPPER["outline"]):
            im.putpixel((gx, gy), pal["glint"] + (255,))
    return im


for name, old in (("crucifix.png", False), ("abandoned_crucifix.png", True)):
    out = os.path.join(OUT_DIR, name)
    draw(old).save(out)
    print("wrote", out)
