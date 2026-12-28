"""Extract full-bleed generated block or fluid tiles from a regular grid."""

import argparse
from pathlib import Path
from PIL import Image
from grid_inputs import basename, cells, unique_targets


def extract_tiles(sheet, output, names, rows=2, size=16, flow_dir=None):
    if type(size) is not int or size <= 0: raise ValueError('Tile size must be positive')
    plan = []
    for name in names:
        name = basename(name)
        still = output / f'{name}.png'
        flow_name = name.removesuffix('_still') + '_flow' if name.endswith('_still') else name
        flow = None if flow_dir is None else flow_dir / f'{flow_name}.png'
        plan.append((still, flow))
    unique_targets(path for pair in plan for path in pair if path is not None)
    for cell, (still, flow) in zip(cells(sheet, rows, len(names)), plan):
        cell = cell.convert('RGBA')
        still.parent.mkdir(parents=True, exist_ok=True)
        cell.resize((size,size), Image.Resampling.NEAREST).save(still)
        if flow is not None:
            flow.parent.mkdir(parents=True, exist_ok=True)
            cell.resize((32,32), Image.Resampling.NEAREST).save(flow)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('source', type=Path)
    parser.add_argument('output_dir', type=Path)
    parser.add_argument('names', nargs='+')
    parser.add_argument('--rows',type=int,default=2)
    parser.add_argument('--size',type=int,default=16)
    parser.add_argument('--flow-dir',type=Path)
    args = parser.parse_args()
    if args.size <= 0 or args.rows <= 0: parser.error('Tile size and row count must be positive')
    with Image.open(args.source) as sheet:
        extract_tiles(sheet,args.output_dir,args.names,args.rows,args.size,args.flow_dir)
