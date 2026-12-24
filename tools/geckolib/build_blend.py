"""Builds the Fog Lurker in Blender from the spec (tools/geckolib/spec.py): one armature per shape, every box its own
textured mesh on its bone, in the rest pose (the crawl). Renders previews too.

blender --background --factory-startup --python tools/geckolib/build_blend.py -- SPEC.json TEXTURE_DIR OUT.blend [PREVIEW_DIR]

Units: 1 Blender unit = 1 block = 16 model pixels. Blender is z up and the creature faces -y; Minecraft model space is
y down (ground at 24) and faces -z, so a model point (x, y, z) sits at (x, z, 24 - y) / 16.

Each box keeps what GeckoLib needs as custom properties (its texture offset "uv", "mirror", and the exact box in its
bone's space), so the export is exact; move or resize a box in Blender and the export follows the mesh instead.
Each bone keeps its Minecraft pivot and rotation the same way.
"""
import json
import math
import os
import sys

import bmesh
import bpy
from mathutils import Matrix, Vector

argv = sys.argv[sys.argv.index("--") + 1:]
SPEC, TEXDIR, OUT = argv[0], argv[1], argv[2]
PREVIEWS = argv[3] if len(argv) > 3 else None

# Minecraft model space -> Blender (rotation part): (x, y, z) -> (x, z, -y)
C = Matrix(((1, 0, 0), (0, 0, 1), (0, -1, 0)))
BONE_AXES = Matrix.Rotation(math.radians(-90), 3, "X")  # a bone's own Y axis runs along its part's +y (down the limb)


def mc_rot(r):
    rx, ry, rz = r
    return (Matrix.Rotation(rz, 3, "Z") @ Matrix.Rotation(ry, 3, "Y") @ Matrix.Rotation(rx, 3, "X"))


def to_b(p):
    return Vector((p[0], p[2], 24 - p[1])) / 16.0


def material(model):
    mat = bpy.data.materials.new(model["name"])
    mat.use_nodes = True
    mat.blend_method = "CLIP"
    nt = mat.node_tree
    nodes, links = nt.nodes, nt.links
    bsdf = nodes["Principled BSDF"]
    tex = nodes.new("ShaderNodeTexImage")
    tex.image = bpy.data.images.load(os.path.join(TEXDIR, model["texture"]))
    tex.interpolation = "Closest"
    links.new(tex.outputs["Color"], bsdf.inputs["Base Color"])
    links.new(tex.outputs["Alpha"], bsdf.inputs["Alpha"])
    bsdf.inputs["Roughness"].default_value = 0.9
    if model.get("eyes"):
        eyes = nodes.new("ShaderNodeTexImage")
        eyes.image = bpy.data.images.load(os.path.join(TEXDIR, model["eyes"]))
        eyes.interpolation = "Closest"
        eyes.location = (-300, -300)
        links.new(eyes.outputs["Color"], bsdf.inputs["Emission Color"])
        bsdf.inputs["Emission Strength"].default_value = 2.0
    for extra in model.get("extra_textures", []):
        bpy.data.images.load(os.path.join(TEXDIR, extra)).use_fake_user = True
    return mat


# Box UV (Minecraft): faces laid out from the texture offset (u, v) for a w x h x d box. The first side patch is the
# -x face (the creature's right side, like a player skin's "Right"), then the front (-z), the +x face and the back.
def face_rects(u, v, w, h, d):
    return {"west": (u, v + d, d, h), "north": (u + d, v + d, w, h), "east": (u + d + w, v + d, d, h),
            "south": (u + 2 * d + w, v + d, w, h), "up": (u + d, v, w, d), "down": (u + d + w, v, w, d)}


def build_box(model, b, bone_name, world, arm_obj, mat, index, mirror):
    x, y, z = b["from"]
    w, h, d = b["size"]
    # Corners in the part's own space (Minecraft), then in Blender world space.
    def P(px, py, pz):
        return to_b(world @ Vector((px, py, pz)))
    x2, y2, z2 = x + w, y + h, z + d
    # Model y is down: "up" (towards the sky) is the y = y face, "down" the y2 face.
    # Corners of each face as top-left, top-right, bottom-right, bottom-left of its patch (seen from outside; the
    # side patches wrap round the box in one strip, the top sits above the front).
    quads = {
        "north": [(x, y, z), (x2, y, z), (x2, y2, z), (x, y2, z)],
        "east": [(x2, y, z), (x2, y, z2), (x2, y2, z2), (x2, y2, z)],
        "south": [(x2, y, z2), (x, y, z2), (x, y2, z2), (x2, y2, z2)],
        "west": [(x, y, z2), (x, y, z), (x, y2, z), (x, y2, z2)],
        "up": [(x, y, z2), (x2, y, z2), (x2, y, z), (x, y, z)],
        "down": [(x, y2, z), (x2, y2, z), (x2, y2, z2), (x, y2, z2)],
    }
    rects = face_rects(b["uv"][0], b["uv"][1], w, h, d)
    if mirror:
        rects["east"], rects["west"] = rects["west"], rects["east"]
    tw, th = model["texture_size"]
    verts, faces, uvs = [], [], []
    for name, q in quads.items():
        base = len(verts)
        verts += [P(*c) for c in q]
        faces.append((base, base + 1, base + 2, base + 3))
        ru, rv, rw, rh = rects[name]
        # corners: top-left, top-right, bottom-right, bottom-left of the patch (v grows downwards in the image)
        corners = [(ru, rv), (ru + rw, rv), (ru + rw, rv + rh), (ru, rv + rh)]
        if mirror:
            corners = [corners[1], corners[0], corners[3], corners[2]]
        uvs += [(cu / tw, 1 - cv / th) for cu, cv in corners]
    mesh = bpy.data.meshes.new("%s.%d" % (bone_name, index))
    mesh.from_pydata(verts, [], faces)
    uv = mesh.uv_layers.new(name="UVMap")
    for i, loop in enumerate(mesh.loops):
        uv.data[i].uv = uvs[loop.vertex_index]
    mesh.materials.append(mat)
    bm = bmesh.new()
    bm.from_mesh(mesh)
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)  # outward (each corner keeps its UV)
    bm.to_mesh(mesh)
    bm.free()
    obj = bpy.data.objects.new(mesh.name, mesh)
    obj["uv"] = list(b["uv"])
    obj["mirror"] = bool(mirror)
    obj["box_from"] = list(b["from"])
    obj["box_size"] = list(b["size"])
    if "mat" in b:
        obj["texture_patch"] = b["mat"]
    obj.parent = arm_obj
    vg = obj.vertex_groups.new(name=bone_name)
    vg.add(list(range(len(verts))), 1.0, "REPLACE")
    mod = obj.modifiers.new("Armature", "ARMATURE")
    mod.object = arm_obj
    return obj


def build_model(model, offset_x):
    coll = bpy.data.collections.new(model["name"])
    bpy.context.scene.collection.children.link(coll)
    arm_data = bpy.data.armatures.new(model["name"] + "_rig")
    arm_data.display_type = "STICK"
    arm_obj = bpy.data.objects.new(model["name"], arm_data)
    arm_obj["texture"] = model["texture"]
    arm_obj["texture_size"] = list(model["texture_size"])
    arm_obj["eyes"] = model.get("eyes", "")
    coll.objects.link(arm_obj)
    bpy.context.view_layer.objects.active = arm_obj
    bpy.ops.object.mode_set(mode="EDIT")
    worlds = {}

    def add_bone(b, parent_world, parent_eb):
        local = Matrix.Translation(Vector(b["pivot"])) @ mc_rot(b["rot"]).to_4x4()
        world = parent_world @ local
        worlds[b["name"]] = (world, b)
        eb = arm_data.edit_bones.new(b["name"])
        eb.head, eb.tail = (0, 0, 0), (0, 1, 0)  # (a new bone has no length: its matrix could not be set)
        head = to_b(world.translation)
        rot_b = C @ world.to_3x3() @ C.transposed()
        length = max([max(bx["size"]) for bx in b["boxes"]] + [2]) / 16.0
        m = (rot_b @ BONE_AXES).to_4x4()
        m.translation = head
        eb.matrix = m
        eb.length = length
        if parent_eb is not None:
            eb.parent = parent_eb
        for c in b["children"]:
            add_bone(c, world, eb)

    for b in model["bones"]:
        add_bone(b, Matrix.Identity(4), None)
    bpy.ops.object.mode_set(mode="OBJECT")
    for name, (world, b) in worlds.items():
        pb = arm_obj.pose.bones[name]
        pb["mc_pivot"] = list(b["pivot"])
        pb["mc_rot"] = list(b["rot"])
        pb["mc_mirror"] = bool(b["mirror"])
    mat = material(model)
    count = 0
    for name, (world, b) in worlds.items():
        for i, bx in enumerate(b["boxes"]):
            obj = build_box(model, bx, name, world, arm_obj, mat, i, b["mirror"])
            coll.objects.link(obj)
            count += 1
    arm_obj.location.x = offset_x
    return arm_obj, count


def clear():
    for o in list(bpy.data.objects):
        bpy.data.objects.remove(o, do_unlink=True)
    for c in list(bpy.data.collections):
        bpy.data.collections.remove(c)


def previews(rigs):
    scene = bpy.context.scene
    scene.render.engine = "CYCLES"
    scene.cycles.device = "CPU"
    scene.cycles.samples = 24
    scene.cycles.use_denoising = False
    scene.render.resolution_x, scene.render.resolution_y = 960, 640
    scene.render.film_transparent = False
    world = bpy.data.worlds.new("Fog")
    world.use_nodes = True
    world.node_tree.nodes["Background"].inputs[0].default_value = (0.42, 0.44, 0.46, 1)
    world.node_tree.nodes["Background"].inputs[1].default_value = 0.9
    scene.world = world
    sun = bpy.data.objects.new("Sun", bpy.data.lights.new("Sun", "SUN"))
    sun.data.energy = 2.5
    sun.rotation_euler = (math.radians(50), 0, math.radians(30))
    scene.collection.objects.link(sun)
    ground = bpy.data.meshes.new("Ground")
    ground.from_pydata([(-20, -20, 0), (20, -20, 0), (20, 20, 0), (-20, 20, 0)], [], [(0, 1, 2, 3)])
    gmat = bpy.data.materials.new("Grass")
    gmat.diffuse_color = (0.18, 0.24, 0.14, 1)
    gmat.use_nodes = True
    gmat.node_tree.nodes["Principled BSDF"].inputs["Base Color"].default_value = (0.16, 0.22, 0.12, 1)
    ground.materials.append(gmat)
    gobj = bpy.data.objects.new("Ground", ground)
    scene.collection.objects.link(gobj)
    cam = bpy.data.objects.new("Camera", bpy.data.cameras.new("Camera"))
    scene.collection.objects.link(cam)
    scene.camera = cam
    shots = []
    for rig, _size in rigs:
        pts = [o.matrix_world @ Vector(c) for o in rig.children for c in o.bound_box]
        lo = Vector((min(p.x for p in pts), min(p.y for p in pts), min(p.z for p in pts)))
        hi = Vector((max(p.x for p in pts), max(p.y for p in pts), max(p.z for p in pts)))
        target = (lo + hi) / 2
        radius = (hi - lo).length / 2
        for label, (dx, dy, dz) in {"front_three_quarter": (-0.9, -1.0, 0.55), "side": (-1.0, 0.0, 0.12),
                                    "front": (0.0, -1.0, 0.12), "top": (-0.05, -0.2, 1.0)}.items():
            cam.data.lens = 50
            fov = 2 * math.atan(36 / 2 / cam.data.lens)  # (36 mm sensor width)
            dist = radius / math.sin(fov / 2) * 0.9
            cam.location = target + Vector((dx, dy, dz)).normalized() * dist
            cam.rotation_euler = (target - cam.location).to_track_quat("-Z", "Y").to_euler()
            path = os.path.join(PREVIEWS, "%s_%s.png" % (rig.name, label))
            scene.render.filepath = path
            bpy.ops.render.render(write_still=True)
            shots.append(path)
    bpy.data.objects.remove(cam, do_unlink=True)
    bpy.data.objects.remove(sun, do_unlink=True)
    bpy.data.objects.remove(gobj, do_unlink=True)
    return shots


clear()
spec = json.load(open(SPEC))
rigs = []
x = 0.0
for model in spec["models"]:
    rig, n = build_model(model, x)
    size = 2.2 if model["name"] == "big_lurker" else 1.5
    rigs.append((rig, size))
    print("built", model["name"], len(rig.data.bones), "bones,", n, "boxes")
    x += 8.0
bpy.context.scene.unit_settings.system = "METRIC"
if PREVIEWS:
    os.makedirs(PREVIEWS, exist_ok=True)
    for s in previews(rigs):
        print("preview", s)
bpy.ops.file.pack_all()
bpy.ops.wm.save_as_mainfile(filepath=OUT, compress=True)
print("saved", OUT)
