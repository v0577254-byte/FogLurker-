"""The Fog Lurker's two real shapes as data: every bone (pivot, rotation) and box (position, size, texture offset).

Usage: python3 tools/geckolib/spec.py OUT.json

This is the one description both Blender (tools/geckolib/build_blend.py) and the GeckoLib export read. The numbers are
the current Java models, unchanged: CrawlerModel (the normal-size creature, 128x64 texture) and the big one from
tools/big_lurker_model.py (128x128). Minecraft model space: pixels, y down, ground at y = 24, the front is -z, rotations
in radians applied Z, then Y, then X (like ModelPart).

Bone names are unique across a model (GeckoLib needs that): a part inside a limb is named after the limb, e.g.
right_arm_forearm, right_arm_finger0_tip.
"""
import json
import os
import sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))


def bone(name, pivot, rot, boxes, children=(), mirror=False):
    return {"name": name, "pivot": list(pivot), "rot": list(rot), "mirror": mirror,
            "boxes": [{"from": list(b[0:3]), "size": list(b[3:6]), "uv": list(b[6]), **({"mat": b[7]} if len(b) > 7 else {})}
                      for b in boxes],
            "children": list(children)}


# ------------------------------------------------------------------ the normal-size crawler (CrawlerModel)
def crawler():
    spine = bone("spine", (0, 0, 0), (0, 0, 0), [(-1, -4.5, z, 2, 2, 3, (50, 0)) for z in (1, 6, 11)])
    body = bone("body", (0, 7, -6), (-0.22, 0, 0), [(-4.5, -3, -1, 9, 6, 16, (0, 0))], [spine])

    upper = [(-2.5, 2, -15, 1, 3, 1, (108, 0)), (-0.5, 2, -15, 1, 2, 1, (100, 0)), (1.5, 2, -15, 1, 3, 1, (108, 0))]
    for z in (-13, -11, -9):
        upper += [(-3, 2, z, 1, 2, 1, (104 if z == -11 else 100, 0)), (2, 2, z, 1, 2, 1, (104 if z == -13 else 100, 0))]
    lower = [(-1.5, -2, -10, 1, 2, 1, (104, 4)), (0.5, -2, -10, 1, 2, 1, (100, 4))]
    for z in (-9, -7, -5, -3):
        lower += [(-3, -2, z, 1, 2, 1, (104 if z == -7 else 100, 4)), (2, -2, z, 1, 2, 1, (104 if z == -9 else 100, 4))]
    jaw = bone("jaw", (0, 2.5, -6), (0.55, 0, 0), [(-3, 0, -10, 6, 2, 10, (0, 34))],
               [bone("lower_teeth", (0, 0, 0), (0, 0, 0), lower)])
    head = bone("head", (0, 0.5, -5.5), (-0.75, 0, 0), [(-4, -5, -8, 8, 7, 9, (64, 0)), (-3, -1, -15, 6, 3, 7, (64, 16))],
                [bone("upper_teeth", (0, 0, 0), (0, 0, 0), upper), jaw])
    neck = bone("neck", (0, 6.5, -6.5), (0.55, 0, 0), [(-2.5, -2.5, -6, 5, 5, 6, (0, 22))], [head])

    def arm(name, x, zrot, mirror):
        s = 1 if zrot > 0 else -1
        spread = (-0.35, 0.0, 0.35)
        fingers = [bone(name + "_finger%d" % i, (-1 + i, 0, -3.5), (0.1, spread[i], 0), [(-0.5, -0.5, -4, 1, 1, 4, (36, 22))],
                        mirror=mirror) for i in range(3)]
        hand = bone(name + "_hand", (0, 12.5, 0), (0.85, 0, -0.1 * s), [(-1.5, -0.5, -3.5, 3, 1, 4, (22, 22))], fingers, mirror)
        fore = bone(name + "_forearm", (0, 11.5, 0), (-0.1, 0, -0.4 * s), [(-1, 0, -1, 2, 13, 2, (44, 34))], [hand], mirror)
        return bone(name, (x, 6.5, -5), (-0.75, 0, zrot), [(-1.5, -1, -1.5, 3, 13, 3, (32, 34))], [fore], mirror)

    def leg(name, x, zrot, mirror):
        toes = [bone(name + "_toe%d" % i, (-0.5 + i, 0, -3.5), (0, -0.2 if i == 0 else 0.2, 0), [(-0.5, -0.5, -3, 1, 1, 3, (36, 22))],
                     mirror=mirror) for i in range(2)]
        foot = bone(name + "_foot", (0, 12, 0), (-0.45, 0, -zrot), [(-1.5, -0.5, -3.5, 3, 1, 4, (22, 22))], toes, mirror)
        shin = bone(name + "_shin", (0, 9.5, 0), (1.75, 0, 0), [(-1, 0, -1, 2, 13, 2, (66, 34))], [foot], mirror)
        return bone(name, (x, 10, 6.5), (-1.3, 0, zrot), [(-1.5, -1, -2, 3, 11, 4, (52, 34))], [shin], mirror)

    return {"name": "fog_lurker", "texture": "crawler.png", "eyes": "crawler_eyes.png", "extra_textures": ["crawler_bruised.png"],
            "texture_size": [128, 64],
            "bones": [body, neck, arm("right_arm", -5, 0.5, False), arm("left_arm", 5, -0.5, True),
                      leg("right_leg", -3.5, 0.35, False), leg("left_leg", 3.5, -0.35, True)]}


# ------------------------------------------------------------------ the big one (tools/big_lurker_model.py)
def big():
    import big_lurker_model as blm

    def convert(p, limb, parent):
        # right_arm, right_arm_forearm, right_arm_hand, right_arm_finger0, right_arm_finger0_tip...
        if not limb:
            name = p["name"]
        elif p["name"] == "tip":
            name = parent + "_tip"
        else:
            name = limb + "_" + p["name"]
        inner = limb or (p["name"] if p["name"] in LIMBS else "")
        kids = [convert(c, inner, name) for c in p["children"]]
        boxes = [(x, y, z, w, h, d, blm.AT[m], m) for (x, y, z, w, h, d, m) in p["boxes"]]
        return bone(name, p["pivot"], p["rot"], boxes, kids, p["mirror"])

    LIMBS = ("right_arm", "left_arm", "right_leg", "left_leg")
    bones = [convert(p, "", "") for p in blm.PARTS]
    return {"name": "big_lurker", "texture": "big_lurker.png", "eyes": "big_lurker_eyes.png", "extra_textures": [],
            "texture_size": [blm.TEX, blm.TEX], "bones": bones}


def check_unique(model):
    seen = set()

    def walk(b):
        if b["name"] in seen:
            raise SystemExit("bone name used twice in %s: %s" % (model["name"], b["name"]))
        seen.add(b["name"])
        for c in b["children"]:
            walk(c)
    for b in model["bones"]:
        walk(b)
    return len(seen)


if __name__ == "__main__":
    models = [crawler(), big()]
    for m in models:
        print(m["name"], check_unique(m), "bones")
    with open(sys.argv[1], "w") as f:
        json.dump({"models": models}, f, indent=1)
