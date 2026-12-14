"""Draws the Corrupted Present (Christmas update, feature 11): a gift box in faded, stained wrapping, tied with a black
ribbon that frays into grey fog. 16x16 side, top and bottom, plus the bow. Original; no source image. Deterministic.

  python3 tools/textures/corrupted_present.py [RESOURCES_DIR ...]   (default: the Forge resources)
"""
import os
import random
import sys

from PIL import Image

PAPER = [(92, 24, 30), (104, 30, 36), (84, 20, 27), (98, 34, 38)]  # an old, dull red
STAIN = (58, 46, 52)       # grey-purple stains where the fog got in
PATTERN = (150, 136, 128)  # a faded pale pattern: little eyes, not snowflakes
RIBBON = [(22, 20, 26), (30, 27, 35), (18, 16, 22)]
FRAY = (96, 92, 104)


def paper(rng, img, stains):
    px = img.load()
    for y in range(16):
        for x in range(16):
            px[x, y] = rng.choice(PAPER) + (255,)
    # A faded pattern of small "eyes" in a loose grid.
    for gy in range(2, 16, 6):
        for gx in range(1 + (gy // 6) % 2 * 3, 16, 6):
            for dx, dy in ((0, 0), (1, 0), (2, 0), (1, -1), (1, 1)):
                x, y = gx + dx, gy + dy
                if 0 <= x < 16 and 0 <= y < 16 and rng.random() < 0.8:
                    px[x, y] = (PATTERN if (dx, dy) != (1, 0) else (30, 20, 24)) + (255,)
    # Stains: soft blotches of grey-purple.
    for _ in range(stains):
        cx, cy, r = rng.randrange(16), rng.randrange(16), rng.uniform(1.2, 2.6)
        for y in range(16):
            for x in range(16):
                d = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
                if d < r and rng.random() < 1.1 - d / r:
                    o = px[x, y]
                    t = 0.65
                    px[x, y] = tuple(int(o[i] * (1 - t) + STAIN[i] * t) for i in range(3)) + (255,)
    return px


def ribbon_v(rng, px, x0=7, w=2):
    for y in range(16):
        for x in range(x0, x0 + w):
            px[x, y] = rng.choice(RIBBON) + (255,)
        if rng.random() < 0.25:  # frayed threads at its edges
            px[x0 - 1 if rng.random() < 0.5 else x0 + w, y] = FRAY + (255,)


def ribbon_h(rng, px, y0=7, w=2):
    for x in range(16):
        for y in range(y0, y0 + w):
            px[x, y] = rng.choice(RIBBON) + (255,)
        if rng.random() < 0.25:
            px[x, y0 - 1 if rng.random() < 0.5 else y0 + w] = FRAY + (255,)


def side(rng):
    img = Image.new("RGBA", (16, 16))
    px = paper(rng, img, 3)
    ribbon_v(rng, px)
    return img


def top(rng):
    img = Image.new("RGBA", (16, 16))
    px = paper(rng, img, 2)
    ribbon_v(rng, px)
    ribbon_h(rng, px)
    return img


def bottom(rng):
    img = Image.new("RGBA", (16, 16))
    px = paper(rng, img, 5)
    ribbon_v(rng, px)
    ribbon_h(rng, px)
    for y in range(16):  # darker underneath
        for x in range(16):
            o = px[x, y]
            px[x, y] = (int(o[0] * 0.7), int(o[1] * 0.7), int(o[2] * 0.7), 255)
    return img


def bow(rng):
    """The bow's texture: black ribbon loops with grey fraying, mostly transparent around them."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    for y in range(16):
        for x in range(16):
            # Two loops (left and right) and a knot in the middle.
            lx, ly = (x - 4.5) / 4.0, (y - 7.5) / 3.5
            rx, ry = (x - 11.5) / 4.0, (y - 7.5) / 3.5
            in_loop = lx * lx + ly * ly <= 1 or rx * rx + ry * ry <= 1
            hole = ((x - 4.5) / 2.0) ** 2 + ((y - 7.5) / 1.3) ** 2 <= 1 or ((x - 11.5) / 2.0) ** 2 + ((y - 7.5) / 1.3) ** 2 <= 1
            knot = 6 <= x <= 9 and 5 <= y <= 10
            if knot or in_loop and not hole:
                px[x, y] = (FRAY if rng.random() < 0.12 else rng.choice(RIBBON)) + (255,)
    return img


def main():
    roots = sys.argv[1:] or [os.path.join("src", "main", "resources")]
    rng = random.Random(1225)
    images = {"corrupted_present_side": side(rng), "corrupted_present_top": top(rng),
              "corrupted_present_bottom": bottom(rng), "corrupted_present_bow": bow(rng)}
    for root in roots:
        for name, img in images.items():
            path = os.path.join(root, "assets", "foglurker", "textures", "block", name + ".png")
            os.makedirs(os.path.dirname(path), exist_ok=True)
            img.save(path)
            print("wrote", path)


if __name__ == "__main__":
    main()
