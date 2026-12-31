"""Compare matching Export snapshots with potentially different texture sizes."""
from math import isqrt
from pathlib import Path
import argparse


def texture(folder, filename):
    data = (folder / (filename + '.rgba')).read_bytes()
    side = isqrt(len(data) // 4)
    if side not in (512, 1024) or len(data) != 4 * side**2:
        raise ValueError(f'Unexpected resolution in {folder} / {filename}')
    return side, data


def coverage(folder):
    side, data = texture(folder, 'mirror')
    # All wet cells are identified by nonzero alpha. Check every subpixel,
    # not just the cell centres, so shoreline leaks are detected too.
    scale = side // 128
    alpha = data[3::4].translate(bytes([0]+[1]*255))
    cells = []
    for z in range(0, side, scale):
        row = alpha[z*side:(z+1)*side]
        mask = row[::scale]
        expanded = b''.join(bytes([v])*scale for v in mask)
        if alpha[z*side:(z+scale)*side] != expanded*scale:
            raise ValueError(f'Coverage splits a block at {folder} row {z//scale}')
        cells.append(mask)
    return side, b''.join(cells)


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument('baseline', type=Path)
    ap.add_argument('candidate', type=Path)
    ap.add_argument("--glass-locks",action="store_true",help="allow render.4 lock glass and recomputed wall shading")
    args = ap.parse_args()
    for i in range(1, 6):
        old, new = args.baseline / str(i), args.candidate / str(i)
        compare = ('cells.txt','walls.txt','rows.txt')
        if args.glass_locks and i==4:
            def blocks(folder):
                return {tuple(row.split()[:3]):row.split()[-1] for row in (folder/'cells.txt').read_text().splitlines()}
            a,b=blocks(old),blocks(new)
            if set(a)!=set(b):raise ValueError("Gate geometry")
            allowed={"red_terracotta","polished_blackstone_bricks","gold_block","shroomlight","orange_stained_glass"}
            changes=[k for k in a if a[k]!=b[k]]
            if not changes or any(a[k] not in allowed or b[k]!="light_blue_stained_glass" or int(k[1])<=0 for k in changes):
                raise ValueError("Unexpected gate cell material")
            # Wall receiver lengths change when the old opaque doors become glass.
            # Only accept diffs in the immediate neighbourhood of a changed gate.
            def runs(folder):
                return set((folder/"walls.txt").read_text().splitlines())
            for row in runs(old)^runs(new):
                x,_,z,width=map(float,row.split())
                if not any(x-2<=int(i)<=x+max(-width,0)+2 and z-2<=int(j)<=z+max(width,0)+2 for i,_,j in changes):
                    raise ValueError("Unrelated wall changed "+row)
            compare=('rows.txt',)
        for text in compare:
            if (old / text).read_bytes() != (new / text).read_bytes():
                raise ValueError(f'Geometry changed on floor {i}: {text}')
        old_side, old_water = coverage(old)
        side, water = coverage(new)
        if water != old_water or not any(water):
            raise ValueError(f'Changed water mask on floor {i}')
        if texture(new, 'shade')[0] != 1024:
            raise ValueError(f'Wrong shade size on floor {i}')
        irradiance, _ = texture(new, 'irradiance')
        print(f'{i} OK  {sum(water)} water blocks, mirror {old_side} -> {side}, irradiance {irradiance}')


if __name__ == '__main__':
    main()
