"""Crop generated transparent source art into native-size Minecraft sprites."""

import argparse
from pathlib import Path

from PIL import Image


def validate_parameters(size, coverage):
    if type(size) is not int or size < 3: raise ValueError('Sprite size must leave a positive area inside the two-pixel border')
    if type(coverage) is not int or not 1 <= coverage <= 255: raise ValueError('Alpha coverage must be an integer in 1–255')


def downscale_image(image: Image.Image, target: Path, size: int, coverage: int) -> None:
    validate_parameters(size, coverage)
    image = image.convert("RGBA")
    alpha = image.getchannel("A").point(lambda value: 255 if value >= coverage else 0)
    bounds = alpha.getbbox()
    if bounds is None:
        raise ValueError(f"No visible pixels for {target}")

    image.putalpha(alpha)
    image = image.crop(bounds)
    image.thumbnail((size - 2, size - 2), Image.Resampling.NEAREST)
    if image.getchannel('A').getbbox() is None:
        raise ValueError(f'No visible pixels after sampling {target}')
    canvas = Image.new("RGBA", (size, size))
    canvas.alpha_composite(image, ((size - image.width) // 2, (size - image.height) // 2))
    target.parent.mkdir(parents=True, exist_ok=True)
    canvas.save(target)


def downscale(source: Path, target: Path, size: int, coverage: int) -> None:
    validate_parameters(size, coverage)
    with Image.open(source) as image:
        downscale_image(image, target, size, coverage)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("target", type=Path)
    parser.add_argument("--size", type=int, default=16)
    parser.add_argument("--coverage", type=int, default=128)
    arguments = parser.parse_args()
    downscale(arguments.source, arguments.target, arguments.size, arguments.coverage)
