"""Exercise StormFront's material, impact, strike and lens programs in Mesa."""
from pathlib import Path
from zipfile import ZipFile
import sys

import numpy as np

sys.path.insert(0,str(Path(__file__).resolve().parents[1]/"preview"))
from gl import GL, gl
from voxel import camera

def verify(source):
    root=Path(source)
    def read(name):
        if root.is_dir():
            return (root/name).read_text()
        with ZipFile(root) as jar:
            return jar.read("assets/embercrypt/shaders/passage/"+name).decode()

    w,h=640,360
    with GL(w,h) as g:
        rain=g.program(read('storm.vert'),read('storm.frag'))
        glass=g.program(read('squall.vert'),read('squall.frag'))
        assert {'Camera','Base','Grid','Weather','Layer','Columns','Rows'}<=set(g._types[rain])
        assert {'Behind','Glass','Refract'}<=set(g._types[glass])
        center=(3.,1.,34.)
        args=dict(Camera=camera(w,h,center,31.),Base=(0.,0.,0.),Grid=(center[0],center[2],1.1),
                  Columns=41,Rows=40)
        for layer,vertices in enumerate([3,41*40*6,41*40*6,97*6]):
            g.clear((0.,0.,0.,0.))
            g.draw(rain,uniforms=dict(args,Weather=(3.39,.7,.8),Layer=layer),count=vertices,depth_write=False)
            shade=g.read()
            count=np.any(shade[:,:,:3]>5,axis=2).sum()
            assert count>45,(layer,count)
            if layer==3:
                assert (shade[:,:,2]>145).sum()>24
            print("PASS storm layer",layer,count,"lit pixels")
        scene=np.full((h//4,w//4,3),155,np.uint8)
        variants=[]
        for refract in [0,1]:
            g.clear((0.,0.,0.,0.))
            g.draw(glass,uniforms=dict(Glass=(3.39,.7,.8,w/h),Refract=refract),
                   textures={"Behind":scene},count=104*6,depth_write=False)
            rgb=g.read()[:,:,:3]
            assert not np.any(rgb[h//4:h*3//4,w//4:w*3//4])
            assert (rgb>10).sum()>50
            variants.append(rgb)
        assert np.any(variants[0]!=variants[1])
        print("PASS both lens modes and unobstructed central region")
        for layer in (1,2):
            frames=[]
            for t in (0.,128.):
                g.clear((0.,0.,0.,0.))
                g.draw(rain,uniforms=dict(args,Weather=(t,.65,0.),Layer=layer),count=41*40*6,depth_write=False)
                frames.append(g.read().astype(np.float32))
            assert np.abs(frames[0]-frames[1]).mean()<.12
        print("PASS 128-second rain clock")
if __name__=="__main__":
    verify(sys.argv[1] if len(sys.argv)>1 else 'render/shaders')
