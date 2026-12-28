package com.goodcontent.spicesandseasoning.cultivation;

import com.mojang.authlib.GameProfile;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.util.*;

/** Nonshipping, bounded native setup/actions. Does not replace or modify the historical43 fixture. */
final class CultivationEcologyFixtures {
    static final String MOD="spices_and_seasoning";
    static void check(GameTestHelper h,boolean yes,String message) { if(!yes) h.fail(message); }
    static BlockPos site(GameTestHelper h) { return h.absolutePos(new BlockPos(4,2,4)); }
    static String xyz(BlockPos p) { return p.getX()+" "+p.getY()+" "+p.getZ(); }
    static void biome(GameTestHelper h,BlockPos p,ResourceKey<Biome> biome) {
        var level=h.getLevel();BlockPos a=p.offset(-4,-4,-4),b=p.offset(4,4,4);
        for(int x=a.getX()>>4;x<=b.getX()>>4;x++) for(int z=a.getZ()>>4;z<=b.getZ()>>4;z++)
            check(h,level.getChunk(x,z,ChunkStatus.FULL,false)!=null,"Ecology setup refuses unloaded chunk "+x+","+z);
        int changed=level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack()
            .withLevel(level).withPermission(4).withSuppressedOutput(),"fillbiome "+xyz(a)+" "+xyz(b)+" "+biome.location());
        check(h,changed>0 && level.getBiome(p).is(biome),"Actual biome setup failed at "+p+" target="+biome.location());
    }
    static BlockPos plot(GameTestHelper h,PlantKind kind,int age) { return plotAt(h,site(h),kind,age); }
    static BlockPos plotAt(GameTestHelper h,BlockPos p,PlantKind kind,int age) {
        var l=h.getLevel();biome(h,p,Biomes.PLAINS);
        for(int x=-2;x<=2;x++) for(int z=-2;z<=2;z++) for(int y=-1;y<=3;y++)
            l.setBlock(p.offset(x,y,z),(Math.abs(x)==2||Math.abs(z)==2||y==-1||y==3?Blocks.STONE:Blocks.AIR).defaultBlockState(),3);
        l.setBlock(p.below(),Blocks.DIRT.defaultBlockState(),3);
        l.setBlock(p.west().below(2),Blocks.STONE.defaultBlockState(),3);
        var water = kind == PlantKind.BLACK_PEPPER ? Blocks.STONE_STAIRS.defaultBlockState()
                .setValue(net.minecraft.world.level.block.StairBlock.FACING, Direction.EAST)
                .setValue(net.minecraft.world.level.block.StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.BOTTOM)
                .setValue(net.minecraft.world.level.block.StairBlock.SHAPE, net.minecraft.world.level.block.state.properties.StairsShape.STRAIGHT)
                .setValue(net.minecraft.world.level.block.StairBlock.WATERLOGGED, true) : Blocks.WATER.defaultBlockState();
        l.setBlock(p.west().below(),water,3);
        l.setBlock(p.east(),Blocks.OAK_LOG.defaultBlockState(),3);
        l.setBlock(p.north().below(),Blocks.DIRT.defaultBlockState(),3);
        l.setBlock(p.above(2),Blocks.STONE.defaultBlockState(),3);
        l.setBlock(p.above(3),Blocks.GLASS.defaultBlockState(),3);
        if(kind==PlantKind.WASABI || kind==PlantKind.GINGER) {
            l.setBlock(p.south(),Blocks.STONE.defaultBlockState(),3);
            l.setBlock(p.south().above(),Blocks.REDSTONE_TORCH.defaultBlockState(),3);
        } else l.setBlock(p.above(),Blocks.GLOWSTONE.defaultBlockState(),3);
        if(kind==PlantKind.BLACK_PEPPER) {
            l.setBlock(p.below(2),Blocks.DIRT.defaultBlockState(),3);
            l.setBlock(p.below(),plant(kind).defaultBlockState(),3);
        }
        l.setBlock(p,plant(kind).defaultBlockState().setValue(SpicePlantBlock.AGE,age),3);
        return p;
    }
    static SpicePlantBlock plant(PlantKind kind) { return (SpicePlantBlock)CultivationContent.block(kind.id+"_plant"); }
    static FakePlayer player(GameTestHelper h,String label) {
        var p=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"eco_"+label.substring(0,Math.min(11,label.length()))));
        p.setGameMode(GameType.SURVIVAL);return p;
    }
    static InteractionResult use(GameTestHelper h,FakePlayer player,BlockPos target,boolean sneak) {
        player.setShiftKeyDown(sneak);player.setPos(target.getX()+0.5,target.getY(),target.getZ()+1.5);
        return player.gameMode.useItemOn(player,h.getLevel(),player.getMainHandItem(),InteractionHand.MAIN_HAND,
            new BlockHitResult(Vec3.atCenterOf(target).add(0,0.5,0),Direction.UP,target,false));
    }
    static Map<String,Integer> drops(ServerLevel l,BlockPos p) {
        Map<String,Integer> result=new TreeMap<>();
        for(ItemEntity e:l.getEntitiesOfClass(ItemEntity.class,new AABB(p).inflate(2)))
            result.merge(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(e.getItem().getItem()).toString(),e.getItem().getCount(),Integer::sum);
        return result;
    }
    static void delta(GameTestHelper h,BlockPos p,Map<String,Integer> before,Map<String,Integer> expected) {
        Map<String,Integer> difference=new TreeMap<>(drops(h.getLevel(),p));
        before.forEach((id,n)->difference.merge(id,-n,Integer::sum));difference.values().removeIf(n->n==0);
        Map<String,Integer> qualified=new TreeMap<>();expected.forEach((id,n)->qualified.put(id.contains(":")?id:MOD+":"+id,n));
        check(h,difference.equals(qualified),"Native crop drops expected="+qualified+" actual="+difference);
    }
    static void witness(GameTestHelper h,BlockPos p,PlantKind kind,String phase) {
        var l=h.getLevel();
        com.mojang.logging.LogUtils.getLogger().info("BSF_ECOLOGY phase={} plant={} pos={} biome={} temp={} rawLight={} state={} eligible={}",
            phase,kind.id,p,l.getBiome(p).unwrapKey(),l.getBiome(p).value().getBaseTemperature(),l.getMaxLocalRawBrightness(p),l.getBlockState(p),plant(kind).eligible(l,p));
    }
    private CultivationEcologyFixtures() {}
}
