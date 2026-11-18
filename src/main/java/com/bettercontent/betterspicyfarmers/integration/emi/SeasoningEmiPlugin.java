package com.bettercontent.betterspicyfarmers.integration.emi;

import com.bettercontent.betterspicyfarmers.api.SpiceCatalog;
import com.bettercontent.betterspicyfarmers.kettle.KettleBatch;
import com.bettercontent.betterspicyfarmers.kettle.KettleContent;
import com.bettercontent.betterspicyfarmers.sauce.SauceBottleItem;
import com.bettercontent.betterspicyfarmers.sauce.SauceComposition;
import com.bettercontent.betterspicyfarmers.sauce.SauceContent;
import com.bettercontent.betterspicyfarmers.seasoning.PlacedFoodAdapters;
import com.bettercontent.betterspicyfarmers.seasoning.SeasoningRecipe;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

/** Real batch inputs and recipe-evaluated seasoning examples; no sauce fluid or spout. */
@EmiEntrypoint
public final class SeasoningEmiPlugin implements EmiPlugin {
    @Override public void register(EmiRegistry registry) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        var seasoning = new EmiRecipeCategory(id("seasoning"), EmiStack.of(Items.CRAFTING_TABLE));
        var making = new EmiRecipeCategory(id("sauce_making"), EmiStack.of(KettleContent.KETTLE_ITEM.get()));
        registry.addCategory(seasoning);
        registry.addWorkstation(seasoning, EmiStack.of(Items.CRAFTING_TABLE));
        registry.addCategory(making);
        registry.addWorkstation(making, EmiStack.of(KettleContent.KETTLE_ITEM.get()));
        boolean create = ModList.get().isLoaded("create");
        if (create) CreateWorkstations.register(registry, making, seasoning);
        var recipe = registry.getRecipeManager().getRecipes().stream().filter(SeasoningRecipe.class::isInstance)
                .map(SeasoningRecipe.class::cast).findFirst().orElse(null);
        for (var profile : SpiceCatalog.sauces().values()) {
            // A named blend is only an example; actual mixtures and current potencies are captured at production.
            BatchDisplay batch = batchExample(making, profile, create);
            if (batch == null) continue;
            registry.addRecipe(batch);
            if (recipe == null) continue;
            SauceComposition composition = SauceBottleItem.read(batch.bottle().getItemStack()).orElseThrow().composition();
            for (Item item : ForgeRegistries.ITEMS.getValues()) {
                ItemStack food = item.getDefaultInstance();
                if ((!food.isEdible() && !PlacedFoodAdapters.isSupportedItem(food))
                        || registry.isStackDisabled(EmiStack.of(food))) continue;
                ResourceLocation foodId = ForgeRegistries.ITEMS.getKey(item);
                for (int doses = 1; doses <= 5; doses++) {
                    ItemStack bottle = SauceBottleItem.create(composition, doses, 1);
                    var grid = grid(); grid.setItem(0, food); grid.setItem(1, bottle);
                    if (!recipe.matches(grid, level)) continue;
                    ItemStack result = recipe.assemble(grid, level.registryAccess());
                    ItemStack remainder = recipe.getRemainingItems(grid).get(1);
                    if (result.isEmpty() || remainder.isEmpty()) continue;
                    registry.addRecipe(new SeasoningDisplay(seasoning,
                            id("/seasoning/" + profile.id() + "/" + foodId.getNamespace() + "/" + foodId.getPath() + "/" + doses),
                            EmiStack.of(food), EmiStack.of(bottle), EmiStack.of(result), EmiStack.of(remainder), create));
                }
            }
        }
    }

    private static BatchDisplay batchExample(EmiRecipeCategory category, SpiceCatalog.SauceProfile profile, boolean create) {
        List<KettleBatch.SlotInput> slots = new ArrayList<>();
        List<EmiIngredient> inputs = new ArrayList<>();
        inputs.add(EmiStack.of(Fluids.WATER, KettleBatch.VOLUME));
        inputs.add(EmiStack.of(Items.GLASS_BOTTLE, 4));
        for (var entry : profile.ingredientEquivalents().entrySet()) {
            double target = entry.getValue();
            int count = (int) target;
            if (target != count || count < 1 || count > 64 || slots.size() >= 6) return null;
            var id = new ResourceLocation(SauceContent.MOD, entry.getKey());
            var item = ForgeRegistries.ITEMS.getValue(id);
            var equivalent = SpiceCatalog.ingredient(id.toString()).orElse(null);
            if (item == null || item == Items.AIR || equivalent == null
                    || !equivalent.rootId().equals(entry.getKey()) || equivalent.rootEquivalents() != 1) return null;
            slots.add(new KettleBatch.SlotInput(entry.getKey(), 1, count));
            inputs.add(EmiStack.of(item, count));
        }
        while (slots.size() < 6) slots.add(new KettleBatch.SlotInput("!empty", 1, 0));
        KettleBatch.Consumption paid = KettleBatch.plan(slots, profile.ingredientEquivalents());
        if (paid == null) return null;
        SauceComposition composition = SauceComposition.of(slots, paid.counts(), SpiceCatalog.roots());
        return new BatchDisplay(category, id("/sauce_making/" + profile.id()), List.copyOf(inputs),
                EmiStack.of(SauceBottleItem.full(composition, 1), 4), create);
    }

    /** This class is not linked on the no-Create path. */
    private static final class CreateWorkstations {
        static void register(EmiRegistry registry, EmiRecipeCategory making, EmiRecipeCategory seasoning) {
            registry.addWorkstation(making, EmiStack.of(com.bettercontent.betterspicyfarmers.sauce.create.SauceMachineContent.MAKER_ITEM.get()));
            registry.addWorkstation(seasoning, EmiStack.of(com.bettercontent.betterspicyfarmers.sauce.create.SauceMachineContent.SAUCER_ITEM.get()));
        }
    }
    private static ResourceLocation id(String path) { return new ResourceLocation(SauceContent.MOD, path); }
    private static CraftingContainer grid() {
        return new TransientCraftingContainer(new AbstractContainerMenu(null, 0) {
            @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
            @Override public boolean stillValid(Player player) { return true; }
        }, 2, 2);
    }
    private record BatchDisplay(EmiRecipeCategory category, ResourceLocation id, List<EmiIngredient> inputs,
                                EmiStack bottle, boolean create) implements EmiRecipe {
        @Override public EmiRecipeCategory getCategory() { return category; }
        @Override public ResourceLocation getId() { return id; }
        @Override public List<EmiIngredient> getInputs() { return inputs; }
        @Override public List<EmiStack> getOutputs() { return List.of(bottle); }
        @Override public boolean supportsRecipeTree() { return false; }
        @Override public int getDisplayWidth() { return 176; }
        @Override public int getDisplayHeight() { return 100; }
        @Override public void addWidgets(WidgetHolder widgets) {
            for (int i = 0; i < inputs.size(); i++) widgets.addSlot(inputs.get(i), i * 22, 0);
            widgets.addFillingArrow(110, 1, 60);
            widgets.addSlot(bottle, 146, 0).recipeContext(this);
            widgets.addText(Component.translatable("better_spicy_farmers.emi.batch_water"), 0, 28, 0x404040, false);
            widgets.addText(Component.translatable("better_spicy_farmers.emi.batch_kettle"), 0, 42, 0x404040, false);
            widgets.addText(Component.translatable("better_spicy_farmers.emi.batch_heat"), 0, 56, 0x404040, false);
            if (create) {
                widgets.addText(Component.translatable("better_spicy_farmers.emi.batch_maker"), 0, 70, 0x404040, false);
                widgets.addText(Component.translatable("better_spicy_farmers.emi.batch_ghost"), 0, 84, 0x404040, false);
            }
        }
    }
    private record SeasoningDisplay(EmiRecipeCategory category, ResourceLocation id, EmiStack food,
                                    EmiStack sauce, EmiStack output, EmiStack remainder, boolean create) implements EmiRecipe {
        @Override public EmiRecipeCategory getCategory() { return category; }
        @Override public ResourceLocation getId() { return id; }
        @Override public List<EmiIngredient> getInputs() { return List.of(food, sauce); }
        @Override public List<EmiStack> getOutputs() { return List.of(output, remainder); }
        @Override public boolean supportsRecipeTree() { return false; }
        @Override public int getDisplayWidth() { return 176; }
        @Override public int getDisplayHeight() { return 100; }
        @Override public void addWidgets(WidgetHolder widgets) {
            widgets.addSlot(food, 0, 0); widgets.addSlot(sauce, 24, 0);
            widgets.addFillingArrow(52, 1, 60);
            widgets.addSlot(output, 90, 0).recipeContext(this);
            widgets.addSlot(remainder, 116, 0);
            widgets.addText(Component.translatable("better_spicy_farmers.emi.bottle_dose"), 0, 28, 0x404040, false);
            widgets.addText(Component.translatable("better_spicy_farmers.emi.capacity"), 0, 42, 0x404040, false);
            widgets.addText(Component.translatable("better_spicy_farmers.emi.grid"), 0, 56, 0x404040, false);
            if (create) {
                widgets.addText(Component.translatable("better_spicy_farmers.emi.saucer"), 0, 70, 0x404040, false);
                widgets.addText(Component.translatable("better_spicy_farmers.emi.saucer_power"), 0, 84, 0x404040, false);
            }
        }
    }
}
