package com.bettercontent.betterspicyfarmers.cultivation;

import net.minecraft.gametest.framework.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.*;
import static com.bettercontent.betterspicyfarmers.cultivation.CultivationEcologyFixtures.*;

/** Real ItemNameBlockItem -> ServerPlayerGameMode placement, not setBlock-as-placement assertions. */
@GameTestHolder(MOD) @PrefixGameTestTemplate(false)
public final class CanonicalPlantingGameTests {
    private static void place(GameTestHelper h,PlantKind kind) {
        var p=plot(h,kind,0);var level=h.getLevel();
        level.setBlock(p,Blocks.AIR.defaultBlockState(),3);
        level.setBlock(p.below(),Blocks.DIRT.defaultBlockState(),3);
        var player=player(h,kind.id);player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(CultivationContent.item(kind.propagule),2));
        var before=drops(level,p);var result=use(h,player,p.below(),false);
        check(h,result.consumesAction(),kind+" canonical planting action failed: "+result);
        check(h,level.getBlockState(p).is(plant(kind)) && level.getBlockState(p).getValue(SpicePlantBlock.AGE)==0,kind+" canonical item planted wrong block/stage");
        check(h,level.getBlockState(p).canSurvive(level,p),kind+" canonical planting has invalid soil");
        check(h,player.getMainHandItem().getCount()==1,kind+" planting must consume exactly one actual propagule");
        delta(h,p,before,java.util.Map.of());
        use(h,player,p.below(),false);
        check(h,player.getMainHandItem().getCount()==1 && level.getBlockState(p).is(plant(kind)),kind+" occupied-site repeat duplicated/reconsumed planting");
        delta(h,p,before,java.util.Map.of());witness(h,p,kind,"canonicalPlacement");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40) public static void plantChilliConsumesRipeDerivedSeed(GameTestHelper h){place(h,PlantKind.CHILLI);}
    @GameTest(template="empty",timeoutTicks=40) public static void plantPepperConsumesBerry(GameTestHelper h){place(h,PlantKind.BLACK_PEPPER);}
    @GameTest(template="empty",timeoutTicks=40) public static void plantWasabiConsumesOffset(GameTestHelper h){place(h,PlantKind.WASABI);}
    @GameTest(template="empty",timeoutTicks=40) public static void plantHorseradishConsumesCrown(GameTestHelper h){place(h,PlantKind.HORSERADISH);}
    @GameTest(template="empty",timeoutTicks=40) public static void plantMustardConsumesCulinarySeed(GameTestHelper h){place(h,PlantKind.MUSTARD);}
    @GameTest(template="empty",timeoutTicks=40) public static void plantGingerConsumesCanonicalRhizome(GameTestHelper h){place(h,PlantKind.GINGER);}
    @GameTest(template="empty",timeoutTicks=40) public static void plantGarlicConsumesQuarterBulbClove(GameTestHelper h){place(h,PlantKind.GARLIC);}
    @GameTest(template="empty",timeoutTicks=40) public static void plantOnionConsumesSeed(GameTestHelper h){place(h,PlantKind.ONION);}
    @GameTest(template="empty",timeoutTicks=40) public static void plantSichuanConsumesNonSpiceSeed(GameTestHelper h){place(h,PlantKind.SICHUAN_PEPPER);}
    @GameTest(template="empty",timeoutTicks=60)
    public static void everyCanonicalPropaguleRejectsStoneWithoutConsumption(GameTestHelper h) {
        for(var kind:PlantKind.values()) {
            var p=plot(h,kind,0);var level=h.getLevel();level.setBlock(p,Blocks.AIR.defaultBlockState(),3);level.setBlock(p.below(),Blocks.STONE.defaultBlockState(),3);
            var player=player(h,kind.id);player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(CultivationContent.item(kind.propagule),2));
            var before=drops(level,p);use(h,player,p.below(),false);
            check(h,level.getBlockState(p).isAir(),kind+" canonical propagule planted on invalid native stone");
            check(h,player.getMainHandItem().getCount()==2,kind+" invalid-soil use consumed propagule");delta(h,p,before,java.util.Map.of());
        }
        h.succeed();
    }
}
