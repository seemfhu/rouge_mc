"""Exercise all three gate materials using the shipped GLSL on a depth target."""
from pathlib import Path
import sys
from zipfile import ZipFile
import numpy as np
sys.path.insert(0, str(Path(__file__).resolve().parents[1]/"preview"))
from gl import GL
from voxel import camera

def verify(path):
    def source(name):
        if path.is_dir():
            return (path/name).read_text()
        with ZipFile(path) as jar:
            return jar.read('assets/embercrypt/shaders/passage/'+name).decode()

    with GL(400,360) as g:
        shader=g.program(source('locks.vert'),source('locks.frag'))
        assert {'Camera','Gates'} <= set(g._types[shader])
        occluder=g.program(None, '#version 150\nout vec4 c; void main(){ c=vec4(0); gl_FragDepth=0.1; }')
        cam=camera(400,360,(0,1.7,0),7.8)
        gates=np.zeros((64,4),'f')
        def render(family,width,opening=0.,time=4.,obstruct=False):
            g.clear((0.,0.,0.,0.))
            if obstruct:
                g.draw(occluder,depth=True,depth_write=True)
            gates[0]=[0,0,0,width*.5]
            gates[1]=[4 if family else 3,family,opening,time]
            g.draw(shader,uniforms={'Camera':cam, 'Gates':gates},
                   blend='premul',depth=True,depth_write=False,count=108 if family==2 else 12)
            return g.read()[:,:,:3]
        for family,width in [(0,3),(0,-5),(0,7),(1,5),(1,-5),(2,5)]:
            closed=render(family,width)
            assert (closed>60).sum()>900
            assert np.any(closed!=render(family,width,time=4.25))
            partial=render(family,width,.46)
            assert 0 < partial.sum() < closed.sum()
            assert not render(family,width,1.).any()
            assert not render(family,width,obstruct=True).any()
            print('PASS gate material',family,'width',abs(width),'animation, release, depth occlusion')

if __name__=='__main__':
    verify(Path(sys.argv[1]) if len(sys.argv)>1 else Path('render/shaders'))
