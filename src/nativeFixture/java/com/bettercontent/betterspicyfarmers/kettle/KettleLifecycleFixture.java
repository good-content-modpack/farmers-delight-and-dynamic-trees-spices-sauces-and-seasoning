package com.bettercontent.betterspicyfarmers.kettle;

import com.bettercontent.betterspicyfarmers.cultivation.CultivationContent;
import com.bettercontent.betterspicyfarmers.sauce.SauceContent;
import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.server.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * NONSHIPPING normal-server producer, OFF unless all three exact properties exist:
 * better_spicy_farmers.kettle.lifecycle.{attempt,phase,receipts}.
 * phase is prepare|resume; attempt is a canonical UUID; receipts is the absolute
 * real path /home/dev/.../UUID/receipts, beside that attempt's fresh world/.
 *
 * ROOT LAUNCH REQUIREMENTS (not implemented or authorized by this source):
 * - Normal Forge runServer, NOT GameTestServer. No forge.enableGameTest,
 *   forge.gameTestServer or forced GameTest structures. Include both main and
 *   nativeFixture mod sources/output and the existing exact pinned runtime deps.
 * - Set working directory to the owned attempt directory; level-name=world,
 *   online-mode=false, server-ip=127.0.0.1, server-port=0, no players; flat Overworld
 *   recommended to bound remote generation. First world must be absent before launch.
 * - Root bridges the three properties into the GAME JVM, NOT only Gradle's JVM.
 *   Two separately bounded invocations, same owned world, distinct actual JVMs.
 * - Root separately confirms THIS fixture EULA scope and source/dependency identity.
 * - After process exit root independently verifies region hash, cleanup census and
 *   stable source inventory; only then attaches sourceInputsStable and (resume)
 *   remainingOwnedProcesses to a SEPARATE checked receipt for the Python validator.
 *   This producer deliberately cannot attest to its own process having exited.
 * - worldUuid is a fixture ownership marker bound to the real world path and
 *   closed native region SHA, NOT a claim that vanilla stores a built-in world UUID.
 *   Root independently enforces fresh first-world allocation and same-world reuse.
 *
 * No direct BE tick/load, forced unload, progress writes, manager clears, or
 * restoration of checkpoint NBT. Ordinary public tickets only; actual chunk unload
 * and a distinct normally recreated BE are mandatory. A source-only fixture is
 * not lifecycle qualification. Root must compile/review before any launch.
 */
@Mod.EventBusSubscriber(modid=SauceContent.MOD)
public final class KettleLifecycleFixture {
    private static final String PREFIX="better_spicy_farmers.kettle.lifecycle.";
    private static final Gson JSON=new GsonBuilder().setPrettyPrinting().create();
    private static final BlockPos POS=new BlockPos(8196,128,8196);
    private static final ChunkPos CHUNK=new ChunkPos(POS);
    private static KettleLifecycleFixture active;

    private enum Stage { PREHEAT, WAIT_UNLOAD, REHEAT, RESUME, STABLE, STOPPING, FAILED }
    private record Config(String attempt,String phase,Path receipts) {
        static Config read() throws IOException {
            String attempt=System.getProperty(PREFIX+"attempt"),phase=System.getProperty(PREFIX+"phase"),receipt=System.getProperty(PREFIX+"receipts");
            if(attempt==null && phase==null && receipt==null) return null;
            require(attempt!=null && phase!=null && receipt!=null,"partial lifecycle opt-in rejected");
            require(UUID.fromString(attempt).toString().equals(attempt),"noncanonical attempt UUID");
            require(phase.equals("prepare") || phase.equals("resume"),"phase must be prepare or resume");
            Path path=Path.of(receipt);
            require(path.isAbsolute() && path.equals(path.normalize()),"receipt path must be absolute and normalized");
            require(path.startsWith(Path.of("/home/dev")) && path.getFileName().toString().equals("receipts") && path.getParent().getFileName().toString().equals(attempt),"receipt path not in exact owned UUID directory");
            require(Files.isDirectory(path) && path.toRealPath().equals(path),"root must create a nonsymlink receipt directory");
            return new Config(attempt,phase,path);
        }
    }
    private final Config config;
    private final MinecraftServer server;
    private final ServerLevel level;
    private final Path world;
    private final JsonObject receipt=new JsonObject();
    private KettleBlockEntity kettle;
    private LazyOptional<IItemHandler> oldItems;
    private LazyOptional<IFluidHandler> oldFluids;
    private Stage stage;
    private boolean ticketOwned,saveCompleted,eligibleAtStart,stopObserved;
    private int elapsed,waitTicks,unloadEvents,loadEvents,resumeTarget,heatTicks,stableTicks;
    private JsonObject unloadSnapshot,shutdownCheckpoint;
    private String failure;

    private KettleLifecycleFixture(Config config,MinecraftServer server) throws Exception {
        this.config=config; this.server=server; this.level=server.overworld();
        world=server.getWorldPath(LevelResource.ROOT).toRealPath();
        require(world.equals(config.receipts().getParent().resolve("world")),"world path must be the owned UUID world's real path");
        require(!Boolean.getBoolean("forge.gameTestServer") && !Boolean.getBoolean("forge.enableGameTest"),"forced GameTest worlds cannot qualify native unload");
        require(level.players().isEmpty(),"lifecycle fixture requires no players");
        require(POS.distSqr(level.getSharedSpawnPos())>512d*512d,"target too near spawn");
        require(!Files.exists(config.receipts().resolve(config.phase()+".raw.json")) && !Files.exists(config.receipts().resolve("failure-"+config.phase()+".json")),"phase evidence already exists; no retries in same attempt");
        receipt.addProperty("schema","native_kettle_lifecycle_v1"); receipt.addProperty("attempt",config.attempt());
        receipt.addProperty("phase",config.phase()); receipt.addProperty("pid",ProcessHandle.current().pid());
        receipt.addProperty("processStart",ProcessHandle.current().info().startInstant().orElseThrow().toString());
        receipt.addProperty("worldPath",world.toString()); receipt.addProperty("targetChunkX",CHUNK.x); receipt.addProperty("targetChunkZ",CHUNK.z);
        receipt.addProperty("directTickCalls",0); receipt.addProperty("directLoadCalls",0); receipt.addProperty("progressWrites",0);
        receipt.addProperty("producerOnlyRootClosureRequired",true);
    }
    @SubscribeEvent public static void started(ServerStartedEvent event) {
        try {
            Config config=Config.read(); if(config==null) return;
            require(active==null,"lifecycle producer already active");
            active=new KettleLifecycleFixture(config,event.getServer());
            active.begin();
        } catch(Throwable error) {
            if(active!=null) active.fail("SETUP_REFUSED: "+error);
            else System.err.println("BSF_KETTLE_LIFECYCLE_CONFIG_REFUSED "+error);
            event.getServer().halt(false);
        }
    }
    private void begin() throws Exception {
        Path owner=world.resolve("kettle-native-owner.json");
        if(config.phase().equals("prepare")) {
            require(!Files.exists(owner),"fresh-world ownership marker already exists");
            JsonObject marker=new JsonObject(); marker.addProperty("attempt",config.attempt()); marker.addProperty("worldUuid",UUID.randomUUID().toString()); marker.addProperty("worldPath",world.toString());
            Files.writeString(owner,JSON.toJson(marker),StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW);
            receipt.addProperty("worldUuid",marker.get("worldUuid").getAsString());
            require(!level.getForcedChunks().contains(CHUNK.toLong()),"target has pre-existing forced ticket");
            acquire();
            require(level.getBlockState(POS).isAir(),"fresh target is occupied; refusing to overwrite");
            level.setBlock(POS.below(),Blocks.MAGMA_BLOCK.defaultBlockState(),3);
            level.setBlock(POS,KettleContent.KETTLE.get().defaultBlockState(),3);
            kettle=(KettleBlockEntity)level.getBlockEntity(POS);
            require(kettle!=null,"native kettle placement missing BE");
            ItemStack roots=new ItemStack(CultivationContent.item("chilli"),4);
            roots.getOrCreateTag().putInt("LifecycleWitness",117);
            require(kettle.ingredients.insertItem(0,roots,false).isEmpty(),"initial ingredient insertion failed");
            require(kettle.input.fill(new FluidStack(Fluids.WATER,1000),IFluidHandler.FluidAction.EXECUTE)==1000,"initial native water fill failed");
            stage=Stage.PREHEAT;
        } else {
            JsonObject marker=read(owner),previous=read(config.receipts().resolve("prepare.raw.json"));
            require(marker.get("attempt").getAsString().equals(config.attempt()) && marker.get("worldPath").getAsString().equals(world.toString()),"world ownership mismatch");
            require(previous.get("attempt").getAsString().equals(config.attempt()) && previous.get("worldUuid").equals(marker.get("worldUuid")),"prepare receipt does not belong to this world");
            require(previous.get("pid").getAsLong()!=ProcessHandle.current().pid(),"resume must be a different actual JVM");
            require(previous.get("nativeSaveCompleted").getAsBoolean(),"prior native save not completed");
            require(sha256(region()).equals(previous.get("closedRegionSha256").getAsString()),"closed native region changed before JVM2's first fixture load");
            receipt.add("worldUuid",marker.get("worldUuid").deepCopy());
            shutdownCheckpoint=previous.getAsJsonObject("shutdownCheckpoint").deepCopy();
            acquire(); kettle=(KettleBlockEntity)level.getBlockEntity(POS);
            require(kettle!=null,"native resume did not restore kettle");
            JsonObject before=snapshot(); require(before.equals(shutdownCheckpoint),"before-first-tick restart snapshot mismatch");
            require(server.getTickCount()==0,"resume observer missed first ordinary server tick");
            receipt.add("before",before); receipt.addProperty("beforeFirstProcessingTick",true);
            receipt.addProperty("firstServerTickCount",server.getTickCount());
            resumeTarget=1200-kettle.data.get(0);
            require(resumeTarget>0 && resumeTarget<1200,"resume checkpoint is not incomplete");
            level.setBlock(POS.below(),Blocks.MAGMA_BLOCK.defaultBlockState(),3);
            stage=Stage.RESUME;
        }
        System.out.println("BSF_KETTLE_LIFECYCLE_STARTED "+config.phase()+" "+config.attempt());
    }
    private void acquire() {
        level.setChunkForced(CHUNK.x,CHUNK.z,true); ticketOwned=true;
        level.getChunk(CHUNK.x,CHUNK.z); // Normal public acquisition, never a manual BE load.
    }
    private void release() {
        if(ticketOwned) { level.setChunkForced(CHUNK.x,CHUNK.z,false); ticketOwned=false; }
    }
    @SubscribeEvent public static void unloaded(ChunkEvent.Unload event) {
        if(active!=null && event.getLevel()==active.level && event.getChunk().getPos().equals(CHUNK) && active.stage==Stage.WAIT_UNLOAD) active.unloadEvents++;
    }
    @SubscribeEvent public static void loaded(ChunkEvent.Load event) {
        if(active!=null && event.getLevel()==active.level && event.getChunk().getPos().equals(CHUNK)) active.loadEvents++;
    }
    @SubscribeEvent public static void levelTick(TickEvent.LevelTickEvent event) {
        KettleLifecycleFixture fixture=active;
        if(fixture==null || event.level!=fixture.level || fixture.stage==Stage.STOPPING || fixture.stage==Stage.FAILED) return;
        try {
            if(event.phase==TickEvent.Phase.START) {
                fixture.eligibleAtStart=fixture.stage==Stage.RESUME && fixture.level.isPositionEntityTicking(POS) && fixture.level.shouldTickBlocksAt(CHUNK.toLong());
            } else fixture.endTick();
        } catch(Throwable error) { fixture.fail("NATIVE_ASSERTION: "+error); }
    }
    private void endTick() throws Exception {
        if(++elapsed>3600) throw new AssertionError("bounded lifecycle deadline exceeded");
        switch(stage) {
            case PREHEAT -> {
                intact();
                if(kettle.data.get(0)>=600) {
                    require(kettle.data.get(0)<=700,"native preparation overshot checkpoint");
                    level.setBlock(POS.below(),Blocks.STONE.defaultBlockState(),3);
                    unloadSnapshot=snapshot(); receipt.add("unloadSnapshot",unloadSnapshot.deepCopy());
                    receipt.addProperty("unloadNativeTag",kettle.saveWithoutMetadata().toString());
                    oldItems=kettle.getCapability(ForgeCapabilities.ITEM_HANDLER);
                    oldFluids=kettle.getCapability(ForgeCapabilities.FLUID_HANDLER);
                    require(oldItems.isPresent() && oldFluids.isPresent(),"pre-unload capabilities missing");
                    release();
                    require(!level.getForcedChunks().contains(CHUNK.toLong()),"fixture ticket was not released");
                    receipt.addProperty("ownedTicketReleased",true);
                    stage=Stage.WAIT_UNLOAD;
                }
            }
            case WAIT_UNLOAD -> {
                if(++waitTicks>1200) throw new AssertionError("INCONCLUSIVE actual remote unload not observed in1200 normal ticks");
                // This observation MUST NOT load or access a block entity in the target chunk.
                if(unloadEvents>0 && level.getChunkSource().getChunkNow(CHUNK.x,CHUNK.z)==null) {
                    require(kettle.isRemoved() && !oldItems.isPresent() && !oldFluids.isPresent(),"unloaded old BE/capabilities still live");
                    KettleBlockEntity old=kettle;
                    receipt.addProperty("getChunkNowNull",true); receipt.addProperty("oldCapabilitiesInvalid",true);
                    receipt.addProperty("targetChunkUnloadEvents",unloadEvents);
                    acquire(); kettle=(KettleBlockEntity)level.getBlockEntity(POS);
                    require(kettle!=null && kettle!=old,"ordinary reload reused/missed block entity");
                    receipt.addProperty("newBlockEntityIdentity",true);
                    JsonObject reloaded=snapshot(); require(reloaded.equals(unloadSnapshot),"native unload/reload changed checkpoint");
                    receipt.add("reloadBeforeTick",reloaded); receipt.addProperty("reloadNativeTag",kettle.saveWithoutMetadata().toString());
                    receipt.addProperty("targetChunkLoadEvents",loadEvents);
                    resumeTarget=kettle.data.get(0)+150;
                    level.setBlock(POS.below(),Blocks.MAGMA_BLOCK.defaultBlockState(),3);
                    stage=Stage.REHEAT;
                }
            }
            case REHEAT -> {
                intact();
                if(kettle.data.get(0)>=resumeTarget) {
                    require(kettle.data.get(0)<1200,"reheat unexpectedly completed batch");
                    level.setBlock(POS.below(),Blocks.STONE.defaultBlockState(),3);
                    shutdownCheckpoint=snapshot(); receipt.add("shutdownCheckpoint",shutdownCheckpoint.deepCopy());
                    receipt.addProperty("shutdownNativeTag",kettle.saveWithoutMetadata().toString());
                    stopNormally();
                }
            }
            case RESUME -> {
                if(eligibleAtStart) heatTicks++;
                if(heatTicks<resumeTarget) {
                    intact();
                    require(kettle.data.get(0)==shutdownCheckpoint.get("progress").getAsInt()+heatTicks,"ordinary eligible heat tick did not advance exactly once");
                } else {
                    require(heatTicks==resumeTarget,"commit missed exact remaining native heat duration");
                    completed(); receipt.addProperty("heatTicksUntilCommit",heatTicks);
                    receipt.addProperty("earlyResourceMutation",false); receipt.addProperty("commits",1);
                    stage=Stage.STABLE;
                }
            }
            case STABLE -> {
                completed();
                if(++stableTicks>=40) {
                    receipt.addProperty("stableTicks",stableTicks); receipt.add("final",finalSnapshot()); stopNormally();
                }
            }
            default -> throw new AssertionError("unexpected active stage "+stage);
        }
    }
    private void intact() {
        require(kettle.input.getFluidAmount()==1000 && kettle.input.getFluid().getFluid()==Fluids.WATER && kettle.output.isEmpty(),"early native tank mutation");
        require(kettle.ingredients.getStackInSlot(0).is(CultivationContent.item("chilli")) && kettle.ingredients.getStackInSlot(0).getCount()==4,"early native ingredient mutation");
        require(kettle.ingredients.getStackInSlot(0).getTag()!=null && kettle.ingredients.getStackInSlot(0).getTag().getInt("LifecycleWitness")==117,"native ingredient NBT lost");
        for(int slot=1;slot<6;slot++) require(kettle.ingredients.getStackInSlot(slot).isEmpty(),"unexpected ingredient/byproduct");
    }
    private void completed() {
        require(kettle.input.isEmpty() && kettle.output.getFluidAmount()==1000 && kettle.output.getFluid().getFluid()==SauceContent.fluid("chilli_sauce"),"native completion does not conserve exact named batch");
        for(int slot=0;slot<6;slot++) require(kettle.ingredients.getStackInSlot(slot).isEmpty(),"duplicate/unconsumed native ingredient");
    }
    private JsonObject snapshot() {
        JsonObject value=new JsonObject(); value.addProperty("progress",kettle.data.get(0));
        value.addProperty("active",kettle.saveWithoutMetadata().getString("Active"));
        value.add("ingredients",ingredients()); value.add("input",fluid(kettle.input.getFluid())); value.add("output",fluid(kettle.output.getFluid())); return value;
    }
    private JsonObject finalSnapshot() {
        JsonObject value=new JsonObject(); value.add("ingredients",ingredients()); value.add("input",fluid(kettle.input.getFluid())); value.add("output",fluid(kettle.output.getFluid())); return value;
    }
    private JsonArray ingredients() {
        JsonArray items=new JsonArray();
        for(int slot=0;slot<6;slot++) {
            ItemStack stack=kettle.ingredients.getStackInSlot(slot); if(stack.isEmpty()) continue;
            JsonObject item=new JsonObject(); item.addProperty("item",Objects.requireNonNull(ForgeRegistries.ITEMS.getKey(stack.getItem())).toString());
            item.addProperty("count",stack.getCount()); item.addProperty("nbt",stack.serializeNBT().toString()); items.add(item);
        }
        return items;
    }
    private static JsonObject fluid(FluidStack stack) {
        JsonObject value=new JsonObject(); value.addProperty("fluid",stack.isEmpty()?"minecraft:empty":Objects.requireNonNull(ForgeRegistries.FLUIDS.getKey(stack.getFluid())).toString()); value.addProperty("mb",stack.getAmount()); return value;
    }
    private void stopNormally() {
        release(); saveCompleted=server.saveEverything(true,true,true);
        require(saveCompleted,"native saveEverything reported failure");
        stage=Stage.STOPPING; server.halt(false);
    }
    @SubscribeEvent public static void stopping(ServerStoppingEvent event) {
        if(active==null || event.getServer()!=active.server) return;
        active.stopObserved=true;
        if(active.stage!=Stage.STOPPING && active.stage!=Stage.FAILED) active.fail("INCOMPLETE server stopped before lifecycle completion");
        if(active.stage==Stage.STOPPING && active.config.phase().equals("prepare")) {
            try { require(active.snapshot().equals(active.shutdownCheckpoint),"checkpoint changed before final server stop"); }
            catch(Throwable error) { active.fail("STOP_CHECKPOINT: "+error); }
        }
        active.release();
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {
        if(active==null || event.getServer()!=active.server) return;
        try {
            if(active.failure!=null) {
                active.receipt.addProperty("failure",active.failure);
                active.write("failure-"+active.config.phase()+".json");
            } else {
                require(active.stage==Stage.STOPPING && active.stopObserved && active.saveCompleted,"missing orderly native save/stop");
                active.receipt.addProperty("nativeSaveCompleted",true);
                active.receipt.addProperty("closedRegionSha256",sha256(active.region()));
                active.receipt.addProperty("serverStoppedEventObserved",true);
                active.write(active.config.phase()+".raw.json");
                System.out.println("BSF_KETTLE_LIFECYCLE_RAW_COMPLETE "+active.config.phase()+" "+active.config.attempt()+" ROOT_PROCESS_CLOSURE_STILL_REQUIRED");
            }
        } catch(Throwable error) { System.err.println("BSF_KETTLE_LIFECYCLE_RECEIPT_FAILURE "+error); }
    }
    private void fail(String reason) {
        if(failure==null) failure=reason;
        System.err.println("BSF_KETTLE_LIFECYCLE_FAIL "+config.phase()+" "+reason);
        stage=Stage.FAILED;
        try { release(); } catch(Throwable cleanup) { System.err.println("BSF_KETTLE_LIFECYCLE_TICKET_CLEANUP_FAILURE "+cleanup); }
        server.halt(false);
    }
    private Path region() { return world.resolve("region/r."+(CHUNK.x>>5)+"."+(CHUNK.z>>5)+".mca"); }
    private void write(String name) throws IOException {
        Path output=config.receipts().resolve(name),partial=config.receipts().resolve(name+".part");
        Files.writeString(partial,JSON.toJson(receipt),StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW);
        try { Files.move(partial,output,StandardCopyOption.ATOMIC_MOVE); }
        catch(AtomicMoveNotSupportedException unsupported) { Files.move(partial,output); }
    }
    private static JsonObject read(Path path) throws IOException {
        try(Reader reader=Files.newBufferedReader(path,StandardCharsets.UTF_8)) { return JsonParser.parseReader(reader).getAsJsonObject(); }
    }
    private static String sha256(Path path) throws Exception {
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        try(InputStream stream=Files.newInputStream(path)) { byte[] buffer=new byte[65536]; for(int count;(count=stream.read(buffer))!=-1;) digest.update(buffer,0,count); }
        return HexFormat.of().formatHex(digest.digest());
    }
    private static void require(boolean condition,String message) { if(!condition) throw new AssertionError(message); }
}
