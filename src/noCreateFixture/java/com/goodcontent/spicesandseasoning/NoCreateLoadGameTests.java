package com.goodcontent.spicesandseasoning;

import com.goodcontent.spicesandseasoning.kettle.KettleBlockEntity;
import com.goodcontent.spicesandseasoning.kettle.KettleContent;
import com.goodcontent.spicesandseasoning.sauce.SauceContent;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Separate mandatory-dependency native runtime; no Create fixture classes or Create mod. */
@GameTestHolder("spices_and_seasoning")
@PrefixGameTestTemplate(false)
public final class NoCreateLoadGameTests {
    @GameTest(templateNamespace="spices_and_seasoning",template="runtime_empty",timeoutTicks=90)
    public static void manualKettleAndBottleLoadWithoutOptionalMods(GameTestHelper h) {
        h.assertTrue(!ModList.get().isLoaded("create") && !ModList.get().isLoaded("nutrition_and_metabolism"),
                "test requires absent Create and absent optional Physiology runtime mods");
        h.assertTrue(ModList.get().isLoaded("farmersdelight") && ModList.get().isLoaded("dynamictrees"),
                "production mandatory dependencies must be present");
        h.assertTrue(SauceContent.BOTTLE.isPresent() && KettleContent.KETTLE.isPresent(),
                "bottle and manual kettle registered without Create");
        h.runAtTickTime(3,() -> {
            BlockPos pos=h.absolutePos(new BlockPos(2,2,2));
            h.getLevel().setBlock(pos.below(),Blocks.MAGMA_BLOCK.defaultBlockState(),3);
            h.getLevel().setBlock(pos,KettleContent.KETTLE.get().defaultBlockState(),3);
            h.assertTrue(h.getLevel().getBlockEntity(pos) instanceof KettleBlockEntity,
                    "native manual kettle block entity constructs without Create classes");
        });
        h.runAtTickTime(20,h::succeed);
    }
}
