"""Renders frames of the big one's animations in Blender, for checking them from several angles before the game.

blender --background tools/geckolib/FogLurker.blend --python tools/geckolib/preview_anims.py -- \
    ANIM.json OUTDIR "walk:0,0.25,0.5,0.75;bite:0,0.3,0.55" [side,front,quarter]   (times: fractions of each length)

Each frame poses the rig from the animation file the way the game does (rest pose plus the keyframed change, read as
Minecraft model-space rotations and positions; see big_lurker_anims.py) and renders it with Workbench. One sheet per
animation: OUTDIR/<animation>.png, one row per view.
"""
import json
import math
import os
import sys

import bpy
from mathutils import Matrix, Vector

argv = sys.argv[sys.argv.index("--") + 1:]
ANIM, OUT, WANT = argv[0], argv[1], argv[2]
VIEWS = (argv[3] if len(argv) > 3 else "side,front,quarter").split(",")

C = Matrix(((1, 0, 0), (0, 0, 1), (0, -1, 0)))
BONE_AXES = Matrix.Rotation(math.radians(-90), 3, "X")
M = C.transposed() @ BONE_AXES     # Java bone frame -> Blender bone frame


def mc_rot(r):
    return Matrix.Rotation(r[2], 3, "Z") @ Matrix.Rotation(r[1], 3, "Y") @ Matrix.Rotation(r[0], 3, "X")


def sample(track, t):
    keys = sorted((float(k), v["vector"]) for k, v in track.items())
    if t <= keys[0][0]:
        return keys[0][1]
    for (t0, v0), (t1, v1) in zip(keys, keys[1:]):
        if t <= t1:
            k = (t - t0) / max(1e-9, t1 - t0)
            return [a + (b - a) * k for a, b in zip(v0, v1)]
    return keys[-1][1]


def pose(rig, anim, t):
    for pb in rig.pose.bones:
        rest = pb.get("mc_rot")
        tr = anim["bones"].get(pb.name, {})
        drot = [math.radians(v) for v in sample(tr["rotation"], t)] if "rotation" in tr else [0, 0, 0]
        dpos = sample(tr["position"], t) if "position" in tr else [0, 0, 0]
        dpos = Vector((dpos[0], -dpos[1], dpos[2]))           # file y is up; model space y is down
        r0 = mc_rot(rest)
        r1 = mc_rot([rest[i] + drot[i] for i in range(3)])
        delta = r0.transposed() @ r1
        basis = (M.transposed() @ delta @ M).to_4x4()
        basis.translation = M.transposed() @ (r0.transposed() @ dpos) / 16.0
        pb.matrix_basis = basis
    bpy.context.view_layer.update()


def setup_scene():
    scene = bpy.context.scene
    scene.render.engine = "BLENDER_WORKBENCH"
    scene.display.shading.light = "STUDIO"
    scene.display.shading.color_type = "TEXTURE"
    scene.display.shading.show_shadows = True
    scene.render.resolution_x, scene.render.resolution_y = 480, 360
    scene.render.film_transparent = False
    world = bpy.data.worlds.new("w")
    scene.world = world
    world.color = (0.55, 0.6, 0.65)
    ground = bpy.data.meshes.new("Ground")
    ground.from_pydata([(-30, -30, 0), (30, -30, 0), (30, 30, 0), (-30, 30, 0)], [], [(0, 1, 2, 3)])
    g = bpy.data.objects.new("Ground", ground)
    gm = bpy.data.materials.new("g")
    gm.diffuse_color = (0.25, 0.32, 0.22, 1)
    ground.materials.append(gm)
    scene.collection.objects.link(g)
    cam = bpy.data.objects.new("Cam", bpy.data.cameras.new("Cam"))
    scene.collection.objects.link(cam)
    scene.camera = cam
    return scene, cam


def frame(rig, cam, view):
    """Frames the posed skeleton (its bones' ends), whatever its shape."""
    pts = [rig.matrix_world @ p for pb in rig.pose.bones for p in (pb.head, pb.tail)]
    lo = Vector((min(p.x for p in pts), min(p.y for p in pts), 0.0))
    hi = Vector((max(p.x for p in pts), max(p.y for p in pts), max(p.z for p in pts)))
    target = (lo + hi) / 2
    radius = max((hi - lo).length / 2, 1.5)
    d = {"side": (-1, 0, 0.12), "front": (0, -1, 0.15), "quarter": (-0.8, -1, 0.45), "back": (0.6, 1, 0.4),
         "top": (-0.1, -0.3, 1.0)}[view]
    cam.data.lens = 35
    cam.location = target + Vector(d).normalized() * radius * 2.6
    cam.rotation_euler = (target - cam.location).to_track_quat("-Z", "Y").to_euler()


def main():
    data = json.load(open(ANIM))["animations"]
    rig = bpy.data.objects["big_lurker"]
    for o in bpy.data.objects:
        if o.type == "ARMATURE" and o is not rig:
            for c in o.children:
                c.hide_render = True
    scene, cam = setup_scene()
    os.makedirs(OUT, exist_ok=True)
    for part in WANT.split(";"):
        name, times = part.split(":")
        anim = data["animation.big_lurker." + name]
        times = [float(x) * anim["animation_length"] for x in times.split(",")]   # (given as fractions of its length)
        files = []
        for view in VIEWS:
            row = []
            for t in times:
                pose(rig, anim, t)
                frame(rig, cam, view)
                path = os.path.join(OUT, "%s_%s_%.2f.png" % (name, view, t))
                scene.render.filepath = path
                bpy.ops.render.render(write_still=True)
                row.append(path)
            files.append(row)
        print("SHEET", name, json.dumps(files))


main()
