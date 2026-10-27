"""Extract full-bleed generated block or fluid tiles from a regular grid."""

import argparse
from pathlib import Path

from PIL import Image


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("output_dir", type=Path)
    parser.add_argument("names", nargs="+")
    parser.add_argument("--rows", type=int, default=2)
    parser.add_argument("--size", type=int, default=16)
    parser.add_argument("--flow-dir", type=Path)
    arguments = parser.parse_args()
    if len(arguments.names) > 4 * arguments.rows:
        parser.error("More names than grid cells")

    sheet = Image.open(arguments.source).convert("RGBA")
    for index, name in enumerate(arguments.names):
        cell = sheet.crop((
            (index % 4) * sheet.width // 4,
            (index // 4) * sheet.height // arguments.rows,
            ((index % 4) + 1) * sheet.width // 4,
            ((index // 4) + 1) * sheet.height // arguments.rows,
        ))
        output = arguments.output_dir / f"{name}.png"
        output.parent.mkdir(parents=True, exist_ok=True)
        cell.resize((arguments.size, arguments.size), Image.Resampling.NEAREST).save(output)
        if arguments.flow_dir:
            flow = arguments.flow_dir / f"{name.replace('_still', '_flow')}.png"
            flow.parent.mkdir(parents=True, exist_ok=True)
            cell.resize((32, 32), Image.Resampling.NEAREST).save(flow)
