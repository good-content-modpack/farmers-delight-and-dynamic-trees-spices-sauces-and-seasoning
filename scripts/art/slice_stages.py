"""Extract eight generated crop sprites from a four-by-two transparent sheet."""

import argparse
from pathlib import Path

from PIL import Image

from downscale import downscale_image


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("plant")
    parser.add_argument("source", type=Path)
    parser.add_argument("output_dir", type=Path)
    arguments = parser.parse_args()

    sheet = Image.open(arguments.source).convert("RGBA")
    for stage in range(8):
        column = stage % 4
        row = stage // 4
        cell = sheet.crop((
            column * sheet.width // 4,
            row * sheet.height // 2,
            (column + 1) * sheet.width // 4,
            (row + 1) * sheet.height // 2,
        ))
        target = arguments.output_dir / f"{arguments.plant}_stage{stage}.png"
        downscale_image(cell, target, 16, 128)
