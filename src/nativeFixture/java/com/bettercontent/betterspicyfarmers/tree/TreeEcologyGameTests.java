package com.bettercontent.betterspicyfarmers.tree;

import com.bettercontent.betterspicyfarmers.cultivation.CultivationContent;
import com.ferreusveritas.dynamictrees.api.TreeHelper;
import com.ferreusveritas.dynamictrees.block.rooty.RootyBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import static com.bettercontent.betterspicyfarmers.tree.TreeEcologyNativeSupport.*;

/** Additive NONSHIPPING ecology gates. Existing historical 43-test source and worlds remain untouched.
 * MECHANICAL feature placement != natural new-chunk distribution.
 * ASSISTED seed/bonemeal growth != unaided random-tick growth.
 * No native growth callback, radius/fruit/shoot state write or global ticking-rule change is used.
 */
@GameTestHolder(TreeContent.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TreeEcologyGameTests {
    @GameTest(template = "tree_ecology", batch = "spicy_tree_ecology_01", timeoutTicks = 200)
    public static void cinnamon_registered_dt_feature_mechanical_generation(GameTestHelper h) {
        afterHabitat(h, "jungle", true, false, () -> {
        mechanicalFeature(h, "cinnamon");
        h.succeed();
        });
    }
    @GameTest(template = "tree_ecology", batch = "spicy_tree_ecology_02", timeoutTicks = 200)
    public static void clove_registered_dt_feature_mechanical_generation(GameTestHelper h) {
        afterHabitat(h, "mangrove_swamp", true, false, () -> {
        mechanicalFeature(h, "clove");
        h.succeed();
        });
    }
    @GameTest(template = "tree_ecology", batch = "spicy_tree_ecology_03", timeoutTicks = 650)
    public static void cinnamon_native_seed_to_sapling_to_assisted_tree(GameTestHelper h) {
        afterHabitat(h, "jungle", false, true, () -> {
        var actor = actor(h, "bsf_cin_seed");
        try { seedToTree(h, actor, "cinnamon", () -> { actor.close(); h.succeed(); }); }
        catch (RuntimeException | Error failure) { actor.close(); throw failure; }
        });
    }
    @GameTest(template = "tree_ecology", batch = "spicy_tree_ecology_04", timeoutTicks = 650)
    public static void clove_native_seed_to_sapling_to_assisted_tree(GameTestHelper h) {
        afterHabitat(h, "mangrove_swamp", false, true, () -> {
        var actor = actor(h, "bsf_clv_seed");
        try { seedToTree(h, actor, "clove", () -> { actor.close(); h.succeed(); }); }
        catch (RuntimeException | Error failure) { actor.close(); throw failure; }
        });
    }
    @GameTest(template = "tree_ecology", batch = "spicy_tree_ecology_05", timeoutTicks = 2400)
    public static void cinnamon_assisted_coppice_cut_regrows_and_pays_once_per_shoot(GameTestHelper h) {
        afterHabitat(h, "jungle", false, true, () -> {
        var actor = actor(h, "bsf_coppice");
        try {
            seedToTree(h, actor, "cinnamon", () -> {
            growStool(h, actor);
            BlockPos cutSite = shoots(h).get(0);
            matureShoot(h, actor, cutSite);
            var bark = CultivationContent.item("cinnamon_bark");
            int before = items(h, bark);
            cut(h, actor, cutSite);
            h.assertTrue(items(h, bark) == before + 2, "Actual native-grown first shoot did not pay exactly two bark");
            actor.use(new ItemStack(net.minecraft.world.item.Items.SHEARS), cutSite);
            h.assertTrue(items(h, bark) == before + 2, "Empty cut site paid bark a second time");
            int attempts = 0;
            while (!h.getBlockState(cutSite).is(TreeContent.CINNAMON_SHOOT.get()) && attempts < 128) {
                actor.meal(TRUNK); attempts++;
            }
            h.assertTrue(h.getBlockState(cutSite).is(TreeContent.CINNAMON_SHOOT.get()), "Actual living DT stool did not regrow its cut site via native assisted growth");
            h.assertTrue(h.getBlockState(cutSite).getValue(CinnamonShootBlock.AGE) == 0, "Replacement shoot did not start a new immature lifecycle");
            matureShoot(h, actor, cutSite);
            cut(h, actor, cutSite);
            h.assertTrue(items(h, bark) == before + 4, "Second actual shoot did not conserve total four bark");
            assertTree(h, TRUNK, "cinnamon");
            note("ASSISTED coppice exact four bark/two consumed shoots; cut-site native regrowth bonemealAttempts=" + attempts);
            if (!Boolean.getBoolean("better_spicy_farmers.treeNaturalObservation")) {
                note("NATURAL coppice scheduler diagnostic NOT_RUN; assisted lifecycle does not close natural timing gate");
                actor.close(); h.succeed(); return;
            }
            // Optional diagnostic ONLY: root selects a separate fresh world if requested. No rule acceleration.
            // Clear actual existing shoots by legitimate maturity+cut before observing any replacement.
            for (BlockPos p : shoots(h)) { matureShoot(h, actor, p); cut(h, actor, p); }
            h.assertTrue(shoots(h).isEmpty(), "Natural diagnostic did not start from genuinely harvested empty basal sites");
            h.assertTrue(h.getBlockState(SOIL).getValue(RootyBlock.FERTILITY) > 0, "Natural diagnostic soil lacks native fertility");
            int randomRule = h.getLevel().getGameRules().getInt(GameRules.RULE_RANDOMTICKING);
            actor.registerForNaturalTicks();
            long start = h.getTick();
            int[] admission = {0};
            boolean[] observed = {false};
            h.onEachTick(() -> {
                try {
                    if (actor.nativeTickAdmission()) admission[0]++;
                    if (!shoots(h).isEmpty()) observed[0] = true;
                    assertTree(h, TRUNK, "cinnamon");
                    h.assertTrue(h.getLevel().getGameRules().getInt(GameRules.RULE_RANDOMTICKING) == randomRule, "Random-tick rule changed during isolated observer");
                    if (h.getTick() - start >= 2200) {
                        h.assertTrue(admission[0] > 0, "STRUCTURAL_INCONCLUSIVE: no native public player/chunk random-tick admission");
                        note("NATURAL_DIAGNOSTIC observationTicks=" + (h.getTick() - start) + " admittedTicks=" + admission[0]
                                + " randomTickSpeed=" + randomRule + " coppice=" + (observed[0] ? "OBSERVED" : "NOT_OBSERVED_WITHIN_BOUND")
                                + "; absence is a timing limitation, not a required natural-growth PASS or FAIL");
                        actor.close(); h.succeed();
                    }
                } catch (RuntimeException | Error failure) { actor.close(); throw failure; }
            });
            });
        } catch (RuntimeException | Error failure) { actor.close(); throw failure; }
        });
    }
    @GameTest(template = "tree_ecology", batch = "spicy_tree_ecology_06", timeoutTicks = 200)
    public static void clove_native_fruit_feature_unopened_bud_choice_pays_spice_only(GameTestHelper h) {
        afterHabitat(h, "mangrove_swamp", true, true, () -> {
            try (var actor = actor(h, "bsf_clv_buds")) {
                var site = worldGenCloveBud(h);
                BlockPos p = site.fruit();
                standNear(h, actor, p);
                CloveFruitBlock block = (CloveFruitBlock) h.getBlockState(p).getBlock();
                if (block.getAge(h.getBlockState(p)) == 0) crouchFruitMeal(actor, p);
                h.assertTrue(block.getAge(h.getBlockState(p)) == 1, "Actual native fruit feature site is not unopened buds");
                var spice = CultivationContent.item("cloves");
                var seed = species("clove").getSeedStack(1).getItem();
                int before = itemsAt(h, spice, p), seedsBefore = itemsAt(h, seed, p);
                actor.use(ItemStack.EMPTY, p);
                h.assertTrue(h.getBlockState(p).isAir(), "Unopened bud harvest did not consume its actual native site");
                h.assertTrue(itemsAt(h, spice, p) == before + 2 && itemsAt(h, seed, p) == seedsBefore, "Bud choice duplicated spice/propagation outputs");
                actor.use(ItemStack.EMPTY, p);
                h.assertTrue(itemsAt(h, spice, p) == before + 2, "Consumed bud site paid a second spice harvest");
                assertTree(h, site.root().above(), "clove");
                note("PUBLIC_WORLDGEN_ORIGIN bud choice root=" + h.absolutePos(site.root()) + " site=" + h.absolutePos(p)
                        + " two cloves, zero seed; actual crouch-bonemeal only for forward maturity, no forced fruit placement/age");
            }
            h.succeed();
        });
    }
    @GameTest(template = "tree_ecology", batch = "spicy_tree_ecology_07", timeoutTicks = 200)
    public static void clove_native_fruit_feature_flowers_then_propagation_not_spice(GameTestHelper h) {
        afterHabitat(h, "mangrove_swamp", true, true, () -> {
            try (var actor = actor(h, "bsf_clv_fruit")) {
                var site = worldGenCloveBud(h);
                BlockPos p = site.fruit();
                standNear(h, actor, p);
                CloveFruitBlock block = (CloveFruitBlock) h.getBlockState(p).getBlock();
                for (int attempt = 0; attempt < 3 && block.getAge(h.getBlockState(p)) < 2; attempt++) crouchFruitMeal(actor, p);
                h.assertTrue(block.getAge(h.getBlockState(p)) == 2, "Actual native fruit did not reach open flowers");
                var spice = CultivationContent.item("cloves");
                var seed = species("clove").getSeedStack(1).getItem();
                int before = itemsAt(h, spice, p), seedsBefore = itemsAt(h, seed, p);
                actor.use(ItemStack.EMPTY, p);
                h.assertTrue(h.getBlockState(p).is(block) && itemsAt(h, spice, p) == before, "Open flowers were incorrectly harvested as spice");
                crouchFruitMeal(actor, p);
                h.assertTrue(block.getAge(h.getBlockState(p)) == 3, "Native public bonemeal did not produce ripe propagation fruit");
                actor.use(ItemStack.EMPTY, p);
                h.assertTrue(h.getBlockState(p).isAir(), "Propagation fruit did not consume the actual native site");
                h.assertTrue(itemsAt(h, seed, p) == seedsBefore + 1 && itemsAt(h, spice, p) == before, "Propagation choice paid spice or duplicated native seed");
                actor.use(ItemStack.EMPTY, p);
                h.assertTrue(itemsAt(h, seed, p) == seedsBefore + 1, "Consumed propagation site duplicated native seed");
                assertTree(h, site.root().above(), "clove");
                note("PUBLIC_WORLDGEN_ORIGIN flower->propagation choice root=" + h.absolutePos(site.root()) + " site=" + h.absolutePos(p)
                        + " one native seed, zero spice; actual crouch-bonemeal forward maturity, no forced fruit stage");
            }
            h.succeed();
        });
    }
}
