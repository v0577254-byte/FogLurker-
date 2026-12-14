"""The hand that comes down through the clouds (brain/DivineHand.java), in Python: the same bones, the same joints, the
same maths. Used by the hand animation kit to preview poses and clips, and to check what comes back.

Hand space, before the game's scale (2.6): the wrist at the origin, the fingers pointing down (-y), the palm facing +z,
the thumb on the +x side (a right hand; the left one is this mirrored across x). Each bone turns about its own joint,
by (x, y, z) degrees applied x, then y, then z, inside its parent's turn. A finger curls towards the palm with a
NEGATIVE x turn.

  python3 divine_hand_rig.py            writes divine_hand_rig.json (bones) next to this file
"""
import json
import math
import os

FINGERS = ["pinky", "ring", "middle", "index"]


def _bones():
    bones = []

    def add(name, parent, joint, mn, size, block):
        bones.append({"name": name, "parent": parent, "joint": list(joint), "min": list(mn), "size": list(size), "block": block})
        return len(bones) - 1

    add("sleeve", None, (0, 0, 0), (-1.45, 0.35, -0.65), (2.9, 5.0, 1.3), "white_wool")
    add("cuff", None, (0, 0, 0), (-1.6, -0.05, -0.75), (3.2, 0.5, 1.5), "gold_block")
    add("palm", None, (0, 0, 0), (-1.5, -3.2, -0.5), (3.0, 3.25, 1.0), "smooth_quartz")
    add("palm_pad", "palm", (0, 0, 0), (0.45, -2.4, 0.2), (1.0, 1.8, 0.45), "smooth_quartz")
    xs = [-1.12, -0.38, 0.36, 1.08]
    ws = [0.52, 0.62, 0.66, 0.62]
    knuckle_y = [-2.95, -3.15, -3.25, -3.15]
    lens = [[0.8, 0.6, 0.5], [1.05, 0.8, 0.6], [1.1, 0.85, 0.65], [1.0, 0.75, 0.6]]
    for f, name in enumerate(FINGERS):
        w = ws[f]
        d = 0.8 * w / 0.62
        parent = "palm"
        joint = (xs[f], knuckle_y[f], 0)
        for s in range(3):
            ln = lens[f][s]
            taper = 1 - 0.08 * s
            add("%s_%d" % (name, s + 1), parent, joint, (-w * taper / 2, -ln, -d * taper / 2), (w * taper, ln, d * taper), "smooth_quartz")
            parent = "%s_%d" % (name, s + 1)
            joint = (0, -ln, 0)
    add("thumb_1", "palm", (1.35, -0.9, 0.25), (-0.38, -1.0, -0.38), (0.76, 1.0, 0.76), "smooth_quartz")
    add("thumb_2", "thumb_1", (0, -1.0, 0), (-0.34, -0.8, -0.34), (0.68, 0.8, 0.68), "smooth_quartz")
    add("thumb_3", "thumb_2", (0, -0.8, 0), (-0.3, -0.62, -0.3), (0.6, 0.62, 0.6), "smooth_quartz")
    by = {b["name"]: b for b in bones}
    for name in FINGERS:
        first = by[name + "_1"]
        w = first["size"][0]
        back = first["min"][2]
        add(name + "_knuckle", name + "_1", (0, 0, 0), (-w * 0.4, -0.28, back - 0.1), (w * 0.8, 0.4, 0.14), "smooth_quartz")
        tip = by[name + "_3"]
        add(name + "_nail", name + "_3", (0, 0, 0), (-tip["size"][0] * 0.36, -tip["size"][1] * 0.92, tip["min"][2] - 0.06),
            (tip["size"][0] * 0.72, tip["size"][1] * 0.55, 0.08), "calcite")
    tip = by["thumb_3"]
    add("thumb_nail", "thumb_3", (0, 0, 0), (-tip["size"][0] * 0.36, -tip["size"][1] * 0.92, tip["min"][2] - 0.06),
        (tip["size"][0] * 0.72, tip["size"][1] * 0.55, 0.08), "calcite")
    return bones


BONES = _bones()
NAMES = [b["name"] for b in BONES]
# Bones an animation may turn (the knuckles and nails ride on their finger; the sleeve and cuff on the wrist).
ANIMATED = [n for n in NAMES if n.endswith(("_1", "_2", "_3")) or n == "palm_pad"]


# ---------------------------------------------------------------- quaternions (x, y, z, w), as JOML does them

def q_mul(a, b):
    ax, ay, az, aw = a
    bx, by, bz, bw = b
    return (aw * bx + ax * bw + ay * bz - az * by,
            aw * by - ax * bz + ay * bw + az * bx,
            aw * bz + ax * by - ay * bx + az * bw,
            aw * bw - ax * bx - ay * by - az * bz)


def q_axis(axis, deg):
    h = math.radians(deg) / 2
    s = math.sin(h)
    return {"x": (s, 0, 0, math.cos(h)), "y": (0, s, 0, math.cos(h)), "z": (0, 0, s, math.cos(h))}[axis]


def q_rot(q, v):
    x, y, z, w = q
    vx, vy, vz = v
    # v + 2w(q×v) + 2 q×(q×v)
    cx, cy, cz = y * vz - z * vy, z * vx - x * vz, x * vy - y * vx
    ccx, ccy, ccz = y * cz - z * cy, z * cx - x * cz, x * cy - y * cx
    return (vx + 2 * (w * cx + ccx), vy + 2 * (w * cy + ccy), vz + 2 * (w * cz + ccz))


def place(pose, wrist=(0, 0, 0), mirror=False):
    """Every box of the hand for {bone: (x, y, z) degrees} and the wrist's (pitch, yaw, roll): [(name, 8 corners)]."""
    pitch, yaw, roll = wrist
    w = q_mul(q_mul(q_axis("y", yaw), q_axis("x", pitch)), q_axis("z", roll))
    at, turn, out = {}, {}, []
    for b in BONES:
        pq = w if b["parent"] is None else turn[b["parent"]]
        pa = (0, 0, 0) if b["parent"] is None else at[b["parent"]]
        j = q_rot(pq, b["joint"])
        a = (j[0] + pa[0], j[1] + pa[1], j[2] + pa[2])
        rx, ry, rz = pose.get(b["name"], (0, 0, 0))
        q = q_mul(q_mul(q_mul(pq, q_axis("x", rx)), q_axis("y", ry)), q_axis("z", rz))
        at[b["name"]], turn[b["name"]] = a, q
        corners = []
        for cx in (0, 1):
            for cy in (0, 1):
                for cz in (0, 1):
                    p = (b["min"][0] + cx * b["size"][0], b["min"][1] + cy * b["size"][1], b["min"][2] + cz * b["size"][2])
                    r = q_rot(q, p)
                    corners.append((r[0] + a[0], r[1] + a[1], r[2] + a[2]))
        if mirror:
            corners = [(-c[0], c[1], c[2]) for c in corners]
        out.append((b["name"], corners))
    return out


# ---------------------------------------------------------------- the gestures the game uses now (DivineHand.gesture)

def gesture(curl, spread, thumb_curl, thumb_across):
    pose = {}
    for f, name in enumerate(FINGERS):
        c = curl[f]
        pose[name + "_1"] = (-c * 0.85, 0, (f - 1.5) * spread / 1.5)
        pose[name + "_2"] = (-c * 1.05, 0, 0)
        pose[name + "_3"] = (-c * 0.8, 0, 0)
    pose["thumb_1"] = (-thumb_across * 0.6, 0, 35 - thumb_across)
    pose["thumb_2"] = (-thumb_curl * 0.8, 0, 0)
    pose["thumb_3"] = (-thumb_curl, 0, 0)
    return pose


def open_hand(spread=16):
    return gesture([-4] * 4, spread, 0, 0)


def fist():
    return gesture([100] * 4, 0, 75, 55)


if __name__ == "__main__":
    here = os.path.dirname(os.path.abspath(__file__))
    with open(os.path.join(here, "divine_hand_rig.json"), "w") as fh:
        json.dump({"note": "brain/DivineHand.java, hand units (the game scales by 2.6)", "bones": BONES, "animated": ANIMATED}, fh, indent=1)
    print("wrote divine_hand_rig.json:", len(BONES), "bones,", len(ANIMATED), "animated")
