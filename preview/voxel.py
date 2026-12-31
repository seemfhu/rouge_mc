"""Static scene underlay for the shader comparisons.

Uses exported cells, orthographic projection, hand-authored procedural swatches,
basic face and corner shading, and a small uncoloured block-light term. No game
assets are required. Both passes must use the same scene and camera.
"""
from pathlib import Path
from functools import lru_cache
import math
import zlib
import numpy as np


def camera(width, height, center=(0., 0., 0.), span=30.):
    """World to clip, horizontal span in blocks. +X right, +Z left."""
    t = math.radians(38)
    s, c, m = math.sin(t), math.cos(t), 2. ** -.5
    basis = np.array(((m, 0., -m), (-s*m, c, -s*m), (-c*m, -s, -c*m)))
    mat = np.eye(4)
    mat[:3, :3] = np.diag([2./span, 2.*width/height/span, 1./160]) @ basis
    mat[:3, 3] = -mat[:3, :3] @ np.asarray(center)
    return mat.astype('f')


# Scene-referred sRGB proxy albedos, adjusted for the cool dusk ambient.
_PALETTE = dict(
    dark_prismarine='234d56', prismarine='468789', prismarine_bricks='659e9e',
    prismarine_brick='659e9e', polished_blackstone='434762',
    polished_blackstone_bricks='363a51', polished_blackstone_brick='363a51',
    chiseled_stone_bricks='666c7b', deepslate_tiles='30364b', andesite='676e80',
    stone_bricks='798193', mossy_stone_bricks='67796e', moss_block='497253',
    smooth_stone='9fa7b7', calcite='b0bfc7', smooth_sandstone='c3b591',
    cut_sandstone='ab997b', smooth_quartz='c9c9cd', red_terracotta='984951',
    blue_terracotta='454573', light_blue_glazed_terracotta='639fae',
    purple_glazed_terracotta='734b8a', gold_block='edae44',
    waxed_cut_copper='b2674a', waxed_exposed_cut_copper='927262',
    waxed_oxidized_cut_copper='3c9488', waxed_weathered_cut_copper='578e7e',
    spruce_planks='846451', birch_planks='b39d80', dark_oak_planks='583e35',
    cherry_planks='ba828a', mangrove_planks='783b39', crimson_planks='793959',
    stripped_dark_oak_log='5e4433', cherry_log='522e3c', warped_planks='235c67',
    cherry_leaves='db85a4', flowering_azalea_leaves='4b8d71',
    azalea_leaves='447a61', chest='a77239', chain='555e74',
    water='0d3451', lily_pad='528967', sea_lantern='acfcff',
    verdant_froglight='9effa1', pearlescent_froglight='ffcbf7',
    ochre_froglight='ffe187', lantern='ffc663', shroomlight='ff9c3a',
    glass='b8d9e6', orange='ed822e', yellow='ebb43c', white='ccd3d7',
    cyan='218896', light_blue='56a7d5', magenta='c94c96', purple='8144bf',
    pink='e687ae', lime='75ab45', red='c33c47', blue='3655b0',
)
_LUMINOUS = {'lantern', 'shroomlight', 'sea_lantern', 'ochre_froglight',
             'pearlescent_froglight', 'verdant_froglight'}


def _swatch(block, top, variety):
    """Generate 16px tile with marks characteristic of its material."""
    name = block.removesuffix('_wall').removesuffix('_slab')
    key = name.removesuffix('_wool').removesuffix('_stained_glass')
    base = _PALETTE.get(key, '767e8e')
    colour = np.array(list(bytes.fromhex(base)), float)
    random = np.random.default_rng(zlib.crc32(name.encode()) + 113*variety)
    y, x = np.mgrid[0:16, 0:16]
    coarse = random.normal(size=(8, 8))[y//2, x//2]
    grain = random.normal(size=x.shape)
    alpha = np.full(x.shape, 255.)
    value = 1 + .034*grain + .035*coarse
    tint = np.zeros((*x.shape, 3))
    border = np.minimum.reduce((x, y, 15-x, 15-y))

    if name in _LUMINOUS:
        r = np.hypot(x-7.5, y-7.5)
        value = .94 + .25*np.maximum(0., 1-r/9) + .02*grain
        value[border == 0] *= .64
        value[(border == 1) & (r > 8)] *= .69
        tint += (1-np.clip(r/9, 0, 1))[..., None] * (46., 48., 84.)
        if name == 'shroomlight':
            value += coarse*.13
        if name == 'sea_lantern':
            tint[border == 0] += (-42, -28, -6)
    elif 'glass' in name:
        value = .94 + .02*grain + .14*(y/15)
        value[border == 0] *= .68
        tint[np.isin((x-y) % 16, (1, 2, 6))] += (15, 18, 28)
        alpha[:] = 112
        alpha[(border == 0) | ((x-y) % 16 == 1)] = 194
    elif name.endswith('_planks'):
        # Irregular joints and grain bands running along the boards.
        u = (x + (y//4)*7 + variety*3) % 16
        value += random.normal(size=16)[y] * .042
        value += random.normal(size=(16, 4))[y, x//4] * .049
        value[(y % 4 == 0) | (u == 0)] *= .78
        value[(y % 4 == 3)] *= 1.057
        value[(u == 1) & (y % 4 == 1)] *= .68
    elif name.endswith('_log'):
        if top:
            r = np.maximum(abs(x-7), abs(y-8))
            value += .1*(r % 3-1)
            value[r >= 7] *= .78
        else:
            value += .085*random.normal(size=16)[x]
            value += random.normal(size=(4, 16))[y//4, x]*.06
    elif name.endswith('_leaves') or name == 'moss_block':
        # Clustered leaves and little two-tone petal flecks.
        value += .11*coarse + .07*grain
        tint[grain > 1.26] += (23, 22, 25)
        if name == 'cherry_leaves':
            tint[coarse > .85] += (15, 32, 27)
            tint[coarse < -.85] -= (25, 28, 12)
        if name == 'flowering_azalea_leaves':
            tint[(coarse > .79) & (grain > .3)] += (114, 0, 30)
        if name.endswith('_leaves'):
            alpha[(grain < -1.5) | (coarse+grain < -2.3)] = 0
    elif name == 'lily_pad':
        r = np.hypot(x-7.5, y-7.5)
        alpha[(r > 7.3 + .45*coarse) | ((x > 8) & (y == 7))] = 0
        value += .13*np.sin(7*np.arctan2(y-7.5, x-7.5))
        value[r > 6] *= .8
    elif name == 'gold_block':
        value += .13*np.cos((x+y)*.53)
        value[border == 0] *= .7
        tint[(y == 14) | (x == 1)] += (36, 45, 51)
    elif 'glazed' in name or 'chiseled' in name:
        u, v = np.abs(x-7.5), np.abs(y-7.5)
        value[np.isin(u+v, (5, 6, 10))] *= .62
        value[np.isin(u+v, (4, 7))] *= 1.16
        tint[(u < 2) & (v < 2)] += (32, 40, 26)
    elif 'copper' in name:
        u, v = x % 8, y % 8
        value[(u == 0) | (v == 0)] *= .76
        value[(u == 7) | (v == 7)] *= 1.13
        tint[(u == 2) & (v == 2)] += (26, 25, 23)
    elif 'brick' in name or 'tiles' in name or 'prismarine' in name:
        h = 4 if 'tiles' in name else 8
        u, v = (x + (y//h)*h) % (h*2), y % h
        value[(u == 0) | (v == 0)] *= .67
        value[(u == 1) | (v == h-1)] *= 1.1
        value += random.normal(size=(4, 4))[y//h, (x+(y//h)*h)//(h*2)]*.046
        if 'mossy' in name:
            tint[grain+coarse > .75] += (-35, 6, -17)
    elif name.endswith('_wool'):
        value += ((x+y) % 2)*.037
    elif name == 'water':
        value = 1 + .021*grain + .036*coarse
    elif name == 'chest':
        value[(border == 0) | (y == 10)] *= .42
        tint[(abs(x-7.5) < 2) & (abs(y-10) < 2)] += (33, 56, 92)
    else:
        value = .98 + .028*grain + .034*coarse
        value[border == 0] *= .94
        value[y == 14] *= 1.055
    rgb = np.clip(colour*value[..., None]+tint, 0, 255)
    return np.dstack((rgb, alpha)).astype(np.uint8)


_VS = """#version 150
uniform mat4 Camera;
in vec3 Position;
in vec2 UV;
in vec3 Tint;
out vec2 uv;
out vec3 tint;
void main(){
    gl_Position=Camera*vec4(Position,1.);
    uv=UV;
    tint=Tint;
}"""

_FS = """#version 150
in vec2 uv;
in vec3 tint;
uniform sampler2D Atlas;
out vec4 frag;
void main(){
    vec4 s=texture(Atlas,uv);
    if(s.a<.01) discard;
    frag=vec4(s.rgb*tint,s.a);
}"""

@lru_cache(maxsize=5)
def _cells(path, mtime):
    world = {}
    for row in path.read_text().splitlines():
        x, y, z, block = row.split()
        world[int(x), int(y), int(z)] = block.removeprefix('minecraft:')
    coords = np.array(list(world), np.int32)
    # Approximate ordinary block-light falloff on grid corners. No coloured
    # light, bounced light, or mod lighting data enters the underlay.
    origin = coords.min(axis=0) - 6
    dims = coords.max(axis=0) - origin + 8
    occupied = np.zeros(dims, np.float32)
    lamps = np.zeros(dims, np.float32)
    ring = np.arange(-4, 6) - .5
    radius = np.sqrt(sum(a*a for a in np.ix_(ring, ring, ring)))
    falloff = np.clip(1.-radius/5, 0, 1)**2
    for loc, name in world.items():
        x, y, z = loc - origin
        if name in _LUMINOUS:
            reg = lamps[x-4:x+6, y-4:y+6, z-4:z+6]
            np.maximum(reg, falloff, out=reg)
        if name not in {'water', 'chain', 'lily_pad'} and not name.endswith(('glass', '_wall')):
            occupied[x:x+2, y:y+2, z:z+2] += .5 if name.endswith('_leaves') else 1.
    light = (1. + .37*lamps) * (1. - .058*np.clip(occupied-4, 0, 4))
    return world, coords, origin, light


def _parts(world, x, y, z, name):
    """Non-full proxy geometry, positions relative to block corner."""
    if name.endswith('_wall'):
        yield .25, 0., .25, .75, 1., .75
        for dx, dz in [(1,0), (-1,0), (0,1), (0,-1)]:
            if world.get((x+dx,y,z+dz), 'air') not in ('air','water','chain','lily_pad'):
                u, v = .5+.31*dx, .5+.31*dz
                yield u-.19, 0, v-.19, u+.19, .87, v+.19
    elif name == 'water':
        yield 0, 0, 0, 1, 8./9-.002, 1
    elif name == 'chain':
        yield .4375, 0, .4375, .5625, 1., .5625
    elif name == 'lily_pad':
        yield 0, 0, 0, 1, .03, 1
    elif name == 'chest':
        yield .0625, 0, .0625, .9375, .875, .9375
    else:
        yield 0, 0, 0, 1, .5 if name.endswith('_slab') else 1, 1


# Visible normals in the locked orthographic view. Face order is top, +X, +Z.
_CORNERS = np.array([
    [[0,1,0], [1,1,0], [1,1,1], [0,1,1]],
    [[1,0,0], [1,0,1], [1,1,1], [1,1,0]],
    [[0,0,1], [1,0,1], [1,1,1], [0,1,1]],
], 'f')
_FACE = np.array([[1.,1.,1.], [.56,.61,.72], [.78,.82,.91]], 'f')
_UV = np.array([[.01,.01],[15.99,.01],[15.99,15.99],[.01,15.99]], 'f')
_NEIGHBOURS = [(0,1,0),(1,0,0),(0,0,1)]


def draw(g, folder, cam):
    """Draw the regular voxel cells with depth writes. Does not clear."""
    path = Path(folder)/'cells.txt'
    world, coords, origin, light = _cells(path, path.stat().st_mtime_ns)
    anchors = (coords + .5) @ cam[:2, :3].T + cam[:2, 3]
    visible = np.all(abs(anchors) <= 1+np.abs(cam[:2, :3]).sum(1), axis=1)
    swatches, opaque, glass = {}, [], []
    for x, y, z in coords[visible].tolist():
        name = world[x, y, z]
        variety = (x*23 + y*47 + z*53 + (x^z)//3) % 3
        for x0, y0, z0, x1, y1, z1 in _parts(world, x, y, z, name):
            for side, (dx,dy,dz) in enumerate(_NEIGHBOURS):
                if side and name in ('lily_pad','water'):
                    continue
                other = world.get((x+dx, y+dy, z+dz))
                if other and (y1, x1, z1)[side] == 1:
                    if name.endswith('glass') and other == name:
                        continue
                    if other not in {'water','chain','lily_pad','chest'} and not other.endswith(
                            ('_leaves', 'glass', '_wall', '_slab')):
                        continue
                key = (name, side == 0, variety)
                idx = swatches.setdefault(key, len(swatches))
                faces = glass if name.endswith('glass') else opaque
                faces.append((x+x0,y+y0,z+z0,x1-x0,y1-y0,z1-z0,side,idx,
                              name in _LUMINOUS))

    if not swatches:
        return
    atlas = np.zeros((((len(swatches)+15)//16)*16, 256, 4), np.uint8)
    for (name, top, variety), idx in swatches.items():
        i, j = (idx//16)*16, (idx%16)*16
        atlas[i:i+16, j:j+16] = _swatch(name, top, variety)
    program = g.program(_VS, _FS)
    for faces, blend in ((opaque, None), (glass, 'alpha')):
        if not faces:
            continue
        data = np.asarray(faces, 'f')
        if blend:
            data = data[np.argsort(data[:, :3]@cam[2, :3])[::-1]]
        side = data[:, 6].astype(int)
        pos = data[:, None, :3] + data[:, None, 3:6]*_CORNERS[side]
        ix = np.rint(pos).astype(np.int32) - origin
        shade = light[ix[..., 0], ix[..., 1], ix[..., 2], None]
        tint = _FACE[side, None, :] * shade
        tint[data[:, 8] != 0] = 1.
        tiles = data[:, 7]
        uv = (np.stack((tiles % 16, tiles//16), axis=1)[:,None,:]*16 + _UV)
        uv /= np.array((atlas.shape[1], atlas.shape[0]), 'f')
        attrs = dict(Position=pos.reshape(-1,3), Tint=tint.reshape(-1,3), UV=uv.reshape(-1,2))
        indices = np.arange(len(faces))[:,None]*4 + [0,1,2,2,3,0]
        g.draw(program, attrs, {'Camera': cam}, {'Atlas': (atlas, 'nearest')},
               depth=True, blend=blend, indices=indices.ravel())
