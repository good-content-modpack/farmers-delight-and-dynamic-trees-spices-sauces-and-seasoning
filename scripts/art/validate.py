"""Validate generated source hashes and native texture coverage."""

import hashlib
import json
from pathlib import Path

from PIL import Image


project = Path(__file__).resolve().parents[2]
assets = project / "src/main/resources/assets/spices_and_seasoning"
textures = assets / "textures"
manifest = json.loads((project / "src/main/resources/spices_and_seasoning/cultivation-textures.json").read_text())
expected = {entry: (16, 16) for entry in manifest["items"] + manifest["blocks"]}

for name in (
    "cinnamon_log", "cinnamon_log_top", "cinnamon_leaves",
    "clove_log", "clove_log_top", "clove_leaves",
    "kettle_side", "kettle_top", "kettle_bottom",
):
    expected[f"block/{name}"] = (16, 16)
for stage in range(4):
    expected[f"block/cinnamon_shoot_{stage}"] = (16, 16)
    expected[f"block/clove_fruit_{stage}"] = (16, 16)
for name in ("cinnamon_seed", "clove_seed", "kettle_recovery_flask"):
    expected[f"item/{name}"] = (16, 16)

sauces = (
    "chilli", "black_pepper", "wasabi", "horseradish", "mustard", "ginger",
    "garlic", "onion", "sichuan_pepper", "cinnamon", "clove", "hot_chilli",
    "ginger_garlic", "sichuan_chilli",
)
for sauce in sauces:
    expected[f"block/{sauce}_sauce_still"] = (16, 16)
    expected[f"block/{sauce}_sauce_flow"] = (32, 32)
    expected[f"item/{sauce}_sauce_bottle"] = (16, 16)
expected["gui/kettle"] = (176, 166)
expected["gui/spice_badge"] = (18, 18)

for name, size in expected.items():
    path = textures / f"{name}.png"
    if not path.exists():
        raise AssertionError(f"Missing texture: {path}")
    with Image.open(path) as image:
        if image.size != size:
            raise AssertionError(f"Wrong size: {path}: {image.size} != {size}")

references = set()
for model in (assets / "models").rglob("*.json"):
    data = json.loads(model.read_text())
    references.update(
        value.split(":", 1)[1]
        for value in data.get("textures", {}).values()
        if isinstance(value, str) and value.startswith("spices_and_seasoning:")
    )
missing_references = sorted(reference for reference in references if not (textures / f"{reference}.png").exists())
if missing_references:
    raise AssertionError(f"Missing model textures: {missing_references}")

source_hashes = {}
for line in (project / "assets-source/SHA256SUMS").read_text().splitlines():
    digest, filename = line.split("  ", 1)
    source_hashes[project / filename] = digest
generated = set((project / "assets-source/generated").glob("*.png"))
if set(source_hashes) != generated:
    raise AssertionError("Source hash inventory does not match generated PNGs")
for source, digest in source_hashes.items():
    if hashlib.sha256(source.read_bytes()).hexdigest() != digest:
        raise AssertionError(f"Source hash changed: {source}")

print(f"Validated {len(expected)} native textures, {len(references)} model references, {len(generated)} generated sources")
