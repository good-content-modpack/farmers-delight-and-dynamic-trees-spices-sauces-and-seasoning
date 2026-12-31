package com.goodcontent.spicesandseasoning.tree;

import com.goodcontent.spicesandseasoning.cultivation.CultivationContent;
import com.goodcontent.spicesandseasoning.cultivation.SeasonalGrowth;
import com.ferreusveritas.dynamictrees.api.TreeHelper;
import com.ferreusveritas.dynamictrees.api.TreeRegistry;
import com.ferreusveritas.dynamictrees.block.DynamicSaplingBlock;
import com.ferreusveritas.dynamictrees.block.rooty.RootyBlock;
import com.ferreusveritas.dynamictrees.tree.species.Species;
import com.ferreusveritas.dynamictrees.worldgen.DTFeatures;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Nonshipping, public native-API fixture support. No growth callback, crop state or RNG-rule injection. */
final class TreeEcologyNativeSupport {
    static final int SIZE = 64;
    // GameTest advances ticks faster than native chunk-light work can settle.
    // Never relax the actual opaque-root/lit-trunk observation below.
    private static final int ROOT_LIGHT_DEADLINE = 400;
    // Native GameTest origin is Y=-60 in a normal terrain world, not the natural surface.
    // The old deck at world Y=100 could be buried below terrain at Y=164.
    // Own the full clearance in tree_ecology.nbt and retain the 32-high habitat.
    static final int DECK_Y = 320;
    static final int TEMPLATE_HEIGHT = DECK_Y + 32;
    static final BlockPos SOIL = new BlockPos(32, DECK_Y + 2, 32);
    static final BlockPos TRUNK = SOIL.above();
    // SS scans the root's column inclusively through +16; DT requires energy-height clearance.
    static final int GREENHOUSE_Y = SOIL.getY() + 16;
    private TreeEcologyNativeSupport() {}
    static Species species(String id) { return TreeRegistry.findSpecies(TreeContent.id(id)); }
    static void note(String message) { LogUtils.getLogger().info("[SPICY_TREE_ECOLOGY] {}", message); }

    static void afterHabitat(GameTestHelper h, String biome, boolean entirePlot, boolean greenhouse, Runnable body) {
        habitat(h, biome, entirePlot, greenhouse);
        // Observe actual normal engine progress, never set/override light or global time/rules.
        long start = h.getTick();
        h.runAfterDelay(20, () -> awaitNativeLight(h, entirePlot, greenhouse, body, start));
    }
    private static void awaitNativeLight(GameTestHelper h, boolean entirePlot, boolean greenhouse, Runnable body, long start) {
        var level = h.getLevel();
        var sites = entirePlot ? List.of(TRUNK, new BlockPos(8, DECK_Y + 3, 8)) : List.of(TRUNK);
        boolean ready = true;
        StringBuilder observed = new StringBuilder();
        for (var relative : sites) {
            var pos = h.absolutePos(relative);
            int raw = level.getRawBrightness(pos, 0);
            int sky = level.getBrightness(net.minecraft.world.level.LightLayer.SKY, pos);
            int block = level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, pos);
            boolean visible = level.canSeeSky(pos);
            ready &= level.hasChunkAt(pos) && visible && sky >= 8 && raw >= 8;
            observed.append(" site=").append(pos).append(" biome=").append(level.getBiome(pos).unwrapKey())
                    .append(" loaded=").append(level.hasChunkAt(pos)).append(" canSeeSky=").append(visible)
                    .append(" sky=").append(sky).append(" block=").append(block).append(" raw=").append(raw)
                    .append(" surfaceY=").append(level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, pos.getX(), pos.getZ()));
        }
        long elapsed = h.getTick() - start;
        String diagnostic = "origin=" + h.absolutePos(BlockPos.ZERO) + " deckOffset=" + DECK_Y + " elapsedTicks=" + elapsed
                + " gameTime=" + level.getGameTime() + " dayTime=" + level.getDayTime() + observed;
        if (!ready && elapsed < 100) {
            if (elapsed % 20 == 0) note("HABITAT_LIGHT_WAIT " + diagnostic);
            h.runAfterDelay(1, () -> awaitNativeLight(h, entirePlot, greenhouse, body, start));
            return;
        }
        note("HABITAT_LIGHT_OBSERVATION ready=" + ready + " " + diagnostic);
        h.assertTrue(ready, "Ecology actual open-air light unavailable within 100 native ticks: " + diagnostic);
        for (var relative : sites) h.assertTrue(SpiceTreeSpecies.physical(level, h.absolutePos(relative)),
                "Ecology physical warm/wet/light gate failed after observed native sky readiness: " + diagnostic);
        if (greenhouse) h.assertTrue(SeasonalGrowth.fertile(level, h.absolutePos(TRUNK), "cinnamon_sapling"), "Native greenhouse eligibility unavailable");
        body.run();
    }
    private static void habitat(GameTestHelper h, String biome, boolean entirePlot, boolean greenhouse) {
        ServerLevel level = h.getLevel();
        BlockPos min = h.absolutePos(BlockPos.ZERO), max = h.absolutePos(new BlockPos(63, TEMPLATE_HEIGHT - 1, 63));
        // Explicit finite owned test terrain, not a claim of untouched natural chunk generation.
        for (int cx = min.getX() >> 4; cx <= (max.getX() >> 4); cx++)
            for (int cz = min.getZ() >> 4; cz <= (max.getZ() >> 4); cz++) level.getChunk(cx, cz);
        // Small cubes stay below native 32768-block limit even after quart-coordinate rounding.
        // Include native DynamicTreeFeature's fixed biome probe at world Y=0 as well as elevated roots.
        for (int x = 0; x < 64; x += 16) for (int z = 0; z < 64; z += 16) for (int y = 0; y < TEMPLATE_HEIGHT; y += 16) {
            BlockPos a = h.absolutePos(new BlockPos(x, y, z));
            BlockPos b = h.absolutePos(new BlockPos(x + 15, y + 15, z + 15));
            int result = level.getServer().getCommands().performPrefixedCommand(
                    level.getServer().createCommandSourceStack().withPermission(4).withSuppressedOutput(),
                    "fillbiome " + xyz(a) + " " + xyz(b) + " minecraft:" + biome);
            h.assertTrue(result > 0, "Native fillbiome failed for owned ecology plot: " + biome);
        }
        int from = entirePlot ? 0 : 22, to = entirePlot ? 64 : 43;
        for (int x = from; x < to; x++) for (int z = from; z < to; z++) {
            h.setBlock(new BlockPos(x, DECK_Y + 1, z), Blocks.DIRT);
            h.setBlock(new BlockPos(x, DECK_Y + 2, z), Blocks.GRASS_BLOCK);
        }
        if (greenhouse) {
            for (int x = 24; x <= 40; x++) for (int z = 24; z <= 40; z++)
                h.setBlock(new BlockPos(x, GREENHOUSE_Y, z), Blocks.GLASS);
        }
        // This elevated deck occupies previously empty sections. Rebuild the native
        // sky source map from the finished terrain before the planting probe.
        var soil = h.absolutePos(SOIL);
        var chunk = level.getChunkAt(soil);
        chunk.initializeLightSources();
        var engine = level.getChunkSource().getLightEngine();
        engine.updateSectionStatus(net.minecraft.core.SectionPos.of(soil), chunk.getSection(chunk.getSectionIndex(soil.getY())).hasOnlyAir());
        engine.propagateLightSources(chunk.getPos());
        engine.checkBlock(soil);
        engine.tryScheduleUpdate();
    }
    private static String xyz(BlockPos p) { return p.getX() + " " + p.getY() + " " + p.getZ(); }

    static Actor actor(GameTestHelper h, String label) { return new Actor(h, label); }
    static final class Actor implements AutoCloseable {
        final GameTestHelper h;
        final FakePlayer player;
        private boolean added;
        Actor(GameTestHelper h, String label) {
            this.h = h;
            player = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), label));
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            BlockPos p = h.absolutePos(TRUNK);
            player.setPos(p.getX() + 2.5, p.getY(), p.getZ() + 2.5);
        }
        int use(ItemStack stack, BlockPos relative) {
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            BlockPos absolute = h.absolutePos(relative);
            player.gameMode.useItemOn(player, h.getLevel(), player.getItemInHand(InteractionHand.MAIN_HAND),
                    InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(absolute), Direction.UP, absolute, false));
            return player.getItemInHand(InteractionHand.MAIN_HAND).getCount();
        }
        void meal(BlockPos relative) { use(new ItemStack(Items.BONE_MEAL), relative); }
        void registerForNaturalTicks() { h.getLevel().addNewPlayer(player); added = true; }
        boolean nativeTickAdmission() {
            var chunks = h.getLevel().getChunkSource();
            ChunkPos chunk = new ChunkPos(h.absolutePos(SOIL));
            return added && h.getLevel().players().contains(player)
                    && chunks.chunkMap.getPlayersCloseForSpawning(chunk).contains(player)
                    && h.getLevel().isNaturalSpawningAllowed(chunk);
        }
        @Override public void close() {
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            if (added) { h.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED); added = false; }
        }
    }

    static void seedToTree(GameTestHelper h, Actor actor, String id, Runnable continuation) {
        Species s = species(id);
        h.assertTrue(s.isValid(), "Native species absent: " + id);
        ItemStack seed = s.getSeedStack(1);
        h.assertFalse(seed.isEmpty(), "Native planting seed absent: " + id);
        h.assertTrue(actor.use(seed, SOIL) == 0, "Native seed planting did not consume exactly one seed: " + id);
        h.assertTrue(h.getBlockState(TRUNK).getBlock() instanceof DynamicSaplingBlock sapling && sapling.getSpecies() == s,
                "Native seed did not plant its own DynamicSaplingBlock: " + id);
        int meals = 0;
        while (!TreeHelper.isBranch(h.getBlockState(TRUNK)) && meals < 32) { actor.meal(TRUNK); meals++; }
        h.assertTrue(TreeHelper.isBranch(h.getBlockState(TRUNK)), "Public bonemeal did not transition native sapling: " + id + ", attempts=" + meals);
        assertTree(h, TRUNK, id);
        note("ASSISTED seed->sapling->native tree id=" + id + " bonemealAttempts=" + meals + "; not random growth acceptance");
        // Dynamic Trees replaces the opaque soil during bonemeal growth. Enqueue
        // that replacement through the real light engine before checking its
        // settled root/trunk brightness; do not supply synthetic light values.
        var light=h.getLevel().getChunkSource().getLightEngine();
        light.checkBlock(h.absolutePos(SOIL));
        light.checkBlock(h.absolutePos(TRUNK));
        light.tryScheduleUpdate();
        long transitionTick = h.getTick();
        h.runAfterDelay(1, () -> awaitRootLight(h, actor, s, id, continuation, transitionTick));
    }
    private static void awaitRootLight(GameTestHelper h, Actor actor, Species s, String id, Runnable continuation, long transitionTick) {
        try {
        assertTree(h, TRUNK, id);
        var level = h.getLevel();
        var root = h.absolutePos(SOIL); var trunk = h.absolutePos(TRUNK);
        int rootRaw = level.getRawBrightness(root, 0), trunkRaw = level.getRawBrightness(trunk, 0);
        int rootSky = level.getBrightness(net.minecraft.world.level.LightLayer.SKY, root);
        int trunkSky = level.getBrightness(net.minecraft.world.level.LightLayer.SKY, trunk);
        boolean season = SeasonalGrowth.fertile(level, root, id + "_sapling");
        boolean physical = SpiceTreeSpecies.physical(level, trunk);
        float factor = s.seasonalGrowthFactor(com.ferreusveritas.dynamictrees.util.LevelContext.create(level), root);
        float rate = s.getGrowthRate(level, root);
        long elapsed = h.getTick() - transitionTick;
        String observation = "id=" + id + " elapsedAfterTransition=" + elapsed + " gameTime=" + level.getGameTime()
                + " root=" + root + " rootRaw=" + rootRaw + " rootSky=" + rootSky
                + " trunk=" + trunk + " trunkRaw=" + trunkRaw + " trunkSky=" + trunkSky
                + " seasonalEligible=" + season + " trunkPhysical=" + physical + " rootSeasonFactor=" + factor + " rootGrowthRate=" + rate
                + " rootLoaded=" + level.hasChunkAt(root) + " lightWork=" + level.getChunkSource().getLightEngine().hasLightWork()
                + " rootOpacity=" + level.getBlockState(root).getLightBlock(level, root)
                + " rootChunkLightCorrect=" + level.getChunk(root.getX() >> 4, root.getZ() >> 4).isLightCorrect()
                + " rootState=" + h.getBlockState(SOIL) + " trunkState=" + h.getBlockState(TRUNK);
        if ((rootRaw != 0 || trunkRaw < 8) && elapsed < ROOT_LIGHT_DEADLINE) {
            if (elapsed == 1 || elapsed % 20 == 0) {
                note("NATIVE_ROOT_LIGHT_WAIT " + observation);
                // Recheck native sky/block propagation after DT replaces grass with
                // rooty grass; do not inject a brightness value or bypass the gate.
                level.getChunkSource().getLightEngine().checkBlock(root);
                level.getChunkSource().getLightEngine().checkBlock(trunk);
            }
            // The unpaced server can spend all 400 ticks in under a second while
            // the opaque root still reads sky 15. Yield only during native relighting.
            level.getChunkSource().getLightEngine().tryScheduleUpdate();
            java.util.concurrent.locks.LockSupport.parkNanos(5_000_000L);
            h.runAfterDelay(1, () -> awaitRootLight(h, actor, s, id, continuation, transitionTick));
            return;
        }
        note("NATIVE_ROOT_GROWTH_REGRESSION " + observation);
        h.assertTrue(rootRaw == 0 && trunkRaw >= 8 && season && physical, "Opaque-root/lit-trunk regression prerequisite unavailable within " + ROOT_LIGHT_DEADLINE + " normal ticks: " + observation);
        h.assertTrue(factor > 0 && rate > 0, "Opaque native root soil incorrectly cancels eligible established growth: " + id + " factor=" + factor + " rate=" + rate);
        continuation.run();
        } catch (RuntimeException | Error failure) { actor.close(); throw failure; }
    }
    static void assertTree(GameTestHelper h, BlockPos relativeTrunk, String id) {
        BlockPos absolute = h.absolutePos(relativeTrunk);
        h.assertTrue(TreeHelper.isRooty(h.getBlockState(relativeTrunk.below())), "No native root soil: " + id);
        h.assertTrue(TreeHelper.getExactSpecies(h.getLevel(), absolute) == species(id), "Native rooted species mismatch: " + id);
        var branch = TreeHelper.getBranch(h.getBlockState(relativeTrunk));
        h.assertTrue(branch != null && branch.getFamily() == species(id).getFamily(), "Native branch family mismatch: " + id);
    }
    static void growStool(GameTestHelper h, Actor actor) {
        int attempts = 0;
        while ((TreeHelper.getRadius(h.getLevel(), h.absolutePos(TRUNK)) < 3 || shoots(h).isEmpty()) && attempts < 128) {
            actor.meal(TRUNK); attempts++;
        }
        h.assertTrue(TreeHelper.getRadius(h.getLevel(), h.absolutePos(TRUNK)) >= 3, "Assisted native cinnamon failed to develop coppice-capable stool");
        h.assertFalse(shoots(h).isEmpty(), "Actual native tree growth created no basal shoots after " + attempts + " public bonemeal attempts");
        note("ASSISTED native cinnamon basal shoots=" + shoots(h).size() + " treeBonemealAttempts=" + attempts);
    }
    static List<BlockPos> shoots(GameTestHelper h) {
        List<BlockPos> out = new ArrayList<>();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos p = TRUNK.relative(d);
            if (h.getBlockState(p).is(TreeContent.CINNAMON_SHOOT.get())) out.add(p);
        }
        return out;
    }
    static void matureShoot(GameTestHelper h, Actor actor, BlockPos p) {
        for (int i = 0; i < 3 && h.getBlockState(p).getValue(CinnamonShootBlock.AGE) < 3; i++) actor.meal(p);
        h.assertTrue(h.getBlockState(p).getValue(CinnamonShootBlock.AGE) == 3, "Native bonemeal did not mature actual grown cinnamon shoot");
    }
    static void cut(GameTestHelper h, Actor actor, BlockPos p) {
        var root = h.getBlockState(SOIL); var trunk = h.getBlockState(TRUNK);
        actor.use(new ItemStack(Items.SHEARS), p);
        h.assertTrue(h.getBlockState(p).isAir(), "Cut did not consume cinnamon shoot");
        h.assertTrue(h.getBlockState(SOIL).equals(root) && h.getBlockState(TRUNK).equals(trunk), "Cut altered native living stool/root");
    }
    static int items(GameTestHelper h, Item item) {
        return h.getEntities(EntityType.ITEM, TRUNK, 30).stream().filter(e -> e.getItem().is(item)).mapToInt(e -> e.getItem().getCount()).sum();
    }
    static List<BlockPos> cloveSites(GameTestHelper h) {
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(20, DECK_Y + 3, 20, 44, DECK_Y + 25, 44))
            if (h.getBlockState(p).getBlock() instanceof CloveFruitBlock) out.add(p.immutable());
        return out;
    }
    record WorldGenCloveSite(BlockPos root, BlockPos fruit) {}
    static WorldGenCloveSite worldGenCloveBud(GameTestHelper h) {
        var level = h.getLevel(); var s = species("clove");
        // Genuine native POST_GENERATE, not POST_GROW: pinned DT forbids bonemeal fruit initiation.
        // The transparent tagged greenhouse provides season eligibility, never injected brightness.
        for (int x = 0; x < SIZE; x++) for (int z = 0; z < SIZE; z++)
            h.setBlock(new BlockPos(x, GREENHOUSE_Y, z), Blocks.GLASS);
        List<BlockPos> roots = new ArrayList<>(); roots.add(SOIL);
        for (int x = 8; x <= 56; x += 8) for (int z = 8; z <= 56; z += 8) {
            BlockPos p = new BlockPos(x, DECK_Y + 2, z);
            if (!p.equals(SOIL)) roots.add(p);
        }
        var ages = new java.util.TreeMap<Integer, Integer>();
        int attempts = 0, generated = 0, newSites = 0;
        for (var root : roots) {
            var absolute = h.absolutePos(root); var biome = level.getBiome(absolute);
            h.assertTrue(SpiceTreeSpecies.physical(level, absolute.above())
                    && SeasonalGrowth.fertile(level, absolute, "clove_sapling"), "Native clove worldgen site is not physically/seasonally eligible: " + absolute);
            var selector = com.ferreusveritas.dynamictrees.worldgen.BiomeDatabases.getDimensionalOrDefault(level.dimension().location()).getSpecies(biome);
            long selectorSeed = 0x5B1CE2026L;
            var random = net.minecraft.util.RandomSource.create(selectorSeed);
            Species selected = Species.NULL_SPECIES; int draws = 0;
            while (selected != s && draws < 4096) {
                var selection = selector.getSpecies(absolute, level.getBlockState(absolute), random);
                if (selection.isHandled()) selected = selection.getSpecies();
                draws++;
            }
            h.assertTrue(selected == s, "Loaded native biome selector does not reach clove at genuine candidate root " + absolute);
            var before = cloveSitesAround(h, root);
            if (attempts == 0) {
                var biomeJson = net.minecraft.world.level.biome.Biome.DIRECT_CODEC.encodeStart(
                        net.minecraft.resources.RegistryOps.create(com.mojang.serialization.JsonOps.INSTANCE, level.registryAccess()), biome.value())
                        .getOrThrow(false, TreeEcologyNativeSupport::note);
                note("WORLDGEN_CLOVE_BIOME key=" + biome.unwrapKey() + " sha256=" + sha256(biomeJson.toString()) + " json=" + biomeJson);
            }
            var context = new com.ferreusveritas.dynamictrees.worldgen.GenerationContext(
                    com.ferreusveritas.dynamictrees.util.LevelContext.create(level), selected, absolute, absolute.mutable(), biome,
                    Direction.NORTH, 2, com.ferreusveritas.dynamictrees.util.SafeChunkBounds.ANY_WG);
            attempts++;
            assertNativeGenerationClearance(h, selected, root);
            boolean success = selected.generate(context);
            note("WORLDGEN_CLOVE_ATTEMPT n=" + attempts + " worldSeed=" + level.getSeed() + " dimension=" + level.dimension().location()
                    + " root=" + absolute + " radius=2 facing=NORTH biome=" + biome.unwrapKey()
                    + " selectorSeed=" + selectorSeed + " selectorDraws=" + draws + " generated=" + success);
            if (!success) continue;
            generated++;
            assertTree(h, root.above(), "clove");
            var after = cloveSitesAround(h, root);
            note("WORLDGEN_CLOVE_FRUIT_SETS root=" + absolute + " exactSpecies=" + TreeHelper.getExactSpecies(level, absolute.above()).getRegistryName()
                    + " before=" + before + " after=" + after);
            after.keySet().removeAll(before.keySet()); // Attribute only genuine newly generated fruit sites.
            for (var entry : after.entrySet()) { ages.merge(entry.getValue(), 1, Integer::sum); newSites++; }
            for (var entry : after.entrySet()) {
                var p = entry.getKey();
                if (entry.getValue() > 1 || !SpiceTreeSpecies.physical(level, h.absolutePos(p))
                        || !SeasonalGrowth.fertile(level, h.absolutePos(p), "clove_fruit")) continue;
                h.assertTrue(h.getBlockState(p.above()).is(s.getLeavesBlock().orElseThrow()), "Actual generated bud lacks native clove canopy support");
                note("WORLDGEN_CLOVE_BUD selectedRoot=" + absolute + " fruit=" + h.absolutePos(p) + " bornAge=" + entry.getValue()
                        + " attempts=" + attempts + " generated=" + generated + " newSites=" + newSites + " nativeAgeHistogram=" + ages
                        + "; genuine public worldgen/postGenerate origin, NOT seed-grown natural renewal/new-chunk proof");
                return new WorldGenCloveSite(root, p);
            }
        }
        note("WORLDGEN_CLOVE_BUD_EXHAUSTED attempts=" + attempts + " generated=" + generated + " newSites=" + newSites + " nativeAgeHistogram=" + ages);
        h.fail("Strict clove worldgen setup exhausted 49 native generations without an eligible actual age0/1 bud; generated="
                + generated + " newSites=" + newSites + " ages=" + ages + "; no state/RNG forcing or skipped oracle");
        throw new AssertionError("GameTest failure unexpectedly returned");
    }
    private static java.util.Map<BlockPos, Integer> cloveSitesAround(GameTestHelper h, BlockPos root) {
        var sites = new java.util.LinkedHashMap<BlockPos, Integer>();
        var min = new BlockPos(Math.max(0, root.getX()-8), Math.max(0, root.getY()+1), Math.max(0, root.getZ()-8));
        var max = new BlockPos(Math.min(63, root.getX()+8), Math.min(TEMPLATE_HEIGHT-1, root.getY()+24), Math.min(63, root.getZ()+8));
        if (min.getX() > max.getX() || min.getY() > max.getY() || min.getZ() > max.getZ()) return sites;
        for (BlockPos p : BlockPos.betweenClosed(min, max)) {
            var state = h.getBlockState(p);
            if (state.getBlock() instanceof CloveFruitBlock fruit) sites.put(p.immutable(), fruit.getAge(state));
        }
        return sites;
    }
    static void crouchFruitMeal(Actor actor, BlockPos p) {
        var h = actor.h; var level = h.getLevel(); var absolute = h.absolutePos(p);
        var before = h.getBlockState(p);
        h.assertTrue(before.getBlock() instanceof CloveFruitBlock, "Crouch-bonemeal target is not actual native clove fruit");
        var fruit = (CloveFruitBlock) before.getBlock(); int age = fruit.getAge(before);
        h.assertTrue(age < 3, "Crouch-bonemeal target already ripe");
        actor.player.setShiftKeyDown(true);
        try {
            actor.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BONE_MEAL));
            var result = actor.player.gameMode.useItemOn(actor.player, level, actor.player.getItemInHand(InteractionHand.MAIN_HAND),
                    InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(absolute), Direction.UP, absolute, false));
            var after = h.getBlockState(p);
            note("CROUCH_FRUIT_BONEMEAL site=" + absolute + " crouch=" + actor.player.isShiftKeyDown()
                    + " handBefore=minecraft:bone_mealx1 handAfter=" + actor.player.getItemInHand(InteractionHand.MAIN_HAND)
                    + " result=" + result + " before=" + before + " after=" + after);
            h.assertTrue(result.consumesAction() && actor.player.getItemInHand(InteractionHand.MAIN_HAND).isEmpty()
                    && after.is(fruit) && fruit.getAge(after) == age + 1, "Actual crouch-bonemeal did not consume one meal and advance exactly one fruit stage");
        } finally { actor.player.setShiftKeyDown(false); }
    }
    static void standNear(GameTestHelper h, Actor actor, BlockPos p) {
        var absolute = h.absolutePos(p);
        actor.player.setPos(absolute.getX() + 1.5, absolute.getY(), absolute.getZ() + 1.5);
    }
    static int itemsAt(GameTestHelper h, Item item, BlockPos p) {
        var absolute = h.absolutePos(p);
        // popResource spawns inside its own block cell. No server tick occurs between the
        // before/use/after observations, so neither neighbor cells nor an eight-step tree count.
        var entities = h.getEntities(EntityType.ITEM, p, 1).stream()
                .filter(e -> e.blockPosition().equals(absolute) && e.getItem().is(item)).toList();
        int count = entities.stream().mapToInt(e -> e.getItem().getCount()).sum();
        note("SITE_ITEM_COUNT cell=" + absolute + " item=" + net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(item)
                + " count=" + count + " entities=" + entities.stream().map(e -> e.getUUID() + "@" + e.position() + "x" + e.getItem().getCount()).toList());
        return count;
    }
    static void mechanicalFeature(GameTestHelper h, String id) {
        var level = h.getLevel();
        // REQUIRED deterministic selector/public worldgen API gate, separate from chance-based feature witness.
        BlockPos soil = new BlockPos(8, DECK_Y + 2, 8), absolute = h.absolutePos(soil);
        var biome = level.getBiome(absolute);
        var database = com.ferreusveritas.dynamictrees.worldgen.BiomeDatabases.getDimensionalOrDefault(level.dimension().location());
        var selector = database.getSpecies(biome);
        long selectorSeed = 0x5B1CE2026L;
        var random = net.minecraft.util.RandomSource.create(selectorSeed);
        Species selected = Species.NULL_SPECIES;
        int draws = 0;
        while (selected != species(id) && draws < 4096) {
            var selection = selector.getSpecies(absolute, level.getBlockState(absolute), random);
            if (selection.isHandled()) selected = selection.getSpecies();
            draws++;
        }
        h.assertTrue(selected == species(id), "Loaded native habitat selector does not reach " + id + " under fixed seed=" + selectorSeed + " /4096 draws");
        var biomeJson = net.minecraft.world.level.biome.Biome.DIRECT_CODEC.encodeStart(
                net.minecraft.resources.RegistryOps.create(com.mojang.serialization.JsonOps.INSTANCE, level.registryAccess()), biome.value())
                .getOrThrow(false, TreeEcologyNativeSupport::note);
        note("WORLDGEN_CONTEXT species=" + id + " dimension=" + level.dimension().location() + " worldSeed=" + level.getSeed()
                + " root=" + absolute + " radius=2 facing=NORTH selectorSeed=" + selectorSeed + " selectorDraws=" + draws
                + " biome=" + biome.unwrapKey().orElseThrow().location() + " biomeSha256=" + sha256(biomeJson.toString()) + " biomeJson=" + biomeJson);
        var context = new com.ferreusveritas.dynamictrees.worldgen.GenerationContext(
                com.ferreusveritas.dynamictrees.util.LevelContext.create(level), selected, absolute, absolute.mutable(), biome,
                Direction.NORTH, 2, com.ferreusveritas.dynamictrees.util.SafeChunkBounds.ANY_WG);
        assertNativeGenerationClearance(h, selected, soil);
        h.assertTrue(selected.generate(context), "Public native DT JoCode generation returned false for loaded native selected species " + id);
        BlockPos trunk = soil.above();
        assertTree(h, trunk, id);
        var nativeLeaves = species(id).getLeavesBlock().orElseThrow();
        int branches = 0, leaves = 0;
        for (BlockPos p : BlockPos.betweenClosed(trunk.offset(-8, 0, -8), trunk.offset(8, 20, 8))) {
            var state = h.getBlockState(p);
            var branch = TreeHelper.getBranch(state);
            if (branch != null && branch.getFamily() == species(id).getFamily()) branches++;
            if (state.is(nativeLeaves)) leaves++;
            h.assertFalse(state.is(id.equals("cinnamon") ? TreeContent.CINNAMON_LOG.get() : TreeContent.CLOVE_LOG.get()), "Native generator substituted static fake-tree logs");
        }
        h.assertTrue(branches >= 3 && leaves >= 3, "Public native generation lacked a real DT network/canopy: " + id + " branches=" + branches + " leaves=" + leaves);
        note("REQUIRED public native selector/JoCode generation id=" + id + " branches=" + branches + " leaves=" + leaves + "; NOT natural new-chunk frequency");
        var before = ownRoots(h, id);
        var configured = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE)
                .getHolderOrThrow(DTFeatures.DYNAMIC_TREE_CONFIGURED_FEATURE).value();
        h.assertTrue(configured.feature() instanceof com.ferreusveritas.dynamictrees.worldgen.DynamicTreeFeature, "Registered DT feature is not native DynamicTreeFeature");
        BlockPos min = h.absolutePos(new BlockPos(0, DECK_Y + 2, 0)), max = h.absolutePos(new BlockPos(63, DECK_Y + 2, 63));
        int placements = 0, acceptedCalls = 0;
        // Sixteen-block margins keep native Poisson-disc generation away from adjacent fixtures.
        for (int cx = (min.getX() + 31) >> 4; (cx << 4) + 15 <= max.getX() - 16; cx++)
            for (int cz = (min.getZ() + 31) >> 4; (cz << 4) + 15 <= max.getZ() - 16; cz++) {
                if (configured.place(level, level.getChunkSource().getGenerator(), level.random, new BlockPos(cx << 4, min.getY(), cz << 4))) acceptedCalls++;
                placements++;
            }
        h.assertTrue(placements > 0, "No bounded registered native feature placements attempted");
        var after = ownRoots(h, id);
        after.removeAll(before); // Do not misattribute the deterministic generation above to this witness.
        note("STOCHASTIC_MECHANICAL_FEATURE_DIAGNOSTIC id=" + id + " placements=" + placements + " acceptedCalls=" + acceptedCalls + " newOwnRoots=" + after.size()
                + " result=" + (after.isEmpty() ? "NOT_OBSERVED_WITHIN_SAMPLE" : "OBSERVED")
                + "; chance-based absence is not a required own-species failure; natural new-chunk distribution remains outstanding");
    }
    private static void assertNativeGenerationClearance(GameTestHelper h, Species s, BlockPos root) {
        var level = h.getLevel(); var absolute = h.absolutePos(root);
        boolean clear = true; StringBuilder column = new StringBuilder();
        for (int i = 0; i < s.getSignalEnergy(); i++) {
            var p = absolute.above(i + 1);
            boolean valid = com.ferreusveritas.dynamictrees.worldgen.DynamicTreeFeature.validTreePos(level, p);
            clear &= valid;
            column.append(" [").append(p).append(" state=").append(level.getBlockState(p)).append(" nativeValid=").append(valid).append(']');
        }
        note("NATIVE_GENERATION_CLEARANCE species=" + s.getRegistryName() + " root=" + absolute + " signalEnergy=" + s.getSignalEnergy()
                + " clear=" + clear + " roofRelativeY=" + GREENHOUSE_Y + " rootRoofDistance=" + (GREENHOUSE_Y - root.getY())
                + " ssInclusiveScanMax=16 column=" + column);
        h.assertTrue(clear, "Actual native public-generation column obstructed for " + s.getRegistryName() + " at " + absolute + column);
    }
    private static List<BlockPos> ownRoots(GameTestHelper h, String id) {
        List<BlockPos> roots = new ArrayList<>();
        for (int x = 0; x < 64; x++) for (int z = 0; z < 64; z++) {
            BlockPos p = new BlockPos(x, DECK_Y + 2, z);
            if (h.getBlockState(p).getBlock() instanceof RootyBlock root
                    && root.getSpecies(h.getBlockState(p), h.getLevel(), h.absolutePos(p)) == species(id)) roots.add(p);
        }
        return roots;
    }
    private static String sha256(String text) {
        try { return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                .digest(text.getBytes(java.nio.charset.StandardCharsets.UTF_8))); }
        catch (java.security.NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }
}
