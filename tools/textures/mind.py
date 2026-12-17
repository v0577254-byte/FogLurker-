#!/usr/bin/env python3
"""Draws the textures of the psychological horror update (original art, drawn from shapes here):

- textures/misc/true_shadow.png (128x64): its own shadow, seen from above: a long thin body, a narrow head, four long
  bent limbs and a tail, soft at the edges. Drawn on the ground under a disguise when it gives itself away.
- textures/entity/shadow_figure.png (64x64, a player skin): a figure of pure shadow with two dim red points for eyes.
  Only the inner layer is filled (the outer layer is see-through), so it is a flat black person.

Usage: python3 tools/textures/mind.py <assets/foglurker dir>
"""
import math
import os
import sys

from PIL import Image, ImageDraw, ImageFilter


def true_shadow(path):
    w, h, s = 128, 64, 4  # drawn 4x larger, then scaled down (smooth edges)
    img = Image.new("L", (w * s, h * s), 0)
    d = ImageDraw.Draw(img)

    def line(points, width):
        pts = [(x * s, y * s) for x, y in points]
        d.line(pts, fill=255, width=int(width * s), joint="curve")
        for x, y in pts:
            r = width * s / 2
            d.ellipse((x - r, y - r, x + r, y + r), fill=255)

    cy = 32
    # body: from the tail end (left) to the head (right), thin and long
    line([(14, cy + 1), (30, cy), (50, cy - 1), (72, cy), (92, cy)], 7)
    line([(92, cy), (104, cy - 1), (112, cy)], 4.5)        # neck and narrow head
    d.ellipse(((111 - 4) * s, (cy - 3) * s, (118 + 2) * s, (cy + 3) * s), fill=255)
    line([(14, cy + 1), (6, cy + 4), (2, cy + 9)], 2.2)    # the tail, curling away
    # four long limbs, bent backwards at the elbow/knee, fingers splayed at the end
    for (sx, sy, ex, ey, fx, fy) in ((86, cy - 2, 96, cy - 20, 108, cy - 27), (86, cy + 2, 98, cy + 19, 110, cy + 25),
                                     (34, cy - 2, 26, cy - 19, 40, cy - 28), (34, cy + 2, 24, cy + 18, 38, cy + 27)):
        line([(sx, sy), (ex, ey), (fx, fy)], 2.6)
        for k in (-1, 0, 1):  # three long fingers
            a = math.atan2(fy - ey, fx - ex) + k * 0.45
            line([(fx, fy), (fx + math.cos(a) * 5, fy + math.sin(a) * 5)], 1.1)
    img = img.filter(ImageFilter.GaussianBlur(2.2 * s)).resize((w, h), Image.LANCZOS)
    out = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    px = out.load()
    src = img.load()
    for y in range(h):
        for x in range(w):
            a = src[x, y]
            px[x, y] = (6, 4, 6, min(255, int(a * 0.85)))
    os.makedirs(os.path.dirname(path), exist_ok=True)
    out.save(path)


def shadow_figure(path):
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    base = (9, 8, 11, 255)
    # the inner layer of a player skin: head, body, arms and legs (the outer layer stays empty)
    for box in ((0, 0, 32, 16), (0, 16, 56, 32), (16, 48, 48, 64)):
        d.rectangle((box[0], box[1], box[2] - 1, box[3] - 1), fill=base)
    # the faintest texture, so it is not a flat cut-out up close (fixed pattern)
    px = img.load()
    for y in range(64):
        for x in range(64):
            if px[x, y][3]:
                n = ((x * 7 + y * 13) ^ (x * y)) % 5
                px[x, y] = (8 + n, 7 + n, 10 + n, 255)
    # two dim red points on the face (the front of the head is x 8..15, y 8..15)
    px[10, 12] = (70, 4, 6, 255)
    px[13, 12] = (70, 4, 6, 255)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)


if __name__ == "__main__":
    assets = sys.argv[1]
    true_shadow(os.path.join(assets, "textures/misc/true_shadow.png"))
    shadow_figure(os.path.join(assets, "textures/entity/shadow_figure.png"))
    print("ok")
