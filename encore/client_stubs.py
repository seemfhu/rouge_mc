from pathlib import Path
gl=Path('build/signatures/org/lwjgl/opengl/GL33C.java')
s=gl.read_text()
if 'glBindAttribLocation' not in s:
    s=s[:s.rindex('}')]+"""
    public static void glBindAttribLocation(int program,int index,CharSequence name){}
    public static int glGenBuffers(){return gen();}
    public static void glDeleteBuffers(int val){live.remove(val);}
    public static void glBindBuffer(int target,int val){state.put(34964,val);}
    public static void glBufferData(int target,java.nio.FloatBuffer data,int usage){
        if(!data.isDirect()||data.remaining()%24!=0)throw new AssertionError("mesh size");
    }
    public static void glEnableVertexAttribArray(int index){}
    public static void glVertexAttribPointer(int index,int count,int type,boolean norm,int stride,long offset){}
}
"""
    gl.write_text(s)
