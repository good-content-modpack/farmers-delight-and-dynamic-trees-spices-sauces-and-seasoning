"""Validate complete sprite-sheet plans before writing any output texture."""
from pathlib import Path
import re
from PIL import Image


def cells(sheet: Image.Image, rows: int, count: int):
    if rows <= 0 or not 1 <= count <= 4 * rows:
        raise ValueError('Expected a positive row count and at most four cells per row')
    if sheet.width < 4 or sheet.height < rows:
        raise ValueError(f'Source {sheet.size} cannot supply a 4×{rows} sheet with nonempty cells')
    for index in range(count):
        x, y = index % 4, index // 4
        yield sheet.crop((x * sheet.width // 4, y * sheet.height // rows,
                          (x+1) * sheet.width // 4, (y+1) * sheet.height // rows))


def basename(name: str):
    if not re.fullmatch(r'[a-z0-9_][a-z0-9_.-]*', name):
        raise ValueError(f'Invalid texture basename: {name!r}')
    return name


def unique_targets(paths):
    seen = set()
    for path in paths:
        resolved = Path(path).resolve()
        if resolved in seen: raise ValueError(f'Duplicate texture output: {resolved}')
        seen.add(resolved)


def validate_png(path, size):
    with Image.open(path) as image:
        if image.format != 'PNG': raise ValueError(f'Expected native PNG: {path}')
        if image.size != size: raise ValueError(f'Wrong size: {path}: {image.size} != {size}')
        image.load()  # A valid header and dimensions are not proof that pixel data decodes.
