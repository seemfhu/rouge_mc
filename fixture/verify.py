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
    args = ap.parse_args()
    for i in range(1, 6):
        old, new = args.baseline / str(i), args.candidate / str(i)
        for text in ('cells.txt', 'walls.txt', 'rows.txt'):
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
