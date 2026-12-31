"""Direct Mesa 3.2 FBO/shader check only. Does not launch Forge or exercise Java dispatch."""
import ctypes as c, os, sys, zipfile, math
import numpy as np
os.environ.update(EGL_PLATFORM='surfaceless',LIBGL_ALWAYS_SOFTWARE='true',MESA_SHADER_CACHE_DISABLE='true',
    MESA_GL_VERSION_OVERRIDE='3.2',MESA_GLSL_VERSION_OVERRIDE='150')
E,G=c.CDLL('libEGL.so.1'),c.CDLL('libGL.so.1')
p,i,s,v,F=c.c_void_p,c.c_int,c.c_char_p,None,c.c_float
def f(n,t,*a):
    x=getattr(E if n.startswith('egl') else G,n)
    x.restype=t; x.argtypes=a
    return x
def arr(*a):return (i*len(a))(*a)
d=f('eglGetDisplay',p,p)(None)
assert f('eglInitialize',i,p,p,p)(d,None,None) and f('eglBindAPI',i,i)(0x30a2)
cfg,num=p(),i()
assert f('eglChooseConfig',i,p,p,p,i,p)(d,arr(0x3033,1,0x3040,8,0x3038),c.byref(cfg),1,c.byref(num)) and num.value
ctx=f('eglCreateContext',p,p,p,p,p)(d,cfg,None,arr(0x3098,3,0x30fb,2,0x30fd,1,0x3038))
assert ctx and f('eglMakeCurrent',i,p,p,p,p)(d,None,None,ctx)
print(*(f('glGetString',s,i)(key).decode() for key in (0x1f01,0x1f02,0x8b8c)))
jar=zipfile.ZipFile(sys.argv[1] if len(sys.argv)>1 else 'dist/EmberCrypt-3.2.0-TideFix-Forge-1.20.1.jar')
def link(base):
    pr=f('glCreateProgram',i)()
    for ext,kind in [('vert',0x8b31),('frag',0x8b30)]:
        src=jar.read('assets/embercrypt/shaders/passage/'+base+'.'+ext)
        sh=f('glCreateShader',i,i)(kind)
        f('glShaderSource',v,i,i,p,p)(sh,1,c.byref(s(src)),None)
        f('glCompileShader',v,i)(sh)
        status=i()
        f('glGetShaderiv',v,i,i,p)(sh,0x8b81,c.byref(status))
        assert status.value,base+'.'+ext
        f('glAttachShader',v,i,i)(pr,sh)
        f('glDeleteShader',v,i)(sh)
    f('glLinkProgram',v,i)(pr)
    f('glGetProgramiv',v,i,i,p)(pr,0x8b82,c.byref(status))
    assert status.value,base
    return pr
programs={key:link(key) for key in ('tidewindow','storm','squall')}
w,h=960,540
T,R,D,B=0x0de1,0x8ca8,0x8ca9,0x8d40
def gen(name):
    n=i()
    f('glGen'+name,v,i,p)(1,c.byref(n))
    return n.value
def get(k):
    n=i();f('glGetIntegerv',v,i,p)(k,c.byref(n));return n.value
bind=f('glBindFramebuffer',v,i,i)
tex=f('glBindTexture',v,i,i)
def framebuffer(width,height):
    fb=gen('Framebuffers');bind(B,fb)
    ids=[]
    for internal,fmt,typ,at in [(0x8058,0x1908,0x1401,0x8ce0),(0x81a6,0x1902,0x1405,0x8d00)]:
        t=gen('Textures');tex(T,t);ids.append(t)
        for field in [0x2800,0x2801]:f('glTexParameteri',v,i,i,i)(T,field,0x2601)
        for field in [0x2802,0x2803]:f('glTexParameteri',v,i,i,i)(T,field,0x812f)
        f('glTexImage2D',v,i,i,i,i,i,i,i,i,p)(T,0,internal,width,height,0,fmt,typ,None)
        f('glFramebufferTexture2D',v,i,i,i,i,i)(B,at,T,t,0)
    tex(T,0)
    assert f('glCheckFramebufferStatus',i,i)(B)==0x8cd5
    return fb,*ids
main,color,depth=framebuffer(w,h)
other,behind,_=framebuffer(w//4,h//4)
bind(B,main)
f('glBindVertexArray',v,i)(gen('VertexArrays'))
f('glViewport',v,i,i,i,i)(0,0,w,h)
f('glEnable',v,i)(0xbe2)
f('glBlendFuncSeparate',v,i,i,i,i)(1,771,0,1)
f('glDepthFunc',v,i)(515)
def guard():
    if get(36010)!=main:return 'read-target-changed'
    if get(36006)!=main:return 'draw-target-changed'
    assert get(32937)==get(34854)==get(35055)==0
    assert not any(f('glIsEnabled',c.c_ubyte,i)(k) for k in (3089,2960))
    for key,want in [(36048,5890),(36049,depth)]:
        n=i();f('glGetFramebufferAttachmentParameteriv',v,i,i,i,p)(D,36096,key,c.byref(n))
        assert n.value==want
    viewport=arr(0,0,0,0)
    f('glGetIntegerv',v,i,p)(2978,viewport)
    assert list(viewport)==[0,0,w,h]
    return 'ok'
def clear(z=1):
    bind(B,main)
    f('glDepthMask',v,i)(1);f('glClearDepth',v,c.c_double)(z)
    f('glClearColor',v,F,F,F,F)(.04,.08,.13,1)
    f('glClear',v,i)(0x4100)
    f('glDepthMask',v,i)(0)
def capture():
    assert get(36010)==main
    data=np.empty((h,w,4),np.uint8)
    f('glReadPixels',v,i,i,i,i,i,i,p)(0,0,w,h,0x1908,0x1401,data.ctypes.data)
    assert f('glGetError',i)()==0
    return data[:,:,:3].astype(np.int16)
def changed(a,b):
    return int((np.max(np.abs(a-b),axis=-1)>=4).sum())
def draw(key,t):
    if guard()!='ok':return False
    pr=programs[key]
    f('glUseProgram',v,i)(pr)
    def loc(name):
        x=f('glGetUniformLocation',i,i,s)(pr,name.encode());assert x>=0,name;return x
    def integer(name,n):f('glUniform1i',v,i,i)(loc(name),n)
    def floats(name,*a):f('glUniform%df'%len(a),v,i,*([F]*len(a)))(loc(name),*a)
    triangles=f('glDrawArrays',v,i,i,i)
    if key=='squall':
        f('glDisable',v,i)(0xb71)
        tex(T,behind)
        bind(D,other)
        f('glBlitFramebuffer',v,*([i]*10))(0,0,w,h,0,0,w//4,h//4,0x4000,0x2601)
        bind(D,main)
        integer('Refract',1);integer('Behind',0)
        floats('Glass',t,.6,.0,w/h);triangles(4,0,6*104)
        tex(T,0)
    else:
        f('glEnable',v,i)(0xb71)
        a=math.radians(38);u=2**-.5;S=math.sin(a);C=math.cos(a)
        sy=1/(6 if key=='tidewindow' else 10);sx=sy*h/w
        M=np.array([[u*sx,0,-u*sx,0],[-S*u*sy,C*sy,-S*u*sy,0],[-C*u/100,-S/100,-C*u/100,0],[0,0,0,1]],np.float32).T.copy()
        f('glUniformMatrix4fv',v,i,i,i,p)(loc('Camera'),1,0,M.ctypes.data)
        floats('Base',0,0,0)
        if key=='storm':
            floats('Weather',t,.6,.0);floats('Grid',0,0,.78)
            integer('Columns',64);integer('Rows',64)
            for layer in (1,2):
                integer('Layer',layer);triangles(4,0,64*64*6)
        else:
            floats('Ferry',t,2.,1.,3.5);triangles(4,0,756)
    return True
for key in programs:
    clear();base=capture()
    bind(R,other)
    assert guard()=='read-target-changed'
    assert not draw(key,7.)
    bind(R,main)
    bind(D,other)
    assert guard()=='draw-target-changed' and not draw(key,7.)
    bind(D,main)
    assert guard()=='ok' and not changed(base,capture())
    assert draw(key,7.)
    a=capture()
    clear();assert draw(key,7.5);b=capture()
    assert guard()=='ok'
    count,motion=changed(a,base),changed(a,b)
    assert count>50 and motion>50
    clear(0);assert draw(key,7.)
    blocked=changed(base,capture())
    assert blocked==(count if key=='squall' else 0)
    print(f'{key}: rejected=0px accepted={count}px delta(t+0.5s)={motion}px with-near-depth={blocked}px')
print('PASS (threshold 4/255 in any RGB channel; independent guard model, same packaged shaders)')
