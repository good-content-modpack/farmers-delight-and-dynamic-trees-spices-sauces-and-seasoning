"""Extract generated inventory icons from a four-by-two transparent sheet."""

import argparse
from pathlib import Path

from PIL import Image

from downscale import downscale_image


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("output_dir", type=Path)
    parser.add_argument("names", nargs="+", help="Seven or eight output texture basenames")
    parser.add_argument("--rows", type=int, default=2)
    parser.add_argument("--replace", action="store_true", help="Replace outputs made earlier in this art pass")
    arguments = parser.parse_args()
    if not 1 <= len(arguments.names) <= 4 * arguments.rows:
        parser.error("More names than grid cells")

    sheet = Image.open(arguments.source).convert("RGBA")
    for index, name in enumerate(arguments.names):
        if name == "-":
            continue
        column = index % 4
        row = index // 4
        cell = sheet.crop((
            column * sheet.width // 4,
        row * sheet.height // arguments.rows,
            (column + 1) * sheet.width // 4,
            (row + 1) * sheet.height // arguments.rows,
        ))
        target = arguments.output_dir / f"{name}.png"
        if target.exists() and not arguments.replace:
            raise FileExistsError(target)
        downscale_image(cell, target, 16, 128)
