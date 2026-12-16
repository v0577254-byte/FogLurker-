"""Draws the Crucifix item texture (64x64, original): an old cast-metal cross of dark bronze with worn copper edges,
budded (three-lobed) ends, a recessed disc behind the crossing with a raised rim, a rivet at its heart, and a raised
border along every beam. Every pixel is computed here from simple shapes, an emboss (light from the upper left) and a
fixed-seed wear pattern; no image is copied.

Run from the repository root: python3 tools/textures/crucifix.py [OUT.png]"""
import math
import os
import random
import sys

from PIL import Image

OUT = sys.argv[1] if len(sys.argv) > 1 else os.path.join(
    os.path.dirname(__file__), "..", "..", "src", "main", "resources", "assets", "foglurker", "textures", "item", "crucifix.png")

S = 64
CX, CY = 32.0, 22.5  # where the beams cross: short arms above and to the sides, a long foot (a Latin cross)
HALF = 3.0  # half the width of a beam (6 pixels)
DISC = 8.5  # the disc behind the crossing
LOBE, SIDE_LOBE = 3.7, 2.9
TOP_END, FOOT_END, ARM_REACH = 4.4, 59.4, 17.5  # where the lobes sit: top, foot, and how far out each side arm goes

# Dark bronze, from deep shadow to the copper that shows where hands have worn it.
OUTLINE = (30, 19, 13)
DEEP = (60, 39, 27)
DISC_FACE = (88, 58, 40)
BASE = (128, 86, 57)
EDGE = (178, 124, 82)
WORN = (222, 166, 114)
GLINT = (250, 218, 172)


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


rnd = random.Random(1225)
im = Image.new("RGBA", (S, S), (0, 0, 0, 0))
for y in range(S):
    for x in range(S):
        p = part(x, y)
        if p is None:
            continue
        # The edge of the whole piece: a dark outline, as items have.
        if any(part(x + dx, y + dy) is None for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
            im.putpixel((x, y), OUTLINE + (255,))
            continue
        if p == "disc" and any(part(x + dx, y + dy) == "cross" for dx, dy in ((-1, 0), (0, -1), (-1, -1))):
            im.putpixel((x, y), DEEP + (255,))  # the cross's shadow falling on the disc
            continue
        base = BASE if p == "cross" else (DISC_FACE if dist(x, y, CX, CY) <= DISC - 1.8 else BASE)
        # Emboss: a slope towards the light (upper left) brightens, away from it darkens.
        slope = height(x - 1, y - 1) - height(x + 1, y + 1)
        if slope > 0:
            c = mix(base, WORN if slope >= 3 else EDGE, 0.35 + 0.15 * slope)
        elif slope < 0:
            c = mix(base, DEEP, 0.25 - 0.12 * slope)
        else:
            c = base
        # A sunken line down the middle of each beam (the cast groove), not through the crossing or the lobes.
        fx, fy = x + 0.5, y + 0.5
        if p == "cross" and not in_disc(x, y) and not in_lobes(x, y) and in_beam(x, y) and (
                (abs(fx - CX) < 0.8 and abs(fy - CY) > HALF) or (abs(fy - CY) < 0.8 and abs(fx - CX) > HALF)):
            c = mix(c, DEEP, 0.6)
        # A sheen from top to bottom, as on polished metal...
        c = shade(c, 1.08 - 0.20 * y / (S - 1))
        # ...and wear: pits on the disc, rubbed bright spots on the cross where it is held.
        n = rnd.random()
        if p == "disc" and n < 0.10:
            c = shade(c, 0.8)
        elif p == "cross" and n > 0.965:
            c = mix(c, WORN, 0.35)
        elif n < 0.04:
            c = shade(c, 0.88)
        im.putpixel((x, y), c + (255,))

# The rivet where the beams cross: a round head with a bright highlight and a dark underside.
for y in range(S):
    for x in range(S):
        r = dist(x, y, CX, CY)
        if r <= 2.6:
            c = BASE if r > 1.8 else EDGE
            if (x + 0.5 - CX) + (y + 0.5 - CY) > 1.2:
                c = DEEP
            im.putpixel((x, y), c + (255,))
im.putpixel((int(CX) - 1, int(CY) - 1), GLINT + (255,))
# Glints where the light catches the top lobe and the left arm.
for gx, gy in ((30, 1), (31, 1), (12, 20), (26, 16)):
    if im.getpixel((gx, gy))[3] and im.getpixel((gx, gy))[:3] != OUTLINE:
        im.putpixel((gx, gy), GLINT + (255,))
im.save(OUT)
print("wrote", OUT)
