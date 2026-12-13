"""Draws the Crucifix item texture (16x16, original): a dark wooden cross with a worn gold edge, held upright.
Run from the repository root: python3 tools/textures/crucifix.py [OUT.png]"""
import os
import sys

from PIL import Image

OUT = sys.argv[1] if len(sys.argv) > 1 else os.path.join(
    os.path.dirname(__file__), "..", "..", "src", "main", "resources", "assets", "foglurker", "textures", "item", "crucifix.png")

WOOD = [(74, 47, 28), (92, 60, 36), (60, 38, 22)]
GOLD = (214, 172, 66)
GOLD_DARK = (150, 112, 36)
SHINE = (250, 226, 140)
im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))


def px(x, y, c):
    if 0 <= x < 16 and 0 <= y < 16:
        im.putpixel((x, y), c + (255,) if len(c) == 3 else c)


# The upright (x 7-8, y 1-14) and the bar (x 3-12, y 4-5), in wood with a grain pattern.
cells = {(x, y) for x in (7, 8) for y in range(1, 15)} | {(x, y) for x in range(3, 13) for y in (4, 5)}
for (x, y) in cells:
    px(x, y, WOOD[(x * 3 + y * 5) % 3])
# A gold rim round the whole cross.
for (x, y) in list(cells):
    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        n = (x + dx, y + dy)
        if n not in cells and 0 <= n[0] < 16 and 0 <= n[1] < 16 and im.getpixel(n)[3] == 0:
            px(*n, GOLD if dx + dy < 0 else GOLD_DARK)
# A gold boss where the beams cross, with a glint.
for x, y in ((7, 4), (8, 4), (7, 5), (8, 5)):
    px(x, y, GOLD)
px(7, 4, SHINE)
px(6, 0, SHINE)
im.save(OUT)
print("wrote", OUT)
