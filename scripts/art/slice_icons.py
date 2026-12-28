"""Extract generated inventory icons from a four-column transparent sheet."""

import argparse
from pathlib import Path
from PIL import Image
from downscale import downscale_image
from grid_inputs import basename, cells, unique_targets


def extract_icons(sheet, output, names, rows=2, replace=False):
    plan = [None if name == '-' else output / f'{basename(name)}.png' for name in names]
    targets = [target for target in plan if target is not None]
    unique_targets(targets)
    if not replace:
        for target in targets:
            if target.exists(): raise FileExistsError(target)
    for cell, target in zip(cells(sheet, rows, len(names)), plan):
        if target is not None: downscale_image(cell, target, 16, 128)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('source', type=Path)
    parser.add_argument('output_dir', type=Path)
    parser.add_argument('names', nargs='+', help='Output texture basenames or - to skip a cell')
    parser.add_argument('--rows', type=int, default=2)
    parser.add_argument('--replace', action='store_true', help='Replace outputs made earlier in this art pass')
    args = parser.parse_args()
    with Image.open(args.source) as sheet:
        extract_icons(sheet, args.output_dir, args.names, args.rows, args.replace)
