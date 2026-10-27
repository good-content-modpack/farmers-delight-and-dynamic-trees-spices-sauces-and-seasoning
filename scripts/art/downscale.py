"""Crop generated transparent source art into native-size Minecraft sprites."""

import argparse
from pathlib import Path

from PIL import Image


def downscale_image(image: Image.Image, target: Path, size: int, coverage: int) -> None:
    image = image.convert("RGBA")
    alpha = image.getchannel("A").point(lambda value: 255 if value >= coverage else 0)
    bounds = alpha.getbbox()
    if bounds is None:
        raise ValueError(f"No visible pixels for {target}")

    image.putalpha(alpha)
    image = image.crop(bounds)
    image.thumbnail((size - 2, size - 2), Image.Resampling.NEAREST)
    canvas = Image.new("RGBA", (size, size))
    canvas.alpha_composite(image, ((size - image.width) // 2, (size - image.height) // 2))
    target.parent.mkdir(parents=True, exist_ok=True)
    canvas.save(target)


def downscale(source: Path, target: Path, size: int, coverage: int) -> None:
    downscale_image(Image.open(source), target, size, coverage)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("target", type=Path)
    parser.add_argument("--size", type=int, default=16)
    parser.add_argument("--coverage", type=int, default=128)
    arguments = parser.parse_args()
    downscale(arguments.source, arguments.target, arguments.size, arguments.coverage)
