"""Tiny desktop GLSL validation/preview harness for Linux with Mesa EGL and NumPy.

Run `python3 gl.py` for a smoke test. See selftest() below for example usage.
Render directly into an RGBA8 EGL pbuffer with depth. All arrays use H, W, C.
Texture row zero is v=0, while read() returns rows ready for PIL (top first).
"""

import ctypes as ct
import os

import numpy as np

os.environ.setdefault("LIBGL_ALWAYS_SOFTWARE", "1")
os.environ.setdefault("EGL_PLATFORM", "surfaceless")
egl, gl = ct.CDLL("libEGL.so.1"), ct.CDLL("libGL.so.1")
P, I, U, F, B, S = ct.c_void_p, ct.c_int, ct.c_uint, ct.c_float, ct.c_ubyte, ct.c_char_p


def _declare(lib, name, result, *args):
    f = getattr(lib, name)
    f.argtypes, f.restype = args, result


for name, ret, args in [
    ("GetDisplay", P, (P,)), ("Initialize", U, (P, P, P)), ("BindAPI", U, (U,)),
    ("ChooseConfig", U, (P, P, P, I, P)), ("CreatePbufferSurface", P, (P, P, P)),
    ("CreateContext", P, (P, P, P, P)), ("MakeCurrent", U, (P, P, P, P)),
    ("DestroyContext", U, (P, P)), ("DestroySurface", U, (P, P)), ("GetError", I, ()),
]:
    _declare(egl, "egl" + name, ret, *args)

for name, ret, args in [
    ("GetString", S, (U,)), ("GetError", U, ()),
    ("CreateShader", U, (U,)), ("ShaderSource", None, (U, I, P, P)),
    ("CompileShader", None, (U,)), ("GetShaderiv", None, (U, U, P)),
    ("GetShaderInfoLog", None, (U, I, P, P)), ("DeleteShader", None, (U,)),
    ("CreateProgram", U, ()), ("AttachShader", None, (U, U)),
    ("LinkProgram", None, (U,)), ("UseProgram", None, (U,)),
    ("GetProgramiv", None, (U, U, P)), ("GetProgramInfoLog", None, (U, I, P, P)),
    ("DeleteProgram", None, (U,)), ("GetUniformLocation", I, (U, S)),
    ("GetAttribLocation", I, (U, S)), ("GetActiveUniform", None, (U, U, I, P, P, P, P)),
    ("GenBuffers", None, (I, P)), ("BindBuffer", None, (U, U)),
    ("BufferData", None, (U, ct.c_ssize_t, P, U)), ("DeleteBuffers", None, (I, P)),
    ("GenVertexArrays", None, (I, P)), ("BindVertexArray", None, (U,)),
    ("DeleteVertexArrays", None, (I, P)), ("EnableVertexAttribArray", None, (U,)),
    ("VertexAttribPointer", None, (U, I, U, B, I, P)),
    ("GenTextures", None, (I, P)), ("ActiveTexture", None, (U,)),
    ("BindTexture", None, (U, U)), ("TexParameteri", None, (U, U, I)),
    ("TexImage2D", None, (U, I, I, I, I, I, U, U, P)), ("DeleteTextures", None, (I, P)),
    ("PixelStorei", None, (U, I)), ("Viewport", None, (I, I, I, I)),
    ("ReadPixels", None, (I, I, I, I, U, U, P)), ("ClearColor", None, (F, F, F, F)),
    ("Clear", None, (U,)), ("Enable", None, (U,)), ("Disable", None, (U,)),
    ("DrawArrays", None, (U, I, I)), ("DrawElements", None, (U, I, U, P)),
    ("DepthFunc", None, (U,)), ("DepthMask", None, (B,)),
    ("BlendFuncSeparate", None, (U, U, U, U)), ("Uniform1i", None, (I, I)),
]:
    _declare(gl, "gl" + name, ret, *args)
for n in range(1, 5):
    for t in "fi":
        _declare(gl, f"glUniform{n}{t}v", None, I, I, P)
    if n > 1:
        _declare(gl, f"glUniformMatrix{n}fv", None, I, I, B, P)

FULLSCREEN = """#version 150
out vec2 uv;
void main() {
    uv = vec2((gl_VertexID << 1) & 2, gl_VertexID & 2);
    gl_Position = vec4(uv * 2.0 - 1.0, 0.0, 1.0);
}"""


def _checked(x):
    if not x:
        raise RuntimeError(f"EGL error {egl.eglGetError():#x}")
    return x


def _check_gl(step):
    err = gl.glGetError()
    if err:
        raise RuntimeError(f"OpenGL error {err:#x} in {step}")


def _config(*values):
    return (I * (len(values) + 1))(*values, 0x3038)


class GL:
    """One EGL desktop GL 3.2+ core context. Use with GL(w, h) as g if desired."""

    def __init__(self, width, height):
        self.width, self.height = width, height
        d = self.display = _checked(egl.eglGetDisplay(None))
        _checked(egl.eglInitialize(d, None, None))
        _checked(egl.eglBindAPI(0x30A2))  # EGL_OPENGL_API
        cfg, count = P(), I()
        attrs = _config(0x3033, 1, 0x3040, 8, 0x3024, 8, 0x3023, 8, 0x3022, 8,
                        0x3021, 8, 0x3025, 24, 0x3032, 0)
        _checked(egl.eglChooseConfig(d, attrs, ct.byref(cfg), 1, ct.byref(count)))
        if not count.value:
            raise RuntimeError("No compatible EGL pbuffer configuration")
        dims = _config(0x3057, width, 0x3056, height)
        self.surface = _checked(egl.eglCreatePbufferSurface(d, cfg, dims))
        profile = _config(0x3098, 3, 0x30FB, 2, 0x30FD, 1)
        self.ctx = _checked(egl.eglCreateContext(d, cfg, None, profile))
        self._bind()
        self.renderer = gl.glGetString(0x1F01).decode() + " / " + gl.glGetString(0x1F02).decode()
        self._types = {}
        gl.glPixelStorei(0x0CF5, 1)
        gl.glPixelStorei(0x0D05, 1)
        gl.glViewport(0, 0, width, height)
        gl.glDepthFunc(0x0203)  # LEQUAL
        gl.glDisable(0x0BD0)   # DITHER
        self.clear()

    def _bind(self):
        _checked(egl.eglMakeCurrent(self.display, self.surface, self.surface, self.ctx))

    def __enter__(self):
        return self

    def __exit__(self, *exc):
        self.close()

    def close(self):
        if self.ctx:
            egl.eglMakeCurrent(self.display, None, None, None)
            egl.eglDestroyContext(self.display, self.ctx)
            egl.eglDestroySurface(self.display, self.surface)
            self.ctx = None

    def clear(self, rgba=(0., 0., 0., 0.)):
        self._bind()
        gl.glDepthMask(True)
        gl.glClearColor(*rgba)
        gl.glClear(0x4100)
        _check_gl("clear")

    def program(self, vertex_src, fragment_src):
        """Compile and link GLSL strings. Pass None for the built-in fullscreen vertex."""
        self._bind()
        p = gl.glCreateProgram()
        ok, log = I(), ct.create_string_buffer(32768)
        try:
            for kind, src in [(0x8B31, vertex_src or FULLSCREEN), (0x8B30, fragment_src)]:
                shader = gl.glCreateShader(kind)
                try:
                    gl.glShaderSource(shader, 1, ct.byref(S(src.encode())), None)
                    gl.glCompileShader(shader)
                    gl.glGetShaderiv(shader, 0x8B81, ct.byref(ok))
                    if not ok.value:
                        gl.glGetShaderInfoLog(shader, len(log), None, log)
                        stage = "vertex" if kind == 0x8B31 else "fragment"
                        raise ValueError(f"{stage} compilation failed\n{log.value.decode()}")
                    gl.glAttachShader(p, shader)
                finally:
                    gl.glDeleteShader(shader)
            gl.glLinkProgram(p)
            gl.glGetProgramiv(p, 0x8B82, ct.byref(ok))
            if not ok.value:
                gl.glGetProgramInfoLog(p, len(log), None, log)
                raise ValueError(f"link failed\n{log.value.decode()}")
        except Exception:
            gl.glDeleteProgram(p)
            raise
        count, kind = I(), U()
        gl.glGetProgramiv(p, 0x8B86, ct.byref(count))
        self._types[p] = {}
        for i in range(count.value):
            gl.glGetActiveUniform(p, i, len(log), None, None, ct.byref(kind), log)
            self._types[p][log.value.decode().split("[")[0]] = kind.value
        _check_gl("program")
        return p

    def _uniform(self, p, name, data):
        loc = gl.glGetUniformLocation(p, name.encode())
        if loc < 0:
            return
        kind = self._types[p][name.split("[")[0]]
        if 0x8B5A <= kind <= 0x8B5C:
            n = kind - 0x8B58
            a = np.ascontiguousarray(data, np.float32).reshape(-1, n, n)
            getattr(gl, f"glUniformMatrix{n}fv")(loc, len(a), True, a.ctypes.data)
        else:
            width = {0x1406: 1, 0x1404: 1, 0x8B56: 1, 0x8B5E: 1}
            for vec2 in [0x8B50, 0x8B53, 0x8B57]:
                width.update({vec2 + j: j + 2 for j in range(3)})
            n = width[kind]
            t = "f" if kind == 0x1406 or 0x8B50 <= kind <= 0x8B52 else "i"
            a = np.ascontiguousarray(data, np.float32 if t == "f" else np.int32).reshape(-1, n)
            getattr(gl, f"glUniform{n}{t}v")(loc, len(a), a.ctypes.data)
        _check_gl(name)

    def upload(self, arr, filter="linear", wrap="clamp"):
        """Texture ID from HxW or HxWxC array, uint8 normalized or float32."""
        self._bind()
        a = np.asarray(arr)
        byte = a.dtype == np.uint8
        a = np.ascontiguousarray(a, np.uint8 if byte else np.float32)
        h, w = a.shape[:2]
        n = a.shape[2] if a.ndim == 3 else 1
        formats = [0, 0x1903, 0x8227, 0x1907, 0x1908]
        internal = [0, 0x8229, 0x822B, 0x8051, 0x8058] if byte else [0, 0x822E, 0x8230, 0x8815, 0x8814]
        texture = U()
        gl.glGenTextures(1, ct.byref(texture))
        gl.glBindTexture(0x0DE1, texture.value)
        for key in [0x2800, 0x2801]:
            gl.glTexParameteri(0x0DE1, key, {"linear": 0x2601, "nearest": 0x2600}[filter])
        for key in [0x2802, 0x2803]:
            gl.glTexParameteri(0x0DE1, key, {"clamp": 0x812F, "repeat": 0x2901}[wrap])
        gl.glTexImage2D(0x0DE1, 0, internal[n], w, h, 0, formats[n],
                        0x1401 if byte else 0x1406, a.ctypes.data)
        _check_gl("texture")
        return texture.value

    def draw(self, p, attrs=None, uniforms=None, textures=None, blend=None,
             depth=False, depth_write=True, indices=None, count=3):
        """Draw triangles. attrs maps names to Nx1..4 vertex arrays, or omit for gl_VertexID.
        Uniforms auto-detect floats, ints, vectors, arrays and row-major matrices.
        Textures take an ndarray, (array, filter[, wrap]) or reusable upload() ID.
        Blend modes include None, alpha, premul, add. Optional flat indices are uint32.
        """
        self._bind()
        buffers, temps, vao = [], [], U()
        gl.glGenVertexArrays(1, ct.byref(vao))
        gl.glBindVertexArray(vao.value)
        gl.glUseProgram(p)

        def buffer(target, a):
            b = U()
            gl.glGenBuffers(1, ct.byref(b))
            gl.glBindBuffer(target, b.value)
            gl.glBufferData(target, a.nbytes, a.ctypes.data, 0x88E0)
            buffers.append(b.value)

        try:
            for name, data in (uniforms or {}).items():
                self._uniform(p, name, data)
            for unit, (name, image) in enumerate((textures or {}).items()):
                loc = gl.glGetUniformLocation(p, name.encode())
                if loc < 0:
                    continue
                gl.glActiveTexture(0x84C0 + unit)
                if isinstance(image, int):
                    tex = image
                else:
                    tex = self.upload(*image) if isinstance(image, tuple) else self.upload(image)
                    temps.append(tex)
                gl.glBindTexture(0x0DE1, tex)
                gl.glUniform1i(loc, unit)
            prev = None
            for name, data in (attrs or {}).items():
                a = np.ascontiguousarray(data, np.float32)
                count = len(a)
                if prev is not None and prev != count:
                    raise ValueError(f"attribute length mismatch for {name}")
                prev = count
                loc = gl.glGetAttribLocation(p, name.encode())
                if loc < 0:
                    continue
                buffer(0x8892, a)
                gl.glEnableVertexAttribArray(loc)
                gl.glVertexAttribPointer(loc, a.shape[1] if a.ndim > 1 else 1, 0x1406, 0, 0, None)
            if blend:
                gl.glEnable(0x0BE2)
                src, dst = {"alpha": (0x302, 0x303), "premul": (1, 0x303), "add": (1, 1)}[blend]
                gl.glBlendFuncSeparate(src, dst, 1, dst)
            else:
                gl.glDisable(0x0BE2)
            (gl.glEnable if depth else gl.glDisable)(0x0B71)
            gl.glDepthMask(depth_write)
            if indices is None:
                gl.glDrawArrays(4, 0, count)
            else:
                ids = np.ascontiguousarray(indices, np.uint32)
                if prev is not None and ids.size and ids.max() >= prev:
                    raise ValueError("index out of range")
                buffer(0x8893, ids)
                gl.glDrawElements(4, ids.size, 0x1405, None)
            _check_gl("draw")
        finally:
            gl.glBindVertexArray(0)
            gl.glDeleteVertexArrays(1, ct.byref(vao))
            if buffers:
                gl.glDeleteBuffers(len(buffers), (U * len(buffers))(*buffers))
            if temps:
                gl.glDeleteTextures(len(temps), (U * len(temps))(*temps))

    def read(self, flip=True):
        """Return uint8 RGBA, row 0 at top unless flip=False for texture reuse."""
        self._bind()
        a = np.empty((self.height, self.width, 4), dtype=np.uint8)
        gl.glReadPixels(0, 0, self.width, self.height, 0x1908, 0x1401, a.ctypes.data)
        _check_gl("read")
        return a[::-1].copy() if flip else a


def selftest():
    with GL(80, 60) as g:
        print(g.renderer)
        p = g.program(None, """#version 150
        in vec2 uv;
        out vec4 color;
        uniform sampler2D pixels;
        void main(){ color = texture(pixels, uv); }""")
        img = np.array([[[0,255,0],[0,0,0]],[[0,0,255],[255,0,0]]], np.uint8)
        g.draw(p, textures={"pixels": (img, "nearest")})
        assert np.array_equal(g.read()[::30,::40,:3], img[::-1])
        mesh = g.program("""#version 150
        in vec3 pos;
        uniform mat4 MVP;
        void main(){ gl_Position=MVP*vec4(pos,1); }""", """#version 150
        out vec4 color;
        uniform vec4 c[4];
        uniform int i;
        void main(){ color=c[i]; }""")
        verts = {"pos": [[-1,-1,0], [1,-1,0], [-1,1,0], [1,1,0]]}
        mat = np.eye(4)
        mat[0, 3] = .5
        g.draw(mesh, verts, {"MVP":mat, "c":np.eye(4)*.25+.25, "i":3},
               blend="alpha", depth=True, indices=[0,1,2,2,1,3])
        result = g.read()
        assert np.array_equal(result[0,0], [0,0,255,255])
        assert np.allclose(result[5,70], [159,32,32,255], atol=1)
        try:
            g.program(None, "#version 150\n??")
        except ValueError:
            print("GLSL error detection OK")
        else:
            raise AssertionError("Bad shader did not fail")
        print("Texture/triangle/uniform/alpha checks OK")


if __name__ == "__main__":
    selftest()
