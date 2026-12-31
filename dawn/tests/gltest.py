#!/usr/bin/env python3
"""Compile the actual jar's shader programs and probe synthetic surfaces on Mesa."""
import argparse
import ctypes as ct
import os
import zipfile
from pathlib import Path

os.environ.update(EGL_PLATFORM='surfaceless', LIBGL_ALWAYS_SOFTWARE='1',
                  MESA_GL_VERSION_OVERRIDE='3.2', MESA_GLSL_VERSION_OVERRIDE='150',
                  MESA_SHADER_CACHE_DISABLE='true')
E, G = ct.CDLL('libEGL.so.1'), ct.CDLL('libGL.so.1')
P, I, F, S = ct.c_void_p, ct.c_int, ct.c_float, ct.c_char_p
W, H = 320, 200
ROOT = 'assets/embercrypt/shaders/passage/'
PROGRAMS = ['world', 'vista', 'depthcue', 'lagoon', 'storm', 'squall']


def fn(name, ret, *args):
    f = getattr(E if name.startswith('egl') else G, name)
    f.argtypes, f.restype = args, ret
    return f


def ints(*a):
    return (I * len(a))(*a)


def start():
    d = fn('eglGetDisplay', P, P)(None)
    assert d and fn('eglInitialize', I, P, P, P)(d, None, None)
    assert fn('eglBindAPI', I, I)(0x30A2)
    config, n = P(), I()
    # RGBA8, desktop OpenGL and an offscreen pbuffer.
    attrib = ints(0x3024,8,0x3023,8,0x3022,8,0x3021,8,0x3033,1,0x3040,8,0x3038)
    assert fn('eglChooseConfig', I, P,P,P,I,P)(d,attrib,ct.byref(config),1,ct.byref(n)) and n.value
    buf = fn('eglCreatePbufferSurface', P, P,P,P)(d,config,ints(0x3057,W,0x3056,H,0x3038))
    opts = ints(0x3098,3,0x30FB,2,0x30FD,1,0x3038)
    ctx = fn('eglCreateContext', P, P,P,P,P)(d,config,None,opts)
    assert buf and ctx and fn('eglMakeCurrent', I, P,P,P,P)(d,buf,buf,ctx)
    glstr = fn('glGetString', S, I)
    print(' / '.join(glstr(i).decode() for i in (0x1F01,0x1F02,0x8B8C)))
    vao = I()
    fn('glGenVertexArrays', None, I,P)(1,ct.byref(vao))
    fn('glBindVertexArray', None, I)(vao.value)
    fn('glViewport', None, I,I,I,I)(0,0,W,H)
    return d,buf,ctx


def compile_pair(name, read):
    prog = fn('glCreateProgram', I)()
    for ext, kind in [('vert',0x8B31),('frag',0x8B30)]:
        src = S(read(ROOT+name+'.'+ext))
        sh = fn('glCreateShader', I, I)(kind)
        fn('glShaderSource', None, I,I,P,P)(sh,1,ct.byref(src),None)
        fn('glCompileShader', None, I)(sh)
        check(sh, 'Shader', name+'.'+ext)
        fn('glAttachShader',None,I,I)(prog,sh)
        fn('glDeleteShader',None,I)(sh)
    fn('glLinkProgram',None,I)(prog)
    check(prog, 'Program', name)
    return prog


def check(obj, kind, label):
    ok = I()
    fn('glGet'+kind+'iv',None,I,I,P)(obj,0x8B81 if kind=='Shader' else 0x8B82,ct.byref(ok))
    if not ok.value:
        log = ct.create_string_buffer(8192)
        fn('glGet'+kind+'InfoLog',None,I,I,P,P)(obj,len(log),None,log)
        raise AssertionError(label+': '+log.value.decode())


def uniform(prog, name, value):
    loc = fn('glGetUniformLocation',I,I,S)(prog,name.encode())
    if loc < 0:
        return
    if type(value) is int:
        fn('glUniform1i',None,I,I)(loc,value)
    else:
        values = (value,) if type(value) is float else value
        p = (F * len(values))(*values)
        if name == 'Camera':
            fn('glUniformMatrix4fv',None,I,I,ct.c_ubyte,P)(loc,1,0,p)
        else:
            size = min(len(values),4)
            fn('glUniform%dfv'%size,None,I,I,P)(loc,len(values)//size,p)


def fill(unit, w, h, rgba):
    tex = I()
    fn('glActiveTexture',None,I)(0x84C0+unit)
    fn('glGenTextures',None,I,P)(1,ct.byref(tex))
    fn('glBindTexture',None,I,I)(0x0DE1,tex.value)
    for code in [0x2800,0x2801]:
        fn('glTexParameteri',None,I,I,I)(0x0DE1,code,0x2600)
    fn('glTexImage2D',None,I,I,I,I,I,I,I,I,P)(0x0DE1,0,0x8058,w,h,0,0x1908,0x1401,rgba)


def draw(prog,count=3,**opts):
    fn('glUseProgram',None,I)(prog)
    for k,v in opts.items():
        uniform(prog,k,v)
    fn('glClear',None,I)(0x4000)
    fn('glDrawArrays',None,I,I,I)(4,0,count)
    pixels = (ct.c_ubyte*(W*H*4))()
    fn('glReadPixels',None,I,I,I,I,I,I,P)(0,0,W,H,0x1908,0x1401,pixels)
    err = fn('glGetError',I)()
    assert err==0, hex(err)
    return bytes(pixels)


def brightness(px,x0=0,x1=W):
    rgb = b''.join(px[(y*W+x0)*4:(y*W+x1)*4] for y in range(H))
    return (sum(rgb)-sum(rgb[3::4]))/(len(rgb)*.75)


def probes(p, baseline):
    # Orthographic top-down camera and a stone plane around y=4, no emissive voxels.
    camera = (1/32,0,0,0, 0,0,-1/32,0, 0,1/20,0,0, 0,0,4/32,1)
    fill(0,W,H,bytes([126,138,160,255])*W*H)
    fill(1,W,H,bytes([128,0,0,255])*W*H)
    fill(2,1024,1024,(bytes([48,80,4,31])*512+bytes([74,109,135,0])*512)*1024)
    fill(3,512,512,bytes([24,8,0,255])*512*512)
    fill(4,512,512,bytes([151,171,150,240])*512*512)
    common = dict(Camera=camera,Style=(0,0,1,0),Tier=4,Quality=2,Strength=1.,Time=3.33)
    k = .70710678
    # Tilt toward the horizon so both rising bolt segments and raindrops are visible.
    angle = (k/32,-.5*k/20,-.866*k/64,0, 0,.866/20,-.5/64,0,
             -k/32,-.5*k/20,-.866*k/64,0, 0,0,0,1)
    env = dict(Camera=angle,Weather=(3.33,.7,.92),Grid=(0,0,.8),Columns=94,Rows=112)
    rows, images = {}, {}
    print('Mean RGB byte, synthetic terrain. Columns: center / edge / sea / floor / '
          'lagoon / rain / splash / bolt / lens')
    for label, rain, wet, dawn, flash, shade in [
            ('opening',.622,.1,0.,0.,.57), ('storm',1.,1.,0.,0.,.96),
            ('flash',1.,1.,0.,1.,.96), ('break',0.,.69,.5,0.,.24), ('sun',0.,.18,1.,0.,0.)]:
        state = (rain,wet,dawn,0.)
        values = dict(common,Tempest=state,SkyBreak=(1.,flash,shade,1.),Court=(1.,dawn,0.,0.))
        w = draw(p['world'],**values,Scene=0,Depth=1,Irradiance=2,WindTime=3.33)
        v = draw(p['vista'],**values,Focus=(0,0,.2),View=(32,20,4),Weather=(1.,.5,flash))
        d = draw(p['depthcue'],**values,count=6,Kind=1,Irradiance=2,Shade=3,Tiles=(-26,1,0,52))
        l = draw(p['lagoon'],**values,count=6,Mirror=4,Tiles=(16,0,0,16),
                 Weather=((1.,.5,flash) if rain else (0.,0.,0.)),Coast=(4,0,0,-1))
        # Always force the bolt's active clock, even in sunshine, to probe masking.
        r = draw(p['storm'],count=6*94*112,Layer=1,Tempest=state,**env)
        s = draw(p['storm'],count=6*94*112,Layer=2,Tempest=state,**env)
        b = draw(p['storm'],count=6*97,Layer=3,Tempest=state,**env)
        q = draw(p['squall'],count=6*128,Glass=(4,.7,0,1.6),Tempest=state)
        if not baseline:
            if not rain:
                fog = draw(p['storm'],Layer=0,Tempest=state,**env)
                assert not any(map(any,[fog,r,s,b,q])), 'leftover haze, rain or lens coverage'
            assert min(w[3::4]) == 255, 'changed terrain alpha'
        images[label] = w
        if label == 'storm':
            pier = draw(p['world'],**values,Base=(0,0,-33),Scene=0,Depth=1,Irradiance=2,WindTime=3.33)
            uniform(p['world'],'Base',(0,0,0))
        rows[label] = [brightness(w,140,180),brightness(w,274,306),
                       *map(brightness,[v,d,l,r,s,b,q])]
        print(label.ljust(6), ' '.join('%7.3f'%n for n in rows[label]))
    if baseline:
        return
    storm, sun = rows['storm'], rows['sun']
    assert 0 < storm[1] < storm[0], 'outer court should be darker'
    assert sun[0] > storm[0] and sun[1] > storm[1], 'dawn should lift terrain'
    assert rows['flash'][1] > storm[1], 'lightning should reveal the perimeter'
    assert min(rows['flash'][2],sun[2]) > storm[2], 'sky sea lighting'
    assert min(rows['flash'][4],sun[4]) > storm[4], 'water lighting'
    assert brightness(pier,150,170) > 2*brightness(pier,230,250), 'entrance pier must remain legible'
    assert brightness(images['break'],14,46) > rows['break'][1], 'sweep moves west to east'
    assert storm[1] < rows['opening'][1], 'closing darkness'
    assert min(storm[2:]) > 0, 'synthetic storm pass returned empty image'
    assert storm[5] > rows['opening'][5] > sun[5], 'rain must strengthen during combat'
    bolts = [draw(p['storm'],count=6*97,Layer=3,Tempest=(1.,1.,0.,j),**env)
             for j in range(3)]
    assert len(set(bolts)) == 3 and all(map(any,bolts)), 'lightning styles should be distinct'
    off = dict(env,Weather=(3.33,.7,0.))
    assert not any(draw(p['storm'],count=6*97,Layer=3,Tempest=(1.,1.,0.,0.),**off)), 'flash-off bolt'
    print('Dawn pixel probes passed.')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('jar')
    parser.add_argument('--overlay',type=Path,help='prefer unpacked assets in this directory')
    parser.add_argument('--compile-only',action='store_true')
    parser.add_argument('--baseline',action='store_true',help='measure old jar without dawn assertions')
    args = parser.parse_args()
    if not __debug__:
        parser.error('Run without -O for validation.')
    d,buf,ctx = start()
    with zipfile.ZipFile(args.jar) as jar:
        def read(path):
            if args.overlay and (args.overlay/path).is_file():
                return (args.overlay/path).read_bytes()
            return jar.read(path)
        p = {name:compile_pair(name,read) for name in PROGRAMS}
    print('Linked:', ', '.join(p))
    if not args.compile_only:
        probes(p, args.baseline)
    fn('eglMakeCurrent',I,P,P,P,P)(d,None,None,None)
    fn('eglDestroyContext',I,P,P)(d,ctx)
    fn('eglDestroySurface',I,P,P)(d,buf)
    fn('eglTerminate',I,P)(d)


if __name__ == '__main__':
    main()
