package com.goodcontent.spicesandseasoning.tree;

import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Loaded-only support observation; unavailable neighbors cannot disprove support. */
enum CinnamonStoolSupport {
    LIVE, ABSENT, UNKNOWN;

    static CinnamonStoolSupport scan(BlockPos pos, Predicate<BlockPos> loaded, Predicate<BlockPos> isStool) {
        boolean unknown = false;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos trunk = pos.relative(side);
            if (!loaded.test(trunk)) unknown = true;
            else if (isStool.test(trunk)) return LIVE;
        }
        return unknown ? UNKNOWN : ABSENT;
    }
}
