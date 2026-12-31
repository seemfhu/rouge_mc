"""Sample the release shaders using the CPU-exported city and flight paths.
Usage: python3 preview/tides.py dist/<jar> fixture/v4 docs/rendering-v4
No Minecraft textures, client or actor simulation. Requires Mesa/EGL.
"""
from pathlib import Path
from zipfile import ZipFile
import sys
import numpy as np
from gl import GL,gl,U
from voxel import camera,draw
from scene import _atlas,_surfaces,_bloom,world_pass,resolve
from PIL import Image

jar,root,out=map(Path,sys.argv[1:])
out.mkdir(exist_ok=True,parents=True)
shaders="assets/embercrypt/shaders/passage/"
gl.glDepthFunc.argtypes=[U]
with ZipFile(jar) as f:
    code={n[len(shaders):]:f.read(n).decode() for n in f.namelist()
          if n.startswith(shaders) and n.endswith(('.frag','.vert'))}
for name in ('lagoon.vert','lagoon.frag','world.frag','depthcue.frag'):
    assert (root/name).read_text()==code[name]

def program(g,name):
    return g.program(code[name+'.vert'],code[name+'.frag'])

def base(g,tier,focus,span,t,impacts=None,weather=None):
    cam=camera(g.width,g.height,focus,span)
    g.clear((.017,.05,.1,1.))
    folder=root/str(tier)
    draw(g,folder,cam)
    irradiance=_atlas(g,folder/'irradiance.rgba')
    style=resolve(root,tier,'auto')
    world_pass(g,root,cam,tier,2,irradiance,style,t)
    _surfaces(g,root,folder,cam,tier,2,1.1,irradiance,style,t,impacts,weather)
    return cam

def save(name,pic):
    pic.save(out/(name+'.jpg'),quality=91,subsampling=0)
    print('PASS',name,flush=True)

with GL(1152,648) as g:
    # Compare the same shoreline with/without the exported water impulses.
    lines=(root/'particles0.txt').read_text().splitlines()
    t,n,m=map(float,lines[0].split())
    hits=np.fromstring(lines[1],sep=' ',dtype='f').reshape(-1,4)
    items=np.fromstring(lines[2],sep=' ',dtype='f').reshape(-1,4)
    assert len(hits)==int(m)>0 and len(items)==2*int(n)
    focus=(float(hits[:,0].mean())-4,2.,float(hits[:,1].mean()))
    base(g,1,focus,17.,t)
    still=g.read()
    cam=base(g,1,focus,17.,t,hits)
    rings=g.read()
    assert np.any(np.abs(still.astype(float)-rings)>7)
    p=program(g,'drift')
    g.draw(p,uniforms=dict(Camera=cam,Base=(0.,-1/9,0.),Items=items),
           depth=True,depth_write=False,blend='alpha',count=6*int(n))
    assert np.any(g.read()!=rings)
    save('Petals',_bloom(g,root))

with GL(1152,648) as g:
    focus=(3.,1.,34.)
    t=3.34
    weather=(1.,.65,.94)
    cam=base(g,5,focus,30.,t,weather=weather)
    rain=program(g,'storm')
    for layer,count in enumerate([3,53*53*6,53*53*6,97*6]):
        gl.glDepthFunc(516 if layer==0 else 515)
        g.draw(rain,uniforms=dict(Camera=cam,Base=(0.,0.,0.),Grid=(focus[0],focus[2],.9),
               Columns=53,Rows=53,Weather=(t,weather[1],weather[2]),Layer=layer),
               depth=True,depth_write=False,blend='premul',count=count)
    lens=program(g,'squall')
    g.draw(lens,uniforms=dict(Glass=(t,.65,.94,g.width/g.height),Refract=1),
           textures={'Behind':g.read(False)[::4,::4]},depth_write=False,blend='premul',count=104*6)
    save('Tempest',_bloom(g,root))

with GL(640,400) as g:
    portal=program(g,'tidewindow')
    images=[]
    for i,ctr in enumerate([-35,-38,-37,0]):
        cam=base(g,i+1,(0,2.,ctr-6.),15.,7.)
        axis=4.5 if i==2 else 3.5
        g.draw(portal,uniforms=dict(Camera=cam,Base=(.5,axis,ctr-8.94),Ferry=(7.,i+2,1.,axis)),
               blend='premul',depth=True,depth_write=False,count=756)
        images.append(np.asarray(_bloom(g,root)))
    save('Ferry',Image.fromarray(np.vstack([np.hstack(images[:2]),np.hstack(images[2:])])))

with GL(420,360) as g:
    shader=program(g,'locks')
    rows=[]
    for progress in [0.,.40]:
        row=[]
        for style in range(3):
            g.clear((.042,.087,.129,1.))
            gates=np.zeros((64,4),'f')
            gates[0]=[0.,0.,0.,2.5]
            gates[1]=[4 if style else 3,style,progress,7.5]
            g.draw(shader,uniforms=dict(Camera=camera(g.width,g.height,(0,1.8,.4),7.),Gates=gates),
                blend='premul',depth=True,depth_write=False,count=108 if style==2 else 12)
            row.append(g.read()[:,:,:3])
        rows.append(np.hstack(row))
    save('Locks',Image.fromarray(np.vstack(rows)))
