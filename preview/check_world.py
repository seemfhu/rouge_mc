"""Check the shipped GLSL, real texture FBOs and color-only blits in Mesa.

This exercises the graphics operations, not Forge hooks or LWJGL linkage.
"""
import sys
from pathlib import Path
import ctypes as ct
import numpy as np
from gl import GL, gl, P, I, U, _declare, _check_gl
from scene import _atlas, camera, draw, resolve

for name, result, args in [
    ('Scissor', None, (I,I,I,I)),
    ('GenFramebuffers', None, (I,P)),
    ('BindFramebuffer', None, (U,U)),
    ('FramebufferTexture2D', None, (U,U,U,U,I)),
    ('CheckFramebufferStatus', U, (U,)),
    ('BlitFramebuffer', None, (I,)*8+(U,U))
]:
    _declare(gl,'gl'+name,result,*args)

FB, DRAW, TEX = 0x8D40, 0x8CA9, 0x0DE1

def fbo(color, depth=0):
    target = U()
    gl.glGenFramebuffers(1,ct.byref(target))
    gl.glBindFramebuffer(FB,target.value)
    gl.glFramebufferTexture2D(FB,0x8CE0,TEX,color,0)
    if depth:
        gl.glFramebufferTexture2D(FB,0x8D00,TEX,depth,0)
    assert gl.glCheckFramebufferStatus(FB)==0x8CD5
    return target.value

def depth_copy(w,h):
    out=np.empty((h,w), np.uint32)
    gl.glReadPixels(0,0,w,h,0x1902,0x1405,out.ctypes.data)
    _check_gl('read depth')
    return out

def verify(root,w,h,quality):
    with GL(w,h) as g:
        blank=np.zeros((h,w,4),np.uint8)
        scene=g.upload(blank,'nearest')
        depth=g.upload(blank,'nearest')
        gl.glBindTexture(TEX,depth)
        gl.glTexImage2D(TEX,0,0x81A6,w,h,0,0x1902,0x1405,None)
        main=fbo(scene, depth)
        g.clear((.21,.35,.6,.34))
        local=camera(w,h,(-9,2,8),34.)
        draw(g,root/'1',local)
        # The top-down camera can fill every pixel. Reserve a sky sample.
        gl.glEnable(0x0C11)
        gl.glScissor(w-16,0,16,16)
        g.clear((.21,.35,.6,.34))
        gl.glDisable(0x0C11)
        original=g.read(flip=False)
        z=depth_copy(w,h)
        sky=z==0xffffffff
        assert sky.any() and not sky.all()
        target=fbo(g.upload(blank,'nearest'))
        shader=g.program((root/'world.vert').read_text(),(root/'world.frag').read_text())
        atlas=_atlas(g,root/'1'/'irradiance.rgba')
        # Base and camera both shift, as in the camera-relative Minecraft pass.
        base=np.array([11.,-12.,-22.],np.float32)
        cam=local.copy()
        cam[:3,3]-=cam[:3,:3]@base
        g.draw(shader,uniforms=dict(Camera=cam,Base=base,Tier=0,Quality=quality,
                                    Style=resolve(root,1,"auto")),
               textures=dict(Scene=scene,Irradiance=atlas,Depth=depth),
               depth=False,depth_write=False)
        graded=g.read(flip=False)
        assert np.array_equal(graded[sky],original[sky])
        assert np.array_equal(graded[:,:,3],original[:,:,3])
        assert np.any(graded[:,w//2:]!=original[:,w//2:])
        for start in [w//2,0]:
            gl.glBindFramebuffer(FB,target)
            gl.glBindFramebuffer(DRAW,main)
            gl.glBlitFramebuffer(start,0,w,h,start,0,w,h,0x4000,0x2600)
            gl.glBindFramebuffer(FB,main)
            _check_gl('blit')
            result=g.read(flip=False)
            assert np.array_equal(result[:,:start],original[:,:start])
            assert np.array_equal(result[:,start:],graded[:,start:])
            assert np.array_equal(z,depth_copy(w,h))
        print('PASS',w,h,'quality',quality,'split/full, RGB, alpha, sky, depth')

if __name__=='__main__':
    for quality in (1,2):
        verify(Path(sys.argv[1]), 389+quality,220,quality)
