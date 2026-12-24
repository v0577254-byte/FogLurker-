"""Run in Blender 4.3 with auto-execution disabled, on a copy of FogLurker.blend."""
import bpy as b, math, random, os
from mathutils import Vector
r=random.Random(1224)
scene=b.context.scene
for o in scene.objects:
    o.hide_render = o.parent != b.data.objects['big_lurker'] and o.name!='big_lurker'
rig=b.data.objects['big_lurker']
rig.location=(0,8.35,0)
rig.hide_render=False
# Align the snout axes with the lens without changing rest geometry.
from mathutils import Matrix
head=rig.pose.bones["head"]
jaw=b.data.objects["upper_jaw.0"].data.polygons
axes=Matrix((-jaw[1].normal,jaw[0].normal,jaw[4].normal))
head.matrix=Matrix.Translation(head.head) @ axes.to_4x4() @ head.matrix.to_3x3().to_4x4()
b.context.view_layer.update()
verts=[]; faces=[]; materials=[]
def box(x,y,z,w,d,h,mat):
    k=len(verts)
    verts.extend((x+u*w/2,y+v*d/2,z+a*h) for a in (0,1) for u,v in ((-1,-1),(1,-1),(1,1),(-1,1)))
    for f in [(3,2,1,0),(4,5,6,7),(0,1,5,4),(1,2,6,5),(2,3,7,6),(3,0,4,7)]:
        faces.append(tuple(k+i for i in f))
        materials.append(mat)
def pine(x,y,z,h):
    box(x,y,z,.73,.73,h,1)
    for i in range(2,h-4):
        rad=1 if i<4 else (2 if i%3 else 3)
        if i>h-4: rad=1
        for a in range(-rad,rad+1):
            for c in range(-rad,rad+1):
                if abs(a)+abs(c)>rad+1 or r.random()<.14:continue
                box(x+a,y+c,z+h-i,1,1,1,2)
                if i%3==0 or i==2:
                    box(x+a,y+c,z+h-i+1,1,1,.085,0)
    box(x,y,z+h-1,1,1,1,2)
    box(x,y,z+h,1,1,.1,0)
trees=[]
for y in range(1,44):
    for x in range(-min(44,2*y+4),min(25,y+4)):
        z=0 if -12<x<5 and y<11 else max(0,round(.13*y+1.3*math.sin(x*.31+y*.14)+.65*math.cos(y*.6)-1))
        if y<11 and (x<=-8 or x>=4):z=r.choice([0,.5,1])
        if abs(x)<3 and y<16:z=0
        box(x,y,z-6,1,1,5.88,3)
        box(x,y,z-.12,1,1,.12,0)
        if abs(x)<3 and y<15:continue
        if y<10 and -11<x<4:continue
        if r.random()<.13 and all((x-u)**2+(y-v)**2>9 for u,v in trees):
            trees.append((x,y))
            pine(x,y,z,r.randrange(8,18))
for x,y,h in [(-6,4,12),(-8,8,11),(-4,9,13),(3,7,12),(-3,13,9),(3,12,12),(-9,6,10)]:
    pine(x,y,0,h)
for i in range(120):
    x=r.uniform(-11,4); y=r.uniform(2,11)
    if abs(x)<1.65 and y>4:continue
    for j in range(r.randrange(2,7)):
        box(x+r.uniform(-.21,.21),y+r.uniform(-.21,.21),0,.036,.036,r.uniform(.04,.23),2)
for i in range(80):
    x=r.randrange(-36,13)*.25;y=r.randrange(9,43)*.25
    if abs(x)>1.65:box(x,y,0,r.choice([.25,.5,1]),.5,.07,0)
mesh=b.data.meshes.new('Taiga')
mesh.from_pydata(verts,[],faces)
obj=b.data.objects.new('Winter',mesh)
scene.collection.objects.link(obj)
for name,col,scale in [('Snow',(.54,.67,.85),14),('Spruce',(.061,.046,.039),9),('Needles',(.018,.056,.055),12),('Soil',(.073,.064,.06),13)]:
    m=b.data.materials.new(name);m.use_nodes=True
    nodes=m.node_tree.nodes; link=m.node_tree.links.new
    def node(t):return nodes.new('ShaderNode'+t)
    tex=node('TexCoord'); grid=node('VectorMath');grid.operation='SNAP'
    grid.inputs[1].default_value=(1/scale,1/scale,(3 if name=='Spruce' else 1)/scale)
    link(tex.outputs['Object'],grid.inputs[0])
    noise=node('TexWhiteNoise');link(grid.outputs[0],noise.inputs[0])
    ramp=node('ValToRGB');link(noise.outputs[0],ramp.inputs[0])
    for el,v in zip(ramp.color_ramp.elements, (.69,1.12) if name=='Snow' else (.2,1.45)):
        el.color=(*[c*v for c in col],1)
    link(ramp.outputs[0],nodes['Principled BSDF'].inputs[0])
    nodes['Principled BSDF'].inputs['Specular IOR Level'].default_value=.06
    mesh.materials.append(m)
mesh.polygons.foreach_set('material_index',materials)
scene.world=b.data.worlds.new('Dusk')
scene.world.color=(.065,.115,.195)
b.ops.object.light_add(type='SUN',location=(0,12,10))
sun=b.context.object
sun.rotation_euler=Vector((.44,-.85,-.68)).to_track_quat('-Z','Y').to_euler()
sun.data.energy=2.1;sun.data.color=(.54,.79,1);sun.data.angle=.11
b.ops.object.camera_add(location=(0,0,1.62),rotation=(math.pi/2,0,0))
cam=scene.camera=b.context.object
cam.data.lens=15;cam.data.shift_x=-.213;cam.data.shift_y=.008
scene.render.engine='CYCLES'
scene.cycles.samples=int(os.getenv('SAMPLES','12'))
scene.cycles.max_bounces=1
scene.cycles.sample_clamp_indirect=1.0
scene.cycles.use_denoising=False
scene.render.resolution_x=2560;scene.render.resolution_y=1024
scene.render.resolution_percentage=int(os.getenv('SIZE','100'))
scene.view_settings.view_transform='Standard'
scene.view_layers[0].use_pass_z=True
scene.use_nodes=True
nt=scene.node_tree;nt.nodes.clear()
rl=nt.nodes.new('CompositorNodeRLayers')
out=nt.nodes.new('CompositorNodeOutputFile')
out.base_path=os.getcwd();out.format.file_format='OPEN_EXR';out.format.color_depth='32'
out.file_slots[0].path='depth'
nt.links.new(rl.outputs['Depth'],out.inputs[0])
nt.links.new(rl.outputs['Image'],nt.nodes.new('CompositorNodeComposite').inputs[0])
scene.frame_set(1)
scene.render.filepath=os.path.abspath('light.png')
scene.render.image_settings.file_format='PNG'
b.ops.wm.save_as_mainfile(filepath=os.path.abspath('Winter.blend'))
b.ops.render.render(write_still=True)
import numpy as np
im=b.data.images.load(os.path.abspath('depth0001.exr'))
np.save('depth.npy',np.array(im.pixels[:],dtype='f').reshape(im.size[1],im.size[0],4)[::-1,:,0])
