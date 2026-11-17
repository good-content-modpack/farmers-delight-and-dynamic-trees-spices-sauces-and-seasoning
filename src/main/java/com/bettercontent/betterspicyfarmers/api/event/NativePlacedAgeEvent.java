package com.bettercontent.betterspicyfarmers.api.event;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.Event;

/** Synchronous after actual KC bite debit, BEFORE its paid nutrition event.
 * Heat may carry actual placed-item age onto this mutable bite; no new food is minted. */
public final class NativePlacedAgeEvent extends Event {
    private final ServerLevel level;
    private final BlockPos anchor;
    private final ItemStack bite;
    private final int before;
    public NativePlacedAgeEvent(ServerLevel level, BlockPos anchor, ItemStack bite, int before) {
        this.level = level; this.anchor = anchor.immutable(); this.bite = bite; this.before = before;
    }
    public ServerLevel level() { return level; }
    public BlockPos anchor() { return anchor; }
    public ItemStack bite() { return bite; }
    public int before() { return before; }
}
