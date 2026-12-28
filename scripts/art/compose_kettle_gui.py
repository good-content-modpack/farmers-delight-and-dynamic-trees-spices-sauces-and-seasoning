"""Place generated GUI components on a generated plate at menu coordinates."""

import argparse
from pathlib import Path

from PIL import Image


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("plate", type=Path)
    parser.add_argument("controls", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--sauce-machine", action="store_true", help="preserve the existing Create machine background")
    arguments = parser.parse_args()

    plate = Image.open(arguments.plate).convert("RGBA").resize((176, 166), Image.Resampling.NEAREST)
    controls = Image.open(arguments.controls).convert("RGBA").resize((176, 166), Image.Resampling.NEAREST)
    slot = controls.crop((41, 15, 60, 35)).resize((18, 18), Image.Resampling.NEAREST)
    tank = controls.crop((9, 11, 32, 64)).resize((12, 52), Image.Resampling.NEAREST)
    arrow = controls.crop((101, 24, 139, 35)).resize((24, 8), Image.Resampling.NEAREST)

    for top in (17, 35):
        for left in (44, 62, 80):
            plate.paste(slot, (left, top))
    for top in (84, 102, 120):
        for column in range(9):
            plate.paste(slot, (8 + 18 * column, top))
    for column in range(9):
        plate.paste(slot, (8 + 18 * column, 142))
    if arguments.sauce_machine:
        plate.paste(tank, (152, 17))
    else:
        # Slot backgrounds extend one pixel around the menu's two lower 16x16 contents.
        for left in (106, 142):
            plate.paste(slot, (left - 1, 50))
    plate.paste(tank, (8, 17))
    plate.paste(arrow, (104, 25))
    arguments.output.parent.mkdir(parents=True, exist_ok=True)
    plate.save(arguments.output)
