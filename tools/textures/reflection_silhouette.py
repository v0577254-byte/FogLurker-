"""The wrong reflection (Christmas feature 17): a tall, thin figure with long arms hanging past its knees and a small
head held to one side, as a soft dark shape for the water. Original; drawn from simple shapes.

Writes assets/foglurker/textures/misc/reflection_silhouette.png (32 x 128, white with alpha: the game tints it).
Run from the repository root: python3 tools/textures/reflection_silhouette.py [output...]
"""
import sys

from PIL import Image, ImageDraw, ImageFilter

W, H = 32, 128
SCALE = 8  # drawn large, then scaled down for soft edges


def draw():
    big = Image.new("L", (W * SCALE, H * SCALE), 0)
    d = ImageDraw.Draw(big)
    s = SCALE

    def box(x0, y0, x1, y1):
        d.rectangle([x0 * s, y0 * s, x1 * s, y1 * s], fill=255)

    def poly(*pts):
        d.polygon([(x * s, y * s) for x, y in pts], fill=255)

    # Head, small and held to one side.
    d.ellipse([12.5 * s, 4 * s, 19.5 * s, 13 * s], fill=255)
    # Neck bent forward, narrow shoulders sloping down.
    poly((15, 12), (18, 12), (18.5, 17), (14.5, 17))
    poly((8.5, 19), (23.5, 18), (21, 24), (11, 25))
    # A long thin body, narrowing to the hips.
    poly((11.5, 24), (20.5, 23), (19.5, 62), (12.5, 62))
    # Legs: long, thin, slightly apart.
    poly((12, 61), (15.5, 61), (15, 118), (12.5, 118))
    poly((16.5, 61), (20, 61), (19.5, 118), (17, 118))
    # Arms hanging far past the knees, ending in long fingers.
    poly((8, 19.5), (10, 20.5), (8.2, 90), (6.4, 90))
    poly((22, 20), (24, 19), (25.6, 92), (23.8, 92))
    for fx in (5.2, 6.4, 7.6, 8.6):
        poly((fx, 89), (fx + 0.8, 89), (fx + 0.3, 101), (fx, 101))
    for fx in (23.0, 24.2, 25.4, 26.6):
        poly((fx, 91), (fx + 0.8, 91), (fx + 0.6, 103), (fx + 0.3, 103))
    # Feet.
    box(11.5, 117, 15.5, 120)
    box(16.5, 117, 20.5, 120)

    alpha = big.filter(ImageFilter.GaussianBlur(radius=0.55 * s)).resize((W, H), Image.LANCZOS)
    # The water breaks it up: every few rows a little fainter.
    px = alpha.load()
    for y in range(H):
        f = 0.9 if (y // 4) % 3 == 1 else 1.0
        for x in range(W):
            px[x, y] = int(px[x, y] * f)
    img = Image.new("RGBA", (W, H), (255, 255, 255, 0))
    img.putalpha(alpha)
    return img


if __name__ == "__main__":
    outs = sys.argv[1:] or ["src/main/resources/assets/foglurker/textures/misc/reflection_silhouette.png"]
    image = draw()
    for out in outs:
        image.save(out)
        print("wrote", out)
