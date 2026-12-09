"""Checks an exported .geo.json against the spec, corner by corner: every cube is placed the way GeckoLib does it
(BakedModelFactory + GeoEntityRenderer + RenderUtils) and the way vanilla places the ModelPart box
(ModelPart + LivingEntityRenderer's scale(-1, -1, 1)), in the same rest pose. They must land on the same points.
Then again with every part moved, turned and scaled at random, the GeckoLib side moved the way GeoBody.java moves it.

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


def vanilla(model, delta):
    """Points as the game draws them in the entity's space (before its yaw), in pixels, y up."""
    S = affine(np.diag([-1, -1, 1]), (0, 24, 0))  # LivingEntityRenderer: scale(-1,-1,1), translate(0,-1.501,0) (x16)
    out = {}

    def walk(b, parent):
        d = delta.get(b["name"], ZERO)
        r = [b["rot"][i] + d["rot"][i] for i in range(3)]
        t = [b["pivot"][i] + d["pos"][i] for i in range(3)]
        # ModelPart.translateAndRotate: translate, rotate Z Y X, scale
        m = parent @ affine(rz(r[2]) @ ry(r[1]) @ rx(r[0]), t) @ affine(np.diag(d["scale"]))
        out[b["name"]] = sorted(sorted(tuple(np.round((S @ m @ c)[:3], 3)) for c in corners(bx["from"], bx["size"]))
                                for bx in b["boxes"])
        for c in b["children"]:
            walk(c, m)
    for b in model["bones"]:
        walk(b, np.eye(4))
    return out


ZERO = {"rot": (0, 0, 0), "pos": (0, 0, 0), "scale": (1, 1, 1)}


def gecko(geo, delta):
    bones = {b["name"]: b for b in geo["minecraft:geometry"][0]["bones"]}
    mats = {}

    def mat(name):
        if name not in mats:
            b = bones[name]
            rot = [math.radians(v) for v in b.get("rotation", [0, 0, 0])]
            gx, gy, gz = -rot[0], -rot[1], rot[2]  # BakedModelFactory.constructBone
            p = np.array([-b["pivot"][0], b["pivot"][1], b["pivot"][2]])
            d = delta.get(name, ZERO)
            # GeoBody.render: moved as far as its part moved, x and y rotation and x and y offset negated
            gx, gy, gz = gx - d["rot"][0], gy - d["rot"][1], gz + d["rot"][2]
            move = (-d["pos"][0], -d["pos"][1], d["pos"][2])
            # RenderUtils.prepMatrixForBone: to pivot, rotate Z Y X, scale, back from pivot (parents first)
            m = affine(t=move) @ affine(t=p) @ affine(rz(gz) @ ry(gy) @ rx(gx)) @ affine(np.diag(d["scale"])) @ affine(t=-p)
            mats[name] = (mat(b["parent"]) @ m) if "parent" in b else m
        return mats[name]
    out = {}
    for name, b in bones.items():
        out[name] = []
        for c in b.get("cubes", []):
            o, sz = c["origin"], c["size"]
            lo = (-(o[0] + sz[0]), o[1], o[2])  # BakedModelFactory.constructCube
            out[name].append(sorted(tuple(np.round((mat(name) @ k)[:3], 3)) for k in corners(lo, sz)))
        out[name].sort()
    return out


def names(bones):
    for b in bones:
        yield b["name"]
        yield from names(b["children"])


spec = json.load(open(sys.argv[1]))
rng = np.random.default_rng(1)
bad = 0
for model in spec["models"]:
    geo = json.load(open("%s/%s.geo.json" % (sys.argv[2], model["name"])))
    for trial in range(6):
        delta = {} if trial == 0 else {n: {"rot": rng.uniform(-1.2, 1.2, 3), "pos": rng.uniform(-3, 3, 3),
                                           "scale": rng.uniform(0.6, 1.4, 3)} for n in names(model["bones"])}
        a, b = vanilla(model, delta), gecko(geo, delta)
        worst = 0.0
        for n, boxes in a.items():  # bone by bone (boxes inside a bone can be listed in another order)
            B = [np.array(y) for y in b.get(n, [])]
            if len(B) != len(boxes):
                worst = float("inf")
                break
            for x in boxes:
                worst = max(worst, min(np.max(np.abs(np.array(x) - y)) for y in B) if B else 0.0)
        ok = worst < 0.01
        bad += not ok
        print("%s %s: largest corner difference %.4f px -> %s" % (model["name"], "rest" if trial == 0 else "pose %d" % trial,
                                                                   worst, "OK" if ok else "WRONG"))
sys.exit(1 if bad else 0)
