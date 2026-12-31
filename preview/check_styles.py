"""Check the JAR's auto/override table and all three GLSL programs on Mesa."""
from itertools import combinations
from pathlib import Path
import sys
import numpy as np
from gl import GL
from scene import MODES, render, resolve

def verify(root):
    auto = [[0,1,0,0], [0,.52,0,.48], [0,0,0,1], [.40,0,0,.60], [0,0,1,0]]
    for tier,expected in enumerate(auto,1):
        np.testing.assert_allclose(resolve(root,tier,"auto"), expected)
        np.testing.assert_allclose([resolve(root,tier,s) for s in MODES[1:]],np.eye(4))
    with GL(64,64) as g:
        for name in ("world","lagoon","depthcue"):
            program = g.program((root/(name+".vert")).read_text(),(root/(name+".frag")).read_text())
            assert g._types[program].get("Style")==0x8B52, name+" lost its style uniform"
            if name=="world":
                assert {"Tier","Quality","Scene","Depth","Irradiance","Camera","Base"} <= set(g._types[program])
    print("PASS",root,"25 style mappings, active shader uniforms")
    def shot(tier,center,quality,style="auto",world=True):
        picture=render(root,tier,center,30,width=448,height=252,style=style,
                       quality=quality,strength=.86,world=world)
        pixels=np.asarray(picture,dtype=np.float32)
        assert 10<pixels.mean()<220 and pixels.std()>12
        return pixels

    center=(4,2,-22)
    for quality in (1,2):
        market={s:shot(4,center,quality,s) for s in MODES}
        for a,b in combinations(MODES,2):
            assert np.abs(market[a]-market[b]).mean()>3.,(a,b,quality)
        # Blue-hour D should cool stone and water while preserving warm lamps.
        def cool(frame):return (frame[:,:,2]-frame[:,:,0]).mean()
        assert cool(market['auto'])>cool(market['D'])+5
        print("PASS",root,"quality",quality,"distinct market presets, blue-hour D")
    for tier,focus in [(1,(-9,2,8)),(2,(-20,2,5)),(3,(23,2,-6)),(5,(13,2,19))]:
        shot(tier,focus,1)
    for quality in (0,1):
        a,b=[shot(4,center,quality,s,False) for s in ("A","B")]
        assert np.abs(a-b).mean()>2
    print("PASS",root,"five floors, LOW and world-pass bypass")

if __name__=="__main__":
    for arg in sys.argv[1:]:
        verify(Path(arg))
