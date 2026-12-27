package com.goodcontent.spicesandseasoning.sauce.create;

import com.goodcontent.spicesandseasoning.api.SpiceCatalog;
import com.goodcontent.spicesandseasoning.cultivation.CultivationContent;
import com.goodcontent.spicesandseasoning.kettle.KettleBlockEntity;
import com.goodcontent.spicesandseasoning.kettle.KettleContent;
import com.goodcontent.spicesandseasoning.kettle.KettleMenu;
import com.goodcontent.spicesandseasoning.kettle.ReservedSauceBatch;
import com.goodcontent.spicesandseasoning.sauce.NativeSauces;
import com.goodcontent.spicesandseasoning.sauce.SauceBottleItem;
import com.goodcontent.spicesandseasoning.sauce.SauceContent;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(SauceContent.MOD)
@PrefixGameTestTemplate(false)
public final class MachineRecoveryGameTests {
    @GameTest(template = "empty")
    public static void kettlePreservesMalformedSlotsAndWater(GameTestHelper h) {
        BlockPos pos = h.absolutePos(new BlockPos(2, 2, 2));
        var kettle = (KettleBlockEntity) install(h, pos, KettleContent.KETTLE.get());
        var plain = kettle.saveWithoutMetadata();
        var shortInv = inventory(7, entry(0, chilli(4)));
        var tallInv = inventory(9, entry(8, chilli(4)));
        var duplicate = inventory(8, entry(0, chilli(2)), entry(0, chilli(4)));
        var invalidOutput = inventory(8, entry(7, new ItemStack(Items.GLASS_BOTTLE)));
        var oversizedOutput = inventory(8, entry(7, SauceBottleItem.full(NativeSauces.named("chilli_sauce"), 1).copyWithCount(17)));
        for (var invalid : List.of(shortInv, tallInv, duplicate, invalidOutput, oversizedOutput)) {
            var raw = plain.copy(); raw.put("Inventory", invalid);
            kettle.load(raw);
            KettleBlockEntity.tick(h.getLevel(), pos, h.getLevel().getBlockState(pos), kettle);
            h.assertTrue(kettle.invalidState() && kettle.inventory.getSlots() == 8 && kettle.inventory.getStackInSlot(0).isEmpty(),
                    "invalid slot payload never reaches the live kettle");
            var save = kettle.saveWithoutMetadata(); kettle.load(save);
            h.assertTrue(save.getCompound("Corrupt").get("Inventory").equals(invalid), "original slot payload round-trips exactly");
        }
        for (var invalid : List.of(water("minecraft:water", 1001), water("minecraft:lava", 800), taggedWater())) {
            var raw = plain.copy(); raw.put("Water", invalid);
            kettle.load(raw);
            h.assertTrue(kettle.invalidState() && kettle.water.isEmpty(), "invalid fluid quarantined, not normalized to water");
            var refund = kettle.salvage();
            h.assertTrue(refund.size() == 1 && refund.get(0).is(KettleContent.KETTLE_ITEM.get())
                    && recovery(refund.get(0)).get("Water").equals(invalid), "removal keeps exact fluid instead of issuing fake water");
            h.assertTrue(kettle.salvage().isEmpty(), "same instance cannot recover twice");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void makerRecoveryPlacementDoesNotRestoreRefunds(GameTestHelper h) {
        BlockPos pos = h.absolutePos(new BlockPos(2, 2, 2));
        var maker = (SauceMachineEntity) install(h, pos, SauceMachineContent.MAKER.get());
        var clean = maker.saveWithoutMetadata();
        var near = new AABB(pos).inflate(2);
        for (var invalid : List.of(water("minecraft:water", 1001), water("minecraft:lava", 800), taggedWater())) {
            var raw = clean.copy(); raw.put("Water", invalid);
            raw.put("Inventory", inventory(9, entry(6, new ItemStack(Items.GLASS_BOTTLE, 3))));
            maker.load(raw);
            h.assertTrue(maker.invalidState() && maker.water.isEmpty(), "maker refuses malformed fluid");
            h.getLevel().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            var drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, near);
            h.assertTrue(drops.stream().filter(e -> e.getItem().is(Items.GLASS_BOTTLE)).mapToInt(e -> e.getItem().getCount()).sum() == 3
                    && drops.stream().noneMatch(e -> e.getItem().is(KettleContent.RECOVERY.get())), "only valid owned glass is refunded");
            var item = drops.stream().filter(e -> e.getItem().is(SauceMachineContent.MAKER_ITEM.get())).findFirst().orElseThrow().getItem().copy();
            drops.forEach(ItemEntity::discard);
            h.assertTrue(recovery(item).get("Water").equals(invalid) && !item.getTagElement("BlockEntityTag").contains("Inventory"),
                    "recovery has exact fluid bytes, not refunded inventory");
            // Verify the spelling emitted by old builds as well as the new canonical key.
            if (invalid.getString("FluidName").equals("minecraft:lava")) {
                var portable = item.getTagElement("BlockEntityTag");
                portable.put("JobOrBatch", portable.get("Corrupt")); portable.remove("Corrupt");
            }
            FakePlayer player = player(h, pos);
            player.setItemInHand(InteractionHand.MAIN_HAND, item);
            h.getLevel().setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos.below()).add(0, .5, 0), Direction.UP, pos.below(), false);
            h.assertTrue(((BlockItem) item.getItem()).place(new BlockPlaceContext(player, InteractionHand.MAIN_HAND, item, hit))
                    .consumesAction(), "place the actual portable recovery block");
            maker = (SauceMachineEntity) h.getLevel().getBlockEntity(pos);
            h.assertTrue(maker.invalidState(), "placed machine retains quarantine");
            maker.load(maker.saveWithoutMetadata());
            h.assertTrue(maker.saveWithoutMetadata().getCompound("Corrupt").get("Water").equals(invalid)
                    && maker.inventory.getStackInSlot(6).isEmpty() && maker.water.isEmpty() && maker.batch() == null,
                    "reloaded recovery is opaque and cannot reinstate refunds");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void saucerQuarantinesBadActiveStackAndKeepsValidPartial(GameTestHelper h) {
        BlockPos pos = h.absolutePos(new BlockPos(2, 2, 2));
        var saucer = (SauceMachineEntity) install(h, pos, SauceMachineContent.SAUCER.get());
        var partial = SauceBottleItem.create(NativeSauces.named("chilli_sauce"), 3, 1);
        var raw = saucer.saveWithoutMetadata();
        raw.put("Inventory", inventory(9, entry(2, partial)));
        saucer.load(raw);
        h.assertTrue(!saucer.invalidState() && ItemStack.matches(saucer.inventory.getStackInSlot(2), partial),
                "valid single active partial round-trips");
        var shortInv = inventory(2, entry(0, new ItemStack(Items.BREAD)));
        var tallInv = inventory(10, entry(9, partial));
        var stacked = inventory(9, entry(2, partial.copyWithCount(2)));
        for (var invalid : List.of(shortInv, tallInv, stacked)) {
            raw.put("Inventory", invalid); saucer.load(raw); saucer.tick();
            h.assertTrue(saucer.inventory.getSlots() == 9 && saucer.inventory.getStackInSlot(2).isEmpty() && saucer.invalidState(),
                    "invalid slots do not become live saucer work");
            h.assertTrue(saucer.saveWithoutMetadata().getCompound("Corrupt").get("Inventory").equals(invalid),
                    "both bottles and the exact malformed slot data remain recoverable");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void invalidSaucerJobAndCountersStayOpaqueAcrossSaves(GameTestHelper h) {
        BlockPos pos = h.absolutePos(new BlockPos(2, 2, 2));
        var saucer = (SauceMachineEntity) install(h, pos, SauceMachineContent.SAUCER.get());
        var sauce = NativeSauces.named("chilli_sauce");
        var paid = new CompoundTag(); paid.putInt("v", 1); paid.putInt("doses", 1); paid.putInt("progress", 20);
        paid.put("sauce", sauce.save());
        var bottles = new ListTag(); bottles.add(SauceBottleItem.full(sauce, 1).save(new CompoundTag()));
        paid.put("bottles", bottles);
        paid.put("food", new ItemStack(Items.BREAD).save(new CompoundTag()));
        var saved = saucer.saveWithoutMetadata(); saved.put("Job", paid.copy());
        saucer.load(saved);
        h.assertTrue(!saucer.invalidState() && saucer.busySaucer(), "control restores a valid finished food job");

        paid.put("food", new ItemStack(Items.DIAMOND).save(new CompoundTag()));
        saved.put("Job", paid); saved.putInt("Setting", 0); saved.putLong("WorkRemainder", 99L);
        var expectedOpaque = new CompoundTag();
        expectedOpaque.put("Job", paid.copy()); expectedOpaque.putInt("Setting", 0); expectedOpaque.putLong("WorkRemainder", 99L);
        for (int i = 0; i < 4; i++) {
            saucer.load(saved); saucer.tick(); saved = saucer.saveWithoutMetadata();
            h.assertTrue(saucer.invalidState() && !saucer.busySaucer() && saucer.inventory.getStackInSlot(3).isEmpty()
                    && saucer.inventory.getStackInSlot(4).isEmpty(), "non-food escrow never reaches work or payout");
            h.assertTrue(!saved.contains("Job") && saved.getInt("Setting") == 1 && saved.getInt("WorkRemainder") == 0
                    && saved.getCompound("Corrupt").equals(expectedOpaque), "one unchanged opaque payload and only safe active defaults");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void samePositionReplacementRejectsStaleMenus(GameTestHelper h) {
        BlockPos pos = h.absolutePos(new BlockPos(2, 2, 2));
        var viewer = player(h, pos);
        var builder = player(h, pos);
        for (Block block : List.of(KettleContent.KETTLE.get(), SauceMachineContent.MAKER.get(), SauceMachineContent.SAUCER.get())) {
            var original = install(h, pos, block);
            var menu = original instanceof KettleBlockEntity kettle ? new KettleMenu(1, viewer.getInventory(), kettle, kettle.data)
                    : ((SauceMachineEntity) original).createMenu(1, viewer.getInventory(), viewer);
            viewer.containerMenu = menu;
            h.assertTrue(menu.stillValid(viewer), "menu is usable while bound to the installed entity");
            h.getLevel().destroyBlock(pos, false, builder);
            var replacement = install(h, pos, block);
            ItemStack carried = block == SauceMachineContent.SAUCER.get() ? new ItemStack(Items.BREAD, 2) : chilli(2);
            menu.setCarried(carried.copy());
            menu.getSlot(menu.slots.size() - 1).set(carried.copy());
            menu.clicked(0, 0, ClickType.PICKUP, viewer);
            var shifted = menu.quickMoveStack(viewer, menu.slots.size() - 1);
            h.assertTrue(original != replacement && !menu.stillValid(viewer) && menu.getSlot(0).getItem().isEmpty()
                    && ItemStack.matches(menu.getCarried(), carried) && shifted.isEmpty()
                    && ItemStack.matches(menu.getSlot(menu.slots.size() - 1).getItem(), carried),
                    "neither click nor shift-click can deposit into the detached inventory");
            viewer.getInventory().clearContent();
            h.getLevel().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void survivalHarvestDropsExactlyOneMachine(GameTestHelper h) {
        BlockPos pos = h.absolutePos(new BlockPos(2, 2, 2));
        var player = player(h, pos);
        h.assertTrue(!player.isCreative() && !player.isSpectator(), "fixture actor is in survival");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
        var near = new AABB(pos).inflate(2);
        for (SauceMachineBlock block : List.of(SauceMachineContent.MAKER.get(), SauceMachineContent.SAUCER.get())) {
            for (boolean sick : new boolean[]{false, true}) {
                var machine = (SauceMachineEntity) install(h, pos, block);
                var raw = machine.saveWithoutMetadata();
                raw.put("Inventory", inventory(9, entry(block.saucer() ? 4 : 6, new ItemStack(Items.GLASS_BOTTLE, 3))));
                if (sick) raw.put("Corrupt", water("minecraft:lava", 125));
                machine.load(raw);
                h.getLevel().setBlockAndUpdate(pos, block.defaultBlockState().setValue(SauceMachineBlock.STAGE, 2));
                h.assertTrue(h.getLevel().getBlockEntity(pos) == machine && h.getLevel().getEntitiesOfClass(ItemEntity.class, near).isEmpty(),
                        "visual state change retains the entity without any drop");
                h.assertTrue(player.hasCorrectToolForDrops(h.getLevel().getBlockState(pos)), "pickaxe qualifies for machine harvest");
                h.assertTrue(player.gameMode.destroyBlock(pos), "survival mining with correct tool");
                var drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, near);
                var machines = drops.stream().map(ItemEntity::getItem).filter(item -> item.is(block.asItem())).toList();
                h.assertTrue(machines.size() == 1 && machines.get(0).getCount() == 1
                        && (machines.get(0).getTagElement("BlockEntityTag") != null) == sick,
                        "expected exactly one machine (quarantined=" + sick + "), got " + machines);
                h.assertTrue(drops.stream().filter(e -> e.getItem().is(Items.GLASS_BOTTLE)).mapToInt(e -> e.getItem().getCount()).sum() == 3,
                        "paid items are independent of machine loot");
                drops.forEach(ItemEntity::discard);
            }
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void registeredPacketFactoriesKeepExpectedVariantLayout(GameTestHelper h) {
        BlockPos pos = h.absolutePos(new BlockPos(2, 2, 2));
        var player = player(h, pos);
        for (var local : List.of(Blocks.AIR, Blocks.CHEST, SauceMachineContent.MAKER.get())) {
            var unrelated = install(h, pos, local);
            var packet = new FriendlyByteBuf(Unpooled.buffer());
            try {
                packet.writeBlockPos(pos);
                var menu = KettleContent.MENU.get().create(2, player.getInventory(), packet);
                h.assertTrue(menu.kettle() == null && menu.slots.size() == 44, "kettle open packet does not require a block entity");
                menu.initializeContents(3, Collections.nCopies(44, ItemStack.EMPTY), ItemStack.EMPTY);
                menu.setItem(6, 4, new ItemStack(Items.GLASS_BOTTLE)); menu.setData(1, 275);
                h.assertTrue(menu.getSlot(6).hasItem() && menu.inputMb() == 275
                        && (!(unrelated instanceof SauceMachineEntity machine) || machine.inventory.getStackInSlot(6).isEmpty()),
                        "kettle slots and data synchronize separately from the local block");
            } finally { packet.release(); }
        }
        for (boolean saucer : new boolean[]{false, true}) {
            var type = saucer ? SauceMachineContent.SAUCER_MENU.get() : SauceMachineContent.MAKER_MENU.get();
            for (var local : List.of(Blocks.AIR, Blocks.CHEST, saucer ? SauceMachineContent.MAKER.get() : SauceMachineContent.SAUCER.get())) {
                var other = install(h, pos, local);
                var packet = new FriendlyByteBuf(Unpooled.buffer());
                try {
                    packet.writeBlockPos(pos);
                    var menu = type.create(2, player.getInventory(), packet);
                    int machineSlots = saucer ? 5 : 9;
                    h.assertTrue(menu.saucer() == saucer && menu.slots.size() == machineSlots + 36 && menu.selections().isEmpty(),
                            "registered packet type alone defines slot layout and ghost source");
                    menu.initializeContents(3, Collections.nCopies(menu.slots.size(), ItemStack.EMPTY), ItemStack.EMPTY);
                    menu.setItem(machineSlots - 1, 4, new ItemStack(saucer ? Items.GLASS_BOTTLE : Items.BUCKET));
                    menu.setData(3, 7);
                    h.assertTrue(menu.getSlot(machineSlots - 1).hasItem() && menu.fourth() == 7
                            && (!(other instanceof SauceMachineEntity machine) || machine.inventory.getStackInSlot(machineSlots - 1).isEmpty()),
                            "slot/data packet changes menu preview, not the opposite block entity");
                } finally { packet.release(); }
            }
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void partialExtractionMarksSavedMachinesDirty(GameTestHelper h) {
        BlockPos pos = h.absolutePos(new BlockPos(2, 2, 2));
        var player = player(h, pos);
        for (Block block : List.of(KettleContent.KETTLE.get(), SauceMachineContent.MAKER.get())) {
            var machine = install(h, pos, block);
            var contents = machine instanceof KettleBlockEntity kettle ? kettle.inventory : ((SauceMachineEntity) machine).inventory;
            var menu = machine instanceof KettleBlockEntity kettle ? new KettleMenu(1, player.getInventory(), kettle, kettle.data)
                    : ((SauceMachineEntity) machine).createMenu(1, player.getInventory(), player);
            for (int i = 0; i < 36; i++) player.getInventory().setItem(i, new ItemStack(Items.COBBLESTONE,64));
            player.getInventory().setItem(0, new ItemStack(Items.GLASS_BOTTLE,63));
            contents.setStackInSlot(6,new ItemStack(Items.GLASS_BOTTLE,4));
            var chunk = h.getLevel().getChunkAt(pos);
            chunk.setUnsaved(false);
            try {
                h.assertTrue(!menu.quickMoveStack(player,6).isEmpty() && chunk.isUnsaved(), "a partial extraction dirties the saved chunk");
                machine.load(machine.saveWithoutMetadata());
                h.assertTrue(contents.getStackInSlot(6).getCount()==3 && player.getInventory().getItem(0).getCount()==64,
                        "one transferred bottle is neither duplicated nor lost in the serialized inventories");
            } finally { chunk.setUnsaved(true); }
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void paidEscrowIgnoresLaterPreparationRemoval(GameTestHelper h) {
        BlockPos pos = h.absolutePos(new BlockPos(2, 2, 2));
        var kettle = (KettleBlockEntity) install(h, pos, KettleContent.KETTLE.get());
        var maker = (SauceMachineEntity) install(h, pos.east(2), SauceMachineContent.MAKER.get());
        var prior = SpiceCatalog.preparations();
        var seed = new ResourceLocation("minecraft", "beetroot");
        var mapping = new SpiceCatalog.IngredientEquivalent("chilli",.5);
        try {
            var overlays = new java.util.HashMap<>(prior); overlays.put(seed.toString(),mapping);
            SpiceCatalog.configurePreparations(overlays);
            for (var contents : List.of(kettle.inventory,maker.inventory)) {
                contents.setStackInSlot(0,new ItemStack(Items.BEETROOT,8));
                contents.setStackInSlot(6,new ItemStack(Items.GLASS_BOTTLE,4));
            }
            for (var tank : List.of(kettle.water,maker.water)) tank.fill(new FluidStack(Fluids.WATER,1000), IFluidHandler.FluidAction.EXECUTE);
            h.assertTrue(kettle.reserve() && maker.configure(List.of(new SauceMachineEntity.Selection(seed,8))), "capture custom ingredient mapping");
            maker.tick();
            h.assertTrue(maker.batch()!=null, "maker reserves the same registered inputs");
            var pendingKettle = kettle.saveWithoutMetadata();
            var pendingMaker = maker.saveWithoutMetadata();
            var legacy = pendingKettle.getCompound("Batch").copy(); legacy.putInt("v",1); legacy.remove("paid_slots");
            h.assertTrue(ReservedSauceBatch.read(legacy).orElseThrow().save().getInt("v")==2,"version one reconciles before migration");
            SpiceCatalog.configurePreparations(prior);
            h.assertTrue(ReservedSauceBatch.read(legacy).isEmpty(),"unavailable version one mapping is not guessed");
            var malformed = pendingKettle.getCompound("Batch").copy();
            var invalid = new CompoundTag(); invalid.putString("id","missing_provider:paid"); invalid.putByte("Count",(byte)0);
            malformed.getList("ingredients", Tag.TAG_COMPOUND).set(5,invalid);
            h.assertTrue(ReservedSauceBatch.read(malformed).isEmpty(),"unknown stack cannot masquerade as an empty slot");
            kettle.load(pendingKettle); maker.load(pendingMaker);
            h.assertTrue(!kettle.invalidState() && !maker.invalidState() && kettle.batch()!=null && maker.batch()!=null
                    && kettle.batch().composition().equals(maker.batch().composition()), "both paid escrows load with their captured recipe");
            for (var data : List.of(pendingKettle,pendingMaker)) {
                var batch = data.getCompound("Batch"); batch.putInt("progress",1200); batch.putBoolean("finished",true);
                data.put("Inventory",inventory(data==pendingKettle ? 8 : 9,
                        entry(7,SauceBottleItem.full(NativeSauces.named("garlic_sauce"),16))));
            }
            kettle.load(pendingKettle); maker.load(pendingMaker);
            KettleBlockEntity.tick(h.getLevel(), pos, h.getLevel().getBlockState(pos), kettle); maker.tick();
            h.assertTrue(!kettle.invalidState() && !maker.invalidState() && kettle.batch().finished() && maker.batch().finished()
                    && kettle.inventory.getStackInSlot(7).getCount()==16 && maker.inventory.getStackInSlot(7).getCount()==16,
                    "blocked finished batches retain paid output without losing the full old slot");
        } finally { SpiceCatalog.configurePreparations(prior); }
        h.succeed();
    }

    private static net.minecraft.world.level.block.entity.BlockEntity install(GameTestHelper h, BlockPos pos, Block block) {
        h.getLevel().setBlockAndUpdate(pos, block.defaultBlockState());
        return h.getLevel().getBlockEntity(pos);
    }

    private static FakePlayer player(GameTestHelper h, BlockPos pos) {
        var fake = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "MachineRecovery"));
        fake.setPos(pos.getX() + .5, pos.getY(), pos.getZ() + 1.5);
        return fake;
    }

    private static ItemStack chilli(int count) { return new ItemStack(CultivationContent.item("chilli"), count); }
    private static CompoundTag recovery(ItemStack stack) { return stack.getTagElement("BlockEntityTag").getCompound("Corrupt"); }
    private static CompoundTag entry(int slot, ItemStack stack) {
        var entry = stack.save(new CompoundTag()); entry.putInt("Slot", slot); return entry;
    }
    private static CompoundTag inventory(int size, CompoundTag... entries) {
        var out = new CompoundTag(); out.putInt("Size", size);
        var items = new ListTag(); for (var entry : entries) items.add(entry);
        out.put("Items", items); return out;
    }
    private static CompoundTag water(String fluid, int amount) {
        var raw = new CompoundTag(); raw.putString("FluidName", fluid); raw.putInt("Amount", amount); return raw;
    }
    private static CompoundTag taggedWater() {
        var raw = water("minecraft:water", 500); var markers = new CompoundTag(); markers.putString("Original", "keep");
        raw.put("Tag", markers); return raw;
    }
}
