package com.bettercontent.betterspicyfarmers.kettle;

import com.bettercontent.betterspicyfarmers.cultivation.CultivationContent;
import com.bettercontent.betterspicyfarmers.sauce.SauceBottleItem;
import com.bettercontent.betterspicyfarmers.sauce.SauceContent;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fml.common.Mod;

/** Opt-in normal-server, two-real-JVM escrow checkpoint. Not a GameTest or synthetic restart.
 * External runner must own fresh /home/dev/<attempt>/world, enable EULA explicitly,
 * run prepare then resume in separate JVMs, and independently check both closed region hashes.
 * No automatic opt-in, no world deletion, no unilateral qualification claim.
 */
@Mod.EventBusSubscriber(modid = SauceContent.MOD)
public final class KettleLifecycleFixture {
    private static final String PREFIX = "better_spicy_farmers.kettle.lifecycle.";
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private static final BlockPos POS = new BlockPos(8196,128,8196);
    private static final ChunkPos CHUNK = new ChunkPos(POS);
    private static KettleLifecycleFixture active;
    private record Config(String attempt, String phase, Path receipts) {
        static Config read() throws IOException {
            String id = System.getProperty(PREFIX+"attempt"), phase=System.getProperty(PREFIX+"phase"), path=System.getProperty(PREFIX+"receipts");
            if (id == null && phase == null && path == null) return null;
            require(id != null && phase != null && path != null, "partial lifecycle opt-in");
            require(UUID.fromString(id).toString().equals(id),"noncanonical UUID");
            require(phase.equals("prepare") || phase.equals("resume"),"invalid phase");
            Path receipts=Path.of(path);
            require(receipts.isAbsolute() && receipts.equals(receipts.normalize()) && receipts.startsWith(Path.of("/home/dev"))
                    && receipts.getFileName().toString().equals("receipts")
                    && receipts.getParent().getFileName().toString().equals(id)
                    && Files.isDirectory(receipts) && receipts.toRealPath().equals(receipts),"unsafe receipt path");
            return new Config(id,phase,receipts);
        }
    }
    private enum Phase { HEAT, WAIT_UNLOAD, REHEAT, RESUME, STABLE, STOPPING, FAILED }
    private final Config config;
    private final MinecraftServer server;
    private final ServerLevel level;
    private final Path world;
    private final JsonObject receipt=new JsonObject();
    private KettleBlockEntity kettle;
    private Phase phase;
    private int elapsed,unloads,checkpoint,remaining,stable,heatedTicks,lastObservedProgress;
    private boolean ticketOwned,saved,stoppingSeen,eligibleAtStart;
    private JsonObject shutdown;
    private String failure;
    private KettleLifecycleFixture(Config config,MinecraftServer server) throws Exception {
        this.config=config; this.server=server; this.level=server.overworld();
        world=server.getWorldPath(LevelResource.ROOT).toRealPath();
        require(world.equals(config.receipts().getParent().resolve("world")),"wrong owned world path");
        // ForgeGradle enables GameTest registration for every dev run, including
        // ordinary runServer. Only the actual GameTestServer launch is forbidden.
        require(!Boolean.getBoolean("forge.gameTestServer"),"not a normal server");
        require(level.players().isEmpty(),"players present during fixture");
        require(POS.distSqr(level.getSharedSpawnPos())>512d*512d,"target near spawn");
        require(!Files.exists(config.receipts().resolve(config.phase()+".raw.json")),"receipt already exists");
        receipt.addProperty("schema","native_bottle_kettle_lifecycle_v2");
        receipt.addProperty("attempt",config.attempt()); receipt.addProperty("phase",config.phase());
        receipt.addProperty("pid",ProcessHandle.current().pid());
        receipt.addProperty("processStart",ProcessHandle.current().info().startInstant().orElseThrow().toString());
        receipt.addProperty("worldPath",world.toString());
        receipt.addProperty("directTickCalls",0); receipt.addProperty("directLoadCalls",0);
        receipt.addProperty("rootMustVerifyProcessExit",true);
    }
    @SubscribeEvent public static void started(ServerStartedEvent event) {
        try {
            Config config=Config.read(); if (config == null) return;
            require(active==null,"fixture already active");
            active=new KettleLifecycleFixture(config,event.getServer()); active.begin();
        } catch(Throwable failure) {
            if(active!=null) active.fail("setup refused: "+failure);
            else System.err.println("BSF_BOTTLE_LIFECYCLE_CONFIG_REFUSED "+failure);
            event.getServer().halt(false);
        }
    }
    private void begin() throws Exception {
        Path marker=world.resolve("bottle-kettle-fixture-owner.json");
        if(config.phase().equals("prepare")) {
            require(!Files.exists(marker),"fresh-world marker exists");
            JsonObject owner=new JsonObject(); owner.addProperty("attempt",config.attempt());
            owner.addProperty("worldUuid",UUID.randomUUID().toString()); owner.addProperty("worldPath",world.toString());
            Files.writeString(marker,JSON.toJson(owner),StandardCharsets.UTF_8);
            receipt.add("worldUuid",owner.get("worldUuid"));
            acquire(); require(level.getBlockState(POS).isAir(),"target occupied");
            level.setBlock(POS.below(),Blocks.MAGMA_BLOCK.defaultBlockState(),3);
            level.setBlock(POS,KettleContent.KETTLE.get().defaultBlockState(),3);
            kettle=(KettleBlockEntity)level.getBlockEntity(POS); require(kettle!=null,"kettle missing");
            kettle.inventory.setStackInSlot(0,new ItemStack(CultivationContent.item("chilli"),4));
            kettle.inventory.setStackInSlot(6,new ItemStack(Items.GLASS_BOTTLE,4));
            require(kettle.water.fill(new FluidStack(Fluids.WATER,1000),IFluidHandler.FluidAction.EXECUTE)==1000,"water fill");
            require(kettle.reserve(),"paid escrow not accepted");
            require(kettle.water.isEmpty() && kettle.batch()!=null && kettle.batch().ingredients().get(0).getCount()==4,
                    "inputs not physically reserved at start");
            phase=Phase.HEAT;
        } else {
            JsonObject owner=JsonParser.parseString(Files.readString(marker)).getAsJsonObject();
            JsonObject previous=JsonParser.parseString(Files.readString(config.receipts().resolve("prepare.raw.json"))).getAsJsonObject();
            require(owner.get("attempt").getAsString().equals(config.attempt())
                    && owner.get("worldPath").getAsString().equals(world.toString()),"world owner mismatch");
            require(previous.get("worldUuid").equals(owner.get("worldUuid"))
                    && previous.get("pid").getAsLong()!=ProcessHandle.current().pid(),"not a distinct JVM/world");
            require(previous.get("nativeSaveCompleted").getAsBoolean()
                    && sha256(region()).equals(previous.get("closedRegionSha256").getAsString()),"region changed since prepare");
            receipt.add("worldUuid",owner.get("worldUuid"));
            shutdown=previous.getAsJsonObject("shutdownCheckpoint");
            acquire(); kettle=(KettleBlockEntity)level.getBlockEntity(POS);
            require(kettle!=null && snapshot().equals(shutdown),"before-first-tick escrow snapshot mismatch");
            require(server.getTickCount()==0,"restart observation missed first tick");
            receipt.add("before",snapshot()); receipt.addProperty("beforeFirstProcessingTick",true);
            remaining=1200-kettle.batch().progress(); require(remaining>0 && remaining<1200,"invalid remaining work");
            lastObservedProgress=kettle.batch().progress();
            level.setBlock(POS.below(),Blocks.MAGMA_BLOCK.defaultBlockState(),3);
            phase=Phase.RESUME;
        }
    }
    private void acquire() {
        require(!level.getForcedChunks().contains(CHUNK.toLong()),"pre-existing ticket");
        level.setChunkForced(CHUNK.x,CHUNK.z,true); ticketOwned=true;
        level.getChunk(CHUNK.x,CHUNK.z);
    }
    private void release() { if(ticketOwned) { level.setChunkForced(CHUNK.x,CHUNK.z,false); ticketOwned=false; } }
    @SubscribeEvent public static void unloaded(ChunkEvent.Unload event) {
        if(active!=null && event.getLevel()==active.level && event.getChunk().getPos().equals(CHUNK) && active.phase==Phase.WAIT_UNLOAD)
            active.unloads++;
    }
    @SubscribeEvent public static void levelTick(TickEvent.LevelTickEvent event) {
        var fixture=active;
        if(fixture==null || event.level!=fixture.level || fixture.phase==Phase.STOPPING || fixture.phase==Phase.FAILED) return;
        try {
            if(event.phase==TickEvent.Phase.START) {
                fixture.eligibleAtStart=fixture.phase==Phase.RESUME && fixture.level.isPositionEntityTicking(POS)
                        && fixture.level.shouldTickBlocksAt(CHUNK.toLong());
            } else {
                if(fixture.eligibleAtStart && fixture.phase==Phase.RESUME) {
                    int progress=fixture.kettle.batch()==null ? 1200 : fixture.kettle.batch().progress();
                    require(progress==fixture.lastObservedProgress || progress==fixture.lastObservedProgress+1,
                            "native progress jumped or reversed during eligible level tick");
                    if(progress>fixture.lastObservedProgress) {
                        fixture.heatedTicks++; fixture.lastObservedProgress=progress;
                    }
                }
                fixture.tick();
            }
        } catch(Throwable error) { fixture.fail("native assertion: "+error); }
    }
    private void tick() throws Exception {
        if(++elapsed>4000) throw new AssertionError("lifecycle deadline exceeded");
        switch(phase) {
            case HEAT -> {
                require(kettle.batch()!=null && kettle.inventory.getStackInSlot(7).isEmpty(),"early output");
                if(kettle.batch().progress()>=600) {
                    require(kettle.batch().progress()<=700,"overshot checkpoint");
                    level.setBlock(POS.below(),Blocks.STONE.defaultBlockState(),3);
                    JsonObject checkpoint=snapshot(); receipt.add("unloadSnapshot",checkpoint);
                    release(); phase=Phase.WAIT_UNLOAD;
                }
            }
            case WAIT_UNLOAD -> {
                if(unloads>0 && level.getChunkSource().getChunkNow(CHUNK.x,CHUNK.z)==null) {
                    require(kettle.isRemoved(),"old BE still live after actual unload");
                    KettleBlockEntity old=kettle; acquire(); kettle=(KettleBlockEntity)level.getBlockEntity(POS);
                    require(kettle!=null && kettle!=old && snapshot().equals(receipt.getAsJsonObject("unloadSnapshot")),
                            "real chunk reload changed escrow");
                    receipt.addProperty("actualUnloadEvents",unloads); receipt.addProperty("newBlockEntityIdentity",true);
                    receipt.addProperty("getChunkNowNull",true); receipt.add("reloadBeforeTick",snapshot());
                    checkpoint=kettle.batch().progress()+150;
                    level.setBlock(POS.below(),Blocks.MAGMA_BLOCK.defaultBlockState(),3);
                    phase=Phase.REHEAT;
                } else if(elapsed>2400) throw new AssertionError("actual unload not observed within bound");
            }
            case REHEAT -> {
                if(kettle.batch().progress()>=checkpoint) {
                    require(kettle.batch().progress()<1200,"batch prematurely completed");
                    level.setBlock(POS.below(),Blocks.STONE.defaultBlockState(),3);
                    shutdown=snapshot(); receipt.add("shutdownCheckpoint",shutdown);
                    stopNormally();
                }
            }
            case RESUME -> {
                if(kettle.batch()!=null) require(kettle.inventory.getStackInSlot(7).isEmpty(),"duplicate early output");
                else {
                    ItemStack output=kettle.inventory.getStackInSlot(7);
                    require(output.getCount()==4 && SauceBottleItem.read(output).orElseThrow().remainingDoses()==5,
                            "restart did not produce four identical full bottles");
                    require(kettle.water.isEmpty() && kettle.inventory.getStackInSlot(0).isEmpty()
                            && kettle.inventory.getStackInSlot(6).isEmpty(),"paid inputs returned/duplicated");
                    require(heatedTicks==remaining,"restart needed wrong number of eligible heated ticks: observed="
                            +heatedTicks+" expected="+remaining+" elapsed="+elapsed+" progress="+snapshot().get("progress"));
                    receipt.addProperty("remainingHeatedTicks",heatedTicks);
                    receipt.addProperty("commits",1);
                    phase=Phase.STABLE;
                }
            }
            case STABLE -> {
                require(kettle.batch()==null && kettle.inventory.getStackInSlot(7).getCount()==4,
                        "repeat transfer after completion");
                if(++stable>=40) { receipt.addProperty("stableTicks",stable); receipt.add("final",snapshot()); stopNormally(); }
            }
            default -> throw new AssertionError("invalid fixture phase");
        }
    }
    private JsonObject snapshot() {
        JsonObject value=new JsonObject();
        value.addProperty("batch",kettle.batch()==null ? "none" : kettle.batch().save().toString());
        value.addProperty("progress",kettle.batch()==null ? 1200 : kettle.batch().progress());
        value.addProperty("waterMb",kettle.water.getFluidAmount());
        value.addProperty("reservedRoots",kettle.batch()==null ? 0 : kettle.batch().ingredients().get(0).getCount());
        value.addProperty("reservedBottles",kettle.batch()==null ? 0 : kettle.batch().bottles().getCount());
        value.addProperty("reservedWaterMb",kettle.batch()==null ? 0 : kettle.batch().waterMb());
        value.addProperty("inputBottles",kettle.inventory.getStackInSlot(6).getCount());
        value.addProperty("outputCount",kettle.inventory.getStackInSlot(7).getCount());
        value.addProperty("outputDoses",SauceBottleItem.read(kettle.inventory.getStackInSlot(7))
                .map(com.bettercontent.betterspicyfarmers.sauce.SauceBottleData.Contents::remainingDoses).orElse(0));
        value.addProperty("output",kettle.inventory.getStackInSlot(7).serializeNBT().toString());
        return value;
    }
    private void stopNormally() {
        release(); saved=server.saveEverything(true,true,true); require(saved,"native save failed");
        phase=Phase.STOPPING; server.halt(false);
    }
    @SubscribeEvent public static void stopping(ServerStoppingEvent event) {
        if(active==null || event.getServer()!=active.server) return;
        active.stoppingSeen=true; active.release();
        if(active.phase!=Phase.STOPPING && active.phase!=Phase.FAILED) active.fail("unexpected server stop");
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {
        if(active==null || event.getServer()!=active.server) return;
        try {
            if(active.failure!=null) active.write("failure-"+active.config.phase()+".json");
            else {
                require(active.saved && active.stoppingSeen && active.phase==Phase.STOPPING,"incomplete stop");
                active.receipt.addProperty("nativeSaveCompleted",true);
                active.receipt.addProperty("serverStoppedEventObserved",true);
                active.receipt.addProperty("closedRegionSha256",sha256(active.region()));
                active.write(active.config.phase()+".raw.json");
                System.out.println("BSF_BOTTLE_LIFECYCLE_RAW_COMPLETE " + active.config.phase()
                        + " ROOT_MUST_VERIFY_PROCESS_EXIT_AND_REGIONS");
            }
        } catch(Throwable error) { System.err.println("BSF_BOTTLE_LIFECYCLE_RECEIPT_FAILURE "+error); }
    }
    private void fail(String reason) {
        if(failure==null) failure=reason;
        receipt.addProperty("failure",failure);
        System.err.println("BSF_BOTTLE_LIFECYCLE_FAIL "+reason);
        phase=Phase.FAILED; release(); server.halt(false);
    }
    private Path region() { return world.resolve("region/r."+(CHUNK.x>>5)+"."+(CHUNK.z>>5)+".mca"); }
    private void write(String file) throws IOException {
        Path partial=config.receipts().resolve(file+".part"),output=config.receipts().resolve(file);
        Files.writeString(partial,JSON.toJson(receipt),StandardCharsets.UTF_8);
        Files.move(partial,output,StandardCopyOption.ATOMIC_MOVE);
    }
    private static String sha256(Path path) throws Exception {
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        try(var stream=Files.newInputStream(path)) {
            byte[] buffer=new byte[65536]; int count;
            while((count=stream.read(buffer))!=-1) digest.update(buffer,0,count);
        }
        return HexFormat.of().formatHex(digest.digest());
    }
    private static void require(boolean value,String reason) { if(!value) throw new AssertionError(reason); }
}
