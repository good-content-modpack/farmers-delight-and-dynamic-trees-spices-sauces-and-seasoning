# Approved implementation contract — Better Spicy Farmers

User explicitly authorized implementation 2026-10-26. This is binding scope, not a discretionary feature rollout. Root coordinator /workspace-w1-pD, Herdr bettercontent w1:pD.

## Scope
Forge1.20.1/47.4.22, Java17, mod ID better_spicy_farmers, package com.bettercontent.betterspicyfarmers. Eleven crops, their preparation, 14 named real-fluid sauces, dedicated kettle, arbitrary-food seasoning, Spice replaces Earth in physiology/Diet. Source/native qualification and isolated full-pack real client+visual verification required. No saturation-healing rewrite, TeleSoak, distribution packaging/publication, unrelated upgrades, arbitrary fluid mixtures, spoilage, commits/push/uploads. Accepted Build1 frozen.

## Frozen cross-module entrypoints
Each content module provides public static register(IEventBus) called by root BetterSpicyFarmers:
- cultivation.CultivationContent.register(bus), item(String path), block(String path). Owns canonical ingredient and cultivation item/block registrations.
- sauce.SauceContent.register(bus), fluid(String sauceId), bottle(String sauceId) and kettle.KettleContent.register(bus). Sauces module owns sauce fluids/types/blocks/buckets/bottles, kettle BE/menu/screen and recipe registration.
- seasoning.SeasoningContent.register(bus) and integration.diet.DietIntegration.register() (only loaded if Diet present). Seasoning agent owns Forge events and recipe/application glue.
- runtime.SpiceRuntime.register(bus) and its own common config/events; nutrition agent owns.
Root creates api.SpiceCatalog pure Java immutable canonical potency/sauce table. API: roots(): Map<String,Double>; units(String rootId): double; sauces(): Map<String,SauceProfile>; sauce(String id): SauceProfile; SauceProfile record fields id(), ingredientEquivalents():Map<String,Double>, batchMb():int, unitsPerMb():double. IDs without namespace accepted here; unknown is rejected, not fabricated.
Seasoning agent creates api.SpiceApi with public static double resolveUnits(Player,ItemStack), public static boolean isSpicy(Player,ItemStack), and adapter-registration API. It is THE shared resolver for runtime, Diet, preview and application. Must return finite nonnegative values; cannot recursively call a decorated Diet API. Coordinate API changes with root and nutrition owner before edits.
No module edits other's source; fix integration through messages. Write language fragments to src/main/resources/better_spicy_farmers/lang-parts/<module>.json, never race on shared en_us.json. Root merges. Art owns texture pixels; other modules own model/blockstate layouts and provide exact requested texture names to art.

## Cultivation
Physical needs plus native Serene Seasons fertility, including greenhouse/underground exceptions. Out of season pauses, does not break established plants. Optional SS absent: physical checks only. No biome-ID growth locks. Default wild generation Overworld/new chunks only; data-driven biome tags with pack-owned additional biome mappings. Bounded local moisture/shade/support/space checks, random ticks/state where possible, no scans/forced loads. Bonemeal/automation obey eligibility and cannot duplicate harvest. Show ordinary growth requirements/readiness.
- chilli: warm sunny scrub/savanna, branching pickable green/ripe fruit, ripe propagation; Spring–Autumn.
- black_pepper: humid tropical woodland, supported climbing vine, productive height, spikes->berries->dry black pepper; Spring–Autumn.
- wasabi: cool shaded streambank, water adjacent/shaded slow rhizome, interim leaves, uproot yields offset; Spring/Autumn.
- horseradish: cool meadow/river, root+replanting crown, no invasive spreading; Spring–Autumn.
- mustard: open temperate meadow, young leaves vs seed pods, crush/wet seeds; Spring/Autumn.
- ginger: warm damp undergrowth, bounded rhizome clump/adjacent capacity/partial harvest; Spring–Autumn.
- garlic: sunny clearing, planted cloves/divided bulb/curing, propagation consumes harvest; Spring/Autumn.
- onion: temperate grassland, bulb vs bolting seed umbel; Spring–Autumn.
- sichuan_pepper: sunny upland/edge, custom thorny woody shrub, husks vs propagation seeds; Spring–Autumn, winter dormant.
- cinnamon: warm wet forest, DYNAMIC TREES species, harvest renewable coppice shoots for bark, live stool regrowth, never repeated unchanged-log stripping; Spring–Autumn.
- clove: tropical humid coast, DYNAMIC TREES species, unopened bud spice vs flowers/propagation fruit; Spring–Autumn.
Require FD+DT, optional SS/Create/Diet/physiology without cycles. Pinned DT must be actual pack CF1.4.10 bytes, not different same-version Maven bytes. Root controls dependencies.

## Canonical roots / Spice units
Path IDs: chilli=1, green_chilli=.5, black_pepper=.5, wasabi=.8, horseradish=.6, mustard_seeds=.5, ginger=.25, garlic=.1, onion=.05, sichuan_pepper_husks=.6, cinnamon_bark=.1, cloves=.2. Prepared forms conserve ingredient equivalents (e.g. two chopped halves !=2 whole roots). Explicit culinary profiles for leaves/seeds only; not every plant part spicy. Profiles must be server/datapack tunable and reject negative/nonfinite/invalid values. FD cutting and optional Create processes, manual required path (dry/crush/grate/husk/cure); no Create gate.

## Sauces/kettle
14 named fluid IDs: chilli_sauce, black_pepper_sauce, wasabi_sauce, horseradish_sauce, mustard_sauce, ginger_sauce, garlic_sauce, onion_sauce, sichuan_pepper_sauce, cinnamon_sauce, clove_sauce, hot_chilli_sauce, ginger_garlic_sauce, sichuan_chilli_sauce.
1000mB water ->1000mB sauce. Singles consume4 root equivalents; hot_chilli16; ginger_garlic2+2; sichuan_chilli2+2. Each fluid ID has exactly ONE fixed composition. No freeform metadata mixtures/fermentation/vinegar chain. Actual Forge fluids, flow/container handlers, 250mB bottles/buckets/tanks/pipes, Create filling/transfer. No infinite sources/merge mismatched sauce IDs. Preserve placement/pickup volume.
Kettle:6 input slots,1000mB input+output tanks,1200tick process, FD heat tags, manual fill/drain, sided item/fluid capabilities and server menu. Consume once atomically only when complete output fits; safe save/reload/unload/interruption; removal returns inventory/fluid in recoverable containers, never loses/dupes. Optional Create equivalent recipes conserve exact costs/yield/potency.

## Seasoning and inference
Manual crafting: one food unit + sauce bottle,50mB dose; return bottle with remainder. Repeated/mixed named sauces up to250mB per food unit. Create spout same rules. Keep item ID/unrelated NBT/name/nutrition/container. Owned versioned metadata only list sauceID+integer mB, never recursive food copies. Handle splitting/stacking/output yields/partial servings, reject invalid IDs/quantities. Different seasoning does not merge.
All edible items plus pack placed/multi-serving foods via explicit serving adapters: placement persistence, allocate remaining portions, clear on replacement/removal, vessel return once. Expose adapter API and test actual pack families; don't claim arbitrary unknown mods work.
Eat if hunger missing OR saturation below native cap OR positive resolved Spice units, including intrinsic spice. NO warning prompts/lethal alerts/waste warnings; ordinary numeric information only.
Conservative recipe graph: roots anchored even reversible recipes, sum equivalents/divide output yields, minimum guaranteed across ingredient alternatives AND recipes; plain route =>0 unconditional inferred Spice. Processing/byproducts/cycles cannot create potency; unanchored cycles0. Deterministic cache reload, not per tick/tooltip. Unsupported forms diagnostic, no name guesses. Applied sauce dose exact independently. Preserve all non-Spice Diet gains; integrate already-grouped foods too; avoid recursive/double awards and don't rewrite all Diet groups/exact-batch provenance.

## Physiology / HP
Eight groups, Earth slot replaced by spice, old Earth does NOT migrate to Spice. Existing players Spice0, other states intact, remove Earth temperature/guard modifiers. Intake .20 level per Spice unit,0..1, ordinary nutrient decay. Additional correct-tool mining max40%, movement/swim max20%; Nectar amplifies WITHIN final caps and retains nutrient-drain interactions. No Grain/Fruit perk unlock duplication, no extra heat meter/timed buff.
Completed serving costs4HP/unit capped8HP, even Spice already full. No costs/awards on cancelled/incomplete eating/creative/spectator. Real HP, bypass armor/shield/resistance/absorption/Booze reductions, distinct damage identity, native damage/Death's Door handling (not arbitrary setHealth), normal lethal/injury/revival handling. Suppress attacker/lifesteal/retaliation reward loops from self cost. Existing healing unchanged; no claim of completed health economy.

## Canonical pack compatibility
New garlic/ginger/onion canonical new acquisition; keep old registrations/save compatibility, lossless conversions/prepared ratios/canonical legacy planting. Audit hardcoded recipes/loot/trades/Bumblezone seeds/nurseries; bounded pack data/adapters or strictly necessary owner-source change qualified independently. Keep other FD/Ube content. No broad upgrades. Root stages active manifest/provider changes ONLY after qualification; no packaging or publishing.

## Art
Codex GPT-6-Sol, explicitly substituted by the user on 2026-10-26 after an actual gpt-6.1-sol HTTP 400 model-not-found; fresh dedicated labeled tab. Built-in image-generation engine model is not exposed; source images and prompts must be preserved. Shared style/palette/representatives before bulk. Actual generated source -> crop/alpha -> nearest-neighbor native downscale -> pixel cleanup -> model integration -> REAL Minecraft review. Normally16x16 item/block faces, explicitly larger model/GUI layouts. Preserve provenance/source images; no silent alternate model or programmatic placeholder presented as AI generation. Needed: all11 plant stages, ingredients/forms,14sauces/containers, kettle/UI,2DT bark/leaves/buds, Spice UI. No visual acceptance until actual real-client screenshots reviewed.

## Acceptance
Pure behavioral tests: potency/yields/alternatives/cycles/determinism/reload; fluid/seasoning/partial bottles/stacks/servings/metadata; migration/intake/Nectar/caps/damage fullgroup/cancellation.
Dedicated native: all11 crop mechanics+gates/SS/bonemeal, legitimate feature/naturalgen evidence, DT coppice/clove, harvest/process/fakeplayer; kettle atomic/restart/unload/break/blocked; actual Forge+Create fluid/pipe/spout paths; Diet roots/derived/alreadygrouped/ambiguous; legacy seeds/placed-food persistence/container; actual HP reductions/mitigation/DeathDoor/lethality/no rewards.
Isolated accepted-pack baseline + explicit hashed qualified overlays; real client interactions/screenshots all families/stages/trees/sauces/UI; iterate. No input-synthesized mouse. Evidence exact sources/hashes/commands/outcomes/cleanup, preserve failures. This is isolated integration, NOT exact-distribution Smoke/TeleSoak.
Complete only after required source/native + representative realclient/visuals/compat/migration gates pass, qualified targeted pack/doc updates, no fixture leakage. Explicitly report any remaining limitations; no ready/dist/TeleSoak/healing claims.
