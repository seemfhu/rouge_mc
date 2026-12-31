"""Offscreen static scene from an Export.java directory and its shipped shaders.

Example: python3 preview/scene.py fixture/before 4 quay.png --center 4 2 -22 --span 37
The block textures are deterministic procedural proxies (voxel.py). World, water,
ground, wall and bloom passes use the exported mod shader code.
"""
import argparse
import math
from pathlib import Path

import numpy as np
from PIL import Image

if __package__:
    from .gl import GL, gl
    from .voxel import camera, draw
    from .world import world_pass
else:
    from gl import GL, gl
    from voxel import camera, draw
    from world import world_pass


def _atlas(g, path):
    data = np.fromfile(path, np.uint8)
    side = math.isqrt(data.size // 4)
    return g.upload(data.reshape(side, side, 4))


def _surfaces(g, root, folder, cam, tier, quality, strength, irradiance, style, time=11.875, impacts=None, storm=None):
    def program(name):
        return g.program((root / (name + '.vert')).read_text(),
                         (root / (name + '.frag')).read_text())

    # Positions are local to the centre of the exported court, at the same
    # frozen wave phase and with no combat lights or walking puppet.
    shared = dict(Camera=cam, Time=time, LightCount=0, Style=style)
    surface = program('depthcue')
    maps = {'Shade': _atlas(g, folder/'shade.rgba'),
            'Irradiance': irradiance or _atlas(g, folder/'irradiance.rgba')}
    uniforms = dict(shared, Base=(0.,0.,0.), Moon=(1.1,.48), Feet=(450.,0.,450.),
                    Walker=(0.,0.,0.,0.), Strength=1., Quality=quality)
    for name, kind in [('walls', 3), ('rows', 0)]:
        if not quality and kind == 3:
            continue
        rows = np.loadtxt(folder/(name+'.txt'), dtype=np.float32, ndmin=2)
        for i in range(0, len(rows), 96):
            batch = rows[i:i+96]
            g.draw(surface, uniforms=dict(uniforms, Kind=kind, Tiles=batch), textures=maps,
                   blend='premul', depth=True, depth_write=False, count=6*len(batch))

    # Forge order at AFTER_CUTOUT_BLOCKS: DepthCue HIGH, Lagoon LOW.
    lagoon = program('lagoon')
    tiles = [(x, z, 0., 16.) for z in range(-64,64,16) for x in range(-64,64,16)]
    weather = (1., .52, 0.) if int(tier) == 5 else (0., 0., 0.)
    if storm is not None:
        weather=storm
    if impacts is not None and len(impacts):
        shared.update(HitCount=len(impacts),Impacts=impacts)
    g.draw(lagoon, uniforms=dict(shared, Base=(0., -1/9, 0.), Tiles=tiles, Strength=strength,
                                 Weather=weather, Coast=(int(tier)-1,0.,0.,-1.), DepthBias=4.e-6 if quality else 0.),
           textures={'Mirror': _atlas(g, folder/'mirror.rgba')}, blend='alpha',
           depth=True, depth_write=bool(quality), count=6*len(tiles))


def _bloom(g, root):
    # VaultBloom's thresholds, half-size bright pass, downsample chain and
    # additive upsample. Reuse the pbuffer by limiting the active viewport.
    shader = g.program(None, (root/'bloom.frag').read_text())
    w, h = g.width, g.height
    levels = 4 + (min(w,h) > 720) + (min(w,h) > 1440)
    base = g.read(flip=False)

    def stage(index, source, width, height):
        gl.glViewport(0, 0, width, height)
        g.draw(shader, uniforms={'Pass':index, 'Gain':1.}, textures={'Source':source})
        result = np.empty((height, width, 4), np.uint8)
        gl.glReadPixels(0,0,width,height,0x1908,0x1401,result.ctypes.data)
        return result

    chain = []
    src = base
    for i in range(levels):
        src = stage(1 if i else 0, src, (src.shape[1]+1)//2, (src.shape[0]+1)//2)
        chain.append(src)
    for i in reversed(range(levels-1)):
        prev = chain[i]
        spread = stage(2 if i else 3, src, prev.shape[1], prev.shape[0])
        src = np.minimum(prev.astype(np.uint16) + spread, 255).astype(np.uint8)
    # GL_ONE_MINUS_DST_COLOR, GL_ONE. Use integer rounding for normalized RGB.
    halo = stage(4, src, w, h)
    rgb = base[:,:,:3].astype(np.uint16)
    result = rgb + ((255-rgb)*halo[:,:,:3]+127)//255
    return Image.fromarray(result[::-1].astype(np.uint8))


MODES = ('auto','A','B','C','D')


def resolve(root, tier, style):
    if not (root/'styles.txt').is_file():
        if style != 'auto':
            raise ValueError("Style selection requires a render.3 export")
        return (0.,0.,0.,1.)  # ignored by old shaders
    weights = np.loadtxt(root/'styles.txt', dtype=np.float32).reshape(5,5,4)
    return weights[int(tier)-1, MODES.index(style)]


def render(root, tier, center, span, width=1280, height=800, quality=2, strength=1.27,
           world=True, style="auto"):
    """Return a PIL RGB image. Tier is 1..5, center is xyz, span is horizontal blocks."""
    root = Path(root)
    folder = root / str(tier)
    weights = resolve(root, tier, style)
    cam = camera(width, height, center, span)
    with GL(width, height) as g:
        g.clear((.017, .05, .1, 1.))
        draw(g, folder, cam)
        irradiance = _atlas(g, folder/'irradiance.rgba')
        if world:
            world_pass(g, root, cam, tier, quality, irradiance, weights)
        _surfaces(g, root, folder, cam, tier, quality, strength, irradiance, weights)
        return _bloom(g, root)


if __name__ == '__main__':
    args = argparse.ArgumentParser(description=__doc__)
    args.add_argument('root', type=Path)
    args.add_argument('tier', type=int, choices=range(1,6))
    args.add_argument('output', type=Path)
    args.add_argument('--center', type=float, nargs=3, default=(4., 2., -22.))
    args.add_argument('--span', type=float, default=37.)
    args.add_argument('--style', choices=MODES, default='auto')
    args.add_argument('--width', type=int, default=1280)
    args.add_argument('--height', type=int, default=800)
    args.add_argument('--quality', type=int, choices=(0,1,2), default=2)
    args.add_argument('--strength', type=float, default=1.27)
    args.add_argument('--no-world', dest='world', action='store_false',
                      help='skip the world shader for diagnostics')
    kwargs = vars(args.parse_args())
    dest = kwargs.pop('output')
    render(**kwargs).save(dest, quality=96)
