"""Validate Moon Passage in the published jar with Mesa; no Minecraft assets."""
from pathlib import Path
import sys
from zipfile import ZipFile
import numpy as np
sys.path.insert(0,str(Path(__file__).resolve().parent.parent/'preview'))
from gl import GL
from voxel import camera

def check(vs,fs):
    with GL(304,296) as g:
        prog=g.program(vs,fs)
        assert g._types[prog]=={'Camera':0x8B5C,'Base':0x8B51,'Ferry':0x8B52}
        def draw(to,unfold,time=12.75):
            cm=camera(g.width,g.height,(0.,-.42,.54),8.5)
            axis=4.5 if to==4 else 3.5
            g.clear()
            g.draw(prog,uniforms=dict(Camera=cm,Base=(0.,0.,0.),Ferry=(time,to,unfold,axis)),
                   blend='premul',depth=True,depth_write=False,count=756)
            return g.read()[:,:,:3].astype(np.int16)
        seen=[]
        for dest in range(2,6):
            sealed=draw(dest,0.)
            transit=draw(dest,.65)
            ready=draw(dest,1.)
            assert ready.mean()>4. and sealed.mean()>2.
            assert np.abs(ready-transit).mean()>2. and np.abs(transit-sealed).mean()>2.
            for other in seen:
                assert np.abs(other-ready).mean()>1.,'duplicated destination'
            seen.append(ready)
            # Geometry, droplets, water and floor arrows share the 128 s clock.
            assert np.abs(draw(dest,1.,0.)-draw(dest,1.,128.)).mean()<.02
        print('PASS  MoonGate 4 distinct destinations, 3 stages, wrapped world clock')

if __name__=='__main__':
    with ZipFile(sys.argv[1]) as jar:
        tide=jar.read('io/embercrypt/client/TideWindow.class')
        assert b'io/embercrypt/client/MoonGate' in tide and b'Ferry' in tide
        assert b'glUniform4f' in jar.read('io/embercrypt/client/MoonGate.class')
        check(*(jar.read('assets/embercrypt/shaders/passage/tidewindow.'+ext).decode() for ext in ('vert','frag')))
