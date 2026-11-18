package com.bettercontent.betterspicyfarmers.cultivation;

import java.util.Set;
import java.util.List;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraftforge.gametest.*;
import static com.bettercontent.betterspicyfarmers.cultivation.CultivationEcologyFixtures.*;

/** Real SS command + actual native bone-meal item use; mutations restored before each callback returns. */
@GameTestHolder(MOD) @PrefixGameTestTemplate(false)
public final class CultivationSeasonMatrixGameTests {
    @GameTest(template="empty",timeoutTicks=2200,batch="spicy_ecology_seasons")
    public static void allNineNativeSeasonProfilesAndWinterGreenhouse(GameTestHelper h) {
        check(h,net.minecraftforge.fml.ModList.get().isLoaded("sereneseasons"),"SS matrix requires actual SS; absent-profile qualification is separate");
        var all=EnumSet.allOf(PlantKind.class);
        check(h,Loaded.ORDER.size()==all.size() && EnumSet.copyOf(Loaded.ORDER).equals(all),
            "Season matrix order must contain every plant exactly once without duplicate/omission");
        Loaded.next(h,0);
    }
    private static final class Loaded {
        private static final int LIGHT_DEADLINE=200;
        // Low-light species first: no14-to5 crop-light transition from replacing glowstone with a torch.
        // Fifth RED showed stale native14 while ordinary save recorded5 at the SAME gameTime.
        private static final List<PlantKind> ORDER=List.of(PlantKind.WASABI,PlantKind.GINGER,
            PlantKind.CHILLI,PlantKind.BLACK_PEPPER,PlantKind.HORSERADISH,PlantKind.MUSTARD,
            PlantKind.GARLIC,PlantKind.ONION,PlantKind.SICHUAN_PEPPER);
        static void next(GameTestHelper h,int index) {
            if(index==ORDER.size()) {h.succeed();return;}
            // Nine bounded native-light waits fit within the 2200-tick fixture deadline.
            check(h,h.getTick()+(PlantKind.values().length-index)*LIGHT_DEADLINE<2200,
                "Season matrix cannot fit remaining bounded native light waits inside timeout2200; tick="+h.getTick());
            var kind=ORDER.get(index);var l=h.getLevel();var origin=site(h);
            int y=Math.max(origin.getY(),sereneseasons.init.ModConfig.fertility.undergroundFertilityLevel+8);
            check(h,y+16<l.getMaxBuildHeight(),"SS ecology matrix exceeds native build height");
            var p=plotAt(h,new BlockPos(origin.getX(),y,origin.getZ()),kind,0);
            if(kind==PlantKind.BLACK_PEPPER) {
                // Keep real source hydration but close its east exit into the live lower vine.
                // Bare source water destroyed that non-colliding stem in retained fourth81 RED.
                l.setBlock(p.west().below(),Blocks.STONE_STAIRS.defaultBlockState()
                    .setValue(StairBlock.FACING,Direction.EAST).setValue(StairBlock.HALF,Half.BOTTOM)
                    .setValue(StairBlock.SHAPE,StairsShape.STRAIGHT).setValue(StairBlock.WATERLOGGED,true),3);
            }
            l.setBlock(p.above(3),Blocks.STONE.defaultBlockState(),3);
            // Explicitly enqueue native relighting after assembling this temporary
            // enclosed plot; the GameTest world can retain stale chunk lighting
            // even when all block placements have completed.
            var light=l.getChunkSource().getLightEngine();
            light.checkBlock(p);
            light.checkBlock(p.above());
            light.checkBlock(p.south().above());
            light.checkBlock(p.above(2));
            long preparedAt=h.getTick();
            h.runAfterDelay(5,()->awaitNativeLight(h,kind,p,preparedAt,()->{
                check(h,plant(kind).physicalEligible(l,p),kind+" matrix must have valid native physical needs before season checks");
                var old=sereneseasons.api.season.SeasonHelper.getSeasonState(l).getSubSeason();
                var source=l.getServer().createCommandSourceStack().withLevel(l).withPermission(4).withSuppressedOutput();
                var player=player(h,kind.id);String[] seasons={"mid_spring","mid_summer","mid_autumn","mid_winter"};
                try {
                    for(String season:seasons) {
                        int result=l.getServer().getCommands().performPrefixedCommand(source,"season set "+season);
                        check(h,result>0 && sereneseasons.api.season.SeasonHelper.getSeasonState(l).getSubSeason().name().equalsIgnoreCase(season),"Actual SS command did not enter "+season);
                        l.setBlock(p,plant(kind).defaultBlockState(),3);
                        boolean expected=!season.equals("mid_winter") && (!season.equals("mid_summer") || !Set.of(PlantKind.WASABI,PlantKind.MUSTARD,PlantKind.GARLIC).contains(kind));
                        witness(h,p,kind,"matrix_"+season);
                        check(h,SeasonalGrowth.fertile(l,p,kind.id+"_plant")==expected,kind+" native seasonal tag eligibility wrong in "+season);
                        var state=l.getBlockState(p);
                        check(h,plant(kind).isValidBonemealTarget(l,p,state,false)==expected,kind+" target gate differs from native season in "+season);
                        check(h,plant(kind).isBonemealSuccess(l,l.random,p,state)==expected,kind+" automation success gate differs in "+season);
                        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BONE_MEAL));
                        use(h,player,p,false);
                        check(h,l.getBlockState(p).is(plant(kind)) && l.getBlockState(p).getValue(SpicePlantBlock.AGE)==(expected?1:0),kind+" actual bone-meal item bypassed/missed "+season);
                    }
                    // Still native winter. Greenhouse must relieve seasons, not bypass physical requirements.
                    l.setBlock(p,plant(kind).defaultBlockState(),3);l.setBlock(p.above(3),Blocks.GLASS.defaultBlockState(),3);
                    check(h,SeasonalGrowth.fertile(l,p,kind.id+"_plant") && plant(kind).eligible(l,p),kind+" native winter greenhouse exception missing");
                    player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BONE_MEAL));use(h,player,p,false);
                    check(h,l.getBlockState(p).getValue(SpicePlantBlock.AGE)==1,kind+" real winter greenhouse bone-meal item failed");
                } finally {
                    l.getServer().getCommands().performPrefixedCommand(source,"season set "+old.name().toLowerCase(java.util.Locale.ROOT));
                }
                next(h,index+1);
            }));
        }
        /** Observe ordinary engine progress only. Saved RED lighting did not prove callback-time latency. */
        private static void awaitNativeLight(GameTestHelper h,PlantKind kind,BlockPos p,long preparedAt,Runnable body) {
            var l=h.getLevel();long elapsed=h.getTick()-preparedAt;
            boolean loaded=true;
            for(int cx=(p.getX()-2)>>4;cx<=(p.getX()+2)>>4;cx++) for(int cz=(p.getZ()-2)>>4;cz<=(p.getZ()+2)>>4;cz++)
                loaded &= l.getChunk(cx,cz,net.minecraft.world.level.chunk.ChunkStatus.FULL,false)!=null;
            if(!loaded) {
                var logger=com.mojang.logging.LogUtils.getLogger();
                if(elapsed==5) logger.info("BSF_SEASON_LIGHT phase=initial plant={} pos={} elapsedTicks={} fullPlotLoaded=false nativeFieldsRead=false",kind.id,p,elapsed);
                logger.info("BSF_SEASON_LIGHT phase=final_unloaded_failure plant={} pos={} elapsedTicks={} fullPlotLoaded=false nativeFieldsRead=false",kind.id,p,elapsed);
            }
            check(h,loaded,"Season matrix light witness refuses unloaded plot; kind="+kind+" pos="+p+" elapsed="+elapsed);
            boolean low=kind==PlantKind.WASABI || kind==PlantKind.GINGER;int expected=low?5:14;
            var biome=l.getBiome(p);float temperature=biome.value().getBaseTemperature();
            var soil=l.getBlockState(p.below());var water=l.getFluidState(p.west().below());
            var lamp=l.getBlockState(low?p.south().above():p.above());
            boolean lampValid=low?lamp.is(Blocks.REDSTONE_TORCH) && lamp.getValue(net.minecraft.world.level.block.RedstoneTorchBlock.LIT)
                && l.getBlockState(p.above()).isAir():lamp.is(Blocks.GLOWSTONE);
            boolean soilValid=kind==PlantKind.BLACK_PEPPER?soil.is(plant(kind)) && l.getBlockState(p.below(2)).is(Blocks.DIRT)
                && soil.canSurvive(l,p.below()):soil.is(Blocks.DIRT);
            var waterPos=p.west().below();var waterBlock=l.getBlockState(waterPos);
            boolean containedWater=true;var flowFaces=new com.google.gson.JsonObject();
            if(kind==PlantKind.BLACK_PEPPER) {
                containedWater=waterBlock.is(Blocks.STONE_STAIRS) && waterBlock.getValue(StairBlock.WATERLOGGED)
                    && waterBlock.getValue(StairBlock.FACING)==Direction.EAST && waterBlock.getValue(StairBlock.HALF)==Half.BOTTOM
                    && waterBlock.getValue(StairBlock.SHAPE)==StairsShape.STRAIGHT;
                // Native FlowingFluid spreads down/horizontally, never up. Use its exact wall predicate.
                for(var direction:Direction.values()) if(direction!=Direction.UP) {
                    var destination=waterPos.relative(direction);
                    boolean occluded=Shapes.mergedFaceOccludes(waterBlock.getCollisionShape(l,waterPos),
                        l.getBlockState(destination).getCollisionShape(l,destination),direction);
                    flowFaces.addProperty(direction.getSerializedName(),occluded);containedWater &= occluded;
                }
            }
            boolean enclosure=true;
            for(int x=-2;x<=2;x++) for(int z=-2;z<=2;z++) for(int y=0;y<=3;y++)
                if(Math.abs(x)==2 || Math.abs(z)==2 || y==3) enclosure &= l.getBlockState(p.offset(x,y,z)).is(Blocks.STONE);
            boolean survival=plant(kind).defaultBlockState().canSurvive(l,p);
            boolean nonlight=biome.is(net.minecraft.world.level.biome.Biomes.PLAINS) && temperature==0.8f && soilValid && survival && containedWater
                && water.is(net.minecraft.tags.FluidTags.WATER) && water.isSource() && lampValid && enclosure
                && l.getBlockState(p.above(2)).is(Blocks.STONE) && l.getBlockState(p.east()).is(Blocks.OAK_LOG)
                && l.getBlockState(p.north()).isAir() && l.getBlockState(p.north().below()).is(Blocks.DIRT)
                && l.getBlockState(p).is(plant(kind));
            int block=l.getBrightness(net.minecraft.world.level.LightLayer.BLOCK,p);
            int sky=l.getBrightness(net.minecraft.world.level.LightLayer.SKY,p);int raw=l.getMaxLocalRawBrightness(p);
            boolean ready=block==expected && sky==0 && raw==expected;
            var out=new com.google.gson.JsonObject();
            out.addProperty("plant",kind.id);out.addProperty("pos",p.toShortString());out.addProperty("elapsedTicks",elapsed);
            out.addProperty("testTick",h.getTick());out.addProperty("gameTime",l.getGameTime());out.addProperty("fullPlotLoaded",loaded);
            out.addProperty("biome",biome.unwrapKey().map(k->k.location().toString()).orElse("unkeyed"));out.addProperty("temperature",temperature);
            out.addProperty("soil",soil.toString());out.addProperty("westWater",water.toString());out.addProperty("canSurvive",survival);
            out.addProperty("lowerSoil",l.getBlockState(p.below(2)).toString());out.addProperty("lowerCanSurvive",soil.canSurvive(l,p.below()));
            out.addProperty("westWaterBlock",waterBlock.toString());out.addProperty("westWaterIsSource",water.isSource());
            out.addProperty("containedWaterValid",containedWater);out.add("nativeFlowFacesOccluded",flowFaces);
            var plotChunk=l.getChunk(p.getX()>>4,p.getZ()>>4);
            out.addProperty("plotChunkLightCorrect",plotChunk.isLightCorrect());
            out.addProperty("lampEmission",lamp.getLightEmission(l,low?p.south().above():p.above()));
            out.addProperty("lamp",lamp.toString());out.addProperty("lampValid",lampValid);out.addProperty("enclosure",enclosure);
            out.addProperty("above",l.getBlockState(p.above()).toString());out.addProperty("roof2",l.getBlockState(p.above(2)).toString());
            out.addProperty("roof3",l.getBlockState(p.above(3)).toString());out.addProperty("expectedBlockLight",expected);
            out.addProperty("blockLight",block);out.addProperty("skyLight",sky);out.addProperty("rawLight",raw);
            out.addProperty("globalLightWork",l.getChunkSource().getLightEngine().hasLightWork());
            out.addProperty("nonlightValid",nonlight);out.addProperty("lightReady",ready);
            out.addProperty("tooCold",temperature<kind.minTemperature);out.addProperty("tooHot",temperature>kind.maxTemperature);
            out.addProperty("tooDark",raw<kind.minLight);out.addProperty("tooBright",raw>kind.maxLight);
            out.addProperty("physicalEligible",plant(kind).physicalEligible(l,p));
            var logger=com.mojang.logging.LogUtils.getLogger();String json=out.toString();
            if(elapsed==5) logger.info("BSF_SEASON_LIGHT phase=initial {}",json);
            if(!nonlight) {
                logger.info("BSF_SEASON_LIGHT phase=final_nonlight_failure {}",json);
                check(h,false,"Season matrix nonlight setup differs; no readiness retry: "+json);return;
            }
            if(ready && elapsed<=LIGHT_DEADLINE) {
                logger.info("BSF_SEASON_LIGHT phase=final_ready {}",json);body.run();return;
            }
            if(elapsed>=LIGHT_DEADLINE) {
                logger.info("BSF_SEASON_LIGHT phase=final_light_timeout {}",json);
                check(h,false,"Season matrix native light not ready within"+LIGHT_DEADLINE+" total ticks: "+json);return;
            }
            h.runAfterDelay(1,()->awaitNativeLight(h,kind,p,preparedAt,body));
        }
    }
}
