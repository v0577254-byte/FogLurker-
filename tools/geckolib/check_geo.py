"""Checks an exported .geo.json against the spec, corner by corner: every cube is placed the way GeckoLib does it
(BakedModelFactory + GeoEntityRenderer + RenderUtils) and the way vanilla places the ModelPart box
(ModelPart + LivingEntityRenderer's scale(-1, -1, 1)), in the same rest pose. They must land on the same points.

python3 tools/geckolib/check_geo.py SPEC.json GEO_DIR
"""
import json
import math
import sys

import numpy as np


def rx(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])


def ry(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])


def rz(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def affine(R=np.eye(3), t=(0, 0, 0)):
    m = np.eye(4)
    m[:3, :3] = R
    m[:3, 3] = t
    return m


def corners(lo, size):
    return [np.array([lo[0] + i * size[0], lo[1] + j * size[1], lo[2] + k * size[2], 1.0])
            for i in (0, 1) for j in (0, 1) for k in (0, 1)]


def vanilla(model):
    """Points as the game draws them in the entity's space (before its yaw), in pixels, y up."""
    S = affine(np.diag([-1, -1, 1]), (0, 24, 0))  # LivingEntityRenderer: scale(-1,-1,1), translate(0,-1.501,0) (x16)
    out = []

    def walk(b, parent):
        m = parent @ affine(rz(b["rot"][2]) @ ry(b["rot"][1]) @ rx(b["rot"][0]), b["pivot"])
        for bx in b["boxes"]:
            out.append(sorted(tuple(np.round((S @ m @ c)[:3], 3)) for c in corners(bx["from"], bx["size"])))
        for c in b["children"]:
            walk(c, m)
    for b in model["bones"]:
        walk(b, np.eye(4))
    return sorted(out)


def gecko(geo):
    bones = {b["name"]: b for b in geo["minecraft:geometry"][0]["bones"]}
    mats = {}

    def mat(name):
        if name not in mats:
            b = bones[name]
            rot = [math.radians(v) for v in b.get("rotation", [0, 0, 0])]
            gx, gy, gz = -rot[0], -rot[1], rot[2]  # BakedModelFactory.constructBone
            p = np.array([-b["pivot"][0], b["pivot"][1], b["pivot"][2]])
            # RenderUtils.prepMatrixForBone: to pivot, rotate Z Y X, back from pivot (parents first)
            m = affine(t=p) @ affine(rz(gz) @ ry(gy) @ rx(gx)) @ affine(t=-p)
            mats[name] = (mat(b["parent"]) @ m) if "parent" in b else m
        return mats[name]
    out = []
    for name, b in bones.items():
        for c in b.get("cubes", []):
            o, sz = c["origin"], c["size"]
            lo = (-(o[0] + sz[0]), o[1], o[2])  # BakedModelFactory.constructCube
            out.append(sorted(tuple(np.round((mat(name) @ k)[:3], 3)) for k in corners(lo, sz)))
    return sorted(out)


spec = json.load(open(sys.argv[1]))
bad = 0
for model in spec["models"]:
    geo = json.load(open("%s/%s.geo.json" % (sys.argv[2], model["name"])))
    a, b = vanilla(model), gecko(geo)
    # each box against its nearest cube (boxes can be listed in another order)
    B = [np.array(y) for y in b]
    worst = max(min(np.max(np.abs(np.array(x) - y)) for y in B) for x in a) if len(a) == len(b) else float("inf")
    ok = len(a) == len(b) and worst < 0.01
    bad += not ok
    print("%s: %d cubes vs %d boxes, largest corner difference %.4f px -> %s" % (model["name"], len(b), len(a), worst, "OK" if ok else "WRONG"))
sys.exit(1 if bad else 0)
