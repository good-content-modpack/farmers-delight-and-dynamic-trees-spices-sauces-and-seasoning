package com.bettercontent.betterspicyfarmers.cultivation;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.*;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.configurations.SimpleBlockConfiguration;
import net.minecraftforge.gametest.*;
import static com.bettercontent.betterspicyfarmers.cultivation.CultivationEcologyFixtures.*;

/** Mechanical invocation of actual loaded configured features. NOT ordinary natural new-chunk evidence. */
@GameTestHolder(MOD) @PrefixGameTestTemplate(false)
public final class WildCultivationGameTests {
    @GameTest(template="empty",timeoutTicks=60)
    public static void allNineWildRegistriesAndNativePlainsBiomeInjection(GameTestHelper h) {
        var l=h.getLevel();var access=l.registryAccess();
        for(var kind:PlantKind.values()) {
            var id=new ResourceLocation(MOD,"wild_"+kind.id);
            var configured=access.registryOrThrow(Registries.CONFIGURED_FEATURE).get(id);
            check(h,configured!=null && configured.feature() instanceof WildSpiceFeature,"Actual configured wild feature missing/wrong implementation: "+id);
            check(h,configured.config() instanceof SimpleBlockConfiguration,"Actual wild feature config is not native SimpleBlockConfiguration: "+id);
            var state=((SimpleBlockConfiguration)configured.config()).toPlace().getState(l.random,site(h));
            check(h,state.is(plant(kind)) && state.getValue(SpicePlantBlock.AGE)==3,"Native loaded feature state differs from canonical wild crop: "+id);
            check(h,access.registryOrThrow(Registries.PLACED_FEATURE).get(id)!=null,"Actual placed feature missing: "+id);
            var tag=access.registryOrThrow(Registries.BIOME).getTag(TagKey.create(Registries.BIOME,id));
            check(h,tag.isPresent() && tag.get().size()>0,"Wild biome tag empty/missing after native data load: "+id);
        }
        var mustard=ResourceKey.create(Registries.PLACED_FEATURE,new ResourceLocation(MOD,"wild_mustard"));
        var plains=access.registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.PLAINS).value();
        boolean injected=plains.getGenerationSettings().features().stream().anyMatch(set->set.stream().anyMatch(holder->holder.is(mustard)));
        check(h,injected,"Native Forge biome modifier did not inject actual placed wild_mustard into plains generation settings");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=120)
    public static void actualConfiguredMustardPlacesOnlyOnNativeValidSoil(GameTestHelper h) {
        var l=h.getLevel();var origin=site(h);List<BlockPos> candidates=new ArrayList<>();
        // The feature itself makes12 attempts within this8x8 footprint. Read native WG heights; never set a heightmap.
        for(int x=0;x<8;x++) for(int z=0;z<8;z++) {
            int wx=origin.getX()+x,wz=origin.getZ()+z;
            check(h,l.getChunk(wx>>4,wz>>4,ChunkStatus.FULL,false)!=null,"Mechanical feature fixture refuses unloaded target column");
            int y=l.getHeight(Heightmap.Types.WORLD_SURFACE_WG,wx,wz);
            check(h,y>l.getMinBuildHeight() && y+4<l.getMaxBuildHeight(),"Native WG surface outside testable build height");
            candidates.add(new BlockPos(wx,y,wz));
        }
        for(var p:candidates) {l.setBlock(p.below(),Blocks.DIRT.defaultBlockState(),3);l.setBlock(p,Blocks.AIR.defaultBlockState(),3);}
        // Native WG heights vary across canopy columns. Four corner patches leave middle-height
        // BiomeManager neighbors unpatched (retained RED81 selected snowy_taiga, not center plains).
        // Each bounded native patch covers that candidate's full jitter neighborhood, FULL,false only.
        check(h,candidates.size()==64,"Mechanical feature biome patch budget must remain exactly64");
        for(var p:candidates) biome(h,p,Biomes.PLAINS);
        // Side light, not overhead blocks in candidate columns: no fabricated native heightmap state.
        for(int i=0;i<8;i++) {
            l.setBlock(candidates.get(i).west(),Blocks.GLOWSTONE.defaultBlockState(),3);
            l.setBlock(candidates.get(56+i).east(),Blocks.GLOWSTONE.defaultBlockState(),3);
            l.setBlock(candidates.get(i*8).north(),Blocks.GLOWSTONE.defaultBlockState(),3);
            l.setBlock(candidates.get(i*8+7).south(),Blocks.GLOWSTONE.defaultBlockState(),3);
        }
        h.runAfterDelay(5,()->{
            for(var p:candidates) {
                String witness=candidateWitness(h,p);
                check(h,l.getHeight(Heightmap.Types.WORLD_SURFACE_WG,p.getX(),p.getZ())==p.getY(),"Mechanical setup changed native WG target height; structural fixture failure: "+witness);
                check(h,l.getBiome(p).is(Biomes.PLAINS) && l.getBiome(p).value().getBaseTemperature()==0.8f,"Mechanical candidate native biome selector was not patched: "+witness);
                check(h,l.getBlockState(p.below()).is(Blocks.DIRT) && plant(PlantKind.MUSTARD).defaultBlockState().canSurvive(l,p),"Mechanical candidate native soil cannot support mustard: "+witness);
                check(h,plant(PlantKind.MUSTARD).physicalEligible(l,p),"Mechanical feature candidate has unmet actual physical requirements at "+p+": "+witness);
            }
            var configured=l.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).get(new ResourceLocation(MOD,"wild_mustard"));
            check(h,configured!=null,"Actual mustard configured feature absent");
            boolean placed=configured.place(l,l.getChunkSource().getGenerator(),RandomSource.create(20261027L),origin);
            long count=candidates.stream().filter(p->l.getBlockState(p).is(plant(PlantKind.MUSTARD))).count();
            check(h,placed && count>0 && count<=12,"Actual bounded feature did not place1..12 native crops: "+count);
            for(var p:candidates) if(l.getBlockState(p).is(plant(PlantKind.MUSTARD))) {
                check(h,l.getBlockState(p).canSurvive(l,p) && l.getBlockState(p).getValue(SpicePlantBlock.AGE)==3,"Actual feature emitted invalid crop stage/soil");
            }
            for(var p:candidates) {l.setBlock(p,Blocks.AIR.defaultBlockState(),3);l.setBlock(p.below(),Blocks.STONE.defaultBlockState(),3);}
            boolean invalid=configured.place(l,l.getChunkSource().getGenerator(),RandomSource.create(20261027L),origin);
            check(h,!invalid && candidates.stream().noneMatch(p->l.getBlockState(p).is(plant(PlantKind.MUSTARD))),"Actual wild feature bypassed native invalid-soil rejection");
            com.mojang.logging.LogUtils.getLogger().info("BSF_WILD_FEATURE mechanical=true natural_new_chunk=false candidates=64 attempts=12 actualPlaced={}",count);h.succeed();
        });
    }
    /** Capture failure-tick native fields; retained save data alone cannot prove callback-time light. */
    private static String candidateWitness(GameTestHelper h,BlockPos p) {
        var l=h.getLevel();var kind=PlantKind.MUSTARD;var biome=l.getBiome(p);
        float temperature=biome.value().getBaseTemperature();int raw=l.getMaxLocalRawBrightness(p);
        var out=new com.google.gson.JsonObject();
        out.addProperty("phase","mechanical_candidate_before_feature");out.addProperty("gameTime",l.getGameTime());
        out.addProperty("dimension",l.dimension().location().toString());out.addProperty("pos",p.toShortString());
        out.addProperty("fullChunkLoaded",l.getChunk(p.getX()>>4,p.getZ()>>4,ChunkStatus.FULL,false)!=null);
        out.addProperty("actualBiome",biome.unwrapKey().map(k->k.location().toString()).orElse("unkeyed"));
        out.addProperty("baseTemperature",temperature);out.addProperty("rawLight",raw);
        out.addProperty("blockLight",l.getBrightness(net.minecraft.world.level.LightLayer.BLOCK,p));
        out.addProperty("skyLight",l.getBrightness(net.minecraft.world.level.LightLayer.SKY,p));
        out.addProperty("canSeeSky",l.canSeeSky(p));out.addProperty("state",l.getBlockState(p).toString());
        out.addProperty("soil",l.getBlockState(p.below()).toString());
        out.addProperty("canSurvive",plant(kind).defaultBlockState().canSurvive(l,p));
        out.addProperty("tooCold",temperature<kind.minTemperature);out.addProperty("tooHot",temperature>kind.maxTemperature);
        out.addProperty("tooDark",raw<kind.minLight);out.addProperty("tooBright",raw>kind.maxLight);
        out.addProperty("physicalEligible",plant(kind).physicalEligible(l,p));
        String json=out.toString();com.mojang.logging.LogUtils.getLogger().info("BSF_WILD_CANDIDATE {}",json);return json;
    }
    @GameTest(template="empty",timeoutTicks=60)
    public static void actualConfiguredFeatureRejectsNetherWithoutLoadingChunks(GameTestHelper h) {
        var nether=h.getLevel().getServer().getLevel(Level.NETHER);
        check(h,nether!=null,"Non-Overworld native gate fixture requires native Nether level; no replacement/fake dimension allowed");
        var configured=h.getLevel().registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).get(new ResourceLocation(MOD,"wild_mustard"));
        check(h,configured!=null,"Actual mustard configured feature absent");int before=nether.getChunkSource().getLoadedChunksCount();
        var target=new BlockPos(4,64,4);
        check(h,nether.ensureCanWrite(target),"Native configured-feature wrapper would reject target before exercising the custom dimension gate");
        boolean placed=configured.place(nether,nether.getChunkSource().getGenerator(),RandomSource.create(20261027L),target);
        check(h,!placed,"Wild cultivation feature generated outside Overworld");
        check(h,nether.getChunkSource().getLoadedChunksCount()==before,"Non-Overworld rejection loaded native chunks");h.succeed();
    }
}
