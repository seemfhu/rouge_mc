#!/usr/bin/env python3
"""Run the mod's actual GLSL 150 shaders against a captured frame with Mesa/EGL."""
import argparse
import ctypes as c
from ctypes import c_float as F, c_int as I, c_uint as U, c_void_p as P, c_char_p as S, c_ubyte as B
from pathlib import Path
from math import cos, sin, radians
import os, struct, zlib, time
os.environ.setdefault("EGL_PLATFORM", "surfaceless")
os.environ.setdefault("LIBGL_ALWAYS_SOFTWARE", "true")
os.environ.setdefault("MESA_GL_VERSION_OVERRIDE", "3.2")
os.environ.setdefault("MESA_GLSL_VERSION_OVERRIDE", "150")
os.environ.setdefault("MESA_SHADER_CACHE_DISABLE", "true")
os.environ.setdefault("XDG_CACHE_HOME", str(Path(__file__).parent.resolve() / ".cache"))
root = Path(__file__).resolve().parents[1]/"build/encore/preview"
shaders = Path(__file__).resolve().parent / "res/assets/embercrypt/encore"
egl = c.CDLL("libEGL.so.1")
gl = c.CDLL("libGL.so.1")
def bind(name, result, *args):
    proc = getattr(egl if name.startswith("egl") else gl, name)
    proc.argtypes = args
    proc.restype = result
    globals()[name] = proc
def ints(*seq): return (I*len(seq))(*seq)
def floats(*seq): return (F*len(seq))(*seq)

bind("eglGetDisplay", P, P)
bind("eglInitialize", U, P, P, P)
bind("eglBindAPI", U, U)
bind("eglChooseConfig", U, P, P, P, I, P)
bind("eglCreatePbufferSurface", P, P, P, P)
bind("eglCreateContext", P, P, P, P, P)
bind("eglMakeCurrent", U, P, P, P, P)
bind("eglGetError", U)
bind("eglDestroyContext", U, P, P)
bind("eglDestroySurface", U, P, P)
bind("eglTerminate", U, P)
bind("glGetString", S, U)
bind("glGetError", U)
bind("glCreateShader", U, U)
bind("glShaderSource", None, U, I, P, P)
bind("glCompileShader", None, U)
bind("glGetShaderiv", None, U, U, P)
bind("glGetShaderInfoLog", None, U, I, P, P)
bind("glCreateProgram", U)
bind("glAttachShader", None, U, U)
bind("glBindAttribLocation", None, U, U, S)
bind("glGetAttribLocation", I, U, S)
bind("glLinkProgram", None, U)
bind("glGetProgramiv", None, U, U, P)
bind("glGetProgramInfoLog", None, U, I, P, P)
bind("glUseProgram", None, U)
bind("glGetUniformLocation", I, U, S)
bind("glUniform1i", None, I, I)
bind("glUniform3f", None, I, F, F, F)
bind("glUniform4f", None, I, F, F, F, F)
bind("glUniformMatrix4fv", None, I, I, B, P)
bind("glGenVertexArrays", None, I, P)
bind("glGenBuffers", None, I, P)
bind("glBindVertexArray", None, U)
bind("glBindBuffer", None, U, U)
bind("glBufferData", None, U, c.c_ssize_t, P, U)
bind("glEnableVertexAttribArray", None, U)
bind("glVertexAttribPointer", None, U, I, U, B, I, P)
bind("glGenTextures", None, I, P)
bind("glActiveTexture", None, U)
bind("glBindTexture", None, U, U)
bind("glTexImage2D", None, U, I, I, I, I, I, U, U, P)
bind("glTexParameteri", None, U, U, I)
bind("glViewport", None, I, I, I, I)
bind("glDisable", None, U)
bind("glEnable", None, U)
bind("glClearColor", None, F, F, F, F)
bind("glClear", None, U)
bind("glDepthMask", None, B)
bind("glDepthFunc", None, U)
bind("glBlendFunc", None, U, U)
bind("glDrawArrays", None, U, I, I)
bind("glReadPixels", None, I, I, I, I, U, U, P)
bind("glPixelStorei", None, U, I)
bind("glFinish", None)

def check_egl(what, ok):
    if not ok: raise RuntimeError(f"{what} failed EGL error {eglGetError():#x}")
    return ok
def check_gl(what):
    e = glGetError()
    if e: raise RuntimeError(f"{what} failed GL error {e:#x}")
def setup(w,h):
    display = check_egl('getDisplay',eglGetDisplay(None))
    major,minor=I(),I()
    check_egl('initialize',eglInitialize(display,c.byref(major),c.byref(minor)))
    check_egl('bindAPI',eglBindAPI(0x30A2))
    config, n = P(),I()
    end=0x3038
    attrs=ints(0x3033,1, 0x3040,8, 0x3024,8, 0x3023,8, 0x3022,8, 0x3021,8, 0x3025,24, 0x3031,0, end)
    check_egl('chooseConfig',eglChooseConfig(display,attrs,c.byref(config),1,c.byref(n)))
    if not n.value: raise RuntimeError("No RGBA8 D24 EGL configuration")
    surface = check_egl('pbuffer',eglCreatePbufferSurface(display,config,ints(0x3057,w,0x3056,h,end)))
    ctx = check_egl('core context',eglCreateContext(display,config,None,ints(0x3098,3,0x30FB,2,0x30FD,1,end)))
    check_egl('makeCurrent',eglMakeCurrent(display,surface,surface,ctx))
    print("EGL %d.%d"% (major.value,minor.value),*[glGetString(k).decode() for k in [0x1F01,0x1F02,0x8B8C]])
    return display,surface,ctx

attrs = (b"Position",b"Colour",b"Kind")
def link(srcs):
    p=glCreateProgram()
    for src,kind in zip(srcs,(0x8B31,0x8B30)):
        q=glCreateShader(kind)
        glShaderSource(q,1,c.byref(S(src)),None)
        glCompileShader(q)
        ok=I()
        glGetShaderiv(q,0x8B81,c.byref(ok))
        log=c.create_string_buffer(65536)
        glGetShaderInfoLog(q,len(log),None,log)
        if log.value: print(log.value.decode())
        if not ok.value: raise RuntimeError("compile failed: "+("vertex" if kind==0x8B31 else "fragment"))
        glAttachShader(p,q)
    for i,name in enumerate(attrs): glBindAttribLocation(p,i,name)
    glLinkProgram(p)
    ok=I()
    glGetProgramiv(p,0x8B82,c.byref(ok))
    log=c.create_string_buffer(65536)
    glGetProgramInfoLog(p,len(log),None,log)
    if log.value: print(log.value.decode())
    if not ok.value: raise RuntimeError("shader link failed")
    glUseProgram(p)
    uniforms={key:glGetUniformLocation(p,key.encode()) for key in ("MVP","Camera","Show","Player","Bake")}
    print("Linked attributes",{a.decode():glGetAttribLocation(p,a) for a in attrs},"uniforms",uniforms)
    check_gl("link")
    return uniforms

def upload_texture(texdata):
    if len(texdata)!=512*512*4:raise ValueError(f"expected 512×512 RGBA, got {len(texdata)} bytes")
    tex=U()
    glGenTextures(1,c.byref(tex))
    glActiveTexture(0x84C0)
    glBindTexture(0x0DE1,tex)
    for key in [0x2802,0x2803]: glTexParameteri(0x0DE1,key,0x812F)
    for key in [0x2801,0x2800]: glTexParameteri(0x0DE1,key,0x2601)
    glTexImage2D(0x0DE1,0,0x8058,512,512,0,0x1908,0x1401,texdata)
    check_gl("texture")

def upload_geometry(data, label):
    if len(data)%96: raise ValueError(f"{label} is not a multiple of 96 bytes")
    vao,bo=U(),U()
    glGenVertexArrays(1,c.byref(vao))
    glGenBuffers(1,c.byref(bo))
    glBindVertexArray(vao)
    glBindBuffer(0x8892,bo)
    glBufferData(0x8892,len(data),data,0x88E4)
    for i,(n,off) in enumerate([(3,0),(4,12),(1,28)]):
        glEnableVertexAttribArray(i)
        glVertexAttribPointer(i,n,0x1406,0,32,off)
    check_gl(label)
    if label:print(f"{label} {len(data)//96:,} triangles")
    return vao,len(data)//32

def render(w,h,focusZ,dist,span,uni,buffers,opts):
    pitch=radians(36)
    s,co=sin(pitch),cos(pitch)
    near,far=.05,256
    # glUniformMatrix4fv takes column-major P*Rx(+36). Camera is subtracted in the shader.
    dx,dy,dz=2/span,2*w/(span*h),-2/(far-near)
    mvp=floats(dx,0,0,0, 0,dy*co,dz*s,0, 0,-dy*s,dz*co,0, 0,0,-(far+near)/(far-near),1)
    cam=(.5,80+dist*s,focusZ+dist*co)
    glUniformMatrix4fv(uni["MVP"],1,0,mvp)
    glUniform3f(uni["Camera"],*cam)
    glUniform4f(uni["Show"],opts.t,opts.beat,opts.power,opts.quality)
    glUniform4f(uni["Player"],.5,opts.player_z+.5,999,0)
    glUniform1i(uni["Bake"],0)
    glViewport(0,0,w,h)
    glDisable(0x0B44)
    glEnable(0x0B71)
    glDepthMask(1)
    glDepthFunc(0x0203)
    glDisable(0x0BE2)
    glClearColor(0.009,0.018,0.038,1)
    glClear(0x4100)
    for i,(vao,count) in enumerate(buffers):
        layer=i-1 if opts.movie else i
        if layer>0:
            glEnable(0x0BE2)
            glDepthMask(0)
            glBlendFunc(0x0302,0x0303 if layer==1 else 1)
        glBindVertexArray(vao)
        glDrawArrays(4,0,count)
        check_gl(f"pass {i}")
    glDepthMask(1)
    glFinish()
    glPixelStorei(0x0D05,1)
    pixels=c.create_string_buffer(w*h*3)
    glReadPixels(0,0,w,h,0x1907,0x1401,pixels)
    check_gl("readback")
    return pixels.raw

def save(path,w,h,rgb):
    def chunk(name,body):
        return struct.pack(">I",len(body))+name+body+struct.pack(">I",zlib.crc32(name+body))
    scanlines=b''.join(b'\0'+rgb[3*w*y:3*w*(y+1)] for y in range(h-1,-1,-1))
    path.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack(">IIBBBBB",w,h,8,2,0,0,0))+chunk(b'IDAT',zlib.compress(scanlines,4))+chunk(b'IEND',b''))

def run(opts,w,h):
    if opts.test:
        srcs=[b"""#version 150
        in vec3 Position; in vec4 Colour; in float Kind; uniform mat4 MVP;uniform vec3 Camera;
        out vec4 co; void main(){co = Colour + vec4(Kind);gl_Position=MVP*vec4(Position-Camera,1.0);}""",
        b"""#version 150
        in vec4 co; out vec4 FragColor; uniform sampler2D Bake; uniform vec4 Show;uniform vec4 Player;
        void main(){FragColor = co + texture(Bake, (Show.xy + Player.xy) / 128.0);}"""]
    else:
        srcs=[(shaders/f"scene.{ext}").read_bytes() for ext in ("vert","frag")]
    uni=link(srcs)
    if opts.check: return
    if opts.test:
        upload_texture(bytes(512*512*4))
        def triangle(x,y,color):
            return b''.join(struct.pack("<8f",x+ox+.5,80+y+oy,-10,*color,0) for ox,oy in [(-40,-20),(40,-20),(0,40)])
        buffers=[upload_geometry(triangle(x,y,c),f"test{i}") for i,(x,y,c) in enumerate([(0,0,(1,0,0,1)),(0,2,(0,1,0,.5)),(0,4,(0,0,1,.5))])]
        rgb=render(w,h,-10,94,220,uni,buffers,opts)
        idx=(w*(h//2)+w//2)*3
        sample=tuple(rgb[idx:idx+3])
        print("RGB after Opaque -> alpha -> additive",sample)
        assert all(126<=x<=129 for x in sample)
        return
    upload_texture((root/'data.rgba').read_bytes())
    buffers=[upload_geometry((root/(name+'.bin')).read_bytes(),name) for name in (('base',) if opts.movie else ('opaque','soft','glow')[:opts.passes])]
    if opts.movie:
        movie(opts,w,h,uni,buffers[0])
        return
    for label,focus,dist,span in [('wide',opts.wide_z,94,opts.wide),('close',opts.close_z,42,opts.close)]:
        if opts.view and opts.view!=label: continue
        start=time.monotonic()
        rgb=render(w,h,focus,dist,span,uni,buffers,opts)
        path=root/(opts.prefix+label+'.png')
        save(path,w,h,rgb)
        print(f'{path.name} {w}×{h} span={span:.3f} focusZ={focus:.3f} {time.monotonic()-start:.2f}s')

def movie(opts,w,h,uni,background):
    import subprocess,math
    n=264
    cp=os.pathsep.join((str(root.parent/'tests'),str(root.parent/'classes'),str(root.parent/'api'),
                        str(root.parent/'EmberCrypt-3.4.2-Encore-Forge-1.20.1.jar')))
    bind('glDeleteVertexArrays',None,I,P)
    bind('glDeleteBuffers',None,I,P)
    bind('glGetIntegerv',None,U,P)
    def ease(x):
        x=max(0,min(1,x))
        return x*x*(3-2*x)
    with subprocess.Popen(['java','-XX:TieredStopAtLevel=1','-cp',cp,'io.embercrypt.client.AnimationExport',str(n)],stdout=subprocess.PIPE) as j, \
        subprocess.Popen(['ffmpeg','-loglevel','error','-y','-f','rawvideo','-s',f'{w}x{h}','-pix_fmt','rgb24',
        '-r','24','-i','-','-an','-vf','vflip','-c:v','libx264','-preset','veryfast','-crf','18','-pix_fmt','yuv420p',
        '-movflags','+faststart',str(root/'Encore.mp4')],stdin=subprocess.PIPE) as ff:
        for i in range(n):
            opts.t=4+i/24
            opts.beat=max(0,(opts.t-4.4)*1.35)
            opts.power=.12+ease((opts.t-4.2)*4)*(.73+.15*math.cos(opts.beat*2*math.pi))
            a=ease((i/24-2)/1.1)
            batch=[]; objects=[]
            for _ in range(3):
                length=struct.unpack('>i',j.stdout.read(4))[0]
                vao,count=upload_geometry(j.stdout.read(length),'')
                bo=U()
                glGetIntegerv(0x8894,c.byref(bo))
                objects.append((vao,bo));batch.append((vao,count))
            # Unblended stage and model, followed by alpha and additive effects
            if opts.dj:
                # A preview camera, not an extra game control. Keep the console and bun on screen.
                f=ease((i/24-.08)/1.67)
                rgb=render(w,h,-57.9-6.0*f,42,42-25.7*f,uni,[background,*batch],opts)
            else:
                rgb=render(w,h,-10-40.1*a,94-52*a,(104-77*a)*20/9,uni,[background,*batch],opts)
            ff.stdin.write(rgb)
            for vao,bo in objects:
                glDeleteVertexArrays(1,c.byref(vao));glDeleteBuffers(1,c.byref(bo))
            if i%48==0:print('Frame',i,flush=True)
        ff.stdin.close()
        if j.wait() or ff.wait():raise RuntimeError('Preview encoder failed')

def main():
    p=argparse.ArgumentParser()
    p.add_argument('--check',action='store_true')
    p.add_argument('--movie',action='store_true')
    p.add_argument('--dj',action='store_true',help='Preview-only dolly towards the performer during --movie')
    p.add_argument('--test',action='store_true')
    p.add_argument('--view',choices=['wide','close'])
    p.add_argument('--prefix',default='')
    p.add_argument('--passes',type=int,choices=[1,2,3],default=3)
    for name,default in [('t',10.35),('beat',8.03),('power',1),('quality',1),('player-z',-32),('wide',104*1600/720),('close',60),('wide-z',-10),('close-z',-50.1)]:
        p.add_argument('--'+name,default=default,type=float)
    args=p.parse_args()
    w,h=(1200,540) if args.movie else (1600,720)
    display,surface,context=setup(w,h)
    try: run(args,w,h)
    finally:
        eglMakeCurrent(display,None,None,None)
        eglDestroyContext(display,context)
        eglDestroySurface(display,surface)
        eglTerminate(display)
if __name__=="__main__": main()
