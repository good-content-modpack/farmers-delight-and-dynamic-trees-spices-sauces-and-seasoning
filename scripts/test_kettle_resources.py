"""Static resource regressions; never a substitute for actual native harvesting."""
import json
from pathlib import Path
import unittest

RESOURCES = Path(__file__).resolve().parents[1] / "src/main/resources"


class KettleResourceTests(unittest.TestCase):
    def test_kettle_in_vanilla_pickaxe_tag(self):
        path = RESOURCES / "data/minecraft/tags/blocks/mineable/pickaxe.json"
        tag = json.loads(path.read_text())
        self.assertIn("better_spicy_farmers:kettle", tag["values"])

    def test_pickaxe_tag_merges_other_packs_and_vanilla(self):
        tag = json.loads((RESOURCES / "data/minecraft/tags/blocks/mineable/pickaxe.json").read_text())
        self.assertIs(tag["replace"], False)
        self.assertIsInstance(tag["values"], list)
        self.assertEqual(len(tag["values"]), len(set(tag["values"])))

    def test_kettle_loot_still_drops_one_registered_kettle(self):
        loot = json.loads((RESOURCES / "data/better_spicy_farmers/loot_tables/blocks/kettle.json").read_text())
        self.assertEqual(loot["type"], "minecraft:block")
        self.assertEqual(len(loot["pools"]), 1)
        pool = loot["pools"][0]
        self.assertEqual(pool["rolls"], 1)
        self.assertEqual(pool["entries"], [{"type": "minecraft:item", "name": "better_spicy_farmers:kettle"}])
        self.assertIn({"condition": "minecraft:survives_explosion"}, pool["conditions"])


if __name__ == "__main__":
    unittest.main()
