"""Draws the divine hand in a pose, or a whole clip as a strip of frames (front and side), as PNG. Flat shading, no
textures: enough to judge a pose. Needs Pillow.

  python3 preview.py rig OUT.png                       the rig: open, relaxed, fist; right and left
  python3 preview.py clip ANIMS.json CLIP OUT.png      one clip of an animations file, 8 frames
"""
import json
import os
import sys

from PIL import Image, ImageDraw

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import divine_hand_rig as rig  # noqa: E402

COLORS = {"smooth_quartz": (226, 220, 210), "calcite": (245, 240, 236), "white_wool": (236, 238, 242), "gold_block": (232, 190, 60)}
FACES = [(0, 1, 3, 2), (4, 5, 7, 6), (0, 1, 5, 4), (2, 3, 7, 6), (0, 2, 6, 4), (1, 3, 7, 5)]


def draw(img, ox, oy, scale, placed, view):
    """view 'front' looks along -z (the palm side towards you), 'side' along +x."""
    d = ImageDraw.Draw(img)
    polys = []
    for name, corners in placed:
        bone = next(b for b in rig.BONES if b["name"] == name)
        base = COLORS.get(bone["block"], (200, 200, 200))
        for f in FACES:
            pts = [corners[i] for i in f]
            if view == "front":
                p2 = [(ox + p[0] * scale, oy - p[1] * scale) for p in pts]
                depth = sum(p[2] for p in pts) / 4
            else:
                p2 = [(ox + p[2] * scale, oy - p[1] * scale) for p in pts]
                depth = -sum(p[0] for p in pts) / 4
            # A little shade by the face's direction, so the shape reads.
            nx = (pts[1][1] - pts[0][1]) * (pts[2][2] - pts[0][2]) - (pts[1][2] - pts[0][2]) * (pts[2][1] - pts[0][1])
            shade = 0.75 + 0.25 * min(1.0, abs(nx) * 4)
            polys.append((depth, p2, tuple(int(c * shade) for c in base)))
    for _, p2, col in sorted(polys, key=lambda t: t[0]):
        d.polygon(p2, fill=col, outline=(90, 90, 100))


def panel(pose, wrist=(0, 0, 0), mirror=False, title=""):
    img = Image.new("RGB", (360, 260), (40, 48, 70))
    placed = rig.place(pose, wrist, mirror)
    draw(img, 90, 70, 26, placed, "front")
    draw(img, 270, 70, 26, placed, "side")
    d = ImageDraw.Draw(img)
    d.text((6, 242), title + "   (front | side)", fill=(230, 230, 230))
    return img


def sample(clip, t):
    """The pose of a clip at tick t: each bone's keys, linear between them; the wrist likewise."""
    def at(keys):
        if not keys:
            return (0, 0, 0)
        if t <= keys[0][0]:
            return tuple(keys[0][1:4])
        for a, b in zip(keys, keys[1:]):
            if a[0] <= t <= b[0]:
                k = (t - a[0]) / max(1e-9, b[0] - a[0])
                return tuple(a[i] + (b[i] - a[i]) * k for i in range(1, 4))
        return tuple(keys[-1][1:4])
    pose = {name: at(keys) for name, keys in clip.get("bones", {}).items()}
    return pose, at(clip.get("wrist", []))


def main():
    if len(sys.argv) >= 3 and sys.argv[1] == "rig":
        panels = [panel(rig.open_hand(), title="open"), panel(rig.gesture([20] * 4, 6, 15, 10), title="relaxed"),
                  panel(rig.fist(), title="fist"), panel(rig.open_hand(), mirror=True, title="left hand, open"),
                  panel(rig.fist(), mirror=True, title="left hand, fist"),
                  panel(rig.gesture([-22, -18, -18, -22], 24, -10, -5), (-18, 0, 0), title="torn open")]
        out = Image.new("RGB", (360 * 3, 260 * 2))
        for i, p in enumerate(panels):
            out.paste(p, ((i % 3) * 360, (i // 3) * 260))
        out.save(sys.argv[2])
        print("wrote", sys.argv[2])
    elif len(sys.argv) >= 5 and sys.argv[1] == "clip":
        anims = json.load(open(sys.argv[2]))["clips"]
        clip = anims[sys.argv[3]]
        n = 8
        out = Image.new("RGB", (360 * 4, 260 * 2))
        mirror = sys.argv[3].startswith("left_")
        for i in range(n):
            t = clip["length"] * i / (n - 1)
            pose, wrist = sample(clip, t)
            out.paste(panel(pose, wrist, mirror, "%s t=%.0f" % (sys.argv[3], t)), ((i % 4) * 360, (i // 4) * 260))
        out.save(sys.argv[4])
        print("wrote", sys.argv[4])
    else:
        print(__doc__)


if __name__ == "__main__":
    main()
