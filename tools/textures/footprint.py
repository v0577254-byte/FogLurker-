"""Draws the mysterious footprint (Christmas update, feature 9): a long, narrow print pressed into snow, with three
claw marks at the toe. 16x16, white on transparent (the game tints and fades it). Original; no source image.

  python3 tools/textures/footprint.py [RESOURCES_DIR ...]   (default: the Forge resources)
"""
import os
import sys

from PIL import Image


def draw():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    # The heel and the long sole: an ellipse-ish pad, deeper (more opaque) in the middle.
    for y in range(5, 16):
        half = 1.6 if y > 13 else 2.2 if y > 8 else 2.6
        for x in range(16):
            d = abs(x + 0.5 - 8) / half
            if d <= 1:
                a = int(255 * (0.55 + 0.4 * (1 - d)))
                px[x, y] = (255, 255, 255, a)
    # Three claws at the toe: thin marks pulled forward.
    for cx, top in ((5, 1), (8, 0), (11, 1)):
        for y in range(top, 5):
            px[cx, y] = (255, 255, 255, 200 if y < 3 else 230)
    return img


def main():
    roots = sys.argv[1:] or [os.path.join("src", "main", "resources")]
    img = draw()
    for root in roots:
        path = os.path.join(root, "assets", "foglurker", "textures", "misc", "footprint.png")
        os.makedirs(os.path.dirname(path), exist_ok=True)
        img.save(path)
        print("wrote", path)


if __name__ == "__main__":
    main()
