package com.bettercontent.betterspicyfarmers.cultivation;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.ModList;

public final class SeasonalGrowth {
    private SeasonalGrowth() {}
    public static boolean fertile(Level level, BlockPos pos, String blockPath) {
        return !ModList.get().isLoaded("sereneseasons") || SereneAdapter.fertile(level, pos,
            blockPath.contains(":") ? blockPath : "better_spicy_farmers:" + blockPath);
    }
    /** Isolated class loading keeps Serene Seasons optional. API inspected from pack 9.1.0.2. */
    private static final class SereneAdapter {
        static boolean fertile(Level level, BlockPos pos, String id) {
            if (sereneseasons.init.ModFertility.isCropFertile(id, level, pos)) return true;
            // SS 9.1.0.2's private isGlassAboveBlock has precisely this bounded tagged search.
            for (int y=1; y<=16; y++) {
                BlockPos above=pos.above(y);
                if (level.hasChunkAt(above) && level.getBlockState(above).is(sereneseasons.init.ModTags.Blocks.GREENHOUSE_GLASS)) return true;
            }
            return false;
        }
    }
}
