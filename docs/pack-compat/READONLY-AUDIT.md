# Canonical crops / legacy compatibility: read-only targeted audit

Audit: 2026-10-26 22:06–22:17 UTC. Agent `/spicy-pack-compat-w1-p1R`, Herdr `bettercontent`, workspace `w1`, tab `w1:tW`, pane `w1:p1R`.

**This document is the only repository file authored by this audit. Nothing in the pack, accepted Build 1, provider JARs, existing source, evidence or distribution was changed. No Gradle, Minecraft, native tests, client, deployment, commits or artwork. Proposals below are NOT implemented or qualified.** Read `../../AGENTS.md` and `../../IMPLEMENTATION.md` for binding scope. Active-provider changes must wait for root-authorized newmod/physiology qualification and separately authorized disposable-runtime qualification; no healing rewrite, distribution or TeleSoak work is included.

## 1. Findings requiring decisions

1. Accepted Build 1 already shadows `farmersdelight:wild_onions` biome modifier with `forge:none`. Keep that file unchanged. Add **only two** Ube biome-modifier shadows to disable new legacy wild garlic/ginger acquisition. Never unregister old plants/items or rewrite existing worlds.
2. Exact accepted Ube recipes prove **one whole garlic/ginger = two `_chop` items**; the reverse recipes consume two chops. Old FD onion is one whole onion. Preserve those ratios in conversions, graph anchors, kettle costs and recipe alternatives.
3. **Accepted Bumblezone JAR is NOT equivalent to current tracked source.** Accepted JAR lacks `WildCropForage`, `ForagePlantingMixin`, `FiniteWildCropMixin`; its harvest-boundary wild switch recognizes only FD wild carrots/potatoes, **not wild onions**. Current source has a seven-FD-wild-crop allowlist including onions, finite forage hooks and 119 rather than 100 catalog entries. Do not silently upgrade that whole provider to acquire this compatibility fix.
4. Bumblezone's accepted cultivar catalog is a **fixed classpath resource**, not reloadable datapack JSON. Existing three custom seeds place legacy blocks directly. Tags and loot-table shadows alone cannot make direct use of those seeds plant canonical crops. A bounded optional placement adapter or strictly scoped owner-source change is needed if direct legacy-seed use must become canonical.
5. Most culinary FD/Ube inputs already use Forge tags, so the newmod's additive canonical tags cover them. Old crates, hardcoded processing, villager purchases and advancement criteria remain exact-ID surfaces. Keep whole and half equivalents distinct; do not make every item in a garlic/ginger tag worth a whole bulb/rhizome.
6. Avoid extending Bumblezone's origin/seed tags to the new canonical crops. That would import its old dimension/lineage propagation policy and the pack's global seed-recipe removal into the new cultivation system. The approved design has physical/seasonal cultivation constraints, **not permanent biome or Bumblezone growth locks**.

## 2. Authoritative accepted-provider identity

Read provider bytes directly from `/home/dev/better-content-modpack/dist/build-1/server/better-content.zip`, nested under `better-content-server/mods/`, using Python `zipfile.ZipFile` + `io.BytesIO`, without extracting/modifying the archive. SHA-256 calculated over each nested JAR's exact bytes:

| Exact accepted provider | SHA-256 |
|---|---|
| `FarmersDelight-1.20.1-1.3.1.jar` | `7d13dbeb8ed1e7cd22daf35ddf3df4c411392a65a603b11145f84d6bf2443e9d` |
| `ubesdelight-forge-1.20.1-0.4.11.jar` | `a5324eb9debeda588bdfd2342934dd18968d47c3d6036933cfa8964e358efc3a` |
| `better-bumblezone-crops-0.1.0.jar` | `9f04a98aa7f28cb010dbd67ad63f0c9e045e375ddf354d4b5d8ea4434bed5d5b` |

The two external JARs at `/home/dev/.cache/bc/packwiz-downloads/mods/<filename>` hash identically. The tracked pack Bumblezone JAR hashes identically. Those identical local copies were used for bounded read-only Java 17 `javap -c -p`, via `/home/dev/.sdkman/candidates/java/17.0.17-tem/bin/javap` (plain `javap` was absent from PATH). No target classes were executed.

`dist/build-1/ready.json` records server archive SHA `90118aea757e7ee2478d43220523ac5443dbaf3a7bdcdc3106d9d6dfa1466bdf` and client `56d082d6aa8c5b4848077fd1e8b30469be2a928a717cc707978c46db252d036b`. These are the existing receipt's values, **not a fresh whole-archive requalification**. Server nested provider hashes above were freshly computed; no claim that today's checkout is accepted Build 1.

Useful exact accepted Bumblezone entries, also freshly hashed:

```text
42587a55bd8486861da143e835669f92cea3c7ccdd66a3001759696104be2025  defaults/cultivars.json
261ee9699c8762ecf4068d7a377eb3e1a79d0a5a4ca3ea444afdb6769c8b9359  com/bettercontent/betterbumblezonecrops/CultivarSeedItem.class
32dc6f3471975804b47361b7f1a08f81fc6c64ddd0651ae1cf4457b2aee93ca4  com/bettercontent/betterbumblezonecrops/CultivarHarvestBoundary.class
4eacb06082b7fa803a8d46b2f5f00fa15120ef08c2a012355ce641c7d5ff5c4e  com/bettercontent/betterbumblezonecrops/CultivarLootModifier.class
```

An attempted lookup of `WildCropForage.class` failed because that class is genuinely absent from accepted bytes. This exposed the source/provider mismatch; it is not evidence that the newer source behavior ships in Build 1.

## 3. Canonical/legacy identity and conservation contract

`C` below means namespace `better_spicy_farmers`.

| Legacy item | Canonical item | Required value/conversion |
|---|---|---|
| `ubesdelight:garlic` | `C:garlic` | 1 → 1 whole; .10 default Spice units |
| `ubesdelight:ginger` | `C:ginger` | 1 → 1 whole; .25 default Spice units |
| `farmersdelight:onion` | `C:onion` | 1 → 1 whole; .05 default Spice units |
| `ubesdelight:garlic_chop` | `C:chopped_garlic` | 1 → 1 half, or TWO legacy chops → ONE canonical whole; .05 units per chop |
| `ubesdelight:ginger_chop` | `C:chopped_ginger` | 1 → 1 half, or TWO legacy chops → ONE canonical whole; .125 units per chop |

Canonical `C:chopped_onion` is also a half (.025 units). `C:garlic_clove` is a quarter (.025 units), with `C:cultivation/divide_garlic` consuming one garlic and producing four cloves. A clove is neither a whole bulb nor an Ube chopped half. Custom Bumblezone seeds are propagules, not edible-root equivalents; do not assign them whole-root Spice anchors merely because they eventually grow plants.

Current newmod `api/SpiceCatalog.java` explicitly anchors all five legacy food IDs above at whole/half equivalents. Current canonical `cultivation/{chopped_*,fd_chopped_*,create_chopped_*}.json` produces two chopped forms per canonical whole. This is source/data inspection, not runtime acceptance. No legacy conversion recipe was found in the inspected canonical cultivation recipe set; implement the explicit pack migration recipes later rather than assuming catalog aliases themselves perform item conversion.

Minimal lossless migration can add three one-way whole conversions and two half-to-half conversions. Existing Ube two-chop recombination then supplies the two-halves-to-whole route. Optional reverse whole/half conversion is useful for unmodified exact-ID trades/crates/advancements, but must be deliberate, 1:1, and tested for graph cycles and legacy planting bypasses. Do not install both incompatible alternate ratios. Do not strip arbitrary NBT/seasoning from decorated food silently; a static shapeless recipe generally does not preserve custom data. Prefer rejecting decorated conversions or a typed state-preserving adapter, with serving/container tests.

## 4. Wild generation: exactly two new shadows

Existing pack file (also in accepted server archive):

```text
kubejs/data/farmersdelight/forge/biome_modifier/wild_onions.json
```

Exact content is `{"type":"forge:none"}` with formatting. Leave its configured/placed features, block registrations, old loot, crops and items intact. Other FD wild biome modifiers are already pack-owned too; do not broadly change them.

Accepted Ube resources:

```text
data/ubesdelight/forge/biome_modifier/wild_garlic.json
data/ubesdelight/forge/biome_modifier/wild_ginger.json
```

Both use serializer `ubesdelight:add_features_by_filter`, allowed biomes `minecraft:jungle`, `minecraft:bamboo_jungle`, `minecraft:sparse_jungle`, denied tag `#forge:is_underground`, features `ubesdelight:patch_wild_garlic` / `ubesdelight:patch_wild_ginger`, step `vegetal_decoration`. Their placed features have rarity 80 and `ubesdelight:biome_is_overworld`. Disable new placement through NEW pack files at the **same resource IDs**:

```text
kubejs/data/ubesdelight/forge/biome_modifier/wild_garlic.json
kubejs/data/ubesdelight/forge/biome_modifier/wild_ginger.json
```

Each proposed body: `{"type":"forge:none"}`. Both paths were absent at audit time. Do not delete `patch_wild_*`, disable all Ube generation, disable Ube/lemongrass, or globally disable crop/village/chest content. Ube exposes `generateWildGarlic` / `generateWildGinger` config fields, but no `config/ubesdelight*` file was found in the live inspected config directory. Exact-ID datapack shadows are the smallest explicit pack-owned change and avoid relying on generated config defaults.

Canonical new wild acquisition should remain default Overworld/new chunks only, with ecological **biome tags** and optional pack additions for modded biomes. Biome tags describe discovery habitats, not permanent growth permission. SS fertility/greenhouses and local physical gates remain authoritative after transplantation. No existing chunks or player worlds were opened or migrated by this audit.

## 5. Tags and recipe inventory

### Tag surfaces

Accepted FD whole onion: `forge:crops/onion`, `forge:vegetables/onion`; crate: `forge:storage_blocks/onion` (both item/block storage tags). Accepted Ube garlic/ginger `forge:crops/<root>` AND `forge:vegetables/<root>` include **both whole and `_chop`** items. Root parent tags reference those sub-tags. Newmod currently adds the canonical **whole** roots to these crop/vegetable tags with additive JSON. That is enough to make existing tag-based culinary recipes accept canonical wholes without replacing every recipe.

Do not globally `replace:true` these tags or remove legacy membership. Do not confuse `forge:grain` (used by Ube arroz caldo) with pack-specific `forge:grain/rice`. Storage tags are not crop tags. Preserve old `minecraft:crops`, `maintains_farmland`, `villager_plantable_seeds`, mineable, seasonal, and existing crate/RBP definitions for old saves. Do not tag the new crops as Bumblezone-origin plants just to make an old seed recognized.

### Already tag-based culinary recipes: retain IDs

All paths below omit `data/<namespace>/recipes/` and `.json`; these are exact accepted recipe IDs, not guessed display names.

FD namespace `farmersdelight`:

```text
barbecue_stick
cooking/dumplings                 # output 2
cooking/fish_stew
cooking/fried_rice
cooking/onion_soup                # two onion-tag slots
cooking/ratatouille
cooking/stuffed_pumpkin_block
grilled_salmon
hamburger
mutton_wrap
roast_chicken_block
shepherds_pie_block               # two onion-tag slots
steak_and_potatoes
```

Ube namespace `ubesdelight`:

```text
farmersdelight/cooking/arroz_caldo_from_cooking_pot
farmersdelight/cooking/bulalo_from_cooking_pot
farmersdelight/cooking/mechado_from_cooking_pot
farmersdelight/cooking/sinangag_from_cooking_pot
farmersdelight/cooking/sisig_from_cooking_pot
farmersdelight/cooking/tocino_from_cooking_pot
minecraft/crafting/kinilaw
minecraft/crafting/kinilaw_extra
minecraft/crafting/cookie_ginger             # guaranteed output 8
baking_mat/cookie_ginger_from_baking_mat     # guaranteed 8, optional 4 at chance .25
```

No garlic/ginger/onion literal references were found in live KubeJS server/startup script contents. The relevant pack script is instead the generic seed policy described below. This is a targeted FD/Ube/Bumblezone inventory, not a claim that every optional third-party mod serializer or JAR has been audited.

### Exact-ID processing/storage routes: retain or shadow deliberately

Ube accepted IDs:

```text
farmersdelight/cutting/garlic                         # whole -> 2 garlic_chop
farmersdelight/cutting/ginger                         # whole -> 2 ginger_chop
farmersdelight/cutting/compat/ginger_snowyspirit_compat # optional snowyspirit:ginger -> 2 ginger_chop
create/mixing/chopped_garlic_from_mixing              # whole -> 2 garlic_chop
create/mixing/chopped_ginger_from_mixing              # whole -> 2 ginger_chop
minecraft/crafting/garlic_from_garlic_chop             # 2 chops -> 1 whole
minecraft/crafting/ginger_from_ginger_chop             # 2 chops -> 1 whole
minecraft/decorations/garlic_crate                    # 9 whole -> crate
minecraft/decorations/ginger_crate                    # 9 whole -> crate
minecraft/crafting/garlic_from_garlic_crate            # crate -> 9 whole
minecraft/crafting/ginger_from_ginger_crate            # crate -> 9 whole
farmersdelight/cutting/garlic_from_wild_garlic_from_cutting
farmersdelight/cutting/ginger_from_wild_ginger_from_cutting
create/milling/wild_garlic                            # one garlic plus pink dye
create/milling/wild_ginger                            # one ginger plus chance brown dye
botanypots/crops/garlic                               # mod-loaded conditional, 1200 ticks
botanypots/crops/ginger                               # mod-loaded conditional, 1200 ticks
```

FD accepted IDs:

```text
onion_crate                                         # 9 old onions -> crate
onion                                               # crate -> 9 old onions
cutting/wild_onions                                 # one onion, two magenta dye, chance lime dye
integration/create/milling/wild_onions               # DYES ONLY: do not invent onion output!
integration/immersiveengineering/cloche/onion        # conditional legacy cultivation
integration/immersiveengineering/crusher/wild_onions # dyes, not onion conversion
```

Keep old storage/cutting paths for old inventories; newmod provides canonical cutting separately. If requiring canonical outputs from these exact old wild-processing or crate-unpacking routes, shadow only their original resource IDs, preserve original yield/chances/tool/conditions, and include canonical crate packing/unpacking reciprocity. Do not rewrite all outputs to canonical then leave their reverse inputs at unrelated ratios. Optional automation-crop recipes need a separate physical/seasonal-policy decision: blindly enabling a Botany Pots/cloche canonical substitute would bypass approved cultivation. No such substitute is proposed as automatically accepted. Do not anchor optional `snowyspirit:ginger` as equivalent without independently qualifying that provider.

## 6. Loot, village farms, trades and advancements

### New acquisition without breaking old saves

Keep accepted FD/Ube registered blocks and old crop loot. Established old crops must remain harvestable and convertible; do not replace blocks on chunk load. A later policy may make NEW placement canonical, but preserve old placed state/age, containers and lineage data until harvested normally.

Exact FD loot tables with onion references:

```text
data/farmersdelight/loot_tables/blocks/{onions,onion_crate,wild_onions}.json
data/farmersdelight/loot_tables/chests/fd_pillager_outpost.json
data/farmersdelight/loot_tables/chests/fd_shipwreck_supply.json
data/farmersdelight/loot_tables/chests/fd_village_plains_house.json
data/farmersdelight/loot_tables/chests/fd_village_snowy_house.json
```

FD GLM IDs `farmersdelight:add_onion_to_illagers` and `farmersdelight:add_onion_to_zombies` use serializer `farmersdelight:add_item`, output `farmersdelight:onion`, killed-by-player + chance `.02` / looting multiplier `.01`. Both remain in the pack-owned `kubejs/data/forge/loot_modifiers/global_loot_modifiers.json`. If canonicalizing fresh mob drops, add two NEW shadow files under `kubejs/data/farmersdelight/loot_modifiers/` changing only `item`; **do not edit or regenerate the shared GLM list**.

Exact Ube loot tables: `blocks/{garlic_crop,ginger_crop,garlic_crate,ginger_crate,wild_garlic,wild_ginger,potted_garlic,potted_ginger}.json`, plus `chests/ud_village_plains_house.json`, all under `data/ubesdelight/loot_tables/`. Wild plants have shears/produce branches; potted tables return pot plus old wild item. Preserve old decorative items and crops. Fresh chest output can be canonicalized by narrow same-ID shadows, preserving all unrelated pools/weights/functions. Disabling generation does not make these saved items invalid.

Pack `config/farmersdelight-common.toml` enables `generateFDChestLoot`, `generateFDCropsOnVillageFarms`, `enableFarmerFDTrades`, `enableWanderingTraderFDTrades`. Therefore disabling wild onion generation is **not** sufficient to eliminate every fresh old-onion route. Village farm replacement is code-owned; retaining old blocks plus conversion is the least invasive save-safe policy. Strict canonical-only NEW village crops would need a separately qualified targeted village placement hook, not a global FD crop-generation toggle.

### Trades (actual pinned bytecode, not JSON assumptions)

FD `vectorwing.farmersdelight.common.event.VillagerEvents` and Ube `com.chefmooon.ubesdelight.common.event.forge.VillagerEventsImpl` hardcode their item registrations:

- Farmer level 1 buys **26** onion / garlic / ginger for one emerald, max uses16, XP2, price multiplier .05.
- Wandering trader sells **one** corresponding old crop for one emerald, max uses1, XP12, multiplier .05.
- Ube trade methods are gated by `farmersBuyUDCrops()` and `wanderingTraderSellsUDItems()`; do not disable these entire categories (other Ube crops must remain).
- Bumblezone `SeedTradeBlocker` filters offers whose RESULT matches a fixed cultivar seed outside its origin dimension. It does not turn old food inputs into canonical ones and is not a general crop-trade redirect.

Minimal future script `kubejs/server_scripts/compat/better_spicy_farmers_legacy_crops.js` can register precise replacement offers using the pack's verified trade API, or bounded code can wrap only these three offers. Preserve prices/uses/XP/demand/special prices on existing saved offers. A conversion back to old wholes avoids purchase failures but is not evidence fresh output was canonicalized. Existing villagers need explicit runtime coverage; recipe/tag changes cannot rewrite their saved offers.

### Advancements

Keep advancement IDs so completed progress survives. Exact main IDs: `farmersdelight:main/get_fd_seed`, `farmersdelight:main/plant_all_crops`, `ubesdelight:main/get_ud_seed`, `ubesdelight:main/plant_all_crops`. Ube planting criteria require old `garlic_crop` / `ginger_crop`; simply acquiring/planting canonical items will not satisfy those criteria. Add OR alternatives (same named requirement satisfied by old OR canonical criterion), not an AND requiring both plants. Preserve every unrelated crop criterion and experience reward.

Recipe-book unlock advancements: FD `recipes/building_blocks/onion_crate`, `recipes/food/onion`, cooking `dumplings`, `fish_stew`, `fried_rice`, `onion_soup`, `ratatouille`, `vegetable_soup`, and `recipes/food/barbecue_stick`; Ube `recipes/decorations/{garlic_crate,ginger_crate}`, `recipes/food/minecraft/crafting/{cookie_ginger,garlic_from_garlic_chop,ginger_from_ginger_chop,garlic_from_garlic_crate,ginger_from_ginger_crate,kinilaw,kinilaw_extra}`, plus matching `recipes/food/farmersdelight/cooking/*` entries above. Several inputs are already tag-based; leave those criteria alone. Where an exact old crop criterion obstructs canonical-only discovery, shadow just that advancement, preserve reward recipe IDs, and extend its item alternatives. Keep meal-consumption goals (`main/master_chef`, Ube `main/ud_master`) and original meal IDs unchanged.

## 7. Bumblezone: exact migration boundary and wild-onion path

Accepted catalog entries (their three definitions also match current source):

| Cultivar ID | Registered seed | Legacy block | Legacy produce |
|---|---|---|---|
| `farmers_delight_onion` | `better_bumblezone_crops:farmersdelight_onion_seeds` | `farmersdelight:onions` | `farmersdelight:onion` |
| `garlic` | `better_bumblezone_crops:ubesdelight_garlic_seeds` | `ubesdelight:garlic_crop` | `ubesdelight:garlic` |
| `ginger` | `better_bumblezone_crops:ubesdelight_ginger_seeds` | `ubesdelight:ginger_crop` | `ubesdelight:ginger` |

All three are `annual`, `max-age`, adapter `farmland`, anchor `root`, origin `the_bumblezone:the_bumblezone`. Accepted `CultivarCatalog.load()` literally calls `Class.getResourceAsStream("/defaults/cultivars.json")`. A datapack file at `data/better_bumblezone_crops/defaults/cultivars.json` would not override it. Accepted `CultivarSeedItem` stores final plant ResourceLocation, calls legacy default state / `canSurvive`, places with native `setBlock`, and records cultivar planting. It does not know new cultivation eligibility. `LivingPollenNurseryBlockEntity` persists string `Seed`; retain those IDs for old nursery NBT/inventories. `CultivarPlantings` tracks cultivar identity/lineage, and harvest/loot boundaries resolve the old plant catalog; changing the entire catalog in place risks invalidating old planted state.

**Minimal proposal:** leave fixed catalog + saved old crops intact; add a narrowly optional, independently qualified adapter for direct use of precisely these three seeds when newmod is present. Route to canonical cultivation placement/eligibility and consume exactly one successful propagule, never manually set a fully grown crop or mint extra produce. Canonical target propagules are `C:onion_seeds`, `C:garlic_clove`, `C:ginger`; exact native block IDs must be taken from current cultivation registration, not guessed. Preserve old seed registration, unrelated items/NBT, success/failure/creative semantics, protection events and machine/FakePlayer paths. Prefer a small owner-source compatibility hook at the seed operation or an explicitly guarded newmod mixin; a real-player-only RightClickBlock event is not proof machine placement is fixed. No hard dependency cycle or silent broad Bumblezone provider rollout. Alternative explicit seed-conversion recipes provide a manual migration path but **do not** satisfy direct legacy planting equivalence alone.

Pack `kubejs/server_scripts/progression/21_better_bumblezone_crops.js` removes every recipe output matching `#better_bumblezone_crops:seeds`. Do not add canonical propagules to that tag: it would remove their intended manual propagation/conversion recipes. Retain old seed tags for old content; direct-placement adapter avoids changing unrelated nursery economy. If adding legacy-seed conversion recipes, verify ordering and final reload state against this removal rule. Newmod source currently does not add its canonical propagules to the Bumblezone seed tag.

### Wild onion: accepted bytes versus current source

- **Accepted Build 1:** FD wild-onion biome modifier disabled; FD `cutting/wild_onions` yields old onion; FD Create milling yields dye only. Accepted Bumblezone `CultivarHarvestBoundary.begin` has a two-entry switch for `wild_carrots` / `wild_potatoes` and no onion branch. Its public `WildVegetableDropEvent` exists, but that does **not** mean wild onion emits it. Accepted GLM lacks the newer finite-wild allowlist.
- **Current source only:** `WildCropForage.PRODUCE` maps `farmersdelight:wild_onions` → `farmersdelight:onion`. Its GLM drops everything except the mapped produce, harvest boundary requires actual matching spawned produce, edible planting is blocked, and optional FD wild-crop mixins suppress bonemeal. Replacing only the wild-onion loot output with `C:onion` under this newer implementation would remove the canonical item and fail the exact spawn match. Keep old onion then explicit conversion, OR update both allowlist and event matching in the narrowly qualified owner adapter.
- Do not claim a source-only seven-crop policy was accepted with the old two-crop event provider. Do not upgrade unrelated flower/nursery ecology from today's 119-entry source as a side effect of this crop migration. Root must pin whichever exact provider pair it qualifies.

## 8. Root Spice graph policy for the pack overlay

- Anchor canonical whole roots AND the five declared legacy equivalents regardless of reversible conversion recipes; conservative graph cycles must not erase the roots.
- Prepared legacy chops are `.5` whole equivalents; canonical garlic cloves `.25`. Never infer one unit of generic `forge:crops/garlic` as one bulb when an alternative is a chopped half. Minimum across ingredient alternatives is the safe lower bound, then minimum across complete recipe routes, divided by guaranteed output count.
- FD onion soup has two onion slots; Ube cookie recipe guarantees eight cookies. Baking mat's extra chance result must not create potency or be counted as guaranteed output. Unsupported serializer diagnostics are preferable to fabricating a precise batch.
- Crate pack/unpack is 9:1, not a new anchor of arbitrary potency. Byproducts/dyes are not spice. FD wild-onion Create milling must stay nonspicy dye processing.
- Plain alternatives imply zero unconditional inferred Spice; unanchored cycles stay zero. Conversion cycles cannot increase units. Do not globally force every garlic-named dish/tag spicy or override existing Diet groups.
- Reload/cache behavior must reflect final KubeJS recipes and datapack tags. Preserve other Diet nutrients and exact applied sauce independently; migration aliases must not double-count an ingredient and its inferred recipe provenance.

## 9. Minimal future pack-owned change set (NOT performed)

1. Two NEW `forge:none` Ube biome-modifier shadows (§4), leave existing FD onion shadow untouched.
2. ONE NEW script `kubejs/server_scripts/compat/better_spicy_farmers_legacy_crops.js` for precise lossless migration recipes and, only after confirming available APIs, three exact crop trade replacements. Use explicit stable `kubejs:spicy_compat/...` IDs. No broad `replaceInput`/`replaceOutput` across all recipes.
3. Only if strict fresh loot canonicalization is required: two new FD GLM same-ID shadows and selected FD/Ube chest same-ID shadows (§6). Keep old crop/decorative loot initially; use conversions. Do not edit shared global GLM list.
4. Selected same-ID advancement shadows to accept old OR canonical acquisition/planting (§6). Preserve unrelated progress/rewards.
5. Optional pack-owned biome-tag additions under `kubejs/data/better_spicy_farmers/tags/worldgen/biome/...`, using the newmod's actual tag IDs and explicit modded biome mappings. Do not invent growth locks.
6. Separately qualified bounded legacy-seed placement hook (§7); pack JSON cannot replace that code. Existing provider manifest/index/pack files are already dirty and remain root-owned. No activation until all required qualifications pass.

Not needed merely for compatibility: removing old registrations, removing old food from `solcarrot-server.toml`, deleting crate RBP definitions, replacing every tag-based dish recipe, broad FD/Ube config disables, regenerating all tags/loot, or upgrading all Bumblezone code.

## 10. Baseline status and hashes (do not overwrite user work)

Initial newmod status: all existing root/build/source/docs/assets files untracked (`??`), including `AGENTS.md`, `IMPLEMENTATION.md`, `src/`, `docs/`. This audit owns only the previously absent path of this document. Pack initial status had many preexisting modified/deleted/untracked files; a later 22:11 UTC raw `git status --short` snapshot had **113 entries**, SHA-256 of exact stdout `4b1f1021fffb72f00b6f49697c75a9d6f23816d8878a447e7cb0a2bcd7751e68`. This is an observation, not a lock or a clean-checkout claim. Siblings may legitimately continue work.

The following scoped files were tracked and clean unless marked `M`; SHA-256 freshly computed at 22:11 UTC, paths relative to `/home/dev/better-content-modpack`:

```text
a75d5d611e58e3c80bbf0244f82a8a8351c4e8c4aa0f3a1c56da5343aa6d5ae5  kubejs/data/farmersdelight/forge/biome_modifier/wild_onions.json
4c1f18a8568b1690eecdf6851a820739b7f6d3b80ff8255141932bf026555e23  kubejs/data/forge/loot_modifiers/global_loot_modifiers.json
139db9d5d2a3bbf2f43568f0d78792c0cca2ecbaf0fd0600166b8d57d6955f1f  kubejs/server_scripts/progression/21_better_bumblezone_crops.js
cac2c292ada7a9b42290362b2761bb438034f5d9999334e1fc20ff4d9a62fc01  kubejs/server_scripts/progression/food_eras.js
c72cb93eddae85d5b7ddeee00cabd06c6707f9d3ec863d278ff587932dfc51bb  kubejs/config/crafting_policy.json  [M]
a05079b5dbd8e2b989a348eb3fb341da5b98a23e1a9f22c86cba866bd646267e  config/farmersdelight-common.toml
4a0fb76b2a633d62fc934658c62dff84aa1a1a61b6511e1276dfaf49ea352fa8  defaultconfigs/solcarrot-server.toml
8bb402bf4bce5370c8d96cd50e03a969551c72c4f0af91c379f44cb99738f7af  config/rbp/block_definitions/generated_modded_wood.toml
272a99b58743eb21ffd8071e75a1e32d2e8e635c4af99541bbba31c42e84175e  gradle/active-custom-mods.json  [M]
5093815f86cd7e555bc6a8100e461ca465caeb727c89a2f17065bba0b9958221  index.toml  [M]
fe6424e9d06f89ad10e54b821195affaaf138b3df8412961d692846ea84d6edf  pack.toml  [M]
21ba13b128e773c2b603af4f9142975a6059affb5b2241c9db69943c3e7aabf6  mods/farmers-delight.pw.toml
5e480331ef0c5b30daaebfb73500f6f31be7f95579442b8834fc3a70c31bc439  mods/ubes-delight.pw.toml
9f04a98aa7f28cb010dbd67ad63f0c9e045e375ddf354d4b5d8ea4434bed5d5b  mods/better-bumblezone-crops-0.1.0.jar
```

The seed-removal script, global GLM list and FD common config were also read from accepted archive and matched these current bytes exactly. The FD wild-onion override was directly inspected in both locations. No claim that all other current pack files equal Build 1.

Current Bumblezone checkout had preexisting `M .gitignore`, `M build.gradle.kts`, `?? docs/`, `?? gradle/nursery-regression.gradle`, `?? src/nurseryGameTest/`. Inspected production files below were tracked and clean, **but that does not imply byte equivalence to the accepted JAR**. Paths abbreviated relative to its `src/main/java/com/bettercontent/betterbumblezonecrops/` except the JSON:

```text
983ba5aa90b2278aa7ba0d72a5d3e03fdf78d5ba59b1ea08305905f1b3452a75  src/main/resources/defaults/cultivars.json
f1e0def3f7f43174a381c9a1ab4855d79b2f42660a090600ebfecda293f5cd2e  CultivarCatalog.java
1f9f1353bc9990b3d527ca76ee125ba03fbcc542b7617f8662521cce62b2398f  CultivarSeedItem.java
59fd9b292633a5f4d16267a4a0eed21f3bbd6185c1a576ec2a4ab4a8a637cd32  WildCropForage.java
9e35a321d7ff8359ebba085e65d974604a36999ceb91a535af4bd51dbdd69da6  CultivarLootModifier.java
1c6911aea763cc30a333920043569327233105f28706bec5cdf20c82633b951f  EdiblePlantingBlocker.java
849c81fad27f314ada24e713e0e1e5c2b6d525679059d9f16f5cd2ae40ede370  CultivarHarvestBoundary.java
```

## 11. Required follow-up qualification, not completed here

- Pure final-data tests: all five aliases/conversions, halves/cloves/crates, reversible graph anchors, conservative tag alternatives/output counts, unsupported serializers, no seed-policy removal of canonical manual propagation, only intended override paths.
- Exact-provider native tests: old inventories/crates/potted plants/placed crops/nursery Seed NBT/lineage survive save+restart; direct three-seed use and ordinary/machine/FakePlayer placement obey canonical eligibility; failed use consumes nothing; no broad ecology change.
- Loot/trade/advancement tests: existing + fresh villager offers, mob/chest results, old and canonical advancement branches, old wild onion actual drops/event semantics under the **chosen exact** Bumblezone provider, no lost drops from source-only allowlists.
- New-chunk-only generation: FD onion stays suppressed, only Ube wild garlic/ginger removed, canonical ecology appears via legitimate features, other FD/Ube content unchanged; transplant/SS greenhouse behavior proves no biome/dimension growth lock.
- Root-owned full-pair physiology/newmod qualification and representative real-client inspection remain required; this document supplies a migration inventory, not compatibility acceptance or permission to activate providers.

Final read-only check at 22:17:36 UTC: all **14 recorded scoped pack hashes unchanged**; both proposed Ube override files still absent; raw pack `git status --short` SHA remained `4b1f1021fffb72f00b6f49697c75a9d6f23816d8878a447e7cb0a2bcd7751e68`. Newmod `git diff --check` passed (tracked-file check, not runtime qualification). The new audit directory alone is untracked under the assigned path. No test suite, native launch or compatibility acceptance is claimed.
