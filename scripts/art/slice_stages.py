"""Extract eight generated crop sprites, preserving common scale and root height."""

import argparse
from pathlib import Path
from PIL import Image
from grid_inputs import basename, cells


def crop_sprites(sheet):
    stages = list(cells(sheet,2,8))
    scale = min(1.0, 14 / max(max(cell.size) for cell in stages))
    result = []
    for i, cell in enumerate(stages):
        cell = cell.convert('RGBA')
        alpha = cell.getchannel('A').point(lambda a: 255 if a >= 128 else 0)
        bounds = alpha.getbbox()
        if bounds is None: raise ValueError(f'No visible pixels in crop stage {i}')
        cell.putalpha(alpha)
        crop = cell.crop(bounds)
        sprite = crop.resize((max(1, round(crop.width*scale)), max(1, round(crop.height*scale))), Image.Resampling.NEAREST)
        if sprite.getchannel('A').getbbox() is None: raise ValueError(f'No visible pixels after sampling crop stage {i}')
        canvas = Image.new('RGBA',(16,16))
        canvas.alpha_composite(sprite, ((16 - sprite.width) // 2, 15 - sprite.height))
        result.append(canvas)
    return result


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('plant')
    parser.add_argument('source', type=Path)
    parser.add_argument('output_dir', type=Path)
    args = parser.parse_args()
    plant = basename(args.plant)
    with Image.open(args.source) as sheet:
        sprites = crop_sprites(sheet)
    args.output_dir.mkdir(parents=True, exist_ok=True)
    for stage, sprite in enumerate(sprites):
        sprite.save(args.output_dir / f'{plant}_stage{stage}.png')
