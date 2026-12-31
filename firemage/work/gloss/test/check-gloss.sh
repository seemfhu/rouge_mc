#!/usr/bin/env bash
set -euo pipefail
d=$(mktemp -d work/gloss/test/check.XXXXXXXX)
trap 'rm -rf "$d"' EXIT
mkdir -p "$d/asm" "$d/out"
opts=(--add-exports java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED --add-exports java.base/jdk.internal.org.objectweb.asm.tree=ALL-UNNAMED)
javac=(java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -proc:none -encoding UTF-8)
"${javac[@]}" "${opts[@]}" -d "$d/asm" work/core/patch/Apply.java work/gloss/patch/GlossPatch.java
java -XX:TieredStopAtLevel=1 "${opts[@]}" -cp "$d/asm" Apply reference/base.jar "$d/out" GlossPatch >/dev/null
cat >"$d/GlossTest.java" <<'JAVA'
package io.embercrypt.client;
import java.nio.*;
import java.nio.file.*;
import java.util.Arrays;
final class GlossTest {
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 static int middle(ByteBuffer p){return Byte.toUnsignedInt(p.get(((8*8+4)*1024+8*8+4)*4+3));}
 public static void main(String[] args)throws Exception {
    Class.forName("io.embercrypt.client.DepthCue",false,GlossTest.class.getClassLoader());
    ByteBuffer p=ByteBuffer.allocate(4*1024*1024);
    byte[] v=new byte[20*16384], flag=new byte[1]; float[] f=new float[16384];
    f[8*128+8]=1;
    int lamp=3*16384+6*128+6, blocker=1*16384+7*128+7;
    v[lamp]=9;FireGloss.tile(p,8,8,v,f,null);check(middle(p)==0,"low quality bypass");
    FireGloss.tile(p,8,8,v,f,flag);check(middle(p)>90,"shroom reflection");
    p=ByteBuffer.allocate(4*1024*1024);
    v[blocker]=1;
    FireGloss.tile(p,8,8,v,f,flag);check(middle(p)<46 && middle(p)>22,"solid blocks light");
    p=ByteBuffer.allocate(4*1024*1024);v[blocker]=2;v[lamp]=7;
    FireGloss.tile(p,8,8,v,f,flag);check(middle(p)<16,"translucent glass");
    for(int i=0;i<p.capacity();i+=4)p.putInt(i,0x112233ff);
    FireGloss.tile(p,8,8,v,f,flag);
    check(middle(p)==255,"roof warning preserved");
    int floors=0, structures=0, warm=0, cool=0;
    for(int tier=0;tier<5;tier++){
        ShadeField.Key key=new ShadeField.Key(-2098266112+372,tier,0,-1);
        var result=ShadeField.bake(key,true);
        var plain=ShadeField.bake(key,false);
        int wet=0;
        for(int i=0;i<result.pixels().capacity();i+=4){
            int a=result.pixels().getInt(i),b=plain.pixels().getInt(i);
            check((a>>8)==(b>>8),"non-reflection channels changed");
            a &= 255;b &= 255;
            check(b==0 || b==255,"unexpected performance mode reflection");
            check((a==255)==(b==255),"overhang mask changed");
            if(a==0||a==255)continue;
            wet++;
            check(a<=108,"improper marker value");
            if(a>80)warm++;else if(a<14)cool++;else if(a<55)structures++;
        }
        check(wet>8000,"no floor coverage");
        floors+=wet;
    }
    check(structures>0&&warm+cool>0,"missing reflections");
    System.out.println("PASS five floors: "+floors+" samples, "+structures+" silhouettes, "+warm+" amber / "+cool+" cold lights");
    Path dst=Path.of(args[0]);
    String frag=FireGloss.shader(PortalSurface.resource("depthcue.frag"));
    check(frag.contains("vec2(.905055)") && frag.contains("vec3 reflected"),"shader splice");
    Files.writeString(dst.resolve("test.frag"),frag);
    Files.writeString(dst.resolve("test.vert"),PortalSurface.resource("depthcue.vert"));
 }
}
JAVA
cp="$d/out:reference/base.jar:source/build/api"
"${javac[@]}" -source 17 -target 17 -Xlint:-options -cp "$cp" -d "$d/out" work/gloss/src/io/embercrypt/client/FireGloss.java "$d/GlossTest.java"
java -Xverify:all -cp "$cp" io.embercrypt.client.GlossTest "$d"
# Compile and link the real injected GLSL pair on Linux/Mesa if surfaceless EGL is present.
LIBGL_ALWAYS_SOFTWARE=1 EGL_PLATFORM=surfaceless python3 - "$d" <<'PY'
import sys,ctypes as c,pathlib
try:
    gl=c.CDLL('libGL.so.1')
    egl=c.CDLL('libEGL.so.1')
except OSError:
    print("SKIP execution: EGL unavailable")
    sys.exit(0)
P,I,U,S=c.c_void_p,c.c_int,c.c_uint,c.c_char_p
def bind(lib,n,r,*params):
    f=getattr(lib,n)
    f.restype=r
    f.argtypes=params
    return f
def e(name,r,*params): return bind(egl,'egl'+name,r,*params)
def g(name,r,*params): return bind(gl,'gl'+name,r,*params)
display=e("GetDisplay",P,P)(None)
if not display or not e("Initialize",I,P,P,P)(display,None,None):
    print("SKIP execution: cannot initialize headless EGL display")
    sys.exit(0)
assert e("BindAPI",I,U)(0x30a2)
arr=lambda *x:(I*len(x))(*x)
config=P()
count=I()
assert e("ChooseConfig",I,P,P,P,I,P)(display,arr(0x3033,1,0x3040,8,0x3038),c.byref(config),1,c.byref(count)) and count.value
ctx=e("CreateContext",P,P,P,P,P)(display,config,None,arr(0x3098,3,0x30fb,3,0x3038))
surf=e("CreatePbufferSurface",P,P,P,P)(display,config,arr(0x3057,2,0x3056,2,0x3038))
assert ctx and surf and e("MakeCurrent",I,P,P,P,P)(display,surf,surf,ctx)
def require(kind,handle,flag):
    ok=I()
    g('Get'+kind+'iv',None,U,U,P)(handle,flag,c.byref(ok))
    if not ok.value:
        buf=c.create_string_buffer(8192)
        g('Get'+kind+'InfoLog',None,U,I,P,P)(handle,len(buf),None,buf)
        raise AssertionError(buf.value.decode())
program=g("CreateProgram",U)()
for kind,suffix in [(0x8b31,'vert'),(0x8b30,'frag')]:
    shader=g("CreateShader",U,U)(kind)
    text=S((pathlib.Path(sys.argv[1])/('test.'+suffix)).read_bytes())
    g("ShaderSource",None,U,I,P,P)(shader,1,c.byref(text),None)
    g("CompileShader",None,U)(shader)
    require("Shader",shader,0x8b81)
    g("AttachShader",None,U,U)(program,shader)
g("LinkProgram",None,U)(program)
require("Program",program,0x8b82)
print("PASS real OpenGL shader compile/link:",g("GetString",S,U)(0x1f01).decode())
PY
