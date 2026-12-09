"""Exports every armature in a .blend to GeckoLib: <name>.geo.json (Bedrock geometry 1.12.0) and <name>.animation.json.

blender --background FogLurker.blend --python tools/geckolib/export_geo.py -- OUT_DIR

What it reads (so edits made in Blender carry over):
  - each bone's rest position and rotation (edit mode): its pivot and rotation;
  - each box mesh (8 corners, assigned to one bone by its vertex group): its position and size in that bone's space.
    A box must stay a box lined up with its bone (move, scale or resize it freely; rotate the bone, not the box);
  - texture offsets from the box's "uv" and "mirror" properties (Minecraft box UV, the same in GeckoLib);
  - (the animation file is written empty: the creature is animated in code.)

Conversion, worked out from GeckoLib's own loader and renderer (BakedModelFactory negates x, x rotation and y rotation
on load; GeoEntityRenderer adds no flip of its own, where vanilla's LivingEntityRenderer scales by (-1, -1, 1)): a
ModelPart point (x, y, z) is written as (x, 24 - y, z) with pivots and cube origins absolute (offsets added up the
chain), and rotations keep their Minecraft values, in degrees. tools/geckolib/check_geo.py checks the result corner
by corner against the Java model.
"""
import json
import math
import os
import sys

import bpy
from mathutils import Matrix, Vector

OUT = sys.argv[sys.argv.index("--") + 1]
C = Matrix(((1, 0, 0), (0, 0, 1), (0, -1, 0)))  # Minecraft -> Blender
BONE_AXES = Matrix.Rotation(math.radians(-90), 3, "X")
EPS = 1e-4


def from_b(v):
    """Blender (blocks, z up) -> Minecraft model pixels (y down, ground at 24)."""
    return Vector((v.x * 16, 24 - v.z * 16, v.y * 16))


def part_world(arm, bone):
    """The part's transform in Minecraft model space (as ModelPart would compose it) from the bone's rest matrix."""
    m = bone.matrix_local  # (the rig's own space: where the rig stands in the scene does not matter)
    rot_b = m.to_3x3() @ BONE_AXES.inverted()
    w = (C.transposed() @ rot_b @ C).to_4x4()
    w.translation = from_b(m.translation)
    return w


def r(x, nd=4):
    v = round(x, nd)
    return 0.0 if v == 0 else v


def close(a, b):
    return all(abs(x - y) < EPS for x, y in zip(a, b))


def export(arm):
    bones = arm.data.bones
    worlds = {b.name: part_world(arm, b) for b in bones}
    local = {}
    for b in bones:
        pw = worlds[b.parent.name] if b.parent else Matrix.Identity(4)
        lm = pw.inverted() @ worlds[b.name]
        pivot = Vector(lm.translation)
        rot = lm.to_3x3().to_euler("XYZ")  # R = Rz Ry Rx, like ModelPart
        pb = arm.pose.bones[b.name]
        # unchanged since it was built: keep the exact numbers
        if "mc_pivot" in pb and close(pivot, pb["mc_pivot"]) and close(rot, pb["mc_rot"]):
            pivot, rot = Vector(pb["mc_pivot"]), list(pb["mc_rot"])
        local[b.name] = (pivot, list(rot))
    absolute = {}

    def abs_pivot(b):
        if b.name not in absolute:
            p = local[b.name][0]
            absolute[b.name] = (abs_pivot(b.parent) + p) if b.parent else Vector(p)
        return absolute[b.name]

    cubes = {b.name: [] for b in bones}
    for obj in arm.children:
        if obj.type != "MESH" or not obj.vertex_groups:
            continue
        name = obj.vertex_groups[0].name
        if name not in worlds:
            print("skipped %s: its vertex group %s is not a bone" % (obj.name, name))
            continue
        inv = worlds[name].inverted()
        to_rig = arm.matrix_world.inverted() @ obj.matrix_world
        pts = [inv @ from_b(to_rig @ v.co) for v in obj.data.vertices]
        lo = Vector((min(p.x for p in pts), min(p.y for p in pts), min(p.z for p in pts)))
        hi = Vector((max(p.x for p in pts), max(p.y for p in pts), max(p.z for p in pts)))
        frm, size = lo, hi - lo
        if "box_from" in obj and close(frm, obj["box_from"]) and close(size, obj["box_size"]):
            frm, size = Vector(obj["box_from"]), Vector(obj["box_size"])
        bad = [p for p in pts if min(abs(p.x - lo.x), abs(p.x - hi.x)) > 0.01 or min(abs(p.y - lo.y), abs(p.y - hi.y)) > 0.01
               or min(abs(p.z - lo.z), abs(p.z - hi.z)) > 0.01]
        if bad or len(pts) != 24:
            print("WARNING: %s is not a box lined up with bone %s; exported as its bounding box" % (obj.name, name))
        uv = list(obj.get("uv", (0, 0)))
        cubes[name].append((obj.name, frm, size, uv, bool(obj.get("mirror", False))))

    out_bones = []
    for b in bones:  # (parents come before their children in Blender's bone order)
        pivot = abs_pivot(b)
        rx, ry, rz = local[b.name][1]
        entry = {"name": b.name}
        if b.parent:
            entry["parent"] = b.parent.name
        entry["pivot"] = [r(pivot.x), r(24 - pivot.y), r(pivot.z)]
        rot = [r(math.degrees(rx)), r(math.degrees(ry)), r(math.degrees(rz))]
        if any(rot):
            entry["rotation"] = rot
        out_cubes = []
        for _, frm, size, uv, mirror in sorted(cubes[b.name], key=lambda c: c[0]):
            X, Y, Z = pivot + frm
            cube = {"origin": [r(X), r(24 - (Y + size.y)), r(Z)], "size": [r(size.x), r(size.y), r(size.z)],
                    "uv": [int(round(uv[0])), int(round(uv[1]))]}
            if mirror:
                cube["mirror"] = True
            out_cubes.append(cube)
        if out_cubes:
            entry["cubes"] = out_cubes
        out_bones.append(entry)
    tw, th = list(arm.get("texture_size", (64, 64)))
    geo = {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": "geometry.foglurker." + arm.name, "texture_width": tw, "texture_height": th,
                        "visible_bounds_width": 6, "visible_bounds_height": 4, "visible_bounds_offset": [0, 1.5, 0]},
        "bones": out_bones}]}
    return geo


def animations(arm):
    """The creature's animations are worked out in code every frame (crawl, stand, hang, lie down...), so the file has
    none; it is there because GeckoLib looks for one. Actions made in Blender are not exported (yet): say so."""
    if any(fc.data_path.startswith("pose.bones") for a in bpy.data.actions for fc in a.fcurves):
        print("NOTE: Blender actions are not exported; the creature is animated in code")
    return {"format_version": "1.8.0", "animations": {}}


os.makedirs(OUT, exist_ok=True)
for arm in [o for o in bpy.data.objects if o.type == "ARMATURE"]:
    geo = export(arm)
    with open(os.path.join(OUT, arm.name + ".geo.json"), "w") as f:
        json.dump(geo, f, indent=1)
    with open(os.path.join(OUT, arm.name + ".animation.json"), "w") as f:
        json.dump(animations(arm), f, indent=1)
    n = sum(len(b.get("cubes", [])) for b in geo["minecraft:geometry"][0]["bones"])
    print("exported %s: %d bones, %d cubes" % (arm.name, len(geo["minecraft:geometry"][0]["bones"]), n))
