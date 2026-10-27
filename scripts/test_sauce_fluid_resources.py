"""Static liquid resource graph checks, NOT native registry or visual acceptance.

The native LiquidBlock renderer gets still/flow sprites from FluidType extensions.
Like vanilla water/lava, its block model has no geometry and supplies a particle
sprite. Root must separately verify a real client reload AND in-world rendering.
"""
import json
from pathlib import Path
import re
import struct
import unittest

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/better_spicy_farmers"
JAVA = ROOT / "src/main/java/com/bettercontent/betterspicyfarmers"
RECIPES = ROOT / "src/main/resources/data/better_spicy_farmers/recipes/sauce/create"
MOD = "better_spicy_farmers"
SAUCES = frozenset((
    "chilli_sauce", "black_pepper_sauce", "wasabi_sauce", "horseradish_sauce",
    "mustard_sauce", "ginger_sauce", "garlic_sauce", "onion_sauce",
    "sichuan_pepper_sauce", "cinnamon_sauce", "clove_sauce", "hot_chilli_sauce",
    "ginger_garlic_sauce", "sichuan_chilli_sauce",
))


def read(path):
    return json.loads(path.read_text())


def blockstate(sauce):
    return read(ASSETS / f"blockstates/{sauce}.json")


class SauceFluidResourceTests(unittest.TestCase):
    def test_declared_catalog_and_registration_cover_exact_fourteen(self):
        catalog = (JAVA / "api/SpiceCatalog.java").read_text()
        ids = re.findall(r'sauce\(s,\s*"([a-z_]+)"', catalog)
        self.assertEqual(len(ids), 14)
        self.assertEqual(set(ids), SAUCES)
        registration = (JAVA / "sauce/SauceContent.java").read_text()
        self.assertIn("for (String id : SpiceCatalog.sauces().keySet())", registration)
        self.assertIn('source = FLUIDS.register(id,', registration)
        self.assertIn('flowing = FLUIDS.register("flowing_" + id,', registration)
        self.assertIn('block = BLOCKS.register(id,', registration)

    def test_create_outputs_retain_distinct_registered_sauce_ids(self):
        outputs = []
        self.assertEqual({p.stem for p in RECIPES.glob("*.json")}, SAUCES)
        for sauce in sorted(SAUCES):
            with self.subTest(sauce=sauce):
                recipe = read(RECIPES / f"{sauce}.json")
                self.assertEqual(recipe["type"], "create:mixing")
                self.assertEqual(recipe["results"], [{"fluid": f"{MOD}:{sauce}", "amount": 1000}])
                outputs.append(recipe["results"][0]["fluid"])
        self.assertEqual(len(set(outputs)), 14)

    def test_blockstate_covers_all_sixteen_levels_with_own_model(self):
        for sauce in sorted(SAUCES):
            with self.subTest(sauce=sauce):
                state = blockstate(sauce)
                expected = {"model": f"{MOD}:block/{sauce}"}
                self.assertEqual(state, {"variants": {"": expected}})
                # An empty variant key matches every LiquidBlock LEVEL state.
                for level in range(16):
                    selected = state["variants"].get(f"level={level}", state["variants"].get(""))
                    self.assertEqual(selected, expected, f"{sauce}#level={level}")

    def test_native_fluid_models_have_no_cube_geometry_and_own_particle(self):
        for sauce in sorted(SAUCES):
            with self.subTest(sauce=sauce):
                model = read(ASSETS / f"models/block/{sauce}.json")
                self.assertEqual(model, {"textures": {"particle": f"{MOD}:block/{sauce}_still"}})
                self.assertNotIn("parent", model)
                self.assertNotIn("elements", model)

    def test_all_twenty_eight_sprite_references_resolve_own_pngs(self):
        registration = (JAVA / "sauce/SauceContent.java").read_text()
        self.assertIn("return texture(id,false);", registration)
        self.assertIn("return texture(id,true);", registration)
        self.assertRegex(registration, r'"block/"\s*\+\s*id\s*\+\s*\(flowing\s*\?\s*"_flow"\s*:\s*"_still"\)')
        references = set()
        for sauce in sorted(SAUCES):
            for kind, size in (("still", 16), ("flow", 32)):
                with self.subTest(sauce=sauce, kind=kind):
                    reference = f"{MOD}:block/{sauce}_{kind}"
                    references.add(reference)
                    data = (ASSETS / f"textures/block/{sauce}_{kind}.png").read_bytes()
                    self.assertEqual(data[:8], b"\x89PNG\r\n\x1a\n")
                    self.assertEqual(data[12:16], b"IHDR")
                    self.assertEqual(struct.unpack(">II", data[16:24]), (size, size))
        self.assertEqual(len(references), 28)

    def test_no_sauce_model_identity_is_reused(self):
        references = [blockstate(s)["variants"][""]["model"] for s in SAUCES]
        self.assertEqual(len(set(references)), 14)
        self.assertEqual(set(references), {f"{MOD}:block/{s}" for s in SAUCES})

    def test_hot_and_mild_strengths_remain_separate_fluid_and_model_ids(self):
        for sauce, roots in (("chilli_sauce", 4), ("hot_chilli_sauce", 16)):
            with self.subTest(sauce=sauce):
                recipe = read(RECIPES / f"{sauce}.json")
                self.assertEqual(recipe["results"][0]["fluid"], f"{MOD}:{sauce}")
                self.assertEqual(sum(i.get("item") == f"{MOD}:chilli" for i in recipe["ingredients"]), roots)
                self.assertEqual(blockstate(sauce)["variants"][""]["model"], f"{MOD}:block/{sauce}")
        self.assertNotEqual(blockstate("chilli_sauce"), blockstate("hot_chilli_sauce"))


if __name__ == "__main__":
    unittest.main()
