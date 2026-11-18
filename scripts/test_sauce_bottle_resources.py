"""Static bottle/three-block resource graph; actual native rendering and transactions are separate."""
import json
from pathlib import Path
import re
import struct
import unittest

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/better_spicy_farmers"
JAVA = ROOT / "src/main/java/com/bettercontent/betterspicyfarmers"
DATA = ROOT / "src/main/resources/data/better_spicy_farmers"
MOD = "better_spicy_farmers"
SAUCES = frozenset((
    "chilli_sauce", "black_pepper_sauce", "wasabi_sauce", "horseradish_sauce",
    "mustard_sauce", "ginger_sauce", "garlic_sauce", "onion_sauce",
    "sichuan_pepper_sauce", "cinnamon_sauce", "clove_sauce", "hot_chilli_sauce",
    "ginger_garlic_sauce", "sichuan_chilli_sauce",
))


def read(path):
    return json.loads(path.read_text())


class SauceBottleResourceTests(unittest.TestCase):
    def test_catalog_names_remain_templates_but_legacy_fluid_registries_are_retired(self):
        ids = re.findall(r'sauce\(s,\s*"([a-z_]+)"', (JAVA / "api/SpiceCatalog.java").read_text())
        self.assertEqual(set(ids), SAUCES)
        source = (JAVA / "sauce/SauceContent.java").read_text()
        self.assertIn('ITEMS.register("sauce_bottle", SauceBottleItem::new)', source)
        for banned in ("ForgeRegistries.FLUIDS", "FlowingFluid", "LiquidBlock", "FluidType", "BucketItem"):
            self.assertNotIn(banned, source)

    def test_fixed_mixing_filling_spouting_and_world_fluid_tags_are_gone(self):
        self.assertFalse(list((DATA / "recipes/sauce").rglob("*.json")))
        self.assertFalse(list((DATA / "tags/fluids").rglob("*.json")))
        for sauce in SAUCES | {"mixture_sauce"}:
            self.assertFalse((ASSETS / f"blockstates/{sauce}.json").exists(), sauce)
        for path in (JAVA / "seasoning/mixin/SpoutMixin.java", JAVA / "seasoning/SpoutSeasoning.java"):
            self.assertFalse(path.exists())

    def test_three_native_models_have_exact_four_stage_orientations(self):
        for block in ("kettle", "automatic_sauce_maker", "saucer"):
            state = read(ASSETS / f"blockstates/{block}.json")["variants"]
            self.assertEqual(len(state), 16, block)
            for stage in range(4):
                model = read(ASSETS / f"models/block/{block}_{stage}.json")
                self.assertGreater(len(model["elements"]), 10, block)
                for texture in model["textures"].values():
                    self.assertTrue(texture.startswith("minecraft:block/"), (block, texture))
                for facing, rotation in (("north",0),("east",90),("south",180),("west",270)):
                    self.assertEqual(state[f"facing={facing},stage={stage}"],
                                     {"model":f"{MOD}:block/{block}_{stage}","y":rotation})
            self.assertEqual(read(ASSETS / f"models/item/{block}.json")["parent"], f"{MOD}:block/{block}_0")

    def test_bottle_full_partial_invalid_are_actual_nbt_predicates_on_one_item(self):
        model = read(ASSETS / "models/item/sauce_bottle.json")
        self.assertEqual(model["parent"], "minecraft:item/generated")
        self.assertEqual(model["textures"]["layer0"], f"{MOD}:item/sauce_bottle")
        self.assertEqual(model["textures"]["layer1"], "minecraft:item/glass_bottle")
        self.assertEqual([item["predicate"][f"{MOD}:bottle_state"] for item in model["overrides"]], [1.0,2.0])
        client = (JAVA / "client/KettleClientEvents.java").read_text()
        self.assertIn('SauceBottleItem.read(stack)', client)
        self.assertIn('remainingDoses() == 5 ? 0f : 1f', client)
        for state in ("", "_partial", "_invalid"):
            name=f"sauce_bottle{state}"
            variant=read(ASSETS / f"models/item/{name}.json")
            self.assertEqual(variant["textures"]["layer1"], "minecraft:item/glass_bottle")
            data=(ASSETS / f"textures/item/{name}.png").read_bytes()
            self.assertEqual(data[:8],b"\x89PNG\r\n\x1a\n")
            self.assertEqual(struct.unpack(">II",data[16:24]),(16,16))

    def test_optional_create_recipes_and_kettle_identity(self):
        expected={"automatic_sauce_maker":"ICI/SKS/IBI", "saucer":"IBI/CHC/ISI"}
        for id, pattern in expected.items():
            recipe=read(DATA / f"recipes/{id}.json")
            self.assertEqual("/".join(recipe["pattern"]),pattern)
            self.assertEqual(recipe["conditions"],[{"type":"forge:mod_loaded","modid":"create"}])
            self.assertEqual(recipe["result"]["item"],f"{MOD}:{id}")
        self.assertEqual(read(DATA / "recipes/kettle/kettle.json")["result"]["item"],f"{MOD}:kettle")

    def test_bucket_recovery_is_water_only_and_machines_have_no_sauce_fluid(self):
        manual=(JAVA / "kettle/KettleBlockEntity.java").read_text()
        recovery=(JAVA / "kettle/RecoveryFlaskItem.java").read_text()
        machine=(JAVA / "sauce/create/SauceMachineEntity.java").read_text()
        self.assertIn("FluidStack(Fluids.WATER", machine)
        self.assertIn('new FluidTank(1000', machine)
        self.assertNotIn('SauceContent.fluid', manual+recovery+machine)
        self.assertNotIn('FluidHandlerItemStack', recovery)


if __name__ == "__main__":
    unittest.main()
