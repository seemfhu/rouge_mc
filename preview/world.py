"""Play the exported world shader against the unmodified voxel color and depth."""
import numpy as np

if __package__:
    from .gl import gl
else:
    from gl import gl


def world_pass(g, root, cam, tier, quality, irradiance, style, time=11.875):
    vertex, fragment = root / 'world.vert', root / 'world.frag'
    if quality < 1 or not (vertex.is_file() and fragment.is_file()):
        return
    shader = g.program(vertex.read_text(), fragment.read_text())
    # Both copies use OpenGL's bottom-up orientation. Keep the full precision
    # depth of the voxel pass for unprojection and subsequent water occlusion.
    scene = g.read(flip=False)
    depth = np.empty((g.height, g.width), dtype=np.float32)
    gl.glReadPixels(0, 0, g.width, g.height, 0x1902, 0x1406, depth.ctypes.data)
    g.draw(shader, uniforms=dict(Camera=cam, Base=(0., 0., 0.),
                                  Tier=int(tier)-1, Quality=quality, WindTime=time, Style=style),
           textures={'Scene': scene, 'Depth': (depth, 'nearest'), 'Irradiance': irradiance},
           blend=None, depth=False, depth_write=False, count=3)
