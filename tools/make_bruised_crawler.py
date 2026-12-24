"""Makes the beaten-up stray's texture from the pale crawler's: bruises, scabbed cuts and dried blood.

Usage: python3 tools/make_bruised_crawler.py <textures/entity dir>
Reads crawler.png and crawler_eyes.png, writes crawler_bruised.png (same UV layout, so the same model).
"""
import random
import sys
from PIL import Image

d = sys.argv[1].rstrip("/")
base = Image.open(f"{d}/crawler.png").convert("RGBA")
eyes = Image.open(f"{d}/crawler_eyes.png").convert("RGBA")
w, h = base.size
px = base.load()
ep = eyes.load()
rnd = random.Random(1337)


def skin(x, y):
    return 0 <= x < w and 0 <= y < h and px[x, y][3] > 0 and ep[x, y][3] == 0


def mix(c, t, a):
    return tuple(int(c[i] * (1 - a) + t[i] * a) for i in range(3)) + (c[3],)


# Bruises: soft blotches, dark purple in the middle, yellow-green at the edges.
for _ in range(70):
    cx, cy = rnd.randrange(w), rnd.randrange(h)
    r = rnd.uniform(1.8, 4.2)
    for y in range(int(cy - r - 2), int(cy + r + 3)):
        for x in range(int(cx - r - 2), int(cx + r + 3)):
            if not skin(x, y):
                continue
            dd = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5 / r
            if dd < 0.7:
                px[x, y] = mix(px[x, y], (88, 52, 96), 0.85 - dd * 0.35)
            elif dd < 1.25:
                px[x, y] = mix(px[x, y], (150, 152, 86), 0.55 * (1.25 - dd) / 0.55)

# Cuts: short dark-red slashes with a lighter scabbed edge.
for _ in range(40):
    x, y = rnd.randrange(w), rnd.randrange(h)
    dx, dy = rnd.choice([(1, 1), (1, -1), (1, 0), (2, 1), (1, 2)])
    for i in range(rnd.randint(3, 6)):
        if skin(x, y):
            px[x, y] = mix(px[x, y], (96, 10, 12), 0.9)
            if skin(x, y + 1):
                px[x, y + 1] = mix(px[x, y + 1], (150, 60, 58), 0.45)
        x += dx if i % 2 == 0 else 0
        y += dy

# Dried blood smears and grime.
for _ in range(140):
    x, y = rnd.randrange(w), rnd.randrange(h)
    if skin(x, y):
        px[x, y] = mix(px[x, y], (110, 30, 28) if rnd.random() < 0.5 else (90, 84, 76), rnd.uniform(0.3, 0.6))

base.save(f"{d}/crawler_bruised.png")
print("wrote", f"{d}/crawler_bruised.png")
