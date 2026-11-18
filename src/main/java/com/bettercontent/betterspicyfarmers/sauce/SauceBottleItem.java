package com.bettercontent.betterspicyfarmers.sauce;

import com.bettercontent.betterspicyfarmers.api.SpiceCatalog;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** Exactly five 50mB-equivalent splashes per full bottle. No absent-tag default or fluid capability. */
public final class SauceBottleItem extends Item {
    public static final String KEY = "better_spicy_farmers:sauce";
    public SauceBottleItem() { super(new Properties().stacksTo(16)); }
    public static ItemStack full(SauceComposition composition, int count) { return create(composition, 5, count); }
    public static ItemStack create(SauceComposition composition, int doses, int count) {
        if (count < 1 || count > 16) throw new IllegalArgumentException("Invalid bottle count");
        var value = new SauceBottleData.Contents(composition, doses);
        ItemStack stack = new ItemStack(SauceContent.BOTTLE.get(), count);
        stack.getOrCreateTag().put(KEY, SauceBottleData.encode(value));
        return stack;
    }
    public static Optional<SauceBottleData.Contents> read(ItemStack stack) {
        if (!stack.is(SauceContent.BOTTLE.get()) || !stack.hasTag()) return Optional.empty();
        return stack.getTag().contains(KEY, Tag.TAG_COMPOUND)
                ? SauceBottleData.decode(stack.getTag().getCompound(KEY)) : Optional.empty();
    }
    /** Debit a single physical bottle, never mutate the remaining stack. Caller owns its returned item. */
    public static Optional<ItemStack> afterSplash(ItemStack stack, int splashes) {
        if (splashes < 1 || splashes > 5) return Optional.empty();
        var contents = read(stack);
        if (contents.isEmpty() || contents.get().remainingDoses() < splashes) return Optional.empty();
        int remaining = contents.get().remainingDoses() - splashes;
        if (remaining == 0) return Optional.of(new ItemStack(net.minecraft.world.item.Items.GLASS_BOTTLE));
        ItemStack result = stack.copyWithCount(1);
        result.getOrCreateTag().put(KEY, SauceBottleData.encode(new SauceBottleData.Contents(contents.get().composition(), remaining)));
        return Optional.of(result);
    }
    @Override public Component getName(ItemStack stack) {
        var contents = read(stack);
        if (contents.isEmpty()) return Component.translatable("item.better_spicy_farmers.sauce_bottle.invalid");
        for (var profile : SpiceCatalog.sauces().values()) {
            if (namedMatch(contents.get().composition(), profile))
                return Component.translatable("item.better_spicy_farmers.sauce_bottle.named", Component.translatable("sauce_name.better_spicy_farmers." + profile.id()));
        }
        return Component.translatable("item.better_spicy_farmers.sauce_bottle");
    }
    private static boolean namedMatch(SauceComposition composition, SpiceCatalog.SauceProfile profile) {
        if (!composition.roots().keySet().equals(profile.ingredientEquivalents().keySet())) return false;
        for (var entry : profile.ingredientEquivalents().entrySet()) {
            if (!composition.roots().get(entry.getKey()).equivalentPerMb()
                    .equals(SauceComposition.Fraction.decimal(entry.getValue()).divide(profile.batchMb()))) return false;
        }
        return true;
    }
    @Override public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flags) {
        var contents = read(stack);
        if (contents.isEmpty()) {
            tooltip.add(Component.translatable("tooltip.better_spicy_farmers.sauce_bottle.invalid").withStyle(ChatFormatting.RED));
            return;
        }
        var value = contents.get();
        tooltip.add(Component.translatable("tooltip.better_spicy_farmers.sauce_bottle.splashes", value.remainingDoses()));
        tooltip.add(Component.translatable("tooltip.better_spicy_farmers.sauce_bottle.ingredients",
                value.composition().roots().keySet().stream().map(id -> Component.translatable("item.better_spicy_farmers." + id).getString())
                        .collect(java.util.stream.Collectors.joining(", "))));
        double units = value.composition().unitsPerMb() * 50;
        tooltip.add(Component.translatable("tooltip.better_spicy_farmers.sauce_bottle.spice",
                String.format(Locale.ROOT, "%.2f", units)));
        tooltip.add(Component.translatable("tooltip.better_spicy_farmers.sauce_bottle.heat",
                String.format(Locale.ROOT, "%.2f", com.bettercontent.betterspicyfarmers.core.SpiceMath.hpCost(units) / 2)));
        if (net.minecraft.client.gui.screens.Screen.hasShiftDown()) value.composition().roots().forEach((id, root) ->
                tooltip.add(Component.translatable("item.better_spicy_farmers." + id).append(Component.literal(": "
                        + root.equivalentPerMb().n() * 50 + "/" + root.equivalentPerMb().d()
                        + " equivalents/splash; potency " + root.potencyAtProduction().n() + "/" + root.potencyAtProduction().d()))));
    }
}
