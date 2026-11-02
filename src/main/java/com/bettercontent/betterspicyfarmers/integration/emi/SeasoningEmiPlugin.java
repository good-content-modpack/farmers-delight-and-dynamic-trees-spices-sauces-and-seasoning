package com.bettercontent.betterspicyfarmers.integration.emi;

import com.bettercontent.betterspicyfarmers.api.SpiceCatalog;
import com.bettercontent.betterspicyfarmers.sauce.SauceBottleItem;
import com.bettercontent.betterspicyfarmers.sauce.SauceContent;
import com.bettercontent.betterspicyfarmers.seasoning.*;
import dev.emi.emi.api.*;
import dev.emi.emi.api.recipe.*;
import dev.emi.emi.api.stack.*;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.*;

/** Native-evaluated first-dose examples, not a catalogue of every possible sauce mixture. */
@EmiEntrypoint
public final class SeasoningEmiPlugin implements EmiPlugin {
    @Override public void register(EmiRegistry registry) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        var crafting = new EmiRecipeCategory(id("seasoning"), EmiStack.of(Items.CRAFTING_TABLE));
        registry.addCategory(crafting);
        registry.addWorkstation(crafting, EmiStack.of(Items.CRAFTING_TABLE));
        var spoutId = new ResourceLocation("create", "spout");
        boolean hasSpout = ModList.get().isLoaded("create") && ForgeRegistries.ITEMS.containsKey(spoutId);
        var spouting = new EmiRecipeCategory(id("spout_seasoning"), EmiStack.of(Items.GLASS_BOTTLE));
        if (hasSpout) {
            registry.addCategory(spouting);
            registry.addWorkstation(spouting, EmiStack.of(ForgeRegistries.ITEMS.getValue(spoutId)));
        }
        // A newly crafted full bottle has no payload tag. Normalize via the actual fluid
        // capability so it matches an explicit 250 mB bottle while retaining partial states.
        var bottleComparison = Comparison.compareData(stack -> stack.getItemStack().copy()
                .getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.FLUID_HANDLER_ITEM)
                .map(handler -> handler.getFluidInTank(0).getAmount()).orElse(0));
        for (String sauce : SpiceCatalog.sauces().keySet()) registry.setDefaultComparison(SauceContent.bottle(sauce), bottleComparison);
        // Respect datapack removal/replacement, rather than constructing an unregistered recipe.
        var recipe = registry.getRecipeManager().getRecipes().stream()
                .filter(SeasoningRecipe.class::isInstance).map(SeasoningRecipe.class::cast).findFirst().orElse(null);
        for (var item : ForgeRegistries.ITEMS.getValues()) {
            ItemStack food = item.getDefaultInstance();
            if (!SpoutSeasoning.capacity(food) || registry.isStackDisabled(EmiStack.of(food))) continue;
            var foodId = ForgeRegistries.ITEMS.getKey(item);
            for (String sauce : new TreeSet<>(SpiceCatalog.sauces().keySet())) {
                String suffix = sauce + "/" + foodId.getNamespace() + "/" + foodId.getPath();
                if (recipe != null) {
                    var bottles = new ArrayList<EmiIngredient>();
                    ItemStack result = ItemStack.EMPTY;
                    for (int volume = SeasoningDose.DOSE_MB; volume <= SeasoningDose.MAX_MB; volume += SeasoningDose.DOSE_MB) {
                        var grid = grid();
                        grid.setItem(0, food.copy());
                        grid.setItem(1, SauceBottleItem.create(sauce, volume));
                        if (!recipe.matches(grid, level)) continue;
                        result = recipe.assemble(grid, level.registryAccess());
                        if (result.isEmpty()) continue;
                        bottles.add(EmiStack.of(grid.getItem(1)).comparison(bottleComparison)
                                .setRemainder(EmiStack.of(recipe.getRemainingItems(grid).get(1))));
                    }
                    if (!bottles.isEmpty() && !result.isEmpty()) registry.addRecipe(new Display(crafting,
                            id("/seasoning/" + suffix), EmiStack.of(food), EmiIngredient.of(bottles), EmiStack.of(result), false));
                }
                if (hasSpout) {
                    FluidStack fluid = new FluidStack(SauceContent.fluid(sauce), SeasoningDose.DOSE_MB);
                    ItemStack result = SpoutSeasoning.fill(SeasoningDose.DOSE_MB, food.copy(), fluid);
                    if (!result.isEmpty()) registry.addRecipe(new Display(spouting, id("/spout_seasoning/" + suffix),
                            EmiStack.of(food), EmiStack.of(SauceContent.fluid(sauce), SeasoningDose.DOSE_MB), EmiStack.of(result), true));
                }
            }
        }
    }
    private static ResourceLocation id(String path) { return new ResourceLocation("better_spicy_farmers", path); }
    private static CraftingContainer grid() {
        return new TransientCraftingContainer(new AbstractContainerMenu(null, 0) {
            @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
            @Override public boolean stillValid(Player player) { return true; }
        }, 2, 2);
    }
    private record Display(EmiRecipeCategory category, ResourceLocation id, EmiStack food,
                           EmiIngredient sauce, EmiStack output, boolean spout) implements EmiRecipe {
        @Override public EmiRecipeCategory getCategory() { return category; }
        @Override public ResourceLocation getId() { return id; }
        @Override public List<EmiIngredient> getInputs() { return List.of(food, sauce); }
        @Override public List<EmiStack> getOutputs() { return List.of(output); }
        @Override public boolean supportsRecipeTree() { return false; }
        @Override public int getDisplayWidth() { return 176; }
        @Override public int getDisplayHeight() { return 86; }
        @Override public void addWidgets(WidgetHolder widgets) {
            widgets.addSlot(food, 0, 0);
            widgets.addSlot(sauce, 24, 0).appendTooltip(Component.translatable(
                    spout ? "better_spicy_farmers.emi.fluid_dose" : "better_spicy_farmers.emi.bottle_dose"));
            widgets.addFillingArrow(52, 1, 60);
            widgets.addSlot(output, 90, 0).recipeContext(this);
            widgets.addText(Component.translatable("better_spicy_farmers.emi.dose"), 0, 28, 0x404040, false);
            widgets.addText(Component.translatable("better_spicy_farmers.emi.capacity"), 0, 42, 0x404040, false);
            widgets.addText(Component.translatable("better_spicy_farmers.emi.example"), 0, 56, 0x404040, false);
            widgets.addText(Component.translatable(spout ? "better_spicy_farmers.emi.spout" : "better_spicy_farmers.emi.grid"),
                    0, 70, 0x404040, false);
        }
    }
}
