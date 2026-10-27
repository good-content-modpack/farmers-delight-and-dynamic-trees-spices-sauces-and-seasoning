# Native cinnamon and clove module — qualification notes

Status: authored source/resources, NOT native/visual accepted. Root-granted ONE bounded direct javac17 source API check PASSED on 2026-10-26 21:04 UTC for seven tree production classes + six actual cultivation classes + the then-five-test native tree fixture. Evidence `/home/dev/.tmp/spicy-trees-javac-20261026T210441Z/`: exit0, unchanged443 PRE/POST source/dependency hashes, actual cached MC47.4.13/MavenDTmapped/SSmapped and real dependency JARs, no stubs. A separately root-granted ONE second bounded direct javac17 check PASSED at 21:22 UTC covering CURRENT seven tree production classes (including leaf registration and native mature-fruit shedding fixes), six actual cultivation classes and all eight native test methods. Evidence `/home/dev/.tmp/spicy-trees-javac-second-20261026T212243Z/`: exit0, unchanged443 PRE/POST source/dependency hashes, same429 actual cached dependency JARs; only ResourceLocation deprecation warning. This is cached API compilation, NOT exact CF/47.4.22 qualification or gameplay execution. Tree source is frozen for root integration. No Gradle or Minecraft execution by this module agent. Root controls exact CF artifact mapping, assembly and native qualification.

## Integration

- Root calls `TreeContent.register(IEventBus)` once in mod construction. It sets up DT's `RegistryHandler`, registers custom Species/Fruit types on the mod bus and ordinary primitive source/product blocks. DT loads `trees/better_spicy_farmers/**` and generates native branches, dynamic leaves, seeds and dynamic saplings.
- `CinnamonSpecies` extends native `Species`; `SpiceTreeSpecies` retains native growth signals, root fertility, disease, rot, felling volume, falling animation, seed planting and sapling transition. No static tree structure, custom felling replacement or repeated-log-stripping reward.
- Cinnamon's living rooted DT trunk, radius >=3, admits at most four adjacent basal shoots. Each actual post-growth callback may replace one empty side position. Shoots grow age0..3 using bounded random ticks and season/physical eligibility. Cutting one mature shoot with shears REMOVES it, yields two canonical bark, and leaves trunk/root unchanged; replacement must be newly grown. Destroying the stool prevents shoot survival/regrowth.
- `CloveFruit` uses DT's actual fruit feature and canopy attachments. age0 forming; age1 unopened buds =>2 canonical cloves; age2 flowers => no spice; age3 fruit =>1 native DT clove seed. The choice consumes the fruit site. At ripe age normal eligible ticks delegate to native `tickMature`, preserving native fruit shedding/seed-item natural propagation; out of season pauses instead. Normal clove leaf/voluntary seed tables omit seed drops so the bud-vs-propagation choice matters. No cloned leaf/block fake tree.
- Native root/seed/felling semantics remain DT's. Primitive log blocks are volume-proportional wood products and primitive leaves are native appearance sources, not worldgen static trees.
- Root merges own `tree_logs`, `tree_leaves`, `tree_saplings` tags into vanilla tool/leaf/wood tags; this module provides module tags rather than racing shared files.
- Root identified actual-pack IW/Moonlight generated leaf-pile loot risks. Both primitive and native dynamic leaf blocks now receive distinct real BlockItems at their own registry IDs (`*_primitive_leaves`, `*_leaves`). Native shearing returns registered primitive leaf items; silk/shears loot tables return one primitive leaf and exclude seed/stick pools. Placed primitive leaves do not fabricate propagation seeds. Item models accompany all four leaf items.

## Suppliers and optional season integration

Cultivation owns canonical `CultivationContent.item("cinnamon_bark")` / `item("cloves")` returning `Item`, resolved ONLY during harvest. Cultivation also owns `SeasonalGrowth.fertile(Level,BlockPos,String)` and optional native SS loading. Our species/shoot/fruit gates and bonemeal use it. Native DT seasonal growth/fruit factors delegate to this gate rather than separately overriding greenhouse exceptions. Native FruitBlock's destructive out-of-season path is not called: our fruit pauses without deleting established buds/flowers. Tree-only season/infertility tags are referenced by cultivation's shared SS tags.

## Data and provenance

Native DT JSON loader keys and addon registration were inspected from actual pack CF1.4.10 JAR (root exact baseline `20261026T130136Z-2932883`). Cached Maven mapped DT was inspected only as an API aid and is NOT claimed to be byte-identical to that CF artifact. Root owns dependency pin qualification.

JoCode topology templates are the first sixteen radius2 native oak codes from that pinned DT JAR, reused as a broadleaf silhouette with custom species/families/materials and actual native generation. This is not a prebuilt static structure. Datapack biome tags default cinnamon to jungle/bamboo jungle and clove to mangrove swamp, using low-weight native species selectors. `Species.generate` additionally rejects non-Overworld worldgen. No retrogen or forced chunk load.

A first bulk resource creation command intentionally refused to overwrite cultivation's existing shared `sereneseasons:.../spring_crops` at an assertion, after creating owned tree resources. That failure is preserved in the agent transcript; no shared SS file was written. Remaining resources were created under own `tree_*` tags after the cultivation owner confirmed the shared optional references.

## Authored native behavioral tests

Nonshipping `src/nativeFixture/java/.../tree/TreeNativeGameTests.java` has eight tests using registered native types, explicit small rooted DT branch/canopy setup, real block interactions and item entities:

1. Cinnamon mature cut consumes shoot, yields exactly2 bark, preserves root/trunk and stale callback cannot pay twice.
2. Static log cannot support a fake renewable cinnamon stool; actual rooted DT branch can; removed trunk cannot.
3. Clove unopened buds yield2 spice and no seed.
4. Open flowers yield no spice and remain for later maturation.
5. Ripe fruit yields native planting seed and no spice.

6. Both trees have registered dynamic/primitive leaf items at valid IW-derived IDs, native onSheared returns one primitive leaf, and actual native silk-touch loot returns exactly one primitive leaf with no seed contamination.

7. A genuine Forge `FakePlayerFactory.getMinecraft` drives `ServerPlayerGameMode.useItemOn` twice and obtains only one shoot harvest.
8. An unsupported shoot rejects bonemeal, cannot mature through direct bonemeal callback, and its random tick removes it without producing bark.

All eight tests are UNRUN. The complete eight-test version and current leaf registration/mature-fruit source compiled successfully in the second separately granted bounded API check. Exact CF/47.4.22 native execution and gameplay acceptance remain pending root qualification. Their explicit tree setup is not claimed as natural growth/generation evidence. Root supplies nonshipping `empty.nbt` >=9x7x9. Further required gates remain: actual seed->sapling->tree normal growth/felling, seasonal/greenhouse/underground tests with exact SS, bonemeal and fakeplayer paths, shoot regrowth over normal ticks, native worldgen in fresh loaded chunks, save/reload and real-client rendering/interaction.

Textures were requested from the dedicated art owner through root. Required gpt-6.1-sol currently unavailable (root reported actual HTTP400 model_not_found); no alternate or placeholder texture generation performed here. Models deliberately reference intended texture names. Visual acceptance blocked.
