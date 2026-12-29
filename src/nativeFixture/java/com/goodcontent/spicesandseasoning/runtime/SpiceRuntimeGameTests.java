package com.goodcontent.spicesandseasoning.runtime;

import com.goodcontent.spicesandseasoning.api.SpiceApi;
import com.goodcontent.spicesandseasoning.cultivation.CultivationContent;
import com.goodcontent.spicesandseasoning.seasoning.SeasoningDose;
import com.goodcontent.spicesandseasoning.seasoning.SeasoningNbt;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/** Real registered survival players and native connection ticks, not permanently invulnerable FakePlayer.
 * Spawn protection and Item.use durations elapse through actual server ticks; no damage/timer overrides.
 * These nonlethal tests do not qualify Death's Door or an actual graphical client. */
@GameTestHolder("spices_and_seasoning")
@PrefixGameTestTemplate(false)
public final class SpiceRuntimeGameTests {
    @GameTest(templateNamespace = "spices_and_seasoning", template = "empty", timeoutTicks = 240)
    public static void completedIntrinsicServingBypassesMitigationAndAbsorption(GameTestHelper h) {
        withPlayer(h, fixture -> {
            var p = fixture.player;
            p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 1200, 4));
            p.setAbsorptionAmount(12);
            var observer = new DamageObserver(p);
            fixture.observe(observer);
            use(fixture, new ItemStack(CultivationContent.item("chilli")), () -> {
                h.assertTrue(observer.hits == 1 && observer.noAttacker, "Distinct native damage source exactly once, no attacker");
                near(h, p.getHealth(), 16, "One chilli costs four actual HP through armor/resistance");
                near(h, p.getAbsorptionAmount(), 12, "Absorption is neither spent nor substituted for HP");
                // The bypass now belongs to the damage source, not a player flag.
                // Prove it does not leak into the next ordinary native hurt.
                p.removeEffect(MobEffects.DAMAGE_RESISTANCE);
                p.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
                p.invulnerableTime = 0;
                p.hurt(p.damageSources().generic(), 2.0F);
                near(h, p.getAbsorptionAmount(), 10, "Ordinary damage spends absorption after a serving");
                near(h, p.getHealth(), 16, "Ordinary damage no longer bypasses absorption");
                h.assertTrue(observer.hits == 1, "Ordinary hurt must not count as another payment");
                fixture.succeed();
            });
        });
    }

    @GameTest(templateNamespace = "spices_and_seasoning", template = "empty", timeoutTicks = 240)
    public static void cappedServingAndCancelledOrIncompleteUse(GameTestHelper h) {
        withPlayer(h, fixture -> {
            var p = fixture.player;
            ItemStack bread = new ItemStack(Items.BREAD, 2);
            SeasoningNbt.write(bread, com.goodcontent.spicesandseasoning.sauce.NativeSauces.dose("hot_chilli_sauce", 250));
            near(h, SpiceApi.resolveUnits(p, bread), 4, "Native API resolves concentrated completed-serving dose");
            use(fixture, bread, () -> {
                near(h, p.getHealth(), 12, "Four units cost eight HP, not sixteen or stack-count multiplied");
                h.assertTrue(p.getMainHandItem().getCount() == 1, "Exactly one item consumed");
                p.getFoodData().setFoodLevel(10);
                p.getMainHandItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
                h.assertTrue(p.isUsingItem(), "Incomplete-use check starts a real native serving");
                fixture.after(3, () -> {
                    p.releaseUsingItem();
                    near(h, p.getHealth(), 12, "Incomplete native use has no charge");
                    fixture.observe(new CancelStart(p));
                    p.getMainHandItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
                    h.assertTrue(!p.isUsingItem(), "Cancellation rejected start");
                    near(h, p.getHealth(), 12, "Cancelled use has no charge");
                    fixture.succeed();
                });
            });
        });
    }

    @GameTest(templateNamespace = "spices_and_seasoning", template = "empty", timeoutTicks = 240)
    public static void hungerSaturationSpiceEligibilityAndCreativeExclusion(GameTestHelper h) {
        withPlayer(h, fixture -> {
            var p = fixture.player;
            p.getFoodData().setFoodLevel(20); p.getFoodData().setSaturation(20);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BREAD));
            p.getMainHandItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
            h.assertTrue(!p.isUsingItem(), "Plain food at both native caps is not accepted");
            p.getFoodData().setSaturation(10);
            p.getMainHandItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
            h.assertTrue(p.isUsingItem(), "Room for saturation permits ordinary native food");
            p.releaseUsingItem();
            p.getFoodData().setSaturation(20);
            var observer = new DamageObserver(p);
            var healing = new HealObserver(p);
            fixture.observe(observer);
            fixture.observe(healing);
            use(fixture, new ItemStack(CultivationContent.item("chilli")), () -> {
                near(h, p.getHealth(), 16, "Full hunger and saturation still permit/pay positive Spice");
                h.assertTrue(observer.hits == 1 && observer.noAttacker, "Paid serving has exactly one attackerless Spice hurt");
                float beforeCreativeHealth = p.getHealth();
                int beforeCreativeHits = observer.hits, beforeCreativeHeals = healing.events;
                p.setGameMode(GameType.CREATIVE);
                h.assertTrue(p.isCreative(), "Creative exclusion checks an actual native creative player");
                use(fixture, new ItemStack(CultivationContent.item("chilli")), () -> {
                    System.out.println("BSF_RUNTIME_CREATIVE baselineHealth=" + beforeCreativeHealth
                            + " afterHealth=" + p.getHealth() + " spiceHurtBefore=" + beforeCreativeHits
                            + " spiceHurtAfter=" + observer.hits + " healEvents=" + (healing.events - beforeCreativeHeals));
                    h.assertTrue(p.getHealth() >= beforeCreativeHealth,
                            "Creative completed serving has no HP decline; ordinary native healing remains allowed");
                    h.assertTrue(observer.hits == beforeCreativeHits, "Creative completed serving produces no Spice hurt");
                    float beforeSpectatorHealth = p.getHealth();
                    int beforeSpectatorHits = observer.hits;
                    p.setGameMode(GameType.SPECTATOR);
                    h.assertTrue(p.isSpectator(), "Spectator exclusion checks an actual native spectator player");
                    SpiceRuntime.applyCompletedServing(p, new ItemStack(CultivationContent.item("chilli")));
                    h.assertTrue(p.getHealth() == beforeSpectatorHealth, "Explicit serving API excludes spectators without any HP change");
                    h.assertTrue(observer.hits == beforeSpectatorHits, "Explicit spectator serving produces no Spice hurt");
                    fixture.succeed();
                });
            });
        });
    }

    @GameTest(templateNamespace = "spices_and_seasoning", template = "empty", timeoutTicks = 120)
    public static void legacyHighHungerCanRefuseNativeItemUseWithoutThrowing(GameTestHelper h) {
        withPlayer(h, fixture -> {
            var player = fixture.player;
            var legacy = new net.minecraft.nbt.CompoundTag();
            legacy.putInt("foodLevel", 40); legacy.putFloat("foodSaturationLevel", 3);
            player.getFoodData().readAdditionalSaveData(legacy);
            var serving = new ItemStack(CultivationContent.item("chilli"));
            player.setItemInHand(InteractionHand.MAIN_HAND, serving);
            h.assertTrue(player.getFoodData().getFoodLevel() == 40 && !player.canEat(false), "legacy data really denies vanilla use");
            var result = serving.use(h.getLevel(), player, InteractionHand.MAIN_HAND);
            h.assertTrue(result.getResult() == net.minecraft.world.InteractionResult.FAIL && !player.isUsingItem()
                    && serving.getCount() == 1, "unrepresentable food state never starts or debits a serving");
            fixture.succeed();
        });
    }

    private static void withPlayer(GameTestHelper h, Consumer<Fixture> checks) {
        var fixture = new Fixture(h);
        fixture.guard(() -> {
            fixture.join();
            fixture.after(65, () -> {
                var p = fixture.player;
                h.assertTrue(p.gameMode.getGameModeForPlayer() == GameType.SURVIVAL && !p.isCreative() && !p.isSpectator(),
                        "Native player is genuinely in survival before consumption");
                DamageSource source = new DamageSource(p.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                        .getHolderOrThrow(SpiceRuntime.CONSUMPTION));
                h.assertTrue(!p.isInvulnerableTo(source), "Real survival player is not invulnerable to the native Spice source");
                h.assertTrue(p.blockPosition().equals(h.absolutePos(Fixture.FEET)),
                        "Survival player left the protected test cell: " + p.blockPosition());
                near(h, p.getHealth(), 20, "Fresh survival fixture begins with twenty actual HP; last damage=" + p.getLastDamageSource());
                checks.accept(fixture);
            });
        });
    }
    private static void use(Fixture fixture, ItemStack stack, Runnable completed) {
        var p = fixture.player;
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.use(fixture.helper.getLevel(), p, InteractionHand.MAIN_HAND);
        fixture.helper.assertTrue(p.isUsingItem(), "Native Item.use starts serving");
        // The registered connection's native PacketListener.tick -> ServerPlayer.doTick owns completion.
        // Never call updateUsingItem, tick/doTick, finishUsingItem, or post a synthetic Finish event.
        fixture.after(stack.getUseDuration() + 2L, () -> {
            fixture.helper.assertTrue(!p.isUsingItem(), "Native use duration completes serving");
            completed.run();
        });
    }
    private static void near(GameTestHelper h, double actual, double expected, String message) {
        h.assertTrue(Math.abs(actual - expected) < 0.00001, message + ": expected " + expected + ", got " + actual);
    }

    private static final class Fixture {
        private static final BlockPos FEET = new BlockPos(8, 2, 8);
        final GameTestHelper helper;
        final ServerPlayer player;
        final Connection connection;
        final EmbeddedChannel channel;
        final List<Object> observers = new ArrayList<>();
        boolean closed;
        Fixture(GameTestHelper helper) {
            this.helper = helper;
            player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(),
                    new GameProfile(UUID.randomUUID(), "spice-runtime"));
            connection = new Connection(PacketFlow.SERVERBOUND);
            channel = new EmbeddedChannel(connection);
        }
        void join() {
            player.server.getPlayerList().placeNewPlayer(connection, player);
            // Register this exact native connection for the server's ordinary connection tick loop.
            helper.assertTrue(!player.server.getConnection().getConnections().contains(connection),
                    "Fixture connection must not be tick-registered twice");
            player.server.getConnection().getConnections().add(connection);
            player.setGameMode(GameType.SURVIVAL);
            player.setNoGravity(true);
            // The old y=2 spawn was outside runtime_empty (1x1x1). Isolate the
            // warm-up and serving inside the native 16x16x16 empty template.
            for (BlockPos cell : BlockPos.betweenClosed(FEET.offset(-1, -1, -1), FEET.offset(1, 2, 1))) {
                boolean inside = cell.equals(FEET) || cell.equals(FEET.above());
                helper.setBlock(cell, inside ? Blocks.AIR : Blocks.GLASS);
            }
            var pos = helper.absolutePos(FEET);
            player.connection.teleport(pos.getX() + .5, pos.getY(), pos.getZ() + .5, 0, 0);
            player.setHealth(player.getMaxHealth());
            player.getFoodData().setFoodLevel(10); player.getFoodData().setSaturation(0);
        }
        void observe(Object observer) {
            observers.add(observer);
            MinecraftForge.EVENT_BUS.register(observer);
        }
        void after(long ticks, Runnable action) { helper.runAfterDelay(ticks, () -> guard(action)); }
        void guard(Runnable action) {
            if (closed) return;
            try { action.run(); }
            catch (Throwable failure) {
                try { cleanup(); } catch (Throwable cleanupFailure) { failure.addSuppressed(cleanupFailure); }
                failure.printStackTrace();
                helper.fail(failure.toString());
            }
        }
        void succeed() { cleanup(); helper.succeed(); }
        void cleanup() {
            if (closed) return;
            closed = true;
            try {
                for (Object observer : observers) MinecraftForge.EVENT_BUS.unregister(observer);
            } finally {
                try {
                    player.server.getConnection().getConnections().remove(connection);
                    if (player.server.getPlayerList().getPlayers().contains(player)) player.server.getPlayerList().remove(player);
                } finally {
                    try { player.discard(); }
                    finally { channel.finishAndReleaseAll(); }
                }
            }
        }
    }
    public static final class CancelStart {
        private final ServerPlayer player;
        CancelStart(ServerPlayer p) { player = p; }
        @SubscribeEvent public void start(LivingEntityUseItemEvent.Start event) {
            if (event.getEntity() == player) event.setCanceled(true);
        }
    }
    public static final class HealObserver {
        private final ServerPlayer player;
        int events;
        HealObserver(ServerPlayer p) { player = p; }
        @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
        public void healed(LivingHealEvent event) {
            if (event.getEntity() == player) events++;
        }
    }
    public static final class DamageObserver {
        private final ServerPlayer player;
        int hits; boolean noAttacker;
        DamageObserver(ServerPlayer p) { player = p; }
        @SubscribeEvent public void damage(LivingHurtEvent event) {
            if (event.getEntity() == player && SpiceRuntime.isConsumption(event.getSource())) {
                hits++; noAttacker = event.getSource().getEntity() == null && event.getSource().getDirectEntity() == null;
            }
        }
    }
}
