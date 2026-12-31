package com.goodcontent.spicesandseasoning.cultivation;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.Direction;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Actual MC state/item-use fixtures, not source-string assertions. Authored pending native execution. */
@GameTestHolder("spices_and_seasoning")
@PrefixGameTestTemplate(false)
public final class CultivationGameTests {
    private static final String MOD="spices_and_seasoning";
    private static void check(GameTestHelper h,boolean value,String message) { if(!value) h.fail(message); }
    private static net.minecraftforge.common.util.FakePlayer isolatedPlayer(GameTestHelper h,String label) {
        var profile=new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"Cult_"+label.substring(0,Math.min(10,label.length())));
        var player=FakePlayerFactory.get(h.getLevel(),profile);
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.setShiftKeyDown(false);
        return player;
    }
    private static java.util.Map<String,Object> receiptFields(Object... pairs) {
        var result=new java.util.TreeMap<String,Object>();
        for(int i=0;i<pairs.length;i+=2) result.put((String)pairs[i],pairs[i+1]);
        return result;
    }
    private static java.util.List<Integer> coordinates(BlockPos p) { return java.util.List.of(p.getX(),p.getY(),p.getZ()); }
    /** Observability only. Read precisely the production rule's bounded neighborhood; never load a chunk. */
    private static String physicalReceipt(net.minecraft.server.level.ServerLevel level,BlockPos pos,PlantKind kind,String label) {
        var receipt=receiptFields("label",label,"plant",kind.id,"pos",coordinates(pos),"gameTime",level.getGameTime(),"loaded",level.hasChunkAt(pos));
        if(level.hasChunkAt(pos)) {
            var state=level.getBlockState(pos);var soil=level.getBlockState(pos.below());
            boolean moisture=soil.is(Blocks.FARMLAND) && soil.getValue(net.minecraft.world.level.block.FarmBlock.MOISTURE)>0;
            boolean support=false,space=false;
            var neighbors=new java.util.TreeMap<String,Object>();
            for(Direction direction:java.util.List.of(Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST)) {
                BlockPos p=pos.relative(direction);boolean loaded=level.hasChunkAt(p);
                var detail=receiptFields("loaded",loaded,"pos",coordinates(p),"belowPos",coordinates(p.below()),"offset",java.util.List.of(direction.getStepX(),0,direction.getStepZ()),"horizontalDistance",1,"belowVerticalDistance",1);
                if(loaded) {
                    var adjacent=level.getBlockState(p);var below=level.getBlockState(p.below());
                    var fluid=level.getFluidState(p);var belowFluid=level.getFluidState(p.below());
                    boolean adjacentWater=fluid.is(net.minecraft.tags.FluidTags.WATER);
                    boolean belowWater=belowFluid.is(net.minecraft.tags.FluidTags.WATER);
                    boolean hydrated=adjacent.is(Blocks.FARMLAND) && adjacent.getValue(net.minecraft.world.level.block.FarmBlock.MOISTURE)>0;
                    boolean supported=adjacent.is(net.minecraft.tags.BlockTags.LOGS) || adjacent.is(net.minecraft.tags.BlockTags.LEAVES)
                        || adjacent.is(Blocks.SCAFFOLDING) || adjacent.is(net.minecraft.tags.BlockTags.FENCES);
                    boolean available=adjacent.isAir() && (below.is(net.minecraft.tags.BlockTags.DIRT) || below.is(Blocks.FARMLAND));
                    moisture|=adjacentWater || belowWater || hydrated;support|=supported;space|=available;
                    detail.putAll(receiptFields("block",adjacent.toString(),"belowBlock",below.toString(),"fluid",fluid.toString(),
                        "fluidId",net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(fluid.getType()).toString(),"belowFluid",belowFluid.toString(),
                        "belowFluidId",net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(belowFluid.getType()).toString(),
                        "adjacentWater",adjacentWater,"belowWater",belowWater,"hydratedFarmland",hydrated,"support",supported,"capacity",available));
                }
                neighbors.put(direction.getName(),detail);
            }
            float temperature=level.getBiome(pos).value().getBaseTemperature();int raw=level.getMaxLocalRawBrightness(pos);
            receipt.putAll(receiptFields("biome",level.getBiome(pos).unwrapKey().map(k->k.location().toString()).orElse("unkeyed"),
                "baseTemperature",temperature,"rawBrightness",raw,"blockBrightness",level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK,pos),
                "skyBrightness",level.getBrightness(net.minecraft.world.level.LightLayer.SKY,pos),"skyDarken",level.getSkyDarken(),
                "canSeeSky",level.canSeeSky(pos),"site",state.toString(),"soil",soil.toString(),"canSurvive",state.canSurvive(level,pos),
                "moisture",moisture,"support",support,"space",space,"neighbors",neighbors,
                "profile",receiptFields("minTemperature",kind.minTemperature,"maxTemperature",kind.maxTemperature,"minLight",kind.minLight,"maxLight",kind.maxLight,
                    "requiresMoisture",kind.wet,"requiresSupport",kind.supported,"requiresCapacity",kind.capacity,"horizontalRadius",1,"neighborCount",4,"belowDepth",1),
                "causes",receiptFields("tooCold",temperature<kind.minTemperature,"tooHot",temperature>kind.maxTemperature,"tooDark",raw<kind.minLight,"tooBright",raw>kind.maxLight,
                    "missingMoisture",kind.wet&&!moisture,"missingSupport",kind.supported&&!support,"missingCapacity",kind.capacity&&!space),
                "independentPhysical",kind.physical(temperature,raw,moisture,support,space)));
        }
        String json=new com.google.gson.Gson().toJson(receipt);
        com.mojang.logging.LogUtils.getLogger().info("BSF_CULTIVATION_PHYSICAL {}",json);
        return json;
    }
    private static String commandCoordinates(BlockPos p) { return p.getX()+" "+p.getY()+" "+p.getZ(); }
    private static void setNativeBiome(GameTestHelper h,BlockPos pos,
        net.minecraft.resources.ResourceKey<net.minecraft.world.level.biome.Biome> target,float expectedTemperature) {
        var level=h.getLevel();
        BlockPos from=pos.offset(-4,-4,-4),to=pos.offset(4,4,4);
        // Vanilla fillbiome quantizes to quart-cell origins. Precheck its exact intersecting chunk range.
        int minX=(from.getX()>>2)<<2,maxX=(to.getX()>>2)<<2;
        int minZ=(from.getZ()>>2)<<2,maxZ=(to.getZ()>>2)<<2;
        for(int cx=minX>>4;cx<=maxX>>4;cx++) for(int cz=minZ>>4;cz<=maxZ>>4;cz++)
            check(h,level.getChunk(cx,cz,net.minecraft.world.level.chunk.ChunkStatus.FULL,false)!=null,
                "Native climate setup requires already FULL chunk "+cx+","+cz+" at "+pos+"; refusing to load it");
        String command="fillbiome "+commandCoordinates(from)+" "+commandCoordinates(to)+" "+target.location();
        var source=level.getServer().createCommandSourceStack().withLevel(level).withPermission(4).withSuppressedOutput();
        int changed=level.getServer().getCommands().performPrefixedCommand(source,command);
        check(h,changed>0,"Native climate setup command changed no biome cells: "+command);
        var actual=level.getBiome(pos);float temperature=actual.value().getBaseTemperature();
        String witness=new com.google.gson.Gson().toJson(receiptFields("pos",coordinates(pos),"from",coordinates(from),"to",coordinates(to),
            "requestedBiome",target.location().toString(),"actualBiome",actual.unwrapKey().map(k->k.location().toString()).orElse("unkeyed"),
            "baseTemperature",temperature,"expectedTemperature",expectedTemperature,"changedCells",changed,"gameTime",level.getGameTime()));
        com.mojang.logging.LogUtils.getLogger().info("BSF_CULTIVATION_NATIVE_BIOME {}",witness);
        check(h,actual.is(target),"Native biome command failed site biome witness: "+witness);
        check(h,Float.compare(temperature,expectedTemperature)==0,"Native biome temperature witness mismatch: "+witness);
    }
    private static BlockPos setup(GameTestHelper h,PlantKind kind) {
        return setupAt(h,kind,h.absolutePos(new BlockPos(4,2,4)));
    }
    private static BlockPos setupAt(GameTestHelper h,PlantKind kind,BlockPos p) {
        var level=h.getLevel();
        setNativeBiome(h,p,net.minecraft.world.level.biome.Biomes.PLAINS,0.8f);
        // Opaque enclosure makes physical-light assertions independent of the fixture clock/weather.
        for(int x=-2;x<=2;x++) for(int z=-2;z<=2;z++) for(int y=-1;y<=3;y++) {
            boolean shell=Math.abs(x)==2 || Math.abs(z)==2 || y==-1 || y==3;
            level.setBlock(p.offset(x,y,z),(shell?Blocks.STONE:Blocks.AIR).defaultBlockState(),3);
        }
        level.setBlock(p.below(),Blocks.DIRT.defaultBlockState(),3);
        // Native water remains adjacent below the planting plane, physically contained by soil/stone.
        // Same-Y free water flowed into and destroyed the non-waterloggable crop in the preserved RED run.
        level.setBlock(p.west().below(2),Blocks.STONE.defaultBlockState(),3);
        level.setBlock(p.west().below(),Blocks.WATER.defaultBlockState(),3);
        level.setBlock(p.east(),Blocks.OAK_LOG.defaultBlockState(),3);
        level.setBlock(p.north().below(),Blocks.DIRT.defaultBlockState(),3);
        // Native greenhouse exception, including a roof beyond intervening opaque blocks.
        level.setBlock(p.above(3),Blocks.GLASS.defaultBlockState(),3);
        level.setBlock(p.above(2),Blocks.STONE.defaultBlockState(),3);
        if(kind==PlantKind.WASABI || kind==PlantKind.GINGER) {
            // Supported native torch gives approximately5 blocklight at p: ginger4..12, wasabi0..9.
            level.setBlock(p.south(),Blocks.STONE.defaultBlockState(),3);
            level.setBlock(p.south().above(),Blocks.REDSTONE_TORCH.defaultBlockState(),3);
        } else level.setBlock(p.above(),Blocks.GLOWSTONE.defaultBlockState(),3);
        level.setBlock(p,CultivationContent.block(kind.id+"_plant").defaultBlockState(),3);
        return p;
    }
    private static void pepperHarvestReceipt(net.minecraft.server.level.ServerLevel level,BlockPos p,String phase,
        net.minecraft.world.InteractionResult interaction) {
        var plant=(SpicePlantBlock)CultivationContent.block("black_pepper_plant");
        var upper=level.getBlockState(p);var lower=level.getBlockState(p.below());var root=level.getBlockState(p.below(2));
        var adjacent=new java.util.TreeMap<String,Object>();
        for(Direction direction:java.util.List.of(Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST)) {
            BlockPos neighbor=p.relative(direction);boolean loaded=level.hasChunkAt(neighbor);
            var detail=receiptFields("loaded",loaded,"pos",coordinates(neighbor),"belowPos",coordinates(neighbor.below()));
            if(loaded) detail.putAll(receiptFields("block",level.getBlockState(neighbor).toString(),"belowBlock",level.getBlockState(neighbor.below()).toString(),
                "water",level.getFluidState(neighbor).is(net.minecraft.tags.FluidTags.WATER),
                "belowWater",level.getFluidState(neighbor.below()).is(net.minecraft.tags.FluidTags.WATER),
                "fluid",net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(level.getFluidState(neighbor).getType()).toString(),
                "belowFluid",net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(level.getFluidState(neighbor.below()).getType()).toString()));
            adjacent.put(direction.getName(),detail);
        }
        var fields=receiptFields("phase",phase,"gameTime",level.getGameTime(),"upperPos",coordinates(p),"lowerPos",coordinates(p.below()),"rootPos",coordinates(p.below(2)),
            "upper",upper.toString(),"lower",lower.toString(),"root",root.toString(),"upperIsPepper",upper.is(plant),"lowerIsPepper",lower.is(plant),
            "upperActualCanSurvive",upper.canSurvive(level,p),"lowerActualCanSurvive",lower.canSurvive(level,p.below()),
            "upperPepperCanSurvive",plant.defaultBlockState().canSurvive(level,p),"lowerPepperCanSurvive",plant.defaultBlockState().canSurvive(level,p.below()),
            "localItemCount",count(level,p),"interaction",interaction==null?"not_invoked":interaction.name(),"adjacent",adjacent);
        com.mojang.logging.LogUtils.getLogger().info("BSF_PEPPER_HARVEST {}",new com.google.gson.Gson().toJson(fields));
    }
    // The default batch constructs many enclosures at once. Five ticks alone
    // don't guarantee that the threaded light engine has processed this lamp.
    private static void afterLamp(GameTestHelper h, BlockPos p, PlantKind kind, Runnable test) {
        boolean torch = kind == PlantKind.WASABI || kind == PlantKind.GINGER;
        var engine = h.getLevel().getChunkSource().getLightEngine();
        engine.checkBlock(torch ? p.south().above() : p.above());
        engine.tryScheduleUpdate();
        h.runAfterDelay(5, () -> awaitLamp(h, p, torch ? 5 : 14, test));
    }
    private static void awaitLamp(GameTestHelper h, BlockPos p, int expected, Runnable test) {
        var level = h.getLevel();
        int observed = level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, p);
        if (observed != expected && h.getTick() < 60) {
            level.getChunkSource().getLightEngine().tryScheduleUpdate();
            h.runAfterDelay(1, () -> awaitLamp(h, p, expected, test));
            return;
        }
        check(h, observed == expected, "Fixture lamp at " + p + " expected " + expected + " but saw " + observed
            + " tick=" + h.getTick() + " overhead=" + level.getBlockState(p.above())
            + " overheadLight=" + level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, p.above()));
        test.run();
    }
    private static void growthAndHarvest(GameTestHelper h,PlantKind kind) {
        BlockPos p=setup(h,kind);
        var level=h.getLevel();
        var plant=(SpicePlantBlock)CultivationContent.block(kind.id+"_plant");
        afterLamp(h,p,kind,()->{
            String observed=physicalReceipt(level,p,kind,"growthAndHarvest");
            check(h,plant.physicalEligible(level,p),kind+" fixture physical requirements not satisfied; "+observed);
            check(h,plant.eligible(level,p),kind+" greenhouse fertility not honored");
            var state=level.getBlockState(p);
            check(h,plant.isValidBonemealTarget(level,p,state,false),kind+" eligible bonemeal denied");
            plant.performBonemeal(level,level.random,p,state);
            check(h,level.getBlockState(p).getValue(SpicePlantBlock.AGE)==1,kind+" actual bonemeal did not advance exactly one stage");
            int pepperItemsBeforeSupport=kind==PlantKind.BLACK_PEPPER?count(level,p):-1;
            if(kind==PlantKind.BLACK_PEPPER) {
                pepperHarvestReceipt(level,p,"beforeLowerPlacement",null);
                // Native RED receipts proved the inserted lower stem had AIR beneath it and self-broke.
                level.setBlock(p.below(2),Blocks.DIRT.defaultBlockState(),3);
                level.setBlock(p.below(),plant.defaultBlockState(),3);
                pepperHarvestReceipt(level,p,"afterLowerPlacement",null);
                check(h,level.getBlockState(p.below()).is(plant) && level.getBlockState(p.below()).canSurvive(level,p.below()),
                    "Native rooted lower pepper stem is absent or cannot survive");
                pepperHarvestReceipt(level,p,"beforeRipePlacement",null);
            }
            level.setBlock(p,plant.defaultBlockState().setValue(SpicePlantBlock.AGE,7),3);
            if(kind==PlantKind.BLACK_PEPPER) {
                pepperHarvestReceipt(level,p,"afterRipePlacement",null);
                check(h,level.getBlockState(p.below()).is(plant) && level.getBlockState(p.below()).canSurvive(level,p.below()),
                    "Native lower pepper stem did not persist through ripe upper placement");
            }
            var player=isolatedPlayer(h,kind.id);
            player.setPos(p.getX()+0.5,p.getY(),p.getZ()+1.5);
            player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            player.setShiftKeyDown(false);
            int before=count(level,p);
            var hit=new BlockHitResult(p.getCenter(),Direction.UP,p,false);
            var ripe=level.getBlockState(p);
            if(kind==PlantKind.BLACK_PEPPER) {
                pepperHarvestReceipt(level,p,"beforeNativeUse",null);
                check(h,ripe.is(plant) && ripe.getValue(SpicePlantBlock.AGE)==7 && ripe.canSurvive(level,p),
                    "Native ripe upper pepper stem is absent or cannot survive before actual use");
                check(h,level.getBlockState(p.below()).is(plant) && level.getBlockState(p.below()).canSurvive(level,p.below()),
                    "Native upper pepper stem is not productive above a surviving lower stem");
                check(h,before==pepperItemsBeforeSupport,"Native pepper fixture support preparation spuriously emitted items before harvest");
            }
            var interaction=player.gameMode.useItemOn(player,level,player.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
            int after=count(level,p);
            if(kind==PlantKind.BLACK_PEPPER) pepperHarvestReceipt(level,p,"afterNativeUse",interaction);
            check(h,after>before,kind+" native item use emitted no harvest");
            check(h,!plant.harvest(level,p,ripe,false),kind+" stale automation state accepted");
            check(h,count(level,p)==after,kind+" stale automation state duplicated harvest");
            if(level.getBlockState(p).is(plant)) {
                player.gameMode.useItemOn(player,level,player.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
                check(h,count(level,p)==after,kind+" repeated same-state use duplicated harvest");
            }
            h.succeed();
        });
    }
    private static int count(net.minecraft.server.level.ServerLevel level,BlockPos p) {
        return level.getEntitiesOfClass(ItemEntity.class,new AABB(p).inflate(2)).stream().mapToInt(e->e.getItem().getCount()).sum();
    }
    @GameTest(templateNamespace=MOD,template="empty",timeoutTicks=80) public static void chilli(GameTestHelper h){growthAndHarvest(h,PlantKind.CHILLI);}
    @GameTest(templateNamespace=MOD,template="empty",timeoutTicks=80) public static void pepper(GameTestHelper h){growthAndHarvest(h,PlantKind.BLACK_PEPPER);}
    @GameTest(templateNamespace=MOD,template="empty",timeoutTicks=80) public static void wasabi(GameTestHelper h){growthAndHarvest(h,PlantKind.WASABI);}
    @GameTest(templateNamespace=MOD,template="empty",timeoutTicks=80) public static void horseradish(GameTestHelper h){growthAndHarvest(h,PlantKind.HORSERADISH);}
    @GameTest(templateNamespace=MOD,template="empty",timeoutTicks=80) public static void mustard(GameTestHelper h){growthAndHarvest(h,PlantKind.MUSTARD);}
    @GameTest(templateNamespace=MOD,template="empty",timeoutTicks=80) public static void ginger(GameTestHelper h){growthAndHarvest(h,PlantKind.GINGER);}
    @GameTest(templateNamespace=MOD,template="empty",timeoutTicks=80) public static void garlic(GameTestHelper h){growthAndHarvest(h,PlantKind.GARLIC);}
    @GameTest(templateNamespace=MOD,template="empty",timeoutTicks=80) public static void onion(GameTestHelper h){growthAndHarvest(h,PlantKind.ONION);}
    @GameTest(templateNamespace=MOD,template="empty",timeoutTicks=80) public static void sichuan(GameTestHelper h){growthAndHarvest(h,PlantKind.SICHUAN_PEPPER);}
    @GameTest(templateNamespace=MOD,template="empty",timeoutTicks=50)
    public static void maturePepperRetriesWithLateWaterAndSupportWithoutGrowingAFourthStem(GameTestHelper h) {
        var root = setup(h,PlantKind.BLACK_PEPPER);
        var level = h.getLevel();
        var plant = (SpicePlantBlock) CultivationContent.block("black_pepper_plant");
        var mature = plant.defaultBlockState().setValue(SpicePlantBlock.AGE,7);
        var farmland = Blocks.FARMLAND.defaultBlockState();
        level.setBlock(root.below(),farmland,3);
        level.setBlock(root.west().below(),Blocks.STONE.defaultBlockState(),3);
        for (int i=1;i<=3;i++) level.setBlock(root.above(i),Blocks.AIR.defaultBlockState(),3);
        level.setBlock(root.above(4),Blocks.GLASS.defaultBlockState(),3);
        level.setBlock(root.south().above(2),Blocks.GLOWSTONE.defaultBlockState(),3);
        level.setBlock(root,mature,3);
        var grow = new net.minecraft.world.level.levelgen.LegacyRandomSource(2) {
            @Override public int nextInt(int bound) { return 0; }
        };
        h.runAfterDelay(5,() -> {
            plant.randomTick(mature,level,root,grow);
            check(h,level.isEmptyBlock(root.above()),"Dry mature pepper cannot extend");
            level.setBlock(root.below(),farmland.setValue(net.minecraft.world.level.block.FarmBlock.MOISTURE,7),3);
            plant.randomTick(mature,level,root,grow);
            check(h,level.isEmptyBlock(root.above()),"Root hydration cannot replace lateral upper support");
            for (int i=1;i<=3;i++) level.setBlock(root.east().above(i),Blocks.OAK_LOG.defaultBlockState(),3);
            plant.randomTick(mature,level,root,grow);
            check(h,level.getBlockState(root)==mature && level.getBlockState(root.above()).is(plant),"A mature vine extends using only its root's hydrated soil");
            level.setBlock(root.above(),mature,3);
            plant.randomTick(mature,level,root.above(),grow);
            check(h,level.getBlockState(root.above(2)).is(plant),"Water reaches the third segment");
            level.setBlock(root.above(2),mature,3);
            plant.randomTick(mature,level,root.above(2),grow);
            check(h,level.isEmptyBlock(root.above(3)),"Three-segment limit survives eligible fourth site");
            level.setBlock(root.above(2),Blocks.AIR.defaultBlockState(),3);
            plant.randomTick(mature,level,root.above(),grow);
            check(h,level.getBlockState(root.above())==mature && level.getBlockState(root.above(2)).is(plant),"Mature middle stem retries after loss without resetting");
            h.succeed();
        });
    }

    @GameTest(templateNamespace=MOD,template="empty",timeoutTicks=40)
    public static void sichuanThornsHurtMovingMobsButNotTheirOwnDrops(GameTestHelper h) {
        var pos = setup(h, PlantKind.SICHUAN_PEPPER);
        var level = h.getLevel();
        var shrub = (SpicePlantBlock) CultivationContent.block("sichuan_pepper_plant");
        level.setBlock(pos, shrub.defaultBlockState().setValue(SpicePlantBlock.AGE,7), 3);
        var ripe = level.getBlockState(pos);
        check(h, shrub.harvest(level,pos,ripe,false), "a normal Sichuan harvest is committed");
        var cut = level.getBlockState(pos);
        check(h, cut.getValue(SpicePlantBlock.AGE)==3, "harvest leaves a thorn-active shrub");
        var drops = level.getEntitiesOfClass(ItemEntity.class,new AABB(pos).inflate(2),
                e -> e.getItem().is(CultivationContent.item("sichuan_pepper_fruit")));
        check(h, drops.stream().mapToInt(e -> e.getItem().getCount()).sum()==3, "one harvest emits exactly three fruit");
        for (var drop : drops) {
            short health = drop.saveWithoutId(new net.minecraft.nbt.CompoundTag()).getShort("Health");
            drop.setDeltaMovement(.2,0,0);
            shrub.entityInside(cut,level,pos,drop);
            check(h, drop.saveWithoutId(new net.minecraft.nbt.CompoundTag()).getShort("Health")==health,
                    "thorn callback cannot damage the fruit it spawned");
        }
        var mob = h.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, h.relativePos(pos));
        mob.setDeltaMovement(.2,0,0);
        float health = mob.getHealth();
        shrub.entityInside(cut,level,pos,mob);
        check(h, mob.getHealth()<health, "the same callback still hurts a moving living mob");
        h.succeed();
    }

    @GameTest(templateNamespace=MOD,template="empty",timeoutTicks=80)
    public static void realCraftingPreparationAndPropagationRemainders(GameTestHelper h) {
        var level=h.getLevel();var player=isolatedPlayer(h,"crafting");
        var grid=new net.minecraft.world.inventory.TransientCraftingContainer(player.inventoryMenu,2,2);
        grid.setItem(0,new ItemStack(CultivationContent.item("sichuan_pepper_fruit")));
        var husk=level.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,grid,level).orElseThrow();
        var husked=husk.assemble(grid,level.registryAccess());
        check(h,husked.is(CultivationContent.item("sichuan_pepper_husks")) && husked.getCount()==1,"native husking output incorrect");
        var remainder=husk.getRemainingItems(grid);
        check(h,remainder.get(0).is(CultivationContent.item("sichuan_pepper_seeds")) && remainder.get(0).getCount()==1,"native husking lost or duplicated propagation seed");
        grid.clearContent();grid.setItem(0,new ItemStack(CultivationContent.item("garlic")));
        var divide=level.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,grid,level).orElseThrow();
        var cloves=divide.assemble(grid,level.registryAccess());
        check(h,cloves.is(CultivationContent.item("garlic_clove")) && cloves.getCount()==4,"native bulb division cost/yield incorrect");
        grid.setItem(1,new ItemStack(CultivationContent.item("spice_knife")));
        var cut=level.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,grid,level).orElseThrow();
        var chopped=cut.assemble(grid,level.registryAccess());
        check(h,chopped.is(CultivationContent.item("chopped_garlic")) && chopped.getCount()==2,"native manual chopping cost/yield incorrect");
        var knife=cut.getRemainingItems(grid).get(1);
        check(h,knife.is(CultivationContent.item("spice_knife")) && knife.getCount()==1 && knife.getDamageValue()==1,"native preparation tool remainder duplicated/lost/not damaged");
        grid.getItem(1).setDamageValue(127);
        check(h,cut.getRemainingItems(grid).get(1).isEmpty(),"native exhausted preparation tool did not break");
        grid.clearContent();grid.setItem(0,new ItemStack(CultivationContent.item("crushed_mustard")));
        grid.setItem(1,new ItemStack(net.minecraft.world.item.Items.WATER_BUCKET));
        var wet=level.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,grid,level).orElseThrow();
        check(h,wet.assemble(grid,level.registryAccess()).is(CultivationContent.item("wet_mustard")),"native wet preparation output incorrect");
        check(h,wet.getRemainingItems(grid).get(1).is(net.minecraft.world.item.Items.BUCKET),"native wet preparation lost bucket");
        h.succeed();
    }
    @GameTest(templateNamespace=MOD,template="empty",timeoutTicks=80)
    public static void nativeClimateRejectsColdAndHotGarlic(GameTestHelper h) {
        BlockPos p=setup(h,PlantKind.GARLIC);var level=h.getLevel();
        var plant=(SpicePlantBlock)CultivationContent.block("garlic_plant");
        afterLamp(h,p,PlantKind.GARLIC,()->{
            String baseline=physicalReceipt(level,p,PlantKind.GARLIC,"climateBaselinePlains");
            check(h,plant.physicalEligible(level,p),"Native climate baseline physical eligibility failed; "+baseline);
            try {
                setNativeBiome(h,p,net.minecraft.world.level.biome.Biomes.SNOWY_PLAINS,0.0f);
                assertClimateRejectsGrowth(h,p,plant,"climateNegativeCold");
                setNativeBiome(h,p,net.minecraft.world.level.biome.Biomes.SAVANNA,2.0f);
                assertClimateRejectsGrowth(h,p,plant,"climateNegativeHot");
            } finally {
                setNativeBiome(h,p,net.minecraft.world.level.biome.Biomes.PLAINS,0.8f);
            }
            h.succeed();
        });
    }
    private static void assertClimateRejectsGrowth(GameTestHelper h,BlockPos p,SpicePlantBlock plant,String label) {
        var level=h.getLevel();var state=level.getBlockState(p);int before=state.getValue(SpicePlantBlock.AGE);
        String observed=physicalReceipt(level,p,PlantKind.GARLIC,label);
        check(h,!plant.physicalEligible(level,p),"Native invalid climate accepted physical growth; "+observed);
        check(h,!plant.isValidBonemealTarget(level,p,state,false),"Native invalid climate accepted bonemeal target; "+observed);
        check(h,!plant.isBonemealSuccess(level,level.random,p,state),"Native invalid climate accepted bonemeal success; "+observed);
        plant.performBonemeal(level,level.random,p,state);
        check(h,level.getBlockState(p).getValue(SpicePlantBlock.AGE)==before,"Native invalid climate allowed direct automation growth; "+observed);
    }
    private static void afterSeasonLamps(GameTestHelper h,BlockPos upper,BlockPos lower,Runnable test) {
        var engine=h.getLevel().getChunkSource().getLightEngine();
        for(BlockPos plot:java.util.List.of(upper,lower)) {
            engine.checkBlock(plot);
            engine.checkBlock(plot.above());
            engine.checkBlock(plot.south().above());
        }
        engine.tryScheduleUpdate();
        h.runAfterDelay(5,()->awaitSeasonLamps(h,upper,lower,test));
    }
    private static void awaitSeasonLamps(GameTestHelper h,BlockPos upper,BlockPos lower,Runnable test) {
        var level=h.getLevel();
        var block=net.minecraft.world.level.LightLayer.BLOCK;
        int above=level.getBrightness(block,upper), below=level.getBrightness(block,lower);
        if(above==14 && below==14) {
            check(h,level.getBlockState(upper.above()).is(Blocks.GLOWSTONE) &&
                level.getBlockState(lower.above()).is(Blocks.GLOWSTONE),"Both season lamps must be present");
            test.run();
            return;
        }
        check(h,h.getTick()<60,"Season lamps expected 14 together at tick="+h.getTick()+
            " upper="+upper+" light="+above+" overhead="+level.getBrightness(block,upper.above())+
            " lower="+lower+" light="+below+" overhead="+level.getBrightness(block,lower.above()));
        level.getChunkSource().getLightEngine().tryScheduleUpdate();
        // GameTestServer runs unpaced. Give the threaded engine a short slice between
        // samples without advancing either the tick cutoff or the season assertions.
        java.util.concurrent.locks.LockSupport.parkNanos(5_000_000L);
        h.runAfterDelay(1,()->awaitSeasonLamps(h,upper,lower,test));
    }
    private static void placeLateLamp(GameTestHelper h,BlockPos plot) {
        var level=h.getLevel();
        BlockPos lamp=plot.above();
        check(h,level.getBlockState(lamp).isAir(),"delayed lamp was already present at "+lamp);
        check(h,level.setBlock(lamp,Blocks.GLOWSTONE.defaultBlockState(),3),"failed to place delayed lamp at "+lamp);
        // The initial checks ran against air. Queue both sides of the actual light change,
        // rather than relying on the other lamp's update reaching this plot.
        var engine=level.getChunkSource().getLightEngine();
        engine.checkBlock(lamp);
        engine.checkBlock(plot);
        engine.tryScheduleUpdate();
    }
    @GameTest(templateNamespace=MOD,template="empty",timeoutTicks=80,batch="spicy_delayed_light")
    public static void seasonPlotsWaitForBothLateLamps(GameTestHelper h) {
        var level=h.getLevel();
        BlockPos upper=h.absolutePos(new BlockPos(11,11,11));
        BlockPos lower=h.absolutePos(new BlockPos(11,5,11));
        for(BlockPos pos:java.util.List.of(upper,lower)) {
            level.setBlock(pos,Blocks.AIR.defaultBlockState(),3);
            level.setBlock(pos.above(),Blocks.AIR.defaultBlockState(),3);
        }
        // Reproduce an unlit first sample deterministically, even on a fast server.
        h.runAfterDelay(8,()->placeLateLamp(h,upper));
        h.runAfterDelay(12,()->placeLateLamp(h,lower));
        afterSeasonLamps(h,upper,lower,()->{
            for(BlockPos pos:java.util.List.of(upper,lower)) {
                check(h,level.getBlockState(pos.above()).is(Blocks.GLOWSTONE),"season check ran before lamp placement");
                check(h,level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK,pos)==14,"season check ran before light propagation");
            }
            h.succeed();
        });
    }
    @GameTest(templateNamespace=MOD,template="empty",timeoutTicks=80,batch="spicy_seasons")
    public static void nativeSeasonsWinterGreenhouseAndUnderground(GameTestHelper h) {
        if(!net.minecraftforge.fml.ModList.get().isLoaded("sereneseasons")) { h.succeed(); return; }
        SeasonCases.run(h);
    }
    private static final class SeasonCases {
        static void run(GameTestHelper h) {
            var level=h.getLevel();
            var plant=(SpicePlantBlock)CultivationContent.block("chilli_plant");
            int threshold=sereneseasons.init.ModConfig.fertility.undergroundFertilityLevel;
            BlockPos origin=h.absolutePos(new BlockPos(4,2,4));
            BlockPos p=new BlockPos(origin.getX(),Math.max(origin.getY(),threshold+8),origin.getZ());
            check(h,p.getY()+3<level.getMaxBuildHeight(),"native SS aboveground threshold outside fixture build height");
            setupAt(h,PlantKind.CHILLI,p);
            check(h,p.getY()>=threshold,"winter aboveground fixture must be above SS native threshold");
            BlockPos underground=new BlockPos(p.getX(),Math.max(level.getMinBuildHeight()+4,threshold-1),p.getZ());
            check(h,underground.getY()<threshold,"native underground threshold outside fixture build height");
            setupAt(h,PlantKind.CHILLI,underground);
            level.setBlock(underground.above(3),Blocks.STONE.defaultBlockState(),3);
            level.setBlock(p.above(3),Blocks.STONE.defaultBlockState(),3);
            // Supplement the overhead grow-lights from setupAt without changing the roof.
            level.setBlock(p.south().above(),Blocks.GLOWSTONE.defaultBlockState(),3);
            level.setBlock(underground.south().above(),Blocks.GLOWSTONE.defaultBlockState(),3);
            // Wait only for native light propagation, never for a fertility or growth result.
            // Both plots must be ready on the same tick by tick 60, inside the original 80-tick test.
            afterSeasonLamps(h,p,underground,()->{
                String aboveObserved=physicalReceipt(level,p,PlantKind.CHILLI,"seasonAboveground");
                String belowObserved=physicalReceipt(level,underground,PlantKind.CHILLI,"seasonUnderground");
                check(h,plant.physicalEligible(level,p),"winter fixture physical eligibility failed; "+aboveObserved);
                check(h,plant.physicalEligible(level,underground),"underground fixture physical eligibility failed; "+belowObserved);
                var old=sereneseasons.api.season.SeasonHelper.getSeasonState(level).getSubSeason();
                var commands=level.getServer().getCommands();
                var source=level.getServer().createCommandSourceStack().withLevel(level).withPermission(4).withSuppressedOutput();
                try {
                    commands.performPrefixedCommand(source,"season set mid_winter");
                    check(h,sereneseasons.api.season.SeasonHelper.getSeasonState(level).getSeason()==sereneseasons.api.season.Season.WINTER,"native SS season command failed");
                    check(h,!SeasonalGrowth.fertile(level,p,"chilli_plant"),"winter aboveground fertility did not pause");
                    var state=level.getBlockState(p);
                    check(h,!plant.isValidBonemealTarget(level,p,state,false),"winter bonemeal target accepted");
                    plant.performBonemeal(level,level.random,p,state);
                    check(h,level.getBlockState(p).getValue(SpicePlantBlock.AGE)==0,"winter automation bypassed actual season");
                    level.setBlock(p.above(3),Blocks.GLASS.defaultBlockState(),3);
                    check(h,SeasonalGrowth.fertile(level,p,"chilli_plant"),"actual SS greenhouse tag exception missing");
                    check(h,!level.canSeeSky(underground),"underground fixture accidentally exposed sky");
                    check(h,SeasonalGrowth.fertile(level,underground,"chilli_plant"),"actual SS underground exception missing");
                    plant.performBonemeal(level,level.random,underground,level.getBlockState(underground));
                    check(h,level.getBlockState(underground).getValue(SpicePlantBlock.AGE)==1,"underground bonemeal did not obey shared native exception");
                } finally {
                    commands.performPrefixedCommand(source,"season set "+old.name().toLowerCase(java.util.Locale.ROOT));
                }
                h.succeed();
            });
        }
    }
    @GameTest(templateNamespace=MOD,template="empty",timeoutTicks=80)
    public static void moistureFailureBlocksDirectAutomation(GameTestHelper h) {
        for(PlantKind kind:new PlantKind[]{PlantKind.WASABI,PlantKind.GINGER,PlantKind.BLACK_PEPPER}) {
            BlockPos p=setup(h,kind);var level=h.getLevel();
            var plant=(SpicePlantBlock)CultivationContent.block(kind.id+"_plant");
            level.setBlock(p.west().below(),Blocks.STONE.defaultBlockState(),3);
            var state=level.getBlockState(p);
            check(h,!plant.isValidBonemealTarget(level,p,state,false),kind+" dry planting accepted bonemeal");
            plant.performBonemeal(level,level.random,p,state);
            check(h,level.getBlockState(p).getValue(SpicePlantBlock.AGE)==0,kind+" dry automation advanced age");
        }
        h.succeed();
    }
    @GameTest(templateNamespace=MOD,template="empty",timeoutTicks=80)
    public static void gingerRequiresBoundedClumpCapacity(GameTestHelper h) {
        BlockPos p=setup(h,PlantKind.GINGER);var level=h.getLevel();
        var plant=(SpicePlantBlock)CultivationContent.block("ginger_plant");
        level.setBlock(p.north(),Blocks.STONE.defaultBlockState(),3);
        var state=level.getBlockState(p);
        check(h,!plant.isValidBonemealTarget(level,p,state,false),"full ginger clump accepted growth");
        plant.performBonemeal(level,level.random,p,state);
        check(h,level.getBlockState(p).getValue(SpicePlantBlock.AGE)==0,"ginger ignored capacity");
        h.succeed();
    }
    @GameTest(templateNamespace=MOD,template="empty",timeoutTicks=80)
    public static void physicalFailureBlocksEveryBonemealPath(GameTestHelper h) {
        BlockPos p=setup(h,PlantKind.BLACK_PEPPER);
        var level=h.getLevel();var plant=(SpicePlantBlock)CultivationContent.block("black_pepper_plant");
        level.setBlock(p.east(),Blocks.AIR.defaultBlockState(),3);
        var state=level.getBlockState(p);
        check(h,!plant.eligible(level,p),"unsupported vine eligible");
        check(h,!plant.isValidBonemealTarget(level,p,state,false),"unsupported vine target accepted");
        check(h,!plant.isBonemealSuccess(level,level.random,p,state),"unsupported vine success accepted");
        plant.performBonemeal(level,level.random,p,state);
        check(h,level.getBlockState(p).getValue(SpicePlantBlock.AGE)==0,"direct automation bypassed support");
        h.succeed();
    }
}
