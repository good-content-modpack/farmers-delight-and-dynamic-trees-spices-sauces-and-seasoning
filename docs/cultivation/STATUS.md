# Cultivation module source handoff — 2026-10-26 21:11 UTC

## Scope and integration

Cultivation owns six Java production sources under `src/main/java/com/bettercontent/betterspicyfarmers/cultivation/`, its own tests/native fixtures, herb/shrub resources and all canonical ingredient item registration. No tree, root build/main, shared catalog, physiology, pack or texture pixels edited.

- `CultivationContent.register(IEventBus)` registers separate deferred BLOCKS/ITEMS/FEATURES registers. No RegistryObject.get occurs during static registration.
- `CultivationContent.item(String)` returns registered **Item**, not Supplier. Unknown ID throws. Resolve inside runtime callbacks / lazy recipe suppliers, never eager static initializers.
- `CultivationContent.block(String)` returns registered **Block**. Plant paths are `<plant>_plant`.
- `SeasonalGrowth.fertile(Level, BlockPos, String)` accepts local or qualified block ID. Tree module shares this helper; physical requirements remain caller-owned.
- Canonical IDs exactly match IMPLEMENTATION, including cinnamon_bark and cloves. Tree module supplies those harvests, not duplicate items.
- Shared SS tags reference optional disjoint `better_spicy_farmers:tree_<season>_crops` blocks/items tags and tree_unbreakable_infertile_crops, owned by tree agent.
- Root merges the cultivation language fragment. Art manifest: `src/main/resources/better_spicy_farmers/cultivation-textures.json` (72 block stage textures, 39 items, 16x16).

## Actual authored mechanics

| Plant | Distinct behavior |
|---|---|
| Chilli | Warm and bright, green pick at stages5–6, ripe stage7; reset3; seeds obtained by consuming ripe chilli only |
| Black pepper | Warm/wet beside logs/leaves/fence/scaffold; grows supported vine up to3 blocks; only upper vine produces spikes; spikes->berries->campfire-dried canonical pepper; berries consumed for planting |
| Wasabi | Cool/shade/water; slow12 tick odds; one interim leaf harvest tracked in blockstate; mature root uprooted with one offset |
| Horseradish | Cool/bright; mature root uprooted with one replanting crown, never spreads |
| Mustard | Bright/temperate; one interim leaf harvest OR wait for seed pods; crush then wet seeds |
| Ginger | Warm/damp/partial shade; one adjacent free-soil capacity required; partial harvest resets3, sneak fully uproots3 rhizomes; no global scan or forced spread |
| Garlic | Bright/temperate; planted cloves consumed; harvested bulb must cure1200t on campfire; one cured bulb divides into4 planting cloves |
| Onion | Bright/temperate; sneak at5–6 uproots bulb, waiting to7 bolts and yields3 seeds instead |
| Sichuan pepper | Custom woody stem/thorn crown model; bright/temperate; thorns damage moving entities; reusable shrub harvest resets3; husking fruit gives spice plus one native crafting-remainder seed |

Physical eligibility is shared by natural ticks, all three bonemeal hooks and direct automation. Season eligibility is additionally shared by these growth paths. Harvest mutates current world state before spawning outputs and rejects stale states; unchanged/stale repeated harvest cannot duplicate. Established plants remain intact when ineligible. Mature break/automation loot uses matching crop families; young breaks return propagation investment. Pepper loot also checks productive upper-vine position.

Spring/Autumn only: wasabi, mustard, garlic. Other six Spring–Autumn. No winter crop tag. No biome-ID growth lock. Wild features use twelve bounded local placement attempts, loaded-chunk checks, physical checks, Overworld dimension check and data-driven biome tags; only new-chunk decoration installs default patches. Optional `additional_wild_<plant>` biome tags are extension points for pack-owned biome mappings, not growth hardlocks.

All eleven prepared forms have exactly two outputs per canonical root (half root equivalent each), through manual preparation, FD cutting and optional Create processes. Manual recipes require a reusable128-use mortar/grater/knife with native damaged crafting remainder, so garlic/chilli propagation recipes do not compete with preparation for identical single-root inputs. FD/Create do not require these manual tools. Wet mustard uses a water bucket with vanilla empty-bucket remainder. No pixel placeholders authored.

## Serene Seasons API evidence

Actual pinned pack SereneSeasons9.1.0.2 JAR SHA and full `javap -private -c` receipt:
`/home/dev/.tmp/spicy-cultivation-ss-api-20261026T210536Z/`.

`ModFertility.isCropFertile` already implements:
- Bytecode17–39: y below native configured undergroundFertilityLevel and no sky visibility returns fertile before seasonal/biome restrictions.
- Bytecode55–91: seasonalCrops disabled, blacklisted biome, or non-whitelisted dimension returns fertile.
- Native seasonal crop tags, tropical and biome fertility behavior.

The crop-event handler only adds a private greenhouse method: exactly16 upward blocks tested against native GREENHOUSE_GLASS tag, including intervening opaque blocks. Our isolated typed adapter calls native fertility then reproduces this bounded method with loaded-chunk guards. SS absent short-circuits adapter class loading and applies physical eligibility only. unbreakable_infertile_crops prevents SS destructive configuration from killing established crops; own gate always pauses rather than randomly advancing out of season.

## Actual checks (not native acceptance)

Fresh source/artifact hashes, logs and actual compiled production classes:
`/home/dev/.tmp/spicy-cultivation-final-20261026T211026Z/`.

- Direct Java17 production `PlantKind` + `HarvestPlan` policy behavior: **483 assertions PASS**. Checks every physical boundary, moisture/support/capacity toggles, all ages/leaf/uproot combinations, no unchanged-state reharvest, fruit/seed/root alternatives and propagation yields.
- Python actual-resource recipe/loot evaluation: **8 tests PASS** (0.005s), including manual recipe ambiguity rejection and manual/FD/Create yield parity, mature/young/upper-vine loot decisions, season tag decisions, model resolution and extension-tag configuration. These tests evaluate JSON behavior; they are not native codec/loading proofs.
- Direct javac17 all six actual production sources and native fixture source: **PASS**, real cached mapped Forge47.4.13/MC1.20.1 plus actual SS/library classpath. No stubs. This is an API aid, **not pinned Forge47.4.22 build acceptance**.
- Earlier receipts remain under `/home/dev/.tmp/spicy-cultivation-policy-20261026T205705Z/`, `/home/dev/.tmp/spicy-cultivation-compile/`, and tree-agent combined source compile `/home/dev/.tmp/spicy-trees-javac-20261026T210441Z/`.
- Initial git status failed because project had not yet been initialized by root; root subsequently initialized Git. No commits/push/deploy/uploads.

## Authored native fixtures — UNRUN

`src/nativeFixture/java/com/bettercontent/betterspicyfarmers/cultivation/CultivationGameTests.java` has14 tests: nine actual-MC bonemeal/harvest/repeat/stale-state tests; support, moisture and ginger capacity gates; native recipe-manager husking/garlic/manual-tool-damage/bucket remainders; actual SS winter command, bonemeal pause, greenhouse relief and underground relief. Root supplies `better_spicy_farmers:empty`16x16x16 template; tests use proper Forge holder annotation. Native seasonal fixture restores prior native subseason by command in a finally block. Its underground enclosure is in the same loaded fixture chunk below native threshold, in the disposable world only.

No Gradle/native/client invocation was performed by cultivation agent. No native/visual/pack qualification claimed. Root retains ownership of those executions.

## Remaining qualification / integration

1. Pinned47.4.22/actual CF DT+FD+SS Gradle compile and all native fixtures, with any genuine failures preserved and fixed.
2. New-chunk natural generation evidence, native loot codec/harvest/fakeplayer/planting/campfire/FD/Create qualification, actual SS optional-absent and dimension/config cases. Existing authored fixture covers representative conditions, not every acceptance permutation.
3. Canonical legacy garlic/ginger/onion conversions and planting adapters, old recipe/loot/trade/Bumblezone/nursery audit remain root/pack integration work; no claim that compatibility is already complete.
4. Required gpt-6.1-sol art generation is blocked upstream (model_not_found with ChatGPT account). Textures absent intentionally, not substituted. Actual real-client plant-stage/harvest/tooltip visuals remain mandatory and unreviewed.
5. No ready-for-distribution, full-pack acceptance, performance, healing-economy or TeleSoak claim.
